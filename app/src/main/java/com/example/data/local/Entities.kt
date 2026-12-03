package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.domain.model.*

private const val SEP = "|||"

@Entity(tableName = "players")
data class PlayerEntity(
    @PrimaryKey val id: String,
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
    val isCurrentUser: Boolean,
    val isDemoAccount: Boolean,
    val isBot: Boolean,
    val isSuspended: Boolean,
    val adminRoleName: String,
    val badgesJoined: String,
    val favoriteGameCode: String,
    val email: String = "",
    val phone: String = "",
    val accountStatusName: String = AccountStatus.ACTIVE.name,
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
    val customPermissionsCsv: String? = null
) {
    fun toDomain() = PlayerAccount(
        id = id, username = username, displayNameAr = displayNameAr, displayNameEn = displayNameEn,
        avatarTag = avatarTag, level = level, xp = xp, eloRating = eloRating, wins = wins,
        losses = losses, winStreak = winStreak, lossStreak = lossStreak,
        isCurrentUser = isCurrentUser, isDemoAccount = isDemoAccount, isBot = isBot,
        isSuspended = isSuspended,
        adminRole = AdminRole.entries.firstOrNull { it.name == adminRoleName } ?: AdminRole.NONE,
        badges = if (badgesJoined.isBlank()) emptyList() else badgesJoined.split(SEP),
        favoriteGame = GameId.fromCode(favoriteGameCode),
        email = email, phone = phone,
        accountStatus = AccountStatus.entries.firstOrNull { it.name == accountStatusName }
            ?: if (isSuspended) AccountStatus.SUSPENDED else AccountStatus.ACTIVE,
        referralCode = referralCode, referredByCode = referredByCode, avatarMediaId = avatarMediaId,
        photoUrl = photoUrl, photoStoragePath = photoStoragePath,
        passwordHash = passwordHash, passwordSalt = passwordSalt, recoveryKeyHash = recoveryKeyHash,
        createdAt = createdAt, lastLoginAt = lastLoginAt,
        isPrimarySuperAdmin = isPrimarySuperAdmin,
        customPermissions = com.example.domain.security.AdminPermissionMatrix.deserializePermissions(customPermissionsCsv)
    )

    companion object {
        fun fromDomain(p: PlayerAccount) = PlayerEntity(
            id = p.id, username = p.username, displayNameAr = p.displayNameAr, displayNameEn = p.displayNameEn,
            avatarTag = p.avatarTag, level = p.level, xp = p.xp, eloRating = p.eloRating,
            wins = p.wins, losses = p.losses, winStreak = p.winStreak, lossStreak = p.lossStreak,
            isCurrentUser = p.isCurrentUser, isDemoAccount = p.isDemoAccount, isBot = p.isBot,
            isSuspended = p.isSuspended || p.accountStatus == AccountStatus.SUSPENDED,
            adminRoleName = p.adminRole.name, badgesJoined = p.badges.joinToString(SEP),
            favoriteGameCode = p.favoriteGame.code,
            email = p.email, phone = p.phone, accountStatusName = p.accountStatus.name,
            referralCode = p.referralCode, referredByCode = p.referredByCode, avatarMediaId = p.avatarMediaId,
            photoUrl = p.photoUrl, photoStoragePath = p.photoStoragePath,
            passwordHash = p.passwordHash, passwordSalt = p.passwordSalt, recoveryKeyHash = p.recoveryKeyHash,
            createdAt = p.createdAt, lastLoginAt = p.lastLoginAt,
            isPrimarySuperAdmin = p.isPrimarySuperAdmin,
            customPermissionsCsv = com.example.domain.security.AdminPermissionMatrix.serializePermissions(p.customPermissions)
        )
    }
}

