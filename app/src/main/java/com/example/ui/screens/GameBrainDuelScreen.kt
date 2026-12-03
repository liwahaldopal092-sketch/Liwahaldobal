package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.model.*
import com.example.i18n.AppLanguage
import com.example.i18n.LocalStrings
import com.example.ui.ClubUiState
import com.example.ui.MatchSetup
import com.example.ui.components.*
import com.example.ui.theme.*
import kotlinx.coroutines.delay

@Composable
fun GameBrainDuelScreen(
    state: ClubUiState,
    setup: MatchSetup,
    onPublishScore: (score: Int, seq: Long) -> Unit = { _, _ -> },
    remoteOpponentScore: Int? = null,
    onSettleMatch: (playerScore: Int, opponentScore: Int) -> MatchRecord?,
    onClaimOnlineTimeout: (String) -> Unit = {},
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val s = LocalStrings.current
    val lang = state.language
    val isOnlinePvp = !setup.matchSessionId.isNullOrBlank()
    val botDifficulty = setup.bot?.difficulty ?: BotDifficulty.INTERMEDIATE
    val oppName = setup.opponentName?.takeIf { it.isNotBlank() }
        ?: setup.bot?.let { if (lang == AppLanguage.AR) it.nameAr else it.nameEn }
        ?: if (isOnlinePvp) (if (lang == AppLanguage.AR) "الخصم" else "Opponent")
        else (if (lang == AppLanguage.AR) "تدريب فردي" else "Solo Practice")
    val totalRounds = 10

    var matchSessionKey by remember { mutableIntStateOf(0) }
    val deck = remember(state.questions, matchSessionKey) {
        val active = state.questions.filter { it.active }
        val byCat = BrainCategory.entries.flatMap { cat ->
            active.filter { it.category == cat }.shuffled().take(2)
        }
        val filled = if (byCat.size < totalRounds) {
            (byCat + active.shuffled()).distinctBy { it.id }.take(totalRounds)
        } else byCat
        filled.shuffled()
    }

    var currentRoundIdx by remember(matchSessionKey) { mutableIntStateOf(0) }
    var playerScore by remember(matchSessionKey) { mutableIntStateOf(0) }
    var opponentScore by remember(matchSessionKey) { mutableIntStateOf(0) }
    var timeLeft by remember(matchSessionKey) { mutableIntStateOf(12) }
    var roundAnswered by remember(matchSessionKey) { mutableStateOf(false) }
    var selectedOption by remember(matchSessionKey) { mutableIntStateOf(-1) }
    var roundFeedback by remember(matchSessionKey) { mutableStateOf("") }
    var memoryRevealPhase by remember(matchSessionKey) { mutableStateOf(false) }

    // Reflex round state
    var reflexReady by remember(matchSessionKey) { mutableStateOf(false) }
    var reflexGreenTimeMs by remember(matchSessionKey) { mutableLongStateOf(0L) }
    var reflexResultMs by remember(matchSessionKey) { mutableLongStateOf(0L) }

    var settledRecord by remember(matchSessionKey) { mutableStateOf<MatchRecord?>(null) }

    val currentQuestion = deck.getOrNull(currentRoundIdx)

    // Per-round setup & countdown
    LaunchedEffect(currentRoundIdx, matchSessionKey, settledRecord) {
        val q = deck.getOrNull(currentRoundIdx) ?: return@LaunchedEffect
        if (settledRecord != null) return@LaunchedEffect

        roundAnswered = false
        selectedOption = -1
        roundFeedback = ""
        timeLeft = q.timeLimitSec
        reflexReady = false
        reflexResultMs = 0L

        if (q.category == BrainCategory.MEMORY) {
            memoryRevealPhase = true
            delay(2_400)
            memoryRevealPhase = false
        } else {
            memoryRevealPhase = false
        }

        if (q.category == BrainCategory.REFLEX) {
            val waitMs = (900..1900).random().toLong()
            delay(waitMs)
            if (!roundAnswered) {
                reflexReady = true
                reflexGreenTimeMs = System.currentTimeMillis()
            }
        }

        while (timeLeft > 0 && !roundAnswered) {
            delay(1_000)
            timeLeft--
        }
        if (!roundAnswered) {
            // Timed out
            roundAnswered = true
            if (!isOnlinePvp) {
                opponentScore += computeBotRoundScore(botDifficulty, q.difficulty)
            }
            onPublishScore(playerScore, (currentRoundIdx + 1).toLong())
            roundFeedback = if (lang == AppLanguage.AR) "انتهى الوقت!" else "Time's up!"
        }
    }

    fun submitAnswer(optionIdx: Int, customReflexPoints: Int? = null) {
        val q = currentQuestion ?: return
        if (roundAnswered || memoryRevealPhase) return
        roundAnswered = true
        selectedOption = optionIdx

        val earned = if (customReflexPoints != null) {
            customReflexPoints
        } else if (optionIdx == q.correctIndex) {
            70 + (timeLeft * 5) + (q.difficulty * 10)
        } else {
            0
        }
        playerScore += earned
        if (!isOnlinePvp) {
            opponentScore += computeBotRoundScore(botDifficulty, q.difficulty)
        }
        onPublishScore(playerScore, (currentRoundIdx + 1).toLong())

        roundFeedback = if (earned > 0) {
            if (lang == AppLanguage.AR) "+$earned نقطة!" else "+$earned pts!"
        } else {
            if (lang == AppLanguage.AR) "إجابة غير صحيحة" else "Incorrect"
        }
    }

    val displayedOpponentScore = if (isOnlinePvp && remoteOpponentScore != null) remoteOpponentScore else opponentScore

    fun advanceOrFinish() {
        if (currentRoundIdx + 1 < deck.size) {
            currentRoundIdx++
        } else {
            settledRecord = onSettleMatch(playerScore, displayedOpponentScore)
        }
    }

    val colors = OneVOneTheme.colors

    EsportsScreenBackground {
        Column(modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            SubScreenTopBar(
                title = if (lang == AppLanguage.AR) "مبارزة العقول القصوى" else "ULTIMATE BRAIN DUEL",
                subtitle = "${if (setup.mode == GameMode.PRACTICE) s.modePractice else s.modeRanked} • $oppName",
                onBack = onBack
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                val finalRec = settledRecord
                if (finalRec != null) {
                    val mSessionId = setup.matchSessionId?.takeIf { it.isNotBlank() }
                    MatchSettlementCard(
                        record = finalRec,
                        onPlayAgain = { matchSessionKey++ },
                        onExit = onBack,
                        onlineSettlement = if (mSessionId != null) state.lastOnlineSettlement else null,
                        onClaimTimeout = mSessionId?.let { id -> { onClaimOnlineTimeout(id) } }
                    )
                } else if (currentQuestion != null) {
                    // Scoreboard HUD
                    GlassCard(accentColor = ElectricPurple) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = state.currentUser?.username?.takeIf { it.isNotBlank() } ?: if (lang == AppLanguage.AR) "اللاعب" else "Player",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = colors.blue
                                )
                                Text("$playerScore", style = MaterialTheme.typography.headlineMedium, color = colors.textPrimary)
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                StatusBadge("${s.brainRound} ${currentRoundIdx + 1}/$totalRounds", colors.purple)
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "${timeLeft}s",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = if (timeLeft <= 4) colors.alert else colors.gold
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                                    StatusBadge(
                                        text = if (isOnlinePvp) "LIVE 1V1" else (if (lang == AppLanguage.AR) "تدريب" else "SOLO"),
                                        color = if (isOnlinePvp) colors.win else colors.gold
                                    )
                                }
                                Text("$displayedOpponentScore", style = MaterialTheme.typography.headlineMedium, color = colors.textPrimary)
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        LinearProgressIndicator(
                            progress = { (currentRoundIdx + 1f) / totalRounds.toFloat() },
                            modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(4.dp)),
                            color = colors.purple,
                            trackColor = colors.subtleDivider
                        )
                    }

                    // Question & Category Visual Presentation
                    val catLabel = when (currentQuestion.category) {
                        BrainCategory.MEMORY -> s.catMemory
                        BrainCategory.MATH -> s.catMath
                        BrainCategory.LOGIC -> s.catLogic
                        BrainCategory.VISION -> s.catVision
                        BrainCategory.REFLEX -> s.catReflex
                    }
                    val catColor = when (currentQuestion.category) {
                        BrainCategory.MEMORY -> ElectricPurpleGlow
                        BrainCategory.MATH -> ElectricBlue
                        BrainCategory.LOGIC -> ElectricCyan
                        BrainCategory.VISION -> AmberGold
                        BrainCategory.REFLEX -> EmeraldWin
                    }

                    GlassCard(accentColor = catColor, modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            StatusBadge(catLabel, catColor)
                            Text("★".repeat(currentQuestion.difficulty), color = AmberGold, style = MaterialTheme.typography.labelLarge)
                        }
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = if (lang == AppLanguage.AR) currentQuestion.promptAr else currentQuestion.promptEn,
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.textPrimary
                        )

                        // Visual Hint / Memory Sequence / Vision Matrix
                        if (currentQuestion.category == BrainCategory.MEMORY) {
                            Spacer(Modifier.height(12.dp))
                            Surface(
                                color = colors.surfaceBg,
                                border = BorderStroke(1.dp, colors.purple),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = if (memoryRevealPhase) s.memorizeSequence else s.recallSequence,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = colors.cyan
                                    )
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        text = if (memoryRevealPhase) currentQuestion.visualHint else "••••  ••••",
                                        style = MaterialTheme.typography.headlineMedium,
                                        color = if (memoryRevealPhase) colors.gold else colors.mutedText,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        } else if (currentQuestion.visualHint.isNotBlank()) {
                            Spacer(Modifier.height(12.dp))
                            Surface(
                                color = colors.surfaceBg,
                                border = BorderStroke(1.dp, catColor.copy(alpha = 0.6f)),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = currentQuestion.visualHint,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = colors.textPrimary,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(16.dp)
                                )
                            }
                        }

                        Spacer(Modifier.height(14.dp))

                        if (currentQuestion.category == BrainCategory.REFLEX) {
                            // Dedicated Reflex Tap Pad
                            val padColor = when {
                                roundAnswered -> colors.cardBg
                                reflexReady -> EmeraldWin
                                else -> AmberGold.copy(alpha = 0.25f)
                            }
                            val padContentColor = if (reflexReady && !roundAnswered) PureWhite else colors.textPrimary
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(140.dp)
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(padColor)
                                    .clickable(enabled = !roundAnswered) {
                                        if (reflexReady) {
                                            val reaction = (System.currentTimeMillis() - reflexGreenTimeMs).coerceAtLeast(120L)
                                            reflexResultMs = reaction
                                            val pts = when {
                                                reaction < 320 -> 130
                                                reaction < 500 -> 105
                                                reaction < 750 -> 80
                                                else -> 55
                                            }
                                            submitAnswer(0, customReflexPoints = pts)
                                        } else {
                                            // False start
                                            submitAnswer(3, customReflexPoints = 0)
                                        }
                                    }
                                    .testTag("reflex_tap_pad"),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Icon(
                                        imageVector = if (reflexReady) Icons.Default.TouchApp else Icons.Default.Timer,
                                        contentDescription = null,
                                        tint = padContentColor,
                                        modifier = Modifier.size(34.dp)
                                    )
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        text = when {
                                            roundAnswered && reflexResultMs > 0 -> "${reflexResultMs} ms"
                                            roundAnswered -> roundFeedback
                                            reflexReady -> s.tapTargetNow
                                            else -> s.waitSignal
                                        },
                                        style = MaterialTheme.typography.titleLarge,
                                        color = padContentColor,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        } else {
                            // Multiple Choice Options (2-4+)
                            val opts = if (lang == AppLanguage.AR) currentQuestion.optionsAr else currentQuestion.optionsEn
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                opts.forEachIndexed { idx, optText ->
                                    val borderCol = when {
                                        !roundAnswered -> colors.glassBorder
                                        idx == currentQuestion.correctIndex -> colors.win
                                        idx == selectedOption -> colors.alert
                                        else -> colors.subtleDivider
                                    }
                                    val bgCol = when {
                                        !roundAnswered -> colors.surfaceBg
                                        idx == currentQuestion.correctIndex -> colors.win.copy(alpha = 0.18f)
                                        idx == selectedOption -> colors.alert.copy(alpha = 0.18f)
                                        else -> colors.surfaceBg.copy(alpha = 0.6f)
                                    }
                                    Surface(
                                        onClick = { submitAnswer(idx) },
                                        enabled = !roundAnswered && !memoryRevealPhase,
                                        color = bgCol,
                                        border = BorderStroke(1.5.dp, borderCol),
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .defaultMinSize(minHeight = 52.dp)
                                            .testTag("brain_option_$idx")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(optText, style = MaterialTheme.typography.titleSmall, color = colors.textPrimary, modifier = Modifier.weight(1f))
                                            if (roundAnswered && idx == currentQuestion.correctIndex) {
                                                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = colors.win)
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        if (roundAnswered) {
                            Spacer(Modifier.height(14.dp))
                            Surface(
                                color = colors.cardBg,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, colors.blue.copy(alpha = 0.4f))
                            ) {
                                Column(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
                                    Text(roundFeedback, style = MaterialTheme.typography.titleSmall, color = colors.gold)
                                    Text(
                                        text = "${s.explanationLabel} ${if (lang == AppLanguage.AR) currentQuestion.explanationAr else currentQuestion.explanationEn}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.textSecondary
                                    )
                                }
                            }
                            Spacer(Modifier.height(12.dp))
                            NeonGradientButton(
                                text = if (currentRoundIdx + 1 < deck.size) s.nextTurn else s.matchSummary,
                                onClick = { advanceOrFinish() },
                                modifier = Modifier.fillMaxWidth(),
                                testTag = "brain_next_round_btn"
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun computeBotRoundScore(diff: BotDifficulty, qDifficulty: Int): Int {
    val accuracy = when (diff) {
        BotDifficulty.BEGINNER -> 45
        BotDifficulty.INTERMEDIATE -> 68
        BotDifficulty.ADVANCED -> 82
        BotDifficulty.EXPERT -> 92
    }
    return if ((1..100).random() <= accuracy) {
        (65..105).random() + qDifficulty * 8
    } else 0
}
