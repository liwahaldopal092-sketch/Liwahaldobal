package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.economy.CompetitionEconomy
import com.example.domain.model.*
import com.example.domain.repository.*
import com.example.i18n.AppLanguage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.util.UUID

private val Context.dataStore by preferencesDataStore(name = "onevone_club_prefs")

class LocalDatabaseInitializer(private val db: OneVOneDatabase) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun seedIfNeeded() {
        scope.launch {
            if (db.playerDao().getCurrentUserOnce() == null) {
                db.playerDao().insertAll(SeedData.initialPlayers().map { PlayerEntity.fromDomain(it) })
                db.gameCatalogDao().insertAll(SeedData.initialGames().map { GameConfigEntity.fromDomain(it) })
                db.upgradeDao().insertAll(SeedData.initialUpgrades().map { UpgradeEntity.fromDomain(it) })
                db.brainQuestionDao().insertAll(SeedData.initialBrainQuestions().map { BrainQuestionEntity.fromDomain(it) })
                db.walletDao().upsertWallet(SeedData.initialWallet())
                db.walletDao().insertAllTx(SeedData.initialTransactions().map { WalletTxEntity.fromDomain(it) })
                db.walletDao().insertAllPackages(SeedData.initialPackages().map { PointPackageEntity.fromDomain(it) })
                db.matchDao().insertAllMatches(SeedData.initialMatches().map { MatchRecordEntity.fromDomain(it) })
                db.missionDao().insertAll(SeedData.initialMissions().map { MissionEntity.fromDomain(it) })
                db.tournamentDao().insertAll(SeedData.initialTournaments().map { TournamentEntity.fromDomain(it) })
                db.adminDao().insertAllPromos(SeedData.initialPromos().map { PromoBannerEntity.fromDomain(it) })
                db.adminDao().upsertEconomyConfig(EconomyConfigEntity.fromDomain(EconomyConfig()))
                db.adminDao().insertAuditLog(
                    AuditLogEntity.fromDomain(
                        AuditLogEntry(
                            id = "audit_init",
                            actorName = "System",
                            actorRole = AdminRole.SUPER_ADMIN,
                            actionAr = "تهيئة قاعدة البيانات المحلية النموذجية بنجاح",
                            actionEn = "Initialized local demo database with 75%/25% economy",
                            targetId = "system",
                            timestamp = System.currentTimeMillis()
                        )
                    )
                )
            }
        }
    }
}

class LocalAuthRepository(private val context: Context) : AuthRepository {
    private val keyRole = stringPreferencesKey("active_admin_role")

    override val activeAdminRole: Flow<AdminRole> = context.dataStore.data.map { prefs ->
        val raw = prefs[keyRole] ?: AdminRole.NONE.name
        AdminRole.entries.firstOrNull { it.name == raw } ?: AdminRole.NONE
    }

    override suspend fun authenticateAdminRole(role: AdminRole, pin: String): Boolean {
        if (role == AdminRole.NONE) return false
        if (pin == role.pinCode) {
            context.dataStore.edit { it[keyRole] = role.name }
            return true
        }
        return false
    }

    override suspend fun exitAdminRole() {
        context.dataStore.edit { it[keyRole] = AdminRole.NONE.name }
    }
}

class LocalSettingsRepository(private val context: Context) : SettingsRepository {
    private val keyLang = stringPreferencesKey("app_language")
    private val keyScratchLeft = intPreferencesKey("daily_scratch_left")
    private val keySpinsLeft = intPreferencesKey("daily_spins_left")
    private val key777Left = intPreferencesKey("daily_777_left")
    private val keyDailyLogin = booleanPreferencesKey("daily_login_claimed")

    // Default language: Arabic
    override val language: Flow<AppLanguage> = context.dataStore.data.map { prefs ->
        when (prefs[keyLang]) {
            AppLanguage.EN.code -> AppLanguage.EN
            else -> AppLanguage.AR
        }
    }

    override val dailyFreeScratchLeft: Flow<Int> = context.dataStore.data.map { it[keyScratchLeft] ?: 5 }
    override val dailyFreeSpinsLeft: Flow<Int> = context.dataStore.data.map { it[keySpinsLeft] ?: 5 }
    override val dailyFree777Left: Flow<Int> = context.dataStore.data.map { it[key777Left] ?: 5 }
    override val dailyLoginClaimed: Flow<Boolean> = context.dataStore.data.map { it[keyDailyLogin] ?: false }

