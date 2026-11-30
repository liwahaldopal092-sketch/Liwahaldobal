package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.model.*
import com.example.i18n.AppLanguage
import com.example.ui.ChatViewModelActions
import com.example.ui.ClubUiState
import com.example.ui.components.*
import com.example.ui.theme.*
import java.text.SimpleDateFormat
import java.util.*

@Composable
fun FriendsScreen(
    state: ClubUiState,
    chatActions: ChatViewModelActions,
    onOpenConversation: (String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val isAr = state.language == AppLanguage.AR
    val me = state.currentUser?.id.orEmpty()
    val playersById = remember(state.allPlayers) { state.allPlayers.associateBy { it.id } }
    val profilesById = remember(state.userChatProfiles) { state.userChatProfiles.associateBy { it.userId } }

    var selectedTab by remember { mutableIntStateOf(0) } // 0: Friends, 1: Online, 2: Requests, 3: Find & Blocked
    var searchQuery by remember { mutableStateOf("") }
    var searchResults by remember { mutableStateOf<List<PlayerAccount>>(emptyList()) }

    LaunchedEffect(searchQuery, selectedTab) {
        if (selectedTab == 3) {
            searchResults = chatActions.searchPlayers(searchQuery)
                .filter { it.id != OFFICIAL_SUPPORT_USER_ID }
        }
    }

    val acceptedFriends = remember(state.friendships, me) {
        state.friendships.filter {
            it.status == FriendshipStatus.ACCEPTED && (it.requesterId == me || it.addresseeId == me)
        }
    }
    val onlineFriends = remember(acceptedFriends, profilesById, me) {
        acceptedFriends.filter { fr ->
            val otherId = fr.otherUserId(me)
            profilesById[otherId]?.isOnline == true
        }
    }
    val incomingRequests = remember(state.friendships, me) {
        state.friendships.filter { it.addresseeId == me && it.status == FriendshipStatus.PENDING }
    }
    val sentRequests = remember(state.friendships, me) {
        state.friendships.filter { it.requesterId == me && it.status == FriendshipStatus.PENDING }
    }
    val myBlocked = remember(state.blockedUsers, me) {
        state.blockedUsers.filter { it.blockerId == me }
    }

    EsportsScreenBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .testTag("friends_screen")
        ) {
            SubScreenTopBar(
                title = if (isAr) "الأصدقاء واللاعبون" else "Friends & Squad",
                subtitle = if (isAr) "${acceptedFriends.size} صديق • ${onlineFriends.size} متصل الآن" else "${acceptedFriends.size} Friends • ${onlineFriends.size} Online",
                onBack = onBack
            )

            TabRow(
                selectedTabIndex = selectedTab,
                containerColor = OneVOneTheme.colors.surfaceBg,
                contentColor = OneVOneTheme.colors.textPrimary
            ) {
                val tabs = if (isAr) {
                    listOf("الأصدقاء (${acceptedFriends.size})", "متصل (${onlineFriends.size})", "الطلبات (${incomingRequests.size + sentRequests.size})", "بحث / حظر")
                } else {
                    listOf("All (${acceptedFriends.size})", "Online (${onlineFriends.size})", "Requests (${incomingRequests.size + sentRequests.size})", "Find / Block")
                }
                tabs.forEachIndexed { idx, label ->
                    Tab(
                        selected = selectedTab == idx,
                        onClick = { selectedTab = idx },
                        text = { Text(label, maxLines = 1, style = MaterialTheme.typography.labelSmall) },
                        modifier = Modifier.testTag("friends_tab_$idx")
                    )
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                when (selectedTab) {
                    0, 1 -> {
                        val list = if (selectedTab == 0) acceptedFriends else onlineFriends
                        if (list.isEmpty()) {
                            item {
                                EmptyStateBox(
                                    icon = Icons.Default.PeopleOutline,
                                    message = if (selectedTab == 1)
                                        (if (isAr) "لا يوجد أصدقاء متصلون حالياً" else "No friends currently online")
                                    else
                                        (if (isAr) "قائمة الأصدقاء فارغة — أضف لاعبين من تبويب البحث!" else "No friends yet — add players from the Find tab!")
                                )
                            }
                        } else {
                            items(list, key = { it.id }) { fr ->
                                val otherId = fr.otherUserId(me)
                                val other = playersById[otherId]
                                val online = profilesById[otherId]?.isOnline == true
                                GlassCard(accentColor = if (online) EmeraldWin else OneVOneTheme.colors.glassBorder) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Box(
                                                modifier = Modifier.size(12.dp).clip(CircleShape).background(if (online) EmeraldWin else OneVOneTheme.colors.mutedText)
                                            )
                                            Column {
                                                Text(other?.username ?: otherId, style = MaterialTheme.typography.titleSmall, color = OneVOneTheme.colors.textPrimary)
                                                Text(
                                                    text = "Lv.${other?.level ?: 1} • ${other?.eloRating ?: 1200} Elo • ${if (online) (if (isAr) "متصل" else "Online") else (if (isAr) "غير متصل" else "Offline")}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = if (online) EmeraldWin else OneVOneTheme.colors.mutedText
                                                )
                                            }
                                        }
                                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            IconButton(
                                                onClick = {
                                                    chatActions.openDirectChat(otherId) { convId -> onOpenConversation(convId) }
                                                },
                                                modifier = Modifier.size(48.dp).testTag("friend_chat_$otherId")
                                            ) {
                                                Icon(Icons.Default.Chat, contentDescription = "Message Friend", tint = ElectricCyan)
                                            }
                                            IconButton(
                                                onClick = {
                                                    chatActions.openDirectChat(otherId) { convId ->
                                                        chatActions.sendChallengeInvite(convId, GameId.BRAIN_DUEL)
                                                        onOpenConversation(convId)
                                                    }
                                                },
                                                modifier = Modifier.size(48.dp).testTag("friend_challenge_$otherId")
                                            ) {
                                                Icon(Icons.Default.SportsKabaddi, contentDescription = "Challenge Friend", tint = AmberGold)
                                            }
                                            IconButton(
                                                onClick = { chatActions.removeFriend(fr.id) },
                                                modifier = Modifier.size(48.dp).testTag("friend_remove_$otherId")
                                            ) {
                                                Icon(Icons.Default.PersonRemove, contentDescription = "Remove Friend", tint = CrimsonAlert)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    2 -> {
                        if (incomingRequests.isNotEmpty()) {
                            item {
                                Text(if (isAr) "طلبات واردة" else "Incoming Requests", style = MaterialTheme.typography.titleMedium, color = AmberGold)
                            }
                            items(incomingRequests, key = { it.id }) { fr ->
                                val sender = playersById[fr.requesterId]
                                GlassCard(accentColor = AmberGold) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(sender?.username ?: fr.requesterId, style = MaterialTheme.typography.titleSmall, color = OneVOneTheme.colors.textPrimary)
                                            Text("Lv.${sender?.level ?: 1} • ${sender?.eloRating ?: 1200} Elo", style = MaterialTheme.typography.bodySmall, color = OneVOneTheme.colors.textSecondary)
                                        }
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Button(
                                                onClick = { chatActions.acceptFriendRequest(fr.id) },
                                                modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("accept_fr_${fr.id}")
                                            ) { Text(if (isAr) "قبول" else "Accept") }
                                            OutlinedButton(
                                                onClick = { chatActions.rejectFriendRequest(fr.id) },
                                                modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("reject_fr_${fr.id}")
                                            ) { Text(if (isAr) "رفض" else "Reject") }
                                        }
                                    }
                                }
                            }
                        }

                        if (sentRequests.isNotEmpty()) {
                            item {
                                Text(if (isAr) "طلبات مرسلة معلّقة" else "Pending Sent Requests", style = MaterialTheme.typography.titleMedium, color = ElectricBlue)
                            }
                            items(sentRequests, key = { it.id }) { fr ->
                                val target = playersById[fr.addresseeId]
                                GlassCard {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(target?.username ?: fr.addresseeId, style = MaterialTheme.typography.titleSmall, color = OneVOneTheme.colors.textPrimary)
                                            Text(if (isAr) "بانتظار الموافقة" else "Awaiting acceptance", style = MaterialTheme.typography.bodySmall, color = OneVOneTheme.colors.mutedText)
                                        }
                                        OutlinedButton(
                                            onClick = { chatActions.cancelFriendRequest(fr.id) },
                                            modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("cancel_fr_${fr.id}")
                                        ) { Text(if (isAr) "إلغاء" else "Cancel") }
                                    }
                                }
                            }
                        }

                        if (incomingRequests.isEmpty() && sentRequests.isEmpty()) {
                            item {
                                EmptyStateBox(
                                    icon = Icons.Default.MarkEmailRead,
                                    message = if (isAr) "لا توجد طلبات صداقة معلقة" else "No pending friend requests"
                                )
                            }
                        }
                    }

                    else -> {
                        item {
                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                leadingIcon = { Icon(Icons.Default.PersonSearch, contentDescription = null) },
                                label = { Text(if (isAr) "ابحث عن لاعب للإضافة..." else "Find players to add...") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("friends_find_input")
                            )
                        }
                        items(searchResults, key = { it.id }) { player ->
                            val existingRel = state.friendships.firstOrNull {
                                (it.requesterId == me && it.addresseeId == player.id) ||
                                    (it.requesterId == player.id && it.addresseeId == me)
                            }
                            val isBlocked = myBlocked.any { it.blockedId == player.id }
                            GlassCard {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(player.username, style = MaterialTheme.typography.titleSmall, color = OneVOneTheme.colors.textPrimary)
                                        Text("ID: ${player.id} • Lv.${player.level} • ${player.eloRating} Elo", style = MaterialTheme.typography.labelSmall, color = OneVOneTheme.colors.mutedText)
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        if (!isBlocked) {
                                            when (existingRel?.status) {
                                                FriendshipStatus.ACCEPTED -> StatusBadge(if (isAr) "صديق" else "Friend", EmeraldWin)
                                                FriendshipStatus.PENDING -> StatusBadge(if (isAr) "معلّق" else "Pending", AmberGold)
                                                else -> {
                                                    FilledTonalButton(
                                                        onClick = { chatActions.sendFriendRequest(player.id) },
                                                        modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("send_fr_${player.id}")
                                                    ) {
                                                        Icon(Icons.Default.PersonAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                                                        Spacer(Modifier.width(4.dp))
                                                        Text(if (isAr) "إضافة" else "Add")
                                                    }
                                                }
                                            }
                                            IconButton(
                                                onClick = { chatActions.blockUser(player.id) },
                                                modifier = Modifier.size(48.dp)
                                            ) {
                                                Icon(Icons.Default.Block, contentDescription = "Block", tint = CrimsonAlert)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        if (myBlocked.isNotEmpty()) {
                            item {
                                Spacer(Modifier.height(6.dp))
                                Text(if (isAr) "المستخدمون المحظورون" else "Blocked Players", style = MaterialTheme.typography.titleMedium, color = CrimsonAlert)
                            }
                            items(myBlocked, key = { it.id }) { blk ->
                                val p = playersById[blk.blockedId]
                                GlassCard(accentColor = CrimsonAlert) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(p?.username ?: blk.blockedId, style = MaterialTheme.typography.titleSmall, color = OneVOneTheme.colors.textPrimary)
                                        OutlinedButton(
                                            onClick = { chatActions.unblockUser(blk.blockedId) },
                                            modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("unblock_${blk.blockedId}")
                                        ) { Text(if (isAr) "إلغاء الحظر" else "Unblock") }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun NotificationsAndPrivacyScreen(
    state: ClubUiState,
    chatActions: ChatViewModelActions,
    onOpenConversation: (String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val isAr = state.language == AppLanguage.AR
    val me = state.currentUser?.id.orEmpty()
    val myProfile = remember(state.userChatProfiles, me) {
        state.userChatProfiles.firstOrNull { it.userId == me } ?: UserChatProfile(me)
    }
    val myNotifications = remember(state.socialNotifications, me) {
        state.socialNotifications.filter { it.targetUserId == me }
    }
    var tab by remember { mutableIntStateOf(0) } // 0: Notifications, 1: Privacy & Prefs

    EsportsScreenBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .testTag("notifications_privacy_screen")
        ) {
            SubScreenTopBar(
                title = if (isAr) "الإشعارات وخصوصية الدردشة" else "Alerts & Chat Privacy",
                onBack = onBack,
                trailing = {
                    if (tab == 0 && myNotifications.any { !it.isRead }) {
                        TextButton(
                            onClick = { chatActions.markAllNotificationsRead() },
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("mark_all_notifs_read")
                        ) {
                            Text(if (isAr) "قراءة الكل" else "Read All", color = ElectricCyan)
                        }
                    }
                }
            )

            TabRow(selectedTabIndex = tab, containerColor = OneVOneTheme.colors.surfaceBg, contentColor = OneVOneTheme.colors.textPrimary) {
                Tab(
                    selected = tab == 0,
                    onClick = { tab = 0 },
                    text = { Text(if (isAr) "التنبيهات (${myNotifications.count { !it.isRead }})" else "Notifications (${myNotifications.count { !it.isRead }})") },
                    modifier = Modifier.testTag("alerts_tab_feed")
                )
                Tab(
                    selected = tab == 1,
                    onClick = { tab = 1 },
                    text = { Text(if (isAr) "الخصوصية والإعدادات" else "Privacy & Settings") },
                    modifier = Modifier.testTag("alerts_tab_privacy")
                )
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (tab == 0) {
                    if (myNotifications.isEmpty()) {
                        item {
                            EmptyStateBox(
                                icon = Icons.Default.NotificationsOff,
                                message = if (isAr) "لا توجد إشعارات جديدة" else "No notifications yet"
                            )
                        }
                    } else {
                        items(myNotifications, key = { it.id }) { n ->
                            val accent = when (n.category) {
                                NotificationCategory.GAME_CHALLENGE, NotificationCategory.ROOM_INVITE -> AmberGold
                                NotificationCategory.OFFICIAL_ANNOUNCEMENT -> ElectricCyan
                                NotificationCategory.FRIEND_REQUEST, NotificationCategory.FRIEND_ACCEPTED -> EmeraldWin
                                NotificationCategory.NEW_MESSAGE -> ElectricPurple
                                NotificationCategory.WALLET_UPDATE -> EmeraldWin
                                NotificationCategory.MATCH_SETTLEMENT -> AmberGold
                            }
                            val timeStr = remember(n.createdAt) {
                                SimpleDateFormat("MMM dd HH:mm", Locale.getDefault()).format(Date(n.createdAt))
                            }
                            GlassCard(
                                accentColor = if (n.isRead) OneVOneTheme.colors.glassBorder else accent,
                                onClick = {
                                    chatActions.markNotificationRead(n.id)
                                    if (n.referenceId.startsWith("conv_")) onOpenConversation(n.referenceId)
                                }
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    StatusBadge(if (isAr) n.category.titleAr else n.category.titleEn, accent)
                                    Text(timeStr, style = MaterialTheme.typography.labelSmall, color = OneVOneTheme.colors.mutedText)
                                }
                                Spacer(Modifier.height(6.dp))
                                Text(if (isAr) n.titleAr else n.titleEn, style = MaterialTheme.typography.titleSmall, color = OneVOneTheme.colors.textPrimary, fontWeight = FontWeight.Bold)
                                Text(if (isAr) n.bodyAr else n.bodyEn, style = MaterialTheme.typography.bodySmall, color = OneVOneTheme.colors.textSecondary)
                            }
                        }
                    }
                } else {
                    // Messaging Privacy Rules
                    item {
                        GlassCard(accentColor = ElectricCyan) {
                            Text(if (isAr) "من يمكنه مراسلتي؟" else "Who can send me direct messages?", style = MaterialTheme.typography.titleMedium, color = OneVOneTheme.colors.textPrimary)
                            Spacer(Modifier.height(10.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                MessagePrivacyLevel.entries.forEach { level ->
                                    val selected = myProfile.privacyLevel == level
                                    Surface(
                                        onClick = { chatActions.updatePrivacyLevel(level) },
                                        color = if (selected) ElectricCyan.copy(alpha = 0.16f) else OneVOneTheme.colors.surfaceBg,
                                        border = BorderStroke(1.dp, if (selected) ElectricCyan else OneVOneTheme.colors.glassBorder),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp).testTag("privacy_opt_${level.name}")
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(if (isAr) level.titleAr else level.titleEn, color = OneVOneTheme.colors.textPrimary, style = MaterialTheme.typography.titleSmall)
                                            RadioButton(selected = selected, onClick = { chatActions.updatePrivacyLevel(level) })
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Notification Preferences Toggles
                    item {
                        val prefs = myProfile.notificationPrefs
                        GlassCard(accentColor = ElectricPurple) {
                            Text(if (isAr) "تفضيلات الإشعارات الفورية" else "Notification Preferences", style = MaterialTheme.typography.titleMedium, color = OneVOneTheme.colors.textPrimary)
                            Spacer(Modifier.height(8.dp))
                            PrefToggleRow(if (isAr) "رسائل جديدة" else "New Messages", prefs.newMessages) {
                                chatActions.updateNotificationPrefs(prefs.copy(newMessages = it))
                            }
                            PrefToggleRow(if (isAr) "طلبات الصداقة" else "Friend Requests", prefs.friendRequests) {
                                chatActions.updateNotificationPrefs(prefs.copy(friendRequests = it))
                            }
                            PrefToggleRow(if (isAr) "قبول الصداقة" else "Friend Accepted", prefs.friendAccepted) {
                                chatActions.updateNotificationPrefs(prefs.copy(friendAccepted = it))
                            }
                            PrefToggleRow(if (isAr) "تحديات 1 ضد 1" else "1v1 Game Challenges", prefs.gameChallenges) {
                                chatActions.updateNotificationPrefs(prefs.copy(gameChallenges = it))
                            }
                            PrefToggleRow(if (isAr) "دعوات الغرف" else "Room Invitations", prefs.roomInvitations) {
                                chatActions.updateNotificationPrefs(prefs.copy(roomInvitations = it))
                            }
                            PrefToggleRow(if (isAr) "الإعلانات الرسمية" else "Official Announcements", prefs.officialAnnouncements) {
                                chatActions.updateNotificationPrefs(prefs.copy(officialAnnouncements = it))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PrefToggleRow(label: String, checked: Boolean, onToggle: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = OneVOneTheme.colors.textPrimary, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onToggle)
    }
}
