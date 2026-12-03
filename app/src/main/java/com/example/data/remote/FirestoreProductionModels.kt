package com.example.data.remote

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.PropertyName
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class PlatformInitDoc(
    val initialized: Boolean = false,
    val superAdminUid: String = "",
    val superAdminEmail: String = "",
    @ServerTimestamp val initializedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "initialized" to initialized,
        "superAdminUid" to superAdminUid,
        "superAdminEmail" to superAdminEmail,
        "initializedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class AdminOperatorDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val email: String = "",
    val username: String = "",
    val displayName: String = "",
    val role: String = "ADMIN",
    @get:PropertyName("isPrimarySuperAdmin")
    @PropertyName("isPrimarySuperAdmin")
    val isPrimarySuperAdmin: Boolean = false,
    val active: Boolean = true,
    val permissions: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "userId" to userId,
        "email" to email,
        "username" to username,
        "displayName" to displayName,
        "role" to role,
        "isPrimarySuperAdmin" to isPrimarySuperAdmin,
        "active" to active,
        "permissions" to permissions,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class UserPublicProfileDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val username: String = "",
    val displayName: String = "",
    val avatarTag: String = "1V",
    val photoUrl: String? = null,
    val photoStoragePath: String? = null,
    val level: Long = 1L,
    val xp: Long = 0L,
    val eloRating: Long = 1200L,
    val wins: Long = 0L,
    val losses: Long = 0L,
    val winStreak: Long = 0L,
    val favoriteGame: String = "brain_duel",
    val online: Boolean = true,
    @ServerTimestamp val lastSeenAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun isEffectivelyOnline(nowMs: Long = System.currentTimeMillis()): Boolean {
        if (!online) return false
        val seenMs = lastSeenAt?.toDate()?.time ?: return true
        return (nowMs - seenMs) <= PRESENCE_STALE_TIMEOUT_MS
    }

    @Suppress("UNCHECKED_CAST")
    fun toCreateMap(): Map<String, Any> = mapOf(
        "userId" to userId,
        "username" to username,
        "displayName" to displayName,
        "avatarTag" to avatarTag,
        "photoUrl" to photoUrl,
        "photoStoragePath" to photoStoragePath,
        "level" to 1L,
        "xp" to 0L,
        "eloRating" to 1200L,
        "wins" to 0L,
        "losses" to 0L,
        "winStreak" to 0L,
        "favoriteGame" to favoriteGame,
        "online" to true,
        "lastSeenAt" to FieldValue.serverTimestamp(),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    ).filterValues { it != null } as Map<String, Any>

    companion object {
        const val PRESENCE_STALE_TIMEOUT_MS = 75_000L
    }
}

@Keep
@IgnoreExtraProperties
data class UserPrivateProfileDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val email: String = "",
    val phone: String? = null,
    val referralCode: String = "",
    val referredByCode: String? = null,
    val accountStatus: String = "ACTIVE",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    @Suppress("UNCHECKED_CAST")
    fun toCreateMap(): Map<String, Any> = mapOf(
        "userId" to userId,
        "email" to email,
        "phone" to phone?.takeIf { it.isNotBlank() },
        "referralCode" to referralCode,
        "referredByCode" to referredByCode?.takeIf { it.isNotBlank() },
        "accountStatus" to "ACTIVE",
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    ).filterValues { it != null } as Map<String, Any>
}