@Entity(tableName = "games")
data class GameConfigEntity(
    @PrimaryKey val code: String,
    val titleAr: String,
    val titleEn: String,
    val subtitleAr: String,
    val subtitleEn: String,
    val descAr: String,
    val descEn: String,
    val categoryName: String,
    val enabled: Boolean,
    val featured: Boolean,
    val supportsPractice: Boolean,
    val supportsRanked: Boolean,
    val supportsTournament: Boolean,
    val supportsRealTime: Boolean,
    val supportsTurnBased: Boolean,
    val entryFeeDemo: Int,
    val defaultRewardDemo: Int,
    val isChanceDemoOnly: Boolean,
    val rulesAr: String = "",
    val rulesEn: String = "",
    val difficultyLevel: Int = 2,
    val stagesCount: Int = 3,
    val roundsCount: Int = 10,
    val roundDurationSec: Int = 14,
    val minLevelRequired: Int = 1,
    val matchmakingTimeoutSec: Int = 20,
    val botsEnabled: Boolean = true,
    val announcementAr: String = "",
    val announcementEn: String = "",
    val coverMediaId: String = "",
    val sortOrder: Int = 0,
    val equalEquipmentMode: Boolean = false
) {
    fun toDomain() = GameCatalogItem(
        id = GameId.fromCode(code), titleAr = titleAr, titleEn = titleEn,
        subtitleAr = subtitleAr, subtitleEn = subtitleEn, descAr = descAr, descEn = descEn,
        category = GameCategory.entries.firstOrNull { it.name == categoryName } ?: GameCategory.SKILL_DUEL,
        enabled = enabled, featured = featured, supportsPractice = supportsPractice,
        supportsRanked = supportsRanked, supportsTournament = supportsTournament,
        supportsRealTime = supportsRealTime, supportsTurnBased = supportsTurnBased,
        entryFeeDemo = entryFeeDemo, defaultRewardDemo = defaultRewardDemo, isChanceDemoOnly = isChanceDemoOnly,
        rulesAr = rulesAr, rulesEn = rulesEn, difficultyLevel = difficultyLevel,
        stagesCount = stagesCount, roundsCount = roundsCount, roundDurationSec = roundDurationSec,
        minLevelRequired = minLevelRequired, matchmakingTimeoutSec = matchmakingTimeoutSec,
        botsEnabled = botsEnabled, announcementAr = announcementAr, announcementEn = announcementEn,
        coverMediaId = coverMediaId, sortOrder = sortOrder, equalEquipmentMode = equalEquipmentMode
    )

    companion object {
        fun fromDomain(g: GameCatalogItem) = GameConfigEntity(
            code = g.id.code, titleAr = g.titleAr, titleEn = g.titleEn,
            subtitleAr = g.subtitleAr, subtitleEn = g.subtitleEn, descAr = g.descAr, descEn = g.descEn,
            categoryName = g.category.name, enabled = g.enabled, featured = g.featured,
            supportsPractice = g.supportsPractice, supportsRanked = g.supportsRanked,
            supportsTournament = g.supportsTournament, supportsRealTime = g.supportsRealTime,
            supportsTurnBased = g.supportsTurnBased, entryFeeDemo = g.entryFeeDemo,
            defaultRewardDemo = g.defaultRewardDemo, isChanceDemoOnly = g.isChanceDemoOnly,
            rulesAr = g.rulesAr, rulesEn = g.rulesEn, difficultyLevel = g.difficultyLevel,
            stagesCount = g.stagesCount, roundsCount = g.roundsCount, roundDurationSec = g.roundDurationSec,
            minLevelRequired = g.minLevelRequired, matchmakingTimeoutSec = g.matchmakingTimeoutSec,
            botsEnabled = g.botsEnabled, announcementAr = g.announcementAr, announcementEn = g.announcementEn,
            coverMediaId = g.coverMediaId, sortOrder = g.sortOrder, equalEquipmentMode = g.equalEquipmentMode
        )
    }
}

