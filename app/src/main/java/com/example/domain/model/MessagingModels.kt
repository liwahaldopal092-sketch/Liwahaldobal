package com.example.domain.model

const val OFFICIAL_SUPPORT_USER_ID = "official_1v1_support"
const val OFFICIAL_SUPPORT_DISPLAY_NAME = "1V1 CLUB SUPPORT"

enum class MessagePrivacyLevel(val titleAr: String, val titleEn: String) {
    EVERYONE("الجميع", "Everyone"),
    FRIENDS_ONLY("الأصدقاء فقط", "Friends Only"),
    NOBODY("لا أحد", "Nobody")
}

enum class ConversationType {
    DIRECT,
    OFFICIAL_SUPPORT,
    ADMIN_ANNOUNCEMENT
}

enum class MessageType(val labelAr: String, val labelEn: String) {
    TEXT("رسالة نصية", "Text"),
    EMOJI_STICKER("ملصق", "Sticker"),
    IMAGE("صورة", "Image"),
    FILE("ملف مرفق", "File"),
    VOICE("رسالة صوتية", "Voice"),
    PROFILE_SHARE("مشاركة ملف لاعب", "Player Profile"),
    CHALLENGE_INVITE("تحدي 1 ضد 1", "1v1 Challenge"),
    ROOM_LINK("رابط غرفة لعب", "Game Room"),
    OFFICIAL_BROADCAST("إعلان رسمي", "Official Announcement")
}

enum class MessageDeliveryStatus {
    SENT,
    DELIVERED,
    READ
}

enum class FriendshipStatus(val titleAr: String, val titleEn: String) {
    PENDING("قيد الانتظار", "Pending"),
    ACCEPTED("أصدقاء", "Friends"),
    REJECTED("مرفوض", "Rejected"),
    CANCELLED("ملغى", "Cancelled")
}

enum class MessageReportStatus(val titleAr: String, val titleEn: String) {
    PENDING("قيد المراجعة", "Pending Review"),
    ACTION_TAKEN("تم اتخاذ إجراء", "Action Taken"),
    DISMISSED("مغلق", "Dismissed")
}

enum class NotificationCategory(val titleAr: String, val titleEn: String) {
    NEW_MESSAGE("رسالة جديدة", "New Message"),
    FRIEND_REQUEST("طلب صداقة", "Friend Request"),
    FRIEND_ACCEPTED("قبول صداقة", "Friend Accepted"),
    GAME_CHALLENGE("تحدي 1v1", "1v1 Challenge"),
    ROOM_INVITE("دعوة غرفة لعب", "Room Invite"),
    OFFICIAL_ANNOUNCEMENT("إعلان رسمي", "Official Announcement"),
    WALLET_UPDATE("تحديث المحفظة التجريبية", "TEST Wallet Update"),
    MATCH_SETTLEMENT("تسوية مباراة", "Match Settlement")
}

data class NotificationPreferences(
    val newMessages: Boolean = true,
    val friendRequests: Boolean = true,
    val friendAccepted: Boolean = true,
    val gameChallenges: Boolean = true,
    val roomInvitations: Boolean = true,
    val officialAnnouncements: Boolean = true,
    val inAppBanner: Boolean = true,
    val soundEnabled: Boolean = true
)

data class UserChatProfile(
    val userId: String,
    val isOnline: Boolean = true,
    val lastSeenAt: Long = System.currentTimeMillis(),
    val privacyLevel: MessagePrivacyLevel = MessagePrivacyLevel.EVERYONE,
    val messagingSuspendedUntil: Long = 0L,
    val messagingSuspendedPermanent: Boolean = false,
    val suspendReasonAr: String = "",
    val suspendReasonEn: String = "",
    val notificationPrefs: NotificationPreferences = NotificationPreferences()
) {
    fun isMessagingSuspended(nowMs: Long = System.currentTimeMillis()): Boolean =
        messagingSuspendedPermanent || messagingSuspendedUntil > nowMs
}

data class Conversation(
    val id: String,
    val type: ConversationType = ConversationType.DIRECT,
    val participantA: String,
    val participantB: String,
    val titleAr: String = "",
    val titleEn: String = "",
    val lastMessagePreview: String = "",
    val lastMessageType: MessageType = MessageType.TEXT,
    val lastMessageAt: Long = 0L,
    val lastSenderId: String = "",
    val unreadCountForA: Int = 0,
    val unreadCountForB: Int = 0,
    val pinnedByA: Boolean = false,
    val pinnedByB: Boolean = false,
    val deletedByA: Boolean = false,
    val deletedByB: Boolean = false,
    val typingUserId: String = "",
    val typingUpdatedAt: Long = 0L,
    val isOfficialVerified: Boolean = false
) {
    fun otherParticipantId(viewerId: String): String =
        if (participantA == viewerId) participantB else participantA

    fun unreadCountFor(viewerId: String): Int = when (viewerId) {
        participantA -> unreadCountForA
        participantB -> unreadCountForB
        else -> 0
    }

    fun isPinnedFor(viewerId: String): Boolean = when (viewerId) {
        participantA -> pinnedByA
        participantB -> pinnedByB
        else -> false
    }

    fun isDeletedFor(viewerId: String): Boolean = when (viewerId) {
        participantA -> deletedByA
        participantB -> deletedByB
        else -> true
    }

    fun isOtherTyping(viewerId: String, nowMs: Long = System.currentTimeMillis()): Boolean =
        typingUserId.isNotBlank() && typingUserId != viewerId && (nowMs - typingUpdatedAt) in 0L..6_000L
}

