package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.economy.SypCurrencyFormatter
import com.example.domain.model.GameCatalogItem
import com.example.domain.model.GameCategory
import com.example.domain.model.GameId
import com.example.i18n.AppLanguage
import com.example.i18n.LocalStrings
import com.example.ui.ClubUiState
import com.example.ui.components.GameCoverArtwork
import com.example.ui.components.GlassCard
import com.example.ui.components.NeonGradientButton
import com.example.ui.components.StatusBadge
import com.example.ui.theme.*

@Composable
fun GamesLibraryScreen(
    state: ClubUiState,
    onPlayGame: (GameCatalogItem) -> Unit,
    onOpenTankUpgrades: () -> Unit,
    onOpenArsenalInventory: () -> Unit = onOpenTankUpgrades
) {
    val s = LocalStrings.current
    val lang = state.language
    var selectedFilter by remember { mutableStateOf<GameCategory?>(null) }
    val userLevel = state.currentUser?.level ?: 1
    val mediaById = remember(state.mediaAssets) { state.mediaAssets.associateBy { it.id } }

    val filteredGames = remember(state.games, selectedFilter) {
        state.games
            .filter { it.enabled && (selectedFilter == null || it.category == selectedFilter) }
            .sortedBy { it.sortOrder }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("games_library_screen"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(s.navGames, style = MaterialTheme.typography.headlineMedium, color = OneVOneTheme.colors.textPrimary)
                OutlinedButton(
                    onClick = onOpenArsenalInventory,
                    border = BorderStroke(1.dp, OneVOneTheme.colors.cyan),
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("open_unified_arsenal_btn")
                ) {
                    Icon(Icons.Default.Build, contentDescription = null, tint = OneVOneTheme.colors.cyan, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (lang == AppLanguage.AR) "الترسانة والمخزون" else "Armory & Gear", color = OneVOneTheme.colors.cyan)
                }
            }
            Spacer(Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = selectedFilter == null,
                        onClick = { selectedFilter = null },
                        label = { Text(s.allGames) }
                    )
                }
                item {
                    FilterChip(
                        selected = selectedFilter == GameCategory.SKILL_DUEL,
                        onClick = { selectedFilter = GameCategory.SKILL_DUEL },
                        label = { Text(s.skillDuels) }
                    )
                }
                item {
                    FilterChip(
                        selected = selectedFilter == GameCategory.CHANCE_DEMO,
                        onClick = { selectedFilter = GameCategory.CHANCE_DEMO },
                        label = { Text(s.demoEntertainment) }
                    )
                }
            }
        }

        items(filteredGames, key = { it.id.code }) { game ->
            val levelMet = userLevel >= game.minLevelRequired
            val coverAsset = mediaById[game.coverMediaId]
            val announcement = if (lang == AppLanguage.AR) game.announcementAr else game.announcementEn

            GlassCard(
                accentColor = if (game.isChanceDemoOnly) AmberGold else ElectricPurple,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("game_card_${game.id.code}"),
                onClick = { if (levelMet) onPlayGame(game) }
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    GameCoverArtwork(
                        gameId = game.id,
                        customMediaPath = coverAsset?.filePath,
                        remoteMediaUrl = coverAsset?.remoteUrl,
                        modifier = Modifier
                            .size(width = 112.dp, height = 96.dp)
                            .clip(RoundedCornerShape(14.dp))
                    )
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            StatusBadge(
                                text = if (game.isChanceDemoOnly) s.freeEntertainmentBadge else s.skillDuels,
                                color = if (game.isChanceDemoOnly) AmberGold else ElectricBlue
                            )
                            if (game.minLevelRequired > 1) {
                                StatusBadge(
                                    text = "${s.levelLabel} ${game.minLevelRequired}+",
                                    color = if (levelMet) EmeraldWin else CrimsonAlert
                                )
                            }
                        }
                        Text(
                            text = if (lang == AppLanguage.AR) game.titleAr else game.titleEn,
                            style = MaterialTheme.typography.titleMedium,
                            color = OneVOneTheme.colors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (lang == AppLanguage.AR) game.descAr else game.descEn,
                            style = MaterialTheme.typography.bodySmall,
                            color = OneVOneTheme.colors.textSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (announcement.isNotBlank()) {
                            Text(
                                text = "★ $announcement",
                                style = MaterialTheme.typography.labelSmall,
                                color = OneVOneTheme.colors.gold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "${game.roundsCount} ${if (lang == AppLanguage.AR) "جولات" else "Rounds"} • ${game.roundDurationSec}s • ${if (lang == AppLanguage.AR) "الدخول:" else "Entry:"} ${SypCurrencyFormatter.formatClubPoints(game.entryFeeDemo, lang)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = OneVOneTheme.colors.cyan
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (game.id == GameId.TANK_BATTLE) {
                        OutlinedButton(
                            onClick = onOpenTankUpgrades,
                            border = BorderStroke(1.dp, OneVOneTheme.colors.cyan),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("tank_upgrade_shop_btn")
                        ) {
                            Icon(Icons.Default.Build, contentDescription = null, tint = OneVOneTheme.colors.cyan, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(s.upgradeShop, color = OneVOneTheme.colors.cyan, maxLines = 1)
                        }
                    }
                    NeonGradientButton(
                        text = if (levelMet) s.playNow else "${s.levelLabel} ${game.minLevelRequired}+",
                        icon = Icons.Default.PlayArrow,
                        enabled = levelMet,
                        onClick = { onPlayGame(game) },
                        modifier = Modifier.weight(1f),
                        testTag = "play_game_${game.id.code}"
                    )
                }
            }
        }
    }
}
