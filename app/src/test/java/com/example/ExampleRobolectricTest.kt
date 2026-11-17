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
import org.junit.Assert.assertEquals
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

    @Test
    fun `read app name is 1V1 CLUB`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("1V1 CLUB", context.getString(R.string.app_name))
    }

    @Test
    fun `bottom navigation tabs render all 6 tabs and keep admin separated from player profile`() {
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_player_header").assertIsDisplayed()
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

        // Dedicated Digital Wallet tab & compliance controls
        composeRule.onNodeWithTag("nav_tab_wallet").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("wallet_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("wallet_total_points").assertIsDisplayed()
        composeRule.onNodeWithTag("wallet_screen").performScrollToNode(hasTestTag("blocked_withdraw_btn"))
        composeRule.onNodeWithTag("blocked_withdraw_btn").assertIsDisplayed()
        composeRule.onNodeWithTag("wallet_screen").performScrollToNode(hasTestTag("blocked_transfer_btn"))
        composeRule.onNodeWithTag("blocked_transfer_btn").assertIsDisplayed()

        composeRule.onNodeWithTag("nav_tab_rewards").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("rewards_wallet_screen").assertIsDisplayed()

        // Player Profile must have referral & account security, and ZERO admin portal nodes
        composeRule.onNodeWithTag("nav_tab_profile").assertIsDisplayed().performClick()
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
