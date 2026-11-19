package com.example.domain.repository

import android.net.Uri
import com.example.domain.model.*
import kotlinx.coroutines.flow.Flow

data class SendMessageRequest(
    val conversationId: String,
    val senderId: String,
    val type: MessageType,
    val bodyText: String = "",
    val attachmentUri: Uri? = null,
    val attachmentLocalFilePath: String = "",
    val attachmentDisplayName: String = "",
    val voiceDurationSec: Int = 0,
    val stickerCode: String = "",
    val sharedProfileUserId: String = "",
    val gameId: GameId? = null,
    val roomCode: String = "",
    val replyToMessageId: String = ""
)

interface MessagingRepository {
    val chatPolicy: Flow<ChatPolicyConfig>
    val conversations: Flow<List<Conversation>>
    val userChatProfiles: Flow<List<UserChatProfile>>
    val friendships: Flow<List<FriendshipRecord>>
    val blockedUsers: Flow<List<BlockedUserRecord>>
    val notifications: Flow<List<SocialNotification>>
    val messageReports: Flow<List<MessageReport>>

    fun observeMessages(conversationId: String): Flow<List<ChatMessage>>
    fun observeAllMessagesStats(): Flow<Int>

    suspend fun ensureOfficialSupportForUser(userId: String): Result<Conversation>
    suspend fun getOrCreateDirectConversation(viewerId: String, targetUserId: String): Result<Conversation>
    suspend fun searchPlayers(query: String, excludeUserId: String): List<PlayerAccount>

    suspend fun sendMessage(request: SendMessageRequest): Result<ChatMessage>
    suspend fun toggleReaction(messageId: String, userId: String, emoji: String): Result<Unit>
    suspend fun deleteMessage(messageId: String, requesterId: String, forEveryone: Boolean): Result<Unit>
    suspend fun markConversationRead(conversationId: String, viewerId: String)
    suspend fun setTypingState(conversationId: String, userId: String, isTyping: Boolean)
    suspend fun togglePinConversation(conversationId: String, userId: String): Result<Unit>
    suspend fun deleteConversationForUser(conversationId: String, userId: String): Result<Unit>

    // Friends
    suspend fun sendFriendRequest(requesterId: String, addresseeId: String): Result<FriendshipRecord>
    suspend fun acceptFriendRequest(friendshipId: String, actingUserId: String): Result<Unit>
    suspend fun rejectFriendRequest(friendshipId: String, actingUserId: String): Result<Unit>
    suspend fun cancelFriendRequest(friendshipId: String, actingUserId: String): Result<Unit>
    suspend fun removeFriend(friendshipId: String, actingUserId: String): Result<Unit>

    // Privacy, Online Presence & Notifications
    suspend fun updateOnlineStatus(userId: String, online: Boolean)
    suspend fun updatePrivacyLevel(userId: String, privacyLevel: MessagePrivacyLevel): Result<Unit>
    suspend fun updateNotificationPreferences(userId: String, prefs: NotificationPreferences): Result<Unit>
    suspend fun blockUser(blockerId: String, targetUserId: String): Result<Unit>
    suspend fun unblockUser(blockerId: String, targetUserId: String): Result<Unit>
    suspend fun reportMessage(reporterId: String, messageId: String, reason: String): Result<MessageReport>
    suspend fun markNotificationRead(notificationId: String, userId: String)
    suspend fun markAllNotificationsRead(userId: String)

    // Voice Call History
    val callHistory: Flow<List<CallRecord>>
    suspend fun logCallRecord(record: CallRecord): Result<CallRecord>

    // Admin Chat Management (RBAC: AdminPermission.MANAGE_CHAT)
    suspend fun updateChatPolicy(adminToken: String, policy: ChatPolicyConfig): Result<Unit>
    suspend fun reviewMessageReport(adminToken: String, reportId: String, newStatus: MessageReportStatus, adminNote: String, deleteReportedMessage: Boolean): Result<Unit>
    suspend fun setUserMessagingSuspension(adminToken: String, targetUserId: String, durationHours: Int?, permanent: Boolean, reasonAr: String, reasonEn: String): Result<Unit>
    suspend fun restoreUserMessaging(adminToken: String, targetUserId: String): Result<Unit>
    suspend fun purgeExpiredMessages(adminToken: String): Result<Int>
    suspend fun sendAdminBroadcastAnnouncement(adminToken: String, titleAr: String, titleEn: String, bodyAr: String, bodyEn: String): Result<Int>
    suspend fun sendAdminDirectOfficialMessage(adminToken: String, targetUserId: String, bodyText: String, asSupportThread: Boolean): Result<ChatMessage>
}

