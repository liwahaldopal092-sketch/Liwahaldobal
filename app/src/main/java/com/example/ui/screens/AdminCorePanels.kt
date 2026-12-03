package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.domain.economy.SypCurrencyFormatter
import com.example.domain.model.AccountStatus
import com.example.domain.model.AdminRole
import com.example.domain.model.OFFICIAL_SUPPORT_USER_ID
import com.example.domain.model.PlayerAccount
import com.example.domain.security.AdminPermissionMatrix
import com.example.i18n.AppLanguage
import com.example.i18n.LocalStrings
import com.example.ui.ClubUiState
import com.example.ui.V2ViewModelActions
import com.example.ui.components.GlassCard
import com.example.ui.components.NeonGradientButton
import com.example.ui.components.StatusBadge
import com.example.ui.theme.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private fun formatAdminTimestamp(ts: Long): String {
    if (ts <= 0L) return "--"
    return SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date(ts))
}

@Composable
fun AdminOverviewModule(
    state: ClubUiState,
    visibleModules: List<AdminModule> = emptyList(),
    onSelectModule: (AdminModule) -> Unit = {}
) {
    val s = LocalStrings.current
    val lang = state.language
    val isAr = lang == AppLanguage.AR
    val alertCount = remember(state.securityEvents) {
        state.securityEvents.count { it.severity == "WARN" || it.severity == "CRITICAL" }
    }
    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                AdminKpi(if (isAr) "المستخدمون" else "Users", "${state.allPlayers.size}", ElectricBlue, Modifier.weight(1f))
                AdminKpi(if (isAr) "المباريات" else "Matches", "${state.matchHistory.size}", ElectricPurpleGlow, Modifier.weight(1f))
                AdminKpi(if (isAr) "الألعاب" else "Games", "${state.games.count { it.enabled }}/${state.games.size}", EmeraldWin, Modifier.weight(1f))
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                AdminKpi(if (isAr) "الحظ" else "Luck Draws", "${state.luckAttempts.size}", AmberGold, Modifier.weight(1f))
                AdminKpi(if (isAr) "الإحالات" else "Referrals", "${state.referralRecords.size}", ElectricCyan, Modifier.weight(1f))
                AdminKpi(if (isAr) "تنبيهات" else "Sec Alerts", "$alertCount", if (alertCount > 0) CrimsonAlert else EmeraldWin, Modifier.weight(1f))
            }
        }
        if (visibleModules.size > 1) {
            item {
                GlassCard(accentColor = ElectricPurple) {
                    Text(
                        text = if (isAr) "الأقسام الإدارية المصرح بها (${visibleModules.size})" else "Authorized Admin Sections (${visibleModules.size})",
                        style = MaterialTheme.typography.titleSmall,
                        color = OneVOneTheme.colors.textPrimary
                    )
                    Spacer(Modifier.height(8.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(visibleModules.filter { it != AdminModule.OVERVIEW }, key = { "ov_${it.id}" }) { mod ->
                            FilledTonalButton(
                                onClick = { onSelectModule(mod) },
                                modifier = Modifier.defaultMinSize(minHeight = 44.dp).testTag("overview_jump_${mod.id}")
                            ) {
                                Icon(mod.icon, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (isAr) mod.titleAr else mod.titleEn, maxLines = 1)
                            }
                        }
                    }
                }
            }
        }
        item {
            GlassCard(accentColor = ElectricCyan) {
                Text("Sandbox Wallet Circulation (${state.currentUser?.username ?: "Active"}): ${SypCurrencyFormatter.formatClubPoints(state.wallet.currentPoints, lang)}", color = OneVOneTheme.colors.textPrimary, style = MaterialTheme.typography.titleSmall)
                Text("Purchased: ${SypCurrencyFormatter.formatClubPoints(state.wallet.purchasedPoints, lang)} • Promo: ${SypCurrencyFormatter.formatClubPoints(state.wallet.promoPoints, lang)} • Competition: ${SypCurrencyFormatter.formatClubPoints(state.wallet.competitionPoints, lang)}", color = OneVOneTheme.colors.textSecondary, style = MaterialTheme.typography.bodySmall)
                Text("CMS Sections: ${state.cmsSections.count { it.visible }}/${state.cmsSections.size} • Media Assets: ${state.mediaAssets.size} • Chat Threads: ${state.conversations.size}", color = OneVOneTheme.colors.mutedText, style = MaterialTheme.typography.labelSmall)
            }
        }
        item { Text(s.txLedgerTitle, style = MaterialTheme.typography.titleMedium, color = OneVOneTheme.colors.textPrimary) }
        items(state.transactions.take(6), key = { it.id }) { tx ->
            GlassCard {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(if (isAr) tx.descriptionAr else tx.descriptionEn, color = OneVOneTheme.colors.textPrimary, style = MaterialTheme.typography.bodyMedium)
                        Text("${tx.txRef} • ${tx.walletMode} • ${tx.pointCategory.name} • ${tx.status.name}", color = OneVOneTheme.colors.mutedText, style = MaterialTheme.typography.labelSmall)
                    }
                    Text(SypCurrencyFormatter.formatSignedClubPoints(tx.amount, lang), color = if (tx.amount >= 0) EmeraldWin else CrimsonAlert, style = MaterialTheme.typography.titleSmall)
                }
            }
        }
    }
}

