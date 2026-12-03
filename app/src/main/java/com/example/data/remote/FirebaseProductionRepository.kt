package com.example.data.remote

import android.content.Context
import android.net.Uri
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
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.DocumentSnapshot.ServerTimestampBehavior
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import com.google.firebase.functions.FirebaseFunctions
import com.google.firebase.functions.FirebaseFunctionsException
import com.google.firebase.storage.FirebaseStorage
import com.google.firebase.storage.storageMetadata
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

    private val functions: FirebaseFunctions by lazy {
        FirebaseFunctions.getInstance(db.app, "us-central1")
    }

    private val storage: FirebaseStorage by lazy {
        FirebaseStorage.getInstance(db.app)
    }

    private fun requireUserId(): String =
        auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Google Sign-In required before accessing Firestore.")

    private fun sanitizeDocId(raw: String): String =
        raw.trim().replace(Regex("[^a-zA-Z0-9_\\-]"), "_").ifBlank { "id" }.take(120)

    private suspend fun callFunction(name: String, data: Map<String, Any?>): Map<*, *> {
        return try {
            val res = functions.getHttpsCallable(name).call(data).await()
            (res.data as? Map<*, *>) ?: emptyMap<String, Any?>()
        } catch (e: CancellationException) {
            throw e
        } catch (e: FirebaseFunctionsException) {
            throw IllegalStateException(e.message ?: "Cloud Function $name failed (${e.code})")
        }
    }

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

    fun observeCloudTestTopUpRequests(uid: String, isFinanceAdmin: Boolean): Flow<List<TestTopUpRequest>> {
        if (uid.isBlank() || auth.currentUser?.uid.isNullOrBlank()) return flowOf(emptyList())
        val query = if (isFinanceAdmin) {
            db.collection("test_topup_requests")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(100)
        } else {
            db.collection("test_topup_requests")
                .whereEqualTo("userId", uid)
                .limit(50)
        }
        return query.snapshots().map { snap ->
            snap.toObjects(TestTopUpRequestDoc::class.java, ServerTimestampBehavior.ESTIMATE)
                .map { doc ->
                    TestTopUpRequest(
                        id = doc.id,
                        userId = doc.userId,
                        username = doc.username.ifBlank { doc.userId },
                        amount = doc.amount.toInt().coerceAtLeast(0),
                        note = doc.note,
                        status = TopUpReviewStatus.entries.firstOrNull { it.name == doc.status } ?: TopUpReviewStatus.PENDING_REVIEW,
                        walletMode = doc.walletMode.ifBlank { "TEST" },
                        isRealMoney = doc.isRealMoney,
                        reviewedBy = doc.reviewedBy.orEmpty(),
                        reviewNote = doc.reviewNote.orEmpty(),
                        createdAt = doc.createdAt?.toDate()?.time ?: 0L,
                        reviewedAt = doc.reviewedAt?.toDate()?.time ?: 0L
                    )
                }
                .sortedByDescending { it.createdAt }
        }
    }

    fun observeCloudAllTransactions(): Flow<List<WalletTransaction>> {
        if (auth.currentUser?.uid.isNullOrBlank()) return flowOf(emptyList())
        return db.collectionGroup("transactions")
            .limit(200)
            .snapshots()
            .map { snap ->
                snap.toObjects(WalletTransactionDoc::class.java, ServerTimestampBehavior.ESTIMATE)
                    .map { doc ->
                        val stableId = doc.id.ifBlank { doc.txRef }
                        WalletTransaction(
                            id = stableId,
                            txRef = doc.txRef.ifBlank { stableId },
                            type = TxType.entries.firstOrNull { it.name == doc.typeName } ?: TxType.ADMIN_ADJUSTMENT,
                            amount = doc.amount.toInt(),
                            balanceAfter = doc.balanceAfter.toInt(),
                            descriptionAr = doc.description,
                            descriptionEn = doc.description,
                            status = TxStatus.entries.firstOrNull { it.name == doc.status } ?: TxStatus.COMPLETED,
                            paymentMethod = "FIRESTORE_LEDGER",
                            evidenceNote = "",
                            timestamp = doc.createdAt?.toDate()?.time ?: 0L,
                            userId = doc.userId,
                            pointCategory = PointCategory.entries.firstOrNull { it.name == doc.pointCategory } ?: PointCategory.COMPETITION,
                            balanceBefore = doc.balanceBefore.toInt(),
                            feeAmount = doc.feeAmount.toInt(),
                            metadata = "",
                            walletMode = doc.walletMode.ifBlank { "TEST" },
                            isRealMoney = doc.isRealMoney
                        )
                    }
                    .sortedByDescending { it.timestamp }
            }
    }

    fun observeCloudAuditLogs(): Flow<List<AuditLogEntry>> {
        if (auth.currentUser?.uid.isNullOrBlank()) return flowOf(emptyList())
        return db.collection("admin_audit_logs")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(150)
            .snapshots()
            .map { snap ->
                snap.toObjects(AdminAuditLogDoc::class.java, ServerTimestampBehavior.ESTIMATE)
                    .map { doc ->
                        AuditLogEntry(
                            id = doc.id.ifBlank { "${doc.actorUserId}_${doc.createdAt?.seconds ?: 0L}" },
                            actorName = doc.actorUserId,
                            actorRole = parseAdminRole(doc.actorRole),
                            actionAr = "${doc.action}: ${doc.details}",
                            actionEn = "${doc.action}: ${doc.details}",
                            targetId = doc.targetId,
                            timestamp = doc.createdAt?.toDate()?.time ?: 0L
                        )
                    }
            }
    }

    fun observeCloudNotifications(uid: String): Flow<List<UserNotificationDoc>> {
        if (uid.isBlank() || auth.currentUser?.uid.isNullOrBlank()) return flowOf(emptyList())
        return db.collection("notifications")
            .whereEqualTo("targetUserId", uid)
            .limit(100)
            .snapshots()
            .map { snap ->
                snap.toObjects(UserNotificationDoc::class.java, ServerTimestampBehavior.ESTIMATE)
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
        avatarPhotoUrl: String?,
        onStageChanged: (RegistrationStage) -> Unit = {}
    ): Result<Unit> {
        var docPath = "users_public"
        var stage = RegistrationStage.IDLE
        return try {
            val user = auth.currentUser
                ?: throw IllegalStateException("Google Sign-In required first.")
            val uid = user.uid
            stage = RegistrationStage.AUTH_VERIFIED
            onStageChanged(stage)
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
                onStageChanged(RegistrationStage.FAILED)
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

            // Write verified stage-by-stage with idempotency
            docPath = "users_public/$uid"
            if (existingPub == null) {
                db.collection("users_public").document(uid).set(pubDoc.toCreateMap()).await()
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
                db.collection("users_public").document(uid).update(updates).await()
            }
            stage = RegistrationStage.PUBLIC_PROFILE_WRITTEN
            onStageChanged(stage)

            docPath = "users_private/$uid"
            if (existingPriv == null) {
                db.collection("users_private").document(uid).set(privDoc.toCreateMap()).await()
            } else if (!cleanPhone.isNullOrBlank() || !refInput.isNullOrBlank()) {
                val privUpdates = mutableMapOf<String, Any>("updatedAt" to FieldValue.serverTimestamp())
                if (!cleanPhone.isNullOrBlank()) privUpdates["phone"] = cleanPhone
                if (!refInput.isNullOrBlank() && existingPriv.referredByCode.isNullOrBlank()) {
                    privUpdates["referredByCode"] = refInput
                }
                db.collection("users_private").document(uid).update(privUpdates).await()
            }
            stage = RegistrationStage.PRIVATE_PROFILE_WRITTEN
            onStageChanged(stage)

            docPath = "wallets/$uid"
            if (existingWallet == null) {
                db.collection("wallets").document(uid).set(walletDoc.toZeroCreateMap(uid)).await()
            }
            stage = RegistrationStage.WALLET_CREATED
            onStageChanged(stage)

            syncCloudAccountToRoom(
                uid = uid,
                pub = pubDoc,
                priv = privDoc,
                wallet = walletDoc,
                adminOp = existingAdmin,
                grantAdminSession = existingAdmin?.active == true
            )
            stage = RegistrationStage.ROOM_SYNCED
            onStageChanged(stage)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            onStageChanged(RegistrationStage.FAILED)
            Log.e("FirebaseRegister", "Registration failed at stage $stage ($docPath): ${e.message}", e)
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(IllegalStateException("[$stage] ${e.message ?: "Registration failed"}", e))
        }
    }

    suspend fun uploadAvatarPhoto(
        context: Context,
        uri: Uri,
        previousStoragePath: String? = null
    ): Result<Pair<String, String>> {
        val uid = auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: return Result.failure(IllegalStateException("Google Sign-In required"))
        val pubPath = "users_public/$uid"
        return try {
            val mime = context.contentResolver.getType(uri) ?: "image/jpeg"
            require(mime.startsWith("image/", ignoreCase = true)) { "Only image files are supported" }
            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: throw IllegalStateException("Unable to read selected image")
            require(bytes.isNotEmpty() && bytes.size <= 5 * 1024 * 1024) {
                "Avatar image must be between 1 byte and 5 MB"
            }
            val storagePath = "avatars/$uid/avatar_${System.currentTimeMillis()}.jpg"
            val ref = storage.reference.child(storagePath)
            val meta = storageMetadata { contentType = mime }
            ref.putBytes(bytes, meta).await()
            val downloadUrl = ref.downloadUrl.await().toString()

            db.collection("users_public").document(uid).update(
                mapOf(
                    "photoUrl" to downloadUrl,
                    "photoStoragePath" to storagePath,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            roomDb.playerDao().getPlayerById(uid)?.let { prev ->
                roomDb.playerDao().upsert(
                    prev.copy(
                        photoUrl = downloadUrl,
                        photoStoragePath = storagePath
                    )
                )
            }

            if (!previousStoragePath.isNullOrBlank() &&
                previousStoragePath != storagePath &&
                previousStoragePath.startsWith("avatars/$uid/")
            ) {
                runCatching { storage.reference.child(previousStoragePath).delete().await() }
            }
            Result.success(downloadUrl to storagePath)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, pubPath)
            Result.failure(e)
        }
    }

    suspend fun uploadCmsMedia(
        context: Context,
        assetId: String,
        uri: Uri,
        placement: MediaPlacement
    ): Result<Pair<String, String>> {
        val uid = auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: return Result.failure(IllegalStateException("Google Sign-In required"))
        return try {
            val mime = context.contentResolver.getType(uri) ?: "image/jpeg"
            require(mime.startsWith("image/", ignoreCase = true)) { "Only image files are supported" }
            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: throw IllegalStateException("Unable to read selected image")
            require(bytes.isNotEmpty() && bytes.size <= 8 * 1024 * 1024) {
                "CMS media image must be between 1 byte and 8 MB"
            }
            val cleanId = sanitizeDocId(assetId)
            val storagePath = "cms_media/${placement.name.lowercase()}/$cleanId.jpg"
            val ref = storage.reference.child(storagePath)
            val meta = storageMetadata {
                contentType = mime
                setCustomMetadata("uploadedBy", uid)
            }
            ref.putBytes(bytes, meta).await()
            val downloadUrl = ref.downloadUrl.await().toString()
            Result.success(downloadUrl to storagePath)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun fetchAdminUsersPage(
        lastCursor: DocumentSnapshot? = null,
        pageSize: Long = 50L
    ): Result<AdminUsersPage> {
        val path = "users_public"
        return try {
            requireUserId()
            val safeLimit = pageSize.coerceIn(10L, 100L)
            var query: Query = db.collection("users_public")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(safeLimit + 1L)
            if (lastCursor != null) {
                query = query.startAfter(lastCursor)
            }
            val snap = query.get().await()
            val docs = snap.documents
            val hasMore = docs.size > safeLimit.toInt()
            val pageDocs = docs.take(safeLimit.toInt())
            val existingRoom = roomDb.playerDao().getAllOnce().associateBy { it.id }
            val mapped = pageDocs.mapNotNull { docSnap ->
                val pub = docSnap.toObject(UserPublicProfileDoc::class.java, ServerTimestampBehavior.ESTIMATE)
                    ?: return@mapNotNull null
                val targetId = pub.userId.ifBlank { docSnap.id }
                val prev = existingRoom[targetId]?.toDomain()
                PlayerAccount(
                    id = targetId,
                    username = pub.username.ifBlank { prev?.username ?: targetId.take(8) },
                    displayNameAr = pub.displayName.ifBlank { prev?.displayNameAr ?: pub.username },
                    displayNameEn = pub.displayName.ifBlank { prev?.displayNameEn ?: pub.username },
                    avatarTag = pub.avatarTag.ifBlank { prev?.avatarTag ?: "1V" },
                    level = pub.level.toInt().coerceAtLeast(1),
                    xp = pub.xp.toInt().coerceAtLeast(0),
                    eloRating = pub.eloRating.toInt().coerceIn(100, 5000),
                    wins = pub.wins.toInt().coerceAtLeast(0),
                    losses = pub.losses.toInt().coerceAtLeast(0),
                    winStreak = pub.winStreak.toInt().coerceAtLeast(0),
                    lossStreak = prev?.lossStreak ?: 0,
                    isCurrentUser = prev?.isCurrentUser ?: false,
                    isDemoAccount = false,
                    isBot = false,
                    isSuspended = prev?.isSuspended ?: false,
                    adminRole = prev?.adminRole ?: AdminRole.NONE,
                    badges = prev?.badges ?: emptyList(),
                    favoriteGame = GameId.fromCode(pub.favoriteGame.ifBlank { prev?.favoriteGame?.code ?: GameId.BRAIN_DUEL.code }),
                    email = prev?.email.orEmpty(),
                    phone = prev?.phone.orEmpty(),
                    accountStatus = prev?.accountStatus ?: AccountStatus.ACTIVE,
                    referralCode = prev?.referralCode.orEmpty(),
                    referredByCode = prev?.referredByCode.orEmpty(),
                    avatarMediaId = prev?.avatarMediaId.orEmpty(),
                    photoUrl = pub.photoUrl.orEmpty().ifBlank { prev?.photoUrl.orEmpty() },
                    photoStoragePath = pub.photoStoragePath.orEmpty().ifBlank { prev?.photoStoragePath.orEmpty() },
                    createdAt = pub.createdAt?.toDate()?.time ?: prev?.createdAt ?: 0L,
                    lastLoginAt = pub.lastSeenAt?.toDate()?.time ?: prev?.lastLoginAt ?: 0L,
                    isPrimarySuperAdmin = prev?.isPrimarySuperAdmin ?: false,
                    customPermissions = prev?.customPermissions
                )
            }
            Result.success(
                AdminUsersPage(
                    users = mapped,
                    lastSnapshot = pageDocs.lastOrNull(),
                    hasMore = hasMore
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    suspend fun updateCloudProfile(
        displayName: String,
        phone: String,
        favoriteGame: GameId,
        photoUrl: String?,
        photoStoragePath: String? = null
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
            if (!photoStoragePath.isNullOrBlank() && photoStoragePath.length <= 300) {
                pubUpdates["photoStoragePath"] = photoStoragePath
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

    // ==================== ADMIN WALLET ADJUSTMENT & TEST WALLET OPERATIONS ====================

    suspend fun adminAdjustPlayerWallet(
        playerId: String,
        category: PointCategory,
        delta: Int,
        reasonEn: String
    ): Result<Unit> {
        val cleanId = sanitizeDocId(playerId)
        val path = "wallets/$cleanId"
        return try {
            requireUserId()
            require(cleanId.isNotBlank()) { "Player ID is required" }
            require(delta != 0) { "Adjustment delta must be non-zero" }
            val idemKey = UUID.randomUUID().toString().replace("-", "").take(24)
            callFunction(
                "adminAdjustWallet",
                mapOf(
                    "targetUid" to cleanId,
                    "idempotencyKey" to idemKey,
                    "delta" to delta,
                    "category" to category.name,
                    "reason" to reasonEn.trim().ifBlank { "Admin TEST wallet adjustment" }.take(200)
                )
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun attemptRealWithdrawalBlocked(amount: Int): Result<Unit> {
        val uid = auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: return Result.failure(SecurityException("Real-money withdrawals are permanently disabled during Live Testing Mode."))
        return try {
            callFunction("attemptRealWithdrawal", mapOf("amount" to amount.coerceAtLeast(0)))
            Result.failure(SecurityException("Real-money withdrawals are permanently disabled during Live Testing Mode."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "wallets/$uid")
            Result.failure(e)
        }
    }

    suspend fun submitCloudTestTopUpRequest(amount: Int, note: String): Result<TestTopUpRequest> {
        val path = "test_topup_requests"
        return try {
            val uid = requireUserId()
            require(amount in 1..10_000_000) { "Amount must be between 1 and 10,000,000 SYP (TEST)" }
            val idemKey = UUID.randomUUID().toString().replace("-", "").take(24)
            val res = callFunction(
                "requestTestTopUp",
                mapOf(
                    "amount" to amount,
                    "idempotencyKey" to idemKey,
                    "note" to note.trim().ifBlank { "Simulated TEST top-up request" }.take(240)
                )
            )
            val reqId = (res["requestId"] as? String).orEmpty().ifBlank { "topup_$idemKey" }
            Result.success(
                TestTopUpRequest(
                    id = reqId,
                    userId = uid,
                    username = uid,
                    amount = amount,
                    note = note.trim().ifBlank { "Simulated TEST top-up request" },
                    status = TopUpReviewStatus.PENDING_REVIEW,
                    walletMode = "TEST",
                    isRealMoney = false,
                    createdAt = System.currentTimeMillis()
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun reviewCloudTestTopUpRequest(
        requestId: String,
        approve: Boolean,
        reviewNote: String = ""
    ): Result<Unit> {
        val cleanReqId = sanitizeDocId(requestId)
        val path = "test_topup_requests/$cleanReqId"
        return try {
            requireUserId()
            callFunction(
                "adminReviewTestTopUp",
                mapOf(
                    "requestId" to cleanReqId,
                    "approve" to approve,
                    "reviewNote" to reviewNote.trim().take(240)
                )
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun resolveCloudTransferRecipient(query: String): Result<TransferRecipientPreview> {
        val cleanQuery = query.trim()
        return try {
            requireUserId()
            require(cleanQuery.isNotBlank()) { "Recipient username or ID is required." }
            val res = callFunction("resolveTransferRecipient", mapOf("query" to cleanQuery))
            Result.success(
                TransferRecipientPreview(
                    uid = (res["uid"] as? String).orEmpty(),
                    username = (res["username"] as? String).orEmpty(),
                    displayName = (res["displayName"] as? String).orEmpty(),
                    avatarTag = (res["avatarTag"] as? String).orEmpty().ifBlank { "1V" },
                    photoUrl = (res["photoUrl"] as? String).orEmpty(),
                    accountStatus = (res["accountStatus"] as? String).orEmpty().ifBlank { "ACTIVE" },
                    hasWallet = res["hasWallet"] as? Boolean ?: false
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "users_public")
            Result.failure(e)
        }
    }

    suspend fun internalCloudTestTransfer(
        toUid: String = "",
        recipientQuery: String = "",
        amount: Int,
        note: String = "",
        idempotencyKey: String = UUID.randomUUID().toString().replace("-", "").take(24)
    ): Result<Unit> {
        val cleanTarget = if (toUid.isNotBlank()) sanitizeDocId(toUid) else ""
        val cleanQuery = recipientQuery.trim()
        val path = if (cleanTarget.isNotBlank()) "wallets/$cleanTarget" else "wallets"
        return try {
            val uid = requireUserId()
            require(cleanTarget.isNotBlank() || cleanQuery.isNotBlank()) { "Recipient username or ID is required." }
            if (cleanTarget.isNotBlank()) {
                require(cleanTarget != uid) { "Cannot transfer CLUB POINTS to your own account." }
            }
            require(amount in 1..10_000_000) { "Transfer amount must be positive CLUB POINTS." }
            val payload = mutableMapOf<String, Any?>(
                "amount" to amount,
                "idempotencyKey" to idempotencyKey.trim().ifBlank { UUID.randomUUID().toString().replace("-", "").take(24) },
                "note" to note.trim().ifBlank { "CLUB POINTS sandbox transfer" }.take(160)
            )
            if (cleanTarget.isNotBlank()) payload["toUid"] = cleanTarget
            if (cleanQuery.isNotBlank()) payload["recipientQuery"] = cleanQuery
            callFunction("internalTestTransfer", payload)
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
            if (cleanId == actorUid) {
                return Result.failure(SecurityException("Primary Super Admin account cannot be modified"))
            }
            val sanitizedPerms = ((permissions ?: AdminPermissionMatrix.permissionsFor(role)) -
                AdminPermissionMatrix.superAdminExclusivePermissions)
                .map { it.name }
                .take(32)
            callFunction(
                "adminAssignRole",
                mapOf(
                    "targetUid" to cleanId,
                    "role" to role.name,
                    "permissions" to sanitizedPerms
                )
            )
            if (!active) {
                setCloudAdminActive(cleanId, false)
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
                return Result.failure(SecurityException("Primary Super Admin cannot be revoked"))
            }
            callFunction(
                "adminAssignRole",
                mapOf(
                    "targetUid" to cleanId,
                    "role" to "NONE",
                    "permissions" to emptyList<String>()
                )
            )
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
            val mappedStatus = when (status) {
                AccountStatus.ACTIVE -> "ACTIVE"
                AccountStatus.SUSPENDED, AccountStatus.LOCKED -> "SUSPENDED"
            }
            callFunction(
                "adminSetAccountStatus",
                mapOf(
                    "targetUid" to cleanId,
                    "accountStatus" to mappedStatus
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

    // ==================== SHAM CASH & PLATFORM CONFIG CLOUD SYNC ====================

    suspend fun submitCloudShamCashRequest(tx: WalletTransaction): Result<Unit> {
        val uid = auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: return Result.failure(IllegalStateException("Google Sign-In required"))
        val cleanId = sanitizeDocId(tx.id)
        val path = "wallets/$uid/transactions/$cleanId"
        return try {
            callFunction(
                "submitShamCashVerification",
                mapOf(
                    "amountPoints" to tx.amount.coerceAtLeast(1),
                    "idempotencyKey" to cleanId,
                    "evidenceNote" to tx.evidenceNote.trim().ifBlank { "Sham Cash verification request" }.take(240)
                )
            )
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
        val walletPath = "wallets/$cleanTarget"
        return try {
            requireUserId()
            if (cleanTarget.startsWith("adm_") || cleanTarget.startsWith("admin_") || cleanTarget.startsWith("usr_")) {
                return Result.success(Unit)
            }
            callFunction(
                "adminReviewShamCash",
                mapOf(
                    "targetUid" to cleanTarget,
                    "txId" to cleanTxId,
                    "approve" to approve,
                    "reviewNote" to if (approve) "Approved by Finance Admin" else "Rejected by Finance Admin"
                )
            )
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

                val claimed = db.runTransaction { tx ->
                    val freshCand = tx.get(candidateRef)
                    if (!freshCand.exists() || freshCand.getString("status") != "SEARCHING") {
                        return@runTransaction false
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
                    if (entryFee > 0L) {
                        try {
                            callFunction(
                                "reserveMatchEntry",
                                mapOf(
                                    "matchId" to matchId,
                                    "entryFee" to entryFee,
                                    "gameId" to game.id.code
                                )
                            )
                        } catch (reserveErr: Exception) {
                            runCatching { cancelPreparingMatch(matchId) }
                            throw reserveErr
                        }
                    }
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

            // No claimable candidate: reserve entry fee on server (if paid), then create SEARCHING ticket
            val queueHoldId = "q_${sanitizeDocId(game.id.code)}_$uid"
            if (entryFee > 0L) {
                callFunction(
                    "reserveMatchEntry",
                    mapOf(
                        "matchId" to queueHoldId,
                        "entryFee" to entryFee,
                        "gameId" to game.id.code
                    )
                )
            }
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
            try {
                myTicketRef.set(ticket.toCreateSearchingMap()).await()
            } catch (ticketErr: Exception) {
                if (entryFee > 0L) {
                    runCatching {
                        callFunction("cancelMatchAndRefund", mapOf("matchId" to queueHoldId, "reason" to "Ticket creation failed"))
                    }
                }
                throw ticketErr
            }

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

            val resolvedOppRating = fetchPlayerEloRating(opponentUid)
            var createdNewSession = false
            var effectiveFee = entryFee
            val outcome = db.runTransaction { tx ->
                val snap = tx.get(matchRef)
                val existingSession = if (snap.exists()) {
                    snap.toObject(MatchSessionDoc::class.java, ServerTimestampBehavior.ESTIMATE)
                } else null

                if (existingSession != null && (existingSession.status == "COMPLETED" || existingSession.status == "CANCELLED")) {
                    throw IllegalStateException("This challenge room has already ended")
                }

                val isHost = existingSession == null || existingSession.hostUid == uid
                effectiveFee = existingSession?.entryFeePerPlayer ?: entryFee
                if (existingSession == null) {
                    createdNewSession = true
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

            if (effectiveFee > 0L) {
                try {
                    callFunction(
                        "reserveMatchEntry",
                        mapOf(
                            "matchId" to matchId,
                            "entryFee" to effectiveFee,
                            "gameId" to game.id.code
                        )
                    )
                } catch (reserveErr: Exception) {
                    if (createdNewSession) {
                        runCatching { cancelPreparingMatch(matchId) }
                    }
                    throw reserveErr
                }
            }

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
            val snap = docRef.get().await()
            if (snap.exists()) {
                val status = snap.getString("status")
                val entryFee = snap.getLong("entryFee") ?: 0L
                runCatching { docRef.delete().await() }
                if (status == "SEARCHING" && entryFee > 0L) {
                    val queueHoldId = "q_${sanitizeDocId(gameId.code)}_$uid"
                    callFunction(
                        "cancelMatchAndRefund",
                        mapOf(
                            "matchId" to queueHoldId,
                            "reason" to if (isTimeout) "Queue timeout release" else "Queue cancelled release"
                        )
                    )
                }
            }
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
        val cleanId = sanitizeDocId(matchId)
        val path = "match_sessions/$cleanId"
        return try {
            requireUserId()
            callFunction(
                "cancelMatchAndRefund",
                mapOf(
                    "matchId" to cleanId,
                    "reason" to "Match cancelled before completion"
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

    suspend fun refundCancelledMatchIfNeeded(matchId: String) {
        if (auth.currentUser?.uid.isNullOrBlank()) return
        val cleanId = sanitizeDocId(matchId)
        try {
            callFunction(
                "cancelMatchAndRefund",
                mapOf(
                    "matchId" to cleanId,
                    "reason" to "Match cancelled release"
                )
            )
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
    ): Result<OnlineMatchSettlementResult> {
        val cleanId = sanitizeDocId(matchId)
        val sessionPath = "match_sessions/$cleanId"
        return try {
            requireUserId()
            val snap = db.collection("match_sessions").document(cleanId).get().await()
            val session = snap.toObject(MatchSessionDoc::class.java, ServerTimestampBehavior.ESTIMATE)
                ?: return Result.failure(IllegalStateException("Match session not found"))

            if (session.status == "CANCELLED") {
                refundCancelledMatchIfNeeded(cleanId)
                return Result.success(OnlineMatchSettlementResult.Cancelled(cleanId))
            }

            val res = callFunction(
                "settleMatch",
                mapOf(
                    "matchId" to cleanId,
                    "myScore" to myFinalScore.coerceAtLeast(0),
                    "opponentScore" to opponentFinalScore.coerceAtLeast(0)
                )
            )
            val status = (res["status"] as? String).orEmpty().uppercase()
            val awaitConf = (res["awaitConfirmation"] as? Boolean) ?: false
            val disputed = (res["disputed"] as? Boolean) ?: false
            val settled = (res["settled"] as? Boolean) ?: false

            when {
                disputed || status == "DISPUTED" -> Result.success(
                    OnlineMatchSettlementResult.Disputed(
                        matchId = cleanId,
                        reason = (res["reason"] as? String).orEmpty().ifBlank { "Player result reports did not match" }
                    )
                )
                awaitConf || status == "AWAITING_CONFIRMATION" -> Result.success(
                    OnlineMatchSettlementResult.AwaitingConfirmation(
                        matchId = cleanId,
                        confirmationDeadlineMs = (res["confirmationDeadlineMs"] as? Number)?.toLong() ?: 0L
                    )
                )
                settled || status == "COMPLETED" -> {
                    acknowledgeMatchedTicketCleanup(GameId.fromCode(session.gameId))
                    Result.success(
                        OnlineMatchSettlementResult.Settled(
                            matchId = cleanId,
                            winnerUid = res["winnerUid"] as? String,
                            draw = (res["draw"] as? Boolean) ?: false,
                            winnerReward = (res["winnerReward"] as? Number)?.toInt() ?: session.winnerReward.toInt(),
                            platformFee = (res["platformFee"] as? Number)?.toInt() ?: session.platformFee.toInt()
                        )
                    )
                }
                else -> Result.success(
                    OnlineMatchSettlementResult.AwaitingConfirmation(
                        matchId = cleanId,
                        confirmationDeadlineMs = (res["confirmationDeadlineMs"] as? Number)?.toLong() ?: 0L
                    )
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, sessionPath)
            Result.failure(e)
        }
    }

    suspend fun claimMatchTimeoutResolution(
        matchId: String,
        outcome: String = "DRAW_REFUND"
    ): Result<OnlineMatchSettlementResult> {
        val cleanId = sanitizeDocId(matchId)
        val sessionPath = "match_sessions/$cleanId"
        return try {
            requireUserId()
            val res = callFunction(
                "resolveMatchDispute",
                mapOf(
                    "matchId" to cleanId,
                    "outcome" to outcome,
                    "timeoutClaim" to true,
                    "reason" to "Participant timeout claim after confirmation window"
                )
            )
            val status = (res["status"] as? String).orEmpty().uppercase()
            if (status == "CANCELLED") {
                Result.success(OnlineMatchSettlementResult.Cancelled(cleanId))
            } else {
                Result.success(
                    OnlineMatchSettlementResult.Settled(
                        matchId = cleanId,
                        winnerUid = res["winnerUid"] as? String,
                        draw = (res["draw"] as? Boolean) ?: false,
                        winnerReward = (res["winnerReward"] as? Number)?.toInt() ?: 0,
                        platformFee = (res["platformFee"] as? Number)?.toInt() ?: 0
                    )
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, sessionPath)
            Result.failure(e)
        }
    }

    suspend fun adminResolveMatchDispute(
        matchId: String,
        outcome: String,
        reason: String
    ): Result<OnlineMatchSettlementResult> {
        val cleanId = sanitizeDocId(matchId)
        val sessionPath = "match_sessions/$cleanId"
        return try {
            requireUserId()
            val res = callFunction(
                "resolveMatchDispute",
                mapOf(
                    "matchId" to cleanId,
                    "outcome" to outcome,
                    "timeoutClaim" to false,
                    "reason" to reason.trim().ifBlank { "Admin dispute resolution" }.take(200)
                )
            )
            val status = (res["status"] as? String).orEmpty().uppercase()
            if (status == "CANCELLED") {
                Result.success(OnlineMatchSettlementResult.Cancelled(cleanId))
            } else {
                Result.success(
                    OnlineMatchSettlementResult.Settled(
                        matchId = cleanId,
                        winnerUid = res["winnerUid"] as? String,
                        draw = (res["draw"] as? Boolean) ?: false,
                        winnerReward = (res["winnerReward"] as? Number)?.toInt() ?: 0,
                        platformFee = (res["platformFee"] as? Number)?.toInt() ?: 0
                    )
                )
            }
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
                            avatarMediaId = prev.avatarMediaId.takeIf { !it.startsWith("http") }.orEmpty(),
                            photoUrl = doc.photoUrl?.takeIf { it.isNotBlank() } ?: prev.photoUrl,
                            photoStoragePath = doc.photoStoragePath?.takeIf { it.isNotBlank() } ?: prev.photoStoragePath,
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
                            avatarMediaId = "",
                            photoUrl = doc.photoUrl.orEmpty(),
                            photoStoragePath = doc.photoStoragePath.orEmpty(),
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
                    avatarMediaId = prev?.avatarMediaId?.takeIf { !it.startsWith("http") }.orEmpty(),
                    photoUrl = pub.photoUrl?.takeIf { it.isNotBlank() } ?: prev?.photoUrl.orEmpty(),
                    photoStoragePath = pub.photoStoragePath?.takeIf { it.isNotBlank() } ?: prev?.photoStoragePath.orEmpty(),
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

    suspend fun syncCloudNotificationsToRoom(uid: String, docs: List<UserNotificationDoc>) {
        if (uid.isBlank() || docs.isEmpty()) return
        try {
            roomDb.withTransaction {
                docs.forEach { doc ->
                    val stableId = doc.id.ifBlank { "ntf_${doc.referenceId}_${doc.createdAt?.seconds ?: 0L}" }
                    val cat = NotificationCategory.entries.firstOrNull { it.name == doc.category }
                        ?: NotificationCategory.WALLET_UPDATE
                    roomDb.messagingDao().insertNotification(
                        SocialNotificationEntity(
                            id = stableId,
                            targetUserId = doc.targetUserId.ifBlank { uid },
                            categoryName = cat.name,
                            titleAr = doc.titleAr,
                            titleEn = doc.titleEn,
                            bodyAr = doc.bodyAr,
                            bodyEn = doc.bodyEn,
                            referenceId = doc.referenceId,
                            isRead = doc.isRead,
                            createdAt = doc.createdAt?.toDate()?.time ?: System.currentTimeMillis()
                        )
                    )
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("FirebaseSync", "Notifications sync failed: ${e.message}")
        }
    }

    suspend fun markCloudNotificationRead(notifId: String) {
        val uid = auth.currentUser?.uid?.takeIf { it.isNotBlank() } ?: return
        val cleanId = sanitizeDocId(notifId)
        try {
            val ref = db.collection("notifications").document(cleanId)
            val snap = ref.get().await()
            if (snap.exists() && snap.getString("targetUserId") == uid && snap.getBoolean("isRead") != true) {
                ref.update("isRead", true).await()
            }
        } catch (_: Exception) {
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
            "SUPPORT" -> AdminRole.SUPPORT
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
