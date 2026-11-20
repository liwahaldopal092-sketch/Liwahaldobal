package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.domain.model.*
import com.example.i18n.AppLanguage
import com.example.ui.ChatViewModelActions
import com.example.ui.ClubUiState
import com.example.ui.components.*
import com.example.ui.theme.*

@Composable
fun AdminChatManagementModule(
    state: ClubUiState,
    chatActions: ChatViewModelActions
) {
    val isAr = state.language == AppLanguage.AR
    val policy = state.chatPolicy
    val playersById = remember(state.allPlayers) { state.allPlayers.associateBy { it.id } }

    var msgEnabled by remember(policy) { mutableStateOf(policy.messagingEnabled) }
    var imgEnabled by remember(policy) { mutableStateOf(policy.imageSharingEnabled) }
    var fileEnabled by remember(policy) { mutableStateOf(policy.fileAttachmentsEnabled) }
    var voiceEnabled by remember(policy) { mutableStateOf(policy.voiceMessagesEnabled) }
    var maxKbText by remember(policy) { mutableStateOf(policy.maxAttachmentSizeKb.toString()) }
    var rateLimitText by remember(policy) { mutableStateOf(policy.rateLimitMaxPerMinute.toString()) }
    var minLevelText by remember(policy) { mutableStateOf(policy.minPlayerLevelRequired.toString()) }
    var retentionText by remember(policy) { mutableStateOf(policy.messageRetentionDays.toString()) }
    var badWordsCsv by remember(policy) { mutableStateOf(policy.prohibitedWordsCsv) }

    var broadcastTitleAr by remember { mutableStateOf("") }
    var broadcastTitleEn by remember { mutableStateOf("") }
    var broadcastBodyAr by remember { mutableStateOf("") }
    var broadcastBodyEn by remember { mutableStateOf("") }

    var supportReplyTargetId by remember {
        mutableStateOf(
            state.allPlayers.firstOrNull { !it.isBot && it.adminRole == AdminRole.NONE && it.id != OFFICIAL_SUPPORT_USER_ID }?.id.orEmpty()
        )
    }
    var supportReplyText by remember { mutableStateOf("") }

    val pendingReports = remember(state.messageReports) {
        state.messageReports.filter { it.status == MessageReportStatus.PENDING }
    }
    val nonAdminPlayers = remember(state.allPlayers) {
        state.allPlayers.filter { !it.isBot && it.adminRole == AdminRole.NONE && it.id != OFFICIAL_SUPPORT_USER_ID }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("admin_chat_management_module"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Live Messaging Analytics
        item {
            GlassCard(accentColor = ElectricCyan) {
                Text(if (isAr) "إحصائيات نظام الرسائل المباشرة" else "Real-Time Chat & Moderation Metrics", style = MaterialTheme.typography.titleMedium, color = OneVOneTheme.colors.textPrimary)
                Spacer(Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column {
                        Text("${state.totalMessagesCount}", style = MaterialTheme.typography.headlineSmall, color = ElectricCyan)
                        Text(if (isAr) "إجمالي الرسائل" else "Messages", style = MaterialTheme.typography.labelSmall, color = OneVOneTheme.colors.mutedText)
                    }
                    Column {
                        Text("${state.conversations.size}", style = MaterialTheme.typography.headlineSmall, color = EmeraldWin)
                        Text(if (isAr) "المحادثات" else "Threads", style = MaterialTheme.typography.labelSmall, color = OneVOneTheme.colors.mutedText)
                    }
                    Column {
                        Text("${pendingReports.size}", style = MaterialTheme.typography.headlineSmall, color = if (pendingReports.isNotEmpty()) CrimsonAlert else OneVOneTheme.colors.textSecondary)
                        Text(if (isAr) "بلاغات معلقة" else "Pending Reports", style = MaterialTheme.typography.labelSmall, color = OneVOneTheme.colors.mutedText)
                    }
                    Column {
                        Text("${state.blockedUsers.size}", style = MaterialTheme.typography.headlineSmall, color = AmberGold)
                        Text(if (isAr) "حالات حظر" else "Blocks", style = MaterialTheme.typography.labelSmall, color = OneVOneTheme.colors.mutedText)
                    }
                }
            }
        }

        // 2. Global Chat Policy, Attachments, Rate Limits & Retention
        item {
            GlassCard(accentColor = ElectricPurple) {
                Text(if (isAr) "سياسات الدردشة والأمان والمرفقات" else "Chat Policies, Attachments & Anti-Spam", style = MaterialTheme.typography.titleMedium, color = OneVOneTheme.colors.textPrimary)
                Spacer(Modifier.height(8.dp))
                PolicySwitch(if (isAr) "تفعيل نظام الدردشة بالكامل" else "Global Messaging Enabled", msgEnabled) { msgEnabled = it }
                PolicySwitch(if (isAr) "مشاركة الصور" else "Image Sharing Allowed", imgEnabled) { imgEnabled = it }
                PolicySwitch(if (isAr) "إرسال الملفات" else "File Attachments Allowed", fileEnabled) { fileEnabled = it }
                PolicySwitch(if (isAr) "الرسائل الصوتية" else "Voice Messages Allowed", voiceEnabled) { voiceEnabled = it }

                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = maxKbText,
                        onValueChange = { maxKbText = it.filter(Char::isDigit) },
                        label = { Text(if (isAr) "أقصى حجم (KB)" else "Max Size (KB)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = rateLimitText,
                        onValueChange = { rateLimitText = it.filter(Char::isDigit) },
                        label = { Text(if (isAr) "حد/دقيقة" else "Max/Min") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = minLevelText,
                        onValueChange = { minLevelText = it.filter(Char::isDigit) },
                        label = { Text(if (isAr) "أدنى مستوى" else "Min Level") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = retentionText,
                        onValueChange = { retentionText = it.filter(Char::isDigit) },
                        label = { Text(if (isAr) "الاحتفاظ (يوم)" else "Retention (Days)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = badWordsCsv,
                    onValueChange = { badWordsCsv = it },
                    label = { Text(if (isAr) "الكلمات المحظورة (مفصولة بفاصلة)" else "Prohibited Words (comma-separated)") },
                    modifier = Modifier.fillMaxWidth().testTag("admin_chat_badwords_input")
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    NeonGradientButton(
                        text = if (isAr) "حفظ السياسة" else "Save Policy",
                        icon = Icons.Default.Save,
                        onClick = {
                            chatActions.adminUpdateChatPolicy(
                                policy.copy(
                                    messagingEnabled = msgEnabled,
                                    imageSharingEnabled = imgEnabled,
                                    fileAttachmentsEnabled = fileEnabled,
                                    voiceMessagesEnabled = voiceEnabled,
                                    maxAttachmentSizeKb = maxKbText.toIntOrNull()?.coerceIn(64, 20480) ?: 2048,
                                    rateLimitMaxPerMinute = rateLimitText.toIntOrNull()?.coerceIn(1, 200) ?: 20,
                                    minPlayerLevelRequired = minLevelText.toIntOrNull()?.coerceIn(1, 50) ?: 1,
                                    messageRetentionDays = retentionText.toIntOrNull()?.coerceIn(0, 3650) ?: 90,
                                    prohibitedWordsCsv = badWordsCsv
                                )
                            )
                        },
                        modifier = Modifier.weight(1f),
                        testTag = "admin_save_chat_policy_btn"
                    )
                    OutlinedButton(
                        onClick = { chatActions.adminPurgeExpired() },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("admin_purge_expired_btn")
                    ) { Text(if (isAr) "تنظيف المنتهي" else "Purge Expired") }
                }
            }
        }

        // 3. Official Platform Broadcast & Direct Official Support Reply
        item {
            GlassCard(accentColor = AmberGold) {
                Text(if (isAr) "إعلان رسمي عبر 1V1 CLUB SUPPORT" else "Official Broadcast (1V1 CLUB SUPPORT)", style = MaterialTheme.typography.titleMedium, color = AmberGold)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = broadcastTitleEn,
                    onValueChange = { broadcastTitleEn = it },
                    label = { Text(if (isAr) "عنوان الإعلان (EN)" else "Title (EN)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = broadcastTitleAr,
                    onValueChange = { broadcastTitleAr = it },
                    label = { Text(if (isAr) "عنوان الإعلان (AR)" else "Title (AR)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = broadcastBodyEn,
                    onValueChange = { broadcastBodyEn = it },
                    label = { Text(if (isAr) "نص الإعلان (EN)" else "Announcement Body (EN)") },
                    modifier = Modifier.fillMaxWidth().testTag("admin_broadcast_body_input")
                )
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = broadcastBodyAr,
                    onValueChange = { broadcastBodyAr = it },
                    label = { Text(if (isAr) "نص الإعلان (AR)" else "Announcement Body (AR)") },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))
                NeonGradientButton(
                    text = if (isAr) "إرسال للجميع عبر الدعم الرسمي" else "Broadcast to All Players",
                    icon = Icons.Default.Campaign,
                    enabled = broadcastBodyEn.isNotBlank() || broadcastBodyAr.isNotBlank(),
                    onClick = {
                        chatActions.adminBroadcastAnnouncement(broadcastTitleAr, broadcastTitleEn, broadcastBodyAr, broadcastBodyEn)
                        broadcastTitleAr = ""; broadcastTitleEn = ""; broadcastBodyAr = ""; broadcastBodyEn = ""
                    },
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "admin_send_broadcast_btn"
                )
            }
        }

        // 4. Direct Support Reply to Player
        item {
            GlassCard(accentColor = EmeraldWin) {
                Text(if (isAr) "رد مباشر من الدعم الرسمي على لاعب" else "Direct Support Reply to Player", style = MaterialTheme.typography.titleMedium, color = EmeraldWin)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    nonAdminPlayers.take(4).forEach { p ->
                        FilterChip(
                            selected = supportReplyTargetId == p.id,
                            onClick = { supportReplyTargetId = p.id },
                            label = { Text(p.username, maxLines = 1) }
                        )
                    }
                }
                OutlinedTextField(
                    value = supportReplyText,
                    onValueChange = { supportReplyText = it },
                    label = { Text(if (isAr) "رسالة الدعم للاعب المختار..." else "Support reply text...") },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = {
                        if (supportReplyTargetId.isNotBlank() && supportReplyText.isNotBlank()) {
                            chatActions.adminSendSupportReply(supportReplyTargetId, supportReplyText)
                            supportReplyText = ""
                        }
                    },
                    enabled = supportReplyTargetId.isNotBlank() && supportReplyText.isNotBlank(),
                    modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp)
                ) { Text(if (isAr) "إرسال رد رسمي" else "Send Official Reply") }
            }
        }

        // 5. Abuse Report Queue
        item {
            Text(if (isAr) "سجل بلاغات الرسائل والمراقبة (${state.messageReports.size})" else "Reported Messages & Moderation (${state.messageReports.size})", style = MaterialTheme.typography.titleMedium, color = OneVOneTheme.colors.textPrimary)
        }
        items(state.messageReports, key = { it.id }) { rep ->
            val reportedName = playersById[rep.reportedUserId]?.username ?: rep.reportedUserId
            val reporterName = playersById[rep.reporterId]?.username ?: rep.reporterId
            GlassCard(accentColor = if (rep.status == MessageReportStatus.PENDING) CrimsonAlert else OneVOneTheme.colors.glassBorder) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("$reporterName -> $reportedName", style = MaterialTheme.typography.titleSmall, color = OneVOneTheme.colors.textPrimary)
                    StatusBadge(if (isAr) rep.status.titleAr else rep.status.titleEn, if (rep.status == MessageReportStatus.PENDING) CrimsonAlert else EmeraldWin)
                }
                Text("\"${rep.messageExcerpt}\"", style = MaterialTheme.typography.bodySmall, color = OneVOneTheme.colors.textSecondary)
                Text("${if (isAr) "السبب:" else "Reason:"} ${rep.reason}", style = MaterialTheme.typography.labelSmall, color = AmberGold)
                if (rep.status == MessageReportStatus.PENDING) {
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                chatActions.adminReviewReport(rep.id, MessageReportStatus.ACTION_TAKEN, "Deleted + Suspended 24h", deleteMsg = true)
                                chatActions.adminSuspendMessaging(rep.reportedUserId, 24, false, rep.reason)
                            },
                            modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp).testTag("admin_action_report_${rep.id}")
                        ) { Text(if (isAr) "حذف وتعليق 24س" else "Delete + Ban 24h") }
                        OutlinedButton(
                            onClick = {
                                chatActions.adminReviewReport(rep.id, MessageReportStatus.DISMISSED, "Dismissed by moderator", deleteMsg = false)
                            },
                            modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp)
                        ) { Text(if (isAr) "تجاهل" else "Dismiss") }
                    }
                }
            }
        }

        // 6. Player Messaging Privileges (Temporary / Permanent Suspend & Restore)
        item {
            Text(if (isAr) "صلاحيات الدردشة للاعبين" else "Player Chat Privileges", style = MaterialTheme.typography.titleMedium, color = OneVOneTheme.colors.textPrimary)
        }
        items(nonAdminPlayers, key = { it.id }) { p ->
            val chatProfile = state.userChatProfiles.firstOrNull { it.userId == p.id }
            val suspended = chatProfile?.isMessagingSuspended() == true
            GlassCard(accentColor = if (suspended) CrimsonAlert else OneVOneTheme.colors.glassBorder) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(p.username, style = MaterialTheme.typography.titleSmall, color = OneVOneTheme.colors.textPrimary)
                        Text(
                            text = if (suspended) (if (chatProfile?.messagingSuspendedPermanent == true) (if (isAr) "محظور نهائياً" else "Permanently Suspended") else (if (isAr) "معلق مؤقتاً" else "Temporarily Suspended"))
                            else (if (isAr) "نشط للدردشة" else "Active"),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (suspended) CrimsonAlert else EmeraldWin
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (suspended) {
                            FilledTonalButton(
                                onClick = { chatActions.adminRestoreMessaging(p.id) },
                                modifier = Modifier.defaultMinSize(minHeight = 44.dp).testTag("admin_restore_chat_${p.id}")
                            ) { Text(if (isAr) "استعادة" else "Restore") }
                        } else {
                            OutlinedButton(
                                onClick = { chatActions.adminSuspendMessaging(p.id, 24, false, "24h moderation hold") },
                                modifier = Modifier.defaultMinSize(minHeight = 44.dp).testTag("admin_suspend24_chat_${p.id}")
                            ) { Text("24h") }
                            OutlinedButton(
                                onClick = { chatActions.adminSuspendMessaging(p.id, null, true, "Permanent chat ban") },
                                modifier = Modifier.defaultMinSize(minHeight = 44.dp).testTag("admin_ban_perm_chat_${p.id}")
                            ) { Text(if (isAr) "دائم" else "Ban") }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PolicySwitch(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = OneVOneTheme.colors.textPrimary, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