    override suspend fun setLanguage(language: AppLanguage) {
        context.dataStore.edit { it[keyLang] = language.code }
    }

    override suspend fun consumeDailyAttempt(gameId: GameId): Boolean {
        var allowed = false
        context.dataStore.edit { prefs ->
            val key = when (gameId) {
                GameId.SCRATCHY -> keyScratchLeft
                GameId.SPIN_WHEEL -> keySpinsLeft
                GameId.LUCKY_777 -> key777Left
                else -> return@edit
            }
            val current = prefs[key] ?: 5
            if (current > 0) {
                prefs[key] = current - 1
                allowed = true
            }
        }
        return allowed
    }

    override suspend fun claimDailyLogin(): Boolean {
        var success = false
        context.dataStore.edit { prefs ->
            val already = prefs[keyDailyLogin] ?: false
            if (!already) {
                prefs[keyDailyLogin] = true
                success = true
            }
        }
        return success
    }
}

class LocalUserRepository(private val db: OneVOneDatabase) : UserRepository {
    override val currentUser: Flow<PlayerAccount> = db.playerDao().observeCurrentUser().map {
        it?.toDomain() ?: SeedData.initialPlayers().first()
    }

    override val allPlayers: Flow<List<PlayerAccount>> = db.playerDao().observeAllPlayers().map { list ->
        list.map { it.toDomain() }
    }

    override val aiBots: Flow<List<BotProfile>> = flowOf(SeedData.aiBots)

    override suspend fun addXpAndRecordMatch(won: Boolean, draw: Boolean, eloDelta: Int, xpGain: Int) {
        val current = db.playerDao().getCurrentUserOnce() ?: return
        val newXp = current.xp + xpGain
        val newLevel = 1 + (newXp / 250)
        val newWins = if (won) current.wins + 1 else current.wins
        val newLosses = if (!won && !draw) current.losses + 1 else current.losses
        val newWinStreak = when {
            won -> current.winStreak + 1
            draw -> current.winStreak
            else -> 0
        }
        val newLossStreak = when {
            !won && !draw -> current.lossStreak + 1
            won -> 0
            else -> current.lossStreak
        }
        db.playerDao().upsert(
            current.copy(
                xp = newXp,
                level = newLevel,
                eloRating = (current.eloRating + eloDelta).coerceAtLeast(100),
                wins = newWins,
                losses = newLosses,
                winStreak = newWinStreak,
                lossStreak = newLossStreak
            )
        )
    }

    override suspend fun setPlayerSuspended(playerId: String, suspended: Boolean) {
        val p = db.playerDao().getPlayerById(playerId) ?: return
        db.playerDao().upsert(p.copy(isSuspended = suspended))
    }
}

class LocalGameCatalogRepository(
    private val db: OneVOneDatabase,
    private val walletRepo: WalletRepository
) : GameCatalogRepository {
    override val games: Flow<List<GameCatalogItem>> = db.gameCatalogDao().observeGames().map { list ->
        list.map { it.toDomain() }
    }

    override val upgrades: Flow<List<UpgradeItem>> = db.upgradeDao().observeUpgrades().map { list ->
        list.map { it.toDomain() }
    }

    override val questions: Flow<List<BrainQuestion>> = db.brainQuestionDao().observeQuestions().map { list ->
        list.map { it.toDomain() }
    }

    override suspend fun updateGameConfig(game: GameCatalogItem) {
        db.gameCatalogDao().upsert(GameConfigEntity.fromDomain(game))
    }

    override suspend fun purchaseOrEquipUpgrade(
        upgradeId: String,
        currentLevel: Int,
        currentBalance: Int
    ): Result<UpgradeItem> {
        val entity = db.upgradeDao().getById(upgradeId) ?: return Result.failure(IllegalArgumentException("Not found"))
        val item = entity.toDomain()

        if (!item.owned) {
            if (!item.available) return Result.failure(IllegalStateException("Unavailable"))
            if (currentLevel < item.requiredLevel) return Result.failure(IllegalStateException("Level too low"))
            if (currentBalance < item.pricePoints) return Result.failure(IllegalStateException("Insufficient demo points"))

            val txRef = "TX-UPG-${UUID.randomUUID().toString().take(8)}"
            val spendRes = walletRepo.spendPoints(
                txRef = txRef,
                type = TxType.UPGRADE_PURCHASE,
                points = item.pricePoints,
                descAr = "فتح تطوير: ${item.nameAr}",
                descEn = "Unlocked upgrade: ${item.nameEn}"
            )
            if (spendRes.isFailure) return Result.failure(spendRes.exceptionOrNull()!!)
            val updated = item.copy(owned = true, equipped = true, currentLevel = 1)
            db.upgradeDao().upsert(UpgradeEntity.fromDomain(updated))
            return Result.success(updated)
        } else {
            // If owned, toggle equip or level up if eligible
            val updated = item.copy(equipped = !item.equipped)
            db.upgradeDao().upsert(UpgradeEntity.fromDomain(updated))
            return Result.success(updated)
        }
    }

    override suspend fun upsertUpgradeConfig(upgrade: UpgradeItem) {
        db.upgradeDao().upsert(UpgradeEntity.fromDomain(upgrade))
    }

    override suspend fun upsertQuestion(question: BrainQuestion) {
        db.brainQuestionDao().upsert(BrainQuestionEntity.fromDomain(question))
    }

    override suspend fun deleteQuestion(questionId: String) {
        db.brainQuestionDao().deleteById(questionId)
    }
}

