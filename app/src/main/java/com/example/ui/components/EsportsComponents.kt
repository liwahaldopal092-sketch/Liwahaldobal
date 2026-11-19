package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.domain.economy.CompetitionEconomy
import com.example.domain.economy.SypCurrencyFormatter
import com.example.domain.model.*
import com.example.i18n.AppLanguage
import com.example.i18n.LocalStrings
import com.example.ui.MatchSetup
import com.example.ui.theme.*
import kotlinx.coroutines.delay

@Composable
fun EsportsScreenBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.background,
                        MaterialTheme.colorScheme.surface,
                        MaterialTheme.colorScheme.background
                    )
                )
            ),
        content = content
    )
}

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    accentColor: Color = MaterialTheme.colorScheme.outline,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(18.dp)
    val baseModifier = modifier
        .clip(shape)
        .background(
            Brush.linearGradient(
                colors = listOf(
                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.94f),
                    MaterialTheme.colorScheme.surface.copy(alpha = 0.96f)
                )
            )
        )
        .border(
            width = 1.dp,
            brush = Brush.linearGradient(
                colors = listOf(
                    accentColor.copy(alpha = 0.65f),
                    MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
                )
            ),
            shape = shape
        )
        .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)

    Column(
        modifier = baseModifier.padding(14.dp),
        content = content
    )
}

@Composable
fun NeonGradientButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    testTag: String? = null
) {
    val brush = if (enabled) {
        Brush.horizontalGradient(listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.secondary))
    } else {
        Brush.horizontalGradient(listOf(MaterialTheme.colorScheme.outlineVariant, MaterialTheme.colorScheme.outlineVariant))
    }
    Box(
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .clip(RoundedCornerShape(14.dp))
            .background(brush)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (icon != null) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(18.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun StatusBadge(
    text: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = color.copy(alpha = 0.16f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.5f)),
        shape = RoundedCornerShape(8.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            maxLines = 1
        )
    }
}

fun divisionColor(division: RankDivision): Color = when (division) {
    RankDivision.BRONZE -> BronzeTier
    RankDivision.SILVER -> SilverTier
    RankDivision.GOLD -> GoldTier
    RankDivision.PLATINUM -> PlatinumTier
    RankDivision.DIAMOND -> DiamondTier
    RankDivision.MASTER -> MasterTier
    RankDivision.GRANDMASTER -> GrandmasterTier
}

