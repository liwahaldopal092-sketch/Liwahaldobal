package com.example.data.remote

import android.content.Context
import android.util.Log
import androidx.room.withTransaction
import com.example.R
import com.example.data.local.*
import com.example.domain.economy.CompetitionEconomy
import com.example.domain.model.*
import com.example.domain.security.AdminPermission
import com.example.domain.security.AdminPermissionMatrix
import com.example.domain.security.PasswordHasher
import com.example.domain.security.ReferralCodeGenerator
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot.ServerTimestampBehavior
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import org.json.JSONObject
import java.util.UUID

sealed interface JoinQueueOutcome {
    data class Searching(val ticketId: String) : JoinQueueOutcome
    data class Matched(
        val matchSessionId: String,
        val opponentUid: String,
        val opponentUsername: String,
        val opponentRating: Int,
        val isHost: Boolean
    ) : JoinQueueOutcome
}

data class RemoteSessionSnapshot(
    val uid: String = "",
    val platformInitLoaded: Boolean = false,
    val platformInit: PlatformInitDoc? = null,
    val profileLoaded: Boolean = false,
    val publicProfile: UserPublicProfileDoc? = null,
    val privateProfile: UserPrivateProfileDoc? = null,
    val adminOperator: AdminOperatorDoc? = null,
    val wallet: PlayerWalletDoc? = null
)

