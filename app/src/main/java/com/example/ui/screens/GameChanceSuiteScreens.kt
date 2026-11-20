package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.model.GameId
import com.example.domain.model.LuckActivityConfig
import com.example.domain.model.LuckAttemptRecord
import com.example.domain.model.LuckPrizeTier
import com.example.i18n.AppLanguage
import com.example.i18n.LocalStrings
import com.example.i18n.v2Strings
import com.example.ui.ClubUiState
import com.example.ui.components.*
import com.example.ui.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
private fun PublishedLuckOddsCard(
    config: LuckActivityConfig?,
    tiers: List<LuckPrizeTier>,
    attempts: List<LuckAttemptRecord>,
    language: AppLanguage
) {
    val isAr = language == AppLanguage.AR
    val costFormatted = com.example.domain.economy.SypCurrencyFormatter.formatSyp(config?.entryCostPoints ?: 0, language)
    GlassCard(accentColor = ElectricCyan, modifier = Modifier.testTag("player_luck_prizes_card")) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Verified, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(18.dp))
                Text(
                    text = if (isAr) "جدول الجوائز المعتمدة" else "Verified Prize Tiers",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            StatusBadge(
                text = if (config?.enabled != false) (if (isAr) "نشط" else "ACTIVE") else (if (isAr) "متوقف" else "PAUSED"),
                color = if (config?.enabled != false) EmeraldWin else CrimsonAlert
            )
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = if (isAr) {
                "تكلفة المحاولة: $costFormatted • الحد اليومي: ${config?.dailyAttemptLimit ?: 5} محاولات"
            } else {
                "Entry Cost: $costFormatted • Daily Limit: ${config?.dailyAttemptLimit ?: 5} attempts"
            },
            style = MaterialTheme.typography.labelSmall,
            color = AmberGold
        )
        Spacer(Modifier.height(6.dp))
        tiers.filter { it.active }.forEach { tier ->
            val prizeFormatted = com.example.domain.economy.SypCurrencyFormatter.formatSyp(tier.prizePoints, language)
            val stockLabel = if (tier.totalQuantity >= 0) " • ${tier.remainingQuantity}/${tier.totalQuantity}" else ""
            Row(modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(
                    text = if (isAr) tier.labelAr else tier.labelEn,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (tier.isGrandPrize) AmberGold else MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "+$prizeFormatted$stockLabel",
                    style = MaterialTheme.typography.labelSmall,
                    color = ElectricCyan
                )
            }
        }
        if (attempts.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            attempts.take(3).forEach { rec ->
                val recFormatted = com.example.domain.economy.SypCurrencyFormatter.formatSyp(rec.prizePoints, language)
                Text(
                    text = "• ${if (isAr) rec.prizeLabelAr else rec.prizeLabelEn} (+$recFormatted) [${rec.outcomeDigest.take(8)}]",
                    style = MaterialTheme.typography.labelSmall,
                    color = EmeraldWin
                )
            }
        }
    }
}