class LocalWalletRepository(private val db: OneVOneDatabase) : WalletRepository {
    override val walletSnapshot: Flow<WalletSnapshot> = db.walletDao().observeWallet().map {
        it?.toDomain() ?: SeedData.initialWallet().toDomain()
    }

    override val transactions: Flow<List<WalletTransaction>> = db.walletDao().observeTransactions().map { list ->
        list.map { it.toDomain() }
    }

    override val packages: Flow<List<PointPackage>> = db.walletDao().observePackages().map { list ->
        list.map { it.toDomain() }
    }

    override suspend fun claimDemoPackage(pkg: PointPackage): Result<WalletTransaction> {
        if (!pkg.enabled) return Result.failure(IllegalStateException("Package disabled"))
        val totalGrant = pkg.points + pkg.bonusPoints
        val txRef = "TX-PKG-${UUID.randomUUID().toString().take(8)}"
        val res = recordRewardPayout(
            txRef = txRef,
            type = TxType.DEMO_PACKAGE_GRANT,
            points = totalGrant,
            descAr = "باقة تجريبية (${pkg.points} + ${pkg.bonusPoints} مكافأة)",
            descEn = "Demo Package (${pkg.points} + ${pkg.bonusPoints} bonus)"
        )
        return res.map {
            db.walletDao().findByTxRef(txRef)?.toDomain() ?: WalletTransaction(
                id = txRef, txRef = txRef, type = TxType.DEMO_PACKAGE_GRANT,
                amount = totalGrant, balanceAfter = 0,
                descriptionAr = "", descriptionEn = "",
                status = TxStatus.COMPLETED, timestamp = System.currentTimeMillis()
            )
        }
    }

    override suspend fun submitShamCashVerification(amountPoints: Int, evidenceNote: String): Result<WalletTransaction> {
        if (evidenceNote.isBlank()) return Result.failure(IllegalArgumentException("Evidence note required"))
        val wallet = db.walletDao().getWalletOnce() ?: SeedData.initialWallet()
        val txId = "sham_${UUID.randomUUID().toString().take(8)}"
        val txRef = "SHAM-REV-${UUID.randomUUID().toString().take(6).uppercase()}"
        val tx = WalletTransaction(
            id = txId,
            txRef = txRef,
            type = TxType.SHAM_CASH_REQUEST,
            amount = amountPoints,
            balanceAfter = wallet.currentPoints,
            descriptionAr = "طلب تحقق شام كاش (معطل قانونياً — بانتظار المراجعة)",
            descriptionEn = "Sham Cash verification request (Disabled by default — Pending review)",
            status = TxStatus.PENDING_REVIEW,
            paymentMethod = "SHAM_CASH_FUTURE",
            evidenceNote = evidenceNote.trim(),
            timestamp = System.currentTimeMillis()
        )
        // NEVER grant points on unverified submission!
        db.walletDao().insertTx(WalletTxEntity.fromDomain(tx))
        return Result.success(tx)
    }

