package com.example.data.local

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface PlayerDao {
    @Query("SELECT * FROM players ORDER BY eloRating DESC")
    fun observeAllPlayers(): Flow<List<PlayerEntity>>

    @Query("SELECT * FROM players WHERE isCurrentUser = 1 LIMIT 1")
    fun observeCurrentUser(): Flow<PlayerEntity?>

    @Query("SELECT * FROM players WHERE isCurrentUser = 1 LIMIT 1")
    suspend fun getCurrentUserOnce(): PlayerEntity?

    @Query("SELECT * FROM players WHERE id = :id LIMIT 1")
    suspend fun getPlayerById(id: String): PlayerEntity?

    @Query("SELECT * FROM players WHERE LOWER(username) = LOWER(:username) LIMIT 1")
    suspend fun findByUsername(username: String): PlayerEntity?

    @Query("SELECT * FROM players WHERE LOWER(email) = LOWER(:email) AND email != '' LIMIT 1")
    suspend fun findByEmail(email: String): PlayerEntity?

    @Query("SELECT * FROM players WHERE phone = :phone AND phone != '' LIMIT 1")
    suspend fun findByPhone(phone: String): PlayerEntity?

    @Query("SELECT * FROM players WHERE UPPER(referralCode) = UPPER(:code) AND referralCode != '' LIMIT 1")
    suspend fun findByReferralCode(code: String): PlayerEntity?

    @Query("SELECT * FROM players")
    suspend fun getAllOnce(): List<PlayerEntity>

    @Query("UPDATE players SET isCurrentUser = 0")
    suspend fun clearCurrentUserFlags()

    @Query("UPDATE players SET isCurrentUser = 1 WHERE id = :userId")
    suspend fun markCurrentUser(userId: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(players: List<PlayerEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(player: PlayerEntity)

    @Query("DELETE FROM players WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface GameCatalogDao {
    @Query("SELECT * FROM games ORDER BY sortOrder ASC")
    fun observeGames(): Flow<List<GameConfigEntity>>

    @Query("SELECT * FROM games")
    suspend fun getAllOnce(): List<GameConfigEntity>

    @Query("SELECT * FROM games WHERE code = :code LIMIT 1")
    suspend fun getByCode(code: String): GameConfigEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(games: List<GameConfigEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(game: GameConfigEntity)
}

@Dao
interface UpgradeDao {
    @Query("SELECT * FROM upgrades ORDER BY requiredLevel ASC, pricePoints ASC")
    fun observeUpgrades(): Flow<List<UpgradeEntity>>

    @Query("SELECT * FROM upgrades")
    suspend fun getAllOnce(): List<UpgradeEntity>

    @Query("SELECT * FROM upgrades WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): UpgradeEntity?

    @Query("SELECT * FROM upgrades WHERE gameCode = :gameCode")
    suspend fun getByGameOnce(gameCode: String): List<UpgradeEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(upgrades: List<UpgradeEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(upgrade: UpgradeEntity)

    @Query("DELETE FROM upgrades WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface BrainQuestionDao {
    @Query("SELECT * FROM brain_questions")
    fun observeQuestions(): Flow<List<BrainQuestionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(questions: List<BrainQuestionEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(question: BrainQuestionEntity)

    @Query("DELETE FROM brain_questions WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface WalletDao {
    @Query("SELECT * FROM wallet_state WHERE id = 'primary_wallet' OR userId = :userId ORDER BY CASE WHEN userId = :userId THEN 0 ELSE 1 END LIMIT 1")
    fun observeWalletForUser(userId: String): Flow<WalletStateEntity?>

    @Query("SELECT w.* FROM wallet_state w LEFT JOIN players p ON w.userId = p.id WHERE p.isCurrentUser = 1 LIMIT 1")
    fun observeCurrentUserWallet(): Flow<WalletStateEntity?>

    @Query("SELECT * FROM wallet_state WHERE userId = :userId LIMIT 1")
    suspend fun getWalletByUserIdOnce(userId: String): WalletStateEntity?

    @Query("SELECT * FROM wallet_state")
    suspend fun getAllWalletsOnce(): List<WalletStateEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWallet(wallet: WalletStateEntity)

    @Query("SELECT * FROM wallet_transactions ORDER BY timestamp DESC")
    fun observeTransactions(): Flow<List<WalletTxEntity>>

    @Query("SELECT * FROM wallet_transactions WHERE userId = :userId AND typeName = 'PACKAGE_PURCHASE_TEST' AND metadata LIKE '%' || :pkgId || '%'")
    suspend fun countUserPackagePurchases(userId: String, pkgId: String): List<WalletTxEntity>

    @Query("SELECT * FROM wallet_transactions WHERE txRef = :txRef LIMIT 1")
    suspend fun findByTxRef(txRef: String): WalletTxEntity?

    @Query("SELECT * FROM wallet_transactions WHERE id = :id LIMIT 1")
    suspend fun findById(id: String): WalletTxEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTx(tx: WalletTxEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllTx(txs: List<WalletTxEntity>)

    @Query("SELECT * FROM point_packages ORDER BY points ASC")
    fun observePackages(): Flow<List<PointPackageEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllPackages(pkgs: List<PointPackageEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPackage(pkg: PointPackageEntity)

    @Query("DELETE FROM point_packages WHERE id = :id")
    suspend fun deletePackageById(id: String)
}

@Dao
interface MatchDao {
    @Query("SELECT * FROM match_records ORDER BY timestamp DESC")
    fun observeMatchHistory(): Flow<List<MatchRecordEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMatch(record: MatchRecordEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllMatches(records: List<MatchRecordEntity>)

    @Query("SELECT * FROM chance_history ORDER BY timestamp DESC")
    fun observeChanceHistory(): Flow<List<ChanceHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertChanceHistory(entry: ChanceHistoryEntity)
}

@Dao
interface GameStatsDao {
    @Query("SELECT * FROM game_stats ORDER BY lastPlayedAt DESC")
    fun observeAllGameStats(): Flow<List<GameStatsEntity>>

    @Query("SELECT * FROM game_stats WHERE userId = :userId ORDER BY matchesPlayed DESC, lastPlayedAt DESC")
    fun observeStatsForUser(userId: String): Flow<List<GameStatsEntity>>

    @Query("SELECT * FROM game_stats WHERE gameCode = :gameCode ORDER BY wins DESC, highScore DESC")
    fun observeStatsForGame(gameCode: String): Flow<List<GameStatsEntity>>

    @Query("SELECT * FROM game_stats WHERE userId = :userId AND gameCode = :gameCode LIMIT 1")
    suspend fun getStatOnce(userId: String, gameCode: String): GameStatsEntity?

    @Query("SELECT COUNT(*) FROM game_stats")
    suspend fun countAll(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(stat: GameStatsEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(stats: List<GameStatsEntity>)
}

@Dao
interface MissionDao {
    @Query("SELECT * FROM missions")
    fun observeMissions(): Flow<List<MissionEntity>>

    @Query("SELECT * FROM missions WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): MissionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(missions: List<MissionEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(mission: MissionEntity)
}

@Dao
interface TournamentDao {
    @Query("SELECT * FROM tournaments")
    fun observeTournaments(): Flow<List<TournamentEntity>>

    @Query("SELECT * FROM tournaments WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): TournamentEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(tournaments: List<TournamentEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(tournament: TournamentEntity)
}

@Dao
interface AdminDao {
    @Query("SELECT * FROM economy_config WHERE id = 'global_economy' LIMIT 1")
    fun observeEconomyConfig(): Flow<EconomyConfigEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertEconomyConfig(config: EconomyConfigEntity)

    @Query("SELECT * FROM promo_banners ORDER BY priority ASC")
    fun observePromoBanners(): Flow<List<PromoBannerEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllPromos(promos: List<PromoBannerEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPromo(promo: PromoBannerEntity)

    @Query("DELETE FROM promo_banners WHERE id = :id")
    suspend fun deletePromoById(id: String)

    @Query("SELECT * FROM audit_logs ORDER BY timestamp DESC")
    fun observeAuditLogs(): Flow<List<AuditLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAuditLog(log: AuditLogEntity)

    @Query("SELECT * FROM security_events ORDER BY timestamp DESC")
    fun observeSecurityEvents(): Flow<List<SecurityEventEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSecurityEvent(event: SecurityEventEntity)
}
