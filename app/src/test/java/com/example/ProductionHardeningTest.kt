package com.example

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.LocalWalletRepository
import com.example.domain.economy.CompetitionEconomy
import com.example.domain.model.*
import com.example.domain.security.AdminPermission
import com.example.domain.security.AdminPermissionMatrix
import com.example.i18n.AppLanguage
import com.example.ui.ClubUiState
import com.example.ui.screens.CallScreen
import com.example.ui.theme.OneVOneClubTheme
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp")
class ProductionHardeningTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var container: AppContainer
    private lateinit var player: PlayerAccount

    @Before
    fun setUp() {
        val app = ApplicationProvider.getApplicationContext<OneVOneApplication>()
        container = app.container
        runBlocking {
            TestFixtures.ensureTestAdmins(container)
            player = TestFixtures.ensureTestPlayer(container)
        }
    }

    @Test
    fun `LocalWalletRepository blocks simulated package purchases when release guard is active and rejects non-positive Sham Cash amounts`() = runBlocking {
        val repo = container.walletRepository as LocalWalletRepository
        val pkg = PointPackage(
            id = "pkg_release_guard",
            points = 500,
            bonusPoints = 50,
            priceLabelAr = "اختبار",
            priceLabelEn = "Test",
            enabled = true
        )
        try {
            repo.allowSimulatedCheckoutOverrideForTest = false
            val blocked = repo.simulateTestPackagePurchase(player.id, pkg)
            assertTrue("Release guard must block simulated purchases", blocked.isFailure)
            assertTrue(blocked.exceptionOrNull() is SecurityException)

            repo.allowSimulatedCheckoutOverrideForTest = true
            val allowed = repo.simulateTestPackagePurchase(player.id, pkg)
            assertTrue("Debug mode allows QA simulated purchases", allowed.isSuccess)
        } finally {
            repo.allowSimulatedCheckoutOverrideForTest = null
        }

        val badZero = repo.submitShamCashVerification(0, "RECEIPT-001")
        assertTrue(badZero.isFailure)
        val badNegative = repo.submitShamCashVerification(-250, "RECEIPT-002")
        assertTrue(badNegative.isFailure)

        val validSham = repo.submitShamCashVerification(1500, "SHAM-REC-778899").getOrThrow()
        assertEquals(TxType.SHAM_CASH_REQUEST, validSham.type)
        assertEquals(TxStatus.PENDING_REVIEW, validSham.status)
        assertEquals(1500, validSham.amount)
    }

    @Test
    fun `CompetitionEconomy computes asymmetric Elo deltas for real opponent ratings and 25-75 payout invariant`() {
        val payout = CompetitionEconomy.calculateMatchPayout(entryFeePerPlayer = 150)
        assertEquals(300, payout.totalPool)
        assertEquals(75, payout.platformCommission)
        assertEquals(225, payout.winnerReward)
        assertEquals(payout.totalPool, payout.platformCommission + payout.winnerReward)

        val beatStronger = CompetitionEconomy.calculateEloDelta(playerRating = 1200, opponentRating = 1600, score = 1.0)
        val beatEqual = CompetitionEconomy.calculateEloDelta(playerRating = 1200, opponentRating = 1200, score = 1.0)
        assertTrue("Beating a 1600 opponent must award more Elo than beating 1200", beatStronger > beatEqual)
        assertTrue(beatEqual > 0)
    }

    @Test
    fun `CallSignalingConfig validates TURN, partial credentials, STUN fallback, and Firestore readiness`() {
        assertFalse(CallSignalingConfig.hasTurnRelay("", "", ""))
        assertTrue(CallSignalingConfig.isTurnPartiallyConfigured("turn:global.relay.metered.ca:80", "userOnly", ""))
        assertFalse(CallSignalingConfig.isTurnPartiallyConfigured("", "", ""))

        assertTrue(CallSignalingConfig.hasTurnRelay("turn:global.relay.metered.ca:80", "u1", "p1"))
        val specs = CallSignalingConfig.buildIceServerSpecs("turn:global.relay.metered.ca:80", "u1", "p1")
        assertTrue(specs.any { it.urls.any { u -> u.startsWith("stun:") } })
        assertTrue(specs.any { it.urls.any { u -> u.startsWith("turn:") || u.startsWith("turns:") } && it.username == "u1" })

        assertFalse(CallSignalingConfig.isFirestoreSignalingReady(false, "uid_1"))
        assertFalse(CallSignalingConfig.isFirestoreSignalingReady(true, null))
        assertTrue(CallSignalingConfig.isFirestoreSignalingReady(true, "uid_1"))
    }

    @Test
    fun `AdminPermissionMatrix reserves MANAGE_SECURITY exclusively for Primary Super Admin`() {
        val delegated = setOf(
            AdminPermission.VIEW_OVERVIEW,
            AdminPermission.MANAGE_USERS,
            AdminPermission.MANAGE_SECURITY
        )
        val csv = AdminPermissionMatrix.serializePermissions(delegated)
        val roundtrip = AdminPermissionMatrix.deserializePermissions(csv)!!
        assertTrue(AdminPermission.MANAGE_USERS in roundtrip)
        assertFalse(AdminPermission.MANAGE_SECURITY in roundtrip)

        val nonPrimarySuper = player.copy(
            adminRole = AdminRole.SUPER_ADMIN,
            isPrimarySuperAdmin = false,
            customPermissions = delegated
        )
        assertFalse(AdminPermission.MANAGE_SECURITY in AdminPermissionMatrix.effectivePermissions(nonPrimarySuper))

        val primarySuper = player.copy(
            adminRole = AdminRole.SUPER_ADMIN,
            isPrimarySuperAdmin = true
        )
        assertTrue(AdminPermission.MANAGE_SECURITY in AdminPermissionMatrix.effectivePermissions(primarySuper))
    }

    @Test
    fun `CallScreen passes explicit durationSec parameter to onLogCallRecord when signaling unavailable`() {
        var loggedStatus: CallStatus? = null
        var loggedDuration: Int = -1

        composeRule.setContent {
            OneVOneClubTheme(language = AppLanguage.EN) {
                CallScreen(
                    peerId = "peer_99",
                    peerName = "Opponent",
                    direction = CallDirection.INCOMING,
                    state = ClubUiState(language = AppLanguage.EN, currentUser = player),
                    isFirebaseAvailable = false,
                    onLogCallRecord = { _, _, _, status, durationSec, _ ->
                        loggedStatus = status
                        loggedDuration = durationSec
                    },
                    onBack = {}
                )
            }
        }

        composeRule.waitForIdle()
        assertNull("Unaccepted ringing incoming call should not auto-fail on mount", loggedStatus)
        assertEquals(-1, loggedDuration)
    }
}
