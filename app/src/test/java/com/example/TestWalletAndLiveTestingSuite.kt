package com.example

import androidx.test.core.app.ApplicationProvider
import com.example.domain.economy.CompetitionEconomy
import com.example.domain.economy.SypCurrencyFormatter
import com.example.domain.model.*
import com.example.domain.security.AdminPermission
import com.example.domain.security.AdminPermissionMatrix
import com.example.i18n.AppLanguage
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
class TestWalletAndLiveTestingSuite {

    private lateinit var container: AppContainer

    @Before
    fun setUp() {
        val app = ApplicationProvider.getApplicationContext<OneVOneApplication>()
        container = app.container
        runBlocking {
            TestFixtures.ensureTestAdmins(container)
            TestFixtures.ensureTestPlayer(container)
        }
    }

    private suspend fun walletFor(userId: String): WalletSnapshot =
        container.database.walletDao().getWalletByUserIdOnce(userId)?.toDomain()
            ?: WalletSnapshot(0, 0, 0, 0, 0, 0, userId)

    @Test
    fun `TEST currency formatter labels Syrian Pounds as TEST in both Arabic and English`() {
        assertEquals("1,500 ل.س (تجريبي)", SypCurrencyFormatter.formatTestSyp(1500, AppLanguage.AR))
        assertEquals("SYP 1,500 (TEST)", SypCurrencyFormatter.formatTestSyp(1500, AppLanguage.EN))
        assertEquals("+250 ل.س (تجريبي)", SypCurrencyFormatter.formatSignedTestSyp(250, AppLanguage.AR))
        assertEquals("-SYP 250 (TEST)", SypCurrencyFormatter.formatSignedTestSyp(-250, AppLanguage.EN))
        // Preserve canonical non-TEST formatter contract
        assertEquals("7,770 ل.س", SypCurrencyFormatter.formatSyp(7770, AppLanguage.AR))
        assertEquals("SYP 7,770", SypCurrencyFormatter.formatSyp(7770, AppLanguage.EN))
        // New CLUB POINTS (SANDBOX) formatter contract
        assertEquals("1,500 نقطة نادي (اختباري)", SypCurrencyFormatter.formatClubPoints(1500, AppLanguage.AR))
        assertEquals("1,500 CLUB POINTS (SANDBOX)", SypCurrencyFormatter.formatClubPoints(1500, AppLanguage.EN))
        assertEquals("1,500 نقطة", SypCurrencyFormatter.formatClubPointsCompact(1500, AppLanguage.AR))
        assertEquals("1,500 CP", SypCurrencyFormatter.formatClubPointsCompact(1500, AppLanguage.EN))
        assertEquals("+250 نقطة نادي (اختباري)", SypCurrencyFormatter.formatSignedClubPoints(250, AppLanguage.AR))
        assertEquals("-250 CLUB POINTS (SANDBOX)", SypCurrencyFormatter.formatSignedClubPoints(-250, AppLanguage.EN))
    }

    @Test
    fun `SUPPORT role grants moderation and reports while denying wallet and security mutations`() {
        val perms = AdminPermissionMatrix.permissionsFor(AdminRole.SUPPORT)
        assertTrue(AdminPermission.VIEW_OVERVIEW in perms)
        assertTrue(AdminPermission.MANAGE_CHAT in perms)
        assertTrue(AdminPermission.VIEW_REPORTS in perms)
        assertFalse(AdminPermission.MANAGE_WALLET_ECONOMY in perms)
        assertFalse(AdminPermission.MANAGE_SECURITY in perms)
        assertFalse(AdminPermission.MANAGE_USERS in perms)
    }

