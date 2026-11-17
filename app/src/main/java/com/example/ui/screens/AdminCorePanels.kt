package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.domain.model.AccountStatus
import com.example.domain.model.AdminRole
import com.example.domain.security.AdminPermissionMatrix
import com.example.i18n.AppLanguage
import com.example.i18n.LocalStrings
import com.example.ui.ClubUiState
import com.example.ui.V2ViewModelActions
import com.example.ui.components.GlassCard
import com.example.ui.components.NeonGradientButton
import com.example.ui.components.StatusBadge
import com.example.ui.theme.*

@Composable
fun AdminOverviewModule(state: ClubUiState) {
    val s = LocalStrings.current
    val lang = state.language
    val alertCount = remember(state.securityEvents) {
        state.securityEvents.count { it.severity == "WARN" || it.severity == "CRITICAL" }
    }
    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                AdminKpi("Users", "${state.allPlayers.size}", ElectricBlue, Modifier.weight(1f))
                AdminKpi("Matches", "${state.matchHistory.size}", ElectricPurpleGlow, Modifier.weight(1f))
                AdminKpi("Games", "${state.games.count { it.enabled }}/${state.games.size}", EmeraldWin, Modifier.weight(1f))
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                AdminKpi("Luck Draws", "${state.luckAttempts.size}", AmberGold, Modifier.weight(1f))
                AdminKpi("Referrals", "${state.referralRecords.size}", ElectricCyan, Modifier.weight(1f))
                AdminKpi("Sec Alerts", "$alertCount", if (alertCount > 0) CrimsonAlert else EmeraldWin, Modifier.weight(1f))
            }
        }
        item {
            GlassCard(accentColor = ElectricCyan) {
                Text("Wallet Circulation (${state.currentUser?.username ?: "Active"}): ${state.wallet.currentPoints} PTS", color = PureWhite, style = MaterialTheme.typography.titleSmall)
                Text("Purchased: ${state.wallet.purchasedPoints} • Promo: ${state.wallet.promoPoints} • Competition: ${state.wallet.competitionPoints}", color = SoftSilver, style = MaterialTheme.typography.bodySmall)
                Text("CMS Sections: ${state.cmsSections.count { it.visible }}/${state.cmsSections.size} • Media Assets: ${state.mediaAssets.size}", color = MutedSlate, style = MaterialTheme.typography.labelSmall)
            }
        }
        item { Text(s.txLedgerTitle, style = MaterialTheme.typography.titleMedium, color = PureWhite) }
        items(state.transactions.take(6), key = { it.id }) { tx ->
            GlassCard {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(if (lang == AppLanguage.AR) tx.descriptionAr else tx.descriptionEn, color = PureWhite, style = MaterialTheme.typography.bodyMedium)
                        Text("${tx.txRef} • ${tx.pointCategory.name} • ${tx.status.name}", color = MutedSlate, style = MaterialTheme.typography.labelSmall)
                    }
                    Text("${tx.amount}", color = if (tx.amount >= 0) EmeraldWin else CrimsonAlert, style = MaterialTheme.typography.titleSmall)
                }
            }
        }
    }
}

@Composable
private fun AdminKpi(title: String, value: String, color: Color, modifier: Modifier = Modifier) {
    GlassCard(accentColor = color, modifier = modifier) {
        Text(title, style = MaterialTheme.typography.labelSmall, color = MutedSlate, maxLines = 1)
        Spacer(Modifier.height(4.dp))
        Text(value, style = MaterialTheme.typography.titleLarge, color = color, maxLines = 1)
    }
}

