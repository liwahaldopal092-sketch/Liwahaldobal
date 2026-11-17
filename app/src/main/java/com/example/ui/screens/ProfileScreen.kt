package com.example.ui.screens

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.economy.CompetitionEconomy
import com.example.domain.model.ReferralStatus
import com.example.i18n.AppLanguage
import com.example.i18n.LocalStrings
import com.example.i18n.v2Strings
import com.example.ui.ClubUiState
import com.example.ui.components.GlassCard
import com.example.ui.components.LocalMediaAssetImage
import com.example.ui.components.NeonGradientButton
import com.example.ui.components.StatusBadge
import com.example.ui.components.divisionColor
import com.example.ui.theme.*

/**
 * Normal player profile screen — strictly separated from any Admin portal UI,
 * links, or credentials. Includes Player stats, Referral Code & History,
 * Language Switcher, Inventory, and Account/Security entry.
 */
@Composable
fun ProfileScreen(
    state: ClubUiState,
    onSetLanguage: (AppLanguage) -> Unit,
    onRedeemReferralCode: (String) -> Unit,
    onOpenAccountSecurity: () -> Unit
) {
    val s = LocalStrings.current
    val v2 = v2Strings(state.language)
    val lang = state.language
    val user = state.currentUser
    val division = CompetitionEconomy.resolveDivision(user?.eloRating ?: 1200, state.economyConfig.divisionThresholds)
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current

    val avatarPath = remember(user?.avatarMediaId, state.mediaAssets) {
        state.mediaAssets.firstOrNull { it.id == user?.avatarMediaId }?.filePath
    }
    var referralInput by remember { mutableStateOf("") }
    var copiedBanner by remember { mutableStateOf(false) }

    val myReferrals = remember(state.referralRecords, user?.id) {
        state.referralRecords.filter { it.referrerUserId == user?.id || it.referredUserId == user?.id }
    }
    val completedCount = remember(myReferrals, user?.id) {
        myReferrals.count { it.referrerUserId == user?.id && it.status == ReferralStatus.COMPLETED }
    }
    val referralPointsEarned = remember(myReferrals, user?.id) {
        myReferrals.filter { it.referrerUserId == user?.id && it.status == ReferralStatus.COMPLETED }.sumOf { it.referrerReward } +
            myReferrals.filter { it.referredUserId == user?.id && it.status == ReferralStatus.COMPLETED }.sumOf { it.inviteeReward }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("profile_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Player Summary Header
        item {
            GlassCard(accentColor = ElectricPurple) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(54.dp)
                                .clip(CircleShape)
                                .background(Brush.linearGradient(listOf(ElectricPurple, ElectricCyan))),
                            contentAlignment = Alignment.Center
                        ) {
                            val rendered = LocalMediaAssetImage(
                                filePath = avatarPath,
                                contentDescription = user?.username ?: "Avatar",
                                modifier = Modifier.fillMaxSize()
                            )
                            if (!rendered) {
                                Text(user?.avatarTag ?: "1V1", style = MaterialTheme.typography.titleMedium, color = PureWhite, fontWeight = FontWeight.Bold)
                            }
                        }
                        Column {
                            Text(
                                text = (if (lang == AppLanguage.AR) user?.displayNameAr else user?.displayNameEn)?.ifBlank { user?.username } ?: "Player",
                                style = MaterialTheme.typography.titleLarge,
                                color = PureWhite
                            )
                            Text("@${user?.username ?: ""} • ${s.levelLabel} ${user?.level ?: 1} • ${user?.xp ?: 0} XP", style = MaterialTheme.typography.bodySmall, color = ElectricCyan)
                        }
                    }
                    StatusBadge(if (lang == AppLanguage.AR) division.titleAr else division.titleEn, divisionColor(division))
                }
                Spacer(Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Elo: ${user?.eloRating ?: 1200}", color = PureWhite, style = MaterialTheme.typography.titleSmall)
                    Text("W: ${user?.wins ?: 0} / L: ${user?.losses ?: 0}", color = EmeraldWin, style = MaterialTheme.typography.titleSmall)
                    Text("${s.winStreakLabel}: ${user?.winStreak ?: 0}", color = AmberGold, style = MaterialTheme.typography.titleSmall)
                }
            }
        }

        // Account Security & Edit Entry
        item {
            GlassCard(accentColor = ElectricCyan) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.ManageAccounts, contentDescription = null, tint = ElectricCyan)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(v2.accountSecurityTitle, style = MaterialTheme.typography.titleMedium, color = PureWhite)
                        Text("${user?.email.orEmpty()} • ${user?.phone.orEmpty()}".trim(' ', '•'), style = MaterialTheme.typography.bodySmall, color = SoftSilver)
                    }
                    StatusBadge(
                        text = if (lang == AppLanguage.AR) (user?.accountStatus?.titleAr ?: "نشط") else (user?.accountStatus?.titleEn ?: "ACTIVE"),
                        color = EmeraldWin
                    )
                }
                Spacer(Modifier.height(10.dp))
                NeonGradientButton(
                    text = v2.accountSecurityTitle,
                    icon = Icons.Default.Security,
                    onClick = onOpenAccountSecurity,
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "open_account_security_btn"
                )
            }
        }

        // Referral & Promo Code System
        item {
            GlassCard(accentColor = AmberGold) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.GroupAdd, contentDescription = null, tint = AmberGold)
                    Text(v2.referralProgramTitle, style = MaterialTheme.typography.titleMedium, color = PureWhite)
                }
                Spacer(Modifier.height(8.dp))
                Text(v2.yourReferralCode, style = MaterialTheme.typography.labelMedium, color = SoftSilver)
                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = user?.referralCode.orEmpty().ifBlank { "1V1-PLAYER" },
                        style = MaterialTheme.typography.headlineMedium,
                        color = AmberGold,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.testTag("profile_referral_code")
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(
                            onClick = {
                                val code = user?.referralCode.orEmpty()
                                if (code.isNotBlank()) {
                                    clipboard.setText(AnnotatedString(code))
                                    copiedBanner = true
                                }
                            },
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("copy_referral_btn")
                        ) {
                            Icon(Icons.Default.ContentCopy, contentDescription = v2.copyCode, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (copiedBanner) "✓" else v2.copyCode)
                        }
                        IconButton(
                            onClick = {
                                val code = user?.referralCode.orEmpty()
                                if (code.isNotBlank()) {
                                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(
                                            Intent.EXTRA_TEXT,
                                            if (lang == AppLanguage.AR)
                                                "انضم إلى 1V1 CLUB باستخدام رمز الإحالة الخاص بي: $code"
                                            else
                                                "Join 1V1 CLUB using my referral code: $code"
                                        )
                                    }
                                    runCatching { context.startActivity(Intent.createChooser(shareIntent, v2.shareCode)) }
                                }
                            },
                            modifier = Modifier.size(48.dp).testTag("share_referral_btn")
                        ) {
                            Icon(Icons.Default.Share, contentDescription = v2.shareCode, tint = ElectricCyan)
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "${v2.referralStatsLabel}: $completedCount • +$referralPointsEarned ${s.pointsLabel}",
                    style = MaterialTheme.typography.bodySmall,
                    color = ElectricCyan
                )
                Spacer(Modifier.height(10.dp))

                if (user?.referredByCode.isNullOrBlank()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = referralInput,
                            onValueChange = { referralInput = it },
                            label = { Text(v2.redeemReferralLabel) },
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("profile_redeem_referral_input")
                        )
                        Button(
                            onClick = {
                                onRedeemReferralCode(referralInput)
                                referralInput = ""
                            },
                            enabled = referralInput.isNotBlank() && state.referralConfig.enabled,
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("profile_redeem_referral_btn")
                        ) { Text(v2.applyCode) }
                    }
                } else {
                    StatusBadge(
                        text = if (lang == AppLanguage.AR) "تم تفعيل رمز دعوة: ${user?.referredByCode}" else "Referred via: ${user?.referredByCode}",
                        color = EmeraldWin
                    )
                }

                if (myReferrals.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    Text(v2.referralHistoryTitle, style = MaterialTheme.typography.labelLarge, color = PureWhite)
                    Spacer(Modifier.height(4.dp))
                    myReferrals.take(4).forEach { rec ->
                        Text(
                            text = "• ${rec.codeUsed} • ${rec.referrerUsername} -> ${rec.referredUsername} (${rec.status.name})",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (rec.status == ReferralStatus.COMPLETED) EmeraldWin else CrimsonAlert
                        )
                    }
                }
            }
        }

        // Language Switcher (Arabic RTL Default <-> English LTR)
        item {
            GlassCard {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.Language, contentDescription = null, tint = ElectricBlue)
                    Text(s.languageSwitcher, style = MaterialTheme.typography.titleMedium, color = PureWhite)
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    FilterChip(
                        selected = lang == AppLanguage.AR,
                        onClick = { onSetLanguage(AppLanguage.AR) },
                        label = { Text("العربية (RTL)") },
                        modifier = Modifier.weight(1f).testTag("lang_chip_ar")
                    )
                    FilterChip(
                        selected = lang == AppLanguage.EN,
                        onClick = { onSetLanguage(AppLanguage.EN) },
                        label = { Text("English (LTR)") },
                        modifier = Modifier.weight(1f).testTag("lang_chip_en")
                    )
                }
            }
        }

        // Badges & Owned Inventory
        item {
            GlassCard {
                Text(s.badgesTitle, style = MaterialTheme.typography.titleMedium, color = PureWhite)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    (user?.badges ?: emptyList()).forEach { b ->
                        StatusBadge(b, AmberGold)
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text(s.inventoryTitle, style = MaterialTheme.typography.titleMedium, color = PureWhite)
                Spacer(Modifier.height(6.dp))
                val ownedUpgrades = state.upgrades.filter { it.owned }
                ownedUpgrades.forEach { u ->
                    Text(
                        text = "• ${if (lang == AppLanguage.AR) u.nameAr else u.nameEn} (${if (u.equipped) s.equipped else s.owned})",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (u.equipped) EmeraldWin else SoftSilver
                    )
                }
            }
        }
    }
}
