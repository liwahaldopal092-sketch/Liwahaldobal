package com.example.data.local

import androidx.room.withTransaction
import com.example.domain.economy.SypCurrencyFormatter
import com.example.domain.model.*
import com.example.domain.repository.CurrencyMigrationRepository
import com.example.domain.repository.DynamicUiRepository
import com.example.domain.security.AdminPermission
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

object DefaultPlatformV2Seed {
    fun defaultNavItems(): List<NavItemConfig> = listOf(
        NavItemConfig("home", "الرئيسية", "HOME", "home", 1, true, "home"),
        NavItemConfig("games", "الألعاب", "GAMES", "esports", 2, true, "games"),
        NavItemConfig("ranked", "التصنيف", "RANKED", "trophy", 3, true, "ranked"),
        NavItemConfig("messages", "الرسائل", "CHAT", "chat", 4, true, "messages"),
        NavItemConfig("wallet", "المحفظة", "WALLET", "wallet", 5, true, "wallet"),
        NavItemConfig("rewards", "المكافآت", "REWARDS", "gift", 6, true, "rewards"),
        NavItemConfig("profile", "الملف", "PROFILE", "person", 7, true, "profile")
    )

    fun serializeSections(sections: List<CmsSection>): String {
        val arr = JSONArray()
        sections.forEach { s ->
            arr.put(
                JSONObject()
                    .put("id", s.id)
                    .put("type", s.type.name)
                    .put("titleAr", s.titleAr)
                    .put("titleEn", s.titleEn)
                    .put("subtitleAr", s.subtitleAr)
                    .put("subtitleEn", s.subtitleEn)
                    .put("iconKey", s.iconKey)
                    .put("visible", s.visible)
                    .put("sortOrder", s.sortOrder)
                    .put("mediaAssetId", s.mediaAssetId)
                    .put("actionRoute", s.actionRoute)
            )
        }
        return arr.toString()
    }

    fun deserializeSections(json: String): List<CmsSection> {
        val arr = JSONArray(json)
        val out = mutableListOf<CmsSection>()
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            val t = CmsSectionType.entries.firstOrNull { it.name == o.optString("type") }
                ?: CmsSectionType.ANNOUNCEMENT_CARD
            out += CmsSection(
                id = o.getString("id"),
                type = t,
                titleAr = o.optString("titleAr"),
                titleEn = o.optString("titleEn"),
                subtitleAr = o.optString("subtitleAr"),
                subtitleEn = o.optString("subtitleEn"),
                iconKey = o.optString("iconKey", "star"),
                visible = o.optBoolean("visible", true),
                sortOrder = o.optInt("sortOrder", i + 1),
                mediaAssetId = o.optString("mediaAssetId", ""),
                actionRoute = o.optString("actionRoute", "")
            )
        }
        return out
    }
}

private suspend fun OneVOneDatabase.insertAudit(
    actorName: String,
    actorRole: AdminRole,
    actionAr: String,
    actionEn: String,
    targetId: String,
    beforeSummary: String = "",
    afterSummary: String = ""
) {
    adminDao().insertAuditLog(
        AuditLogEntity.fromDomain(
            AuditLogEntry(
                id = "audit_${UUID.randomUUID().toString().take(8)}",
                actorName = actorName,
                actorRole = actorRole,
                actionAr = actionAr,
                actionEn = actionEn,
                targetId = targetId,
                beforeSummary = beforeSummary,
                afterSummary = afterSummary,
                timestamp = System.currentTimeMillis()
            )
        )
    )
}