    @Test
    fun `admin can credit and deduct player TEST wallet and prevents overdraft`() = runBlocking {
        val player = container.authRepository.registerPlayerAccount(
            username = "TestCreditPlayer",
            email = "testcredit@example.com",
            phone = "",
            password = "Password123",
            referralCodeInput = null
        ).getOrThrow().account

        val initialBalance = walletFor(player.id).currentPoints

        val superSes = container.authRepository.authenticateAdminPortal(
            "superadmin@1v1club.local",
            "1v1@SuperAdmin",
            AdminRole.SUPER_ADMIN
        ).getOrThrow()

        container.walletRepository.adminAdjustBalance(
            adminToken = superSes.token,
            playerId = player.id,
            category = PointCategory.PROMO,
            delta = 1200,
            reasonAr = "شحن رصيد تجريبي",
            reasonEn = "TEST wallet credit"
        ).getOrThrow()

        val afterCredit = walletFor(player.id)
        assertEquals(initialBalance + 1200, afterCredit.currentPoints)
        assertEquals(initialBalance + 1200, afterCredit.availablePoints)
        assertEquals("TEST", afterCredit.walletMode)
        assertFalse(afterCredit.isRealMoney)

        // Partial deduct succeeds
        container.walletRepository.adminAdjustBalance(
            adminToken = superSes.token,
            playerId = player.id,
            category = PointCategory.PROMO,
            delta = -400,
            reasonAr = "خصم تجريبي",
            reasonEn = "TEST wallet deduction"
        ).getOrThrow()

        val afterDeduct = walletFor(player.id)
        assertEquals(initialBalance + 800, afterDeduct.currentPoints)

        // Overdraft deduct must fail and keep balance intact
        val overdraft = container.walletRepository.adminAdjustBalance(
            adminToken = superSes.token,
            playerId = player.id,
            category = PointCategory.PROMO,
            delta = -(initialBalance + 2000),
            reasonAr = "محاولة خصم زائدة",
            reasonEn = "Overdraft test"
        )
        assertTrue(overdraft.isFailure)
        assertEquals(initialBalance + 800, walletFor(player.id).currentPoints)
    }

    @Test
    fun `top-up review workflow approves once, rejects cleanly, and blocks replay`() = runBlocking {
        val player = container.authRepository.registerPlayerAccount(
            username = "TopUpPlayer",
            email = "topupplayer@example.com",
            phone = "",
            password = "Password123",
            referralCodeInput = null
        ).getOrThrow().account

        val initialBalance = walletFor(player.id).currentPoints
        container.authRepository.loginPlayerAccount("topupplayer@example.com", "Password123").getOrThrow()

        val reqApprove = container.walletRepository.submitShamCashVerification(
            amountPoints = 900,
            evidenceNote = "[TEST_TOPUP] ref_approve_01"
        ).getOrThrow()
        assertEquals(TxStatus.PENDING_REVIEW, reqApprove.status)

        val reqReject = container.walletRepository.submitShamCashVerification(
            amountPoints = 500,
            evidenceNote = "[TEST_TOPUP] ref_reject_02"
        ).getOrThrow()

        val superSes = container.authRepository.authenticateAdminPortal(
            "superadmin@1v1club.local",
            "1v1@SuperAdmin",
            AdminRole.SUPER_ADMIN
        ).getOrThrow()

        // Approve first request
        container.walletRepository.reviewShamCashTransaction(superSes.token, reqApprove.id, true).getOrThrow()
        assertEquals(initialBalance + 900, walletFor(player.id).currentPoints)

        // Replay review must fail and never double-credit
        assertTrue(container.walletRepository.reviewShamCashTransaction(superSes.token, reqApprove.id, true).isFailure)
        assertEquals(initialBalance + 900, walletFor(player.id).currentPoints)

        // Reject second request and verify balance remains unchanged
        container.walletRepository.reviewShamCashTransaction(superSes.token, reqReject.id, false).getOrThrow()
        assertEquals(initialBalance + 900, walletFor(player.id).currentPoints)
    }

