package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.economy.CompetitionEconomy
import com.example.domain.economy.SypCurrencyFormatter
import com.example.domain.model.*
import com.example.i18n.AppLanguage
import com.example.i18n.LocalStrings
import com.example.ui.ChatViewModelActions
import com.example.ui.ClubUiState
import com.example.ui.components.*
import com.example.ui.theme.*
import java.text.SimpleDateFormat
import java.util.*

private enum class PlayersFilter(val titleAr: String, val titleEn: String) {
    ALL("الكل", "All"),
    ONLINE("متصل الآن", "Online"),
    FRIENDS("الأصدقاء", "Friends"),
    BOTS("روبوتات AI", "AI Bots")
}

@Composable
fun PlayersDirectoryScreen(
    state: ClubUiState,
    chatActions: ChatViewModelActions,
    onOpenPublicProfile: (String) -> Unit,
    onOpenConversation: (String) -> Unit,
    onChallengePlayer: (PlayerAccount) -> Unit,
    onStartCall: (String, String) -> Unit
) {
    val s = LocalStrings.current
    val lang = state.language
    val isAr = lang == AppLanguage.AR
    val me = state.currentUser?.id.orEmpty()

    var searchQuery by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(PlayersFilter.ALL) }

    val mediaById = remember(state.mediaAssets) { state.mediaAssets.associateBy { it.id } }
    val chatProfilesById = remember(state.userChatProfiles) { state.userChatProfiles.associateBy { it.userId } }
    val acceptedFriendIds = remember(state.friendships, me) {
        state.friendships
            .filter { it.status == FriendshipStatus.ACCEPTED && (it.requesterId == me || it.addresseeId == me) }
            .map { it.otherUserId(me) }
            .toSet()
    }
    val pendingOutgoingIds = remember(state.friendships, me) {
        state.friendships
            .filter { it.status == FriendshipStatus.PENDING && it.requesterId == me }
            .map { it.addresseeId }
            .toSet()
    }

    val humanPlayers = remember(state.allPlayers, me, searchQuery, filter, chatProfilesById, acceptedFriendIds) {
        state.allPlayers
            .filter { !it.isBot && it.id != OFFICIAL_SUPPORT_USER_ID && it.id != me }
            .filter { p ->
                val online = chatProfilesById[p.id]?.isOnline == true
                when (filter) {
                    PlayersFilter.ALL -> true
                    PlayersFilter.ONLINE -> online
                    PlayersFilter.FRIENDS -> p.id in acceptedFriendIds
                    PlayersFilter.BOTS -> false
                }
            }
            .filter { p ->
                searchQuery.isBlank() ||
                    p.username.contains(searchQuery, ignoreCase = true) ||
                    p.displayNameAr.contains(searchQuery, ignoreCase = true) ||
                    p.displayNameEn.contains(searchQuery, ignoreCase = true) ||
                    p.id.contains(searchQuery, ignoreCase = true)
            }
            .sortedWith(
                compareByDescending<PlayerAccount> { chatProfilesById[it.id]?.isOnline == true }
                    .thenByDescending { it.eloRating }
            )
    }

    val botEntries = remember(state.aiBots, searchQuery, filter) {
        if (filter == PlayersFilter.ALL || filter == PlayersFilter.BOTS) {
            state.aiBots.filter { b ->
                b.enabled && (searchQuery.isBlank() ||
                    b.nameAr.contains(searchQuery, ignoreCase = true) ||
                    b.nameEn.contains(searchQuery, ignoreCase = true))
            }
        } else {
            emptyList()
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("players_directory_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            GlassCard(accentColor = ElectricBlue) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isAr) "ساحة اللاعبين والمتصلين" else "Players & Active Competitors",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (isAr)
                                "تصفح اللاعبين المتاحين، أضف أصدقاء، تحدّهم، أو افتح ملفاتهم (يتم تمييز الروبوتات بوضوح)"
                            else
                                "Discover human competitors, challenge 1v1, chat, or inspect stats (AI bots clearly separated)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    StatusBadge(
                        text = "${humanPlayers.count { chatProfilesById[it.id]?.isOnline == true }} ${if (isAr) "متصل" else "ONLINE"}",
                        color = EmeraldWin
                    )
                }
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text(if (isAr) "ابحث باسم اللاعب أو المعرف..." else "Search player username or ID...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("players_search_input")
                )
                Spacer(Modifier.height(10.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(PlayersFilter.entries) { item ->
                        FilterChip(
                            selected = filter == item,
                            onClick = { filter = item },
                            label = { Text(if (isAr) item.titleAr else item.titleEn) },
                            modifier = Modifier.testTag("players_filter_${item.name.lowercase()}")
                        )
                    }
                }
            }
        }

        if (humanPlayers.isNotEmpty()) {
            item {
                Text(
                    text = if (isAr) "اللاعبون الحقيقيون" else "Human Players",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            items(humanPlayers, key = { it.id }) { player ->
                val profile = chatProfilesById[player.id]
                val isOnline = profile?.isOnline == true
                val isFriend = player.id in acceptedFriendIds
                val isPending = player.id in pendingOutgoingIds
                val div = CompetitionEconomy.resolveDivision(player.eloRating, state.economyConfig.divisionThresholds)
                val avatarPath = mediaById[player.avatarMediaId]?.filePath

                GlassCard(
                    accentColor = if (isOnline) EmeraldWin else GlassBorder,
                    onClick = { onOpenPublicProfile(player.id) },
                    modifier = Modifier.testTag("player_card_${player.id}")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(modifier = Modifier.size(46.dp)) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clip(CircleShape)
                                        .background(Brush.linearGradient(listOf(ElectricPurple, ElectricCyan))),
                                    contentAlignment = Alignment.Center
                                ) {
                                    val rendered = LocalMediaAssetImage(
                                        filePath = avatarPath,
                                        contentDescription = player.username,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                    if (!rendered) {
                                        Text(player.avatarTag, style = MaterialTheme.typography.titleSmall, color = PureWhite, fontWeight = FontWeight.Bold)
                                    }
                                }
                                Box(
                                    modifier = Modifier
                                        .size(12.dp)
                                        .clip(CircleShape)
                                        .background(if (isOnline) EmeraldWin else MutedSlate)
                                        .align(Alignment.BottomEnd)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        text = player.username,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    StatusBadge("${s.levelLabel} ${player.level}", ElectricBlue)
                                }
                                Text(
                                    text = "${if (isAr) div.titleAr else div.titleEn} • ${player.eloRating} Elo • ${if (isOnline) (if (isAr) "متصل" else "Online") else (if (isAr) "غير متصل" else "Offline")}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (isOnline) EmeraldWin else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                        }

                        TextButton(
                            onClick = { onOpenPublicProfile(player.id) },
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                        ) {
                            Text(if (isAr) "الملف" else "Profile")
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        OutlinedButton(
                            onClick = { onChallengePlayer(player) },
                            modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp)
                        ) {
                            Icon(Icons.Default.SportsKabaddi, contentDescription = null, modifier = Modifier.size(16.dp), tint = AmberGold)
                            Spacer(Modifier.width(4.dp))
                            Text(if (isAr) "تحدي" else "Duel", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = {
                                chatActions.openDirectChat(player.id) { cid -> onOpenConversation(cid) }
                            },
                            modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp)
                        ) {
                            Icon(Icons.Default.Chat, contentDescription = null, modifier = Modifier.size(16.dp), tint = ElectricCyan)
                            Spacer(Modifier.width(4.dp))
                            Text(if (isAr) "رسالة" else "Chat", maxLines = 1)
                        }
                        if (!isFriend) {
                            OutlinedButton(
                                onClick = { if (!isPending) chatActions.sendFriendRequest(player.id) },
                                enabled = !isPending,
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                            ) {
                                Icon(
                                    if (isPending) Icons.Default.HourglassTop else Icons.Default.PersonAdd,
                                    contentDescription = if (isAr) "إضافة صديق" else "Add Friend",
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        } else {
                            IconButton(
                                onClick = { onStartCall(player.id, player.username) },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(Icons.Default.Call, contentDescription = "Voice Call", tint = EmeraldWin)
                            }
                        }
                    }
                }
            }
        } else if (filter != PlayersFilter.BOTS) {
            item {
                EmptyStateBox(
                    icon = Icons.Default.Group,
                    message = if (isAr) "لا يوجد لاعبون مطابقون للبحث الحالي" else "No human players match your current filter"
                )
            }
        }

        if (botEntries.isNotEmpty()) {
            item {
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.SmartToy, contentDescription = null, tint = AmberGold, modifier = Modifier.size(18.dp))
                    Text(
                        text = if (isAr) "خصوم الذكاء الاصطناعي (مفصولون بوضوح)" else "AI Training Bots (Clearly Separated)",
                        style = MaterialTheme.typography.titleMedium,
                        color = AmberGold
                    )
                }
            }
            items(botEntries, key = { it.id }) { bot ->
                GlassCard(accentColor = AmberGold.copy(alpha = 0.7f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(if (isAr) bot.nameAr else bot.nameEn, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                                StatusBadge(s.aiBotBadge, AmberGold)
                            }
                            Text("${bot.difficulty.name} • ${bot.rating} Elo • ${bot.preferredGame.code}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        StatusBadge(bot.avatarTag, ElectricPurple)
                    }
                }
            }
        }
    }
}

@Composable
fun PlayerPublicProfileScreen(
    playerId: String,
    state: ClubUiState,
    userGameStatsFlow: kotlinx.coroutines.flow.Flow<List<GameStats>>,
    chatActions: ChatViewModelActions,
    onOpenConversation: (String) -> Unit,
    onChallengePlayer: (PlayerAccount) -> Unit,
    onStartCall: (String, String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val s = LocalStrings.current
    val lang = state.language
    val isAr = lang == AppLanguage.AR
    val me = state.currentUser?.id.orEmpty()
    val player = state.allPlayers.firstOrNull { it.id == playerId }

    if (player == null) {
        EsportsScreenBackground {
            Column(modifier = Modifier.fillMaxSize().statusBarsPadding().padding(16.dp).testTag("player_public_profile_screen")) {
                SubScreenTopBar(title = if (isAr) "ملف اللاعب" else "Player Profile", onBack = onBack)
                EmptyStateBox(Icons.Default.PersonOff, if (isAr) "لم يتم العثور على هذا اللاعب" else "Player account not found")
            }
        }
        return
    }

    val isOwnProfile = player.id == me
    val chatProfile = state.userChatProfiles.firstOrNull { it.userId == player.id }
    val isOnline = chatProfile?.isOnline == true
    val division = CompetitionEconomy.resolveDivision(player.eloRating, state.economyConfig.divisionThresholds)
    val avatarPath = state.mediaAssets.firstOrNull { it.id == player.avatarMediaId }?.filePath
    val perGameStats by userGameStatsFlow.collectAsState(initial = emptyList())
    val totalMatches = player.wins + player.losses
    val winRate = if (totalMatches > 0) (player.wins * 100) / totalMatches else 0
    val friendship = state.friendships.firstOrNull {
        (it.requesterId == me && it.addresseeId == player.id) ||
            (it.requesterId == player.id && it.addresseeId == me)
    }

    EsportsScreenBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .testTag("player_public_profile_screen")
        ) {
            SubScreenTopBar(
                title = "@${player.username}",
                subtitle = if (isAr) "بطاقة اللاعب التنافسية" else "Competitive Player Card",
                onBack = onBack
            )

            LazyColumn(
                modifier = Modifier.fillMaxSize().testTag("player_public_profile_list"),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    GlassCard(accentColor = divisionColor(division)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Box(
                                    modifier = Modifier
                                        .size(62.dp)
                                        .clip(CircleShape)
                                        .background(Brush.linearGradient(listOf(ElectricPurple, ElectricCyan))),
                                    contentAlignment = Alignment.Center
                                ) {
                                    val rendered = LocalMediaAssetImage(
                                        filePath = avatarPath,
                                        contentDescription = player.username,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                    if (!rendered) {
                                        Text(player.avatarTag, style = MaterialTheme.typography.titleLarge, color = PureWhite, fontWeight = FontWeight.Bold)
                                    }
                                }
                                Column {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text(
                                            text = (if (isAr) player.displayNameAr else player.displayNameEn).ifBlank { player.username },
                                            style = MaterialTheme.typography.titleLarge,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        if (player.isBot) StatusBadge(s.aiBotBadge, AmberGold)
                                    }
                                    Text("ID: ${player.id} • ${s.levelLabel} ${player.level}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(
                                        text = if (isOnline) (if (isAr) "● متصل الآن" else "● Online Now")
                                        else {
                                            val fmt = SimpleDateFormat("MMM dd, HH:mm", Locale.getDefault())
                                            val ts = chatProfile?.lastSeenAt ?: player.createdAt
                                            if (isAr) "آخر ظهور: ${fmt.format(Date(ts))}" else "Last seen: ${fmt.format(Date(ts))}"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isOnline) EmeraldWin else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            StatusBadge(if (isAr) division.titleAr else division.titleEn, divisionColor(division))
                        }

                        Spacer(Modifier.height(12.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            StatPill(label = "Elo", value = "${player.eloRating}", accent = ElectricCyan)
                            StatPill(label = if (isAr) "الانتصارات" else "Wins", value = "${player.wins}", accent = EmeraldWin)
                            StatPill(label = if (isAr) "الهزائم" else "Losses", value = "${player.losses}", accent = CrimsonAlert)
                            StatPill(label = if (isAr) "نسبة الفوز" else "Win Rate", value = "$winRate%", accent = AmberGold)
                        }

                        if (isOwnProfile) {
                            Spacer(Modifier.height(10.dp))
                            Surface(
                                color = EmeraldWin.copy(alpha = 0.14f),
                                border = BorderStroke(1.dp, EmeraldWin.copy(alpha = 0.5f)),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth().testTag("own_profile_points_banner")
                            ) {
                                Text(
                                    text = "${if (isAr) "رصيدك الخاص" else "Private Wallet Balance"}: ${SypCurrencyFormatter.formatSyp(state.wallet.currentPoints, lang)}",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = EmeraldWin,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        } else {
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = if (isAr) "الرصيد المالي خاص بصاحب الحساب فقط" else "Wallet balance is private to the account owner",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.testTag("public_profile_privacy_note")
                            )
                        }
                    }
                }

                // Social & Combat Actions (for other human players)
                if (!isOwnProfile && !player.isBot) {
                    item {
                        GlassCard(accentColor = ElectricPurple) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                NeonGradientButton(
                                    text = if (isAr) "تحدي 1v1" else "Challenge",
                                    icon = Icons.Default.SportsKabaddi,
                                    onClick = { onChallengePlayer(player) },
                                    modifier = Modifier.weight(1f),
                                    testTag = "public_profile_challenge_btn"
                                )
                                Button(
                                    onClick = { chatActions.openDirectChat(player.id) { cid -> onOpenConversation(cid) } },
                                    modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp).testTag("public_profile_message_btn"),
                                    colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue, contentColor = PureWhite)
                                ) {
                                    Icon(Icons.Default.Chat, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (isAr) "رسالة" else "Message")
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = { onStartCall(player.id, player.username) },
                                    modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp).testTag("public_profile_call_btn")
                                ) {
                                    Icon(Icons.Default.Call, contentDescription = null, tint = EmeraldWin, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (isAr) "مكالمة صوتية" else "Voice Call")
                                }
                                OutlinedButton(
                                    onClick = {
                                        when (friendship?.status) {
                                            FriendshipStatus.ACCEPTED -> chatActions.removeFriend(friendship.id)
                                            FriendshipStatus.PENDING -> if (friendship.addresseeId == me) chatActions.acceptFriendRequest(friendship.id)
                                            else -> chatActions.sendFriendRequest(player.id)
                                        }
                                    },
                                    modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp).testTag("public_profile_friend_btn")
                                ) {
                                    Icon(Icons.Default.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        when (friendship?.status) {
                                            FriendshipStatus.ACCEPTED -> if (isAr) "أصدقاء ✓" else "Friends ✓"
                                            FriendshipStatus.PENDING -> if (friendship.addresseeId == me) (if (isAr) "قبول الصداقة" else "Accept") else (if (isAr) "معلّق" else "Pending")
                                            else -> if (isAr) "إضافة صديق" else "Add Friend"
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                // Per-Game Statistics
                item {
                    GlassCard(accentColor = ElectricCyan) {
                        Text(
                            text = if (isAr) "إحصائيات الألعاب" else "Per-Game Statistics",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(Modifier.height(8.dp))
                        if (perGameStats.isEmpty()) {
                            Text(
                                text = if (isAr) "لا توجد إحصائيات تفصيلية مسجلة بعد لهذا اللاعب." else "No detailed per-game stats recorded yet for this player.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            perGameStats.sortedByDescending { it.matchesPlayed }.forEach { gs ->
                                val title = state.games.firstOrNull { it.id == gs.gameId }?.let {
                                    if (isAr) it.titleAr else it.titleEn
                                } ?: gs.gameId.code
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(title, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                                    Text("${gs.wins}W / ${gs.losses}L (${gs.winRatePercent}%) • HS ${gs.highScore}", style = MaterialTheme.typography.labelMedium, color = ElectricCyan)
                                }
                                HorizontalDivider(color = OneVOneTheme.colors.subtleDivider)
                            }
                        }
                    }
                }

                // Badges & Cosmetics
                item {
                    GlassCard {
                        Text(s.badgesTitle, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                        Spacer(Modifier.height(8.dp))
                        if (player.badges.isEmpty()) {
                            Text(if (isAr) "لا توجد شارات بعد" else "No badges unlocked yet", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        } else {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(player.badges) { badge -> StatusBadge(badge, AmberGold) }
                            }
                        }
                        if (isOwnProfile) {
                            Spacer(Modifier.height(10.dp))
                            Text(s.inventoryTitle, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                            state.upgrades.filter { it.owned }.take(6).forEach { u ->
                                Text(
                                    text = "• ${if (isAr) u.nameAr else u.nameEn} (${if (u.equipped) s.equipped else s.owned})",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (u.equipped) EmeraldWin else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatPill(label: String, value: String, accent: androidx.compose.ui.graphics.Color) {
    Surface(
        color = accent.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
        shape = RoundedCornerShape(10.dp)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(value, style = MaterialTheme.typography.titleSmall, color = accent, fontWeight = FontWeight.Bold)
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
