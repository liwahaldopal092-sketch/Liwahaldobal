package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.economy.CompetitionEconomy
import com.example.domain.model.*
import com.example.i18n.AppLanguage
import com.example.i18n.LocalStrings
import com.example.ui.ClubUiState
import com.example.ui.components.*
import com.example.ui.theme.*

@Composable
fun HomeScreen(
    state: ClubUiState,
    onOpenGameMatchmaking: (GameCatalogItem) -> Unit,
    onNavigateToGames: () -> Unit,
    onNavigateToRanked: () -> Unit,
    onNavigateToRewards: () -> Unit,
    onOpenWallet: () -> Unit,
    onOpenProfile: () -> Unit,
    onToggleLanguage: () -> Unit,
    onClaimDailyLogin: () -> Unit,
    onClaimMission: (String) -> Unit,
    onRegisterTournament: (String) -> Unit
) {
    val s = LocalStrings.current
    val lang = state.language
    val user = state.currentUser
    val division = CompetitionEconomy.resolveDivision(user?.eloRating ?: 1200, state.economyConfig.divisionThresholds)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("home_screen_list"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // User Profile Summary Header (Avatar, Username, Level, Division, Points)
        item {
            HomeProfileSummaryHeader(
                user = user,
                division = division,
                points = state.wallet.currentPoints,
                language = lang,
                onOpenProfile = onOpenProfile,
                onOpenWallet = onOpenWallet,
                onToggleLanguage = onToggleLanguage
            )
        }

        // Local Demo Mode & Tagline Pill
        item {
            Surface(
                color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.12f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f)),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(18.dp))
                    Text(
                        text = s.demoModeBanner,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Hero Championship Banner + Promotional Carousel
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(190.dp)
                    .clip(RoundedCornerShape(22.dp))
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_esports_hero),
                    contentDescription = "1V1 CLUB Hero Arena",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    MaterialTheme.colorScheme.background.copy(alpha = 0.92f),
                                    MaterialTheme.colorScheme.background.copy(alpha = 0.45f)
                                )
                            )
                        )
                        .padding(16.dp)
                ) {
                    Column(
                        modifier = Modifier.align(Alignment.CenterStart),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            StatusBadge(s.secondaryTitle, MaterialTheme.colorScheme.secondary)
                            StatusBadge(if (lang == AppLanguage.AR) division.titleAr else division.titleEn, divisionColor(division))
                        }
                        Text(
                            text = "${s.brandName} — ${s.tagline}",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (lang == AppLanguage.AR) state.economyConfig.seasonNameAr else state.economyConfig.seasonNameEn,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(4.dp))
                        val brainGame = state.games.firstOrNull { it.id == GameId.BRAIN_DUEL }
                        if (brainGame != null) {
                            NeonGradientButton(
                                text = "${s.playNow} • ${if (lang == AppLanguage.AR) brainGame.titleAr else brainGame.titleEn}",
                                icon = Icons.Default.FlashOn,
                                onClick = { onOpenGameMatchmaking(brainGame) },
                                testTag = "hero_play_brain_duel"
                            )
                        }
                    }
                }
            }
        }

        // Announcements & Promotional Banners
        val activePromos = state.promoBanners.filter { it.active }
        if (activePromos.isNotEmpty()) {
            item {
                SectionHeader(title = s.announcements, actionLabel = null, onAction = null)
                Spacer(Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(activePromos) { banner ->
                        GlassCard(
                            accentColor = ElectricPurple,
                            modifier = Modifier.width(280.dp),
                            onClick = {
                                when (banner.placement) {
                                    PromoPlacement.GAMES -> onNavigateToGames()
                                    PromoPlacement.WALLET, PromoPlacement.REWARDS -> onNavigateToRewards()
                                    PromoPlacement.TOURNAMENTS -> onNavigateToRanked()
                                    else -> state.games.firstOrNull()?.let(onOpenGameMatchmaking)
                                }
                            }
                        ) {
                            StatusBadge(
                                text = if (lang == AppLanguage.AR) banner.placement.titleAr else banner.placement.titleEn,
                                color = ElectricPurpleGlow
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = if (lang == AppLanguage.AR) banner.titleAr else banner.titleEn,
                                style = MaterialTheme.typography.titleMedium,
                                color = PureWhite,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (lang == AppLanguage.AR) banner.subtitleAr else banner.subtitleEn,
                                style = MaterialTheme.typography.bodySmall,
                                color = SoftSilver,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = if (lang == AppLanguage.AR) banner.ctaAr else banner.ctaEn,
                                style = MaterialTheme.typography.labelLarge,
                                color = ElectricCyan
                            )
                        }
                    }
                }
            }
        }

        // Daily Login + Daily Missions
        item {
            Column(modifier = Modifier.testTag("home_daily_missions_section")) {
                SectionHeader(title = s.dailyMissions, actionLabel = s.viewAll, onAction = onNavigateToRewards)
            }
            Spacer(Modifier.height(8.dp))
            GlassCard(accentColor = AmberGold) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(s.dailyLoginReward, style = MaterialTheme.typography.titleMedium, color = PureWhite)
                        Text("+150 ${s.pointsLabel} • +80 XP", style = MaterialTheme.typography.bodySmall, color = AmberGold)
                    }
                    Button(
                        onClick = onClaimDailyLogin,
                        enabled = !state.dailyLoginClaimed,
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("claim_daily_login_btn"),
                        colors = ButtonDefaults.buttonColors(containerColor = AmberGold, contentColor = ObsidianGraphite)
                    ) {
                        Text(if (state.dailyLoginClaimed) s.claimed else s.claim, fontWeight = FontWeight.Bold)
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            val dailyMissions = state.missions.filter { it.active && it.type == MissionType.DAILY }.take(2)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                dailyMissions.forEach { m ->
                    val ready = m.progress >= m.target && !m.claimed
                    GlassCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(if (lang == AppLanguage.AR) m.titleAr else m.titleEn, style = MaterialTheme.typography.titleSmall, color = PureWhite)
                                Text(if (lang == AppLanguage.AR) m.descAr else m.descEn, style = MaterialTheme.typography.bodySmall, color = MutedSlate)
                                Spacer(Modifier.height(6.dp))
                                LinearProgressIndicator(
                                    progress = { (m.progress.toFloat() / m.target.coerceAtLeast(1)).coerceIn(0f, 1f) },
                                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(4.dp)),
                                    color = ElectricBlue,
                                    trackColor = SubtleDivider
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            FilledTonalButton(
                                onClick = { onClaimMission(m.id) },
                                enabled = ready,
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                            ) {
                                Text(if (m.claimed) s.claimed else "+${m.rewardPoints}")
                            }
                        }
                    }
                }
            }
        }

        // Featured Competitions & Recommended Games
        item {
            Column(modifier = Modifier.testTag("home_featured_competitions_section")) {
                SectionHeader(title = s.featuredCompetitions, actionLabel = s.viewAll, onAction = onNavigateToGames)
            }
            Spacer(Modifier.height(8.dp))
            val featured = state.games.filter { it.enabled && it.featured }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                items(featured) { game ->
                    GlassCard(
                        accentColor = ElectricBlue,
                        modifier = Modifier.width(235.dp),
                        onClick = { onOpenGameMatchmaking(game) }
                    ) {
                        GameCoverArtwork(
                            gameId = game.id,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(115.dp)
                                .clip(RoundedCornerShape(12.dp))
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = if (lang == AppLanguage.AR) game.titleAr else game.titleEn,
                            style = MaterialTheme.typography.titleMedium,
                            color = PureWhite,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (lang == AppLanguage.AR) game.subtitleAr else game.subtitleEn,
                            style = MaterialTheme.typography.bodySmall,
                            color = ElectricBlue,
                            maxLines = 1
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            StatusBadge("${game.entryFeeDemo} ${s.pointsLabel}", ElectricPurpleGlow)
                            Text(s.playNow, style = MaterialTheme.typography.labelLarge, color = ElectricCyan)
                        }
                    }
                }
            }
        }

        // Recommended Games Quick Row (includes Tank + Rocket + Demo games)
        item {
            SectionHeader(title = s.recommendedGames, actionLabel = s.viewAll, onAction = onNavigateToGames)
            Spacer(Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(state.games.filter { it.enabled }.take(6)) { game ->
                    Surface(
                        onClick = { onOpenGameMatchmaking(game) },
                        color = ElevatedNavyCard,
                        border = BorderStroke(1.dp, GlassBorder),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.width(155.dp)
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            GameCoverArtwork(
                                gameId = game.id,
                                modifier = Modifier.fillMaxWidth().height(72.dp).clip(RoundedCornerShape(10.dp))
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = if (lang == AppLanguage.AR) game.titleAr else game.titleEn,
                                style = MaterialTheme.typography.labelLarge,
                                color = PureWhite,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (game.isChanceDemoOnly) s.freeEntertainmentBadge else s.skillDuels,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (game.isChanceDemoOnly) AmberGold else ElectricBlue,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        // Active Tournaments
        item {
            Column(modifier = Modifier.testTag("home_active_tournaments_section")) {
                SectionHeader(title = s.activeTournaments, actionLabel = s.viewAll, onAction = onNavigateToRanked)
            }
            Spacer(Modifier.height(8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                state.tournaments.take(2).forEach { tour ->
                    GlassCard(accentColor = ElectricPurple) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (lang == AppLanguage.AR) tour.titleAr else tour.titleEn,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = PureWhite
                                )
                                Text(
                                    text = "${if (lang == AppLanguage.AR) tour.format.titleAr else tour.format.titleEn} • ${tour.registeredPlayers.size}/${tour.maxPlayers}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MutedSlate
                                )
                                Text(
                                    text = if (lang == AppLanguage.AR) tour.scheduleAr else tour.scheduleEn,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ElectricCyan
                                )
                            }
                            FilledTonalButton(
                                onClick = { onRegisterTournament(tour.id) },
                                enabled = !tour.userRegistered,
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                            ) {
                                Text(if (tour.userRegistered) s.registeredLabel else s.registerNow)
                            }
                        }
                    }
                }
            }
        }

        // Leaderboard Preview & Recent Matches
        item {
            SectionHeader(title = s.leaderboardPreview, actionLabel = s.viewAll, onAction = onNavigateToRanked)
            Spacer(Modifier.height(8.dp))
            GlassCard {
                state.allPlayers.take(3).forEachIndexed { idx, p ->
                    val div = CompetitionEconomy.resolveDivision(p.eloRating, state.economyConfig.divisionThresholds)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("#${idx + 1}", style = MaterialTheme.typography.titleSmall, color = AmberGold)
                            Column {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text(p.username, style = MaterialTheme.typography.titleSmall, color = PureWhite)
                                    StatusBadge(s.demoAccountBadge, ElectricBlue)
                                }
                                Text(if (lang == AppLanguage.AR) div.titleAr else div.titleEn, style = MaterialTheme.typography.bodySmall, color = divisionColor(div))
                            }
                        }
                        Text("${p.eloRating} Elo", style = MaterialTheme.typography.labelLarge, color = ElectricCyan)
                    }
                    if (idx < 2) HorizontalDivider(color = SubtleDivider)
                }
            }
        }

        item {
            SectionHeader(title = s.recentMatches, actionLabel = null, onAction = null)
            Spacer(Modifier.height(8.dp))
            if (state.matchHistory.isEmpty()) {
                EmptyStateBox(Icons.Default.History, s.noMatchesYet)
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    state.matchHistory.take(3).forEach { m ->
                        val gameTitle = state.games.firstOrNull { it.id == m.gameId }?.let {
                            if (lang == AppLanguage.AR) it.titleAr else it.titleEn
                        } ?: m.gameId.code
                        GlassCard(accentColor = if (m.won) EmeraldWin else if (m.draw) ElectricBlue else CrimsonAlert) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("$gameTitle • vs ${m.opponentName}", style = MaterialTheme.typography.titleSmall, color = PureWhite)
                                    Text(
                                        text = "${m.playerScore} - ${m.opponentScore} • ${if (m.opponentIsBot) s.aiBotBadge else s.demoAccountBadge}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MutedSlate
                                    )
                                }
                                StatusBadge(
                                    text = if (m.won) "+${m.winnerReward} ${s.pointsLabel}" else if (m.draw) "DRAW" else "-${m.entryFeePerPlayer}",
                                    color = if (m.won) EmeraldWin else if (m.draw) ElectricBlue else CrimsonAlert
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun HomeProfileSummaryHeader(
    user: PlayerAccount?,
    division: RankDivision,
    points: Int,
    language: AppLanguage,
    onOpenProfile: () -> Unit,
    onOpenWallet: () -> Unit,
    onToggleLanguage: () -> Unit
) {
    val s = LocalStrings.current
    val level = user?.level ?: 1
    val xpInLevel = (user?.xp ?: 0) % 250
    val xpProgress = (xpInLevel / 250f).coerceIn(0f, 1f)

    GlassCard(
        accentColor = MaterialTheme.colorScheme.primary,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("home_player_header")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .clickable(onClick = onOpenProfile)
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(
                                listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.secondary)
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = user?.avatarTag ?: "1V1",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onPrimary,
                        fontWeight = FontWeight.Bold
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = user?.username ?: "KareemX",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        StatusBadge(
                            text = "${s.levelLabel} $level",
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                    Text(
                        text = "${if (language == AppLanguage.AR) division.titleAr else division.titleEn} • ${user?.eloRating ?: 1460} Elo",
                        style = MaterialTheme.typography.bodySmall,
                        color = divisionColor(division),
                        maxLines = 1
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    onClick = onOpenWallet,
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.2f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("home_points_pill")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(Icons.Default.Bolt, contentDescription = s.pointsLabel, tint = AmberGold, modifier = Modifier.size(16.dp))
                        Text(
                            text = "$points ${s.pointsLabel}",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
                Surface(
                    onClick = onToggleLanguage,
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("language_switch_button")
                ) {
                    Text(
                        text = if (language == AppLanguage.AR) "EN" else "AR",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                    )
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        LinearProgressIndicator(
            progress = { xpProgress },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(4.dp)),
            color = MaterialTheme.colorScheme.secondary,
            trackColor = MaterialTheme.colorScheme.outlineVariant
        )
    }
}

@Composable
fun SectionHeader(
    title: String,
    actionLabel: String?,
    onAction: (() -> Unit)?
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, style = MaterialTheme.typography.titleLarge, color = PureWhite)
        if (actionLabel != null && onAction != null) {
            TextButton(onClick = onAction) {
                Text(actionLabel, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary)
            }
        }
    }
}