@Keep
@IgnoreExtraProperties
data class PlayerWalletDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val currentPoints: Long = 0L,
    val availablePoints: Long = 0L,
    val reservedPoints: Long = 0L,
    val totalEarned: Long = 0L,
    val totalSpent: Long = 0L,
    val purchasedPoints: Long = 0L,
    val promoPoints: Long = 0L,
    val competitionPoints: Long = 0L,
    val walletMode: String = "TEST",
    val mode: String = "SANDBOX_POINTS",
    val unit: String = "CLUB_POINTS",
    @get:PropertyName("isRealMoney")
    @PropertyName("isRealMoney")
    val isRealMoney: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun effectiveAvailablePoints(): Long =
        if (availablePoints == 0L && reservedPoints == 0L && currentPoints > 0L) {
            currentPoints.coerceAtLeast(0L)
        } else {
            availablePoints.coerceAtLeast(0L)
        }

    fun normalized(): PlayerWalletDoc =
        copy(
            currentPoints = currentPoints.coerceAtLeast(0L),
            availablePoints = effectiveAvailablePoints(),
            reservedPoints = reservedPoints.coerceAtLeast(0L)
        )

    fun toZeroCreateMap(uid: String): Map<String, Any> = mapOf(
        "userId" to uid,
        "currentPoints" to 0L,
        "availablePoints" to 0L,
        "reservedPoints" to 0L,
        "totalEarned" to 0L,
        "totalSpent" to 0L,
        "purchasedPoints" to 0L,
        "promoPoints" to 0L,
        "competitionPoints" to 0L,
        "walletMode" to "TEST",
        "mode" to "SANDBOX_POINTS",
        "unit" to "CLUB_POINTS",
        "isRealMoney" to false,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class WalletTransactionDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val txRef: String = "",
    val typeName: String = "",
    val amount: Long = 0L,
    val balanceBefore: Long = 0L,
    val balanceAfter: Long = 0L,
    val feeAmount: Long = 0L,
    val pointCategory: String = "COMPETITION",
    val description: String = "",
    val status: String = "COMPLETED",
    val walletMode: String = "TEST",
    val mode: String = "SANDBOX_POINTS",
    val unit: String = "CLUB_POINTS",
    @get:PropertyName("isRealMoney")
    @PropertyName("isRealMoney")
    val isRealMoney: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "userId" to userId,
        "txRef" to txRef,
        "typeName" to typeName,
        "amount" to amount,
        "balanceBefore" to balanceBefore,
        "balanceAfter" to balanceAfter,
        "feeAmount" to feeAmount,
        "pointCategory" to pointCategory,
        "description" to description,
        "status" to status,
        "walletMode" to "TEST",
        "mode" to "SANDBOX_POINTS",
        "unit" to "CLUB_POINTS",
        "isRealMoney" to false,
        "createdAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class MatchmakingTicketDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val username: String = "",
    val photoUrl: String? = null,
    val gameId: String = "",
    val mode: String = "PRACTICE",
    val playStyle: String = "REAL_TIME",
    val eloRating: Long = 1200L,
    val entryFee: Long = 0L,
    val status: String = "SEARCHING",
    val matchSessionId: String? = null,
    val opponentUid: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    @Suppress("UNCHECKED_CAST")
    fun toCreateSearchingMap(): Map<String, Any> = mapOf(
        "userId" to userId,
        "username" to username,
        "photoUrl" to photoUrl?.takeIf { it.isNotBlank() },
        "gameId" to gameId,
        "mode" to mode,
        "playStyle" to playStyle,
        "eloRating" to eloRating,
        "entryFee" to entryFee,
        "status" to "SEARCHING",
        "matchSessionId" to null,
        "opponentUid" to null,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    ).filterValues { it != null } as Map<String, Any>
}

@Keep
@IgnoreExtraProperties
data class MatchSessionDoc(
    @DocumentId val id: String = "",
    val hostUid: String = "",
    val guestUid: String = "",
    val hostUsername: String = "",
    val guestUsername: String = "",
    val participantUids: List<String> = emptyList(),
    val gameId: String = "",
    val mode: String = "PRACTICE",
    val playStyle: String = "REAL_TIME",
    val entryFeePerPlayer: Long = 0L,
    val totalPool: Long = 0L,
    val platformFee: Long = 0L,
    val winnerReward: Long = 0L,
    val status: String = "PREPARING",
    val hostReady: Boolean = false,
    val guestReady: Boolean = false,
    val hostScore: Long = 0L,
    val guestScore: Long = 0L,
    val hostSubmitted: Boolean = false,
    val guestSubmitted: Boolean = false,
    val winnerUid: String? = null,
    val stateSeq: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    @Suppress("UNCHECKED_CAST")
    fun toCreatePreparingMap(): Map<String, Any> = mapOf(
        "hostUid" to hostUid,
        "guestUid" to guestUid,
        "hostUsername" to hostUsername,
        "guestUsername" to guestUsername,
        "participantUids" to participantUids,
        "gameId" to gameId,
        "mode" to mode,
        "playStyle" to playStyle,
        "entryFeePerPlayer" to entryFeePerPlayer,
        "totalPool" to totalPool,
        "platformFee" to platformFee,
        "winnerReward" to winnerReward,
        "status" to "PREPARING",
        "hostReady" to false,
        "guestReady" to false,
        "hostScore" to 0L,
        "guestScore" to 0L,
        "hostSubmitted" to false,
        "guestSubmitted" to false,
        "winnerUid" to null,
        "stateSeq" to 0L,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    ).filterValues { it != null } as Map<String, Any>
}