@Entity(tableName = "upgrades")
data class UpgradeEntity(
    @PrimaryKey val id: String,
    val gameCode: String, val nameAr: String, val nameEn: String, val descAr: String, val descEn: String,
    val category: String, val pricePoints: Int, val requiredLevel: Int, val currentLevel: Int, val maxLevel: Int,
    val statLabelAr: String, val statLabelEn: String, val statBonus: Int, val iconKey: String,
    val owned: Boolean, val equipped: Boolean, val available: Boolean, val isSkin: Boolean,
    val itemKindName: String = EquipmentKind.TANK_UPGRADE.name,
    val unitClass: String = "",
    val damageBonus: Int = 0,
    val speedBonus: Int = 0,
    val armorBonus: Int = 0,
    val accuracyBonus: Int = 0,
    val reloadBonus: Int = 0,
    val mobilityBonus: Int = 0,
    val primaryColorHex: String = "#3B82F6",
    val secondaryColorHex: String = "#06B6D4",
    val camoPatternCode: String = CamoPattern.NONE.code,
    val turretDesignCode: String = TurretDesign.STANDARD.code,
    val levelCostsCsv: String = "",
    val isSpecialOffer: Boolean = false,
    val isLimitedEdition: Boolean = false,
    val competitiveAllowed: Boolean = true,
    val mediaAssetId: String = ""
) {
    fun toDomain() = UpgradeItem(
        id = id, gameId = GameId.fromCode(gameCode), nameAr = nameAr, nameEn = nameEn,
        descAr = descAr, descEn = descEn, category = category, pricePoints = pricePoints,
        requiredLevel = requiredLevel, currentLevel = currentLevel, maxLevel = maxLevel,
        statLabelAr = statLabelAr, statLabelEn = statLabelEn, statBonus = statBonus,
        iconKey = iconKey, owned = owned, equipped = equipped, available = available, isSkin = isSkin,
        itemKind = EquipmentKind.entries.firstOrNull { it.name == itemKindName } ?: EquipmentKind.TANK_UPGRADE,
        unitClass = unitClass, damageBonus = damageBonus, speedBonus = speedBonus, armorBonus = armorBonus,
        accuracyBonus = accuracyBonus, reloadBonus = reloadBonus, mobilityBonus = mobilityBonus,
        primaryColorHex = primaryColorHex, secondaryColorHex = secondaryColorHex,
        camoPattern = CamoPattern.fromCode(camoPatternCode), turretDesign = TurretDesign.fromCode(turretDesignCode),
        levelCosts = if (levelCostsCsv.isBlank()) emptyList() else levelCostsCsv.split(",").mapNotNull { it.trim().toIntOrNull() },
        isSpecialOffer = isSpecialOffer, isLimitedEdition = isLimitedEdition,
        competitiveAllowed = competitiveAllowed, mediaAssetId = mediaAssetId
    )
    companion object {
        fun fromDomain(u: UpgradeItem) = UpgradeEntity(
            id = u.id, gameCode = u.gameId.code, nameAr = u.nameAr, nameEn = u.nameEn,
            descAr = u.descAr, descEn = u.descEn, category = u.category, pricePoints = u.pricePoints,
            requiredLevel = u.requiredLevel, currentLevel = u.currentLevel, maxLevel = u.maxLevel,
            statLabelAr = u.statLabelAr, statLabelEn = u.statLabelEn, statBonus = u.statBonus,
            iconKey = u.iconKey, owned = u.owned, equipped = u.equipped, available = u.available, isSkin = u.isSkin,
            itemKindName = u.itemKind.name, unitClass = u.unitClass, damageBonus = u.damageBonus,
            speedBonus = u.speedBonus, armorBonus = u.armorBonus, accuracyBonus = u.accuracyBonus,
            reloadBonus = u.reloadBonus, mobilityBonus = u.mobilityBonus,
            primaryColorHex = u.primaryColorHex, secondaryColorHex = u.secondaryColorHex,
            camoPatternCode = u.camoPattern.code, turretDesignCode = u.turretDesign.code,
            levelCostsCsv = u.levelCosts.joinToString(","), isSpecialOffer = u.isSpecialOffer,
            isLimitedEdition = u.isLimitedEdition, competitiveAllowed = u.competitiveAllowed,
            mediaAssetId = u.mediaAssetId
        )
    }
}

