package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CurrencyExchange
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Preview
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.economy.SypCurrencyFormatter
import com.example.domain.model.AdminRole
import com.example.i18n.AppLanguage
import com.example.ui.ClubUiState
import com.example.ui.V2ViewModelActions
import com.example.ui.components.GlassCard
import com.example.ui.components.NeonGradientButton
import com.example.ui.components.StatusBadge
import com.example.ui.theme.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private fun fmtMigrationDate(ts: Long): String {
    if (ts <= 0L) return "--"
    return SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date(ts))
}

@Composable
fun AdminCurrencyMigrationModule(state: ClubUiState, actions: V2ViewModelActions) {
    val lang = state.language
    val isAr = lang == AppLanguage.AR
    val currentOperator = remember(state.allPlayers, state.activeAdminSession?.userId) {
        state.allPlayers.firstOrNull { it.id == state.activeAdminSession?.userId }
    }
    val isSuperAdmin = state.activeAdminRole == AdminRole.SUPER_ADMIN && currentOperator?.isPrimarySuperAdmin == true
    val alreadyMigrated = state.currencyMigrations.isNotEmpty()

    var rateText by remember { mutableStateOf("10.0") }
    var notes by remember { mutableStateOf("Controlled Syrian Pound (SYP) Transition") }
    var confirmChecked by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("admin_currency_migration_module"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            GlassCard(accentColor = if (alreadyMigrated) EmeraldWin else AmberGold) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.CurrencyExchange, contentDescription = null, tint = AmberGold)
                        Text(
                            text = if (isAr) "نظام تحويل الأرصدة إلى الليرة السورية (ل.س)" else "Controlled Legacy Points -> SYP Migration",
                            style = MaterialTheme.typography.titleMedium,
                            color = OneVOneTheme.colors.textPrimary
                        )
                    }
                    StatusBadge(
                        text = if (alreadyMigrated) (if (isAr) "مُرحّل ومقفل" else "LOCKED") else (if (isAr) "جاهز" else "READY"),
                        color = if (alreadyMigrated) EmeraldWin else ElectricCyan
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = if (isAr)
                        "التحويل يتم مرة واحدة فقط بموافقة المدير الأعلى، ويحفظ الأرصدة السابقة في سجل التدقيق دون أي فقدان أو تكرار. نظام النقاط (XP/Elo) يبقى منفصلاً."
                    else
                        "One-time Super Admin audited migration. Legacy point balances are archived in transaction metadata, duplicate runs are blocked and logged, and XP/Elo remain independent.",
                    style = MaterialTheme.typography.bodySmall,
                    color = OneVOneTheme.colors.textSecondary
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("1.0", "10.0", "25.0", "100.0").forEach { preset ->
                        FilterChip(
                            selected = rateText == preset,
                            onClick = { rateText = preset },
                            label = { Text("×$preset") }
                        )
                    }
                }
                OutlinedTextField(
                    value = rateText,
                    onValueChange = { rateText = it },
                    label = { Text(if (isAr) "معامل التحويل (1 نقطة × قيمة ل.س)" else "Conversion Rate (SYP per legacy point)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("migration_rate_input")
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text(if (isAr) "ملاحظة سجل التدقيق" else "Audit Note") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = { actions.previewCurrencyMigration(rateText.toDoubleOrNull() ?: 10.0) },
                    modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp).testTag("preview_syp_migration_btn")
                ) {
                    Icon(Icons.Default.Preview, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text(if (isAr) "معاينة التحويل قبل الاعتماد" else "Preview Conversion Impact")
                }
                Spacer(Modifier.height(8.dp))
                if (isSuperAdmin) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Checkbox(
                            checked = confirmChecked,
                            onCheckedChange = { confirmChecked = it },
                            modifier = Modifier.testTag("confirm_syp_migration_checkbox")
                        )
                        Text(
                            text = if (isAr) "أؤكد اعتماد التحويل لمرة واحدة والأرشفة الآمنة" else "Confirm one-time audited SYP migration approval",
                            style = MaterialTheme.typography.bodySmall,
                            color = AmberGold
                        )
                    }
                    NeonGradientButton(
                        text = if (alreadyMigrated)
                            (if (isAr) "تم تنفيذ الترحيل مسبقاً (محمي من التكرار)" else "Already Migrated (Duplicate Lock Active)")
                        else
                            (if (isAr) "اعتماد وتنفيذ التحويل إلى ل.س" else "Approve & Execute One-Time SYP Migration"),
                        icon = if (alreadyMigrated) Icons.Default.Lock else Icons.Default.VerifiedUser,
                        enabled = !alreadyMigrated && confirmChecked,
                        onClick = { actions.executeCurrencyMigration(rateText.toDoubleOrNull() ?: 10.0, notes) },
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "execute_syp_migration_btn"
                    )
                } else {
                    Text(
                        text = if (isAr) "يتطلب صلاحية المدير الأعلى الأساسي لتنفيذ الترحيل." else "Primary Super Admin authorization required to execute migration.",
                        color = CrimsonAlert,
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }

        if (state.currencyPreviewRows.isNotEmpty()) {
            item {
                Text(
                    text = if (isAr) "معاينة الحسابات (${state.currencyPreviewRows.size})" else "Conversion Preview (${state.currencyPreviewRows.size} accounts)",
                    style = MaterialTheme.typography.titleMedium,
                    color = ElectricCyan
                )
            }
            items(state.currencyPreviewRows, key = { it.userId }) { row ->
                GlassCard(accentColor = ElectricBlue) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${row.username} (${row.userId})", color = OneVOneTheme.colors.textPrimary, style = MaterialTheme.typography.titleSmall)
                            Text("Legacy: ${row.legacyTotalPoints} PTS (P:${row.legacyPurchased} / Pr:${row.legacyPromo} / C:${row.legacyCompetition})", color = OneVOneTheme.colors.mutedText, style = MaterialTheme.typography.labelSmall)
                        }
                        Text(
                            text = "-> ${SypCurrencyFormatter.formatSyp(row.projectedSypTotal, lang)}",
                            color = EmeraldWin,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        item {
            Text(
                text = if (isAr) "سجل عمليات الترحيل المعتمدة (${state.currencyMigrations.size})" else "Approved Currency Migration History (${state.currencyMigrations.size})",
                style = MaterialTheme.typography.titleMedium,
                color = OneVOneTheme.colors.textPrimary
            )
        }
        items(state.currencyMigrations, key = { it.id }) { mig ->
            GlassCard(accentColor = EmeraldWin) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Rate ×${mig.conversionRate} • ${mig.migratedAccountsCount} accounts", color = OneVOneTheme.colors.textPrimary, style = MaterialTheme.typography.titleSmall)
                    StatusBadge("COMPLETED", EmeraldWin)
                }
                Text("Legacy: ${mig.totalLegacyPoints} -> ${SypCurrencyFormatter.formatSyp(mig.totalConvertedSyp, lang)}", color = ElectricCyan, style = MaterialTheme.typography.bodySmall)
                Text("By ${mig.actorUsername} • ${fmtMigrationDate(mig.executedAt)}", color = OneVOneTheme.colors.mutedText, style = MaterialTheme.typography.labelSmall)
                if (mig.notes.isNotBlank()) Text(mig.notes, color = OneVOneTheme.colors.textSecondary, style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}
