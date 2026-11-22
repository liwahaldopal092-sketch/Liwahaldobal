package com.example

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.domain.model.AdminRole
import com.example.domain.model.AudioSettings
import com.example.domain.model.CallDirection
import com.example.domain.model.CallRecord
import com.example.domain.model.CallSignalingConfig
import com.example.domain.model.CallStatus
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
@Config(sdk = [36], qualifiers = "w412dp-h915dp")
class UiRedesignAndFeaturesTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    private lateinit var container: AppContainer
    private lateinit var currentPlayerId: String
    private lateinit var peerPlayerId: String
    private lateinit var peerUsername: String

    @Before
    fun setup() {
        val app = ApplicationProvider.getApplicationContext<OneVOneApplication>()
        container = app.container
        runBlocking {
            TestFixtures.ensureTestAdmins(container)
            currentPlayerId = TestFixtures.ensureTestPlayer(container).id
            val peer = TestFixtures.ensurePeerPlayer(container, id = "peer_zaid", username = "ZaidTest", email = "zaid.peer@example.com")
            peerPlayerId = peer.id
            peerUsername = peer.username
        }
    }

    @Test
    fun `sidebar drawer opens from header menu button and navigates cleanly to Call History and Settings`() {
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("sidebar_menu_btn").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("club_sidebar_drawer").assertIsDisplayed()
        composeRule.onNodeWithTag("sidebar_item_calls").performScrollTo().assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("call_history_screen").assertIsDisplayed()

        composeRule.onNodeWithTag("subscreen_back_button").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("header_settings_btn").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_list").performScrollToNode(hasTestTag("audio_music_switch"))
        composeRule.onNodeWithTag("audio_music_switch").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("settings_list").performScrollToNode(hasTestTag("audio_mute_switch"))
        composeRule.onNodeWithTag("audio_mute_switch").assertIsDisplayed().performClick()

        runBlocking {
            container.settingsRepository.updateAudioSettings(AudioSettings(masterVolume = 0.6f, musicVolume = 0.5f, sfxVolume = 0.9f, muteAll = false, musicEnabled = false))
            val saved = container.settingsRepository.audioSettings.first()
            assertEquals(0.6f, saved.masterVolume, 0.01f)
            assertEquals(0.9f, saved.sfxVolume, 0.01f)
        }
    }

    @Test
    fun `players directory opens public profile hiding private balance and honest voice call logs missing signaling`() {
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("nav_tab_players").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("players_directory_screen").assertIsDisplayed()

        // Open peer profile -> must hide peer wallet balance and allow initiating call
        composeRule.onNodeWithTag("players_directory_screen").performScrollToNode(hasTestTag("player_card_$peerPlayerId"))
        composeRule.onNodeWithTag("player_card_$peerPlayerId").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("player_public_profile_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("player_public_profile_list").performScrollToNode(hasTestTag("public_profile_privacy_note"))
        composeRule.onNodeWithTag("public_profile_privacy_note").assertIsDisplayed()
        composeRule.onAllNodesWithTag("own_profile_points_banner").assertCountEquals(0)

        // Initiate voice call -> must NOT fake a live connected call without WebRTC signaling server
        assertFalse(CallSignalingConfig.isConfigured())
        composeRule.onNodeWithTag("player_public_profile_list").performScrollToNode(hasTestTag("public_profile_call_btn"))
        composeRule.onNodeWithTag("public_profile_call_btn").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("voice_call_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("call_signaling_missing_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("call_end_btn").performClick()
        composeRule.waitForIdle()

        // Verify Room call_history persistence
        runBlocking {
            container.messagingRepository.logCallRecord(
                CallRecord(
                    id = "call_verify_1",
                    callerId = currentPlayerId,
                    receiverId = peerPlayerId,
                    peerName = peerUsername,
                    direction = CallDirection.OUTGOING,
                    status = CallStatus.FAILED_NO_SIGNALING,
                    errorMessage = "Missing WebRTC Signaling WSS"
                )
            )
            val saved = container.messagingRepository.callHistory.first()
            assertTrue(saved.any { it.id == "call_verify_1" && it.status == CallStatus.FAILED_NO_SIGNALING })
        }
    }

    @Test
    fun `conditional 6th admin bottom nav tab appears ONLY for verified active admin session and disappears on sign out`() {
        composeRule.waitForIdle()
        // Ordinary player must NEVER see the Administration tab
        composeRule.onAllNodesWithTag("nav_tab_admin_dashboard").assertCountEquals(0)

        // Open Protected Operator Portal from Settings and authenticate as Primary Super Admin
        composeRule.onNodeWithTag("header_settings_btn").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_list").performScrollToNode(hasTestTag("settings_admin_portal_btn"))
        composeRule.onNodeWithTag("settings_admin_portal_btn").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("admin_role_chip_SUPER_ADMIN").performClick()
        composeRule.onNodeWithTag("admin_identifier_input").performTextInput("superadmin@1v1club.local")
        composeRule.onNodeWithTag("admin_password_input").performTextInput("1v1@SuperAdmin")
        composeRule.onNodeWithTag("admin_auth_submit_btn").performClick()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("admin_dashboard_screen").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.waitForIdle()

        // Navigate back from Admin -> Settings -> Home -> 6th Administration tab IS now visible
        composeRule.onNodeWithTag("subscreen_back_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("subscreen_back_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("nav_tab_admin_dashboard").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("admin_dashboard_screen").assertIsDisplayed()

        // Exit Admin Role -> Administration tab IMMEDIATELY disappears
        composeRule.onNodeWithTag("admin_logout_btn").performClick()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("nav_tab_admin_dashboard").fetchSemanticsNodes().isEmpty()
        }
        composeRule.waitForIdle()
        composeRule.onAllNodesWithTag("nav_tab_admin_dashboard").assertCountEquals(0)
        runBlocking {
            assertEquals(AdminRole.NONE, container.authRepository.activeAdminRole.first())
        }
    }
}
