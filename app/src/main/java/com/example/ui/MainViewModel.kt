package com.example.ui

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.AppContainer
import com.example.BuildConfig
import com.example.data.remote.*
import com.example.domain.economy.CompetitionEconomy
import com.example.domain.economy.SypCurrencyFormatter
import com.example.domain.model.*
import com.example.domain.security.AdminPermission
import com.example.domain.security.AdminPermissionMatrix
import com.example.i18n.AppLanguage
import com.example.ui.audio.ClubAudioEngine
import com.example.ui.audio.MusicMood
import com.example.ui.audio.SfxCue
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.UUID

data class MatchSetup(
    val gameId: GameId = GameId.BRAIN_DUEL,
    val mode: GameMode = GameMode.PRACTICE,
    val playStyle: PlayStyle = PlayStyle.TURN_BASED,
    val matchmakingKind: MatchmakingKind = MatchmakingKind.PRACTICE_MATCH,
    val bot: BotProfile? = null,
    val inviteCode: String = "",
    val equalEquipmentMode: Boolean = false,
    val matchSessionId: String? = null,
    val opponentUid: String? = null,
    val opponentName: String? = null,
    val opponentRating: Int = 1200,
    val isHost: Boolean = true
)

data class ClubUiState(
    val language: AppLanguage = AppLanguage.AR,
    val currentUser: PlayerAccount? = null,
    val allPlayers: List<PlayerAccount> = emptyList(),
    val aiBots: List<BotProfile> = emptyList(),
    val games: List<GameCatalogItem> = emptyList(),
    val upgrades: List<UpgradeItem> = emptyList(),
    val questions: List<BrainQuestion> = emptyList(),
    val wallet: WalletSnapshot = WalletSnapshot(0, 0, 0, 0, 0, 0, "", 0, 0, 0),
    val transactions: List<WalletTransaction> = emptyList(),
    val packages: List<PointPackage> = emptyList(),
    val matchHistory: List<MatchRecord> = emptyList(),
    val chanceHistory: List<ChanceHistoryEntry> = emptyList(),
    val missions: List<MissionItem> = emptyList(),
    val tournaments: List<TournamentItem> = emptyList(),
    val promoBanners: List<PromoBanner> = emptyList(),
    val auditLogs: List<AuditLogEntry> = emptyList(),
    val economyConfig: EconomyConfig = EconomyConfig(),
    val activeAdminRole: AdminRole = AdminRole.NONE,
    val dailyLoginClaimed: Boolean = false,
    val dailyScratchLeft: Int = 5,
    val dailySpinsLeft: Int = 5,
    val daily777Left: Int = 5,
    val activeMatchSetup: MatchSetup = MatchSetup(),
    val statusBanner: String? = null,
    // V2 State
    val activeAdminSession: UserSession? = null,
    val currentUserSession: UserSession? = null,
    val allSessions: List<UserSession> = emptyList(),
    val referralConfig: ReferralConfig = ReferralConfig(),
    val referralRecords: List<ReferralRecord> = emptyList(),
    val cmsSections: List<CmsSection> = emptyList(),
    val mediaAssets: List<MediaAsset> = emptyList(),
    val luckConfigs: List<LuckActivityConfig> = emptyList(),
    val luckPrizeTiers: List<LuckPrizeTier> = emptyList(),
    val luckAttempts: List<LuckAttemptRecord> = emptyList(),
    val securityEvents: List<SecurityEvent> = emptyList(),
    val lastRecoveryKeyGenerated: String? = null,
    val backupExportPreview: String? = null,
    // V3 Next-Gen Gaming State
    val controlSettings: ControlSettings = ControlSettings(),
    val graphicsQuality: GraphicsQuality = GraphicsQuality.HIGH,
    val darkThemeEnabled: Boolean = true,
    // V3 Real-Time Chat, Friends & Notifications State
    val chatPolicy: ChatPolicyConfig = ChatPolicyConfig(),
    val conversations: List<Conversation> = emptyList(),
    val userChatProfiles: List<UserChatProfile> = emptyList(),
    val friendships: List<FriendshipRecord> = emptyList(),
    val blockedUsers: List<BlockedUserRecord> = emptyList(),
    val socialNotifications: List<SocialNotification> = emptyList(),
    val messageReports: List<MessageReport> = emptyList(),
    val totalMessagesCount: Int = 0,
    // V2.0 Dynamic UI, SYP Migration & Platform Settings
    val themeConfig: ThemeEditorConfig = ThemeEditorConfig(),
    val navItems: List<NavItemConfig> = emptyList(),
    val cmsVersions: List<CmsVersionSnapshot> = emptyList(),
    val currencyMigrations: List<CurrencyMigrationRecord> = emptyList(),
    val currencyPreviewRows: List<CurrencyMigrationPreviewRow> = emptyList(),
    val platformSettings: PlatformSettings = PlatformSettings(),
    val gameStats: List<GameStats> = emptyList(),
    // Audio & Calling State
    val audioSettings: AudioSettings = AudioSettings(),
    val callHistory: List<CallRecord> = emptyList(),
    // Cloud Production State
    val cloudAuthUid: String? = null,
    val platformInitLoaded: Boolean = false,
    val platformInit: PlatformInitDoc? = null,
    val remoteProfileLoaded: Boolean = false,
    val remotePublicProfile: UserPublicProfileDoc? = null,
    val remotePrivateProfile: UserPrivateProfileDoc? = null,
    val remoteAdminOperator: AdminOperatorDoc? = null,
    val remoteWallet: PlayerWalletDoc? = null,
    val cloudTopUpRequests: List<TestTopUpRequest> = emptyList(),
    val incomingCall: CallSessionDoc? = null,
    val cloudError: String? = null,
    // Live Testing Repair State
    val registrationDiagnostic: RegistrationDiagnostic = RegistrationDiagnostic(),
    val transferRecipientPreview: TransferRecipientPreview? = null,
    val transferPreviewLoading: Boolean = false,
    val transferPreviewError: String? = null,
    val adminPagedUsers: List<PlayerAccount> = emptyList(),
    val adminUsersHasMore: Boolean = false,
    val adminUsersLoading: Boolean = false,
    val adminUsersError: String? = null,
    val lastOnlineSettlement: OnlineMatchSettlementResult? = null
)

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(private val container: AppContainer) : ViewModel() {

    private val _activeMatchSetup = MutableStateFlow(MatchSetup())
    private val _statusBanner = MutableStateFlow<String?>(null)
    private val _lastRecoveryKey = MutableStateFlow<String?>(null)
    private val _backupPreview = MutableStateFlow<String?>(null)
    private val _currencyPreviewRows = MutableStateFlow<List<CurrencyMigrationPreviewRow>>(emptyList())
    private val _cloudAuthUid = MutableStateFlow<String?>(null)
    private val _cloudError = MutableStateFlow<String?>(null)
    private val _cloudTopUpRequests = MutableStateFlow<List<TestTopUpRequest>>(emptyList())
    private val _cloudAllTransactions = MutableStateFlow<List<WalletTransaction>>(emptyList())
    private val _cloudAuditLogs = MutableStateFlow<List<AuditLogEntry>>(emptyList())
    private val _incomingCall = MutableStateFlow<CallSessionDoc?>(null)
    private val _presenceNowTick = MutableStateFlow(System.currentTimeMillis())
    private val _adminManuallyExited = MutableStateFlow(false)
    private val settledOnlineMatchIds = mutableSetOf<String>()
    private val inFlightOnlineMatchSubmissions = mutableSetOf<String>()
    private val _registrationDiagnostic = MutableStateFlow(RegistrationDiagnostic())
    private val _transferRecipientPreview = MutableStateFlow<TransferRecipientPreview?>(null)
    private val _transferPreviewLoading = MutableStateFlow(false)
    private val _transferPreviewError = MutableStateFlow<String?>(null)
    private val _adminPagedUsers = MutableStateFlow<List<PlayerAccount>>(emptyList())
    private val _adminUsersHasMore = MutableStateFlow(false)
    private val _adminUsersLoading = MutableStateFlow(false)
    private val _adminUsersError = MutableStateFlow<String?>(null)
    private val _lastOnlineSettlement = MutableStateFlow<OnlineMatchSettlementResult?>(null)
    private var adminLastCursor: DocumentSnapshot? = null

    private val registrationTransferFlow = combine(
        _registrationDiagnostic,
        _transferRecipientPreview,
        _transferPreviewLoading,
        _transferPreviewError
    ) { regDiag, preview, prevLoad, prevErr ->
        Tuple4(regDiag, preview, prevLoad, prevErr)
    }

    private val adminPagingSettlementFlow = combine(
        _adminPagedUsers,
        _adminUsersHasMore,
        _adminUsersLoading,
        _adminUsersError,
        _lastOnlineSettlement
    ) { pagedUsers, hasMore, loading, err, settlement ->
        Tuple5(pagedUsers, hasMore, loading, err, settlement)
    }

    private val cloudLiveTestingFlow = combine(
        combine(
            _cloudTopUpRequests,
            _cloudAllTransactions,
            _cloudAuditLogs
        ) { reqs, allTxs, audits -> Triple(reqs, allTxs, audits) },
        registrationTransferFlow,
        adminPagingSettlementFlow
    ) { coreLive, regTr, admSet -> Triple(coreLive, regTr, admSet) }

    private val baseDataFlow = combine(
        container.settingsRepository.language,
        container.userRepository.currentUser,
        container.userRepository.allPlayers,
        container.userRepository.aiBots,
        container.gameCatalogRepository.games
    ) { lang, user, players, bots, games -> Tuple5(lang, user, players, bots, games) }

    private val economyDataFlow = combine(
        container.gameCatalogRepository.upgrades,
        container.gameCatalogRepository.questions,
        container.walletRepository.walletSnapshot,
        container.walletRepository.transactions,
        container.walletRepository.packages
    ) { upgrades, questions, wallet, txs, pkgs -> Tuple5(upgrades, questions, wallet, txs, pkgs) }

    private val metaDataFlow = combine(
        container.matchRepository.matchHistory,
        container.matchRepository.chanceHistory,
        container.rewardsRepository.missions,
        container.tournamentRepository.tournaments,
        container.adminRepository.promoBanners
    ) { matches, chanceHist, missions, tours, promos -> Tuple5(matches, chanceHist, missions, tours, promos) }

    private val systemDataFlow = combine(
        container.adminRepository.auditLogs,
        container.adminRepository.economyConfig,
        container.authRepository.activeAdminRole,
        container.settingsRepository.dailyLoginClaimed,
        combine(
            container.settingsRepository.dailyFreeScratchLeft,
            container.settingsRepository.dailyFreeSpinsLeft,
            container.settingsRepository.dailyFree777Left,
            _activeMatchSetup,
            _statusBanner
        ) { s, w, j, setup, banner -> Tuple5(s, w, j, setup, banner) }
    ) { logs, econ, role, dailyClaimed, extras -> Tuple5(logs, econ, role, dailyClaimed, extras) }

    private val v2SessionRefFlow = combine(
        container.authRepository.activeAdminSession,
        container.authRepository.currentUserSession,
        container.authRepository.allSessions,
        container.referralRepository.referralConfig,
        container.referralRepository.referralRecords
    ) { admSes, usrSes, allSes, refCfg, refRec -> Tuple5(admSes, usrSes, allSes, refCfg, refRec) }

    private val v2CmsLuckFlow = combine(
        container.cmsRepository.cmsSections,
        container.cmsRepository.mediaAssets,
        container.luckRepository.luckConfigs,
        container.luckRepository.luckPrizeTiers,
        combine(
            container.luckRepository.luckAttempts,
            container.adminRepository.securityEvents,
            _lastRecoveryKey,
            _backupPreview,
            combine(
                container.settingsRepository.controlSettings,
                container.settingsRepository.graphicsQuality,
                container.settingsRepository.darkThemeEnabled
            ) { ctrl, gfx, dark -> Triple(ctrl, gfx, dark) }
        ) { att, sec, recKey, bak, v3 -> Tuple5(att, sec, recKey, bak, v3) }
    ) { cms, media, lkCfg, lkTiers, extra -> Tuple5(cms, media, lkCfg, lkTiers, extra) }

    private val messagingFlow = combine(
        container.messagingRepository.chatPolicy,
        container.messagingRepository.conversations,
        container.messagingRepository.userChatProfiles,
        container.messagingRepository.friendships,
        combine(
            container.messagingRepository.blockedUsers,
            container.messagingRepository.notifications,
            container.messagingRepository.messageReports,
            container.messagingRepository.observeAllMessagesStats()
        ) { blk, notif, rep, total -> Tuple4(blk, notif, rep, total) }
    ) { policy, convs, profiles, friends, tail -> Tuple5(policy, convs, profiles, friends, tail) }

    private val platformV2UpgradeFlow = combine(
        container.dynamicUiRepository.activeTheme,
        container.dynamicUiRepository.navItems,
        container.dynamicUiRepository.cmsVersions,
        container.currencyMigrationRepository.migrationRecords,
        combine(
            _currencyPreviewRows,
            container.dynamicUiRepository.platformSettings,
            container.matchRepository.allGameStats,
            container.settingsRepository.audioSettings,
            container.messagingRepository.callHistory
        ) { prev, plat, stats, audio, calls -> Tuple5(prev, plat, stats, audio, calls) }
    ) { theme, navs, vers, migs, tail -> Tuple5(theme, navs, vers, migs, tail) }

    private val remoteSessionFlow: Flow<RemoteSessionSnapshot> = _cloudAuthUid.flatMapLatest { uid ->
        if (uid.isNullOrBlank() || !container.isFirebaseAvailable) {
            flowOf(RemoteSessionSnapshot())
        } else {
            val repo = container.productionRepository
            val initFlow = repo.observePlatformInit().catch { e ->
                if (e is CancellationException) throw e
                if (e is FirebaseFirestoreException) {
                    handleFirestoreError(e, OperationType.GET, "config/platform_init")
                    _cloudError.value = e.localizedMessage
                    emit(true to null)
                } else throw e
            }
            val pubFlow = repo.observePublicProfile(uid).catch { e ->
                if (e is CancellationException) throw e
                if (e is FirebaseFirestoreException) {
                    handleFirestoreError(e, OperationType.GET, "users_public/$uid")
                    emit(true to null)
                } else throw e
            }
            val privFlow = repo.observePrivateProfile(uid).catch { e ->
                if (e is CancellationException) throw e
                if (e is FirebaseFirestoreException) {
                    handleFirestoreError(e, OperationType.GET, "users_private/$uid")
                    emit(null)
                } else throw e
            }
            val adminFlow = repo.observeAdminOperator(uid).catch { e ->
                if (e is CancellationException) throw e
                if (e is FirebaseFirestoreException) {
                    handleFirestoreError(e, OperationType.GET, "admins/$uid")
                    emit(null)
                } else throw e
            }
            val walletFlow = repo.observeWallet(uid).catch { e ->
                if (e is CancellationException) throw e
                if (e is FirebaseFirestoreException) {
                    handleFirestoreError(e, OperationType.GET, "wallets/$uid")
                    emit(null)
                } else throw e
            }
            combine(initFlow, pubFlow, privFlow, adminFlow, walletFlow) { initPair, pubPair, priv, adm, wal ->
                RemoteSessionSnapshot(
                    uid = uid,
                    platformInitLoaded = initPair.first,
                    platformInit = initPair.second,
                    profileLoaded = pubPair.first,
                    publicProfile = pubPair.second,
                    privateProfile = priv,
                    adminOperator = adm,
                    wallet = wal
                )
            }
        }
    }

    val uiState: StateFlow<ClubUiState> = combine(
        combine(baseDataFlow, economyDataFlow, metaDataFlow) { a, b, c -> Triple(a, b, c) },
        systemDataFlow,
        v2SessionRefFlow,
        v2CmsLuckFlow,
        combine(
            messagingFlow,
            platformV2UpgradeFlow,
            combine(
                remoteSessionFlow,
                combine(_cloudError, _incomingCall, _presenceNowTick) { err, call, nowTick ->
                    Triple(err, call, nowTick)
                },
                cloudLiveTestingFlow
            ) { r, errCallNow, live ->
                Triple(r, errCallNow, live)
            }
        ) { m, p, c -> Triple(m, p, c) }
    ) { core, sys, sr, cl, tail ->
        val base = core.first
        val econ = core.second
        val meta = core.third
        val msg = tail.first
        val p2 = tail.second
        val remote = tail.third.first
        val cloudErr = tail.third.second.first
        val incomingCall = tail.third.second.second
        val nowMs = tail.third.second.third
        val cloudLiveBundle = tail.third.third
        val cloudLive = cloudLiveBundle.first
        val regTransfer = cloudLiveBundle.second
        val admSettlement = cloudLiveBundle.third
        val activeUserId = base.b?.id.orEmpty()
        val normalizedRemoteWallet = remote.wallet?.normalized()
        val effectiveWallet = if (remote.uid.isNotBlank() && normalizedRemoteWallet != null) {
            econ.c.copy(
                currentPoints = normalizedRemoteWallet.currentPoints.toInt(),
                availablePoints = normalizedRemoteWallet.effectiveAvailablePoints().toInt(),
                reservedPoints = normalizedRemoteWallet.reservedPoints.toInt(),
                totalEarned = normalizedRemoteWallet.totalEarned.toInt(),
                totalSpent = normalizedRemoteWallet.totalSpent.toInt(),
                purchasedPoints = normalizedRemoteWallet.purchasedPoints.toInt(),
                promoPoints = normalizedRemoteWallet.promoPoints.toInt(),
                competitionPoints = normalizedRemoteWallet.competitionPoints.toInt(),
                walletMode = normalizedRemoteWallet.walletMode.ifBlank { "CLUB_POINTS" },
                isRealMoney = normalizedRemoteWallet.isRealMoney
            )
        } else {
            econ.c
        }
        val mergedTransactions = if (cloudLive.second.isEmpty()) {
            econ.d
        } else {
            (econ.d + cloudLive.second)
                .distinctBy { it.txRef.ifBlank { it.id } }
                .sortedByDescending { it.timestamp }
        }
        val mergedAuditLogs = if (cloudLive.third.isEmpty()) {
            sys.a
        } else {
            (cloudLive.third + sys.a)
                .distinctBy { it.id }
                .sortedByDescending { it.timestamp }
        }
        val effectiveChatProfiles = msg.c.map { profile ->
            if (profile.userId == OFFICIAL_SUPPORT_USER_ID) {
                profile
            } else {
                val isFreshOnline = profile.isOnline &&
                    (profile.lastSeenAt <= 0L || (nowMs - profile.lastSeenAt) <= UserPublicProfileDoc.PRESENCE_STALE_TIMEOUT_MS)
                if (isFreshOnline != profile.isOnline) profile.copy(isOnline = isFreshOnline) else profile
            }
        }
        ClubUiState(
            language = base.a, currentUser = base.b, allPlayers = base.c, aiBots = base.d, games = base.e,
            upgrades = econ.a, questions = econ.b, wallet = effectiveWallet, transactions = mergedTransactions, packages = econ.e,
            matchHistory = meta.a, chanceHistory = meta.b, missions = meta.c, tournaments = meta.d, promoBanners = meta.e,
            auditLogs = mergedAuditLogs, economyConfig = sys.b, activeAdminRole = sr.a?.adminRole ?: AdminRole.NONE, dailyLoginClaimed = sys.d,
            dailyScratchLeft = sys.e.a, dailySpinsLeft = sys.e.b, daily777Left = sys.e.c,
            activeMatchSetup = sys.e.d, statusBanner = sys.e.e,
            activeAdminSession = sr.a, currentUserSession = sr.b, allSessions = sr.c,
            referralConfig = sr.d, referralRecords = sr.e,
            cmsSections = cl.a, mediaAssets = cl.b, luckConfigs = cl.c, luckPrizeTiers = cl.d,
            luckAttempts = cl.e.a, securityEvents = cl.e.b,
            lastRecoveryKeyGenerated = cl.e.c, backupExportPreview = cl.e.d,
            controlSettings = cl.e.e.first, graphicsQuality = cl.e.e.second, darkThemeEnabled = cl.e.e.third,
            chatPolicy = msg.a, conversations = msg.b, userChatProfiles = effectiveChatProfiles,
            friendships = msg.d, blockedUsers = msg.e.a, socialNotifications = msg.e.b,
            messageReports = msg.e.c, totalMessagesCount = msg.e.d,
            themeConfig = p2.a, navItems = p2.b, cmsVersions = p2.c,
            currencyMigrations = p2.d,
            currencyPreviewRows = p2.e.a,
            platformSettings = p2.e.b,
            gameStats = p2.e.c.filter { it.userId == activeUserId },
            audioSettings = p2.e.d,
            callHistory = p2.e.e.filter { it.callerId == activeUserId || it.receiverId == activeUserId },
            cloudAuthUid = remote.uid.ifBlank { null },
            platformInitLoaded = remote.platformInitLoaded,
            platformInit = remote.platformInit,
            remoteProfileLoaded = remote.profileLoaded,
            remotePublicProfile = remote.publicProfile,
            remotePrivateProfile = remote.privateProfile,
            remoteAdminOperator = remote.adminOperator,
            remoteWallet = normalizedRemoteWallet,
            cloudTopUpRequests = cloudLive.first,
            incomingCall = incomingCall,
            cloudError = cloudErr,
            registrationDiagnostic = regTransfer.a,
            transferRecipientPreview = regTransfer.b,
            transferPreviewLoading = regTransfer.c,
            transferPreviewError = regTransfer.d,
            adminPagedUsers = admSettlement.a,
            adminUsersHasMore = admSettlement.b,
            adminUsersLoading = admSettlement.c,
            adminUsersError = admSettlement.d,
            lastOnlineSettlement = admSettlement.e
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ClubUiState())

    init {
        viewModelScope.launch {
            container.settingsRepository.audioSettings.collect { audio ->
                ClubAudioEngine.applySettings(audio)
            }
        }
        viewModelScope.launch {
            combine(remoteSessionFlow, _adminManuallyExited) { remote, exited -> remote to exited }
                .collect { (remote, exited) ->
                    if (remote.uid.isNotBlank() && remote.publicProfile != null && container.isFirebaseAvailable) {
                        val repo = container.productionRepository
                        repo.ensureBootstrappedOwnerAdminSynced(
                            platformInit = remote.platformInit,
                            adminOp = remote.adminOperator,
                            publicProfile = remote.publicProfile
                        )
                        val verifiedEmail = repo.currentUserVerifiedEmail()
                        val isOwner = repo.isBootstrappedOwnerEmail(verifiedEmail) ||
                            (remote.platformInit?.superAdminUid?.isNotBlank() == true && remote.platformInit.superAdminUid == remote.uid)
                        val hasActiveAdmin = (remote.adminOperator?.active == true &&
                            repo.parseAdminRole(remote.adminOperator.role) != AdminRole.NONE) ||
                            (remote.adminOperator == null && isOwner)
                        repo.syncCloudAccountToRoom(
                            uid = remote.uid,
                            pub = remote.publicProfile,
                            priv = remote.privateProfile,
                            wallet = remote.wallet,
                            adminOp = remote.adminOperator,
                            grantAdminSession = (hasActiveAdmin && !exited),
                            platformInit = remote.platformInit,
                            verifiedEmail = verifiedEmail
                        )
                    }
                }
        }
        viewModelScope.launch {
            remoteSessionFlow
                .map { remote ->
                    val repo = container.productionRepository
                    val uid = remote.uid
                    val isAdminUser = container.isFirebaseAvailable && uid.isNotBlank() && (
                        (remote.adminOperator?.active == true && repo.parseAdminRole(remote.adminOperator.role) != AdminRole.NONE) ||
                            repo.isCurrentUserBootstrappedOwner() ||
                            (remote.platformInit?.superAdminUid?.isNotBlank() == true && remote.platformInit.superAdminUid == uid)
                        )
                    Triple(uid, isAdminUser, remote.platformInit)
                }
                .distinctUntilChanged { a, b ->
                    a.first == b.first &&
                        a.second == b.second &&
                        a.third?.superAdminUid == b.third?.superAdminUid
                }
                .flatMapLatest { (uid, isAdminUser, platInit) ->
                    if (!isAdminUser) {
                        flowOf(Triple("", emptyList<AdminOperatorDoc>(), platInit))
                    } else {
                        container.productionRepository.observeAllAdmins()
                            .catch { e ->
                                if (e is CancellationException) throw e
                                if (e is FirebaseFirestoreException) {
                                    handleFirestoreError(e, OperationType.LIST, "admins")
                                    emit(emptyList())
                                } else throw e
                            }
                            .map { list -> Triple(uid, list, platInit) }
                    }
                }
                .collect { (uid, admins, platInit) ->
                    if (uid.isNotBlank() && container.isFirebaseAvailable) {
                        container.productionRepository.syncAdminsToRoom(
                            admins = admins,
                            activeUid = uid,
                            platformInit = platInit
                        )
                    }
                }
        }
        viewModelScope.launch {
            _cloudAuthUid.flatMapLatest { uid ->
                if (uid.isNullOrBlank() || !container.isFirebaseAvailable) {
                    flowOf<Pair<String, List<UserPublicProfileDoc>>>("" to emptyList())
                } else {
                    container.productionRepository.observeOnlineLeaderboard()
                        .catch { e ->
                            if (e is CancellationException) throw e
                            if (e is FirebaseFirestoreException) {
                                handleFirestoreError(e, OperationType.LIST, "users_public")
                                _cloudError.value = e.localizedMessage
                                emit(emptyList())
                            } else throw e
                        }
                        .map { uid to it }
                }
            }.collect { (uid, profiles) ->
                if (uid.isNotBlank() && container.isFirebaseAvailable && profiles.isNotEmpty()) {
                    _presenceNowTick.value = System.currentTimeMillis()
                    container.productionRepository.syncLeaderboardToRoom(uid, profiles)
                }
            }
        }
        viewModelScope.launch {
            combine(
                _cloudAuthUid,
                container.isAppInForeground,
                remoteSessionFlow.map { it.publicProfile != null }.distinctUntilChanged()
            ) { uid, fg, hasProfile -> Triple(uid, fg, hasProfile) }
                .collectLatest { (uid, fg, hasProfile) ->
                    if (!container.isFirebaseAvailable || uid.isNullOrBlank() || !hasProfile) return@collectLatest
                    if (fg) {
                        container.productionRepository.setPresenceOnline(true)
                        _presenceNowTick.value = System.currentTimeMillis()
                        while (true) {
                            delay(25_000L)
                            container.productionRepository.setPresenceOnline(true)
                            _presenceNowTick.value = System.currentTimeMillis()
                        }
                    } else {
                        withContext(NonCancellable) {
                            container.productionRepository.setPresenceOnline(false)
                        }
                    }
                }
        }
        if (container.isFirebaseAvailable) {
            viewModelScope.launch {
                while (true) {
                    delay(15_000L)
                    _presenceNowTick.value = System.currentTimeMillis()
                }
            }
        }
        viewModelScope.launch {
            _cloudAuthUid.flatMapLatest { uid ->
                if (uid.isNullOrBlank() || !container.isFirebaseAvailable) {
                    flowOf<Pair<String, List<WalletTransactionDoc>>>("" to emptyList())
                } else {
                    container.productionRepository.observeTransactions(uid)
                        .catch { e ->
                            if (e is CancellationException) throw e
                            if (e is FirebaseFirestoreException) {
                                handleFirestoreError(e, OperationType.LIST, "wallets/$uid/transactions")
                                emit(emptyList())
                            } else throw e
                        }
                        .map { uid to it }
                }
            }.collect { (uid, txs) ->
                if (uid.isNotBlank() && container.isFirebaseAvailable && txs.isNotEmpty()) {
                    container.productionRepository.syncTransactionsToRoom(uid, txs)
                }
            }
        }
        viewModelScope.launch {
            _cloudAuthUid.flatMapLatest { uid ->
                if (uid.isNullOrBlank() || !container.isFirebaseAvailable) {
                    flowOf<Pair<String, List<DirectChatThreadDoc>>>("" to emptyList())
                } else {
                    container.productionRepository.observeDirectChats(uid)
                        .catch { e ->
                            if (e is CancellationException) throw e
                            if (e is FirebaseFirestoreException) {
                                handleFirestoreError(e, OperationType.LIST, "direct_chats")
                                emit(emptyList())
                            } else throw e
                        }
                        .map { uid to it }
                }
            }.collect { (uid, threads) ->
                if (uid.isNotBlank() && container.isFirebaseAvailable && threads.isNotEmpty()) {
                    container.productionRepository.syncDirectChatsToRoom(uid, threads)
                }
            }
        }
        viewModelScope.launch {
            _cloudAuthUid.flatMapLatest { uid ->
                if (uid.isNullOrBlank() || !container.isFirebaseAvailable) {
                    flowOf(emptyList<PlatformConfigDoc>())
                } else {
                    container.productionRepository.observePlatformConfigs()
                        .catch { e ->
                            if (e is CancellationException) throw e
                            if (e is FirebaseFirestoreException) {
                                handleFirestoreError(e, OperationType.LIST, "platform_config")
                                emit(emptyList())
                            } else throw e
                        }
                }
            }.collect { configs ->
                if (configs.isNotEmpty() && container.isFirebaseAvailable) {
                    container.productionRepository.syncPlatformConfigsToRoom(configs)
                }
            }
        }
        viewModelScope.launch {
            combine(
                _cloudAuthUid.flatMapLatest { uid ->
                    if (uid.isNullOrBlank() || !container.isFirebaseAvailable) {
                        flowOf(emptyList())
                    } else {
                        container.productionRepository.observeIncomingCalls(uid)
                            .catch { e ->
                                if (e is CancellationException) throw e
                                if (e is FirebaseFirestoreException) {
                                    handleFirestoreError(e, OperationType.LIST, "call_sessions")
                                    emit(emptyList())
                                } else throw e
                            }
                    }
                },
                container.messagingRepository.blockedUsers
            ) { calls, blocked ->
                val activeUid = _cloudAuthUid.value ?: uiState.value.currentUser?.id.orEmpty()
                val blockedIds = blocked.filter { it.blockerId == activeUid }
                    .map { it.blockedId }
                    .toSet()
                calls.firstOrNull { call -> call.callerId !in blockedIds }
            }.collect { incoming ->
                _incomingCall.value = incoming
            }
        }
        viewModelScope.launch {
            _cloudAuthUid.flatMapLatest { uid ->
                if (uid.isNullOrBlank() || !container.isFirebaseAvailable) {
                    flowOf<Pair<String, List<UserNotificationDoc>>>("" to emptyList())
                } else {
                    container.productionRepository.observeCloudNotifications(uid)
                        .catch { e ->
                            if (e is CancellationException) throw e
                            if (e is FirebaseFirestoreException) {
                                handleFirestoreError(e, OperationType.LIST, "notifications")
                                emit(emptyList())
                            } else throw e
                        }
                        .map { uid to it }
                }
            }.collect { (uid, docs) ->
                if (uid.isNotBlank() && container.isFirebaseAvailable && docs.isNotEmpty()) {
                    container.productionRepository.syncCloudNotificationsToRoom(uid, docs)
                }
            }
        }
        viewModelScope.launch {
            remoteSessionFlow
                .map { remote ->
                    val repo = container.productionRepository
                    val uid = remote.uid
                    val isOwner = container.isFirebaseAvailable && uid.isNotBlank() && (
                        repo.isCurrentUserBootstrappedOwner() ||
                            (remote.platformInit?.superAdminUid?.isNotBlank() == true && remote.platformInit.superAdminUid == uid)
                        )
                    val role = if (remote.adminOperator?.active == true) repo.parseAdminRole(remote.adminOperator.role) else AdminRole.NONE
                    val perms: Set<AdminPermission> = when {
                        isOwner -> AdminPermissionMatrix.permissionsFor(AdminRole.SUPER_ADMIN)
                        role == AdminRole.NONE -> emptySet()
                        else -> {
                            val raw = remote.adminOperator?.permissions.orEmpty()
                            val parsed = raw.mapNotNull { n -> AdminPermission.entries.firstOrNull { it.name == n.trim() } }.toSet()
                            (if (parsed.isNotEmpty()) parsed else AdminPermissionMatrix.permissionsFor(role)) - AdminPermissionMatrix.superAdminExclusivePermissions
                        }
                    }
                    Triple(uid, AdminPermission.MANAGE_WALLET_ECONOMY in perms, AdminPermission.VIEW_TRANSACTIONS in perms || AdminPermission.MANAGE_WALLET_ECONOMY in perms)
                }
                .distinctUntilChanged()
                .flatMapLatest { (uid, isFinanceAdmin, canViewAllTx) ->
                    if (uid.isBlank() || !container.isFirebaseAvailable) {
                        flowOf(emptyList<TestTopUpRequest>() to emptyList<WalletTransaction>())
                    } else {
                        val reqFlow = container.productionRepository.observeCloudTestTopUpRequests(uid, isFinanceAdmin)
                            .catch { e ->
                                if (e is CancellationException) throw e
                                if (e is FirebaseFirestoreException) {
                                    handleFirestoreError(e, OperationType.LIST, "test_topup_requests")
                                    emit(emptyList())
                                } else throw e
                            }
                        val allTxFlow = if (canViewAllTx) {
                            container.productionRepository.observeCloudAllTransactions()
                                .catch { e ->
                                    if (e is CancellationException) throw e
                                    if (e is FirebaseFirestoreException) {
                                        handleFirestoreError(e, OperationType.LIST, "transactions")
                                        emit(emptyList())
                                    } else throw e
                                }
                        } else flowOf(emptyList())
                        combine(reqFlow, allTxFlow) { reqs, txs -> reqs to txs }
                    }
                }
                .collect { (reqs, txs) ->
                    _cloudTopUpRequests.value = reqs
                    _cloudAllTransactions.value = txs
                }
        }
        viewModelScope.launch {
            remoteSessionFlow
                .map { remote ->
                    val repo = container.productionRepository
                    val uid = remote.uid
                    val isOwner = container.isFirebaseAvailable && uid.isNotBlank() && (
                        repo.isCurrentUserBootstrappedOwner() ||
                            (remote.platformInit?.superAdminUid?.isNotBlank() == true && remote.platformInit.superAdminUid == uid)
                        )
                    val role = if (remote.adminOperator?.active == true) repo.parseAdminRole(remote.adminOperator.role) else AdminRole.NONE
                    val perms = when {
                        isOwner -> AdminPermissionMatrix.permissionsFor(AdminRole.SUPER_ADMIN)
                        role == AdminRole.NONE -> emptySet()
                        else -> {
                            val raw = remote.adminOperator?.permissions.orEmpty()
                            val parsed = raw.mapNotNull { n -> AdminPermission.entries.firstOrNull { it.name == n.trim() } }.toSet()
                            (if (parsed.isNotEmpty()) parsed else AdminPermissionMatrix.permissionsFor(role)) - AdminPermissionMatrix.superAdminExclusivePermissions
                        }
                    }
                    uid to (AdminPermission.VIEW_AUDIT_LOGS in perms)
                }
                .distinctUntilChanged()
                .flatMapLatest { (uid, canAudit) ->
                    if (uid.isBlank() || !canAudit || !container.isFirebaseAvailable) {
                        flowOf(emptyList())
                    } else {
                        container.productionRepository.observeCloudAuditLogs()
                            .catch { e ->
                                if (e is CancellationException) throw e
                                if (e is FirebaseFirestoreException) {
                                    handleFirestoreError(e, OperationType.LIST, "admin_audit_logs")
                                    emit(emptyList())
                                } else throw e
                            }
                    }
                }
                .collect { logs -> _cloudAuditLogs.value = logs }
        }
    }

    val adminActions = V2ViewModelActions(container, viewModelScope, { uiState.value }, _statusBanner, _backupPreview, _currencyPreviewRows)
    val chatActions = ChatViewModelActions(container, viewModelScope, { uiState.value }, _statusBanner)

    fun observeMessages(conversationId: String): Flow<List<ChatMessage>> {
        val localFlow = container.messagingRepository.observeMessages(conversationId)
        val cloudUid = _cloudAuthUid.value
        if (!container.isFirebaseAvailable || cloudUid.isNullOrBlank() ||
            !conversationId.startsWith("conv_") || conversationId.startsWith("conv_support_")
        ) {
            return localFlow
        }
        val cloudSyncFlow = container.productionRepository.observeDirectMessages(conversationId)
            .onEach { docs ->
                if (docs.isNotEmpty()) {
                    container.productionRepository.syncDirectMessagesToRoom(conversationId, cloudUid, docs)
                }
            }
            .catch { e ->
                if (e is CancellationException) throw e
                if (e is FirebaseFirestoreException) {
                    handleFirestoreError(e, OperationType.LIST, "direct_chats/$conversationId/messages")
                } else throw e
            }
            .map { emptyList<ChatMessage>() }
        return combine(localFlow, cloudSyncFlow.onStart { emit(emptyList()) }) { local, _ -> local }
    }

    fun clearBanner() { _statusBanner.value = null }
    fun clearRecoveryKey() { _lastRecoveryKey.value = null }
    fun clearBackupPreview() { _backupPreview.value = null }

    fun toggleLanguage() {
        val next = if (uiState.value.language == AppLanguage.AR) AppLanguage.EN else AppLanguage.AR
        viewModelScope.launch { container.settingsRepository.setLanguage(next) }
    }

    fun setLanguage(lang: AppLanguage) { viewModelScope.launch { container.settingsRepository.setLanguage(lang) } }
    fun setDarkThemeEnabled(enabled: Boolean) { viewModelScope.launch { container.settingsRepository.setDarkThemeEnabled(enabled) } }
    fun toggleThemeMode() { setDarkThemeEnabled(!uiState.value.darkThemeEnabled) }
    fun updateAudioSettings(settings: AudioSettings) {
        viewModelScope.launch {
            container.settingsRepository.updateAudioSettings(settings)
            ClubAudioEngine.applySettings(settings)
        }
    }
    fun toggleMusicEnabled() {
        val current = uiState.value.audioSettings
        val next = current.copy(musicEnabled = !current.musicEnabled, muteAll = false)
        updateAudioSettings(next)
    }
    fun playSfx(cue: SfxCue) { ClubAudioEngine.playSfx(cue) }
    fun setMusicMood(mood: MusicMood) { ClubAudioEngine.setMood(mood) }
    fun updateMatchSetup(setup: MatchSetup) {
        _lastOnlineSettlement.value = null
        _activeMatchSetup.value = setup
    }

    fun logCallRecord(
        peerId: String,
        peerName: String,
        direction: CallDirection,
        status: CallStatus,
        durationSec: Int = 0,
        errorMessage: String = ""
    ) {
        val me = uiState.value.currentUser?.id ?: return
        val callerId = if (direction == CallDirection.OUTGOING) me else peerId
        val receiverId = if (direction == CallDirection.OUTGOING) peerId else me
        viewModelScope.launch {
            container.messagingRepository.logCallRecord(
                CallRecord(
                    id = "call_${UUID.randomUUID().toString().take(8)}",
                    callerId = callerId,
                    receiverId = receiverId,
                    peerName = peerName,
                    direction = direction,
                    status = status,
                    startedAt = System.currentTimeMillis(),
                    endedAt = System.currentTimeMillis(),
                    durationSec = durationSec,
                    errorMessage = errorMessage
                )
            )
        }
    }

    // --- User Accounts & Auth ---
    fun registerPlayer(username: String, email: String, phone: String, password: String, referralCode: String?, onSuccess: () -> Unit) {
        viewModelScope.launch {
            container.authRepository.registerPlayerAccount(username, email, phone, password, referralCode)
                .onSuccess { reg ->
                    _lastRecoveryKey.value = reg.recoveryKeyPlaintext
                    if (!referralCode.isNullOrBlank()) {
                        container.referralRepository.redeemReferralCode(reg.account.id, referralCode)
                            .onFailure { _statusBanner.value = it.message }
                    }
                    onSuccess()
                }
                .onFailure { _statusBanner.value = it.message }
        }
    }

    fun loginPlayer(identifier: String, password: String, onSuccess: () -> Unit) {
        viewModelScope.launch {
            container.authRepository.loginPlayerAccount(identifier, password)
                .onSuccess { onSuccess() }
                .onFailure { _statusBanner.value = it.message }
        }
    }

    fun logoutPlayer() {
        viewModelScope.launch {
            container.authRepository.logoutPlayerAccount()
            if (container.isFirebaseAvailable) {
                container.productionRepository.clearLocalRoomSessionOnSignOut()
            }
            _statusBanner.value = if (uiState.value.language == AppLanguage.AR) "تم تسجيل الخروج" else "Signed out"
        }
    }

    // --- Cloud Production Auth & Real Matchmaking ---

    fun onGoogleAuthUidChanged(uid: String?) {
        _cloudError.value = null
        val prev = _cloudAuthUid.value
        if (prev != uid) {
            _adminManuallyExited.value = false
            _transferRecipientPreview.value = null
            _transferPreviewLoading.value = false
            _transferPreviewError.value = null
            _adminPagedUsers.value = emptyList()
            _adminUsersHasMore.value = false
            _adminUsersLoading.value = false
            _adminUsersError.value = null
            adminLastCursor = null
            _lastOnlineSettlement.value = null
            _registrationDiagnostic.value = RegistrationDiagnostic()
        }
        _cloudAuthUid.value = uid
        if (uid.isNullOrBlank() && !prev.isNullOrBlank() && container.isFirebaseAvailable) {
            viewModelScope.launch {
                container.productionRepository.clearLocalRoomSessionOnSignOut()
            }
        }
    }

    fun initializeFirstSuperAdmin(
        displayName: String,
        username: String,
        vaultPassphrase: String,
        onResult: (Result<Unit>) -> Unit
    ) {
        viewModelScope.launch {
            val res = container.productionRepository.initializeFirstSuperAdmin(displayName, username, vaultPassphrase)
            res.onFailure { _statusBanner.value = it.localizedMessage }
            onResult(res)
        }
    }

    fun registerProductionPlayer(
        username: String,
        displayName: String,
        phone: String,
        favoriteGame: GameId,
        referralCode: String?,
        avatarPhotoUrl: String?,
        onResult: (Result<Unit>) -> Unit
    ) {
        viewModelScope.launch {
            _registrationDiagnostic.value = RegistrationDiagnostic(RegistrationStage.IDLE)
            val res = container.productionRepository.registerProductionPlayer(
                usernameInput = username,
                displayNameInput = displayName,
                phoneInput = phone,
                favoriteGame = favoriteGame,
                referralCodeInput = referralCode,
                avatarPhotoUrl = avatarPhotoUrl,
                onStageChanged = { st ->
                    val detail = if (uiState.value.language == AppLanguage.AR) st.titleAr else st.titleEn
                    _registrationDiagnostic.value = RegistrationDiagnostic(stage = st, message = detail)
                }
            )
            res.onFailure { err ->
                _registrationDiagnostic.value = RegistrationDiagnostic(
                    stage = RegistrationStage.FAILED,
                    message = err.localizedMessage.orEmpty()
                )
                _statusBanner.value = err.localizedMessage
            }
            onResult(res)
        }
    }

    fun joinOnlineMatchmaking(
        game: GameCatalogItem,
        mode: GameMode,
        playStyle: PlayStyle,
        onResult: (Result<JoinQueueOutcome>) -> Unit
    ) {
        viewModelScope.launch {
            val res = container.productionRepository.joinMatchmakingQueue(game, mode, playStyle)
            res.onFailure { _statusBanner.value = it.localizedMessage }
            onResult(res)
        }
    }

    fun createOrJoinChallengeMatch(
        roomCode: String,
        game: GameCatalogItem,
        opponentUid: String,
        opponentUsername: String,
        onResult: (Result<JoinQueueOutcome.Matched>) -> Unit
    ) {
        viewModelScope.launch {
            val mode = if (game.supportsRanked) GameMode.RANKED else GameMode.PRACTICE
            val style = if (game.supportsRealTime) PlayStyle.REAL_TIME else PlayStyle.TURN_BASED
            val res = container.productionRepository.createOrJoinChallengeMatch(
                roomCode = roomCode,
                game = game,
                mode = mode,
                playStyle = style,
                opponentUid = opponentUid,
                opponentUsername = opponentUsername
            )
            res.onFailure { _statusBanner.value = it.localizedMessage }
            onResult(res)
        }
    }

    fun observeQueueTicket(gameId: GameId, uid: String): Flow<MatchmakingTicketDoc?> {
        if (!container.isFirebaseAvailable || uid.isBlank()) return flowOf(null)
        return container.productionRepository.observeQueueTicket(gameId, uid).catch { e ->
            if (e is CancellationException) throw e
            if (e is FirebaseFirestoreException) emit(null) else throw e
        }
    }

    fun cancelOnlineMatchmaking(gameId: GameId, isTimeout: Boolean = false) {
        if (!container.isFirebaseAvailable) return
        viewModelScope.launch {
            container.productionRepository.cancelMatchmaking(gameId, isTimeout)
        }
    }

    fun observeActiveMatch(matchId: String): Flow<MatchSessionDoc?> {
        if (!container.isFirebaseAvailable || matchId.isBlank()) return flowOf(null)
        return container.productionRepository.observeActiveMatch(matchId)
            .onEach { doc ->
                if (doc?.status == "CANCELLED") {
                    container.productionRepository.refundCancelledMatchIfNeeded(matchId)
                }
            }
            .catch { e ->
                if (e is CancellationException) throw e
                if (e is FirebaseFirestoreException) emit(null) else throw e
            }
    }

    fun observeMatchEvents(matchId: String): Flow<List<MatchEventDoc>> {
        if (!container.isFirebaseAvailable || matchId.isBlank()) return flowOf(emptyList())
        return container.productionRepository.observeMatchEvents(matchId).catch { e ->
            if (e is CancellationException) throw e
            if (e is FirebaseFirestoreException) emit(emptyList()) else throw e
        }
    }

    fun setOnlineMatchReady(matchId: String, isHost: Boolean) {
        if (!container.isFirebaseAvailable) return
        viewModelScope.launch {
            container.productionRepository.setMatchReady(matchId, isHost)
                .onFailure { _statusBanner.value = it.localizedMessage }
        }
    }

    fun cancelPreparingMatch(matchId: String) {
        if (!container.isFirebaseAvailable) return
        viewModelScope.launch {
            container.productionRepository.cancelPreparingMatch(matchId)
        }
    }

    fun publishOnlineScore(matchId: String, isHost: Boolean, myScore: Int, seq: Long) {
        if (!container.isFirebaseAvailable || matchId.isBlank()) return
        viewModelScope.launch {
            container.productionRepository.publishMatchScore(matchId, isHost, myScore, seq)
        }
    }

    fun publishOnlineEvent(
        matchId: String,
        participantUids: List<String>,
        eventType: String,
        seq: Long,
        score: Int,
        payload: String
    ) {
        if (!container.isFirebaseAvailable || matchId.isBlank()) return
        viewModelScope.launch {
            container.productionRepository.publishMatchEvent(matchId, participantUids, eventType, seq, score, payload)
        }
    }

    // --- Cloud WebRTC Audio Call Signaling ---

    fun observeCallSession(callId: String): Flow<CallSessionDoc?> {
        if (!container.isFirebaseAvailable || callId.isBlank()) return flowOf(null)
        return container.productionRepository.observeCallSession(callId).catch { e ->
            if (e is CancellationException) throw e
            if (e is FirebaseFirestoreException) emit(null) else throw e
        }
    }

    fun observeCallIceCandidates(callId: String): Flow<List<IceCandidateDoc>> {
        if (!container.isFirebaseAvailable || callId.isBlank()) return flowOf(emptyList())
        return container.productionRepository.observeCallIceCandidates(callId).catch { e ->
            if (e is CancellationException) throw e
            if (e is FirebaseFirestoreException) emit(emptyList()) else throw e
        }
    }

    fun createCallSession(
        callId: String,
        calleeId: String,
        callerName: String,
        calleeName: String,
        sdpOffer: String?,
        onResult: (Result<Unit>) -> Unit = {}
    ) {
        if (!container.isFirebaseAvailable) return
        viewModelScope.launch {
            val res = container.productionRepository.createCallSession(callId, calleeId, callerName, calleeName, sdpOffer)
            res.onFailure { _statusBanner.value = it.localizedMessage }
            onResult(res)
        }
    }

    fun updateCallOffer(callId: String, sdpOffer: String) {
        if (!container.isFirebaseAvailable || callId.isBlank()) return
        viewModelScope.launch {
            container.productionRepository.updateCallSessionOffer(callId, sdpOffer)
        }
    }

    fun answerCallSession(callId: String, sdpAnswer: String) {
        if (!container.isFirebaseAvailable || callId.isBlank()) return
        viewModelScope.launch {
            container.productionRepository.answerCallSession(callId, sdpAnswer)
                .onFailure { _statusBanner.value = it.localizedMessage }
        }
    }

    fun sendCallIceCandidate(
        callId: String,
        participantUids: List<String>,
        sdpMid: String,
        sdpMLineIndex: Int,
        candidate: String
    ) {
        if (!container.isFirebaseAvailable || callId.isBlank()) return
        viewModelScope.launch {
            container.productionRepository.sendCallIceCandidate(callId, participantUids, sdpMid, sdpMLineIndex, candidate)
        }
    }

    fun updateCallSessionStatus(callId: String, status: String, endReason: String? = null) {
        if (!container.isFirebaseAvailable || callId.isBlank()) return
        viewModelScope.launch {
            withContext(NonCancellable) {
                container.productionRepository.updateCallSessionStatus(callId, status, endReason)
            }
        }
    }

    fun declineIncomingCall(callId: String) {
        if (_incomingCall.value?.id == callId) {
            _incomingCall.value = null
        }
        updateCallSessionStatus(callId, "REJECTED", "Declined")
    }

    suspend fun prepareCloudSignOut() {
        _transferRecipientPreview.value = null
        _transferPreviewLoading.value = false
        _transferPreviewError.value = null
        _adminPagedUsers.value = emptyList()
        _adminUsersHasMore.value = false
        _adminUsersLoading.value = false
        _adminUsersError.value = null
        adminLastCursor = null
        _lastOnlineSettlement.value = null
        _registrationDiagnostic.value = RegistrationDiagnostic()
        if (!container.isFirebaseAvailable) return
        withContext(NonCancellable) {
            container.productionRepository.setPresenceOnline(false)
            container.productionRepository.clearLocalRoomSessionOnSignOut()
        }
    }

    fun clearLocalOnSignOut() {
        if (!container.isFirebaseAvailable) return
        viewModelScope.launch {
            prepareCloudSignOut()
        }
    }

    fun recoverPassword(identifier: String, recoveryKey: String, newPassword: String, onSuccess: () -> Unit) {
        viewModelScope.launch {
            container.authRepository.recoverPasswordWithKey(identifier, recoveryKey, newPassword)
                .onSuccess {
                    _statusBanner.value = if (uiState.value.language == AppLanguage.AR) "تمت إعادة تعيين كلمة المرور" else "Password reset complete"
                    onSuccess()
                }
                .onFailure { _statusBanner.value = it.message }
        }
    }

    fun changePassword(currentPassword: String, newPassword: String, onSuccess: () -> Unit) {
        val uid = uiState.value.currentUser?.id ?: return
        viewModelScope.launch {
            container.authRepository.changePassword(uid, currentPassword, newPassword)
                .onSuccess {
                    _statusBanner.value = if (uiState.value.language == AppLanguage.AR) "تم تغيير كلمة المرور" else "Password updated"
                    onSuccess()
                }
                .onFailure { _statusBanner.value = it.message }
        }
    }

    fun regenerateRecoveryKey() {
        val uid = uiState.value.currentUser?.id ?: return
        viewModelScope.launch {
            container.authRepository.regenerateRecoveryKey(uid)
                .onSuccess { _lastRecoveryKey.value = it }
                .onFailure { _statusBanner.value = it.message }
        }
    }

    fun updateProfile(displayNameAr: String, displayNameEn: String, email: String, phone: String, favoriteGame: GameId) {
        val user = uiState.value.currentUser ?: return
        viewModelScope.launch {
            container.userRepository.updateProfile(user.id, displayNameAr, displayNameEn, email, phone, favoriteGame, user.avatarMediaId)
                .onSuccess {
                    if (!_cloudAuthUid.value.isNullOrBlank() && container.isFirebaseAvailable) {
                        container.productionRepository.updateCloudProfile(
                            displayName = displayNameEn.ifBlank { displayNameAr },
                            phone = phone,
                            favoriteGame = favoriteGame,
                            photoUrl = null
                        )
                    }
                    _statusBanner.value = if (uiState.value.language == AppLanguage.AR) "تم حفظ الملف الشخصي" else "Profile saved"
                }
                .onFailure { _statusBanner.value = it.message }
        }
    }

    fun uploadPlayerAvatar(uri: Uri, onComplete: (Result<Unit>) -> Unit = {}) {
        val user = uiState.value.currentUser ?: return
        val isAr = uiState.value.language == AppLanguage.AR
        viewModelScope.launch {
            if (container.isFirebaseAvailable && !_cloudAuthUid.value.isNullOrBlank()) {
                container.productionRepository.uploadAvatarPhoto(
                    context = container.appContext,
                    uri = uri,
                    previousStoragePath = user.photoStoragePath.ifBlank { null }
                ).onSuccess { (downloadUrl, storagePath) ->
                    container.cmsRepository.importMediaFromUri(
                        adminToken = null,
                        allowPlayerAvatar = true,
                        uri = uri,
                        titleAr = "صورة ${user.username}",
                        titleEn = "${user.username} Avatar",
                        placement = MediaPlacement.AVATAR,
                        targetId = user.id,
                        remoteUrl = downloadUrl,
                        storagePath = storagePath
                    )
                    _statusBanner.value = if (isAr) "تم رفع وتحديث الصورة الشخصية سحابياً" else "Avatar uploaded & synced"
                    onComplete(Result.success(Unit))
                }.onFailure { err ->
                    _statusBanner.value = err.localizedMessage ?: if (isAr) "فشل رفع الصورة الشخصية" else "Avatar upload failed"
                    onComplete(Result.failure(err))
                }
            } else {
                container.cmsRepository.importMediaFromUri(
                    adminToken = null, allowPlayerAvatar = true, uri = uri,
                    titleAr = "صورة ${user.username}", titleEn = "${user.username} Avatar",
                    placement = MediaPlacement.AVATAR, targetId = user.id
                ).onSuccess {
                    _statusBanner.value = if (isAr) "تم تحديث الصورة الشخصية" else "Avatar updated"
                    onComplete(Result.success(Unit))
                }.onFailure { err ->
                    _statusBanner.value = err.message
                    onComplete(Result.failure(err))
                }
            }
        }
    }

    fun revokeSession(sessionId: String) {
        viewModelScope.launch { container.authRepository.revokeSession(sessionId) }
    }

    // --- Referral ---
    fun redeemReferralCode(code: String) {
        val uid = uiState.value.currentUser?.id ?: return
        viewModelScope.launch {
            container.referralRepository.redeemReferralCode(uid, code)
                .onSuccess { rec ->
                    val pts = SypCurrencyFormatter.formatClubPoints(rec.inviteeReward, uiState.value.language)
                    _statusBanner.value = if (uiState.value.language == AppLanguage.AR)
                        "تم تفعيل رمز الإحالة (+$pts)" else "Referral applied (+$pts)"
                }
                .onFailure { _statusBanner.value = it.message }
        }
    }

    // --- Wallet & Gameplay ---
    fun simulatePackagePurchase(pkg: PointPackage) {
        if ((container.isFirebaseAvailable && !_cloudAuthUid.value.isNullOrBlank()) || !BuildConfig.DEBUG) {
            requestSimulatedTestTopUp(
                amount = pkg.points + pkg.bonusPoints,
                note = "SANDBOX package request: ${pkg.titleEn}"
            )
            return
        }
        val uid = uiState.value.currentUser?.id ?: return
        viewModelScope.launch {
            container.walletRepository.simulateTestPackagePurchase(uid, pkg)
                .onSuccess { tx ->
                    val pts = SypCurrencyFormatter.formatClubPoints(tx.amount, uiState.value.language)
                    _statusBanner.value = if (uiState.value.language == AppLanguage.AR)
                        "شحن تجريبي (CLUB POINTS): +$pts" else "Sandbox credit: +$pts"
                }
                .onFailure { _statusBanner.value = it.message }
        }
    }

    fun requestSimulatedTestTopUp(amount: Int, note: String) {
        val uid = uiState.value.currentUser?.id ?: return
        val isAr = uiState.value.language == AppLanguage.AR
        if (amount <= 0) {
            _statusBanner.value = if (isAr) "أدخل مبلغاً صحيحاً موجباً" else "Enter a valid positive amount"
            return
        }
        viewModelScope.launch {
            val formatted = SypCurrencyFormatter.formatClubPoints(amount, uiState.value.language)
            if (container.isFirebaseAvailable && !_cloudAuthUid.value.isNullOrBlank()) {
                container.productionRepository.submitCloudTestTopUpRequest(amount, note)
                    .onSuccess {
                        _statusBanner.value = if (isAr)
                            "تم إرسال طلب شحن ($formatted) بانتظار موافقة المشرف المالي"
                        else
                            "Submitted CLUB POINTS top-up ($formatted) pending Finance Admin approval"
                    }
                    .onFailure { _statusBanner.value = it.localizedMessage }
            } else {
                container.walletRepository.submitShamCashVerification(amount, "[SANDBOX_TOPUP] ${note.ifBlank { "Sandbox top-up" }}")
                    .onSuccess { tx ->
                        _statusBanner.value = if (isAr)
                            "تم تسجيل طلب الشحن التجريبي (${tx.txRef}) للمراجعة"
                        else
                            "Logged sandbox top-up request (${tx.txRef}) for Admin review"
                    }
                    .onFailure { _statusBanner.value = it.message }
            }
        }
    }

    fun clearTransferPreview() {
        _transferRecipientPreview.value = null
        _transferPreviewError.value = null
        _transferPreviewLoading.value = false
    }

    fun lookupTransferRecipient(query: String) {
        val uid = uiState.value.currentUser?.id ?: return
        val isAr = uiState.value.language == AppLanguage.AR
        val clean = query.trim()
        if (clean.isBlank()) {
            _transferRecipientPreview.value = null
            _transferPreviewError.value = if (isAr) "أدخل اسم المستخدم أو معرّف الحساب" else "Enter recipient @username or UID"
            return
        }
        viewModelScope.launch {
            _transferPreviewLoading.value = true
            _transferPreviewError.value = null
            if (container.isFirebaseAvailable && !_cloudAuthUid.value.isNullOrBlank()) {
                container.productionRepository.resolveCloudTransferRecipient(clean)
                    .onSuccess { preview ->
                        _transferRecipientPreview.value = preview
                        _transferPreviewError.value = if (!preview.hasWallet) {
                            if (isAr) "حساب المستلم لا يمتلك محفظة نقاط بعد" else "Recipient wallet is not initialized yet"
                        } else null
                    }
                    .onFailure { err ->
                        _transferRecipientPreview.value = null
                        _transferPreviewError.value = err.localizedMessage ?: if (isAr) "تعذر العثور على المستلم" else "Recipient lookup failed"
                    }
            } else {
                val handle = clean.removePrefix("@")
                val target = uiState.value.allPlayers.firstOrNull { p ->
                    !p.isBot && p.id != OFFICIAL_SUPPORT_USER_ID && p.id != uid && (
                        p.id == clean ||
                            p.username.equals(handle, ignoreCase = true) ||
                            p.email.equals(clean, ignoreCase = true)
                        )
                }
                if (target != null) {
                    _transferRecipientPreview.value = TransferRecipientPreview(
                        uid = target.id,
                        username = target.username,
                        displayName = if (isAr) target.displayNameAr else target.displayNameEn,
                        avatarTag = target.avatarTag,
                        photoUrl = target.photoUrl,
                        accountStatus = target.accountStatus.name,
                        hasWallet = true
                    )
                } else {
                    _transferRecipientPreview.value = null
                    _transferPreviewError.value = if (isAr) "لم يتم العثور على مستلم مؤهل" else "No eligible recipient found"
                }
            }
            _transferPreviewLoading.value = false
        }
    }

    fun executeInternalTestTransfer(
        recipientInput: String,
        amount: Int,
        note: String,
        idempotencyKey: String? = null
    ) {
        val uid = uiState.value.currentUser?.id ?: return
        val isAr = uiState.value.language == AppLanguage.AR
        val clean = recipientInput.trim()
        val handle = clean.removePrefix("@")
        val preview = _transferRecipientPreview.value?.takeIf {
            it.uid == clean || it.username.equals(handle, ignoreCase = true)
        }
        val localTarget = uiState.value.allPlayers.firstOrNull { p ->
            !p.isBot && p.id != OFFICIAL_SUPPORT_USER_ID && p.id != uid && (
                p.id == clean ||
                    p.username.equals(handle, ignoreCase = true) ||
                    p.email.equals(clean, ignoreCase = true)
                )
        }
        val isCloud = container.isFirebaseAvailable && !_cloudAuthUid.value.isNullOrBlank()
        if (!isCloud && preview == null && localTarget == null) {
            _statusBanner.value = if (isAr)
                "لم يتم العثور على حساب مستلم مؤهل بهذا المعرّف أو الاسم"
            else
                "No eligible player account found matching that ID or username"
            return
        }
        if (preview != null && !preview.hasWallet && isCloud) {
            _statusBanner.value = if (isAr)
                "لا يمكن التحويل قبل تهيئة محفظة المستلم"
            else
                "Cannot transfer until recipient wallet is initialized"
            return
        }
        val resolvedUid = preview?.uid ?: localTarget?.id.orEmpty()
        val resolvedLabel = (preview?.username ?: localTarget?.username ?: handle).ifBlank { clean }
        val key = idempotencyKey?.trim()?.takeIf { it.isNotBlank() }
            ?: UUID.randomUUID().toString().replace("-", "").take(24)

        viewModelScope.launch {
            val formattedPts = SypCurrencyFormatter.formatClubPoints(amount, uiState.value.language)
            if (isCloud) {
                container.productionRepository.internalCloudTestTransfer(
                    toUid = resolvedUid,
                    recipientQuery = clean,
                    amount = amount,
                    note = note,
                    idempotencyKey = key
                ).onSuccess {
                    _transferRecipientPreview.value = null
                    _transferPreviewError.value = null
                    _statusBanner.value = if (isAr)
                        "تم تحويل $formattedPts إلى @$resolvedLabel"
                    else
                        "Transferred $formattedPts to @$resolvedLabel"
                }.onFailure { err ->
                    _statusBanner.value = err.localizedMessage
                }
            } else {
                val targetId = resolvedUid.ifBlank { return@launch }
                container.walletRepository.internalTestTransfer(uid, targetId, amount, note)
                    .onSuccess {
                        _transferRecipientPreview.value = null
                        _transferPreviewError.value = null
                        _statusBanner.value = if (isAr)
                            "تم تحويل $formattedPts إلى @$resolvedLabel"
                        else
                            "Transferred $formattedPts to @$resolvedLabel"
                    }
                    .onFailure { _statusBanner.value = it.message }
            }
        }
    }

    fun loadAdminUsersPage(reset: Boolean = false) {
        if (_adminUsersLoading.value) return
        val state = uiState.value
        viewModelScope.launch {
            _adminUsersLoading.value = true
            _adminUsersError.value = null
            if (!container.isFirebaseAvailable || _cloudAuthUid.value.isNullOrBlank()) {
                _adminPagedUsers.value = state.allPlayers.filter { !it.isBot && it.id != OFFICIAL_SUPPORT_USER_ID }
                _adminUsersHasMore.value = false
                _adminUsersLoading.value = false
                return@launch
            }
            if (reset) {
                adminLastCursor = null
            }
            container.productionRepository.fetchAdminUsersPage(
                lastCursor = if (reset) null else adminLastCursor,
                pageSize = 50L
            ).onSuccess { page ->
                adminLastCursor = page.lastSnapshot
                _adminUsersHasMore.value = page.hasMore
                _adminPagedUsers.value = if (reset) {
                    page.users
                } else {
                    (_adminPagedUsers.value + page.users).distinctBy { it.id }
                }
            }.onFailure { err ->
                _adminUsersError.value = err.localizedMessage ?: "Failed to load users"
            }
            _adminUsersLoading.value = false
        }
    }

    fun attemptBlockedWithdraw() {
        val uid = uiState.value.currentUser?.id ?: return
        viewModelScope.launch {
            container.walletRepository.attemptWithdrawToCash(uid, 100)
                .onFailure { _statusBanner.value = it.message }
            if (container.isFirebaseAvailable && !_cloudAuthUid.value.isNullOrBlank()) {
                container.productionRepository.attemptRealWithdrawalBlocked(100)
                    .onFailure { err -> _statusBanner.value = err.localizedMessage ?: _statusBanner.value }
            }
        }
    }

    fun attemptBlockedTransfer() {
        val uid = uiState.value.currentUser?.id ?: return
        val targetId = uiState.value.allPlayers.firstOrNull { it.id != uid && !it.isBot }?.id ?: uid
        viewModelScope.launch {
            container.walletRepository.attemptTransferBetweenUsers(uid, targetId, 100)
                .onFailure { _statusBanner.value = it.message }
        }
    }

    fun executeAuditedLuckDraw(
        gameId: GameId, prefixAr: String, prefixEn: String, onOutcome: (Result<LuckAttemptRecord>) -> Unit
    ) {
        val uid = uiState.value.currentUser?.id ?: return
        viewModelScope.launch {
            val res = container.luckRepository.executeLuckDraw(uid, gameId, prefixAr, prefixEn)
            res.onFailure { _statusBanner.value = it.message }
            onOutcome(res)
        }
    }

    fun settleSkillMatch(
        gameId: GameId, mode: GameMode, playStyle: PlayStyle, opponentName: String,
        opponentIsBot: Boolean, opponentRating: Int, playerScore: Int, opponentScore: Int
    ): MatchRecord? {
        val state = uiState.value
        val user = state.currentUser ?: return null
        val matchSessionId = state.activeMatchSetup.matchSessionId
        if (!matchSessionId.isNullOrBlank()) {
            if (matchSessionId in settledOnlineMatchIds || !inFlightOnlineMatchSubmissions.add(matchSessionId)) {
                return null
            }
            _lastOnlineSettlement.value = null
        }
        val game = state.games.firstOrNull { it.id == gameId }
        val entryFee = if (mode == GameMode.PRACTICE) 0 else (game?.entryFeeDemo ?: 100)
        val won = playerScore > opponentScore
        val draw = playerScore == opponentScore
        val payout = CompetitionEconomy.calculateMatchPayout(entryFee, state.economyConfig)
        val eloDelta = if (mode == GameMode.RANKED) {
            CompetitionEconomy.calculateEloDelta(user.eloRating, opponentRating, if (won) 1.0 else if (draw) 0.5 else 0.0)
        } else 0
        val txRef = if (!matchSessionId.isNullOrBlank()) {
            "TX-ONLINE-${matchSessionId.take(16)}"
        } else {
            "TX-M-${UUID.randomUUID().toString().take(8).uppercase()}"
        }
        val record = MatchRecord(
            UUID.randomUUID().toString(), txRef, gameId, mode, playStyle, opponentName, opponentIsBot, opponentRating,
            playerScore, opponentScore, won, draw, entryFee, payout.totalPool,
            if (mode == GameMode.PRACTICE) 0 else payout.platformCommission,
            if (mode == GameMode.PRACTICE) 0 else payout.winnerReward, eloDelta, System.currentTimeMillis()
        )
        val isOnlineCloudMatch = !matchSessionId.isNullOrBlank() && container.isFirebaseAvailable
        viewModelScope.launch {
            if (isOnlineCloudMatch) {
                container.productionRepository.settleOnlineMatch(
                    matchId = matchSessionId!!,
                    myFinalScore = playerScore,
                    opponentFinalScore = opponentScore,
                    isHost = state.activeMatchSetup.isHost
                ).onSuccess { outcome ->
                    inFlightOnlineMatchSubmissions.remove(matchSessionId)
                    _lastOnlineSettlement.value = outcome
                    when (outcome) {
                        is OnlineMatchSettlementResult.Settled -> {
                            settledOnlineMatchIds.add(matchSessionId)
                            val actualWon = outcome.winnerUid == user.id
                            val actualDraw = outcome.draw
                            val actualRecord = record.copy(
                                won = actualWon,
                                draw = actualDraw,
                                platformCommission = outcome.platformFee,
                                winnerReward = outcome.winnerReward
                            )
                            container.matchRepository.saveMatchRecord(actualRecord)
                            container.matchRepository.recordMatchForGameStats(user.id, actualRecord)
                            if (gameId == GameId.BRAIN_DUEL) container.rewardsRepository.incrementMissionProgress("mis_d1", 1)
                            if (gameId == GameId.TANK_BATTLE) container.rewardsRepository.incrementMissionProgress("mis_d2", 1)
                            if (actualWon) container.rewardsRepository.incrementMissionProgress("mis_w1", 1)
                        }
                        is OnlineMatchSettlementResult.Cancelled -> {
                            settledOnlineMatchIds.add(matchSessionId)
                        }
                        is OnlineMatchSettlementResult.AwaitingConfirmation -> {
                            _statusBanner.value = if (state.language == AppLanguage.AR)
                                "تم إرسال نتيجتك — بانتظار تأكيد الخصم لتوزيع الجائزة"
                            else
                                "Result submitted — awaiting opponent confirmation"
                        }
                        is OnlineMatchSettlementResult.Disputed -> {
                            settledOnlineMatchIds.add(matchSessionId)
                            _statusBanner.value = if (state.language == AppLanguage.AR)
                                "تعارض في نتائج المباراة — تم تجميد الحصيلة لمراجعة الإدارة"
                            else
                                "Result mismatch detected — match frozen for admin dispute review"
                        }
                    }
                }.onFailure { err ->
                    inFlightOnlineMatchSubmissions.remove(matchSessionId)
                    _statusBanner.value = err.localizedMessage
                }
            } else {
                container.matchRepository.saveMatchRecord(record)
                container.matchRepository.recordMatchForGameStats(user.id, record)
                container.walletRepository.recordMatchSettlement(txRef, gameId, mode, entryFee, won, draw, payout.platformCommission, payout.winnerReward)
                container.userRepository.addXpAndRecordMatch(won, draw, eloDelta, if (won) 120 else if (draw) 65 else 40)
                if (gameId == GameId.BRAIN_DUEL) container.rewardsRepository.incrementMissionProgress("mis_d1", 1)
                if (gameId == GameId.TANK_BATTLE) container.rewardsRepository.incrementMissionProgress("mis_d2", 1)
                if (won) container.rewardsRepository.incrementMissionProgress("mis_w1", 1)
            }
        }
        if (won) playSfx(SfxCue.VICTORY) else playSfx(SfxCue.DEFEAT)
        return record
    }

    fun claimOnlineMatchTimeout(matchId: String) {
        if (!container.isFirebaseAvailable || matchId.isBlank()) return
        viewModelScope.launch {
            container.productionRepository.claimMatchTimeoutResolution(matchId)
                .onSuccess { outcome ->
                    _lastOnlineSettlement.value = outcome
                    if (outcome is OnlineMatchSettlementResult.Settled || outcome is OnlineMatchSettlementResult.Cancelled) {
                        settledOnlineMatchIds.add(matchId)
                    }
                    _statusBanner.value = if (uiState.value.language == AppLanguage.AR)
                        "تمت معالجة انتهاء مهلة التأكيد"
                    else
                        "Confirmation timeout resolution completed"
                }
                .onFailure { err ->
                    _statusBanner.value = err.localizedMessage
                }
        }
    }

    fun purchaseOrEquipUpgrade(upgradeId: String) {
        val state = uiState.value
        val user = state.currentUser ?: return
        viewModelScope.launch {
            container.gameCatalogRepository.purchaseOrEquipUpgrade(upgradeId, user.level, state.wallet.availablePoints)
                .onFailure { _statusBanner.value = it.message }
        }
    }

    fun upgradeItemNextLevel(upgradeId: String) {
        val state = uiState.value
        val user = state.currentUser ?: return
        viewModelScope.launch {
            container.gameCatalogRepository.upgradeItemToNextTier(upgradeId, user.level, state.wallet.availablePoints)
                .onSuccess { item ->
                    val tier = UpgradeTierLevel.fromLevel(item.currentLevel)
                    _statusBanner.value = if (uiState.value.language == AppLanguage.AR)
                        "تمت الترقية إلى ${tier.titleAr} (المستوى ${item.currentLevel})"
                    else
                        "Upgraded to ${tier.titleEn} (Level ${item.currentLevel})"
                }
                .onFailure { _statusBanner.value = it.message }
        }
    }

    fun toggleEquipItem(upgradeId: String) {
        viewModelScope.launch {
            container.gameCatalogRepository.toggleEquipUpgrade(upgradeId)
                .onFailure { _statusBanner.value = it.message }
        }
    }

    fun updateControlSettings(settings: ControlSettings) {
        viewModelScope.launch { container.settingsRepository.updateControlSettings(settings) }
    }

    fun setGraphicsQuality(quality: GraphicsQuality) {
        viewModelScope.launch { container.settingsRepository.setGraphicsQuality(quality) }
    }

    fun claimDailyLogin() {
        viewModelScope.launch {
            if (container.settingsRepository.claimDailyLogin()) {
                val cfg = uiState.value.economyConfig
                container.walletRepository.recordRewardPayout(
                    "TX-DAILY-${System.currentTimeMillis() / 86_400_000L}",
                    TxType.DAILY_LOGIN_REWARD, cfg.dailyLoginPoints,
                    "مكافأة الدخول اليومي", "Daily Login Bonus", PointCategory.PROMO
                )
                container.userRepository.addXpAndRecordMatch(false, true, 0, cfg.dailyLoginXp)
                playSfx(SfxCue.REWARD_CELEBRATION)
                val pts = SypCurrencyFormatter.formatClubPoints(cfg.dailyLoginPoints, uiState.value.language)
                _statusBanner.value = "+$pts + ${cfg.dailyLoginXp} XP"
            }
        }
    }

    fun claimMission(missionId: String) {
        viewModelScope.launch {
            container.rewardsRepository.claimMission(missionId).onSuccess { m ->
                container.userRepository.addXpAndRecordMatch(false, true, 0, m.rewardXp)
                playSfx(SfxCue.REWARD_CELEBRATION)
                val pts = SypCurrencyFormatter.formatClubPoints(m.rewardPoints, uiState.value.language)
                _statusBanner.value = if (uiState.value.language == AppLanguage.AR) "تم استلام +$pts" else "Claimed +$pts!"
            }.onFailure { _statusBanner.value = it.message }
        }
    }

    fun submitShamCashEvidence(amountPoints: Int, evidenceNote: String) {
        viewModelScope.launch {
            container.walletRepository.submitShamCashVerification(amountPoints, evidenceNote)
                .onSuccess { tx ->
                    if (container.isFirebaseAvailable && !_cloudAuthUid.value.isNullOrBlank()) {
                        container.productionRepository.submitCloudShamCashRequest(tx)
                            .onFailure { err ->
                                _statusBanner.value = "Saved locally; cloud sync pending: ${err.localizedMessage}"
                                return@onSuccess
                            }
                    }
                    _statusBanner.value = "Logged (${tx.txRef}) — Admin review only"
                }
                .onFailure { _statusBanner.value = it.message }
        }
    }

    fun registerForTournament(tournamentId: String) {
        val username = uiState.value.currentUser?.username ?: return
        viewModelScope.launch {
            container.tournamentRepository.registerForTournament(tournamentId, username)
            _statusBanner.value = if (uiState.value.language == AppLanguage.AR) "تم تسجيلك في البطولة" else "Registered in tournament"
        }
    }

    // --- Protected Admin Portal Auth ---
    fun authenticateAdminPortal(identifier: String, password: String, role: AdminRole, onResult: (Result<UserSession>) -> Unit) {
        viewModelScope.launch {
            val res = container.authRepository.authenticateAdminPortal(identifier, password, role)
            res.onSuccess { session ->
                _adminManuallyExited.value = false
                withTimeoutOrNull(2_000) {
                    uiState.first {
                        it.activeAdminSession?.token == session.token &&
                            it.activeAdminRole != AdminRole.NONE
                    }
                }
            }
            res.onFailure { _statusBanner.value = it.message }
            onResult(res)
        }
    }

    fun reenterCloudAdminSession(onResult: (Result<Unit>) -> Unit = {}) {
        val snap = uiState.value
        val uid = snap.cloudAuthUid
        if (!container.isFirebaseAvailable || uid.isNullOrBlank()) {
            val err = SecurityException("Google Sign-In required")
            _statusBanner.value = err.message
            onResult(Result.failure(err))
            return
        }
        val repo = container.productionRepository
        val isOwner = repo.isCurrentUserBootstrappedOwner() ||
            (snap.platformInit?.superAdminUid?.isNotBlank() == true && snap.platformInit.superAdminUid == uid)
        val hasCloudAdmin = (snap.remoteAdminOperator?.active == true &&
            repo.parseAdminRole(snap.remoteAdminOperator.role) != AdminRole.NONE) ||
            (snap.remoteAdminOperator == null && isOwner)
        if (!hasCloudAdmin) {
            val err = SecurityException(
                if (snap.language == AppLanguage.AR) "الحساب الحالي لا يملك صلاحية مشغل سحابية نشطة"
                else "Current Google account does not hold an active cloud operator role"
            )
            _statusBanner.value = err.message
            onResult(Result.failure(err))
            return
        }
        viewModelScope.launch {
            _adminManuallyExited.value = false
            repo.syncCloudAccountToRoom(
                uid = uid,
                pub = snap.remotePublicProfile,
                priv = snap.remotePrivateProfile,
                wallet = snap.remoteWallet,
                adminOp = snap.remoteAdminOperator,
                grantAdminSession = true,
                platformInit = snap.platformInit,
                verifiedEmail = repo.currentUserVerifiedEmail()
            )
            onResult(Result.success(Unit))
        }
    }

    fun exitAdminRole() {
        _adminManuallyExited.value = true
        viewModelScope.launch { container.authRepository.exitAdminRole() }
    }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = MainViewModel(container) as T
    }
}

private data class Tuple4<A, B, C, D>(val a: A, val b: B, val c: C, val d: D)
private data class Tuple5<A, B, C, D, E>(val a: A, val b: B, val c: C, val d: D, val e: E)
