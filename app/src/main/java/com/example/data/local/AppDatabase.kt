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
        ChanceHistoryEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class OneVOneDatabase : RoomDatabase() {
    abstract fun playerDao(): PlayerDao
    abstract fun gameCatalogDao(): GameCatalogDao
    abstract fun upgradeDao(): UpgradeDao
    abstract fun brainQuestionDao(): BrainQuestionDao
    abstract fun walletDao(): WalletDao
    abstract fun matchDao(): MatchDao
    abstract fun missionDao(): MissionDao
    abstract fun tournamentDao(): TournamentDao
    abstract fun adminDao(): AdminDao

    companion object {
        fun build(context: Context): OneVOneDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                OneVOneDatabase::class.java,
                "onevone_club_demo.db"
            ).fallbackToDestructiveMigration().build()
    }
}
