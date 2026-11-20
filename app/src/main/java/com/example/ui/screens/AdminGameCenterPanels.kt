package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.domain.model.*
import com.example.domain.security.LuckProbabilityEngine
import com.example.i18n.AppLanguage
import com.example.i18n.LocalStrings
import com.example.ui.ClubUiState
import com.example.ui.V2ViewModelActions
import com.example.ui.components.GlassCard
import com.example.ui.components.NeonGradientButton
import com.example.ui.components.StatusBadge
import com.example.ui.theme.*
import java.util.UUID

@Composable
fun AdminGamesModule(state: ClubUiState, actions: V2ViewModelActions) {
    val lang = state.language
    var tourTitle by remember { mutableStateOf("") }
    var tourPrize by remember { mutableStateOf("800") }

    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { Text("All Registered Games", style = MaterialTheme.typography.titleMedium, color = OneVOneTheme.colors.textPrimary) }
        items(state.games, key = { it.id.code }) { game ->
            GlassCard(accentColor = if (game.enabled) ElectricBlue else CrimsonAlert) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(if (lang == AppLanguage.AR) game.titleAr else game.titleEn, color = OneVOneTheme.colors.textPrimary, style = MaterialTheme.typography.titleSmall)
                        Text("Entry ${game.entryFeeDemo} • Rounds ${game.roundsCount} • LVL ${game.minLevelRequired}+", color = OneVOneTheme.colors.textSecondary, style = MaterialTheme.typography.bodySmall)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Switch(checked = game.enabled, onCheckedChange = { actions.toggleGame(game) })
                        FilterChip(
                            selected = game.featured,
                            onClick = { actions.updateDetailedGame(game.copy(featured = !game.featured)) },
                            label = { Text("Featured") }
                        )
                    }
                }
            }
        }
        item {
            GlassCard(accentColor = ElectricPurple) {
                Text("Create Tournament Event", style = MaterialTheme.typography.titleMedium, color = OneVOneTheme.colors.textPrimary)
                OutlinedTextField(value = tourTitle, onValueChange = { tourTitle = it }, label = { Text("Tournament Title") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = tourPrize, onValueChange = { tourPrize = it.filter(Char::isDigit) }, label = { Text("Prize Pool Points") }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                Button(
                    enabled = tourTitle.isNotBlank(),
                    onClick = {
                        actions.upsertTournament(
                            TournamentItem(
                                id = "tour_${UUID.randomUUID().toString().take(6)}",
                                titleAr = tourTitle, titleEn = tourTitle, gameId = GameId.BRAIN_DUEL,
                                format = TournamentFormat.SINGLE_ELIMINATION, maxPlayers = 8,
                                registeredPlayers = emptyList(), userRegistered = false,
                                entryFeeDemo = 100, prizePoolDemo = tourPrize.toIntOrNull() ?: 600,
                                minDivision = RankDivision.BRONZE, scheduleAr = "مباشر اليوم", scheduleEn = "Live Today",
                                status = "OPEN", bracketPairs = emptyList()
                            )
                        )
                        tourTitle = ""
                    },
                    modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp)
                ) { Text("Publish Tournament") }
            }
        }
        items(state.tournaments, key = { it.id }) { t ->
            GlassCard {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(if (lang == AppLanguage.AR) t.titleAr else t.titleEn, color = OneVOneTheme.colors.textPrimary)
                        Text("${t.status} • Prize: ${com.example.domain.economy.SypCurrencyFormatter.formatSyp(t.prizePoolDemo, lang)}", color = AmberGold, style = MaterialTheme.typography.bodySmall)
                    }
                    val firstPlayer = t.registeredPlayers.firstOrNull()
                    if (t.status != "COMPLETED" && firstPlayer != null) {
                        OutlinedButton(onClick = { actions.publishTournamentWinner(t.id, firstPlayer) }) {
                            Text("Publish Winner")
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AdminIndividualGameSettingsModule(state: ClubUiState, actions: V2ViewModelActions) {
    val s = LocalStrings.current
    var selectedGameId by remember { mutableStateOf(GameId.BRAIN_DUEL) }
    val game = state.games.firstOrNull { it.id == selectedGameId } ?: return

    var titleEn by remember(game.id) { mutableStateOf(game.titleEn) }
    var titleAr by remember(game.id) { mutableStateOf(game.titleAr) }
    var rulesEn by remember(game.id) { mutableStateOf(game.rulesEn) }
    var rulesAr by remember(game.id) { mutableStateOf(game.rulesAr) }
    var entryFee by remember(game.id) { mutableStateOf(game.entryFeeDemo.toString()) }
    var difficulty by remember(game.id) { mutableStateOf(game.difficultyLevel.toString()) }
    var stages by remember(game.id) { mutableStateOf(game.stagesCount.toString()) }
    var rounds by remember(game.id) { mutableStateOf(game.roundsCount.toString()) }
    var duration by remember(game.id) { mutableStateOf(game.roundDurationSec.toString()) }
    var minLvl by remember(game.id) { mutableStateOf(game.minLevelRequired.toString()) }
    var timeout by remember(game.id) { mutableStateOf(game.matchmakingTimeoutSec.toString()) }
    var botsOn by remember(game.id) { mutableStateOf(game.botsEnabled) }
    var announcementEn by remember(game.id) { mutableStateOf(game.announcementEn) }

    var qEn by remember { mutableStateOf("") }
    var qOpt1 by remember { mutableStateOf("") }
    var qOpt2 by remember { mutableStateOf("") }

    val gameBots = remember(state.aiBots, selectedGameId) { state.aiBots.filter { it.preferredGame == selectedGameId } }
    val gameUpgrades = remember(state.upgrades, selectedGameId) { state.upgrades.filter { it.gameId == selectedGameId } }
    val gameMatchesCount = remember(state.matchHistory, selectedGameId) { state.matchHistory.count { it.gameId == selectedGameId } }

    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(state.games, key = { it.id.code }) { g ->
                    FilterChip(
                        selected = selectedGameId == g.id,
                        onClick = { selectedGameId = g.id },
                        label = { Text(g.titleEn, maxLines = 1) },
                        modifier = Modifier.testTag("ind_game_chip_${g.id.code}")
                    )
                }
            }
        }
        item {
            GlassCard(accentColor = ElectricCyan) {
                Text("Independent Configuration: ${game.titleEn} ($gameMatchesCount matches)", style = MaterialTheme.typography.titleMedium, color = OneVOneTheme.colors.textPrimary)
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(value = titleEn, onValueChange = { titleEn = it }, label = { Text("Title (EN)") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = titleAr, onValueChange = { titleAr = it }, label = { Text("العنوان (AR)") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = rulesEn, onValueChange = { rulesEn = it }, label = { Text("Rules & Mechanics (EN)") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = rulesAr, onValueChange = { rulesAr = it }, label = { Text("القواعد (AR)") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = announcementEn, onValueChange = { announcementEn = it }, label = { Text("Game Announcement") }, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(value = entryFee, onValueChange = { entryFee = it.filter(Char::isDigit) }, label = { Text("Entry") }, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = difficulty, onValueChange = { difficulty = it.filter(Char::isDigit) }, label = { Text("Diff 1-5") }, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = minLvl, onValueChange = { minLvl = it.filter(Char::isDigit) }, label = { Text("Min Lvl") }, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(value = stages, onValueChange = { stages = it.filter(Char::isDigit) }, label = { Text("Stages") }, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = rounds, onValueChange = { rounds = it.filter(Char::isDigit) }, label = { Text("Rounds") }, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = duration, onValueChange = { duration = it.filter(Char::isDigit) }, label = { Text("Sec/Rnd") }, modifier = Modifier.weight(1f))
                }
                OutlinedTextField(value = timeout, onValueChange = { timeout = it.filter(Char::isDigit) }, label = { Text("Matchmaking Timeout (sec)") }, modifier = Modifier.fillMaxWidth())
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("AI Bots Enabled for Game", color = OneVOneTheme.colors.textSecondary)
                    Switch(checked = botsOn, onCheckedChange = { botsOn = it })
                }
                NeonGradientButton(
                    text = "${s.save} (${game.id.code})",
                    onClick = {
                        val fee = entryFee.toIntOrNull() ?: game.entryFeeDemo
                        actions.updateDetailedGame(
                            game.copy(
                                titleEn = titleEn, titleAr = titleAr, rulesEn = rulesEn, rulesAr = rulesAr,
                                entryFeeDemo = fee, defaultRewardDemo = (fee * 2 * state.economyConfig.winnerPercent) / 100,
                                difficultyLevel = (difficulty.toIntOrNull() ?: 2).coerceIn(1, 5),
                                stagesCount = (stages.toIntOrNull() ?: 3).coerceAtLeast(1),
                                roundsCount = (rounds.toIntOrNull() ?: 10).coerceAtLeast(1),
                                roundDurationSec = (duration.toIntOrNull() ?: 14).coerceAtLeast(3),
                                minLevelRequired = (minLvl.toIntOrNull() ?: 1).coerceAtLeast(1),
                                matchmakingTimeoutSec = (timeout.toIntOrNull() ?: 20).coerceAtLeast(5),
                                botsEnabled = botsOn, announcementEn = announcementEn, announcementAr = announcementEn
                            )
                        )
                    },
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "save_individual_game_btn"
                )
            }
        }
        if (gameBots.isNotEmpty()) {
            item { Text("AI Bots for ${game.titleEn}", style = MaterialTheme.typography.titleMedium, color = OneVOneTheme.colors.textPrimary) }
            items(gameBots, key = { it.id }) { bot ->
                GlassCard {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("${bot.nameEn} • Elo ${bot.rating} • ${bot.difficulty.name}", color = OneVOneTheme.colors.textPrimary)
                        Switch(checked = bot.enabled, onCheckedChange = { actions.upsertBot(bot.copy(enabled = it)) })
                    }
                }
            }
        }
        if (gameUpgrades.isNotEmpty()) {
            item { Text("Game Equipment & Shop Items", style = MaterialTheme.typography.titleMedium, color = OneVOneTheme.colors.textPrimary) }
            items(gameUpgrades, key = { it.id }) { upg ->
                GlassCard {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("${upg.nameEn} • ${com.example.domain.economy.SypCurrencyFormatter.formatSyp(upg.pricePoints, state.language)}", color = OneVOneTheme.colors.textPrimary, modifier = Modifier.weight(1f))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedButton(onClick = { actions.upsertUpgrade(upg.copy(pricePoints = upg.pricePoints + 25)) }) { Text("+25") }
                            Switch(checked = upg.available, onCheckedChange = { actions.upsertUpgrade(upg.copy(available = it)) })
                        }
                    }
                }
            }
        }
        if (selectedGameId == GameId.BRAIN_DUEL) {
            item {
                GlassCard(accentColor = ElectricPurple) {
                    Text("Brain Duel Question Bank (${state.questions.size})", style = MaterialTheme.typography.titleMedium, color = OneVOneTheme.colors.textPrimary)
                    OutlinedTextField(value = qEn, onValueChange = { qEn = it }, label = { Text("New Question Prompt") }, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(value = qOpt1, onValueChange = { qOpt1 = it }, label = { Text("Correct Answer") }, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = qOpt2, onValueChange = { qOpt2 = it }, label = { Text("Distractor") }, modifier = Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(6.dp))
                    Button(
                        enabled = qEn.isNotBlank() && qOpt1.isNotBlank() && qOpt2.isNotBlank(),
                        onClick = {
                            actions.upsertQuestion(
                                BrainQuestion("q_${UUID.randomUUID().toString().take(6)}", BrainCategory.LOGIC, 2, 14, qEn, qEn, listOf(qOpt1, qOpt2), listOf(qOpt1, qOpt2), 0, "إجابة مخصصة", "Custom")
                            )
                            qEn = ""; qOpt1 = ""; qOpt2 = ""
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Add Question") }
                }
            }
            items(state.questions.take(6), key = { it.id }) { q ->
                GlassCard {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(q.promptEn, color = OneVOneTheme.colors.textSecondary, modifier = Modifier.weight(1f))
                        IconButton(onClick = { actions.deleteQuestion(q.id) }) { Icon(Icons.Default.Delete, contentDescription = "Delete", tint = CrimsonAlert) }
                    }
                }
            }
        }
    }
}

@Composable
fun AdminLuckActivitiesModule(state: ClubUiState, actions: V2ViewModelActions) {
    var selectedGameId by remember { mutableStateOf(GameId.SPIN_WHEEL) }
    val luckGames = listOf(GameId.SPIN_WHEEL, GameId.SCRATCHY, GameId.LUCKY_777, GameId.NUMBER_DRAW)
    val cfg = state.luckConfigs.firstOrNull { it.gameId == selectedGameId } ?: LuckActivityConfig(selectedGameId, selectedGameId.code, selectedGameId.code)
    val baseTiers = state.luckPrizeTiers.filter { it.gameId == selectedGameId }

    var enabled by remember(selectedGameId, cfg) { mutableStateOf(cfg.enabled) }
    var cost by remember(selectedGameId, cfg) { mutableStateOf(cfg.entryCostPoints.toString()) }
    var attemptLimit by remember(selectedGameId, cfg) { mutableStateOf(cfg.dailyAttemptLimit.toString()) }
    var budget by remember(selectedGameId, cfg) { mutableStateOf(cfg.dailyBudgetPoints.toString()) }
    var editableTiers by remember(selectedGameId, baseTiers) { mutableStateOf(baseTiers) }

    val probSum = editableTiers.filter { it.active }.sumOf { it.probabilityPercent }
    val validProb = LuckProbabilityEngine.validateProbabilities(editableTiers).isSuccess

    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(luckGames) { g ->
                    FilterChip(selected = selectedGameId == g, onClick = { selectedGameId = g }, label = { Text(g.code) })
                }
            }
        }
        item {
            GlassCard(accentColor = AmberGold) {
                Text("Luck Config: ${cfg.titleEn}", style = MaterialTheme.typography.titleMedium, color = OneVOneTheme.colors.textPrimary)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Activity Enabled", color = OneVOneTheme.colors.textSecondary)
                    Switch(checked = enabled, onCheckedChange = { enabled = it })
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(value = cost, onValueChange = { cost = it.filter(Char::isDigit) }, label = { Text("Cost") }, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = attemptLimit, onValueChange = { attemptLimit = it.filter(Char::isDigit) }, label = { Text("Daily Max") }, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = budget, onValueChange = { budget = it.filter(Char::isDigit) }, label = { Text("Budget") }, modifier = Modifier.weight(1f))
                }
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = {
                        actions.updateLuckConfig(
                            cfg.copy(
                                enabled = enabled,
                                entryCostPoints = cost.toIntOrNull() ?: 0,
                                dailyAttemptLimit = (attemptLimit.toIntOrNull() ?: 5).coerceAtLeast(1),
                                dailyBudgetPoints = budget.toIntOrNull() ?: 2000
                            )
                        )
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Save Luck Rules & Budget") }
            }
        }
        item {
            GlassCard(accentColor = if (validProb) EmeraldWin else CrimsonAlert) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Published Odds Total: $probSum%", color = if (validProb) EmeraldWin else CrimsonAlert, style = MaterialTheme.typography.titleMedium)
                    OutlinedButton(onClick = {
                        editableTiers = editableTiers + LuckPrizeTier("tier_${UUID.randomUUID().toString().take(5)}", selectedGameId, "جائزة جديدة", "New Prize Tier", 40, 0, 50, 50)
                    }) { Icon(Icons.Default.Add, contentDescription = null); Text("Tier") }
                }
                Spacer(Modifier.height(6.dp))
                editableTiers.forEachIndexed { idx, tier ->
                    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1.4f)) {
                            Text(tier.labelEn, color = OneVOneTheme.colors.textPrimary, style = MaterialTheme.typography.labelLarge)
                            Text("Stock: ${if (tier.totalQuantity < 0) "∞" else "${tier.remainingQuantity}/${tier.totalQuantity}"}", color = OneVOneTheme.colors.mutedText, style = MaterialTheme.typography.labelSmall)
                        }
                        OutlinedTextField(
                            value = tier.prizePoints.toString(),
                            onValueChange = { v -> editableTiers = editableTiers.toMutableList().apply { set(idx, tier.copy(prizePoints = v.filter(Char::isDigit).toIntOrNull() ?: 0)) } },
                            label = { Text("SYP") },
                            modifier = Modifier.weight(0.8f)
                        )
                        OutlinedTextField(
                            value = tier.probabilityPercent.toString(),
                            onValueChange = { v -> editableTiers = editableTiers.toMutableList().apply { set(idx, tier.copy(probabilityPercent = v.filter(Char::isDigit).toIntOrNull() ?: 0)) } },
                            label = { Text("%") },
                            modifier = Modifier.weight(0.7f)
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                NeonGradientButton(
                    text = "Save Probability Table (Must = 100%)",
                    enabled = validProb,
                    onClick = { actions.replaceLuckTiers(selectedGameId, editableTiers) },
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "save_luck_tiers_btn"
                )
            }
        }
        items(state.luckAttempts.filter { it.gameId == selectedGameId }.take(8), key = { it.id }) { rec ->
            GlassCard {
                Text("${rec.username}: ${rec.prizeLabelEn} (+${com.example.domain.economy.SypCurrencyFormatter.formatSyp(rec.prizePoints, state.language)}) • ${rec.outcomeDigest}", color = OneVOneTheme.colors.textSecondary, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}
