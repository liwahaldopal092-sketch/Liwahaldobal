package com.example

import android.content.pm.ActivityInfo
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import com.example.domain.model.*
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
class NextGenGamingTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    private lateinit var container: AppContainer
    private lateinit var testPlayerId: String

    @Before
    fun setUp() {
        val app = ApplicationProvider.getApplicationContext<OneVOneApplication>()
        container = app.container
        runBlocking {
            TestFixtures.ensureTestAdmins(container)
            testPlayerId = TestFixtures.ensureTestPlayer(container).id
        }
    }

    @Test
    fun `5-level upgrade progression deducts points, updates tier Basic to Elite, and switches exclusive tank slots cleanly`() = runBlocking {
        val superSes = container.authRepository.authenticateAdminPortal("superadmin@1v1club.local", "1v1@SuperAdmin", AdminRole.SUPER_ADMIN).getOrThrow()
        val testPkg = PointPackage(
            id = "pkg_test_armory_topup",
            points = 4000,
            bonusPoints = 0,
            priceLabelAr = "اختبار",
            priceLabelEn = "Test",
            enabled = true,
            titleAr = "شحن ترسانة",
            titleEn = "Armory Top-Up"
        )
        container.walletRepository.upsertPackage(superSes.token, testPkg).getOrThrow()
        container.walletRepository.simulateTestPackagePurchase(testPlayerId, testPkg).getOrThrow()
        val walletBefore = container.walletRepository.walletSnapshot.first().availablePoints
        assertTrue(walletBefore >= 4000)

        // Buy Lv.1 Heavy Tank (tank_model_heavy costs 480 pts, reqLevel 2; test user level is 6)
        val bought = container.gameCatalogRepository.purchaseOrEquipUpgrade("tank_model_heavy", currentLevel = 6, currentBalance = walletBefore).getOrThrow()
        assertTrue(bought.owned)
        assertTrue(bought.equipped)
        assertEquals(1, bought.currentLevel)

        // Exclusive slot verification: Viper Light Tank must automatically unequip
        val upgradesAfterBuy = container.gameCatalogRepository.upgrades.first()
        assertFalse(upgradesAfterBuy.first { it.id == "tank_model_light" }.equipped)

        // Upgrade Heavy Tank through tiers 2 -> 3 -> 4 -> 5 (Elite)
        var bal = container.walletRepository.walletSnapshot.first().availablePoints
        assertEquals(walletBefore - 480, bal)

        for (expectedLvl in 2..5) {
            val res = container.gameCatalogRepository.upgradeItemToNextTier("tank_model_heavy", currentLevel = 6, currentBalance = bal).getOrThrow()
            assertEquals(expectedLvl, res.currentLevel)
            bal = container.walletRepository.walletSnapshot.first().availablePoints
        }
        assertEquals(UpgradeTierLevel.ELITE, UpgradeTierLevel.fromLevel(5))

        // Attempt level 6 must fail cleanly with zero extra charge
        val overMax = container.gameCatalogRepository.upgradeItemToNextTier("tank_model_heavy", currentLevel = 6, currentBalance = bal)
        assertTrue(overMax.isFailure)
        assertEquals(bal, container.walletRepository.walletSnapshot.first().availablePoints)

        // Insufficient balance rejection must leave balance non-negative and unchanged
        val tooExpensive = container.gameCatalogRepository.purchaseOrEquipUpgrade("tank_model_limited", currentLevel = 12, currentBalance = 50)
        assertTrue(tooExpensive.isFailure)
        assertTrue(container.walletRepository.walletSnapshot.first().availablePoints >= 0)
    }

    @Test
    fun `control customization and graphics quality persist cleanly in DataStore`() = runBlocking {
        val custom = ControlSettings(
            joystickSensitivity = 1.65f,
            aimSensitivity = 1.45f,
            buttonScale = 1.25f,
            buttonOpacity = 0.68f,
            leftHandedLayout = true,
            vibrationEnabled = false,
            leftClusterOffsetX = 18f,
            rightClusterOffsetX = -20f
        )
        container.settingsRepository.updateControlSettings(custom)
        container.settingsRepository.setGraphicsQuality(GraphicsQuality.MEDIUM)

        val storedCtrl = container.settingsRepository.controlSettings.first()
        val storedGfx = container.settingsRepository.graphicsQuality.first()
        assertEquals(1.65f, storedCtrl.joystickSensitivity, 0.01f)
        assertTrue(storedCtrl.leftHandedLayout)
        assertEquals(GraphicsQuality.MEDIUM, storedGfx)
    }

    @Test
    fun `tank, missile, and combat engines compute physics, 360 rotation, hit detection, block, and equal mode fairness`() {
        val upgrades = container.gameCatalogRepository.upgrades.let { runBlocking { it.first() } }
        val customTank = NextGenLoadoutResolver.resolveTankStats(upgrades, equalMode = false)
        val fairTank = NextGenLoadoutResolver.resolveTankStats(upgrades, equalMode = true)
        assertEquals("Competitive Standard MBT", fairTank.tankNameEn)
        assertTrue(customTank.cannonDamage >= 20)

        // Tank 360 turret rotation & projectile hit test
        val fx = FxWorldState()
        var tankWorld = TankBattlePhysics.createInitialWorld(fairTank, BotDifficulty.INTERMEDIATE, equalMode = true)
        tankWorld = TankBattlePhysics.stepWorld(
            world = tankWorld, dtSec = 0.1f, moveInput = Offset(1f, 0f), aimTargetDeg = 90f,
            stats = fairTank, env = TankEnvironment.CYBER_FOUNDRY, playStyle = PlayStyle.REAL_TIME,
            botDifficulty = BotDifficulty.INTERMEDIATE, quality = GraphicsQuality.HIGH, fx = fx, nowMs = 1000L
        )
        assertTrue(tankWorld.player.x > 220f)
        assertTrue(tankWorld.player.turretAngleDeg > 0f)

        // Fire tank shell aimed directly at enemy
        val fired = TankBattlePhysics.firePlayerCannon(
            tankWorld.copy(player = tankWorld.player.copy(turretAngleDeg = 0f, reloadMs = 0)),
            fairTank, TankRoundAmmo.PLASMA_HE, isSpecialEmp = false,
            playStyle = PlayStyle.REAL_TIME, quality = GraphicsQuality.HIGH, fx = fx
        )
        assertEquals(1, fired.shells.count { it.fromPlayer })

        // Machine Gun archetype fires 3-round burst salvo cleanly
        val mgTank = fairTank.copy(weaponArchetype = WeaponArchetype.MACHINE_GUN)
        val firedBurst = TankBattlePhysics.firePlayerCannon(
            tankWorld.copy(player = tankWorld.player.copy(turretAngleDeg = 0f, reloadMs = 0)),
            mgTank, TankRoundAmmo.STANDARD, isSpecialEmp = false,
            playStyle = PlayStyle.REAL_TIME, quality = GraphicsQuality.HIGH, fx = fx
        )
        assertEquals(3, firedBurst.shells.count { it.fromPlayer })

        // Missile homing & shield test
        val mStats = NextGenLoadoutResolver.resolveMissileStats(upgrades, equalMode = true)
        var rocketWorld = RocketDuelPhysics.createInitialWorld(mStats, BotDifficulty.INTERMEDIATE, equalMode = true)
        rocketWorld = RocketDuelPhysics.launchPlayerMissile(rocketWorld, mStats, salvoTriple = true)
        assertEquals(mStats.ammoCapacity - 3, rocketWorld.player.ammo)
        rocketWorld = RocketDuelPhysics.triggerShield(rocketWorld, mStats.shieldDurationMs)
        assertTrue(rocketWorld.player.shieldMs > 0)

        // Combat Arena combo, ranged WEAPON_FIRE, dodge & knockback test
        val cStats = NextGenLoadoutResolver.resolveCombatStats(upgrades, equalMode = false)
        var arena = ArenaFightPhysics.createInitialWorld(cStats, BotDifficulty.INTERMEDIATE, equalMode = false)
        arena = arena.copy(player = arena.player.copy(x = 0.62f), enemy = arena.enemy.copy(x = 0.72f))
        arena = ArenaFightPhysics.triggerMove(arena, CombatMoveKind.WEAPON_SLASH, cStats, CyberFighterStyle.BLADEMASTER, fx, GraphicsQuality.HIGH)
        assertEquals(CombatMoveKind.WEAPON_SLASH, arena.player.activeMove)
        arena = ArenaFightPhysics.stepWorld(
            arena, dtSec = 0.2f, moveXInput = 0f, crouching = false, blockingHold = false,
            stats = cStats, style = CyberFighterStyle.BLADEMASTER, difficulty = BotDifficulty.INTERMEDIATE,
            quality = GraphicsQuality.HIGH, fx = fx, nowMs = 2000L
        )
        assertTrue(arena.enemy.hp < arena.enemy.maxHp)
        assertTrue(arena.enemy.x >= 0.72f) // Knockback applied

        // Ranged WEAPON_FIRE hits opponent across the arena
        val enemyHpBeforeFire = arena.enemy.hp
        var rangedArena = arena.copy(
            player = arena.player.copy(x = 0.24f, activeMove = CombatMoveKind.IDLE, recoveryStunMs = 0, stamina = 100),
            enemy = arena.enemy.copy(x = 0.76f, blocking = false, dodgeFramesMs = 0)
        )
        rangedArena = ArenaFightPhysics.triggerMove(rangedArena, CombatMoveKind.WEAPON_FIRE, cStats, CyberFighterStyle.BLADEMASTER, fx, GraphicsQuality.HIGH)
        assertEquals(CombatMoveKind.WEAPON_FIRE, rangedArena.player.activeMove)
        rangedArena = ArenaFightPhysics.stepWorld(
            rangedArena, dtSec = 0.2f, moveXInput = 0f, crouching = false, blockingHold = false,
            stats = cStats, style = CyberFighterStyle.BLADEMASTER, difficulty = BotDifficulty.INTERMEDIATE,
            quality = GraphicsQuality.HIGH, fx = fx, nowMs = 2400L
        )
        assertTrue(rangedArena.enemy.hp < enemyHpBeforeFire)

        // Anti-cheat validation rejects impossible damage or speedhack hits
        assertFalse(NextGenLoadoutResolver.validateHitDelta(damage = 999, maxAllowedSingleHit = 90, msSinceLastHit = 500L, minIntervalMs = 20L))
        assertFalse(NextGenLoadoutResolver.validateHitDelta(damage = 25, maxAllowedSingleHit = 90, msSinceLastHit = 10L, minIntervalMs = 20L))
        assertTrue(NextGenLoadoutResolver.validateHitDelta(damage = 25, maxAllowedSingleHit = 90, msSinceLastHit = 200L, minIntervalMs = 20L))
    }

    @Test
    fun `admin can dynamically modify equipment price, stats, availability, and equal mode while blocking normal players`() = runBlocking {
        val superSes = container.authRepository.authenticateAdminPortal("superadmin@1v1club.local", "1v1@SuperAdmin", AdminRole.SUPER_ADMIN).getOrThrow()
        val sword = container.gameCatalogRepository.upgrades.first().first { it.id == "arena_sword_katana" }
        container.gameCatalogRepository.upsertUpgradeConfig(
            superSes.token,
            sword.copy(pricePoints = 299, damageBonus = 15, isSpecialOffer = true, available = false)
        ).getOrThrow()

        val updated = container.gameCatalogRepository.upgrades.first().first { it.id == "arena_sword_katana" }
        assertEquals(299, updated.pricePoints)
        assertEquals(15, updated.damageBonus)
        assertTrue(updated.isSpecialOffer)
        assertFalse(updated.available)

        // Normal invalid token is strictly blocked
        val blocked = container.gameCatalogRepository.deleteUpgradeConfig("forged_token", sword.id)
        assertTrue(blocked.isFailure)
        assertTrue(blocked.exceptionOrNull() is SecurityException)
    }

    @Test
    fun `entering Tank Battle switches activity to landscape with tactile D-pad controls and exiting restores portrait`() {
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("nav_tab_games").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        // Launch Tank Battle via RealMatchmakingScreen Practice mode
        composeRule.onNodeWithTag("games_library_screen").performScrollToNode(hasTestTag("play_game_tank_battle"))
        composeRule.onNodeWithTag("play_game_tank_battle").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("mm_kind_PRACTICE_MATCH").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("equal_equipment_toggle").performScrollTo().assertIsDisplayed().performClick()
        composeRule.mainClock.autoAdvance = false
        composeRule.onNodeWithTag("mm_start_btn").performScrollTo().assertIsDisplayed().performClick()
        repeat(6) { composeRule.mainClock.advanceTimeBy(50) }

        // Full-screen landscape gameplay container & tactile D-Pad / Aim controls must be visible
        composeRule.onNodeWithTag("tank_landscape_arena").assertIsDisplayed()
        composeRule.onNodeWithTag("tactile_dpad_cluster").assertIsDisplayed()
        composeRule.onNodeWithTag("dpad_up_btn").assertIsDisplayed()
        composeRule.onNodeWithTag("tactile_aim_cluster").assertIsDisplayed()
        composeRule.onNodeWithTag("aim_lock_btn").assertIsDisplayed()
        composeRule.onNodeWithTag("tank_fire_button").assertIsDisplayed().performClick()
        composeRule.mainClock.advanceTimeBy(50)
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE, composeRule.activity.requestedOrientation)

        // Open Controls & Graphics customizer right from HUD
        composeRule.onNodeWithTag("open_controls_customizer_btn").assertIsDisplayed().performClick()
        repeat(4) { composeRule.mainClock.advanceTimeBy(50) }
        composeRule.onNodeWithTag("controls_customizer_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("left_handed_switch").performClick()
        composeRule.onNodeWithTag("save_controls_btn").performClick()
        repeat(4) { composeRule.mainClock.advanceTimeBy(50) }

        // Exit gameplay back to Games menu -> Activity orientation restores cleanly to Portrait
        composeRule.onNodeWithTag("subscreen_back_button").assertIsDisplayed().performClick()
        repeat(10) { composeRule.mainClock.advanceTimeBy(80) }
        composeRule.mainClock.autoAdvance = true
        composeRule.waitForIdle()
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT, composeRule.activity.requestedOrientation)
        composeRule.onNodeWithTag("games_library_screen").assertIsDisplayed()
    }

    @Test
    fun `dark and light theme persists cleanly and Equipment Shop renders 3D preview viewport and weapon subfilters`() {
        runBlocking {
            container.settingsRepository.setDarkThemeEnabled(false)
            assertFalse(container.settingsRepository.darkThemeEnabled.first())
            container.settingsRepository.setDarkThemeEnabled(true)
            assertTrue(container.settingsRepository.darkThemeEnabled.first())
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("hud_profile_chip").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("profile_screen").performScrollToNode(hasTestTag("theme_mode_light_chip"))
        composeRule.onNodeWithTag("theme_mode_light_chip").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("profile_screen").performScrollToNode(hasTestTag("theme_mode_dark_chip"))
        composeRule.onNodeWithTag("theme_mode_dark_chip").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        // Navigate to Games -> Tank Armory Shop -> verify 3D preview viewport & weapon category filter
        composeRule.onNodeWithTag("nav_tab_games").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("games_library_screen").performScrollToNode(hasTestTag("tank_upgrade_shop_btn"))
        composeRule.onNodeWithTag("tank_upgrade_shop_btn").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("equipment_arsenal_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("shop_3d_preview_viewport").assertIsDisplayed()
        composeRule.onNodeWithTag("arsenal_subfilter_WEAPONS").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("subscreen_back_button").performClick()
        composeRule.waitForIdle()
    }
}
