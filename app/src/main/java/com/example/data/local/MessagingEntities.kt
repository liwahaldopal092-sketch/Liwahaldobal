package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.domain.model.*
import org.json.JSONObject

@Entity(tableName = "conversations")
data class ConversationEntity(
    @PrimaryKey val id: String,
    val typeName: String,
    val participantA: String,
    val participantB: String,
    val titleAr: String,
    val titleEn: String,
    val lastMessagePreview: String,
    val lastMessageTypeName: String,
    val lastMessageAt: Long,
    val lastSenderId: String,
    val unreadCountForA: Int,
    val unreadCountForB: Int,
    val pinnedByA: Boolean,
    val pinnedByB: Boolean,
    val deletedByA: Boolean,
    val deletedByB: Boolean,
    val typingUserId: String,
    val typingUpdatedAt: Long,
    val isOfficialVerified: Boolean
) {
    fun toDomain() = Conversation(
        id = id,
        type = ConversationType.entries.firstOrNull { it.name == typeName } ?: ConversationType.DIRECT,
        participantA = participantA,
        participantB = participantB,
        titleAr = titleAr,
        titleEn = titleEn,
        lastMessagePreview = lastMessagePreview,
        lastMessageType = MessageType.entries.firstOrNull { it.name == lastMessageTypeName } ?: MessageType.TEXT,
        lastMessageAt = lastMessageAt,
        lastSenderId = lastSenderId,
        unreadCountForA = unreadCountForA,
        unreadCountForB = unreadCountForB,
        pinnedByA = pinnedByA,
        pinnedByB = pinnedByB,
        deletedByA = deletedByA,
        deletedByB = deletedByB,
        typingUserId = typingUserId,
        typingUpdatedAt = typingUpdatedAt,
        isOfficialVerified = isOfficialVerified
    )

    companion object {
        fun fromDomain(c: Conversation) = ConversationEntity(
            id = c.id,
            typeName = c.type.name,
            participantA = c.participantA,
            participantB = c.participantB,
            titleAr = c.titleAr,
            titleEn = c.titleEn,
            lastMessagePreview = c.lastMessagePreview,
            lastMessageTypeName = c.lastMessageType.name,
            lastMessageAt = c.lastMessageAt,
            lastSenderId = c.lastSenderId,
            unreadCountForA = c.unreadCountForA,
            unreadCountForB = c.unreadCountForB,
            pinnedByA = c.pinnedByA,
            pinnedByB = c.pinnedByB,
            deletedByA = c.deletedByA,
            deletedByB = c.deletedByB,
            typingUserId = c.typingUserId,
            typingUpdatedAt = c.typingUpdatedAt,
            isOfficialVerified = c.isOfficialVerified
        )
    }
}

@Entity(tableName = "chat_messages")
data class ChatMessageEntity(
    @PrimaryKey val id: String,
    val conversationId: String,
    val senderId: String,
    val senderUsername: String,
    val typeName: String,
    val bodyText: String,
    val attachmentPath: String,
    val attachmentName: String,
    val attachmentSizeBytes: Long,
    val voiceDurationSec: Int,
    val stickerCode: String,
    val sharedProfileUserId: String,
    val sharedProfileSummary: String,
    val gameCode: String,
    val roomCode: String,
    val replyToMessageId: String,
    val replyToPreview: String,
    val reactionsJson: String,
    val deliveryStatusName: String,
    val deletedBySender: Boolean,
    val hiddenForUserIdsCsv: String,
    val isReported: Boolean,
    val createdAt: Long,
    val expiresAt: Long
) {
    fun toDomain(): ChatMessage {
        val reactions = mutableMapOf<String, String>()
        if (reactionsJson.isNotBlank()) {
            try {
                val obj = JSONObject(reactionsJson)
                obj.keys().forEach { k -> reactions[k] = obj.optString(k) }
            } catch (_: Exception) { }
        }
        return ChatMessage(
            id = id,
            conversationId = conversationId,
            senderId = senderId,
            senderUsername = senderUsername,
            type = MessageType.entries.firstOrNull { it.name == typeName } ?: MessageType.TEXT,
            bodyText = bodyText,
            attachmentPath = attachmentPath,
            attachmentName = attachmentName,
            attachmentSizeBytes = attachmentSizeBytes,
            voiceDurationSec = voiceDurationSec,
            stickerCode = stickerCode,
            sharedProfileUserId = sharedProfileUserId,
            sharedProfileSummary = sharedProfileSummary,
            gameId = if (gameCode.isBlank()) null else GameId.entries.firstOrNull { it.code == gameCode },
            roomCode = roomCode,
            replyToMessageId = replyToMessageId,
            replyToPreview = replyToPreview,
            reactions = reactions,
            deliveryStatus = MessageDeliveryStatus.entries.firstOrNull { it.name == deliveryStatusName } ?: MessageDeliveryStatus.SENT,
            deletedBySender = deletedBySender,
            hiddenForUserIds = hiddenForUserIdsCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }.toSet(),
            isReported = isReported,
            createdAt = createdAt,
            expiresAt = expiresAt
        )
    }

    companion object {
        fun fromDomain(m: ChatMessage): ChatMessageEntity {
            val obj = JSONObject()
            m.reactions.forEach { (k, v) -> obj.put(k, v) }
            return ChatMessageEntity(
                id = m.id,
                conversationId = m.conversationId,
                senderId = m.senderId,
                senderUsername = m.senderUsername,
                typeName = m.type.name,
                bodyText = m.bodyText,
                attachmentPath = m.attachmentPath,
                attachmentName = m.attachmentName,
                attachmentSizeBytes = m.attachmentSizeBytes,
                voiceDurationSec = m.voiceDurationSec,
                stickerCode = m.stickerCode,
                sharedProfileUserId = m.sharedProfileUserId,
                sharedProfileSummary = m.sharedProfileSummary,
                gameCode = m.gameId?.code ?: "",
                roomCode = m.roomCode,
                replyToMessageId = m.replyToMessageId,
                replyToPreview = m.replyToPreview,
                reactionsJson = obj.toString(),
                deliveryStatusName = m.deliveryStatus.name,
                deletedBySender = m.deletedBySender,
                hiddenForUserIdsCsv = m.hiddenForUserIds.joinToString(","),
                isReported = m.isReported,
                createdAt = m.createdAt,
                expiresAt = m.expiresAt
            )
        }
    }
}

