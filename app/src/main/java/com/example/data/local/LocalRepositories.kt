package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.model.*
import com.example.domain.repository.*
import com.example.domain.security.AdminPermission
import com.example.i18n.AppLanguage
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import java.util.UUID

private val Context.dataStore by preferencesDataStore(name = "onevone_club_prefs")

class LocalDatabaseInitializer(
    private val db: OneVOneDatabase,
    private val revokeStaleAdminSessions: Boolean = false
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val seededDeferred = CompletableDeferred<Unit>()

    fun seedIfNeeded() {
        scope.launch {
            try {
                if (revokeStaleAdminSessions) {
                    db.sessionDao().revokeAllAdminSessions()
                }
                if (db.playerDao().getAllOnce().isEmpty()) {
                    db.playerDao().insertAll(SeedData.initialPlayers().map { PlayerEntity.fromDomain(it) })
                    db.botDao().insertAll(SeedData.aiBots.map { BotProfileEntity.fromDomain(it) })
                    db.gameCatalogDao().insertAll(SeedData.initialGames().map { GameConfigEntity.fromDomain(it) })
                    db.upgradeDao().insertAll(SeedData.initialUpgrades().map { UpgradeEntity.fromDomain(it) })
                    db.brainQuestionDao().insertAll(SeedData.initialBrainQuestions().map { BrainQuestionEntity.fromDomain(it) })
                    db.walletDao().upsertWallet(SeedData.initialWallet())
                    db.walletDao().insertAllTx(SeedData.initialTransactions().map { WalletTxEntity.fromDomain(it) })
                    db.walletDao().insertAllPackages(SeedData.initialPackages().map { PointPackageEntity.fromDomain(it) })
                    db.matchDao().insertAllMatches(SeedData.initialMatches().map { MatchRecordEntity.fromDomain(it) })
                    db.missionDao().insertAll(SeedData.initialMissions().map { MissionEntity.fromDomain(it) })
                    db.tournamentDao().insertAll(SeedData.initialTournaments().map { TournamentEntity.fromDomain(it) })
                    db.adminDao().insertAllPromos(SeedData.initialPromos().map { PromoBannerEntity.fromDomain(it) })
                    db.adminDao().upsertEconomyConfig(EconomyConfigEntity.fromDomain(EconomyConfig()))
                    // V2 Seed Tables
                    db.referralDao().upsertConfig(ReferralConfigEntity.fromDomain(SeedDataV2.initialReferralConfig()))
                    SeedDataV2.initialReferralRecords().forEach { db.referralDao().insertRecord(ReferralRecordEntity.fromDomain(it)) }
                    db.cmsDao().insertAllSections(SeedDataV2.initialCmsSections().map { CmsSectionEntity.fromDomain(it) })
                    db.luckDao().insertAllConfigs(SeedDataV2.initialLuckConfigs().map { LuckActivityConfigEntity.fromDomain(it) })
                    db.luckDao().insertAllTiers(SeedDataV2.initialLuckPrizeTiers().map { LuckPrizeTierEntity.fromDomain(it) })
                    db.adminDao().insertAuditLog(
                        AuditLogEntity.fromDomain(
                            AuditLogEntry(
                                id = "audit_init_v2",
                                actorName = "System",
                                actorRole = AdminRole.SUPER_ADMIN,
                                actionAr = "تهيئة قاعدة بيانات V2 مع الحماية الكاملة واقتصاد الفئات",
                                actionEn = "Initialized V2 database with RBAC guard, referral & categorized wallet",
                                targetId = "system",
                                timestamp = System.currentTimeMillis()
                            )
                        )
                    )
                } else {
                    val superAdmin = db.playerDao().getPlayerById("admin_super")
                    if (superAdmin != null && !superAdmin.isPrimarySuperAdmin) {
                        db.playerDao().upsert(superAdmin.copy(isPrimarySuperAdmin = true, adminRoleName = AdminRole.SUPER_ADMIN.name))
                    }
                }
                ensureNewV2UpgradeSeedsIfMissing()
                seedMessagingIfMissing()
            } finally {
                seededDeferred.complete(Unit)
            }
        }
    }

    private suspend fun ensureNewV2UpgradeSeedsIfMissing() {
        val existingGameCodes = db.gameCatalogDao().getAllOnce().map { it.code }.toSet()
        val missingGames = SeedData.initialGames().filter { it.id.code !in existingGameCodes }
        if (missingGames.isNotEmpty()) {
            db.gameCatalogDao().insertAll(missingGames.map { GameConfigEntity.fromDomain(it) })
        }

        val existingBotIds = db.botDao().getAllOnce().map { it.id }.toSet()
        val missingBots = SeedData.aiBots.filter { it.id !in existingBotIds }
        if (missingBots.isNotEmpty()) {
            db.botDao().insertAll(missingBots.map { BotProfileEntity.fromDomain(it) })
        }

        val existingUpgradeIds = db.upgradeDao().getAllOnce().map { it.id }.toSet()
        val missingUpgrades = SeedData.initialUpgrades().filter { it.id !in existingUpgradeIds }
        if (missingUpgrades.isNotEmpty()) {
            db.upgradeDao().insertAll(missingUpgrades.map { UpgradeEntity.fromDomain(it) })
        }

        if (db.platformV2Dao().getThemeByIdOnce("active_theme") == null) {
            db.platformV2Dao().upsertTheme(ThemeConfigEntity.fromDomain(ThemeEditorConfig()))
        }
        if (db.platformV2Dao().getNavItemsOnce().isEmpty()) {
            db.platformV2Dao().insertNavItems(DefaultPlatformV2Seed.defaultNavItems().map { NavItemConfigEntity.fromDomain(it) })
        }
        if (db.platformV2Dao().getCmsVersionsOnce().isEmpty()) {
            val sections = db.cmsDao().getSectionsOnce().map { it.toDomain() }
            db.platformV2Dao().upsertCmsVersion(
                CmsVersionEntity.fromDomain(
                    CmsVersionSnapshot(
                        id = "cms_ver_v1_initial",
                        versionNumber = 1,
                        status = CmsVersionStatus.PUBLISHED,
                        titleSummaryAr = "الإصدار الأساسي المنشور v1",
                        titleSummaryEn = "Initial Published Layout v1",
                        sectionsJson = DefaultPlatformV2Seed.serializeSections(sections),
                        publishedAt = System.currentTimeMillis(),
                        actorName = "System",
                        notes = "Default 1V1 CLUB Home Layout"
                    )
                )
            )
        }
        if (db.platformV2Dao().getPlatformSettingsOnce() == null) {
            db.platformV2Dao().upsertPlatformSettings(PlatformSettingsEntity.fromDomain(PlatformSettings()))
        }
        if (db.gameStatsDao().countAll() == 0) {
            val currentUserId = db.playerDao().getCurrentUserOnce()?.id ?: "player_current"
            val initialMatches = SeedData.initialMatches()
            val aggregated = initialMatches.groupBy { it.gameId }.map { (gameId, matches) ->
                var wins = 0
                var losses = 0
                var draws = 0
                var high = 0
                var totalScore = 0L
                var totalPoints = 0
                var curStreak = 0
                var bestStreak = 0
                var lastTs = 0L
                matches.sortedBy { it.timestamp }.forEach { m ->
                    if (m.won) {
                        wins++
                        curStreak++
                        if (curStreak > bestStreak) bestStreak = curStreak
                    } else if (m.draw) {
                        draws++
                        curStreak = 0
                    } else {
                        losses++
                        curStreak = 0
                    }
                    if (m.playerScore > high) high = m.playerScore
                    totalScore += m.playerScore
                    totalPoints += m.winnerReward
                    if (m.timestamp > lastTs) lastTs = m.timestamp
                }
                GameStatsEntity(
                    id = GameStatsEntity.keyFor(currentUserId, gameId),
                    userId = currentUserId,
                    gameCode = gameId.code,
                    matchesPlayed = matches.size,
                    wins = wins,
                    losses = losses,
                    draws = draws,
                    highScore = high,
                    totalScore = totalScore,
                    totalPointsEarned = totalPoints,
                    currentWinStreak = curStreak,
                    bestWinStreak = bestStreak,
                    lastPlayedAt = lastTs
                )
            }
            if (aggregated.isNotEmpty()) {
                db.gameStatsDao().insertAll(aggregated)
            }
        }
    }

    private suspend fun seedMessagingIfMissing() {
        val now = System.currentTimeMillis()
        if (db.messagingDao().getChatPolicyOnce() == null) {
            db.messagingDao().upsertChatPolicy(ChatPolicyConfigEntity.fromDomain(ChatPolicyConfig()))
        }
        if (db.playerDao().getPlayerById(OFFICIAL_SUPPORT_USER_ID) == null) {
            db.playerDao().upsert(PlayerEntity.fromDomain(SeedData.officialSupportPlayer()))
        }
        val players = db.playerDao().getAllOnce().map { it.toDomain() }
        val existingProfiles = players.mapNotNull { player ->
            if (db.messagingDao().getChatProfile(player.id) == null) {
                UserChatProfileEntity.fromDomain(
                    UserChatProfile(
                        userId = player.id,
                        isOnline = player.isCurrentUser || player.id in setOf(OFFICIAL_SUPPORT_USER_ID, "demo_1", "demo_2", "demo_4"),
                        lastSeenAt = now
                    )
                )
            } else null
        }
        if (existingProfiles.isNotEmpty()) {
            db.messagingDao().insertChatProfiles(existingProfiles)
        }
        // Ensure verified official support conversation for all active non-admin players
        players.filter { !it.isBot && it.adminRole == AdminRole.NONE && it.id != OFFICIAL_SUPPORT_USER_ID }
            .forEach { player ->
                val supportConvId = ChatSecurityEngine.supportConversationId(player.id)
                if (db.messagingDao().getConversationById(supportConvId) == null) {
                    db.messagingDao().upsertConversation(
                        ConversationEntity.fromDomain(
                            Conversation(
                                id = supportConvId,
                                type = ConversationType.OFFICIAL_SUPPORT,
                                participantA = player.id,
                                participantB = OFFICIAL_SUPPORT_USER_ID,
                                titleAr = OFFICIAL_SUPPORT_DISPLAY_NAME,
                                titleEn = OFFICIAL_SUPPORT_DISPLAY_NAME,
                                lastMessagePreview = "مرحباً بك في 1V1 CLUB SUPPORT الرسمي!",
                                lastMessageType = MessageType.OFFICIAL_BROADCAST,
                                lastMessageAt = now - 600_000L,
                                lastSenderId = OFFICIAL_SUPPORT_USER_ID,
                                unreadCountForA = 1,
                                unreadCountForB = 0,
                                pinnedByA = true,
                                isOfficialVerified = true
                            )
                        )
                    )
                    db.messagingDao().upsertMessage(
                        ChatMessageEntity.fromDomain(
                            ChatMessage(
                                id = "msg_sup_welcome_${player.id}",
                                conversationId = supportConvId,
                                senderId = OFFICIAL_SUPPORT_USER_ID,
                                senderUsername = OFFICIAL_SUPPORT_DISPLAY_NAME,
                                type = MessageType.OFFICIAL_BROADCAST,
                                bodyText = "مرحباً ${player.username} في قناة 1V1 CLUB SUPPORT الرسمية الموثقة! سنرسل هنا تحديثات البطولات، العروض الخاصة، ورسائل الدعم الفني. | Welcome ${player.username} to verified 1V1 CLUB SUPPORT! Receive official alerts, promos, and direct support here.",
                                deliveryStatus = MessageDeliveryStatus.DELIVERED,
                                createdAt = now - 600_000L
                            )
                        )
                    )
                }
            }

        // Seed realistic conversations and friendships for default player_current if none exist
        if (db.messagingDao().getAllConversationsOnce().none { it.typeName == ConversationType.DIRECT.name }) {
            val linaConvId = ChatSecurityEngine.directConversationId("player_current", "demo_2")
            db.messagingDao().upsertConversation(
                ConversationEntity.fromDomain(
                    Conversation(
                        id = linaConvId,
                        type = ConversationType.DIRECT,
                        participantA = "demo_2",
                        participantB = "player_current",
                        lastMessagePreview = "جاهز لجولة قتال الساحة الآن؟ ⚔️",
                        lastMessageType = MessageType.TEXT,
                        lastMessageAt = now - 180_000L,
                        lastSenderId = "demo_2",
                        unreadCountForA = 0,
                        unreadCountForB = 1
                    )
                )
            )
            db.messagingDao().insertMessages(
                listOf(
                    ChatMessageEntity.fromDomain(
                        ChatMessage(
                            id = "msg_seed_1",
                            conversationId = linaConvId,
                            senderId = "player_current",
                            senderUsername = "KareemX",
                            type = MessageType.TEXT,
                            bodyText = "أهلاً لينا! أداء رائع في مبارزة العقول اليوم 👏",
                            deliveryStatus = MessageDeliveryStatus.READ,
                            createdAt = now - 420_000L
                        )
                    ),
                    ChatMessageEntity.fromDomain(
                        ChatMessage(
                            id = "msg_seed_2",
                            conversationId = linaConvId,
                            senderId = "demo_2",
                            senderUsername = "LinaPulse",
                            type = MessageType.TEXT,
                            bodyText = "جاهز لجولة قتال الساحة الآن؟ ⚔️",
                            reactions = mapOf("player_current" to "🔥"),
                            deliveryStatus = MessageDeliveryStatus.DELIVERED,
                            createdAt = now - 180_000L
                        )
                    )
                )
            )
            val omarConvId = ChatSecurityEngine.directConversationId("player_current", "demo_3")
            db.messagingDao().upsertConversation(
                ConversationEntity.fromDomain(
                    Conversation(
                        id = omarConvId,
                        type = ConversationType.DIRECT,
                        participantA = "demo_3",
                        participantB = "player_current",
                        lastMessagePreview = "⚔️ 1v1 Challenge: TANK_BATTLE",
                        lastMessageType = MessageType.CHALLENGE_INVITE,
                        lastMessageAt = now - 900_000L,
                        lastSenderId = "demo_3",
                        unreadCountForA = 0,
                        unreadCountForB = 0
                    )
                )
            )
            db.messagingDao().upsertMessage(
                ChatMessageEntity.fromDomain(
                    ChatMessage(
                        id = "msg_seed_3",
                        conversationId = omarConvId,
                        senderId = "demo_3",
                        senderUsername = "OmarTank",
                        type = MessageType.CHALLENGE_INVITE,
                        bodyText = "تحدي دبابات على خريطة الصحراء! انضم الآن",
                        gameId = GameId.TANK_BATTLE,
                        roomCode = "TNK-404",
                        deliveryStatus = MessageDeliveryStatus.READ,
                        createdAt = now - 900_000L
                    )
                )
            )
            // Seed friendships (KareemX <-> LinaPulse ACCEPTED, ZaidOrbit -> KareemX PENDING)
            db.messagingDao().upsertFriendship(
                FriendshipEntity.fromDomain(
                    FriendshipRecord("fr_seed_1", "player_current", "demo_2", FriendshipStatus.ACCEPTED, now - 86_400_000L, now - 86_400_000L)
                )
            )
            db.messagingDao().upsertFriendship(
                FriendshipEntity.fromDomain(
                    FriendshipRecord("fr_seed_2", "demo_4", "player_current", FriendshipStatus.PENDING, now - 300_000L, now - 300_000L)
                )
            )
            db.messagingDao().insertNotification(
                SocialNotificationEntity.fromDomain(
                    SocialNotification(
                        id = "notif_seed_1",
                        targetUserId = "player_current",
                        category = NotificationCategory.FRIEND_REQUEST,
                        titleAr = "طلب صداقة جديد",
                        titleEn = "New Friend Request",
                        bodyAr = "أرسل لك ZaidOrbit طلب صداقة",
                        bodyEn = "ZaidOrbit sent you a friend request",
                        referenceId = "fr_seed_2",
                        isRead = false,
                        createdAt = now - 300_000L
                    )
                )
            )
            db.messagingDao().insertNotification(
                SocialNotificationEntity.fromDomain(
                    SocialNotification(
                        id = "notif_seed_2",
                        targetUserId = "player_current",
                        category = NotificationCategory.OFFICIAL_ANNOUNCEMENT,
                        titleAr = OFFICIAL_SUPPORT_DISPLAY_NAME,
                        titleEn = OFFICIAL_SUPPORT_DISPLAY_NAME,
                        bodyAr = "انطلق نظام الرسائل المباشرة والأصدقاء الجديد في 1V1 CLUB!",
                        bodyEn = "Real-Time Messaging & Friends System is now live in 1V1 CLUB!",
                        referenceId = ChatSecurityEngine.supportConversationId("player_current"),
                        isRead = false,
                        createdAt = now - 600_000L
                    )
                )
            )
        }
    }

    suspend fun awaitSeeded() = seededDeferred.await()
}