class FirebaseProductionRepository(
    private val db: FirebaseFirestore,
    private val roomDb: OneVOneDatabase,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context, roomDb: OneVOneDatabase) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        ),
        roomDb
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Google Sign-In required before accessing Firestore.")

    private fun sanitizeDocId(raw: String): String =
        raw.trim().replace(Regex("[^a-zA-Z0-9_\\-]"), "_").ifBlank { "id" }.take(120)

    fun directChatIdFor(uidA: String, uidB: String): String {
        val sorted = listOf(sanitizeDocId(uidA), sanitizeDocId(uidB)).sorted()
        return "conv_${sorted[0]}__${sorted[1]}".take(120)
    }

    // ==================== REAL-TIME OBSERVERS ====================

    fun observePlatformInit(): Flow<Pair<Boolean, PlatformInitDoc?>> {
        if (auth.currentUser?.uid.isNullOrBlank()) return flowOf(false to null)
        return db.collection("config").document("platform_init")
            .snapshots()
            .map { snap ->
                val doc = if (snap.exists()) {
                    snap.toObject(PlatformInitDoc::class.java, ServerTimestampBehavior.ESTIMATE)
                } else null
                true to doc
            }
    }

    fun observePlatformConfigs(): Flow<List<PlatformConfigDoc>> {
        if (auth.currentUser?.uid.isNullOrBlank()) return flowOf(emptyList())
        return db.collection("platform_config")
            .limit(50)
            .snapshots()
            .map { snap ->
                snap.toObjects(PlatformConfigDoc::class.java, ServerTimestampBehavior.ESTIMATE)
            }
    }

    private suspend fun fetchPlayerEloRating(uid: String, fallback: Int = 1200): Int {
        val cleanUid = sanitizeDocId(uid)
        if (cleanUid.isBlank()) return fallback
        return try {
            val snap = db.collection("users_public").document(cleanUid).get().await()
            (snap.getLong("eloRating") ?: fallback.toLong()).toInt().coerceIn(100, 5000)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            fallback
        }
    }

    fun isBootstrappedOwnerEmail(email: String?): Boolean =
        Companion.isBootstrappedOwnerEmail(email)

    fun currentUserVerifiedEmail(): String? =
        auth.currentUser?.takeIf { it.isEmailVerified }?.email?.trim()

    fun isCurrentUserBootstrappedOwner(): Boolean =
        isBootstrappedOwnerEmail(currentUserVerifiedEmail())

    fun parseAdminRole(rawRole: String?): AdminRole =
        Companion.parseAdminRole(rawRole)

    fun parseCustomPermissionsCsv(
        rawPermissions: List<String>?,
        effectiveRole: AdminRole,
        isPrimarySuperAdmin: Boolean
    ): String? =
        Companion.parseCustomPermissionsCsv(rawPermissions, effectiveRole, isPrimarySuperAdmin)

    fun observeAdminOperator(uid: String): Flow<AdminOperatorDoc?> {
        if (uid.isBlank() || auth.currentUser?.uid.isNullOrBlank()) return flowOf(null)
        return db.collection("admins").document(uid)
            .snapshots()
            .map { snap ->
                if (snap.exists()) {
                    snap.toObject(AdminOperatorDoc::class.java, ServerTimestampBehavior.ESTIMATE)
                } else null
            }
    }

    fun observeAllAdmins(): Flow<List<AdminOperatorDoc>> {
        if (auth.currentUser?.uid.isNullOrBlank()) return flowOf(emptyList())
        return db.collection("admins")
            .limit(100)
            .snapshots()
            .map { snap ->
                snap.toObjects(AdminOperatorDoc::class.java, ServerTimestampBehavior.ESTIMATE)
            }
    }

    fun observePublicProfile(uid: String): Flow<Pair<Boolean, UserPublicProfileDoc?>> {
        if (uid.isBlank() || auth.currentUser?.uid.isNullOrBlank()) return flowOf(false to null)
        return db.collection("users_public").document(uid)
            .snapshots()
            .map { snap ->
                val doc = if (snap.exists()) {
                    snap.toObject(UserPublicProfileDoc::class.java, ServerTimestampBehavior.ESTIMATE)
                } else null
                true to doc
            }
    }

    fun observePrivateProfile(uid: String): Flow<UserPrivateProfileDoc?> {
        if (uid.isBlank() || auth.currentUser?.uid.isNullOrBlank()) return flowOf(null)
        return db.collection("users_private").document(uid)
            .snapshots()
            .map { snap ->
                if (snap.exists()) {
                    snap.toObject(UserPrivateProfileDoc::class.java, ServerTimestampBehavior.ESTIMATE)
                } else null
            }
    }

    fun observeWallet(uid: String): Flow<PlayerWalletDoc?> {
        if (uid.isBlank() || auth.currentUser?.uid.isNullOrBlank()) return flowOf(null)
        return db.collection("wallets").document(uid)
            .snapshots()
            .map { snap ->
                if (snap.exists()) {
                    snap.toObject(PlayerWalletDoc::class.java, ServerTimestampBehavior.ESTIMATE)?.normalized()
                } else null
            }
    }

    fun observeTransactions(uid: String): Flow<List<WalletTransactionDoc>> {
        if (uid.isBlank() || auth.currentUser?.uid.isNullOrBlank()) return flowOf(emptyList())
        return db.collection("wallets").document(uid).collection("transactions")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(100)
            .snapshots()
            .map { snap ->
                snap.toObjects(WalletTransactionDoc::class.java, ServerTimestampBehavior.ESTIMATE)
            }
    }

    fun observeOnlineLeaderboard(): Flow<List<UserPublicProfileDoc>> {
        if (auth.currentUser?.uid.isNullOrBlank()) return flowOf(emptyList())
        return db.collection("users_public")
            .limit(1000)
            .snapshots()
            .map { snap ->
                snap.toObjects(UserPublicProfileDoc::class.java, ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.eloRating }
            }
    }

    fun observeQueueTicket(gameId: GameId, uid: String): Flow<MatchmakingTicketDoc?> {
        if (uid.isBlank() || auth.currentUser?.uid.isNullOrBlank()) return flowOf(null)
        return db.collection("matchmaking_queue").document("${gameId.code}_$uid")
            .snapshots()
            .map { snap ->
                if (snap.exists()) {
                    snap.toObject(MatchmakingTicketDoc::class.java, ServerTimestampBehavior.ESTIMATE)
                } else null
            }
    }

    fun observeActiveMatch(matchId: String): Flow<MatchSessionDoc?> {
        if (matchId.isBlank() || auth.currentUser?.uid.isNullOrBlank()) return flowOf(null)
        return db.collection("match_sessions").document(matchId)
            .snapshots()
            .map { snap ->
                if (snap.exists()) {
                    snap.toObject(MatchSessionDoc::class.java, ServerTimestampBehavior.ESTIMATE)
                } else null
            }
    }

    fun observeMatchEvents(matchId: String): Flow<List<MatchEventDoc>> {
        val uid = auth.currentUser?.uid
        if (matchId.isBlank() || uid.isNullOrBlank()) return flowOf(emptyList())
        return db.collection("match_sessions").document(matchId).collection("events")
            .whereArrayContains("participantUids", uid)
            .limit(200)
            .snapshots()
            .map { snap ->
                snap.toObjects(MatchEventDoc::class.java, ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.seq }
            }
    }

    fun observeDirectChats(uid: String): Flow<List<DirectChatThreadDoc>> {
        if (uid.isBlank() || auth.currentUser?.uid.isNullOrBlank()) return flowOf(emptyList())
        return db.collection("direct_chats")
            .whereArrayContains("participantUids", uid)
            .limit(100)
            .snapshots()
            .map { snap ->
                snap.toObjects(DirectChatThreadDoc::class.java, ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.updatedAt?.toDate()?.time ?: 0L }
            }
    }

    fun observeDirectMessages(chatId: String): Flow<List<DirectChatMessageDoc>> {
        val uid = auth.currentUser?.uid
        if (chatId.isBlank() || uid.isNullOrBlank()) return flowOf(emptyList())
        return db.collection("direct_chats").document(chatId).collection("messages")
            .whereArrayContains("participantUids", uid)
            .limit(200)
            .snapshots()
            .map { snap ->
                snap.toObjects(DirectChatMessageDoc::class.java, ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.createdAt?.toDate()?.time ?: 0L }
            }
    }

    fun observeIncomingCalls(uid: String): Flow<List<CallSessionDoc>> {
        if (uid.isBlank() || auth.currentUser?.uid.isNullOrBlank()) return flowOf(emptyList())
        return db.collection("call_sessions")
            .whereArrayContains("participantUids", uid)
            .limit(20)
            .snapshots()
            .map { snap ->
                val nowMs = System.currentTimeMillis()
                snap.toObjects(CallSessionDoc::class.java, ServerTimestampBehavior.ESTIMATE)
                    .filter { doc ->
                        val createdMs = doc.createdAt?.toDate()?.time
                        doc.calleeId == uid &&
                            doc.status == "RINGING" &&
                            (createdMs == null || (nowMs - createdMs) in 0L..120_000L)
                    }
                    .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
            }
    }

    fun observeCallSession(callId: String): Flow<CallSessionDoc?> {
        if (callId.isBlank() || auth.currentUser?.uid.isNullOrBlank()) return flowOf(null)
        return db.collection("call_sessions").document(callId)
            .snapshots()
            .map { snap ->
                if (snap.exists()) {
                    snap.toObject(CallSessionDoc::class.java, ServerTimestampBehavior.ESTIMATE)
                } else null
            }
    }

    fun observeCallIceCandidates(callId: String): Flow<List<IceCandidateDoc>> {
        val uid = auth.currentUser?.uid
        if (callId.isBlank() || uid.isNullOrBlank()) return flowOf(emptyList())
        return db.collection("call_sessions").document(callId).collection("candidates")
            .whereArrayContains("participantUids", uid)
            .limit(200)
            .snapshots()
            .map { snap ->
                snap.toObjects(IceCandidateDoc::class.java, ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.createdAt?.toDate()?.time ?: 0L }
            }
    }

    // ==================== PRESENCE HEARTBEAT ====================

    suspend fun setPresenceOnline(online: Boolean): Result<Unit> {
        val uid = auth.currentUser?.uid?.takeIf { it.isNotBlank() } ?: return Result.success(Unit)
        val path = "users_public/$uid"
        return try {
            val pubSnap = db.document(path).get().await()
            if (pubSnap.exists()) {
                db.document(path).update(
                    mapOf(
                        "online" to online,
                        "lastSeenAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            val nowMs = System.currentTimeMillis()
            val prevChatProfile = roomDb.messagingDao().getChatProfile(uid)?.toDomain() ?: UserChatProfile(userId = uid)
            roomDb.messagingDao().upsertChatProfile(
                UserChatProfileEntity.fromDomain(
                    prevChatProfile.copy(isOnline = online, lastSeenAt = nowMs)
                )
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // ==================== ADMIN & PLAYER INITIALIZATION ====================

    suspend fun initializeFirstSuperAdmin(
        displayName: String,
        usernameInput: String,
        vaultPassphrase: String
    ): Result<Unit> {
        val currentPath = "config/platform_init"
        return try {
            val user = auth.currentUser
                ?: throw IllegalStateException("Google Sign-In required first.")
            val uid = user.uid
            val email = user.email?.trim().orEmpty()
            require(email.length >= 5) { "Verified Google email address is required." }

            val cleanUsername = usernameInput.trim().replace(" ", "_")
            require(cleanUsername.length in 3..30) { "Username must be 3–30 characters." }
            val cleanDisplay = displayName.trim().ifBlank { cleanUsername }.take(60)
            require(cleanDisplay.length >= 2) { "Display name must be at least 2 characters." }

            val existingInit = db.collection("config").document("platform_init").get().await()
            if (existingInit.exists()) {
                return Result.failure(IllegalStateException("Platform administrator is already initialized."))
            }

            val allPerms = AdminPermissionMatrix.permissionsFor(AdminRole.SUPER_ADMIN)
                .map { it.name }
                .take(32)
            val initDoc = PlatformInitDoc(
                initialized = true,
                superAdminUid = uid,
                superAdminEmail = email
            )
            val adminDoc = AdminOperatorDoc(
                userId = uid,
                email = email,
                username = cleanUsername,
                displayName = cleanDisplay,
                role = AdminRole.SUPER_ADMIN.name,
                isPrimarySuperAdmin = true,
                active = true,
                permissions = allPerms
            )
            val tag = cleanUsername.take(2).uppercase().ifBlank { "SA" }
            val pubDoc = UserPublicProfileDoc(
                userId = uid,
                username = cleanUsername,
                displayName = cleanDisplay,
                avatarTag = tag,
                photoUrl = user.photoUrl?.toString(),
                favoriteGame = GameId.BRAIN_DUEL.code
            )
            val privDoc = UserPrivateProfileDoc(
                userId = uid,
                email = email,
                referralCode = ReferralCodeGenerator.generate(cleanUsername)
            )
            val walletDoc = PlayerWalletDoc(userId = uid)

            val batch = db.batch()
            batch.set(db.collection("config").document("platform_init"), initDoc.toCreateMap())
            batch.set(db.collection("admins").document(uid), adminDoc.toCreateMap())
            batch.set(db.collection("users_public").document(uid), pubDoc.toCreateMap())
            batch.set(db.collection("users_private").document(uid), privDoc.toCreateMap())
            batch.set(db.collection("wallets").document(uid), walletDoc.toZeroCreateMap(uid))
            batch.commit().await()

            val salt = if (vaultPassphrase.isNotBlank()) PasswordHasher.generateSaltHex() else ""
            val hash = if (vaultPassphrase.isNotBlank()) PasswordHasher.hashPassword(vaultPassphrase, salt) else ""
            syncCloudAccountToRoom(
                uid = uid,
                pub = pubDoc,
                priv = privDoc,
                wallet = walletDoc,
                adminOp = adminDoc,
                optionalPasswordSalt = salt,
                optionalPasswordHash = hash,
                grantAdminSession = true
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, currentPath)
            Result.failure(e)
        }
    }

    suspend fun registerProductionPlayer(
        usernameInput: String,
        displayNameInput: String,
        phoneInput: String,
        favoriteGame: GameId,
        referralCodeInput: String?,
        avatarPhotoUrl: String?
    ): Result<Unit> {
        var docPath = "users_public"
        return try {
            val user = auth.currentUser
                ?: throw IllegalStateException("Google Sign-In required first.")
            val uid = user.uid
            val email = user.email?.trim().orEmpty().ifBlank { "$uid@google.user" }
            val cleanUsername = usernameInput.trim().replace(" ", "_")
            require(cleanUsername.length in 3..30) { "Username must be 3–30 characters." }
            val cleanDisplay = displayNameInput.trim().ifBlank { cleanUsername }.take(60)
            val cleanPhone = phoneInput.trim().replace(" ", "").takeIf { it.isNotBlank() }
            val refInput = referralCodeInput?.trim()?.uppercase()?.takeIf { it.isNotBlank() }

            // Enforce unique username across users_public
            val existingUsernames = db.collection("users_public")
                .whereEqualTo("username", cleanUsername)
                .limit(2)
                .get()
                .await()
            if (existingUsernames.documents.any { it.id != uid }) {
                return Result.failure(IllegalStateException("Username already exists"))
            }

            docPath = "users_public/$uid"
            val pubSnap = db.collection("users_public").document(uid).get().await()
            val privSnap = db.collection("users_private").document(uid).get().await()
            val walletSnap = db.collection("wallets").document(uid).get().await()
            val existingAdmin = try {
                db.collection("admins").document(uid).get().await()
                    .toObject(AdminOperatorDoc::class.java, ServerTimestampBehavior.ESTIMATE)
            } catch (_: Exception) {
                null
            }

            val existingPub = if (pubSnap.exists()) {
                pubSnap.toObject(UserPublicProfileDoc::class.java, ServerTimestampBehavior.ESTIMATE)
            } else null
            val existingPriv = if (privSnap.exists()) {
                privSnap.toObject(UserPrivateProfileDoc::class.java, ServerTimestampBehavior.ESTIMATE)
            } else null
            val existingWallet = if (walletSnap.exists()) {
                walletSnap.toObject(PlayerWalletDoc::class.java, ServerTimestampBehavior.ESTIMATE)?.normalized()
            } else null

            val pubDoc = existingPub?.copy(
                username = cleanUsername,
                displayName = cleanDisplay,
                avatarTag = cleanUsername.take(2).uppercase().ifBlank { existingPub.avatarTag },
                photoUrl = avatarPhotoUrl?.takeIf { it.length <= 500 } ?: existingPub.photoUrl,
                favoriteGame = favoriteGame.code,
                online = true
            ) ?: UserPublicProfileDoc(
                userId = uid,
                username = cleanUsername,
                displayName = cleanDisplay,
                avatarTag = cleanUsername.take(2).uppercase().ifBlank { "1V" },
                photoUrl = avatarPhotoUrl?.takeIf { it.length <= 500 },
                favoriteGame = favoriteGame.code
            )
            val privDoc = existingPriv ?: UserPrivateProfileDoc(
                userId = uid,
                email = email,
                phone = cleanPhone,
                referralCode = ReferralCodeGenerator.generate(cleanUsername),
                referredByCode = refInput
            )
            val walletDoc = existingWallet ?: PlayerWalletDoc(userId = uid)

            val batch = db.batch()
            if (existingPub == null) {
                batch.set(db.collection("users_public").document(uid), pubDoc.toCreateMap())
            } else {
                val updates = mutableMapOf<String, Any>(
                    "username" to cleanUsername,
                    "displayName" to cleanDisplay,
                    "avatarTag" to pubDoc.avatarTag,
                    "favoriteGame" to favoriteGame.code,
                    "online" to true,
                    "lastSeenAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (!pubDoc.photoUrl.isNullOrBlank()) updates["photoUrl"] = pubDoc.photoUrl
                batch.update(db.collection("users_public").document(uid), updates)
            }
            if (existingPriv == null) {
                batch.set(db.collection("users_private").document(uid), privDoc.toCreateMap())
            } else if (!cleanPhone.isNullOrBlank() || !refInput.isNullOrBlank()) {
                val privUpdates = mutableMapOf<String, Any>("updatedAt" to FieldValue.serverTimestamp())
                if (!cleanPhone.isNullOrBlank()) privUpdates["phone"] = cleanPhone
                if (!refInput.isNullOrBlank() && existingPriv.referredByCode.isNullOrBlank()) {
                    privUpdates["referredByCode"] = refInput
                }
                batch.update(db.collection("users_private").document(uid), privUpdates)
            }
            if (existingWallet == null) {
                batch.set(db.collection("wallets").document(uid), walletDoc.toZeroCreateMap(uid))
            }
            batch.commit().await()

            syncCloudAccountToRoom(
                uid = uid,
                pub = pubDoc,
                priv = privDoc,
                wallet = walletDoc,
                adminOp = existingAdmin,
                grantAdminSession = existingAdmin?.active == true
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateCloudProfile(
        displayName: String,
        phone: String,
        favoriteGame: GameId,
        photoUrl: String?
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not authenticated"))
        val pubPath = "users_public/$uid"
        return try {
            val cleanDisplay = displayName.trim().take(60)
            require(cleanDisplay.isNotBlank()) { "Display name cannot be blank" }
            val pubUpdates = mutableMapOf<String, Any>(
                "displayName" to cleanDisplay,
                "favoriteGame" to favoriteGame.code,
                "online" to true,
                "lastSeenAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (!photoUrl.isNullOrBlank() && photoUrl.length <= 500) {
                pubUpdates["photoUrl"] = photoUrl
            }
            db.collection("users_public").document(uid).update(pubUpdates).await()

            val cleanPhone = phone.trim().replace(" ", "")
            val privUpdates = mutableMapOf<String, Any>(
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (cleanPhone.isNotBlank()) {
                privUpdates["phone"] = cleanPhone
            }
            db.collection("users_private").document(uid).update(privUpdates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, pubPath)
            Result.failure(e)
        }
    }

    // ==================== ADMIN WALLET ADJUSTMENT ====================

    suspend fun adminAdjustPlayerWallet(
        playerId: String,
        category: PointCategory,
        delta: Int,
        reasonEn: String
    ): Result<Unit> {
        val cleanId = playerId.trim()
        val path = "wallets/$cleanId"
        return try {
            requireUserId()
            require(cleanId.isNotBlank()) { "Player ID is required" }
            val walletRef = db.collection("wallets").document(cleanId)
            val txId = "adm_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(4)}"
            val txRef = walletRef.collection("transactions").document(txId)

            val updatedWallet = db.runTransaction { tx ->
                val snap = tx.get(walletRef)
                val existing = if (snap.exists()) {
                    snap.toObject(PlayerWalletDoc::class.java, ServerTimestampBehavior.ESTIMATE)?.normalized()
                } else null
                val curPts = existing?.currentPoints ?: 0L
                val resPts = existing?.reservedPoints ?: 0L
                val nextCur = (curPts + delta.toLong()).coerceAtLeast(resPts).coerceAtLeast(0L)
                val nextAvail = (nextCur - resPts).coerceAtLeast(0L)
                val earned = (existing?.totalEarned ?: 0L) + if (delta > 0) delta.toLong() else 0L
                val spent = (existing?.totalSpent ?: 0L) + if (delta < 0) (-delta).toLong() else 0L
                val purchased = ((existing?.purchasedPoints ?: 0L) + if (category == PointCategory.PURCHASED) delta.toLong() else 0L).coerceAtLeast(0L)
                val promo = ((existing?.promoPoints ?: 0L) + if (category == PointCategory.PROMO) delta.toLong() else 0L).coerceAtLeast(0L)
                val comp = ((existing?.competitionPoints ?: 0L) + if (category == PointCategory.COMPETITION) delta.toLong() else 0L).coerceAtLeast(0L)

                if (!snap.exists()) {
                    tx.set(
                        walletRef,
                        mapOf(
                            "userId" to cleanId,
                            "currentPoints" to nextCur,
                            "availablePoints" to nextAvail,
                            "reservedPoints" to resPts,
                            "totalEarned" to earned,
                            "totalSpent" to spent,
                            "purchasedPoints" to purchased,
                            "promoPoints" to promo,
                            "competitionPoints" to comp,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                } else {
                    tx.update(
                        walletRef,
                        mapOf(
                            "currentPoints" to nextCur,
                            "availablePoints" to nextAvail,
                            "reservedPoints" to resPts,
                            "totalEarned" to earned,
                            "totalSpent" to spent,
                            "purchasedPoints" to purchased,
                            "promoPoints" to promo,
                            "competitionPoints" to comp,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }

                val txDoc = WalletTransactionDoc(
                    userId = cleanId,
                    txRef = "TX-ADM-${txId.takeLast(8).uppercase()}",
                    typeName = TxType.ADMIN_ADJUSTMENT.name,
                    amount = delta.toLong(),
                    balanceBefore = curPts,
                    balanceAfter = nextCur,
                    feeAmount = 0L,
                    pointCategory = category.name,
                    description = reasonEn.trim().ifBlank { "Admin adjustment" }.take(240),
                    status = TxStatus.COMPLETED.name
                )
                tx.set(txRef, txDoc.toCreateMap())
                PlayerWalletDoc(
                    id = cleanId,
                    userId = cleanId,
                    currentPoints = nextCur,
                    availablePoints = nextAvail,
                    reservedPoints = resPts,
                    totalEarned = earned,
                    totalSpent = spent,
                    purchasedPoints = purchased,
                    promoPoints = promo,
                    competitionPoints = comp
                )
            }.await()

            if (cleanId == auth.currentUser?.uid) {
                roomDb.walletDao().upsertWallet(
                    WalletStateEntity(
                        id = cleanId,
                        userId = cleanId,
                        currentPoints = updatedWallet.currentPoints.toInt(),
                        availablePoints = updatedWallet.availablePoints.toInt(),
                        reservedPoints = updatedWallet.reservedPoints.toInt(),
                        totalEarned = updatedWallet.totalEarned.toInt(),
                        totalSpent = updatedWallet.totalSpent.toInt(),
                        platformCommissionPool = 0,
                        purchasedPoints = updatedWallet.purchasedPoints.toInt(),
                        promoPoints = updatedWallet.promoPoints.toInt(),
                        competitionPoints = updatedWallet.competitionPoints.toInt()
                    )
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // ==================== CLOUD ADMIN OPERATOR & STATUS SYNC ====================

    suspend fun ensureBootstrappedOwnerAdminSynced(
        platformInit: PlatformInitDoc?,
        adminOp: AdminOperatorDoc?,
        publicProfile: UserPublicProfileDoc?
    ) {
        val user = auth.currentUser ?: return
        val uid = user.uid
        if (uid.isBlank() || adminOp != null || publicProfile == null) return
        val isOwner = isCurrentUserBootstrappedOwner() ||
            (platformInit?.superAdminUid?.isNotBlank() == true && platformInit.superAdminUid == uid)
        if (!isOwner) return
        val email = user.email?.trim()?.takeIf { it.length >= 5 } ?: return
        val username = publicProfile.username.trim().ifBlank { "owner_${uid.take(6)}" }.take(40)
        val displayName = publicProfile.displayName.trim().ifBlank { username }.take(80)
        val path = "admins/$uid"
        try {
            val existing = db.document(path).get().await()
            if (!existing.exists()) {
                val allPerms = AdminPermissionMatrix.permissionsFor(AdminRole.SUPER_ADMIN).map { it.name }.take(32)
                val doc = AdminOperatorDoc(
                    userId = uid,
                    email = email,
                    username = username,
                    displayName = displayName,
                    role = AdminRole.SUPER_ADMIN.name,
                    isPrimarySuperAdmin = true,
                    active = true,
                    permissions = allPerms
                )
                db.document(path).set(doc.toCreateMap()).await()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
        }
    }

    suspend fun upsertCloudAdminOperator(
        targetUid: String,
        role: AdminRole,
        permissions: Set<AdminPermission>?,
        active: Boolean = true
    ): Result<Unit> {
        val cleanId = sanitizeDocId(targetUid)
        val path = "admins/$cleanId"
        return try {
            val actorUid = requireUserId()
            if (cleanId.startsWith("adm_") || cleanId.startsWith("admin_")) {
                return Result.success(Unit)
            }
            if (role == AdminRole.NONE) {
                return deleteCloudAdmin(cleanId)
            }
            if (role == AdminRole.SUPER_ADMIN) {
                return Result.failure(SecurityException("Creating or promoting another Super Admin is prohibited"))
            }
            val adminRef = db.document(path)
            val existingSnap = adminRef.get().await()
            val existingOp = if (existingSnap.exists()) {
                existingSnap.toObject(AdminOperatorDoc::class.java, ServerTimestampBehavior.ESTIMATE)
            } else null
            if (existingOp?.isPrimarySuperAdmin == true || cleanId == actorUid) {
                return Result.failure(SecurityException("Primary Super Admin account cannot be modified"))
            }

            val roomPlayer = roomDb.playerDao().getPlayerById(cleanId)
            val pubSnap = db.collection("users_public").document(cleanId).get().await()
            val privSnap = try {
                db.collection("users_private").document(cleanId).get().await()
            } catch (_: Exception) {
                null
            }
            val username = (pubSnap.getString("username")
                ?: existingOp?.username
                ?: roomPlayer?.username
                ?: "op_${cleanId.take(6)}")
                .trim()
                .ifBlank { "op_${cleanId.take(6)}" }
                .let { if (it.length < 2) "${it}_op" else it }
                .take(40)
            val displayName = (pubSnap.getString("displayName")
                ?: existingOp?.displayName
                ?: roomPlayer?.displayNameEn
                ?: username)
                .trim()
                .ifBlank { username }
                .let { if (it.length < 2) "${it} Op" else it }
                .take(80)
            val rawEmail = (privSnap?.getString("email")
                ?: existingOp?.email
                ?: roomPlayer?.email)
                ?.trim()
                .orEmpty()
            val email = if (rawEmail.length >= 5) rawEmail.take(160) else "${cleanId.take(24)}@users.1v1club.app"

            val sanitizedPerms = ((permissions ?: AdminPermissionMatrix.permissionsFor(role)) -
                AdminPermissionMatrix.superAdminExclusivePermissions)
                .map { it.name }
                .take(32)

            if (existingSnap.exists()) {
                adminRef.update(
                    mapOf(
                        "email" to email,
                        "username" to username,
                        "displayName" to displayName,
                        "role" to role.name,
                        "isPrimarySuperAdmin" to false,
                        "active" to active,
                        "permissions" to sanitizedPerms,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                val doc = AdminOperatorDoc(
                    userId = cleanId,
                    email = email,
                    username = username,
                    displayName = displayName,
                    role = role.name,
                    isPrimarySuperAdmin = false,
                    active = active,
                    permissions = sanitizedPerms
                )
                adminRef.set(doc.toCreateMap()).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun setCloudAdminActive(targetUid: String, active: Boolean): Result<Unit> {
        val cleanId = sanitizeDocId(targetUid)
        val path = "admins/$cleanId"
        return try {
            val actorUid = requireUserId()
            if (cleanId.startsWith("adm_") || cleanId.startsWith("admin_")) {
                return Result.success(Unit)
            }
            if (cleanId == actorUid) {
                return Result.failure(SecurityException("Primary Super Admin cannot be deactivated"))
            }
            val adminRef = db.document(path)
            val snap = adminRef.get().await()
            if (!snap.exists()) {
                val localPlayer = roomDb.playerDao().getPlayerById(cleanId)?.toDomain()
                if (localPlayer != null && localPlayer.adminRole != AdminRole.NONE && localPlayer.adminRole != AdminRole.SUPER_ADMIN) {
                    return upsertCloudAdminOperator(cleanId, localPlayer.adminRole, localPlayer.customPermissions, active)
                }
                return Result.failure(IllegalArgumentException("Cloud administrator record not found"))
            }
            val existing = snap.toObject(AdminOperatorDoc::class.java, ServerTimestampBehavior.ESTIMATE)
            if (existing?.isPrimarySuperAdmin == true || existing?.role == AdminRole.SUPER_ADMIN.name) {
                return Result.failure(SecurityException("Primary Super Admin cannot be deactivated"))
            }
            adminRef.update(
                mapOf(
                    "active" to active,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteCloudAdmin(targetUid: String): Result<Unit> {
        val cleanId = sanitizeDocId(targetUid)
        val path = "admins/$cleanId"
        return try {
            val actorUid = requireUserId()
            if (cleanId.startsWith("adm_") || cleanId.startsWith("admin_")) {
                return Result.success(Unit)
            }
            if (cleanId == actorUid) {
                return Result.failure(SecurityException("Primary Super Admin cannot be deleted"))
            }
            val adminRef = db.document(path)
            val snap = adminRef.get().await()
            if (snap.exists()) {
                val existing = snap.toObject(AdminOperatorDoc::class.java, ServerTimestampBehavior.ESTIMATE)
                if (existing?.isPrimarySuperAdmin == true) {
                    return Result.failure(SecurityException("Primary Super Admin cannot be deleted"))
                }
                adminRef.delete().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun setCloudPlayerAccountStatus(targetUid: String, status: AccountStatus): Result<Unit> {
        val cleanId = sanitizeDocId(targetUid)
        val path = "users_private/$cleanId"
        return try {
            val actorUid = requireUserId()
            if (cleanId.startsWith("adm_") || cleanId.startsWith("admin_") || cleanId.startsWith("usr_")) {
                return Result.success(Unit)
            }
            if (cleanId == actorUid) {
                return Result.failure(SecurityException("Primary Super Admin account is protected"))
            }
            val adminSnap = try {
                db.collection("admins").document(cleanId).get().await()
            } catch (_: Exception) {
                null
            }
            if (adminSnap?.exists() == true) {
                val adm = adminSnap.toObject(AdminOperatorDoc::class.java, ServerTimestampBehavior.ESTIMATE)
                if (adm?.isPrimarySuperAdmin == true || adm?.role == AdminRole.SUPER_ADMIN.name) {
                    return Result.failure(SecurityException("Primary Super Admin account is permanently protected"))
                }
            }
            val privRef = db.document(path)
            val privSnap = privRef.get().await()
            if (!privSnap.exists()) {
                return Result.success(Unit)
            }
            val mappedStatus = when (status) {
                AccountStatus.ACTIVE -> "ACTIVE"
                AccountStatus.SUSPENDED, AccountStatus.LOCKED -> "SUSPENDED"
            }
            privRef.update(
                mapOf(
                    "accountStatus" to mappedStatus,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // ==================== SHAM CASH & PLATFORM CONFIG CLOUD SYNC ====================

    suspend fun submitCloudShamCashRequest(tx: WalletTransaction): Result<Unit> {
        val uid = auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: return Result.failure(IllegalStateException("Google Sign-In required"))
        val cleanId = sanitizeDocId(tx.id)
        val path = "wallets/$uid/transactions/$cleanId"
        return try {
            val walletSnap = db.collection("wallets").document(uid).get().await()
            val wallet = walletSnap.toObject(PlayerWalletDoc::class.java, ServerTimestampBehavior.ESTIMATE)?.normalized()
            val bal = wallet?.currentPoints ?: tx.balanceBefore.toLong().coerceAtLeast(0L)
            val txDoc = WalletTransactionDoc(
                userId = uid,
                txRef = tx.txRef.take(64).ifBlank { "SHAM-${cleanId.take(12)}" },
                typeName = TxType.SHAM_CASH_REQUEST.name,
                amount = tx.amount.toLong().coerceAtLeast(1L),
                balanceBefore = bal,
                balanceAfter = bal,
                feeAmount = 0L,
                pointCategory = PointCategory.PURCHASED.name,
                description = "Sham Cash: ${tx.evidenceNote.trim()}".take(240).ifBlank { "Sham Cash verification request" },
                status = TxStatus.PENDING_REVIEW.name
            )
            db.document(path).set(txDoc.toCreateMap()).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun reviewCloudShamCashRequest(
        targetUid: String,
        txId: String,
        amountPoints: Int,
        approve: Boolean
    ): Result<Unit> {
        val cleanTarget = sanitizeDocId(targetUid)
        val cleanTxId = sanitizeDocId(txId)
        val decisionTxId = "sham_res_${cleanTxId}".take(120)
        val walletPath = "wallets/$cleanTarget"
        return try {
            requireUserId()
            if (cleanTarget.startsWith("adm_") || cleanTarget.startsWith("admin_") || cleanTarget.startsWith("usr_")) {
                return Result.success(Unit)
            }
            val walletRef = db.collection("wallets").document(cleanTarget)
            val origTxSnap = walletRef.collection("transactions").document(cleanTxId).get().await()
            val effectiveAmount = (origTxSnap.getLong("amount") ?: amountPoints.toLong()).toInt()
            require(effectiveAmount > 0) { "Sham Cash request amount must be positive" }
            val decisionTxRef = walletRef.collection("transactions").document(decisionTxId)

            db.runTransaction { tx ->
                if (tx.get(decisionTxRef).exists()) {
                    throw IllegalStateException("Sham Cash request already reviewed in cloud ledger")
                }
                val wSnap = tx.get(walletRef)
                val wallet = wSnap.toObject(PlayerWalletDoc::class.java, ServerTimestampBehavior.ESTIMATE)?.normalized()
                    ?: throw IllegalStateException("Target cloud wallet not found")
                val before = wallet.currentPoints
                val delta = if (approve) effectiveAmount.toLong() else 0L
                val after = before + delta
                if (approve) {
                    val nextAvail = (after - wallet.reservedPoints).coerceAtLeast(0L)
                    tx.update(
                        walletRef,
                        mapOf(
                            "currentPoints" to after,
                            "availablePoints" to nextAvail,
                            "totalEarned" to (wallet.totalEarned + delta),
                            "purchasedPoints" to (wallet.purchasedPoints + delta),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                val decisionDoc = WalletTransactionDoc(
                    userId = cleanTarget,
                    txRef = "SHAM-DEC-${cleanTxId.take(16)}",
                    typeName = TxType.ADMIN_ADJUSTMENT.name,
                    amount = delta,
                    balanceBefore = before,
                    balanceAfter = after,
                    feeAmount = 0L,
                    pointCategory = PointCategory.PURCHASED.name,
                    description = if (approve) {
                        "Sham Cash approved (+$effectiveAmount SYP) [$cleanTxId]".take(240)
                    } else {
                        "Sham Cash rejected [$cleanTxId]".take(240)
                    },
                    status = if (approve) TxStatus.COMPLETED.name else TxStatus.REJECTED.name
                )
                tx.set(decisionTxRef, decisionDoc.toCreateMap())
                null
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, walletPath)
            Result.failure(e)
        }
    }

    suspend fun publishEconomyConfig(config: EconomyConfig): Result<Unit> {
        val json = JSONObject().apply {
            put("commissionPercent", config.commissionPercent)
            put("winnerPercent", config.winnerPercent)
            put("brainDuelRounds", config.brainDuelRounds)
            put("shamCashEnabled", config.shamCashEnabled)
            put("realMoneyEnabled", config.realMoneyEnabled)
            put("seasonNameAr", config.seasonNameAr)
            put("seasonNameEn", config.seasonNameEn)
            put("dailyLoginPoints", config.dailyLoginPoints)
            put("dailyLoginXp", config.dailyLoginXp)
            put("competitiveEqualModeDefault", config.competitiveEqualModeDefault)
        }.toString()
        return publishPlatformConfig("economy_global", "ECONOMY", json)
    }

    suspend fun publishPlatformSettings(settings: PlatformSettings): Result<Unit> {
        val json = JSONObject().apply {
            put("platformTitleAr", settings.platformTitleAr)
            put("platformTitleEn", settings.platformTitleEn)
            put("maintenanceMode", settings.maintenanceMode)
            put("maintenanceMessageAr", settings.maintenanceMessageAr)
            put("maintenanceMessageEn", settings.maintenanceMessageEn)
            put("allowRegistrations", settings.allowRegistrations)
            put("enforceBotLabeling", settings.enforceBotLabeling)
            put("defaultMatchmakingTimeoutSec", settings.defaultMatchmakingTimeoutSec)
            put("realMoneyEnabled", settings.realMoneyEnabled)
            put("withdrawalsEnabled", settings.withdrawalsEnabled)
            put("shamCashVerifiedApiReady", settings.shamCashVerifiedApiReady)
            put("currencyCode", settings.currencyCode)
            put("currencySymbolAr", settings.currencySymbolAr)
        }.toString()
        return publishPlatformConfig("platform_settings_global", "PLATFORM_SETTINGS", json)
    }

    suspend fun publishReferralConfig(config: ReferralConfig): Result<Unit> {
        val json = JSONObject().apply {
            put("enabled", config.enabled)
            put("referrerRewardPoints", config.referrerRewardPoints)
            put("inviteeWelcomePoints", config.inviteeWelcomePoints)
            put("maxReferralsPerUser", config.maxReferralsPerUser)
            put("rewardCategory", config.rewardCategory.name)
        }.toString()
        return publishPlatformConfig("referral_global", "REFERRAL", json)
    }

    suspend fun publishPlatformConfig(configId: String, configType: String, payloadJson: String): Result<Unit> {
        val cleanId = sanitizeDocId(configId)
        val path = "platform_config/$cleanId"
        return try {
            val uid = requireUserId()
            db.document(path).set(
                mapOf(
                    "configType" to configType.take(48).ifBlank { "CONFIG" },
                    "updatedBy" to uid,
                    "payloadJson" to payloadJson.take(32768),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // ==================== REAL ONLINE MATCHMAKING ====================

    suspend fun joinMatchmakingQueue(
        game: GameCatalogItem,
        mode: GameMode,
        playStyle: PlayStyle
    ): Result<JoinQueueOutcome> {
        val queueColPath = "matchmaking_queue"
        return try {
            val uid = requireUserId()
            val pubSnap = db.collection("users_public").document(uid).get().await()
            val pub = pubSnap.toObject(UserPublicProfileDoc::class.java, ServerTimestampBehavior.ESTIMATE)
                ?: return Result.failure(IllegalStateException("Complete your player profile before queuing"))
            if (pub.level < game.minLevelRequired) {
                return Result.failure(
                    IllegalStateException("Requires Level ${game.minLevelRequired} to join ${game.titleEn}")
                )
            }
            val entryFee = if (mode == GameMode.PRACTICE) 0L else game.entryFeeDemo.toLong().coerceAtLeast(0L)
            val myTicketId = "${game.id.code}_$uid"
            val myTicketRef = db.collection(queueColPath).document(myTicketId)
            val myWalletRef = db.collection("wallets").document(uid)

            // Clean any stale previous ticket for this game & refund its reservation first
            if (myTicketRef.get().await().exists()) {
                cancelMatchmaking(game.id, isTimeout = false)
            }

            if (entryFee > 0L) {
                val walletSnap = myWalletRef.get().await()
                val wallet = walletSnap.toObject(PlayerWalletDoc::class.java, ServerTimestampBehavior.ESTIMATE)?.normalized()
                val available = wallet?.effectiveAvailablePoints() ?: 0L
                if (available < entryFee) {
                    return Result.failure(
                        IllegalStateException("Insufficient balance ($available SYP available, $entryFee SYP required)")
                    )
                }
            }

            // Look for real waiting candidates for same game + mode + fee
            val candidatesSnap = db.collection(queueColPath)
                .whereEqualTo("gameId", game.id.code)
                .whereEqualTo("mode", mode.name)
                .whereEqualTo("status", "SEARCHING")
                .limit(15)
                .get()
                .await()
            val candidates = candidatesSnap.toObjects(MatchmakingTicketDoc::class.java, ServerTimestampBehavior.ESTIMATE)
                .filter { it.userId.isNotBlank() && it.userId != uid && it.entryFee == entryFee }

            for (candidate in candidates) {
                val matchId = "m_${System.currentTimeMillis()}_${uid.take(6)}"
                val totalPool = entryFee * 2L
                val platformFee = (totalPool * 25L) / 100L
                val winnerReward = totalPool - platformFee
                val session = MatchSessionDoc(
                    hostUid = candidate.userId,
                    guestUid = uid,
                    hostUsername = candidate.username,
                    guestUsername = pub.username,
                    participantUids = listOf(candidate.userId, uid),
                    gameId = game.id.code,
                    mode = mode.name,
                    playStyle = playStyle.name,
                    entryFeePerPlayer = entryFee,
                    totalPool = totalPool,
                    platformFee = platformFee,
                    winnerReward = winnerReward
                )
                val candidateRef = db.collection(queueColPath).document("${game.id.code}_${candidate.userId}")
                val matchRef = db.collection("match_sessions").document(matchId)
                val reserveTxRef = myWalletRef.collection("transactions").document("res_$matchId")

                val claimed = db.runTransaction { tx ->
                    val freshCand = tx.get(candidateRef)
                    if (!freshCand.exists() || freshCand.getString("status") != "SEARCHING") {
                        return@runTransaction false
                    }
                    if (entryFee > 0L) {
                        val wSnap = tx.get(myWalletRef)
                        val wallet = wSnap.toObject(PlayerWalletDoc::class.java, ServerTimestampBehavior.ESTIMATE)?.normalized()
                            ?: throw IllegalStateException("Wallet not found")
                        val avail = wallet.effectiveAvailablePoints()
                        if (avail < entryFee) {
                            throw IllegalStateException("Insufficient balance ($avail SYP available, $entryFee SYP required)")
                        }
                        val nextRes = wallet.reservedPoints + entryFee
                        val nextAvail = (wallet.currentPoints - nextRes).coerceAtLeast(0L)
                        tx.update(
                            myWalletRef,
                            mapOf(
                                "availablePoints" to nextAvail,
                                "reservedPoints" to nextRes,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                        val resTx = WalletTransactionDoc(
                            userId = uid,
                            txRef = "res_$matchId",
                            typeName = TxType.MATCH_ENTRY_RESERVE.name,
                            amount = 0L,
                            balanceBefore = wallet.currentPoints,
                            balanceAfter = wallet.currentPoints,
                            feeAmount = 0L,
                            pointCategory = PointCategory.COMPETITION.name,
                            description = "Reserved $entryFee SYP for ${game.titleEn} match",
                            status = TxStatus.PENDING_REVIEW.name
                        )
                        tx.set(reserveTxRef, resTx.toCreateMap())
                    }
                    tx.set(matchRef, session.toCreatePreparingMap())
                    tx.update(
                        candidateRef,
                        mapOf(
                            "status" to "MATCHED",
                            "matchSessionId" to matchId,
                            "opponentUid" to uid,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    true
                }.await()

                if (claimed) {
                    return Result.success(
                        JoinQueueOutcome.Matched(
                            matchSessionId = matchId,
                            opponentUid = candidate.userId,
                            opponentUsername = candidate.username,
                            opponentRating = candidate.eloRating.toInt(),
                            isHost = false
                        )
                    )
                }
            }

            // No claimable candidate: create deterministic SEARCHING ticket & reserve fee transactionally
            val ticket = MatchmakingTicketDoc(
                userId = uid,
                username = pub.username,
                photoUrl = pub.photoUrl,
                gameId = game.id.code,
                mode = mode.name,
                playStyle = playStyle.name,
                eloRating = pub.eloRating,
                entryFee = entryFee,
                status = "SEARCHING"
            )
            val qResId = "qres_${sanitizeDocId(game.id.code)}_${System.currentTimeMillis()}"
            val qResTxRef = myWalletRef.collection("transactions").document(qResId)
            db.runTransaction { tx ->
                if (entryFee > 0L) {
                    val wSnap = tx.get(myWalletRef)
                    val wallet = wSnap.toObject(PlayerWalletDoc::class.java, ServerTimestampBehavior.ESTIMATE)?.normalized()
                        ?: throw IllegalStateException("Wallet not found")
                    val avail = wallet.effectiveAvailablePoints()
                    if (avail < entryFee) {
                        throw IllegalStateException("Insufficient balance ($avail SYP available, $entryFee SYP required)")
                    }
                    val nextRes = wallet.reservedPoints + entryFee
                    val nextAvail = (wallet.currentPoints - nextRes).coerceAtLeast(0L)
                    tx.update(
                        myWalletRef,
                        mapOf(
                            "availablePoints" to nextAvail,
                            "reservedPoints" to nextRes,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    val resTx = WalletTransactionDoc(
                        userId = uid,
                        txRef = qResId,
                        typeName = TxType.MATCH_ENTRY_RESERVE.name,
                        amount = 0L,
                        balanceBefore = wallet.currentPoints,
                        balanceAfter = wallet.currentPoints,
                        feeAmount = 0L,
                        pointCategory = PointCategory.COMPETITION.name,
                        description = "Queued $entryFee SYP for ${game.titleEn}",
                        status = TxStatus.PENDING_REVIEW.name
                    )
                    tx.set(qResTxRef, resTx.toCreateMap())
                }
                tx.set(myTicketRef, ticket.toCreateSearchingMap())
                null
            }.await()

            Result.success(JoinQueueOutcome.Searching(myTicketId))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, queueColPath)
            Result.failure(e)
        }
    }

    suspend fun createOrJoinChallengeMatch(
        roomCode: String,
        game: GameCatalogItem,
        mode: GameMode,
        playStyle: PlayStyle,
        opponentUid: String,
        opponentUsername: String
    ): Result<JoinQueueOutcome.Matched> {
        val matchId = "chal_${sanitizeDocId(roomCode).take(64)}"
        val path = "match_sessions/$matchId"
        return try {
            val uid = requireUserId()
            require(opponentUid.isNotBlank() && opponentUid != uid) { "Valid opponent required" }
            val pubSnap = db.collection("users_public").document(uid).get().await()
            val pub = pubSnap.toObject(UserPublicProfileDoc::class.java, ServerTimestampBehavior.ESTIMATE)
                ?: return Result.failure(IllegalStateException("Complete your player profile first"))

            val entryFee = if (mode == GameMode.PRACTICE) 0L else game.entryFeeDemo.toLong().coerceAtLeast(0L)
            val totalPool = entryFee * 2L
            val platformFee = (totalPool * 25L) / 100L
            val winnerReward = totalPool - platformFee
            val matchRef = db.collection("match_sessions").document(matchId)
            val myWalletRef = db.collection("wallets").document(uid)
            val resTxRef = myWalletRef.collection("transactions").document("res_$matchId")

            val resolvedOppRating = fetchPlayerEloRating(opponentUid)
            val outcome = db.runTransaction { tx ->
                val snap = tx.get(matchRef)
                val resTxSnap = tx.get(resTxRef)
                val wSnap = tx.get(myWalletRef)
                val existingSession = if (snap.exists()) {
                    snap.toObject(MatchSessionDoc::class.java, ServerTimestampBehavior.ESTIMATE)
                } else null

                if (existingSession != null && (existingSession.status == "COMPLETED" || existingSession.status == "CANCELLED")) {
                    throw IllegalStateException("This challenge room has already ended")
                }

                val isHost = existingSession == null || existingSession.hostUid == uid
                val effectiveFee = existingSession?.entryFeePerPlayer ?: entryFee
                if (effectiveFee > 0L && !resTxSnap.exists()) {
                    val wallet = wSnap.toObject(PlayerWalletDoc::class.java, ServerTimestampBehavior.ESTIMATE)?.normalized()
                        ?: throw IllegalStateException("Wallet not found")
                    val avail = wallet.effectiveAvailablePoints()
                    if (avail < effectiveFee) {
                        throw IllegalStateException("Insufficient balance ($avail SYP available, $effectiveFee SYP required)")
                    }
                    val nextRes = wallet.reservedPoints + effectiveFee
                    val nextAvail = (wallet.currentPoints - nextRes).coerceAtLeast(0L)
                    tx.update(
                        myWalletRef,
                        mapOf(
                            "availablePoints" to nextAvail,
                            "reservedPoints" to nextRes,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    tx.set(
                        resTxRef,
                        WalletTransactionDoc(
                            userId = uid,
                            txRef = "res_$matchId",
                            typeName = TxType.MATCH_ENTRY_RESERVE.name,
                            amount = 0L,
                            balanceBefore = wallet.currentPoints,
                            balanceAfter = wallet.currentPoints,
                            feeAmount = 0L,
                            pointCategory = PointCategory.COMPETITION.name,
                            description = "Challenge reserve $effectiveFee SYP (${game.titleEn})",
                            status = TxStatus.PENDING_REVIEW.name
                        ).toCreateMap()
                    )
                }

                if (existingSession == null) {
                    val session = MatchSessionDoc(
                        hostUid = uid,
                        guestUid = opponentUid,
                        hostUsername = pub.username,
                        guestUsername = opponentUsername.take(40).ifBlank { "Challenger" },
                        participantUids = listOf(uid, opponentUid),
                        gameId = game.id.code,
                        mode = mode.name,
                        playStyle = playStyle.name,
                        entryFeePerPlayer = entryFee,
                        totalPool = totalPool,
                        platformFee = platformFee,
                        winnerReward = winnerReward
                    )
                    tx.set(matchRef, session.toCreatePreparingMap())
                }
                JoinQueueOutcome.Matched(
                    matchSessionId = matchId,
                    opponentUid = if (isHost) (existingSession?.guestUid ?: opponentUid) else (existingSession?.hostUid ?: opponentUid),
                    opponentUsername = if (isHost) (existingSession?.guestUsername ?: opponentUsername) else (existingSession?.hostUsername ?: opponentUsername),
                    opponentRating = resolvedOppRating,
                    isHost = isHost
                )
            }.await()

            Result.success(outcome)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun cancelMatchmaking(gameId: GameId, isTimeout: Boolean = false): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.success(Unit)
        val ticketPath = "matchmaking_queue/${gameId.code}_$uid"
        return try {
            val docRef = db.document(ticketPath)
            val walletRef = db.collection("wallets").document(uid)
            val refundId = "qref_${sanitizeDocId(gameId.code)}_${System.currentTimeMillis()}"
            val refundTxRef = walletRef.collection("transactions").document(refundId)
            db.runTransaction { tx ->
                val snap = tx.get(docRef)
                if (!snap.exists()) return@runTransaction null
                val status = snap.getString("status")
                val entryFee = snap.getLong("entryFee") ?: 0L
                if (status == "SEARCHING" && entryFee > 0L) {
                    val wSnap = tx.get(walletRef)
                    val wallet = wSnap.toObject(PlayerWalletDoc::class.java, ServerTimestampBehavior.ESTIMATE)?.normalized()
                    if (wallet != null && wallet.reservedPoints > 0L) {
                        val release = minOf(wallet.reservedPoints, entryFee)
                        val nextRes = (wallet.reservedPoints - release).coerceAtLeast(0L)
                        val nextAvail = (wallet.currentPoints - nextRes).coerceAtLeast(0L)
                        tx.update(
                            walletRef,
                            mapOf(
                                "availablePoints" to nextAvail,
                                "reservedPoints" to nextRes,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                        tx.set(
                            refundTxRef,
                            WalletTransactionDoc(
                                userId = uid,
                                txRef = refundId,
                                typeName = TxType.REFUND.name,
                                amount = 0L,
                                balanceBefore = wallet.currentPoints,
                                balanceAfter = wallet.currentPoints,
                                feeAmount = 0L,
                                pointCategory = PointCategory.COMPETITION.name,
                                description = if (isTimeout) "Queue timeout release ($release SYP)" else "Queue cancelled release ($release SYP)",
                                status = TxStatus.COMPLETED.name
                            ).toCreateMap()
                        )
                    }
                }
                tx.delete(docRef)
                null
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, ticketPath)
            Result.failure(e)
        }
    }

    suspend fun acknowledgeMatchedTicketCleanup(gameId: GameId) {
        val uid = auth.currentUser?.uid ?: return
        try {
            val docRef = db.collection("matchmaking_queue").document("${gameId.code}_$uid")
            if (docRef.get().await().exists()) {
                docRef.delete().await()
            }
        } catch (_: Exception) {
        }
    }

    // ==================== REAL-TIME MATCH SYNC & SETTLEMENT ====================

    suspend fun setMatchReady(matchId: String, isHost: Boolean): Result<Unit> {
        val path = "match_sessions/$matchId"
        return try {
            requireUserId()
            val ref = db.collection("match_sessions").document(matchId)
            db.runTransaction { tx ->
                val snap = tx.get(ref)
                val status = snap.getString("status") ?: "PREPARING"
                if (status == "COMPLETED" || status == "CANCELLED") return@runTransaction null
                val nextHostReady = if (isHost) true else (snap.getBoolean("hostReady") ?: false)
                val nextGuestReady = if (!isHost) true else (snap.getBoolean("guestReady") ?: false)
                val nextStatus = if (nextHostReady && nextGuestReady) "ACTIVE" else "PREPARING"
                tx.update(
                    ref,
                    mapOf(
                        "hostReady" to nextHostReady,
                        "guestReady" to nextGuestReady,
                        "status" to nextStatus,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                null
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun cancelPreparingMatch(matchId: String): Result<Unit> {
        val path = "match_sessions/$matchId"
        return try {
            val uid = requireUserId()
            val matchRef = db.collection("match_sessions").document(matchId)
            val walletRef = db.collection("wallets").document(uid)
            val refundRef = walletRef.collection("transactions").document("refund_$matchId")
            val payoutRef = walletRef.collection("transactions").document("payout_$matchId")
            db.runTransaction { tx ->
                val snap = tx.get(matchRef)
                if (!snap.exists()) return@runTransaction null
                val status = snap.getString("status") ?: "PREPARING"
                if (status == "COMPLETED") return@runTransaction null
                val entryFee = snap.getLong("entryFeePerPlayer") ?: 0L
                val mode = snap.getString("mode") ?: GameMode.PRACTICE.name
                val refundAlready = tx.get(refundRef).exists()
                val payoutAlready = tx.get(payoutRef).exists()
                val wSnap = tx.get(walletRef)

                if (status != "CANCELLED") {
                    tx.update(
                        matchRef,
                        mapOf(
                            "status" to "CANCELLED",
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }

                if (mode != GameMode.PRACTICE.name && entryFee > 0L && !refundAlready && !payoutAlready) {
                    val wallet = wSnap.toObject(PlayerWalletDoc::class.java, ServerTimestampBehavior.ESTIMATE)?.normalized()
                    if (wallet != null && wallet.reservedPoints > 0L) {
                        val release = minOf(wallet.reservedPoints, entryFee)
                        val nextRes = (wallet.reservedPoints - release).coerceAtLeast(0L)
                        val nextAvail = (wallet.currentPoints - nextRes).coerceAtLeast(0L)
                        tx.update(
                            walletRef,
                            mapOf(
                                "availablePoints" to nextAvail,
                                "reservedPoints" to nextRes,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                        tx.set(
                            refundRef,
                            WalletTransactionDoc(
                                userId = uid,
                                txRef = "refund_$matchId",
                                typeName = TxType.REFUND.name,
                                amount = 0L,
                                balanceBefore = wallet.currentPoints,
                                balanceAfter = wallet.currentPoints,
                                feeAmount = 0L,
                                pointCategory = PointCategory.COMPETITION.name,
                                description = "Cancelled match release ($release SYP)",
                                status = TxStatus.COMPLETED.name
                            ).toCreateMap()
                        )
                    }
                }
                null
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun refundCancelledMatchIfNeeded(matchId: String) {
        val uid = auth.currentUser?.uid?.takeIf { it.isNotBlank() } ?: return
        try {
            val matchRef = db.collection("match_sessions").document(matchId)
            val walletRef = db.collection("wallets").document(uid)
            val refundRef = walletRef.collection("transactions").document("refund_$matchId")
            val payoutRef = walletRef.collection("transactions").document("payout_$matchId")
            db.runTransaction { tx ->
                val snap = tx.get(matchRef)
                if (!snap.exists() || snap.getString("status") != "CANCELLED") return@runTransaction null
                if (tx.get(refundRef).exists() || tx.get(payoutRef).exists()) return@runTransaction null
                val entryFee = snap.getLong("entryFeePerPlayer") ?: 0L
                val mode = snap.getString("mode") ?: GameMode.PRACTICE.name
                if (mode == GameMode.PRACTICE.name || entryFee <= 0L) return@runTransaction null
                val wallet = tx.get(walletRef).toObject(PlayerWalletDoc::class.java, ServerTimestampBehavior.ESTIMATE)?.normalized()
                    ?: return@runTransaction null
                if (wallet.reservedPoints <= 0L) return@runTransaction null
                val release = minOf(wallet.reservedPoints, entryFee)
                val nextRes = (wallet.reservedPoints - release).coerceAtLeast(0L)
                val nextAvail = (wallet.currentPoints - nextRes).coerceAtLeast(0L)
                tx.update(
                    walletRef,
                    mapOf(
                        "availablePoints" to nextAvail,
                        "reservedPoints" to nextRes,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.set(
                    refundRef,
                    WalletTransactionDoc(
                        userId = uid,
                        txRef = "refund_$matchId",
                        typeName = TxType.REFUND.name,
                        amount = 0L,
                        balanceBefore = wallet.currentPoints,
                        balanceAfter = wallet.currentPoints,
                        feeAmount = 0L,
                        pointCategory = PointCategory.COMPETITION.name,
                        description = "Cancelled match release ($release SYP)",
                        status = TxStatus.COMPLETED.name
                    ).toCreateMap()
                )
                null
            }.await()
        } catch (_: Exception) {
        }
    }

    suspend fun publishMatchScore(
        matchId: String,
        isHost: Boolean,
        myScore: Int,
        seq: Long
    ): Result<Unit> {
        val path = "match_sessions/$matchId"
        return try {
            requireUserId()
            val ref = db.collection("match_sessions").document(matchId)
            db.runTransaction { tx ->
                val snap = tx.get(ref)
                val status = snap.getString("status") ?: "PREPARING"
                if (status == "COMPLETED" || status == "CANCELLED") return@runTransaction null
                val curHost = snap.getLong("hostScore") ?: 0L
                val curGuest = snap.getLong("guestScore") ?: 0L
                val nextHost = if (isHost) myScore.toLong().coerceAtLeast(0L) else curHost
                val nextGuest = if (!isHost) myScore.toLong().coerceAtLeast(0L) else curGuest
                val curSeq = snap.getLong("stateSeq") ?: 0L
                tx.update(
                    ref,
                    mapOf(
                        "hostScore" to nextHost,
                        "guestScore" to nextGuest,
                        "stateSeq" to maxOf(curSeq + 1L, seq),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                null
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun publishMatchEvent(
        matchId: String,
        participantUids: List<String>,
        eventType: String,
        seq: Long,
        score: Int,
        payload: String
    ): Result<Unit> {
        val path = "match_sessions/$matchId/events"
        return try {
            val uid = requireUserId()
            val evtId = "evt_${seq}_${uid.take(6)}_${UUID.randomUUID().toString().take(4)}"
            val doc = MatchEventDoc(
                senderUid = uid,
                participantUids = participantUids,
                eventType = eventType.take(40),
                seq = seq.coerceAtLeast(0L),
                score = score.toLong().coerceAtLeast(0L),
                payload = payload.take(4096)
            )
            db.collection("match_sessions").document(matchId)
                .collection("events").document(evtId)
                .set(doc.toCreateMap())
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun settleOnlineMatch(
        matchId: String,
        myFinalScore: Int,
        opponentFinalScore: Int,
        isHost: Boolean
    ): Result<Unit> {
        val sessionPath = "match_sessions/$matchId"
        return try {
            val uid = requireUserId()
            val ref = db.collection("match_sessions").document(matchId)
            val snap = ref.get().await()
            val session = snap.toObject(MatchSessionDoc::class.java, ServerTimestampBehavior.ESTIMATE)
                ?: return Result.failure(IllegalStateException("Match session not found"))

            if (session.status == "CANCELLED") {
                refundCancelledMatchIfNeeded(matchId)
                return Result.success(Unit)
            }

            val hostScoreFinal = if (isHost) myFinalScore.toLong().coerceAtLeast(0L) else opponentFinalScore.toLong().coerceAtLeast(0L)
            val guestScoreFinal = if (!isHost) myFinalScore.toLong().coerceAtLeast(0L) else opponentFinalScore.toLong().coerceAtLeast(0L)
            val winnerUidFinal = when {
                hostScoreFinal > guestScoreFinal -> session.hostUid
                guestScoreFinal > hostScoreFinal -> session.guestUid
                else -> ""
            }

            if (session.status != "COMPLETED") {
                db.runTransaction { tx ->
                    val fresh = tx.get(ref)
                    val curStatus = fresh.getString("status") ?: "PREPARING"
                    if (curStatus != "COMPLETED" && curStatus != "CANCELLED") {
                        val curSeq = fresh.getLong("stateSeq") ?: 0L
                        tx.update(
                            ref,
                            mapOf(
                                "hostScore" to hostScoreFinal,
                                "guestScore" to guestScoreFinal,
                                "hostSubmitted" to (isHost || (fresh.getBoolean("hostSubmitted") ?: false)),
                                "guestSubmitted" to (!isHost || (fresh.getBoolean("guestSubmitted") ?: false)),
                                "winnerUid" to winnerUidFinal,
                                "status" to "COMPLETED",
                                "stateSeq" to (curSeq + 1L),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                    null
                }.await()
            }

            val won = winnerUidFinal == uid
            val draw = winnerUidFinal.isBlank()
            val entryFee = session.entryFeePerPlayer.toInt().coerceAtLeast(0)
            val totalPool = entryFee * 2
            val platformFee = (totalPool * 25) / 100
            val winnerReward = totalPool - platformFee
            val txId = "payout_$matchId"
            val txRef = db.collection("wallets").document(uid).collection("transactions").document(txId)
            val existingTx = txRef.get().await()

            if (!existingTx.exists()) {
                val opponentUid = if (session.hostUid == uid) session.guestUid else session.hostUid
                val oppRating = if (opponentUid.isNotBlank()) fetchPlayerEloRating(opponentUid) else 1200
                val walletRef = db.collection("wallets").document(uid)
                val pubRef = db.collection("users_public").document(uid)
                db.runTransaction { tx ->
                    if (tx.get(txRef).exists()) return@runTransaction null
                    val wSnap = tx.get(walletRef)
                    val pSnap = tx.get(pubRef)
                    val wallet = wSnap.toObject(PlayerWalletDoc::class.java, ServerTimestampBehavior.ESTIMATE)?.normalized()
                    val curPts = (wallet?.currentPoints ?: 0L).toInt()
                    val resPts = (wallet?.reservedPoints ?: 0L).toInt()
                    val earnedTotal = (wallet?.totalEarned ?: 0L).toInt()
                    val spentTotal = (wallet?.totalSpent ?: 0L).toInt()
                    val compPts = (wallet?.competitionPoints ?: 0L).toInt()

                    val isPaid = session.mode != GameMode.PRACTICE.name && entryFee > 0
                    val releasedFee = if (isPaid) minOf(resPts, entryFee) else 0
                    val nextRes = (resPts - releasedFee).coerceAtLeast(0)
                    val netDelta = if (!isPaid) 0 else when {
                        won -> winnerReward - entryFee
                        draw -> 0
                        else -> -entryFee
                    }
                    val nextCur = (curPts + netDelta).coerceAtLeast(nextRes).coerceAtLeast(0)
                    val nextAvail = (nextCur - nextRes).coerceAtLeast(0)
                    val nextEarned = earnedTotal + if (isPaid && won) winnerReward else 0
                    val nextSpent = spentTotal + if (isPaid) entryFee else 0
                    val nextComp = (compPts + netDelta).coerceAtLeast(0)

                    if (isPaid) {
                        tx.update(
                            walletRef,
                            mapOf(
                                "currentPoints" to nextCur.toLong(),
                                "availablePoints" to nextAvail.toLong(),
                                "reservedPoints" to nextRes.toLong(),
                                "totalEarned" to nextEarned.toLong(),
                                "totalSpent" to nextSpent.toLong(),
                                "competitionPoints" to nextComp.toLong(),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                    val txDoc = WalletTransactionDoc(
                        userId = uid,
                        txRef = txId,
                        typeName = if (won) TxType.MATCH_REWARD_PAYOUT.name else TxType.MATCH_ENTRY_RESERVE.name,
                        amount = netDelta.toLong(),
                        balanceBefore = curPts.toLong(),
                        balanceAfter = nextCur.toLong(),
                        feeAmount = if (isPaid && !draw) platformFee.toLong() else 0L,
                        pointCategory = PointCategory.COMPETITION.name,
                        description = if (won) "${session.gameId} win (+$winnerReward | 25% fee $platformFee)"
                        else if (draw) "${session.gameId} draw"
                        else "${session.gameId} match (-$entryFee)",
                        status = TxStatus.COMPLETED.name
                    )
                    tx.set(txRef, txDoc.toCreateMap())

                    if (pSnap.exists()) {
                        val curXp = (pSnap.getLong("xp") ?: 0L).toInt()
                        val curElo = (pSnap.getLong("eloRating") ?: 1200L).toInt()
                        val curWins = (pSnap.getLong("wins") ?: 0L).toInt()
                        val curLosses = (pSnap.getLong("losses") ?: 0L).toInt()
                        val curStreak = (pSnap.getLong("winStreak") ?: 0L).toInt()
                        val xpGain = if (won) 120 else if (draw) 65 else 40
                        val nextXp = curXp + xpGain
                        val nextLevel = (1 + (nextXp / 250)).coerceIn(1, 200)
                        val eloDelta = if (session.mode == GameMode.RANKED.name) {
                            CompetitionEconomy.calculateEloDelta(curElo, oppRating, if (won) 1.0 else if (draw) 0.5 else 0.0)
                        } else 0
                        val nextElo = (curElo + eloDelta).coerceIn(100, 5000)
                        val nextWins = curWins + if (won) 1 else 0
                        val nextLosses = curLosses + if (!won && !draw) 1 else 0
                        val nextStreak = if (won) curStreak + 1 else if (draw) curStreak else 0

                        tx.update(
                            pubRef,
                            mapOf(
                                "level" to nextLevel.toLong(),
                                "xp" to nextXp.toLong(),
                                "eloRating" to nextElo.toLong(),
                                "wins" to nextWins.toLong(),
                                "losses" to nextLosses.toLong(),
                                "winStreak" to nextStreak.toLong(),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                    null
                }.await()
            }

            acknowledgeMatchedTicketCleanup(GameId.fromCode(session.gameId))
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, sessionPath)
            Result.failure(e)
        }
    }

    // ==================== CLOUD DIRECT MESSAGING ====================

    suspend fun getOrCreateCloudDirectChat(peerUid: String): Result<String> {
        val uid = auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: return Result.failure(IllegalStateException("Google Sign-In required"))
        val chatId = directChatIdFor(uid, peerUid)
        val path = "direct_chats/$chatId"
        return try {
            val ref = db.document(path)
            val snap = ref.get().await()
            if (!snap.exists()) {
                val sorted = listOf(uid, peerUid).sorted()
                ref.set(
                    mapOf(
                        "participantUids" to sorted,
                        "lastMessagePreview" to "",
                        "lastMessageType" to MessageType.TEXT.name,
                        "lastSenderId" to uid,
                        "unreadByUids" to emptyList<String>(),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(chatId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun sendCloudDirectMessage(
        chatId: String,
        peerUid: String,
        message: ChatMessage
    ): Result<Unit> {
        val uid = auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: return Result.failure(IllegalStateException("Google Sign-In required"))
        val cleanChatId = sanitizeDocId(chatId)
        val chatRef = db.collection("direct_chats").document(cleanChatId)
        val msgId = sanitizeDocId(message.id)
        val msgRef = chatRef.collection("messages").document(msgId)
        val path = "direct_chats/$cleanChatId/messages/$msgId"
        return try {
            val participants = listOf(uid, peerUid).sorted()
            val preview = when (message.type) {
                MessageType.EMOJI_STICKER -> message.bodyText.ifBlank { "🎯 Sticker" }
                MessageType.CHALLENGE_INVITE -> "⚔️ ${message.gameId?.name ?: "1V1"} Challenge"
                MessageType.ROOM_LINK -> "🎮 Room ${message.roomCode}"
                MessageType.PROFILE_SHARE -> "👤 ${message.sharedProfileSummary}"
                else -> message.bodyText
            }.take(500)
            val bodySafe = message.bodyText.ifBlank { preview }.ifBlank { "..." }.take(2000)

            val msgPayload = mutableMapOf<String, Any>(
                "senderId" to uid,
                "senderUsername" to message.senderUsername.take(40).ifBlank { "Player" },
                "participantUids" to participants,
                "messageType" to message.type.name.take(40),
                "bodyText" to bodySafe,
                "readByUids" to listOf(uid),
                "reactions" to emptyMap<String, String>(),
                "deletedBySender" to false,
                "createdAt" to FieldValue.serverTimestamp()
            )
            message.stickerCode.takeIf { it.isNotBlank() }?.let { msgPayload["stickerCode"] = it.take(64) }
            message.gameId?.let { msgPayload["gameId"] = it.code.take(40) }
            message.roomCode.takeIf { it.isNotBlank() }?.let { msgPayload["roomCode"] = it.take(64) }
            message.sharedProfileUserId.takeIf { it.isNotBlank() }?.let { msgPayload["sharedProfileUserId"] = it.take(128) }
            message.sharedProfileSummary.takeIf { it.isNotBlank() }?.let { msgPayload["sharedProfileSummary"] = it.take(240) }
            message.replyToMessageId.takeIf { it.isNotBlank() }?.let { msgPayload["replyToMessageId"] = it.take(128) }
            message.replyToPreview.takeIf { it.isNotBlank() }?.let { msgPayload["replyToPreview"] = it.take(240) }

            val existingThread = chatRef.get().await()
            val batch = db.batch()
            if (!existingThread.exists()) {
                batch.set(
                    chatRef,
                    mapOf(
                        "participantUids" to participants,
                        "lastMessagePreview" to preview,
                        "lastMessageType" to message.type.name.take(40),
                        "lastSenderId" to uid,
                        "unreadByUids" to listOf(peerUid),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                batch.update(
                    chatRef,
                    mapOf(
                        "lastMessagePreview" to preview,
                        "lastMessageType" to message.type.name.take(40),
                        "lastSenderId" to uid,
                        "unreadByUids" to listOf(peerUid),
                        "typingUserId" to null,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.set(msgRef, msgPayload)
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun markCloudChatRead(chatId: String, unreadMessageIds: List<String>) {
        val uid = auth.currentUser?.uid?.takeIf { it.isNotBlank() } ?: return
        val cleanChatId = sanitizeDocId(chatId)
        try {
            val chatRef = db.collection("direct_chats").document(cleanChatId)
            val snap = chatRef.get().await()
            if (snap.exists()) {
                val unread = (snap.get("unreadByUids") as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
                if (uid in unread) {
                    chatRef.update(
                        mapOf(
                            "unreadByUids" to unread.filter { it != uid },
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
            unreadMessageIds.take(25).forEach { msgId ->
                val msgRef = chatRef.collection("messages").document(sanitizeDocId(msgId))
                msgRef.update("readByUids", FieldValue.arrayUnion(uid)).await()
            }
        } catch (_: Exception) {
        }
    }

    suspend fun toggleCloudMessageReaction(chatId: String, messageId: String, emoji: String): Result<Unit> {
        val uid = auth.currentUser?.uid?.takeIf { it.isNotBlank() } ?: return Result.success(Unit)
        val cleanChatId = sanitizeDocId(chatId)
        val cleanMsgId = sanitizeDocId(messageId)
        val msgRef = db.collection("direct_chats").document(cleanChatId).collection("messages").document(cleanMsgId)
        return try {
            db.runTransaction { tx ->
                val snap = tx.get(msgRef)
                if (!snap.exists()) return@runTransaction null
                @Suppress("UNCHECKED_CAST")
                val existing = (snap.get("reactions") as? Map<String, String>)?.toMutableMap() ?: mutableMapOf()
                if (existing[uid] == emoji) existing.remove(uid) else existing[uid] = emoji
                tx.update(msgRef, "reactions", existing)
                null
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, msgRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteCloudMessage(chatId: String, messageId: String): Result<Unit> {
        val uid = auth.currentUser?.uid?.takeIf { it.isNotBlank() } ?: return Result.success(Unit)
        val cleanChatId = sanitizeDocId(chatId)
        val cleanMsgId = sanitizeDocId(messageId)
        val msgRef = db.collection("direct_chats").document(cleanChatId).collection("messages").document(cleanMsgId)
        return try {
            val snap = msgRef.get().await()
            if (snap.exists() && snap.getString("senderId") == uid) {
                msgRef.update(
                    mapOf(
                        "deletedBySender" to true,
                        "bodyText" to "[Message deleted]"
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, msgRef.path)
            Result.failure(e)
        }
    }

    suspend fun setCloudTypingState(chatId: String, isTyping: Boolean) {
        val uid = auth.currentUser?.uid?.takeIf { it.isNotBlank() } ?: return
        val cleanChatId = sanitizeDocId(chatId)
        try {
            val chatRef = db.collection("direct_chats").document(cleanChatId)
            if (chatRef.get().await().exists()) {
                chatRef.update(
                    mapOf(
                        "typingUserId" to if (isTyping) uid else null,
                        "typingUpdatedAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
        } catch (_: Exception) {
        }
    }

    // ==================== WEBRTC SIGNALING ====================

    suspend fun createCallSession(
        callId: String,
        calleeId: String,
        callerName: String,
        calleeName: String,
        sdpOffer: String?
    ): Result<Unit> {
        val uid = auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: return Result.failure(IllegalStateException("Google Sign-In required"))
        val cleanCalleeId = sanitizeDocId(calleeId)
        if (calleeId.isBlank() || cleanCalleeId == uid) {
            return Result.failure(IllegalArgumentException("Valid opponent ID required for voice call."))
        }
        val cleanCallId = sanitizeDocId(callId)
        val path = "call_sessions/$cleanCallId"
        return try {
            val doc = CallSessionDoc(
                callerId = uid,
                calleeId = cleanCalleeId,
                callerName = callerName,
                calleeName = calleeName,
                participantUids = listOf(uid, cleanCalleeId),
                status = "RINGING",
                sdpOffer = sdpOffer
            )
            db.document(path).set(doc.toCreateMap()).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateCallSessionOffer(callId: String, sdpOffer: String): Result<Unit> {
        val cleanCallId = sanitizeDocId(callId)
        val path = "call_sessions/$cleanCallId"
        return try {
            requireUserId()
            db.document(path).update(
                mapOf(
                    "sdpOffer" to sdpOffer.take(16384),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun answerCallSession(callId: String, sdpAnswer: String): Result<Unit> {
        val cleanCallId = sanitizeDocId(callId)
        val path = "call_sessions/$cleanCallId"
        return try {
            requireUserId()
            db.document(path).update(
                mapOf(
                    "sdpAnswer" to sdpAnswer.take(16384),
                    "status" to "ANSWERED",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateCallSessionStatus(
        callId: String,
        status: String,
        endReason: String? = null
    ): Result<Unit> {
        val uid = auth.currentUser?.uid?.takeIf { it.isNotBlank() } ?: return Result.success(Unit)
        val cleanCallId = sanitizeDocId(callId)
        val path = "call_sessions/$cleanCallId"
        return try {
            val snap = db.document(path).get().await()
            if (!snap.exists()) return Result.success(Unit)
            val current = snap.getString("status")
            if (current in listOf("ENDED", "REJECTED", "MISSED")) return Result.success(Unit)
            val updates = mutableMapOf<String, Any>(
                "status" to status,
                "endedBy" to uid,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            endReason?.takeIf { it.isNotBlank() }?.let { updates["endReason"] = it.take(120) }
            db.document(path).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun sendCallIceCandidate(
        callId: String,
        participantUids: List<String>,
        sdpMid: String,
        sdpMLineIndex: Int,
        candidate: String
    ): Result<Unit> {
        val uid = auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: return Result.failure(IllegalStateException("Google Sign-In required"))
        val cleanCallId = sanitizeDocId(callId)
        val candId = "ice_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}"
        val path = "call_sessions/$cleanCallId/candidates/$candId"
        return try {
            val doc = IceCandidateDoc(
                senderId = uid,
                participantUids = participantUids,
                sdpMid = sdpMid,
                sdpMLineIndex = sdpMLineIndex.toLong(),
                candidate = candidate
            )
            db.document(path).set(doc.toCreateMap()).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // ==================== ROOM SYNC HELPERS ====================

    suspend fun syncLeaderboardToRoom(
        activeUid: String,
        profiles: List<UserPublicProfileDoc>
    ) {
        try {
            val nowMs = System.currentTimeMillis()
            roomDb.withTransaction {
                val existingPlayers = roomDb.playerDao().getAllOnce().associateBy { it.id }
                val existingSupport = existingPlayers[OFFICIAL_SUPPORT_USER_ID]
                    ?: PlayerEntity.fromDomain(SeedData.officialSupportPlayer())
                roomDb.playerDao().upsert(existingSupport)

                profiles.forEach { doc ->
                    val targetId = doc.userId.ifBlank { doc.id }
                    if (targetId.isBlank() || targetId == OFFICIAL_SUPPORT_USER_ID) return@forEach
                    val prev = existingPlayers[targetId]
                    val merged = if (prev != null) {
                        prev.copy(
                            username = doc.username.ifBlank { prev.username },
                            displayNameAr = doc.displayName.ifBlank { prev.displayNameAr },
                            displayNameEn = doc.displayName.ifBlank { prev.displayNameEn },
                            avatarTag = doc.avatarTag.ifBlank { prev.avatarTag },
                            avatarMediaId = doc.photoUrl ?: prev.avatarMediaId,
                            level = doc.level.toInt().coerceAtLeast(1),
                            xp = doc.xp.toInt().coerceAtLeast(0),
                            eloRating = doc.eloRating.toInt().coerceIn(100, 5000),
                            wins = doc.wins.toInt().coerceAtLeast(0),
                            losses = doc.losses.toInt().coerceAtLeast(0),
                            winStreak = doc.winStreak.toInt().coerceAtLeast(0),
                            favoriteGameCode = doc.favoriteGame.ifBlank { prev.favoriteGameCode },
                            isCurrentUser = (targetId == activeUid)
                        )
                    } else {
                        PlayerEntity(
                            id = targetId,
                            username = doc.username.ifBlank { "Player_${targetId.take(5)}" },
                            displayNameAr = doc.displayName.ifBlank { doc.username },
                            displayNameEn = doc.displayName.ifBlank { doc.username },
                            avatarTag = doc.avatarTag.ifBlank { "1V" },
                            level = doc.level.toInt().coerceAtLeast(1),
                            xp = doc.xp.toInt().coerceAtLeast(0),
                            eloRating = doc.eloRating.toInt().coerceIn(100, 5000),
                            wins = doc.wins.toInt().coerceAtLeast(0),
                            losses = doc.losses.toInt().coerceAtLeast(0),
                            winStreak = doc.winStreak.toInt().coerceAtLeast(0),
                            lossStreak = 0,
                            isCurrentUser = (targetId == activeUid),
                            isDemoAccount = false,
                            isBot = false,
                            isSuspended = false,
                            adminRoleName = AdminRole.NONE.name,
                            badgesJoined = "",
                            favoriteGameCode = doc.favoriteGame.ifBlank { GameId.BRAIN_DUEL.code },
                            avatarMediaId = doc.photoUrl.orEmpty(),
                            accountStatusName = AccountStatus.ACTIVE.name,
                            createdAt = doc.createdAt?.toDate()?.time ?: nowMs,
                            lastLoginAt = doc.lastSeenAt?.toDate()?.time ?: nowMs
                        )
                    }
                    roomDb.playerDao().upsert(merged)
                    val prevChatProfile = roomDb.messagingDao().getChatProfile(targetId)?.toDomain()
                    roomDb.messagingDao().upsertChatProfile(
                        UserChatProfileEntity.fromDomain(
                            (prevChatProfile ?: UserChatProfile(userId = targetId)).copy(
                                isOnline = doc.isEffectivelyOnline(nowMs),
                                lastSeenAt = doc.lastSeenAt?.toDate()?.time ?: prevChatProfile?.lastSeenAt ?: nowMs
                            )
                        )
                    )
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("FirebaseSync", "Leaderboard sync failed: ${e.message}")
        }
    }

    suspend fun syncAdminsToRoom(
        admins: List<AdminOperatorDoc>,
        activeUid: String,
        platformInit: PlatformInitDoc? = null
    ) {
        try {
            val nowMs = System.currentTimeMillis()
            val ownerUid = platformInit?.superAdminUid?.takeIf { it.isNotBlank() }
            val adminById = admins.mapNotNull { doc ->
                val targetId = doc.userId.ifBlank { doc.id }
                if (targetId.isBlank()) null else targetId to doc
            }.toMap()

            roomDb.withTransaction {
                val existingPlayers = roomDb.playerDao().getAllOnce().associateBy { it.id }

                adminById.forEach { (targetId, doc) ->
                    val parsedRole = parseAdminRole(doc.role)
                    val isPrimary = doc.isPrimarySuperAdmin ||
                        (parsedRole == AdminRole.SUPER_ADMIN && (targetId == ownerUid || isBootstrappedOwnerEmail(doc.email)))
                    val permsCsv = parseCustomPermissionsCsv(doc.permissions, parsedRole, isPrimary)
                    val prev = existingPlayers[targetId]

                    if (targetId == activeUid) {
                        val effectiveActiveRole = if (doc.active) parsedRole else AdminRole.NONE
                        if (prev != null) {
                            roomDb.playerDao().upsert(
                                prev.copy(
                                    adminRoleName = effectiveActiveRole.name,
                                    isPrimarySuperAdmin = isPrimary && effectiveActiveRole == AdminRole.SUPER_ADMIN,
                                    customPermissionsCsv = if (effectiveActiveRole == AdminRole.NONE) null else permsCsv
                                )
                            )
                        }
                        if (effectiveActiveRole == AdminRole.NONE) {
                            roomDb.sessionDao().revokeAllAdminSessions()
                        }
                    } else {
                        val isActiveOp = doc.active && parsedRole != AdminRole.NONE
                        val nextStatus = if (isActiveOp) AccountStatus.ACTIVE else AccountStatus.SUSPENDED
                        val merged = if (prev != null) {
                            prev.copy(
                                username = doc.username.ifBlank { prev.username },
                                displayNameAr = doc.displayName.ifBlank { prev.displayNameAr },
                                displayNameEn = doc.displayName.ifBlank { prev.displayNameEn },
                                email = doc.email.ifBlank { prev.email },
                                adminRoleName = parsedRole.name,
                                isPrimarySuperAdmin = isPrimary,
                                customPermissionsCsv = permsCsv,
                                accountStatusName = nextStatus.name,
                                isSuspended = !isActiveOp
                            )
                        } else {
                            PlayerEntity(
                                id = targetId,
                                username = doc.username.ifBlank { "Op_${targetId.take(5)}" },
                                displayNameAr = doc.displayName.ifBlank { doc.username },
                                displayNameEn = doc.displayName.ifBlank { doc.username },
                                avatarTag = doc.username.take(2).uppercase().ifBlank { "AD" },
                                level = 1,
                                xp = 0,
                                eloRating = 1200,
                                wins = 0,
                                losses = 0,
                                winStreak = 0,
                                lossStreak = 0,
                                isCurrentUser = false,
                                isDemoAccount = false,
                                isBot = false,
                                isSuspended = !isActiveOp,
                                adminRoleName = parsedRole.name,
                                badgesJoined = parsedRole.titleEn,
                                favoriteGameCode = GameId.BRAIN_DUEL.code,
                                email = doc.email,
                                accountStatusName = nextStatus.name,
                                createdAt = doc.createdAt?.toDate()?.time ?: nowMs,
                                lastLoginAt = doc.updatedAt?.toDate()?.time ?: nowMs,
                                isPrimarySuperAdmin = isPrimary,
                                customPermissionsCsv = permsCsv
                            )
                        }
                        roomDb.playerDao().upsert(merged)
                        if (!isActiveOp) {
                            roomDb.sessionDao().revokeSessionsForUser(targetId)
                        }
                    }
                }

                // Clear stale cloud admin flags for players removed from /admins collection
                existingPlayers.values.forEach { prev ->
                    val isLocalSeedOrCreated = prev.id.startsWith("adm_") || prev.id.startsWith("admin_") || prev.id.startsWith("usr_")
                    val isOwner = prev.id == ownerUid || isBootstrappedOwnerEmail(prev.email)
                    if (!isLocalSeedOrCreated &&
                        !isOwner &&
                        prev.id != activeUid &&
                        prev.adminRoleName != AdminRole.NONE.name &&
                        prev.id !in adminById
                    ) {
                        roomDb.playerDao().upsert(
                            prev.copy(
                                adminRoleName = AdminRole.NONE.name,
                                isPrimarySuperAdmin = false,
                                customPermissionsCsv = null
                            )
                        )
                        roomDb.sessionDao().revokeSessionsForUser(prev.id)
                    }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("FirebaseSync", "Admins sync failed: ${e.message}")
        }
    }

    suspend fun syncCloudAccountToRoom(
        uid: String,
        pub: UserPublicProfileDoc?,
        priv: UserPrivateProfileDoc?,
        wallet: PlayerWalletDoc?,
        adminOp: AdminOperatorDoc?,
        optionalPasswordSalt: String = "",
        optionalPasswordHash: String = "",
        grantAdminSession: Boolean = false,
        platformInit: PlatformInitDoc? = null,
        verifiedEmail: String? = currentUserVerifiedEmail()
    ) {
        if (uid.isBlank() || pub == null) return
        try {
            val normalizedWallet = wallet?.normalized()
            val ownerVerified = isBootstrappedOwnerEmail(verifiedEmail) ||
                (platformInit?.superAdminUid?.isNotBlank() == true && platformInit.superAdminUid == uid)
            val resolvedRole = when {
                adminOp != null && adminOp.active -> parseAdminRole(adminOp.role)
                adminOp == null && ownerVerified -> AdminRole.SUPER_ADMIN
                else -> AdminRole.NONE
            }
            val status = when (priv?.accountStatus?.trim()?.uppercase()) {
                "SUSPENDED", "BANNED" -> AccountStatus.SUSPENDED
                "LOCKED" -> AccountStatus.LOCKED
                else -> AccountStatus.ACTIVE
            }
            val effectiveRole = if (status == AccountStatus.ACTIVE) resolvedRole else AdminRole.NONE
            val isPrimary = when {
                effectiveRole != AdminRole.SUPER_ADMIN -> false
                adminOp != null -> adminOp.isPrimarySuperAdmin || ownerVerified
                else -> ownerVerified
            }
            val customPermsCsv = parseCustomPermissionsCsv(adminOp?.permissions, effectiveRole, isPrimary)

            roomDb.withTransaction {
                val prev = roomDb.playerDao().getPlayerById(uid)
                val entity = PlayerEntity(
                    id = uid,
                    username = pub.username,
                    displayNameAr = pub.displayName,
                    displayNameEn = pub.displayName,
                    avatarTag = pub.avatarTag,
                    level = pub.level.toInt().coerceAtLeast(1),
                    xp = pub.xp.toInt().coerceAtLeast(0),
                    eloRating = pub.eloRating.toInt().coerceIn(100, 5000),
                    wins = pub.wins.toInt().coerceAtLeast(0),
                    losses = pub.losses.toInt().coerceAtLeast(0),
                    winStreak = pub.winStreak.toInt().coerceAtLeast(0),
                    lossStreak = prev?.lossStreak ?: 0,
                    isCurrentUser = true,
                    isDemoAccount = false,
                    isBot = false,
                    isSuspended = status != AccountStatus.ACTIVE,
                    adminRoleName = effectiveRole.name,
                    badgesJoined = prev?.badgesJoined.orEmpty(),
                    favoriteGameCode = pub.favoriteGame,
                    email = priv?.email ?: prev?.email.orEmpty(),
                    phone = priv?.phone ?: prev?.phone.orEmpty(),
                    accountStatusName = status.name,
                    referralCode = priv?.referralCode ?: prev?.referralCode.orEmpty(),
                    referredByCode = priv?.referredByCode ?: prev?.referredByCode.orEmpty(),
                    avatarMediaId = pub.photoUrl ?: prev?.avatarMediaId.orEmpty(),
                    passwordHash = optionalPasswordHash.ifBlank { prev?.passwordHash.orEmpty() },
                    passwordSalt = optionalPasswordSalt.ifBlank { prev?.passwordSalt.orEmpty() },
                    recoveryKeyHash = prev?.recoveryKeyHash.orEmpty(),
                    createdAt = pub.createdAt?.toDate()?.time ?: prev?.createdAt ?: System.currentTimeMillis(),
                    lastLoginAt = System.currentTimeMillis(),
                    isPrimarySuperAdmin = isPrimary,
                    customPermissionsCsv = customPermsCsv
                )
                roomDb.playerDao().clearCurrentUserFlags()
                roomDb.playerDao().upsert(entity)

                if (normalizedWallet != null) {
                    roomDb.walletDao().upsertWallet(
                        WalletStateEntity(
                            id = uid,
                            userId = uid,
                            currentPoints = normalizedWallet.currentPoints.toInt(),
                            availablePoints = normalizedWallet.effectiveAvailablePoints().toInt(),
                            reservedPoints = normalizedWallet.reservedPoints.toInt(),
                            totalEarned = normalizedWallet.totalEarned.toInt(),
                            totalSpent = normalizedWallet.totalSpent.toInt(),
                            platformCommissionPool = 0,
                            purchasedPoints = normalizedWallet.purchasedPoints.toInt(),
                            promoPoints = normalizedWallet.promoPoints.toInt(),
                            competitionPoints = normalizedWallet.competitionPoints.toInt()
                        )
                    )
                }

                if (effectiveRole == AdminRole.NONE || status != AccountStatus.ACTIVE) {
                    roomDb.sessionDao().revokeAllAdminSessions()
                } else if (grantAdminSession) {
                    val now = System.currentTimeMillis()
                    val existingAdminSes = roomDb.sessionDao().findActiveAdminSessionForUser(uid)
                    if (existingAdminSes == null ||
                        existingAdminSes.revoked ||
                        existingAdminSes.expiresAt <= now ||
                        existingAdminSes.adminRoleName != effectiveRole.name
                    ) {
                        roomDb.sessionDao().revokeAllAdminSessions()
                        roomDb.sessionDao().upsert(
                            UserSessionEntity(
                                id = "ses_adm_${uid.take(8)}",
                                userId = uid,
                                token = PasswordHasher.generateSessionToken(),
                                isAdminSession = true,
                                adminRoleName = effectiveRole.name,
                                deviceLabel = if (isPrimary) "Verified Google Super Admin" else "Verified Google Admin",
                                createdAt = now,
                                expiresAt = now + 8 * 3600_000L,
                                revoked = false
                            )
                        )
                    }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("FirebaseSync", "Account sync failed: ${e.message}")
        }
    }

    suspend fun syncTransactionsToRoom(uid: String, docs: List<WalletTransactionDoc>) {
        if (uid.isBlank() || docs.isEmpty()) return
        try {
            roomDb.withTransaction {
                val entities = docs.map { doc ->
                    val stableId = doc.id.ifBlank { doc.txRef }.ifBlank { UUID.randomUUID().toString() }
                    val existing = roomDb.walletDao().findById(stableId) ?: roomDb.walletDao().findByTxRef(doc.txRef)
                    WalletTxEntity(
                        id = existing?.id ?: stableId,
                        txRef = doc.txRef.ifBlank { stableId },
                        typeName = doc.typeName.ifBlank { TxType.ADMIN_ADJUSTMENT.name },
                        amount = doc.amount.toInt(),
                        balanceAfter = doc.balanceAfter.toInt(),
                        descriptionAr = existing?.descriptionAr?.takeIf { it.isNotBlank() } ?: doc.description,
                        descriptionEn = doc.description.ifBlank { existing?.descriptionEn.orEmpty() },
                        statusName = doc.status.ifBlank { TxStatus.COMPLETED.name },
                        paymentMethod = existing?.paymentMethod?.ifBlank { "FIRESTORE_LEDGER" } ?: "FIRESTORE_LEDGER",
                        evidenceNote = existing?.evidenceNote.orEmpty(),
                        timestamp = doc.createdAt?.toDate()?.time ?: existing?.timestamp ?: System.currentTimeMillis(),
                        userId = uid,
                        pointCategoryName = doc.pointCategory.ifBlank { PointCategory.COMPETITION.name },
                        balanceBefore = doc.balanceBefore.toInt(),
                        feeAmount = doc.feeAmount.toInt(),
                        metadata = existing?.metadata.orEmpty()
                    )
                }
                roomDb.walletDao().insertAllTx(entities)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("FirebaseSync", "Transactions sync failed: ${e.message}")
        }
    }

    suspend fun syncDirectChatsToRoom(activeUid: String, threads: List<DirectChatThreadDoc>) {
        if (activeUid.isBlank() || threads.isEmpty()) return
        try {
            roomDb.withTransaction {
                threads.forEach { doc ->
                    if (doc.participantUids.size != 2) return@forEach
                    val sorted = doc.participantUids.sorted()
                    val convId = doc.id.ifBlank { directChatIdFor(sorted[0], sorted[1]) }
                    val prev = roomDb.messagingDao().getConversationById(convId)?.toDomain()
                    val msgType = MessageType.entries.firstOrNull { it.name == doc.lastMessageType }
                        ?: prev?.lastMessageType ?: MessageType.TEXT
                    val unreadA = if (sorted[0] in doc.unreadByUids) maxOf(1, prev?.unreadCountForA ?: 0) else 0
                    val unreadB = if (sorted[1] in doc.unreadByUids) maxOf(1, prev?.unreadCountForB ?: 0) else 0
                    val updated = Conversation(
                        id = convId,
                        type = ConversationType.DIRECT,
                        participantA = sorted[0],
                        participantB = sorted[1],
                        titleAr = prev?.titleAr.orEmpty(),
                        titleEn = prev?.titleEn.orEmpty(),
                        lastMessagePreview = doc.lastMessagePreview.ifBlank { prev?.lastMessagePreview.orEmpty() },
                        lastMessageType = msgType,
                        lastMessageAt = doc.updatedAt?.toDate()?.time ?: prev?.lastMessageAt ?: System.currentTimeMillis(),
                        lastSenderId = doc.lastSenderId.ifBlank { prev?.lastSenderId.orEmpty() },
                        unreadCountForA = unreadA,
                        unreadCountForB = unreadB,
                        pinnedByA = prev?.pinnedByA ?: false,
                        pinnedByB = prev?.pinnedByB ?: false,
                        deletedByA = prev?.deletedByA ?: false,
                        deletedByB = prev?.deletedByB ?: false,
                        typingUserId = doc.typingUserId.orEmpty(),
                        typingUpdatedAt = doc.typingUpdatedAt?.toDate()?.time ?: 0L,
                        isOfficialVerified = false
                    )
                    roomDb.messagingDao().upsertConversation(ConversationEntity.fromDomain(updated))
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("FirebaseSync", "Direct chats sync failed: ${e.message}")
        }
    }

    suspend fun syncDirectMessagesToRoom(chatId: String, activeUid: String, docs: List<DirectChatMessageDoc>) {
        if (chatId.isBlank() || docs.isEmpty()) return
        try {
            roomDb.withTransaction {
                val entities = docs.map { doc ->
                    val stableId = doc.id.ifBlank { "msg_${doc.senderId.take(6)}_${doc.createdAt?.seconds ?: 0L}" }
                    val existing = roomDb.messagingDao().getMessageById(stableId)?.toDomain()
                    val status = when {
                        doc.readByUids.any { it != doc.senderId } -> MessageDeliveryStatus.READ
                        doc.senderId != activeUid -> MessageDeliveryStatus.DELIVERED
                        else -> MessageDeliveryStatus.DELIVERED
                    }
                    val domain = ChatMessage(
                        id = stableId,
                        conversationId = chatId,
                        senderId = doc.senderId,
                        senderUsername = doc.senderUsername,
                        type = MessageType.entries.firstOrNull { it.name == doc.messageType } ?: MessageType.TEXT,
                        bodyText = doc.bodyText,
                        attachmentPath = existing?.attachmentPath.orEmpty(),
                        attachmentName = existing?.attachmentName.orEmpty(),
                        attachmentSizeBytes = existing?.attachmentSizeBytes ?: 0L,
                        voiceDurationSec = existing?.voiceDurationSec ?: 0,
                        stickerCode = doc.stickerCode.orEmpty(),
                        sharedProfileUserId = doc.sharedProfileUserId.orEmpty(),
                        sharedProfileSummary = doc.sharedProfileSummary.orEmpty(),
                        gameId = doc.gameId?.let { GameId.entries.firstOrNull { g -> g.code == it } },
                        roomCode = doc.roomCode.orEmpty(),
                        replyToMessageId = doc.replyToMessageId.orEmpty(),
                        replyToPreview = doc.replyToPreview.orEmpty(),
                        reactions = doc.reactions,
                        deliveryStatus = status,
                        deletedBySender = doc.deletedBySender,
                        hiddenForUserIds = existing?.hiddenForUserIds ?: emptySet(),
                        isReported = existing?.isReported ?: false,
                        createdAt = doc.createdAt?.toDate()?.time ?: existing?.createdAt ?: System.currentTimeMillis(),
                        expiresAt = existing?.expiresAt ?: 0L
                    )
                    ChatMessageEntity.fromDomain(domain)
                }
                roomDb.messagingDao().insertMessages(entities)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("FirebaseSync", "Direct messages sync failed: ${e.message}")
        }
    }

    suspend fun syncPlatformConfigsToRoom(configs: List<PlatformConfigDoc>) {
        if (configs.isEmpty()) return
        try {
            roomDb.withTransaction {
                configs.forEach { doc ->
                    val jsonText = doc.payloadJson.trim()
                    if (!jsonText.startsWith("{")) return@forEach
                    val obj = runCatching { JSONObject(jsonText) }.getOrNull() ?: return@forEach
                    when (doc.id) {
                        "economy_global" -> {
                            val existing = roomDb.adminDao().observeEconomyConfig()
                            val current = EconomyConfig()
                            val commission = obj.optInt("commissionPercent", current.commissionPercent).coerceIn(0, 60)
                            val updated = EconomyConfig(
                                commissionPercent = commission,
                                winnerPercent = (100 - commission).coerceIn(40, 100),
                                brainDuelRounds = obj.optInt("brainDuelRounds", current.brainDuelRounds).coerceIn(3, 25),
                                shamCashEnabled = obj.optBoolean("shamCashEnabled", current.shamCashEnabled),
                                realMoneyEnabled = obj.optBoolean("realMoneyEnabled", current.realMoneyEnabled),
                                seasonNameAr = obj.optString("seasonNameAr", current.seasonNameAr).ifBlank { current.seasonNameAr },
                                seasonNameEn = obj.optString("seasonNameEn", current.seasonNameEn).ifBlank { current.seasonNameEn },
                                dailyLoginPoints = obj.optInt("dailyLoginPoints", current.dailyLoginPoints).coerceIn(0, 10_000),
                                dailyLoginXp = obj.optInt("dailyLoginXp", current.dailyLoginXp).coerceIn(0, 2_000),
                                competitiveEqualModeDefault = obj.optBoolean("competitiveEqualModeDefault", current.competitiveEqualModeDefault)
                            )
                            roomDb.adminDao().upsertEconomyConfig(EconomyConfigEntity.fromDomain(updated))
                        }
                        "platform_settings_global" -> {
                            val current = roomDb.platformV2Dao().getPlatformSettingsOnce()?.toDomain() ?: PlatformSettings()
                            val updated = current.copy(
                                platformTitleAr = obj.optString("platformTitleAr", current.platformTitleAr),
                                platformTitleEn = obj.optString("platformTitleEn", current.platformTitleEn),
                                maintenanceMode = obj.optBoolean("maintenanceMode", current.maintenanceMode),
                                maintenanceMessageAr = obj.optString("maintenanceMessageAr", current.maintenanceMessageAr),
                                maintenanceMessageEn = obj.optString("maintenanceMessageEn", current.maintenanceMessageEn),
                                allowRegistrations = obj.optBoolean("allowRegistrations", current.allowRegistrations),
                                enforceBotLabeling = obj.optBoolean("enforceBotLabeling", current.enforceBotLabeling),
                                defaultMatchmakingTimeoutSec = obj.optInt("defaultMatchmakingTimeoutSec", current.defaultMatchmakingTimeoutSec).coerceIn(5, 120),
                                realMoneyEnabled = obj.optBoolean("realMoneyEnabled", current.realMoneyEnabled),
                                withdrawalsEnabled = obj.optBoolean("withdrawalsEnabled", current.withdrawalsEnabled),
                                shamCashVerifiedApiReady = obj.optBoolean("shamCashVerifiedApiReady", current.shamCashVerifiedApiReady),
                                currencyCode = obj.optString("currencyCode", current.currencyCode),
                                currencySymbolAr = obj.optString("currencySymbolAr", current.currencySymbolAr),
                                updatedAt = doc.updatedAt?.toDate()?.time ?: System.currentTimeMillis()
                            )
                            roomDb.platformV2Dao().upsertPlatformSettings(PlatformSettingsEntity.fromDomain(updated))
                        }
                        "referral_global" -> {
                            val current = roomDb.referralDao().getConfigOnce()?.toDomain() ?: ReferralConfig()
                            val catName = obj.optString("rewardCategory", current.rewardCategory.name)
                            val updated = ReferralConfig(
                                enabled = obj.optBoolean("enabled", current.enabled),
                                referrerRewardPoints = obj.optInt("referrerRewardPoints", current.referrerRewardPoints).coerceIn(0, 50_000),
                                inviteeWelcomePoints = obj.optInt("inviteeWelcomePoints", current.inviteeWelcomePoints).coerceIn(0, 50_000),
                                maxReferralsPerUser = obj.optInt("maxReferralsPerUser", current.maxReferralsPerUser).coerceIn(0, 500),
                                rewardCategory = PointCategory.entries.firstOrNull { it.name == catName } ?: current.rewardCategory
                            )
                            roomDb.referralDao().upsertConfig(ReferralConfigEntity.fromDomain(updated))
                        }
                    }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("FirebaseSync", "Platform config sync failed: ${e.message}")
        }
    }

    suspend fun clearLocalRoomSessionOnSignOut() {
        try {
            roomDb.sessionDao().revokeAllAdminSessions()
            roomDb.sessionDao().revokeAllPlayerSessions()
            roomDb.playerDao().clearCurrentUserFlags()
        } catch (_: Exception) {
        }
    }

    companion object {
        const val BOOTSTRAPPED_OWNER_EMAIL = "liwahaldopal092@gmail.com"

        fun isBootstrappedOwnerEmail(email: String?): Boolean =
            email?.trim().equals(BOOTSTRAPPED_OWNER_EMAIL, ignoreCase = true)

        fun parseAdminRole(rawRole: String?): AdminRole = when (rawRole?.trim()?.uppercase()) {
            "SUPER_ADMIN" -> AdminRole.SUPER_ADMIN
            "ADMIN" -> AdminRole.ADMIN
            "MANAGER", "MODERATOR" -> AdminRole.MANAGER
            else -> AdminRole.NONE
        }

        fun parseCustomPermissionsCsv(
            rawPermissions: List<String>?,
            effectiveRole: AdminRole,
            isPrimarySuperAdmin: Boolean
        ): String? {
            if (effectiveRole == AdminRole.NONE) return null
            if (effectiveRole == AdminRole.SUPER_ADMIN && isPrimarySuperAdmin) return null
            if (rawPermissions.isNullOrEmpty()) return null
            if (rawPermissions.any { it.trim().equals("ALL_ACCESS", ignoreCase = true) }) {
                return null
            }
            val mapped = rawPermissions
                .mapNotNull { name -> AdminPermission.entries.firstOrNull { it.name == name.trim() } }
                .toSet()
            if (mapped.isEmpty()) return null
            return AdminPermissionMatrix.serializePermissions(mapped)
        }
    }
}
