package com.example.domain.model

data class UserSession(
    val id: String,
    val userId: String,
    val token: String,
    val isAdminSession: Boolean,
    val adminRole: AdminRole,
    val deviceLabel: String,
    val createdAt: Long,
    val expiresAt: Long,
    val revoked: Boolean = false
)

data class ReferralConfig(
    val enabled: Boolean = true,
    val referrerRewardPoints: Int = 250,
    val inviteeWelcomePoints: Int = 150,
    val maxReferralsPerUser: Int = 25,
    val rewardCategory: PointCategory = PointCategory.PROMO
)

enum class ReferralStatus(val titleAr: String, val titleEn: String) {
    COMPLETED("مكتملة", "Completed"),
    BLOCKED_ABUSE("مرفوضة (تجاوز)", "Blocked (Abuse)")
}

data class ReferralRecord(
    val id: String,
    val referrerUserId: String,
    val referrerUsername: String,
    val referredUserId: String,
    val referredUsername: String,
    val codeUsed: String,
    val referrerReward: Int,
    val inviteeReward: Int,
    val status: ReferralStatus,
    val timestamp: Long
)

enum class CmsSectionType(val titleAr: String, val titleEn: String) {
    HERO_BANNER("البانر الرئيسي", "Hero Banner"),
    PROMO_CAROUSEL("شريط الحملات", "Promo Carousel"),
    DAILY_MISSIONS("المهام اليومية", "Daily Missions"),
    FEATURED_GAMES("المنافسات المميزة", "Featured Games"),
    RECOMMENDED_GAMES("ألعاب موصى بها", "Recommended Games"),
    TOURNAMENTS("البطولات النشطة", "Active Tournaments"),
    LEADERBOARD("أبرز المتصدرين", "Leaderboard Preview"),
    RECENT_MATCHES("آخر المباريات", "Recent Matches"),
    ANNOUNCEMENT_CARD("بطاقة إعلان مخصصة", "Custom Announcement Card"),
    WALLET_HIGHLIGHT("إحصائيات المحفظة السريعة", "Wallet Quick Card")
}

data class CmsSection(
    val id: String,
    val type: CmsSectionType,
    val titleAr: String,
    val titleEn: String,
    val subtitleAr: String,
    val subtitleEn: String,
    val iconKey: String,
    val visible: Boolean,
    val sortOrder: Int,
    val mediaAssetId: String = "",
    val actionRoute: String = ""
)

enum class MediaPlacement(val titleAr: String, val titleEn: String) {
    GAME_COVER("غلاف لعبة", "Game Cover"),
    HERO_BANNER("بانر رئيسي", "Hero Banner"),
    PROMO_BANNER("بانر حملة", "Promo Banner"),
    ANNOUNCEMENT("صورة إعلان", "Announcement Graphic"),
    CAROUSEL("شريحة عرض", "Carousel Slide"),
    AVATAR("صورة ملف شخصي", "Profile Avatar"),
    GENERAL("وسائط عامة", "General Media")
}

data class MediaAsset(
    val id: String,
    val titleAr: String,
    val titleEn: String,
    val filePath: String,
    val placement: MediaPlacement,
    val targetId: String = "",
    val mimeType: String = "image/jpeg",
    val sizeBytes: Long = 0L,
    val createdAt: Long = System.currentTimeMillis(),
    val remoteUrl: String = "",
    val storagePath: String = ""
)

data class LuckActivityConfig(
    val gameId: GameId,
    val titleAr: String,
    val titleEn: String,
    val enabled: Boolean = true,
    val entryCostPoints: Int = 0,
    val dailyAttemptLimit: Int = 5,
    val dailyBudgetPoints: Int = 1500,
    val dailyBudgetSpent: Int = 0,
    val scheduleStart: String = "2026-01-01",
    val scheduleEnd: String = "2027-12-31",
    val rulesAr: String = "احتمالات منشورة بشفافية ومولدة عشوائياً بشكل مستقل.",
    val rulesEn: String = "Transparent published probabilities using independent SecureRandom generation."
)

data class LuckPrizeTier(
    val id: String,
    val gameId: GameId,
    val labelAr: String,
    val labelEn: String,
    val prizePoints: Int,
    val probabilityPercent: Int,
    val totalQuantity: Int = -1, // -1 = unlimited
    val remainingQuantity: Int = -1,
    val isGrandPrize: Boolean = false,
    val isRare: Boolean = false,
    val isLimitedTime: Boolean = false,
    val active: Boolean = true,
    val colorHex: String = "#7C3AED"
)

data class LuckAttemptRecord(
    val id: String,
    val userId: String,
    val username: String,
    val gameId: GameId,
    val costPoints: Int,
    val prizeTierId: String,
    val prizeLabelAr: String,
    val prizeLabelEn: String,
    val prizePoints: Int,
    val outcomeDigest: String,
    val balanceBefore: Int,
    val balanceAfter: Int,
    val timestamp: Long
)

data class SecurityEvent(
    val id: String,
    val actorUserId: String,
    val actorUsername: String,
    val eventType: String,
    val severity: String, // INFO, WARN, CRITICAL
    val detailsAr: String,
    val detailsEn: String,
    val timestamp: Long
)
