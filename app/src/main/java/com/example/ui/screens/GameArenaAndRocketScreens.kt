package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.domain.model.*
import com.example.i18n.AppLanguage
import com.example.i18n.LocalStrings
import com.example.ui.ClubUiState
import com.example.ui.MatchSetup
import com.example.ui.components.*
import com.example.ui.theme.*
import kotlinx.coroutines.delay
import kotlin.math.abs

private enum class CyberFighter(val titleAr: String, val titleEn: String, val color: Color, val bonusAtk: Int) {
    VOLT_BLADE("فولت بليد", "Volt Blade", ElectricPurpleGlow, 4),
    CYBER_AEGIS("سايبر إيجيس", "Cyber Aegis", ElectricBlue, 2),
    NOVA_STRIKER("نوفا سترايكر", "Nova Striker", ElectricCyan, 5)
}

private enum class ArenaStage(val titleAr: String, val titleEn: String, val bgTop: Color, val bgBottom: Color) {
    NEON_COLOSSEUM("كولوسيوم النيون", "Neon Colosseum", Color(0xFF171333), Color(0xFF0C0E14)),
    ORB_DECK("منصة المدار", "Orbital Deck", Color(0xFF0F253E), Color(0xFF090D16))
}

@Composable
fun GameArenaFightScreen(
    state: ClubUiState,
    setup: MatchSetup,
    onPurchaseOrEquipUpgrade: (String) -> Unit,
    onSettleMatch: (playerScore: Int, opponentScore: Int) -> MatchRecord?,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val s = LocalStrings.current
    val lang = state.language
    val bot = setup.bot ?: state.aiBots.first()
    val arenaUpgrades = remember(state.upgrades) { state.upgrades.filter { it.gameId == GameId.ARENA_FIGHT } }
    val atkBonus = arenaUpgrades.filter { it.equipped && it.category == "Weapon" }.sumOf { it.statBonus }
    val hasVoltSkin = arenaUpgrades.any { it.id == "arena_skin_volt" && it.equipped }

    var showUpgrades by remember { mutableStateOf(false) }
    var fighter by remember { mutableStateOf(CyberFighter.VOLT_BLADE) }
    var stage by remember { mutableStateOf(ArenaStage.NEON_COLOSSEUM) }
    var sessionKey by remember { mutableIntStateOf(0) }

    var pPos by remember(sessionKey) { mutableFloatStateOf(0.25f) }
    var bPos by remember(sessionKey) { mutableFloatStateOf(0.75f) }
    var pHp by remember(sessionKey) { mutableIntStateOf(100) }
    var bHp by remember(sessionKey) { mutableIntStateOf(100) }
    var pEnergy by remember(sessionKey) { mutableIntStateOf(40) }
    var pBlocking by remember(sessionKey) { mutableStateOf(false) }
    var slashFlash by remember(sessionKey) { mutableStateOf(false) }
    var combatLog by remember(sessionKey) { mutableStateOf(if (lang == AppLanguage.AR) "بدأت المواجهة!" else "Duel Engaged!") }
    var settledRecord by remember(sessionKey) { mutableStateOf<MatchRecord?>(null) }

    val animPx by animateFloatAsState(pPos, label = "pPos")
    val animBx by animateFloatAsState(bPos, label = "bPos")

    // Bot AI loop
    LaunchedEffect(sessionKey, showUpgrades, settledRecord) {
        if (showUpgrades || settledRecord != null) return@LaunchedEffect
        while (settledRecord == null && !showUpgrades) {
            delay(850)
            val dist = abs(bPos - pPos)
            if (dist > 0.24f) {
                bPos = (bPos - 0.11f).coerceAtLeast(pPos + 0.14f)
            } else {
                val rawDmg = (10..17).random()
                val actual = if (pBlocking) (rawDmg * 0.35f).toInt() else rawDmg
                pHp = (pHp - actual).coerceAtLeast(0)
                pBlocking = false
                combatLog = if (lang == AppLanguage.AR) "هجوم الروبوت: -$actual صحة" else "Bot struck for -$actual HP"
            }
            pEnergy = (pEnergy + 12).coerceAtMost(100)
            if (pHp <= 0 || bHp <= 0) {
                settledRecord = onSettleMatch(pHp, bHp)
            }
        }
    }

    fun performStrike(isSpecial: Boolean) {
        if (settledRecord != null) return
        val dist = abs(bPos - pPos)
        if (dist > 0.34f) {
            pPos = (pPos + 0.14f).coerceAtMost(bPos - 0.12f)
            combatLog = if (lang == AppLanguage.AR) "اندفاع نحو الخصم!" else "Dashed closer!"
            return
        }
        if (isSpecial && pEnergy < 60) return
        val dmg = if (isSpecial) {
            pEnergy -= 60
            28 + fighter.bonusAtk + atkBonus
        } else {
            14 + fighter.bonusAtk + atkBonus
        }
        bHp = (bHp - dmg).coerceAtLeast(0)
        slashFlash = true
        combatLog = if (lang == AppLanguage.AR) "ضربة ناجحة: -$dmg للخصم!" else "Direct hit: -$dmg HP!"
        if (bHp <= 0) settledRecord = onSettleMatch(pHp, bHp)
    }

    LaunchedEffect(slashFlash) {
        if (slashFlash) {
            delay(180)
            slashFlash = false
        }
    }

    EsportsScreenBackground {
        Column(modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            SubScreenTopBar(
                title = if (lang == AppLanguage.AR) "قتال الساحة 1v1" else "ARENA FIGHT 1V1",
                subtitle = if (lang == AppLanguage.AR) bot.nameAr else bot.nameEn,
                onBack = onBack,
                trailing = {
                    FilterChip(
                        selected = showUpgrades,
                        onClick = { showUpgrades = !showUpgrades },
                        label = { Text(s.upgradeShop) }
                    )
                }
            )

            if (showUpgrades) {
                TankUpgradeShopContent(
                    upgrades = arenaUpgrades,
                    playerLevel = state.currentUser?.level ?: 1,
                    availablePoints = state.wallet.availablePoints,
                    language = lang,
                    onPurchaseOrEquip = onPurchaseOrEquipUpgrade
                )
            } else {
                Column(
                    modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    val rec = settledRecord
                    if (rec != null) {
                        MatchSettlementCard(record = rec, onPlayAgain = { sessionKey++ }, onExit = onBack)
                    } else {
                        // Fighter & Arena selectors
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                            CyberFighter.entries.forEach { f ->
                                FilterChip(
                                    selected = fighter == f,
                                    onClick = { fighter = f },
                                    label = { Text(if (lang == AppLanguage.AR) f.titleAr else f.titleEn, maxLines = 1) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ArenaStage.entries.forEach { st ->
                                FilterChip(
                                    selected = stage == st,
                                    onClick = { stage = st },
                                    label = { Text(if (lang == AppLanguage.AR) st.titleAr else st.titleEn) }
                                )
                            }
                        }

                        // HP & Energy HUD
                        GlassCard(accentColor = fighter.color) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${state.currentUser?.username ?: "KareemX"} ($pHp HP)", style = MaterialTheme.typography.labelLarge, color = PureWhite)
                                    LinearProgressIndicator(progress = { pHp / 100f }, modifier = Modifier.fillMaxWidth().height(7.dp), color = EmeraldWin, trackColor = SubtleDivider)
                                    Spacer(Modifier.height(4.dp))
                                    Text("${s.energyLabel}: $pEnergy%", style = MaterialTheme.typography.labelSmall, color = ElectricCyan)
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                                    Text("${s.aiBotBadge} ($bHp HP)", style = MaterialTheme.typography.labelLarge, color = CrimsonAlert)
                                    LinearProgressIndicator(progress = { bHp / 100f }, modifier = Modifier.fillMaxWidth().height(7.dp), color = CrimsonAlert, trackColor = SubtleDivider)
                                }
                            }
                        }

                        // 2D Side-View Combat Canvas
                        Box(modifier = Modifier.fillMaxWidth().height(210.dp).clip(RoundedCornerShape(18.dp))) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                drawRect(Brush.verticalGradient(listOf(stage.bgTop, stage.bgBottom)))
                                val floorY = size.height * 0.78f
                                drawLine(ElectricBlue.copy(alpha = 0.7f), Offset(0f, floorY), Offset(size.width, floorY), strokeWidth = 3.dp.toPx())

                                // Player cyber duelist
                                val px = animPx * size.width
                                val auraCol = if (hasVoltSkin) ElectricPurpleGlow else fighter.color
                                drawCircle(auraCol.copy(alpha = 0.28f), radius = 30.dp.toPx(), center = Offset(px, floorY - 34.dp.toPx()))
                                drawCircle(auraCol, radius = 16.dp.toPx(), center = Offset(px, floorY - 42.dp.toPx()))
                                drawRect(auraCol, topLeft = Offset(px - 10.dp.toPx(), floorY - 26.dp.toPx()), size = androidx.compose.ui.geometry.Size(20.dp.toPx(), 26.dp.toPx()))
                                if (pBlocking) {
                                    drawCircle(ElectricCyan, radius = 34.dp.toPx(), center = Offset(px, floorY - 30.dp.toPx()), style = Stroke(3.dp.toPx()))
                                }

                                // Bot cyber opponent
                                val bx = animBx * size.width
                                drawCircle(CrimsonAlert.copy(alpha = 0.25f), radius = 30.dp.toPx(), center = Offset(bx, floorY - 34.dp.toPx()))
                                drawCircle(CrimsonAlert, radius = 16.dp.toPx(), center = Offset(bx, floorY - 42.dp.toPx()))
                                drawRect(CrimsonAlert, topLeft = Offset(bx - 10.dp.toPx(), floorY - 26.dp.toPx()), size = androidx.compose.ui.geometry.Size(20.dp.toPx(), 26.dp.toPx()))

                                if (slashFlash) {
                                    drawLine(ElectricCyan, Offset(px + 12.dp.toPx(), floorY - 40.dp.toPx()), Offset(bx - 10.dp.toPx(), floorY - 25.dp.toPx()), strokeWidth = 5.dp.toPx())
                                }
                            }
                        }

                        Text(combatLog, style = MaterialTheme.typography.labelLarge, color = AmberGold)

                        // Combat Action Bar
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(
                                onClick = { pPos = (pPos - 0.12f).coerceAtLeast(0.12f) },
                                modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp)
                            ) { Text("◀") }
                            OutlinedButton(
                                onClick = { pPos = (pPos + 0.12f).coerceAtMost(bPos - 0.10f) },
                                modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp)
                            ) { Text(s.dashAction) }
                            OutlinedButton(
                                onClick = { pBlocking = true },
                                modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp)
                            ) { Text(s.defendAction) }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            NeonGradientButton(
                                text = s.attackAction,
                                icon = Icons.Default.SportsKabaddi,
                                onClick = { performStrike(false) },
                                modifier = Modifier.weight(1f),
                                testTag = "arena_attack_btn"
                            )
                            Button(
                                onClick = { performStrike(true) },
                                enabled = pEnergy >= 60,
                                colors = ButtonDefaults.buttonColors(containerColor = AmberGold, contentColor = ObsidianGraphite),
                                modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp)
                            ) {
                                Text("${s.specialAbility} (60)")
                            }
                        }
                    }
                }
            }
        }
    }
}