@Entity(tableName = "brain_questions")
data class BrainQuestionEntity(
    @PrimaryKey val id: String, val categoryName: String, val difficulty: Int, val timeLimitSec: Int,
    val promptAr: String, val promptEn: String, val optionsArJoined: String, val optionsEnJoined: String,
    val correctIndex: Int, val explanationAr: String, val explanationEn: String, val visualHint: String, val active: Boolean
) {
    fun toDomain() = BrainQuestion(
        id, BrainCategory.entries.firstOrNull { it.name == categoryName } ?: BrainCategory.LOGIC,
        difficulty, timeLimitSec, promptAr, promptEn, optionsArJoined.split(SEP), optionsEnJoined.split(SEP),
        correctIndex, explanationAr, explanationEn, visualHint, active
    )
    companion object {
        fun fromDomain(q: BrainQuestion) = BrainQuestionEntity(
            q.id, q.category.name, q.difficulty, q.timeLimitSec, q.promptAr, q.promptEn,
            q.optionsAr.joinToString(SEP), q.optionsEn.joinToString(SEP),
            q.correctIndex, q.explanationAr, q.explanationEn, q.visualHint, q.active
        )
    }
}

@Entity(tableName = "wallet_state")
data class WalletStateEntity(
    @PrimaryKey val id: String = "",
    val userId: String = "",
    val currentPoints: Int,
    val availablePoints: Int,
    val reservedPoints: Int,
    val totalEarned: Int,
    val totalSpent: Int,
    val platformCommissionPool: Int,
    val purchasedPoints: Int = 0,
    val promoPoints: Int = 0,
    val competitionPoints: Int = currentPoints
) {
    fun toDomain(): WalletSnapshot {
        val effectiveAvailable = if (availablePoints == 0 && reservedPoints == 0 && currentPoints > 0) {
            currentPoints.coerceAtLeast(0)
        } else {
            availablePoints.coerceAtLeast(0)
        }
        return WalletSnapshot(
            currentPoints = currentPoints.coerceAtLeast(0),
            availablePoints = effectiveAvailable,
            reservedPoints = reservedPoints.coerceAtLeast(0),
            totalEarned = totalEarned,
            totalSpent = totalSpent,
            platformCommissionPool = platformCommissionPool,
            userId = userId,
            purchasedPoints = purchasedPoints,
            promoPoints = promoPoints,
            competitionPoints = competitionPoints
        )
    }
}

@Entity(tableName = "wallet_transactions")
data class WalletTxEntity(
    @PrimaryKey val id: String,
    val txRef: String,
    val typeName: String,
    val amount: Int,
    val balanceAfter: Int,
    val descriptionAr: String,
    val descriptionEn: String,
    val statusName: String,
    val paymentMethod: String,
    val evidenceNote: String,
    val timestamp: Long,
    val userId: String = "",
    val pointCategoryName: String = PointCategory.COMPETITION.name,
    val balanceBefore: Int = 0,
    val feeAmount: Int = 0,
    val metadata: String = ""
) {
    fun toDomain() = WalletTransaction(
        id = id, txRef = txRef,
        type = TxType.entries.firstOrNull { it.name == typeName } ?: TxType.DEMO_PACKAGE_GRANT,
        amount = amount, balanceAfter = balanceAfter, descriptionAr = descriptionAr, descriptionEn = descriptionEn,
        status = TxStatus.entries.firstOrNull { it.name == statusName } ?: TxStatus.COMPLETED,
        paymentMethod = paymentMethod, evidenceNote = evidenceNote, timestamp = timestamp,
        userId = userId,
        pointCategory = PointCategory.entries.firstOrNull { it.name == pointCategoryName } ?: PointCategory.COMPETITION,
        balanceBefore = balanceBefore, feeAmount = feeAmount, metadata = metadata
    )

    companion object {
        fun fromDomain(t: WalletTransaction) = WalletTxEntity(
            id = t.id, txRef = t.txRef, typeName = t.type.name, amount = t.amount, balanceAfter = t.balanceAfter,
            descriptionAr = t.descriptionAr, descriptionEn = t.descriptionEn, statusName = t.status.name,
            paymentMethod = t.paymentMethod, evidenceNote = t.evidenceNote, timestamp = t.timestamp,
            userId = t.userId, pointCategoryName = t.pointCategory.name,
            balanceBefore = t.balanceBefore, feeAmount = t.feeAmount, metadata = t.metadata
        )
    }
}

