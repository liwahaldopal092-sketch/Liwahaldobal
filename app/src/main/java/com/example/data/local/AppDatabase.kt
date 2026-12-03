package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        PlayerEntity::class,
        GameConfigEntity::class,
        UpgradeEntity::class,
        BrainQuestionEntity::class,
        WalletStateEntity::class,
        WalletTxEntity::class,
        MatchRecordEntity::class,
        MissionEntity::class,
        TournamentEntity::class,
        PromoBannerEntity::class,
        PointPackageEntity::class,
        AuditLogEntity::class,
        EconomyConfigEntity::class,
        ChanceHistoryEntity::class,
        // V2 Entities
        UserSessionEntity::class,
        BotProfileEntity::class,
        ReferralConfigEntity::class,
        ReferralRecordEntity::class,
        CmsSectionEntity::class,
        MediaAssetEntity::class,
        LuckActivityConfigEntity::class,
        LuckPrizeTierEntity::class,
        LuckAttemptRecordEntity::class,
        SecurityEventEntity::class,
        // V3 Real-Time Chat & Messaging Entities
        ConversationEntity::class,
        ChatMessageEntity::class,
        FriendshipEntity::class,
        BlockedUserEntity::class,
        UserChatProfileEntity::class,
        MessageReportEntity::class,
        SocialNotificationEntity::class,
        ChatPolicyConfigEntity::class,
        // V2.0 Platform Upgrade Entities
        ThemeConfigEntity::class,
        NavItemConfigEntity::class,
        CmsVersionEntity::class,
        CurrencyMigrationEntity::class,
        PlatformSettingsEntity::class,
        // Per-Game User Statistics Entity
        GameStatsEntity::class,
        // Voice Call History Entity
        CallRecordEntity::class
    ],
    version = 10,
    exportSchema = false
)
abstract class OneVOneDatabase : RoomDatabase() {
    abstract fun playerDao(): PlayerDao
    abstract fun gameCatalogDao(): GameCatalogDao
    abstract fun upgradeDao(): UpgradeDao
    abstract fun brainQuestionDao(): BrainQuestionDao
    abstract fun walletDao(): WalletDao
    abstract fun matchDao(): MatchDao
    abstract fun gameStatsDao(): GameStatsDao
    abstract fun missionDao(): MissionDao
    abstract fun tournamentDao(): TournamentDao
    abstract fun adminDao(): AdminDao
    // V2 DAOs
    abstract fun sessionDao(): SessionDao
    abstract fun botDao(): BotDao
    abstract fun referralDao(): ReferralDao
    abstract fun cmsDao(): CmsDao
    abstract fun luckDao(): LuckDao
    // Messaging DAO
    abstract fun messagingDao(): MessagingDao
    // V2.0 Platform Upgrade DAO
    abstract fun platformV2Dao(): PlatformV2Dao

    companion object {
        fun build(context: Context): OneVOneDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                OneVOneDatabase::class.java,
                "onevone_club_demo.db"
            )
                .addMigrations(
                    ONEVONE_MIGRATION_4_5,
                    ONEVONE_MIGRATION_5_6,
                    ONEVONE_MIGRATION_6_7,
                    ONEVONE_MIGRATION_7_8,
                    ONEVONE_MIGRATION_8_9,
                    ONEVONE_MIGRATION_9_10
                )
                .build()
    }
}