@Composable
fun AdminUsersModule(state: ClubUiState, actions: V2ViewModelActions) {
    var search by remember { mutableStateOf("") }
    val filtered = remember(state.allPlayers, search) {
        state.allPlayers.filter {
            it.username.contains(search, true) || it.email.contains(search, true) || it.referralCode.contains(search, true)
        }
    }
    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            OutlinedTextField(value = search, onValueChange = { search = it }, label = { Text("Search Username / Email / Referral") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        }
        items(filtered, key = { it.id }) { p ->
            val refCount = state.referralRecords.count { it.referrerUserId == p.id }
            GlassCard(accentColor = if (p.accountStatus == AccountStatus.ACTIVE) GlassBorder else CrimsonAlert) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(p.username, color = PureWhite, style = MaterialTheme.typography.titleSmall)
                            if (p.adminRole != AdminRole.NONE) StatusBadge(p.adminRole.name, ElectricCyan)
                        }
                        Text("${p.email.ifBlank { "No email" }} • Code: ${p.referralCode} • Refs: $refCount", color = SoftSilver, style = MaterialTheme.typography.bodySmall)
                        Text("Elo ${p.eloRating} • LVL ${p.level} • W:${p.wins}/L:${p.losses} • ${p.accountStatus.name}", color = MutedSlate, style = MaterialTheme.typography.labelSmall)
                    }
                }
                if (p.id != state.activeAdminSession?.userId) {
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        AccountStatus.entries.forEach { st ->
                            FilterChip(
                                selected = p.accountStatus == st,
                                onClick = { actions.setPlayerStatus(p, st) },
                                label = { Text(st.name.take(4)) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AdminReportsModule(state: ClubUiState, actions: V2ViewModelActions, onClearBackupPreview: () -> Unit) {
    val totalMatchesByGame = remember(state.matchHistory) { state.matchHistory.groupingBy { it.gameId }.eachCount() }
    val luckPayoutTotal = remember(state.luckAttempts) { state.luckAttempts.sumOf { it.prizePoints } }
    val winsCount = remember(state.matchHistory) { state.matchHistory.count { it.won } }

    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            GlassCard(accentColor = ElectricCyan) {
                Text("Platform Economy & Performance Report", style = MaterialTheme.typography.titleMedium, color = PureWhite)
                Spacer(Modifier.height(6.dp))
                Text("Total Matches Recorded: ${state.matchHistory.size} (Player Wins: $winsCount)", color = SoftSilver)
                Text("Total Luck Attempts: ${state.luckAttempts.size} (Total Luck Payouts: $luckPayoutTotal PTS)", color = AmberGold)
                Text("Total Referrals Logged: ${state.referralRecords.size}", color = EmeraldWin)
                Spacer(Modifier.height(10.dp))
                NeonGradientButton(
                    text = "Export Encrypted/JSON Snapshot",
                    icon = Icons.Default.Download,
                    onClick = { actions.exportBackup() },
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "admin_export_backup_btn"
                )
            }
        }
        items(state.games, key = { it.id.code }) { g ->
            val cnt = totalMatchesByGame[g.id] ?: 0
            GlassCard {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(g.titleEn, color = PureWhite, style = MaterialTheme.typography.titleSmall)
                    Text("$cnt matches • Entry ${g.entryFeeDemo} PTS", color = ElectricCyan, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }

    val preview = state.backupExportPreview
    if (!preview.isNullOrBlank()) {
        AlertDialog(
            onDismissRequest = onClearBackupPreview,
            title = { Text("JSON Backup Snapshot") },
            text = { Text(preview, style = MaterialTheme.typography.bodySmall) },
            confirmButton = { Button(onClick = onClearBackupPreview) { Text("OK") } }
        )
    }
}

@Composable
fun AdminSecurityModule(state: ClubUiState, actions: V2ViewModelActions, onRevokeSession: (String) -> Unit) {
    val currentRole = state.activeAdminRole
    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            GlassCard(accentColor = ElectricCyan) {
                Text("Active RBAC Role: ${currentRole.titleEn}", style = MaterialTheme.typography.titleMedium, color = PureWhite)
                Spacer(Modifier.height(6.dp))
                AdminPermissionMatrix.permissionsFor(currentRole).forEach { perm ->
                    Text("✓ ${perm.titleEn}", style = MaterialTheme.typography.bodySmall, color = EmeraldWin)
                }
            }
        }
        if (currentRole == AdminRole.SUPER_ADMIN) {
            item { Text("Operator Role Assignment (Super Admin)", style = MaterialTheme.typography.titleMedium, color = PureWhite) }
            items(state.allPlayers.filter { !it.isBot }, key = { "role_${it.id}" }) { p ->
                GlassCard {
                    Text("${p.username} (${p.email})", color = PureWhite, style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
                        AdminRole.entries.forEach { r ->
                            FilterChip(
                                selected = p.adminRole == r,
                                onClick = { actions.assignRole(p, r) },
                                label = { Text(r.name.take(5), maxLines = 1) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }
        item { Text("Active & Recent Sessions", style = MaterialTheme.typography.titleMedium, color = PureWhite) }
        items(state.allSessions.take(8), key = { it.id }) { ses ->
            GlassCard {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${ses.userId} • ${if (ses.isAdminSession) ses.adminRole.name else "PLAYER"}", color = PureWhite, style = MaterialTheme.typography.titleSmall)
                        Text("${ses.deviceLabel} • ${if (ses.revoked) "REVOKED" else "ACTIVE"}", color = if (ses.revoked) CrimsonAlert else EmeraldWin, style = MaterialTheme.typography.labelSmall)
                    }
                    if (!ses.revoked && ses.id != state.activeAdminSession?.id) {
                        OutlinedButton(onClick = { onRevokeSession(ses.id) }) { Text("Revoke") }
                    }
                }
            }
        }
        item { Text("Security Events Feed", style = MaterialTheme.typography.titleMedium, color = PureWhite) }
        items(state.securityEvents.take(12), key = { it.id }) { ev ->
            GlassCard(accentColor = if (ev.severity == "CRITICAL") CrimsonAlert else AmberGold) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    StatusBadge(ev.eventType, if (ev.severity == "CRITICAL") CrimsonAlert else AmberGold)
                    Text(ev.actorUsername, color = MutedSlate, style = MaterialTheme.typography.labelSmall)
                }
                Spacer(Modifier.height(4.dp))
                Text(if (state.language == AppLanguage.AR) ev.detailsAr else ev.detailsEn, color = SoftSilver, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
fun AdminAuditLogsModule(state: ClubUiState) {
    val lang = state.language
    var query by remember { mutableStateOf("") }
    val filtered = remember(state.auditLogs, query) {
        state.auditLogs.filter {
            query.isBlank() || it.actionEn.contains(query, true) || it.actionAr.contains(query, true) || it.actorName.contains(query, true) || it.targetId.contains(query, true)
        }
    }
    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item { OutlinedTextField(value = query, onValueChange = { query = it }, label = { Text("Filter Audit Logs") }, singleLine = true, modifier = Modifier.fillMaxWidth()) }
        items(filtered, key = { it.id }) { log ->
            GlassCard {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    StatusBadge(log.actorRole.name, ElectricCyan)
                    Text(log.actorName, style = MaterialTheme.typography.labelSmall, color = MutedSlate)
                }
                Spacer(Modifier.height(4.dp))
                Text(if (lang == AppLanguage.AR) log.actionAr else log.actionEn, style = MaterialTheme.typography.bodyMedium, color = PureWhite)
                Text("Target: ${log.targetId}", style = MaterialTheme.typography.labelSmall, color = MutedSlate)
                if (log.beforeSummary.isNotBlank() || log.afterSummary.isNotBlank()) {
                    Text("Before: ${log.beforeSummary} -> After: ${log.afterSummary}", style = MaterialTheme.typography.labelSmall, color = AmberGold)
                }
            }
        }
    }
}
