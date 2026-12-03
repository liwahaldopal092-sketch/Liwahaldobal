package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.domain.economy.SypCurrencyFormatter
import com.example.domain.model.*
import com.example.i18n.AppLanguage
import com.example.i18n.LocalStrings
import com.example.ui.ClubUiState
import com.example.ui.V2ViewModelActions
import com.example.ui.components.GlassCard
import com.example.ui.components.NeonGradientButton
import com.example.ui.components.StatusBadge
import com.example.ui.theme.*
import java.util.UUID

@Composable
fun AdminWalletEconomyModule(state: ClubUiState, actions: V2ViewModelActions) {
    val s = LocalStrings.current
    val isAr = state.language == AppLanguage.AR
    var commission by remember(state.economyConfig) { mutableStateOf(state.economyConfig.commissionPercent.toString()) }
    var shamEnabled by remember(state.economyConfig) { mutableStateOf(state.economyConfig.shamCashEnabled) }
    var dailyLoginPts by remember(state.economyConfig) { mutableStateOf(state.economyConfig.dailyLoginPoints.toString()) }
    var selectedPlayerId by remember(state.allPlayers) { mutableStateOf(state.currentUser?.id ?: state.allPlayers.firstOrNull()?.id.orEmpty()) }
    var selectedCategory by remember { mutableStateOf(PointCategory.PROMO) }
    var adjustDelta by remember { mutableStateOf("500") }
    var adjustReason by remember { mutableStateOf("Admin CLUB POINTS Sandbox Adjustment") }
    var disputeMatchId by remember { mutableStateOf("") }
    var disputeOutcome by remember { mutableStateOf("HOST_WIN") }
    var disputeReason by remember { mutableStateOf("") }
    val disputeOutcomes = remember { listOf("HOST_WIN", "GUEST_WIN", "DRAW_REFUND", "CANCEL_REFUND") }

    val humanPlayers = remember(state.allPlayers) {
        state.allPlayers.filter { !it.isBot && it.id != OFFICIAL_SUPPORT_USER_ID }
    }
    val pendingTestTopUps = remember(state.cloudTopUpRequests) {
        state.cloudTopUpRequests.filter { it.status == TopUpReviewStatus.PENDING_REVIEW }
    }
    val pendingSham = remember(state.transactions) {
        state.transactions.filter { it.type == TxType.SHAM_CASH_REQUEST && it.status == TxStatus.PENDING_REVIEW }
    }

    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            GlassCard(accentColor = AmberGold) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(if (isAr) "إدارة اقتصاد نقاط النادي (SANDBOX)" else "CLUB POINTS Economy Controls (SANDBOX)", style = MaterialTheme.typography.titleMedium, color = AmberGold)
                    StatusBadge("SANDBOX", ElectricCyan)
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    if (isAr) "جميع التعديلات والاعتمادات تخص نقاط النادي التجريبية (CLUB POINTS) فقط وغير قابلة للسحب النقدي."
                    else "All credits, deductions, and top-up approvals manage cloud CLUB POINTS (SANDBOX) only — real-money withdrawals disabled.",
                    style = MaterialTheme.typography.bodySmall,
                    color = OneVOneTheme.colors.textSecondary
                )
            }
        }
        item {
            GlassCard(accentColor = ElectricPurple) {
                Text("Commission, Daily Login & Payment Sandbox", style = MaterialTheme.typography.titleMedium, color = OneVOneTheme.colors.textPrimary)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = commission, onValueChange = { commission = it.filter(Char::isDigit) }, label = { Text("Commission %") }, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = dailyLoginPts, onValueChange = { dailyLoginPts = it.filter(Char::isDigit) }, label = { Text("Daily Login (CLUB POINTS)") }, modifier = Modifier.weight(1f))
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Verification Queue Workflow", color = OneVOneTheme.colors.textSecondary)
                    Switch(checked = shamEnabled, onCheckedChange = { shamEnabled = it })
                }
                NeonGradientButton(
                    text = s.save,
                    onClick = {
                        val c = (commission.toIntOrNull() ?: 25).coerceIn(0, 50)
                        actions.saveEconomy(state.economyConfig.copy(commissionPercent = c, winnerPercent = 100 - c, shamCashEnabled = shamEnabled, dailyLoginPoints = dailyLoginPts.toIntOrNull() ?: 150))
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
        item {
            GlassCard(accentColor = AmberGold) {
                Text(if (isAr) "شحن / خصم رصيد لاعب (CLUB POINTS)" else "Credit / Deduct Player CLUB POINTS", style = MaterialTheme.typography.titleMedium, color = OneVOneTheme.colors.textPrimary)
                Spacer(Modifier.height(6.dp))
                if (humanPlayers.isNotEmpty()) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(humanPlayers.take(15), key = { "adm_w_${it.id}" }) { p ->
                            FilterChip(
                                selected = selectedPlayerId == p.id,
                                onClick = { selectedPlayerId = p.id },
                                label = { Text("@${p.username}") }
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PointCategory.entries.forEach { cat ->
                        FilterChip(selected = selectedCategory == cat, onClick = { selectedCategory = cat }, label = { Text(cat.name.take(5)) }, modifier = Modifier.weight(1f))
                    }
                }
                OutlinedTextField(value = selectedPlayerId, onValueChange = { selectedPlayerId = it }, label = { Text("Target User ID") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = adjustDelta, onValueChange = { adjustDelta = it }, label = { Text("Amount (CLUB POINTS)") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = adjustReason, onValueChange = { adjustReason = it }, label = { Text("Audit Reason") }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    val rawAmt = kotlin.math.abs(adjustDelta.toIntOrNull() ?: 0)
                    Button(
                        onClick = {
                            if (selectedPlayerId.isNotBlank() && rawAmt > 0) {
                                actions.adjustBalance(selectedPlayerId, selectedCategory, rawAmt, adjustReason)
                            }
                        },
                        enabled = selectedPlayerId.isNotBlank() && rawAmt > 0,
                        modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp).testTag("admin_credit_wallet_btn")
                    ) {
                        Text(if (isAr) "+ شحن ($rawAmt)" else "+ Credit ($rawAmt)")
                    }
                    OutlinedButton(
                        onClick = {
                            if (selectedPlayerId.isNotBlank() && rawAmt > 0) {
                                actions.adjustBalance(selectedPlayerId, selectedCategory, -rawAmt, adjustReason)
                            }
                        },
                        enabled = selectedPlayerId.isNotBlank() && rawAmt > 0,
                        modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp).testTag("admin_deduct_wallet_btn")
                    ) {
                        Text(if (isAr) "- خصم ($rawAmt)" else "- Deduct ($rawAmt)", color = CrimsonAlert)
                    }
                }
            }
        }
        item {
            GlassCard(accentColor = ElectricCyan) {
                Text(
                    text = if (isAr) "حسم نزاعات المباريات (Escrow)" else "Admin Match Dispute Resolution",
                    style = MaterialTheme.typography.titleMedium,
                    color = OneVOneTheme.colors.textPrimary
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = if (isAr)
                        "عند تضارب نتائج اللاعبين تُجمّد نقاط الدخول في الحالة DISPUTED حتى يقوم المشرف بالحسم."
                    else
                        "When opponent score reports conflict, escrow holds stay locked in DISPUTED until resolved here.",
                    style = MaterialTheme.typography.bodySmall,
                    color = OneVOneTheme.colors.textSecondary
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = disputeMatchId,
                    onValueChange = { disputeMatchId = it },
                    label = { Text(if (isAr) "معرّف المباراة (Match ID)" else "Disputed Match ID") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("admin_dispute_match_id_input")
                )
                Spacer(Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(disputeOutcomes, key = { "disp_$it" }) { outcome ->
                        FilterChip(
                            selected = disputeOutcome == outcome,
                            onClick = { disputeOutcome = outcome },
                            label = { Text(outcome, maxLines = 1) },
                            modifier = Modifier.testTag("admin_dispute_outcome_$outcome")
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = disputeReason,
                    onValueChange = { disputeReason = it },
                    label = { Text(if (isAr) "سبب القرار الإداري" else "Resolution Reason / Audit Note") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("admin_dispute_reason_input")
                )
                Spacer(Modifier.height(8.dp))
                NeonGradientButton(
                    text = if (isAr) "تنفيذ قرار حسم النزاع" else "Resolve Match Dispute",
                    enabled = disputeMatchId.isNotBlank(),
                    onClick = {
                        actions.adminResolveMatchDispute(
                            matchId = disputeMatchId.trim(),
                            outcome = disputeOutcome,
                            reason = disputeReason.trim()
                        )
                    },
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "admin_resolve_dispute_btn"
                )
            }
        }
        if (pendingTestTopUps.isNotEmpty()) {
            item {
                Text(
                    if (isAr) "طلبات شحن النقاط بانتظار المراجعة (${pendingTestTopUps.size})"
                    else "Pending Sandbox Top-Up Requests (${pendingTestTopUps.size})",
                    style = MaterialTheme.typography.titleMedium,
                    color = ElectricCyan
                )
            }
            items(pendingTestTopUps, key = { "topup_${it.id}" }) { req ->
                val playerName = state.allPlayers.firstOrNull { it.id == req.userId }?.username ?: req.username
                GlassCard(accentColor = ElectricCyan) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("@$playerName", style = MaterialTheme.typography.titleSmall, color = OneVOneTheme.colors.textPrimary)
                        StatusBadge(SypCurrencyFormatter.formatClubPoints(req.amount, state.language), AmberGold)
                    }
                    Text(req.note.ifBlank { "Sandbox CLUB POINTS top-up request" }, style = MaterialTheme.typography.bodySmall, color = OneVOneTheme.colors.textSecondary)
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { actions.reviewTestTopUpRequest(req.id, true, "Approved by Finance Admin") },
                            modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp).testTag("approve_test_topup_${req.id}")
                        ) { Text(s.approveAction) }
                        OutlinedButton(
                            onClick = { actions.reviewTestTopUpRequest(req.id, false, "Rejected by Finance Admin") },
                            modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp).testTag("reject_test_topup_${req.id}")
                        ) { Text(s.rejectAction, color = CrimsonAlert) }
                    }
                }
            }
        }
        if (pendingSham.isNotEmpty()) {
            item {
                Text(
                    if (isAr) "طلبات التحقق المعلقة (${pendingSham.size})" else "Pending Verification Queue (${pendingSham.size})",
                    style = MaterialTheme.typography.titleMedium,
                    color = AmberGold
                )
            }
            items(pendingSham, key = { it.id }) { tx ->
                GlassCard(accentColor = AmberGold) {
                    Text("${tx.txRef} • ${SypCurrencyFormatter.formatClubPoints(tx.amount, state.language)} • ${tx.evidenceNote}", color = OneVOneTheme.colors.textPrimary)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { actions.reviewShamCash(tx.id, true) }, modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp)) { Text(s.approveAction) }
                        OutlinedButton(onClick = { actions.reviewShamCash(tx.id, false) }, modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp)) { Text(s.rejectAction, color = CrimsonAlert) }
                    }
                }
            }
        }
    }
}

