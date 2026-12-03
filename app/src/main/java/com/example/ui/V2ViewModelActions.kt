package com.example.ui

import android.net.Uri
import com.example.AppContainer
import com.example.domain.model.*
import com.example.i18n.AppLanguage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import java.util.UUID

class V2ViewModelActions(
    private val container: AppContainer,
    private val scope: CoroutineScope,
    private val stateProvider: () -> ClubUiState,
    private val statusBanner: MutableStateFlow<String?>,
    private val backupPreview: MutableStateFlow<String?>,
    private val currencyPreviewRows: MutableStateFlow<List<CurrencyMigrationPreviewRow>> = MutableStateFlow(emptyList())
) {
    private fun token(): String = stateProvider().activeAdminSession?.token.orEmpty()
    private fun actorName(): String {
        val st = stateProvider()
        val adminId = st.activeAdminSession?.userId
        return st.allPlayers.firstOrNull { it.id == adminId }?.username
            ?: st.activeAdminRole.titleEn
    }
    private fun actorRole(): AdminRole = stateProvider().activeAdminRole
    private fun isAr(): Boolean = stateProvider().language == AppLanguage.AR

    private fun handleResult(res: Result<*>, okAr: String, okEn: String, targetId: String? = null) {
        res.onSuccess {
            statusBanner.value = if (isAr()) okAr else okEn
            if (targetId != null) {
                scope.launch {
                    container.adminRepository.logAdminAction(
                        actorName = actorName(),
                        actorRole = actorRole(),
                        actionAr = okAr,
                        actionEn = okEn,
                        targetId = targetId
                    )
                }
            }
        }.onFailure { err ->
            statusBanner.value = err.message ?: "Action failed"
        }
    }

    // --- Game Config & Independent Center ---
    fun toggleGame(game: GameCatalogItem) {
        scope.launch {
            val updated = game.copy(enabled = !game.enabled)
            val res = container.gameCatalogRepository.updateGameConfig(token(), updated)
            handleResult(res, "${if (updated.enabled) "تفعيل" else "تعطيل"} ${game.titleAr}", "${if (updated.enabled) "Enabled" else "Disabled"} ${game.titleEn}", game.id.code)
        }
    }

    fun updateDetailedGame(game: GameCatalogItem) {
        scope.launch {
            val res = container.gameCatalogRepository.updateGameConfig(token(), game)
            handleResult(res, "حفظ إعدادات ${game.titleAr}", "Saved settings for ${game.titleEn}", game.id.code)
        }
    }

    fun upsertUpgrade(upgrade: UpgradeItem) {
        scope.launch {
            val res = container.gameCatalogRepository.upsertUpgradeConfig(token(), upgrade)
            handleResult(res, "تحديث عنصر ${upgrade.nameAr}", "Updated item ${upgrade.nameEn}", upgrade.id)
        }
    }

    fun deleteUpgrade(upgradeId: String) {
        scope.launch {
            val res = container.gameCatalogRepository.deleteUpgradeConfig(token(), upgradeId)
            handleResult(res, "حذف عنصر من الترسانة", "Deleted arsenal item", upgradeId)
        }
    }

    fun toggleEqualEquipmentMode(game: GameCatalogItem) {
        scope.launch {
            val updated = game.copy(equalEquipmentMode = !game.equalEquipmentMode)
            val res = container.gameCatalogRepository.updateGameConfig(token(), updated)
            handleResult(
                res,
                if (updated.equalEquipmentMode) "تفعيل وضع المعدات المتكافئة: ${game.titleAr}" else "إلغاء المعدات المتكافئة: ${game.titleAr}",
                if (updated.equalEquipmentMode) "Enabled Equal-Equipment Mode: ${game.titleEn}" else "Disabled Equal-Equipment Mode: ${game.titleEn}",
                game.id.code
            )
        }
    }

    fun upsertBot(bot: BotProfile) {
        scope.launch {
            val res = container.userRepository.upsertBotProfile(token(), bot)
            handleResult(res, "تحديث روبوت ${bot.nameAr}", "Updated bot ${bot.nameEn}", bot.id)
        }
    }

    fun upsertQuestion(question: BrainQuestion) {
        scope.launch {
            val res = container.gameCatalogRepository.upsertQuestion(token(), question)
            handleResult(res, "حفظ سؤال (${question.category.name})", "Saved question (${question.category.name})", question.id)
        }
    }

    fun deleteQuestion(questionId: String) {
        scope.launch {
            val res = container.gameCatalogRepository.deleteQuestion(token(), questionId)
            handleResult(res, "حذف سؤال من البنك", "Deleted question", questionId)
        }
    }

    // --- Luck Engine Management ---
    fun updateLuckConfig(config: LuckActivityConfig) {
        scope.launch {
            val res = container.luckRepository.updateLuckConfig(token(), config)
            handleResult(res, "تحديث إعدادات حظ ${config.titleAr}", "Updated luck config ${config.titleEn}", config.gameId.code)
        }
    }

    fun replaceLuckTiers(gameId: GameId, tiers: List<LuckPrizeTier>, onResult: (Result<Unit>) -> Unit = {}) {
        scope.launch {
            val res = container.luckRepository.replaceLuckPrizeTiers(token(), gameId, tiers)
            handleResult(res, "حفظ جدول الاحتمالات 100% لـ ${gameId.code}", "Saved 100% probability table for ${gameId.code}", gameId.code)
            onResult(res)
        }
    }

    // --- Economy, Packages, Wallet, Referrals, Players ---
    fun saveEconomy(config: EconomyConfig) {
        scope.launch {
            val res = container.adminRepository.updateEconomyConfig(token(), config)
            if (res.isSuccess && isCloudSession()) {
                val remoteRes = container.productionRepository.publishEconomyConfig(config)
                if (remoteRes.isFailure) {
                    statusBanner.value = remoteRes.exceptionOrNull()?.message ?: "Cloud economy sync failed"
                    return@launch
                }
            }
            handleResult(res, "حفظ إعدادات الاقتصاد", "Saved economy configuration", "global_economy")
        }
    }

    fun reviewShamCash(txId: String, approve: Boolean) {
        scope.launch {
            if (isCloudSession()) {
                val permCheck = runCatching {
                    container.adminGuard.requirePermission(
                        token(),
                        com.example.domain.security.AdminPermission.MANAGE_WALLET_ECONOMY
                    )
                }
                if (permCheck.isFailure) {
                    handleResult(permCheck, if (approve) "اعتماد طلب التحقق" else "رفض طلب التحقق", if (approve) "Approved verification" else "Rejected verification", txId)
                    return@launch
                }
                val existing = container.database.walletDao().findById(txId)
                if (existing != null && !existing.userId.startsWith("usr_") && !existing.userId.startsWith("adm_")) {
                    val cloudRes = container.productionRepository.reviewCloudShamCashRequest(
                        targetUid = existing.userId,
                        txId = existing.id,
                        amountPoints = existing.amount,
                        approve = approve
                    )
                    if (cloudRes.isFailure) {
                        statusBanner.value = cloudRes.exceptionOrNull()?.message ?: "Cloud Sham Cash review failed"
                        return@launch
                    }
                }
            }
            val res = container.walletRepository.reviewShamCashTransaction(token(), txId, approve)
            handleResult(res, if (approve) "اعتماد طلب التحقق" else "رفض طلب التحقق", if (approve) "Approved verification" else "Rejected verification", txId)
        }
    }

    fun reviewTestTopUpRequest(requestId: String, approve: Boolean, reviewNote: String = "") {
        scope.launch {
            val permCheck = runCatching {
                container.adminGuard.requirePermission(
                    token(),
                    com.example.domain.security.AdminPermission.MANAGE_WALLET_ECONOMY
                )
            }
            if (permCheck.isFailure) {
                handleResult(
                    permCheck,
                    if (approve) "اعتماد طلب شحن تجريبي" else "رفض طلب شحن تجريبي",
                    if (approve) "Approved TEST top-up request" else "Rejected TEST top-up request",
                    requestId
                )
                return@launch
            }
            if (isCloudSession()) {
                val remoteRes = container.productionRepository.reviewCloudTestTopUpRequest(requestId, approve, reviewNote)
                handleResult(
                    remoteRes,
                    if (approve) "اعتماد طلب الشحن التجريبي (TEST)" else "رفض طلب الشحن التجريبي (TEST)",
                    if (approve) "Approved TEST top-up request" else "Rejected TEST top-up request",
                    requestId
                )
            } else {
                val localRes = container.walletRepository.reviewShamCashTransaction(token(), requestId, approve)
                handleResult(
                    localRes,
                    if (approve) "اعتماد طلب الشحن التجريبي (TEST)" else "رفض طلب الشحن التجريبي (TEST)",
                    if (approve) "Approved TEST top-up request" else "Rejected TEST top-up request",
                    requestId
                )
            }
        }
    }

    fun adjustBalance(playerId: String, category: PointCategory, delta: Int, reason: String) {
        scope.launch {
            if (container.isFirebaseAvailable && !stateProvider().cloudAuthUid.isNullOrBlank()) {
                val permCheck = runCatching {
                    container.adminGuard.requirePermission(
                        token(),
                        com.example.domain.security.AdminPermission.MANAGE_WALLET_ECONOMY
                    )
                }
                if (permCheck.isFailure) {
                    handleResult(permCheck, "تعديل رصيد $delta ل.س", "Adjusted balance by $delta SYP", playerId)
                    return@launch
                }
                val res = container.productionRepository.adminAdjustPlayerWallet(
                    playerId = playerId,
                    category = category,
                    delta = delta,
                    reasonEn = "Admin adjustment (${category.titleEn}): $reason"
                )
                handleResult(res, "تعديل رصيد $delta ل.س", "Adjusted balance by $delta SYP", playerId)
            } else {
                val res = container.walletRepository.adminAdjustBalance(
                    token(), playerId, category, delta,
                    "تعديل إداري (${category.titleAr}): $reason",
                    "Admin adjustment (${category.titleEn}): $reason"
                )
                handleResult(res, "تعديل رصيد $delta ل.س", "Adjusted balance by $delta SYP", playerId)
            }
        }
    }

    fun upsertPackage(pkg: PointPackage) {
        scope.launch {
            val res = container.walletRepository.upsertPackage(token(), pkg)
            handleResult(res, "حفظ باقة ${pkg.titleAr}", "Saved package ${pkg.titleEn}", pkg.id)
        }
    }

    fun deletePackage(pkgId: String) {
        scope.launch {
            val res = container.walletRepository.deletePackage(token(), pkgId)
            handleResult(res, "حذف الباقة", "Deleted package", pkgId)
        }
    }

    private fun isCloudSession(): Boolean =
        container.isFirebaseAvailable && !stateProvider().cloudAuthUid.isNullOrBlank()

    fun setPlayerStatus(player: PlayerAccount, status: AccountStatus) {
        scope.launch {
            if (isCloudSession()) {
                val permCheck = runCatching {
                    val session = container.adminGuard.requirePermission(token(), com.example.domain.security.AdminPermission.MANAGE_USERS)
                    if (player.isPrimarySuperAdmin || player.adminRole == AdminRole.SUPER_ADMIN) {
                        throw SecurityException("Primary Super Admin account is permanently protected from modification")
                    }
                    if (player.adminRole != AdminRole.NONE && session.adminRole != AdminRole.SUPER_ADMIN) {
                        throw SecurityException("Only Primary Super Admin can modify administrator status")
                    }
                }
                if (permCheck.isFailure) {
                    handleResult(permCheck, "تغيير حالة ${player.username} إلى ${status.titleAr}", "Updated ${player.username} status to ${status.name}", player.id)
                    return@launch
                }
                val remoteRes = container.productionRepository.setCloudPlayerAccountStatus(player.id, status)
                if (remoteRes.isFailure) {
                    handleResult(remoteRes, "تغيير حالة ${player.username} إلى ${status.titleAr}", "Updated ${player.username} status to ${status.name}", player.id)
                    return@launch
                }
            }
            val res = container.userRepository.setPlayerAccountStatus(token(), player.id, status)
            handleResult(res, "تغيير حالة ${player.username} إلى ${status.titleAr}", "Updated ${player.username} status to ${status.name}", player.id)
        }
    }

    fun assignRole(player: PlayerAccount, role: AdminRole) {
        scope.launch {
            if (isCloudSession()) {
                val guardCheck = runCatching {
                    container.adminGuard.requirePrimarySuperAdmin(token())
                    if (role == AdminRole.SUPER_ADMIN) {
                        throw SecurityException("Creating or promoting another Super Admin is prohibited")
                    }
                    if (player.isPrimarySuperAdmin) {
                        throw SecurityException("Primary Super Admin account cannot be modified")
                    }
                }
                if (guardCheck.isFailure) {
                    handleResult(guardCheck, "تحديث صلاحية ${player.username} إلى ${role.titleAr}", "Updated ${player.username} role to ${role.titleEn}", player.id)
                    return@launch
                }
                val remoteRes = container.productionRepository.upsertCloudAdminOperator(
                    targetUid = player.id,
                    role = role,
                    permissions = null,
                    active = (player.accountStatus == AccountStatus.ACTIVE && !player.isSuspended)
                )
                if (remoteRes.isFailure) {
                    handleResult(remoteRes, "تحديث صلاحية ${player.username} إلى ${role.titleAr}", "Updated ${player.username} role to ${role.titleEn}", player.id)
                    return@launch
                }
            }
            val res = container.userRepository.assignAdminRole(token(), player.id, role)
            handleResult(res, "تحديث صلاحية ${player.username} إلى ${role.titleAr}", "Updated ${player.username} role to ${role.titleEn}", player.id)
        }
    }

    fun createAdminOperator(
        username: String,
        email: String,
        phone: String,
        password: String,
        role: AdminRole,
        permissions: Set<com.example.domain.security.AdminPermission>,
        onSuccess: () -> Unit = {}
    ) {
        scope.launch {
            val res = container.userRepository.createAdminAccount(token(), username, email, phone, password, role, permissions)
            res.onSuccess {
                statusBanner.value = if (isAr()) "تم إنشاء حساب المشرف: $username" else "Created administrator: $username"
                onSuccess()
            }.onFailure { err ->
                statusBanner.value = err.message ?: "Action failed"
            }
        }
    }

    fun resetOperatorPassword(targetAdminId: String, targetUsername: String, newPassword: String, onSuccess: () -> Unit = {}) {
        scope.launch {
            val res = container.userRepository.resetAdminPassword(token(), targetAdminId, newPassword)
            res.onSuccess {
                statusBanner.value = if (isAr()) "تم تحديث كلمة مرور $targetUsername" else "Password updated for $targetUsername"
                onSuccess()
            }.onFailure { err ->
                statusBanner.value = err.message ?: "Action failed"
            }
        }
    }

    fun changeMasterPassword(currentPassword: String, newPassword: String, onSuccess: () -> Unit = {}) {
        scope.launch {
            val res = container.userRepository.changeMasterAdminPassword(token(), currentPassword, newPassword)
            res.onSuccess {
                statusBanner.value = if (isAr())
                    "تم تحديث كلمة مرور المدير الأعلى بنجاح"
                else
                    "Master Administrator password updated securely"
                onSuccess()
            }.onFailure { err ->
                statusBanner.value = err.message ?: "Action failed"
            }
        }
    }

    fun updateOperatorPermissions(
        targetAdminId: String,
        targetUsername: String,
        role: AdminRole,
        permissions: Set<com.example.domain.security.AdminPermission>,
        onSuccess: () -> Unit = {}
    ) {
        scope.launch {
            if (isCloudSession() && !targetAdminId.startsWith("adm_") && !targetAdminId.startsWith("admin_")) {
                val guardCheck = runCatching {
                    container.adminGuard.requirePrimarySuperAdmin(token())
                    if (role == AdminRole.SUPER_ADMIN) {
                        throw SecurityException("No administrator can be promoted to Super Admin")
                    }
                }
                if (guardCheck.isFailure) {
                    statusBanner.value = guardCheck.exceptionOrNull()?.message ?: "Action failed"
                    return@launch
                }
                val isCurrentlyActive = stateProvider().allPlayers
                    .firstOrNull { it.id == targetAdminId }
                    ?.let { it.accountStatus == AccountStatus.ACTIVE && !it.isSuspended }
                    ?: true
                val remoteRes = container.productionRepository.upsertCloudAdminOperator(
                    targetUid = targetAdminId,
                    role = role,
                    permissions = permissions,
                    active = isCurrentlyActive
                )
                if (remoteRes.isFailure) {
                    statusBanner.value = remoteRes.exceptionOrNull()?.message ?: "Action failed"
                    return@launch
                }
            }
            val res = container.userRepository.updateAdminPermissions(token(), targetAdminId, role, permissions)
            res.onSuccess {
                statusBanner.value = if (isAr()) "تم تحديث صلاحيات $targetUsername" else "Updated permissions for $targetUsername"
                onSuccess()
            }.onFailure { err ->
                statusBanner.value = err.message ?: "Action failed"
            }
        }
    }

    fun toggleOperatorActive(targetAdminId: String, targetUsername: String, active: Boolean) {
        scope.launch {
            if (isCloudSession() && !targetAdminId.startsWith("adm_") && !targetAdminId.startsWith("admin_")) {
                val guardCheck = runCatching { container.adminGuard.requirePrimarySuperAdmin(token()) }
                if (guardCheck.isFailure) {
                    statusBanner.value = guardCheck.exceptionOrNull()?.message ?: "Action failed"
                    return@launch
                }
                val remoteRes = container.productionRepository.setCloudAdminActive(targetAdminId, active)
                if (remoteRes.isFailure) {
                    statusBanner.value = remoteRes.exceptionOrNull()?.message ?: "Action failed"
                    return@launch
                }
            }
            val res = container.userRepository.setAdminAccountActive(token(), targetAdminId, active)
            res.onSuccess {
                statusBanner.value = if (isAr()) {
                    if (active) "تم تفعيل حساب $targetUsername" else "تم تعطيل حساب $targetUsername"
                } else {
                    if (active) "Activated $targetUsername" else "Deactivated $targetUsername"
                }
            }.onFailure { err ->
                statusBanner.value = err.message ?: "Action failed"
            }
        }
    }

    fun deleteAdminOperator(targetAdminId: String, targetUsername: String) {
        scope.launch {
            val isCloudTarget = isCloudSession() && !targetAdminId.startsWith("adm_") && !targetAdminId.startsWith("admin_")
            if (isCloudTarget) {
                val guardCheck = runCatching { container.adminGuard.requirePrimarySuperAdmin(token()) }
                if (guardCheck.isFailure) {
                    statusBanner.value = guardCheck.exceptionOrNull()?.message ?: "Action failed"
                    return@launch
                }
                val remoteRes = container.productionRepository.deleteCloudAdmin(targetAdminId)
                if (remoteRes.isFailure) {
                    statusBanner.value = remoteRes.exceptionOrNull()?.message ?: "Action failed"
                    return@launch
                }
                val localDemote = container.userRepository.assignAdminRole(token(), targetAdminId, AdminRole.NONE)
                localDemote.onSuccess {
                    statusBanner.value = if (isAr()) "تم سحب الصلاحيات الإدارية من $targetUsername" else "Removed administrator role from $targetUsername"
                }.onFailure { err ->
                    statusBanner.value = err.message ?: "Action failed"
                }
            } else {
                val res = container.userRepository.deleteAdminAccount(token(), targetAdminId)
                res.onSuccess {
                    statusBanner.value = if (isAr()) "تم حذف حساب المشرف $targetUsername" else "Deleted administrator $targetUsername"
                }.onFailure { err ->
                    statusBanner.value = err.message ?: "Action failed"
                }
            }
        }
    }

    fun updateReferralConfig(config: ReferralConfig) {
        scope.launch {
            val res = container.referralRepository.updateReferralConfig(token(), config)
            if (res.isSuccess && isCloudSession()) {
                val remoteRes = container.productionRepository.publishReferralConfig(config)
                if (remoteRes.isFailure) {
                    statusBanner.value = remoteRes.exceptionOrNull()?.message ?: "Cloud referral config sync failed"
                    return@launch
                }
            }
            handleResult(res, "تحديث إعدادات نظام الإحالة", "Updated referral configuration", "global_referral")
        }
    }

    // --- CMS, Promos, Media, Missions, Tournaments, Backup ---
    fun upsertPromo(banner: PromoBanner) {
        scope.launch {
            val res = container.adminRepository.upsertPromoBanner(token(), banner)
            handleResult(res, "حفظ الحملة: ${banner.titleAr}", "Saved campaign: ${banner.titleEn}", banner.id)
        }
    }

    fun deletePromo(bannerId: String) {
        scope.launch {
            val res = container.adminRepository.deletePromoBanner(token(), bannerId)
            handleResult(res, "حذف الحملة", "Deleted campaign", bannerId)
        }
    }

    fun upsertCmsSection(section: CmsSection) {
        scope.launch {
            val res = container.cmsRepository.upsertCmsSection(token(), section)
            handleResult(res, "تحديث قسم الواجهة: ${section.titleAr}", "Updated interface section: ${section.titleEn}", section.id)
        }
    }

    fun moveCmsSection(sectionId: String, delta: Int) {
        scope.launch {
            val res = container.cmsRepository.moveCmsSection(token(), sectionId, delta)
            if (res.isFailure) statusBanner.value = res.exceptionOrNull()?.message
        }
    }

    fun deleteCmsSection(sectionId: String) {
        scope.launch {
            val res = container.cmsRepository.deleteCmsSection(token(), sectionId)
            handleResult(res, "حذف قسم الواجهة", "Deleted interface section", sectionId)
        }
    }

    fun importAdminMedia(uri: Uri, titleAr: String, titleEn: String, placement: MediaPlacement, targetId: String) {
        scope.launch {
            if (isCloudSession()) {
                val assetId = "media_${UUID.randomUUID().toString().take(8)}"
                val uploadRes = container.productionRepository.uploadCmsMedia(
                    context = container.appContext,
                    assetId = assetId,
                    uri = uri,
                    placement = placement
                )
                if (uploadRes.isFailure) {
                    statusBanner.value = uploadRes.exceptionOrNull()?.localizedMessage ?: "Cloud media upload failed"
                    return@launch
                }
                val (remoteUrl, storagePath) = uploadRes.getOrThrow()
                val res = container.cmsRepository.importMediaFromUri(
                    adminToken = token(),
                    allowPlayerAvatar = false,
                    uri = uri,
                    titleAr = titleAr,
                    titleEn = titleEn,
                    placement = placement,
                    targetId = targetId,
                    remoteUrl = remoteUrl,
                    storagePath = storagePath
                )
                handleResult(res, "تم رفع الوسائط سحابياً وحفظها بنجاح", "Cloud media uploaded & saved", targetId.ifBlank { assetId })
            } else {
                val res = container.cmsRepository.importMediaFromUri(token(), false, uri, titleAr, titleEn, placement, targetId)
                handleResult(res, "تم رفع وحفظ الصورة بنجاح", "Media uploaded & saved", targetId.ifBlank { "media" })
            }
        }
    }

    fun adminResolveMatchDispute(matchId: String, outcome: String, reason: String) {
        scope.launch {
            if (!isCloudSession()) {
                statusBanner.value = if (isAr()) "تتطلب معالجة النزاعات اتصالاً سحابياً" else "Dispute resolution requires cloud session"
                return@launch
            }
            val res = container.productionRepository.adminResolveMatchDispute(matchId, outcome, reason)
            if (res.isSuccess) {
                statusBanner.value = if (isAr()) "تم حسم النزاع وتحديث السجل المالي" else "Match dispute resolved & ledger updated"
            } else {
                statusBanner.value = res.exceptionOrNull()?.localizedMessage ?: "Dispute resolution failed"
            }
        }
    }

    fun deleteMedia(mediaId: String) {
        scope.launch {
            val res = container.cmsRepository.deleteMediaAsset(token(), mediaId)
            handleResult(res, "حذف الوسائط", "Deleted media asset", mediaId)
        }
    }

    fun upsertTournament(tournament: TournamentItem) {
        scope.launch {
            val res = container.tournamentRepository.upsertTournament(token(), tournament)
            handleResult(res, "حفظ البطولة: ${tournament.titleAr}", "Saved tournament: ${tournament.titleEn}", tournament.id)
        }
    }

    fun publishTournamentWinner(tournamentId: String, winner: String) {
        scope.launch {
            val res = container.tournamentRepository.publishTournamentWinner(token(), tournamentId, winner)
            handleResult(res, "اعتماد الفائز: $winner", "Published winner: $winner", tournamentId)
        }
    }

    fun upsertMission(mission: MissionItem) {
        scope.launch {
            val res = container.rewardsRepository.upsertMission(token(), mission)
            handleResult(res, "تحديث المهمة: ${mission.titleAr}", "Updated mission: ${mission.titleEn}", mission.id)
        }
    }

    fun exportBackup() {
        scope.launch {
            container.adminRepository.exportBackupJson(token())
                .onSuccess { backupPreview.value = it }
                .onFailure { statusBanner.value = it.message }
        }
    }

    // --- V2.0 Dynamic UI, Theme Editor, Navigation Manager, CMS Publishing ---
    fun saveTheme(config: ThemeEditorConfig, isPublish: Boolean) {
        scope.launch {
            val res = container.dynamicUiRepository.saveThemeConfig(token(), config, isPublish)
            handleResult(
                res,
                if (isPublish) "تم نشر المظهر العام بنجاح" else "تم حفظ مسودة المظهر العام",
                if (isPublish) "Global theme published live" else "Global theme draft saved",
                "active_theme"
            )
        }
    }

    fun resetThemeDefaults() {
        scope.launch {
            val res = container.dynamicUiRepository.resetThemeDefaults(token())
            handleResult(res, "تمت استعادة الهوية الافتراضية لـ 1V1 CLUB", "Restored 1V1 CLUB default theme", "active_theme")
        }
    }

    fun upsertNavItem(item: NavItemConfig) {
        scope.launch {
            val res = container.dynamicUiRepository.upsertNavItem(token(), item)
            handleResult(res, "تم تحديث شريط التنقل: ${item.labelAr}", "Updated navigation item: ${item.route}", item.route)
        }
    }

    fun saveCmsDraft(summaryAr: String, summaryEn: String, notes: String) {
        scope.launch {
            val res = container.dynamicUiRepository.saveCmsDraft(token(), summaryAr, summaryEn, notes)
            handleResult(res, "تم حفظ مسودة الواجهة", "Saved CMS draft", "cms_draft")
        }
    }

    fun publishCmsNow(summaryAr: String, summaryEn: String, notes: String) {
        scope.launch {
            val res = container.dynamicUiRepository.publishCmsNow(token(), summaryAr, summaryEn, notes)
            handleResult(res, "تم نشر الواجهة الرئيسية مباشرة", "Published Homepage CMS live", "cms_publish")
        }
    }

    fun scheduleCmsVersion(versionId: String, delayHours: Int) {
        scope.launch {
            val scheduledAt = System.currentTimeMillis() + delayHours.coerceAtLeast(1) * 3_600_000L
            val res = container.dynamicUiRepository.scheduleCmsVersion(token(), versionId, scheduledAt)
            handleResult(res, "تمت جدولة نشر الإصدار خلال $delayHours ساعة", "Scheduled release in ${delayHours}h", versionId)
        }
    }

    fun restoreCmsVersion(versionId: String) {
        scope.launch {
            val res = container.dynamicUiRepository.restoreCmsVersion(token(), versionId)
            handleResult(res, "تمت استعادة ونشر الإصدار السابق", "Restored previous CMS version", versionId)
        }
    }

    fun updatePlatformSettings(settings: PlatformSettings) {
        scope.launch {
            val res = container.dynamicUiRepository.updatePlatformSettings(token(), settings)
            if (res.isSuccess && isCloudSession()) {
                val remoteRes = container.productionRepository.publishPlatformSettings(settings)
                if (remoteRes.isFailure) {
                    statusBanner.value = remoteRes.exceptionOrNull()?.message ?: "Cloud platform settings sync failed"
                    return@launch
                }
            }
            handleResult(res, "تم حفظ إعدادات المنصة العامة", "Updated global platform settings", "global_platform_settings")
        }
    }

    fun adminUpdateDefaultControls(controls: ControlSettings) {
        scope.launch {
            val st = stateProvider()
            val adminId = st.activeAdminSession?.userId
            val operator = st.allPlayers.firstOrNull { it.id == adminId }
            val allowed = token().isNotBlank() && (
                (operator != null && com.example.domain.security.AdminPermission.MANAGE_GAME_DEEP_SETTINGS in com.example.domain.security.AdminPermissionMatrix.effectivePermissions(operator)) ||
                    st.activeAdminRole == AdminRole.SUPER_ADMIN
                )
            if (!allowed) {
                statusBanner.value = if (isAr()) "صلاحية غير كافية لتعديل إعدادات التحكم" else "Insufficient permission to update default controls"
                return@launch
            }
            container.settingsRepository.updateControlSettings(controls)
            handleResult(Result.success(Unit), "تم حفظ إعدادات أزرار التحكم الافتراضية", "Saved default touch control layout", "default_controls")
        }
    }

    fun adminUpdateDefaultGraphics(quality: GraphicsQuality) {
        scope.launch {
            val st = stateProvider()
            val adminId = st.activeAdminSession?.userId
            val operator = st.allPlayers.firstOrNull { it.id == adminId }
            val allowed = token().isNotBlank() && (
                (operator != null && com.example.domain.security.AdminPermission.MANAGE_GAME_DEEP_SETTINGS in com.example.domain.security.AdminPermissionMatrix.effectivePermissions(operator)) ||
                    st.activeAdminRole == AdminRole.SUPER_ADMIN
                )
            if (!allowed) {
                statusBanner.value = if (isAr()) "صلاحية غير كافية لتعديل جودة الرسوميات" else "Insufficient permission to update default graphics"
                return@launch
            }
            container.settingsRepository.setGraphicsQuality(quality)
            handleResult(Result.success(Unit), "تم ضبط جودة الرسوميات الافتراضية (${quality.titleAr})", "Set default 3D graphics quality (${quality.titleEn})", "default_graphics")
        }
    }

    // --- V2.0 Syrian Pound (SYP) Controlled Currency Migration ---
    fun previewCurrencyMigration(conversionRate: Double) {
        scope.launch {
            container.currencyMigrationRepository.previewConversion(conversionRate)
                .onSuccess { rows ->
                    currencyPreviewRows.value = rows
                    statusBanner.value = if (isAr())
                        "تمت معاينة التحويل لـ ${rows.size} حساب بمعامل $conversionRate"
                    else
                        "Previewed conversion for ${rows.size} accounts (rate x$conversionRate)"
                }
                .onFailure { statusBanner.value = it.message }
        }
    }

    fun executeCurrencyMigration(conversionRate: Double, notes: String) {
        scope.launch {
            container.currencyMigrationRepository.executeOneTimeMigration(token(), conversionRate, notes)
                .onSuccess { rec ->
                    currencyPreviewRows.value = emptyList()
                    statusBanner.value = if (isAr())
                        "تم اعتماد ترحيل ${rec.migratedAccountsCount} حساب إلى الليرة السورية"
                    else
                        "Migrated ${rec.migratedAccountsCount} accounts to SYP"
                }
                .onFailure { statusBanner.value = it.message }
        }
    }
}
