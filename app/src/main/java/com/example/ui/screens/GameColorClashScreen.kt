package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.model.*
import com.example.i18n.AppLanguage
import com.example.i18n.LocalStrings
import com.example.ui.ClubUiState
import com.example.ui.MatchSetup
import com.example.ui.components.*
import com.example.ui.games.*
import com.example.ui.games3d.Gl3dViewport
import com.example.ui.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

@Composable
fun GameColorClashScreen(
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

    val equalMode = setup.equalEquipmentMode || (state.games.firstOrNull { it.id == GameId.COLOR_CLASH }?.equalEquipmentMode == true)
    val stats = remember(state.upgrades, equalMode) {
        NextGenLoadoutResolver.resolveColorClashStats(state.upgrades, equalMode)
    }

    var showArmory by remember { mutableStateOf(false) }
    var showCustomizer by remember { mutableStateOf(false) }
    var camYaw by remember { mutableFloatStateOf(0f) }
    var camPitch by remember { mutableFloatStateOf(46f) }
    var sessionKey by remember { mutableIntStateOf(0) }

    // Enforce Portrait Mode for Color Clash across gameplay & armory
    ActionGameOrientationEffect(landscape = false)

    var world by remember(sessionKey, stats, equalMode) {
        mutableStateOf(ColorClashEngine.createInitialWorld(state.upgrades, botDifficulty, equalMode, stats))
    }
    var settledRecord by remember(sessionKey) { mutableStateOf<MatchRecord?>(null) }
    var frameCounter by remember(sessionKey) { mutableLongStateOf(0L) }

    LaunchedEffect(sessionKey, isOnlinePvp) {
        if (!isOnlinePvp) return@LaunchedEffect
        var seq = 1L
        while (isActive && settledRecord == null) {
            delay(1500)
            onPublishScore(world.playerBaseHp + world.bluePercent * 3, seq++)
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
                val next = ColorClashEngine.stepWorld(world, dt, botDifficulty, stats)
                world = next
                frameCounter++
                if (next.matchEnded && settledRecord == null) {
                    val pScore = next.playerBaseHp + next.bluePercent * 3
                    val eScore = next.enemyBaseHp + next.redPercent * 3
                    onPublishScore(pScore, 9999L)
                    settledRecord = onSettleMatch(pScore, eScore)
                }
            }
        }
    }

    if (showArmory) {
        EsportsScreenBackground {
            Column(modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
                EquipmentShopAndInventoryScreen(
                    state = state,
                    initialTab = ArsenalTab.COLOR_CLASH_SHOP,
                    onPurchaseOrEquip = onPurchaseOrEquipUpgrade,
                    onUpgradeNextTier = onUpgradeNextTier,
                    onToggleEquip = onToggleEquip,
                    onBack = { showArmory = false }
                )
            }
        }
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianGraphite)
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("color_clash_portrait_arena")
    ) {
        // 1. Compact Portrait Top HUD (Enemy Red Base + Timer + Blue Base + Armory/Tune)
        Surface(
            color = DeepNavySurface.copy(alpha = 0.94f),
            border = BorderStroke(1.dp, SubtleDivider)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(ObsidianGraphite.copy(alpha = 0.8f))
                            .testTag("subscreen_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = s.back, tint = PureWhite)
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = if (isAr) "صراع الألوان 3D" else "COLOR CLASH 3D",
                            style = MaterialTheme.typography.titleSmall,
                            color = PureWhite,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${world.timerSec}s • ⚡ ${world.playerEnergy.toInt()}/10 • ${if (isAr) stats.weaponNameAr else stats.weaponNameEn}",
                            style = MaterialTheme.typography.labelSmall,
                            color = AmberGold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        IconButton(
                            onClick = { showArmory = true },
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(ObsidianGraphite.copy(alpha = 0.8f))
                                .testTag("color_clash_armory_btn")
                        ) {
                            Icon(Icons.Default.Build, contentDescription = s.upgradeShop, tint = ElectricCyan)
                        }
                        IconButton(
                            onClick = { showCustomizer = true },
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(ObsidianGraphite.copy(alpha = 0.8f))
                                .testTag("open_controls_customizer_btn")
                        ) {
                            Icon(Icons.Default.Tune, contentDescription = "Graphics & Controls", tint = ElectricBlue)
                        }
                    }
                }

                // Dual Base HP + Dominance Bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("BLUE ${world.bluePercent}% • ${world.playerBaseHp} HP", style = MaterialTheme.typography.labelSmall, color = ElectricBlue, fontWeight = FontWeight.Bold)
                        LinearProgressIndicator(
                            progress = { world.playerBaseHp / world.playerBaseMaxHp.coerceAtLeast(1).toFloat() },
                            modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                            color = ElectricBlue,
                            trackColor = SubtleDivider
                        )
                    }
                    Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                        val oppLiveSuffix = if (isOnlinePvp && remoteOpponentScore != null) " • LIVE $remoteOpponentScore" else ""
                        Text("RED ${world.redPercent}% • ${world.enemyBaseHp} HP$oppLiveSuffix", style = MaterialTheme.typography.labelSmall, color = CrimsonAlert, fontWeight = FontWeight.Bold)
                        LinearProgressIndicator(
                            progress = { world.enemyBaseHp / world.enemyBaseMaxHp.coerceAtLeast(1).toFloat() },
                            modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                            color = CrimsonAlert,
                            trackColor = SubtleDivider
                        )
                    }
                }
                LinearProgressIndicator(
                    progress = { world.bluePercent / 100f },
                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                    color = ElectricBlue,
                    trackColor = CrimsonAlert
                )
            }
        }

        // 2. Centered Vertical 3D Battle Arena
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            val scene3d = remember(frameCounter, world.selectedLane, state.graphicsQuality) {
                ColorClashEngine.mapTo3dScene(world, state.graphicsQuality, portraitMode = true)
            }
            Gl3dViewport(
                scene = scene3d,
                cameraYawDeg = camYaw,
                cameraPitchDeg = camPitch,
                onCameraOrbit = { dy, dp ->
                    camYaw = (camYaw + dy).coerceIn(-50f, 50f)
                    camPitch = (camPitch + dp).coerceIn(24f, 76f)
                },
                modifier = Modifier.fillMaxSize(),
                testTag = "color_clash_3d_gl_viewport"
            )

            val finalRec = settledRecord
            if (finalRec != null) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(ObsidianGraphite.copy(alpha = 0.88f))
                        .padding(18.dp),
                    contentAlignment = Alignment.Center
                ) {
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
        }

        // 3. One-Handed Ergonomic Bottom Control Deck (Lane Selector + 2x3 Large Touch Weapon Grid)
        if (settledRecord == null) {
            Surface(
                color = DeepNavySurface.copy(alpha = 0.96f),
                border = BorderStroke(1.dp, SubtleDivider)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(
                            1 to (if (isAr) "مسار يسار" else "LEFT LANE"),
                            3 to (if (isAr) "مسار وسط" else "MID LANE"),
                            5 to (if (isAr) "مسار يمين" else "RIGHT LANE")
                        ).forEach { (lane, label) ->
                            val selected = world.selectedLane == lane
                            FilledTonalButton(
                                onClick = { world = world.copy(selectedLane = lane) },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = if (selected) ElectricBlue else ObsidianGraphite,
                                    contentColor = PureWhite
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("cc_lane_$lane")
                            ) {
                                Text(label, style = MaterialTheme.typography.labelMedium, maxLines = 1)
                            }
                        }
                    }

                    // 2x3 Weapon Card Grid for comfortable vertical thumb reach
                    val rows = ColorClashWeaponKind.entries.chunked(3)
                    rows.forEach { cardRow ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            cardRow.forEach { card ->
                                val cdMs = world.cooldownsMs[card.id] ?: 0
                                val ready = cdMs <= 0 && world.playerEnergy >= card.energyCost
                                Surface(
                                    onClick = {
                                        if (ready) world = ColorClashEngine.fireWeaponCard(world, card, world.selectedLane, stats)
                                    },
                                    color = if (ready) ObsidianGraphite else ObsidianGraphite.copy(alpha = 0.45f),
                                    border = BorderStroke(1.5.dp, if (ready) card.accentColor else SubtleDivider),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(64.dp)
                                        .testTag("cc_card_${card.id}")
                                ) {
                                    Column(
                                        modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp, vertical = 6.dp),
                                        verticalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "⚡${card.energyCost}",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = if (world.playerEnergy >= card.energyCost) AmberGold else MutedSlate,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = if (cdMs > 0) "%.1fs".format(cdMs / 1000f) else "Lv.${world.weaponUpgradeLevel}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (cdMs > 0) CrimsonAlert else card.accentColor
                                            )
                                        }
                                        Text(
                                            text = if (isAr) card.titleAr else card.titleEn,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (ready) PureWhite else MutedSlate,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCustomizer) {
        ControlsAndGraphicsCustomizerDialog(
            language = lang,
            controlSettings = state.controlSettings,
            graphicsQuality = state.graphicsQuality,
            onUpdateControls = onUpdateControls,
            onSetGraphicsQuality = onSetGraphicsQuality,
            onDismiss = { showCustomizer = false }
        )
    }
}

