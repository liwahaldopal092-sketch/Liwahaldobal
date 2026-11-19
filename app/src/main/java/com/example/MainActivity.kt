package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.domain.model.GameCatalogItem
import com.example.domain.model.GameId
import com.example.i18n.LocalStrings
import com.example.ui.ClubUiState
import com.example.ui.MainViewModel
import com.example.ui.components.EsportsScreenBackground
import com.example.ui.components.MatchmakingDialog
import com.example.ui.components.TopPlayerHudBar
import com.example.ui.screens.*
import com.example.ui.theme.*

object Routes {
    const val HOME = "home"
    const val GAMES = "games"
    const val RANKED = "ranked"
    const val MESSAGES = "messages"
    const val CHAT_THREAD = "chat_thread/{conversationId}"
    const val FRIENDS = "friends"
    const val NOTIFICATIONS = "notifications"
    const val WALLET = "wallet"
    const val REWARDS = "rewards"
    const val PROFILE = "profile"
    const val AUTH = "auth"
    const val ACCOUNT_SECURITY = "account_security"
    const val BRAIN_DUEL = "game_brain_duel"
    const val TANK_BATTLE = "game_tank_battle"
    const val TANK_SHOP = "game_tank_shop"
    const val ARENA_FIGHT = "game_arena_fight"
    const val ROCKET_DUEL = "game_rocket_duel"
    const val BILLIARDS = "game_billiards"
    const val COLOR_CLASH = "game_color_clash"
    const val NUMBER_DRAW = "game_number_draw"
    const val SCRATCHY = "game_scratchy"
    const val SPIN_WHEEL = "game_spin_wheel"
    const val LUCKY_777 = "game_lucky_777"
    const val ARSENAL = "arsenal_inventory"
    const val ADMIN_AUTH = "admin_auth_portal"
    const val ADMIN = "admin_dashboard"
}

private data class NavTab(
    val route: String,
    val labelProvider: @Composable () -> String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val openAdminPortalOnLaunch = isAdminPortalIntent(intent)
        val app = application as OneVOneApplication
        setContent {
            val viewModel: MainViewModel = viewModel(factory = MainViewModel.Factory(app.container))
            val state by viewModel.uiState.collectAsStateWithLifecycle()

            OneVOneClubTheme(
                language = state.language,
                themeConfig = state.themeConfig,
                darkTheme = state.darkThemeEnabled
            ) {
                OneVOneClubRoot(
                    state = state,
                    viewModel = viewModel,
                    openAdminPortalOnLaunch = openAdminPortalOnLaunch
                )
            }
        }
    }

    private fun isAdminPortalIntent(intent: Intent?): Boolean {
        val data = intent?.data ?: return false
        return data.scheme == "1v1club" && data.host == "admin-portal"
    }
}

