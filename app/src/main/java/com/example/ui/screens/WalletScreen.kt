package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.domain.economy.SypCurrencyFormatter
import com.example.domain.model.*
import com.example.i18n.AppLanguage
import com.example.i18n.LocalStrings
import com.example.i18n.v2Strings
import com.example.ui.ClubUiState
import com.example.ui.components.GlassCard
import com.example.ui.components.NeonGradientButton
import com.example.ui.components.StatusBadge
import com.example.ui.theme.*

@Composable
fun WalletScreen(
    state: ClubUiState,
    onSimulatePackagePurchase: (PointPackage) -> Unit,
    onSubmitShamCashEvidence: (Int, String) -> Unit,
    onBlockedWithdrawClick: () -> Unit,
    onBlockedTransferClick: () -> Unit
) {
    val s = LocalStrings.current
    val v2 = v2Strings(state.language)
    val lang = state.language
    val uid = state.currentUser?.id.orEmpty()

    var filterIdx by remember { mutableIntStateOf(0) } // 0=All, 1=Purchases, 2=Rewards, 3=Referrals, 4=Deductions
    var selectedTx by remember { mutableStateOf<WalletTransaction?>(null) }
    var shamEvidence by remember { mutableStateOf("") }
    var shamAmount by remember { mutableStateOf("500") }

    val userTxs = remember(state.transactions, uid, filterIdx) {
        val base = if (uid.isBlank()) emptyList() else state.transactions.filter { it.userId == uid }
        when (filterIdx) {
            1 -> base.filter { it.type == TxType.PACKAGE_PURCHASE_TEST || it.type == TxType.DEMO_PACKAGE_GRANT || it.type == TxType.SHAM_CASH_REQUEST }
            2 -> base.filter { it.type == TxType.MATCH_REWARD_PAYOUT || it.type == TxType.MISSION_REWARD || it.type == TxType.DAILY_LOGIN_REWARD || it.type == TxType.LUCK_PRIZE_PAYOUT || it.type == TxType.TOURNAMENT_PRIZE_PAYOUT }
            3 -> base.filter { it.type == TxType.REFERRAL_REWARD_REFERRER || it.type == TxType.REFERRAL_WELCOME_BONUS }
            4 -> base.filter { it.amount < 0 || it.feeAmount > 0 }
            else -> base
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("wallet_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Total & Categorized Point Balances
        item {
            GlassCard(accentColor = OneVOneTheme.colors.purple) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.AccountBalanceWallet, contentDescription = null, tint = OneVOneTheme.colors.cyan)
                    Text(v2.walletOverviewTitle, style = MaterialTheme.typography.titleLarge, color = OneVOneTheme.colors.textPrimary)
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    SypCurrencyFormatter.formatSyp(state.wallet.currentPoints, lang),
                    style = MaterialTheme.typography.displayLarge,
                    color = OneVOneTheme.colors.textPrimary,
                    modifier = Modifier.testTag("wallet_total_points")
                )
                Spacer(Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CategoryChip(v2.purchasedPointsLabel, SypCurrencyFormatter.formatSyp(state.wallet.purchasedPoints, lang), OneVOneTheme.colors.blue, Modifier.weight(1f))
                    CategoryChip(v2.promoPointsLabel, SypCurrencyFormatter.formatSyp(state.wallet.promoPoints, lang), OneVOneTheme.colors.gold, Modifier.weight(1f))
                    CategoryChip(v2.competitionPointsLabel, SypCurrencyFormatter.formatSyp(state.wallet.competitionPoints, lang), OneVOneTheme.colors.win, Modifier.weight(1f))
                }
                Spacer(Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("${s.availableLabel}: ${SypCurrencyFormatter.formatSyp(state.wallet.availablePoints, lang)}", style = MaterialTheme.typography.bodySmall, color = OneVOneTheme.colors.win)
                    Text("${s.reservedLabel}: ${SypCurrencyFormatter.formatSyp(state.wallet.reservedPoints, lang)}", style = MaterialTheme.typography.bodySmall, color = OneVOneTheme.colors.gold)
                    Text("${s.earnedLabel}: ${SypCurrencyFormatter.formatSyp(state.wallet.totalEarned, lang)}", style = MaterialTheme.typography.bodySmall, color = OneVOneTheme.colors.cyan)
                }
            }
        }

        // Economy Rules & Simulated Warning
        item {
            val isDebugBuild = BuildConfig.DEBUG
            GlassCard(accentColor = OneVOneTheme.colors.gold) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.Policy, contentDescription = null, tint = OneVOneTheme.colors.gold)
                    Text(v2.economyRulesTitle, style = MaterialTheme.typography.titleMedium, color = OneVOneTheme.colors.textPrimary)
                }
                Spacer(Modifier.height(6.dp))
                Text(v2.economyRulesBody, style = MaterialTheme.typography.bodySmall, color = OneVOneTheme.colors.textSecondary)
                Spacer(Modifier.height(6.dp))
                Text(
                    text = if (isDebugBuild) v2.simulatedPaymentBanner
                    else if (lang == AppLanguage.AR) "الشراء الاختباري معطّل في نسخة الإنتاج — الشحن عبر مراجعة شام كاش أو الإدارة الموثّقة فقط."
                    else "Simulated checkout is disabled in Release builds — top-ups require verified Sham Cash or admin approval.",
                    style = MaterialTheme.typography.labelSmall,
                    color = OneVOneTheme.colors.gold
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(onClick = onBlockedWithdrawClick, modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp).testTag("blocked_withdraw_btn")) {
                        Text(if (lang == AppLanguage.AR) "السحب: معطّل" else "Withdraw: Disabled", maxLines = 1)
                    }
                    OutlinedButton(onClick = onBlockedTransferClick, modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp).testTag("blocked_transfer_btn")) {
                        Text(if (lang == AppLanguage.AR) "التحويل: معطّل" else "Transfer: Disabled", maxLines = 1)
                    }
                }
            }
        }

        // Virtual Points Packages (Simulated Test Checkout in Debug only)
        item {
            val isDebugBuild = BuildConfig.DEBUG
            Text(s.demoPackagesTitle, style = MaterialTheme.typography.titleMedium, color = OneVOneTheme.colors.textPrimary)
            Spacer(Modifier.height(8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                state.packages.filter { it.enabled }.forEach { pkg ->
                    GlassCard(accentColor = OneVOneTheme.colors.blue) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text(if (lang == AppLanguage.AR) pkg.titleAr else pkg.titleEn, style = MaterialTheme.typography.titleSmall, color = OneVOneTheme.colors.textPrimary)
                                    if (pkg.isLimitedTime) StatusBadge("LIMITED", OneVOneTheme.colors.gold)
                                }
                                Text("${SypCurrencyFormatter.formatSyp(pkg.points, lang)} + ${SypCurrencyFormatter.formatSyp(pkg.bonusPoints, lang)}", style = MaterialTheme.typography.titleMedium, color = OneVOneTheme.colors.cyan)
                                Text(if (lang == AppLanguage.AR) pkg.priceLabelAr else pkg.priceLabelEn, style = MaterialTheme.typography.bodySmall, color = OneVOneTheme.colors.mutedText)
                            }
                            NeonGradientButton(
                                text = if (isDebugBuild) v2.buyVirtualTest else if (lang == AppLanguage.AR) "قريباً" else "Pending Gateway",
                                enabled = isDebugBuild,
                                onClick = { if (isDebugBuild) onSimulatePackagePurchase(pkg) },
                                testTag = "claim_pkg_${pkg.points}"
                            )
                        }
                    }
                }
            }
        }

        // Configurable Sham Cash Verification (Disabled by default)
        item {
            GlassCard {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Verified, contentDescription = null, tint = OneVOneTheme.colors.gold)
                    Text(s.shamCashTitle, style = MaterialTheme.typography.titleSmall, color = OneVOneTheme.colors.textPrimary)
                }
                Spacer(Modifier.height(4.dp))
                Text(s.shamCashDisabledNote, style = MaterialTheme.typography.bodySmall, color = OneVOneTheme.colors.textSecondary)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = shamAmount, onValueChange = { shamAmount = it.filter(Char::isDigit) }, label = { Text(s.pointsLabel) }, singleLine = true, modifier = Modifier.weight(0.4f))
                    OutlinedTextField(value = shamEvidence, onValueChange = { shamEvidence = it }, label = { Text("Receipt Ref") }, singleLine = true, modifier = Modifier.weight(0.6f))
                }
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = {
                        onSubmitShamCashEvidence(shamAmount.toIntOrNull() ?: 500, shamEvidence)
                        shamEvidence = ""
                    },
                    enabled = shamEvidence.isNotBlank(),
                    modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp)
                ) { Text(s.submitEvidence) }
            }
        }

        // Filterable Auditable Transaction Ledger
        item {
            Text(s.txLedgerTitle, style = MaterialTheme.typography.titleMedium, color = OneVOneTheme.colors.textPrimary)
            Spacer(Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                val filters = listOf(v2.filterAll, v2.filterPurchases, v2.filterRewards, v2.filterReferrals, v2.filterDeductions)
                items(filters.indices.toList()) { idx ->
                    FilterChip(
                        selected = filterIdx == idx,
                        onClick = { filterIdx = idx },
                        label = { Text(filters[idx]) },
                        modifier = Modifier.testTag("wallet_filter_$idx")
                    )
                }
            }
        }

        if (userTxs.isEmpty()) {
            item {
                GlassCard {
                    Text(
                        if (lang == AppLanguage.AR) "لا توجد معاملات مالية مسجلة حتى الآن" else "No financial transactions recorded yet",
                        style = MaterialTheme.typography.bodyMedium,
                        color = OneVOneTheme.colors.mutedText
                    )
                }
            }
        }

        items(userTxs, key = { it.id }) { tx ->
            val amtCol = if (tx.amount >= 0) OneVOneTheme.colors.win else OneVOneTheme.colors.alert
            GlassCard(onClick = { selectedTx = tx }) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(if (lang == AppLanguage.AR) tx.descriptionAr else tx.descriptionEn, style = MaterialTheme.typography.titleSmall, color = OneVOneTheme.colors.textPrimary)
                        Text("${tx.txRef} • ${tx.pointCategory.name} • ${tx.status.name}", style = MaterialTheme.typography.labelSmall, color = OneVOneTheme.colors.mutedText)
                    }
                    Text(SypCurrencyFormatter.formatSignedSyp(tx.amount, lang), style = MaterialTheme.typography.titleMedium, color = amtCol, fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    val detail = selectedTx
    if (detail != null) {
        AlertDialog(
            onDismissRequest = { selectedTx = null },
            title = { Text(detail.txRef) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(if (lang == AppLanguage.AR) detail.descriptionAr else detail.descriptionEn)
                    Text("Type: ${detail.type.name}")
                    Text("Category: ${detail.pointCategory.name}")
                    Text("Before: ${SypCurrencyFormatter.formatSyp(detail.balanceBefore, lang)} -> After: ${SypCurrencyFormatter.formatSyp(detail.balanceAfter, lang)}")
                    Text("Fee: ${SypCurrencyFormatter.formatSyp(detail.feeAmount, lang)} | Method: ${detail.paymentMethod}")
                    Text("Status: ${detail.status.name}")
                    if (detail.metadata.isNotBlank()) Text("Meta: ${detail.metadata}")
                }
            },
            confirmButton = { Button(onClick = { selectedTx = null }) { Text(s.close) } }
        )
    }
}

@Composable
private fun CategoryChip(label: String, formattedAmount: String, color: androidx.compose.ui.graphics.Color, modifier: Modifier) {
    GlassCard(accentColor = color, modifier = modifier) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = OneVOneTheme.colors.textSecondary, maxLines = 1)
        Spacer(Modifier.height(2.dp))
        Text(formattedAmount, style = MaterialTheme.typography.titleSmall, color = color, fontWeight = FontWeight.Bold)
    }
}