// 1) NUMBER DRAW (1-80) with Audited Probability Table
@Composable
fun GameNumberDrawScreen(
    state: ClubUiState,
    onExecuteLuckDraw: (GameId, String, String, (Result<LuckAttemptRecord>) -> Unit) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val s = LocalStrings.current
    val lang = state.language
    var selectedNumbers by remember { mutableStateOf(setOf<Int>()) }
    var drawnNumbers by remember { mutableStateOf<List<Int>>(emptyList()) }
    var lastOutcome by remember { mutableStateOf<LuckAttemptRecord?>(null) }

    val cfg = remember(state.luckConfigs) { state.luckConfigs.firstOrNull { it.gameId == GameId.NUMBER_DRAW } }
    val tiers = remember(state.luckPrizeTiers) { state.luckPrizeTiers.filter { it.gameId == GameId.NUMBER_DRAW } }
    val history = remember(state.luckAttempts) { state.luckAttempts.filter { it.gameId == GameId.NUMBER_DRAW } }

    EsportsScreenBackground {
        Column(modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            SubScreenTopBar(
                title = if (lang == AppLanguage.AR) "سحب الأرقام (1–80)" else "NUMBER DRAW (1–80)",
                subtitle = cfg?.let { if (lang == AppLanguage.AR) it.titleAr else it.titleEn } ?: s.freeEntertainmentBadge,
                onBack = onBack
            )

            Column(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                GlassCard(accentColor = AmberGold) {
                    Text(s.numberDrawPickHint, style = MaterialTheme.typography.bodySmall, color = OneVOneTheme.colors.textSecondary)
                    Spacer(Modifier.height(4.dp))
                    Text(if (selectedNumbers.isEmpty()) "0 / 5" else selectedNumbers.sorted().joinToString(" • "), style = MaterialTheme.typography.titleMedium, color = ElectricCyan)
                    lastOutcome?.let { rec ->
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "${drawnNumbers.joinToString(" • ")} → +${rec.prizePoints} ${s.pointsLabel} [${rec.outcomeDigest.take(8)}]",
                            style = MaterialTheme.typography.labelLarge,
                            color = EmeraldWin
                        )
                    }
                }

                LazyVerticalGrid(
                    columns = GridCells.Fixed(8),
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    items((1..80).toList()) { num ->
                        val isSelected = num in selectedNumbers
                        val isHit = num in drawnNumbers && isSelected
                        val bg = when {
                            isHit -> EmeraldWin
                            isSelected -> ElectricPurple
                            num in drawnNumbers -> ElectricBlue.copy(alpha = 0.35f)
                            else -> OneVOneTheme.colors.cardBg
                        }
                        Box(
                            modifier = Modifier.aspectRatio(1f).clip(RoundedCornerShape(8.dp)).background(bg).clickable {
                                selectedNumbers = if (isSelected) selectedNumbers - num
                                else if (selectedNumbers.size < 5) selectedNumbers + num
                                else selectedNumbers
                            },
                            contentAlignment = Alignment.Center
                        ) {
                            val numColor = if (isHit || isSelected || num in drawnNumbers) PureWhite else OneVOneTheme.colors.textPrimary
                            Text("$num", style = MaterialTheme.typography.labelMedium, color = numColor)
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = { selectedNumbers = (1..80).shuffled().take(5).toSet() },
                        modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp)
                    ) { Text(if (lang == AppLanguage.AR) "اختيار عشوائي" else "Quick Pick") }

                    NeonGradientButton(
                        text = s.drawNumbersNow,
                        enabled = selectedNumbers.size == 5 && (cfg?.enabled != false),
                        onClick = {
                            onExecuteLuckDraw(GameId.NUMBER_DRAW, "سحب الأرقام", "Number Draw") { res ->
                                res.onSuccess { rec ->
                                    drawnNumbers = (1..80).shuffled().take(10).sorted()
                                    lastOutcome = rec
                                }
                            }
                        },
                        modifier = Modifier.weight(1.3f),
                        testTag = "number_draw_submit_btn"
                    )
                }
                PublishedLuckOddsCard(cfg, tiers, history, lang)
                Spacer(Modifier.height(4.dp))
            }
        }
    }
}

