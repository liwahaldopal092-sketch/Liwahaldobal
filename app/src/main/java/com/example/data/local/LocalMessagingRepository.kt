package com.example.data.local

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.example.domain.model.*
import com.example.domain.repository.MessagingRepository
import com.example.domain.repository.SendMessageRequest
import com.example.domain.security.AdminPermission
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

class LocalMessagingRepository(
    private val context: Context,
    private val db: OneVOneDatabase,
    private val guard: AdminAuthorizationGuard
) : MessagingRepository {

    private val attachmentsDir = File(context.filesDir, "chat_attachments").apply { mkdirs() }

    override val chatPolicy: Flow<ChatPolicyConfig> =
        db.messagingDao().observeChatPolicy().map { it?.toDomain() ?: ChatPolicyConfig() }

    override val conversations: Flow<List<Conversation>> =
        db.messagingDao().observeConversations().map { it.map(ConversationEntity::toDomain) }

    override val userChatProfiles: Flow<List<UserChatProfile>> =
        db.messagingDao().observeUserChatProfiles().map { it.map(UserChatProfileEntity::toDomain) }

    override val friendships: Flow<List<FriendshipRecord>> =
        db.messagingDao().observeFriendships().map { it.map(FriendshipEntity::toDomain) }

    override val blockedUsers: Flow<List<BlockedUserRecord>> =
        db.messagingDao().observeBlockedUsers().map { it.map(BlockedUserEntity::toDomain) }

    override val notifications: Flow<List<SocialNotification>> =
        db.messagingDao().observeNotifications().map { it.map(SocialNotificationEntity::toDomain) }

    override val messageReports: Flow<List<MessageReport>> =
        db.messagingDao().observeReports().map { it.map(MessageReportEntity::toDomain) }

    override val callHistory: Flow<List<CallRecord>> =
        db.messagingDao().observeAllCallHistory().map { it.map(CallRecordEntity::toDomain) }

    override suspend fun logCallRecord(record: CallRecord): Result<CallRecord> = runCatching {
        db.messagingDao().upsertCallRecord(CallRecordEntity.fromDomain(record))
        record
    }

    override fun observeMessages(conversationId: String): Flow<List<ChatMessage>> =
        db.messagingDao().observeMessagesForConversation(conversationId).map { list ->
            list.map(ChatMessageEntity::toDomain)
        }

    override fun observeAllMessagesStats(): Flow<Int> =
        db.messagingDao().observeTotalMessagesCount()

    override suspend fun ensureOfficialSupportForUser(userId: String): Result<Conversation> = runCatching {
        ensureOfficialSupportEntity()
        if (db.messagingDao().getChatProfile(userId) == null) {
            db.messagingDao().upsertChatProfile(UserChatProfileEntity.fromDomain(UserChatProfile(userId = userId)))
        }
        val convId = ChatSecurityEngine.supportConversationId(userId)
        val existing = db.messagingDao().getConversationById(convId)?.toDomain()
        if (existing != null) return@runCatching existing

        val now = System.currentTimeMillis()
        val welcomeText = "مرحباً بك في 1V1 CLUB SUPPORT الرسمي! هذه القناة مخصصة للدعم الفني، الإعلانات الرسمية، العروض الجديدة، وتنبيهات الفائزين. | Welcome to verified 1V1 CLUB SUPPORT! Ask us anything or receive official platform alerts."
        val conv = Conversation(
            id = convId,
            type = ConversationType.OFFICIAL_SUPPORT,
            participantA = userId,
            participantB = OFFICIAL_SUPPORT_USER_ID,
            titleAr = OFFICIAL_SUPPORT_DISPLAY_NAME,
            titleEn = OFFICIAL_SUPPORT_DISPLAY_NAME,
            lastMessagePreview = "مرحباً بك في 1V1 CLUB SUPPORT الرسمي!",
            lastMessageType = MessageType.OFFICIAL_BROADCAST,
            lastMessageAt = now,
            lastSenderId = OFFICIAL_SUPPORT_USER_ID,
            unreadCountForA = 1,
            unreadCountForB = 0,
            pinnedByA = true,
            isOfficialVerified = true
        )
        db.messagingDao().upsertConversation(ConversationEntity.fromDomain(conv))
        val welcomeMsg = ChatMessage(
            id = "msg_sup_${UUID.randomUUID().toString().take(8)}",
            conversationId = convId,
            senderId = OFFICIAL_SUPPORT_USER_ID,
            senderUsername = OFFICIAL_SUPPORT_DISPLAY_NAME,
            type = MessageType.OFFICIAL_BROADCAST,
            bodyText = welcomeText,
            deliveryStatus = MessageDeliveryStatus.DELIVERED,
            createdAt = now
        )
        db.messagingDao().upsertMessage(ChatMessageEntity.fromDomain(welcomeMsg))
        conv
    }

    private suspend fun ensureOfficialSupportEntity() {
        if (db.playerDao().getPlayerById(OFFICIAL_SUPPORT_USER_ID) == null) {
            db.playerDao().upsert(PlayerEntity.fromDomain(SeedData.officialSupportPlayer()))
        }
        if (db.messagingDao().getChatProfile(OFFICIAL_SUPPORT_USER_ID) == null) {
            db.messagingDao().upsertChatProfile(
                UserChatProfileEntity.fromDomain(UserChatProfile(userId = OFFICIAL_SUPPORT_USER_ID, isOnline = true))
            )
        }
    }

    override suspend fun getOrCreateDirectConversation(viewerId: String, targetUserId: String): Result<Conversation> = runCatching {
        require(viewerId.isNotBlank() && targetUserId.isNotBlank()) { "Participant IDs required" }
        require(viewerId != targetUserId) { "Cannot start a direct chat with yourself" }
        if (targetUserId == OFFICIAL_SUPPORT_USER_ID) {
            return ensureOfficialSupportForUser(viewerId)
        }
        val targetAccount = db.playerDao().getPlayerById(targetUserId)?.toDomain()
            ?: throw IllegalArgumentException("Target player not found")
        if (targetAccount.isBot) throw IllegalArgumentException("Cannot message AI bot accounts")

        val convId = ChatSecurityEngine.directConversationId(viewerId, targetUserId)
        val existing = db.messagingDao().getConversationById(convId)?.toDomain()
        if (existing != null) {
            // Un-hide if viewer had deleted from their inbox previously
            val restored = when (viewerId) {
                existing.participantA -> existing.copy(deletedByA = false)
                existing.participantB -> existing.copy(deletedByB = false)
                else -> existing
            }
            if (restored != existing) db.messagingDao().upsertConversation(ConversationEntity.fromDomain(restored))
            return@runCatching restored
        }

        // Check block & privacy rules before opening new conversation
        val blocked = db.messagingDao().findBlockBetween(viewerId, targetUserId)
        require(blocked == null) { "Communication blocked between these players" }
        val targetProfile = db.messagingDao().getChatProfile(targetUserId)?.toDomain() ?: UserChatProfile(targetUserId)
        when (targetProfile.privacyLevel) {
            MessagePrivacyLevel.NOBODY -> throw IllegalStateException("This player does not accept new messages")
            MessagePrivacyLevel.FRIENDS_ONLY -> {
                val fr = db.messagingDao().findFriendshipBetween(viewerId, targetUserId)?.toDomain()
                if (fr?.status != FriendshipStatus.ACCEPTED) {
                    throw IllegalStateException("This player only accepts messages from friends")
                }
            }
            MessagePrivacyLevel.EVERYONE -> Unit
        }

        val sorted = listOf(viewerId, targetUserId).sorted()
        val conv = Conversation(
            id = convId,
            type = ConversationType.DIRECT,
            participantA = sorted[0],
            participantB = sorted[1],
            lastMessageAt = System.currentTimeMillis()
        )
        db.messagingDao().upsertConversation(ConversationEntity.fromDomain(conv))
        conv
    }

    override suspend fun searchPlayers(query: String, excludeUserId: String): List<PlayerAccount> {
        val q = query.trim().lowercase()
        val all = db.playerDao().getAllOnce().map { it.toDomain() }
            .filter { !it.isBot && it.id != excludeUserId && it.adminRole == AdminRole.NONE }
        if (q.isBlank()) {
            return all.sortedWith(
                compareByDescending<PlayerAccount> { it.id == OFFICIAL_SUPPORT_USER_ID }
                    .thenByDescending { it.lastLoginAt }
                    .thenByDescending { it.eloRating }
                    .thenBy { it.username.lowercase() }
            )
        }
        return all.filter {
            it.username.lowercase().contains(q) ||
                it.displayNameEn.lowercase().contains(q) ||
                it.displayNameAr.lowercase().contains(q) ||
                it.id.lowercase().contains(q)
        }.sortedByDescending { it.eloRating }
    }

    override suspend fun sendMessage(request: SendMessageRequest): Result<ChatMessage> = runCatching {
        val now = System.currentTimeMillis()
        val conv = db.messagingDao().getConversationById(request.conversationId)?.toDomain()
            ?: throw IllegalArgumentException("Conversation not found")
        require(request.senderId == conv.participantA || request.senderId == conv.participantB) {
            "Unauthorized: sender is not a participant of this conversation"
        }

        val sender = db.playerDao().getPlayerById(request.senderId)?.toDomain()
            ?: throw IllegalArgumentException("Sender account not found")
        val policy = db.messagingDao().getChatPolicyOnce()?.toDomain() ?: ChatPolicyConfig()
        val isOfficialActor = request.senderId == OFFICIAL_SUPPORT_USER_ID || sender.adminRole != AdminRole.NONE

        if (!isOfficialActor) {
            if (!policy.messagingEnabled) throw IllegalStateException("Messaging is temporarily disabled by platform administration")
            if (sender.accountStatus != AccountStatus.ACTIVE || sender.isSuspended) {
                throw IllegalStateException("Your account is suspended from messaging")
            }
            if (sender.level < policy.minPlayerLevelRequired) {
                throw IllegalStateException("Messaging requires Level ${policy.minPlayerLevelRequired}+")
            }
            val senderProfile = db.messagingDao().getChatProfile(sender.id)?.toDomain() ?: UserChatProfile(sender.id)
            if (senderProfile.isMessagingSuspended(now)) {
                throw IllegalStateException("Messaging privilege suspended: ${senderProfile.suspendReasonEn.ifBlank { "Policy violation" }}")
            }
            val recipientId = conv.otherParticipantId(sender.id)
            if (recipientId != OFFICIAL_SUPPORT_USER_ID) {
                if (db.messagingDao().findBlockBetween(sender.id, recipientId) != null) {
                    throw IllegalStateException("Cannot send messages because a user block is active")
                }
                val recipientProfile = db.messagingDao().getChatProfile(recipientId)?.toDomain() ?: UserChatProfile(recipientId)
                when (recipientProfile.privacyLevel) {
                    MessagePrivacyLevel.NOBODY -> throw IllegalStateException("Recipient does not accept incoming messages")
                    MessagePrivacyLevel.FRIENDS_ONLY -> {
                        val fr = db.messagingDao().findFriendshipBetween(sender.id, recipientId)?.toDomain()
                        if (fr?.status != FriendshipStatus.ACCEPTED) {
                            throw IllegalStateException("Recipient only accepts messages from accepted friends")
                        }
                    }
                    MessagePrivacyLevel.EVERYONE -> Unit
                }
            }

            // Anti-spam rate limit & flood prevention
            val recentSent = db.messagingDao().getRecentMessagesBySender(sender.id, now - 60_000L)
                .map { it.toDomain() }
            ChatSecurityEngine.checkRateLimitAndFlood(recentSent, request.bodyText, policy, now).getOrThrow()

            // Prohibited words filter
            val badWord = ChatSecurityEngine.findProhibitedWord(request.bodyText, policy)
            if (badWord != null) {
                throw IllegalArgumentException("Message contains prohibited term: '$badWord'")
            }

            // Attachment policy enforcement
            when (request.type) {
                MessageType.IMAGE -> require(policy.imageSharingEnabled) { "Image sharing is currently disabled by Admin" }
                MessageType.FILE -> require(policy.fileAttachmentsEnabled) { "File attachments are currently disabled by Admin" }
                MessageType.VOICE -> require(policy.voiceMessagesEnabled) { "Voice messages are currently disabled by Admin" }
                else -> Unit
            }
        }

        // Persist attachment safely in app-private storage & validate size
        var storedPath = request.attachmentLocalFilePath
        var storedName = request.attachmentDisplayName
        var storedSize = 0L
        if (request.attachmentUri != null) {
            val copied = copyUriToVault(request.attachmentUri, request.type, policy.maxAttachmentSizeKb)
            storedPath = copied.first
            if (storedName.isBlank()) storedName = copied.second
            storedSize = copied.third
        } else if (storedPath.isNotBlank()) {
            val f = File(storedPath)
            if (f.exists()) {
                storedSize = f.length()
                val maxBytes = policy.maxAttachmentSizeKb * 1024L
                require(storedSize <= maxBytes) { "Attachment exceeds ${policy.maxAttachmentSizeKb} KB limit" }
                if (storedName.isBlank()) storedName = f.name
            }
        }

        // Optional shared profile resolution
        var profileSummary = ""
        if (request.type == MessageType.PROFILE_SHARE && request.sharedProfileUserId.isNotBlank()) {
            val sharedAcc = db.playerDao().getPlayerById(request.sharedProfileUserId)?.toDomain()
            if (sharedAcc != null) {
                profileSummary = "${sharedAcc.username} • Lv.${sharedAcc.level} • ${sharedAcc.eloRating} Elo"
            }
        }

        // Optional reply resolution
        var replyPreview = ""
        if (request.replyToMessageId.isNotBlank()) {
            val parentMsg = db.messagingDao().getMessageById(request.replyToMessageId)?.toDomain()
            if (parentMsg != null && parentMsg.conversationId == conv.id) {
                replyPreview = "${parentMsg.senderUsername}: ${parentMsg.bodyText.ifBlank { parentMsg.type.labelEn }.take(42)}"
            }
        }

        if (request.type == MessageType.TEXT) {
            require(request.bodyText.isNotBlank()) { "Message text cannot be empty" }
        }

        val retentionMs = if (policy.messageRetentionDays > 0) policy.messageRetentionDays * 86_400_000L else 0L
        val msg = ChatMessage(
            id = "msg_${UUID.randomUUID().toString().take(10)}",
            conversationId = conv.id,
            senderId = sender.id,
            senderUsername = if (sender.id == OFFICIAL_SUPPORT_USER_ID) OFFICIAL_SUPPORT_DISPLAY_NAME else sender.username,
            type = request.type,
            bodyText = request.bodyText.trim(),
            attachmentPath = storedPath,
            attachmentName = storedName,
            attachmentSizeBytes = storedSize,
            voiceDurationSec = request.voiceDurationSec,
            stickerCode = request.stickerCode,
            sharedProfileUserId = request.sharedProfileUserId,
            sharedProfileSummary = profileSummary,
            gameId = request.gameId,
            roomCode = request.roomCode,
            replyToMessageId = request.replyToMessageId,
            replyToPreview = replyPreview,
            deliveryStatus = MessageDeliveryStatus.DELIVERED,
            createdAt = now,
            expiresAt = if (retentionMs > 0L) now + retentionMs else 0L
        )
        db.messagingDao().upsertMessage(ChatMessageEntity.fromDomain(msg))

        val preview = when (request.type) {
            MessageType.IMAGE -> "📷 ${request.bodyText.ifBlank { "Image" }}"
            MessageType.FILE -> "📎 ${storedName.ifBlank { "File" }}"
            MessageType.VOICE -> "🎤 Voice (${request.voiceDurationSec}s)"
            MessageType.EMOJI_STICKER -> ChatCatalog.builtInStickers.firstOrNull { it.code == request.stickerCode }?.let { "${it.emoji} ${it.labelEn}" } ?: "Sticker"
            MessageType.PROFILE_SHARE -> "🪪 $profileSummary"
            MessageType.CHALLENGE_INVITE -> "⚔️ 1v1 Challenge: ${request.gameId?.name ?: "DUEL"}"
            MessageType.ROOM_LINK -> "🔗 Room #${request.roomCode}"
            MessageType.OFFICIAL_BROADCAST -> "📢 ${request.bodyText.take(40)}"
            MessageType.TEXT -> request.bodyText.take(48)
        }

        val recipientId = conv.otherParticipantId(sender.id)
        val incA = if (recipientId == conv.participantA) conv.unreadCountForA + 1 else conv.unreadCountForA
        val incB = if (recipientId == conv.participantB) conv.unreadCountForB + 1 else conv.unreadCountForB
        val updatedConv = conv.copy(
            lastMessagePreview = preview,
            lastMessageType = request.type,
            lastMessageAt = now,
            lastSenderId = sender.id,
            unreadCountForA = incA,
            unreadCountForB = incB,
            deletedByA = false,
            deletedByB = false,
            typingUserId = if (conv.typingUserId == sender.id) "" else conv.typingUserId
        )
        db.messagingDao().upsertConversation(ConversationEntity.fromDomain(updatedConv))

        // Dispatch notification respecting recipient preferences
        if (recipientId != OFFICIAL_SUPPORT_USER_ID) {
            val category = when (request.type) {
                MessageType.CHALLENGE_INVITE -> NotificationCategory.GAME_CHALLENGE
                MessageType.ROOM_LINK -> NotificationCategory.ROOM_INVITE
                MessageType.OFFICIAL_BROADCAST -> NotificationCategory.OFFICIAL_ANNOUNCEMENT
                else -> NotificationCategory.NEW_MESSAGE
            }
            dispatchNotificationIfAllowed(
                targetUserId = recipientId,
                category = category,
                titleAr = if (sender.id == OFFICIAL_SUPPORT_USER_ID) OFFICIAL_SUPPORT_DISPLAY_NAME else "رسالة من ${sender.username}",
                titleEn = if (sender.id == OFFICIAL_SUPPORT_USER_ID) OFFICIAL_SUPPORT_DISPLAY_NAME else "Message from ${sender.username}",
                bodyAr = preview,
                bodyEn = preview,
                referenceId = conv.id
            )
        }
        msg
    }

    private suspend fun copyUriToVault(uri: Uri, type: MessageType, maxKb: Int): Triple<String, String, Long> =
        withContext(Dispatchers.IO) {
            val resolver = context.contentResolver
            var displayName = "${type.name.lowercase()}_${UUID.randomUUID().toString().take(8)}"
            resolver.query(uri, null, null, null, null)?.use { cursor ->
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0 && cursor.moveToFirst()) {
                    val found = cursor.getString(idx)
                    if (!found.isNullOrBlank()) displayName = found
                }
            }
            val safeName = "${UUID.randomUUID().toString().take(8)}_${displayName.replace(Regex("[^a-zA-Z0-9._-]"), "_")}"
            val outFile = File(attachmentsDir, safeName)
            val maxBytes = maxKb.coerceAtLeast(64) * 1024L
            var copiedBytes = 0L
            resolver.openInputStream(uri)?.use { input ->
                FileOutputStream(outFile).use { output ->
                    val buf = ByteArray(8192)
                    while (true) {
                        val n = input.read(buf)
                        if (n <= 0) break
                        copiedBytes += n
                        if (copiedBytes > maxBytes) {
                            outFile.delete()
                            throw IllegalArgumentException("Attachment exceeds ${maxKb}KB maximum allowed size")
                        }
                        output.write(buf, 0, n)
                    }
                }
            } ?: throw IllegalStateException("Cannot read selected attachment")
            Triple(outFile.absolutePath, displayName, copiedBytes)
        }

    override suspend fun toggleReaction(messageId: String, userId: String, emoji: String): Result<Unit> = runCatching {
        val msg = db.messagingDao().getMessageById(messageId)?.toDomain() ?: throw IllegalArgumentException("Message not found")
        val next = msg.reactions.toMutableMap()
        if (next[userId] == emoji) next.remove(userId) else next[userId] = emoji
        db.messagingDao().upsertMessage(ChatMessageEntity.fromDomain(msg.copy(reactions = next)))
    }

    override suspend fun deleteMessage(messageId: String, requesterId: String, forEveryone: Boolean): Result<Unit> = runCatching {
        val msg = db.messagingDao().getMessageById(messageId)?.toDomain() ?: throw IllegalArgumentException("Message not found")
        val conv = db.messagingDao().getConversationById(msg.conversationId)?.toDomain() ?: throw IllegalArgumentException("Conversation not found")
        require(requesterId == conv.participantA || requesterId == conv.participantB) { "Unauthorized message access" }
        val updated = if (forEveryone && msg.senderId == requesterId) {
            msg.copy(deletedBySender = true, bodyText = "", attachmentPath = "", stickerCode = "")
        } else {
            msg.copy(hiddenForUserIds = msg.hiddenForUserIds + requesterId)
        }
        db.messagingDao().upsertMessage(ChatMessageEntity.fromDomain(updated))
    }

    override suspend fun markConversationRead(conversationId: String, viewerId: String) {
        val conv = db.messagingDao().getConversationById(conversationId)?.toDomain() ?: return
        if (viewerId != conv.participantA && viewerId != conv.participantB) return
        val updatedConv = when (viewerId) {
            conv.participantA -> if (conv.unreadCountForA != 0) conv.copy(unreadCountForA = 0) else conv
            conv.participantB -> if (conv.unreadCountForB != 0) conv.copy(unreadCountForB = 0) else conv
            else -> conv
        }
        if (updatedConv != conv) {
            db.messagingDao().upsertConversation(ConversationEntity.fromDomain(updatedConv))
        }
        val msgs = db.messagingDao().getMessagesForConversationOnce(conversationId).map { it.toDomain() }
        val toMark = msgs.filter { it.senderId != viewerId && it.deliveryStatus != MessageDeliveryStatus.READ }
        if (toMark.isNotEmpty()) {
            db.messagingDao().insertMessages(toMark.map { ChatMessageEntity.fromDomain(it.copy(deliveryStatus = MessageDeliveryStatus.READ)) })
        }
    }

    override suspend fun setTypingState(conversationId: String, userId: String, isTyping: Boolean) {
        val conv = db.messagingDao().getConversationById(conversationId)?.toDomain() ?: return
        if (userId != conv.participantA && userId != conv.participantB) return
        val updated = conv.copy(
            typingUserId = if (isTyping) userId else if (conv.typingUserId == userId) "" else conv.typingUserId,
            typingUpdatedAt = if (isTyping) System.currentTimeMillis() else 0L
        )
        db.messagingDao().upsertConversation(ConversationEntity.fromDomain(updated))
    }

    override suspend fun togglePinConversation(conversationId: String, userId: String): Result<Unit> = runCatching {
        val conv = db.messagingDao().getConversationById(conversationId)?.toDomain() ?: throw IllegalArgumentException("Conversation not found")
        val updated = when (userId) {
            conv.participantA -> conv.copy(pinnedByA = !conv.pinnedByA)
            conv.participantB -> conv.copy(pinnedByB = !conv.pinnedByB)
            else -> throw SecurityException("Not a participant")
        }
        db.messagingDao().upsertConversation(ConversationEntity.fromDomain(updated))
    }

    override suspend fun deleteConversationForUser(conversationId: String, userId: String): Result<Unit> = runCatching {
        val conv = db.messagingDao().getConversationById(conversationId)?.toDomain() ?: throw IllegalArgumentException("Conversation not found")
        val updated = when (userId) {
            conv.participantA -> conv.copy(deletedByA = true, unreadCountForA = 0)
            conv.participantB -> conv.copy(deletedByB = true, unreadCountForB = 0)
            else -> throw SecurityException("Not a participant")
        }
        db.messagingDao().upsertConversation(ConversationEntity.fromDomain(updated))
        val msgs = db.messagingDao().getMessagesForConversationOnce(conversationId).map { it.toDomain() }
        db.messagingDao().insertMessages(msgs.map { ChatMessageEntity.fromDomain(it.copy(hiddenForUserIds = it.hiddenForUserIds + userId)) })
    }

    override suspend fun sendFriendRequest(requesterId: String, addresseeId: String): Result<FriendshipRecord> = runCatching {
        require(requesterId != addresseeId) { "Cannot add yourself as a friend" }
        require(addresseeId != OFFICIAL_SUPPORT_USER_ID) { "Official Support account does not accept friend requests" }
        require(db.messagingDao().findBlockBetween(requesterId, addresseeId) == null) { "User block prevents friend request" }
        val requester = db.playerDao().getPlayerById(requesterId)?.toDomain() ?: throw IllegalArgumentException("Requester not found")
        val existing = db.messagingDao().findFriendshipBetween(requesterId, addresseeId)?.toDomain()
        if (existing != null && existing.status == FriendshipStatus.ACCEPTED) {
            throw IllegalStateException("Already friends")
        }
        if (existing != null && existing.status == FriendshipStatus.PENDING) {
            throw IllegalStateException("Friend request already pending")
        }
        val now = System.currentTimeMillis()
        val rec = FriendshipRecord(
            id = existing?.id ?: "fr_${UUID.randomUUID().toString().take(8)}",
            requesterId = requesterId,
            addresseeId = addresseeId,
            status = FriendshipStatus.PENDING,
            createdAt = now,
            updatedAt = now
        )
        db.messagingDao().upsertFriendship(FriendshipEntity.fromDomain(rec))
        dispatchNotificationIfAllowed(
            targetUserId = addresseeId,
            category = NotificationCategory.FRIEND_REQUEST,
            titleAr = "طلب صداقة جديد",
            titleEn = "New Friend Request",
            bodyAr = "أرسل لك ${requester.username} طلب صداقة",
            bodyEn = "${requester.username} sent you a friend request",
            referenceId = rec.id
        )
        rec
    }

    override suspend fun acceptFriendRequest(friendshipId: String, actingUserId: String): Result<Unit> = runCatching {
        val fr = db.messagingDao().getFriendshipById(friendshipId)?.toDomain() ?: throw IllegalArgumentException("Request not found")
        require(fr.addresseeId == actingUserId && fr.status == FriendshipStatus.PENDING) { "Only recipient can accept pending request" }
        val actor = db.playerDao().getPlayerById(actingUserId)?.toDomain() ?: throw IllegalArgumentException("Player not found")
        val updated = fr.copy(status = FriendshipStatus.ACCEPTED, updatedAt = System.currentTimeMillis())
        db.messagingDao().upsertFriendship(FriendshipEntity.fromDomain(updated))
        dispatchNotificationIfAllowed(
            targetUserId = fr.requesterId,
            category = NotificationCategory.FRIEND_ACCEPTED,
            titleAr = "تم قبول طلب الصداقة",
            titleEn = "Friend Request Accepted",
            bodyAr = "وافق ${actor.username} على طلب صداقتك!",
            bodyEn = "${actor.username} accepted your friend request!",
            referenceId = fr.id
        )
    }

    override suspend fun rejectFriendRequest(friendshipId: String, actingUserId: String): Result<Unit> = runCatching {
        val fr = db.messagingDao().getFriendshipById(friendshipId)?.toDomain() ?: throw IllegalArgumentException("Request not found")
        require(fr.addresseeId == actingUserId) { "Unauthorized" }
        db.messagingDao().upsertFriendship(FriendshipEntity.fromDomain(fr.copy(status = FriendshipStatus.REJECTED, updatedAt = System.currentTimeMillis())))
    }

    override suspend fun cancelFriendRequest(friendshipId: String, actingUserId: String): Result<Unit> = runCatching {
        val fr = db.messagingDao().getFriendshipById(friendshipId)?.toDomain() ?: throw IllegalArgumentException("Request not found")
        require(fr.requesterId == actingUserId && fr.status == FriendshipStatus.PENDING) { "Only sender can cancel pending request" }
        db.messagingDao().deleteFriendshipById(friendshipId)
    }

    override suspend fun removeFriend(friendshipId: String, actingUserId: String): Result<Unit> = runCatching {
        val fr = db.messagingDao().getFriendshipById(friendshipId)?.toDomain() ?: throw IllegalArgumentException("Friendship not found")
        require(fr.requesterId == actingUserId || fr.addresseeId == actingUserId) { "Unauthorized" }
        db.messagingDao().deleteFriendshipById(friendshipId)
    }

    override suspend fun updateOnlineStatus(userId: String, online: Boolean) {
        val existing = db.messagingDao().getChatProfile(userId)?.toDomain() ?: UserChatProfile(userId = userId)
        db.messagingDao().upsertChatProfile(
            UserChatProfileEntity.fromDomain(existing.copy(isOnline = online, lastSeenAt = System.currentTimeMillis()))
        )
    }

    override suspend fun updatePrivacyLevel(userId: String, privacyLevel: MessagePrivacyLevel): Result<Unit> = runCatching {
        val existing = db.messagingDao().getChatProfile(userId)?.toDomain() ?: UserChatProfile(userId = userId)
        db.messagingDao().upsertChatProfile(UserChatProfileEntity.fromDomain(existing.copy(privacyLevel = privacyLevel)))
    }

    override suspend fun updateNotificationPreferences(userId: String, prefs: NotificationPreferences): Result<Unit> = runCatching {
        val existing = db.messagingDao().getChatProfile(userId)?.toDomain() ?: UserChatProfile(userId = userId)
        db.messagingDao().upsertChatProfile(UserChatProfileEntity.fromDomain(existing.copy(notificationPrefs = prefs)))
    }

    override suspend fun blockUser(blockerId: String, targetUserId: String): Result<Unit> = runCatching {
        require(blockerId != targetUserId) { "Cannot block yourself" }
        require(targetUserId != OFFICIAL_SUPPORT_USER_ID) { "Cannot block Official Support" }
        val block = BlockedUserRecord(
            id = "blk_${blockerId}_$targetUserId",
            blockerId = blockerId,
            blockedId = targetUserId,
            createdAt = System.currentTimeMillis()
        )
        db.messagingDao().upsertBlock(BlockedUserEntity.fromDomain(block))
        // Cleanly dissolve friendship if existed
        db.messagingDao().findFriendshipBetween(blockerId, targetUserId)?.let {
            db.messagingDao().deleteFriendshipById(it.id)
        }
    }

    override suspend fun unblockUser(blockerId: String, targetUserId: String): Result<Unit> = runCatching {
        db.messagingDao().removeBlock(blockerId, targetUserId)
    }

    override suspend fun reportMessage(reporterId: String, messageId: String, reason: String): Result<MessageReport> = runCatching {
        val cleanReason = reason.trim()
        require(cleanReason.length >= 3) { "Please describe the report reason" }
        val msg = db.messagingDao().getMessageById(messageId)?.toDomain() ?: throw IllegalArgumentException("Message not found")
        db.messagingDao().upsertMessage(ChatMessageEntity.fromDomain(msg.copy(isReported = true)))
        val report = MessageReport(
            id = "rep_${UUID.randomUUID().toString().take(8)}",
            reporterId = reporterId,
            reportedUserId = msg.senderId,
            conversationId = msg.conversationId,
            messageId = msg.id,
            messageExcerpt = msg.bodyText.ifBlank { msg.type.labelEn }.take(120),
            reason = cleanReason,
            status = MessageReportStatus.PENDING,
            createdAt = System.currentTimeMillis()
        )
        db.messagingDao().upsertReport(MessageReportEntity.fromDomain(report))
        report
    }

    override suspend fun markNotificationRead(notificationId: String, userId: String) {
        db.messagingDao().markNotificationRead(notificationId, userId)
    }

    override suspend fun markAllNotificationsRead(userId: String) {
        db.messagingDao().markAllNotificationsRead(userId)
    }

    private suspend fun dispatchNotificationIfAllowed(
        targetUserId: String,
        category: NotificationCategory,
        titleAr: String,
        titleEn: String,
        bodyAr: String,
        bodyEn: String,
        referenceId: String
    ) {
        val profile = db.messagingDao().getChatProfile(targetUserId)?.toDomain() ?: UserChatProfile(targetUserId)
        val p = profile.notificationPrefs
        val allowed = when (category) {
            NotificationCategory.NEW_MESSAGE -> p.newMessages
            NotificationCategory.FRIEND_REQUEST -> p.friendRequests
            NotificationCategory.FRIEND_ACCEPTED -> p.friendAccepted
            NotificationCategory.GAME_CHALLENGE -> p.gameChallenges
            NotificationCategory.ROOM_INVITE -> p.roomInvitations
            NotificationCategory.OFFICIAL_ANNOUNCEMENT -> p.officialAnnouncements
            NotificationCategory.WALLET_UPDATE, NotificationCategory.MATCH_SETTLEMENT -> true
        }
        if (!allowed) return
        db.messagingDao().insertNotification(
            SocialNotificationEntity.fromDomain(
                SocialNotification(
                    id = "notif_${UUID.randomUUID().toString().take(8)}",
                    targetUserId = targetUserId,
                    category = category,
                    titleAr = titleAr,
                    titleEn = titleEn,
                    bodyAr = bodyAr,
                    bodyEn = bodyEn,
                    referenceId = referenceId,
                    isRead = false,
                    createdAt = System.currentTimeMillis()
                )
            )
        )
    }

    // ==================== ADMIN CHAT MANAGEMENT (RBAC PROTECTED) ====================

    override suspend fun updateChatPolicy(adminToken: String, policy: ChatPolicyConfig): Result<Unit> = runCatching {
        val ses = guard.requirePermission(adminToken, AdminPermission.MANAGE_CHAT)
        db.messagingDao().upsertChatPolicy(ChatPolicyConfigEntity.fromDomain(policy))
        db.adminDao().insertAuditLog(
            AuditLogEntity.fromDomain(
                AuditLogEntry(
                    id = UUID.randomUUID().toString(),
                    actorName = ses.userId,
                    actorRole = ses.adminRole,
                    actionAr = "تحديث سياسة نظام الدردشة",
                    actionEn = "Updated global chat & moderation policy",
                    targetId = "global_chat_policy",
                    timestamp = System.currentTimeMillis()
                )
            )
        )
    }

    override suspend fun reviewMessageReport(
        adminToken: String,
        reportId: String,
        newStatus: MessageReportStatus,
        adminNote: String,
        deleteReportedMessage: Boolean
    ): Result<Unit> = runCatching {
        val ses = guard.requirePermission(adminToken, AdminPermission.MANAGE_CHAT)
        val rep = db.messagingDao().getReportById(reportId)?.toDomain() ?: throw IllegalArgumentException("Report not found")
        db.messagingDao().upsertReport(
            MessageReportEntity.fromDomain(
                rep.copy(status = newStatus, adminNote = adminNote, reviewedAt = System.currentTimeMillis())
            )
        )
        if (deleteReportedMessage) {
            val msg = db.messagingDao().getMessageById(rep.messageId)?.toDomain()
            if (msg != null) {
                db.messagingDao().upsertMessage(
                    ChatMessageEntity.fromDomain(msg.copy(deletedBySender = true, bodyText = "", attachmentPath = ""))
                )
            }
        }
        db.adminDao().insertAuditLog(
            AuditLogEntity.fromDomain(
                AuditLogEntry(
                    id = UUID.randomUUID().toString(),
                    actorName = ses.userId,
                    actorRole = ses.adminRole,
                    actionAr = "مراجعة بلاغ دردشة (${newStatus.titleAr})",
                    actionEn = "Reviewed chat report ${rep.id} -> ${newStatus.name}",
                    targetId = rep.reportedUserId,
                    timestamp = System.currentTimeMillis()
                )
            )
        )
    }

    override suspend fun setUserMessagingSuspension(
        adminToken: String,
        targetUserId: String,
        durationHours: Int?,
        permanent: Boolean,
        reasonAr: String,
        reasonEn: String
    ): Result<Unit> = runCatching {
        val ses = guard.requirePermission(adminToken, AdminPermission.MANAGE_CHAT)
        val profile = db.messagingDao().getChatProfile(targetUserId)?.toDomain() ?: UserChatProfile(targetUserId)
        val until = if (!permanent && durationHours != null && durationHours > 0) {
            System.currentTimeMillis() + durationHours * 3_600_000L
        } else 0L
        db.messagingDao().upsertChatProfile(
            UserChatProfileEntity.fromDomain(
                profile.copy(
                    messagingSuspendedPermanent = permanent,
                    messagingSuspendedUntil = until,
                    suspendReasonAr = reasonAr,
                    suspendReasonEn = reasonEn
                )
            )
        )
        db.adminDao().insertAuditLog(
            AuditLogEntity.fromDomain(
                AuditLogEntry(
                    id = UUID.randomUUID().toString(),
                    actorName = ses.userId,
                    actorRole = ses.adminRole,
                    actionAr = if (permanent) "تعليق دردشة اللاعب نهائياً" else "تعليق دردشة اللاعب مؤقتاً ($durationHours س)",
                    actionEn = if (permanent) "Permanently suspended chat for $targetUserId" else "Temporarily suspended chat ($durationHours h) for $targetUserId",
                    targetId = targetUserId,
                    timestamp = System.currentTimeMillis()
                )
            )
        )
    }

    override suspend fun restoreUserMessaging(adminToken: String, targetUserId: String): Result<Unit> = runCatching {
        guard.requirePermission(adminToken, AdminPermission.MANAGE_CHAT)
        val profile = db.messagingDao().getChatProfile(targetUserId)?.toDomain() ?: UserChatProfile(targetUserId)
        db.messagingDao().upsertChatProfile(
            UserChatProfileEntity.fromDomain(
                profile.copy(
                    messagingSuspendedPermanent = false,
                    messagingSuspendedUntil = 0L,
                    suspendReasonAr = "",
                    suspendReasonEn = ""
                )
            )
        )
    }

    override suspend fun purgeExpiredMessages(adminToken: String): Result<Int> = runCatching {
        guard.requirePermission(adminToken, AdminPermission.MANAGE_CHAT)
        db.messagingDao().deleteExpiredMessages(System.currentTimeMillis())
    }

    override suspend fun sendAdminBroadcastAnnouncement(
        adminToken: String,
        titleAr: String,
        titleEn: String,
        bodyAr: String,
        bodyEn: String
    ): Result<Int> = runCatching {
        val ses = guard.requirePermission(adminToken, AdminPermission.MANAGE_CHAT)
        ensureOfficialSupportEntity()
        val players = db.playerDao().getAllOnce().map { it.toDomain() }
            .filter { !it.isBot && it.adminRole == AdminRole.NONE && it.id != OFFICIAL_SUPPORT_USER_ID }
        val combinedText = if (bodyAr.isNotBlank() && bodyEn.isNotBlank()) {
            "📢 $titleAr / $titleEn\n$bodyAr\n$bodyEn"
        } else {
            "📢 ${titleAr.ifBlank { titleEn }}\n${bodyAr.ifBlank { bodyEn }}"
        }
        players.forEach { player ->
            val supportConv = ensureOfficialSupportForUser(player.id).getOrThrow()
            sendMessage(
                SendMessageRequest(
                    conversationId = supportConv.id,
                    senderId = OFFICIAL_SUPPORT_USER_ID,
                    type = MessageType.OFFICIAL_BROADCAST,
                    bodyText = combinedText
                )
            ).getOrThrow()
        }
        db.adminDao().insertAuditLog(
            AuditLogEntity.fromDomain(
                AuditLogEntry(
                    id = UUID.randomUUID().toString(),
                    actorName = ses.userId,
                    actorRole = ses.adminRole,
                    actionAr = "إرسال إعلان رسمي لجميع اللاعبين (${players.size})",
                    actionEn = "Broadcast official announcement to ${players.size} players",
                    targetId = "broadcast",
                    timestamp = System.currentTimeMillis()
                )
            )
        )
        players.size
    }

    override suspend fun sendAdminDirectOfficialMessage(
        adminToken: String,
        targetUserId: String,
        bodyText: String,
        asSupportThread: Boolean
    ): Result<ChatMessage> = runCatching {
        val ses = guard.requirePermission(adminToken, AdminPermission.MANAGE_CHAT)
        ensureOfficialSupportEntity()
        val conv = if (asSupportThread) {
            ensureOfficialSupportForUser(targetUserId).getOrThrow()
        } else {
            getOrCreateDirectConversation(ses.userId, targetUserId).getOrElse {
                ensureOfficialSupportForUser(targetUserId).getOrThrow()
            }
        }
        val senderId = if (asSupportThread) OFFICIAL_SUPPORT_USER_ID else ses.userId
        sendMessage(
            SendMessageRequest(
                conversationId = conv.id,
                senderId = senderId,
                type = if (asSupportThread) MessageType.OFFICIAL_BROADCAST else MessageType.TEXT,
                bodyText = bodyText
            )
        ).getOrThrow()
    }
}
