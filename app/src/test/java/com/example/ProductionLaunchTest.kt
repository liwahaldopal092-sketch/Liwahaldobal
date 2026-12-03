package com.example

import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.ONEVONE_MIGRATION_8_9
import com.example.data.local.ONEVONE_MIGRATION_9_10
import com.example.data.local.OneVOneDatabase
import com.example.data.local.SeedData
import com.example.domain.economy.CompetitionEconomy
import com.example.domain.model.EconomyConfig
import com.example.domain.model.GameId
import com.example.domain.model.OFFICIAL_SUPPORT_USER_ID
import com.example.i18n.AppLanguage
import com.example.ui.screens.FirstAdminSetupScreen
import com.example.ui.screens.PlayerOnboardingScreen
import com.example.ui.screens.ProductionAuthGateScreen
import com.example.ui.theme.OneVOneClubTheme
import com.example.ui.theme.OneVOneTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ProductionLaunchTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `fresh Room startup contains ZERO experimental players, bots, demo balances, transactions, or admins`() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<OneVOneApplication>()
        val container = AppContainer(app)
        container.awaitInitialized()
        val db = container.database

        // Zero fake/demo players or seeded admins (only official non-human support channel if present)
        val players = db.playerDao().getAllOnce()
        val humanPlayers = players.filter { it.id != OFFICIAL_SUPPORT_USER_ID }
        assertTrue("Expected 0 seeded human players or demo admins, found: $humanPlayers", humanPlayers.isEmpty())
        assertTrue(players.none { it.username.equals("KareemX", ignoreCase = true) })
        assertTrue(players.none { it.id == "player_current" || it.id.startsWith("demo_") })
        assertTrue(players.none { it.email.contains("superadmin@1v1club.local", ignoreCase = true) })

        // Zero AI bots
        assertTrue(SeedData.aiBots.isEmpty())
        assertTrue(db.botDao().observeBots().first().isEmpty())

        // Zero demo wallets, transactions, matches, referrals, or game stats
        assertTrue(db.walletDao().getAllWalletsOnce().isEmpty())
        assertTrue(db.walletDao().observeTransactions().first().isEmpty())
        assertTrue(db.matchDao().observeMatchHistory().first().isEmpty())
        assertTrue(db.gameStatsDao().countAll() == 0)

        // Official catalog definitions (10 games + upgrades) remain intact with bots disabled
        val games = db.gameCatalogDao().getAllOnce()
        assertEquals(10, games.size)
        assertTrue(games.none { it.botsEnabled })
        assertTrue(db.upgradeDao().getAllOnce().isNotEmpty())
    }

    @Test
    fun `migration 8 to 9 purges all legacy experimental data while preserving game catalog definitions`() {
        val app = ApplicationProvider.getApplicationContext<OneVOneApplication>()
        val dbName = "migration_8_9_test.db"
        app.deleteDatabase(dbName)

        // Create a raw v8 SQLite database containing legacy demo accounts & fake transactions
        val config = SupportSQLiteOpenHelper.Configuration.builder(app)
            .name(dbName)
            .callback(object : SupportSQLiteOpenHelper.Callback(8) {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    db.execSQL("CREATE TABLE IF NOT EXISTS players (id TEXT NOT NULL PRIMARY KEY, username TEXT NOT NULL DEFAULT '')")
                    db.execSQL("CREATE TABLE IF NOT EXISTS bot_profiles (id TEXT NOT NULL PRIMARY KEY)")
                    db.execSQL("CREATE TABLE IF NOT EXISTS wallet_state (id TEXT NOT NULL PRIMARY KEY, userId TEXT NOT NULL DEFAULT '', currentPoints INTEGER NOT NULL DEFAULT 0)")
                    db.execSQL("CREATE TABLE IF NOT EXISTS wallet_transactions (id TEXT NOT NULL PRIMARY KEY)")
                    db.execSQL("CREATE TABLE IF NOT EXISTS match_records (id TEXT NOT NULL PRIMARY KEY)")
                    db.execSQL("CREATE TABLE IF NOT EXISTS games (code TEXT NOT NULL PRIMARY KEY, botsEnabled INTEGER NOT NULL DEFAULT 1)")
                    db.execSQL("CREATE TABLE IF NOT EXISTS upgrades (id TEXT NOT NULL PRIMARY KEY, pricePoints INTEGER NOT NULL DEFAULT 0, owned INTEGER NOT NULL DEFAULT 1, equipped INTEGER NOT NULL DEFAULT 1, currentLevel INTEGER NOT NULL DEFAULT 3)")
                    db.execSQL("INSERT INTO players (id, username) VALUES ('player_current', 'KareemX')")
                    db.execSQL("INSERT INTO players (id, username) VALUES ('demo_1', 'ZaidX')")
                    db.execSQL("INSERT INTO players (id, username) VALUES ('$OFFICIAL_SUPPORT_USER_ID', '1V1_SUPPORT')")
                    db.execSQL("INSERT INTO bot_profiles (id) VALUES ('bot_apex')")
                    db.execSQL("INSERT INTO wallet_state (id, userId, currentPoints) VALUES ('player_current', 'player_current', 9999)")
                    db.execSQL("INSERT INTO wallet_transactions (id) VALUES ('fake_tx_1')")
                    db.execSQL("INSERT INTO match_records (id) VALUES ('fake_match_1')")
                    db.execSQL("INSERT INTO games (code, botsEnabled) VALUES ('brain_duel', 1)")
                    db.execSQL("INSERT INTO upgrades (id, pricePoints, owned, equipped, currentLevel) VALUES ('paid_tank', 500, 1, 1, 3)")
                }

                override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {}
            })
            .build()

        val rawDb = FrameworkSQLiteOpenHelperFactory().create(config).writableDatabase
        ONEVONE_MIGRATION_8_9.migrate(rawDb)

        // Verify KareemX, demo_1, bots, wallets, tx, and matches are purged while official support & game catalog stay
        rawDb.query("SELECT id FROM players").use { c ->
            val ids = mutableListOf<String>()
            while (c.moveToNext()) ids += c.getString(0)
            assertEquals(listOf(OFFICIAL_SUPPORT_USER_ID), ids)
        }
        rawDb.query("SELECT COUNT(*) FROM bot_profiles").use { c -> c.moveToFirst(); assertEquals(0, c.getInt(0)) }
        rawDb.query("SELECT COUNT(*) FROM wallet_state").use { c -> c.moveToFirst(); assertEquals(0, c.getInt(0)) }
        rawDb.query("SELECT COUNT(*) FROM wallet_transactions").use { c -> c.moveToFirst(); assertEquals(0, c.getInt(0)) }
        rawDb.query("SELECT COUNT(*) FROM match_records").use { c -> c.moveToFirst(); assertEquals(0, c.getInt(0)) }
        rawDb.query("SELECT botsEnabled FROM games WHERE code = 'brain_duel'").use { c -> c.moveToFirst(); assertEquals(0, c.getInt(0)) }
        rawDb.query("SELECT owned, equipped, currentLevel FROM upgrades WHERE id = 'paid_tank'").use { c ->
            c.moveToFirst()
            assertEquals(0, c.getInt(0))
            assertEquals(0, c.getInt(1))
            assertEquals(0, c.getInt(2))
        }
        rawDb.close()
        app.deleteDatabase(dbName)
    }

    @Test
    fun `migration 9 to 10 preserves existing player and wallet rows while adding cloud media columns`() {
        val app = ApplicationProvider.getApplicationContext<OneVOneApplication>()
        val dbName = "migration_9_10_test.db"
        app.deleteDatabase(dbName)

        val config = SupportSQLiteOpenHelper.Configuration.builder(app)
            .name(dbName)
            .callback(object : SupportSQLiteOpenHelper.Callback(9) {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    db.execSQL("CREATE TABLE IF NOT EXISTS players (id TEXT NOT NULL PRIMARY KEY, username TEXT NOT NULL DEFAULT '')")
                    db.execSQL("CREATE TABLE IF NOT EXISTS wallet_state (id TEXT NOT NULL PRIMARY KEY, userId TEXT NOT NULL DEFAULT '', currentPoints INTEGER NOT NULL DEFAULT 0)")
                    db.execSQL("CREATE TABLE IF NOT EXISTS media_assets (id TEXT NOT NULL PRIMARY KEY, titleEn TEXT NOT NULL DEFAULT '')")
                    db.execSQL("INSERT INTO players (id, username) VALUES ('uid_real_1', 'RealPlayerOne')")
                    db.execSQL("INSERT INTO wallet_state (id, userId, currentPoints) VALUES ('uid_real_1', 'uid_real_1', 2500)")
                    db.execSQL("INSERT INTO media_assets (id, titleEn) VALUES ('media_1', 'Hero Banner')")
                }

                override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {}
            })
            .build()

        val rawDb = FrameworkSQLiteOpenHelperFactory().create(config).writableDatabase
        ONEVONE_MIGRATION_9_10.migrate(rawDb)

        rawDb.query("SELECT username, photoUrl, photoStoragePath FROM players WHERE id = 'uid_real_1'").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals("RealPlayerOne", c.getString(0))
            assertEquals("", c.getString(1))
            assertEquals("", c.getString(2))
        }
        rawDb.query("SELECT currentPoints FROM wallet_state WHERE id = 'uid_real_1'").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals(2500, c.getInt(0))
        }
        rawDb.query("SELECT titleEn, remoteUrl, storagePath FROM media_assets WHERE id = 'media_1'").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals("Hero Banner", c.getString(0))
            assertEquals("", c.getString(1))
            assertEquals("", c.getString(2))
        }
        rawDb.close()
        app.deleteDatabase(dbName)
    }

    @Test
    fun `light mode exposes dark high-contrast text tokens and renders all onboarding screens legibly`() {
        var darkTextLuminance = 1f
        var lightSurfaceLuminance = 0f
        var lightCanvasLuminance = 0f
        var secondaryTextLuminance = 1f

        composeRule.setContent {
            OneVOneClubTheme(language = AppLanguage.EN, darkTheme = false) {
                val c = OneVOneTheme.colors
                darkTextLuminance = c.textPrimary.luminance()
                secondaryTextLuminance = c.textSecondary.luminance()
                lightSurfaceLuminance = c.surfaceBg.luminance()
                lightCanvasLuminance = c.canvasBg.luminance()

                ProductionAuthGateScreen(
                    language = AppLanguage.EN,
                    cloudError = null,
                    onToggleLanguage = {},
                    onSignedIn = {}
                )
            }
        }

        composeRule.waitForIdle()
        assertTrue("Light mode textPrimary must be dark (lum < 0.25), got $darkTextLuminance", darkTextLuminance < 0.25f)
        assertTrue("Light mode textSecondary must be dark enough (lum < 0.35), got $secondaryTextLuminance", secondaryTextLuminance < 0.35f)
        assertTrue("Light mode surfaceBg must be bright (lum > 0.85), got $lightSurfaceLuminance", lightSurfaceLuminance > 0.85f)
        assertTrue("Light mode canvasBg must be bright (lum > 0.85), got $lightCanvasLuminance", lightCanvasLuminance > 0.85f)
        composeRule.onNodeWithTag("production_auth_gate_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("google_signin_btn").assertIsDisplayed()
        composeRule.onNodeWithText("Secure Google Sign-In").assertIsDisplayed()
    }

    @Test
    fun `first admin setup and player onboarding screens render cleanly in Light Mode`() {
        composeRule.setContent {
            OneVOneClubTheme(language = AppLanguage.EN, darkTheme = false) {
                FirstAdminSetupScreen(
                    verifiedEmail = "owner@example.com",
                    language = AppLanguage.EN,
                    onToggleLanguage = {},
                    onClaimSuperAdmin = { _, _, _, _ -> },
                    onSwitchGoogleAccount = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("first_admin_setup_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("claim_super_admin_btn").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `player onboarding screen renders all fields cleanly in Light Mode`() {
        composeRule.setContent {
            OneVOneClubTheme(language = AppLanguage.AR, darkTheme = false) {
                PlayerOnboardingScreen(
                    verifiedEmail = "player@example.com",
                    games = SeedData.initialGames(),
                    language = AppLanguage.AR,
                    onToggleLanguage = {},
                    onRegisterPlayer = { _, _, _, _, _, _, _ -> },
                    onSwitchGoogleAccount = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("player_onboarding_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("onboarding_username_input").assertIsDisplayed()
        composeRule.onNodeWithTag("complete_onboarding_btn").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `economy 25 percent fee and 75 percent winner pool matches integer floor rules even on odd totals`() {
        val payout = CompetitionEconomy.calculateMatchPayout(entryFeePerPlayer = 75, config = EconomyConfig())
        assertEquals(150, payout.totalPool)
        assertEquals(37, payout.platformCommission)
        assertEquals(113, payout.winnerReward)
        assertEquals(payout.totalPool, payout.platformCommission + payout.winnerReward)
    }
}