// 2) SCRATCHY SCRATCHY — Outcome drawn server/repo-side on card reveal
@Composable
fun GameScratchyScreen(
    state: ClubUiState,
    onExecuteLuckDraw: (GameId, String, String, (Result<LuckAttemptRecord>) -> Unit) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val s = LocalStrings.current
    val lang = state.language
    val themes = listOf("Cyber Gold" to AmberGold, "Neon Void" to ElectricPurple, "Arctic Pulse" to ElectricBlue)
    var themeIdx by remember { mutableIntStateOf(0) }
    var cardId by remember { mutableIntStateOf(0) }
    var scratchPoints by remember(cardId) { mutableStateOf(listOf<Offset>()) }
    var revealed by remember(cardId) { mutableStateOf(false) }
    var activeOutcome by remember(cardId) { mutableStateOf<LuckAttemptRecord?>(null) }

    val cfg = remember(state.luckConfigs) { state.luckConfigs.firstOrNull { it.gameId == GameId.SCRATCHY } }
    val tiers = remember(state.luckPrizeTiers) { state.luckPrizeTiers.filter { it.gameId == GameId.SCRATCHY } }
    val history = remember(state.luckAttempts) { state.luckAttempts.filter { it.gameId == GameId.SCRATCHY } }

    fun triggerAuditedReveal() {
        if (!revealed && (cfg?.enabled != false)) {
            onExecuteLuckDraw(GameId.SCRATCHY, "بطاقة ${themes[themeIdx].first}", "${themes[themeIdx].first} Scratch") { res ->
                res.onSuccess { rec ->
                    activeOutcome = rec
                    revealed = true
                }
            }
        }
    }

    EsportsScreenBackground {
        Column(modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            SubScreenTopBar(
                title = if (lang == AppLanguage.AR) "امسح واربح" else "SCRATCHY SCRATCHY",
                subtitle = "Limit/Day: ${cfg?.dailyAttemptLimit ?: 5}",
                onBack = onBack
            )

            Column(
                modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    themes.forEachIndexed { idx, (name, _) ->
                        FilterChip(selected = themeIdx == idx, onClick = { themeIdx = idx }, label = { Text(name) })
                    }
                }

                GlassCard(accentColor = themes[themeIdx].second) {
                    Text(s.scratchHint, style = MaterialTheme.typography.bodyMedium, color = OneVOneTheme.colors.textSecondary)
                    Spacer(Modifier.height(12.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(190.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(DeepNavySurface)
                            .pointerInput(cardId) {
                                detectDragGestures { change, _ ->
                                    if (!revealed) {
                                        scratchPoints = scratchPoints + change.position
                                        if (scratchPoints.size >= 18) triggerAuditedReveal()
                                    }
                                }
                            }
                            .testTag("scratch_card_surface"),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("1V1 CLUB AUDITED PRIZE", style = MaterialTheme.typography.labelLarge, color = ElectricCyan)
                            Text("+${activeOutcome?.prizePoints ?: 0} ${s.pointsLabel}", style = MaterialTheme.typography.displayLarge, color = AmberGold)
                            activeOutcome?.let { Text("Digest: ${it.outcomeDigest}", style = MaterialTheme.typography.labelSmall, color = EmeraldWin) }
                        }
                        if (!revealed) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                drawRect(Brush.linearGradient(listOf(themes[themeIdx].second.copy(alpha = 0.92f), ElevatedNavyCard)))
                                scratchPoints.forEach { pt ->
                                    drawCircle(DeepNavySurface.copy(alpha = 0.78f), radius = 24.dp.toPx(), center = pt)
                                }
                            }
                            Text("SCRATCH HERE", style = MaterialTheme.typography.titleLarge, color = PureWhite)
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = { triggerAuditedReveal() },
                            enabled = !revealed && (cfg?.enabled != false),
                            modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp)
                        ) { Text(if (lang == AppLanguage.AR) "كشف البطاقة" else "Reveal Card") }

                        NeonGradientButton(
                            text = s.newCard,
                            icon = Icons.Default.Refresh,
                            onClick = { cardId++ },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                PublishedLuckOddsCard(cfg, tiers, history, lang)
            }
        }
    }
}