    override suspend fun reviewShamCashTransaction(txId: String, approve: Boolean, actor: String): Result<Unit> {
        val existing = db.walletDao().findById(txId) ?: return Result.failure(IllegalArgumentException("Not found"))
        if (existing.statusName != TxStatus.PENDING_REVIEW.name) {
            return Result.failure(IllegalStateException("Already reviewed"))
        }
        return if (approve) {
            val wallet = db.walletDao().getWalletOnce() ?: SeedData.initialWallet()
            val newBal = wallet.currentPoints + existing.amount
            db.walletDao().upsertWallet(
                wallet.copy(
                    currentPoints = newBal,
                    availablePoints = newBal - wallet.reservedPoints,
                    totalEarned = wallet.totalEarned + existing.amount
                )
            )
            db.walletDao().insertTx(
                existing.copy(
                    statusName = TxStatus.COMPLETED.name,
                    balanceAfter = newBal,
                    descriptionAr = "تمت الموافقة الإدارية على التحقق التجريبي (${existing.txRef})",
                    descriptionEn = "Admin approved test verification (${existing.txRef})"
                )
            )
            Result.success(Unit)
        } else {
            db.walletDao().insertTx(
                existing.copy(
                    statusName = TxStatus.REJECTED.name,
                    descriptionAr = "تم رفض إثبات الدفع بواسطة المشرف (${existing.txRef})",
                    descriptionEn = "Verification rejected by admin (${existing.txRef})"
                )
            )
            Result.success(Unit)
        }
    }

    override suspend fun recordMatchSettlement(
        txRef: String,
        gameId: GameId,
        mode: GameMode,
        entryFee: Int,
        won: Boolean,
        draw: Boolean,
        commission: Int,
        winnerReward: Int
    ): Result<Unit> {
        // Duplicate transaction guard
        if (db.walletDao().findByTxRef(txRef) != null) {
            return Result.failure(IllegalStateException("Duplicate transaction reference: $txRef"))
        }
        val wallet = db.walletDao().getWalletOnce() ?: SeedData.initialWallet()
        if (entryFee <= 0 || mode == GameMode.PRACTICE) return Result.success(Unit)

        val netDelta = when {
            won -> winnerReward - entryFee
            draw -> 0
            else -> -entryFee
        }
        val newBalance = (wallet.currentPoints + netDelta).coerceAtLeast(0)
        val earnedAdd = if (won) winnerReward else 0
        val spentAdd = entryFee

        db.walletDao().upsertWallet(
            wallet.copy(
                currentPoints = newBalance,
                availablePoints = newBalance - wallet.reservedPoints,
                totalEarned = wallet.totalEarned + earnedAdd,
                totalSpent = wallet.totalSpent + spentAdd,
                platformCommissionPool = wallet.platformCommissionPool + if (!draw) commission else 0
            )
        )

        val descAr = when {
            won -> "تسوية ${gameId.code}: فوز (+$winnerReward | عمولة المنصة $commission)"
            draw -> "تسوية ${gameId.code}: تعادل (استرداد رسوم الدخول $entryFee)"
            else -> "تسوية ${gameId.code}: خسارة (-$entryFee | عمولة المنصة $commission)"
        }
        val descEn = when {
            won -> "${gameId.code} win payout (+$winnerReward | 25% fee $commission)"
            draw -> "${gameId.code} draw refund ($entryFee entry)"
            else -> "${gameId.code} entry settled (-$entryFee | 25% fee $commission)"
        }

        db.walletDao().insertTx(
            WalletTxEntity(
                id = UUID.randomUUID().toString(),
                txRef = txRef,
                typeName = if (won) TxType.MATCH_REWARD_PAYOUT.name else TxType.MATCH_ENTRY_RESERVE.name,
                amount = netDelta,
                balanceAfter = newBalance,
                descriptionAr = descAr,
                descriptionEn = descEn,
                statusName = TxStatus.COMPLETED.name,
                paymentMethod = "DEMO_VIRTUAL",
                evidenceNote = "pool=${entryFee * 2},fee=$commission,win=$winnerReward",
                timestamp = System.currentTimeMillis()
            )
        )
        return Result.success(Unit)
    }

    override suspend fun recordRewardPayout(
        txRef: String,
        type: TxType,
        points: Int,
        descAr: String,
        descEn: String
    ): Result<Unit> {
        if (db.walletDao().findByTxRef(txRef) != null) {
            return Result.failure(IllegalStateException("Duplicate txRef"))
        }
        val wallet = db.walletDao().getWalletOnce() ?: SeedData.initialWallet()
        val newBalance = wallet.currentPoints + points
        db.walletDao().upsertWallet(
            wallet.copy(
                currentPoints = newBalance,
                availablePoints = newBalance - wallet.reservedPoints,
                totalEarned = wallet.totalEarned + points
            )
        )
        db.walletDao().insertTx(
            WalletTxEntity(
                id = UUID.randomUUID().toString(),
                txRef = txRef,
                typeName = type.name,
                amount = points,
                balanceAfter = newBalance,
                descriptionAr = descAr,
                descriptionEn = descEn,
                statusName = TxStatus.COMPLETED.name,
                paymentMethod = "DEMO_VIRTUAL",
                evidenceNote = "",
                timestamp = System.currentTimeMillis()
            )
        )
        return Result.success(Unit)
    }

