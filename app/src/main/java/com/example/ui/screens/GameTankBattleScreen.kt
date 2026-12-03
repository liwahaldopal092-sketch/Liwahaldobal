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
import androidx.compose.ui.geometry.Offset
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GameTankBattleScreen(
    state: ClubUiState,
    setup: MatchSetup,
    initialShopOpen: Boolean = false,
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
        ?: if (isOnlinePvp) (if (isAr) "الخصم" else "Opponent") else (if (isAr) "هدف تدريبي" else "Practice Target")

    val equalMode = setup.equalEquipmentMode || (state.games.firstOrNull { it.id == GameId.TANK_BATTLE }?.equalEquipmentMode == true)
    val stats = remember(state.upgrades, equalMode) {
        NextGenLoadoutResolver.resolveTankStats(state.upgrades, equalMode)
    }

    var showArmoryTab by remember(initialShopOpen) { mutableStateOf(initialShopOpen) }
    var showCustomizer by remember { mutableStateOf(false) }
    var selectedEnv by remember { mutableStateOf(TankEnvironment.CYBER_FOUNDRY) }
    var selectedAmmo by remember { mutableStateOf(TankRoundAmmo.STANDARD) }
    var playStyle by remember(setup.playStyle) { mutableStateOf(setup.playStyle) }
    var overviewZoom by remember { mutableStateOf(false) }
    var camYaw by remember { mutableFloatStateOf(0f) }
    var camPitch by remember { mutableFloatStateOf(40f) }
    var sessionKey by remember { mutableIntStateOf(0) }

    // Switch to Landscape only during active Tank combat; keep Garage/Armory in Portrait
    ActionGameOrientationEffect(landscape = !showArmoryTab)

    val fx = remember(sessionKey) { FxWorldState() }
    var world by remember(sessionKey, stats, equalMode) {
        mutableStateOf(TankBattlePhysics.createInitialWorld(stats, botDifficulty, equalMode))
    }
    var settledRecord by remember(sessionKey) { mutableStateOf<MatchRecord?>(null) }
    var moveVector by remember { mutableStateOf(Offset.Zero) }
    var aimTargetDeg by remember(sessionKey) { mutableFloatStateOf(0f) }
    var aimLocked by remember(sessionKey) { mutableStateOf(true) }
    var frameCounter by remember(sessionKey) { mutableLongStateOf(0L) }

    LaunchedEffect(sessionKey, isOnlinePvp) {
        if (!isOnlinePvp) return@LaunchedEffect
        var seq = 1L
        while (isActive && settledRecord == null) {
            delay(1500)
            onPublishScore(world.player.hp + world.player.armor, seq++)
        }
    }

    LaunchedEffect(sessionKey, showArmoryTab, settledRecord, stats, selectedEnv, playStyle) {
        if (showArmoryTab || settledRecord != null) return@LaunchedEffect
        var lastNs = 0L
        while (isActive && settledRecord == null && !showArmoryTab) {
            withFrameNanos { nowNs ->
                if (lastNs == 0L) lastNs = nowNs
                val dt = ((nowNs - lastNs) / 1_000_000_000f).coerceIn(0.008f, 0.05f)
                lastNs = nowNs
                fx.step(dt)
                if (aimLocked) {
                    val lockDeg = kotlin.math.atan2(world.enemy.y - world.player.y, world.enemy.x - world.player.x) * 180f / kotlin.math.PI.toFloat()
                    aimTargetDeg = lockDeg
                }
                val next = TankBattlePhysics.stepWorld(
                    world = world,
                    dtSec = dt,
                    moveInput = moveVector,
                    aimTargetDeg = aimTargetDeg,
                    stats = stats,
                    env = selectedEnv,
                    playStyle = playStyle,
                    botDifficulty = botDifficulty,
                    quality = state.graphicsQuality,
                    fx = fx,
                    nowMs = System.currentTimeMillis()
                )
                world = next
                frameCounter++
                if (next.player.hp <= 0 || next.enemy.hp <= 0 || next.timerSec <= 0) {
                    val myFinal = next.player.hp + next.player.armor
                    val oppFinal = next.enemy.hp + next.enemy.armor
                    onPublishScore(myFinal, 9999L)
                    settledRecord = onSettleMatch(myFinal, oppFinal)
                }
            }
        }
    }

    if (showArmoryTab) {
        EsportsScreenBackground {
            Column(modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
                EquipmentShopAndInventoryScreen(
                    state = state,
                    initialTab = ArsenalTab.TANK_GARAGE,
                    onPurchaseOrEquip = onPurchaseOrEquipUpgrade,
                    onUpgradeNextTier = onUpgradeNextTier,
                    onToggleEquip = onToggleEquip,
                    onBack = { if (initialShopOpen) onBack() else showArmoryTab = false }
                )
            }
        }
        return
    }

    val ctrl = state.controlSettings
    val leftHanded = ctrl.leftHandedLayout
    val dpadKeySize = (50f * ctrl.buttonScale).dp
    val btnSize = (64f * ctrl.buttonScale).dp

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianGraphite)
            .testTag("tank_landscape_arena")
    ) {
        val scene3d = remember(frameCounter, selectedEnv, overviewZoom, state.graphicsQuality) {
            Combat3dSceneMappers.mapTankWorldTo3d(world, stats, selectedEnv, state.graphicsQuality, fx, overviewZoom)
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
            testTag = "tank_3d_gl_viewport"
        )

        // Top Translucent Esports HUD + Radar
        FlowRow(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(DeepNavySurface.copy(alpha = 0.82f))
                        .testTag("subscreen_back_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = s.back, tint = PureWhite)
                }
                Column(modifier = Modifier.width(165.dp)) {
                    Text(
                        text = "${if (isAr) stats.tankNameAr else stats.tankNameEn} • HP ${world.player.hp} | ARM ${world.player.armor}",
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
                border = BorderStroke(1.dp, if (equalMode) EmeraldWin else ElectricBlue),
                shape = RoundedCornerShape(12.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Canvas(modifier = Modifier.size(width = 48.dp, height = 28.dp)) {
                        drawRect(DeepNavySurface)
                        drawCircle(ElectricCyan, radius = 3.dp.toPx(), center = Offset(world.player.x / TANK_WORLD_W * size.width, world.player.y / TANK_WORLD_H * size.height))
                        drawCircle(CrimsonAlert, radius = 3.dp.toPx(), center = Offset(world.enemy.x / TANK_WORLD_W * size.width, world.enemy.y / TANK_WORLD_H * size.height))
                    }
                    Text("${world.timerSec}s", style = MaterialTheme.typography.titleSmall, color = PureWhite)
                    Text(
                        text = if (equalMode) "FAIR" else "${world.telemetry.pingMs}ms",
                        style = MaterialTheme.typography.labelSmall,
                        color = EmeraldWin
                    )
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
                    onClick = {
                        val envs = TankEnvironment.entries
                        selectedEnv = envs[(selectedEnv.ordinal + 1) % envs.size]
                    },
                    modifier = Modifier.size(48.dp).clip(RoundedCornerShape(12.dp)).background(DeepNavySurface.copy(alpha = 0.78f))
                ) { Icon(Icons.Default.Landscape, contentDescription = s.mapSelect, tint = AmberGold) }
                IconButton(
                    onClick = { overviewZoom = !overviewZoom },
                    modifier = Modifier.size(48.dp).clip(RoundedCornerShape(12.dp)).background(DeepNavySurface.copy(alpha = 0.78f))
                ) { Icon(Icons.Default.ZoomOutMap, contentDescription = "Camera Zoom", tint = if (overviewZoom) ElectricCyan else SoftSilver) }
                IconButton(
                    onClick = { showArmoryTab = true },
                    modifier = Modifier.size(48.dp).clip(RoundedCornerShape(12.dp)).background(DeepNavySurface.copy(alpha = 0.78f)).testTag("tank_garage_hud_btn")
                ) { Icon(Icons.Default.Build, contentDescription = s.upgradeShop, tint = ElectricBlue) }
                IconButton(
                    onClick = { showCustomizer = true },
                    modifier = Modifier.size(48.dp).clip(RoundedCornerShape(12.dp)).background(DeepNavySurface.copy(alpha = 0.78f)).testTag("open_controls_customizer_btn")
                ) { Icon(Icons.Default.Tune, contentDescription = "Controls", tint = ElectricCyan) }
            }
        }

        val finalRec = settledRecord
        if (finalRec != null) {
            Box(modifier = Modifier.fillMaxSize().background(ObsidianGraphite.copy(alpha = 0.85f)).padding(24.dp), contentAlignment = Alignment.Center) {
                Box(modifier = Modifier.widthIn(max = 520.dp)) {
                    val mSessionId = setup.matchSessionId?.takeIf { it.isNotBlank() }
                    MatchSettlementCard(
                        record = finalRec,
                        onPlayAgain = { sessionKey++ },
                        onExit = onBack,
                        onlineSettlement = if (mSessionId != null) state.lastOnlineSettlement else null,
                        onClaimTimeout = mSessionId?.let { id -> { onClaimOnlineTimeout(id) } }
                    )
                }
            }
        } else {
            val moveCluster: @Composable () -> Unit = {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Surface(
                        onClick = {
                            val ammos = TankRoundAmmo.entries
                            selectedAmmo = ammos[(selectedAmmo.ordinal + 1) % ammos.size]
                        },
                        color = ObsidianGraphite.copy(alpha = 0.78f),
                        border = BorderStroke(1.dp, selectedAmmo.color),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            text = if (isAr) selectedAmmo.titleAr else selectedAmmo.titleEn,
                            style = MaterialTheme.typography.labelSmall,
                            color = selectedAmmo.color,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    TactileDirectionalPad(
                        keySizeDp = dpadKeySize,
                        sensitivity = ctrl.joystickSensitivity,
                        opacity = ctrl.buttonOpacity,
                        accentColor = ElectricCyan,
                        vibrationEnabled = ctrl.vibrationEnabled,
                        showVerticalKeys = true,
                        onVectorChange = { moveVector = it }
                    )
                }
            }

            val aimCluster: @Composable () -> Unit = {
                Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        GamingTactileButton(
                            label = "EMP",
                            icon = Icons.Default.Flare,
                            color = AmberGold,
                            sizeDp = btnSize * 0.84f,
                            opacity = ctrl.buttonOpacity,
                            enabled = world.player.specialCooldownMs == 0,
                            vibrationEnabled = ctrl.vibrationEnabled,
                            badge = if (world.player.specialCooldownMs > 0) "${world.player.specialCooldownMs / 1000}s" else null,
                            testTag = "tank_special_btn",
                            onClick = {
                                world = TankBattlePhysics.firePlayerCannon(
                                    world, stats, selectedAmmo, isSpecialEmp = true,
                                    playStyle = playStyle, quality = state.graphicsQuality, fx = fx
                                )
                            }
                        )
                        GamingTactileButton(
                            label = if (isAr) "سلاح" else "AMMO",
                            icon = Icons.Default.SwapHoriz,
                            color = selectedAmmo.color,
                            sizeDp = btnSize * 0.78f,
                            opacity = ctrl.buttonOpacity,
                            vibrationEnabled = ctrl.vibrationEnabled,
                            onClick = {
                                val ammos = TankRoundAmmo.entries
                                selectedAmmo = ammos[(selectedAmmo.ordinal + 1) % ammos.size]
                            }
                        )
                        GamingTactileButton(
                            label = if (isAr) "تلقيم" else "RELOAD",
                            icon = Icons.Default.Refresh,
                            color = ElectricCyan,
                            sizeDp = btnSize * 0.78f,
                            opacity = ctrl.buttonOpacity,
                            vibrationEnabled = ctrl.vibrationEnabled,
                            onClick = {
                                world = world.copy(player = world.player.copy(reloadMs = 0))
                            }
                        )
                        GamingTactileButton(
                            label = if (playStyle == PlayStyle.REAL_TIME) "RT" else "TURN",
                            icon = Icons.Default.Sync,
                            color = ElectricPurpleGlow,
                            sizeDp = btnSize * 0.75f,
                            opacity = ctrl.buttonOpacity,
                            vibrationEnabled = ctrl.vibrationEnabled,
                            onClick = { playStyle = if (playStyle == PlayStyle.REAL_TIME) PlayStyle.TURN_BASED else PlayStyle.REAL_TIME }
                        )
                    }

                    TactileAimControlCluster(
                        angleDeg = aimTargetDeg,
                        targetLocked = aimLocked,
                        isAr = isAr,
                        keySizeDp = (50f * ctrl.buttonScale).dp,
                        sensitivity = ctrl.aimSensitivity,
                        opacity = ctrl.buttonOpacity,
                        accentColor = AmberGold,
                        vibrationEnabled = ctrl.vibrationEnabled,
                        onRotateDelta = { delta ->
                            aimLocked = false
                            aimTargetDeg = TankBattlePhysics.normalizeAngleDeg(aimTargetDeg + delta)
                        },
                        onToggleLock = { aimLocked = !aimLocked }
                    )

                    GamingTactileButton(
                        label = s.fireWeapon,
                        icon = Icons.Default.GpsFixed,
                        color = selectedAmmo.color,
                        sizeDp = btnSize * 1.15f,
                        opacity = ctrl.buttonOpacity,
                        enabled = world.player.reloadMs == 0,
                        vibrationEnabled = ctrl.vibrationEnabled,
                        badge = if (world.player.reloadMs > 0) "${world.player.reloadMs / 100}" else null,
                        testTag = "tank_fire_button",
                        onClick = {
                            world = TankBattlePhysics.firePlayerCannon(
                                world, stats, selectedAmmo, isSpecialEmp = false,
                                playStyle = playStyle, quality = state.graphicsQuality, fx = fx
                            )
                        }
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
            ) { aimCluster() }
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

@Composable
fun TankUpgradeShopContent(
    upgrades: List<UpgradeItem>,
    playerLevel: Int,
    availablePoints: Int,
    language: AppLanguage,
    onPurchaseOrEquip: (String) -> Unit
) {
    EquipmentShopAndInventoryScreen(
        state = ClubUiState(
            language = language,
            currentUser = PlayerAccount(
                id = "", username = "", displayNameAr = "", displayNameEn = "",
                email = "", phone = "", level = playerLevel, xp = 0, eloRating = 1200,
                wins = 0, losses = 0, winStreak = 0, lossStreak = 0,
                favoriteGame = GameId.TANK_BATTLE, avatarTag = "1V1"
            ),
            upgrades = upgrades,
            wallet = WalletSnapshot(availablePoints, availablePoints, 0, 0, 0, 0, "")
        ),
        initialTab = ArsenalTab.TANK_GARAGE,
        onPurchaseOrEquip = onPurchaseOrEquip,
        onUpgradeNextTier = onPurchaseOrEquip,
        onToggleEquip = onPurchaseOrEquip
    )
}