class LocalSettingsRepository(private val context: Context) : SettingsRepository {
    private val keyLang = stringPreferencesKey("app_language")
    private val keyScratchLeft = intPreferencesKey("daily_scratch_left")
    private val keySpinsLeft = intPreferencesKey("daily_spins_left")
    private val key777Left = intPreferencesKey("daily_777_left")
    private val keyDailyLogin = booleanPreferencesKey("daily_login_claimed")

    private val keyJoySens = floatPreferencesKey("ctrl_joy_sens")
    private val keyAimSens = floatPreferencesKey("ctrl_aim_sens")
    private val keyBtnScale = floatPreferencesKey("ctrl_btn_scale")
    private val keyBtnOpacity = floatPreferencesKey("ctrl_btn_opacity")
    private val keyLeftHanded = booleanPreferencesKey("ctrl_left_handed")
    private val keyVibration = booleanPreferencesKey("ctrl_vibration")
    private val keyLeftOffX = floatPreferencesKey("ctrl_left_off_x")
    private val keyLeftOffY = floatPreferencesKey("ctrl_left_off_y")
    private val keyRightOffX = floatPreferencesKey("ctrl_right_off_x")
    private val keyRightOffY = floatPreferencesKey("ctrl_right_off_y")
    private val keyGraphics = stringPreferencesKey("graphics_quality")
    private val keyDarkTheme = booleanPreferencesKey("dark_theme_enabled")
    private val keyAudioMaster = floatPreferencesKey("audio_master_volume")
    private val keyAudioMusic = floatPreferencesKey("audio_music_volume")
    private val keyAudioSfx = floatPreferencesKey("audio_sfx_volume")
    private val keyAudioMute = booleanPreferencesKey("audio_mute_all")
    private val keyAudioMusicOn = booleanPreferencesKey("audio_music_enabled")

