package com.example.domain.model

enum class GameId(val code: String) {
    BRAIN_DUEL("brain_duel"),
    TANK_BATTLE("tank_battle"),
    ARENA_FIGHT("arena_fight"),
    ROCKET_DUEL("rocket_duel"),
    NUMBER_DRAW("number_draw"),
    SCRATCHY("scratchy"),
    SPIN_WHEEL("spin_wheel"),
    LUCKY_777("lucky_777"),
    BILLIARDS("billiards_challenge"),
    COLOR_CLASH("color_clash");

    companion object {
        fun fromCode(code: String): GameId = entries.firstOrNull { it.code == code } ?: BRAIN_DUEL
    }
}

enum class GameCategory { SKILL_DUEL, CHANCE_DEMO }

enum class GameMode { PRACTICE, RANKED, TOURNAMENT }

enum class PlayStyle { REAL_TIME, TURN_BASED }

enum class MatchmakingKind { QUICK_MATCH, RANKED_MATCH, PRACTICE_MATCH, INVITE_FRIEND, PRIVATE_MATCH }

enum class BrainCategory { MEMORY, MATH, LOGIC, VISION, REFLEX }

enum class RankDivision(
    val titleAr: String,
    val titleEn: String,
    val defaultMinElo: Int
) {
    BRONZE("برونزي", "Bronze", 0),
    SILVER("فضي", "Silver", 1100),
    GOLD("ذهبي", "Gold", 1300),
    PLATINUM("بلاتيني", "Platinum", 1500),
    DIAMOND("ماسي", "Diamond", 1750),
    MASTER("ماستر", "Master", 2000),
    GRANDMASTER("غراند ماستر", "Grandmaster", 2300)
}

enum class AdminRole(val titleAr: String, val titleEn: String) {
    NONE("لاعب", "Player"),
    SUPPORT("الدعم الفني", "Support"),
    MANAGER("مدير المحتوى والحملات", "Manager"),
    ADMIN("مشرف النظام", "Admin"),
    SUPER_ADMIN("المدير الأعلى", "Super Admin")
}

enum class AccountStatus(val titleAr: String, val titleEn: String) {
    ACTIVE("نشط", "Active"),
    SUSPENDED("معلّق", "Suspended"),
    LOCKED("مقفل أمنياً", "Security Locked")
}

enum class PointCategory(val titleAr: String, val titleEn: String) {
    PURCHASED("رصيد مشحون / مقتنيات (ل.س)", "Purchased Credits (SYP)"),
    PROMO("رصيد ترويجي ومكافآت (ل.س)", "Promotional Credits (SYP)"),
    COMPETITION("أرباح المنافسات والبطولات (ل.س)", "Competition & Rewards (SYP)")
}

enum class BotDifficulty(val labelAr: String, val labelEn: String, val ratingBase: Int) {
    BEGINNER("مبتدئ", "Beginner", 1000),
    INTERMEDIATE("متوسط", "Intermediate", 1350),
    ADVANCED("متقدم", "Advanced", 1680),
    EXPERT("خبير", "Expert", 2050)
}

data class BotProfile(
    val id: String,
    val nameAr: String,
    val nameEn: String,
    val avatarTag: String,
    val level: Int,
    val rating: Int,
    val difficulty: BotDifficulty,
    val preferredGame: GameId,
    val wins: Int,
    val losses: Int,
    val isBot: Boolean = true,
    val enabled: Boolean = true
)

data class PlayerAccount(
    val id: String,
    val username: String,
    val displayNameAr: String,
    val displayNameEn: String,
    val avatarTag: String,
    val level: Int,
    val xp: Int,
    val eloRating: Int,
    val wins: Int,
    val losses: Int,
    val winStreak: Int,
    val lossStreak: Int,
    val isCurrentUser: Boolean = false,
    val isDemoAccount: Boolean = false,
    val isBot: Boolean = false,
    val isSuspended: Boolean = false,
    val adminRole: AdminRole = AdminRole.NONE,
    val badges: List<String> = emptyList(),
    val favoriteGame: GameId = GameId.BRAIN_DUEL,
    // V2 Account & Referral fields
    val email: String = "",
    val phone: String = "",
    val accountStatus: AccountStatus = if (isSuspended) AccountStatus.SUSPENDED else AccountStatus.ACTIVE,
    val referralCode: String = "",
    val referredByCode: String = "",
    val avatarMediaId: String = "",
    val photoUrl: String = "",
    val photoStoragePath: String = "",
    val passwordHash: String = "",
    val passwordSalt: String = "",
    val recoveryKeyHash: String = "",
    val createdAt: Long = 0L,
    val lastLoginAt: Long = 0L,
    val isPrimarySuperAdmin: Boolean = false,
    val customPermissions: Set<com.example.domain.security.AdminPermission>? = null
)

