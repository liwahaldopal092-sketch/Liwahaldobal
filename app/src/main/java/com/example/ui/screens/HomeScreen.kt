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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.SeedDataV2
import com.example.domain.economy.CompetitionEconomy
import com.example.domain.economy.SypCurrencyFormatter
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
    onRegisterTournament: (String) -> Unit,
    onOpenNotifications: (() -> Unit)? = null,
    onNavigateToPlayers: () -> Unit = {},
    onToggleMusic: () -> Unit = {},
    onOpenPlayerProfile: (String) -> Unit = {}
) {
    val s = LocalStrings.current
    val lang = state.language
    val user = state.currentUser
    val unreadNotifs = remember(state.socialNotifications, user?.id) {
        state.socialNotifications.count { it.targetUserId == user?.id && !it.isRead }
    }
    val division = CompetitionEconomy.resolveDivision(user?.eloRating ?: 1200, state.economyConfig.divisionThresholds)
    val mediaById = remember(state.mediaAssets) { state.mediaAssets.associateBy { it.id } }
    val orderedSections = remember(state.cmsSections) {
        state.cmsSections.ifEmpty { SeedDataV2.initialCmsSections() }
            .filter { it.visible }
            .sortedBy { it.sortOrder }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("home_screen_list"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Compact Quick Hub Shortcuts (header now sits in persistent ClubUnifiedTopHeader)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilledTonalButton(
                    onClick = onNavigateToRanked,
                    modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp).testTag("home_quick_battles_btn")
                ) {
                    Icon(Icons.Default.EmojiEvents, contentDescription = null, modifier = Modifier.size(16.dp), tint = AmberGold)
                    Spacer(Modifier.width(4.dp))
                    Text(s.navBattles, maxLines = 1)
                }
                FilledTonalButton(
                    onClick = onNavigateToPlayers,
                    modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp).testTag("home_quick_players_btn")
                ) {
                    Icon(Icons.Default.Groups, contentDescription = null, modifier = Modifier.size(16.dp), tint = ElectricCyan)
                    Spacer(Modifier.width(4.dp))
                    Text(s.navPlayers, maxLines = 1)
                }
                FilledTonalIconButton(
                    onClick = onToggleMusic,
                    modifier = Modifier.size(48.dp).testTag("home_music_toggle_btn")
                ) {
                    Icon(
                        imageVector = if (state.audioSettings.musicEnabled && !state.audioSettings.muteAll) Icons.Default.MusicNote else Icons.Default.MusicOff,
                        contentDescription = if (lang == AppLanguage.AR) "تبديل الموسيقى" else "Toggle Music",
                        tint = if (state.audioSettings.musicEnabled) EmeraldWin else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Dynamic Admin-Controlled CMS Sections
        items(orderedSections, key = { it.id }) { section ->
            val secTitle = if (lang == AppLanguage.AR) section.titleAr else section.titleEn
            val secSub = if (lang == AppLanguage.AR) section.subtitleAr else section.subtitleEn
            val secMediaPath = mediaById[section.mediaAssetId]?.filePath

            when (section.type) {
                CmsSectionType.HERO_BANNER -> {
                    HeroBannerSection(
                        title = secTitle,
                        subtitle = secSub,
                        seasonLabel = if (lang == AppLanguage.AR) state.economyConfig.seasonNameAr else state.economyConfig.seasonNameEn,
                        division = division,
                        language = lang,
                        customHeroPath = secMediaPath,
                        brainGame = state.games.firstOrNull { it.id == GameId.BRAIN_DUEL && it.enabled },
                        onPlayGame = onOpenGameMatchmaking
                    )
                }

                CmsSectionType.PROMO_CAROUSEL -> {
                    val activePromos = state.promoBanners.filter { it.active }.sortedBy { it.priority }
                    if (activePromos.isNotEmpty()) {
                        Column {
                            SectionHeader(title = secTitle.ifBlank { s.announcements }, actionLabel = null, onAction = null)
                            Spacer(Modifier.height(8.dp))
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                items(activePromos, key = { it.id }) { banner ->
                                    val bannerImg = mediaById[banner.mediaAssetId]?.filePath
                                    GlassCard(
                                        accentColor = ElectricPurple,
                                        modifier = Modifier.width(280.dp),
                                        onClick = {
                                            when (banner.placement) {
                                                PromoPlacement.GAMES -> onNavigateToGames()
                                                PromoPlacement.WALLET -> onOpenWallet()
                                                PromoPlacement.REWARDS -> onNavigateToRewards()
                                                PromoPlacement.TOURNAMENTS -> onNavigateToRanked()
                                                else -> state.games.firstOrNull { it.enabled }?.let(onOpenGameMatchmaking)
                                            }
                                        }
                                    ) {
                                        if (!bannerImg.isNullOrBlank()) {
                                            LocalMediaAssetImage(
                                                filePath = bannerImg,
                                                contentDescription = banner.titleEn,
                                                modifier = Modifier.fillMaxWidth().height(84.dp).clip(RoundedCornerShape(10.dp))
                                            )
                                            Spacer(Modifier.height(6.dp))
                                        }
                                        StatusBadge(
                                            text = if (lang == AppLanguage.AR) banner.placement.titleAr else banner.placement.titleEn,
                                            color = OneVOneTheme.colors.purple
                                        )
                                        Spacer(Modifier.height(6.dp))
                                        Text(if (lang == AppLanguage.AR) banner.titleAr else banner.titleEn, style = MaterialTheme.typography.titleMedium, color = OneVOneTheme.colors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(if (lang == AppLanguage.AR) banner.subtitleAr else banner.subtitleEn, style = MaterialTheme.typography.bodySmall, color = OneVOneTheme.colors.textSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                        Spacer(Modifier.height(6.dp))
                                        Text(if (lang == AppLanguage.AR) banner.ctaAr else banner.ctaEn, style = MaterialTheme.typography.labelLarge, color = OneVOneTheme.colors.cyan)
                                    }
                                }
                            }
                        }
                    }
                }

                CmsSectionType.DAILY_MISSIONS -> {
                    Column(modifier = Modifier.testTag("home_daily_missions_section")) {
                        SectionHeader(title = secTitle.ifBlank { s.dailyMissions }, actionLabel = s.viewAll, onAction = onNavigateToRewards)
                        Spacer(Modifier.height(8.dp))
                        GlassCard(accentColor = OneVOneTheme.colors.gold) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(s.dailyLoginReward, style = MaterialTheme.typography.titleMedium, color = OneVOneTheme.colors.textPrimary)
                                    Text("+${SypCurrencyFormatter.formatClubPoints(state.economyConfig.dailyLoginPoints, lang)} • +${state.economyConfig.dailyLoginXp} XP", style = MaterialTheme.typography.bodySmall, color = OneVOneTheme.colors.gold)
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
                                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(if (lang == AppLanguage.AR) m.titleAr else m.titleEn, style = MaterialTheme.typography.titleSmall, color = OneVOneTheme.colors.textPrimary)
                                            Text(if (lang == AppLanguage.AR) m.descAr else m.descEn, style = MaterialTheme.typography.bodySmall, color = OneVOneTheme.colors.mutedText)
                                            Spacer(Modifier.height(6.dp))
                                            LinearProgressIndicator(
                                                progress = { (m.progress.toFloat() / m.target.coerceAtLeast(1)).coerceIn(0f, 1f) },
                                                modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(4.dp)),
                                                color = OneVOneTheme.colors.blue,
                                                trackColor = OneVOneTheme.colors.subtleDivider
                                            )
                                        }
                                        Spacer(Modifier.width(12.dp))
                                        FilledTonalButton(
                                            onClick = { onClaimMission(m.id) },
                                            enabled = ready,
                                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                                        ) { Text(if (m.claimed) s.claimed else "+${m.rewardPoints}") }
                                    }
                                }
                            }
                        }
                    }
                }

                CmsSectionType.FEATURED_GAMES -> {
                    Column(modifier = Modifier.testTag("home_featured_competitions_section")) {
                        SectionHeader(title = secTitle.ifBlank { s.featuredCompetitions }, actionLabel = s.viewAll, onAction = onNavigateToGames)
                        Spacer(Modifier.height(8.dp))
                        val featured = state.games.filter { it.enabled && it.featured }.sortedBy { it.sortOrder }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            items(featured, key = { it.id.code }) { game ->
                                GlassCard(
                                    accentColor = ElectricBlue,
                                    modifier = Modifier.width(235.dp),
                                    onClick = { onOpenGameMatchmaking(game) }
                                ) {
                                    GameCoverArtwork(
                                        gameId = game.id,
                                        customMediaPath = mediaById[game.coverMediaId]?.filePath,
                                        remoteMediaUrl = mediaById[game.coverMediaId]?.remoteUrl,
                                        modifier = Modifier.fillMaxWidth().height(115.dp).clip(RoundedCornerShape(12.dp))
                                    )
                                    Spacer(Modifier.height(10.dp))
                                    Text(if (lang == AppLanguage.AR) game.titleAr else game.titleEn, style = MaterialTheme.typography.titleMedium, color = OneVOneTheme.colors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(if (lang == AppLanguage.AR) game.subtitleAr else game.subtitleEn, style = MaterialTheme.typography.bodySmall, color = OneVOneTheme.colors.blue, maxLines = 1)
                                    Spacer(Modifier.height(8.dp))
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        StatusBadge(SypCurrencyFormatter.formatClubPointsCompact(game.entryFeeDemo, lang), OneVOneTheme.colors.purple)
                                        Text(s.playNow, style = MaterialTheme.typography.labelLarge, color = OneVOneTheme.colors.cyan)
                                    }
                                }
                            }
                        }
                    }
                }

                CmsSectionType.RECOMMENDED_GAMES -> {
                    Column {
                        SectionHeader(title = secTitle.ifBlank { s.recommendedGames }, actionLabel = s.viewAll, onAction = onNavigateToGames)
                        Spacer(Modifier.height(8.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(state.games.filter { it.enabled }.sortedBy { it.sortOrder }.take(6), key = { it.id.code }) { game ->
                                Surface(
                                    onClick = { onOpenGameMatchmaking(game) },
                                    color = OneVOneTheme.colors.cardBg,
                                    border = BorderStroke(1.dp, OneVOneTheme.colors.glassBorder),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.width(155.dp)
                                ) {
                                    Column(modifier = Modifier.padding(10.dp)) {
                                        GameCoverArtwork(
                                            gameId = game.id,
                                            customMediaPath = mediaById[game.coverMediaId]?.filePath,
                                            remoteMediaUrl = mediaById[game.coverMediaId]?.remoteUrl,
                                            modifier = Modifier.fillMaxWidth().height(72.dp).clip(RoundedCornerShape(10.dp))
                                        )
                                        Spacer(Modifier.height(6.dp))
                                        Text(if (lang == AppLanguage.AR) game.titleAr else game.titleEn, style = MaterialTheme.typography.labelLarge, color = OneVOneTheme.colors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(if (game.isChanceDemoOnly) s.freeEntertainmentBadge else s.skillDuels, style = MaterialTheme.typography.bodySmall, color = if (game.isChanceDemoOnly) OneVOneTheme.colors.gold else OneVOneTheme.colors.blue, maxLines = 1)
                                    }
                                }
                            }
                        }
                    }
                }

                CmsSectionType.TOURNAMENTS -> {
                    Column(modifier = Modifier.testTag("home_active_tournaments_section")) {
                        SectionHeader(title = secTitle.ifBlank { s.activeTournaments }, actionLabel = s.viewAll, onAction = onNavigateToRanked)
                        Spacer(Modifier.height(8.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            state.tournaments.take(2).forEach { tour ->
                                GlassCard(accentColor = OneVOneTheme.colors.purple) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(if (lang == AppLanguage.AR) tour.titleAr else tour.titleEn, style = MaterialTheme.typography.titleMedium, color = OneVOneTheme.colors.textPrimary)
                                            Text("${if (lang == AppLanguage.AR) tour.format.titleAr else tour.format.titleEn} • ${tour.registeredPlayers.size}/${tour.maxPlayers}", style = MaterialTheme.typography.bodySmall, color = OneVOneTheme.colors.mutedText)
                                            Text(if (lang == AppLanguage.AR) tour.scheduleAr else tour.scheduleEn, style = MaterialTheme.typography.labelSmall, color = OneVOneTheme.colors.cyan)
                                        }
                                        FilledTonalButton(
                                            onClick = { onRegisterTournament(tour.id) },
                                            enabled = !tour.userRegistered,
                                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                                        ) { Text(if (tour.userRegistered) s.registeredLabel else s.registerNow) }
                                    }
                                }
                            }
                        }
                    }
                }

                CmsSectionType.LEADERBOARD -> {
                    Column {
                        SectionHeader(title = secTitle.ifBlank { s.leaderboardPreview }, actionLabel = s.viewAll, onAction = onNavigateToRanked)
                        Spacer(Modifier.height(8.dp))
                        GlassCard {
                            val rankedPlayers = state.allPlayers
                                .filter { !it.isBot && it.id != OFFICIAL_SUPPORT_USER_ID }
                                .sortedByDescending { it.eloRating }
                            if (rankedPlayers.isEmpty()) {
                                EmptyStateBox(Icons.Default.EmojiEvents, if (lang == AppLanguage.AR) "لا يوجد لاعبون مصنفون بعد" else "No ranked players yet")
                            } else {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = if (lang == AppLanguage.AR) "إجمالي المصنفين: ${rankedPlayers.size}" else "Total Ranked: ${rankedPlayers.size}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = OneVOneTheme.colors.mutedText
                                    )
                                }
                                val top = rankedPlayers.take(3)
                                val myId = user?.id.orEmpty()
                                val myRankIndex = rankedPlayers.indexOfFirst { it.id == myId }
                                top.forEachIndexed { idx, p ->
                                    val div = CompetitionEconomy.resolveDivision(p.eloRating, state.economyConfig.divisionThresholds)
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { onOpenPlayerProfile(p.id) }
                                            .padding(vertical = 6.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Text("#${idx + 1}", style = MaterialTheme.typography.titleSmall, color = OneVOneTheme.colors.gold)
                                            Column {
                                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                                    Text(p.username, style = MaterialTheme.typography.titleSmall, color = OneVOneTheme.colors.textPrimary)
                                                    StatusBadge("${s.levelLabel} ${p.level}", OneVOneTheme.colors.blue)
                                                }
                                                Text(if (lang == AppLanguage.AR) div.titleAr else div.titleEn, style = MaterialTheme.typography.bodySmall, color = divisionColor(div))
                                            }
                                        }
                                        Text("${p.eloRating} Elo", style = MaterialTheme.typography.labelLarge, color = OneVOneTheme.colors.cyan)
                                    }
                                    if (idx < top.lastIndex) HorizontalDivider(color = OneVOneTheme.colors.subtleDivider)
                                }
                                if (myRankIndex >= 3) {
                                    val meRanked = rankedPlayers[myRankIndex]
                                    val myDiv = CompetitionEconomy.resolveDivision(meRanked.eloRating, state.economyConfig.divisionThresholds)
                                    HorizontalDivider(color = OneVOneTheme.colors.purple.copy(alpha = 0.5f), modifier = Modifier.padding(vertical = 4.dp))
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { onOpenPlayerProfile(meRanked.id) }
                                            .padding(vertical = 6.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Text("#${myRankIndex + 1}", style = MaterialTheme.typography.titleSmall, color = OneVOneTheme.colors.purple)
                                            Column {
                                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                                    Text(meRanked.username, style = MaterialTheme.typography.titleSmall, color = OneVOneTheme.colors.textPrimary)
                                                    StatusBadge(if (lang == AppLanguage.AR) "أنت" else "YOU", OneVOneTheme.colors.purple)
                                                }
                                                Text(if (lang == AppLanguage.AR) myDiv.titleAr else myDiv.titleEn, style = MaterialTheme.typography.bodySmall, color = divisionColor(myDiv))
                                            }
                                        }
                                        Text("${meRanked.eloRating} Elo", style = MaterialTheme.typography.labelLarge, color = OneVOneTheme.colors.cyan)
                                    }
                                }
                            }
                        }
                    }
                }

                CmsSectionType.RECENT_MATCHES -> {
                    Column {
                        SectionHeader(title = secTitle.ifBlank { s.recentMatches }, actionLabel = null, onAction = null)
                        Spacer(Modifier.height(8.dp))
                        if (state.matchHistory.isEmpty()) {
                            EmptyStateBox(Icons.Default.History, s.noMatchesYet)
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                state.matchHistory.take(3).forEach { m ->
                                    val gameTitle = state.games.firstOrNull { it.id == m.gameId }?.let { if (lang == AppLanguage.AR) it.titleAr else it.titleEn } ?: m.gameId.code
                                    val badgeCol = if (m.won) OneVOneTheme.colors.win else if (m.draw) OneVOneTheme.colors.blue else OneVOneTheme.colors.alert
                                    GlassCard(accentColor = badgeCol) {
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text("$gameTitle • vs ${m.opponentName}", style = MaterialTheme.typography.titleSmall, color = OneVOneTheme.colors.textPrimary)
                                                Text("${m.playerScore} - ${m.opponentScore} • ${if (m.opponentIsBot) s.aiBotBadge else "1V1"}", style = MaterialTheme.typography.bodySmall, color = OneVOneTheme.colors.mutedText)
                                            }
                                            StatusBadge(if (m.won) "+${SypCurrencyFormatter.formatSyp(m.winnerReward, lang)}" else if (m.draw) "DRAW" else "-${SypCurrencyFormatter.formatSyp(m.entryFeePerPlayer, lang)}", badgeCol)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                CmsSectionType.ANNOUNCEMENT_CARD -> {
                    GlassCard(
                        accentColor = OneVOneTheme.colors.cyan,
                        onClick = {
                            when (section.actionRoute) {
                                "games" -> onNavigateToGames()
                                "wallet" -> onOpenWallet()
                                "ranked" -> onNavigateToRanked()
                                "rewards" -> onNavigateToRewards()
                                "profile" -> onOpenProfile()
                            }
                        }
                    ) {
                        if (!secMediaPath.isNullOrBlank()) {
                            LocalMediaAssetImage(filePath = secMediaPath, contentDescription = secTitle, modifier = Modifier.fillMaxWidth().height(120.dp).clip(RoundedCornerShape(12.dp)))
                            Spacer(Modifier.height(8.dp))
                        }
                        Text(secTitle, style = MaterialTheme.typography.titleMedium, color = OneVOneTheme.colors.textPrimary)
                        if (secSub.isNotBlank()) Text(secSub, style = MaterialTheme.typography.bodySmall, color = OneVOneTheme.colors.textSecondary)
                    }
                }

                CmsSectionType.WALLET_HIGHLIGHT -> {
                    GlassCard(accentColor = OneVOneTheme.colors.win, onClick = onOpenWallet) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column {
                                Text(secTitle, style = MaterialTheme.typography.titleSmall, color = OneVOneTheme.colors.textPrimary)
                                Text(SypCurrencyFormatter.formatSyp(state.wallet.currentPoints, lang), style = MaterialTheme.typography.titleLarge, color = OneVOneTheme.colors.win)
                            }
                            Icon(Icons.Default.AccountBalanceWallet, contentDescription = null, tint = OneVOneTheme.colors.win)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroBannerSection(
    title: String,
    subtitle: String,
    seasonLabel: String,
    division: RankDivision,
    language: AppLanguage,
    customHeroPath: String?,
    brainGame: GameCatalogItem?,
    onPlayGame: (GameCatalogItem) -> Unit
) {
    val s = LocalStrings.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(190.dp)
            .clip(RoundedCornerShape(22.dp))
    ) {
        val renderedCustom = LocalMediaAssetImage(
            filePath = customHeroPath,
            contentDescription = title,
            modifier = Modifier.fillMaxSize()
        )
        if (!renderedCustom) {
            Image(
                painter = painterResource(id = R.drawable.img_esports_hero),
                contentDescription = "1V1 CLUB Hero Arena",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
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
                    StatusBadge(if (language == AppLanguage.AR) division.titleAr else division.titleEn, divisionColor(division))
                }
                Text(
                    text = title.ifBlank { "${s.brandName} — ${s.tagline}" },
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = seasonLabel.ifBlank { subtitle },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
                Spacer(Modifier.height(4.dp))
                if (brainGame != null) {
                    NeonGradientButton(
                        text = "${s.playNow} • ${if (language == AppLanguage.AR) brainGame.titleAr else brainGame.titleEn}",
                        icon = Icons.Default.FlashOn,
                        onClick = { onPlayGame(brainGame) },
                        testTag = "hero_play_brain_duel"
                    )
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
    avatarMediaPath: String? = null,
    unreadNotifications: Int = 0,
    onOpenNotifications: (() -> Unit)? = null,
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
                modifier = Modifier.weight(1f).clickable(onClick = onOpenProfile)
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(Brush.linearGradient(listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.secondary))),
                    contentAlignment = Alignment.Center
                ) {
                    val hasPhoto = LocalMediaAssetImage(
                        filePath = avatarMediaPath,
                        contentDescription = user?.username ?: "Avatar",
                        modifier = Modifier.fillMaxSize()
                    )
                    if (!hasPhoto) {
                        Text(user?.avatarTag ?: "1V1", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onPrimary, fontWeight = FontWeight.Bold)
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(user?.username ?: "Player", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        StatusBadge(text = "${s.levelLabel} $level", color = MaterialTheme.colorScheme.secondary)
                    }
                    Text("${if (language == AppLanguage.AR) division.titleAr else division.titleEn} • ${user?.eloRating ?: 1200} Elo", style = MaterialTheme.typography.bodySmall, color = divisionColor(division), maxLines = 1)
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (onOpenNotifications != null) {
                    Box(modifier = Modifier.testTag("home_notifications_btn")) {
                        IconButton(onClick = onOpenNotifications, modifier = Modifier.size(44.dp)) {
                            Icon(
                                Icons.Default.Notifications,
                                contentDescription = if (language == AppLanguage.AR) "الإشعارات" else "Notifications",
                                tint = if (unreadNotifications > 0) OneVOneTheme.colors.gold else OneVOneTheme.colors.textSecondary
                            )
                        }
                        if (unreadNotifications > 0) {
                            Badge(
                                containerColor = CrimsonAlert,
                                contentColor = PureWhite,
                                modifier = Modifier.align(Alignment.TopEnd)
                            ) {
                                Text(if (unreadNotifications > 9) "9+" else "$unreadNotifications")
                            }
                        }
                    }
                }
                Surface(
                    onClick = onOpenWallet,
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.2f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("home_points_pill")
                ) {
                    Row(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        Icon(Icons.Default.Bolt, contentDescription = s.pointsLabel, tint = OneVOneTheme.colors.gold, modifier = Modifier.size(16.dp))
                        Text(SypCurrencyFormatter.formatSyp(points, language), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
                    }
                }
                Surface(
                    onClick = onToggleLanguage,
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("language_switch_button")
                ) {
                    Text(if (language == AppLanguage.AR) "EN" else "AR", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.tertiary, modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp))
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        LinearProgressIndicator(
            progress = { xpProgress },
            modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(4.dp)),
            color = MaterialTheme.colorScheme.secondary,
            trackColor = MaterialTheme.colorScheme.outlineVariant
        )
    }
}

@Composable
fun SectionHeader(title: String, actionLabel: String?, onAction: (() -> Unit)?) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = MaterialTheme.typography.titleLarge, color = OneVOneTheme.colors.textPrimary)
        if (actionLabel != null && onAction != null) {
            TextButton(onClick = onAction) {
                Text(actionLabel, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary)
            }
        }
    }
}