@Composable
fun AdminPackagesModule(state: ClubUiState, actions: V2ViewModelActions) {
    var titleEn by remember { mutableStateOf("") }
    var points by remember { mutableStateOf("500") }
    var bonus by remember { mutableStateOf("100") }
    var price by remember { mutableStateOf("Virtual Test Pack") }
    var limited by remember { mutableStateOf(false) }

    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            GlassCard(accentColor = ElectricBlue) {
                Text("Create Virtual Points Package", style = MaterialTheme.typography.titleMedium, color = OneVOneTheme.colors.textPrimary)
                OutlinedTextField(value = titleEn, onValueChange = { titleEn = it }, label = { Text("Package Title") }, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(value = points, onValueChange = { points = it.filter(Char::isDigit) }, label = { Text("Points") }, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = bonus, onValueChange = { bonus = it.filter(Char::isDigit) }, label = { Text("Bonus") }, modifier = Modifier.weight(1f))
                }
                OutlinedTextField(value = price, onValueChange = { price = it }, label = { Text("Label") }, modifier = Modifier.fillMaxWidth())
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Limited Time Offer", color = OneVOneTheme.colors.textSecondary)
                    Switch(checked = limited, onCheckedChange = { limited = it })
                }
                NeonGradientButton(
                    text = "Add Points Package",
                    enabled = titleEn.isNotBlank(),
                    onClick = {
                        actions.upsertPackage(
                            PointPackage(
                                id = "pkg_${UUID.randomUUID().toString().take(6)}",
                                points = points.toIntOrNull() ?: 500, bonusPoints = bonus.toIntOrNull() ?: 0,
                                priceLabelAr = price, priceLabelEn = price, enabled = true,
                                titleAr = titleEn, titleEn = titleEn, isLimitedTime = limited, purchaseLimitPerUser = 10
                            )
                        )
                        titleEn = ""
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
        items(state.packages, key = { it.id }) { pkg ->
            GlassCard {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${pkg.titleEn}: ${pkg.points} + ${pkg.bonusPoints}", color = OneVOneTheme.colors.textPrimary, style = MaterialTheme.typography.titleSmall)
                        Text("Limit: ${pkg.purchaseLimitPerUser}/user • ${if (pkg.isLimitedTime) "LIMITED" else "STANDARD"}", color = OneVOneTheme.colors.mutedText, style = MaterialTheme.typography.labelSmall)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Switch(checked = pkg.enabled, onCheckedChange = { actions.upsertPackage(pkg.copy(enabled = it)) })
                        IconButton(onClick = { actions.deletePackage(pkg.id) }) { Icon(Icons.Default.Delete, contentDescription = "Delete", tint = CrimsonAlert) }
                    }
                }
            }
        }
    }
}

