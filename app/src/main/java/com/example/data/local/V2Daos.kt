package com.example.data.local

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface SessionDao {
    @Query("SELECT * FROM user_sessions ORDER BY createdAt DESC")
    fun observeAllSessions(): Flow<List<UserSessionEntity>>

    @Query("SELECT * FROM user_sessions WHERE isAdminSession = 0 AND revoked = 0 ORDER BY createdAt DESC LIMIT 1")
    fun observeActiveUserSession(): Flow<UserSessionEntity?>

    @Query("SELECT * FROM user_sessions WHERE isAdminSession = 1 AND revoked = 0 ORDER BY createdAt DESC LIMIT 1")
    fun observeActiveAdminSession(): Flow<UserSessionEntity?>

    @Query("SELECT * FROM user_sessions WHERE isAdminSession = 1 AND userId = :userId AND revoked = 0 ORDER BY createdAt DESC LIMIT 1")
    suspend fun findActiveAdminSessionForUser(userId: String): UserSessionEntity?

    @Query("SELECT * FROM user_sessions WHERE token = :token AND revoked = 0 LIMIT 1")
    suspend fun findActiveByToken(token: String): UserSessionEntity?

    @Query("UPDATE user_sessions SET revoked = 1 WHERE isAdminSession = 1")
    suspend fun revokeAllAdminSessions()

    @Query("UPDATE user_sessions SET revoked = 1 WHERE isAdminSession = 0")
    suspend fun revokeAllPlayerSessions()

    @Query("UPDATE user_sessions SET revoked = 1 WHERE id = :sessionId")
    suspend fun revokeById(sessionId: String)

    @Query("UPDATE user_sessions SET revoked = 1 WHERE userId = :userId")
    suspend fun revokeSessionsForUser(userId: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(session: UserSessionEntity)
}

@Dao
interface BotDao {
    @Query("SELECT * FROM bot_profiles ORDER BY rating ASC")
    fun observeBots(): Flow<List<BotProfileEntity>>

    @Query("SELECT * FROM bot_profiles")
    suspend fun getAllOnce(): List<BotProfileEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(bots: List<BotProfileEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(bot: BotProfileEntity)

    @Query("DELETE FROM bot_profiles WHERE id = :botId")
    suspend fun deleteById(botId: String)
}

@Dao
interface ReferralDao {
    @Query("SELECT * FROM referral_config WHERE id = 'global_referral' LIMIT 1")
    fun observeConfig(): Flow<ReferralConfigEntity?>

    @Query("SELECT * FROM referral_config WHERE id = 'global_referral' LIMIT 1")
    suspend fun getConfigOnce(): ReferralConfigEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertConfig(config: ReferralConfigEntity)

    @Query("SELECT * FROM referral_records ORDER BY timestamp DESC")
    fun observeRecords(): Flow<List<ReferralRecordEntity>>

    @Query("SELECT * FROM referral_records WHERE referredUserId = :userId AND statusName = 'COMPLETED' LIMIT 1")
    suspend fun findCompletedForReferredUser(userId: String): ReferralRecordEntity?

    @Query("SELECT COUNT(*) FROM referral_records WHERE referrerUserId = :userId AND statusName = 'COMPLETED'")
    suspend fun countCompletedForReferrer(userId: String): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRecord(record: ReferralRecordEntity)
}

@Dao
interface CmsDao {
    @Query("SELECT * FROM cms_sections ORDER BY sortOrder ASC")
    fun observeSections(): Flow<List<CmsSectionEntity>>

    @Query("SELECT * FROM cms_sections ORDER BY sortOrder ASC")
    suspend fun getSectionsOnce(): List<CmsSectionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllSections(sections: List<CmsSectionEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSection(section: CmsSectionEntity)

    @Query("DELETE FROM cms_sections WHERE id = :id")
    suspend fun deleteSection(id: String)

    @Query("SELECT * FROM media_assets ORDER BY createdAt DESC")
    fun observeMedia(): Flow<List<MediaAssetEntity>>

    @Query("SELECT * FROM media_assets WHERE id = :id LIMIT 1")
    suspend fun getMediaById(id: String): MediaAssetEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllMedia(assets: List<MediaAssetEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMedia(asset: MediaAssetEntity)

    @Query("DELETE FROM media_assets WHERE id = :id")
    suspend fun deleteMedia(id: String)
}

@Dao
interface LuckDao {
    @Query("SELECT * FROM luck_configs")
    fun observeLuckConfigs(): Flow<List<LuckActivityConfigEntity>>

    @Query("SELECT * FROM luck_configs WHERE gameCode = :gameCode LIMIT 1")
    suspend fun getConfigByGameOnce(gameCode: String): LuckActivityConfigEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllConfigs(configs: List<LuckActivityConfigEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertConfig(config: LuckActivityConfigEntity)

    @Query("SELECT * FROM luck_prize_tiers")
    fun observePrizeTiers(): Flow<List<LuckPrizeTierEntity>>

    @Query("SELECT * FROM luck_prize_tiers WHERE gameCode = :gameCode")
    suspend fun getTiersForGameOnce(gameCode: String): List<LuckPrizeTierEntity>

    @Query("DELETE FROM luck_prize_tiers WHERE gameCode = :gameCode")
    suspend fun deleteTiersForGame(gameCode: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllTiers(tiers: List<LuckPrizeTierEntity>)

    @Transaction
    suspend fun replaceTiersForGame(gameCode: String, tiers: List<LuckPrizeTierEntity>) {
        deleteTiersForGame(gameCode)
        insertAllTiers(tiers)
    }

    @Query("SELECT * FROM luck_attempts ORDER BY timestamp DESC")
    fun observeAttempts(): Flow<List<LuckAttemptRecordEntity>>

    @Query("SELECT COUNT(*) FROM luck_attempts WHERE userId = :userId AND gameCode = :gameCode AND timestamp >= :sinceMs")
    suspend fun countUserAttemptsSince(userId: String, gameCode: String, sinceMs: Long): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAttempt(attempt: LuckAttemptRecordEntity)
}