enum class RegistrationStage(val titleAr: String, val titleEn: String) {
    IDLE("جاهز", "Idle"),
    AUTH_VERIFIED("تم التحقق من الهوية", "Auth Verified"),
    PUBLIC_PROFILE_WRITTEN("تم حفظ الملف العام", "Public Profile Written"),
    PRIVATE_PROFILE_WRITTEN("تم حفظ الملف الخاص", "Private Profile Written"),
    WALLET_CREATED("تم إنشاء المحفظة", "Wallet Created"),
    ROOM_SYNCED("تمت المزامنة المحلية", "Room Synced"),
    FAILED("فشل التسجيل", "Registration Failed")
}

data class RegistrationDiagnostic(
    val stage: RegistrationStage = RegistrationStage.IDLE,
    val message: String = ""
)

data class TransferRecipientPreview(
    val uid: String,
    val username: String,
    val displayName: String,
    val avatarTag: String = "1V",
    val photoUrl: String = "",
    val accountStatus: String = "ACTIVE",
    val hasWallet: Boolean = false
)

data class GameCatalogItem(
    val id: GameId,
    val titleAr: String,
    val titleEn: String,
    val subtitleAr: String,
    val subtitleEn: String,
    val descAr: String,
    val descEn: String,
    val category: GameCategory,
    val enabled: Boolean = true,
    val featured: Boolean = false,
    val supportsPractice: Boolean = true,
    val supportsRanked: Boolean = true,
    val supportsTournament: Boolean = true,
    val supportsRealTime: Boolean = true,
    val supportsTurnBased: Boolean = true,
    val entryFeeDemo: Int = 100,
    val defaultRewardDemo: Int = 150,
    val isChanceDemoOnly: Boolean = false,
    // V2 Independent Game Configuration fields
    val rulesAr: String = "",
    val rulesEn: String = "",
    val difficultyLevel: Int = 2,
    val stagesCount: Int = 3,
    val roundsCount: Int = 10,
    val roundDurationSec: Int = 14,
    val minLevelRequired: Int = 1,
    val matchmakingTimeoutSec: Int = 20,
    val botsEnabled: Boolean = false,
    val announcementAr: String = "",
    val announcementEn: String = "",
    val coverMediaId: String = "",
    val sortOrder: Int = 0,
    val equalEquipmentMode: Boolean = false
)

data class UpgradeItem(
    val id: String,
    val gameId: GameId,
    val nameAr: String,
    val nameEn: String,
    val descAr: String,
    val descEn: String,
    val category: String,
    val pricePoints: Int,
    val requiredLevel: Int,
    val currentLevel: Int,
    val maxLevel: Int = 5,
    val statLabelAr: String,
    val statLabelEn: String,
    val statBonus: Int,
    val iconKey: String,
    val owned: Boolean,
    val equipped: Boolean,
    val available: Boolean = true,
    val isSkin: Boolean = false,
    // Next-Gen Upgrade & Arsenal Metadata
    val itemKind: EquipmentKind = EquipmentKind.TANK_UPGRADE,
    val unitClass: String = "",
    val damageBonus: Int = 0,
    val speedBonus: Int = 0,
    val armorBonus: Int = 0,
    val accuracyBonus: Int = 0,
    val reloadBonus: Int = 0,
    val mobilityBonus: Int = 0,
    val primaryColorHex: String = "#3B82F6",
    val secondaryColorHex: String = "#06B6D4",
    val camoPattern: CamoPattern = CamoPattern.NONE,
    val turretDesign: TurretDesign = TurretDesign.STANDARD,
    val levelCosts: List<Int> = emptyList(),
    val isSpecialOffer: Boolean = false,
    val isLimitedEdition: Boolean = false,
    val competitiveAllowed: Boolean = true,
    val mediaAssetId: String = ""
) {
    fun costForNextLevel(): Int {
        if (!owned) return pricePoints
        val nextIdx = currentLevel.coerceAtLeast(1)
        if (nextIdx >= maxLevel) return 0
        if (levelCosts.size > nextIdx) return levelCosts[nextIdx]
        return (pricePoints * (1.0 + nextIdx * 0.45)).toInt()
    }
}