    override val language: Flow<AppLanguage> = context.dataStore.data.map { prefs ->
        when (prefs[keyLang]) {
            AppLanguage.EN.code -> AppLanguage.EN
            else -> AppLanguage.AR
        }
    }

    override val dailyFreeScratchLeft: Flow<Int> = context.dataStore.data.map { it[keyScratchLeft] ?: 5 }
    override val dailyFreeSpinsLeft: Flow<Int> = context.dataStore.data.map { it[keySpinsLeft] ?: 5 }
    override val dailyFree777Left: Flow<Int> = context.dataStore.data.map { it[key777Left] ?: 5 }
    override val dailyLoginClaimed: Flow<Boolean> = context.dataStore.data.map { it[keyDailyLogin] ?: false }

    override val controlSettings: Flow<ControlSettings> = context.dataStore.data.map { prefs ->
        ControlSettings(
            joystickSensitivity = prefs[keyJoySens] ?: 1.0f,
            aimSensitivity = prefs[keyAimSens] ?: 1.0f,
            buttonScale = prefs[keyBtnScale] ?: 1.0f,
            buttonOpacity = prefs[keyBtnOpacity] ?: 0.86f,
            leftHandedLayout = prefs[keyLeftHanded] ?: false,
            vibrationEnabled = prefs[keyVibration] ?: true,
            leftClusterOffsetX = prefs[keyLeftOffX] ?: 0f,
            leftClusterOffsetY = prefs[keyLeftOffY] ?: 0f,
            rightClusterOffsetX = prefs[keyRightOffX] ?: 0f,
            rightClusterOffsetY = prefs[keyRightOffY] ?: 0f
        )
    }

    override val graphicsQuality: Flow<GraphicsQuality> = context.dataStore.data.map { prefs ->
        GraphicsQuality.entries.firstOrNull { it.name == prefs[keyGraphics] } ?: GraphicsQuality.HIGH
    }

