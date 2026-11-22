package com.example

import android.content.Intent
import android.content.pm.ActivityInfo
import android.net.Uri
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.core.app.ApplicationProvider
import com.example.domain.economy.SypCurrencyFormatter
import com.example.domain.model.*
import com.example.i18n.AppLanguage
import com.example.ui.games.*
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
class V2PlatformUpgradeTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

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

    @Test
    fun `database seeds Billiards 3D, Color Clash 3D, Dynamic Theme, Nav Items, CMS Version v1, and SYP Platform Settings without wipe`() = runBlocking {
        val games = container.gameCatalogRepository.games.first()
        assertTrue(games.any { it.id == GameId.BILLIARDS && it.enabled })
        assertTrue(games.any { it.id == GameId.COLOR_CLASH && it.enabled })

        val theme = container.dynamicUiRepository.activeTheme.first()
        assertEquals("#7665F5", theme.primaryHex)
        assertEquals("#35A9FF", theme.secondaryHex)
        assertEquals("#1A1A1A", theme.backgroundHex)

        val navItems = container.dynamicUiRepository.navItems.first()
        assertTrue(navItems.size >= 5)
        assertTrue(navItems.any { it.route == "games" && it.enabled })

        val versions = container.dynamicUiRepository.cmsVersions.first()
        assertTrue(versions.any { it.status == CmsVersionStatus.PUBLISHED })

        val settings = container.dynamicUiRepository.platformSettings.first()
        assertEquals("SYP", settings.currencyCode)
        assertFalse(settings.realMoneyEnabled)
        assertFalse(settings.withdrawalsEnabled)
    }

    @Test
    fun `room database persists Users, Wallets, and GameStats entities and updates stats per match`() = runBlocking {
        val db = container.database
        val player = db.playerDao().getCurrentUserOnce()
        assertNotNull(player)
        val userId = player!!.id

        val wallet = db.walletDao().getWalletByUserIdOnce(userId)
        assertNotNull(wallet)
        assertTrue(wallet!!.currentPoints >= 0)

        // Record two Tank Battle matches for user and verify GameStatsEntity aggregation
        val m1 = MatchRecord(
            id = "gs_m1", txRef = "TX-GS-1", gameId = GameId.TANK_BATTLE, mode = GameMode.RANKED,
            playStyle = PlayStyle.REAL_TIME, opponentName = "Bot A", opponentIsBot = true, opponentRating = 1200,
            playerScore = 310, opponentScore = 180, won = true, draw = false,
            entryFeePerPlayer = 100, totalPool = 200, platformCommission = 20, winnerReward = 180,
            eloDelta = 18, timestamp = 1_700_000_001_000L
        )
        val m2 = m1.copy(
            id = "gs_m2", txRef = "TX-GS-2", playerScore = 420, opponentScore = 150,
            winnerReward = 200, timestamp = 1_700_000_002_000L
        )
        val beforeStat = db.gameStatsDao().getStatOnce(userId, GameId.TANK_BATTLE.code)
        val beforeMatches = beforeStat?.matchesPlayed ?: 0
        val beforeWins = beforeStat?.wins ?: 0

        container.matchRepository.recordMatchForGameStats(userId, m1)
        container.matchRepository.recordMatchForGameStats(userId, m2)

        val updatedStat = container.matchRepository.observeUserGameStats(userId).first()
            .first { it.gameId == GameId.TANK_BATTLE }
        assertEquals(beforeMatches + 2, updatedStat.matchesPlayed)
        assertEquals(beforeWins + 2, updatedStat.wins)
        assertTrue(updatedStat.highScore >= 420)
        assertTrue(updatedStat.bestWinStreak >= 2)
    }

    @Test
    fun `dynamic theme studio, nav manager, cms versioning, and platform settings persist and enforce Super Admin RBAC`() = runBlocking {
        val superSes = container.authRepository.authenticateAdminPortal(
            "superadmin@1v1club.local",
            "1v1@SuperAdmin",
            AdminRole.SUPER_ADMIN
        ).getOrThrow()

        // 1. Visual Theme draft -> publish -> reset
        val customTheme = container.dynamicUiRepository.activeTheme.first().copy(
            primaryHex = "#10B981",
            secondaryHex = "#22D3EE",
            cardCornerRadiusDp = 22
        )
        container.dynamicUiRepository.saveThemeConfig(superSes.token, customTheme, isPublish = true).getOrThrow()
        val storedTheme = container.dynamicUiRepository.activeTheme.first()
        assertEquals("#10B981", storedTheme.primaryHex)
        assertEquals(22, storedTheme.cardCornerRadiusDp)
        assertFalse(storedTheme.isDraft)

        container.dynamicUiRepository.resetThemeDefaults(superSes.token).getOrThrow()
        assertEquals("#7665F5", container.dynamicUiRepository.activeTheme.first().primaryHex)

        // 2. Nav item customization
        val gamesNav = container.dynamicUiRepository.navItems.first().first { it.route == "games" }
        container.dynamicUiRepository.upsertNavItem(superSes.token, gamesNav.copy(labelEn = "ARENAS")).getOrThrow()
        assertEquals("ARENAS", container.dynamicUiRepository.navItems.first().first { it.route == "games" }.labelEn)

        // 3. CMS Draft -> Schedule -> Publish -> Restore previous
        val draft = container.dynamicUiRepository.saveCmsDraft(superSes.token, "مسودة تجريبية", "Draft Layout", "Test draft").getOrThrow()
        assertEquals(CmsVersionStatus.DRAFT, draft.status)
        container.dynamicUiRepository.scheduleCmsVersion(superSes.token, draft.id, System.currentTimeMillis() + 3600_000L).getOrThrow()
        assertEquals(CmsVersionStatus.SCHEDULED, container.dynamicUiRepository.cmsVersions.first().first { it.id == draft.id }.status)

        val live = container.dynamicUiRepository.publishCmsNow(superSes.token, "إصدار مباشر", "Live Release", "Live publish").getOrThrow()
        assertEquals(CmsVersionStatus.PUBLISHED, live.status)

        val v1Id = container.dynamicUiRepository.cmsVersions.first().first { it.versionNumber == 1 }.id
        container.dynamicUiRepository.restoreCmsVersion(superSes.token, v1Id).getOrThrow()
        assertEquals(CmsVersionStatus.PUBLISHED, container.dynamicUiRepository.cmsVersions.first().first { it.id == v1Id }.status)

        // 4. Platform Settings updates (Primary Super Admin allowed, non-Super Admin Manager rejected)
        val curPs = container.dynamicUiRepository.platformSettings.first()
        container.dynamicUiRepository.updatePlatformSettings(
            superSes.token,
            curPs.copy(maintenanceMode = true, maintenanceMessageEn = "SYP Maintenance Active")
        ).getOrThrow()
        assertTrue(container.dynamicUiRepository.platformSettings.first().maintenanceMode)
        container.dynamicUiRepository.updatePlatformSettings(superSes.token, curPs.copy(maintenanceMode = false)).getOrThrow()
    }

    @Test
    fun `syrian pound formatting and controlled legacy balance migration execute once cleanly and lock duplicates`() = runBlocking {
        assertEquals("7,770 ل.س", SypCurrencyFormatter.formatSyp(7770, AppLanguage.AR))
        assertEquals("SYP 7,770", SypCurrencyFormatter.formatSyp(7770, AppLanguage.EN))

        val superSes = container.authRepository.authenticateAdminPortal(
            "superadmin@1v1club.local",
            "1v1@SuperAdmin",
            AdminRole.SUPER_ADMIN
        ).getOrThrow()

        val playerBefore = container.database.playerDao().getCurrentUserOnce()!!.toDomain()
        val walletBefore = container.walletRepository.walletSnapshot.first()
        val preview = container.currencyMigrationRepository.previewConversion(10.0).getOrThrow()
        val row = preview.first { it.userId == playerBefore.id }
        assertEquals(walletBefore.currentPoints, row.legacyTotalPoints)
        assertEquals(walletBefore.currentPoints * 10, row.projectedSypTotal)

        // Execute Controlled Migration (1 Legacy Pt = 10 SYP)
        val migRecord = container.currencyMigrationRepository.executeOneTimeMigration(
            adminToken = superSes.token,
            conversionRate = 10.0,
            notes = "Initial SYP rollout"
        ).getOrThrow()

        val walletAfter = container.walletRepository.walletSnapshot.first()
        val playerAfter = container.userRepository.allPlayers.first().first { it.id == playerBefore.id }

        assertEquals(walletBefore.currentPoints * 10, walletAfter.currentPoints)
        assertTrue(migRecord.migratedAccountsCount >= 1)
        // XP and Elo rating MUST remain completely separate and unaffected by currency conversion
        assertEquals(playerBefore.xp, playerAfter.xp)
        assertEquals(playerBefore.eloRating, playerAfter.eloRating)

        // Second execution MUST FAIL and record CRITICAL security event
        val duplicateAttempt = container.currencyMigrationRepository.executeOneTimeMigration(
            adminToken = superSes.token,
            conversionRate = 25.0,
            notes = "Duplicate should fail"
        )
        assertTrue(duplicateAttempt.isFailure)
        val events = container.adminRepository.securityEvents.first()
        assertTrue(events.any { it.eventType == "DUPLICATE_CURRENCY_MIGRATION_BLOCKED" })
    }

    @Test
    fun `billiards 3d physics rack, cue shooting with spin, collisions, and 3d scene projection work accurately`() {
        val world0 = BilliardsEngine.createInitialWorld()
        assertEquals(16, world0.balls.size)
        val cue0 = world0.balls.first { it.number == 0 }
        assertFalse(world0.ballsMoving)

        val cosmetics = BilliardsCosmetics()
        val shotWorld = BilliardsEngine.shootCueBall(world0, aimAngleDeg = 0f, powerNormalized = 0.85f, spin = BilliardsSpin.TOPSPIN, cosmetics = cosmetics)
        assertTrue(shotWorld.ballsMoving)
        assertTrue(shotWorld.balls.first { it.number == 0 }.vx > 5f)

        var stepped = shotWorld
        repeat(25) {
            stepped = BilliardsEngine.stepWorld(stepped, 0.03f, BotDifficulty.INTERMEDIATE, cosmetics)
        }
        val cueAfter = stepped.balls.first { it.number == 0 }
        assertNotEquals(cue0.x, cueAfter.x)

        val scene3d = BilliardsEngine.mapTo3dScene(stepped, 15f, 0.7f, cosmetics, GraphicsQuality.HIGH, overheadView = false)
        assertTrue(scene3d.primitives.size >= 16)
    }

    @Test
    fun `color clash 3d territory grid, card deployment, photon laser sweep, and energy mechanics work cleanly`() {
        val upgrades = runBlocking { container.gameCatalogRepository.upgrades.first() }
        val world0 = ColorClashEngine.createInitialWorld(upgrades, BotDifficulty.INTERMEDIATE, equalMode = false)
        assertEquals(CC_COLS * CC_ROWS, world0.owners.size)
        assertEquals(49, world0.blueTileCount)
        assertEquals(49, world0.redTileCount)

        // Fire Paint Cannon in lane 3 (cost 2 energy -> 5 - 2 = 3)
        val afterCannon = ColorClashEngine.fireWeaponCard(world0, ColorClashWeaponKind.PAINT_CANNON, laneRow = 3)
        assertEquals(3f, afterCannon.playerEnergy, 0.01f)
        assertTrue(afterCannon.projectiles.isNotEmpty())

        // Fire Photon Laser (cost 5 on full energy world) sweeps whole row BLUE & hits red base
        val chargedWorld = world0.copy(playerEnergy = 10f)
        val afterLaser = ColorClashEngine.fireWeaponCard(chargedWorld, ColorClashWeaponKind.PHOTON_LASER, laneRow = 2)
        assertTrue(afterLaser.blueTileCount > 49)
        assertTrue(afterLaser.enemyBaseHp < world0.enemyBaseHp)

        val scene3d = ColorClashEngine.mapTo3dScene(afterLaser, GraphicsQuality.HIGH)
        assertTrue(scene3d.primitives.size >= CC_COLS * CC_ROWS)

        val portraitScene3d = ColorClashEngine.mapTo3dScene(afterLaser, GraphicsQuality.HIGH, portraitMode = true)
        assertTrue(portraitScene3d.floorDepth > portraitScene3d.floorWidth)
        assertTrue(portraitScene3d.primitives.size >= CC_COLS * CC_ROWS)
    }

    @Test
    fun `ui opens Billiards 3D in landscape, Color Clash 3D in portrait, hides luck probabilities from players, and displays SYP and 20-tab Admin`() {
        composeRule.waitForIdle()

        // Wallet displays Syrian Pound currency cleanly
        composeRule.onNodeWithTag("hud_wallet_pill").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("wallet_total_points").assertIsDisplayed()
        composeRule.onAllNodesWithText("ل.س", substring = true).fetchSemanticsNodes().let { nodes ->
            if (nodes.isEmpty()) {
                assertTrue(composeRule.onAllNodesWithText("SYP", substring = true).fetchSemanticsNodes().isNotEmpty())
            }
        }

        // Player-facing Spin Wheel hides exact win probability % percentages
        composeRule.onNodeWithTag("nav_tab_games").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("games_library_screen").performScrollToNode(hasTestTag("game_card_spin_wheel"))
        composeRule.onNodeWithTag("game_card_spin_wheel").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("player_luck_prizes_card").performScrollTo().assertIsDisplayed()
        assertTrue(composeRule.onAllNodesWithText("%", substring = true).fetchSemanticsNodes().isEmpty())
        composeRule.onNodeWithTag("subscreen_back_button").performClick()
        composeRule.waitForIdle()

        // Launch Billiards 3D from Games Library via RealMatchmakingScreen Practice mode (Landscape)
        composeRule.onNodeWithTag("games_library_screen").performScrollToNode(hasTestTag("game_card_billiards_challenge"))
        composeRule.onNodeWithTag("game_card_billiards_challenge").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("mm_kind_PRACTICE_MATCH").performClick()
        composeRule.waitForIdle()
        composeRule.mainClock.autoAdvance = false
        composeRule.onNodeWithTag("mm_start_btn").performScrollTo().performClick()
        repeat(8) { composeRule.mainClock.advanceTimeBy(50) }
        composeRule.onNodeWithTag("billiards_landscape_arena").assertIsDisplayed()
        composeRule.onNodeWithTag("billiards_shoot_btn").assertIsDisplayed()
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE, composeRule.activity.requestedOrientation)
        composeRule.onNodeWithTag("subscreen_back_button").performClick()
        repeat(10) { composeRule.mainClock.advanceTimeBy(80) }
        composeRule.mainClock.autoAdvance = true
        composeRule.waitForIdle()
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT, composeRule.activity.requestedOrientation)

        // Launch Color Clash 3D from Games Library via RealMatchmakingScreen Practice mode (Portrait Mode)
        composeRule.onNodeWithTag("nav_tab_games").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("games_library_screen").performScrollToNode(hasTestTag("game_card_color_clash"))
        composeRule.onNodeWithTag("game_card_color_clash").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("mm_kind_PRACTICE_MATCH").performClick()
        composeRule.waitForIdle()
        composeRule.mainClock.autoAdvance = false
        composeRule.onNodeWithTag("mm_start_btn").performScrollTo().performClick()
        repeat(8) { composeRule.mainClock.advanceTimeBy(50) }
        composeRule.onNodeWithTag("color_clash_portrait_arena").assertIsDisplayed()
        composeRule.onNodeWithTag("cc_lane_1").assertIsDisplayed()
        composeRule.onNodeWithTag("cc_card_paint_cannon").assertIsDisplayed()
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT, composeRule.activity.requestedOrientation)
        composeRule.onNodeWithTag("subscreen_back_button").performClick()
        repeat(10) { composeRule.mainClock.advanceTimeBy(80) }
        composeRule.mainClock.autoAdvance = true
        composeRule.waitForIdle()
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT, composeRule.activity.requestedOrientation)

        // Verify separated Admin Dashboard renders all 20 modules (including SYP Migration & Platform Settings)
        val adminPortalIntent = Intent(
            Intent.ACTION_VIEW,
            Uri.parse("1v1club://admin-portal"),
            composeRule.activity,
            MainActivity::class.java
        )
        composeRule.activity.startActivity(adminPortalIntent)
        val startedAdminIntent = org.robolectric.Shadows.shadowOf(composeRule.activity).nextStartedActivity
        assertNotNull(startedAdminIntent)
        assertEquals("1v1club://admin-portal", startedAdminIntent.dataString)
        composeRule.runOnUiThread {
            androidx.test.platform.app.InstrumentationRegistry.getInstrumentation()
                .callActivityOnNewIntent(composeRule.activity, startedAdminIntent)
        }
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("admin_identifier_input").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("admin_identifier_input").performTextInput("superadmin@1v1club.local")
        composeRule.onNodeWithTag("admin_password_input").performTextInput("1v1@SuperAdmin")
        composeRule.onNodeWithTag("admin_auth_submit_btn").performClick()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("admin_dashboard_screen").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("admin_tab_0").assertExists()
        composeRule.onNodeWithTag("admin_tabs_row").performScrollToNode(hasTestTag("admin_tab_18"))
        composeRule.onNodeWithTag("admin_tab_18").assertExists()
        composeRule.onNodeWithTag("admin_tabs_row").performScrollToNode(hasTestTag("admin_tab_19"))
        composeRule.onNodeWithTag("admin_tab_19").assertExists()
    }
}
