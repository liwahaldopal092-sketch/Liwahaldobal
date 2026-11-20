package com.example.data.remote

import android.content.Context
import android.util.Log
import com.example.R
import com.example.data.local.*
import com.example.domain.economy.CompetitionEconomy
import com.example.domain.model.*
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
                    snap.toObject(PlayerWalletDoc::class.java, ServerTimestampBehavior.ESTIMATE)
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
            .orderBy("eloRating", Query.Direction.DESCENDING)
            .limit(100)
            .snapshots()
            .map { snap ->
                snap.toObjects(UserPublicProfileDoc::class.java, ServerTimestampBehavior.ESTIMATE)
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
        if (matchId.isBlank() || auth.currentUser?.uid.isNullOrBlank()) return flowOf(emptyList())
        return db.collection("match_sessions").document(matchId).collection("events")
            .orderBy("seq", Query.Direction.ASCENDING)
            .limit(200)
            .snapshots()
            .map { snap ->
                snap.toObjects(MatchEventDoc::class.java, ServerTimestampBehavior.ESTIMATE)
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

            val pubDoc = UserPublicProfileDoc(
                userId = uid,
                username = cleanUsername,
                displayName = cleanDisplay,
                avatarTag = cleanUsername.take(2).uppercase().ifBlank { "1V" },
                photoUrl = avatarPhotoUrl?.takeIf { it.length <= 500 },
                favoriteGame = favoriteGame.code
            )
            val privDoc = UserPrivateProfileDoc(
                userId = uid,
                email = email,
                phone = cleanPhone,
                referralCode = ReferralCodeGenerator.generate(cleanUsername),
                referredByCode = refInput
            )
            val walletDoc = PlayerWalletDoc(userId = uid)

            docPath = "users_public/$uid"
            val existingAdmin = try {
                db.collection("admins").document(uid).get().await()
                    .toObject(AdminOperatorDoc::class.java, ServerTimestampBehavior.ESTIMATE)
            } catch (_: Exception) {
                null
            }

            val batch = db.batch()
            batch.set(db.collection("users_public").document(uid), pubDoc.toCreateMap())
            batch.set(db.collection("users_private").document(uid), privDoc.toCreateMap())
            batch.set(db.collection("wallets").document(uid), walletDoc.toZeroCreateMap(uid))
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
            if (entryFee > 0L) {
                val walletSnap = db.collection("wallets").document(uid).get().await()
                val wallet = walletSnap.toObject(PlayerWalletDoc::class.java, ServerTimestampBehavior.ESTIMATE)
                val available = wallet?.availablePoints ?: 0L
                if (available < entryFee) {
                    return Result.failure(
                        IllegalStateException("Insufficient balance ($available SYP available, $entryFee SYP required)")
                    )
                }
            }

            // Look for another real player waiting in SEARCHING state for same game + mode
            val candidatesSnap = db.collection(queueColPath)
                .whereEqualTo("gameId", game.id.code)
                .whereEqualTo("mode", mode.name)
                .whereEqualTo("status", "SEARCHING")
                .limit(10)
                .get()
                .await()
            val candidate = candidatesSnap.toObjects(MatchmakingTicketDoc::class.java, ServerTimestampBehavior.ESTIMATE)
                .firstOrNull { it.userId.isNotBlank() && it.userId != uid && it.entryFee == entryFee }

            val myTicketId = "${game.id.code}_$uid"
            val myTicketRef = db.collection(queueColPath).document(myTicketId)

            if (candidate != null) {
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
                val batch = db.batch()
                batch.set(db.collection("match_sessions").document(matchId), session.toCreatePreparingMap())
                batch.update(
                    db.collection(queueColPath).document("${game.id.code}_${candidate.userId}"),
                    mapOf(
                        "status" to "MATCHED",
                        "matchSessionId" to matchId,
                        "opponentUid" to uid,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                val myExisting = myTicketRef.get().await()
                if (myExisting.exists()) {
                    batch.delete(myTicketRef)
                }
                batch.commit().await()
                Result.success(
                    JoinQueueOutcome.Matched(
                        matchSessionId = matchId,
                        opponentUid = candidate.userId,
                        opponentUsername = candidate.username,
                        opponentRating = candidate.eloRating.toInt(),
                        isHost = false
                    )
                )
            } else {
                // Remove stale previous queue ticket for this game if one exists so create rule is evaluated cleanly
                val existing = myTicketRef.get().await()
                if (existing.exists()) {
                    myTicketRef.delete().await()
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
                myTicketRef.set(ticket.toCreateSearchingMap()).await()
                Result.success(JoinQueueOutcome.Searching(myTicketId))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, queueColPath)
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
                if (status == "SEARCHING") {
                    docRef.update(
                        mapOf(
                            "status" to if (isTimeout) "TIMED_OUT" else "CANCELLED",
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
                docRef.delete().await()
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
        val path = "match_sessions/$matchId"
        return try {
            requireUserId()
            db.collection("match_sessions").document(matchId)
                .update(
                    mapOf(
                        "status" to "CANCELLED",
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

            val hostScoreFinal = if (isHost) myFinalScore.toLong().coerceAtLeast(0L) else opponentFinalScore.toLong().coerceAtLeast(0L)
            val guestScoreFinal = if (!isHost) myFinalScore.toLong().coerceAtLeast(0L) else opponentFinalScore.toLong().coerceAtLeast(0L)
            val winnerUidFinal = when {
                hostScoreFinal > guestScoreFinal -> session.hostUid
                guestScoreFinal > hostScoreFinal -> session.guestUid
                else -> ""
            }

            if (session.status != "COMPLETED" && session.status != "CANCELLED") {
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

            // Personal wallet + ELO update guarded by deterministic payout_{matchId} doc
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
                val walletRef = db.collection("wallets").document(uid)
                val pubRef = db.collection("users_public").document(uid)
                db.runTransaction { tx ->
                    val wSnap = tx.get(walletRef)
                    val pSnap = tx.get(pubRef)
                    val curPts = (wSnap.getLong("currentPoints") ?: 0L).toInt()
                    val availPts = (wSnap.getLong("availablePoints") ?: 0L).toInt()
                    val resPts = (wSnap.getLong("reservedPoints") ?: 0L).toInt()
                    val earnedTotal = (wSnap.getLong("totalEarned") ?: 0L).toInt()
                    val spentTotal = (wSnap.getLong("totalSpent") ?: 0L).toInt()
                    val compPts = (wSnap.getLong("competitionPoints") ?: 0L).toInt()

                    val isPaid = session.mode != GameMode.PRACTICE.name && entryFee > 0
                    val netDelta = if (!isPaid) 0 else when {
                        won -> winnerReward - entryFee
                        draw -> 0
                        else -> -entryFee
                    }
                    val nextCur = (curPts + netDelta).coerceAtLeast(0)
                    val nextAvail = (nextCur - resPts).coerceAtLeast(0)
                    val nextEarned = earnedTotal + if (isPaid && won) winnerReward else 0
                    val nextSpent = spentTotal + if (isPaid) entryFee else 0
                    val nextComp = (compPts + netDelta).coerceAtLeast(0)

                    if (isPaid) {
                        tx.update(
                            walletRef,
                            mapOf(
                                "currentPoints" to nextCur.toLong(),
                                "availablePoints" to nextAvail.toLong(),
                                "reservedPoints" to resPts.toLong(),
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
                        val oppRating = 1200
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

    // ==================== ROOM SYNC HELPERS ====================

    suspend fun syncLeaderboardToRoom(
        activeUid: String,
        profiles: List<UserPublicProfileDoc>
    ) {
        try {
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
                        level = doc.level.toInt().coerceAtLeast(1),
                        xp = doc.xp.toInt().coerceAtLeast(0),
                        eloRating = doc.eloRating.toInt().coerceIn(100, 5000),
                        wins = doc.wins.toInt().coerceAtLeast(0),
                        losses = doc.losses.toInt().coerceAtLeast(0),
                        winStreak = doc.winStreak.toInt().coerceAtLeast(0),
                        favoriteGameCode = doc.favoriteGame,
                        isCurrentUser = (targetId == activeUid)
                    )
                } else {
                    PlayerEntity(
                        id = targetId,
                        username = doc.username,
                        displayNameAr = doc.displayName,
                        displayNameEn = doc.displayName,
                        avatarTag = doc.avatarTag,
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
                        favoriteGameCode = doc.favoriteGame,
                        accountStatusName = AccountStatus.ACTIVE.name,
                        createdAt = System.currentTimeMillis(),
                        lastLoginAt = System.currentTimeMillis()
                    )
                }
                roomDb.playerDao().upsert(merged)
                roomDb.messagingDao().upsertChatProfile(
                    UserChatProfileEntity.fromDomain(
                        UserChatProfile(
                            userId = targetId,
                            isOnline = doc.online,
                            lastSeenAt = doc.lastSeenAt?.toDate()?.time ?: System.currentTimeMillis()
                        )
                    )
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("FirebaseSync", "Leaderboard sync failed: ${e.message}")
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
        grantAdminSession: Boolean = false
    ) {
        if (uid.isBlank() || pub == null) return
        try {
            val prev = roomDb.playerDao().getPlayerById(uid)
            val role = AdminRole.entries.firstOrNull { it.name == adminOp?.role }
                ?: if (prev != null) (AdminRole.entries.firstOrNull { it.name == prev.adminRoleName } ?: AdminRole.NONE) else AdminRole.NONE
            val effectiveRole = if (adminOp != null && adminOp.active) role else AdminRole.NONE
            val customPerms = adminOp?.permissions
                ?.mapNotNull { name -> com.example.domain.security.AdminPermission.entries.firstOrNull { it.name == name } }
                ?.toSet()
            val status = AccountStatus.entries.firstOrNull { it.name == priv?.accountStatus } ?: AccountStatus.ACTIVE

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
                isPrimarySuperAdmin = adminOp?.isPrimarySuperAdmin ?: prev?.isPrimarySuperAdmin ?: false,
                customPermissionsCsv = AdminPermissionMatrix.serializePermissions(customPerms) ?: prev?.customPermissionsCsv
            )
            roomDb.playerDao().clearCurrentUserFlags()
            roomDb.playerDao().upsert(entity)

            if (wallet != null) {
                roomDb.walletDao().upsertWallet(
                    WalletStateEntity(
                        id = uid,
                        userId = uid,
                        currentPoints = wallet.currentPoints.toInt(),
                        availablePoints = wallet.availablePoints.toInt(),
                        reservedPoints = wallet.reservedPoints.toInt(),
                        totalEarned = wallet.totalEarned.toInt(),
                        totalSpent = wallet.totalSpent.toInt(),
                        platformCommissionPool = 0,
                        purchasedPoints = wallet.purchasedPoints.toInt(),
                        promoPoints = wallet.promoPoints.toInt(),
                        competitionPoints = wallet.competitionPoints.toInt()
                    )
                )
            }

            if (grantAdminSession && effectiveRole != AdminRole.NONE) {
                val now = System.currentTimeMillis()
                roomDb.sessionDao().revokeAllAdminSessions()
                roomDb.sessionDao().upsert(
                    UserSessionEntity(
                        id = "ses_adm_${uid.take(8)}",
                        userId = uid,
                        token = PasswordHasher.generateSessionToken(),
                        isAdminSession = true,
                        adminRoleName = effectiveRole.name,
                        deviceLabel = "Verified Google Super Admin",
                        createdAt = now,
                        expiresAt = now + 8 * 3600_000L,
                        revoked = false
                    )
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("FirebaseSync", "Account sync failed: ${e.message}")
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
}