// 3) SPIN WHEEL (Outcome computed BEFORE animation via SecureRandom + 100%-validated tiers)
@Composable
fun GameSpinWheelScreen(
    state: ClubUiState,
    onExecuteLuckDraw: (GameId, String, String, (Result<LuckAttemptRecord>) -> Unit) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val s = LocalStrings.current
    val lang = state.language
    val scope = rememberCoroutineScope()

    val cfg = remember(state.luckConfigs) { state.luckConfigs.firstOrNull { it.gameId == GameId.SPIN_WHEEL } }
    val activeTiers = remember(state.luckPrizeTiers) {
        state.luckPrizeTiers.filter { it.gameId == GameId.SPIN_WHEEL && it.active }
    }
    val history = remember(state.luckAttempts) { state.luckAttempts.filter { it.gameId == GameId.SPIN_WHEEL } }

    val segmentColors = listOf(ElectricPurple, ElectricBlue, EmeraldWin, AmberGold, ElectricCyan, Color(0xFFE11D48))
    val rotation = remember { Animatable(0f) }
    var spinning by remember { mutableStateOf(false) }
    var lastOutcome by remember { mutableStateOf<LuckAttemptRecord?>(null) }

    EsportsScreenBackground {
        Column(modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            SubScreenTopBar(
                title = if (lang == AppLanguage.AR) "عجلة الحظ" else "SPIN WHEEL",
                subtitle = cfg?.let { if (lang == AppLanguage.AR) it.titleAr else it.titleEn } ?: s.freeEntertainmentBadge,
                onBack = onBack
            )
            Column(
                modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                GlassCard(accentColor = ElectricPurple, modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(modifier = Modifier.size(230.dp), contentAlignment = Alignment.Center) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val r = size.minDimension * 0.44f
                                val center = Offset(size.width / 2f, size.height / 2f)
                                val count = activeTiers.size.coerceAtLeast(1)
                                val sweep = 360f / count
                                for (idx in 0 until count) {
                                    drawArc(
                                        color = segmentColors[idx % segmentColors.size],
                                        startAngle = rotation.value + idx * sweep - 90f,
                                        sweepAngle = sweep,
                                        useCenter = true,
                                        topLeft = Offset(center.x - r, center.y - r),
                                        size = Size(r * 2, r * 2)
                                    )
                                }
                                drawCircle(ObsidianGraphite, radius = r * 0.24f, center = center)
                                drawCircle(PureWhite, radius = r, center = center, style = Stroke(3.dp.toPx()))
                                val ptr = Path().apply {
                                    moveTo(center.x, center.y - r + 10.dp.toPx())
                                    lineTo(center.x - 10.dp.toPx(), center.y - r - 12.dp.toPx())
                                    lineTo(center.x + 10.dp.toPx(), center.y - r - 12.dp.toPx())
                                    close()
                                }
                                drawPath(ptr, AmberGold)
                            }
                        }
                        lastOutcome?.let { rec ->
                            Text("+${rec.prizePoints} ${s.pointsLabel} [${rec.outcomeDigest.take(8)}]", style = MaterialTheme.typography.titleMedium, color = AmberGold)
                        }
                        Spacer(Modifier.height(10.dp))
                        NeonGradientButton(
                            text = s.spinNow,
                            enabled = !spinning && activeTiers.isNotEmpty() && (cfg?.enabled != false),
                            onClick = {
                                // Authoritative draw executed BEFORE animation; wheel only animates to result
                                onExecuteLuckDraw(GameId.SPIN_WHEEL, "عجلة الحظ", "Spin Wheel") { res ->
                                    res.onSuccess { rec ->
                                        val winningIdx = activeTiers.indexOfFirst { it.id == rec.prizeTierId }.coerceAtLeast(0)
                                        val sweep = 360f / activeTiers.size.coerceAtLeast(1)
                                        val targetAngle = rotation.value + 1080f + (360f - (winningIdx * sweep + sweep / 2f))
                                        scope.launch {
                                            spinning = true
                                            rotation.animateTo(
                                                targetValue = targetAngle,
                                                animationSpec = tween(durationMillis = 1500, easing = FastOutSlowInEasing)
                                            )
                                            spinning = false
                                            lastOutcome = rec
                                        }
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "spin_wheel_btn"
                        )
                    }
                }
                PublishedLuckOddsCard(cfg, activeTiers, history, lang)
            }
        }
    }
}

