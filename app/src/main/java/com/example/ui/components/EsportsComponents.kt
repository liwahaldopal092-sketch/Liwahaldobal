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
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.data.remote.OnlineMatchSettlementResult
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
                    ClubAvatarImage(
                        photoUrl = user?.photoUrl,
                        localFilePath = avatarMediaPath,
                        avatarTag = user?.avatarTag ?: "1V1",
                        contentDescription = user?.username ?: "Avatar",
                        modifier = Modifier.fillMaxSize(),
                        fallbackTextStyle = MaterialTheme.typography.titleSmall,
                        fallbackTextColor = MaterialTheme.colorScheme.onPrimary
                    )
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
                            text = SypCurrencyFormatter.formatClubPointsCompact(points, language),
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
fun MatchSettlementCard(
    record: MatchRecord,
    onPlayAgain: () -> Unit,
    onExit: () -> Unit,
    onlineSettlement: OnlineMatchSettlementResult? = null,
    onClaimTimeout: (() -> Unit)? = null
) {
    val s = LocalStrings.current
    val lang = if (s.navHome == "الرئيسية") AppLanguage.AR else AppLanguage.EN
    val isAr = lang == AppLanguage.AR
    val isPendingConfirm = onlineSettlement is OnlineMatchSettlementResult.AwaitingConfirmation
    val isDisputed = onlineSettlement is OnlineMatchSettlementResult.Disputed
    val accent = when {
        isPendingConfirm -> AmberGold
        isDisputed -> CrimsonAlert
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
                    isPendingConfirm -> if (isAr) "بانتظار تأكيد الخصم" else "Awaiting Opponent Confirmation"
                    isDisputed -> if (isAr) "تعارض نتائج — قيد المراجعة" else "Result Disputed — Under Review"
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
                when (onlineSettlement) {
                    is OnlineMatchSettlementResult.AwaitingConfirmation -> {
                        Text(
                            text = if (isAr)
                                "تم إرسال نتيجتك إلى الخادم. يُفرج عن المكافأة فقط بعد تطابق إرسال الخصم أو انتهاء نافذة التأكيد (دقيقتين)."
                            else
                                "Your result report is logged. Escrow settles once your opponent submits a matching report or the 2-minute confirmation window expires.",
                            style = MaterialTheme.typography.bodySmall,
                            color = AmberGold
                        )
                        if (onClaimTimeout != null) {
                            Spacer(Modifier.height(4.dp))
                            OutlinedButton(
                                onClick = onClaimTimeout,
                                modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp)
                            ) {
                                Text(if (isAr) "مطالبة بتسوية انتهاء المهلة" else "Claim Timeout Settlement")
                            }
                        }
                    }
                    is OnlineMatchSettlementResult.Disputed -> {
                        Text(
                            text = if (isAr)
                                "لم تتطابق تقارير النتيجة بين اللاعبين. تم تجميد الضمان المالي وإحالة المواجهة لمراجعة الإدارة: ${onlineSettlement.reason}"
                            else
                                "Player score reports conflicted. Escrow is frozen for admin dispute review: ${onlineSettlement.reason}",
                            style = MaterialTheme.typography.bodySmall,
                            color = CrimsonAlert
                        )
                    }
                    else -> {
                        if (record.mode == GameMode.PRACTICE || record.entryFeePerPlayer == 0) {
                            Text(
                                text = "${s.modePractice} • ${SypCurrencyFormatter.formatClubPoints(0, lang)}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            Text("${s.totalPoolLabel}: ${SypCurrencyFormatter.formatClubPoints(record.totalPool, lang)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("${s.platformCommissionLabel}: ${SypCurrencyFormatter.formatClubPoints(record.platformCommission, lang)}", style = MaterialTheme.typography.bodySmall, color = OneVOneTheme.colors.mutedText)
                            Text("${s.winnerRewardLabel}: ${SypCurrencyFormatter.formatClubPoints(record.winnerReward, lang)}", style = MaterialTheme.typography.labelLarge, color = EmeraldWin)
                        }
                    }
                }
                if (record.eloDelta != 0 && !isPendingConfirm && !isDisputed) {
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

@Composable
fun ClubUnifiedTopHeader(
    user: PlayerAccount?,
    points: Int,
    language: AppLanguage,
    avatarMediaPath: String? = null,
    unreadNotifications: Int = 0,
    musicEnabled: Boolean = false,
    onOpenDrawer: () -> Unit,
    onOpenRewards: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenWallet: () -> Unit,
    onOpenProfile: () -> Unit
) {
    val s = LocalStrings.current
    val isAr = language == AppLanguage.AR

    Surface(
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .testTag("home_player_header")
    ) {
        // Explicit visual Left (actions) and Right (account + balance) placement in both RTL & LTR
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                // LEFT SIDE: Menu drawer + Rewards + Notifications (with badge) + Settings
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    IconButton(
                        onClick = onOpenDrawer,
                        modifier = Modifier.size(44.dp).testTag("sidebar_menu_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Menu,
                            contentDescription = if (isAr) "القائمة الجانبية" else "Navigation Drawer",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    IconButton(
                        onClick = onOpenRewards,
                        modifier = Modifier.size(44.dp).testTag("header_rewards_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.CardGiftcard,
                            contentDescription = s.rewardsHubTitle,
                            tint = AmberGold
                        )
                    }
                    Box(modifier = Modifier.testTag("hud_notifications_btn")) {
                        IconButton(
                            onClick = onOpenNotifications,
                            modifier = Modifier.size(44.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Notifications,
                                contentDescription = if (isAr) "الإشعارات" else "Notifications",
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
                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier.size(44.dp).testTag("header_settings_btn")
                    ) {
                        Icon(
                            imageVector = if (musicEnabled) Icons.Default.Tune else Icons.Default.Settings,
                            contentDescription = s.settingsTitle,
                            tint = MaterialTheme.colorScheme.tertiary
                        )
                    }
                }

                // RIGHT SIDE: SYP Balance Pill + Authenticated Player Account Chip (Avatar, Username, Level)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f, fill = false)
                ) {
                    Surface(
                        onClick = onOpenWallet,
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.defaultMinSize(minHeight = 42.dp).testTag("hud_wallet_pill")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Default.Bolt, contentDescription = s.pointsLabel, tint = AmberGold, modifier = Modifier.size(15.dp))
                            Text(
                                text = SypCurrencyFormatter.formatClubPointsCompact(points, language),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .clickable(onClick = onOpenProfile)
                            .padding(horizontal = 4.dp, vertical = 4.dp)
                            .testTag("hud_profile_chip")
                    ) {
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = user?.username ?: "Player",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.widthIn(max = 88.dp)
                            )
                            Text(
                                text = "${s.levelLabel} ${user?.level ?: 1}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary,
                                maxLines = 1
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(Brush.linearGradient(listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.secondary))),
                            contentAlignment = Alignment.Center
                        ) {
                            ClubAvatarImage(
                                photoUrl = user?.photoUrl,
                                localFilePath = avatarMediaPath,
                                avatarTag = user?.avatarTag ?: "1V1",
                                contentDescription = user?.username ?: "Avatar",
                                modifier = Modifier.fillMaxSize(),
                                fallbackTextStyle = MaterialTheme.typography.labelMedium,
                                fallbackTextColor = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ClubSidebarDrawerContent(
    user: PlayerAccount?,
    points: Int,
    language: AppLanguage,
    avatarMediaPath: String? = null,
    unreadNotifications: Int = 0,
    musicEnabled: Boolean = false,
    showAdminEntry: Boolean = false,
    onNavigate: (String) -> Unit,
    onOpenSupport: () -> Unit,
    onToggleMusic: () -> Unit,
    onToggleLanguage: () -> Unit,
    onClose: () -> Unit
) {
    val s = LocalStrings.current
    val isAr = language == AppLanguage.AR

    ModalDrawerSheet(
        drawerContainerColor = MaterialTheme.colorScheme.surface,
        drawerContentColor = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.width(300.dp).testTag("club_sidebar_drawer")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            // Drawer Player Card
            GlassCard(accentColor = ElectricPurple) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .background(Brush.linearGradient(listOf(ElectricPurple, ElectricCyan))),
                        contentAlignment = Alignment.Center
                    ) {
                        ClubAvatarImage(
                            photoUrl = user?.photoUrl,
                            localFilePath = avatarMediaPath,
                            avatarTag = user?.avatarTag ?: "1V1",
                            contentDescription = user?.username ?: "Avatar",
                            modifier = Modifier.fillMaxSize(),
                            fallbackTextStyle = MaterialTheme.typography.titleSmall,
                            fallbackTextColor = PureWhite
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(user?.username ?: "Player", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                        Text("${s.levelLabel} ${user?.level ?: 1} • ${SypCurrencyFormatter.formatClubPoints(points, language)}", style = MaterialTheme.typography.bodySmall, color = AmberGold)
                    }
                }
            }
            Spacer(Modifier.height(6.dp))

            DrawerNavRow(
                icon = Icons.Default.Person,
                label = if (isAr) "ملفي الشخصي" else "My Profile",
                tag = "sidebar_item_profile",
                onClick = { onClose(); onNavigate("profile") }
            )
            DrawerNavRow(
                icon = Icons.Default.AccountBalanceWallet,
                label = s.walletTitle,
                tag = "sidebar_item_wallet",
                onClick = { onClose(); onNavigate("wallet") }
            )
            DrawerNavRow(
                icon = Icons.Default.CardGiftcard,
                label = s.rewardsHubTitle,
                tag = "sidebar_item_rewards",
                onClick = { onClose(); onNavigate("rewards") }
            )
            DrawerNavRow(
                icon = Icons.Default.Notifications,
                label = if (isAr) "الإشعارات" else "Notifications",
                badgeCount = unreadNotifications,
                tag = "sidebar_item_notifications",
                onClick = { onClose(); onNavigate("notifications") }
            )
            DrawerNavRow(
                icon = Icons.Default.People,
                label = if (isAr) "الأصدقاء وجهات الاتصال" else "Friends & Contacts",
                tag = "sidebar_item_friends",
                onClick = { onClose(); onNavigate("friends") }
            )
            DrawerNavRow(
                icon = Icons.Default.Call,
                label = s.callHistoryTitle,
                tag = "sidebar_item_calls",
                onClick = { onClose(); onNavigate("call_history") }
            )
            DrawerNavRow(
                icon = Icons.Default.MilitaryTech,
                label = if (isAr) "الترسانة والتطويرات 3D" else "Arsenal & 3D Loadouts",
                tag = "sidebar_item_arsenal",
                onClick = { onClose(); onNavigate("arsenal_inventory") }
            )

            HorizontalDivider(color = OneVOneTheme.colors.subtleDivider, modifier = Modifier.padding(vertical = 6.dp))

            DrawerNavRow(
                icon = if (musicEnabled) Icons.Default.MusicNote else Icons.Default.MusicOff,
                label = if (isAr) (if (musicEnabled) "الموسيقى: مفعّلة" else "الموسيقى: متوقفة") else (if (musicEnabled) "Music: Playing" else "Music: Paused"),
                tag = "sidebar_item_music",
                onClick = onToggleMusic
            )
            DrawerNavRow(
                icon = Icons.Default.Language,
                label = if (isAr) "التبديل إلى English" else "Switch to العربية",
                tag = "sidebar_item_language",
                onClick = onToggleLanguage
            )
            DrawerNavRow(
                icon = Icons.Default.SupportAgent,
                label = if (isAr) "الدعم الفني الرسمي" else "Help & Support",
                tag = "sidebar_item_support",
                onClick = { onClose(); onOpenSupport() }
            )
            DrawerNavRow(
                icon = Icons.Default.Settings,
                label = s.settingsTitle,
                tag = "sidebar_item_settings",
                onClick = { onClose(); onNavigate("settings") }
            )

            if (showAdminEntry) {
                HorizontalDivider(color = OneVOneTheme.colors.subtleDivider, modifier = Modifier.padding(vertical = 6.dp))
                DrawerNavRow(
                    icon = Icons.Default.AdminPanelSettings,
                    label = s.adminDashboardTitle,
                    tint = AmberGold,
                    tag = "sidebar_item_admin",
                    onClick = { onClose(); onNavigate("admin_dashboard") }
                )
            }
        }
    }
}

@Composable
private fun DrawerNavRow(
    icon: ImageVector,
    label: String,
    badgeCount: Int = 0,
    tint: Color = MaterialTheme.colorScheme.secondary,
    tag: String,
    onClick: () -> Unit
) {
    NavigationDrawerItem(
        label = {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (badgeCount > 0) {
                    Badge(containerColor = CrimsonAlert, contentColor = PureWhite) {
                        Text("$badgeCount")
                    }
                }
            }
        },
        selected = false,
        onClick = onClick,
        icon = { Icon(icon, contentDescription = null, tint = tint) },
        modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag(tag)
    )
}