@Composable
fun TopPlayerHudBar(
    user: PlayerAccount?,
    points: Int,
    language: AppLanguage,
    avatarMediaPath: String? = null,
    unreadNotifications: Int = 0,
    onOpenNotifications: (() -> Unit)? = null,
    onToggleLanguage: () -> Unit,
    onOpenWallet: () -> Unit,
    onOpenProfile: () -> Unit
) {
    val s = LocalStrings.current
    Surface(
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .testTag("home_player_header")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .weight(1f)
                    .clickable(onClick = onOpenProfile)
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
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
                        Text(
                            text = user?.avatarTag ?: "1V1",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = user?.username ?: "Player",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        StatusBadge(
                            text = "${s.levelLabel} ${user?.level ?: 1}",
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                    Text(
                        text = "${s.brandName} • ${user?.eloRating ?: 1200} Elo",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (onOpenNotifications != null) {
                    Box(modifier = Modifier.testTag("hud_notifications_btn")) {
                        IconButton(
                            onClick = onOpenNotifications,
                            modifier = Modifier.size(44.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Notifications,
                                contentDescription = if (language == AppLanguage.AR) "الإشعارات" else "Notifications",
                                tint = if (unreadNotifications > 0) AmberGold else MaterialTheme.colorScheme.onSurfaceVariant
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
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("hud_wallet_pill")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(Icons.Default.Bolt, contentDescription = s.pointsLabel, tint = AmberGold, modifier = Modifier.size(16.dp))
                        Text(
                            text = SypCurrencyFormatter.formatSyp(points, language),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            softWrap = false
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
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun SubScreenTopBar(
    title: String,
    subtitle: String? = null,
    onBack: () -> Unit,
    trailing: @Composable (() -> Unit)? = null
) {
    val s = LocalStrings.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f)
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .testTag("subscreen_back_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = s.back, tint = MaterialTheme.colorScheme.onSurface)
            }
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        trailing?.invoke()
    }
}

@Composable
fun EmptyStateBox(
    icon: ImageVector,
    message: String,
    modifier: Modifier = Modifier
) {
    GlassCard(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(icon, contentDescription = null, tint = OneVOneTheme.colors.mutedText, modifier = Modifier.size(38.dp))
            Text(message, style = MaterialTheme.typography.bodyMedium, color = OneVOneTheme.colors.mutedText)
        }
    }
}

@Composable
fun MatchmakingDialog(
    game: GameCatalogItem,
    bots: List<BotProfile>,
    language: AppLanguage,
    economyConfig: EconomyConfig,
    onDismiss: () -> Unit,
    onStartMatch: (MatchSetup) -> Unit
) {
    val s = LocalStrings.current
    var selectedKind by remember { mutableStateOf(MatchmakingKind.PRACTICE_MATCH) }
    var selectedMode by remember {
        mutableStateOf(if (game.supportsRanked) GameMode.RANKED else GameMode.PRACTICE)
    }
    var selectedStyle by remember {
        mutableStateOf(if (game.supportsRealTime) PlayStyle.REAL_TIME else PlayStyle.TURN_BASED)
    }
    var selectedBot by remember {
        mutableStateOf(bots.firstOrNull { it.preferredGame == game.id } ?: bots.first())
    }
    var roomCode by remember { mutableStateOf("1V1-${(1000..9999).random()}") }
    var equalEquipmentMode by remember(game.id) {
        mutableStateOf(game.equalEquipmentMode || economyConfig.competitiveEqualModeDefault)
    }
    var searching by remember { mutableStateOf(false) }
    var timedOut by remember { mutableStateOf(false) }
    var elapsedSec by remember { mutableIntStateOf(0) }

    LaunchedEffect(searching) {
        if (searching) {
            elapsedSec = 0
            timedOut = false
            while (searching && elapsedSec < 6) {
                delay(500)
                elapsedSec++
                // Match found smoothly in local AI matchmaking demo at 1.5s unless private code empty
                if (elapsedSec >= 3 && selectedKind != MatchmakingKind.PRIVATE_MATCH) {
                    searching = false
                    onStartMatch(
                        MatchSetup(
                            gameId = game.id,
                            mode = if (selectedKind == MatchmakingKind.PRACTICE_MATCH) GameMode.PRACTICE else selectedMode,
                            playStyle = selectedStyle,
                            matchmakingKind = selectedKind,
                            bot = selectedBot,
                            inviteCode = roomCode,
                            equalEquipmentMode = equalEquipmentMode
                        )
                    )
                    return@LaunchedEffect
                }
            }
            if (searching) {
                searching = false
                timedOut = true
            }
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        GlassCard(
            accentColor = ElectricPurple,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 560.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = s.matchmakingTitle,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                StatusBadge("LOCAL • AI", EmeraldWin)
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = if (language == AppLanguage.AR) game.titleAr else game.titleEn,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.secondary
            )

            Spacer(Modifier.height(10.dp))

            // Matchmaking Kind Chips
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val kinds = listOf(
                    MatchmakingKind.QUICK_MATCH to s.quickMatch,
                    MatchmakingKind.RANKED_MATCH to s.rankedMatch,
                    MatchmakingKind.PRACTICE_MATCH to s.practiceMatch,
                    MatchmakingKind.INVITE_FRIEND to s.inviteFriend,
                    MatchmakingKind.PRIVATE_MATCH to s.privateMatch
                )
                items(kinds) { (kind, label) ->
                    FilterChip(
                        selected = selectedKind == kind,
                        onClick = {
                            selectedKind = kind
                            selectedMode = when (kind) {
                                MatchmakingKind.PRACTICE_MATCH -> GameMode.PRACTICE
                                MatchmakingKind.RANKED_MATCH -> if (game.supportsRanked) GameMode.RANKED else GameMode.PRACTICE
                                else -> if (game.supportsRanked) GameMode.RANKED else GameMode.PRACTICE
                            }
                        },
                        label = { Text(label, style = MaterialTheme.typography.labelMedium) }
                    )
                }
            }

            Spacer(Modifier.height(8.dp))

            // Play Style (Real-time vs Turn-based)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (game.supportsRealTime) {
                    FilterChip(
                        selected = selectedStyle == PlayStyle.REAL_TIME,
                        onClick = { selectedStyle = PlayStyle.REAL_TIME },
                        label = { Text(s.styleRealTime) }
                    )
                }
                if (game.supportsTurnBased) {
                    FilterChip(
                        selected = selectedStyle == PlayStyle.TURN_BASED,
                        onClick = { selectedStyle = PlayStyle.TURN_BASED },
                        label = { Text(s.styleTurnBased) }
                    )
                }
            }

            if (game.id != GameId.BRAIN_DUEL) {
                Spacer(Modifier.height(6.dp))
                Surface(
                    onClick = { equalEquipmentMode = !equalEquipmentMode },
                    color = if (equalEquipmentMode) EmeraldWin.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, if (equalEquipmentMode) EmeraldWin else MaterialTheme.colorScheme.outline),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().testTag("equal_equipment_toggle")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (language == AppLanguage.AR) "وضع المنافسة العادلة (معدات متكافئة)" else "Equal-Equipment Fair Mode",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (equalEquipmentMode) EmeraldWin else MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (language == AppLanguage.AR) "موازنة الإحصائيات لجميع اللاعبين في المواجهة" else "Normalizes gear stats for pure skill 1v1",
                                style = MaterialTheme.typography.labelSmall,
                                color = OneVOneTheme.colors.mutedText
                            )
                        }
                        Switch(checked = equalEquipmentMode, onCheckedChange = { equalEquipmentMode = it })
                    }
                }
            }

            if (selectedKind == MatchmakingKind.INVITE_FRIEND || selectedKind == MatchmakingKind.PRIVATE_MATCH) {
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = roomCode,
                    onValueChange = { roomCode = it },
                    label = { Text(if (selectedKind == MatchmakingKind.INVITE_FRIEND) s.friendInviteCode else s.privateRoomCode) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Spacer(Modifier.height(10.dp))
            Text(s.selectOpponent, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(6.dp))

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(bots) { bot ->
                    val isSel = selectedBot.id == bot.id
                    Surface(
                        onClick = { selectedBot = bot },
                        color = if (isSel) MaterialTheme.colorScheme.primary.copy(alpha = 0.2f) else MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, if (isSel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Column(modifier = Modifier.padding(10.dp), horizontalAlignment = Alignment.Start) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(if (language == AppLanguage.AR) bot.nameAr else bot.nameEn, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
                                StatusBadge(s.aiBotBadge, AmberGold)
                            }
                            Text(
                                text = "Elo ${bot.rating} • ${if (language == AppLanguage.AR) bot.difficulty.labelAr else bot.difficulty.labelEn}",
                                style = MaterialTheme.typography.bodySmall,
                                color = OneVOneTheme.colors.mutedText
                            )
                        }
                    }
                }
            }

            if (selectedMode != GameMode.PRACTICE && game.entryFeeDemo > 0) {
                val payout = CompetitionEconomy.calculateMatchPayout(game.entryFeeDemo, economyConfig)
                Spacer(Modifier.height(10.dp))
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(modifier = Modifier.fillMaxWidth().padding(10.dp)) {
                        Text(
                            text = "${s.totalPoolLabel}: ${SypCurrencyFormatter.formatSyp(payout.totalPool, language)} (${game.entryFeeDemo} × 2)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "${s.winnerRewardLabel}: ${SypCurrencyFormatter.formatSyp(payout.winnerReward, language)} • ${s.platformCommissionLabel}: ${SypCurrencyFormatter.formatSyp(payout.platformCommission, language)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.tertiary
                        )
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
            Text(
                text = s.backendRequiredRealTimeNote,
                style = MaterialTheme.typography.bodySmall,
                color = OneVOneTheme.colors.mutedText
            )

            AnimatedVisibility(visible = searching) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.secondary)
                    Text(s.searchingOpponent, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                }
            }

            AnimatedVisibility(visible = timedOut) {
                Text(
                    text = s.timeoutNotice,
                    style = MaterialTheme.typography.bodySmall,
                    color = AmberGold,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }

            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        if (searching) searching = false else onDismiss()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp)
                ) {
                    Text(s.cancel)
                }
                NeonGradientButton(
                    text = s.startDuel,
                    icon = Icons.Default.PlayArrow,
                    modifier = Modifier.weight(1.4f),
                    testTag = "confirm_start_duel",
                    onClick = {
                        if (selectedKind == MatchmakingKind.PRACTICE_MATCH || selectedKind == MatchmakingKind.PRIVATE_MATCH) {
                            onStartMatch(
                                MatchSetup(
                                    gameId = game.id,
                                    mode = if (selectedKind == MatchmakingKind.PRACTICE_MATCH) GameMode.PRACTICE else selectedMode,
                                    playStyle = selectedStyle,
                                    matchmakingKind = selectedKind,
                                    bot = selectedBot,
                                    inviteCode = roomCode,
                                    equalEquipmentMode = equalEquipmentMode
                                )
                            )
                        } else {
                            searching = true
                        }
                    }
                )
            }
            }
        }
    }
}