// 4) 777 LUCKY JACKPOT (Outcome generated via audited LuckRepository before reels lock)
@Composable
fun GameLucky777Screen(
    state: ClubUiState,
    onExecuteLuckDraw: (GameId, String, String, (Result<LuckAttemptRecord>) -> Unit) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val s = LocalStrings.current
    val lang = state.language
    val scope = rememberCoroutineScope()

    val cfg = remember(state.luckConfigs) { state.luckConfigs.firstOrNull { it.gameId == GameId.LUCKY_777 } }
    val tiers = remember(state.luckPrizeTiers) { state.luckPrizeTiers.filter { it.gameId == GameId.LUCKY_777 } }
    val history = remember(state.luckAttempts) { state.luckAttempts.filter { it.gameId == GameId.LUCKY_777 } }

    var reel1 by remember { mutableIntStateOf(7) }
    var reel2 by remember { mutableIntStateOf(7) }
    var reel3 by remember { mutableIntStateOf(7) }
    var spinning by remember { mutableStateOf(false) }
    var lastOutcome by remember { mutableStateOf<LuckAttemptRecord?>(null) }

    EsportsScreenBackground {
        Column(modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            SubScreenTopBar(
                title = if (lang == AppLanguage.AR) "777 جاكبوت المحظوظ" else "777 LUCKY JACKPOT",
                subtitle = cfg?.let { if (lang == AppLanguage.AR) it.titleAr else it.titleEn } ?: s.freeEntertainmentBadge,
                onBack = onBack
            )

            Column(
                modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                GlassCard(accentColor = AmberGold) {
                    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        listOf(reel1, reel2, reel3).forEachIndexed { idx, digit ->
                            Surface(
                                color = DeepNavySurface,
                                border = BorderStroke(2.dp, if (digit == 7) AmberGold else ElectricPurple),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.weight(1f).height(110.dp).testTag("reel_$idx")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text("$digit", fontSize = 44.sp, fontWeight = FontWeight.Bold, color = if (digit == 7) AmberGold else PureWhite)
                                }
                            }
                        }
                    }

                    lastOutcome?.let { rec ->
                        Text("${if (lang == AppLanguage.AR) rec.prizeLabelAr else rec.prizeLabelEn} → +${rec.prizePoints} ${s.pointsLabel}", style = MaterialTheme.typography.titleMedium, color = EmeraldWin)
                        Spacer(Modifier.height(8.dp))
                    }

                    NeonGradientButton(
                        text = s.pullLever,
                        icon = Icons.Default.Casino,
                        enabled = !spinning && (cfg?.enabled != false),
                        onClick = {
                            onExecuteLuckDraw(GameId.LUCKY_777, "777 جاكبوت", "777 Jackpot") { res ->
                                res.onSuccess { rec ->
                                    scope.launch {
                                        spinning = true
                                        repeat(8) {
                                            reel1 = (0..9).random(); reel2 = (0..9).random(); reel3 = (0..9).random()
                                            delay(70)
                                        }
                                        val isGrand = rec.prizePoints >= 250
                                        val isTriple = rec.prizePoints in 100..249
                                        if (isGrand) {
                                            reel1 = 7; reel2 = 7; reel3 = 7
                                        } else if (isTriple) {
                                            val d = (1..6).random()
                                            reel1 = d; reel2 = d; reel3 = d
                                        } else if (rec.prizePoints >= 45) {
                                            val d = (2..8).random()
                                            reel1 = d; reel2 = d; reel3 = (d + 1) % 10
                                        } else {
                                            reel1 = 7; reel2 = 2; reel3 = 9
                                        }
                                        spinning = false
                                        lastOutcome = rec
                                    }
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "lucky_777_spin_btn"
                    )
                }

                PublishedLuckOddsCard(cfg, tiers, history, lang)
            }
        }
    }
}