@Keep
@IgnoreExtraProperties
data class MatchEventDoc(
    @DocumentId val id: String = "",
    val senderUid: String = "",
    val participantUids: List<String> = emptyList(),
    val eventType: String = "",
    val seq: Long = 0L,
    val score: Long = 0L,
    val payload: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "senderUid" to senderUid,
        "participantUids" to participantUids,
        "eventType" to eventType,
        "seq" to seq,
        "score" to score,
        "payload" to payload,
        "createdAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class PlatformConfigDoc(
    @DocumentId val id: String = "",
    val configType: String = "",
    val updatedBy: String = "",
    val payloadJson: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class DirectChatThreadDoc(
    @DocumentId val id: String = "",
    val participantUids: List<String> = emptyList(),
    val lastMessagePreview: String = "",
    val lastMessageType: String? = null,
    val lastSenderId: String = "",
    val unreadByUids: List<String> = emptyList(),
    val typingUserId: String? = null,
    @ServerTimestamp val typingUpdatedAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class DirectChatMessageDoc(
    @DocumentId val id: String = "",
    val senderId: String = "",
    val senderUsername: String = "",
    val participantUids: List<String> = emptyList(),
    val messageType: String = "TEXT",
    val bodyText: String = "",
    val stickerCode: String? = null,
    val gameId: String? = null,
    val roomCode: String? = null,
    val sharedProfileUserId: String? = null,
    val sharedProfileSummary: String? = null,
    val replyToMessageId: String? = null,
    val replyToPreview: String? = null,
    val readByUids: List<String> = emptyList(),
    val reactions: Map<String, String> = emptyMap(),
    val deletedBySender: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CallSessionDoc(
    @DocumentId val id: String = "",
    val callerId: String = "",
    val calleeId: String = "",
    val callerName: String = "",
    val calleeName: String = "",
    val participantUids: List<String> = emptyList(),
    val status: String = "RINGING",
    val sdpOffer: String? = null,
    val sdpAnswer: String? = null,
    val endedBy: String? = null,
    val endReason: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    @Suppress("UNCHECKED_CAST")
    fun toCreateMap(): Map<String, Any> = mapOf(
        "callerId" to callerId,
        "calleeId" to calleeId,
        "callerName" to callerName.take(60).ifBlank { "Player" },
        "calleeName" to calleeName.take(60).ifBlank { "Player" },
        "participantUids" to participantUids,
        "status" to "RINGING",
        "sdpOffer" to sdpOffer?.take(16384),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    ).filterValues { it != null } as Map<String, Any>
}

@Keep
@IgnoreExtraProperties
data class IceCandidateDoc(
    @DocumentId val id: String = "",
    val senderId: String = "",
    val participantUids: List<String> = emptyList(),
    val sdpMid: String = "",
    val sdpMLineIndex: Long = 0L,
    val candidate: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "senderId" to senderId,
        "participantUids" to participantUids,
        "sdpMid" to sdpMid.take(64),
        "sdpMLineIndex" to sdpMLineIndex.coerceAtLeast(0L),
        "candidate" to candidate.take(2048),
        "createdAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class TestTopUpRequestDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val username: String = "",
    val amount: Long = 0L,
    val note: String = "",
    val status: String = "PENDING_REVIEW",
    val walletMode: String = "TEST",
    val mode: String = "SANDBOX_POINTS",
    val unit: String = "CLUB_POINTS",
    @get:PropertyName("isRealMoney")
    @PropertyName("isRealMoney")
    val isRealMoney: Boolean = false,
    val reviewedBy: String? = null,
    val reviewNote: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
    @ServerTimestamp val reviewedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AdminAuditLogDoc(
    @DocumentId val id: String = "",
    val actorUserId: String = "",
    val actorRole: String = "ADMIN",
    val action: String = "",
    val targetType: String = "",
    val targetId: String = "",
    val details: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class UserNotificationDoc(
    @DocumentId val id: String = "",
    val targetUserId: String = "",
    val category: String = "WALLET_UPDATE",
    val titleAr: String = "",
    val titleEn: String = "",
    val bodyAr: String = "",
    val bodyEn: String = "",
    val referenceId: String = "",
    @get:PropertyName("isRead")
    @PropertyName("isRead")
    val isRead: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null
)

sealed interface OnlineMatchSettlementResult {
    data class Settled(
        val matchId: String,
        val winnerUid: String?,
        val draw: Boolean,
        val winnerReward: Int,
        val platformFee: Int
    ) : OnlineMatchSettlementResult

    data class AwaitingConfirmation(
        val matchId: String,
        val confirmationDeadlineMs: Long = 0L
    ) : OnlineMatchSettlementResult

    data class Disputed(
        val matchId: String,
        val reason: String
    ) : OnlineMatchSettlementResult

    data class Cancelled(val matchId: String) : OnlineMatchSettlementResult
}

data class AdminUsersPage(
    val users: List<com.example.domain.model.PlayerAccount>,
    val lastSnapshot: com.google.firebase.firestore.DocumentSnapshot?,
    val hasMore: Boolean
)