@Entity(tableName = "match_records")
data class MatchRecordEntity(
    @PrimaryKey val id: String, val txRef: String, val gameCode: String, val modeName: String,
    val playStyleName: String, val opponentName: String, val opponentIsBot: Boolean, val opponentRating: Int,
    val playerScore: Int, val opponentScore: Int, val won: Boolean, val draw: Boolean,
    val entryFeePerPlayer: Int, val totalPool: Int, val platformCommission: Int, val winnerReward: Int,
    val eloDelta: Int, val timestamp: Long
) {
    fun toDomain() = MatchRecord(
        id, txRef, GameId.fromCode(gameCode),
        GameMode.entries.firstOrNull { it.name == modeName } ?: GameMode.PRACTICE,
        PlayStyle.entries.firstOrNull { it.name == playStyleName } ?: PlayStyle.REAL_TIME,
        opponentName, opponentIsBot, opponentRating, playerScore, opponentScore, won, draw,
        entryFeePerPlayer, totalPool, platformCommission, winnerReward, eloDelta, timestamp
    )
    companion object {
        fun fromDomain(m: MatchRecord) = MatchRecordEntity(
            m.id, m.txRef, m.gameId.code, m.mode.name, m.playStyle.name, m.opponentName, m.opponentIsBot,
            m.opponentRating, m.playerScore, m.opponentScore, m.won, m.draw, m.entryFeePerPlayer,
            m.totalPool, m.platformCommission, m.winnerReward, m.eloDelta, m.timestamp
        )
    }
}

@Entity(tableName = "game_stats")
data class GameStatsEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val gameCode: String,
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
    fun toDomain() = GameStats(
        id = id,
        userId = userId,
        gameId = GameId.fromCode(gameCode),
        matchesPlayed = matchesPlayed,
        wins = wins,
        losses = losses,
        draws = draws,
        highScore = highScore,
        totalScore = totalScore,
        totalPointsEarned = totalPointsEarned,
        currentWinStreak = currentWinStreak,
        bestWinStreak = bestWinStreak,
        lastPlayedAt = lastPlayedAt
    )

    companion object {
        fun keyFor(userId: String, gameId: GameId): String = "${userId}__${gameId.code}"

        fun fromDomain(g: GameStats) = GameStatsEntity(
            id = g.id,
            userId = g.userId,
            gameCode = g.gameId.code,
            matchesPlayed = g.matchesPlayed,
            wins = g.wins,
            losses = g.losses,
            draws = g.draws,
            highScore = g.highScore,
            totalScore = g.totalScore,
            totalPointsEarned = g.totalPointsEarned,
            currentWinStreak = g.currentWinStreak,
            bestWinStreak = g.bestWinStreak,
            lastPlayedAt = g.lastPlayedAt
        )
    }
}

@Entity(tableName = "missions")
data class MissionEntity(
    @PrimaryKey val id: String, val typeName: String, val titleAr: String, val titleEn: String,
    val descAr: String, val descEn: String, val progress: Int, val target: Int, val rewardPoints: Int,
    val rewardXp: Int, val cosmeticReward: String, val claimed: Boolean, val active: Boolean
) {
    fun toDomain() = MissionItem(
        id, MissionType.entries.firstOrNull { it.name == typeName } ?: MissionType.DAILY,
        titleAr, titleEn, descAr, descEn, progress, target, rewardPoints, rewardXp, cosmeticReward, claimed, active
    )
    companion object {
        fun fromDomain(m: MissionItem) = MissionEntity(
            m.id, m.type.name, m.titleAr, m.titleEn, m.descAr, m.descEn,
            m.progress, m.target, m.rewardPoints, m.rewardXp, m.cosmeticReward, m.claimed, m.active
        )
    }
}

