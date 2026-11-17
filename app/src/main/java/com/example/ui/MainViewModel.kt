package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.AppContainer
import com.example.domain.economy.CompetitionEconomy
import com.example.domain.model.*
import com.example.i18n.AppLanguage
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.util.UUID

data class MatchSetup(
    val gameId: GameId = GameId.BRAIN_DUEL,
    val mode: GameMode = GameMode.PRACTICE,
    val playStyle: PlayStyle = PlayStyle.TURN_BASED,
    val matchmakingKind: MatchmakingKind = MatchmakingKind.PRACTICE_MATCH,
    val bot: BotProfile? = null,
    val inviteCode: String = ""
)

data class ClubUiState(
    val language: AppLanguage = AppLanguage.AR,
    val currentUser: PlayerAccount? = null,
    val allPlayers: List<PlayerAccount> = emptyList(),
    val aiBots: List<BotProfile> = emptyList(),
    val games: List<GameCatalogItem> = emptyList(),
    val upgrades: List<UpgradeItem> = emptyList(),
    val questions: List<BrainQuestion> = emptyList(),
    val wallet: WalletSnapshot = WalletSnapshot(2500, 2500, 0, 3450, 950, 350),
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
    val statusBanner: String? = null
)

class MainViewModel(private val container: AppContainer) : ViewModel() {

    private val _activeMatchSetup = MutableStateFlow(MatchSetup())
    private val _statusBanner = MutableStateFlow<String?>(null)

    private val baseDataFlow = combine(
        container.settingsRepository.language,
        container.userRepository.currentUser,
        container.userRepository.allPlayers,
        container.userRepository.aiBots,
        container.gameCatalogRepository.games
    ) { lang, user, players, bots, games ->
        Tuple5(lang, user, players, bots, games)
    }

    private val economyDataFlow = combine(
        container.gameCatalogRepository.upgrades,
        container.gameCatalogRepository.questions,
        container.walletRepository.walletSnapshot,
        container.walletRepository.transactions,
        container.walletRepository.packages
    ) { upgrades, questions, wallet, txs, pkgs ->
        Tuple5(upgrades, questions, wallet, txs, pkgs)
    }