@Composable
fun OneVOneClubRoot(
    state: ClubUiState,
    viewModel: MainViewModel,
    openAdminPortalOnLaunch: Boolean = false
) {
    val s = LocalStrings.current
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: Routes.HOME
    val snackbarHostState = remember { SnackbarHostState() }

    var matchmakingGame by remember { mutableStateOf<GameCatalogItem?>(null) }

    LaunchedEffect(openAdminPortalOnLaunch) {
        if (openAdminPortalOnLaunch) {
            navController.navigate(Routes.ADMIN_AUTH) { launchSingleTop = true }
        }
    }

    LaunchedEffect(state.statusBanner) {
        val msg = state.statusBanner
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearBanner()
        }
    }

    val baseTabMap = mapOf(
        Routes.HOME to NavTab(Routes.HOME, { s.navHome }, Icons.Filled.Home, Icons.Outlined.Home),
        Routes.GAMES to NavTab(Routes.GAMES, { s.navGames }, Icons.Filled.SportsEsports, Icons.Outlined.SportsEsports),
        Routes.RANKED to NavTab(Routes.RANKED, { s.navRanked }, Icons.Filled.EmojiEvents, Icons.Outlined.EmojiEvents),
        Routes.MESSAGES to NavTab(Routes.MESSAGES, { s.navMessages }, Icons.Filled.Chat, Icons.Outlined.Chat),
        Routes.WALLET to NavTab(Routes.WALLET, { s.navWallet }, Icons.Filled.AccountBalanceWallet, Icons.Outlined.AccountBalanceWallet),
        Routes.REWARDS to NavTab(Routes.REWARDS, { s.navRewards }, Icons.Filled.CardGiftcard, Icons.Outlined.CardGiftcard),
        Routes.PROFILE to NavTab(Routes.PROFILE, { s.navProfile }, Icons.Filled.Person, Icons.Outlined.Person)
    )
    val navTabs = remember(state.navItems, state.language, s) {
        if (state.navItems.isEmpty()) {
            baseTabMap.values.toList()
        } else {
            val configured = state.navItems
                .filter { it.enabled && it.route in baseTabMap }
                .sortedBy { it.sortOrder }
                .mapNotNull { cfg ->
                    val base = baseTabMap[cfg.route] ?: return@mapNotNull null
                    val labelText = if (state.language == com.example.i18n.AppLanguage.AR) cfg.labelAr else cfg.labelEn
                    base.copy(labelProvider = { labelText.ifBlank { base.route } })
                }
            configured.ifEmpty { baseTabMap.values.toList() }
        }
    }

    val topLevelRoutes = setOf(Routes.HOME, Routes.GAMES, Routes.RANKED, Routes.MESSAGES, Routes.WALLET, Routes.REWARDS, Routes.PROFILE)
    val isSignedOut = state.allPlayers.isNotEmpty() && state.currentUser == null
    val isAdminRoute = currentRoute == Routes.ADMIN_AUTH || currentRoute == Routes.ADMIN
    val showChrome = currentRoute in topLevelRoutes && !isSignedOut
    val myId = state.currentUser?.id.orEmpty()
    val totalUnreadMessages = remember(state.conversations, myId) {
        state.conversations
            .filter { !it.isDeletedFor(myId) }
            .sumOf { it.unreadCountFor(myId) }
    }
    val totalUnreadNotifications = remember(state.socialNotifications, myId) {
        state.socialNotifications.count { it.targetUserId == myId && !it.isRead }
    }

    fun navigateTopTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    fun launchGameRoute(gameId: GameId) {
        val target = when (gameId) {
            GameId.BRAIN_DUEL -> Routes.BRAIN_DUEL
            GameId.TANK_BATTLE -> Routes.TANK_BATTLE
            GameId.ARENA_FIGHT -> Routes.ARENA_FIGHT
            GameId.ROCKET_DUEL -> Routes.ROCKET_DUEL
            GameId.BILLIARDS -> Routes.BILLIARDS
            GameId.COLOR_CLASH -> Routes.COLOR_CLASH
            GameId.NUMBER_DRAW -> Routes.NUMBER_DRAW
            GameId.SCRATCHY -> Routes.SCRATCHY
            GameId.SPIN_WHEEL -> Routes.SPIN_WHEEL
            GameId.LUCKY_777 -> Routes.LUCKY_777
        }
        navController.navigate(target)
    }

    fun onSelectGame(game: GameCatalogItem) {
        if (game.isChanceDemoOnly) launchGameRoute(game.id) else matchmakingGame = game
    }

    val avatarPath = remember(state.currentUser?.avatarMediaId, state.mediaAssets) {
        state.mediaAssets.firstOrNull { it.id == state.currentUser?.avatarMediaId }?.filePath
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWideScreen = maxWidth >= 600.dp

        EsportsScreenBackground {
            Scaffold(
                containerColor = Color.Transparent,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                bottomBar = {
                    if (showChrome && !isWideScreen) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.98f),
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            windowInsets = WindowInsets.navigationBars
                        ) {
                            navTabs.forEach { tab ->
                                val selected = currentRoute == tab.route
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateTopTab(tab.route) },
                                    alwaysShowLabel = true,
                                    icon = {
                                        val iconVector = if (selected) tab.selectedIcon else tab.unselectedIcon
                                        if (tab.route == Routes.MESSAGES && totalUnreadMessages > 0) {
                                            BadgedBox(badge = {
                                                Badge(containerColor = CrimsonAlert, contentColor = PureWhite) {
                                                    Text(if (totalUnreadMessages > 9) "9+" else "$totalUnreadMessages")
                                                }
                                            }) {
                                                Icon(imageVector = iconVector, contentDescription = tab.labelProvider())
                                            }
                                        } else {
                                            Icon(imageVector = iconVector, contentDescription = tab.labelProvider())
                                        }
                                    },
                                    label = {
                                        Text(
                                            text = tab.labelProvider(),
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis,
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = MaterialTheme.colorScheme.onPrimary,
                                        selectedTextColor = MaterialTheme.colorScheme.secondary,
                                        indicatorColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.85f),
                                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                    ),
                                    modifier = Modifier.testTag("nav_tab_${tab.route}")
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (showChrome && isWideScreen) {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surface,
                            contentColor = MaterialTheme.colorScheme.onSurface
                        ) {
                            navTabs.forEach { tab ->
                                val selected = currentRoute == tab.route
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { navigateTopTab(tab.route) },
                                    icon = {
                                        val iconVector = if (selected) tab.selectedIcon else tab.unselectedIcon
                                        if (tab.route == Routes.MESSAGES && totalUnreadMessages > 0) {
                                            BadgedBox(badge = {
                                                Badge(containerColor = CrimsonAlert, contentColor = PureWhite) {
                                                    Text(if (totalUnreadMessages > 9) "9+" else "$totalUnreadMessages")
                                                }
                                            }) {
                                                Icon(iconVector, contentDescription = tab.labelProvider())
                                            }
                                        } else {
                                            Icon(iconVector, contentDescription = tab.labelProvider())
                                        }
                                    },
                                    label = { Text(tab.labelProvider(), maxLines = 1) },
                                    modifier = Modifier.testTag("nav_tab_${tab.route}")
                                )
                            }
                        }
                    }

                    Box(
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxHeight()
                                .widthIn(max = 920.dp)
                                .fillMaxWidth()
                        ) {
                            if (showChrome && currentRoute != Routes.HOME) {
                                TopPlayerHudBar(
                                    user = state.currentUser,
                                    points = state.wallet.currentPoints,
                                    language = state.language,
                                    avatarMediaPath = avatarPath,
                                    unreadNotifications = totalUnreadNotifications,
                                    onOpenNotifications = { navController.navigate(Routes.NOTIFICATIONS) },
                                    onToggleLanguage = { viewModel.toggleLanguage() },
                                    onOpenWallet = { navigateTopTab(Routes.WALLET) },
                                    onOpenProfile = { navigateTopTab(Routes.PROFILE) }
                                )
                            }
                            if (showChrome && state.platformSettings.maintenanceMode) {
                                Surface(
                                    color = AmberGold.copy(alpha = 0.22f),
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 2.dp),
                                    shape = androidx.compose.foundation.shape.RoundedCornerShape(8.dp)
                                ) {
                                    val notice = if (state.language == com.example.i18n.AppLanguage.AR) {
                                        state.platformSettings.maintenanceMessageAr
                                    } else {
                                        state.platformSettings.maintenanceMessageEn
                                    }
                                    Text(
                                        text = notice.ifBlank { "Maintenance notice active" },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = AmberGold,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }

                            if (isSignedOut && !isAdminRoute) {
                                AuthScreen(
                                    state = state,
                                    onToggleLanguage = { viewModel.toggleLanguage() },
                                    onLogin = { id, pw, done -> viewModel.loginPlayer(id, pw, done) },
                                    onRegister = { u, e, p, pw, ref, done -> viewModel.registerPlayer(u, e, p, pw, ref, done) },
                                    onRecoverPassword = { id, key, npw, done -> viewModel.recoverPassword(id, key, npw, done) },
                                    onDismissRecoveryKey = { viewModel.clearRecoveryKey() },
                                    onOpenSeparatedAdminPortal = { navController.navigate(Routes.ADMIN_AUTH) }
                                )
                            } else {
                                NavHost(
                                    navController = navController,
                                    startDestination = Routes.HOME,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    composable(Routes.HOME) {
                                        HomeScreen(
                                            state = state,
                                            onOpenGameMatchmaking = ::onSelectGame,
                                            onNavigateToGames = { navigateTopTab(Routes.GAMES) },
                                            onNavigateToRanked = { navigateTopTab(Routes.RANKED) },
                                            onNavigateToRewards = { navigateTopTab(Routes.REWARDS) },
                                            onOpenWallet = { navigateTopTab(Routes.WALLET) },
                                            onOpenProfile = { navigateTopTab(Routes.PROFILE) },
                                            onToggleLanguage = { viewModel.toggleLanguage() },
                                            onClaimDailyLogin = { viewModel.claimDailyLogin() },
                                            onClaimMission = { viewModel.claimMission(it) },
                                            onRegisterTournament = { viewModel.registerForTournament(it) },
                                            onOpenNotifications = { navController.navigate(Routes.NOTIFICATIONS) }
                                        )
                                    }
                                    composable(Routes.GAMES) {
                                        GamesLibraryScreen(
                                            state = state,
                                            onPlayGame = ::onSelectGame,
                                            onOpenTankUpgrades = { navController.navigate(Routes.TANK_SHOP) },
                                            onOpenArsenalInventory = { navController.navigate(Routes.ARSENAL) }
                                        )
                                    }
                                    composable(Routes.ARSENAL) {
                                        EquipmentShopAndInventoryScreen(
                                            state = state,
                                            initialTab = ArsenalTab.TANK_GARAGE,
                                            onPurchaseOrEquip = { viewModel.purchaseOrEquipUpgrade(it) },
                                            onUpgradeNextTier = { viewModel.upgradeItemNextLevel(it) },
                                            onToggleEquip = { viewModel.toggleEquipItem(it) },
                                            onBack = { navController.popBackStack() }
                                        )
                                    }
                                    composable(Routes.RANKED) {
                                        RankedScreen(
                                            state = state,
                                            onRegisterTournament = { viewModel.registerForTournament(it) }
                                        )
                                    }
                                    composable(Routes.MESSAGES) {
                                        MessagesInboxScreen(
                                            state = state,
                                            chatActions = viewModel.chatActions,
                                            onOpenConversation = { cid -> navController.navigate("chat_thread/$cid") },
                                            onOpenFriends = { navController.navigate(Routes.FRIENDS) },
                                            onOpenNotifications = { navController.navigate(Routes.NOTIFICATIONS) }
                                        )
                                    }
                                    composable(Routes.CHAT_THREAD) { entry ->
                                        val convId = entry.arguments?.getString("conversationId").orEmpty()
                                        val msgFlow = remember(convId) { viewModel.observeMessages(convId) }
                                        ChatThreadScreen(
                                            conversationId = convId,
                                            state = state,
                                            messagesFlow = msgFlow,
                                            chatActions = viewModel.chatActions,
                                            onAcceptChallengeOrJoinRoom = { gId, roomCode ->
                                                val bot = state.aiBots.firstOrNull { it.preferredGame == gId } ?: state.aiBots.firstOrNull()
                                                viewModel.updateMatchSetup(
                                                    com.example.ui.MatchSetup(
                                                        gameId = gId,
                                                        mode = com.example.domain.model.GameMode.PRACTICE,
                                                        playStyle = com.example.domain.model.PlayStyle.REAL_TIME,
                                                        matchmakingKind = com.example.domain.model.MatchmakingKind.PRIVATE_MATCH,
                                                        bot = bot,
                                                        inviteCode = roomCode
                                                    )
                                                )
                                                launchGameRoute(gId)
                                            },
                                            onOpenFriendOrProfile = { targetId ->
                                                viewModel.chatActions.openDirectChat(targetId) { cid ->
                                                    if (cid != convId) navController.navigate("chat_thread/$cid")
                                                }
                                            },
                                            onBack = { navController.popBackStack() }
                                        )
                                    }
                                    composable(Routes.FRIENDS) {
                                        FriendsScreen(
                                            state = state,
                                            chatActions = viewModel.chatActions,
                                            onOpenConversation = { cid -> navController.navigate("chat_thread/$cid") },
                                            onBack = { navController.popBackStack() }
                                        )
                                    }
                                    composable(Routes.NOTIFICATIONS) {
                                        NotificationsAndPrivacyScreen(
                                            state = state,
                                            chatActions = viewModel.chatActions,
                                            onOpenConversation = { cid -> navController.navigate("chat_thread/$cid") },
                                            onBack = { navController.popBackStack() }
                                        )
                                    }
                                    composable(Routes.WALLET) {
                                        WalletScreen(
                                            state = state,
                                            onSimulatePackagePurchase = { viewModel.simulatePackagePurchase(it) },
                                            onSubmitShamCashEvidence = { amt, note -> viewModel.submitShamCashEvidence(amt, note) },
                                            onBlockedWithdrawClick = { viewModel.attemptBlockedWithdraw() },
                                            onBlockedTransferClick = { viewModel.attemptBlockedTransfer() }
                                        )
                                    }
                                    composable(Routes.REWARDS) {
                                        RewardsHubScreen(
                                            state = state,
                                            onClaimDailyLogin = { viewModel.claimDailyLogin() },
                                            onClaimMission = { viewModel.claimMission(it) },
                                            onNavigateToWallet = { navigateTopTab(Routes.WALLET) },
                                            onNavigateToProfile = { navigateTopTab(Routes.PROFILE) }
                                        )
                                    }
                                    composable(Routes.PROFILE) {
                                        ProfileScreen(
                                            state = state,
                                            onSetLanguage = { viewModel.setLanguage(it) },
                                            onSetDarkTheme = { viewModel.setDarkThemeEnabled(it) },
                                            onRedeemReferralCode = { viewModel.redeemReferralCode(it) },
                                            onOpenAccountSecurity = { navController.navigate(Routes.ACCOUNT_SECURITY) }
                                        )
                                    }
                                    composable(Routes.ACCOUNT_SECURITY) {
                                        AccountSecurityScreen(
                                            state = state,
                                            onUpdateProfile = { dAr, dEn, email, phone, fav -> viewModel.updateProfile(dAr, dEn, email, phone, fav) },
                                            onUploadAvatar = { uri -> viewModel.uploadPlayerAvatar(uri) },
                                            onChangePassword = { cur, nw, done -> viewModel.changePassword(cur, nw, done) },
                                            onRegenerateRecoveryKey = { viewModel.regenerateRecoveryKey() },
                                            onRevokeSession = { viewModel.revokeSession(it) },
                                            onLogout = { viewModel.logoutPlayer() },
                                            onBack = { navController.popBackStack() }
                                        )
                                    }
                                    composable(Routes.ADMIN_AUTH) {
                                        AdminAuthPortalScreen(
                                            state = state,
                                            onAuthenticate = { id, pw, role, done ->
                                                viewModel.authenticateAdminPortal(id, pw, role) { res ->
                                                    if (res.isSuccess) done()
                                                }
                                            },
                                            onAuthenticatedNavigate = {
                                                navController.navigate(Routes.ADMIN) {
                                                    popUpTo(Routes.ADMIN_AUTH) { inclusive = true }
                                                    launchSingleTop = true
                                                }
                                            },
                                            onBack = { navController.popBackStack() }
                                        )
                                    }
                                    composable(Routes.ADMIN) {
                                        AdminDashboardScreen(
                                            state = state,
                                            actions = viewModel.adminActions,
                                            chatActions = viewModel.chatActions,
                                            onRevokeSession = { viewModel.revokeSession(it) },
                                            onExitAdminRole = { viewModel.exitAdminRole() },
                                            onClearBackupPreview = { viewModel.clearBackupPreview() },
                                            onBack = { navController.popBackStack() },
                                            onUnauthorizedRedirect = {
                                                navController.navigate(Routes.ADMIN_AUTH) {
                                                    popUpTo(Routes.ADMIN) { inclusive = true }
                                                    launchSingleTop = true
                                                }
                                            }
                                        )
                                    }
                                    composable(Routes.BRAIN_DUEL) {
                                        val setup = state.activeMatchSetup
                                        val bot = setup.bot ?: state.aiBots.first()
                                        GameBrainDuelScreen(
                                            state = state,
                                            setup = setup,
                                            onSettleMatch = { pScore, bScore ->
                                                viewModel.settleSkillMatch(GameId.BRAIN_DUEL, setup.mode, setup.playStyle, bot.nameEn, true, bot.rating, pScore, bScore)
                                            },
                                            onBack = { navController.popBackStack() }
                                        )
                                    }
                                    composable(Routes.TANK_BATTLE) {
                                        val setup = state.activeMatchSetup
                                        val bot = setup.bot ?: state.aiBots.first { it.preferredGame == GameId.TANK_BATTLE }
                                        GameTankBattleScreen(
                                            state = state,
                                            setup = setup,
                                            initialShopOpen = false,
                                            onPurchaseOrEquipUpgrade = { viewModel.purchaseOrEquipUpgrade(it) },
                                            onUpgradeNextTier = { viewModel.upgradeItemNextLevel(it) },
                                            onToggleEquip = { viewModel.toggleEquipItem(it) },
                                            onUpdateControls = { viewModel.updateControlSettings(it) },
                                            onSetGraphicsQuality = { viewModel.setGraphicsQuality(it) },
                                            onSettleMatch = { pScore, bScore ->
                                                viewModel.settleSkillMatch(GameId.TANK_BATTLE, setup.mode, setup.playStyle, bot.nameEn, true, bot.rating, pScore, bScore)
                                            },
                                            onBack = { navController.popBackStack() }
                                        )
                                    }
                                    composable(Routes.TANK_SHOP) {
                                        GameTankBattleScreen(
                                            state = state,
                                            setup = state.activeMatchSetup,
                                            initialShopOpen = true,
                                            onPurchaseOrEquipUpgrade = { viewModel.purchaseOrEquipUpgrade(it) },
                                            onUpgradeNextTier = { viewModel.upgradeItemNextLevel(it) },
                                            onToggleEquip = { viewModel.toggleEquipItem(it) },
                                            onSettleMatch = { _, _ -> null },
                                            onBack = { navController.popBackStack() }
                                        )
                                    }
                                    composable(Routes.ARENA_FIGHT) {
                                        val setup = state.activeMatchSetup
                                        val bot = setup.bot ?: state.aiBots.first { it.preferredGame == GameId.ARENA_FIGHT }
                                        GameArenaFightScreen(
                                            state = state,
                                            setup = setup,
                                            onPurchaseOrEquipUpgrade = { viewModel.purchaseOrEquipUpgrade(it) },
                                            onUpgradeNextTier = { viewModel.upgradeItemNextLevel(it) },
                                            onToggleEquip = { viewModel.toggleEquipItem(it) },
                                            onUpdateControls = { viewModel.updateControlSettings(it) },
                                            onSetGraphicsQuality = { viewModel.setGraphicsQuality(it) },
                                            onSettleMatch = { pScore, bScore ->
                                                viewModel.settleSkillMatch(GameId.ARENA_FIGHT, setup.mode, setup.playStyle, bot.nameEn, true, bot.rating, pScore, bScore)
                                            },
                                            onBack = { navController.popBackStack() }
                                        )
                                    }
                                    composable(Routes.ROCKET_DUEL) {
                                        val setup = state.activeMatchSetup
                                        val bot = setup.bot ?: state.aiBots.first { it.preferredGame == GameId.ROCKET_DUEL }
                                        GameRocketDuelScreen(
                                            state = state,
                                            setup = setup,
                                            onPurchaseOrEquipUpgrade = { viewModel.purchaseOrEquipUpgrade(it) },
                                            onUpgradeNextTier = { viewModel.upgradeItemNextLevel(it) },
                                            onToggleEquip = { viewModel.toggleEquipItem(it) },
                                            onUpdateControls = { viewModel.updateControlSettings(it) },
                                            onSetGraphicsQuality = { viewModel.setGraphicsQuality(it) },
                                            onSettleMatch = { pScore, bScore ->
                                                viewModel.settleSkillMatch(GameId.ROCKET_DUEL, setup.mode, setup.playStyle, bot.nameEn, true, bot.rating, pScore, bScore)
                                            },
                                            onBack = { navController.popBackStack() }
                                        )
                                    }
                                    composable(Routes.BILLIARDS) {
                                        val setup = state.activeMatchSetup
                                        val bot = setup.bot ?: state.aiBots.firstOrNull { it.preferredGame == GameId.BILLIARDS } ?: state.aiBots.first()
                                        GameBilliardsScreen(
                                            state = state,
                                            setup = setup,
                                            onPurchaseOrEquipUpgrade = { viewModel.purchaseOrEquipUpgrade(it) },
                                            onUpgradeNextTier = { viewModel.upgradeItemNextLevel(it) },
                                            onToggleEquip = { viewModel.toggleEquipItem(it) },
                                            onSettleMatch = { pScore, bScore ->
                                                viewModel.settleSkillMatch(GameId.BILLIARDS, setup.mode, setup.playStyle, bot.nameEn, true, bot.rating, pScore, bScore)
                                            },
                                            onBack = { navController.popBackStack() }
                                        )
                                    }
                                    composable(Routes.COLOR_CLASH) {
                                        val setup = state.activeMatchSetup
                                        val bot = setup.bot ?: state.aiBots.firstOrNull { it.preferredGame == GameId.COLOR_CLASH } ?: state.aiBots.first()
                                        GameColorClashScreen(
                                            state = state,
                                            setup = setup,
                                            onPurchaseOrEquipUpgrade = { viewModel.purchaseOrEquipUpgrade(it) },
                                            onUpgradeNextTier = { viewModel.upgradeItemNextLevel(it) },
                                            onToggleEquip = { viewModel.toggleEquipItem(it) },
                                            onUpdateControls = { viewModel.updateControlSettings(it) },
                                            onSetGraphicsQuality = { viewModel.setGraphicsQuality(it) },
                                            onSettleMatch = { pScore, bScore ->
                                                viewModel.settleSkillMatch(GameId.COLOR_CLASH, setup.mode, setup.playStyle, bot.nameEn, true, bot.rating, pScore, bScore)
                                            },
                                            onBack = { navController.popBackStack() }
                                        )
                                    }
                                    composable(Routes.NUMBER_DRAW) {
                                        GameNumberDrawScreen(state, viewModel::executeAuditedLuckDraw) { navController.popBackStack() }
                                    }
                                    composable(Routes.SCRATCHY) {
                                        GameScratchyScreen(state, viewModel::executeAuditedLuckDraw) { navController.popBackStack() }
                                    }
                                    composable(Routes.SPIN_WHEEL) {
                                        GameSpinWheelScreen(state, viewModel::executeAuditedLuckDraw) { navController.popBackStack() }
                                    }
                                    composable(Routes.LUCKY_777) {
                                        GameLucky777Screen(state, viewModel::executeAuditedLuckDraw) { navController.popBackStack() }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    val mmGame = matchmakingGame
    if (mmGame != null) {
        val gameBots = remember(state.aiBots, mmGame.id, mmGame.botsEnabled) {
            if (mmGame.botsEnabled) {
                state.aiBots.filter { it.enabled && it.preferredGame == mmGame.id }.ifEmpty { state.aiBots.filter { it.enabled } }
            } else emptyList()
        }
        MatchmakingDialog(
            game = mmGame,
            bots = gameBots.ifEmpty { state.aiBots },
            language = state.language,
            economyConfig = state.economyConfig,
            onDismiss = { matchmakingGame = null },
            onStartMatch = { setup ->
                matchmakingGame = null
                viewModel.updateMatchSetup(setup)
                launchGameRoute(setup.gameId)
            }
        )
    }
}
