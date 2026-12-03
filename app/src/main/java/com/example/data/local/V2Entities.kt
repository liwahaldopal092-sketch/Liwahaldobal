package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.domain.model.*

@Entity(tableName = "user_sessions")
data class UserSessionEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val token: String,
    val isAdminSession: Boolean,
    val adminRoleName: String,
    val deviceLabel: String,
    val createdAt: Long,
    val expiresAt: Long,
    val revoked: Boolean
) {
    fun toDomain() = UserSession(
        id = id, userId = userId, token = token, isAdminSession = isAdminSession,
        adminRole = AdminRole.entries.firstOrNull { it.name == adminRoleName } ?: AdminRole.NONE,
        deviceLabel = deviceLabel, createdAt = createdAt, expiresAt = expiresAt, revoked = revoked
    )

    companion object {
        fun fromDomain(s: UserSession) = UserSessionEntity(
            s.id, s.userId, s.token, s.isAdminSession, s.adminRole.name,
            s.deviceLabel, s.createdAt, s.expiresAt, s.revoked
        )
    }
}

@Entity(tableName = "bot_profiles")
data class BotProfileEntity(
    @PrimaryKey val id: String,
    val nameAr: String,
    val nameEn: String,
    val avatarTag: String,
    val level: Int,
    val rating: Int,
    val difficultyName: String,
    val preferredGameCode: String,
    val wins: Int,
    val losses: Int,
    val enabled: Boolean
) {
    fun toDomain() = BotProfile(
        id = id, nameAr = nameAr, nameEn = nameEn, avatarTag = avatarTag,
        level = level, rating = rating,
        difficulty = BotDifficulty.entries.firstOrNull { it.name == difficultyName } ?: BotDifficulty.INTERMEDIATE,
        preferredGame = GameId.fromCode(preferredGameCode),
        wins = wins, losses = losses, isBot = true, enabled = enabled
    )

    companion object {
        fun fromDomain(b: BotProfile) = BotProfileEntity(
            b.id, b.nameAr, b.nameEn, b.avatarTag, b.level, b.rating,
            b.difficulty.name, b.preferredGame.code, b.wins, b.losses, b.enabled
        )
    }
}

@Entity(tableName = "referral_config")
data class ReferralConfigEntity(
    @PrimaryKey val id: String = "global_referral",
    val enabled: Boolean,
    val referrerRewardPoints: Int,
    val inviteeWelcomePoints: Int,
    val maxReferralsPerUser: Int,
    val rewardCategoryName: String
) {
    fun toDomain() = ReferralConfig(
        enabled = enabled,
        referrerRewardPoints = referrerRewardPoints,
        inviteeWelcomePoints = inviteeWelcomePoints,
        maxReferralsPerUser = maxReferralsPerUser,
        rewardCategory = PointCategory.entries.firstOrNull { it.name == rewardCategoryName } ?: PointCategory.PROMO
    )

    companion object {
        fun fromDomain(c: ReferralConfig) = ReferralConfigEntity(
            "global_referral", c.enabled, c.referrerRewardPoints, c.inviteeWelcomePoints,
            c.maxReferralsPerUser, c.rewardCategory.name
        )
    }
}

@Entity(tableName = "referral_records")
data class ReferralRecordEntity(
    @PrimaryKey val id: String,
    val referrerUserId: String,
    val referrerUsername: String,
    val referredUserId: String,
    val referredUsername: String,
    val codeUsed: String,
    val referrerReward: Int,
    val inviteeReward: Int,
    val statusName: String,
    val timestamp: Long
) {
    fun toDomain() = ReferralRecord(
        id = id, referrerUserId = referrerUserId, referrerUsername = referrerUsername,
        referredUserId = referredUserId, referredUsername = referredUsername,
        codeUsed = codeUsed, referrerReward = referrerReward, inviteeReward = inviteeReward,
        status = ReferralStatus.entries.firstOrNull { it.name == statusName } ?: ReferralStatus.COMPLETED,
        timestamp = timestamp
    )

    companion object {
        fun fromDomain(r: ReferralRecord) = ReferralRecordEntity(
            r.id, r.referrerUserId, r.referrerUsername, r.referredUserId, r.referredUsername,
            r.codeUsed, r.referrerReward, r.inviteeReward, r.status.name, r.timestamp
        )
    }
}

@Entity(tableName = "cms_sections")
data class CmsSectionEntity(
    @PrimaryKey val id: String,
    val typeName: String,
    val titleAr: String,
    val titleEn: String,
    val subtitleAr: String,
    val subtitleEn: String,
    val iconKey: String,
    val visible: Boolean,
    val sortOrder: Int,
    val mediaAssetId: String,
    val actionRoute: String
) {
    fun toDomain() = CmsSection(
        id = id,
        type = CmsSectionType.entries.firstOrNull { it.name == typeName } ?: CmsSectionType.ANNOUNCEMENT_CARD,
        titleAr = titleAr, titleEn = titleEn, subtitleAr = subtitleAr, subtitleEn = subtitleEn,
        iconKey = iconKey, visible = visible, sortOrder = sortOrder,
        mediaAssetId = mediaAssetId, actionRoute = actionRoute
    )

    companion object {
        fun fromDomain(s: CmsSection) = CmsSectionEntity(
            s.id, s.type.name, s.titleAr, s.titleEn, s.subtitleAr, s.subtitleEn,
            s.iconKey, s.visible, s.sortOrder, s.mediaAssetId, s.actionRoute
        )
    }
}

