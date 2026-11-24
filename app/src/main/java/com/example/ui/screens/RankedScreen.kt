package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.SportsKabaddi
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.domain.economy.CompetitionEconomy
import com.example.domain.economy.SypCurrencyFormatter
import com.example.domain.model.*
import com.example.i18n.AppLanguage
import com.example.i18n.LocalStrings
import com.example.ui.ClubUiState
import com.example.ui.components.EmptyStateBox
import com.example.ui.components.GlassCard
import com.example.ui.components.NeonGradientButton
import com.example.ui.components.StatusBadge
import com.example.ui.components.divisionColor
import com.example.ui.theme.*

@Composable
fun RankedScreen(
    state: ClubUiState,
    onRegisterTournament: (String) -> Unit,
    onOpenPlayerProfile: (String) -> Unit = {},
    onStartQuickBattle: (GameCatalogItem) -> Unit = {},
    onOpenPlayersDirectory: () -> Unit = {}
) {
    val s = LocalStrings.current
    val lang = state.language
    val isAr = lang == AppLanguage.AR
    var tabIndex by remember { mutableIntStateOf(0) }
    var selectedGameFilter by remember { mutableStateOf(GameId.BRAIN_DUEL) }

    val user = state.currentUser
    val userDiv = CompetitionEconomy.resolveDivision(user?.eloRating ?: 1200, state.economyConfig.divisionThresholds)
    val recentChallengeConvs = remember(state.conversations) {
        state.conversations.filter { it.lastMessageType == MessageType.CHALLENGE_INVITE || it.lastMessageType == MessageType.ROOM_LINK }
    }

    Column(modifier = Modifier.fillMaxSize().testTag("ranked_screen")) {
        ScrollableTabRow(
            selectedTabIndex = tabIndex,
            containerColor = OneVOneTheme.colors.surfaceBg,
            contentColor = OneVOneTheme.colors.textPrimary,
            edgePadding = 12.dp
        ) {
            Tab(selected = tabIndex == 0, onClick = { tabIndex = 0 }, text = { Text(if (isAr) "المواجهات" else "Battles", maxLines = 1) })
            Tab(selected = tabIndex == 1, onClick = { tabIndex = 1 }, text = { Text(s.globalLeaderboard, maxLines = 1) })
            Tab(selected = tabIndex == 2, onClick = { tabIndex = 2 }, text = { Text(s.gameLeaderboard, maxLines = 1) })
            Tab(selected = tabIndex == 3, onClick = { tabIndex = 3 }, text = { Text(s.tournamentsTitle, maxLines = 1) })
        }

        when (tabIndex) {
            0 -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize().testTag("battles_hub_list"),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        GlassCard(accentColor = ElectricPurple) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(if (isAr) "مركز المواجهات والتحديات" else "1v1 Battles & Competitions Hub", style = MaterialTheme.typography.titleLarge, color = OneVOneTheme.colors.textPrimary)
                                    Text("W: ${user?.wins ?: 0} • L: ${user?.losses ?: 0} • ${user?.eloRating ?: 1200} Elo", style = MaterialTheme.typography.bodySmall, color = OneVOneTheme.colors.cyan)
                                }
                                StatusBadge(if (isAr) userDiv.titleAr else userDiv.titleEn, divisionColor(userDiv))
                            }
                            Spacer(Modifier.height(10.dp))
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                val firstGame = state.games.firstOrNull { it.enabled && !it.isChanceDemoOnly }
                                if (firstGame != null) {
                                    NeonGradientButton(
                                        text = if (isAr) "مبارزة سريعة" else "Quick Duel",
                                        icon = Icons.Default.SportsKabaddi,
                                        onClick = { onStartQuickBattle(firstGame) },
                                        modifier = Modifier.weight(1f),
                                        testTag = "battles_quick_duel_btn"
                                    )
                                }
                                OutlinedButton(
                                    onClick = onOpenPlayersDirectory,
                                    modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp)
                                ) {
                                    Text(if (isAr) "تحدي لاعب" else "Challenge Player", maxLines = 1)
                                }
                            }
                        }
                    }

                    if (recentChallengeConvs.isNotEmpty()) {
                        item {
                            Text(if (isAr) "تحديات المحادثات النشطة" else "Active Player Challenges", style = MaterialTheme.typography.titleMedium, color = OneVOneTheme.colors.textPrimary)
                        }
                        items(recentChallengeConvs.take(3), key = { it.id }) { conv ->
                            val peerId = conv.otherParticipantId(user?.id.orEmpty())
                            GlassCard(accentColor = OneVOneTheme.colors.gold, onClick = { onOpenPlayerProfile(peerId) }) {
                                Text(conv.lastMessagePreview, style = MaterialTheme.typography.titleSmall, color = OneVOneTheme.colors.textPrimary)
                                Text("${conv.lastSenderId} • 1v1 Room", style = MaterialTheme.typography.bodySmall, color = OneVOneTheme.colors.gold)
                            }
                        }
                    }

                    item {
                        Text(s.recentMatches, style = MaterialTheme.typography.titleMedium, color = OneVOneTheme.colors.textPrimary)
                    }
                    if (state.matchHistory.isEmpty()) {
                        item { EmptyStateBox(Icons.Default.History, s.noMatchesYet) }
                    } else {
                        items(state.matchHistory.take(15), key = { it.id }) { rec ->
                            val gameTitle = state.games.firstOrNull { it.id == rec.gameId }?.let { if (isAr) it.titleAr else it.titleEn } ?: rec.gameId.code
                            val badgeCol = if (rec.won) OneVOneTheme.colors.win else if (rec.draw) OneVOneTheme.colors.blue else OneVOneTheme.colors.alert
                            GlassCard(accentColor = badgeCol) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("$gameTitle • vs ${rec.opponentName}", style = MaterialTheme.typography.titleSmall, color = OneVOneTheme.colors.textPrimary)
                                        Text("${rec.playerScore} - ${rec.opponentScore} • ${rec.mode.name} • ${if (rec.opponentIsBot) s.aiBotBadge else "PvP"}", style = MaterialTheme.typography.bodySmall, color = OneVOneTheme.colors.mutedText)
                                    }
                                    StatusBadge(
                                        text = if (rec.won) "+${SypCurrencyFormatter.formatSyp(rec.winnerReward, lang)}" else if (rec.draw) "DRAW" else "DEFEAT",
                                        color = badgeCol
                                    )
                                }
                            }
                        }
                    }
                }
            }
            1 -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        GlassCard(accentColor = divisionColor(userDiv)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = if (lang == AppLanguage.AR) state.economyConfig.seasonNameAr else state.economyConfig.seasonNameEn,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = OneVOneTheme.colors.cyan
                                    )
                                    Text("${user?.eloRating ?: 1200} Elo", style = MaterialTheme.typography.headlineMedium, color = OneVOneTheme.colors.textPrimary)
                                    Text(
                                        text = "${s.winStreakLabel}: ${user?.winStreak ?: 0} • ${s.lossStreakLabel}: ${user?.lossStreak ?: 0}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = OneVOneTheme.colors.textSecondary
                                    )
                                }
                                StatusBadge(
                                    text = if (lang == AppLanguage.AR) userDiv.titleAr else userDiv.titleEn,
                                    color = divisionColor(userDiv)
                                )
                            }
                        }
                    }

                    item {
                        Text(s.divisionsTitle, style = MaterialTheme.typography.titleMedium, color = OneVOneTheme.colors.textPrimary)
                        Spacer(Modifier.height(6.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(RankDivision.entries) { div ->
                                val threshold = state.economyConfig.divisionThresholds[div] ?: div.defaultMinElo
                                Surface(
                                    color = OneVOneTheme.colors.cardBg,
                                    border = BorderStroke(1.dp, divisionColor(div).copy(alpha = 0.6f)),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                                        Text(if (lang == AppLanguage.AR) div.titleAr else div.titleEn, style = MaterialTheme.typography.labelLarge, color = divisionColor(div))
                                        Text("$threshold+ Elo", style = MaterialTheme.typography.labelSmall, color = OneVOneTheme.colors.mutedText)
                                    }
                                }
                            }
                        }
                    }

                    val rankedList = state.allPlayers
                        .filter { !it.isBot && it.id != OFFICIAL_SUPPORT_USER_ID }
                        .sortedByDescending { it.eloRating }
                    itemsIndexed(rankedList) { idx, p ->
                        val div = CompetitionEconomy.resolveDivision(p.eloRating, state.economyConfig.divisionThresholds)
                        GlassCard(
                            accentColor = if (p.isCurrentUser) OneVOneTheme.colors.purple else OneVOneTheme.colors.glassBorder,
                            onClick = { onOpenPlayerProfile(p.id) }
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text("#${idx + 1}", style = MaterialTheme.typography.titleMedium, color = OneVOneTheme.colors.gold)
                                    Column {
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Text(p.username, style = MaterialTheme.typography.titleSmall, color = OneVOneTheme.colors.textPrimary)
                                            StatusBadge("${s.levelLabel} ${p.level}", OneVOneTheme.colors.blue)
                                        }
                                        Text("W:${p.wins} / L:${p.losses} • ${if (lang == AppLanguage.AR) div.titleAr else div.titleEn}", style = MaterialTheme.typography.bodySmall, color = OneVOneTheme.colors.mutedText)
                                    }
                                }
                                Text("${p.eloRating}", style = MaterialTheme.typography.titleMedium, color = OneVOneTheme.colors.cyan)
                            }
                        }
                    }
                }
            }
            2 -> {
                val skillGames = state.games.filter { !it.isChanceDemoOnly }
                val sorted = state.allPlayers
                    .filter { !it.isBot && it.id != OFFICIAL_SUPPORT_USER_ID }
                    .sortedByDescending {
                        if (it.favoriteGame == selectedGameFilter) it.eloRating + 120 else it.eloRating
                    }
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(skillGames) { g ->
                                FilterChip(
                                    selected = selectedGameFilter == g.id,
                                    onClick = { selectedGameFilter = g.id },
                                    label = { Text(if (lang == AppLanguage.AR) g.titleAr else g.titleEn) }
                                )
                            }
                        }
                    }
                    itemsIndexed(sorted) { idx, p ->
                        GlassCard(onClick = { onOpenPlayerProfile(p.id) }) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("#${idx + 1}  ${p.username}", style = MaterialTheme.typography.titleSmall, color = OneVOneTheme.colors.textPrimary)
                                Text("${p.eloRating} Elo", style = MaterialTheme.typography.labelLarge, color = OneVOneTheme.colors.blue)
                            }
                        }
                    }
                }
            }
            3 -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(state.tournaments, key = { it.id }) { tour ->
                        GlassCard(accentColor = OneVOneTheme.colors.purple) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(if (lang == AppLanguage.AR) tour.titleAr else tour.titleEn, style = MaterialTheme.typography.titleMedium, color = OneVOneTheme.colors.textPrimary)
                                    Text(if (lang == AppLanguage.AR) tour.format.titleAr else tour.format.titleEn, style = MaterialTheme.typography.labelMedium, color = OneVOneTheme.colors.cyan)
                                }
                                StatusBadge(tour.status, if (tour.status == "ACTIVE") OneVOneTheme.colors.win else OneVOneTheme.colors.gold)
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(if (lang == AppLanguage.AR) tour.scheduleAr else tour.scheduleEn, style = MaterialTheme.typography.bodySmall, color = OneVOneTheme.colors.textSecondary)
                            Text("${s.participantsLabel}: ${tour.registeredPlayers.size}/${tour.maxPlayers} • ${tour.prizePoolDemo} ${s.pointsLabel}", style = MaterialTheme.typography.bodySmall, color = OneVOneTheme.colors.gold)
                            if (tour.championName.isNotBlank()) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Icon(Icons.Default.EmojiEvents, contentDescription = null, tint = OneVOneTheme.colors.gold, modifier = Modifier.size(16.dp))
                                    Text("Champion: ${tour.championName}", style = MaterialTheme.typography.labelLarge, color = OneVOneTheme.colors.gold)
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            Surface(color = OneVOneTheme.colors.surfaceBg, shape = RoundedCornerShape(10.dp), border = BorderStroke(1.dp, OneVOneTheme.colors.glassBorder)) {
                                Column(modifier = Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(s.bracketLabel, style = MaterialTheme.typography.labelMedium, color = OneVOneTheme.colors.purple)
                                    tour.bracketPairs.forEach { pair ->
                                        Text("• $pair", style = MaterialTheme.typography.bodySmall, color = OneVOneTheme.colors.textSecondary)
                                    }
                                }
                            }
                            Spacer(Modifier.height(10.dp))
                            NeonGradientButton(
                                text = if (tour.userRegistered) s.registeredLabel else s.registerNow,
                                enabled = !tour.userRegistered && tour.status != "COMPLETED",
                                onClick = { onRegisterTournament(tour.id) },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }
        }
    }
}