@Composable
private fun AdminKpi(title: String, value: String, color: Color, modifier: Modifier = Modifier) {
    GlassCard(accentColor = color, modifier = modifier) {
        Text(title, style = MaterialTheme.typography.labelSmall, color = OneVOneTheme.colors.mutedText, maxLines = 1)
        Spacer(Modifier.height(4.dp))
        Text(value, style = MaterialTheme.typography.titleLarge, color = color, maxLines = 1)
    }
}

@Composable
fun AdminUsersModule(
    state: ClubUiState,
    actions: V2ViewModelActions,
    onLoadUsersPage: (Boolean) -> Unit = {}
) {
    val isAr = state.language == AppLanguage.AR
    var search by remember { mutableStateOf("") }

    LaunchedEffect(state.cloudAuthUid) {
        if (!state.cloudAuthUid.isNullOrBlank() && state.adminPagedUsers.isEmpty() && !state.adminUsersLoading) {
            onLoadUsersPage(true)
        }
    }

    val sourcePlayers = remember(state.adminPagedUsers, state.allPlayers) {
        state.adminPagedUsers.ifEmpty { state.allPlayers }
    }
    val filtered = remember(sourcePlayers, search) {
        sourcePlayers.filter {
            it.username.contains(search, true) || it.email.contains(search, true) || it.referralCode.contains(search, true)
        }
    }
    val currentOperator = remember(sourcePlayers, state.allPlayers, state.activeAdminSession?.userId) {
        sourcePlayers.firstOrNull { it.id == state.activeAdminSession?.userId }
            ?: state.allPlayers.firstOrNull { it.id == state.activeAdminSession?.userId }
    }
    val canDelegateRoles = state.activeAdminRole == AdminRole.SUPER_ADMIN &&
        currentOperator?.isPrimarySuperAdmin == true

    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    label = { Text(if (isAr) "بحث باسم المستخدم / البريد / رمز الإحالة" else "Search Username / Email / Referral") },
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("admin_users_search_input")
                )
                OutlinedButton(
                    onClick = { onLoadUsersPage(true) },
                    enabled = !state.adminUsersLoading,
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("admin_users_refresh_btn")
                ) {
                    Text(if (isAr) "تحديث" else "Refresh")
                }
            }
        }
        if (state.adminUsersLoading) {
            item {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }
        }
        if (!state.adminUsersError.isNullOrBlank()) {
            item {
                GlassCard(accentColor = CrimsonAlert) {
                    Text(
                        text = state.adminUsersError,
                        color = CrimsonAlert,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }
        items(filtered, key = { it.id }) { p ->
            val refCount = state.referralRecords.count { it.referrerUserId == p.id }
            val canAlterStatus = !p.isPrimarySuperAdmin &&
                p.adminRole != AdminRole.SUPER_ADMIN &&
                p.id != state.activeAdminSession?.userId &&
                (p.adminRole == AdminRole.NONE || state.activeAdminRole == AdminRole.SUPER_ADMIN)
            val canAssignRole = canDelegateRoles &&
                !p.isPrimarySuperAdmin &&
                p.adminRole != AdminRole.SUPER_ADMIN &&
                p.id != state.activeAdminSession?.userId &&
                !p.isBot &&
                p.id != OFFICIAL_SUPPORT_USER_ID

            GlassCard(accentColor = if (p.accountStatus == AccountStatus.ACTIVE) OneVOneTheme.colors.glassBorder else CrimsonAlert) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(p.username, color = OneVOneTheme.colors.textPrimary, style = MaterialTheme.typography.titleSmall)
                            if (p.adminRole != AdminRole.NONE) StatusBadge(p.adminRole.name, if (p.isPrimarySuperAdmin) AmberGold else ElectricCyan)
                            if (p.isPrimarySuperAdmin) Icon(Icons.Default.Lock, contentDescription = "Protected Owner", tint = AmberGold, modifier = Modifier.size(14.dp))
                        }
                        Text("${p.email.ifBlank { "No email" }} • Code: ${p.referralCode} • Refs: $refCount", color = OneVOneTheme.colors.textSecondary, style = MaterialTheme.typography.bodySmall)
                        Text("Elo ${p.eloRating} • LVL ${p.level} • W:${p.wins}/L:${p.losses} • ${p.accountStatus.name}", color = OneVOneTheme.colors.mutedText, style = MaterialTheme.typography.labelSmall)
                    }
                }
                if (canAlterStatus) {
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
                if (canAssignRole) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = if (isAr) "تعيين الدور الإداري:" else "Assign Admin Role:",
                        style = MaterialTheme.typography.labelSmall,
                        color = ElectricCyan
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        items(listOf(AdminRole.NONE, AdminRole.SUPPORT, AdminRole.MANAGER, AdminRole.ADMIN)) { targetRole ->
                            FilterChip(
                                selected = p.adminRole == targetRole,
                                onClick = {
                                    if (p.adminRole != targetRole) {
                                        actions.assignRole(p, targetRole)
                                    }
                                },
                                label = { Text(if (targetRole == AdminRole.NONE) "PLAYER" else targetRole.name, maxLines = 1) },
                                modifier = Modifier.testTag("assign_role_${p.id}_${targetRole.name}")
                            )
                        }
                    }
                }
            }
        }
        if (state.adminUsersHasMore) {
            item {
                OutlinedButton(
                    onClick = { onLoadUsersPage(false) },
                    enabled = !state.adminUsersLoading,
                    modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp).testTag("admin_users_load_more_btn")
                ) {
                    Text(if (isAr) "تحميل المزيد (50)" else "Load More (50)")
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
                Text("Platform Economy & Performance Report", style = MaterialTheme.typography.titleMedium, color = OneVOneTheme.colors.textPrimary)
                Spacer(Modifier.height(6.dp))
                Text("Total Matches Recorded: ${state.matchHistory.size} (Player Wins: $winsCount)", color = OneVOneTheme.colors.textSecondary)
                Text("Total Luck Attempts: ${state.luckAttempts.size} (Total Luck Payouts: ${SypCurrencyFormatter.formatClubPoints(luckPayoutTotal, state.language)})", color = AmberGold)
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
                    Text(g.titleEn, color = OneVOneTheme.colors.textPrimary, style = MaterialTheme.typography.titleSmall)
                    Text("$cnt matches • Entry ${SypCurrencyFormatter.formatClubPoints(g.entryFeeDemo, state.language)}", color = ElectricCyan, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }

    val preview = state.backupExportPreview
    if (!preview.isNullOrBlank()) {
        AlertDialog(
            onDismissRequest = onClearBackupPreview,
            title = { Text("JSON Backup Snapshot") },
            text = {
                Box(modifier = Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState())) {
                    Text(preview, style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = { Button(onClick = onClearBackupPreview) { Text("OK") } }
        )
    }
}

@Composable
fun AdminSecurityModule(
    state: ClubUiState,
    actions: V2ViewModelActions,
    onRevokeSession: (String) -> Unit
) {
    val isAr = state.language == AppLanguage.AR
    val currentRole = state.activeAdminRole
    val currentOperator: PlayerAccount? = remember(state.allPlayers, state.activeAdminSession?.userId) {
        state.allPlayers.firstOrNull { it.id == state.activeAdminSession?.userId }
    }
    val effectivePerms = remember(currentOperator, currentRole) {
        if (currentOperator != null) AdminPermissionMatrix.effectivePermissions(currentOperator)
        else (AdminPermissionMatrix.permissionsFor(currentRole) - AdminPermissionMatrix.superAdminExclusivePermissions)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("admin_security_module"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            GlassCard(accentColor = ElectricCyan) {
                Text(
                    text = if (isAr) "الدور الإداري النشط: ${currentRole.titleAr}" else "Active RBAC Role: ${currentRole.titleEn}",
                    style = MaterialTheme.typography.titleMedium,
                    color = OneVOneTheme.colors.textPrimary
                )
                Spacer(Modifier.height(6.dp))
                effectivePerms.forEach { perm ->
                    Text("✓ ${if (isAr) perm.titleAr else perm.titleEn}", style = MaterialTheme.typography.bodySmall, color = EmeraldWin)
                }
            }
        }
        if (currentRole == AdminRole.SUPER_ADMIN && currentOperator?.isPrimarySuperAdmin == true) {
            item {
                SuperAdminMasterSection(
                    state = state,
                    currentOperator = currentOperator,
                    actions = actions
                )
            }
        }
        item {
            Text(
                text = if (isAr) "الجلسات النشطة والحديثة" else "Active & Recent Sessions",
                style = MaterialTheme.typography.titleMedium,
                color = OneVOneTheme.colors.textPrimary
            )
        }
        items(state.allSessions.take(10), key = { it.id }) { ses ->
            GlassCard {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${ses.userId} • ${if (ses.isAdminSession) ses.adminRole.name else "PLAYER"}", color = OneVOneTheme.colors.textPrimary, style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = "${ses.deviceLabel} • ${formatAdminTimestamp(ses.createdAt)} • ${if (ses.revoked) "REVOKED" else "ACTIVE"}",
                            color = if (ses.revoked) CrimsonAlert else EmeraldWin,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                    if (!ses.revoked && ses.id != state.activeAdminSession?.id) {
                        OutlinedButton(onClick = { onRevokeSession(ses.id) }) { Text(if (isAr) "إلغاء" else "Revoke") }
                    }
                }
            }
        }
        item {
            Text(
                text = if (isAr) "سجل أحداث الأمان والتحقق" else "Security & Access Events Feed",
                style = MaterialTheme.typography.titleMedium,
                color = OneVOneTheme.colors.textPrimary
            )
        }
        items(state.securityEvents.take(20), key = { it.id }) { ev ->
            val accent = when (ev.severity) {
                "CRITICAL" -> CrimsonAlert
                "WARN" -> AmberGold
                else -> ElectricCyan
            }
            GlassCard(accentColor = accent) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    StatusBadge(ev.eventType, accent)
                    Text("${ev.actorUsername} • ${formatAdminTimestamp(ev.timestamp)}", color = OneVOneTheme.colors.mutedText, style = MaterialTheme.typography.labelSmall)
                }
                Spacer(Modifier.height(4.dp))
                Text(if (isAr) ev.detailsAr else ev.detailsEn, color = OneVOneTheme.colors.textSecondary, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
fun AdminAuditLogsModule(state: ClubUiState) {
    val lang = state.language
    val isAr = lang == AppLanguage.AR
    var query by remember { mutableStateOf("") }
    val filtered = remember(state.auditLogs, query) {
        state.auditLogs.filter {
            query.isBlank() || it.actionEn.contains(query, true) || it.actionAr.contains(query, true) || it.actorName.contains(query, true) || it.targetId.contains(query, true)
        }
    }
    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                label = { Text(if (isAr) "تصفية سجل التدقيق" else "Filter Audit Logs") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }
        items(filtered, key = { it.id }) { log ->
            GlassCard {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    StatusBadge(log.actorRole.name, ElectricCyan)
                    Text("${log.actorName} • ${formatAdminTimestamp(log.timestamp)}", style = MaterialTheme.typography.labelSmall, color = OneVOneTheme.colors.mutedText)
                }
                Spacer(Modifier.height(4.dp))
                Text(if (isAr) log.actionAr else log.actionEn, style = MaterialTheme.typography.bodyMedium, color = OneVOneTheme.colors.textPrimary)
                Text("Target: ${log.targetId}", style = MaterialTheme.typography.labelSmall, color = OneVOneTheme.colors.mutedText)
                if (log.beforeSummary.isNotBlank() || log.afterSummary.isNotBlank()) {
                    Text("Before: ${log.beforeSummary} -> After: ${log.afterSummary}", style = MaterialTheme.typography.labelSmall, color = AmberGold)
                }
            }
        }
    }
}

