package com.example.data.local

import androidx.room.*
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.domain.model.*
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "theme_config")
data class ThemeConfigEntity(
    @PrimaryKey val id: String,
    val primaryHex: String,
    val secondaryHex: String,
    val accentCyanHex: String,
    val backgroundHex: String,
    val surfaceHex: String,
    val cardBorderHex: String,
    val gradientStartHex: String,
    val gradientEndHex: String,
    val cardCornerRadiusDp: Int,
    val spacingScale: Float,
    val fontScale: Float,
    val animationSpeedMultiplier: Float,
    val enableGlowShadows: Boolean,
    val buttonRoundedDp: Int,
    val isDraft: Boolean,
    val updatedAt: Long,
    val updatedBy: String
) {
    fun toDomain() = ThemeEditorConfig(
        id = id, primaryHex = primaryHex, secondaryHex = secondaryHex, accentCyanHex = accentCyanHex,
        backgroundHex = backgroundHex, surfaceHex = surfaceHex, cardBorderHex = cardBorderHex,
        gradientStartHex = gradientStartHex, gradientEndHex = gradientEndHex,
        cardCornerRadiusDp = cardCornerRadiusDp, spacingScale = spacingScale, fontScale = fontScale,
        animationSpeedMultiplier = animationSpeedMultiplier, enableGlowShadows = enableGlowShadows,
        buttonRoundedDp = buttonRoundedDp, isDraft = isDraft, updatedAt = updatedAt, updatedBy = updatedBy
    )

    companion object {
        fun fromDomain(t: ThemeEditorConfig) = ThemeConfigEntity(
            t.id, t.primaryHex, t.secondaryHex, t.accentCyanHex, t.backgroundHex, t.surfaceHex,
            t.cardBorderHex, t.gradientStartHex, t.gradientEndHex, t.cardCornerRadiusDp,
            t.spacingScale, t.fontScale, t.animationSpeedMultiplier, t.enableGlowShadows,
            t.buttonRoundedDp, t.isDraft, t.updatedAt, t.updatedBy
        )
    }
}

@Entity(tableName = "nav_items_config")
data class NavItemConfigEntity(
    @PrimaryKey val route: String,
    val labelAr: String,
    val labelEn: String,
    val iconKey: String,
    val sortOrder: Int,
    val enabled: Boolean,
    val destinationRoute: String,
    val activeColorHex: String,
    val inactiveColorHex: String
) {
    fun toDomain() = NavItemConfig(
        route = route, labelAr = labelAr, labelEn = labelEn, iconKey = iconKey,
        sortOrder = sortOrder, enabled = enabled, destinationRoute = destinationRoute,
        activeColorHex = activeColorHex, inactiveColorHex = inactiveColorHex
    )

    companion object {
        fun fromDomain(n: NavItemConfig) = NavItemConfigEntity(
            n.route, n.labelAr, n.labelEn, n.iconKey, n.sortOrder,
            n.enabled, n.destinationRoute, n.activeColorHex, n.inactiveColorHex
        )
    }
}

@Entity(tableName = "cms_versions")
data class CmsVersionEntity(
    @PrimaryKey val id: String,
    val versionNumber: Int,
    val statusName: String,
    val titleSummaryAr: String,
    val titleSummaryEn: String,
    val sectionsJson: String,
    val scheduledFor: Long?,
    val publishedAt: Long?,
    val actorName: String,
    val notes: String
) {
    fun toDomain() = CmsVersionSnapshot(
        id = id, versionNumber = versionNumber,
        status = CmsVersionStatus.entries.firstOrNull { it.name == statusName } ?: CmsVersionStatus.DRAFT,
        titleSummaryAr = titleSummaryAr, titleSummaryEn = titleSummaryEn,
        sectionsJson = sectionsJson, scheduledFor = scheduledFor,
        publishedAt = publishedAt, actorName = actorName, notes = notes
    )

    companion object {
        fun fromDomain(v: CmsVersionSnapshot) = CmsVersionEntity(
            v.id, v.versionNumber, v.status.name, v.titleSummaryAr, v.titleSummaryEn,
            v.sectionsJson, v.scheduledFor, v.publishedAt, v.actorName, v.notes
        )
    }
}