@Composable
fun AdminReferralsModule(state: ClubUiState, actions: V2ViewModelActions) {
    val cfg = state.referralConfig
    var enabled by remember(cfg) { mutableStateOf(cfg.enabled) }
    var referrerReward by remember(cfg) { mutableStateOf(cfg.referrerRewardPoints.toString()) }
    var inviteeReward by remember(cfg) { mutableStateOf(cfg.inviteeWelcomePoints.toString()) }
    var maxRefs by remember(cfg) { mutableStateOf(cfg.maxReferralsPerUser.toString()) }

    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            GlassCard(accentColor = ElectricCyan) {
                Text("Referral Program Configuration", style = MaterialTheme.typography.titleMedium, color = OneVOneTheme.colors.textPrimary)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Referral System Enabled", color = OneVOneTheme.colors.textSecondary)
                    Switch(checked = enabled, onCheckedChange = { enabled = it })
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(value = referrerReward, onValueChange = { referrerReward = it.filter(Char::isDigit) }, label = { Text("Referrer PTS") }, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = inviteeReward, onValueChange = { inviteeReward = it.filter(Char::isDigit) }, label = { Text("Welcome PTS") }, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = maxRefs, onValueChange = { maxRefs = it.filter(Char::isDigit) }, label = { Text("Max/User") }, modifier = Modifier.weight(1f))
                }
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = {
                        actions.updateReferralConfig(
                            cfg.copy(
                                enabled = enabled,
                                referrerRewardPoints = referrerReward.toIntOrNull() ?: 250,
                                inviteeWelcomePoints = inviteeReward.toIntOrNull() ?: 150,
                                maxReferralsPerUser = maxRefs.toIntOrNull() ?: 25
                            )
                        )
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Save Referral Settings") }
            }
        }
        items(state.referralRecords, key = { it.id }) { rec ->
            GlassCard(accentColor = if (rec.status == ReferralStatus.COMPLETED) EmeraldWin else CrimsonAlert) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("${rec.referrerUsername} -> ${rec.referredUsername}", color = OneVOneTheme.colors.textPrimary, style = MaterialTheme.typography.titleSmall)
                    StatusBadge(rec.status.name, if (rec.status == ReferralStatus.COMPLETED) EmeraldWin else CrimsonAlert)
                }
                Text("Code: ${rec.codeUsed} • Referrer +${rec.referrerReward} • Invitee +${rec.inviteeReward}", color = OneVOneTheme.colors.textSecondary, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
fun AdminRewardsModule(state: ClubUiState, actions: V2ViewModelActions) {
    val lang = state.language
    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { Text("Missions & Rewards Distribution", style = MaterialTheme.typography.titleMedium, color = OneVOneTheme.colors.textPrimary) }
        items(state.missions, key = { it.id }) { m ->
            GlassCard {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(if (lang == AppLanguage.AR) m.titleAr else m.titleEn, color = OneVOneTheme.colors.textPrimary, style = MaterialTheme.typography.titleSmall)
                        Text("${m.type.name} • +${SypCurrencyFormatter.formatClubPoints(m.rewardPoints, lang)} • +${m.rewardXp} XP", color = ElectricCyan, style = MaterialTheme.typography.bodySmall)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(onClick = { actions.upsertMission(m.copy(rewardPoints = m.rewardPoints + 50)) }) { Text("+50 PTS") }
                        Switch(checked = m.active, onCheckedChange = { actions.upsertMission(m.copy(active = it)) })
                    }
                }
            }
        }
    }
}