    override val darkThemeEnabled: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[keyDarkTheme] ?: true
    }

    override val audioSettings: Flow<AudioSettings> = context.dataStore.data.map { prefs ->
        AudioSettings(
            masterVolume = prefs[keyAudioMaster] ?: 0.8f,
            musicVolume = prefs[keyAudioMusic] ?: 0.45f,
            sfxVolume = prefs[keyAudioSfx] ?: 0.85f,
            muteAll = prefs[keyAudioMute] ?: false,
            musicEnabled = prefs[keyAudioMusicOn] ?: false
        )
    }

    override suspend fun setLanguage(language: AppLanguage) {
        context.dataStore.edit { it[keyLang] = language.code }
    }

    override suspend fun updateControlSettings(settings: ControlSettings) {
        context.dataStore.edit { prefs ->
            prefs[keyJoySens] = settings.joystickSensitivity.coerceIn(0.5f, 2.0f)
            prefs[keyAimSens] = settings.aimSensitivity.coerceIn(0.5f, 2.0f)
            prefs[keyBtnScale] = settings.buttonScale.coerceIn(0.75f, 1.35f)
            prefs[keyBtnOpacity] = settings.buttonOpacity.coerceIn(0.35f, 1.0f)
            prefs[keyLeftHanded] = settings.leftHandedLayout
            prefs[keyVibration] = settings.vibrationEnabled
            prefs[keyLeftOffX] = settings.leftClusterOffsetX.coerceIn(-48f, 48f)
            prefs[keyLeftOffY] = settings.leftClusterOffsetY.coerceIn(-48f, 48f)
            prefs[keyRightOffX] = settings.rightClusterOffsetX.coerceIn(-48f, 48f)
            prefs[keyRightOffY] = settings.rightClusterOffsetY.coerceIn(-48f, 48f)
        }
    }

    override suspend fun setGraphicsQuality(quality: GraphicsQuality) {
        context.dataStore.edit { it[keyGraphics] = quality.name }
    }

    override suspend fun setDarkThemeEnabled(enabled: Boolean) {
        context.dataStore.edit { it[keyDarkTheme] = enabled }
    }

    override suspend fun updateAudioSettings(settings: AudioSettings) {
        context.dataStore.edit { prefs ->
            prefs[keyAudioMaster] = settings.masterVolume.coerceIn(0f, 1f)
            prefs[keyAudioMusic] = settings.musicVolume.coerceIn(0f, 1f)
            prefs[keyAudioSfx] = settings.sfxVolume.coerceIn(0f, 1f)
            prefs[keyAudioMute] = settings.muteAll
            prefs[keyAudioMusicOn] = settings.musicEnabled
        }
    }

    override suspend fun consumeDailyAttempt(gameId: GameId): Boolean {
        var allowed = false
        context.dataStore.edit { prefs ->
            val key = when (gameId) {
                GameId.SCRATCHY -> keyScratchLeft
                GameId.SPIN_WHEEL -> keySpinsLeft
                GameId.LUCKY_777 -> key777Left
                else -> return@edit
            }
            val current = prefs[key] ?: 5
            if (current > 0) {
                prefs[key] = current - 1
                allowed = true
            }
        }
        return allowed
    }

    override suspend fun claimDailyLogin(): Boolean {
        var success = false
        context.dataStore.edit { prefs ->
            val already = prefs[keyDailyLogin] ?: false
            if (!already) {
                prefs[keyDailyLogin] = true
                success = true
            }
        }
        return success
    }
}

class LocalGameCatalogRepository(
    private val db: OneVOneDatabase,
    private val walletRepo: WalletRepository,
    private val guard: AdminAuthorizationGuard
) : GameCatalogRepository {
    override val games: Flow<List<GameCatalogItem>> = db.gameCatalogDao().observeGames().map { it.map(GameConfigEntity::toDomain) }
    override val upgrades: Flow<List<UpgradeItem>> = db.upgradeDao().observeUpgrades().map { it.map(UpgradeEntity::toDomain) }
    override val questions: Flow<List<BrainQuestion>> = db.brainQuestionDao().observeQuestions().map { it.map(BrainQuestionEntity::toDomain) }

    override suspend fun updateGameConfig(adminToken: String, game: GameCatalogItem): Result<Unit> = runCatching {
        guard.requirePermission(adminToken, AdminPermission.MANAGE_GAME_DEEP_SETTINGS)
        db.gameCatalogDao().upsert(GameConfigEntity.fromDomain(game))
    }

    override suspend fun purchaseOrEquipUpgrade(upgradeId: String, currentLevel: Int, currentBalance: Int): Result<UpgradeItem> {
        val entity = db.upgradeDao().getById(upgradeId) ?: return Result.failure(IllegalArgumentException("Equipment not found"))
        val item = entity.toDomain()
        if (!item.owned) {
            if (!item.available) return Result.failure(IllegalStateException("Item currently unavailable"))
            if (currentLevel < item.requiredLevel) return Result.failure(IllegalStateException("Requires player level ${item.requiredLevel}"))
            val cost = item.pricePoints.coerceAtLeast(0)
            if (cost > 0) {
                val txRef = "TX-EQP-${upgradeId.take(8).uppercase()}-L1-${UUID.randomUUID().toString().take(6).uppercase()}"
                val spendRes = walletRepo.spendPoints(
                    txRef = txRef,
                    type = TxType.UPGRADE_PURCHASE,
                    points = cost,
                    descAr = "شراء عتاد (المستوى 1 - أساسي): ${item.nameAr}",
                    descEn = "Purchased Equipment (Lv.1 Basic): ${item.nameEn}"
                )
                if (spendRes.isFailure) return Result.failure(spendRes.exceptionOrNull()!!)
            }
            val acquired = item.copy(owned = true, currentLevel = 1)
            return equipExclusiveAware(acquired, forceEquip = true)
        }
        return toggleEquipUpgrade(upgradeId)
    }

    override suspend fun upgradeItemToNextTier(upgradeId: String, currentLevel: Int, currentBalance: Int): Result<UpgradeItem> {
        val entity = db.upgradeDao().getById(upgradeId) ?: return Result.failure(IllegalArgumentException("Equipment not found"))
        val item = entity.toDomain()
        if (!item.owned) return purchaseOrEquipUpgrade(upgradeId, currentLevel, currentBalance)
        if (!item.available) return Result.failure(IllegalStateException("Upgrades temporarily disabled for this item"))
        if (item.currentLevel >= item.maxLevel) return Result.failure(IllegalStateException("Maximum upgrade tier (${item.maxLevel}) reached"))

        val nextTierNum = item.currentLevel + 1
        val tierMeta = UpgradeTierLevel.fromLevel(nextTierNum)
        val upgradeCost = item.costForNextLevel().coerceAtLeast(0)
        if (upgradeCost > 0) {
            val txRef = "TX-UPG-${upgradeId.take(8).uppercase()}-L$nextTierNum-${UUID.randomUUID().toString().take(6).uppercase()}"
            val spendRes = walletRepo.spendPoints(
                txRef = txRef,
                type = TxType.UPGRADE_PURCHASE,
                points = upgradeCost,
                descAr = "ترقية إلى المستوى $nextTierNum (${tierMeta.titleAr}): ${item.nameAr}",
                descEn = "Upgraded to Lv.$nextTierNum (${tierMeta.titleEn}): ${item.nameEn}"
            )
            if (spendRes.isFailure) return Result.failure(spendRes.exceptionOrNull()!!)
        }
        val upgraded = item.copy(currentLevel = nextTierNum, equipped = true)
        return equipExclusiveAware(upgraded, forceEquip = true)
    }

    override suspend fun toggleEquipUpgrade(upgradeId: String): Result<UpgradeItem> {
        val entity = db.upgradeDao().getById(upgradeId) ?: return Result.failure(IllegalArgumentException("Equipment not found"))
        val item = entity.toDomain()
        if (!item.owned) return Result.failure(IllegalStateException("You must purchase this item before equipping"))
        val nextEquipped = if (item.itemKind.isExclusiveSlot && item.equipped) {
            // Keep one primary Tank / Sword equipped; allow unequipping secondary cosmetics/shields
            item.itemKind == EquipmentKind.TANK_MODEL || item.itemKind == EquipmentKind.MISSILE_MODEL || item.itemKind == EquipmentKind.COMBAT_SWORD
        } else {
            !item.equipped
        }
        return if (nextEquipped) {
            equipExclusiveAware(item, forceEquip = true)
        } else {
            val updated = item.copy(equipped = false)
            db.upgradeDao().upsert(UpgradeEntity.fromDomain(updated))
            Result.success(updated)
        }
    }

    private suspend fun equipExclusiveAware(item: UpgradeItem, forceEquip: Boolean): Result<UpgradeItem> {
        val equippedItem = item.copy(equipped = forceEquip)
        if (forceEquip && item.itemKind.isExclusiveSlot) {
            val peers = db.upgradeDao().getByGameOnce(item.gameId.code)
                .map { it.toDomain() }
                .filter { it.id != item.id && it.itemKind == item.itemKind && it.equipped }
            peers.forEach { peer ->
                db.upgradeDao().upsert(UpgradeEntity.fromDomain(peer.copy(equipped = false)))
            }
        }
        db.upgradeDao().upsert(UpgradeEntity.fromDomain(equippedItem))
        return Result.success(equippedItem)
    }

    override suspend fun upsertUpgradeConfig(adminToken: String, upgrade: UpgradeItem): Result<Unit> = runCatching {
        guard.requirePermission(adminToken, AdminPermission.MANAGE_GAME_DEEP_SETTINGS)
        db.upgradeDao().upsert(UpgradeEntity.fromDomain(upgrade))
    }

    override suspend fun deleteUpgradeConfig(adminToken: String, upgradeId: String): Result<Unit> = runCatching {
        guard.requirePermission(adminToken, AdminPermission.MANAGE_GAME_DEEP_SETTINGS)
        db.upgradeDao().deleteById(upgradeId)
    }

    override suspend fun upsertQuestion(adminToken: String, question: BrainQuestion): Result<Unit> = runCatching {
        guard.requirePermission(adminToken, AdminPermission.MANAGE_GAME_DEEP_SETTINGS)
        db.brainQuestionDao().upsert(BrainQuestionEntity.fromDomain(question))
    }

    override suspend fun deleteQuestion(adminToken: String, questionId: String): Result<Unit> = runCatching {
        guard.requirePermission(adminToken, AdminPermission.MANAGE_GAME_DEEP_SETTINGS)
        db.brainQuestionDao().deleteById(questionId)
    }
}

