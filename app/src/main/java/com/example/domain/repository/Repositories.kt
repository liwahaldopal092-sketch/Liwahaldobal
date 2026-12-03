package com.example.domain.repository

import android.net.Uri
import com.example.domain.model.*
import com.example.domain.security.AdminPermission
import com.example.i18n.AppLanguage
import kotlinx.coroutines.flow.Flow

/**
 * Backend-ready repository contracts for 1V1 CLUB V2.
 * All administrative mutations enforce server-style session token + RBAC verification
 * in the repository layer before persisting state.
 */

data class RegistrationResult(
    val account: PlayerAccount,
    val session: UserSession,
    val recoveryKeyPlaintext: String
)

interface AuthRepository {
    val activeAdminRole: Flow<AdminRole>
    val activeAdminSession: Flow<UserSession?>
    val currentUserSession: Flow<UserSession?>
    val allSessions: Flow<List<UserSession>>

    suspend fun registerPlayerAccount(
        username: String,
        email: String,
        phone: String,
        password: String,
        referralCodeInput: String?
    ): Result<RegistrationResult>

    suspend fun loginPlayerAccount(identifier: String, password: String): Result<UserSession>
    suspend fun logoutPlayerAccount()
    suspend fun recoverPasswordWithKey(identifier: String, recoveryKey: String, newPassword: String): Result<Unit>
    suspend fun changePassword(userId: String, currentPassword: String, newPassword: String): Result<Unit>
    suspend fun regenerateRecoveryKey(userId: String): Result<String>
    suspend fun revokeSession(sessionId: String): Result<Unit>

    suspend fun authenticateAdminPortal(identifier: String, password: String, requestedRole: AdminRole): Result<UserSession>
    suspend fun exitAdminRole()
    suspend fun requireAdminPermission(adminToken: String, permission: AdminPermission): UserSession
}

interface SettingsRepository {
    val language: Flow<AppLanguage>
    val dailyFreeScratchLeft: Flow<Int>
    val dailyFreeSpinsLeft: Flow<Int>
    val dailyFree777Left: Flow<Int>
    val dailyLoginClaimed: Flow<Boolean>
    val controlSettings: Flow<ControlSettings>
    val graphicsQuality: Flow<GraphicsQuality>
    val darkThemeEnabled: Flow<Boolean>
    val audioSettings: Flow<AudioSettings>
    suspend fun setLanguage(language: AppLanguage)
    suspend fun consumeDailyAttempt(gameId: GameId): Boolean
    suspend fun claimDailyLogin(): Boolean
    suspend fun updateControlSettings(settings: ControlSettings)
    suspend fun setGraphicsQuality(quality: GraphicsQuality)
    suspend fun setDarkThemeEnabled(enabled: Boolean)
    suspend fun updateAudioSettings(settings: AudioSettings)
}

interface UserRepository {
    val currentUser: Flow<PlayerAccount?>
    val allPlayers: Flow<List<PlayerAccount>>
    val aiBots: Flow<List<BotProfile>>
    suspend fun addXpAndRecordMatch(won: Boolean, draw: Boolean, eloDelta: Int, xpGain: Int)
    suspend fun updateProfile(
        userId: String,
        displayNameAr: String,
        displayNameEn: String,
        email: String,
        phone: String,
        favoriteGame: GameId,
        avatarMediaId: String,
        photoUrl: String? = null,
        photoStoragePath: String? = null
    ): Result<PlayerAccount>
    suspend fun setPlayerSuspended(adminToken: String, playerId: String, suspended: Boolean): Result<Unit>
    suspend fun setPlayerAccountStatus(adminToken: String, playerId: String, status: AccountStatus): Result<Unit>
    suspend fun assignAdminRole(adminToken: String, playerId: String, newRole: AdminRole): Result<Unit>
    suspend fun createAdminAccount(
        adminToken: String,
        username: String,
        email: String,
        phone: String,
        initialPassword: String,
        role: AdminRole,
        permissions: Set<AdminPermission>
    ): Result<PlayerAccount>
    suspend fun resetAdminPassword(adminToken: String, targetAdminId: String, newPassword: String): Result<Unit>
    suspend fun changeMasterAdminPassword(adminToken: String, currentPassword: String, newPassword: String): Result<Unit>
    suspend fun updateAdminPermissions(
        adminToken: String,
        targetAdminId: String,
        role: AdminRole,
        permissions: Set<AdminPermission>
    ): Result<Unit>
    suspend fun setAdminAccountActive(adminToken: String, targetAdminId: String, active: Boolean): Result<Unit>
    suspend fun deleteAdminAccount(adminToken: String, targetAdminId: String): Result<Unit>
    suspend fun upsertBotProfile(adminToken: String, bot: BotProfile): Result<Unit>
    suspend fun deleteBotProfile(adminToken: String, botId: String): Result<Unit>
}

