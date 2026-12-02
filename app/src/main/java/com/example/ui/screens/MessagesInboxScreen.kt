package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.domain.model.*
import com.example.i18n.AppLanguage
import com.example.ui.ChatViewModelActions
import com.example.ui.ClubUiState
import com.example.ui.components.*
import com.example.ui.theme.*
import java.text.SimpleDateFormat
import java.util.*

@Composable
fun MessagesInboxScreen(
    state: ClubUiState,
    chatActions: ChatViewModelActions,
    onOpenConversation: (String) -> Unit,
    onOpenFriends: () -> Unit,
    onOpenNotifications: () -> Unit
) {
    val lang = state.language
    val isAr = lang == AppLanguage.AR
    val currentUserId = state.currentUser?.id.orEmpty()
    val playersById = remember(state.allPlayers) { state.allPlayers.associateBy { it.id } }
    val profilesById = remember(state.userChatProfiles) { state.userChatProfiles.associateBy { it.userId } }
    val mediaById = remember(state.mediaAssets) { state.mediaAssets.associateBy { it.id } }

    var searchQuery by remember { mutableStateOf("") }
    var showNewChatDialog by remember { mutableStateOf(false) }

    val pendingFriendsCount = remember(state.friendships, currentUserId) {
        state.friendships.count { it.addresseeId == currentUserId && it.status == FriendshipStatus.PENDING }
    }
    val unreadNotifsCount = remember(state.socialNotifications, currentUserId) {
        state.socialNotifications.count { it.targetUserId == currentUserId && !it.isRead }
    }

    val visibleConversations = remember(state.conversations, currentUserId, searchQuery, playersById) {
        state.conversations
            .filter { conv ->
                (conv.participantA == currentUserId || conv.participantB == currentUserId) &&
                    !conv.isDeletedFor(currentUserId)
            }
            .filter { conv ->
                val q = searchQuery.trim().lowercase()
                if (q.isBlank()) true
                else {
                    val otherId = conv.otherParticipantId(currentUserId)
                    val other = playersById[otherId]
                    val name = (other?.username ?: conv.titleEn).lowercase()
                    val preview = conv.lastMessagePreview.lowercase()
                    name.contains(q) || preview.contains(q) || otherId.lowercase().contains(q)
                }
            }
            .sortedWith(
                compareByDescending<Conversation> { it.isPinnedFor(currentUserId) }
                    .thenByDescending { it.type == ConversationType.OFFICIAL_SUPPORT }
                    .thenByDescending { it.lastMessageAt }
            )
    }

    ChatCalmBackground {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("messages_inbox_screen"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
        // Header + Quick Social Actions
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isAr) "مركز الرسائل والمجتمع" else "Messages & Social Hub",
                        style = MaterialTheme.typography.headlineSmall,
                        color = OneVOneTheme.colors.textPrimary
                    )
                    Text(
                        text = if (isAr)
                            "تحديات مباشرة • قناة الدعم الرسمية • محادثات فورية متزامنة سحابياً"
                        else
                            "Direct duels • Verified Support • Cloud-synced real-time messaging",
                        style = MaterialTheme.typography.labelSmall,
                        color = OneVOneTheme.colors.mutedText
                    )
                }
                NeonGradientButton(
                    text = if (isAr) "محادثة جديدة" else "New Chat",
                    icon = Icons.Default.AddComment,
                    onClick = { showNewChatDialog = true },
                    testTag = "start_new_chat_btn"
                )
            }
        }

        // Quick Friends & Notifications/Privacy Pills
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    onClick = onOpenFriends,
                    color = OneVOneTheme.colors.blue.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, OneVOneTheme.colors.blue.copy(alpha = 0.5f)),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp).testTag("open_friends_btn")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.People, contentDescription = null, tint = OneVOneTheme.colors.blue, modifier = Modifier.size(20.dp))
                            Text(if (isAr) "الأصدقاء" else "Friends", style = MaterialTheme.typography.labelLarge, color = OneVOneTheme.colors.textPrimary)
                        }
                        if (pendingFriendsCount > 0) {
                            StatusBadge("$pendingFriendsCount", OneVOneTheme.colors.gold)
                        }
                    }
                }

                Surface(
                    onClick = onOpenNotifications,
                    color = OneVOneTheme.colors.purple.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, OneVOneTheme.colors.purple.copy(alpha = 0.5f)),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp).testTag("open_notifications_btn")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.NotificationsActive, contentDescription = null, tint = OneVOneTheme.colors.purple, modifier = Modifier.size(20.dp))
                            Text(if (isAr) "التنبيهات" else "Alerts", style = MaterialTheme.typography.labelLarge, color = OneVOneTheme.colors.textPrimary)
                        }
                        if (unreadNotifsCount > 0) {
                            StatusBadge("$unreadNotifsCount", OneVOneTheme.colors.alert)
                        }
                    }
                }
            }
        }

        // Conversation Search Field
        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                placeholder = { Text(if (isAr) "ابحث في المحادثات أو اسم اللاعب..." else "Search conversations or player...") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("inbox_search_input")
            )
        }

        if (!state.chatPolicy.messagingEnabled) {
            item {
                GlassCard(accentColor = CrimsonAlert) {
                    Text(
                        text = if (isAr) "نظام المراسلة متوقف مؤقتاً من إدارة المنصة." else "Platform messaging is temporarily paused by Administration.",
                        color = CrimsonAlert,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        }

        if (visibleConversations.isEmpty()) {
            item {
                EmptyStateBox(
                    icon = Icons.Default.ChatBubbleOutline,
                    message = if (isAr) "لا توجد محادثات بعد — ابدأ محادثة جديدة مع أي لاعب!" else "No conversations yet — tap New Chat to message any player!"
                )
            }
        } else {
            items(visibleConversations, key = { it.id }) { conv ->
                val otherId = conv.otherParticipantId(currentUserId)
                val otherPlayer = playersById[otherId]
                val otherProfile = profilesById[otherId]
                val isOfficial = conv.type == ConversationType.OFFICIAL_SUPPORT || otherId == OFFICIAL_SUPPORT_USER_ID
                val unread = conv.unreadCountFor(currentUserId)
                val pinned = conv.isPinnedFor(currentUserId)
                val isOnline = isOfficial || (otherProfile?.isOnline == true)
                val isTyping = conv.isOtherTyping(currentUserId)
                val title = when {
                    isOfficial -> OFFICIAL_SUPPORT_DISPLAY_NAME
                    otherPlayer != null -> "${otherPlayer.username} (${if (isAr) otherPlayer.displayNameAr else otherPlayer.displayNameEn})"
                    else -> otherId
                }

                ConversationRowCard(
                    title = title,
                    avatarTag = if (isOfficial) "1V1" else (otherPlayer?.avatarTag ?: "PL"),
                    avatarPath = mediaById[otherPlayer?.avatarMediaId]?.filePath,
                    preview = if (isTyping) (if (isAr) "يكتب الآن..." else "Typing...") else conv.lastMessagePreview,
                    timestamp = conv.lastMessageAt,
                    unreadCount = unread,
                    isOnline = isOnline,
                    isOfficial = isOfficial,
                    isPinned = pinned,
                    isTyping = isTyping,
                    isAr = isAr,
                    testTag = "conv_item_${conv.id}",
                    onOpen = { onOpenConversation(conv.id) },
                    onTogglePin = { chatActions.togglePinConversation(conv.id) },
                    onDeleteForMe = { chatActions.deleteConversationForMe(conv.id) }
                )
            }
        }
        }
    }

    if (showNewChatDialog) {
        NewConversationPlayerPickerDialog(
            isAr = isAr,
            chatActions = chatActions,
            profilesById = profilesById,
            onDismiss = { showNewChatDialog = false },
            onSelectPlayer = { targetId ->
                showNewChatDialog = false
                chatActions.openDirectChat(targetId) { convId -> onOpenConversation(convId) }
            },
            onAddFriend = { targetId -> chatActions.sendFriendRequest(targetId) }
        )
    }
}