class LocalWalletRepository(
    private val db: OneVOneDatabase,
    private val guard: AdminAuthorizationGuard
) : WalletRepository {

    override val walletSnapshot: Flow<WalletSnapshot> = db.walletDao().observeCurrentUserWallet().map {
        it?.toDomain() ?: WalletSnapshot(0, 0, 0, 0, 0, 0, "guest", 0, 0, 0)
    }

    override val transactions: Flow<List<WalletTransaction>> = db.walletDao().observeTransactions().map { it.map(WalletTxEntity::toDomain) }
    override val packages: Flow<List<PointPackage>> = db.walletDao().observePackages().map { it.map(PointPackageEntity::toDomain) }

    private suspend fun resolveWallet(targetUserId: String?): WalletStateEntity {
        val uid = targetUserId ?: db.playerDao().getCurrentUserOnce()?.id ?: "player_current"
        return db.walletDao().getWalletByUserIdOnce(uid) ?: WalletStateEntity(
            id = uid, userId = uid, currentPoints = 0, availablePoints = 0, reservedPoints = 0,
            totalEarned = 0, totalSpent = 0, platformCommissionPool = 0,
            purchasedPoints = 0, promoPoints = 0, competitionPoints = 0
        )
    }

    override suspend fun simulateTestPackagePurchase(userId: String, pkg: PointPackage): Result<WalletTransaction> {
        if (!pkg.enabled) return Result.failure(IllegalStateException("Package disabled"))
        val boughtCount = db.walletDao().countUserPackagePurchases(userId, pkg.id).size
        if (pkg.purchaseLimitPerUser > 0 && boughtCount >= pkg.purchaseLimitPerUser) {
            return Result.failure(IllegalStateException("Purchase limit (${pkg.purchaseLimitPerUser}) reached for this package"))
        }

        val wallet = resolveWallet(userId)
        val totalGrant = pkg.points + pkg.bonusPoints
        val before = wallet.currentPoints
        val after = before + totalGrant
        db.walletDao().upsertWallet(
            wallet.copy(
                currentPoints = after,
                availablePoints = after - wallet.reservedPoints,
                totalEarned = wallet.totalEarned + totalGrant,
                purchasedPoints = wallet.purchasedPoints + pkg.points,
                promoPoints = wallet.promoPoints + pkg.bonusPoints
            )
        )
        val txRef = "TX-VP-${UUID.randomUUID().toString().take(8).uppercase()}"
        val tx = WalletTransaction(
            id = UUID.randomUUID().toString(),
            txRef = txRef,
            type = TxType.PACKAGE_PURCHASE_TEST,
            amount = totalGrant,
            balanceAfter = after,
            descriptionAr = "محاكاة شراء اختبارية: ${pkg.titleAr} (+${pkg.points} مشتراة، +${pkg.bonusPoints} ترويجية)",
            descriptionEn = "Simulated Test Purchase: ${pkg.titleEn} (+${pkg.points} purchased, +${pkg.bonusPoints} promo)",
            status = TxStatus.COMPLETED,
            paymentMethod = "VIRTUAL_TEST_SIM",
            evidenceNote = "Simulated only — no real payment",
            timestamp = System.currentTimeMillis(),
            userId = userId,
            pointCategory = PointCategory.PURCHASED,
            balanceBefore = before,
            feeAmount = 0,
            metadata = "pkg=${pkg.id}"
        )
        db.walletDao().insertTx(WalletTxEntity.fromDomain(tx))
        return Result.success(tx)
    }

    override suspend fun submitShamCashVerification(amountPoints: Int, evidenceNote: String): Result<WalletTransaction> {
        if (evidenceNote.isBlank()) return Result.failure(IllegalArgumentException("Evidence note required"))
        val wallet = resolveWallet(null)
        val txRef = "SHAM-REV-${UUID.randomUUID().toString().take(6).uppercase()}"
        val tx = WalletTransaction(
            id = "sham_${UUID.randomUUID().toString().take(8)}",
            txRef = txRef,
            type = TxType.SHAM_CASH_REQUEST,
            amount = amountPoints,
            balanceAfter = wallet.currentPoints,
            descriptionAr = "طلب تحقق شام كاش (معطّل — مراجعة إدارية فقط)",
            descriptionEn = "Sham Cash verification request (Disabled — Pending admin review)",
            status = TxStatus.PENDING_REVIEW,
            paymentMethod = "SHAM_CASH_FUTURE",
            evidenceNote = evidenceNote.trim(),
            timestamp = System.currentTimeMillis(),
            userId = wallet.userId,
            pointCategory = PointCategory.PURCHASED,
            balanceBefore = wallet.currentPoints
        )
        db.walletDao().insertTx(WalletTxEntity.fromDomain(tx))
        return Result.success(tx)
    }

    override suspend fun reviewShamCashTransaction(adminToken: String, txId: String, approve: Boolean): Result<Unit> = runCatching {
        guard.requirePermission(adminToken, AdminPermission.MANAGE_WALLET_ECONOMY)
        val existing = db.walletDao().findById(txId) ?: throw IllegalArgumentException("Not found")
        if (existing.statusName != TxStatus.PENDING_REVIEW.name) throw IllegalStateException("Already reviewed")
        if (approve) {
            val wallet = resolveWallet(existing.userId)
            val newBal = wallet.currentPoints + existing.amount
            db.walletDao().upsertWallet(
                wallet.copy(
                    currentPoints = newBal,
                    availablePoints = newBal - wallet.reservedPoints,
                    totalEarned = wallet.totalEarned + existing.amount,
                    purchasedPoints = wallet.purchasedPoints + existing.amount
                )
            )
            db.walletDao().insertTx(existing.copy(statusName = TxStatus.COMPLETED.name, balanceAfter = newBal))
        } else {
            db.walletDao().insertTx(existing.copy(statusName = TxStatus.REJECTED.name))
        }
    }

    override suspend fun recordMatchSettlement(
        txRef: String, gameId: GameId, mode: GameMode, entryFee: Int,
        won: Boolean, draw: Boolean, commission: Int, winnerReward: Int
    ): Result<Unit> {
        if (db.walletDao().findByTxRef(txRef) != null) return Result.failure(IllegalStateException("Duplicate txRef: $txRef"))
        if (entryFee <= 0 || mode == GameMode.PRACTICE) return Result.success(Unit)
        val wallet = resolveWallet(null)
        val before = wallet.currentPoints
        val netDelta = when { won -> winnerReward - entryFee; draw -> 0; else -> -entryFee }
        val newBalance = (before + netDelta).coerceAtLeast(0)
        val earnedAdd = if (won) winnerReward else 0
        val newComp = (wallet.competitionPoints + netDelta).coerceAtLeast(0)

        db.walletDao().upsertWallet(
            wallet.copy(
                currentPoints = newBalance,
                availablePoints = newBalance - wallet.reservedPoints,
                totalEarned = wallet.totalEarned + earnedAdd,
                totalSpent = wallet.totalSpent + entryFee,
                competitionPoints = newComp,
                platformCommissionPool = wallet.platformCommissionPool + if (!draw) commission else 0
            )
        )
        db.walletDao().insertTx(
            WalletTxEntity(
                id = UUID.randomUUID().toString(), txRef = txRef,
                typeName = if (won) TxType.MATCH_REWARD_PAYOUT.name else TxType.MATCH_ENTRY_RESERVE.name,
                amount = netDelta, balanceAfter = newBalance,
                descriptionAr = when {
                    won -> "تسوية ${gameId.code}: فوز (+$winnerReward | عمولة $commission)"
                    draw -> "تسوية ${gameId.code}: تعادل"
                    else -> "تسوية ${gameId.code}: خسارة (-$entryFee)"
                },
                descriptionEn = when {
                    won -> "${gameId.code} win (+$winnerReward | fee $commission)"
                    draw -> "${gameId.code} draw refund"
                    else -> "${gameId.code} loss (-$entryFee)"
                },
                statusName = TxStatus.COMPLETED.name, paymentMethod = "MATCH_SETTLEMENT",
                evidenceNote = "pool=${entryFee * 2},fee=$commission,win=$winnerReward",
                timestamp = System.currentTimeMillis(),
                userId = wallet.userId, pointCategoryName = PointCategory.COMPETITION.name,
                balanceBefore = before, feeAmount = if (!draw) commission else 0, metadata = "game=${gameId.code}"
            )
        )
        return Result.success(Unit)
    }

    override suspend fun recordRewardPayout(
        txRef: String, type: TxType, points: Int, descAr: String, descEn: String,
        category: PointCategory, targetUserId: String?
    ): Result<Unit> {
        if (db.walletDao().findByTxRef(txRef) != null) return Result.failure(IllegalStateException("Duplicate txRef"))
        val wallet = resolveWallet(targetUserId)
        val before = wallet.currentPoints
        val newBalance = before + points
        db.walletDao().upsertWallet(
            wallet.copy(
                currentPoints = newBalance,
                availablePoints = newBalance - wallet.reservedPoints,
                totalEarned = wallet.totalEarned + points,
                purchasedPoints = wallet.purchasedPoints + if (category == PointCategory.PURCHASED) points else 0,
                promoPoints = wallet.promoPoints + if (category == PointCategory.PROMO) points else 0,
                competitionPoints = wallet.competitionPoints + if (category == PointCategory.COMPETITION) points else 0
            )
        )
        db.walletDao().insertTx(
            WalletTxEntity(
                id = UUID.randomUUID().toString(), txRef = txRef, typeName = type.name,
                amount = points, balanceAfter = newBalance, descriptionAr = descAr, descriptionEn = descEn,
                statusName = TxStatus.COMPLETED.name, paymentMethod = "PLATFORM_LEDGER", evidenceNote = "",
                timestamp = System.currentTimeMillis(), userId = wallet.userId,
                pointCategoryName = category.name, balanceBefore = before, feeAmount = 0, metadata = ""
            )
        )
        return Result.success(Unit)
    }

    override suspend fun spendPoints(
        txRef: String, type: TxType, points: Int, descAr: String, descEn: String, targetUserId: String?
    ): Result<Unit> {
        if (db.walletDao().findByTxRef(txRef) != null) return Result.failure(IllegalStateException("Duplicate txRef"))
        val wallet = resolveWallet(targetUserId)
        if (wallet.availablePoints < points) return Result.failure(IllegalStateException("Insufficient available points"))
        val before = wallet.currentPoints
        val newBalance = before - points
        // Deduct from promo -> competition -> purchased proportionally/sequentially
        var rem = points
        val promoTake = minOf(rem, wallet.promoPoints); rem -= promoTake
        val compTake = minOf(rem, wallet.competitionPoints); rem -= compTake
        val purchTake = minOf(rem, wallet.purchasedPoints)

        db.walletDao().upsertWallet(
            wallet.copy(
                currentPoints = newBalance,
                availablePoints = newBalance - wallet.reservedPoints,
                totalSpent = wallet.totalSpent + points,
                promoPoints = wallet.promoPoints - promoTake,
                competitionPoints = wallet.competitionPoints - compTake,
                purchasedPoints = wallet.purchasedPoints - purchTake
            )
        )
        db.walletDao().insertTx(
            WalletTxEntity(
                id = UUID.randomUUID().toString(), txRef = txRef, typeName = type.name,
                amount = -points, balanceAfter = newBalance, descriptionAr = descAr, descriptionEn = descEn,
                statusName = TxStatus.COMPLETED.name, paymentMethod = "PLATFORM_LEDGER", evidenceNote = "",
                timestamp = System.currentTimeMillis(), userId = wallet.userId,
                pointCategoryName = PointCategory.COMPETITION.name, balanceBefore = before, feeAmount = 0, metadata = ""
            )
        )
        return Result.success(Unit)
    }

    override suspend fun adminAdjustBalance(
        adminToken: String, playerId: String, category: PointCategory, delta: Int, reasonAr: String, reasonEn: String
    ): Result<Unit> = runCatching {
        guard.requirePermission(adminToken, AdminPermission.MANAGE_WALLET_ECONOMY)
        val txRef = "TX-ADM-${UUID.randomUUID().toString().take(8)}"
        if (delta >= 0) {
            recordRewardPayout(txRef, TxType.ADMIN_ADJUSTMENT, delta, reasonAr, reasonEn, category, playerId).getOrThrow()
        } else {
            spendPoints(txRef, TxType.ADMIN_ADJUSTMENT, -delta, reasonAr, reasonEn, playerId).getOrThrow()
        }
    }

    override suspend fun upsertPackage(adminToken: String, pkg: PointPackage): Result<Unit> = runCatching {
        guard.requirePermission(adminToken, AdminPermission.MANAGE_PACKAGES)
        db.walletDao().upsertPackage(PointPackageEntity.fromDomain(pkg))
    }

    override suspend fun deletePackage(adminToken: String, packageId: String): Result<Unit> = runCatching {
        guard.requirePermission(adminToken, AdminPermission.MANAGE_PACKAGES)
        db.walletDao().deletePackageById(packageId)
    }

    override suspend fun attemptWithdrawToCash(userId: String, amount: Int): Result<Unit> {
        db.adminDao().insertSecurityEvent(
            SecurityEventEntity(
                UUID.randomUUID().toString(), userId, userId,
                "BLOCKED_CASH_WITHDRAWAL", "WARN",
                "تم رفض محاولة سحب أو تحويل النقاط إلى مال حقيقي ($amount نقطة)",
                "Blocked forbidden point-to-cash withdrawal attempt ($amount pts)",
                System.currentTimeMillis()
            )
        )
        return Result.failure(UnsupportedOperationException("Points cannot be withdrawn or converted into real money"))
    }

    override suspend fun attemptTransferBetweenUsers(fromUserId: String, toUserId: String, amount: Int): Result<Unit> {
        db.adminDao().insertSecurityEvent(
            SecurityEventEntity(
                UUID.randomUUID().toString(), fromUserId, fromUserId,
                "BLOCKED_P2P_TRANSFER", "WARN",
                "تم رفض محاولة تحويل نقاط بين المستخدمين ($amount نقطة)",
                "Blocked forbidden user-to-user point transfer attempt ($amount pts)",
                System.currentTimeMillis()
            )
        )
        return Result.failure(UnsupportedOperationException("Points cannot be transferred between users"))
    }
}

