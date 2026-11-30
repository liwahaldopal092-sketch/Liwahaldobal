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
    onBlockedTransferClick: () -> Unit,
    onRequestTestTopUp: (Int, String) -> Unit = { _, _ -> },
    onInternalTestTransfer: (String, Int, String) -> Unit = { _, _, _ -> }
) {
    val s = LocalStrings.current
    val v2 = v2Strings(state.language)
    val lang = state.language
    val isAr = lang == AppLanguage.AR
    val uid = state.currentUser?.id.orEmpty()

    var filterIdx by remember { mutableIntStateOf(0) } // 0=All, 1=Purchases, 2=Rewards, 3=Referrals, 4=Deductions
    var selectedTx by remember { mutableStateOf<WalletTransaction?>(null) }
    var shamEvidence by remember { mutableStateOf("") }
    var shamAmount by remember { mutableStateOf("500") }
    var topUpAmount by remember { mutableStateOf("1000") }
    var topUpNote by remember { mutableStateOf("") }
    var transferRecipient by remember { mutableStateOf("") }
    var transferAmount by remember { mutableStateOf("250") }
    var transferNote by remember { mutableStateOf("") }

    val eligibleTransferPeers = remember(state.allPlayers, uid) {
        state.allPlayers.filter {
            !it.isBot &&
                it.id != OFFICIAL_SUPPORT_USER_ID &&
                it.id != uid &&
                it.accountStatus == AccountStatus.ACTIVE &&
                !it.isSuspended
        }
    }

    val myTopUpRequests = remember(state.cloudTopUpRequests, uid) {
        if (uid.isBlank()) emptyList() else state.cloudTopUpRequests.filter { it.userId == uid }
    }

    val userTxs = remember(state.transactions, uid, filterIdx) {
        val base = if (uid.isBlank()) emptyList() else state.transactions.filter { it.userId == uid }
        when (filterIdx) {
            1 -> base.filter {
                it.type == TxType.PACKAGE_PURCHASE_TEST ||
                    it.type == TxType.DEMO_PACKAGE_GRANT ||
                    it.type == TxType.SHAM_CASH_REQUEST ||
                    it.type == TxType.TEST_TOPUP_REQUEST
            }
            2 -> base.filter {
                it.type == TxType.MATCH_REWARD_PAYOUT ||
                    it.type == TxType.MISSION_REWARD ||
                    it.type == TxType.DAILY_LOGIN_REWARD ||
                    it.type == TxType.LUCK_PRIZE_PAYOUT ||
                    it.type == TxType.TOURNAMENT_PRIZE_PAYOUT ||
                    it.type == TxType.INTERNAL_TEST_TRANSFER_IN
            }
            3 -> base.filter { it.type == TxType.REFERRAL_REWARD_REFERRER || it.type == TxType.REFERRAL_WELCOME_BONUS }
            4 -> base.filter { it.amount < 0 || it.feeAmount > 0 || it.type == TxType.INTERNAL_TEST_TRANSFER_OUT }
            else -> base
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("wallet_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Explicit Live Testing TEST Wallet Banner
        item {
            GlassCard(
                accentColor = AmberGold,
                modifier = Modifier.testTag("wallet_test_mode_banner")
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StatusBadge(v2.notWithdrawableBadge, AmberGold)
                    StatusBadge("TEST WALLET", ElectricCyan)
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = v2.testModeBanner,
                    style = MaterialTheme.typography.titleSmall,
                    color = AmberGold,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        // Total & Categorized Point Balances
        item {
            GlassCard(accentColor = OneVOneTheme.colors.purple) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.AccountBalanceWallet, contentDescription = null, tint = OneVOneTheme.colors.cyan)
                        Text(v2.walletOverviewTitle, style = MaterialTheme.typography.titleMedium, color = OneVOneTheme.colors.textPrimary)
                    }
                    StatusBadge(state.wallet.walletMode.ifBlank { "TEST" }, ElectricCyan)
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    SypCurrencyFormatter.formatTestSyp(state.wallet.currentPoints, lang),
                    style = MaterialTheme.typography.displayLarge,
                    color = OneVOneTheme.colors.textPrimary,
                    modifier = Modifier.testTag("wallet_total_points")
                )
                Spacer(Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CategoryChip(v2.purchasedPointsLabel, SypCurrencyFormatter.formatTestSyp(state.wallet.purchasedPoints, lang), OneVOneTheme.colors.blue, Modifier.weight(1f))
                    CategoryChip(v2.promoPointsLabel, SypCurrencyFormatter.formatTestSyp(state.wallet.promoPoints, lang), OneVOneTheme.colors.gold, Modifier.weight(1f))
                    CategoryChip(v2.competitionPointsLabel, SypCurrencyFormatter.formatTestSyp(state.wallet.competitionPoints, lang), OneVOneTheme.colors.win, Modifier.weight(1f))
                }
                Spacer(Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("${s.availableLabel}: ${SypCurrencyFormatter.formatTestSyp(state.wallet.availablePoints, lang)}", style = MaterialTheme.typography.bodySmall, color = OneVOneTheme.colors.win)
                    Text("${s.reservedLabel}: ${SypCurrencyFormatter.formatTestSyp(state.wallet.reservedPoints, lang)}", style = MaterialTheme.typography.bodySmall, color = OneVOneTheme.colors.gold)
                }
                Spacer(Modifier.height(2.dp))
                Text("${s.earnedLabel}: ${SypCurrencyFormatter.formatTestSyp(state.wallet.totalEarned, lang)}", style = MaterialTheme.typography.bodySmall, color = OneVOneTheme.colors.cyan)
            }
        }

        // Economy Rules & Blocked Real-Money Actions
        item {
            GlassCard(accentColor = OneVOneTheme.colors.gold) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.Policy, contentDescription = null, tint = OneVOneTheme.colors.gold)
                    Text(v2.economyRulesTitle, style = MaterialTheme.typography.titleMedium, color = OneVOneTheme.colors.textPrimary)
                }
                Spacer(Modifier.height(6.dp))
                Text(v2.economyRulesBody, style = MaterialTheme.typography.bodySmall, color = OneVOneTheme.colors.textSecondary)
                Spacer(Modifier.height(6.dp))
                Text(
                    text = v2.simulatedPaymentBanner,
                    style = MaterialTheme.typography.labelSmall,
                    color = OneVOneTheme.colors.gold
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(onClick = onBlockedWithdrawClick, modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp).testTag("blocked_withdraw_btn")) {
                        Text(if (isAr) "السحب النقدي: محظور" else "Cash Withdraw: Blocked", maxLines = 1)
                    }
                    OutlinedButton(onClick = onBlockedTransferClick, modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp).testTag("blocked_transfer_btn")) {
                        Text(if (isAr) "التحويل المالي: محظور" else "Real Transfer: Blocked", maxLines = 1)
                    }
                }
            }
        }

        // Request Simulated TEST Top-Up (Admin-Reviewed Cloud Workflow)
        item {
            GlassCard(accentColor = ElectricCyan) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.AddCard, contentDescription = null, tint = ElectricCyan)
                    Text(v2.requestTestTopUpTitle, style = MaterialTheme.typography.titleMedium, color = OneVOneTheme.colors.textPrimary)
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = if (isAr)
                        "أرسل طلب شحن تجريبي ليراجعه المشرف المالي ويوافق عليه أو يرفضه مع توثيق الإشعار والإيصال."
                    else
                        "Submit a simulated TEST top-up request for Finance Admin approval or rejection with instant ledger & notification sync.",
                    style = MaterialTheme.typography.bodySmall,
                    color = OneVOneTheme.colors.textSecondary
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = topUpAmount,
                        onValueChange = { topUpAmount = it.filter(Char::isDigit) },
                        label = { Text(if (isAr) "المبلغ (ل.س تجريبي)" else "Amount (SYP TEST)") },
                        singleLine = true,
                        modifier = Modifier.weight(0.45f).testTag("test_topup_amount_input")
                    )
                    OutlinedTextField(
                        value = topUpNote,
                        onValueChange = { topUpNote = it },
                        label = { Text(if (isAr) "ملاحظة / مرجع اختبار" else "Test Ref / Note") },
                        singleLine = true,
                        modifier = Modifier.weight(0.55f).testTag("test_topup_note_input")
                    )
                }
                Spacer(Modifier.height(8.dp))
                NeonGradientButton(
                    text = if (isAr) "إرسال طلب شحن تجريبي" else "Submit TEST Top-Up Request",
                    enabled = (topUpAmount.toIntOrNull() ?: 0) > 0,
                    onClick = {
                        val amt = topUpAmount.toIntOrNull() ?: 0
                        if (amt > 0) {
                            onRequestTestTopUp(amt, topUpNote)
                            topUpNote = ""
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "submit_test_topup_btn"
                )
                if (myTopUpRequests.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = if (isAr) "طلبات الشحن التجريبية الأخيرة" else "Your Recent TEST Top-Up Requests",
                        style = MaterialTheme.typography.labelLarge,
                        color = ElectricCyan
                    )
                    Spacer(Modifier.height(4.dp))
                    myTopUpRequests.take(5).forEach { req ->
                        val statusColor = when (req.status) {
                            TopUpReviewStatus.APPROVED -> EmeraldWin
                            TopUpReviewStatus.REJECTED -> CrimsonAlert
                            TopUpReviewStatus.PENDING_REVIEW -> AmberGold
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(SypCurrencyFormatter.formatTestSyp(req.amount, lang), style = MaterialTheme.typography.bodySmall, color = OneVOneTheme.colors.textPrimary, fontWeight = FontWeight.SemiBold)
                                Text(req.reviewNote.ifBlank { req.note }, style = MaterialTheme.typography.labelSmall, color = OneVOneTheme.colors.mutedText)
                            }
                            StatusBadge(req.status.name, statusColor)
                        }
                    }
                }
            }
        }

        // Internal TEST Transfer (TEST Account -> TEST Account)
        item {
            GlassCard(accentColor = ElectricBlue) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.SwapHoriz, contentDescription = null, tint = ElectricBlue)
                    Text(v2.internalTestTransferTitle, style = MaterialTheme.typography.titleMedium, color = OneVOneTheme.colors.textPrimary)
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = if (isAr)
                        "تحويل داخلي لأرصدة الاختبار (TEST) فقط بين حسابات اللاعبين النشطين."
                    else
                        "Transfer cloud TEST balance strictly between eligible active TEST accounts.",
                    style = MaterialTheme.typography.bodySmall,
                    color = OneVOneTheme.colors.textSecondary
                )
                if (eligibleTransferPeers.isNotEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(eligibleTransferPeers.take(10), key = { "tr_${it.id}" }) { peer ->
                            FilterChip(
                                selected = transferRecipient.equals(peer.username, ignoreCase = true) || transferRecipient == peer.id,
                                onClick = { transferRecipient = peer.username },
                                label = { Text("@${peer.username}") }
                            )
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = transferRecipient,
                    onValueChange = { transferRecipient = it },
                    label = { Text(if (isAr) "اسم المستخدم أو UID للمستلم" else "Recipient @username or UID") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("internal_transfer_recipient_input")
                )
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = transferAmount,
                        onValueChange = { transferAmount = it.filter(Char::isDigit) },
                        label = { Text(if (isAr) "المبلغ (TEST)" else "Amount (TEST)") },
                        singleLine = true,
                        modifier = Modifier.weight(0.45f).testTag("internal_transfer_amount_input")
                    )
                    OutlinedTextField(
                        value = transferNote,
                        onValueChange = { transferNote = it },
                        label = { Text(if (isAr) "سبب التحويل" else "Note") },
                        singleLine = true,
                        modifier = Modifier.weight(0.55f).testTag("internal_transfer_note_input")
                    )
                }
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = {
                        val amt = transferAmount.toIntOrNull() ?: 0
                        if (transferRecipient.isNotBlank() && amt > 0) {
                            onInternalTestTransfer(transferRecipient, amt, transferNote)
                            transferNote = ""
                        }
                    },
                    enabled = transferRecipient.isNotBlank() && (transferAmount.toIntOrNull() ?: 0) > 0,
                    modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp).testTag("submit_internal_transfer_btn")
                ) {
                    Text(if (isAr) "تنفيذ تحويل TEST داخلي" else "Send Internal TEST Transfer")
                }
            }
        }

        // Simulated TEST Points Packages
        item {
            val isCloud = !state.cloudAuthUid.isNullOrBlank()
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
                                Text("${SypCurrencyFormatter.formatTestSyp(pkg.points, lang)} + ${SypCurrencyFormatter.formatTestSyp(pkg.bonusPoints, lang)}", style = MaterialTheme.typography.titleMedium, color = OneVOneTheme.colors.cyan)
                                Text(if (lang == AppLanguage.AR) pkg.priceLabelAr else pkg.priceLabelEn, style = MaterialTheme.typography.bodySmall, color = OneVOneTheme.colors.mutedText)
                            }
                            NeonGradientButton(
                                text = v2.buyVirtualTest,
                                enabled = isCloud || isDebugBuild,
                                onClick = { onSimulatePackagePurchase(pkg) },
                                testTag = "claim_pkg_${pkg.points}"
                            )
                        }
                    }
                }
            }
        }

        // Configurable Sham Cash Verification (Admin review queue)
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
                        if (isAr) "لا توجد معاملات مالية مسجلة حتى الآن" else "No financial transactions recorded yet",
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
                        Text(if (isAr) tx.descriptionAr else tx.descriptionEn, style = MaterialTheme.typography.titleSmall, color = OneVOneTheme.colors.textPrimary)
                        Text("${tx.txRef} • ${tx.walletMode} • ${tx.pointCategory.name} • ${tx.status.name}", style = MaterialTheme.typography.labelSmall, color = OneVOneTheme.colors.mutedText)
                    }
                    Text(SypCurrencyFormatter.formatSignedTestSyp(tx.amount, lang), style = MaterialTheme.typography.titleMedium, color = amtCol, fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    val detail = selectedTx
    if (detail != null) {
        AlertDialog(
            onDismissRequest = { selectedTx = null },
            title = { Text("${detail.txRef} (${detail.walletMode})") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(if (isAr) detail.descriptionAr else detail.descriptionEn)
                    Text("Mode: ${detail.walletMode} (Non-withdrawable)")
                    Text("Type: ${detail.type.name}")
                    Text("Category: ${detail.pointCategory.name}")
                    Text("Before: ${SypCurrencyFormatter.formatTestSyp(detail.balanceBefore, lang)} -> After: ${SypCurrencyFormatter.formatTestSyp(detail.balanceAfter, lang)}")
                    Text("Fee: ${SypCurrencyFormatter.formatTestSyp(detail.feeAmount, lang)} | Method: ${detail.paymentMethod}")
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