    @Test
    fun `internal TEST transfer transfers atomically, emits notification, and rejects invalid recipients`() = runBlocking {
        val sender = container.authRepository.registerPlayerAccount(
            username = "SenderTest",
            email = "sender.test@example.com",
            phone = "",
            password = "Password123",
            referralCodeInput = null
        ).getOrThrow().account

        val receiver = container.authRepository.registerPlayerAccount(
            username = "ReceiverTest",
            email = "receiver.test@example.com",
            phone = "",
            password = "Password123",
            referralCodeInput = null
        ).getOrThrow().account

        val suspended = container.authRepository.registerPlayerAccount(
            username = "SuspendedTest",
            email = "suspended.test@example.com",
            phone = "",
            password = "Password123",
            referralCodeInput = null
        ).getOrThrow().account

        val senderInitial = walletFor(sender.id).currentPoints
        val receiverInitial = walletFor(receiver.id).currentPoints

        val superSes = container.authRepository.authenticateAdminPortal(
            "superadmin@1v1club.local",
            "1v1@SuperAdmin",
            AdminRole.SUPER_ADMIN
        ).getOrThrow()

        container.userRepository.setPlayerAccountStatus(superSes.token, suspended.id, AccountStatus.SUSPENDED).getOrThrow()
        container.walletRepository.adminAdjustBalance(superSes.token, sender.id, PointCategory.PROMO, 1000, "رصد", "Seed TEST").getOrThrow()

        // Invalid paths
        assertTrue(container.walletRepository.internalTestTransfer(sender.id, sender.id, 100, "self").isFailure)
        assertTrue(container.walletRepository.internalTestTransfer(sender.id, receiver.id, 0, "zero").isFailure)
        assertTrue(container.walletRepository.internalTestTransfer(sender.id, receiver.id, -50, "neg").isFailure)
        assertTrue(container.walletRepository.internalTestTransfer(sender.id, receiver.id, senderInitial + 5000, "insufficient").isFailure)
        assertTrue(container.walletRepository.internalTestTransfer(sender.id, OFFICIAL_SUPPORT_USER_ID, 50, "support").isFailure)
        assertTrue(container.walletRepository.internalTestTransfer(sender.id, suspended.id, 50, "suspended").isFailure)

        // Valid internal TEST transfer
        val (outTx, inTx) = container.walletRepository.internalTestTransfer(sender.id, receiver.id, 350, "Live match test transfer").getOrThrow()
        assertEquals(TxType.INTERNAL_TEST_TRANSFER_OUT, outTx.type)
        assertEquals(-350, outTx.amount)
        assertEquals(TxType.INTERNAL_TEST_TRANSFER_IN, inTx.type)
        assertEquals(350, inTx.amount)
        assertEquals("TEST", outTx.walletMode)
        assertFalse(inTx.isRealMoney)

        assertEquals(senderInitial + 650, walletFor(sender.id).currentPoints)
        assertEquals(receiverInitial + 350, walletFor(receiver.id).currentPoints)

        // Notification created for recipient
        val notifs = container.messagingRepository.notifications.first()
        assertTrue(notifs.any { it.targetUserId == receiver.id && it.category == NotificationCategory.WALLET_UPDATE && it.referenceId == inTx.id })
    }

    @Test
    fun `real withdrawals are blocked with security log and match settlement respects 0-fee practice and 25-75 ranked split`() = runBlocking {
        val player = container.authRepository.registerPlayerAccount(
            username = "MatchTestUser",
            email = "matchtest@example.com",
            phone = "",
            password = "Password123",
            referralCodeInput = null
        ).getOrThrow().account
        val initialBalance = walletFor(player.id).currentPoints
        container.authRepository.loginPlayerAccount("matchtest@example.com", "Password123").getOrThrow()

        val superSes = container.authRepository.authenticateAdminPortal(
            "superadmin@1v1club.local",
            "1v1@SuperAdmin",
            AdminRole.SUPER_ADMIN
        ).getOrThrow()
        container.walletRepository.adminAdjustBalance(superSes.token, player.id, PointCategory.COMPETITION, 1000, "رصيد", "Seed").getOrThrow()
        val seededBalance = initialBalance + 1000

        // Blocked cash withdrawal records SecurityEvent
        assertTrue(container.walletRepository.attemptWithdrawToCash(player.id, 200).isFailure)
        val events = container.adminRepository.securityEvents.first()
        assertTrue(events.any { it.actorUserId == player.id && it.eventType == "BLOCKED_CASH_WITHDRAWAL" })

        // Practice match spends 0 SYP
        container.walletRepository.recordMatchSettlement(
            txRef = "TX-PRAC-TEST-1",
            gameId = GameId.BRAIN_DUEL,
            mode = GameMode.PRACTICE,
            entryFee = 100,
            won = true,
            draw = false,
            commission = 0,
            winnerReward = 0
        ).getOrThrow()
        assertEquals(seededBalance, walletFor(player.id).currentPoints)

        // Ranked 100 SYP entry -> pool 200 -> 50 commission (25%), 150 winner reward (75%) -> net +50
        val payout = CompetitionEconomy.calculateMatchPayout(100)
        assertEquals(50, payout.platformCommission)
        assertEquals(150, payout.winnerReward)
        container.walletRepository.recordMatchSettlement(
            txRef = "TX-RANK-TEST-1",
            gameId = GameId.BRAIN_DUEL,
            mode = GameMode.RANKED,
            entryFee = 100,
            won = true,
            draw = false,
            commission = payout.platformCommission,
            winnerReward = payout.winnerReward
        ).getOrThrow()
        assertEquals(seededBalance + 50, walletFor(player.id).currentPoints)

        // Duplicate txRef is rejected
        assertTrue(
            container.walletRepository.recordMatchSettlement(
                txRef = "TX-RANK-TEST-1",
                gameId = GameId.BRAIN_DUEL,
                mode = GameMode.RANKED,
                entryFee = 100,
                won = true,
                draw = false,
                commission = payout.platformCommission,
                winnerReward = payout.winnerReward
            ).isFailure
        )
    }
}
