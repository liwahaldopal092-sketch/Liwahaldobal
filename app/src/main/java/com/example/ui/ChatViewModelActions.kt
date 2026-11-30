package com.example.ui

import android.net.Uri
import com.example.AppContainer
import com.example.domain.model.*
import com.example.domain.repository.SendMessageRequest
import com.example.i18n.AppLanguage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch

class ChatViewModelActions(
    private val container: AppContainer,
    private val scope: CoroutineScope,
    private val stateProvider: () -> ClubUiState,
    private val statusBanner: MutableStateFlow<String?>
) {
    private val repo get() = container.messagingRepository
    private fun uid(): String = stateProvider().currentUser?.id.orEmpty()
    private fun adminToken(): String = stateProvider().activeAdminSession?.token.orEmpty()
    private fun isAr(): Boolean = stateProvider().language == AppLanguage.AR

    private suspend fun resolveCloudPeerUid(conversationId: String, myUid: String): String? {
        if (!container.isFirebaseAvailable || stateProvider().cloudAuthUid.isNullOrBlank()) return null
        if (conversationId.isBlank() || conversationId.startsWith("conv_support_")) return null
        val conv = container.database.messagingDao().getConversationById(conversationId)?.toDomain()
            ?: stateProvider().conversations.firstOrNull { it.id == conversationId }
            ?: return null
        val peer = conv.otherParticipantId(myUid)
        if (peer.isBlank() || peer == OFFICIAL_SUPPORT_USER_ID || peer == myUid) return null
        return peer
    }

    private fun feedback(res: Result<*>, okAr: String? = null, okEn: String? = null) {
        res.onSuccess {
            if (!okAr.isNullOrBlank() && !okEn.isNullOrBlank()) {
                statusBanner.value = if (isAr()) okAr else okEn
            }
        }.onFailure { err ->
            statusBanner.value = err.message ?: "Operation failed"
        }
    }

    suspend fun searchPlayers(query: String): List<PlayerAccount> {
        val currentId = uid()
        return repo.searchPlayers(query, currentId)
    }

    fun openDirectChat(targetUserId: String, onOpened: (String) -> Unit) {
        val me = uid()
        if (me.isBlank()) return
        scope.launch {
            repo.getOrCreateDirectConversation(me, targetUserId)
                .onSuccess { conv ->
                    if (container.isFirebaseAvailable && !stateProvider().cloudAuthUid.isNullOrBlank() && targetUserId != OFFICIAL_SUPPORT_USER_ID) {
                        container.productionRepository.getOrCreateCloudDirectChat(targetUserId)
                    }
                    onOpened(conv.id)
                }
                .onFailure { statusBanner.value = it.message }
        }
    }

    fun openOfficialSupport(onOpened: (String) -> Unit) {
        val me = uid()
        if (me.isBlank()) return
        scope.launch {
            repo.ensureOfficialSupportForUser(me)
                .onSuccess { onOpened(it.id) }
                .onFailure { statusBanner.value = it.message }
        }
    }

    fun sendTextMessage(conversationId: String, text: String, replyToId: String = "") {
        val me = uid()
        if (me.isBlank()) return
        scope.launch {
            val res = repo.sendMessage(
                SendMessageRequest(
                    conversationId = conversationId,
                    senderId = me,
                    type = MessageType.TEXT,
                    bodyText = text,
                    replyToMessageId = replyToId
                )
            )
            res.getOrNull()?.let { msg ->
                val peer = resolveCloudPeerUid(conversationId, me)
                if (peer != null) {
                    container.productionRepository.sendCloudDirectMessage(conversationId, peer, msg)
                        .onFailure { statusBanner.value = it.localizedMessage }
                }
            }
            feedback(res)
        }
    }

    fun sendStickerMessage(conversationId: String, sticker: StickerAsset, replyToId: String = "") {
        val me = uid()
        if (me.isBlank()) return
        scope.launch {
            val res = repo.sendMessage(
                SendMessageRequest(
                    conversationId = conversationId,
                    senderId = me,
                    type = MessageType.EMOJI_STICKER,
                    bodyText = if (isAr()) sticker.labelAr else sticker.labelEn,
                    stickerCode = sticker.code,
                    replyToMessageId = replyToId
                )
            )
            res.getOrNull()?.let { msg ->
                val peer = resolveCloudPeerUid(conversationId, me)
                if (peer != null) {
                    container.productionRepository.sendCloudDirectMessage(conversationId, peer, msg)
                }
            }
            feedback(res)
        }
    }

    fun sendMediaAttachment(
        conversationId: String,
        type: MessageType,
        uri: Uri? = null,
        localFilePath: String = "",
        displayName: String = "",
        caption: String = "",
        voiceDurationSec: Int = 0,
        replyToId: String = ""
    ) {
        val me = uid()
        if (me.isBlank()) return
        scope.launch {
            val res = repo.sendMessage(
                SendMessageRequest(
                    conversationId = conversationId,
                    senderId = me,
                    type = type,
                    bodyText = caption,
                    attachmentUri = uri,
                    attachmentLocalFilePath = localFilePath,
                    attachmentDisplayName = displayName,
                    voiceDurationSec = voiceDurationSec,
                    replyToMessageId = replyToId
                )
            )
            res.getOrNull()?.let { msg ->
                val peer = resolveCloudPeerUid(conversationId, me)
                if (peer != null) {
                    container.productionRepository.sendCloudDirectMessage(conversationId, peer, msg)
                }
            }
            feedback(res)
        }
    }

    fun sharePlayerProfile(conversationId: String, profileUserId: String, note: String = "") {
        val me = uid()
        if (me.isBlank()) return
        scope.launch {
            val res = repo.sendMessage(
                SendMessageRequest(
                    conversationId = conversationId,
                    senderId = me,
                    type = MessageType.PROFILE_SHARE,
                    bodyText = note,
                    sharedProfileUserId = profileUserId
                )
            )
            res.getOrNull()?.let { msg ->
                val peer = resolveCloudPeerUid(conversationId, me)
                if (peer != null) {
                    container.productionRepository.sendCloudDirectMessage(conversationId, peer, msg)
                }
            }
            feedback(res)
        }
    }

    fun sendChallengeInvite(conversationId: String, gameId: GameId, note: String = "") {
        val me = uid()
        if (me.isBlank()) return
        val roomCode = "DUEL-${(1000..9999).random()}"
        scope.launch {
            val res = repo.sendMessage(
                SendMessageRequest(
                    conversationId = conversationId,
                    senderId = me,
                    type = MessageType.CHALLENGE_INVITE,
                    bodyText = note.ifBlank {
                        if (isAr()) "تحدي 1 ضد 1 مباشر — انضم الآن!" else "Direct 1v1 Challenge — Accept to battle!"
                    },
                    gameId = gameId,
                    roomCode = roomCode
                )
            )
            res.getOrNull()?.let { msg ->
                val peer = resolveCloudPeerUid(conversationId, me)
                if (peer != null) {
                    container.productionRepository.sendCloudDirectMessage(conversationId, peer, msg)
                }
            }
            feedback(res, "تم إرسال تحدي 1v1", "1v1 Challenge sent!")
            if (res.isSuccess) com.example.ui.audio.ClubAudioEngine.playSfx(com.example.ui.audio.SfxCue.CHALLENGE)
        }
    }

    fun sendRoomInvite(conversationId: String, gameId: GameId, roomCode: String, note: String = "") {
        val me = uid()
        if (me.isBlank()) return
        val code = roomCode.trim().ifBlank { "RM-${(1000..9999).random()}" }
        scope.launch {
            val res = repo.sendMessage(
                SendMessageRequest(
                    conversationId = conversationId,
                    senderId = me,
                    type = MessageType.ROOM_LINK,
                    bodyText = note.ifBlank {
                        if (isAr()) "انضم إلى غرفة اللعب الخاصة #$code" else "Join game room #$code"
                    },
                    gameId = gameId,
                    roomCode = code
                )
            )
            res.getOrNull()?.let { msg ->
                val peer = resolveCloudPeerUid(conversationId, me)
                if (peer != null) {
                    container.productionRepository.sendCloudDirectMessage(conversationId, peer, msg)
                }
            }
            feedback(res, "تمت مشاركة رابط الغرفة", "Game room invite shared!")
        }
    }

    fun toggleReaction(messageId: String, emoji: String) {
        val me = uid()
        if (me.isBlank()) return
        scope.launch {
            val convId = container.database.messagingDao().getMessageById(messageId)?.conversationId.orEmpty()
            repo.toggleReaction(messageId, me, emoji)
            if (convId.isNotBlank() && resolveCloudPeerUid(convId, me) != null) {
                container.productionRepository.toggleCloudMessageReaction(convId, messageId, emoji)
            }
        }
    }

    fun deleteMessage(messageId: String, forEveryone: Boolean) {
        val me = uid()
        if (me.isBlank()) return
        scope.launch {
            val convId = container.database.messagingDao().getMessageById(messageId)?.conversationId.orEmpty()
            val res = repo.deleteMessage(messageId, me, forEveryone)
            if (res.isSuccess && forEveryone && convId.isNotBlank() && resolveCloudPeerUid(convId, me) != null) {
                container.productionRepository.deleteCloudMessage(convId, messageId)
            }
            feedback(res, "تم حذف الرسالة", "Message deleted")
        }
    }

    fun markConversationRead(conversationId: String) {
        val me = uid()
        if (me.isBlank()) return
        scope.launch {
            val unreadIds = if (container.isFirebaseAvailable && !stateProvider().cloudAuthUid.isNullOrBlank()) {
                container.database.messagingDao().observeMessagesForConversation(conversationId)
                    .firstOrNull()
                    ?.map { it.toDomain() }
                    ?.filter { it.senderId != me && it.deliveryStatus != MessageDeliveryStatus.READ }
                    ?.map { it.id }
                    .orEmpty()
            } else emptyList()
            repo.markConversationRead(conversationId, me)
            if (resolveCloudPeerUid(conversationId, me) != null) {
                container.productionRepository.markCloudChatRead(conversationId, unreadIds)
            }
        }
    }

    fun setTyping(conversationId: String, isTyping: Boolean) {
        val me = uid()
        if (me.isBlank()) return
        scope.launch {
            repo.setTypingState(conversationId, me, isTyping)
            if (resolveCloudPeerUid(conversationId, me) != null) {
                container.productionRepository.setCloudTypingState(conversationId, isTyping)
            }
        }
    }

    fun togglePinConversation(conversationId: String) {
        val me = uid()
        if (me.isBlank()) return
        scope.launch { feedback(repo.togglePinConversation(conversationId, me)) }
    }

    fun deleteConversationForMe(conversationId: String) {
        val me = uid()
        if (me.isBlank()) return
        scope.launch {
            feedback(repo.deleteConversationForUser(conversationId, me), "تم حذف المحادثة من صندوقك", "Conversation removed from your inbox")
        }
    }

    // Friends & Social Privacy
    fun sendFriendRequest(targetUserId: String) {
        val me = uid()
        if (me.isBlank()) return
        scope.launch {
            feedback(repo.sendFriendRequest(me, targetUserId), "تم إرسال طلب الصداقة", "Friend request sent")
        }
    }

    fun acceptFriendRequest(friendshipId: String) {
        val me = uid()
        if (me.isBlank()) return
        scope.launch {
            feedback(repo.acceptFriendRequest(friendshipId, me), "تم قبول الصداقة!", "Friend request accepted!")
        }
    }

    fun rejectFriendRequest(friendshipId: String) {
        val me = uid()
        if (me.isBlank()) return
        scope.launch {
            feedback(repo.rejectFriendRequest(friendshipId, me), "تم رفض الطلب", "Friend request rejected")
        }
    }

    fun cancelFriendRequest(friendshipId: String) {
        val me = uid()
        if (me.isBlank()) return
        scope.launch {
            feedback(repo.cancelFriendRequest(friendshipId, me), "تم إلغاء الطلب", "Request cancelled")
        }
    }

    fun removeFriend(friendshipId: String) {
        val me = uid()
        if (me.isBlank()) return
        scope.launch {
            feedback(repo.removeFriend(friendshipId, me), "تمت إزالة الصديق", "Friend removed")
        }
    }

    fun updatePrivacyLevel(level: MessagePrivacyLevel) {
        val me = uid()
        if (me.isBlank()) return
        scope.launch {
            feedback(repo.updatePrivacyLevel(me, level), "تم تحديث خصوصية الرسائل", "Messaging privacy updated")
        }
    }

    fun updateNotificationPrefs(prefs: NotificationPreferences) {
        val me = uid()
        if (me.isBlank()) return
        scope.launch {
            feedback(repo.updateNotificationPreferences(me, prefs), "تم حفظ تفضيلات الإشعارات", "Notification preferences saved")
        }
    }

    fun blockUser(targetUserId: String) {
        val me = uid()
        if (me.isBlank()) return
        scope.launch {
            feedback(repo.blockUser(me, targetUserId), "تم حظر اللاعب", "Player blocked")
        }
    }

    fun unblockUser(targetUserId: String) {
        val me = uid()
        if (me.isBlank()) return
        scope.launch {
            feedback(repo.unblockUser(me, targetUserId), "تم إلغاء الحظر", "Player unblocked")
        }
    }

    fun reportMessage(messageId: String, reason: String) {
        val me = uid()
        if (me.isBlank()) return
        scope.launch {
            feedback(repo.reportMessage(me, messageId, reason), "تم إرسال البلاغ للمشرفين", "Report submitted to moderation")
        }
    }

    fun markNotificationRead(id: String) {
        val me = uid()
        if (me.isBlank()) return
        scope.launch {
            repo.markNotificationRead(id, me)
            if (container.isFirebaseAvailable && !stateProvider().cloudAuthUid.isNullOrBlank()) {
                container.productionRepository.markCloudNotificationRead(id)
            }
        }
    }

    fun markAllNotificationsRead() {
        val me = uid()
        if (me.isBlank()) return
        scope.launch { repo.markAllNotificationsRead(me) }
    }

    // RBAC Admin Chat Controls
    fun adminUpdateChatPolicy(policy: ChatPolicyConfig) {
        scope.launch {
            feedback(repo.updateChatPolicy(adminToken(), policy), "تم حفظ سياسة الدردشة", "Chat policy saved")
        }
    }

    fun adminReviewReport(reportId: String, status: MessageReportStatus, note: String, deleteMsg: Boolean) {
        scope.launch {
            feedback(
                repo.reviewMessageReport(adminToken(), reportId, status, note, deleteMsg),
                "تم تحديث حالة البلاغ",
                "Report status updated"
            )
        }
    }

    fun adminSuspendMessaging(targetUserId: String, hours: Int?, permanent: Boolean, reason: String) {
        scope.launch {
            feedback(
                repo.setUserMessagingSuspension(adminToken(), targetUserId, hours, permanent, reason, reason),
                "تم تعليق الدردشة للاعب",
                "User messaging suspended"
            )
        }
    }

    fun adminRestoreMessaging(targetUserId: String) {
        scope.launch {
            feedback(repo.restoreUserMessaging(adminToken(), targetUserId), "تمت استعادة صلاحية الدردشة", "Messaging access restored")
        }
    }

    fun adminPurgeExpired() {
        scope.launch {
            repo.purgeExpiredMessages(adminToken())
                .onSuccess { count ->
                    statusBanner.value = if (isAr()) "تم تنظيف $count رسالة منتهية الصلاحية" else "Purged $count expired messages"
                }
                .onFailure { statusBanner.value = it.message }
        }
    }

    fun adminBroadcastAnnouncement(titleAr: String, titleEn: String, bodyAr: String, bodyEn: String) {
        scope.launch {
            repo.sendAdminBroadcastAnnouncement(adminToken(), titleAr, titleEn, bodyAr, bodyEn)
                .onSuccess { n ->
                    statusBanner.value = if (isAr()) "تم إرسال الإعلان الرسمي إلى $n لاعب" else "Official announcement sent to $n players"
                }
                .onFailure { statusBanner.value = it.message }
        }
    }

    fun adminSendSupportReply(targetUserId: String, text: String) {
        scope.launch {
            feedback(
                repo.sendAdminDirectOfficialMessage(adminToken(), targetUserId, text, asSupportThread = true),
                "تم إرسال الرد عبر قناة الدعم الرسمية",
                "Official support message sent"
            )
        }
    }
}
