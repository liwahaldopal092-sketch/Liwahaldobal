package com.example.data.local

import android.content.Context
import android.net.Uri
import com.example.domain.model.*
import com.example.domain.repository.*
import com.example.domain.security.AdminPermission
import com.example.domain.security.LuckProbabilityEngine
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.io.File
import java.security.SecureRandom
import java.util.Calendar
import java.util.UUID

class LocalCmsRepository(
    private val context: Context,
    private val db: OneVOneDatabase,
    private val guard: AdminAuthorizationGuard
) : CmsRepository {

    override val cmsSections: Flow<List<CmsSection>> = db.cmsDao().observeSections().map { list ->
        list.map { it.toDomain() }
    }

    override val mediaAssets: Flow<List<MediaAsset>> = db.cmsDao().observeMedia().map { list ->
        list.map { it.toDomain() }
    }

    override suspend fun upsertCmsSection(adminToken: String, section: CmsSection): Result<Unit> = runCatching {
        guard.requirePermission(adminToken, AdminPermission.MANAGE_CMS)
        db.cmsDao().upsertSection(CmsSectionEntity.fromDomain(section))
    }

    override suspend fun deleteCmsSection(adminToken: String, sectionId: String): Result<Unit> = runCatching {
        guard.requirePermission(adminToken, AdminPermission.MANAGE_CMS)
        db.cmsDao().deleteSection(sectionId)
    }

    override suspend fun moveCmsSection(adminToken: String, sectionId: String, deltaOrder: Int): Result<Unit> = runCatching {
        guard.requirePermission(adminToken, AdminPermission.MANAGE_CMS)
        val sections = db.cmsDao().getSectionsOnce().sortedBy { it.sortOrder }.toMutableList()
        val idx = sections.indexOfFirst { it.id == sectionId }
        if (idx < 0) return@runCatching
        val targetIdx = (idx + deltaOrder).coerceIn(0, sections.lastIndex)
        if (targetIdx == idx) return@runCatching
        val item = sections.removeAt(idx)
        sections.add(targetIdx, item)
        sections.forEachIndexed { i, entity ->
            db.cmsDao().upsertSection(entity.copy(sortOrder = i + 1))
        }
    }

    override suspend fun importMediaFromUri(
        adminToken: String?,
        allowPlayerAvatar: Boolean,
        uri: Uri,
        titleAr: String,
        titleEn: String,
        placement: MediaPlacement,
        targetId: String,
        remoteUrl: String,
        storagePath: String
    ): Result<MediaAsset> = runCatching {
        if (!allowPlayerAvatar) {
            guard.requirePermission(adminToken.orEmpty(), AdminPermission.MANAGE_MEDIA)
        } else if (placement != MediaPlacement.AVATAR) {
            guard.requirePermission(adminToken.orEmpty(), AdminPermission.MANAGE_MEDIA)
        }
        val mediaDir = File(context.filesDir, "media").apply { mkdirs() }
        val fileId = "med_${UUID.randomUUID().toString().take(8)}"
        val destFile = File(mediaDir, "$fileId.jpg")
        val mime = context.contentResolver.getType(uri) ?: "image/jpeg"
        require(mime.startsWith("image/", ignoreCase = true)) { "Only image files are supported" }
        context.contentResolver.openInputStream(uri)?.use { input ->
            destFile.outputStream().use { output -> input.copyTo(output) }
        } ?: throw IllegalStateException("Unable to open selected image")
        val maxBytes = if (placement == MediaPlacement.AVATAR) 5L * 1024L * 1024L else 8L * 1024L * 1024L
        require(destFile.length() in 1..maxBytes) { "Image exceeds maximum allowed size (${maxBytes / (1024 * 1024)} MB)" }

        val asset = MediaAsset(
            id = fileId,
            titleAr = titleAr.ifBlank { "صورة مرفوعة" },
            titleEn = titleEn.ifBlank { "Uploaded Media" },
            filePath = destFile.absolutePath,
            placement = placement,
            targetId = targetId,
            mimeType = mime,
            sizeBytes = destFile.length(),
            createdAt = System.currentTimeMillis(),
            remoteUrl = remoteUrl.trim(),
            storagePath = storagePath.trim()
        )
        db.cmsDao().upsertMedia(MediaAssetEntity.fromDomain(asset))
        applyPlacementTarget(asset)
        asset
    }

    override suspend fun registerPrebuiltOrFileMedia(adminToken: String, asset: MediaAsset): Result<MediaAsset> = runCatching {
        guard.requirePermission(adminToken, AdminPermission.MANAGE_MEDIA)
        db.cmsDao().upsertMedia(MediaAssetEntity.fromDomain(asset))
        applyPlacementTarget(asset)
        asset
    }

    override suspend fun updateMediaAssignment(adminToken: String, mediaId: String, placement: MediaPlacement, targetId: String): Result<Unit> = runCatching {
        guard.requirePermission(adminToken, AdminPermission.MANAGE_MEDIA)
        val existing = db.cmsDao().getMediaById(mediaId)?.toDomain() ?: throw IllegalArgumentException("Media not found")
        val updated = existing.copy(placement = placement, targetId = targetId)
        db.cmsDao().upsertMedia(MediaAssetEntity.fromDomain(updated))
        applyPlacementTarget(updated)
    }

    override suspend fun deleteMediaAsset(adminToken: String, mediaId: String): Result<Unit> = runCatching {
        guard.requirePermission(adminToken, AdminPermission.MANAGE_MEDIA)
        val existing = db.cmsDao().getMediaById(mediaId)
        if (existing != null && existing.filePath.startsWith(context.filesDir.absolutePath)) {
            runCatching { File(existing.filePath).delete() }
        }
        db.cmsDao().deleteMedia(mediaId)
    }

    private suspend fun applyPlacementTarget(asset: MediaAsset) {
        when (asset.placement) {
            MediaPlacement.GAME_COVER -> if (asset.targetId.isNotBlank()) {
                db.gameCatalogDao().getByCode(asset.targetId)?.let { g ->
                    db.gameCatalogDao().upsert(g.copy(coverMediaId = asset.id))
                }
            }
            MediaPlacement.HERO_BANNER -> {
                db.cmsDao().getSectionsOnce().firstOrNull { it.typeName == CmsSectionType.HERO_BANNER.name }?.let { sec ->
                    db.cmsDao().upsertSection(sec.copy(mediaAssetId = asset.id))
                }
            }
            MediaPlacement.AVATAR -> if (asset.targetId.isNotBlank()) {
                db.playerDao().getPlayerById(asset.targetId)?.let { p ->
                    db.playerDao().upsert(
                        p.copy(
                            avatarMediaId = asset.id,
                            photoUrl = asset.remoteUrl.ifBlank { p.photoUrl },
                            photoStoragePath = asset.storagePath.ifBlank { p.photoStoragePath }
                        )
                    )
                }
            }
            else -> Unit
        }
    }
}

