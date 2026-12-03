package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.domain.model.*
import com.example.i18n.AppLanguage
import com.example.i18n.LocalStrings
import com.example.ui.ClubUiState
import com.example.ui.MatchSetup
import com.example.ui.components.*
import com.example.ui.games.*
import com.example.ui.games3d.Combat3dSceneMappers
import com.example.ui.games3d.Gl3dViewport
import com.example.ui.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

@Composable
fun GameRocketDuelScreen(
    state: ClubUiState,
    setup: MatchSetup,
    onPurchaseOrEquipUpgrade: (String) -> Unit,
    onUpgradeNextTier: (String) -> Unit = {},
    onToggleEquip: (String) -> Unit = {},
    onUpdateControls: (ControlSettings) -> Unit = {},
    onSetGraphicsQuality: (GraphicsQuality) -> Unit = {},
    onPublishScore: (score: Int, seq: Long) -> Unit = { _, _ -> },
    remoteOpponentScore: Int? = null,
    onSettleMatch: (playerScore: Int, opponentScore: Int) -> MatchRecord?,
    onClaimOnlineTimeout: (String) -> Unit = {},
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val s = LocalStrings.current
    val lang = state.language
    val isAr = lang == AppLanguage.AR
    val isOnlinePvp = !setup.matchSessionId.isNullOrBlank()
    val botDifficulty = setup.bot?.difficulty ?: BotDifficulty.INTERMEDIATE
    val oppName = setup.opponentName?.takeIf { it.isNotBlank() }
        ?: setup.bot?.let { if (isAr) it.nameAr else it.nameEn }
        ?: if (isOnlinePvp) (if (isAr) "الخصم" else "Opponent") else (if (isAr) "تدريب فردي" else "Practice Target")

    val equalMode = setup.equalEquipmentMode || (state.games.firstOrNull { it.id == GameId.ROCKET_DUEL }?.equalEquipmentMode == true)
    val stats = remember(state.upgrades, equalMode) {
        NextGenLoadoutResolver.resolveMissileStats(state.upgrades, equalMode)
    }

    var showArmory by remember { mutableStateOf(false) }
    var showCustomizer by remember { mutableStateOf(false) }
    var zone by remember { mutableStateOf(SpaceZone.ORBITAL_RIFT) }
    var camYaw by remember { mutableFloatStateOf(0f) }
    var camPitch by remember { mutableFloatStateOf(42f) }
    var sessionKey by remember { mutableIntStateOf(0) }

    // Landscape only during active gameplay (Portrait inside Armory)
    ActionGameOrientationEffect(landscape = !showArmory)

    val fx = remember(sessionKey) { FxWorldState() }
    var world by remember(sessionKey, stats, equalMode) {
        mutableStateOf(RocketDuelPhysics.createInitialWorld(stats, botDifficulty, equalMode))
    }
    var settledRecord by remember(sessionKey) { mutableStateOf<MatchRecord?>(null) }
    var moveVec by remember { mutableStateOf(androidx.compose.ui.geometry.Offset.Zero) }
    var aimAngleDeg by remember(sessionKey) { mutableFloatStateOf(0f) }
    var parallaxShift by remember(sessionKey) { mutableFloatStateOf(0f) }
    var frameCounter by remember(sessionKey) { mutableLongStateOf(0L) }

    LaunchedEffect(sessionKey, isOnlinePvp) {
        if (!isOnlinePvp) return@LaunchedEffect
        var seq = 1L
        while (isActive && settledRecord == null) {
            delay(1500)
            onPublishScore(world.player.hp, seq++)
        }
    }

    LaunchedEffect(sessionKey, showArmory, settledRecord, stats) {
        if (showArmory || settledRecord != null) return@LaunchedEffect
        var lastNs = 0L
        while (isActive && settledRecord == null && !showArmory) {
            withFrameNanos { nowNs ->
                if (lastNs == 0L) lastNs = nowNs
                val dt = ((nowNs - lastNs) / 1_000_000_000f).coerceIn(0.008f, 0.05f)
                lastNs = nowNs
                parallaxShift += dt * 4.5f
                fx.step(dt)
                val next = RocketDuelPhysics.stepWorld(
                    world = world,
                    dtSec = dt,
                    moveInput = moveVec,
                    aimAngleDeg = aimAngleDeg,
                    stats = stats,
                    difficulty = botDifficulty,
                    quality = state.graphicsQuality,
                    fx = fx,
                    nowMs = System.currentTimeMillis()
                )
                world = next
                frameCounter++
                if (next.player.hp <= 0 || next.enemy.hp <= 0 || next.matchTimerSec <= 0) {
                    onPublishScore(next.player.hp, 9999L)
                    settledRecord = onSettleMatch(next.player.hp, next.enemy.hp)
                }
            }
        }
    }

    if (showArmory) {
        EsportsScreenBackground {
            Column(modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
                EquipmentShopAndInventoryScreen(
                    state = state,
                    initialTab = ArsenalTab.MISSILE_ARSENAL,
                    onPurchaseOrEquip = onPurchaseOrEquipUpgrade,
                    onUpgradeNextTier = onUpgradeNextTier,
                    onToggleEquip = onToggleEquip,
                    onBack = { showArmory = false }
                )
            }
        }
        return
    }

    val ctrl = state.controlSettings
    val leftHanded = ctrl.leftHandedLayout
    val dpadKeySize = (50f * ctrl.buttonScale).dp
    val btnSize = (62f * ctrl.buttonScale).dp

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianGraphite)
            .testTag("rocket_landscape_arena")
    ) {
        val scene3d = remember(frameCounter, zone, state.graphicsQuality) {
            Combat3dSceneMappers.mapRocketDuelTo3d(world, stats, zone, state.graphicsQuality, fx)
        }
        Gl3dViewport(
            scene = scene3d,
            cameraYawDeg = camYaw,
            cameraPitchDeg = camPitch,
            onCameraOrbit = { dy, dp ->
                camYaw = (camYaw + dy) % 360f
                camPitch = (camPitch + dp).coerceIn(18f, 75f)
            },
            modifier = Modifier.fillMaxSize(),
            testTag = "rocket_3d_gl_viewport"
        )

        // Top Translucent Esports HUD
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(DeepNavySurface.copy(alpha = 0.8f))
                        .testTag("subscreen_back_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = s.back, tint = PureWhite)
                }
                Column(modifier = Modifier.width(155.dp)) {
                    Text(
                        text = "${if (isAr) stats.modelNameAr else stats.modelNameEn} (${world.player.hp})",
                        style = MaterialTheme.typography.labelMedium,
                        color = ElectricCyan,
                        maxLines = 1
                    )
                    LinearProgressIndicator(
                        progress = { world.player.hp / world.player.maxHp.coerceAtLeast(1).toFloat() },
                        modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                        color = EmeraldWin,
                        trackColor = SubtleDivider
                    )
                }
            }

            Surface(
                color = ObsidianGraphite.copy(alpha = 0.78f),
                border = BorderStroke(1.dp, if (equalMode) EmeraldWin else ElectricPurple),
                shape = RoundedCornerShape(12.dp)
            ) {
                Row(modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("${world.matchTimerSec}s", style = MaterialTheme.typography.titleSmall, color = PureWhite)
                    Text("AMMO ${world.player.ammo}/${world.player.maxAmmo}", style = MaterialTheme.typography.labelSmall, color = AmberGold)
                    Text(if (equalMode) "FAIR" else "${world.telemetry.pingMs}ms", style = MaterialTheme.typography.labelSmall, color = EmeraldWin)
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Column(modifier = Modifier.width(135.dp), horizontalAlignment = Alignment.End) {
                    val liveSuffix = if (isOnlinePvp && remoteOpponentScore != null) " • LIVE $remoteOpponentScore" else ""
                    Text("$oppName (${world.enemy.hp})$liveSuffix", style = MaterialTheme.typography.labelMedium, color = CrimsonAlert, maxLines = 1)
                    LinearProgressIndicator(
                        progress = { world.enemy.hp / world.enemy.maxHp.coerceAtLeast(1).toFloat() },
                        modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                        color = CrimsonAlert,
                        trackColor = SubtleDivider
                    )
                }
                IconButton(
                    onClick = { zone = if (zone == SpaceZone.ORBITAL_RIFT) SpaceZone.SOLAR_CORONA else SpaceZone.ORBITAL_RIFT },
                    modifier = Modifier.size(48.dp).clip(RoundedCornerShape(12.dp)).background(DeepNavySurface.copy(alpha = 0.78f))
                ) { Icon(Icons.Default.Public, contentDescription = "Zone", tint = ElectricBlue) }
                IconButton(
                    onClick = { showArmory = true },
                    modifier = Modifier.size(48.dp).clip(RoundedCornerShape(12.dp)).background(DeepNavySurface.copy(alpha = 0.78f)).testTag("rocket_armory_btn")
                ) { Icon(Icons.Default.RocketLaunch, contentDescription = s.upgradeShop, tint = AmberGold) }
                IconButton(
                    onClick = { showCustomizer = true },
                    modifier = Modifier.size(48.dp).clip(RoundedCornerShape(12.dp)).background(DeepNavySurface.copy(alpha = 0.78f)).testTag("open_controls_customizer_btn")
                ) { Icon(Icons.Default.Tune, contentDescription = "Controls", tint = ElectricCyan) }
            }
        }

        val rec = settledRecord
        if (rec != null) {
            Box(modifier = Modifier.fillMaxSize().background(ObsidianGraphite.copy(alpha = 0.85f)).padding(24.dp), contentAlignment = Alignment.Center) {
                Box(modifier = Modifier.widthIn(max = 520.dp)) {
                    val mSessionId = setup.matchSessionId?.takeIf { it.isNotBlank() }
                    MatchSettlementCard(
                        record = rec,
                        onPlayAgain = { sessionKey++ },
                        onExit = onBack,
                        onlineSettlement = if (mSessionId != null) state.lastOnlineSettlement else null,
                        onClaimTimeout = mSessionId?.let { id -> { onClaimOnlineTimeout(id) } }
                    )
                }
            }
        } else {
            val moveCluster: @Composable () -> Unit = {
                TactileDirectionalPad(
                    keySizeDp = dpadKeySize,
                    sensitivity = ctrl.joystickSensitivity,
                    opacity = ctrl.buttonOpacity,
                    accentColor = ElectricCyan,
                    vibrationEnabled = ctrl.vibrationEnabled,
                    showVerticalKeys = true,
                    onVectorChange = { moveVec = it }
                )
            }
            val actionCluster: @Composable () -> Unit = {
                Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            GamingTactileButton(
                                label = if (isAr) "درع" else "SHIELD",
                                icon = Icons.Default.Shield,
                                color = ElectricBlue,
                                sizeDp = btnSize * 0.85f,
                                opacity = ctrl.buttonOpacity,
                                enabled = world.player.shieldCooldownMs == 0,
                                vibrationEnabled = ctrl.vibrationEnabled,
                                testTag = "rocket_shield_btn",
                                onClick = { world = RocketDuelPhysics.triggerShield(world, stats.shieldDurationMs) }
                            )
                            GamingTactileButton(
                                label = if (isAr) "تلقيم" else "RELOAD",
                                icon = Icons.Default.Refresh,
                                color = SoftSilver,
                                sizeDp = btnSize * 0.85f,
                                opacity = ctrl.buttonOpacity,
                                vibrationEnabled = ctrl.vibrationEnabled,
                                onClick = { world = RocketDuelPhysics.manualReload(world, stats) }
                            )
                        }
                        GamingTactileButton(
                            label = if (isAr) "رشقة x3" else "SALVO x3",
                            icon = Icons.Default.Flare,
                            color = ElectricPurpleGlow,
                            sizeDp = btnSize * 0.88f,
                            opacity = ctrl.buttonOpacity,
                            enabled = world.player.ammo >= 3 && world.player.reloadMs == 0,
                            vibrationEnabled = ctrl.vibrationEnabled,
                            onClick = { world = RocketDuelPhysics.launchPlayerMissile(world, stats, salvoTriple = true) }
                        )
                    }

                    TactileAimControlCluster(
                        angleDeg = aimAngleDeg,
                        targetLocked = world.targetLocked,
                        isAr = isAr,
                        keySizeDp = (50f * ctrl.buttonScale).dp,
                        sensitivity = ctrl.aimSensitivity,
                        opacity = ctrl.buttonOpacity,
                        accentColor = AmberGold,
                        vibrationEnabled = ctrl.vibrationEnabled,
                        onRotateDelta = { aimAngleDeg += it },
                        onToggleLock = { world = world.copy(targetLocked = !world.targetLocked) }
                    )

                    GamingTactileButton(
                        label = s.fireWeapon,
                        icon = Icons.Default.RocketLaunch,
                        color = CrimsonAlert,
                        sizeDp = btnSize * 1.15f,
                        opacity = ctrl.buttonOpacity,
                        enabled = world.player.ammo > 0 && world.player.reloadMs == 0,
                        vibrationEnabled = ctrl.vibrationEnabled,
                        badge = "${world.player.ammo}",
                        testTag = "rocket_fire_btn",
                        onClick = { world = RocketDuelPhysics.launchPlayerMissile(world, stats, salvoTriple = false) }
                    )
                }
            }

            Box(
                modifier = Modifier
                    .align(if (leftHanded) Alignment.BottomEnd else Alignment.BottomStart)
                    .padding(14.dp)
                    .offset(x = ctrl.leftClusterOffsetX.dp, y = ctrl.leftClusterOffsetY.dp)
            ) { moveCluster() }

            Box(
                modifier = Modifier
                    .align(if (leftHanded) Alignment.BottomStart else Alignment.BottomEnd)
                    .padding(14.dp)
                    .offset(x = ctrl.rightClusterOffsetX.dp, y = ctrl.rightClusterOffsetY.dp)
            ) { actionCluster() }
        }
    }

    if (showCustomizer) {
        ControlsAndGraphicsCustomizerDialog(
            language = lang,
            controlSettings = ctrl,
            graphicsQuality = state.graphicsQuality,
            onUpdateControls = onUpdateControls,
            onSetGraphicsQuality = onSetGraphicsQuality,
            onDismiss = { showCustomizer = false }
        )
    }
}
