package com.example.domain.repository

import com.example.domain.model.*
import com.example.i18n.AppLanguage
import kotlinx.coroutines.flow.Flow

/**
 * Backend-ready repository contracts.
 * Local prototype implements these via Room & DataStore; a future authoritative backend
 * can drop in REST/WebSocket/gRPC implementations without changing ViewModels or UI.
 */

interface AuthRepository {
    val activeAdminRole: Flow<AdminRole>
    suspend fun authenticateAdminRole(role: AdminRole, pin: String): Boolean
    suspend fun exitAdminRole()
}

interface SettingsRepository {
    val language: Flow<AppLanguage>
    val dailyFreeScratchLeft: Flow<Int>
    val dailyFreeSpinsLeft: Flow<Int>
    val dailyFree777Left: Flow<Int>
    val dailyLoginClaimed: Flow<Boolean>
    suspend fun setLanguage(language: AppLanguage)
    suspend fun consumeDailyAttempt(gameId: GameId): Boolean
    suspend fun claimDailyLogin(): Boolean
}

interface UserRepository {
    val currentUser: Flow<PlayerAccount>
    val allPlayers: Flow<List<PlayerAccount>>
    val aiBots: Flow<List<BotProfile>>
    suspend fun addXpAndRecordMatch(won: Boolean, draw: Boolean, eloDelta: Int, xpGain: Int)
    suspend fun setPlayerSuspended(playerId: String, suspended: Boolean)
}

interface GameCatalogRepository {
    val games: Flow<List<GameCatalogItem>>
    val upgrades: Flow<List<UpgradeItem>>
    val questions: Flow<List<BrainQuestion>>
    suspend fun updateGameConfig(game: GameCatalogItem)
    suspend fun purchaseOrEquipUpgrade(upgradeId: String, currentLevel: Int, currentBalance: Int): Result<UpgradeItem>
    suspend fun upsertUpgradeConfig(upgrade: UpgradeItem)
    suspend fun upsertQuestion(question: BrainQuestion)
    suspend fun deleteQuestion(questionId: String)
}

interface WalletRepository {
    val walletSnapshot: Flow<WalletSnapshot>
    val transactions: Flow<List<WalletTransaction>>
    val packages: Flow<List<PointPackage>>
    suspend fun claimDemoPackage(pkg: PointPackage): Result<WalletTransaction>
    suspend fun submitShamCashVerification(amountPoints: Int, evidenceNote: String): Result<WalletTransaction>
    suspend fun reviewShamCashTransaction(txId: String, approve: Boolean, actor: String): Result<Unit>
    suspend fun recordMatchSettlement(
        txRef: String,
        gameId: GameId,
        mode: GameMode,
        entryFee: Int,
        won: Boolean,
        draw: Boolean,
        commission: Int,
        winnerReward: Int
    ): Result<Unit>
    suspend fun recordRewardPayout(txRef: String, type: TxType, points: Int, descAr: String, descEn: String): Result<Unit>
    suspend fun spendPoints(txRef: String, type: TxType, points: Int, descAr: String, descEn: String): Result<Unit>
    suspend fun adminAdjustBalance(playerId: String, delta: Int, reasonAr: String, reasonEn: String): Result<Unit>
    suspend fun upsertPackage(pkg: PointPackage)
}

interface MatchRepository {
    val matchHistory: Flow<List<MatchRecord>>
    val chanceHistory: Flow<List<ChanceHistoryEntry>>
    suspend fun saveMatchRecord(record: MatchRecord)
    suspend fun saveChanceHistory(entry: ChanceHistoryEntry)
}

interface RankingRepository {
    val leaderboard: Flow<List<PlayerAccount>>
    fun getGameLeaderboard(gameId: GameId): Flow<List<PlayerAccount>>
}

interface TournamentRepository {
    val tournaments: Flow<List<TournamentItem>>
    suspend fun registerForTournament(tournamentId: String, playerUsername: String)
    suspend fun upsertTournament(tournament: TournamentItem)
    suspend fun publishTournamentWinner(tournamentId: String, championName: String)
}

interface RewardsRepository {
    val missions: Flow<List<MissionItem>>
    suspend fun claimMission(missionId: String): Result<MissionItem>
    suspend fun incrementMissionProgress(missionId: String, delta: Int)
    suspend fun upsertMission(mission: MissionItem)
}

interface AdminRepository {
    val economyConfig: Flow<EconomyConfig>
    val promoBanners: Flow<List<PromoBanner>>
    val auditLogs: Flow<List<AuditLogEntry>>
    suspend fun updateEconomyConfig(config: EconomyConfig, actorName: String, actorRole: AdminRole)
    suspend fun upsertPromoBanner(banner: PromoBanner, actorName: String, actorRole: AdminRole)
    suspend fun logAdminAction(actorName: String, actorRole: AdminRole, actionAr: String, actionEn: String, targetId: String)
}
