package com.example.data.local

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface MessagingDao {
    // Conversations
    @Query("SELECT * FROM conversations ORDER BY lastMessageAt DESC")
    fun observeConversations(): Flow<List<ConversationEntity>>

    @Query("SELECT * FROM conversations WHERE id = :id LIMIT 1")
    suspend fun getConversationById(id: String): ConversationEntity?

    @Query("SELECT * FROM conversations")
    suspend fun getAllConversationsOnce(): List<ConversationEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertConversation(entity: ConversationEntity)

    // Messages
    @Query("SELECT * FROM chat_messages WHERE conversationId = :conversationId ORDER BY createdAt ASC")
    fun observeMessagesForConversation(conversationId: String): Flow<List<ChatMessageEntity>>

    @Query("SELECT COUNT(*) FROM chat_messages")
    fun observeTotalMessagesCount(): Flow<Int>

    @Query("SELECT * FROM chat_messages WHERE id = :id LIMIT 1")
    suspend fun getMessageById(id: String): ChatMessageEntity?

    @Query("SELECT * FROM chat_messages WHERE conversationId = :conversationId ORDER BY createdAt ASC")
    suspend fun getMessagesForConversationOnce(conversationId: String): List<ChatMessageEntity>

    @Query("SELECT * FROM chat_messages WHERE senderId = :senderId AND createdAt >= :sinceMs ORDER BY createdAt DESC")
    suspend fun getRecentMessagesBySender(senderId: String, sinceMs: Long): List<ChatMessageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMessage(entity: ChatMessageEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessages(items: List<ChatMessageEntity>)

    @Query("DELETE FROM chat_messages WHERE expiresAt > 0 AND expiresAt < :nowMs")
    suspend fun deleteExpiredMessages(nowMs: Long): Int

    // Friendships
    @Query("SELECT * FROM friendships ORDER BY updatedAt DESC")
    fun observeFriendships(): Flow<List<FriendshipEntity>>

    @Query("SELECT * FROM friendships WHERE id = :id LIMIT 1")
    suspend fun getFriendshipById(id: String): FriendshipEntity?

    @Query("SELECT * FROM friendships WHERE (requesterId = :userA AND addresseeId = :userB) OR (requesterId = :userB AND addresseeId = :userA) LIMIT 1")
    suspend fun findFriendshipBetween(userA: String, userB: String): FriendshipEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFriendship(entity: FriendshipEntity)

    @Query("DELETE FROM friendships WHERE id = :id")
    suspend fun deleteFriendshipById(id: String)

    // Blocked Users
    @Query("SELECT * FROM blocked_users ORDER BY createdAt DESC")
    fun observeBlockedUsers(): Flow<List<BlockedUserEntity>>

    @Query("SELECT * FROM blocked_users WHERE (blockerId = :userA AND blockedId = :userB) OR (blockerId = :userB AND blockedId = :userA) LIMIT 1")
    suspend fun findBlockBetween(userA: String, userB: String): BlockedUserEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBlock(entity: BlockedUserEntity)

    @Query("DELETE FROM blocked_users WHERE blockerId = :blockerId AND blockedId = :blockedId")
    suspend fun removeBlock(blockerId: String, blockedId: String)

    // User Chat Profiles
    @Query("SELECT * FROM user_chat_profiles")
    fun observeUserChatProfiles(): Flow<List<UserChatProfileEntity>>

    @Query("SELECT * FROM user_chat_profiles WHERE userId = :userId LIMIT 1")
    suspend fun getChatProfile(userId: String): UserChatProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertChatProfile(entity: UserChatProfileEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertChatProfiles(items: List<UserChatProfileEntity>)

    // Reports
    @Query("SELECT * FROM message_reports ORDER BY createdAt DESC")
    fun observeReports(): Flow<List<MessageReportEntity>>

    @Query("SELECT * FROM message_reports WHERE id = :id LIMIT 1")
    suspend fun getReportById(id: String): MessageReportEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertReport(entity: MessageReportEntity)

    // Notifications
    @Query("SELECT * FROM social_notifications ORDER BY createdAt DESC")
    fun observeNotifications(): Flow<List<SocialNotificationEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNotification(entity: SocialNotificationEntity)

    @Query("UPDATE social_notifications SET isRead = 1 WHERE id = :id AND targetUserId = :userId")
    suspend fun markNotificationRead(id: String, userId: String)

    @Query("UPDATE social_notifications SET isRead = 1 WHERE targetUserId = :userId")
    suspend fun markAllNotificationsRead(userId: String)

    // Admin Chat Policy
    @Query("SELECT * FROM chat_policy_config WHERE id = 'global_chat_policy' LIMIT 1")
    fun observeChatPolicy(): Flow<ChatPolicyConfigEntity?>

    @Query("SELECT * FROM chat_policy_config WHERE id = 'global_chat_policy' LIMIT 1")
    suspend fun getChatPolicyOnce(): ChatPolicyConfigEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertChatPolicy(entity: ChatPolicyConfigEntity)

    // Call History
    @Query("SELECT * FROM call_history ORDER BY startedAt DESC")
    fun observeAllCallHistory(): Flow<List<CallRecordEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCallRecord(entity: CallRecordEntity)
}

