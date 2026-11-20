package com.example

import android.content.Context
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Before
    fun setUp() {
        val app = ApplicationProvider.getApplicationContext<OneVOneApplication>()
        runBlocking {
            TestFixtures.ensureTestPlayer(app.container)
        }
    }

    @Test
    fun `read app name is 1V1 CLUB`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("1V1 CLUB", context.getString(R.string.app_name))
    }

    @Test
    fun `bottom navigation renders 5 primary tabs while header shortcuts open wallet rewards and profile without exposing admin`() {
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_player_header").assertIsDisplayed()
        composeRule.onNodeWithTag("sidebar_menu_btn").assertIsDisplayed()
        composeRule.onNodeWithTag("header_rewards_btn").assertIsDisplayed()
        composeRule.onNodeWithTag("hud_notifications_btn").assertIsDisplayed()
        composeRule.onNodeWithTag("header_settings_btn").assertIsDisplayed()
        composeRule.onNodeWithTag("hud_wallet_pill").assertIsDisplayed()
        composeRule.onNodeWithTag("hud_profile_chip").assertIsDisplayed()

        // Exactly 5 bottom nav tabs for ordinary player (Wallet, Rewards, Profile, Admin must NOT be in bottom nav)
        composeRule.onNodeWithTag("nav_tab_home").assertIsDisplayed()
        composeRule.onNodeWithTag("nav_tab_games").assertIsDisplayed()
        composeRule.onNodeWithTag("nav_tab_ranked").assertIsDisplayed()
        composeRule.onNodeWithTag("nav_tab_players").assertIsDisplayed()
        composeRule.onNodeWithTag("nav_tab_messages").assertIsDisplayed()
        composeRule.onAllNodesWithTag("nav_tab_wallet").assertCountEquals(0)
        composeRule.onAllNodesWithTag("nav_tab_rewards").assertCountEquals(0)
        composeRule.onAllNodesWithTag("nav_tab_profile").assertCountEquals(0)
        composeRule.onAllNodesWithTag("nav_tab_admin_dashboard").assertCountEquals(0)

        composeRule.onNodeWithTag("home_screen_list").assertIsDisplayed()
        composeRule.onNodeWithTag("home_screen_list").performScrollToNode(hasTestTag("home_daily_missions_section"))
        composeRule.onNodeWithTag("home_daily_missions_section").assertIsDisplayed()
        composeRule.onNodeWithTag("home_screen_list").performScrollToNode(hasTestTag("home_featured_competitions_section"))
        composeRule.onNodeWithTag("home_featured_competitions_section").assertIsDisplayed()
        composeRule.onNodeWithTag("home_screen_list").performScrollToNode(hasTestTag("home_active_tournaments_section"))
        composeRule.onNodeWithTag("home_active_tournaments_section").assertIsDisplayed()

        composeRule.onNodeWithTag("nav_tab_games").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("games_library_screen").assertIsDisplayed()

        composeRule.onNodeWithTag("nav_tab_ranked").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("ranked_screen").assertIsDisplayed()

        composeRule.onNodeWithTag("nav_tab_players").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("players_directory_screen").assertIsDisplayed()

        // Wallet via top header pill
        composeRule.onNodeWithTag("hud_wallet_pill").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("wallet_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("wallet_total_points").assertIsDisplayed()
        composeRule.onNodeWithTag("wallet_screen").performScrollToNode(hasTestTag("blocked_withdraw_btn"))
        composeRule.onNodeWithTag("blocked_withdraw_btn").assertIsDisplayed()
        composeRule.onNodeWithTag("wallet_screen").performScrollToNode(hasTestTag("blocked_transfer_btn"))
        composeRule.onNodeWithTag("blocked_transfer_btn").assertIsDisplayed()

        // Rewards via top header left shortcut
        composeRule.onNodeWithTag("header_rewards_btn").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("rewards_wallet_screen").assertIsDisplayed()

        // Player Profile via top header right chip
        composeRule.onNodeWithTag("hud_profile_chip").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("profile_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("profile_screen").performScrollToNode(hasTestTag("profile_referral_code"))
        composeRule.onNodeWithTag("profile_referral_code").assertIsDisplayed()
        composeRule.onNodeWithTag("profile_screen").performScrollToNode(hasTestTag("open_account_security_btn"))
        composeRule.onNodeWithTag("open_account_security_btn").assertIsDisplayed()
        composeRule.onAllNodesWithTag("open_admin_dashboard_btn").assertCountEquals(0)
        composeRule.onAllNodesWithTag("admin_pin_input").assertCountEquals(0)
        composeRule.onAllNodesWithTag("admin_login_submit_btn").assertCountEquals(0)

        composeRule.onNodeWithTag("nav_tab_home").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_screen_list").assertIsDisplayed()
    }
}
