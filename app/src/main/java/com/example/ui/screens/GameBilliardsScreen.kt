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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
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
fun GameBilliardsScreen(
    state: ClubUiState,
    setup: MatchSetup,
    onPurchaseOrEquipUpgrade: (String) -> Unit,
    onUpgradeNextTier: (String) -> Unit = {},
    onToggleEquip: (String) -> Unit = {},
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
        ?: if (isOnlinePvp) (if (isAr) "الخصم" else "Opponent") else (if (isAr) "تدريب فردي" else "Solo Practice")

    val equalMode = setup.equalEquipmentMode || (state.games.firstOrNull { it.id == GameId.BILLIARDS }?.equalEquipmentMode == true)
    val cosmetics = remember(state.upgrades, equalMode) {
        BilliardsEngine.resolveCosmetics(state.upgrades, equalMode)
    }

    var showShop by remember { mutableStateOf(false) }
    var overheadView by remember { mutableStateOf(false) }
    var camYaw by remember { mutableFloatStateOf(0f) }
    var camPitch by remember { mutableFloatStateOf(38f) }
    var aimAngleDeg by remember { mutableFloatStateOf(0f) }
    var powerNormalized by remember { mutableFloatStateOf(0.72f) }
    var selectedSpin by remember { mutableStateOf(BilliardsSpin.CENTER) }
    var sessionKey by remember { mutableIntStateOf(0) }

    // Switch to Landscape only during active 3D pool gameplay; keep Shop in Portrait
    ActionGameOrientationEffect(landscape = !showShop)

    var world by remember(sessionKey) {
        mutableStateOf(BilliardsEngine.createInitialWorld())
    }
    var settledRecord by remember(sessionKey) { mutableStateOf<MatchRecord?>(null) }
    var frameCounter by remember(sessionKey) { mutableLongStateOf(0L) }

    LaunchedEffect(world.playerPocketedCount, isOnlinePvp) {
        if (isOnlinePvp) {
            onPublishScore(world.playerPocketedCount, world.playerPocketedCount.toLong() + 1L)
        }
    }

    LaunchedEffect(sessionKey, showShop, settledRecord, cosmetics) {
        if (showShop || settledRecord != null) return@LaunchedEffect
        var lastNs = 0L
        while (isActive && settledRecord == null && !showShop) {
            withFrameNanos { nowNs ->
                if (lastNs == 0L) lastNs = nowNs
                val dt = ((nowNs - lastNs) / 1_000_000_000f).coerceIn(0.008f, 0.05f)
                lastNs = nowNs
                val next = BilliardsEngine.stepWorld(
                    world = world,
                    dtSec = dt,
                    difficulty = botDifficulty,
                    cosmetics = cosmetics
                )
                world = next
                frameCounter++
                if (next.matchEnded && settledRecord == null) {
                    val pScore = if (next.playerWon) maxOf(next.playerPocketedCount + 1, next.botPocketedCount + 1) else next.playerPocketedCount
                    val oScore = if (!next.playerWon) maxOf(next.botPocketedCount + 1, next.playerPocketedCount + 1) else next.botPocketedCount
                    onPublishScore(pScore, 9999L)
                    settledRecord = onSettleMatch(pScore, oScore)
                }
            }
        }
    }

    if (showShop) {
        EsportsScreenBackground {
            Column(modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
                EquipmentShopAndInventoryScreen(
                    state = state,
                    initialTab = ArsenalTab.BILLIARDS_SHOP,
                    onPurchaseOrEquip = onPurchaseOrEquipUpgrade,
                    onUpgradeNextTier = onUpgradeNextTier,
                    onToggleEquip = onToggleEquip,
                    onBack = { showShop = false }
                )
            }
        }
        return
    }

    val groupLabel = when (world.playerGroup) {
        BilliardsGroup.UNASSIGNED -> if (isAr) "طاولة مفتوحة" else "Open Table"
        BilliardsGroup.SOLIDS -> if (isAr) "كرات مصمتة 1–7" else "Solids 1–7"
        BilliardsGroup.STRIPES -> if (isAr) "كرات مخططة 9–15" else "Stripes 9–15"
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianGraphite)
            .testTag("billiards_landscape_arena")
    ) {
        val scene3d = remember(frameCounter, aimAngleDeg, powerNormalized, overheadView, cosmetics, state.graphicsQuality) {
            BilliardsEngine.mapTo3dScene(
                world = world,
                aimAngleDeg = aimAngleDeg,
                powerNormalized = powerNormalized,
                cosmetics = cosmetics,
                quality = state.graphicsQuality,
                overheadView = overheadView
            )
        }
        Gl3dViewport(
            scene = scene3d,
            cameraYawDeg = camYaw,
            cameraPitchDeg = camPitch,
            onCameraOrbit = { dy, dp ->
                camYaw = (camYaw + dy) % 360f
                camPitch = (camPitch + dp).coerceIn(18f, 80f)
            },
            modifier = Modifier.fillMaxSize(),
            testTag = "billiards_3d_gl_viewport"
        )

        // Top HUD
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
                Surface(
                    color = DeepNavySurface.copy(alpha = 0.82f),
                    border = BorderStroke(1.dp, if (world.isPlayerTurn) ElectricCyan else AmberGold),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                        Text(
                            text = if (world.isPlayerTurn) (if (isAr) "دورك • $groupLabel" else "YOUR TURN • $groupLabel")
                            else (if (isAr) "دور $oppName" else "$oppName Turn"),
                            style = MaterialTheme.typography.labelMedium,
                            color = if (world.isPlayerTurn) ElectricCyan else AmberGold,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (isAr) world.lastEventAr else world.lastEventEn,
                            style = MaterialTheme.typography.labelSmall,
                            color = SoftSilver
                        )
                    }
                }
            }

            Surface(
                color = ObsidianGraphite.copy(alpha = 0.84f),
                border = BorderStroke(1.dp, if (equalMode) EmeraldWin else ElectricPurple),
                shape = RoundedCornerShape(12.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val oppLive = if (isOnlinePvp && remoteOpponentScore != null) remoteOpponentScore else world.botPocketedCount
                    Text(
                        text = "${world.playerPocketedCount} - $oppLive",
                        style = MaterialTheme.typography.titleSmall,
                        color = PureWhite,
                        fontWeight = FontWeight.Bold
                    )
                    Text("${world.timerSec}s", style = MaterialTheme.typography.labelLarge, color = AmberGold)
                    Text(
                        text = if (equalMode) "FAIR" else (if (isAr) cosmetics.cueNameAr else cosmetics.cueNameEn),
                        style = MaterialTheme.typography.labelSmall,
                        color = EmeraldWin
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                FilledTonalButton(
                    onClick = { overheadView = !overheadView },
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier.height(48.dp)
                ) {
                    Icon(Icons.Default.Visibility, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (overheadView) "TOP" else "3D", style = MaterialTheme.typography.labelMedium)
                }
                IconButton(
                    onClick = { showShop = true },
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(DeepNavySurface.copy(alpha = 0.85f))
                        .testTag("billiards_shop_btn")
                ) {
                    Icon(Icons.Default.ShoppingBag, contentDescription = s.upgradeShop, tint = ElectricBlue)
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
            // Bottom Shot Controls: Left Spin + Power Bar | Right 360 Aim + Shoot
            Surface(
                color = ObsidianGraphite.copy(alpha = 0.78f),
                border = BorderStroke(1.dp, SubtleDivider),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(14.dp)
                    .widthIn(max = 310.dp)
            ) {
                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        BilliardsSpin.entries.forEach { sp ->
                            FilterChip(
                                selected = selectedSpin == sp,
                                onClick = { selectedSpin = sp },
                                label = { Text(if (isAr) sp.titleAr else sp.titleEn, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "${(powerNormalized * 100).toInt()}%",
                            style = MaterialTheme.typography.labelMedium,
                            color = AmberGold
                        )
                        Slider(
                            value = powerNormalized,
                            onValueChange = { powerNormalized = it },
                            valueRange = 0.2f..1f,
                            modifier = Modifier.weight(1f).testTag("billiards_power_slider")
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(14.dp),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                TurretAim360Pad(
                    angleDeg = aimAngleDeg,
                    sizeDp = 104.dp,
                    accentColor = ElectricCyan,
                    label = if (isAr) "توجيه" else "AIM",
                    onAngleChange = { aimAngleDeg = it },
                    modifier = Modifier.testTag("billiards_aim_pad")
                )
                GamingTactileButton(
                    label = if (isAr) "تسديد" else "SHOOT",
                    icon = Icons.Default.SportsBaseball,
                    color = EmeraldWin,
                    sizeDp = 76.dp,
                    enabled = world.isPlayerTurn && !world.ballsMoving && !world.matchEnded,
                    testTag = "billiards_shoot_btn",
                    onClick = {
                        world = BilliardsEngine.shootCueBall(
                            world = world,
                            aimAngleDeg = aimAngleDeg,
                            powerNormalized = powerNormalized,
                            spin = selectedSpin,
                            cosmetics = cosmetics
                        )
                    }
                )
            }
        }
    }
}