private enum class RocketCraft(val titleAr: String, val titleEn: String, val color: Color) {
    INTERCEPTOR("معترض فالكيري", "Valkyrie Interceptor", ElectricBlue),
    NOVA_WING("جناح نوفا", "Nova Wing", ElectricPurpleGlow)
}

private data class RocketBolt(val x: Float, val y: Float, val vx: Float, val fromPlayer: Boolean, val dmg: Int)

@Composable
fun GameRocketDuelScreen(
    state: ClubUiState,
    setup: MatchSetup,
    onPurchaseOrEquipUpgrade: (String) -> Unit,
    onSettleMatch: (playerScore: Int, opponentScore: Int) -> MatchRecord?,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val s = LocalStrings.current
    val lang = state.language
    val bot = setup.bot ?: state.aiBots.first()
    val rocketUpgrades = remember(state.upgrades) { state.upgrades.filter { it.gameId == GameId.ROCKET_DUEL } }
    val dmgBonus = rocketUpgrades.filter { it.equipped && it.category == "Weapon" }.sumOf { it.statBonus }

    var showUpgrades by remember { mutableStateOf(false) }
    var craft by remember { mutableStateOf(RocketCraft.INTERCEPTOR) }
    var sessionKey by remember { mutableIntStateOf(0) }

    var pY by remember(sessionKey) { mutableFloatStateOf(0.5f) }
    var bY by remember(sessionKey) { mutableFloatStateOf(0.5f) }
    var bDir by remember(sessionKey) { mutableFloatStateOf(1f) }
    var pHp by remember(sessionKey) { mutableIntStateOf(100) }
    var bHp by remember(sessionKey) { mutableIntStateOf(100) }
    var shieldActive by remember(sessionKey) { mutableStateOf(false) }
    var energy by remember(sessionKey) { mutableIntStateOf(100) }
    var bolts by remember(sessionKey) { mutableStateOf<List<RocketBolt>>(emptyList()) }
    var settledRecord by remember(sessionKey) { mutableStateOf<MatchRecord?>(null) }

    LaunchedEffect(sessionKey, showUpgrades, settledRecord) {
        if (showUpgrades || settledRecord != null) return@LaunchedEffect
        var tick = 0
        while (settledRecord == null && !showUpgrades) {
            delay(50)
            tick++
            bY += bDir * 0.012f
            if (bY !in 0.14f..0.86f) bDir = -bDir
            if (tick % 32 == 0) {
                bolts = bolts + RocketBolt(0.84f, bY, -0.028f, fromPlayer = false, dmg = 16)
            }
            if (tick % 10 == 0) energy = (energy + 5).coerceAtMost(100)
            if (tick % 30 == 0) shieldActive = false

            val next = mutableListOf<RocketBolt>()
            for (bolt in bolts) {
                val nx = bolt.x + bolt.vx
                if (nx !in 0f..1f) continue
                if (bolt.fromPlayer && nx >= 0.84f && abs(bolt.y - bY) < 0.11f) {
                    bHp = (bHp - bolt.dmg).coerceAtLeast(0)
                    continue
                }
                if (!bolt.fromPlayer && nx <= 0.16f && abs(bolt.y - pY) < 0.11f) {
                    val dmg = if (shieldActive) bolt.dmg / 3 else bolt.dmg
                    pHp = (pHp - dmg).coerceAtLeast(0)
                    continue
                }
                next.add(bolt.copy(x = nx))
            }
            bolts = next
            if (pHp <= 0 || bHp <= 0) settledRecord = onSettleMatch(pHp, bHp)
        }
    }

    EsportsScreenBackground {
        Column(modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            SubScreenTopBar(
                title = if (lang == AppLanguage.AR) "مبارزة الصواريخ" else "ROCKET DUEL",
                subtitle = if (lang == AppLanguage.AR) bot.nameAr else bot.nameEn,
                onBack = onBack,
                trailing = {
                    FilterChip(selected = showUpgrades, onClick = { showUpgrades = !showUpgrades }, label = { Text(s.upgradeShop) })
                }
            )
            if (showUpgrades) {
                TankUpgradeShopContent(
                    upgrades = rocketUpgrades,
                    playerLevel = state.currentUser?.level ?: 1,
                    availablePoints = state.wallet.availablePoints,
                    language = lang,
                    onPurchaseOrEquip = onPurchaseOrEquipUpgrade
                )
            } else {
                Column(
                    modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    val rec = settledRecord
                    if (rec != null) {
                        MatchSettlementCard(record = rec, onPlayAgain = { sessionKey++ }, onExit = onBack)
                    } else {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            RocketCraft.entries.forEach { rc ->
                                FilterChip(selected = craft == rc, onClick = { craft = rc }, label = { Text(if (lang == AppLanguage.AR) rc.titleAr else rc.titleEn) })
                            }
                        }
                        GlassCard(accentColor = craft.color) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("${s.healthLabel}: $pHp | ${s.energyLabel}: $energy%", style = MaterialTheme.typography.labelLarge, color = ElectricBlue)
                                Text("${s.aiBotBadge}: $bHp", style = MaterialTheme.typography.labelLarge, color = CrimsonAlert)
                            }
                        }
                        Box(modifier = Modifier.fillMaxWidth().height(230.dp).clip(RoundedCornerShape(18.dp))) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                drawRect(Color(0xFF070B16))
                                // Stars
                                for (i in 0..18) {
                                    val sx = ((i * 73) % 100) / 100f * size.width
                                    val sy = ((i * 41) % 100) / 100f * size.height
                                    drawCircle(PureWhite.copy(alpha = 0.45f), radius = 1.5.dp.toPx(), center = Offset(sx, sy))
                                }
                                val pyPx = Offset(0.14f * size.width, pY * size.height)
                                drawCircle(craft.color, radius = 16.dp.toPx(), center = pyPx)
                                if (shieldActive) {
                                    drawCircle(ElectricCyan, radius = 26.dp.toPx(), center = pyPx, style = Stroke(3.dp.toPx()))
                                }
                                val byPx = Offset(0.86f * size.width, bY * size.height)
                                drawCircle(CrimsonAlert, radius = 16.dp.toPx(), center = byPx)
                                bolts.forEach { b ->
                                    drawCircle(if (b.fromPlayer) ElectricCyan else AmberGold, radius = 5.dp.toPx(), center = Offset(b.x * size.width, b.y * size.height))
                                }
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(onClick = { pY = (pY - 0.12f).coerceAtLeast(0.12f) }, modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp)) {
                                Icon(Icons.Default.KeyboardArrowUp, contentDescription = "Up")
                            }
                            OutlinedButton(onClick = { pY = (pY + 0.12f).coerceAtMost(0.88f) }, modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp)) {
                                Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Down")
                            }
                            OutlinedButton(
                                onClick = {
                                    if (energy >= 25) {
                                        energy -= 25
                                        shieldActive = true
                                    }
                                },
                                modifier = Modifier.weight(1.2f).defaultMinSize(minHeight = 48.dp)
                            ) { Text(s.defendAction) }
                        }
                        NeonGradientButton(
                            text = s.fireWeapon,
                            icon = Icons.Default.RocketLaunch,
                            onClick = {
                                if (energy >= 12) {
                                    energy -= 12
                                    bolts = bolts + RocketBolt(0.18f, pY, 0.032f, fromPlayer = true, dmg = 18 + dmgBonus)
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "rocket_fire_btn"
                        )
                    }
                }
            }
        }
    }
}
