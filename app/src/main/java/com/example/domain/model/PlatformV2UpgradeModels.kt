package com.example.domain.model

enum class CmsVersionStatus(val titleAr: String, val titleEn: String) {
    DRAFT("مسودة", "Draft"),
    SCHEDULED("مجدول للنشر", "Scheduled"),
    PUBLISHED("منشور حالياً", "Published"),
    ARCHIVED("مؤرشف", "Archived")
}

data class ThemeEditorConfig(
    val id: String = "active_theme",
    val primaryHex: String = "#7665F5",
    val secondaryHex: String = "#35A9FF",
    val accentCyanHex: String = "#00E5FF",
    val backgroundHex: String = "#1A1A1A",
    val surfaceHex: String = "#22252C",
    val cardBorderHex: String = "#323846",
    val gradientStartHex: String = "#7665F5",
    val gradientEndHex: String = "#35A9FF",
    val cardCornerRadiusDp: Int = 16,
    val spacingScale: Float = 1.0f,
    val fontScale: Float = 1.0f,
    val animationSpeedMultiplier: Float = 1.0f,
    val enableGlowShadows: Boolean = true,
    val buttonRoundedDp: Int = 14,
    val isDraft: Boolean = false,
    val updatedAt: Long = System.currentTimeMillis(),
    val updatedBy: String = "System"
)

data class NavItemConfig(
    val route: String,
    val labelAr: String,
    val labelEn: String,
    val iconKey: String,
    val sortOrder: Int,
    val enabled: Boolean = true,
    val destinationRoute: String = route,
    val activeColorHex: String = "#35A9FF",
    val inactiveColorHex: String = "#94A3B8"
)

data class CmsVersionSnapshot(
    val id: String,
    val versionNumber: Int,
    val status: CmsVersionStatus,
    val titleSummaryAr: String,
    val titleSummaryEn: String,
    val sectionsJson: String,
    val scheduledFor: Long? = null,
    val publishedAt: Long? = null,
    val actorName: String,
    val notes: String = ""
)

data class CurrencyMigrationPreviewRow(
    val userId: String,
    val username: String,
    val legacyTotalPoints: Int,
    val legacyPurchased: Int,
    val legacyPromo: Int,
    val legacyCompetition: Int,
    val projectedSypTotal: Int,
    val projectedSypPurchased: Int,
    val projectedSypPromo: Int,
    val projectedSypCompetition: Int
)

data class CurrencyMigrationRecord(
    val id: String,
    val conversionRate: Double,
    val migratedAccountsCount: Int,
    val totalLegacyPoints: Int,
    val totalConvertedSyp: Int,
    val snapshotJson: String,
    val actorUserId: String,
    val actorUsername: String,
    val notes: String,
    val executedAt: Long
)

data class PlatformSettings(
    val id: String = "global_platform_settings",
    val platformTitleAr: String = "1V1 CLUB — ساحة المنافسات السورية",
    val platformTitleEn: String = "1V1 CLUB — Competitive Esports Arena",
    val maintenanceMode: Boolean = false,
    val maintenanceMessageAr: String = "المنصة في وضع الصيانة المجدولة.",
    val maintenanceMessageEn: String = "Platform is under scheduled maintenance.",
    val allowRegistrations: Boolean = true,
    val enforceBotLabeling: Boolean = true,
    val defaultMatchmakingTimeoutSec: Int = 20,
    val realMoneyEnabled: Boolean = false,
    val withdrawalsEnabled: Boolean = false,
    val shamCashVerifiedApiReady: Boolean = false,
    val currencyCode: String = "SYP",
    val currencySymbolAr: String = "ل.س",
    val currencyMigrated: Boolean = false,
    val lastMigrationRate: Double = 1.0,
    val updatedAt: Long = System.currentTimeMillis()
)