data class BrainQuestion(
    val id: String,
    val category: BrainCategory,
    val difficulty: Int,
    val timeLimitSec: Int,
    val promptAr: String,
    val promptEn: String,
    val optionsAr: List<String>,
    val optionsEn: List<String>,
    val correctIndex: Int,
    val explanationAr: String,
    val explanationEn: String,
    val visualHint: String = "",
    val active: Boolean = true
)

data class MatchRecord(
    val id: String,
    val txRef: String,
    val gameId: GameId,
    val mode: GameMode,
    val playStyle: PlayStyle,
    val opponentName: String,
    val opponentIsBot: Boolean,
    val opponentRating: Int,
    val playerScore: Int,
    val opponentScore: Int,
    val won: Boolean,
    val draw: Boolean = false,
    val entryFeePerPlayer: Int,
    val totalPool: Int,
    val platformCommission: Int,
    val winnerReward: Int,
    val eloDelta: Int,
    val timestamp: Long
)

data class GameStats(
    val id: String,
    val userId: String,
    val gameId: GameId,
    val matchesPlayed: Int = 0,
    val wins: Int = 0,
    val losses: Int = 0,
    val draws: Int = 0,
    val highScore: Int = 0,
    val totalScore: Long = 0L,
    val totalPointsEarned: Int = 0,
    val currentWinStreak: Int = 0,
    val bestWinStreak: Int = 0,
    val lastPlayedAt: Long = 0L
) {
    val winRatePercent: Int
        get() = if (matchesPlayed <= 0) 0 else ((wins * 100f) / matchesPlayed).toInt().coerceIn(0, 100)
}

enum class TxStatus { COMPLETED, PENDING_REVIEW, REJECTED, REVERSED }

enum class TxType {
    DEMO_PACKAGE_GRANT,
    PACKAGE_PURCHASE_TEST,
    MATCH_ENTRY_RESERVE,
    MATCH_REWARD_PAYOUT,
    PLATFORM_COMMISSION,
    MISSION_REWARD,
    DAILY_LOGIN_REWARD,
    REFERRAL_REWARD_REFERRER,
    REFERRAL_WELCOME_BONUS,
    LUCK_ENTRY_SPEND,
    LUCK_PRIZE_PAYOUT,
    TOURNAMENT_ENTRY_FEE,
    TOURNAMENT_PRIZE_PAYOUT,
    UPGRADE_PURCHASE,
    ADMIN_ADJUSTMENT,
    SHAM_CASH_REQUEST,
    TEST_TOPUP_REQUEST,
    INTERNAL_TEST_TRANSFER_OUT,
    INTERNAL_TEST_TRANSFER_IN,
    DEPOSIT,
    REFUND,
    PROMO_CREDIT
}

data class WalletTransaction(
    val id: String,
    val txRef: String,
    val type: TxType,
    val amount: Int,
    val balanceAfter: Int,
    val descriptionAr: String,
    val descriptionEn: String,
    val status: TxStatus,
    val paymentMethod: String = "VIRTUAL_TEST",
    val evidenceNote: String = "",
    val timestamp: Long,
    // V2 Auditable Ledger fields
    val userId: String = "",
    val pointCategory: PointCategory = PointCategory.COMPETITION,
    val balanceBefore: Int = 0,
    val feeAmount: Int = 0,
    val metadata: String = "",
    val walletMode: String = "TEST",
    val isRealMoney: Boolean = false
)

data class WalletSnapshot(
    val currentPoints: Int,
    val availablePoints: Int,
    val reservedPoints: Int,
    val totalEarned: Int,
    val totalSpent: Int,
    val platformCommissionPool: Int,
    // V2 Categorized Balances
    val userId: String = "",
    val purchasedPoints: Int = 0,
    val promoPoints: Int = 0,
    val competitionPoints: Int = currentPoints,
    val walletMode: String = "TEST",
    val isRealMoney: Boolean = false
)

enum class TopUpReviewStatus { PENDING_REVIEW, APPROVED, REJECTED }

