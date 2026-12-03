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

@Composable
fun GameArenaFightScreen(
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

    val equalMode = setup.equalEquipmentMode || (state.games.firstOrNull { it.id == GameId.ARENA_FIGHT }?.equalEquipmentMode == true)
    val stats = remember(state.upgrades, equalMode) {
        NextGenLoadoutResolver.resolveCombatStats(state.upgrades, equalMode)
    }

    var showUpgrades by remember { mutableStateOf(false) }
    var showCustomizer by remember { mutableStateOf(false) }
    var fighterStyle by remember { mutableStateOf(CyberFighterStyle.BLADEMASTER) }
    var stage by remember { mutableStateOf(ArenaStageTheme.NEON_COLOSSEUM) }
    var camYaw by remember { mutableFloatStateOf(0f) }
    var camPitch by remember { mutableFloatStateOf(26f) }
    var sessionKey by remember { mutableIntStateOf(0) }

    // Landscape only inside Combat Arena gameplay; Portrait inside Weapons/Armor Armory
    ActionGameOrientationEffect(landscape = !showUpgrades)

    val fx = remember(sessionKey) { FxWorldState() }
    var world by remember(sessionKey, stats, equalMode) {
        mutableStateOf(ArenaFightPhysics.createInitialWorld(stats, botDifficulty, equalMode))
    }
    var settledRecord by remember(sessionKey) { mutableStateOf<MatchRecord?>(null) }
    var moveVec by remember { mutableStateOf(Offset.Zero) }
    var blockingHold by remember { mutableStateOf(false) }
    var frameCounter by remember(sessionKey) { mutableLongStateOf(0L) }

    LaunchedEffect(sessionKey, isOnlinePvp) {
        if (!isOnlinePvp) return@LaunchedEffect
        var seq = 1L
        while (isActive && settledRecord == null) {
            delay(1500)
            onPublishScore(world.player.hp, seq++)
        }
    }

    LaunchedEffect(sessionKey, showUpgrades, settledRecord, stats, fighterStyle) {
        if (showUpgrades || settledRecord != null) return@LaunchedEffect
        var lastNs = 0L
        while (isActive && settledRecord == null && !showUpgrades) {
            withFrameNanos { nowNs ->
                if (lastNs == 0L) lastNs = nowNs
                val dt = ((nowNs - lastNs) / 1_000_000_000f).coerceIn(0.008f, 0.05f)
                lastNs = nowNs
                fx.step(dt)
                if (moveVec.y < -0.55f) {
                    world = ArenaFightPhysics.jump(world)
                }
                val next = ArenaFightPhysics.stepWorld(
                    world = world,
                    dtSec = dt,
                    moveXInput = moveVec.x,
                    crouching = moveVec.y > 0.45f,
                    blockingHold = blockingHold,
                    stats = stats,
                    style = fighterStyle,
                    difficulty = botDifficulty,
                    quality = state.graphicsQuality,
                    fx = fx,
                    nowMs = System.currentTimeMillis()
                )
                world = next
                frameCounter++
                if (next.player.hp <= 0 || next.enemy.hp <= 0 || next.stageTimerSec <= 0) {
                    onPublishScore(next.player.hp, 9999L)
                    settledRecord = onSettleMatch(next.player.hp, next.enemy.hp)
                }
            }
        }
    }

    if (showUpgrades) {
        EsportsScreenBackground {
            Column(modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
                EquipmentShopAndInventoryScreen(
                    state = state,
                    initialTab = ArsenalTab.COMBAT_GEAR,
                    onPurchaseOrEquip = onPurchaseOrEquipUpgrade,
                    onUpgradeNextTier = onUpgradeNextTier,
                    onToggleEquip = onToggleEquip,
                    onBack = { showUpgrades = false }
                )
            }
        }
        return
    }

    val ctrl = state.controlSettings
    val leftHanded = ctrl.leftHandedLayout
    val dpadKeySize = (48f * ctrl.buttonScale).dp
    val btnSize = (56f * ctrl.buttonScale).dp

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianGraphite)
            .testTag("arena_landscape_arena")
    ) {
        val scene3d = remember(frameCounter, fighterStyle, stage, state.graphicsQuality) {
            Combat3dSceneMappers.mapArenaFightTo3d(world, stats, fighterStyle, stage, state.graphicsQuality, fx)
        }
        Gl3dViewport(
            scene = scene3d,
            cameraYawDeg = camYaw,
            cameraPitchDeg = camPitch,
            onCameraOrbit = { dy, dp ->
                camYaw = (camYaw + dy).coerceIn(-65f, 65f)
                camPitch = (camPitch + dp).coerceIn(14f, 60f)
            },
            modifier = Modifier.fillMaxSize(),
            testTag = "arena_3d_gl_viewport"
        )

        // Top Translucent Fighter HUD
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
                        .background(DeepNavySurface.copy(alpha = 0.82f))
                        .testTag("subscreen_back_button")
                ) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = s.back, tint = PureWhite) }

                Column(modifier = Modifier.width(170.dp)) {
                    val selfName = state.currentUser?.username?.takeIf { it.isNotBlank() } ?: if (isAr) "اللاعب" else "Player"
                    Text(
                        text = "$selfName (${world.player.hp} HP • STA ${world.player.stamina})",
                        style = MaterialTheme.typography.labelSmall,
                        color = PureWhite,
                        maxLines = 1
                    )
                    LinearProgressIndicator(
                        progress = { world.player.hp / world.player.maxHp.coerceAtLeast(1).toFloat() },
                        modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                        color = EmeraldWin,
                        trackColor = SubtleDivider
                    )
                    Spacer(Modifier.height(2.dp))
                    LinearProgressIndicator(
                        progress = { world.player.energy / 100f },
                        modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)),
                        color = AmberGold,
                        trackColor = SubtleDivider
                    )
                }
            }

            Surface(
                color = ObsidianGraphite.copy(alpha = 0.78f),
                border = BorderStroke(1.dp, if (equalMode) EmeraldWin else fighterStyle.accent),
                shape = RoundedCornerShape(12.dp)
            ) {
                Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("${world.stageTimerSec}s • ${if (equalMode) "FAIR" else "${world.telemetry.pingMs}ms"}", style = MaterialTheme.typography.labelMedium, color = PureWhite)
                    Text(
                        text = if (isAr) world.statusLogAr else world.statusLogEn,
                        style = MaterialTheme.typography.labelSmall,
                        color = AmberGold,
                        maxLines = 1
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Column(modifier = Modifier.width(135.dp), horizontalAlignment = Alignment.End) {
                    val liveSuffix = if (isOnlinePvp && remoteOpponentScore != null) " • LIVE $remoteOpponentScore" else ""
                    Text("$oppName (${world.enemy.hp})$liveSuffix", style = MaterialTheme.typography.labelSmall, color = CrimsonAlert, maxLines = 1)
                    LinearProgressIndicator(
                        progress = { world.enemy.hp / world.enemy.maxHp.coerceAtLeast(1).toFloat() },
                        modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                        color = CrimsonAlert,
                        trackColor = SubtleDivider
                    )
                }
                IconButton(
                    onClick = {
                        val styles = CyberFighterStyle.entries
                        fighterStyle = styles[(fighterStyle.ordinal + 1) % styles.size]
                        stage = if (stage == ArenaStageTheme.NEON_COLOSSEUM) ArenaStageTheme.CYBER_DOJO else ArenaStageTheme.NEON_COLOSSEUM
                    },
                    modifier = Modifier.size(48.dp).clip(RoundedCornerShape(12.dp)).background(DeepNavySurface.copy(alpha = 0.78f))
                ) { Icon(Icons.Default.SportsMartialArts, contentDescription = "Style", tint = ElectricPurpleGlow) }
                IconButton(
                    onClick = { showUpgrades = true },
                    modifier = Modifier.size(48.dp).clip(RoundedCornerShape(12.dp)).background(DeepNavySurface.copy(alpha = 0.78f)).testTag("arena_armory_btn")
                ) { Icon(Icons.Default.Shield, contentDescription = s.upgradeShop, tint = AmberGold) }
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
            val leftCluster: @Composable () -> Unit = {
                Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TactileDirectionalPad(
                        keySizeDp = dpadKeySize,
                        sensitivity = ctrl.joystickSensitivity,
                        opacity = ctrl.buttonOpacity,
                        accentColor = fighterStyle.accent,
                        vibrationEnabled = ctrl.vibrationEnabled,
                        showVerticalKeys = true,
                        upLabel = if (isAr) "قفز" else "UP",
                        downLabel = if (isAr) "انحناء" else "DN",
                        onVectorChange = { moveVec = it }
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        GamingTactileButton(
                            label = if (isAr) "قفز" else "JUMP",
                            icon = Icons.Default.ArrowUpward,
                            color = ElectricBlue,
                            sizeDp = btnSize * 0.86f,
                            opacity = ctrl.buttonOpacity,
                            vibrationEnabled = ctrl.vibrationEnabled,
                            onClick = { world = ArenaFightPhysics.jump(world) }
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            GamingTactileButton(
                                label = "◀",
                                icon = Icons.Default.ChevronLeft,
                                color = SoftSilver,
                                sizeDp = btnSize * 0.86f,
                                opacity = ctrl.buttonOpacity,
                                vibrationEnabled = ctrl.vibrationEnabled,
                                onClick = { world = ArenaFightPhysics.dodge(world, -1, fx, state.graphicsQuality) }
                            )
                            GamingTactileButton(
                                label = "▶",
                                icon = Icons.Default.ChevronRight,
                                color = SoftSilver,
                                sizeDp = btnSize * 0.86f,
                                opacity = ctrl.buttonOpacity,
                                vibrationEnabled = ctrl.vibrationEnabled,
                                onClick = { world = ArenaFightPhysics.dodge(world, 1, fx, state.graphicsQuality) }
                            )
                        }
                    }
                }
            }

            val rightCluster: @Composable () -> Unit = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.End) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        GamingTactileButton(
                            label = if (isAr) "طاقة" else "FIRE",
                            icon = Icons.Default.Bolt,
                            color = ElectricCyan,
                            sizeDp = btnSize * 0.90f,
                            opacity = ctrl.buttonOpacity,
                            vibrationEnabled = ctrl.vibrationEnabled,
                            testTag = "arena_weapon_fire_btn",
                            onClick = { world = ArenaFightPhysics.triggerMove(world, CombatMoveKind.WEAPON_FIRE, stats, fighterStyle, fx, state.graphicsQuality) }
                        )
                        GamingTactileButton(
                            label = if (isAr) "ثقيلة" else "HEAVY",
                            icon = Icons.Default.FlashOn,
                            color = AmberGold,
                            sizeDp = btnSize * 0.88f,
                            opacity = ctrl.buttonOpacity,
                            vibrationEnabled = ctrl.vibrationEnabled,
                            onClick = { world = ArenaFightPhysics.triggerMove(world, CombatMoveKind.HEAVY_PUNCH, stats, fighterStyle, fx, state.graphicsQuality) }
                        )
                        GamingTactileButton(
                            label = if (isAr) "ركلة" else "KICK",
                            icon = Icons.Default.DirectionsRun,
                            color = ElectricBlue,
                            sizeDp = btnSize * 0.90f,
                            opacity = ctrl.buttonOpacity,
                            vibrationEnabled = ctrl.vibrationEnabled,
                            onClick = { world = ArenaFightPhysics.triggerMove(world, CombatMoveKind.NORMAL_KICK, stats, fighterStyle, fx, state.graphicsQuality) }
                        )
                        GamingTactileButton(
                            label = if (isAr) "ركلة ت" else "H.KICK",
                            icon = Icons.Default.SportsGymnastics,
                            color = ElectricPurpleGlow,
                            sizeDp = btnSize * 0.88f,
                            opacity = ctrl.buttonOpacity,
                            vibrationEnabled = ctrl.vibrationEnabled,
                            onClick = { world = ArenaFightPhysics.triggerMove(world, CombatMoveKind.HEAVY_KICK, stats, fighterStyle, fx, state.graphicsQuality) }
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        GamingTactileButton(
                            label = s.defendAction,
                            icon = Icons.Default.Shield,
                            color = if (world.player.counterWindowMs > 0) AmberGold else ElectricCyan,
                            sizeDp = btnSize * 0.95f,
                            opacity = ctrl.buttonOpacity,
                            vibrationEnabled = ctrl.vibrationEnabled,
                            onPressChanged = { blockingHold = it },
                            onClick = { blockingHold = true }
                        )
                        GamingTactileButton(
                            label = if (isAr) "لكمة" else "PUNCH",
                            icon = Icons.Default.SportsMma,
                            color = CrimsonAlert,
                            sizeDp = btnSize * 1.05f,
                            opacity = ctrl.buttonOpacity,
                            vibrationEnabled = ctrl.vibrationEnabled,
                            testTag = "arena_attack_btn",
                            onClick = { world = ArenaFightPhysics.triggerMove(world, CombatMoveKind.LEFT_PUNCH, stats, fighterStyle, fx, state.graphicsQuality) }
                        )
                        GamingTactileButton(
                            label = if (isAr) "سيف" else "SLASH",
                            icon = Icons.Default.SportsKabaddi,
                            color = parseHexColor(stats.bladeHex, ElectricCyan),
                            sizeDp = btnSize * 1.08f,
                            opacity = ctrl.buttonOpacity,
                            vibrationEnabled = ctrl.vibrationEnabled,
                            testTag = "arena_sword_btn",
                            onClick = { world = ArenaFightPhysics.triggerMove(world, CombatMoveKind.WEAPON_SLASH, stats, fighterStyle, fx, state.graphicsQuality) }
                        )
                        GamingTactileButton(
                            label = s.specialAbility,
                            icon = Icons.Default.AutoAwesome,
                            color = AmberGold,
                            sizeDp = btnSize * 0.95f,
                            opacity = ctrl.buttonOpacity,
                            enabled = world.player.energy >= 60,
                            vibrationEnabled = ctrl.vibrationEnabled,
                            badge = "${world.player.energy}%",
                            testTag = "arena_special_btn",
                            onClick = { world = ArenaFightPhysics.triggerMove(world, CombatMoveKind.SPECIAL_ATTACK, stats, fighterStyle, fx, state.graphicsQuality) }
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .align(if (leftHanded) Alignment.BottomEnd else Alignment.BottomStart)
                    .padding(14.dp)
                    .offset(x = ctrl.leftClusterOffsetX.dp, y = ctrl.leftClusterOffsetY.dp)
            ) { leftCluster() }

            Box(
                modifier = Modifier
                    .align(if (leftHanded) Alignment.BottomStart else Alignment.BottomEnd)
                    .padding(14.dp)
                    .offset(x = ctrl.rightClusterOffsetX.dp, y = ctrl.rightClusterOffsetY.dp)
            ) { rightCluster() }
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
