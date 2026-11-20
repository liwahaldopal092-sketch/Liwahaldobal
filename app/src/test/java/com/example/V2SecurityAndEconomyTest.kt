package com.example

import androidx.test.core.app.ApplicationProvider
import com.example.domain.model.*
import com.example.domain.security.LuckProbabilityEngine
import com.example.domain.security.PasswordHasher
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class V2SecurityAndEconomyTest {

    private lateinit var container: AppContainer
    private lateinit var defaultPlayer: PlayerAccount

    @Before
    fun setUp() {
        val app = ApplicationProvider.getApplicationContext<OneVOneApplication>()
        container = app.container
        runBlocking {
            TestFixtures.ensureTestAdmins(container)
            defaultPlayer = TestFixtures.ensureTestPlayer(container)
        }
    }

    @Test
    fun `user registration hashes password, logs in, edits profile, resets password via recovery key, and revokes session`() = runBlocking {
        val reg = container.authRepository.registerPlayerAccount(
            username = "LaylaPro",
            email = "layla@example.com",
            phone = "+963911223344",
            password = "StrongPass99",
            referralCodeInput = null
        ).getOrThrow()

        assertTrue(reg.account.referralCode.startsWith("1V1-"))
        assertTrue(reg.recoveryKeyPlaintext.startsWith("1V1-"))
        assertNotEquals("StrongPass99", reg.account.passwordHash)
        assertTrue(PasswordHasher.verifyPassword("StrongPass99", reg.account.passwordSalt, reg.account.passwordHash))

        // Wrong password fails
        assertTrue(container.authRepository.loginPlayerAccount("layla@example.com", "WrongPw").isFailure)

        // Login with phone succeeds
        val ses = container.authRepository.loginPlayerAccount("+963911223344", "StrongPass99").getOrThrow()
        assertFalse(ses.isAdminSession)

        // Update profile
        val updated = container.userRepository.updateProfile(
            userId = reg.account.id,
            displayNameAr = "ليلى المحترفة",
            displayNameEn = "Layla Pro",
            email = "layla@example.com",
            phone = "+963911223344",
            favoriteGame = GameId.TANK_BATTLE,
            avatarMediaId = ""
        ).getOrThrow()
        assertEquals(GameId.TANK_BATTLE, updated.favoriteGame)

        // Password recovery using recovery key
        container.authRepository.recoverPasswordWithKey("LaylaPro", reg.recoveryKeyPlaintext, "ResetPass2026").getOrThrow()
        assertTrue(container.authRepository.loginPlayerAccount("layla@example.com", "ResetPass2026").isSuccess)

        // Revoke session
        container.authRepository.revokeSession(ses.id).getOrThrow()
        val sessions = container.authRepository.allSessions.first()
        assertTrue(sessions.first { it.id == ses.id }.revoked)
    }

    @Test
    fun `referral system rewards referrer and invitee and blocks self-referral and duplicate redemption`() = runBlocking {
        val inviter = container.authRepository.registerPlayerAccount(
            username = "InviterOne",
            email = "inviter1@example.com",
            phone = "",
            password = "Password123",
            referralCodeInput = null
        ).getOrThrow().account

        val invitee = container.authRepository.registerPlayerAccount(
            username = "InviteeTwo",
            email = "invitee2@example.com",
            phone = "",
            password = "Password123",
            referralCodeInput = null
        ).getOrThrow().account

        // Self-referral must fail and log BLOCKED_ABUSE
        val selfRes = container.referralRepository.redeemReferralCode(inviter.id, inviter.referralCode)
        assertTrue(selfRes.isFailure)

        // Valid referral succeeds
        val okRes = container.referralRepository.redeemReferralCode(invitee.id, inviter.referralCode).getOrThrow()
        assertEquals(ReferralStatus.COMPLETED, okRes.status)
        assertTrue(okRes.referrerReward > 0)
        assertTrue(okRes.inviteeReward > 0)

        // Duplicate redemption by same user must fail
        val dupRes = container.referralRepository.redeemReferralCode(invitee.id, inviter.referralCode)
        assertTrue(dupRes.isFailure)
    }

    @Test
    fun `wallet tracks categorized balances, enforces package limits, and blocks withdrawals and P2P transfers`() = runBlocking {
        val reg = container.authRepository.registerPlayerAccount(
            username = "WalletTester",
            email = "wallet@example.com",
            phone = "",
            password = "Password123",
            referralCodeInput = null
        ).getOrThrow().account

        val pkg = PointPackage(
            id = "pkg_test_limit",
            points = 400,
            bonusPoints = 50,
            priceLabelAr = "اختبار",
            priceLabelEn = "Test",
            enabled = true,
            titleAr = "باقة محدودة",
            titleEn = "Limited Pack",
            isLimitedTime = true,
            purchaseLimitPerUser = 1
        )
        val superSes = container.authRepository.authenticateAdminPortal("superadmin@1v1club.local", "1v1@SuperAdmin", AdminRole.SUPER_ADMIN).getOrThrow()
        container.walletRepository.upsertPackage(superSes.token, pkg).getOrThrow()

        val tx = container.walletRepository.simulateTestPackagePurchase(reg.id, pkg).getOrThrow()
        assertEquals(PointCategory.PURCHASED, tx.pointCategory)
        assertEquals(450, tx.amount)

        // Limit of 1 per user prevents second buy
        val secondBuy = container.walletRepository.simulateTestPackagePurchase(reg.id, pkg)
        assertTrue(secondBuy.isFailure)

        // Withdrawals & P2P transfers strictly blocked
        assertTrue(container.walletRepository.attemptWithdrawToCash(reg.id, 100).isFailure)
        assertTrue(container.walletRepository.attemptTransferBetweenUsers(reg.id, defaultPlayer.id, 50).isFailure)
    }

    @Test
    fun `luck probability engine enforces strict 100 percent sum and records audited SecureRandom draws`() = runBlocking {
        val invalid90 = listOf(
            LuckPrizeTier("t1", GameId.SPIN_WHEEL, "A", "A", 10, 50),
            LuckPrizeTier("t2", GameId.SPIN_WHEEL, "B", "B", 20, 40)
        )
        assertTrue(LuckProbabilityEngine.validateProbabilities(invalid90).isFailure)

        val invalid110 = listOf(
            LuckPrizeTier("t1", GameId.SPIN_WHEEL, "A", "A", 10, 60),
            LuckPrizeTier("t2", GameId.SPIN_WHEEL, "B", "B", 20, 50)
        )
        assertTrue(LuckProbabilityEngine.validateProbabilities(invalid110).isFailure)

        val superSes = container.authRepository.authenticateAdminPortal("superadmin@1v1club.local", "1v1@SuperAdmin", AdminRole.SUPER_ADMIN).getOrThrow()
        val valid100 = listOf(
            LuckPrizeTier("t1", GameId.SPIN_WHEEL, "جائزة 10", "Prize 10", 10, 70),
            LuckPrizeTier("t2", GameId.SPIN_WHEEL, "جائزة 100", "Prize 100", 100, 30)
        )
        assertTrue(container.luckRepository.replaceLuckPrizeTiers(superSes.token, GameId.SPIN_WHEEL, valid100).isSuccess)

        val draw = container.luckRepository.executeLuckDraw(defaultPlayer.id, GameId.SPIN_WHEEL, "اختبار", "Test").getOrThrow()
        assertTrue(draw.prizePoints in setOf(10, 100))
        assertTrue(draw.outcomeDigest.isNotBlank())
    }

    @Test
    fun `admin RBAC blocks normal players, restricts manager from security, and allows super admin full control`() = runBlocking {
        // Normal player must be blocked from Admin Portal
        val playerEscalation = container.authRepository.authenticateAdminPortal(defaultPlayer.email, "TestPassword123", AdminRole.ADMIN)
        assertTrue(playerEscalation.isFailure)
        assertTrue(playerEscalation.exceptionOrNull() is SecurityException)

        // Normal user token or empty token cannot mutate games or economy
        val nonAdminGameEdit = container.gameCatalogRepository.updateGameConfig(
            "invalid_token",
            container.gameCatalogRepository.games.first().first()
        )
        assertTrue(nonAdminGameEdit.isFailure)
        assertTrue(nonAdminGameEdit.exceptionOrNull() is SecurityException)

        // Manager can edit CMS & Promos, but CANNOT edit Security/Roles or Economy
        val managerSes = container.authRepository.authenticateAdminPortal("manager@1v1club.local", "1v1@ManagerCms", AdminRole.MANAGER).getOrThrow()
        val cmsRes = container.cmsRepository.upsertCmsSection(
            managerSes.token,
            CmsSection("cms_custom_test", CmsSectionType.ANNOUNCEMENT_CARD, "اختبار", "Test Banner", "وصف", "Desc", "star", true, 9)
        )
        assertTrue(cmsRes.isSuccess)
        val econBlocked = container.adminRepository.updateEconomyConfig(managerSes.token, EconomyConfig())
        assertTrue(econBlocked.isFailure)
        assertTrue(econBlocked.exceptionOrNull() is SecurityException)

        // SuperAdmin succeeds on independent game config & JSON backup export & security events logged
        val superSes = container.authRepository.authenticateAdminPortal("superadmin@1v1club.local", "1v1@SuperAdmin", AdminRole.SUPER_ADMIN).getOrThrow()
        val brain = container.gameCatalogRepository.games.first().first { it.id == GameId.BRAIN_DUEL }
        val tankBefore = container.gameCatalogRepository.games.first().first { it.id == GameId.TANK_BATTLE }
        container.gameCatalogRepository.updateGameConfig(superSes.token, brain.copy(entryFeeDemo = 175, roundsCount = 12)).getOrThrow()

        val gamesAfter = container.gameCatalogRepository.games.first()
        assertEquals(175, gamesAfter.first { it.id == GameId.BRAIN_DUEL }.entryFeeDemo)
        assertEquals(tankBefore.entryFeeDemo, gamesAfter.first { it.id == GameId.TANK_BATTLE }.entryFeeDemo)

        val backup = container.adminRepository.exportBackupJson(superSes.token).getOrThrow()
        assertTrue(backup.contains("\"accounts\":"))
        assertTrue(backup.contains("\"transactions\":"))
        assertTrue(backup.contains("\"auditLogs\":"))

        val events = container.adminRepository.securityEvents.first()
        assertTrue(events.any { it.eventType == "PLAYER_ESCALATION_BLOCKED" || it.eventType == "UNAUTHORIZED_ADMIN_ACCESS" })
    }
}