data class ChatMessage(
    val id: String,
    val conversationId: String,
    val senderId: String,
    val senderUsername: String,
    val type: MessageType = MessageType.TEXT,
    val bodyText: String = "",
    val attachmentPath: String = "",
    val attachmentName: String = "",
    val attachmentSizeBytes: Long = 0L,
    val voiceDurationSec: Int = 0,
    val stickerCode: String = "",
    val sharedProfileUserId: String = "",
    val sharedProfileSummary: String = "",
    val gameId: GameId? = null,
    val roomCode: String = "",
    val replyToMessageId: String = "",
    val replyToPreview: String = "",
    val reactions: Map<String, String> = emptyMap(), // userId -> emoji
    val deliveryStatus: MessageDeliveryStatus = MessageDeliveryStatus.SENT,
    val deletedBySender: Boolean = false,
    val hiddenForUserIds: Set<String> = emptySet(),
    val isReported: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val expiresAt: Long = 0L
)

data class FriendshipRecord(
    val id: String,
    val requesterId: String,
    val addresseeId: String,
    val status: FriendshipStatus,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
) {
    fun otherUserId(viewerId: String): String = if (requesterId == viewerId) addresseeId else requesterId
}

data class BlockedUserRecord(
    val id: String,
    val blockerId: String,
    val blockedId: String,
    val createdAt: Long = System.currentTimeMillis()
)

data class MessageReport(
    val id: String,
    val reporterId: String,
    val reportedUserId: String,
    val conversationId: String,
    val messageId: String,
    val messageExcerpt: String,
    val reason: String,
    val status: MessageReportStatus = MessageReportStatus.PENDING,
    val adminNote: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val reviewedAt: Long = 0L
)