interface GameCatalogRepository {
    val games: Flow<List<GameCatalogItem>>
    val upgrades: Flow<List<UpgradeItem>>
    val questions: Flow<List<BrainQuestion>>
    suspend fun updateGameConfig(adminToken: String, game: GameCatalogItem): Result<Unit>
    suspend fun purchaseOrEquipUpgrade(upgradeId: String, currentLevel: Int, currentBalance: Int): Result<UpgradeItem>
    suspend fun upgradeItemToNextTier(upgradeId: String, currentLevel: Int, currentBalance: Int): Result<UpgradeItem>
    suspend fun toggleEquipUpgrade(upgradeId: String): Result<UpgradeItem>
    suspend fun upsertUpgradeConfig(adminToken: String, upgrade: UpgradeItem): Result<Unit>
    suspend fun deleteUpgradeConfig(adminToken: String, upgradeId: String): Result<Unit>
    suspend fun upsertQuestion(adminToken: String, question: BrainQuestion): Result<Unit>
    suspend fun deleteQuestion(adminToken: String, questionId: String): Result<Unit>
}

interface WalletRepository {
    val walletSnapshot: Flow<WalletSnapshot>
    val transactions: Flow<List<WalletTransaction>>
    val packages: Flow<List<PointPackage>>
    suspend fun simulateTestPackagePurchase(userId: String, pkg: PointPackage): Result<WalletTransaction>
    suspend fun submitShamCashVerification(amountPoints: Int, evidenceNote: String): Result<WalletTransaction>
    suspend fun reviewShamCashTransaction(adminToken: String, txId: String, approve: Boolean): Result<Unit>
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
    suspend fun recordRewardPayout(
        txRef: String,
        type: TxType,
        points: Int,
        descAr: String,
        descEn: String,
        category: PointCategory = PointCategory.COMPETITION,
        targetUserId: String? = null
    ): Result<Unit>
    suspend fun spendPoints(
        txRef: String,
        type: TxType,
        points: Int,
        descAr: String,
        descEn: String,
        targetUserId: String? = null
    ): Result<Unit>
    suspend fun adminAdjustBalance(
        adminToken: String,
        playerId: String,
        category: PointCategory,
        delta: Int,
        reasonAr: String,
        reasonEn: String
    ): Result<Unit>
    suspend fun upsertPackage(adminToken: String, pkg: PointPackage): Result<Unit>
    suspend fun deletePackage(adminToken: String, packageId: String): Result<Unit>

    suspend fun internalTestTransfer(
        fromUserId: String,
        toUserId: String,
        amount: Int,
        note: String = ""
    ): Result<Pair<WalletTransaction, WalletTransaction>>

    // Explicitly blocked economy actions (enforced at repository/domain level)
    suspend fun attemptWithdrawToCash(userId: String, amount: Int): Result<Unit>
    suspend fun attemptTransferBetweenUsers(fromUserId: String, toUserId: String, amount: Int): Result<Unit>
}

interface ReferralRepository {
    val referralConfig: Flow<ReferralConfig>
    val referralRecords: Flow<List<ReferralRecord>>
    suspend fun redeemReferralCode(userId: String, rawCode: String): Result<ReferralRecord>
    suspend fun updateReferralConfig(adminToken: String, config: ReferralConfig): Result<Unit>
}

