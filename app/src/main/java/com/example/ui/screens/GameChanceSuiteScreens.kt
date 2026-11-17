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
import com.example.i18n.AppLanguage
import com.example.i18n.LocalStrings
import com.example.ui.ClubUiState
import com.example.ui.components.*
import com.example.ui.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

// 1) GAME 5: NUMBER DRAW (1-80)
@Composable
fun GameNumberDrawScreen(
    state: ClubUiState,
    onRecordDemo: (summaryAr: String, summaryEn: String, points: Int) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val s = LocalStrings.current
    val lang = state.language
    var selectedNumbers by remember { mutableStateOf(setOf<Int>()) }
    var drawnNumbers by remember { mutableStateOf<List<Int>>(emptyList()) }
    var lastWon by remember { mutableIntStateOf(0) }

    val history = remember(state.chanceHistory) {
        state.chanceHistory.filter { it.gameId == GameId.NUMBER_DRAW }
    }

    EsportsScreenBackground {
        Column(modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            SubScreenTopBar(
                title = if (lang == AppLanguage.AR) "سحب الأرقام (1–80)" else "NUMBER DRAW (1–80)",
                subtitle = s.freeEntertainmentBadge,
                onBack = onBack
            )

            Column(
                modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                GlassCard(accentColor = AmberGold) {
                    Text(s.numberDrawPickHint, style = MaterialTheme.typography.bodySmall, color = SoftSilver)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = if (selectedNumbers.isEmpty()) "0 / 5" else selectedNumbers.sorted().joinToString(" • "),
                        style = MaterialTheme.typography.titleMedium,
                        color = ElectricCyan
                    )
                    if (drawnNumbers.isNotEmpty()) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "${if (lang == AppLanguage.AR) "السحب:" else "Drawn:"} ${drawnNumbers.joinToString(" • ")}  (+${lastWon} ${s.pointsLabel})",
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
                            else -> ElevatedNavyCard
                        }
                        Box(
                            modifier = Modifier
                                .aspectRatio(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(bg)
                                .clickable {
                                    selectedNumbers = if (isSelected) {
                                        selectedNumbers - num
                                    } else if (selectedNumbers.size < 5) {
                                        selectedNumbers + num
                                    } else selectedNumbers
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text("$num", style = MaterialTheme.typography.labelMedium, color = PureWhite)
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
                        enabled = selectedNumbers.size == 5,
                        onClick = {
                            val draw = (1..80).shuffled().take(10).sorted()
                            drawnNumbers = draw
                            val matches = selectedNumbers.count { it in draw }
                            val pts = matches * 25
                            lastWon = pts
                            onRecordDemo(
                                "مطابقة $matches/5 أرقام",
                                "Matched $matches/5 numbers",
                                pts
                            )
                        },
                        modifier = Modifier.weight(1.3f),
                        testTag = "number_draw_submit_btn"
                    )
                }

                if (history.isNotEmpty()) {
                    Text("${s.historyTitle}: ${history.take(2).joinToString(" | ") { if (lang == AppLanguage.AR) it.summaryAr else it.summaryEn }}", style = MaterialTheme.typography.bodySmall, color = MutedSlate)
                }
                Spacer(Modifier.height(6.dp))
            }
        }
    }
}