    override suspend fun spendPoints(
        txRef: String,
        type: TxType,
        points: Int,
        descAr: String,
        descEn: String
    ): Result<Unit> {
        if (db.walletDao().findByTxRef(txRef) != null) {
            return Result.failure(IllegalStateException("Duplicate txRef"))
        }
        val wallet = db.walletDao().getWalletOnce() ?: SeedData.initialWallet()
        if (wallet.availablePoints < points) {
            return Result.failure(IllegalStateException("Insufficient available points"))
        }
        val newBalance = wallet.currentPoints - points
        db.walletDao().upsertWallet(
            wallet.copy(
                currentPoints = newBalance,
                availablePoints = newBalance - wallet.reservedPoints,
                totalSpent = wallet.totalSpent + points
            )
        )
        db.walletDao().insertTx(
            WalletTxEntity(
                id = UUID.randomUUID().toString(),
                txRef = txRef,
                typeName = type.name,
                amount = -points,
                balanceAfter = newBalance,
                descriptionAr = descAr,
                descriptionEn = descEn,
                statusName = TxStatus.COMPLETED.name,
                paymentMethod = "DEMO_VIRTUAL",
                evidenceNote = "",
                timestamp = System.currentTimeMillis()
            )
        )
        return Result.success(Unit)
    }

    override suspend fun adminAdjustBalance(playerId: String, delta: Int, reasonAr: String, reasonEn: String): Result<Unit> {
        val txRef = "TX-ADM-${UUID.randomUUID().toString().take(8)}"
        return if (delta >= 0) {
            recordRewardPayout(txRef, TxType.ADMIN_ADJUSTMENT, delta, reasonAr, reasonEn)
        } else {
            spendPoints(txRef, TxType.ADMIN_ADJUSTMENT, -delta, reasonAr, reasonEn)
        }
    }

    override suspend fun upsertPackage(pkg: PointPackage) {
        db.walletDao().upsertPackage(PointPackageEntity.fromDomain(pkg))
    }
}

class LocalMatchRepository(private val db: OneVOneDatabase) : MatchRepository {
    override val matchHistory: Flow<List<MatchRecord>> = db.matchDao().observeMatchHistory().map { list ->
        list.map { it.toDomain() }
    }

    override val chanceHistory: Flow<List<ChanceHistoryEntry>> = db.matchDao().observeChanceHistory().map { list ->
        list.map { it.toDomain() }
    }

    override suspend fun saveMatchRecord(record: MatchRecord) {
        db.matchDao().insertMatch(MatchRecordEntity.fromDomain(record))
    }

    override suspend fun saveChanceHistory(entry: ChanceHistoryEntry) {
        db.matchDao().insertChanceHistory(ChanceHistoryEntity.fromDomain(entry))
    }
}

class LocalRankingRepository(private val db: OneVOneDatabase) : RankingRepository {
    override val leaderboard: Flow<List<PlayerAccount>> = db.playerDao().observeAllPlayers().map { list ->
        list.map { it.toDomain() }.sortedByDescending { it.eloRating }
    }

    override fun getGameLeaderboard(gameId: GameId): Flow<List<PlayerAccount>> =
        leaderboard.map { players ->
            players.sortedByDescending { if (it.favoriteGame == gameId) it.eloRating + 100 else it.eloRating }
        }
}

class LocalTournamentRepository(private val db: OneVOneDatabase) : TournamentRepository {
    override val tournaments: Flow<List<TournamentItem>> = db.tournamentDao().observeTournaments().map { list ->
        list.map { it.toDomain() }
    }

    override suspend fun registerForTournament(tournamentId: String, playerUsername: String) {
        val existing = db.tournamentDao().getById(tournamentId)?.toDomain() ?: return
        if (existing.userRegistered || existing.registeredPlayers.size >= existing.maxPlayers) return
        val updatedPlayers = existing.registeredPlayers + playerUsername
        db.tournamentDao().upsert(
            TournamentEntity.fromDomain(
                existing.copy(
                    registeredPlayers = updatedPlayers,
                    userRegistered = true
                )
            )
        )
    }

