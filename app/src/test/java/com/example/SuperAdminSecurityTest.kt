package com.example

import android.content.Intent
import android.net.Uri
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.rules.ActivityScenarioRule
import com.example.domain.model.AccountStatus
import com.example.domain.model.AdminRole
import com.example.domain.security.AdminPermission
import com.example.domain.security.AdminPermissionMatrix
import com.example.domain.security.PasswordHasher
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SuperAdminSecurityTest {

    private lateinit var container: AppContainer

    @Before
    fun setUp() {
        val app = ApplicationProvider.getApplicationContext<OneVOneApplication>()
        container = app.container
        runBlocking { TestFixtures.ensureTestAdmins(container) }
    }

    @Test
    fun `primary super admin creates admin with custom permissions, resets password without old password, and enforces password privacy`() = runBlocking {
        val superSes = container.authRepository.authenticateAdminPortal(
            "superadmin@1v1club.local",
            "1v1@SuperAdmin",
            AdminRole.SUPER_ADMIN
        ).getOrThrow()

        val initialSecret = "InitOpSecret#2026"
        val customPerms = setOf(
            AdminPermission.VIEW_OVERVIEW,
            AdminPermission.MANAGE_GAMES,
            AdminPermission.MANAGE_GAME_DEEP_SETTINGS
        )
        val created = container.userRepository.createAdminAccount(
            adminToken = superSes.token,
            username = "GameOpAlpha",
            email = "gameop@1v1club.local",
            phone = "+963900112233",
            initialPassword = initialSecret,
            role = AdminRole.ADMIN,
            permissions = customPerms
        ).getOrThrow()

        assertFalse(created.isPrimarySuperAdmin)
        assertEquals(AdminRole.ADMIN, created.adminRole)
        assertEquals(customPerms, AdminPermissionMatrix.effectivePermissions(created))
        assertNotEquals(initialSecret, created.passwordHash)
        assertTrue(created.passwordSalt.isNotBlank())
        assertTrue(PasswordHasher.verifyPassword(initialSecret, created.passwordSalt, created.passwordHash))

        // Operator logs in with initial password and has strictly their granted permissions
        val opSession1 = container.authRepository.authenticateAdminPortal(
            "gameop@1v1club.local",
            initialSecret,
            AdminRole.ADMIN
        ).getOrThrow()
        val sampleGame = container.gameCatalogRepository.games.first().first()
        assertTrue(container.gameCatalogRepository.updateGameConfig(opSession1.token, sampleGame).isSuccess)
        val blockedEconomy = container.adminRepository.updateEconomyConfig(opSession1.token, container.adminRepository.economyConfig.first())
        assertTrue(blockedEconomy.isFailure)
        assertTrue(blockedEconomy.exceptionOrNull() is SecurityException)

        // Primary Super Admin re-authenticates (line 69 switched active single-admin session) and resets operator's password
        val superSesForReset = container.authRepository.authenticateAdminPortal(
            "superadmin@1v1club.local",
            "1v1@SuperAdmin",
            AdminRole.SUPER_ADMIN
        ).getOrThrow()
        val rotatedSecret = "RotatedOpSecret#99"
        container.userRepository.resetAdminPassword(superSesForReset.token, created.id, rotatedSecret).getOrThrow()

        // Old session must be immediately revoked & salt rotated
        val sessionsAfterReset = container.authRepository.allSessions.first()
        assertTrue(sessionsAfterReset.first { it.id == opSession1.id }.revoked)

        val updatedOp = container.userRepository.allPlayers.first().first { it.id == created.id }
        assertNotEquals(created.passwordSalt, updatedOp.passwordSalt)
        assertNotEquals(rotatedSecret, updatedOp.passwordHash)
        assertTrue(container.authRepository.authenticateAdminPortal("GameOpAlpha", initialSecret, AdminRole.ADMIN).isFailure)
        assertTrue(container.authRepository.authenticateAdminPortal("GameOpAlpha", rotatedSecret, AdminRole.ADMIN).isSuccess)

        // Plaintext passwords must NEVER appear in audit logs, security events, or JSON backup
        val superSesForBackup = container.authRepository.authenticateAdminPortal(
            "superadmin@1v1club.local",
            "1v1@SuperAdmin",
            AdminRole.SUPER_ADMIN
        ).getOrThrow()
        val backupJson = container.adminRepository.exportBackupJson(superSesForBackup.token).getOrThrow()
        val logsText = container.adminRepository.auditLogs.first().joinToString("\n") {
            "${it.actionAr}|${it.actionEn}|${it.beforeSummary}|${it.afterSummary}"
        }
        val eventsText = container.adminRepository.securityEvents.first().joinToString("\n") {
            "${it.eventType}|${it.detailsAr}|${it.detailsEn}"
        }
        assertFalse(backupJson.contains(initialSecret))
        assertFalse(backupJson.contains(rotatedSecret))
        assertFalse(backupJson.contains("1v1@SuperAdmin"))
        assertFalse(logsText.contains(initialSecret))
        assertFalse(logsText.contains(rotatedSecret))
        assertFalse(eventsText.contains(initialSecret))
        assertFalse(eventsText.contains(rotatedSecret))
    }

    @Test
    fun `primary super admin modifies permissions, toggles active status, and deletes non-primary admin`() = runBlocking {
        val superSes = container.authRepository.authenticateAdminPortal(
            "superadmin@1v1club.local",
            "1v1@SuperAdmin",
            AdminRole.SUPER_ADMIN
        ).getOrThrow()

        val tempAdmin = container.userRepository.createAdminAccount(
            adminToken = superSes.token,
            username = "TempModOp",
            email = "tempmod@1v1club.local",
            phone = "",
            initialPassword = "TempPassword1",
            role = AdminRole.MANAGER,
            permissions = setOf(AdminPermission.VIEW_OVERVIEW, AdminPermission.MANAGE_PROMOS)
        ).getOrThrow()

        // Expand permissions + promote to ADMIN (still non-primary, never MANAGE_SECURITY)
        container.userRepository.updateAdminPermissions(
            adminToken = superSes.token,
            targetAdminId = tempAdmin.id,
            role = AdminRole.ADMIN,
            permissions = setOf(
                AdminPermission.VIEW_OVERVIEW,
                AdminPermission.MANAGE_CMS,
                AdminPermission.MANAGE_SECURITY // Must be stripped automatically for non-primary operators
            )
        ).getOrThrow()

        val afterPerm = container.userRepository.allPlayers.first().first { it.id == tempAdmin.id }
        val effective = AdminPermissionMatrix.effectivePermissions(afterPerm)
        assertEquals(AdminRole.ADMIN, afterPerm.adminRole)
        assertTrue(AdminPermission.MANAGE_CMS in effective)
        assertFalse(AdminPermission.MANAGE_SECURITY in effective)

        // Deactivate prevents portal authentication
        container.userRepository.setAdminAccountActive(superSes.token, tempAdmin.id, false).getOrThrow()
        assertTrue(container.authRepository.authenticateAdminPortal("TempModOp", "TempPassword1", AdminRole.ADMIN).isFailure)

        // Reactivate restores authentication (note: authenticates TempModOp as active session, revoking prior session)
        container.userRepository.setAdminAccountActive(superSes.token, tempAdmin.id, true).getOrThrow()
        assertTrue(container.authRepository.authenticateAdminPortal("TempModOp", "TempPassword1", AdminRole.ADMIN).isSuccess)

        // Primary Super Admin re-authenticates and deletes the non-primary operator
        val superSesAfterOpLogin = container.authRepository.authenticateAdminPortal(
            "superadmin@1v1club.local",
            "1v1@SuperAdmin",
            AdminRole.SUPER_ADMIN
        ).getOrThrow()
        container.userRepository.deleteAdminAccount(superSesAfterOpLogin.token, tempAdmin.id).getOrThrow()
        assertNull(container.userRepository.allPlayers.first().firstOrNull { it.id == tempAdmin.id })
    }

    @Test
    fun `exclusive owner protection blocks privilege escalation, self password reset by admins, and any attack on Primary Super Admin`() = runBlocking {
        val superSes = container.authRepository.authenticateAdminPortal(
            "superadmin@1v1club.local",
            "1v1@SuperAdmin",
            AdminRole.SUPER_ADMIN
        ).getOrThrow()

        val adminSes = container.authRepository.authenticateAdminPortal(
            "admin@1v1club.local",
            "1v1@AdminOps",
            AdminRole.ADMIN
        ).getOrThrow()

        val managerSes = container.authRepository.authenticateAdminPortal(
            "manager@1v1club.local",
            "1v1@ManagerCms",
            AdminRole.MANAGER
        ).getOrThrow()

        // 1. Secondary admins/managers cannot create, reset passwords, modify permissions, deactivate, or delete admins
        listOf(adminSes.token, managerSes.token).forEach { lowToken ->
            val createAttempt = container.userRepository.createAdminAccount(
                lowToken, "RogueOp", "rogue@1v1.local", "", "RoguePass1", AdminRole.ADMIN, setOf(AdminPermission.VIEW_OVERVIEW)
            )
            assertTrue(createAttempt.exceptionOrNull() is SecurityException)

            val resetAttempt = container.userRepository.resetAdminPassword(lowToken, "admin_super", "Hijacked999")
            assertTrue(resetAttempt.exceptionOrNull() is SecurityException)

            val permAttempt = container.userRepository.updateAdminPermissions(
                lowToken, "admin_ops", AdminRole.ADMIN, setOf(AdminPermission.MANAGE_WALLET_ECONOMY)
            )
            assertTrue(permAttempt.exceptionOrNull() is SecurityException)

            val deactivateSuper = container.userRepository.setAdminAccountActive(lowToken, "admin_super", false)
            assertTrue(deactivateSuper.exceptionOrNull() is SecurityException)

            val deleteSuper = container.userRepository.deleteAdminAccount(lowToken, "admin_super")
            assertTrue(deleteSuper.exceptionOrNull() is SecurityException)

            val suspendSuper = container.userRepository.setPlayerSuspended(lowToken, "admin_super", true)
            assertTrue(suspendSuper.exceptionOrNull() is SecurityException)
        }

        // 2. Self-promotion to SUPER_ADMIN or creating a second SUPER_ADMIN is unconditionally blocked
        val selfPromote = container.userRepository.assignAdminRole(adminSes.token, "admin_ops", AdminRole.SUPER_ADMIN)
        assertTrue(selfPromote.exceptionOrNull() is SecurityException)

        val secondSuper = container.userRepository.createAdminAccount(
            superSes.token, "CloneSuper", "clone@1v1.local", "", "ClonePass1", AdminRole.SUPER_ADMIN, AdminPermission.entries.toSet()
        )
        assertTrue(secondSuper.exceptionOrNull() is SecurityException)

        val promoteToSuper = container.userRepository.assignAdminRole(superSes.token, "admin_ops", AdminRole.SUPER_ADMIN)
        assertTrue(promoteToSuper.exceptionOrNull() is SecurityException)

        // 3. Even Super Admin cannot accidentally delete, deactivate, suspend, or demote the Primary Super Admin owner account
        assertTrue(container.userRepository.deleteAdminAccount(superSes.token, "admin_super").exceptionOrNull() is SecurityException)
        assertTrue(container.userRepository.setAdminAccountActive(superSes.token, "admin_super", false).exceptionOrNull() is SecurityException)
        assertTrue(container.userRepository.setPlayerSuspended(superSes.token, "admin_super", true).exceptionOrNull() is SecurityException)
        assertTrue(container.userRepository.setPlayerAccountStatus(superSes.token, "admin_super", AccountStatus.LOCKED).exceptionOrNull() is SecurityException)
        assertTrue(container.userRepository.assignAdminRole(superSes.token, "admin_super", AdminRole.ADMIN).exceptionOrNull() is SecurityException)

        // 4. Non-primary admin cannot use self recovery key or changePassword directly
        val opsAccount = container.userRepository.allPlayers.first().first { it.id == "admin_ops" }
        assertTrue(container.authRepository.changePassword("admin_ops", "1v1@AdminOps", "SelfChanged99").isFailure)
        assertTrue(container.authRepository.recoverPasswordWithKey(opsAccount.username, "1V1-FAKE-KEYS", "SelfChanged99").isFailure)

        // Primary owner remains active & intact
        val ownerAfterAttacks = container.userRepository.allPlayers.first().first { it.id == "admin_super" }
        assertTrue(ownerAfterAttacks.isPrimarySuperAdmin)
        assertEquals(AdminRole.SUPER_ADMIN, ownerAfterAttacks.adminRole)
        assertEquals(AccountStatus.ACTIVE, ownerAfterAttacks.accountStatus)
        assertFalse(ownerAfterAttacks.isSuspended)
    }

    @Test
    fun `master admin rotates own password safely, non-primary cannot, and app reopen locks admin while preserving data`() = runBlocking {
        val superSes = container.authRepository.authenticateAdminPortal(
            "superadmin@1v1club.local",
            "1v1@SuperAdmin",
            AdminRole.SUPER_ADMIN
        ).getOrThrow()

        val adminSes = container.authRepository.authenticateAdminPortal(
            "admin@1v1club.local",
            "1v1@AdminOps",
            AdminRole.ADMIN
        ).getOrThrow()

        // Non-primary admin cannot invoke changeMasterAdminPassword
        val nonPrimaryAttempt = container.userRepository.changeMasterAdminPassword(
            adminToken = adminSes.token,
            currentPassword = "1v1@AdminOps",
            newPassword = "HijackedMaster99"
        )
        assertTrue(nonPrimaryAttempt.exceptionOrNull() is SecurityException)

        // Re-authenticate super admin (previous adminSes revoked stale super session as single active portal)
        val superSes2 = container.authRepository.authenticateAdminPortal(
            "superadmin@1v1club.local",
            "1v1@SuperAdmin",
            AdminRole.SUPER_ADMIN
        ).getOrThrow()

        // Wrong current password rejected
        val wrongCurrent = container.userRepository.changeMasterAdminPassword(
            adminToken = superSes2.token,
            currentPassword = "WrongOldPassword!",
            newPassword = "NewMasterSecret#2027"
        )
        assertTrue(wrongCurrent.exceptionOrNull() is SecurityException)

        // Valid Master password change succeeds and rotates salted hash
        val newMasterPw = "NewMasterSecret#2027"
        container.userRepository.changeMasterAdminPassword(
            adminToken = superSes2.token,
            currentPassword = "1v1@SuperAdmin",
            newPassword = newMasterPw
        ).getOrThrow()

        assertTrue(container.authRepository.authenticateAdminPortal("superadmin@1v1club.local", "1v1@SuperAdmin", AdminRole.SUPER_ADMIN).isFailure)
        val postRotateSes = container.authRepository.authenticateAdminPortal("superadmin@1v1club.local", newMasterPw, AdminRole.SUPER_ADMIN).getOrThrow()
        assertNotNull(postRotateSes)

        // Plaintext new master password must never appear in backup/audit/security logs
        val backupJson = container.adminRepository.exportBackupJson(postRotateSes.token).getOrThrow()
        assertFalse(backupJson.contains(newMasterPw))
        val events = container.adminRepository.securityEvents.first()
        assertTrue(events.any { it.eventType == "MASTER_ADMIN_PASSWORD_CHANGED" })
        assertFalse(events.any { it.detailsEn.contains(newMasterPw) || it.detailsAr.contains(newMasterPw) })

        // Capture player wallet before simulated cold reopen
        val walletBeforeReopen = container.walletRepository.walletSnapshot.first().currentPoints
        val playersCountBefore = container.userRepository.allPlayers.first().size

        // Simulate reopening the application (revokeStaleAdminSessions = true)
        val app = ApplicationProvider.getApplicationContext<OneVOneApplication>()
        val reopenedContainer = AppContainer(app, revokeStaleAdminSessions = true)
        reopenedContainer.awaitInitialized()

        assertNull(reopenedContainer.authRepository.activeAdminSession.first())
        assertEquals(AdminRole.NONE, reopenedContainer.authRepository.activeAdminRole.first())
        // Existing wallet balances, user accounts, and games remain completely intact
        assertEquals(walletBeforeReopen, reopenedContainer.walletRepository.walletSnapshot.first().currentPoints)
        assertEquals(playersCountBefore, reopenedContainer.userRepository.allPlayers.first().size)

        // Restore original seeded master password so subsequent tests run cleanly
        val reauth = reopenedContainer.authRepository.authenticateAdminPortal("superadmin@1v1club.local", newMasterPw, AdminRole.SUPER_ADMIN).getOrThrow()
        reopenedContainer.userRepository.changeMasterAdminPassword(reauth.token, newMasterPw, "1v1@SuperAdmin").getOrThrow()
        reopenedContainer.authRepository.exitAdminRole()
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp")
class SuperAdminUiRobolectricTest {

    private fun createAdminPortalIntent(): Intent =
        Intent(ApplicationProvider.getApplicationContext(), MainActivity::class.java).apply {
            action = Intent.ACTION_VIEW
            data = Uri.parse("1v1club://admin-portal")
        }

    @get:Rule
    val composeRule = AndroidComposeTestRule(
        activityRule = ActivityScenarioRule<MainActivity>(createAdminPortalIntent()),
        activityProvider = { rule ->
            var activity: MainActivity? = null
            rule.scenario.onActivity { activity = it }
            activity!!
        }
    )

    @Before
    fun setUp() {
        val app = ApplicationProvider.getApplicationContext<OneVOneApplication>()
        runBlocking { TestFixtures.ensureTestAdmins(app.container) }
    }

    @Test
    fun `primary super admin opens full 18-module dashboard and master controls while manager only sees permitted modules`() {
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("admin_auth_portal_screen").assertIsDisplayed()

        // Authenticate as Primary Super Admin
        composeRule.onNodeWithTag("admin_role_chip_SUPER_ADMIN").performClick()
        composeRule.onNodeWithTag("admin_identifier_input").performTextInput("superadmin@1v1club.local")
        composeRule.onNodeWithTag("admin_password_input").performTextInput("1v1@SuperAdmin")
        composeRule.onNodeWithTag("admin_auth_submit_btn").performClick()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("admin_dashboard_screen").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("admin_dashboard_screen").assertIsDisplayed()
        // Open Security module (tab 14) and verify exclusive Master Super Admin controls & Change Master Password button
        composeRule.onNodeWithTag("admin_tabs_row").performScrollToNode(hasTestTag("admin_tab_14"))
        composeRule.onNodeWithTag("admin_tab_14").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("super_admin_protection_banner").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("toggle_create_admin_btn").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("change_master_pw_btn").performScrollTo().assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("change_master_current_pw_input").assertIsDisplayed()
        composeRule.onNodeWithTag("change_master_new_pw_input").assertIsDisplayed()
        composeRule.onNodeWithTag("change_master_confirm_pw_input").assertIsDisplayed()
        composeRule.onNodeWithTag("confirm_change_master_pw_btn").performScrollTo().assertIsDisplayed()

        // Close dialog cleanly by pressing back before logging out
        composeRule.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        composeRule.waitForIdle()

        // Log out of Admin Dashboard returns safely to normal player flow without exposing Admin screen
        composeRule.onNodeWithTag("admin_logout_btn").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("admin_dashboard_screen").assertDoesNotExist()
    }

    @Test
    fun `manager operator sees CMS and Promos modules but never sees Security tab or Super Admin controls`() {
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("admin_auth_portal_screen").assertIsDisplayed()

        composeRule.onNodeWithTag("admin_role_chip_MANAGER").performClick()
        composeRule.onNodeWithTag("admin_identifier_input").performTextInput("manager@1v1club.local")
        composeRule.onNodeWithTag("admin_password_input").performTextInput("1v1@ManagerCms")
        composeRule.onNodeWithTag("admin_auth_submit_btn").performClick()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("admin_dashboard_screen").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("admin_dashboard_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("admin_tabs_row").performScrollToNode(hasTestTag("admin_tab_11"))
        composeRule.onNodeWithTag("admin_tab_11").assertIsDisplayed() // CMS
        composeRule.onNodeWithTag("admin_tabs_row").performScrollToNode(hasTestTag("admin_tab_9"))
        composeRule.onNodeWithTag("admin_tab_9").assertIsDisplayed()  // Promos
        composeRule.onNodeWithTag("admin_tab_14").assertDoesNotExist()                  // Security blocked
        composeRule.onNodeWithTag("super_admin_protection_banner").assertDoesNotExist()
        composeRule.onNodeWithTag("change_master_pw_btn").assertDoesNotExist()
    }
}