@Entity(tableName = "currency_migration_records")
data class CurrencyMigrationEntity(
    @PrimaryKey val id: String,
    val conversionRate: Double,
    val migratedAccountsCount: Int,
    val totalLegacyPoints: Int,
    val totalConvertedSyp: Int,
    val snapshotJson: String,
    val actorUserId: String,
    val actorUsername: String,
    val notes: String,
    val executedAt: Long
) {
    fun toDomain() = CurrencyMigrationRecord(
        id = id, conversionRate = conversionRate, migratedAccountsCount = migratedAccountsCount,
        totalLegacyPoints = totalLegacyPoints, totalConvertedSyp = totalConvertedSyp,
        snapshotJson = snapshotJson, actorUserId = actorUserId, actorUsername = actorUsername,
        notes = notes, executedAt = executedAt
    )

    companion object {
        fun fromDomain(r: CurrencyMigrationRecord) = CurrencyMigrationEntity(
            r.id, r.conversionRate, r.migratedAccountsCount, r.totalLegacyPoints,
            r.totalConvertedSyp, r.snapshotJson, r.actorUserId, r.actorUsername, r.notes, r.executedAt
        )
    }
}

@Entity(tableName = "platform_settings")
data class PlatformSettingsEntity(
    @PrimaryKey val id: String,
    val platformTitleAr: String,
    val platformTitleEn: String,
    val maintenanceMode: Boolean,
    val maintenanceMessageAr: String,
    val maintenanceMessageEn: String,
    val allowRegistrations: Boolean,
    val enforceBotLabeling: Boolean,
    val defaultMatchmakingTimeoutSec: Int,
    val realMoneyEnabled: Boolean,
    val withdrawalsEnabled: Boolean,
    val shamCashVerifiedApiReady: Boolean,
    val currencyCode: String,
    val currencySymbolAr: String,
    val currencyMigrated: Boolean,
    val lastMigrationRate: Double,
    val updatedAt: Long
) {
    fun toDomain() = PlatformSettings(
        id = id, platformTitleAr = platformTitleAr, platformTitleEn = platformTitleEn,
        maintenanceMode = maintenanceMode, maintenanceMessageAr = maintenanceMessageAr,
        maintenanceMessageEn = maintenanceMessageEn, allowRegistrations = allowRegistrations,
        enforceBotLabeling = enforceBotLabeling, defaultMatchmakingTimeoutSec = defaultMatchmakingTimeoutSec,
        realMoneyEnabled = realMoneyEnabled, withdrawalsEnabled = withdrawalsEnabled,
        shamCashVerifiedApiReady = shamCashVerifiedApiReady, currencyCode = currencyCode,
        currencySymbolAr = currencySymbolAr, currencyMigrated = currencyMigrated,
        lastMigrationRate = lastMigrationRate, updatedAt = updatedAt
    )

    companion object {
        fun fromDomain(p: PlatformSettings) = PlatformSettingsEntity(
            p.id, p.platformTitleAr, p.platformTitleEn, p.maintenanceMode, p.maintenanceMessageAr,
            p.maintenanceMessageEn, p.allowRegistrations, p.enforceBotLabeling,
            p.defaultMatchmakingTimeoutSec, p.realMoneyEnabled, p.withdrawalsEnabled,
            p.shamCashVerifiedApiReady, p.currencyCode, p.currencySymbolAr,
            p.currencyMigrated, p.lastMigrationRate, p.updatedAt
        )
    }
}

@Dao
interface PlatformV2Dao {
    @Query("SELECT * FROM theme_config WHERE id = 'active_theme' LIMIT 1")
    fun observeActiveTheme(): Flow<ThemeConfigEntity?>

    @Query("SELECT * FROM theme_config WHERE id = :id LIMIT 1")
    suspend fun getThemeByIdOnce(id: String): ThemeConfigEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTheme(theme: ThemeConfigEntity)

    @Query("SELECT * FROM nav_items_config ORDER BY sortOrder ASC")
    fun observeNavItems(): Flow<List<NavItemConfigEntity>>