    private val metaDataFlow = combine(
        container.matchRepository.matchHistory,
        container.matchRepository.chanceHistory,
        container.rewardsRepository.missions,
        container.tournamentRepository.tournaments,
        container.adminRepository.promoBanners
    ) { matches, chanceHist, missions, tours, promos ->
        Tuple5(matches, chanceHist, missions, tours, promos)
    }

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
    ) { logs, econ, role, dailyClaimed, extras ->
        Tuple5(logs, econ, role, dailyClaimed, extras)
    }

    val uiState: StateFlow<ClubUiState> = combine(
        baseDataFlow,
        economyDataFlow,
        metaDataFlow,
        systemDataFlow
    ) { base, econ, meta, sys ->
        ClubUiState(
            language = base.a,
            currentUser = base.b,
            allPlayers = base.c,
            aiBots = base.d,
            games = base.e,
            upgrades = econ.a,
            questions = econ.b,
            wallet = econ.c,
            transactions = econ.d,
            packages = econ.e,
            matchHistory = meta.a,
            chanceHistory = meta.b,
            missions = meta.c,
            tournaments = meta.d,
            promoBanners = meta.e,
            auditLogs = sys.a,
            economyConfig = sys.b,
            activeAdminRole = sys.c,
            dailyLoginClaimed = sys.d,
            dailyScratchLeft = sys.e.a,
            dailySpinsLeft = sys.e.b,
            daily777Left = sys.e.c,
            activeMatchSetup = sys.e.d,
            statusBanner = sys.e.e
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ClubUiState()
    )

    fun clearBanner() {
        _statusBanner.value = null
    }

    fun toggleLanguage() {
        val next = if (uiState.value.language == AppLanguage.AR) AppLanguage.EN else AppLanguage.AR
        viewModelScope.launch { container.settingsRepository.setLanguage(next) }
    }

    fun setLanguage(lang: AppLanguage) {
        viewModelScope.launch { container.settingsRepository.setLanguage(lang) }
    }

    fun updateMatchSetup(setup: MatchSetup) {
        _activeMatchSetup.value = setup
    }

    fun settleSkillMatch(
        gameId: GameId,
        mode: GameMode,
        playStyle: PlayStyle,
        opponentName: String,
        opponentIsBot: Boolean,
        opponentRating: Int,
        playerScore: Int,
        opponentScore: Int
    ): MatchRecord? {
        val state = uiState.value
        val user = state.currentUser ?: return null
        val game = state.games.firstOrNull { it.id == gameId }
        val entryFee = if (mode == GameMode.PRACTICE) 0 else (game?.entryFeeDemo ?: 100)
        val won = playerScore > opponentScore
        val draw = playerScore == opponentScore

        val payout = CompetitionEconomy.calculateMatchPayout(entryFee, state.economyConfig)
        val eloDelta = if (mode == GameMode.RANKED) {
            val scoreFactor = when {
                won -> 1.0
                draw -> 0.5
                else -> 0.0
            }
            CompetitionEconomy.calculateEloDelta(user.eloRating, opponentRating, scoreFactor)
        } else 0

        val txRef = "TX-M-${UUID.randomUUID().toString().take(8).uppercase()}"
        val record = MatchRecord(
            id = UUID.randomUUID().toString(),
            txRef = txRef,
            gameId = gameId,
            mode = mode,
            playStyle = playStyle,
            opponentName = opponentName,
            opponentIsBot = opponentIsBot,
            opponentRating = opponentRating,
            playerScore = playerScore,
            opponentScore = opponentScore,
            won = won,
            draw = draw,
            entryFeePerPlayer = entryFee,
            totalPool = payout.totalPool,
            platformCommission = if (mode == GameMode.PRACTICE) 0 else payout.platformCommission,
            winnerReward = if (mode == GameMode.PRACTICE) 0 else payout.winnerReward,
            eloDelta = eloDelta,
            timestamp = System.currentTimeMillis()
        )

        viewModelScope.launch {
            container.matchRepository.saveMatchRecord(record)
            container.walletRepository.recordMatchSettlement(
                txRef = txRef,
                gameId = gameId,
                mode = mode,
                entryFee = entryFee,
                won = won,
                draw = draw,
                commission = payout.platformCommission,
                winnerReward = payout.winnerReward
            )
            val xpGain = if (won) 120 else if (draw) 65 else 40
            container.userRepository.addXpAndRecordMatch(won, draw, eloDelta, xpGain)
            if (gameId == GameId.BRAIN_DUEL) container.rewardsRepository.incrementMissionProgress("mis_d1", 1)
            if (gameId == GameId.TANK_BATTLE) container.rewardsRepository.incrementMissionProgress("mis_d2", 1)
            if (won) container.rewardsRepository.incrementMissionProgress("mis_w1", 1)
        }
        return record
    }

    fun recordChanceDemoOutcome(gameId: GameId, summaryAr: String, summaryEn: String, demoPointsWon: Int, consumeDaily: Boolean) {
        viewModelScope.launch {
            if (consumeDaily) {
                val ok = container.settingsRepository.consumeDailyAttempt(gameId)
                if (!ok) {
                    _statusBanner.value = if (uiState.value.language == AppLanguage.AR)
                        "استنفدت المحاولات المجانية اليومية لهذه اللعبة" else "Daily free attempts exhausted"
                    return@launch
                }
            }
            container.matchRepository.saveChanceHistory(
                ChanceHistoryEntry(
                    id = UUID.randomUUID().toString(),
                    gameId = gameId,
                    summaryAr = summaryAr,
                    summaryEn = summaryEn,
                    demoPointsWon = demoPointsWon,
                    timestamp = System.currentTimeMillis()
                )
            )
            if (demoPointsWon > 0) {
                container.walletRepository.recordRewardPayout(
                    txRef = "TX-CH-${UUID.randomUUID().toString().take(8)}",
                    type = TxType.MISSION_REWARD,
                    points = demoPointsWon,
                    descAr = "مكافأة ترفيه مجانية: $summaryAr",
                    descEn = "Free demo reward: $summaryEn"
                )
            }
        }
    }

    fun purchaseOrEquipUpgrade(upgradeId: String) {
        val state = uiState.value
        val user = state.currentUser ?: return
        viewModelScope.launch {
            val res = container.gameCatalogRepository.purchaseOrEquipUpgrade(
                upgradeId = upgradeId,
                currentLevel = user.level,
                currentBalance = state.wallet.availablePoints
            )
            if (res.isFailure) {
                _statusBanner.value = res.exceptionOrNull()?.message
            }
        }
    }

    fun claimDailyLogin() {
        viewModelScope.launch {
            val claimed = container.settingsRepository.claimDailyLogin()
            if (claimed) {
                container.walletRepository.recordRewardPayout(
                    txRef = "TX-DAILY-${System.currentTimeMillis() / 86_400_000L}",
                    type = TxType.DAILY_LOGIN_REWARD,
                    points = 150,
                    descAr = "مكافأة الدخول اليومي",
                    descEn = "Daily Login Bonus"
                )
                container.userRepository.addXpAndRecordMatch(won = false, draw = true, eloDelta = 0, xpGain = 80)
                _statusBanner.value = if (uiState.value.language == AppLanguage.AR) "+150 نقطة تجريبية + 80 XP" else "+150 Demo Points & +80 XP claimed!"
            }
        }
    }

    fun claimMission(missionId: String) {
        viewModelScope.launch {
            val res = container.rewardsRepository.claimMission(missionId)
            res.onSuccess { mission ->
                container.userRepository.addXpAndRecordMatch(won = false, draw = true, eloDelta = 0, xpGain = mission.rewardXp)
                _statusBanner.value = if (uiState.value.language == AppLanguage.AR)
                    "تم استلام +${mission.rewardPoints} نقطة" else "Claimed +${mission.rewardPoints} pts!"
            }.onFailure {
                _statusBanner.value = it.message
            }
        }
    }

    fun claimDemoPackage(pkg: PointPackage) {
        viewModelScope.launch {
            container.walletRepository.claimDemoPackage(pkg).onSuccess {
                _statusBanner.value = if (uiState.value.language == AppLanguage.AR)
                    "تمت إضافة باقة تجريبية (${pkg.points + pkg.bonusPoints} نقطة)" else "Demo package granted (+${pkg.points + pkg.bonusPoints} pts)"
            }
        }
    }

    fun submitShamCashEvidence(amountPoints: Int, evidenceNote: String) {
        viewModelScope.launch {
            container.walletRepository.submitShamCashVerification(amountPoints, evidenceNote)
                .onSuccess {
                    _statusBanner.value = if (uiState.value.language == AppLanguage.AR)
                        "تم تسجيل طلب المراجعة (${it.txRef}) بدون منح نقاط تلقائياً"
                    else "Verification request logged (${it.txRef}) — awaiting manual admin approval"
                }
                .onFailure { _statusBanner.value = it.message }
        }
    }

    fun registerForTournament(tournamentId: String) {
        val username = uiState.value.currentUser?.username ?: "KareemX"
        viewModelScope.launch {
            container.tournamentRepository.registerForTournament(tournamentId, username)
            _statusBanner.value = if (uiState.value.language == AppLanguage.AR)
                "تم تسجيلك في البطولة (وضع تجريبي)" else "Registered in tournament (Demo)"
        }
    }

    // --- Admin Actions ---
    fun authenticateAdmin(role: AdminRole, pin: String, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            val ok = container.authRepository.authenticateAdminRole(role, pin)
            if (ok) {
                container.adminRepository.logAdminAction(
                    actorName = uiState.value.currentUser?.username ?: "Admin",
                    actorRole = role,
                    actionAr = "تسجيل دخول لوحة الإدارة بدور ${role.titleAr}",
                    actionEn = "Authenticated Admin Portal as ${role.titleEn}",
                    targetId = role.name
                )
            }
            onResult(ok)
        }
    }

    fun exitAdminRole() {
        viewModelScope.launch { container.authRepository.exitAdminRole() }
    }

    fun adminToggleGame(game: GameCatalogItem) {
        val role = uiState.value.activeAdminRole
        if (role == AdminRole.NONE || role == AdminRole.MANAGER) return
        viewModelScope.launch {
            val updated = game.copy(enabled = !game.enabled)
            container.gameCatalogRepository.updateGameConfig(updated)
            container.adminRepository.logAdminAction(
                actorName = uiState.value.currentUser?.username ?: "Admin",
                actorRole = role,
                actionAr = "${if (updated.enabled) "تفعيل" else "تعطيل"} لعبة ${updated.titleAr}",
                actionEn = "${if (updated.enabled) "Enabled" else "Disabled"} game ${updated.titleEn}",
                targetId = updated.id.code
            )
        }
    }

    fun adminUpdateGameFees(game: GameCatalogItem, newEntry: Int, newReward: Int) {
        val role = uiState.value.activeAdminRole
        if (role != AdminRole.ADMIN && role != AdminRole.SUPER_ADMIN) return
        viewModelScope.launch {
            val updated = game.copy(entryFeeDemo = newEntry.coerceAtLeast(0), defaultRewardDemo = newReward.coerceAtLeast(0))
            container.gameCatalogRepository.updateGameConfig(updated)
            container.adminRepository.logAdminAction(
                actorName = uiState.value.currentUser?.username ?: "Admin",
                actorRole = role,
                actionAr = "تعديل رسوم ${game.titleAr} إلى $newEntry",
                actionEn = "Updated ${game.titleEn} entry fee to $newEntry",
                targetId = game.id.code
            )
        }
    }

    fun adminUpsertQuestion(question: BrainQuestion) {
        val role = uiState.value.activeAdminRole
        if (role == AdminRole.NONE) return
        viewModelScope.launch {
            container.gameCatalogRepository.upsertQuestion(question)
            container.adminRepository.logAdminAction(
                actorName = uiState.value.currentUser?.username ?: "Admin",
                actorRole = role,
                actionAr = "حفظ سؤال في بنك مبارزة العقول (${question.category.name})",
                actionEn = "Saved Brain Duel question (${question.category.name})",
                targetId = question.id
            )
        }
    }

    fun adminDeleteQuestion(questionId: String) {
        val role = uiState.value.activeAdminRole
        if (role != AdminRole.ADMIN && role != AdminRole.SUPER_ADMIN) return
        viewModelScope.launch {
            container.gameCatalogRepository.deleteQuestion(questionId)
            container.adminRepository.logAdminAction(
                actorName = uiState.value.currentUser?.username ?: "Admin",
                actorRole = role,
                actionAr = "حذف سؤال من بنك الأسئلة",
                actionEn = "Deleted question from bank",
                targetId = questionId
            )
        }
    }

    fun adminSaveEconomy(config: EconomyConfig) {
        val role = uiState.value.activeAdminRole
        if (role != AdminRole.SUPER_ADMIN) return
        viewModelScope.launch {
            container.adminRepository.updateEconomyConfig(
                config = config,
                actorName = uiState.value.currentUser?.username ?: "SuperAdmin",
                actorRole = role
            )
        }
    }

    fun adminReviewShamCash(txId: String, approve: Boolean) {
        val role = uiState.value.activeAdminRole
        if (role != AdminRole.SUPER_ADMIN && role != AdminRole.ADMIN) return
        viewModelScope.launch {
            container.walletRepository.reviewShamCashTransaction(txId, approve, role.name)
            container.adminRepository.logAdminAction(
                actorName = uiState.value.currentUser?.username ?: "Admin",
                actorRole = role,
                actionAr = if (approve) "موافقة على تحقق شام كاش تجريبي" else "رفض تحقق شام كاش",
                actionEn = if (approve) "Approved Sham Cash test verification" else "Rejected Sham Cash verification",
                targetId = txId
            )
        }
    }

    fun adminToggleSuspendPlayer(player: PlayerAccount) {
        val role = uiState.value.activeAdminRole
        if (role != AdminRole.ADMIN && role != AdminRole.SUPER_ADMIN) return
        viewModelScope.launch {
            container.userRepository.setPlayerSuspended(player.id, !player.isSuspended)
            container.adminRepository.logAdminAction(
                actorName = uiState.value.currentUser?.username ?: "Admin",
                actorRole = role,
                actionAr = "${if (!player.isSuspended) "تعليق" else "إعادة تفعيل"} حساب ${player.username}",
                actionEn = "${if (!player.isSuspended) "Suspended" else "Reactivated"} player ${player.username}",
                targetId = player.id
            )
        }
    }

    fun adminAdjustBalance(delta: Int, note: String) {
        val role = uiState.value.activeAdminRole
        if (role != AdminRole.SUPER_ADMIN) return
        viewModelScope.launch {
            container.walletRepository.adminAdjustBalance(
                playerId = "player_current",
                delta = delta,
                reasonAr = "تعديل إداري للرصيد: $note",
                reasonEn = "Admin balance adjustment: $note"
            )
            container.adminRepository.logAdminAction(
                actorName = uiState.value.currentUser?.username ?: "SuperAdmin",
                actorRole = role,
                actionAr = "تعديل رصيد تجريبي بمقدار $delta نقطة",
                actionEn = "Adjusted demo balance by $delta points",
                targetId = "player_current"
            )
        }
    }

    fun adminUpsertPromo(banner: PromoBanner) {
        val role = uiState.value.activeAdminRole
        if (role == AdminRole.NONE) return
        viewModelScope.launch {
            container.adminRepository.upsertPromoBanner(
                banner = banner,
                actorName = uiState.value.currentUser?.username ?: "Manager",
                actorRole = role
            )
        }
    }

    fun adminCreateTournament(tournament: TournamentItem) {
        val role = uiState.value.activeAdminRole
        if (role != AdminRole.ADMIN && role != AdminRole.SUPER_ADMIN) return
        viewModelScope.launch {
            container.tournamentRepository.upsertTournament(tournament)
            container.adminRepository.logAdminAction(
                actorName = uiState.value.currentUser?.username ?: "Admin",
                actorRole = role,
                actionAr = "إنشاء بطولة: ${tournament.titleAr}",
                actionEn = "Created tournament: ${tournament.titleEn}",
                targetId = tournament.id
            )
        }
    }

    fun adminPublishTournamentWinner(tournamentId: String, winner: String) {
        val role = uiState.value.activeAdminRole
        if (role != AdminRole.ADMIN && role != AdminRole.SUPER_ADMIN) return
        viewModelScope.launch {
            container.tournamentRepository.publishTournamentWinner(tournamentId, winner)
            container.adminRepository.logAdminAction(
                actorName = uiState.value.currentUser?.username ?: "Admin",
                actorRole = role,
                actionAr = "اعتماد بطل البطولة: $winner",
                actionEn = "Published tournament champion: $winner",
                targetId = tournamentId
            )
        }
    }

    fun adminUpsertUpgradePrice(upgrade: UpgradeItem, newPrice: Int, available: Boolean) {
        val role = uiState.value.activeAdminRole
        if (role != AdminRole.ADMIN && role != AdminRole.SUPER_ADMIN) return
        viewModelScope.launch {
            container.gameCatalogRepository.upsertUpgradeConfig(upgrade.copy(pricePoints = newPrice, available = available))
            container.adminRepository.logAdminAction(
                actorName = uiState.value.currentUser?.username ?: "Admin",
                actorRole = role,
                actionAr = "تعديل سعر تطوير ${upgrade.nameAr} إلى $newPrice",
                actionEn = "Updated ${upgrade.nameEn} price to $newPrice",
                targetId = upgrade.id
            )
        }
    }

    fun adminUpsertPackage(pkg: PointPackage) {
        val role = uiState.value.activeAdminRole
        if (role != AdminRole.SUPER_ADMIN) return
        viewModelScope.launch {
            container.walletRepository.upsertPackage(pkg)
            container.adminRepository.logAdminAction(
                actorName = uiState.value.currentUser?.username ?: "SuperAdmin",
                actorRole = role,
                actionAr = "تحديث باقة نقاط (${pkg.points} + ${pkg.bonusPoints})",
                actionEn = "Updated point package (${pkg.points} + ${pkg.bonusPoints})",
                targetId = pkg.id
            )
        }
    }

    fun adminUpsertMission(mission: MissionItem) {
        val role = uiState.value.activeAdminRole
        if (role == AdminRole.NONE) return
        viewModelScope.launch {
            container.rewardsRepository.upsertMission(mission)
            container.adminRepository.logAdminAction(
                actorName = uiState.value.currentUser?.username ?: "Manager",
                actorRole = role,
                actionAr = "تحديث مهمة: ${mission.titleAr}",
                actionEn = "Updated mission: ${mission.titleEn}",
                targetId = mission.id
            )
        }
    }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = MainViewModel(container) as T
    }
}

private data class Tuple5<A, B, C, D, E>(val a: A, val b: B, val c: C, val d: D, val e: E)