data class TestTopUpRequest(
    val id: String,
    val userId: String,
    val username: String,
    val amount: Int,
    val note: String,
    val status: TopUpReviewStatus,
    val walletMode: String = "TEST",
    val isRealMoney: Boolean = false,
    val reviewedBy: String = "",
    val reviewNote: String = "",
    val createdAt: Long = 0L,
    val reviewedAt: Long = 0L
)

data class PointPackage(
    val id: String,
    val points: Int,
    val bonusPoints: Int,
    val priceLabelAr: String,
    val priceLabelEn: String,
    val enabled: Boolean = true,
    // V2 Package Management fields
    val titleAr: String = "باقة نقاط افتراضية",
    val titleEn: String = "Virtual Points Pack",
    val isLimitedTime: Boolean = false,
    val offerExpiresAt: String = "",
    val purchaseLimitPerUser: Int = 10
)

enum class MissionType { DAILY, WEEKLY, ACHIEVEMENT, MILESTONE }

data class MissionItem(
    val id: String,
    val type: MissionType,
    val titleAr: String,
    val titleEn: String,
    val descAr: String,
    val descEn: String,
    val progress: Int,
    val target: Int,
    val rewardPoints: Int,
    val rewardXp: Int,
    val cosmeticReward: String = "",
    val claimed: Boolean = false,
    val active: Boolean = true
)

enum class TournamentFormat(val titleAr: String, val titleEn: String) {
    SINGLE_ELIMINATION("خروج المغلوب الفردي", "Single Elimination"),
    DOUBLE_ELIMINATION("خروج المغلوب المزدوج", "Double Elimination"),
    ROUND_ROBIN("الدوري الكامل", "Round Robin")
}

data class TournamentItem(
    val id: String,
    val titleAr: String,
    val titleEn: String,
    val gameId: GameId,
    val format: TournamentFormat,
    val maxPlayers: Int,
    val registeredPlayers: List<String>,
    val userRegistered: Boolean,
    val entryFeeDemo: Int,
    val prizePoolDemo: Int,
    val minDivision: RankDivision,
    val scheduleAr: String,
    val scheduleEn: String,
    val status: String,
    val bracketPairs: List<String>,
    val championName: String = ""
)

enum class PromoPlacement(val titleAr: String, val titleEn: String) {
    HOME("الشاشة الرئيسية", "Home Screen"),
    GAMES("صفحة الألعاب", "Games Library"),
    REWARDS("مركز المكافآت", "Rewards Hub"),
    WALLET("المحفظة", "Wallet"),
    TOURNAMENTS("البطولات", "Tournaments")
}

data class PromoBanner(
    val id: String,
    val titleAr: String,
    val titleEn: String,
    val subtitleAr: String,
    val subtitleEn: String,
    val ctaAr: String,
    val ctaEn: String,
    val placement: PromoPlacement,
    val priority: Int,
    val active: Boolean,
    val audience: String,
    val startDate: String,
    val endDate: String,
    // V2 Campaign fields
    val ctaRoute: String = "games",
    val frequencyLabel: String = "ALWAYS",
    val mediaAssetId: String = ""
)

data class AuditLogEntry(
    val id: String,
    val actorName: String,
    val actorRole: AdminRole,
    val actionAr: String,
    val actionEn: String,
    val targetId: String,
    val timestamp: Long,
    // V2 Audit Before/After Diffs
    val beforeSummary: String = "",
    val afterSummary: String = ""
)

data class EconomyConfig(
    val commissionPercent: Int = 25,
    val winnerPercent: Int = 75,
    val brainDuelRounds: Int = 10,
    val shamCashEnabled: Boolean = false,
    val realMoneyEnabled: Boolean = false,
    val seasonNameAr: String = "الموسم الأول: نهضة الساحة",
    val seasonNameEn: String = "Season 1: Arena Ascendancy",
    val divisionThresholds: Map<RankDivision, Int> = RankDivision.entries.associateWith { it.defaultMinElo },
    val dailyLoginPoints: Int = 150,
    val dailyLoginXp: Int = 80,
    val competitiveEqualModeDefault: Boolean = false
)

data class ChanceHistoryEntry(
    val id: String,
    val gameId: GameId,
    val summaryAr: String,
    val summaryEn: String,
    val demoPointsWon: Int,
    val timestamp: Long
)