@Composable
fun MatchSettlementCard(
    record: MatchRecord,
    onPlayAgain: () -> Unit,
    onExit: () -> Unit
) {
    val s = LocalStrings.current
    val accent = when {
        record.won -> EmeraldWin
        record.draw -> ElectricBlue
        else -> CrimsonAlert
    }
    GlassCard(accentColor = accent, modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = when {
                    record.won -> s.victoryTitle
                    record.draw -> s.drawTitle
                    else -> s.defeatTitle
                },
                style = MaterialTheme.typography.headlineMedium,
                color = accent
            )
            StatusBadge(
                text = if (record.opponentIsBot) s.aiBotBadge else "1V1",
                color = AmberGold
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = "${record.playerScore}  VS  ${record.opponentScore}  (${record.opponentName})",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(Modifier.height(10.dp))
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(s.matchSummary, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.tertiary)
    val lang = if (s.navHome == "الرئيسية") AppLanguage.AR else AppLanguage.EN
                if (record.mode == GameMode.PRACTICE || record.entryFeePerPlayer == 0) {
                    Text(
                        text = "${s.modePractice} • ${SypCurrencyFormatter.formatSyp(0, lang)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Text("${s.totalPoolLabel}: ${SypCurrencyFormatter.formatSyp(record.totalPool, lang)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("${s.platformCommissionLabel}: ${SypCurrencyFormatter.formatSyp(record.platformCommission, lang)}", style = MaterialTheme.typography.bodySmall, color = OneVOneTheme.colors.mutedText)
                    Text("${s.winnerRewardLabel}: ${SypCurrencyFormatter.formatSyp(record.winnerReward, lang)}", style = MaterialTheme.typography.labelLarge, color = EmeraldWin)
                }
                if (record.eloDelta != 0) {
                    val sign = if (record.eloDelta > 0) "+" else ""
                    Text("Elo: $sign${record.eloDelta}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                }
                Text("TX: ${record.txRef}", style = MaterialTheme.typography.labelSmall, color = OneVOneTheme.colors.mutedText)
            }
        }
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
                onClick = onExit,
                modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp)
            ) {
                Text(s.back)
            }
            NeonGradientButton(
                text = s.playNow,
                onClick = onPlayAgain,
                modifier = Modifier.weight(1f)
            )
        }
    }
}