class LocalDynamicUiRepository(
    private val db: OneVOneDatabase,
    private val guard: AdminAuthorizationGuard
) : DynamicUiRepository {

    override val activeTheme: Flow<ThemeEditorConfig> = db.platformV2Dao().observeActiveTheme().map {
        it?.toDomain() ?: ThemeEditorConfig()
    }

    override val navItems: Flow<List<NavItemConfig>> = db.platformV2Dao().observeNavItems().map { list ->
        if (list.isEmpty()) DefaultPlatformV2Seed.defaultNavItems() else list.map { it.toDomain() }
    }

    override val cmsVersions: Flow<List<CmsVersionSnapshot>> = db.platformV2Dao().observeCmsVersions().map { list ->
        list.map { it.toDomain() }
    }

    override val platformSettings: Flow<PlatformSettings> = db.platformV2Dao().observePlatformSettings().map {
        it?.toDomain() ?: PlatformSettings()
    }

    private suspend fun requireCmsActor(adminToken: String): PlayerAccount {
        val session = guard.requirePermission(adminToken, AdminPermission.MANAGE_CMS)
        return db.playerDao().getPlayerById(session.userId)?.toDomain()
            ?: PlayerAccount(
                id = session.userId,
                username = session.userId,
                displayNameAr = session.userId,
                displayNameEn = session.userId,
                avatarTag = "ADM",
                level = 1,
                xp = 0,
                eloRating = 1200,
                wins = 0,
                losses = 0,
                winStreak = 0,
                lossStreak = 0,
                adminRole = session.adminRole
            )
    }

    override suspend fun saveThemeConfig(
        adminToken: String,
        config: ThemeEditorConfig,
        isPublish: Boolean
    ): Result<Unit> = runCatching {
        val actor = requireCmsActor(adminToken)
        val saved = config.copy(
            id = "active_theme",
            cardCornerRadiusDp = config.cardCornerRadiusDp.coerceIn(6, 30),
            spacingScale = config.spacingScale.coerceIn(0.85f, 1.35f),
            fontScale = config.fontScale.coerceIn(0.85f, 1.25f),
            animationSpeedMultiplier = config.animationSpeedMultiplier.coerceIn(0.5f, 1.5f),
            buttonRoundedDp = config.buttonRoundedDp.coerceIn(6, 28),
            isDraft = !isPublish,
            updatedAt = System.currentTimeMillis(),
            updatedBy = actor.username
        )
        db.platformV2Dao().upsertTheme(ThemeConfigEntity.fromDomain(saved))
        db.insertAudit(
            actorName = actor.username,
            actorRole = actor.adminRole,
            actionAr = if (isPublish) "نشر تعديلات الهوية البصرية والمظهر" else "حفظ مسودة المظهر العام",
            actionEn = if (isPublish) "Published Global Theme changes" else "Saved Global Theme draft",
            targetId = "active_theme",
            afterSummary = "primary=${saved.primaryHex}, secondary=${saved.secondaryHex}, radius=${saved.cardCornerRadiusDp}dp"
        )
    }

    override suspend fun resetThemeDefaults(adminToken: String): Result<Unit> =
        saveThemeConfig(adminToken, ThemeEditorConfig(), isPublish = true)

    override suspend fun upsertNavItem(adminToken: String, item: NavItemConfig): Result<Unit> = runCatching {
        val actor = requireCmsActor(adminToken)
        val safeItem = if (item.route == "home" || item.route == "profile") {
            item.copy(enabled = true)
        } else item
        db.platformV2Dao().upsertNavItem(NavItemConfigEntity.fromDomain(safeItem))
        db.insertAudit(
            actorName = actor.username,
            actorRole = actor.adminRole,
            actionAr = "تعديل عنصر شريط التنقل: ${safeItem.labelAr}",
            actionEn = "Updated bottom nav item: ${safeItem.route}",
            targetId = safeItem.route,
            afterSummary = "enabled=${safeItem.enabled}, order=${safeItem.sortOrder}, labelEn=${safeItem.labelEn}"
        )
    }

    override suspend fun saveCmsDraft(
        adminToken: String,
        summaryAr: String,
        summaryEn: String,
        notes: String
    ): Result<CmsVersionSnapshot> = runCatching {
        val actor = requireCmsActor(adminToken)
        val sections = db.cmsDao().getSectionsOnce().map { it.toDomain() }
        val existingVersions = db.platformV2Dao().getCmsVersionsOnce()
        val nextNum = (existingVersions.maxOfOrNull { it.versionNumber } ?: 0) + 1
        val snap = CmsVersionSnapshot(
            id = "cms_ver_${UUID.randomUUID().toString().take(8)}",
            versionNumber = nextNum,
            status = CmsVersionStatus.DRAFT,
            titleSummaryAr = summaryAr.ifBlank { "مسودة واجهة #$nextNum" },
            titleSummaryEn = summaryEn.ifBlank { "Interface Draft #$nextNum" },
            sectionsJson = DefaultPlatformV2Seed.serializeSections(sections),
            actorName = actor.username,
            notes = notes
        )
        db.platformV2Dao().upsertCmsVersion(CmsVersionEntity.fromDomain(snap))
        db.insertAudit(
            actorName = actor.username,
            actorRole = actor.adminRole,
            actionAr = "حفظ مسودة واجهة رقم v$nextNum",
            actionEn = "Saved CMS draft v$nextNum",
            targetId = snap.id
        )
        snap
    }

    override suspend fun publishCmsNow(
        adminToken: String,
        summaryAr: String,
        summaryEn: String,
        notes: String
    ): Result<CmsVersionSnapshot> = runCatching {
        val actor = requireCmsActor(adminToken)
        val sections = db.cmsDao().getSectionsOnce().map { it.toDomain() }
        val existingVersions = db.platformV2Dao().getCmsVersionsOnce()
        existingVersions.filter { it.statusName == CmsVersionStatus.PUBLISHED.name }.forEach { old ->
            db.platformV2Dao().upsertCmsVersion(old.copy(statusName = CmsVersionStatus.ARCHIVED.name))
        }
        val nextNum = (existingVersions.maxOfOrNull { it.versionNumber } ?: 0) + 1
        val now = System.currentTimeMillis()
        val published = CmsVersionSnapshot(
            id = "cms_ver_${UUID.randomUUID().toString().take(8)}",
            versionNumber = nextNum,
            status = CmsVersionStatus.PUBLISHED,
            titleSummaryAr = summaryAr.ifBlank { "إصدار منشور v$nextNum" },
            titleSummaryEn = summaryEn.ifBlank { "Published Release v$nextNum" },
            sectionsJson = DefaultPlatformV2Seed.serializeSections(sections),
            publishedAt = now,
            actorName = actor.username,
            notes = notes
        )
        db.platformV2Dao().upsertCmsVersion(CmsVersionEntity.fromDomain(published))
        db.insertAudit(
            actorName = actor.username,
            actorRole = actor.adminRole,
            actionAr = "نشر الواجهة الرئيسية إصدار v$nextNum",
            actionEn = "Published Homepage CMS v$nextNum live",
            targetId = published.id
        )
        published
    }

    override suspend fun scheduleCmsVersion(
        adminToken: String,
        versionId: String,
        scheduledForMs: Long
    ): Result<Unit> = runCatching {
        val actor = requireCmsActor(adminToken)
        val ver = db.platformV2Dao().getCmsVersionById(versionId) ?: throw IllegalArgumentException("Version not found")
        db.platformV2Dao().upsertCmsVersion(
            ver.copy(statusName = CmsVersionStatus.SCHEDULED.name, scheduledFor = scheduledForMs)
        )
        db.insertAudit(
            actorName = actor.username,
            actorRole = actor.adminRole,
            actionAr = "جدولة نشر الإصدار v${ver.versionNumber}",
            actionEn = "Scheduled CMS release v${ver.versionNumber}",
            targetId = ver.id
        )
    }

    override suspend fun restoreCmsVersion(adminToken: String, versionId: String): Result<Unit> = runCatching {
        val actor = requireCmsActor(adminToken)
        val target = db.platformV2Dao().getCmsVersionById(versionId) ?: throw IllegalArgumentException("Version not found")
        val restoredSections = DefaultPlatformV2Seed.deserializeSections(target.sectionsJson)
        val existingVersions = db.platformV2Dao().getCmsVersionsOnce()
        db.withTransaction {
            val currentIds = db.cmsDao().getSectionsOnce().map { it.id }
            currentIds.forEach { db.cmsDao().deleteSection(it) }
            db.cmsDao().insertAllSections(restoredSections.map { CmsSectionEntity.fromDomain(it) })
            existingVersions.filter { it.statusName == CmsVersionStatus.PUBLISHED.name }.forEach { old ->
                db.platformV2Dao().upsertCmsVersion(old.copy(statusName = CmsVersionStatus.ARCHIVED.name))
            }
            db.platformV2Dao().upsertCmsVersion(
                target.copy(statusName = CmsVersionStatus.PUBLISHED.name, publishedAt = System.currentTimeMillis())
            )
        }
        db.insertAudit(
            actorName = actor.username,
            actorRole = actor.adminRole,
            actionAr = "استعادة ونشر إصدار الواجهة v${target.versionNumber}",
            actionEn = "Restored & published CMS version v${target.versionNumber}",
            targetId = target.id
        )
    }

    override suspend fun updatePlatformSettings(adminToken: String, settings: PlatformSettings): Result<Unit> = runCatching {
        val (_, actor) = guard.requirePrimarySuperAdmin(adminToken)
        val existing = db.platformV2Dao().getPlatformSettingsOnce()?.toDomain() ?: PlatformSettings()
        val safeSettings = settings.copy(
            id = "global_platform_settings",
            currencyCode = "SYP",
            currencySymbolAr = "ل.س",
            currencyMigrated = existing.currencyMigrated,
            lastMigrationRate = existing.lastMigrationRate,
            updatedAt = System.currentTimeMillis()
        )
        db.platformV2Dao().upsertPlatformSettings(PlatformSettingsEntity.fromDomain(safeSettings))
        db.insertAudit(
            actorName = actor.username,
            actorRole = actor.adminRole,
            actionAr = "تحديث إعدادات المنصة العامة",
            actionEn = "Updated Global Platform Settings",
            targetId = "global_platform_settings",
            afterSummary = "maintenance=${safeSettings.maintenanceMode}, reg=${safeSettings.allowRegistrations}, realMoney=${safeSettings.realMoneyEnabled}"
        )
    }
}