data class SocialNotification(
    val id: String,
    val targetUserId: String,
    val category: NotificationCategory,
    val titleAr: String,
    val titleEn: String,
    val bodyAr: String,
    val bodyEn: String,
    val referenceId: String = "",
    val isRead: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

data class ChatPolicyConfig(
    val id: String = "global_chat_policy",
    val messagingEnabled: Boolean = true,
    val imageSharingEnabled: Boolean = true,
    val fileAttachmentsEnabled: Boolean = true,
    val voiceMessagesEnabled: Boolean = true,
    val maxAttachmentSizeKb: Int = 2048,
    val rateLimitMaxPerMinute: Int = 20,
    val minPlayerLevelRequired: Int = 1,
    val prohibitedWordsCsv: String = "scam,hack,cheat,phishing,spammer",
    val messageRetentionDays: Int = 90,
    val spamDuplicateCooldownSec: Int = 4
)

data class StickerAsset(
    val code: String,
    val emoji: String,
    val labelAr: String,
    val labelEn: String
)

object ChatCatalog {
    val builtInStickers: List<StickerAsset> = listOf(
        StickerAsset("GG_WP", "🏆", "كفو بطل!", "GG Champion!"),
        StickerAsset("CHALLENGE_ON", "⚔️", "تحدي مقبول", "Duel Accepted!"),
        StickerAsset("ON_FIRE", "🔥", "نار يا بطل", "On Fire!"),
        StickerAsset("TANK_BOOM", "💥", "قذيفة مباشرة", "Direct Hit!"),
        StickerAsset("ROCKET_LOCK", "🚀", "قفل صاروخي", "Missile Lock!"),
        StickerAsset("BRAIN_GENIUS", "🧠", "عبقري الساحة", "Arena Genius!"),
        StickerAsset("SHIELD_UP", "🛡️", "دفاع حديدي", "Iron Defense!"),
        StickerAsset("SALUTE", "🫡", "تحية المقاتل", "Fighter Salute")
    )

    val quickReactions: List<String> = listOf("❤️", "🔥", "👍", "🏆", "😂", "⚔️")
}

object ChatSecurityEngine {
    fun directConversationId(userA: String, userB: String): String {
        val sorted = listOf(userA.trim(), userB.trim()).sorted()
        return "conv_${sorted[0]}__${sorted[1]}"
    }

    fun supportConversationId(userId: String): String = "conv_support_${userId.trim()}"

    fun parseProhibitedWords(csv: String): List<String> =
        csv.split(",", ";", "\n")
            .map { it.trim().lowercase() }
            .filter { it.length >= 2 }

    fun findProhibitedWord(text: String, policy: ChatPolicyConfig): String? {
        if (text.isBlank()) return null
        val lower = text.lowercase()
        return parseProhibitedWords(policy.prohibitedWordsCsv).firstOrNull { word ->
            Regex("\\b${Regex.escape(word)}\\b").containsMatchIn(lower) || lower.contains(word)
        }
    }

    fun checkRateLimitAndFlood(
        recentSentMessages: List<ChatMessage>,
        candidateText: String,
        policy: ChatPolicyConfig,
        nowMs: Long = System.currentTimeMillis()
    ): Result<Unit> {
        val oneMinAgo = nowMs - 60_000L
        val sentLastMin = recentSentMessages.count { it.createdAt >= oneMinAgo }
        if (sentLastMin >= policy.rateLimitMaxPerMinute.coerceAtLeast(1)) {
            return Result.failure(IllegalStateException("Rate limit reached: max ${policy.rateLimitMaxPerMinute} messages/min"))
        }
        val cleanCandidate = candidateText.trim()
        if (cleanCandidate.isNotEmpty() && policy.spamDuplicateCooldownSec > 0) {
            val dupCutoff = nowMs - (policy.spamDuplicateCooldownSec * 1000L)
            val duplicate = recentSentMessages.any {
                it.createdAt >= dupCutoff && it.bodyText.trim().equals(cleanCandidate, ignoreCase = true)
            }
            if (duplicate) {
                return Result.failure(IllegalStateException("Anti-spam: please avoid repeating the identical message"))
            }
        }
        return Result.success(Unit)
    }
}

enum class CallDirection(val titleAr: String, val titleEn: String) {
    OUTGOING("مكالمة صادرة", "Outgoing"),
    INCOMING("مكالمة واردة", "Incoming")
}

enum class CallStatus(val titleAr: String, val titleEn: String) {
    RINGING("جارٍ الرنين...", "Ringing..."),
    CONNECTING("جارٍ الاتصال...", "Connecting..."),
    CONNECTED("متصل", "Connected"),
    ENDED("انتهت المكالمة", "Ended"),
    MISSED("مكالمة فائتة", "Missed"),
    REJECTED("مرفوضة", "Declined"),
    FAILED_NO_SIGNALING("فشل الاتصال — خادم الإشارة غير مهيأ", "Signaling Server Required")
}

data class CallRecord(
    val id: String,
    val callerId: String,
    val receiverId: String,
    val peerName: String,
    val direction: CallDirection = CallDirection.OUTGOING,
    val status: CallStatus = CallStatus.FAILED_NO_SIGNALING,
    val startedAt: Long = System.currentTimeMillis(),
    val endedAt: Long = 0L,
    val durationSec: Int = 0,
    val errorMessage: String = ""
)

data class AudioSettings(
    val masterVolume: Float = 0.8f,
    val musicVolume: Float = 0.45f,
    val sfxVolume: Float = 0.85f,
    val muteAll: Boolean = false,
    val musicEnabled: Boolean = false
)

data class IceServerSpec(
    val urls: List<String>,
    val username: String = "",
    val password: String = ""
)

enum class TurnConfigurationState {
    CONFIGURED,
    INCOMPLETE,
    NOT_CONFIGURED
}

enum class SignalingTransportState {
    FIRESTORE_READY,
    SIGN_IN_REQUIRED,
    FIREBASE_UNAVAILABLE
}

object CallSignalingConfig {
    private val meteredFallbackTurnUrls = listOf(
        "turn:global.relay.metered.ca:80",
        "turn:global.relay.metered.ca:80?transport=tcp",
        "turn:global.relay.metered.ca:443",
        "turns:global.relay.metered.ca:443?transport=tcp"
    )

    private val defaultStunUrls = listOf(
        "stun:stun.relay.metered.ca:80",
        "stun:stun.l.google.com:19302",
        "stun:stun1.l.google.com:19302"
    )

    private fun sanitizeSecret(raw: String): String {
        val trimmed = raw.trim()
        return if (trimmed.equals("UNCONFIGURED", ignoreCase = true)) "" else trimmed
    }

    fun configuredTurnUrls(rawUrl: String = com.example.BuildConfig.TURN_SERVER_URL): List<String> =
        rawUrl.split(',', ';', '\n', '\r', ' ', '\t')
            .map { sanitizeSecret(it) }
            .filter { it.isNotBlank() }
            .distinct()

    fun configuredTurnUrl(rawUrl: String = com.example.BuildConfig.TURN_SERVER_URL): String =
        configuredTurnUrls(rawUrl).firstOrNull().orEmpty()

    fun configuredTurnUsername(rawUsername: String = com.example.BuildConfig.TURN_USERNAME): String =
        sanitizeSecret(rawUsername)

    fun configuredTurnPassword(rawPassword: String = com.example.BuildConfig.TURN_PASSWORD): String =
        sanitizeSecret(rawPassword)

    private fun isValidTurnScheme(url: String): Boolean =
        url.startsWith("turn:", ignoreCase = true) || url.startsWith("turns:", ignoreCase = true)

    fun hasTurnRelay(
        rawUrl: String = com.example.BuildConfig.TURN_SERVER_URL,
        rawUsername: String = com.example.BuildConfig.TURN_USERNAME,
        rawPassword: String = com.example.BuildConfig.TURN_PASSWORD
    ): Boolean {
        val validUrls = configuredTurnUrls(rawUrl).filter(::isValidTurnScheme)
        return validUrls.isNotEmpty() &&
            configuredTurnUsername(rawUsername).isNotBlank() &&
            configuredTurnPassword(rawPassword).isNotBlank()
    }

    fun isTurnPartiallyConfigured(
        rawUrl: String = com.example.BuildConfig.TURN_SERVER_URL,
        rawUsername: String = com.example.BuildConfig.TURN_USERNAME,
        rawPassword: String = com.example.BuildConfig.TURN_PASSWORD
    ): Boolean {
        val hasAnyField = configuredTurnUrls(rawUrl).isNotEmpty() ||
            configuredTurnUsername(rawUsername).isNotBlank() ||
            configuredTurnPassword(rawPassword).isNotBlank()
        return hasAnyField && !hasTurnRelay(rawUrl, rawUsername, rawPassword)
    }

    fun turnState(
        rawUrl: String = com.example.BuildConfig.TURN_SERVER_URL,
        rawUsername: String = com.example.BuildConfig.TURN_USERNAME,
        rawPassword: String = com.example.BuildConfig.TURN_PASSWORD
    ): TurnConfigurationState = when {
        hasTurnRelay(rawUrl, rawUsername, rawPassword) -> TurnConfigurationState.CONFIGURED
        isTurnPartiallyConfigured(rawUrl, rawUsername, rawPassword) -> TurnConfigurationState.INCOMPLETE
        else -> TurnConfigurationState.NOT_CONFIGURED
    }

    fun resolvedMeteredTurnUrls(rawUrl: String = com.example.BuildConfig.TURN_SERVER_URL): List<String> {
        val explicit = configuredTurnUrls(rawUrl).filter(::isValidTurnScheme)
        if (explicit.isEmpty()) return emptyList()
        val usesMeteredRelay = explicit.any { it.contains("global.relay.metered.ca", ignoreCase = true) }
        return if (usesMeteredRelay) {
            (explicit + meteredFallbackTurnUrls).distinct()
        } else {
            explicit
        }
    }

    fun buildIceServerSpecs(
        rawUrl: String = com.example.BuildConfig.TURN_SERVER_URL,
        rawUsername: String = com.example.BuildConfig.TURN_USERNAME,
        rawPassword: String = com.example.BuildConfig.TURN_PASSWORD
    ): List<IceServerSpec> = buildList {
        defaultStunUrls.forEach { stunUrl ->
            add(IceServerSpec(urls = listOf(stunUrl)))
        }
        if (hasTurnRelay(rawUrl, rawUsername, rawPassword)) {
            val user = configuredTurnUsername(rawUsername)
            val pass = configuredTurnPassword(rawPassword)
            resolvedMeteredTurnUrls(rawUrl).forEach { turnUrl ->
                add(
                    IceServerSpec(
                        urls = listOf(turnUrl),
                        username = user,
                        password = pass
                    )
                )
            }
        }
    }

    fun signalingState(isFirebaseAvailable: Boolean, cloudAuthUid: String?): SignalingTransportState = when {
        !isFirebaseAvailable -> SignalingTransportState.FIREBASE_UNAVAILABLE
        cloudAuthUid.isNullOrBlank() -> SignalingTransportState.SIGN_IN_REQUIRED
        else -> SignalingTransportState.FIRESTORE_READY
    }

    fun isFirestoreSignalingReady(isFirebaseAvailable: Boolean, cloudAuthUid: String?): Boolean =
        signalingState(isFirebaseAvailable, cloudAuthUid) == SignalingTransportState.FIRESTORE_READY

    fun isConfigured(isFirebaseAvailable: Boolean = false, cloudAuthUid: String? = null): Boolean =
        isFirestoreSignalingReady(isFirebaseAvailable, cloudAuthUid) && hasTurnRelay()
}