class LocalMatchRepository(private val db: OneVOneDatabase) : MatchRepository {
    override val matchHistory: Flow<List<MatchRecord>> = db.matchDao().observeMatchHistory().map { it.map(MatchRecordEntity::toDomain) }
    override val chanceHistory: Flow<List<ChanceHistoryEntry>> = db.matchDao().observeChanceHistory().map { it.map(ChanceHistoryEntity::toDomain) }
    override val allGameStats: Flow<List<GameStats>> = db.gameStatsDao().observeAllGameStats().map { it.map(GameStatsEntity::toDomain) }
    override fun observeUserGameStats(userId: String): Flow<List<GameStats>> =
        db.gameStatsDao().observeStatsForUser(userId).map { it.map(GameStatsEntity::toDomain) }

    override suspend fun saveMatchRecord(record: MatchRecord) { db.matchDao().insertMatch(MatchRecordEntity.fromDomain(record)) }

    override suspend fun recordMatchForGameStats(userId: String, record: MatchRecord) {
        val dao = db.gameStatsDao()
        val existing = dao.getStatOnce(userId, record.gameId.code)
        val nextStreak = if (record.won) (existing?.currentWinStreak ?: 0) + 1 else 0
        val nextBest = maxOf(existing?.bestWinStreak ?: 0, nextStreak)
        val updated = GameStatsEntity(
            id = existing?.id ?: GameStatsEntity.keyFor(userId, record.gameId),
            userId = userId,
            gameCode = record.gameId.code,
            matchesPlayed = (existing?.matchesPlayed ?: 0) + 1,
            wins = (existing?.wins ?: 0) + if (record.won) 1 else 0,
            losses = (existing?.losses ?: 0) + if (!record.won && !record.draw) 1 else 0,
            draws = (existing?.draws ?: 0) + if (record.draw) 1 else 0,
            highScore = maxOf(existing?.highScore ?: 0, record.playerScore),
            totalScore = (existing?.totalScore ?: 0L) + record.playerScore,
            totalPointsEarned = (existing?.totalPointsEarned ?: 0) + if (record.won) record.winnerReward else 0,
            currentWinStreak = nextStreak,
            bestWinStreak = nextBest,
            lastPlayedAt = maxOf(existing?.lastPlayedAt ?: 0L, record.timestamp)
        )
        dao.upsert(updated)
    }