class LocalCurrencyMigrationRepository(
    private val db: OneVOneDatabase,
    private val guard: AdminAuthorizationGuard
) : CurrencyMigrationRepository {

    override val migrationRecords: Flow<List<CurrencyMigrationRecord>> =
        db.platformV2Dao().observeMigrationRecords().map { list -> list.map { it.toDomain() } }

    override suspend fun previewConversion(conversionRate: Double): Result<List<CurrencyMigrationPreviewRow>> = runCatching {
        require(conversionRate in 0.01..100_000.0) { "Conversion rate must be between 0.01 and 100,000 SYP per Point" }
        val playersById = db.playerDao().getAllOnce().associateBy { it.id }
        db.walletDao().getAllWalletsOnce().map { w ->
            val uname = playersById[w.userId]?.username ?: w.userId
            val projPurchased = SypCurrencyFormatter.convertLegacyPointsToSyp(w.purchasedPoints, conversionRate)
            val projPromo = SypCurrencyFormatter.convertLegacyPointsToSyp(w.promoPoints, conversionRate)
            val projComp = SypCurrencyFormatter.convertLegacyPointsToSyp(w.competitionPoints, conversionRate)
            val projTotal = SypCurrencyFormatter.convertLegacyPointsToSyp(w.currentPoints, conversionRate)
            CurrencyMigrationPreviewRow(
                userId = w.userId,
                username = uname,
                legacyTotalPoints = w.currentPoints,
                legacyPurchased = w.purchasedPoints,
                legacyPromo = w.promoPoints,
                legacyCompetition = w.competitionPoints,
                projectedSypTotal = projTotal,
                projectedSypPurchased = projPurchased,
                projectedSypPromo = projPromo,
                projectedSypCompetition = projComp
            )
        }
    }

    override suspend fun executeOneTimeMigration(
        adminToken: String,
        conversionRate: Double,
        notes: String
    ): Result<CurrencyMigrationRecord> = runCatching {
        val (_, actor) = guard.requirePrimarySuperAdmin(adminToken)
        require(conversionRate in 0.01..100_000.0) { "Invalid conversion rate" }
        val existingMigrations = db.platformV2Dao().getMigrationRecordsOnce()
        if (existingMigrations.isNotEmpty()) {
            guard.logSecurityCritical(
                actorId = actor.id,
                actorName = actor.username,
                type = "DUPLICATE_CURRENCY_MIGRATION_BLOCKED",
                ar = "محاولة تكرار ترحيل الأرصدة القديمة إلى الليرة السورية بعد تنفيذه سابقاً.",
                en = "Blocked duplicate currency migration attempt; previous migration record is locked."
            )
            throw IllegalStateException("Currency migration was already executed (${existingMigrations.first().id}). Duplicate conversion is blocked to protect account integrity.")
        }

        val wallets = db.walletDao().getAllWalletsOnce()
        val playersById = db.playerDao().getAllOnce().associateBy { it.id }
        val snapshotArr = JSONArray()
        var sumLegacy = 0
        var sumConverted = 0
        val now = System.currentTimeMillis()

        val record = db.withTransaction {
            wallets.forEach { w ->
                val legacyBefore = w.currentPoints
                val newTotal = SypCurrencyFormatter.convertLegacyPointsToSyp(legacyBefore, conversionRate)
                val newPurchased = SypCurrencyFormatter.convertLegacyPointsToSyp(w.purchasedPoints, conversionRate)
                val newPromo = SypCurrencyFormatter.convertLegacyPointsToSyp(w.promoPoints, conversionRate)
                val newComp = SypCurrencyFormatter.convertLegacyPointsToSyp(w.competitionPoints, conversionRate)
                val newReserved = SypCurrencyFormatter.convertLegacyPointsToSyp(w.reservedPoints, conversionRate)

                sumLegacy += legacyBefore
                sumConverted += newTotal

                snapshotArr.put(
                    JSONObject()
                        .put("userId", w.userId)
                        .put("username", playersById[w.userId]?.username ?: w.userId)
                        .put("legacyPoints", legacyBefore)
                        .put("convertedSyp", newTotal)
                        .put("rate", conversionRate)
                )

                db.walletDao().upsertWallet(
                    w.copy(
                        currentPoints = newTotal,
                        availablePoints = (newTotal - newReserved).coerceAtLeast(0),
                        reservedPoints = newReserved,
                        purchasedPoints = newPurchased,
                        promoPoints = newPromo,
                        competitionPoints = newComp,
                        totalEarned = SypCurrencyFormatter.convertLegacyPointsToSyp(w.totalEarned, conversionRate),
                        totalSpent = SypCurrencyFormatter.convertLegacyPointsToSyp(w.totalSpent, conversionRate)
                    )
                )

                val txRef = "MIG-SYP-${w.userId.take(8).uppercase()}-$now"
                db.walletDao().insertTx(
                    WalletTxEntity(
                        id = "tx_mig_${UUID.randomUUID().toString().take(8)}",
                        txRef = txRef,
                        typeName = TxType.ADMIN_ADJUSTMENT.name,
                        amount = newTotal - legacyBefore,
                        balanceAfter = newTotal,
                        descriptionAr = "اعتماد ترحيل الرصيد من النقاط إلى الليرة السورية (معامل $conversionRate | أصل قديم: $legacyBefore)",
                        descriptionEn = "Approved balance migration from legacy Points to SYP (rate x$conversionRate | archived legacy: $legacyBefore pts)",
                        statusName = TxStatus.COMPLETED.name,
                        paymentMethod = "SUPER_ADMIN_MIGRATION",
                        evidenceNote = "Super Admin: ${actor.username}",
                        timestamp = now,
                        userId = w.userId,
                        pointCategoryName = PointCategory.COMPETITION.name,
                        balanceBefore = legacyBefore,
                        feeAmount = 0,
                        metadata = "migrationRate=$conversionRate,legacy=$legacyBefore,syp=$newTotal"
                    )
                )
            }

            val rec = CurrencyMigrationRecord(
                id = "mig_${UUID.randomUUID().toString().take(8)}",
                conversionRate = conversionRate,
                migratedAccountsCount = wallets.size,
                totalLegacyPoints = sumLegacy,
                totalConvertedSyp = sumConverted,
                snapshotJson = snapshotArr.toString(),
                actorUserId = actor.id,
                actorUsername = actor.username,
                notes = notes.ifBlank { "Controlled legacy Points -> SYP conversion" },
                executedAt = now
            )
            db.platformV2Dao().insertMigrationRecord(CurrencyMigrationEntity.fromDomain(rec))

            val curSettings = db.platformV2Dao().getPlatformSettingsOnce()?.toDomain() ?: PlatformSettings()
            db.platformV2Dao().upsertPlatformSettings(
                PlatformSettingsEntity.fromDomain(
                    curSettings.copy(currencyMigrated = true, lastMigrationRate = conversionRate, updatedAt = now)
                )
            )
            rec
        }

        db.insertAudit(
            actorName = actor.username,
            actorRole = actor.adminRole,
            actionAr = "تنفيذ ترحيل الأرصدة إلى الليرة السورية (x$conversionRate لـ ${record.migratedAccountsCount} حساب)",
            actionEn = "Executed legacy Points -> SYP migration (x$conversionRate for ${record.migratedAccountsCount} accounts)",
            targetId = record.id,
            beforeSummary = "legacyTotal=$sumLegacy pts",
            afterSummary = "sypTotal=$sumConverted SYP"
        )
        record
    }
}
