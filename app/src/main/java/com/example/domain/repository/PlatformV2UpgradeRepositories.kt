package com.example.domain.repository

import com.example.domain.model.*
import kotlinx.coroutines.flow.Flow

interface DynamicUiRepository {
    val activeTheme: Flow<ThemeEditorConfig>
    val navItems: Flow<List<NavItemConfig>>
    val cmsVersions: Flow<List<CmsVersionSnapshot>>
    val platformSettings: Flow<PlatformSettings>

    suspend fun saveThemeConfig(adminToken: String, config: ThemeEditorConfig, isPublish: Boolean): Result<Unit>
    suspend fun resetThemeDefaults(adminToken: String): Result<Unit>
    suspend fun upsertNavItem(adminToken: String, item: NavItemConfig): Result<Unit>
    suspend fun saveCmsDraft(adminToken: String, summaryAr: String, summaryEn: String, notes: String): Result<CmsVersionSnapshot>
    suspend fun publishCmsNow(adminToken: String, summaryAr: String, summaryEn: String, notes: String): Result<CmsVersionSnapshot>
    suspend fun scheduleCmsVersion(adminToken: String, versionId: String, scheduledForMs: Long): Result<Unit>
    suspend fun restoreCmsVersion(adminToken: String, versionId: String): Result<Unit>
    suspend fun updatePlatformSettings(adminToken: String, settings: PlatformSettings): Result<Unit>
}

interface CurrencyMigrationRepository {
    val migrationRecords: Flow<List<CurrencyMigrationRecord>>

    suspend fun previewConversion(conversionRate: Double): Result<List<CurrencyMigrationPreviewRow>>
    suspend fun executeOneTimeMigration(
        adminToken: String,
        conversionRate: Double,
        notes: String
    ): Result<CurrencyMigrationRecord>
}