// 2) GAME 6: SCRATCHY SCRATCHY
@Composable
fun GameScratchyScreen(
    state: ClubUiState,
    onScratchComplete: (summaryAr: String, summaryEn: String, points: Int) -> Unit,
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
    val prizeValue = remember(cardId) { listOf(25, 50, 75, 100, 150).random() }

    val history = remember(state.chanceHistory) { state.chanceHistory.filter { it.gameId == GameId.SCRATCHY } }

    EsportsScreenBackground {
        Column(modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            SubScreenTopBar(
                title = if (lang == AppLanguage.AR) "امسح واربح" else "SCRATCHY SCRATCHY",
                subtitle = "${s.dailyFreeLeft}: ${state.dailyScratchLeft}",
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
                    Text(s.scratchHint, style = MaterialTheme.typography.bodyMedium, color = SoftSilver)
                    Spacer(Modifier.height(12.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(190.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(DeepNavySurface)
                            .pointerInput(cardId, state.dailyScratchLeft) {
                                detectDragGestures { change, _ ->
                                    if (!revealed && state.dailyScratchLeft > 0) {
                                        scratchPoints = scratchPoints + change.position
                                        if (scratchPoints.size >= 18) {
                                            revealed = true
                                            onScratchComplete(
                                                "بطاقة ${themes[themeIdx].first}: +$prizeValue",
                                                "${themes[themeIdx].first} card: +$prizeValue pts",
                                                prizeValue
                                            )
                                        }
                                    }
                                }
                            }
                            .testTag("scratch_card_surface"),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("1V1 CLUB DEMO PRIZE", style = MaterialTheme.typography.labelLarge, color = ElectricCyan)
                            Text("+$prizeValue ${s.pointsLabel}", style = MaterialTheme.typography.displayLarge, color = AmberGold)
                        }
                        if (!revealed) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                drawRect(Brush.linearGradient(listOf(themes[themeIdx].second.copy(alpha = 0.92f), ElevatedNavyCard)))
                                scratchPoints.forEach { pt ->
                                    drawCircle(DeepNavySurface.copy(alpha = 0.78f), radius = 24.dp.toPx(), center = pt)
                                }
                            }
                            Text(
                                text = if (state.dailyScratchLeft > 0) "SCRATCH HERE" else s.claimed,
                                style = MaterialTheme.typography.titleLarge,
                                color = PureWhite
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = {
                                if (!revealed && state.dailyScratchLeft > 0) {
                                    revealed = true
                                    onScratchComplete("كشف سريع: +$prizeValue", "Quick reveal: +$prizeValue pts", prizeValue)
                                }
                            },
                            enabled = !revealed && state.dailyScratchLeft > 0,
                            modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp)
                        ) { Text(if (lang == AppLanguage.AR) "كشف البطاقة" else "Reveal Card") }

                        NeonGradientButton(
                            text = s.newCard,
                            icon = Icons.Default.Refresh,
                            enabled = state.dailyScratchLeft > 0,
                            onClick = { cardId++ },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                history.take(5).forEach { h ->
                    GlassCard {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(if (lang == AppLanguage.AR) h.summaryAr else h.summaryEn, color = PureWhite)
                            Text("+${h.demoPointsWon}", color = EmeraldWin, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

// 3) GAME 7: SPIN WHEEL (Outcome generated BEFORE & independently of animation!)
@Composable
fun GameSpinWheelScreen(
    state: ClubUiState,
    onSpinComplete: (summaryAr: String, summaryEn: String, points: Int) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val s = LocalStrings.current
    val lang = state.language
    val scope = rememberCoroutineScope()

    val segments = remember {
        listOf(
            "25 PTS" to 25,
            "100 PTS" to 100,
            "50 PTS" to 50,
            "200 PTS" to 200,
            "15 PTS" to 15,
            "75 PTS" to 75
        )
    }
    val segmentColors = listOf(ElectricPurple, ElectricBlue, EmeraldWin, AmberGold, ElectricCyan, Color(0xFFE11D48))
    val rotation = remember { Animatable(0f) }
    var spinning by remember { mutableStateOf(false) }
    var lastOutcomeLabel by remember { mutableStateOf("") }
    val history = remember(state.chanceHistory) { state.chanceHistory.filter { it.gameId == GameId.SPIN_WHEEL } }

    EsportsScreenBackground {
        Column(modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            SubScreenTopBar(
                title = if (lang == AppLanguage.AR) "عجلة الحظ التجريبية" else "SPIN WHEEL (DEMO)",
                subtitle = "${s.dailyFreeLeft}: ${state.dailySpinsLeft}",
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
                                val sweep = 360f / segments.size
                                segments.forEachIndexed { idx, _ ->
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
                                // Pointer triangle at top
                                val ptr = Path().apply {
                                    moveTo(center.x, center.y - r + 10.dp.toPx())
                                    lineTo(center.x - 10.dp.toPx(), center.y - r - 12.dp.toPx())
                                    lineTo(center.x + 10.dp.toPx(), center.y - r - 12.dp.toPx())
                                    close()
                                }
                                drawPath(ptr, AmberGold)
                            }
                        }
                        if (lastOutcomeLabel.isNotBlank()) {
                            Text(lastOutcomeLabel, style = MaterialTheme.typography.titleLarge, color = AmberGold)
                        }
                        Spacer(Modifier.height(10.dp))
                        NeonGradientButton(
                            text = s.spinNow,
                            enabled = !spinning && state.dailySpinsLeft > 0,
                            onClick = {
                                // Independent server/logic outcome generation BEFORE animation
                                val winningIndex = segments.indices.random()
                                val prize = segments[winningIndex]
                                val sweep = 360f / segments.size
                                val targetAngle = rotation.value + 1080f + (360f - (winningIndex * sweep + sweep / 2f))
                                scope.launch {
                                    spinning = true
                                    rotation.animateTo(
                                        targetValue = targetAngle,
                                        animationSpec = tween(durationMillis = 1600, easing = FastOutSlowInEasing)
                                    )
                                    spinning = false
                                    lastOutcomeLabel = "+${prize.second} ${s.pointsLabel}"
                                    onSpinComplete("عجلة الحظ: +${prize.second} نقطة", "Spin Wheel: +${prize.second} pts", prize.second)
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "spin_wheel_btn"
                        )
                    }
                }
                history.take(5).forEach { h ->
                    GlassCard {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(if (lang == AppLanguage.AR) h.summaryAr else h.summaryEn, color = PureWhite)
                            Text("+${h.demoPointsWon}", color = EmeraldWin, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

// 4) GAME 8: 777 LUCKY JACKPOT (Dedicated 3-Reel 0-9 game)
@Composable
fun GameLucky777Screen(
    state: ClubUiState,
    onJackpotComplete: (summaryAr: String, summaryEn: String, points: Int) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val s = LocalStrings.current
    val lang = state.language
    val scope = rememberCoroutineScope()

    var reel1 by remember { mutableIntStateOf(7) }
    var reel2 by remember { mutableIntStateOf(7) }
    var reel3 by remember { mutableIntStateOf(7) }
    var spinning by remember { mutableStateOf(false) }
    var resultText by remember { mutableStateOf("") }
    val history = remember(state.chanceHistory) { state.chanceHistory.filter { it.gameId == GameId.LUCKY_777 } }

    EsportsScreenBackground {
        Column(modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            SubScreenTopBar(
                title = if (lang == AppLanguage.AR) "777 جاكبوت المحظوظ" else "777 LUCKY JACKPOT",
                subtitle = "${s.freeEntertainmentBadge} • ${s.dailyFreeLeft}: ${state.daily777Left}",
                onBack = onBack
            )

            Column(
                modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                GlassCard(accentColor = AmberGold) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        listOf(reel1, reel2, reel3).forEachIndexed { idx, digit ->
                            Surface(
                                color = DeepNavySurface,
                                border = BorderStroke(2.dp, if (digit == 7) AmberGold else ElectricPurple),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.weight(1f).height(110.dp).testTag("reel_$idx")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = "$digit",
                                        fontSize = 44.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (digit == 7) AmberGold else PureWhite
                                    )
                                }
                            }
                        }
                    }

                    if (resultText.isNotBlank()) {
                        Text(resultText, style = MaterialTheme.typography.titleMedium, color = EmeraldWin)
                        Spacer(Modifier.height(8.dp))
                    }

                    NeonGradientButton(
                        text = s.pullLever,
                        icon = Icons.Default.Casino,
                        enabled = !spinning && state.daily777Left > 0,
                        onClick = {
                            scope.launch {
                                spinning = true
                                repeat(10) {
                                    reel1 = (0..9).random()
                                    reel2 = (0..9).random()
                                    reel3 = (0..9).random()
                                    delay(75)
                                }
                                val d1 = (0..9).random()
                                val d2 = (0..9).random()
                                val d3 = (0..9).random()
                                reel1 = d1; reel2 = d2; reel3 = d3
                                spinning = false

                                val pts = when {
                                    d1 == 7 && d2 == 7 && d3 == 7 -> 300
                                    d1 == d2 && d2 == d3 -> 150
                                    d1 == d2 || d2 == d3 || d1 == d3 -> 50
                                    (d1 == 7 || d2 == 7 || d3 == 7) -> 25
                                    else -> 10
                                }
                                resultText = "$d1$d2$d3 → +$pts ${s.pointsLabel}"
                                onJackpotComplete("توليفة $d1-$d2-$d3", "Combo $d1-$d2-$d3", pts)
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "lucky_777_spin_btn"
                    )
                }

                // Demo Reward Table
                GlassCard {
                    Text(s.rewardTable, style = MaterialTheme.typography.titleMedium, color = PureWhite)
                    Spacer(Modifier.height(6.dp))
                    Text("• 7 - 7 - 7  →  300 ${s.pointsLabel}", color = AmberGold, style = MaterialTheme.typography.bodyMedium)
                    Text("• X - X - X  →  150 ${s.pointsLabel}", color = ElectricCyan, style = MaterialTheme.typography.bodyMedium)
                    Text("• Pair / Any 7  →  25 - 50 ${s.pointsLabel}", color = SoftSilver, style = MaterialTheme.typography.bodyMedium)
                }

                history.take(5).forEach { h ->
                    GlassCard {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(if (lang == AppLanguage.AR) h.summaryAr else h.summaryEn, color = PureWhite)
                            Text("+${h.demoPointsWon}", color = EmeraldWin, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}