class LocalLuckRepository(
    private val db: OneVOneDatabase,
    private val walletRepo: WalletRepository,
    private val guard: AdminAuthorizationGuard
) : LuckRepository {

    private val secureRandom = SecureRandom()

    override val luckConfigs: Flow<List<LuckActivityConfig>> = db.luckDao().observeLuckConfigs().map { list ->
        list.map { it.toDomain() }
    }

    override val luckPrizeTiers: Flow<List<LuckPrizeTier>> = db.luckDao().observePrizeTiers().map { list ->
        list.map { it.toDomain() }
    }

    override val luckAttempts: Flow<List<LuckAttemptRecord>> = db.luckDao().observeAttempts().map { list ->
        list.map { it.toDomain() }
    }

    override suspend fun updateLuckConfig(adminToken: String, config: LuckActivityConfig): Result<Unit> = runCatching {
        guard.requirePermission(adminToken, AdminPermission.MANAGE_LUCK)
        db.luckDao().upsertConfig(LuckActivityConfigEntity.fromDomain(config))
    }

    override suspend fun replaceLuckPrizeTiers(adminToken: String, gameId: GameId, tiers: List<LuckPrizeTier>): Result<Unit> = runCatching {
        guard.requirePermission(adminToken, AdminPermission.MANAGE_LUCK)
        LuckProbabilityEngine.validateProbabilities(tiers).getOrThrow()
        db.luckDao().replaceTiersForGame(gameId.code, tiers.map { LuckPrizeTierEntity.fromDomain(it) })
    }

    override suspend fun executeLuckDraw(
        userId: String,
        gameId: GameId,
        summaryPrefixAr: String,
        summaryPrefixEn: String
    ): Result<LuckAttemptRecord> = runCatching {
        val cfg = db.luckDao().getConfigByGameOnce(gameId.code)?.toDomain()
            ?: throw IllegalStateException("Luck activity configuration missing")
        if (!cfg.enabled) throw IllegalStateException("Activity is temporarily suspended by administration")

        val player = db.playerDao().getPlayerById(userId)?.toDomain()
            ?: throw IllegalStateException("Authenticated player required")
        if (player.accountStatus != AccountStatus.ACTIVE || player.isSuspended) {
            throw IllegalStateException("Account suspended")
        }

        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val attemptsToday = db.luckDao().countUserAttemptsSince(userId, gameId.code, cal.timeInMillis)
        if (attemptsToday >= cfg.dailyAttemptLimit) {
            throw IllegalStateException("Daily attempt limit (${cfg.dailyAttemptLimit}) reached")
        }

        val walletBefore = db.walletDao().getWalletByUserIdOnce(userId)?.currentPoints ?: 0
        if (cfg.entryCostPoints > 0) {
            walletRepo.spendPoints(
                txRef = "TX-LK-E-${UUID.randomUUID().toString().take(8)}",
                type = TxType.LUCK_ENTRY_SPEND,
                points = cfg.entryCostPoints,
                descAr = "رسوم محاولة ${cfg.titleAr}",
                descEn = "Attempt entry fee for ${cfg.titleEn}",
                targetUserId = userId
            ).getOrThrow()
        }

        val tiers = db.luckDao().getTiersForGameOnce(gameId.code).map { it.toDomain() }
        val outcome = LuckProbabilityEngine.drawPrize(tiers, "${userId}_${System.nanoTime()}", secureRandom).getOrThrow()
        var prize = outcome.winningTier

        // Enforce daily budget ceiling transparently without altering roll distribution mid-attempt
        val payoutPoints = if (cfg.dailyBudgetPoints in 1..(cfg.dailyBudgetSpent + prize.prizePoints - 1)) {
            (cfg.dailyBudgetPoints - cfg.dailyBudgetSpent).coerceAtLeast(0)
        } else {
            prize.prizePoints
        }

        if (prize.totalQuantity > 0 && prize.remainingQuantity > 0) {
            val updatedTiers = tiers.map {
                if (it.id == prize.id) it.copy(remainingQuantity = (it.remainingQuantity - 1).coerceAtLeast(0)) else it
            }
            db.luckDao().insertAllTiers(updatedTiers.map { LuckPrizeTierEntity.fromDomain(it) })
        }

        if (payoutPoints > 0) {
            walletRepo.recordRewardPayout(
                txRef = "TX-LK-P-${UUID.randomUUID().toString().take(8)}",
                type = TxType.LUCK_PRIZE_PAYOUT,
                points = payoutPoints,
                descAr = "$summaryPrefixAr: ${prize.labelAr}",
                descEn = "$summaryPrefixEn: ${prize.labelEn}",
                category = PointCategory.PROMO,
                targetUserId = userId
            ).getOrThrow()
            db.luckDao().upsertConfig(LuckActivityConfigEntity.fromDomain(cfg.copy(dailyBudgetSpent = cfg.dailyBudgetSpent + payoutPoints)))
        }

        val walletAfter = db.walletDao().getWalletByUserIdOnce(userId)?.currentPoints ?: walletBefore
        val record = LuckAttemptRecord(
            id = "lk_${UUID.randomUUID().toString().take(8)}",
            userId = userId,
            username = player.username,
            gameId = gameId,
            costPoints = cfg.entryCostPoints,
            prizeTierId = prize.id,
            prizeLabelAr = prize.labelAr,
            prizeLabelEn = prize.labelEn,
            prizePoints = payoutPoints,
            outcomeDigest = outcome.verificationDigest,
            balanceBefore = walletBefore,
            balanceAfter = walletAfter,
            timestamp = System.currentTimeMillis()
        )
        db.luckDao().insertAttempt(LuckAttemptRecordEntity.fromDomain(record))
        db.matchDao().insertChanceHistory(
            ChanceHistoryEntity.fromDomain(
                ChanceHistoryEntry(
                    id = record.id,
                    gameId = gameId,
                    summaryAr = "${prize.labelAr} [#${record.outcomeDigest.take(6)}]",
                    summaryEn = "${prize.labelEn} [#${record.outcomeDigest.take(6)}]",
                    demoPointsWon = payoutPoints,
                    timestamp = record.timestamp
                )
            )
        )
        record
    }
}