@Entity(tableName = "friendships")
data class FriendshipEntity(
    @PrimaryKey val id: String,
    val requesterId: String,
    val addresseeId: String,
    val statusName: String,
    val createdAt: Long,
    val updatedAt: Long
) {
    fun toDomain() = FriendshipRecord(
        id = id,
        requesterId = requesterId,
        addresseeId = addresseeId,
        status = FriendshipStatus.entries.firstOrNull { it.name == statusName } ?: FriendshipStatus.PENDING,
        createdAt = createdAt,
        updatedAt = updatedAt
    )

    companion object {
        fun fromDomain(f: FriendshipRecord) = FriendshipEntity(
            f.id, f.requesterId, f.addresseeId, f.status.name, f.createdAt, f.updatedAt
        )
    }
}

@Entity(tableName = "blocked_users")
data class BlockedUserEntity(
    @PrimaryKey val id: String,
    val blockerId: String,
    val blockedId: String,
    val createdAt: Long
) {
    fun toDomain() = BlockedUserRecord(id, blockerId, blockedId, createdAt)

    companion object {
        fun fromDomain(b: BlockedUserRecord) = BlockedUserEntity(b.id, b.blockerId, b.blockedId, b.createdAt)
    }
}

@Entity(tableName = "user_chat_profiles")
data class UserChatProfileEntity(
    @PrimaryKey val userId: String,
    val isOnline: Boolean,
    val lastSeenAt: Long,
    val privacyLevelName: String,
    val messagingSuspendedUntil: Long,
    val messagingSuspendedPermanent: Boolean,
    val suspendReasonAr: String,
    val suspendReasonEn: String,
    val prefNewMessages: Boolean,
    val prefFriendRequests: Boolean,
    val prefFriendAccepted: Boolean,
    val prefGameChallenges: Boolean,
    val prefRoomInvitations: Boolean,
    val prefOfficialAnnouncements: Boolean,
    val prefInAppBanner: Boolean,
    val prefSoundEnabled: Boolean
) {
    fun toDomain() = UserChatProfile(
        userId = userId,
        isOnline = isOnline,
        lastSeenAt = lastSeenAt,
        privacyLevel = MessagePrivacyLevel.entries.firstOrNull { it.name == privacyLevelName } ?: MessagePrivacyLevel.EVERYONE,
        messagingSuspendedUntil = messagingSuspendedUntil,
        messagingSuspendedPermanent = messagingSuspendedPermanent,
        suspendReasonAr = suspendReasonAr,
        suspendReasonEn = suspendReasonEn,
        notificationPrefs = NotificationPreferences(
            newMessages = prefNewMessages,
            friendRequests = prefFriendRequests,
            friendAccepted = prefFriendAccepted,
            gameChallenges = prefGameChallenges,
            roomInvitations = prefRoomInvitations,
            officialAnnouncements = prefOfficialAnnouncements,
            inAppBanner = prefInAppBanner,
            soundEnabled = prefSoundEnabled
        )
    )

    companion object {
        fun fromDomain(p: UserChatProfile) = UserChatProfileEntity(
            userId = p.userId,
            isOnline = p.isOnline,
            lastSeenAt = p.lastSeenAt,
            privacyLevelName = p.privacyLevel.name,
            messagingSuspendedUntil = p.messagingSuspendedUntil,
            messagingSuspendedPermanent = p.messagingSuspendedPermanent,
            suspendReasonAr = p.suspendReasonAr,
            suspendReasonEn = p.suspendReasonEn,
            prefNewMessages = p.notificationPrefs.newMessages,
            prefFriendRequests = p.notificationPrefs.friendRequests,
            prefFriendAccepted = p.notificationPrefs.friendAccepted,
            prefGameChallenges = p.notificationPrefs.gameChallenges,
            prefRoomInvitations = p.notificationPrefs.roomInvitations,
            prefOfficialAnnouncements = p.notificationPrefs.officialAnnouncements,
            prefInAppBanner = p.notificationPrefs.inAppBanner,
            prefSoundEnabled = p.notificationPrefs.soundEnabled
        )
    }
}