@Composable
private fun ConversationRowCard(
    title: String,
    avatarTag: String,
    avatarPath: String?,
    preview: String,
    timestamp: Long,
    unreadCount: Int,
    isOnline: Boolean,
    isOfficial: Boolean,
    isPinned: Boolean,
    isTyping: Boolean,
    isAr: Boolean,
    testTag: String,
    onOpen: () -> Unit,
    onTogglePin: () -> Unit,
    onDeleteForMe: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val timeText = remember(timestamp) {
        if (timestamp <= 0L) "" else SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(timestamp))
    }

    GlassCard(
        accentColor = when {
            isOfficial -> AmberGold
            unreadCount > 0 -> ElectricCyan
            else -> GlassBorder
        },
        modifier = Modifier.fillMaxWidth().testTag(testTag),
        onClick = onOpen
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(modifier = Modifier.size(48.dp)) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(
                                if (isOfficial) listOf(AmberGold, ElectricPurple)
                                else listOf(ElectricPurple, ElectricCyan)
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    val hasPhoto = LocalMediaAssetImage(
                        filePath = avatarPath,
                        contentDescription = title,
                        modifier = Modifier.fillMaxSize()
                    )
                    if (!hasPhoto) {
                        Text(avatarTag, style = MaterialTheme.typography.titleSmall, color = PureWhite, fontWeight = FontWeight.Bold)
                    }
                }
                Box(
                    modifier = Modifier
                        .size(13.dp)
                        .align(Alignment.BottomEnd)
                        .clip(CircleShape)
                        .background(if (isOnline) EmeraldWin else MutedSlate)
                        .padding(2.dp)
                )
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        color = OneVOneTheme.colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (isOfficial) {
                        Icon(Icons.Default.Verified, contentDescription = "Verified Official", tint = OneVOneTheme.colors.gold, modifier = Modifier.size(16.dp))
                    }
                    if (isPinned) {
                        Icon(Icons.Default.PushPin, contentDescription = "Pinned", tint = OneVOneTheme.colors.cyan, modifier = Modifier.size(14.dp))
                    }
                }
                Text(
                    text = preview.ifBlank { if (isAr) "ابدأ المحادثة الآن..." else "Start chatting..." },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isTyping) OneVOneTheme.colors.win else if (unreadCount > 0) OneVOneTheme.colors.textPrimary else OneVOneTheme.colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(timeText, style = MaterialTheme.typography.labelSmall, color = OneVOneTheme.colors.mutedText)
                    Box {
                        IconButton(onClick = { menuExpanded = true }, modifier = Modifier.size(36.dp)) {
                            Icon(Icons.Default.MoreVert, contentDescription = "Conversation options", tint = OneVOneTheme.colors.textSecondary, modifier = Modifier.size(18.dp))
                        }
                        DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                            DropdownMenuItem(
                                text = { Text(if (isPinned) (if (isAr) "إلغاء التثبيت" else "Unpin") else (if (isAr) "تثبيت المحادثة" else "Pin chat")) },
                                leadingIcon = { Icon(Icons.Default.PushPin, contentDescription = null) },
                                onClick = { menuExpanded = false; onTogglePin() }
                            )
                            DropdownMenuItem(
                                text = { Text(if (isAr) "حذف من صندوقي" else "Delete for me") },
                                leadingIcon = { Icon(Icons.Default.DeleteOutline, contentDescription = null, tint = OneVOneTheme.colors.alert) },
                                onClick = { menuExpanded = false; onDeleteForMe() }
                            )
                        }
                    }
                }
                if (unreadCount > 0) {
                    Surface(
                        color = ElectricCyan,
                        shape = CircleShape
                    ) {
                        Text(
                            text = if (unreadCount > 99) "99+" else "$unreadCount",
                            style = MaterialTheme.typography.labelSmall,
                            color = ObsidianGraphite,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun NewConversationPlayerPickerDialog(
    isAr: Boolean,
    chatActions: ChatViewModelActions,
    profilesById: Map<String, UserChatProfile>,
    onDismiss: () -> Unit,
    onSelectPlayer: (String) -> Unit,
    onAddFriend: (String) -> Unit
) {
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<PlayerAccount>>(emptyList()) }

    LaunchedEffect(query) {
        results = chatActions.searchPlayers(query)
    }

    Dialog(onDismissRequest = onDismiss) {
        GlassCard(accentColor = OneVOneTheme.colors.cyan, modifier = Modifier.fillMaxWidth().heightIn(max = 520.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(if (isAr) "بدء محادثة جديدة" else "Start New Conversation", style = MaterialTheme.typography.titleLarge, color = OneVOneTheme.colors.textPrimary)
                IconButton(onClick = onDismiss, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Default.Close, contentDescription = "Close", tint = OneVOneTheme.colors.textSecondary)
                }
            }
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                label = { Text(if (isAr) "الاسم أو اسم المستخدم أو Player ID" else "Username, Name, or Player ID") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("new_chat_player_search")
            )
            Spacer(Modifier.height(10.dp))
            LazyColumn(
                modifier = Modifier.weight(1f, fill = false).heightIn(max = 330.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(results, key = { it.id }) { player ->
                    val isOfficial = player.id == OFFICIAL_SUPPORT_USER_ID
                    val online = isOfficial || (profilesById[player.id]?.isOnline == true)
                    Surface(
                        color = OneVOneTheme.colors.surfaceBg,
                        border = BorderStroke(1.dp, if (isOfficial) OneVOneTheme.colors.gold.copy(alpha = 0.5f) else OneVOneTheme.colors.glassBorder),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().testTag("player_pick_${player.id}")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f).clickable { onSelectPlayer(player.id) }) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Box(modifier = Modifier.size(9.dp).clip(CircleShape).background(if (online) EmeraldWin else OneVOneTheme.colors.mutedText))
                                    Text(player.username, style = MaterialTheme.typography.titleSmall, color = OneVOneTheme.colors.textPrimary)
                                    if (isOfficial) {
                                        Icon(Icons.Default.Verified, contentDescription = "Verified", tint = OneVOneTheme.colors.gold, modifier = Modifier.size(15.dp))
                                    }
                                }
                                Text(
                                    text = "ID: ${player.id} • Lv.${player.level} • ${player.eloRating} Elo",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = OneVOneTheme.colors.mutedText
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                if (!isOfficial) {
                                    IconButton(
                                        onClick = { onAddFriend(player.id) },
                                        modifier = Modifier.size(44.dp).testTag("pick_add_friend_${player.id}")
                                    ) {
                                        Icon(Icons.Default.PersonAdd, contentDescription = "Add friend", tint = OneVOneTheme.colors.blue)
                                    }
                                }
                                IconButton(
                                    onClick = { onSelectPlayer(player.id) },
                                    modifier = Modifier.size(44.dp).testTag("pick_chat_${player.id}")
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Message", tint = ElectricCyan)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
