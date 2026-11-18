package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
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
import kotlinx.coroutines.isActive

@Composable
fun GameColorClashScreen(
    state: ClubUiState,
    setup: MatchSetup,
    onPurchaseOrEquipUpgrade: (String) -> Unit,
    onUpgradeNextTier: (String) -> Unit = {},
    onToggleEquip: (String) -> Unit = {},
    onSettleMatch: (playerScore: Int, opponentScore: Int) -> MatchRecord?,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val s = LocalStrings.current
    val lang = state.language
    val isAr = lang == AppLanguage.AR
    val bot = setup.bot ?: state.aiBots.firstOrNull { it.preferredGame == GameId.COLOR_CLASH } ?: state.aiBots.first()

    val equalMode = setup.equalEquipmentMode || (state.games.firstOrNull { it.id == GameId.COLOR_CLASH }?.equalEquipmentMode == true)
    var showArmory by remember { mutableStateOf(false) }
    var camYaw by remember { mutableFloatStateOf(0f) }
    var camPitch by remember { mutableFloatStateOf(42f) }
    var sessionKey by remember { mutableIntStateOf(0) }

    ActionGameOrientationEffect(landscape = !showArmory)

    var world by remember(sessionKey, state.upgrades, equalMode) {
        mutableStateOf(ColorClashEngine.createInitialWorld(state.upgrades, bot.difficulty, equalMode))
    }
    var settledRecord by remember(sessionKey) { mutableStateOf<MatchRecord?>(null) }
    var frameCounter by remember(sessionKey) { mutableLongStateOf(0L) }

    LaunchedEffect(sessionKey, showArmory, settledRecord) {
        if (showArmory || settledRecord != null) return@LaunchedEffect
        var lastNs = 0L
        while (isActive && settledRecord == null && !showArmory) {
            withFrameNanos { nowNs ->
                if (lastNs == 0L) lastNs = nowNs
                val dt = ((nowNs - lastNs) / 1_000_000_000f).coerceIn(0.008f, 0.05f)
                lastNs = nowNs
                val next = ColorClashEngine.stepWorld(world, dt, bot.difficulty)
                world = next
                frameCounter++
                if (next.matchEnded && settledRecord == null) {
                    val pScore = next.playerBaseHp + next.bluePercent * 3
                    val eScore = next.enemyBaseHp + next.redPercent * 3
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

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianGraphite)
            .testTag("color_clash_landscape_arena")
    ) {
        val scene3d = remember(frameCounter, world.selectedLane, state.graphicsQuality) {
            ColorClashEngine.mapTo3dScene(world, state.graphicsQuality)
        }
        Gl3dViewport(
            scene = scene3d,
            cameraYawDeg = camYaw,
            cameraPitchDeg = camPitch,
            onCameraOrbit = { dy, dp ->
                camYaw = (camYaw + dy).coerceIn(-65f, 65f)
                camPitch = (camPitch + dp).coerceIn(22f, 78f)
            },
            modifier = Modifier.fillMaxSize(),
            testTag = "color_clash_3d_gl_viewport"
        )

        // Top Dominance & Base HP HUD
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
                        .background(DeepNavySurface.copy(alpha = 0.85f))
                        .testTag("subscreen_back_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = s.back, tint = PureWhite)
                }
                Column(modifier = Modifier.width(150.dp)) {
                    Text(
                        text = "BLUE ${world.bluePercent}% • HP ${world.playerBaseHp}",
                        style = MaterialTheme.typography.labelMedium,
                        color = ElectricBlue,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                    LinearProgressIndicator(
                        progress = { world.playerBaseHp / world.playerBaseMaxHp.coerceAtLeast(1).toFloat() },
                        modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                        color = ElectricBlue,
                        trackColor = SubtleDivider
                    )
                }
            }

            Surface(
                color = ObsidianGraphite.copy(alpha = 0.84f),
                border = BorderStroke(1.dp, ElectricPurple),
                shape = RoundedCornerShape(12.dp)
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp).width(190.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("${world.timerSec}s", style = MaterialTheme.typography.titleSmall, color = PureWhite)
                        Text(
                            text = "⚡ ${world.playerEnergy.toInt()}/10",
                            style = MaterialTheme.typography.labelLarge,
                            color = AmberGold,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    LinearProgressIndicator(
                        progress = { world.bluePercent / 100f },
                        modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                        color = ElectricBlue,
                        trackColor = CrimsonAlert
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(modifier = Modifier.width(150.dp), horizontalAlignment = Alignment.End) {
                    Text(
                        text = "RED ${world.redPercent}% • HP ${world.enemyBaseHp}",
                        style = MaterialTheme.typography.labelMedium,
                        color = CrimsonAlert,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                    LinearProgressIndicator(
                        progress = { world.enemyBaseHp / world.enemyBaseMaxHp.coerceAtLeast(1).toFloat() },
                        modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                        color = CrimsonAlert,
                        trackColor = SubtleDivider
                    )
                }
                IconButton(
                    onClick = { showArmory = true },
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(DeepNavySurface.copy(alpha = 0.85f))
                        .testTag("color_clash_armory_btn")
                ) {
                    Icon(Icons.Default.Build, contentDescription = s.upgradeShop, tint = ElectricCyan)
                }
            }
        }

        val finalRec = settledRecord
        if (finalRec != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(ObsidianGraphite.copy(alpha = 0.86f))
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(modifier = Modifier.widthIn(max = 520.dp)) {
                    MatchSettlementCard(record = finalRec, onPlayAgain = { sessionKey++ }, onExit = onBack)
                }
            }
        } else {
            // Left Lane Selector Rail
            Column(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(1 to (if (isAr) "أعلى" else "TOP"), 3 to (if (isAr) "وسط" else "MID"), 5 to (if (isAr) "أسفل" else "BOT")).forEach { (lane, label) ->
                    val selected = world.selectedLane == lane
                    FilledTonalButton(
                        onClick = { world = world.copy(selectedLane = lane) },
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = if (selected) ElectricBlue else DeepNavySurface.copy(alpha = 0.85f),
                            contentColor = PureWhite
                        ),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.height(48.dp).testTag("cc_lane_$lane")
                    ) {
                        Text(label, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }

            // Bottom Weapon Card Deck (6 Weapon Cards)
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
            ) {
                ColorClashWeaponKind.entries.forEach { card ->
                    val cdMs = world.cooldownsMs[card.id] ?: 0
                    val ready = cdMs <= 0 && world.playerEnergy >= card.energyCost
                    Surface(
                        onClick = {
                            if (ready) world = ColorClashEngine.fireWeaponCard(world, card, world.selectedLane)
                        },
                        color = if (ready) DeepNavySurface.copy(alpha = 0.94f) else ObsidianGraphite.copy(alpha = 0.72f),
                        border = BorderStroke(1.5.dp, if (ready) card.accentColor else SubtleDivider),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .width(126.dp)
                            .height(68.dp)
                            .testTag("cc_card_${card.id}")
                    ) {
                        Column(
                            modifier = Modifier.fillMaxSize().padding(horizontal = 10.dp, vertical = 6.dp),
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
                                    text = if (cdMs > 0) "${(cdMs / 1000f).let { "%.1fs".format(it) }}" else "Lv.${world.weaponUpgradeLevel}",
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