    @Query("SELECT * FROM nav_items_config ORDER BY sortOrder ASC")
    suspend fun getNavItemsOnce(): List<NavItemConfigEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNavItems(items: List<NavItemConfigEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertNavItem(item: NavItemConfigEntity)

    @Query("SELECT * FROM cms_versions ORDER BY versionNumber DESC")
    fun observeCmsVersions(): Flow<List<CmsVersionEntity>>

    @Query("SELECT * FROM cms_versions ORDER BY versionNumber DESC")
    suspend fun getCmsVersionsOnce(): List<CmsVersionEntity>

    @Query("SELECT * FROM cms_versions WHERE id = :id LIMIT 1")
    suspend fun getCmsVersionById(id: String): CmsVersionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCmsVersion(version: CmsVersionEntity)

    @Query("SELECT * FROM currency_migration_records ORDER BY executedAt DESC")
    fun observeMigrationRecords(): Flow<List<CurrencyMigrationEntity>>

    @Query("SELECT * FROM currency_migration_records ORDER BY executedAt DESC")
    suspend fun getMigrationRecordsOnce(): List<CurrencyMigrationEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMigrationRecord(record: CurrencyMigrationEntity)

    @Query("SELECT * FROM platform_settings WHERE id = 'global_platform_settings' LIMIT 1")
    fun observePlatformSettings(): Flow<PlatformSettingsEntity?>

    @Query("SELECT * FROM platform_settings WHERE id = 'global_platform_settings' LIMIT 1")
    suspend fun getPlatformSettingsOnce(): PlatformSettingsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPlatformSettings(settings: PlatformSettingsEntity)
}

/**
 * Non-destructive schema migrations ensuring existing player accounts, wallets,
 * transactions, messages, and admin records are NEVER wiped during upgrades.
 */
val ONEVONE_MIGRATION_4_5 = object : Migration(4, 5) {
    override fun migrate(db: SupportSQLiteDatabase) {
        try {
            db.execSQL("ALTER TABLE players ADD COLUMN isPrimarySuperAdmin INTEGER NOT NULL DEFAULT 0")
        } catch (_: Exception) { }
        try {
            db.execSQL("ALTER TABLE players ADD COLUMN customPermissionsCsv TEXT")
        } catch (_: Exception) { }
    }
}

val ONEVONE_MIGRATION_5_6 = object : Migration(5, 6) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """CREATE TABLE IF NOT EXISTS `theme_config` (
                `id` TEXT NOT NULL PRIMARY KEY,
                `primaryHex` TEXT NOT NULL, `secondaryHex` TEXT NOT NULL, `accentCyanHex` TEXT NOT NULL,
                `backgroundHex` TEXT NOT NULL, `surfaceHex` TEXT NOT NULL, `cardBorderHex` TEXT NOT NULL,
                `gradientStartHex` TEXT NOT NULL, `gradientEndHex` TEXT NOT NULL,
                `cardCornerRadiusDp` INTEGER NOT NULL, `spacingScale` REAL NOT NULL, `fontScale` REAL NOT NULL,
                `animationSpeedMultiplier` REAL NOT NULL, `enableGlowShadows` INTEGER NOT NULL,
                `buttonRoundedDp` INTEGER NOT NULL, `isDraft` INTEGER NOT NULL,
                `updatedAt` INTEGER NOT NULL, `updatedBy` TEXT NOT NULL
            )"""
        )
        db.execSQL(
            """CREATE TABLE IF NOT EXISTS `nav_items_config` (
                `route` TEXT NOT NULL PRIMARY KEY,
                `labelAr` TEXT NOT NULL, `labelEn` TEXT NOT NULL, `iconKey` TEXT NOT NULL,
                `sortOrder` INTEGER NOT NULL, `enabled` INTEGER NOT NULL, `destinationRoute` TEXT NOT NULL,
                `activeColorHex` TEXT NOT NULL, `inactiveColorHex` TEXT NOT NULL
            )"""
        )
        db.execSQL(
            """CREATE TABLE IF NOT EXISTS `cms_versions` (
                `id` TEXT NOT NULL PRIMARY KEY,
                `versionNumber` INTEGER NOT NULL, `statusName` TEXT NOT NULL,
                `titleSummaryAr` TEXT NOT NULL, `titleSummaryEn` TEXT NOT NULL,
                `sectionsJson` TEXT NOT NULL, `scheduledFor` INTEGER, `publishedAt` INTEGER,
                `actorName` TEXT NOT NULL, `notes` TEXT NOT NULL
            )"""
        )
        db.execSQL(
            """CREATE TABLE IF NOT EXISTS `currency_migration_records` (
                `id` TEXT NOT NULL PRIMARY KEY,
                `conversionRate` REAL NOT NULL, `migratedAccountsCount` INTEGER NOT NULL,
                `totalLegacyPoints` INTEGER NOT NULL, `totalConvertedSyp` INTEGER NOT NULL,
                `snapshotJson` TEXT NOT NULL, `actorUserId` TEXT NOT NULL, `actorUsername` TEXT NOT NULL,
                `notes` TEXT NOT NULL, `executedAt` INTEGER NOT NULL
            )"""
        )
        db.execSQL(
            """CREATE TABLE IF NOT EXISTS `platform_settings` (
                `id` TEXT NOT NULL PRIMARY KEY,
                `platformTitleAr` TEXT NOT NULL, `platformTitleEn` TEXT NOT NULL,
                `maintenanceMode` INTEGER NOT NULL, `maintenanceMessageAr` TEXT NOT NULL, `maintenanceMessageEn` TEXT NOT NULL,
                `allowRegistrations` INTEGER NOT NULL, `enforceBotLabeling` INTEGER NOT NULL,
                `defaultMatchmakingTimeoutSec` INTEGER NOT NULL, `realMoneyEnabled` INTEGER NOT NULL,
                `withdrawalsEnabled` INTEGER NOT NULL, `shamCashVerifiedApiReady` INTEGER NOT NULL,
                `currencyCode` TEXT NOT NULL, `currencySymbolAr` TEXT NOT NULL,
                `currencyMigrated` INTEGER NOT NULL, `lastMigrationRate` REAL NOT NULL, `updatedAt` INTEGER NOT NULL
            )"""
        )
    }
}

