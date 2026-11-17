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

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(players: List<PlayerEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(player: PlayerEntity)
}

@Dao
interface GameCatalogDao {
    @Query("SELECT * FROM games")
    fun observeGames(): Flow<List<GameConfigEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(games: List<GameConfigEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(game: GameConfigEntity)
}

@Dao
interface UpgradeDao {
    @Query("SELECT * FROM upgrades ORDER BY requiredLevel ASC, pricePoints ASC")
    fun observeUpgrades(): Flow<List<UpgradeEntity>>

    @Query("SELECT * FROM upgrades WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): UpgradeEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(upgrades: List<UpgradeEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(upgrade: UpgradeEntity)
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
    @Query("SELECT * FROM wallet_state WHERE id = 'primary_wallet' LIMIT 1")
    fun observeWallet(): Flow<WalletStateEntity?>

    @Query("SELECT * FROM wallet_state WHERE id = 'primary_wallet' LIMIT 1")
    suspend fun getWalletOnce(): WalletStateEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWallet(wallet: WalletStateEntity)

    @Query("SELECT * FROM wallet_transactions ORDER BY timestamp DESC")
    fun observeTransactions(): Flow<List<WalletTxEntity>>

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

    @Query("SELECT * FROM audit_logs ORDER BY timestamp DESC")
    fun observeAuditLogs(): Flow<List<AuditLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAuditLog(log: AuditLogEntity)
}
