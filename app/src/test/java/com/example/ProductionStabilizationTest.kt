package com.example

import androidx.test.core.app.ApplicationProvider
import com.example.data.local.WalletStateEntity
import com.example.data.remote.PlayerWalletDoc
import com.example.data.remote.UserPublicProfileDoc
import com.example.domain.model.*
import com.example.domain.repository.SendMessageRequest
import com.google.firebase.Timestamp
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Date

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ProductionStabilizationTest {

    private lateinit var app: OneVOneApplication
    private lateinit var container: AppContainer

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        container = app.container
        runBlocking {
            TestFixtures.ensureTestAdmins(container)
        }
    }

    @Test
    fun `fourth and fifth registered human players remain visible in directory, leaderboard, and search without cap`() = runBlocking {
        val accounts = (1..5).map { idx ->
            container.authRepository.registerPlayerAccount(
                username = "ArenaStar$idx",
                email = "arenastar$idx@1v1club.local",
                phone = "",
                password = "Password123!",
                referralCodeInput = null
            ).getOrThrow().account
        }

        val leaderboard = container.rankingRepository.leaderboard.first()
            .filter { !it.isBot && it.id != OFFICIAL_SUPPORT_USER_ID && it.adminRole == AdminRole.NONE }
        val directory = container.userRepository.allPlayers.first()
            .filter { !it.isBot && it.id != OFFICIAL_SUPPORT_USER_ID && it.adminRole == AdminRole.NONE }
        val searchResults = container.messagingRepository.searchPlayers("", accounts.first().id)

        accounts.forEach { player ->
            assertTrue("Leaderboard missing ${player.username}", leaderboard.any { it.id == player.id })
            assertTrue("Directory missing ${player.username}", directory.any { it.id == player.id })
        }
        // Account #1 should discover accounts #2, #3, #4, #5 cleanly without pagination drop
        accounts.drop(1).forEach { peer ->
            assertTrue("Player search missing ${peer.username}", searchResults.any { it.id == peer.id })
        }
    }

    @Test
    fun `wallet normalization preserves 2500 SYP legacy or split balances and prevents false insufficient balance`() = runBlocking {
        // 1. Remote Firestore PlayerWalletDoc where currentPoints=2500 but availablePoints=0 (pre-migration legacy doc)
        val remoteLegacy = PlayerWalletDoc(
            id = "uid_legacy_2500",
            userId = "uid_legacy_2500",
            currentPoints = 2500L,
            availablePoints = 0L,
            reservedPoints = 0L
        )
        assertEquals(2500L, remoteLegacy.effectiveAvailablePoints())
        assertEquals(2500L, remoteLegacy.normalized().availablePoints)
        assertEquals(2500L, remoteLegacy.normalized().currentPoints)

        // 2. When reservedPoints > 0 (active escrow), availablePoints stays exact rather than inflating
        val escrowed = PlayerWalletDoc(
            id = "uid_escrow",
            userId = "uid_escrow",
            currentPoints = 2500L,
            availablePoints = 0L,
            reservedPoints = 2500L
        )
        assertEquals(0L, escrowed.effectiveAvailablePoints())

        // 3. Room WalletStateEntity normalization matches identically
        val roomEntity = WalletStateEntity(
            id = "uid_room_2500",
            userId = "uid_room_2500",
            currentPoints = 2500,
            availablePoints = 0,
            reservedPoints = 0,
            totalEarned = 2500,
            totalSpent = 0,
            platformCommissionPool = 0
        )
        val snapshot = roomEntity.toDomain()
        assertEquals(2500, snapshot.availablePoints)
        assertEquals(2500, snapshot.currentPoints)

        // 4. Registered player credited 2500 SYP via admin adjustment updates both current and available cleanly
        val player = container.authRepository.registerPlayerAccount(
            username = "WalletHero",
            email = "wallet.hero@1v1club.local",
            phone = "",
            password = "Password123!",
            referralCodeInput = null
        ).getOrThrow().account

        val beforeBalance = container.database.walletDao().getWalletByUserIdOnce(player.id)?.toDomain()?.currentPoints ?: 0
        val adminSession = container.authRepository.authenticateAdminPortal("superadmin@1v1club.local", "1v1@SuperAdmin", AdminRole.SUPER_ADMIN).getOrThrow()
        container.walletRepository.adminAdjustBalance(
            adminToken = adminSession.token,
            playerId = player.id,
            category = PointCategory.PURCHASED,
            delta = 2500,
            reasonAr = "شحن تجريبي 2500",
            reasonEn = "Credit 2500 SYP"
        ).getOrThrow()

        val persistedWallet = container.database.walletDao().getWalletByUserIdOnce(player.id)
        assertNotNull(persistedWallet)
        assertEquals(beforeBalance + 2500, persistedWallet!!.toDomain().currentPoints)
        assertEquals(beforeBalance + 2500, persistedWallet.toDomain().availablePoints)
    }

    @Test
    fun `two accounts exchange direct messages and challenge invites with read state and Room persistence`() = runBlocking {
        val p1 = container.authRepository.registerPlayerAccount(
            username = "MsgSenderOne",
            email = "msgsend1@1v1club.local",
            phone = "",
            password = "Password123!",
            referralCodeInput = null
        ).getOrThrow().account
        val p2 = container.authRepository.registerPlayerAccount(
            username = "MsgReceiverTwo",
            email = "msgrecv2@1v1club.local",
            phone = "",
            password = "Password123!",
            referralCodeInput = null
        ).getOrThrow().account

        val conv = container.messagingRepository.getOrCreateDirectConversation(p1.id, p2.id).getOrThrow()
        assertEquals(ConversationType.DIRECT, conv.type)

        val textMsg = container.messagingRepository.sendMessage(
            SendMessageRequest(conv.id, p1.id, MessageType.TEXT, bodyText = "Ready for Ranked Brain Duel?")
        ).getOrThrow()
        val inviteMsg = container.messagingRepository.sendMessage(
            SendMessageRequest(conv.id, p1.id, MessageType.CHALLENGE_INVITE, bodyText = "Join room", gameId = GameId.BRAIN_DUEL, roomCode = "BRN-771")
        ).getOrThrow()

        container.messagingRepository.markConversationRead(conv.id, p2.id)
        container.messagingRepository.toggleReaction(textMsg.id, p2.id, "🏆").getOrThrow()

        val msgs = container.messagingRepository.observeMessages(conv.id).first()
        assertEquals(2, msgs.size)
        val reloadedText = msgs.first { it.id == textMsg.id }
        val reloadedInvite = msgs.first { it.id == inviteMsg.id }
        assertEquals(MessageDeliveryStatus.READ, reloadedText.deliveryStatus)
        assertEquals("🏆", reloadedText.reactions[p2.id])
        assertEquals("BRN-771", reloadedInvite.roomCode)
        assertEquals(GameId.BRAIN_DUEL, reloadedInvite.gameId)
    }

    @Test
    fun `presence heartbeat expires stale connections after 75 seconds while honoring explicit offline`() {
        val now = 1_750_000_000_000L
        val freshOnline = UserPublicProfileDoc(
            id = "u_fresh",
            userId = "u_fresh",
            online = true,
            lastSeenAt = Timestamp(Date(now - 25_000L))
        )
        assertTrue(freshOnline.isEffectivelyOnline(now))

        val staleOnline = UserPublicProfileDoc(
            id = "u_stale",
            userId = "u_stale",
            online = true,
            lastSeenAt = Timestamp(Date(now - UserPublicProfileDoc.PRESENCE_STALE_TIMEOUT_MS - 1_000L))
        )
        assertFalse(staleOnline.isEffectivelyOnline(now))

        val explicitOffline = UserPublicProfileDoc(
            id = "u_offline",
            userId = "u_offline",
            online = false,
            lastSeenAt = Timestamp(Date(now - 2_000L))
        )
        assertFalse(explicitOffline.isEffectivelyOnline(now))
    }

    @Test
    fun `webrtc signaling config keeps legacy external WSS flag off while enabling Firestore signaling when authenticated`() {
        // Preserves Robolectric UiRedesignAndFeaturesTest expectation when Firebase is inactive
        assertFalse(CallSignalingConfig.isConfigured())
        assertFalse(CallSignalingConfig.isFirestoreSignalingReady(isFirebaseAvailable = false, cloudAuthUid = null))
        assertFalse(CallSignalingConfig.isFirestoreSignalingReady(isFirebaseAvailable = true, cloudAuthUid = ""))
        assertTrue(CallSignalingConfig.isFirestoreSignalingReady(isFirebaseAvailable = true, cloudAuthUid = "firebase_uid_123"))
        val expectedBuildConfigTurn =
            CallSignalingConfig.configuredTurnUrls(BuildConfig.TURN_SERVER_URL).any {
                it.startsWith("turn:", ignoreCase = true) || it.startsWith("turns:", ignoreCase = true)
            } &&
                CallSignalingConfig.configuredTurnUsername(BuildConfig.TURN_USERNAME).isNotBlank() &&
                CallSignalingConfig.configuredTurnPassword(BuildConfig.TURN_PASSWORD).isNotBlank()
        assertEquals(expectedBuildConfigTurn, CallSignalingConfig.hasTurnRelay())
        assertFalse(CallSignalingConfig.hasTurnRelay("UNCONFIGURED", "UNCONFIGURED", "UNCONFIGURED"))
        assertEquals(TurnConfigurationState.NOT_CONFIGURED, CallSignalingConfig.turnState("UNCONFIGURED", "UNCONFIGURED", "UNCONFIGURED"))
        assertEquals(TurnConfigurationState.INCOMPLETE, CallSignalingConfig.turnState("turn:global.relay.metered.ca:80", "", ""))
        assertEquals(TurnConfigurationState.CONFIGURED, CallSignalingConfig.turnState("turn:global.relay.metered.ca:80", "u", "p"))
        assertEquals(SignalingTransportState.FIREBASE_UNAVAILABLE, CallSignalingConfig.signalingState(false, "uid_1"))
        assertEquals(SignalingTransportState.SIGN_IN_REQUIRED, CallSignalingConfig.signalingState(true, ""))
        assertEquals(SignalingTransportState.FIRESTORE_READY, CallSignalingConfig.signalingState(true, "uid_1"))
    }

    @Test
    fun `metered turn config rejects incomplete credentials and expands UDP TCP TLS fallback endpoints`() {
        // Default UNCONFIGURED state must report neither active nor partial TURN
        assertFalse(CallSignalingConfig.hasTurnRelay("UNCONFIGURED", "UNCONFIGURED", "UNCONFIGURED"))
        assertFalse(CallSignalingConfig.isTurnPartiallyConfigured("UNCONFIGURED", "UNCONFIGURED", "UNCONFIGURED"))

        // URL without credentials must fail completeness check instead of silently pretending TURN is ready
        assertFalse(CallSignalingConfig.hasTurnRelay("turn:global.relay.metered.ca:80", "", ""))
        assertTrue(CallSignalingConfig.isTurnPartiallyConfigured("turn:global.relay.metered.ca:80", "", ""))

        // Invalid URL scheme rejected even when credentials exist
        assertFalse(CallSignalingConfig.hasTurnRelay("https://1v1club.metered.live", "user1", "pass1"))
        assertTrue(CallSignalingConfig.isTurnPartiallyConfigured("https://1v1club.metered.live", "user1", "pass1"))

        // Multi-URL list + Metered relay expands to UDP, TCP, port 443, and TURNS TLS
        val rawMulti = "turn:global.relay.metered.ca:80, turn:global.relay.metered.ca:443"
        assertTrue(CallSignalingConfig.hasTurnRelay(rawMulti, "metered_user", "metered_pass"))
        assertFalse(CallSignalingConfig.isTurnPartiallyConfigured(rawMulti, "metered_user", "metered_pass"))

        val expanded = CallSignalingConfig.resolvedMeteredTurnUrls("turn:global.relay.metered.ca:80")
        assertEquals(
            listOf(
                "turn:global.relay.metered.ca:80",
                "turn:global.relay.metered.ca:80?transport=tcp",
                "turn:global.relay.metered.ca:443",
                "turns:global.relay.metered.ca:443?transport=tcp"
            ),
            expanded
        )

        val specs = CallSignalingConfig.buildIceServerSpecs("turn:global.relay.metered.ca:80", "u_test", "p_test")
        assertTrue(specs.any { it.urls.contains("stun:stun.relay.metered.ca:80") && it.username.isEmpty() })
        assertTrue(specs.any { it.urls.contains("stun:stun.l.google.com:19302") && it.username.isEmpty() })
        assertTrue(specs.any { it.urls.contains("turns:global.relay.metered.ca:443?transport=tcp") && it.username == "u_test" && it.password == "p_test" })
    }

    @Test
    fun `cloud admin mapping handles ALL_ACCESS, MODERATOR, owner email, and explicit subsets without locking admins out`() {
        val repoCompanion = com.example.data.remote.FirebaseProductionRepository

        // 1. ALL_ACCESS or empty permission lists must map to null CSV so role defaults apply (never emptySet!)
        assertNull(repoCompanion.parseCustomPermissionsCsv(listOf("ALL_ACCESS"), AdminRole.SUPER_ADMIN, isPrimarySuperAdmin = false))
        assertNull(repoCompanion.parseCustomPermissionsCsv(listOf("ALL_ACCESS"), AdminRole.ADMIN, isPrimarySuperAdmin = false))
        assertNull(repoCompanion.parseCustomPermissionsCsv(emptyList(), AdminRole.ADMIN, isPrimarySuperAdmin = false))

        // 2. Explicit custom subset strips MANAGE_SECURITY for non-primary admins while preserving delegated perms
        val subsetCsv = repoCompanion.parseCustomPermissionsCsv(
            listOf("VIEW_OVERVIEW", "MANAGE_USERS", "MANAGE_SECURITY"),
            AdminRole.ADMIN,
            isPrimarySuperAdmin = false
        )
        assertNotNull(subsetCsv)
        val parsed = com.example.domain.security.AdminPermissionMatrix.deserializePermissions(subsetCsv)!!
        assertTrue(com.example.domain.security.AdminPermission.VIEW_OVERVIEW in parsed)
        assertTrue(com.example.domain.security.AdminPermission.MANAGE_USERS in parsed)
        assertFalse(com.example.domain.security.AdminPermission.MANAGE_SECURITY in parsed)

        // 3. MODERATOR in Firestore rules maps cleanly to AdminRole.MANAGER
        assertEquals(AdminRole.MANAGER, repoCompanion.parseAdminRole("MODERATOR"))
        assertEquals(AdminRole.ADMIN, repoCompanion.parseAdminRole("ADMIN"))
        assertEquals(AdminRole.SUPER_ADMIN, repoCompanion.parseAdminRole("SUPER_ADMIN"))
        assertEquals(AdminRole.NONE, repoCompanion.parseAdminRole("UNKNOWN_ROLE"))

        // 4. Bootstrapped owner email check is case-insensitive and trimmed
        assertTrue(repoCompanion.isBootstrappedOwnerEmail("  LIWAHALDOPAL092@gmail.com "))
        assertFalse(repoCompanion.isBootstrappedOwnerEmail("other@gmail.com"))
    }
}
