package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.economy.SypCurrencyFormatter
import com.example.domain.model.MissionType
import com.example.i18n.AppLanguage
import com.example.i18n.LocalStrings
import com.example.i18n.v2Strings
import com.example.ui.ClubUiState
import com.example.ui.components.GlassCard
import com.example.ui.components.LocalMediaAssetImage
import com.example.ui.components.NeonGradientButton
import com.example.ui.components.StatusBadge
import com.example.ui.theme.*

/**
 * Rewards Hub screen — Dedicated Wallet lives on its own tab (`WalletScreen`).
 * Includes Daily Login, Daily/Weekly/Achievement Missions, Referral Bonus shortcut,
 * and Admin-managed Promotional Campaigns.
 */
@Composable
fun RewardsHubScreen(
    state: ClubUiState,
    onClaimDailyLogin: () -> Unit,
    onClaimMission: (String) -> Unit,
    onNavigateToWallet: () -> Unit,
    onNavigateToProfile: () -> Unit
) {
    val s = LocalStrings.current
    val v2 = v2Strings(state.language)
    val lang = state.language
    var filterType by remember { mutableStateOf<MissionType?>(null) }
    val mediaById = remember(state.mediaAssets) { state.mediaAssets.associateBy { it.id } }

    val filteredMissions = remember(state.missions, filterType) {
        state.missions.filter { it.active && (filterType == null || it.type == filterType) }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("rewards_wallet_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(s.rewardsHubTitle, style = MaterialTheme.typography.headlineMedium, color = OneVOneTheme.colors.textPrimary)
                OutlinedButton(
                    onClick = onNavigateToWallet,
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Icon(Icons.Default.AccountBalanceWallet, contentDescription = null, modifier = Modifier.size(16.dp), tint = OneVOneTheme.colors.cyan)
                    Spacer(Modifier.width(6.dp))
                    Text(SypCurrencyFormatter.formatSyp(state.wallet.currentPoints, lang), color = OneVOneTheme.colors.cyan)
                }
            }
        }

        // Daily Login Card
        item {
            GlassCard(accentColor = OneVOneTheme.colors.gold) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.CardGiftcard, contentDescription = null, tint = OneVOneTheme.colors.gold)
                            Text(s.dailyLoginReward, style = MaterialTheme.typography.titleMedium, color = OneVOneTheme.colors.textPrimary)
                        }
                        Text("+${SypCurrencyFormatter.formatSyp(state.economyConfig.dailyLoginPoints, lang)} • +${state.economyConfig.dailyLoginXp} XP", style = MaterialTheme.typography.bodySmall, color = OneVOneTheme.colors.gold)
                    }
                    Button(
                        onClick = onClaimDailyLogin,
                        enabled = !state.dailyLoginClaimed,
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                    ) { Text(if (state.dailyLoginClaimed) s.claimed else s.claim) }
                }
            }
        }

        // Referral Quick Card
        item {
            GlassCard(accentColor = OneVOneTheme.colors.cyan, onClick = onNavigateToProfile) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.GroupAdd, contentDescription = null, tint = OneVOneTheme.colors.cyan)
                        Column {
                            Text(v2.referralProgramTitle, style = MaterialTheme.typography.titleSmall, color = OneVOneTheme.colors.textPrimary)
                            Text(
                                text = "+${SypCurrencyFormatter.formatSyp(state.referralConfig.referrerRewardPoints, lang)} / +${SypCurrencyFormatter.formatSyp(state.referralConfig.inviteeWelcomePoints, lang)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = OneVOneTheme.colors.cyan
                            )
                        }
                    }
                    Text(v2.shareCode, style = MaterialTheme.typography.labelLarge, color = OneVOneTheme.colors.gold)
                }
            }
        }

        // Filter Chips
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(selected = filterType == null, onClick = { filterType = null }, label = { Text(v2.filterAll) })
                FilterChip(selected = filterType == MissionType.DAILY, onClick = { filterType = MissionType.DAILY }, label = { Text("DAILY") })
                FilterChip(selected = filterType == MissionType.WEEKLY, onClick = { filterType = MissionType.WEEKLY }, label = { Text("WEEKLY") })
                FilterChip(selected = filterType == MissionType.ACHIEVEMENT, onClick = { filterType = MissionType.ACHIEVEMENT }, label = { Text("MILESTONE") })
            }
        }

        items(filteredMissions, key = { it.id }) { m ->
            val ready = m.progress >= m.target && !m.claimed
            GlassCard(accentColor = if (ready) OneVOneTheme.colors.win else OneVOneTheme.colors.glassBorder) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        StatusBadge(m.type.name, OneVOneTheme.colors.blue)
                        Text(if (lang == AppLanguage.AR) m.titleAr else m.titleEn, style = MaterialTheme.typography.titleMedium, color = OneVOneTheme.colors.textPrimary)
                        Text(if (lang == AppLanguage.AR) m.descAr else m.descEn, style = MaterialTheme.typography.bodySmall, color = OneVOneTheme.colors.textSecondary)
                        LinearProgressIndicator(
                            progress = { (m.progress.toFloat() / m.target.coerceAtLeast(1)).coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(4.dp)),
                            color = OneVOneTheme.colors.purple,
                            trackColor = OneVOneTheme.colors.subtleDivider
                        )
                        Text(
                            text = "${m.progress}/${m.target} • +${SypCurrencyFormatter.formatSyp(m.rewardPoints, lang)} • +${m.rewardXp} XP",
                            style = MaterialTheme.typography.labelSmall,
                            color = OneVOneTheme.colors.cyan
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    FilledTonalButton(
                        onClick = { onClaimMission(m.id) },
                        enabled = ready,
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                    ) {
                        Text(if (m.claimed) s.claimed else s.claim)
                    }
                }
            }
        }

        // Active Admin Campaigns
        val activePromos = state.promoBanners.filter { it.active }.sortedBy { it.priority }
        if (activePromos.isNotEmpty()) {
            item {
                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Campaign, contentDescription = null, tint = OneVOneTheme.colors.purple)
                    Text(s.announcements, style = MaterialTheme.typography.titleMedium, color = OneVOneTheme.colors.textPrimary)
                }
            }
            items(activePromos, key = { it.id }) { promo ->
                val bannerImg = mediaById[promo.mediaAssetId]?.filePath
                GlassCard(accentColor = OneVOneTheme.colors.purple) {
                    if (!bannerImg.isNullOrBlank()) {
                        LocalMediaAssetImage(
                            filePath = bannerImg,
                            contentDescription = promo.titleEn,
                            modifier = Modifier.fillMaxWidth().height(110.dp).clip(RoundedCornerShape(12.dp))
                        )
                        Spacer(Modifier.height(8.dp))
                    }
                    Text(if (lang == AppLanguage.AR) promo.titleAr else promo.titleEn, style = MaterialTheme.typography.titleMedium, color = OneVOneTheme.colors.textPrimary, fontWeight = FontWeight.Bold)
                    Text(if (lang == AppLanguage.AR) promo.subtitleAr else promo.subtitleEn, style = MaterialTheme.typography.bodySmall, color = OneVOneTheme.colors.textSecondary)
                    Spacer(Modifier.height(6.dp))
                    NeonGradientButton(
                        text = if (lang == AppLanguage.AR) promo.ctaAr else promo.ctaEn,
                        onClick = onNavigateToWallet,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}
