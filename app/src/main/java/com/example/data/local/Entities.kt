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
    val favoriteGameCode: String
) {
    fun toDomain() = PlayerAccount(
        id = id,
        username = username,
        displayNameAr = displayNameAr,
        displayNameEn = displayNameEn,
        avatarTag = avatarTag,
        level = level,
        xp = xp,
        eloRating = eloRating,
        wins = wins,
        losses = losses,
        winStreak = winStreak,
        lossStreak = lossStreak,
        isCurrentUser = isCurrentUser,
        isDemoAccount = isDemoAccount,
        isBot = isBot,
        isSuspended = isSuspended,
        adminRole = AdminRole.entries.firstOrNull { it.name == adminRoleName } ?: AdminRole.NONE,
        badges = if (badgesJoined.isBlank()) emptyList() else badgesJoined.split(SEP),
        favoriteGame = GameId.fromCode(favoriteGameCode)
    )

    companion object {
        fun fromDomain(p: PlayerAccount) = PlayerEntity(
            id = p.id,
            username = p.username,
            displayNameAr = p.displayNameAr,
            displayNameEn = p.displayNameEn,
            avatarTag = p.avatarTag,
            level = p.level,
            xp = p.xp,
            eloRating = p.eloRating,
            wins = p.wins,
            losses = p.losses,
            winStreak = p.winStreak,
            lossStreak = p.lossStreak,
            isCurrentUser = p.isCurrentUser,
            isDemoAccount = p.isDemoAccount,
            isBot = p.isBot,
            isSuspended = p.isSuspended,
            adminRoleName = p.adminRole.name,
            badgesJoined = p.badges.joinToString(SEP),
            favoriteGameCode = p.favoriteGame.code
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
    val isChanceDemoOnly: Boolean
) {
    fun toDomain() = GameCatalogItem(
        id = GameId.fromCode(code),
        titleAr = titleAr,
        titleEn = titleEn,
        subtitleAr = subtitleAr,
        subtitleEn = subtitleEn,
        descAr = descAr,
        descEn = descEn,
        category = GameCategory.entries.firstOrNull { it.name == categoryName } ?: GameCategory.SKILL_DUEL,
        enabled = enabled,
        featured = featured,
        supportsPractice = supportsPractice,
        supportsRanked = supportsRanked,
        supportsTournament = supportsTournament,
        supportsRealTime = supportsRealTime,
        supportsTurnBased = supportsTurnBased,
        entryFeeDemo = entryFeeDemo,
        defaultRewardDemo = defaultRewardDemo,
        isChanceDemoOnly = isChanceDemoOnly
    )

    companion object {
        fun fromDomain(g: GameCatalogItem) = GameConfigEntity(
            code = g.id.code,
            titleAr = g.titleAr,
            titleEn = g.titleEn,
            subtitleAr = g.subtitleAr,
            subtitleEn = g.subtitleEn,
            descAr = g.descAr,
            descEn = g.descEn,
            categoryName = g.category.name,
            enabled = g.enabled,
            featured = g.featured,
            supportsPractice = g.supportsPractice,
            supportsRanked = g.supportsRanked,
            supportsTournament = g.supportsTournament,
            supportsRealTime = g.supportsRealTime,
            supportsTurnBased = g.supportsTurnBased,
            entryFeeDemo = g.entryFeeDemo,
            defaultRewardDemo = g.defaultRewardDemo,
            isChanceDemoOnly = g.isChanceDemoOnly
        )
    }
}

@Entity(tableName = "upgrades")
data class UpgradeEntity(
    @PrimaryKey val id: String,
    val gameCode: String,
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
    val available: Boolean,
    val isSkin: Boolean
) {
    fun toDomain() = UpgradeItem(
        id = id,
        gameId = GameId.fromCode(gameCode),
        nameAr = nameAr,
        nameEn = nameEn,
        descAr = descAr,
        descEn = descEn,
        category = category,
        pricePoints = pricePoints,
        requiredLevel = requiredLevel,
        currentLevel = currentLevel,
        maxLevel = maxLevel,
        statLabelAr = statLabelAr,
        statLabelEn = statLabelEn,
        statBonus = statBonus,
        iconKey = iconKey,
        owned = owned,
        equipped = equipped,
        available = available,
        isSkin = isSkin
    )

    companion object {
        fun fromDomain(u: UpgradeItem) = UpgradeEntity(
            id = u.id,
            gameCode = u.gameId.code,
            nameAr = u.nameAr,
            nameEn = u.nameEn,
            descAr = u.descAr,
            descEn = u.descEn,
            category = u.category,
            pricePoints = u.pricePoints,
            requiredLevel = u.requiredLevel,
            currentLevel = u.currentLevel,
            maxLevel = u.maxLevel,
            statLabelAr = u.statLabelAr,
            statLabelEn = u.statLabelEn,
            statBonus = u.statBonus,
            iconKey = u.iconKey,
            owned = u.owned,
            equipped = u.equipped,
            available = u.available,
            isSkin = u.isSkin
        )
    }
}

@Entity(tableName = "brain_questions")
data class BrainQuestionEntity(
    @PrimaryKey val id: String,
    val categoryName: String,
    val difficulty: Int,
    val timeLimitSec: Int,
    val promptAr: String,
    val promptEn: String,
    val optionsArJoined: String,
    val optionsEnJoined: String,
    val correctIndex: Int,
    val explanationAr: String,
    val explanationEn: String,
    val visualHint: String,
    val active: Boolean
) {
    fun toDomain() = BrainQuestion(
        id = id,
        category = BrainCategory.entries.firstOrNull { it.name == categoryName } ?: BrainCategory.LOGIC,
        difficulty = difficulty,
        timeLimitSec = timeLimitSec,
        promptAr = promptAr,
        promptEn = promptEn,
        optionsAr = optionsArJoined.split(SEP),
        optionsEn = optionsEnJoined.split(SEP),
        correctIndex = correctIndex,
        explanationAr = explanationAr,
        explanationEn = explanationEn,
        visualHint = visualHint,
        active = active
    )

    companion object {
        fun fromDomain(q: BrainQuestion) = BrainQuestionEntity(
            id = q.id,
            categoryName = q.category.name,
            difficulty = q.difficulty,
            timeLimitSec = q.timeLimitSec,
            promptAr = q.promptAr,
            promptEn = q.promptEn,
            optionsArJoined = q.optionsAr.joinToString(SEP),
            optionsEnJoined = q.optionsEn.joinToString(SEP),
            correctIndex = q.correctIndex,
            explanationAr = q.explanationAr,
            explanationEn = q.explanationEn,
            visualHint = q.visualHint,
            active = q.active
        )
    }
}

@Entity(tableName = "wallet_state")
data class WalletStateEntity(
    @PrimaryKey val id: String = "primary_wallet",
    val currentPoints: Int,
    val availablePoints: Int,
    val reservedPoints: Int,
    val totalEarned: Int,
    val totalSpent: Int,
    val platformCommissionPool: Int
) {
    fun toDomain() = WalletSnapshot(
        currentPoints = currentPoints,
        availablePoints = availablePoints,
        reservedPoints = reservedPoints,
        totalEarned = totalEarned,
        totalSpent = totalSpent,
        platformCommissionPool = platformCommissionPool
    )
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
    val timestamp: Long
) {
    fun toDomain() = WalletTransaction(
        id = id,
        txRef = txRef,
        type = TxType.entries.firstOrNull { it.name == typeName } ?: TxType.DEMO_PACKAGE_GRANT,
        amount = amount,
        balanceAfter = balanceAfter,
        descriptionAr = descriptionAr,
        descriptionEn = descriptionEn,
        status = TxStatus.entries.firstOrNull { it.name == statusName } ?: TxStatus.COMPLETED,
        paymentMethod = paymentMethod,
        evidenceNote = evidenceNote,
        timestamp = timestamp
    )

    companion object {
        fun fromDomain(t: WalletTransaction) = WalletTxEntity(
            id = t.id,
            txRef = t.txRef,
            typeName = t.type.name,
            amount = t.amount,
            balanceAfter = t.balanceAfter,
            descriptionAr = t.descriptionAr,
            descriptionEn = t.descriptionEn,
            statusName = t.status.name,
            paymentMethod = t.paymentMethod,
            evidenceNote = t.evidenceNote,
            timestamp = t.timestamp
        )
    }
}

@Entity(tableName = "match_records")
data class MatchRecordEntity(
    @PrimaryKey val id: String,
    val txRef: String,
    val gameCode: String,
    val modeName: String,
    val playStyleName: String,
    val opponentName: String,
    val opponentIsBot: Boolean,
    val opponentRating: Int,
    val playerScore: Int,
    val opponentScore: Int,
    val won: Boolean,
    val draw: Boolean,
    val entryFeePerPlayer: Int,
    val totalPool: Int,
    val platformCommission: Int,
    val winnerReward: Int,
    val eloDelta: Int,
    val timestamp: Long
) {
    fun toDomain() = MatchRecord(
        id = id,
        txRef = txRef,
        gameId = GameId.fromCode(gameCode),
        mode = GameMode.entries.firstOrNull { it.name == modeName } ?: GameMode.PRACTICE,
        playStyle = PlayStyle.entries.firstOrNull { it.name == playStyleName } ?: PlayStyle.REAL_TIME,
        opponentName = opponentName,
        opponentIsBot = opponentIsBot,
        opponentRating = opponentRating,
        playerScore = playerScore,
        opponentScore = opponentScore,
        won = won,
        draw = draw,
        entryFeePerPlayer = entryFeePerPlayer,
        totalPool = totalPool,
        platformCommission = platformCommission,
        winnerReward = winnerReward,
        eloDelta = eloDelta,
        timestamp = timestamp
    )

    companion object {
        fun fromDomain(m: MatchRecord) = MatchRecordEntity(
            id = m.id,
            txRef = m.txRef,
            gameCode = m.gameId.code,
            modeName = m.mode.name,
            playStyleName = m.playStyle.name,
            opponentName = m.opponentName,
            opponentIsBot = m.opponentIsBot,
            opponentRating = m.opponentRating,
            playerScore = m.playerScore,
            opponentScore = m.opponentScore,
            won = m.won,
            draw = m.draw,
            entryFeePerPlayer = m.entryFeePerPlayer,
            totalPool = m.totalPool,
            platformCommission = m.platformCommission,
            winnerReward = m.winnerReward,
            eloDelta = m.eloDelta,
            timestamp = m.timestamp
        )
    }
}

@Entity(tableName = "missions")
data class MissionEntity(
    @PrimaryKey val id: String,
    val typeName: String,
    val titleAr: String,
    val titleEn: String,
    val descAr: String,
    val descEn: String,
    val progress: Int,
    val target: Int,
    val rewardPoints: Int,
    val rewardXp: Int,
    val cosmeticReward: String,
    val claimed: Boolean,
    val active: Boolean
) {
    fun toDomain() = MissionItem(
        id = id,
        type = MissionType.entries.firstOrNull { it.name == typeName } ?: MissionType.DAILY,
        titleAr = titleAr,
        titleEn = titleEn,
        descAr = descAr,
        descEn = descEn,
        progress = progress,
        target = target,
        rewardPoints = rewardPoints,
        rewardXp = rewardXp,
        cosmeticReward = cosmeticReward,
        claimed = claimed,
        active = active
    )

    companion object {
        fun fromDomain(m: MissionItem) = MissionEntity(
            id = m.id,
            typeName = m.type.name,
            titleAr = m.titleAr,
            titleEn = m.titleEn,
            descAr = m.descAr,
            descEn = m.descEn,
            progress = m.progress,
            target = m.target,
            rewardPoints = m.rewardPoints,
            rewardXp = m.rewardXp,
            cosmeticReward = m.cosmeticReward,
            claimed = m.claimed,
            active = m.active
        )
    }
}

@Entity(tableName = "tournaments")
data class TournamentEntity(
    @PrimaryKey val id: String,
    val titleAr: String,
    val titleEn: String,
    val gameCode: String,
    val formatName: String,
    val maxPlayers: Int,
    val registeredJoined: String,
    val userRegistered: Boolean,
    val entryFeeDemo: Int,
    val prizePoolDemo: Int,
    val minDivisionName: String,
    val scheduleAr: String,
    val scheduleEn: String,
    val status: String,
    val bracketPairsJoined: String,
    val championName: String
) {
    fun toDomain() = TournamentItem(
        id = id,
        titleAr = titleAr,
        titleEn = titleEn,
        gameId = GameId.fromCode(gameCode),
        format = TournamentFormat.entries.firstOrNull { it.name == formatName } ?: TournamentFormat.SINGLE_ELIMINATION,
        maxPlayers = maxPlayers,
        registeredPlayers = if (registeredJoined.isBlank()) emptyList() else registeredJoined.split(SEP),
        userRegistered = userRegistered,
        entryFeeDemo = entryFeeDemo,
        prizePoolDemo = prizePoolDemo,
        minDivision = RankDivision.entries.firstOrNull { it.name == minDivisionName } ?: RankDivision.BRONZE,
        scheduleAr = scheduleAr,
        scheduleEn = scheduleEn,
        status = status,
        bracketPairs = if (bracketPairsJoined.isBlank()) emptyList() else bracketPairsJoined.split(SEP),
        championName = championName
    )

    companion object {
        fun fromDomain(t: TournamentItem) = TournamentEntity(
            id = t.id,
            titleAr = t.titleAr,
            titleEn = t.titleEn,
            gameCode = t.gameId.code,
            formatName = t.format.name,
            maxPlayers = t.maxPlayers,
            registeredJoined = t.registeredPlayers.joinToString(SEP),
            userRegistered = t.userRegistered,
            entryFeeDemo = t.entryFeeDemo,
            prizePoolDemo = t.prizePoolDemo,
            minDivisionName = t.minDivision.name,
            scheduleAr = t.scheduleAr,
            scheduleEn = t.scheduleEn,
            status = t.status,
            bracketPairsJoined = t.bracketPairs.joinToString(SEP),
            championName = t.championName
        )
    }
}

@Entity(tableName = "promo_banners")
data class PromoBannerEntity(
    @PrimaryKey val id: String,
    val titleAr: String,
    val titleEn: String,
    val subtitleAr: String,
    val subtitleEn: String,
    val ctaAr: String,
    val ctaEn: String,
    val placementName: String,
    val priority: Int,
    val active: Boolean,
    val audience: String,
    val startDate: String,
    val endDate: String
) {
    fun toDomain() = PromoBanner(
        id = id,
        titleAr = titleAr,
        titleEn = titleEn,
        subtitleAr = subtitleAr,
        subtitleEn = subtitleEn,
        ctaAr = ctaAr,
        ctaEn = ctaEn,
        placement = PromoPlacement.entries.firstOrNull { it.name == placementName } ?: PromoPlacement.HOME,
        priority = priority,
        active = active,
        audience = audience,
        startDate = startDate,
        endDate = endDate
    )

    companion object {
        fun fromDomain(b: PromoBanner) = PromoBannerEntity(
            id = b.id,
            titleAr = b.titleAr,
            titleEn = b.titleEn,
            subtitleAr = b.subtitleAr,
            subtitleEn = b.subtitleEn,
            ctaAr = b.ctaAr,
            ctaEn = b.ctaEn,
            placementName = b.placement.name,
            priority = b.priority,
            active = b.active,
            audience = b.audience,
            startDate = b.startDate,
            endDate = b.endDate
        )
    }
}

@Entity(tableName = "point_packages")
data class PointPackageEntity(
    @PrimaryKey val id: String,
    val points: Int,
    val bonusPoints: Int,
    val priceLabelAr: String,
    val priceLabelEn: String,
    val enabled: Boolean
) {
    fun toDomain() = PointPackage(id, points, bonusPoints, priceLabelAr, priceLabelEn, enabled)
    companion object {
        fun fromDomain(p: PointPackage) = PointPackageEntity(p.id, p.points, p.bonusPoints, p.priceLabelAr, p.priceLabelEn, p.enabled)
    }
}

@Entity(tableName = "audit_logs")
data class AuditLogEntity(
    @PrimaryKey val id: String,
    val actorName: String,
    val actorRoleName: String,
    val actionAr: String,
    val actionEn: String,
    val targetId: String,
    val timestamp: Long
) {
    fun toDomain() = AuditLogEntry(
        id = id,
        actorName = actorName,
        actorRole = AdminRole.entries.firstOrNull { it.name == actorRoleName } ?: AdminRole.ADMIN,
        actionAr = actionAr,
        actionEn = actionEn,
        targetId = targetId,
        timestamp = timestamp
    )

    companion object {
        fun fromDomain(a: AuditLogEntry) = AuditLogEntity(
            id = a.id,
            actorName = a.actorName,
            actorRoleName = a.actorRole.name,
            actionAr = a.actionAr,
            actionEn = a.actionEn,
            targetId = a.targetId,
            timestamp = a.timestamp
        )
    }
}

@Entity(tableName = "economy_config")
data class EconomyConfigEntity(
    @PrimaryKey val id: String = "global_economy",
    val commissionPercent: Int,
    val winnerPercent: Int,
    val brainDuelRounds: Int,
    val shamCashEnabled: Boolean,
    val realMoneyEnabled: Boolean,
    val seasonNameAr: String,
    val seasonNameEn: String,
    val bronzeMin: Int,
    val silverMin: Int,
    val goldMin: Int,
    val platinumMin: Int,
    val diamondMin: Int,
    val masterMin: Int,
    val grandmasterMin: Int
) {
    fun toDomain() = EconomyConfig(
        commissionPercent = commissionPercent,
        winnerPercent = winnerPercent,
        brainDuelRounds = brainDuelRounds,
        shamCashEnabled = shamCashEnabled,
        realMoneyEnabled = realMoneyEnabled,
        seasonNameAr = seasonNameAr,
        seasonNameEn = seasonNameEn,
        divisionThresholds = mapOf(
            RankDivision.BRONZE to bronzeMin,
            RankDivision.SILVER to silverMin,
            RankDivision.GOLD to goldMin,
            RankDivision.PLATINUM to platinumMin,
            RankDivision.DIAMOND to diamondMin,
            RankDivision.MASTER to masterMin,
            RankDivision.GRANDMASTER to grandmasterMin
        )
    )

    companion object {
        fun fromDomain(c: EconomyConfig) = EconomyConfigEntity(
            commissionPercent = c.commissionPercent,
            winnerPercent = c.winnerPercent,
            brainDuelRounds = c.brainDuelRounds,
            shamCashEnabled = c.shamCashEnabled,
            realMoneyEnabled = c.realMoneyEnabled,
            seasonNameAr = c.seasonNameAr,
            seasonNameEn = c.seasonNameEn,
            bronzeMin = c.divisionThresholds[RankDivision.BRONZE] ?: 0,
            silverMin = c.divisionThresholds[RankDivision.SILVER] ?: 1100,
            goldMin = c.divisionThresholds[RankDivision.GOLD] ?: 1300,
            platinumMin = c.divisionThresholds[RankDivision.PLATINUM] ?: 1500,
            diamondMin = c.divisionThresholds[RankDivision.DIAMOND] ?: 1750,
            masterMin = c.divisionThresholds[RankDivision.MASTER] ?: 2000,
            grandmasterMin = c.divisionThresholds[RankDivision.GRANDMASTER] ?: 2300
        )
    }
}

@Entity(tableName = "chance_history")
data class ChanceHistoryEntity(
    @PrimaryKey val id: String,
    val gameCode: String,
    val summaryAr: String,
    val summaryEn: String,
    val demoPointsWon: Int,
    val timestamp: Long
) {
    fun toDomain() = ChanceHistoryEntry(id, GameId.fromCode(gameCode), summaryAr, summaryEn, demoPointsWon, timestamp)
    companion object {
        fun fromDomain(c: ChanceHistoryEntry) = ChanceHistoryEntity(c.id, c.gameId.code, c.summaryAr, c.summaryEn, c.demoPointsWon, c.timestamp)
    }
}