@Entity(tableName = "message_reports")
data class MessageReportEntity(
    @PrimaryKey val id: String,
    val reporterId: String,
    val reportedUserId: String,
    val conversationId: String,
    val messageId: String,
    val messageExcerpt: String,
    val reason: String,
    val statusName: String,
    val adminNote: String,
    val createdAt: Long,
    val reviewedAt: Long
) {
    fun toDomain() = MessageReport(
        id = id,
        reporterId = reporterId,
        reportedUserId = reportedUserId,
        conversationId = conversationId,
        messageId = messageId,
        messageExcerpt = messageExcerpt,
        reason = reason,
        status = MessageReportStatus.entries.firstOrNull { it.name == statusName } ?: MessageReportStatus.PENDING,
        adminNote = adminNote,
        createdAt = createdAt,
        reviewedAt = reviewedAt
    )

    companion object {
        fun fromDomain(r: MessageReport) = MessageReportEntity(
            r.id, r.reporterId, r.reportedUserId, r.conversationId, r.messageId,
            r.messageExcerpt, r.reason, r.status.name, r.adminNote, r.createdAt, r.reviewedAt
        )
    }
}

@Entity(tableName = "social_notifications")
data class SocialNotificationEntity(
    @PrimaryKey val id: String,
    val targetUserId: String,
    val categoryName: String,
    val titleAr: String,
    val titleEn: String,
    val bodyAr: String,
    val bodyEn: String,
    val referenceId: String,
    val isRead: Boolean,
    val createdAt: Long
) {
    fun toDomain() = SocialNotification(
        id = id,
        targetUserId = targetUserId,
        category = NotificationCategory.entries.firstOrNull { it.name == categoryName } ?: NotificationCategory.NEW_MESSAGE,
        titleAr = titleAr,
        titleEn = titleEn,
        bodyAr = bodyAr,
        bodyEn = bodyEn,
        referenceId = referenceId,
        isRead = isRead,
        createdAt = createdAt
    )

    companion object {
        fun fromDomain(n: SocialNotification) = SocialNotificationEntity(
            n.id, n.targetUserId, n.category.name, n.titleAr, n.titleEn, n.bodyAr, n.bodyEn, n.referenceId, n.isRead, n.createdAt
        )
    }
}

@Entity(tableName = "chat_policy_config")
data class ChatPolicyConfigEntity(
    @PrimaryKey val id: String = "global_chat_policy",
    val messagingEnabled: Boolean,
    val imageSharingEnabled: Boolean,
    val fileAttachmentsEnabled: Boolean,
    val voiceMessagesEnabled: Boolean,
    val maxAttachmentSizeKb: Int,
    val rateLimitMaxPerMinute: Int,
    val minPlayerLevelRequired: Int,
    val prohibitedWordsCsv: String,
    val messageRetentionDays: Int,
    val spamDuplicateCooldownSec: Int
) {
    fun toDomain() = ChatPolicyConfig(
        id, messagingEnabled, imageSharingEnabled, fileAttachmentsEnabled, voiceMessagesEnabled,
        maxAttachmentSizeKb, rateLimitMaxPerMinute, minPlayerLevelRequired,
        prohibitedWordsCsv, messageRetentionDays, spamDuplicateCooldownSec
    )

    companion object {
        fun fromDomain(c: ChatPolicyConfig) = ChatPolicyConfigEntity(
            c.id, c.messagingEnabled, c.imageSharingEnabled, c.fileAttachmentsEnabled, c.voiceMessagesEnabled,
            c.maxAttachmentSizeKb, c.rateLimitMaxPerMinute, c.minPlayerLevelRequired,
            c.prohibitedWordsCsv, c.messageRetentionDays, c.spamDuplicateCooldownSec
        )
    }
}

@Entity(tableName = "call_history")
data class CallRecordEntity(
    @PrimaryKey val id: String,
    val callerId: String,
    val receiverId: String,
    val peerName: String,
    val directionName: String,
    val statusName: String,
    val startedAt: Long,
    val endedAt: Long,
    val durationSec: Int,
    val errorMessage: String
) {
    fun toDomain() = CallRecord(
        id = id,
        callerId = callerId,
        receiverId = receiverId,
        peerName = peerName,
        direction = CallDirection.entries.firstOrNull { it.name == directionName } ?: CallDirection.OUTGOING,
        status = CallStatus.entries.firstOrNull { it.name == statusName } ?: CallStatus.FAILED_NO_SIGNALING,
        startedAt = startedAt,
        endedAt = endedAt,
        durationSec = durationSec,
        errorMessage = errorMessage
    )

    companion object {
        fun fromDomain(r: CallRecord) = CallRecordEntity(
            r.id, r.callerId, r.receiverId, r.peerName,
            r.direction.name, r.status.name,
            r.startedAt, r.endedAt, r.durationSec, r.errorMessage
        )
    }
}