@Entity(tableName = "tournaments")
data class TournamentEntity(
    @PrimaryKey val id: String, val titleAr: String, val titleEn: String, val gameCode: String,
    val formatName: String, val maxPlayers: Int, val registeredJoined: String, val userRegistered: Boolean,
    val entryFeeDemo: Int, val prizePoolDemo: Int, val minDivisionName: String,
    val scheduleAr: String, val scheduleEn: String, val status: String,
    val bracketPairsJoined: String, val championName: String
) {
    fun toDomain() = TournamentItem(
        id, titleAr, titleEn, GameId.fromCode(gameCode),
        TournamentFormat.entries.firstOrNull { it.name == formatName } ?: TournamentFormat.SINGLE_ELIMINATION,
        maxPlayers, if (registeredJoined.isBlank()) emptyList() else registeredJoined.split(SEP), userRegistered,
        entryFeeDemo, prizePoolDemo, RankDivision.entries.firstOrNull { it.name == minDivisionName } ?: RankDivision.BRONZE,
        scheduleAr, scheduleEn, status,
        if (bracketPairsJoined.isBlank()) emptyList() else bracketPairsJoined.split(SEP), championName
    )
    companion object {
        fun fromDomain(t: TournamentItem) = TournamentEntity(
            t.id, t.titleAr, t.titleEn, t.gameId.code, t.format.name, t.maxPlayers,
            t.registeredPlayers.joinToString(SEP), t.userRegistered, t.entryFeeDemo, t.prizePoolDemo,
            t.minDivision.name, t.scheduleAr, t.scheduleEn, t.status,
            t.bracketPairs.joinToString(SEP), t.championName
        )
    }
}

@Entity(tableName = "promo_banners")
data class PromoBannerEntity(
    @PrimaryKey val id: String, val titleAr: String, val titleEn: String,
    val subtitleAr: String, val subtitleEn: String, val ctaAr: String, val ctaEn: String,
    val placementName: String, val priority: Int, val active: Boolean,
    val audience: String, val startDate: String, val endDate: String,
    val ctaRoute: String = "games", val frequencyLabel: String = "ALWAYS", val mediaAssetId: String = ""
) {
    fun toDomain() = PromoBanner(
        id, titleAr, titleEn, subtitleAr, subtitleEn, ctaAr, ctaEn,
        PromoPlacement.entries.firstOrNull { it.name == placementName } ?: PromoPlacement.HOME,
        priority, active, audience, startDate, endDate, ctaRoute, frequencyLabel, mediaAssetId
    )
    companion object {
        fun fromDomain(b: PromoBanner) = PromoBannerEntity(
            b.id, b.titleAr, b.titleEn, b.subtitleAr, b.subtitleEn, b.ctaAr, b.ctaEn,
            b.placement.name, b.priority, b.active, b.audience, b.startDate, b.endDate,
            b.ctaRoute, b.frequencyLabel, b.mediaAssetId
        )
    }
}

@Entity(tableName = "point_packages")
data class PointPackageEntity(
    @PrimaryKey val id: String, val points: Int, val bonusPoints: Int,
    val priceLabelAr: String, val priceLabelEn: String, val enabled: Boolean,
    val titleAr: String = "باقة نقاط افتراضية", val titleEn: String = "Virtual Points Pack",
    val isLimitedTime: Boolean = false, val offerExpiresAt: String = "", val purchaseLimitPerUser: Int = 10
) {
    fun toDomain() = PointPackage(
        id, points, bonusPoints, priceLabelAr, priceLabelEn, enabled,
        titleAr, titleEn, isLimitedTime, offerExpiresAt, purchaseLimitPerUser
    )
    companion object {
        fun fromDomain(p: PointPackage) = PointPackageEntity(
            p.id, p.points, p.bonusPoints, p.priceLabelAr, p.priceLabelEn, p.enabled,
            p.titleAr, p.titleEn, p.isLimitedTime, p.offerExpiresAt, p.purchaseLimitPerUser
        )
    }
}