interface CmsRepository {
    val cmsSections: Flow<List<CmsSection>>
    val mediaAssets: Flow<List<MediaAsset>>
    suspend fun upsertCmsSection(adminToken: String, section: CmsSection): Result<Unit>
    suspend fun deleteCmsSection(adminToken: String, sectionId: String): Result<Unit>
    suspend fun moveCmsSection(adminToken: String, sectionId: String, deltaOrder: Int): Result<Unit>
    suspend fun importMediaFromUri(
        adminToken: String?,
        allowPlayerAvatar: Boolean,
        uri: Uri,
        titleAr: String,
        titleEn: String,
        placement: MediaPlacement,
        targetId: String,
        remoteUrl: String = "",
        storagePath: String = ""
    ): Result<MediaAsset>
    suspend fun registerPrebuiltOrFileMedia(adminToken: String, asset: MediaAsset): Result<MediaAsset>
    suspend fun updateMediaAssignment(adminToken: String, mediaId: String, placement: MediaPlacement, targetId: String): Result<Unit>
    suspend fun deleteMediaAsset(adminToken: String, mediaId: String): Result<Unit>
}

interface LuckRepository {
    val luckConfigs: Flow<List<LuckActivityConfig>>
    val luckPrizeTiers: Flow<List<LuckPrizeTier>>
    val luckAttempts: Flow<List<LuckAttemptRecord>>
    suspend fun updateLuckConfig(adminToken: String, config: LuckActivityConfig): Result<Unit>
    suspend fun replaceLuckPrizeTiers(adminToken: String, gameId: GameId, tiers: List<LuckPrizeTier>): Result<Unit>
    suspend fun executeLuckDraw(
        userId: String,
        gameId: GameId,
        summaryPrefixAr: String,
        summaryPrefixEn: String
    ): Result<LuckAttemptRecord>
}

interface MatchRepository {
    val matchHistory: Flow<List<MatchRecord>>
    val chanceHistory: Flow<List<ChanceHistoryEntry>>
    val allGameStats: Flow<List<GameStats>>
    fun observeUserGameStats(userId: String): Flow<List<GameStats>>
    suspend fun saveMatchRecord(record: MatchRecord)
    suspend fun recordMatchForGameStats(userId: String, record: MatchRecord)
    suspend fun saveChanceHistory(entry: ChanceHistoryEntry)
}

interface RankingRepository {
    val leaderboard: Flow<List<PlayerAccount>>
    fun getGameLeaderboard(gameId: GameId): Flow<List<PlayerAccount>>
}

interface TournamentRepository {
    val tournaments: Flow<List<TournamentItem>>
    suspend fun registerForTournament(tournamentId: String, playerUsername: String)
    suspend fun upsertTournament(adminToken: String, tournament: TournamentItem): Result<Unit>
    suspend fun publishTournamentWinner(adminToken: String, tournamentId: String, championName: String): Result<Unit>
}

interface RewardsRepository {
    val missions: Flow<List<MissionItem>>
    suspend fun claimMission(missionId: String): Result<MissionItem>
    suspend fun incrementMissionProgress(missionId: String, delta: Int)
    suspend fun upsertMission(adminToken: String, mission: MissionItem): Result<Unit>
}

interface AdminRepository {
    val economyConfig: Flow<EconomyConfig>
    val promoBanners: Flow<List<PromoBanner>>
    val auditLogs: Flow<List<AuditLogEntry>>
    val securityEvents: Flow<List<SecurityEvent>>
    suspend fun updateEconomyConfig(adminToken: String, config: EconomyConfig): Result<Unit>
    suspend fun upsertPromoBanner(adminToken: String, banner: PromoBanner): Result<Unit>
    suspend fun deletePromoBanner(adminToken: String, bannerId: String): Result<Unit>
    suspend fun logAdminAction(
        actorName: String,
        actorRole: AdminRole,
        actionAr: String,
        actionEn: String,
        targetId: String,
        beforeSummary: String = "",
        afterSummary: String = ""
    )
    suspend fun logSecurityEvent(
        actorUserId: String,
        actorUsername: String,
        eventType: String,
        severity: String,
        detailsAr: String,
        detailsEn: String
    )
    suspend fun exportBackupJson(adminToken: String): Result<String>
}