    override suspend fun saveChanceHistory(entry: ChanceHistoryEntry) { db.matchDao().insertChanceHistory(ChanceHistoryEntity.fromDomain(entry)) }
}

class LocalRankingRepository(private val db: OneVOneDatabase) : RankingRepository {
    override val leaderboard: Flow<List<PlayerAccount>> = db.playerDao().observeAllPlayers().map { list ->
        list.map { it.toDomain() }.filter { it.adminRole == AdminRole.NONE }.sortedByDescending { it.eloRating }
    }
    override fun getGameLeaderboard(gameId: GameId): Flow<List<PlayerAccount>> =
        leaderboard.map { players -> players.sortedByDescending { if (it.favoriteGame == gameId) it.eloRating + 100 else it.eloRating } }
}

class LocalTournamentRepository(
    private val db: OneVOneDatabase,
    private val guard: AdminAuthorizationGuard
) : TournamentRepository {
    override val tournaments: Flow<List<TournamentItem>> = db.tournamentDao().observeTournaments().map { it.map(TournamentEntity::toDomain) }

    override suspend fun registerForTournament(tournamentId: String, playerUsername: String) {
        val existing = db.tournamentDao().getById(tournamentId)?.toDomain() ?: return
        if (existing.userRegistered || existing.registeredPlayers.size >= existing.maxPlayers) return
        db.tournamentDao().upsert(TournamentEntity.fromDomain(existing.copy(registeredPlayers = existing.registeredPlayers + playerUsername, userRegistered = true)))
    }

    override suspend fun upsertTournament(adminToken: String, tournament: TournamentItem): Result<Unit> = runCatching {
        guard.requirePermission(adminToken, AdminPermission.MANAGE_GAMES)
        db.tournamentDao().upsert(TournamentEntity.fromDomain(tournament))
    }

    override suspend fun publishTournamentWinner(adminToken: String, tournamentId: String, championName: String): Result<Unit> = runCatching {
        guard.requirePermission(adminToken, AdminPermission.MANAGE_GAMES)
        val existing = db.tournamentDao().getById(tournamentId)?.toDomain() ?: throw IllegalArgumentException("Not found")
        db.tournamentDao().upsert(TournamentEntity.fromDomain(existing.copy(status = "COMPLETED", championName = championName)))
    }
}

