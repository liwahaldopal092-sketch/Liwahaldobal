package com.example.domain.model

enum class GameId(val code: String) {
    BRAIN_DUEL("brain_duel"),
    TANK_BATTLE("tank_battle"),
    ARENA_FIGHT("arena_fight"),
    ROCKET_DUEL("rocket_duel"),
    NUMBER_DRAW("number_draw"),
    SCRATCHY("scratchy"),
    SPIN_WHEEL("spin_wheel"),
    LUCKY_777("lucky_777");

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

enum class AdminRole(val titleAr: String, val titleEn: String, val pinCode: String) {
    NONE("لاعب", "Player", ""),
    MANAGER("مدير المحتوى والحملات", "Manager", "1111"),
    ADMIN("مشرف النظام", "Admin", "2222"),
    SUPER_ADMIN("المدير الأعلى", "Super Admin", "7777")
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
    val isBot: Boolean = true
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
    val isDemoAccount: Boolean = true,
    val isBot: Boolean = false,
    val isSuspended: Boolean = false,
    val adminRole: AdminRole = AdminRole.NONE,
    val badges: List<String> = emptyList(),
    val favoriteGame: GameId = GameId.BRAIN_DUEL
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
    val isChanceDemoOnly: Boolean = false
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
    val maxLevel: Int,
    val statLabelAr: String,
    val statLabelEn: String,
    val statBonus: Int,
    val iconKey: String,
    val owned: Boolean,
    val equipped: Boolean,
    val available: Boolean = true,
    val isSkin: Boolean = false
)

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

enum class TxStatus { COMPLETED, PENDING_REVIEW, REJECTED, REVERSED }

enum class TxType {
    DEMO_PACKAGE_GRANT,
    MATCH_ENTRY_RESERVE,
    MATCH_REWARD_PAYOUT,
    PLATFORM_COMMISSION,
    MISSION_REWARD,
    DAILY_LOGIN_REWARD,
    UPGRADE_PURCHASE,
    ADMIN_ADJUSTMENT,
    SHAM_CASH_REQUEST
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
    val paymentMethod: String = "DEMO_VIRTUAL",
    val evidenceNote: String = "",
    val timestamp: Long
)

data class WalletSnapshot(
    val currentPoints: Int,
    val availablePoints: Int,
    val reservedPoints: Int,
    val totalEarned: Int,
    val totalSpent: Int,
    val platformCommissionPool: Int
)

data class PointPackage(
    val id: String,
    val points: Int,
    val bonusPoints: Int,
    val priceLabelAr: String,
    val priceLabelEn: String,
    val enabled: Boolean = true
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
    val endDate: String
)

data class AuditLogEntry(
    val id: String,
    val actorName: String,
    val actorRole: AdminRole,
    val actionAr: String,
    val actionEn: String,
    val targetId: String,
    val timestamp: Long
)

data class EconomyConfig(
    val commissionPercent: Int = 25,
    val winnerPercent: Int = 75,
    val brainDuelRounds: Int = 10,
    val shamCashEnabled: Boolean = false,
    val realMoneyEnabled: Boolean = false,
    val seasonNameAr: String = "الموسم الأول: نهضة الساحة",
    val seasonNameEn: String = "Season 1: Arena Ascendancy",
    val divisionThresholds: Map<RankDivision, Int> = RankDivision.entries.associateWith { it.defaultMinElo }
)

data class ChanceHistoryEntry(
    val id: String,
    val gameId: GameId,
    val summaryAr: String,
    val summaryEn: String,
    val demoPointsWon: Int,
    val timestamp: Long
)