    override suspend fun upsertTournament(tournament: TournamentItem) {
        db.tournamentDao().upsert(TournamentEntity.fromDomain(tournament))
    }

    override suspend fun publishTournamentWinner(tournamentId: String, championName: String) {
        val existing = db.tournamentDao().getById(tournamentId)?.toDomain() ?: return
        db.tournamentDao().upsert(
            TournamentEntity.fromDomain(
                existing.copy(status = "COMPLETED", championName = championName)
            )
        )
    }
}

class LocalRewardsRepository(
    private val db: OneVOneDatabase,
    private val walletRepo: WalletRepository
) : RewardsRepository {
    override val missions: Flow<List<MissionItem>> = db.missionDao().observeMissions().map { list ->
        list.map { it.toDomain() }
    }

    override suspend fun claimMission(missionId: String): Result<MissionItem> {
        val existing = db.missionDao().getById(missionId)?.toDomain()
            ?: return Result.failure(IllegalArgumentException("Mission not found"))
        if (existing.claimed) return Result.failure(IllegalStateException("Already claimed"))
        if (existing.progress < existing.target) return Result.failure(IllegalStateException("Not completed yet"))

        val txRef = "TX-MIS-${existing.id}"
        val payout = walletRepo.recordRewardPayout(
            txRef = txRef,
            type = TxType.MISSION_REWARD,
            points = existing.rewardPoints,
            descAr = "مكافأة مهمة: ${existing.titleAr}",
            descEn = "Mission reward: ${existing.titleEn}"
        )
        if (payout.isFailure) return Result.failure(payout.exceptionOrNull()!!)

        val updated = existing.copy(claimed = true)
        db.missionDao().upsert(MissionEntity.fromDomain(updated))
        return Result.success(updated)
    }

    override suspend fun incrementMissionProgress(missionId: String, delta: Int) {
        val existing = db.missionDao().getById(missionId)?.toDomain() ?: return
        if (existing.claimed) return
        val next = (existing.progress + delta).coerceAtMost(existing.target)
        db.missionDao().upsert(MissionEntity.fromDomain(existing.copy(progress = next)))
    }

    override suspend fun upsertMission(mission: MissionItem) {
        db.missionDao().upsert(MissionEntity.fromDomain(mission))
    }
}

class LocalAdminRepository(private val db: OneVOneDatabase) : AdminRepository {
    override val economyConfig: Flow<EconomyConfig> = db.adminDao().observeEconomyConfig().map {
        it?.toDomain() ?: EconomyConfig()
    }

    override val promoBanners: Flow<List<PromoBanner>> = db.adminDao().observePromoBanners().map { list ->
        list.map { it.toDomain() }
    }

    override val auditLogs: Flow<List<AuditLogEntry>> = db.adminDao().observeAuditLogs().map { list ->
        list.map { it.toDomain() }
    }

    override suspend fun updateEconomyConfig(config: EconomyConfig, actorName: String, actorRole: AdminRole) {
        db.adminDao().upsertEconomyConfig(EconomyConfigEntity.fromDomain(config))
        logAdminAction(
            actorName = actorName,
            actorRole = actorRole,
            actionAr = "تحديث إعدادات الاقتصاد: عمولة ${config.commissionPercent}% / فائز ${config.winnerPercent}%",
            actionEn = "Updated economy config: ${config.commissionPercent}% fee / ${config.winnerPercent}% winner",
            targetId = "global_economy"
        )
    }

    override suspend fun upsertPromoBanner(banner: PromoBanner, actorName: String, actorRole: AdminRole) {
        db.adminDao().upsertPromo(PromoBannerEntity.fromDomain(banner))
        logAdminAction(
            actorName = actorName,
            actorRole = actorRole,
            actionAr = "تحديث الحملة الترويجية: ${banner.titleAr}",
            actionEn = "Updated promo campaign: ${banner.titleEn}",
            targetId = banner.id
        )
    }

    override suspend fun logAdminAction(
        actorName: String,
        actorRole: AdminRole,
        actionAr: String,
        actionEn: String,
        targetId: String
    ) {
        db.adminDao().insertAuditLog(
            AuditLogEntity.fromDomain(
                AuditLogEntry(
                    id = UUID.randomUUID().toString(),
                    actorName = actorName,
                    actorRole = actorRole,
                    actionAr = actionAr,
                    actionEn = actionEn,
                    targetId = targetId,
                    timestamp = System.currentTimeMillis()
                )
            )
        )
    }
}