class LocalRewardsRepository(
    private val db: OneVOneDatabase,
    private val walletRepo: WalletRepository,
    private val guard: AdminAuthorizationGuard
) : RewardsRepository {
    override val missions: Flow<List<MissionItem>> = db.missionDao().observeMissions().map { it.map(MissionEntity::toDomain) }

    override suspend fun claimMission(missionId: String): Result<MissionItem> {
        val existing = db.missionDao().getById(missionId)?.toDomain() ?: return Result.failure(IllegalArgumentException("Mission not found"))
        if (existing.claimed) return Result.failure(IllegalStateException("Already claimed"))
        if (existing.progress < existing.target) return Result.failure(IllegalStateException("Not completed yet"))
        val payout = walletRepo.recordRewardPayout(
            txRef = "TX-MIS-${existing.id}",
            type = TxType.MISSION_REWARD,
            points = existing.rewardPoints,
            descAr = "مكافأة مهمة: ${existing.titleAr}",
            descEn = "Mission reward: ${existing.titleEn}",
            category = PointCategory.COMPETITION
        )
        if (payout.isFailure) return Result.failure(payout.exceptionOrNull()!!)
        val updated = existing.copy(claimed = true)
        db.missionDao().upsert(MissionEntity.fromDomain(updated))
        return Result.success(updated)
    }

    override suspend fun incrementMissionProgress(missionId: String, delta: Int) {
        val existing = db.missionDao().getById(missionId)?.toDomain() ?: return
        if (existing.claimed) return
        db.missionDao().upsert(MissionEntity.fromDomain(existing.copy(progress = (existing.progress + delta).coerceAtMost(existing.target))))
    }

    override suspend fun upsertMission(adminToken: String, mission: MissionItem): Result<Unit> = runCatching {
        guard.requirePermission(adminToken, AdminPermission.MANAGE_REWARDS)
        db.missionDao().upsert(MissionEntity.fromDomain(mission))
    }
}

class LocalAdminRepository(
    private val db: OneVOneDatabase,
    private val guard: AdminAuthorizationGuard
) : AdminRepository {
    override val economyConfig: Flow<EconomyConfig> = db.adminDao().observeEconomyConfig().map { it?.toDomain() ?: EconomyConfig() }
    override val promoBanners: Flow<List<PromoBanner>> = db.adminDao().observePromoBanners().map { it.map(PromoBannerEntity::toDomain) }
    override val auditLogs: Flow<List<AuditLogEntry>> = db.adminDao().observeAuditLogs().map { it.map(AuditLogEntity::toDomain) }
    override val securityEvents: Flow<List<SecurityEvent>> = db.adminDao().observeSecurityEvents().map { it.map(SecurityEventEntity::toDomain) }

    override suspend fun updateEconomyConfig(adminToken: String, config: EconomyConfig): Result<Unit> = runCatching {
        val session = guard.requirePermission(adminToken, AdminPermission.MANAGE_WALLET_ECONOMY)
        val actor = db.playerDao().getPlayerById(session.userId)?.username ?: "Admin"
        db.adminDao().upsertEconomyConfig(EconomyConfigEntity.fromDomain(config))
        logAdminAction(actor, session.adminRole, "تحديث إعدادات الاقتصاد (${config.commissionPercent}% عمولة)", "Updated economy config (${config.commissionPercent}% fee)", "global_economy")
    }

    override suspend fun upsertPromoBanner(adminToken: String, banner: PromoBanner): Result<Unit> = runCatching {
        val session = guard.requirePermission(adminToken, AdminPermission.MANAGE_PROMOS)
        val actor = db.playerDao().getPlayerById(session.userId)?.username ?: "Manager"
        db.adminDao().upsertPromo(PromoBannerEntity.fromDomain(banner))
        logAdminAction(actor, session.adminRole, "تحديث الحملة الترويجية: ${banner.titleAr}", "Updated promo campaign: ${banner.titleEn}", banner.id)
    }

    override suspend fun deletePromoBanner(adminToken: String, bannerId: String): Result<Unit> = runCatching {
        val session = guard.requirePermission(adminToken, AdminPermission.MANAGE_PROMOS)
        val actor = db.playerDao().getPlayerById(session.userId)?.username ?: "Manager"
        db.adminDao().deletePromoById(bannerId)
        logAdminAction(actor, session.adminRole, "حذف الحملة الترويجية", "Deleted promo campaign", bannerId)
    }

    override suspend fun logAdminAction(
        actorName: String, actorRole: AdminRole, actionAr: String, actionEn: String, targetId: String,
        beforeSummary: String, afterSummary: String
    ) {
        db.adminDao().insertAuditLog(
            AuditLogEntity.fromDomain(
                AuditLogEntry(UUID.randomUUID().toString(), actorName, actorRole, actionAr, actionEn, targetId, System.currentTimeMillis(), beforeSummary, afterSummary)
            )
        )
    }

    override suspend fun logSecurityEvent(
        actorUserId: String, actorUsername: String, eventType: String, severity: String, detailsAr: String, detailsEn: String
    ) {
        db.adminDao().insertSecurityEvent(
            SecurityEventEntity(UUID.randomUUID().toString(), actorUserId, actorUsername, eventType, severity, detailsAr, detailsEn, System.currentTimeMillis())
        )
    }

    override suspend fun exportBackupJson(adminToken: String): Result<String> = runCatching {
        guard.requirePermission(adminToken, AdminPermission.VIEW_REPORTS)
        val playersCount = db.playerDao().getAllOnce().size
        val gamesCount = db.gameCatalogDao().getAllOnce().size
        val wallets = db.walletDao().getAllWalletsOnce()
        val txCount = db.walletDao().observeTransactions().first().size
        val auditCount = db.adminDao().observeAuditLogs().first().size
        val totalPts = wallets.sumOf { it.currentPoints }
        "{\"schemaVersion\":2,\"exportedAt\":${System.currentTimeMillis()},\"accounts\":$playersCount,\"games\":$gamesCount,\"transactions\":$txCount,\"auditLogs\":$auditCount,\"totalPlatformPoints\":$totalPts}"
    }
}