@Entity(tableName = "media_assets")
data class MediaAssetEntity(
    @PrimaryKey val id: String,
    val titleAr: String,
    val titleEn: String,
    val filePath: String,
    val placementName: String,
    val targetId: String,
    val mimeType: String,
    val sizeBytes: Long,
    val createdAt: Long,
    val remoteUrl: String = "",
    val storagePath: String = ""
) {
    fun toDomain() = MediaAsset(
        id = id, titleAr = titleAr, titleEn = titleEn, filePath = filePath,
        placement = MediaPlacement.entries.firstOrNull { it.name == placementName } ?: MediaPlacement.GENERAL,
        targetId = targetId, mimeType = mimeType, sizeBytes = sizeBytes, createdAt = createdAt,
        remoteUrl = remoteUrl, storagePath = storagePath
    )

    companion object {
        fun fromDomain(m: MediaAsset) = MediaAssetEntity(
            m.id, m.titleAr, m.titleEn, m.filePath, m.placement.name,
            m.targetId, m.mimeType, m.sizeBytes, m.createdAt,
            m.remoteUrl, m.storagePath
        )
    }
}

@Entity(tableName = "luck_configs")
data class LuckActivityConfigEntity(
    @PrimaryKey val gameCode: String,
    val titleAr: String,
    val titleEn: String,
    val enabled: Boolean,
    val entryCostPoints: Int,
    val dailyAttemptLimit: Int,
    val dailyBudgetPoints: Int,
    val dailyBudgetSpent: Int,
    val scheduleStart: String,
    val scheduleEnd: String,
    val rulesAr: String,
    val rulesEn: String
) {
    fun toDomain() = LuckActivityConfig(
        gameId = GameId.fromCode(gameCode), titleAr = titleAr, titleEn = titleEn,
        enabled = enabled, entryCostPoints = entryCostPoints,
        dailyAttemptLimit = dailyAttemptLimit, dailyBudgetPoints = dailyBudgetPoints,
        dailyBudgetSpent = dailyBudgetSpent, scheduleStart = scheduleStart,
        scheduleEnd = scheduleEnd, rulesAr = rulesAr, rulesEn = rulesEn
    )

    companion object {
        fun fromDomain(c: LuckActivityConfig) = LuckActivityConfigEntity(
            c.gameId.code, c.titleAr, c.titleEn, c.enabled, c.entryCostPoints,
            c.dailyAttemptLimit, c.dailyBudgetPoints, c.dailyBudgetSpent,
            c.scheduleStart, c.scheduleEnd, c.rulesAr, c.rulesEn
        )
    }
}

@Entity(tableName = "luck_prize_tiers")
data class LuckPrizeTierEntity(
    @PrimaryKey val id: String,
    val gameCode: String,
    val labelAr: String,
    val labelEn: String,
    val prizePoints: Int,
    val probabilityPercent: Int,
    val totalQuantity: Int,
    val remainingQuantity: Int,
    val isGrandPrize: Boolean,
    val isRare: Boolean,
    val isLimitedTime: Boolean,
    val active: Boolean,
    val colorHex: String
) {
    fun toDomain() = LuckPrizeTier(
        id = id, gameId = GameId.fromCode(gameCode), labelAr = labelAr, labelEn = labelEn,
        prizePoints = prizePoints, probabilityPercent = probabilityPercent,
        totalQuantity = totalQuantity, remainingQuantity = remainingQuantity,
        isGrandPrize = isGrandPrize, isRare = isRare, isLimitedTime = isLimitedTime,
        active = active, colorHex = colorHex
    )

    companion object {
        fun fromDomain(t: LuckPrizeTier) = LuckPrizeTierEntity(
            t.id, t.gameId.code, t.labelAr, t.labelEn, t.prizePoints, t.probabilityPercent,
            t.totalQuantity, t.remainingQuantity, t.isGrandPrize, t.isRare, t.isLimitedTime,
            t.active, t.colorHex
        )
    }
}

@Entity(tableName = "luck_attempts")
data class LuckAttemptRecordEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val username: String,
    val gameCode: String,
    val costPoints: Int,
    val prizeTierId: String,
    val prizeLabelAr: String,
    val prizeLabelEn: String,
    val prizePoints: Int,
    val outcomeDigest: String,
    val balanceBefore: Int,
    val balanceAfter: Int,
    val timestamp: Long
) {
    fun toDomain() = LuckAttemptRecord(
        id = id, userId = userId, username = username, gameId = GameId.fromCode(gameCode),
        costPoints = costPoints, prizeTierId = prizeTierId,
        prizeLabelAr = prizeLabelAr, prizeLabelEn = prizeLabelEn,
        prizePoints = prizePoints, outcomeDigest = outcomeDigest,
        balanceBefore = balanceBefore, balanceAfter = balanceAfter, timestamp = timestamp
    )

    companion object {
        fun fromDomain(r: LuckAttemptRecord) = LuckAttemptRecordEntity(
            r.id, r.userId, r.username, r.gameId.code, r.costPoints, r.prizeTierId,
            r.prizeLabelAr, r.prizeLabelEn, r.prizePoints, r.outcomeDigest,
            r.balanceBefore, r.balanceAfter, r.timestamp
        )
    }
}

@Entity(tableName = "security_events")
data class SecurityEventEntity(
    @PrimaryKey val id: String,
    val actorUserId: String,
    val actorUsername: String,
    val eventType: String,
    val severity: String,
    val detailsAr: String,
    val detailsEn: String,
    val timestamp: Long
) {
    fun toDomain() = SecurityEvent(
        id = id, actorUserId = actorUserId, actorUsername = actorUsername,
        eventType = eventType, severity = severity,
        detailsAr = detailsAr, detailsEn = detailsEn, timestamp = timestamp
    )

    companion object {
        fun fromDomain(e: SecurityEvent) = SecurityEventEntity(
            e.id, e.actorUserId, e.actorUsername, e.eventType, e.severity,
            e.detailsAr, e.detailsEn, e.timestamp
        )
    }
}