@Entity(tableName = "audit_logs")
data class AuditLogEntity(
    @PrimaryKey val id: String, val actorName: String, val actorRoleName: String,
    val actionAr: String, val actionEn: String, val targetId: String, val timestamp: Long,
    val beforeSummary: String = "", val afterSummary: String = ""
) {
    fun toDomain() = AuditLogEntry(
        id, actorName, AdminRole.entries.firstOrNull { it.name == actorRoleName } ?: AdminRole.ADMIN,
        actionAr, actionEn, targetId, timestamp, beforeSummary, afterSummary
    )
    companion object {
        fun fromDomain(a: AuditLogEntry) = AuditLogEntity(
            a.id, a.actorName, a.actorRole.name, a.actionAr, a.actionEn, a.targetId, a.timestamp,
            a.beforeSummary, a.afterSummary
        )
    }
}

@Entity(tableName = "economy_config")
data class EconomyConfigEntity(
    @PrimaryKey val id: String = "global_economy",
    val commissionPercent: Int, val winnerPercent: Int, val brainDuelRounds: Int,
    val shamCashEnabled: Boolean, val realMoneyEnabled: Boolean,
    val seasonNameAr: String, val seasonNameEn: String,
    val bronzeMin: Int, val silverMin: Int, val goldMin: Int, val platinumMin: Int,
    val diamondMin: Int, val masterMin: Int, val grandmasterMin: Int,
    val dailyLoginPoints: Int = 150, val dailyLoginXp: Int = 80,
    val competitiveEqualModeDefault: Boolean = false
) {
    fun toDomain() = EconomyConfig(
        commissionPercent, winnerPercent, brainDuelRounds, shamCashEnabled, realMoneyEnabled,
        seasonNameAr, seasonNameEn,
        mapOf(
            RankDivision.BRONZE to bronzeMin, RankDivision.SILVER to silverMin, RankDivision.GOLD to goldMin,
            RankDivision.PLATINUM to platinumMin, RankDivision.DIAMOND to diamondMin,
            RankDivision.MASTER to masterMin, RankDivision.GRANDMASTER to grandmasterMin
        ),
        dailyLoginPoints, dailyLoginXp, competitiveEqualModeDefault
    )
    companion object {
        fun fromDomain(c: EconomyConfig) = EconomyConfigEntity(
            "global_economy", c.commissionPercent, c.winnerPercent, c.brainDuelRounds,
            c.shamCashEnabled, c.realMoneyEnabled, c.seasonNameAr, c.seasonNameEn,
            c.divisionThresholds[RankDivision.BRONZE] ?: 0,
            c.divisionThresholds[RankDivision.SILVER] ?: 1100,
            c.divisionThresholds[RankDivision.GOLD] ?: 1300,
            c.divisionThresholds[RankDivision.PLATINUM] ?: 1500,
            c.divisionThresholds[RankDivision.DIAMOND] ?: 1750,
            c.divisionThresholds[RankDivision.MASTER] ?: 2000,
            c.divisionThresholds[RankDivision.GRANDMASTER] ?: 2300,
            c.dailyLoginPoints, c.dailyLoginXp, c.competitiveEqualModeDefault
        )
    }
}

@Entity(tableName = "chance_history")
data class ChanceHistoryEntity(
    @PrimaryKey val id: String, val gameCode: String, val summaryAr: String,
    val summaryEn: String, val demoPointsWon: Int, val timestamp: Long
) {
    fun toDomain() = ChanceHistoryEntry(id, GameId.fromCode(gameCode), summaryAr, summaryEn, demoPointsWon, timestamp)
    companion object {
        fun fromDomain(c: ChanceHistoryEntry) = ChanceHistoryEntity(c.id, c.gameId.code, c.summaryAr, c.summaryEn, c.demoPointsWon, c.timestamp)
    }
}
