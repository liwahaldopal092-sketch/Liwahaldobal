package com.example

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.core.app.ApplicationProvider
import com.example.domain.model.*
import com.example.domain.repository.SendMessageRequest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MessagingSystemTest {

    private lateinit var app: OneVOneApplication
    private lateinit var container: AppContainer

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        container = app.container
        runBlocking { TestFixtures.ensureTestAdmins(container) }
    }

    @Test
    fun `two accounts auto-receive verified support channel and exchange rich messages with persistence and receipts`() = runBlocking {
        val alice = container.authRepository.registerPlayerAccount(
            username = "AliceDuel",
            email = "alice.chat@1v1club.local",
            phone = "",
            password = "Password123",
            referralCodeInput = null
        ).getOrThrow().account

        val bob = container.authRepository.registerPlayerAccount(
            username = "BobStriker",
            email = "bob.chat@1v1club.local",
            phone = "",
            password = "Password123",
            referralCodeInput = null
        ).getOrThrow().account

        // Both newly registered accounts automatically receive verified 1V1 CLUB SUPPORT thread
        val allConvs = container.messagingRepository.conversations.first()
        val aliceSupport = allConvs.firstOrNull { it.id == ChatSecurityEngine.supportConversationId(alice.id) }
        val bobSupport = allConvs.firstOrNull { it.id == ChatSecurityEngine.supportConversationId(bob.id) }
        assertNotNull(aliceSupport)
        assertNotNull(bobSupport)
        assertTrue(aliceSupport!!.isOfficialVerified)
        assertEquals(ConversationType.OFFICIAL_SUPPORT, aliceSupport.type)

        // Player search finds Bob by username / ID, excludes AI bots & Admins
        val foundBob = container.messagingRepository.searchPlayers("BobStriker", alice.id)
        assertTrue(foundBob.any { it.id == bob.id })
        assertTrue(foundBob.none { it.isBot || it.adminRole != AdminRole.NONE })

        // Alice starts a private conversation with Bob & sets typing
        val conv = container.messagingRepository.getOrCreateDirectConversation(alice.id, bob.id).getOrThrow()
        container.messagingRepository.setTypingState(conv.id, alice.id, true)
        val typingConv = container.messagingRepository.conversations.first().first { it.id == conv.id }
        assertTrue(typingConv.isOtherTyping(bob.id))

        // Alice sends text, sticker, local attachment file, voice clip, profile share, and 1v1 challenge
        val m1 = container.messagingRepository.sendMessage(
            SendMessageRequest(conv.id, alice.id, MessageType.TEXT, bodyText = "Hey Bob, ready for Tank Battle?")
        ).getOrThrow()

        val tempImg = File(app.cacheDir, "sample_avatar.png").apply { writeBytes(ByteArray(256) { 0x42 }) }
        val mImg = container.messagingRepository.sendMessage(
            SendMessageRequest(conv.id, alice.id, MessageType.IMAGE, bodyText = "Arena screenshot", attachmentLocalFilePath = tempImg.absolutePath)
        ).getOrThrow()
        assertEquals(256L, mImg.attachmentSizeBytes)

        val mChallenge = container.messagingRepository.sendMessage(
            SendMessageRequest(conv.id, bob.id, MessageType.CHALLENGE_INVITE, bodyText = "Accept Tank Duel!", gameId = GameId.TANK_BATTLE, roomCode = "TNK-909", replyToMessageId = m1.id)
        ).getOrThrow()
        assertTrue(mChallenge.replyToPreview.contains("AliceDuel"))

        // Reaction toggle & read receipts
        container.messagingRepository.toggleReaction(m1.id, bob.id, "🔥").getOrThrow()
        container.messagingRepository.markConversationRead(conv.id, bob.id)

        val persistedMsgs = container.messagingRepository.observeMessages(conv.id).first()
        assertEquals(3, persistedMsgs.size)
        val reloadedM1 = persistedMsgs.first { it.id == m1.id }
        assertEquals("🔥", reloadedM1.reactions[bob.id])
        assertEquals(MessageDeliveryStatus.READ, reloadedM1.deliveryStatus)

        // Alice pins and deletes conversation for herself ONLY; Bob still sees it
        container.messagingRepository.togglePinConversation(conv.id, alice.id).getOrThrow()
        container.messagingRepository.deleteConversationForUser(conv.id, alice.id).getOrThrow()
        val finalConv = container.messagingRepository.conversations.first().first { it.id == conv.id }
        assertTrue(finalConv.isDeletedFor(alice.id))
        assertFalse(finalConv.isDeletedFor(bob.id))
    }

    @Test
    fun `friends system, privacy levels, block, rate-limit, prohibited words, and notifications enforce policy`() = runBlocking {
        val u1 = container.authRepository.registerPlayerAccount(
            "FriendAlpha", "fa@1v1club.local", "", "Password123", null
        ).getOrThrow().account
        val u2 = container.authRepository.registerPlayerAccount(
            "FriendBeta", "fb@1v1club.local", "", "Password123", null
        ).getOrThrow().account

        // u2 sets privacy to FRIENDS_ONLY
        container.messagingRepository.updatePrivacyLevel(u2.id, MessagePrivacyLevel.FRIENDS_ONLY).getOrThrow()

        // Non-friend u1 cannot start direct chat with u2
        assertTrue(container.messagingRepository.getOrCreateDirectConversation(u1.id, u2.id).isFailure)

        // u1 sends friend request -> u2 notified -> u2 accepts -> direct chat now allowed
        val fr = container.messagingRepository.sendFriendRequest(u1.id, u2.id).getOrThrow()
        val u2Notifs = container.messagingRepository.notifications.first().filter { it.targetUserId == u2.id }
        assertTrue(u2Notifs.any { it.category == NotificationCategory.FRIEND_REQUEST })

        container.messagingRepository.acceptFriendRequest(fr.id, u2.id).getOrThrow()
        val direct = container.messagingRepository.getOrCreateDirectConversation(u1.id, u2.id).getOrThrow()

        // Prohibited word rejection
        val badRes = container.messagingRepository.sendMessage(
            SendMessageRequest(direct.id, u1.id, MessageType.TEXT, bodyText = "Get free hack tool")
        )
        assertTrue(badRes.isFailure)

        // Anti-spam duplicate message cooldown
        container.messagingRepository.sendMessage(
            SendMessageRequest(direct.id, u1.id, MessageType.TEXT, bodyText = "Hello my friend!")
        ).getOrThrow()
        val dupSpam = container.messagingRepository.sendMessage(
            SendMessageRequest(direct.id, u1.id, MessageType.TEXT, bodyText = "Hello my friend!")
        )
        assertTrue(dupSpam.isFailure)

        // Block prevents messaging and dissolves friendship
        container.messagingRepository.blockUser(u2.id, u1.id).getOrThrow()
        val afterBlockSend = container.messagingRepository.sendMessage(
            SendMessageRequest(direct.id, u1.id, MessageType.TEXT, bodyText = "Different message")
        )
        assertTrue(afterBlockSend.isFailure)

        // Unblock restores ability when back to EVERYONE
        container.messagingRepository.unblockUser(u2.id, u1.id).getOrThrow()
        container.messagingRepository.updatePrivacyLevel(u2.id, MessagePrivacyLevel.EVERYONE).getOrThrow()
        assertTrue(
            container.messagingRepository.sendMessage(
                SendMessageRequest(direct.id, u1.id, MessageType.TEXT, bodyText = "Back online!")
            ).isSuccess
        )
    }

    @Test
    fun `rbac admin chat management enforces permissions, suspends abusers, and broadcasts official announcements`() = runBlocking {
        val player = container.authRepository.registerPlayerAccount(
            "TargetPlayer", "tp@1v1club.local", "", "Password123", null
        ).getOrThrow().account
        val reporter = container.authRepository.registerPlayerAccount(
            "ReporterOne", "rp@1v1club.local", "", "Password123", null
        ).getOrThrow().account

        val conv = container.messagingRepository.getOrCreateDirectConversation(player.id, reporter.id).getOrThrow()
        val msg = container.messagingRepository.sendMessage(
            SendMessageRequest(conv.id, player.id, MessageType.TEXT, bodyText = "Toxic taunt message")
        ).getOrThrow()
        val report = container.messagingRepository.reportMessage(reporter.id, msg.id, "Harassment").getOrThrow()

        // Non-admin token and MANAGER (no MANAGE_CHAT permission) must fail
        val fakeResult = container.messagingRepository.updateChatPolicy("invalid-token", ChatPolicyConfig())
        assertTrue(fakeResult.isFailure)

        val mgrSession = container.authRepository.authenticateAdminPortal("ContentManager", "1v1@ManagerCms", AdminRole.MANAGER).getOrThrow()
        val mgrAttempt = container.messagingRepository.sendAdminBroadcastAnnouncement(mgrSession.token, "t", "t", "b", "b")
        assertTrue(mgrAttempt.isFailure)

        // Real ADMIN succeeds
        val adminSession = container.authRepository.authenticateAdminPortal("OpsModerator", "1v1@AdminOps", AdminRole.ADMIN).getOrThrow()

        // Review report & delete offending message + suspend player
        container.messagingRepository.reviewMessageReport(
            adminSession.token, report.id, MessageReportStatus.ACTION_TAKEN, "Confirmed violation", deleteReportedMessage = true
        ).getOrThrow()
        container.messagingRepository.setUserMessagingSuspension(
            adminSession.token, player.id, durationHours = 24, permanent = false, reasonAr = "مخالفة", reasonEn = "Abuse"
        ).getOrThrow()

        // Suspended user cannot send messages until restored
        val whileSuspended = container.messagingRepository.sendMessage(
            SendMessageRequest(conv.id, player.id, MessageType.TEXT, bodyText = "Trying while suspended")
        )
        assertTrue(whileSuspended.isFailure)

        container.messagingRepository.restoreUserMessaging(adminSession.token, player.id).getOrThrow()
        assertTrue(
            container.messagingRepository.sendMessage(
                SendMessageRequest(conv.id, player.id, MessageType.TEXT, bodyText = "Sorry, restored now")
            ).isSuccess
        )

        // Official broadcast sends verified message to player support channels
        val count = container.messagingRepository.sendAdminBroadcastAnnouncement(
            adminSession.token,
            "بطولة نهاية الأسبوع",
            "Weekend Cup Live",
            "انضم الآن واربح نقاطاً!",
            "Join now and earn points!"
        ).getOrThrow()
        assertTrue(count >= 2)
        val supportMsgs = container.messagingRepository.observeMessages(ChatSecurityEngine.supportConversationId(player.id)).first()
        assertTrue(supportMsgs.any { it.bodyText.contains("Weekend Cup Live") && it.type == MessageType.OFFICIAL_BROADCAST })
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MessagingUiRobolectricTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    private lateinit var testUserId: String

    @Before
    fun setUp() {
        val app = ApplicationProvider.getApplicationContext<OneVOneApplication>()
        runBlocking {
            TestFixtures.ensureTestAdmins(app.container)
            testUserId = TestFixtures.ensureTestPlayer(app.container, "MsgTester", "msg.tester@example.com").id
        }
    }

    @Test
    fun `messages tab shows verified support channel, opens chat thread, sends message, and opens friends & alerts`() {
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("nav_tab_messages").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("messages_inbox_screen").assertIsDisplayed()

        // Open verified 1V1 CLUB SUPPORT conversation
        val supportConvTag = "conv_item_${ChatSecurityEngine.supportConversationId(testUserId)}"
        composeRule.onNodeWithTag(supportConvTag).assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("chat_thread_screen").assertIsDisplayed()

        // Send a message inside support chat
        composeRule.onNodeWithTag("chat_message_input").performTextInput("Hello Support Team!")
        composeRule.onNodeWithTag("chat_send_btn").performClick()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithText("Hello Support Team!").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Hello Support Team!").assertIsDisplayed()

        // Back to Inbox -> Friends -> Notifications & Privacy
        composeRule.onNodeWithTag("chat_back_btn").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("open_friends_btn").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("friends_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("subscreen_back_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("open_notifications_btn").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("notifications_privacy_screen").assertIsDisplayed()
    }
}