val ONEVONE_MIGRATION_6_7 = object : Migration(6, 7) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """CREATE TABLE IF NOT EXISTS `game_stats` (
                `id` TEXT NOT NULL PRIMARY KEY,
                `userId` TEXT NOT NULL,
                `gameCode` TEXT NOT NULL,
                `matchesPlayed` INTEGER NOT NULL,
                `wins` INTEGER NOT NULL,
                `losses` INTEGER NOT NULL,
                `draws` INTEGER NOT NULL,
                `highScore` INTEGER NOT NULL,
                `totalScore` INTEGER NOT NULL,
                `totalPointsEarned` INTEGER NOT NULL,
                `currentWinStreak` INTEGER NOT NULL,
                `bestWinStreak` INTEGER NOT NULL,
                `lastPlayedAt` INTEGER NOT NULL
            )"""
        )
    }
}

val ONEVONE_MIGRATION_7_8 = object : Migration(7, 8) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """CREATE TABLE IF NOT EXISTS `call_history` (
                `id` TEXT NOT NULL PRIMARY KEY,
                `callerId` TEXT NOT NULL,
                `receiverId` TEXT NOT NULL,
                `peerName` TEXT NOT NULL,
                `directionName` TEXT NOT NULL,
                `statusName` TEXT NOT NULL,
                `startedAt` INTEGER NOT NULL,
                `endedAt` INTEGER NOT NULL,
                `durationSec` INTEGER NOT NULL,
                `errorMessage` TEXT NOT NULL
            )"""
        )
    }
}

/**
 * Production launch transition: purge all experimental accounts, bots, fake balances,
 * simulated stats, and seeded conversations while keeping catalog definitions intact.
 */
val ONEVONE_MIGRATION_8_9 = object : Migration(8, 9) {
    override fun migrate(db: SupportSQLiteDatabase) {
        val tablesToPurge = listOf(
            "players", "bot_profiles", "wallet_state", "wallet_transactions", "match_records",
            "game_stats", "referral_records", "conversations", "chat_messages", "friendships",
            "blocked_users", "message_reports", "social_notifications", "user_chat_profiles",
            "user_sessions", "call_history", "luck_attempts", "chance_history", "audit_logs", "security_events"
        )
        tablesToPurge.forEach { table ->
            try {
                if (table == "players") {
                    db.execSQL("DELETE FROM `players` WHERE `id` != '${com.example.domain.model.OFFICIAL_SUPPORT_USER_ID}'")
                } else {
                    db.execSQL("DELETE FROM `$table`")
                }
            } catch (_: Exception) { }
        }
        try { db.execSQL("UPDATE `missions` SET `currentProgress` = 0, `claimed` = 0") } catch (_: Exception) { }
        try { db.execSQL("UPDATE `tournaments` SET `participantNamesCsv` = '', `registeredByCurrentUser` = 0, `bracketMatchesCsv` = '', `status` = 'OPEN'") } catch (_: Exception) { }
        try { db.execSQL("UPDATE `games` SET `botsEnabled` = 0") } catch (_: Exception) { }
        try { db.execSQL("UPDATE `upgrades` SET `owned` = 0, `equipped` = 0, `currentLevel` = 0 WHERE `pricePoints` > 0") } catch (_: Exception) { }
    }
}

val ONEVONE_MIGRATION_9_10 = object : Migration(9, 10) {
    override fun migrate(db: SupportSQLiteDatabase) {
        try {
            db.execSQL("ALTER TABLE `players` ADD COLUMN `photoUrl` TEXT NOT NULL DEFAULT ''")
        } catch (_: Exception) { }
        try {
            db.execSQL("ALTER TABLE `players` ADD COLUMN `photoStoragePath` TEXT NOT NULL DEFAULT ''")
        } catch (_: Exception) { }
        try {
            db.execSQL("ALTER TABLE `media_assets` ADD COLUMN `remoteUrl` TEXT NOT NULL DEFAULT ''")
        } catch (_: Exception) { }
        try {
            db.execSQL("ALTER TABLE `media_assets` ADD COLUMN `storagePath` TEXT NOT NULL DEFAULT ''")
        } catch (_: Exception) { }
    }
}