@Composable
fun AdminTransactionsModule(state: ClubUiState) {
    var search by remember { mutableStateOf("") }
    val playerNames = remember(state.allPlayers) { state.allPlayers.associate { it.id to it.username } }
    val filtered = remember(state.transactions, search, playerNames) {
        state.transactions.filter {
            val uname = playerNames[it.userId].orEmpty()
            search.isBlank() ||
                it.txRef.contains(search, true) ||
                it.descriptionEn.contains(search, true) ||
                it.userId.contains(search, true) ||
                uname.contains(search, true)
        }
    }
    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item { OutlinedTextField(value = search, onValueChange = { search = it }, label = { Text("Search TX Ref / @User / Description") }, singleLine = true, modifier = Modifier.fillMaxWidth()) }
        items(filtered, key = { it.id }) { tx ->
            val ownerLabel = playerNames[tx.userId]?.let { "@$it (${tx.userId.take(8)})" } ?: tx.userId
            GlassCard {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${tx.txRef} • $ownerLabel", color = ElectricCyan, style = MaterialTheme.typography.labelMedium)
                        Text(if (state.language == AppLanguage.AR) tx.descriptionAr else tx.descriptionEn, color = OneVOneTheme.colors.textPrimary, style = MaterialTheme.typography.bodySmall)
                        Text("${tx.walletMode} • ${tx.type.name} • ${tx.pointCategory.name} • Before ${tx.balanceBefore} -> After ${tx.balanceAfter}", color = OneVOneTheme.colors.mutedText, style = MaterialTheme.typography.labelSmall)
                    }
                    Text(
                        text = SypCurrencyFormatter.formatSignedClubPoints(tx.amount, state.language),
                        color = if (tx.amount >= 0) EmeraldWin else CrimsonAlert,
                        style = MaterialTheme.typography.titleSmall
                    )
                }
            }
        }
    }
}
