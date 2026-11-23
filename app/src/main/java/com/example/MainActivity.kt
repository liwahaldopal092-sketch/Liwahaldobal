package com.example

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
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
import com.example.data.remote.ProductionAuthManager
import com.example.domain.model.AdminRole
import com.example.domain.model.CallDirection
import com.example.domain.model.GameCatalogItem
import com.example.domain.model.GameId
import com.example.domain.security.AdminPermissionMatrix
import com.example.i18n.AppLanguage
import com.example.i18n.LocalStrings
import com.example.ui.ClubUiState
import com.example.ui.MainViewModel
import com.example.ui.audio.MusicMood
import com.example.ui.audio.SfxCue
import com.example.ui.components.ClubSidebarDrawerContent
import com.example.ui.components.ClubUnifiedTopHeader
import com.example.ui.components.EsportsScreenBackground
import com.example.ui.screens.*
import com.example.ui.theme.*
import kotlinx.coroutines.launch

object Routes {
    const val HOME = "home"
    const val GAMES = "games"
    const val RANKED = "ranked"
    const val PLAYERS = "players"
    const val MESSAGES = "messages"
    const val CHAT_THREAD = "chat_thread/{conversationId}"
    const val PLAYER_PROFILE = "player_profile/{playerId}"
    const val FRIENDS = "friends"
    const val NOTIFICATIONS = "notifications"
    const val WALLET = "wallet"
    const val REWARDS = "rewards"
    const val PROFILE = "profile"
    const val SETTINGS = "settings"
    const val CALL_HISTORY = "call_history"
    const val ACTIVE_CALL = "voice_call/{peerId}/{peerName}/{direction}"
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
    private var adminPortalIntentTick by mutableIntStateOf(0)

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
                    openAdminPortalOnLaunch = openAdminPortalOnLaunch,
                    adminPortalIntentTick = adminPortalIntentTick,
                    isFirebaseAvailable = app.container.isFirebaseAvailable
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (isAdminPortalIntent(intent)) {
            adminPortalIntentTick++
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
    openAdminPortalOnLaunch: Boolean = false,
    adminPortalIntentTick: Int = 0,
    isFirebaseAvailable: Boolean = false
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    val initialFirebaseUser = remember(isFirebaseAvailable) {
        if (isFirebaseAvailable) ProductionAuthManager.currentUserOrNull() else null
    }
    val firebaseUser by if (isFirebaseAvailable) {
        remember { ProductionAuthManager.authStateFlow() }.collectAsStateWithLifecycle(initialValue = initialFirebaseUser)
    } else {
        remember { mutableStateOf(null) }
    }

    LaunchedEffect(isFirebaseAvailable) {
        if (isFirebaseAvailable) {
            ProductionAuthManager.attemptAutoSignIn(
                context = context,
                scope = coroutineScope,
                onAuthSuccess = {},
                onUnauthenticated = {}
            )
        }
    }

    LaunchedEffect(firebaseUser?.uid, isFirebaseAvailable) {
        if (isFirebaseAvailable) {
            viewModel.onGoogleAuthUidChanged(firebaseUser?.uid)
        }
    }

    if (isFirebaseAvailable) {
        val activeUser = firebaseUser
        if (activeUser == null) {
            ProductionAuthGateScreen(
                language = state.language,
                cloudError = state.cloudError,
                onToggleLanguage = { viewModel.toggleLanguage() },
                onSignedIn = {}
            )
            return
        }

        var profileGatePassed by remember(activeUser.uid) { mutableStateOf(false) }
        LaunchedEffect(state.platformInitLoaded, state.platformInit, state.remoteProfileLoaded, state.remotePublicProfile) {
            if (state.platformInitLoaded && state.platformInit != null && state.remoteProfileLoaded && state.remotePublicProfile != null) {
                profileGatePassed = true
            }
        }

        if (!profileGatePassed) {
            key(activeUser.uid) {
                when {
                    !state.platformInitLoaded -> {
                        EsportsScreenBackground {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator()
                            }
                        }
                        return
                    }
                    state.platformInit == null -> {
                        FirstAdminSetupScreen(
                            verifiedEmail = activeUser.email.orEmpty(),
                            language = state.language,
                            onToggleLanguage = { viewModel.toggleLanguage() },
                            onClaimSuperAdmin = { dName, uName, vaultPw, onRes ->
                                viewModel.initializeFirstSuperAdmin(dName, uName, vaultPw, onRes)
                            },
                            onSwitchGoogleAccount = {
                                ProductionAuthManager.signOut(
                                    context = context,
                                    scope = coroutineScope,
                                    beforeFirebaseSignOut = { viewModel.clearLocalOnSignOut() }
                                )
                            }
                        )
                        return
                    }
                    !state.remoteProfileLoaded -> {
                        EsportsScreenBackground {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator()
                            }
                        }
                        return
                    }
                    state.remotePublicProfile == null -> {
                        PlayerOnboardingScreen(
                            verifiedEmail = activeUser.email.orEmpty(),
                            games = state.games,
                            language = state.language,
                            onToggleLanguage = { viewModel.toggleLanguage() },
                            onRegisterPlayer = { uName, dName, phone, favGame, refCode, avatarUri, onRes ->
                                viewModel.registerProductionPlayer(
                                    username = uName,
                                    displayName = dName,
                                    phone = phone,
                                    favoriteGame = favGame,
                                    referralCode = refCode,
                                    avatarPhotoUrl = null
                                ) { res ->
                                    if (res.isSuccess && avatarUri != null) {
                                        viewModel.uploadPlayerAvatar(avatarUri)
                                    }
                                    onRes(res)
                                }
                            },
                            onSwitchGoogleAccount = {
                                ProductionAuthManager.signOut(
                                    context = context,
                                    scope = coroutineScope,
                                    beforeFirebaseSignOut = { viewModel.clearLocalOnSignOut() }
                                )
                            }
                        )
                        return
                    }
                }
            }
        }
    }

    val initialStartDestination = remember { if (openAdminPortalOnLaunch) Routes.ADMIN_AUTH else Routes.HOME }
    var pendingAdminRoute by rememberSaveable { mutableStateOf(openAdminPortalOnLaunch) }
    val s = LocalStrings.current
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
        ?: if (pendingAdminRoute) Routes.ADMIN_AUTH else Routes.HOME
    val snackbarHostState = remember { SnackbarHostState() }
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)

    var matchmakingGame by remember { mutableStateOf<GameCatalogItem?>(null) }

    LaunchedEffect(openAdminPortalOnLaunch, adminPortalIntentTick) {
        if (openAdminPortalOnLaunch || adminPortalIntentTick > 0) {
            pendingAdminRoute = true
        }
    }

    LaunchedEffect(pendingAdminRoute, backStackEntry) {
        if (pendingAdminRoute && backStackEntry != null) {
            if (currentRoute != Routes.ADMIN_AUTH && currentRoute != Routes.ADMIN) {
                navController.navigate(Routes.ADMIN_AUTH) { launchSingleTop = true }
            }
            pendingAdminRoute = false
        }
    }

    LaunchedEffect(state.statusBanner) {
        val msg = state.statusBanner
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearBanner()
        }
    }

    LaunchedEffect(currentRoute) {
        when (currentRoute) {
            Routes.TANK_BATTLE, Routes.ARENA_FIGHT, Routes.ROCKET_DUEL, Routes.COLOR_CLASH, Routes.RANKED ->
                viewModel.setMusicMood(MusicMood.BATTLE_ENERGETIC)
            Routes.BRAIN_DUEL, Routes.BILLIARDS ->
                viewModel.setMusicMood(MusicMood.BRAIN_CALM)
            else ->
                viewModel.setMusicMood(MusicMood.AMBIENT_LOBBY)
        }
    }

    val activeAdminUser = state.allPlayers.firstOrNull { it.id == state.activeAdminSession?.userId }
    val hasVerifiedAdminTab = remember(state.activeAdminSession, state.activeAdminRole, activeAdminUser) {
        val ses = state.activeAdminSession
        ses != null &&
            ses.isAdminSession &&
            !ses.revoked &&
            ses.expiresAt > System.currentTimeMillis() &&
            state.activeAdminRole != AdminRole.NONE &&
            activeAdminUser != null &&
            AdminPermissionMatrix.effectivePermissions(activeAdminUser).isNotEmpty()
    }

    val basePrimaryOrder = listOf(Routes.HOME, Routes.GAMES, Routes.RANKED, Routes.PLAYERS, Routes.MESSAGES)
    val baseTabMap = mapOf(
        Routes.HOME to NavTab(Routes.HOME, { s.navHome }, Icons.Filled.Home, Icons.Outlined.Home),
        Routes.GAMES to NavTab(Routes.GAMES, { s.navGames }, Icons.Filled.SportsEsports, Icons.Outlined.SportsEsports),
        Routes.RANKED to NavTab(Routes.RANKED, { s.navBattles }, Icons.Filled.EmojiEvents, Icons.Outlined.EmojiEvents),
        Routes.PLAYERS to NavTab(Routes.PLAYERS, { s.navPlayers }, Icons.Filled.Groups, Icons.Outlined.Groups),
        Routes.MESSAGES to NavTab(Routes.MESSAGES, { s.navMessages }, Icons.Filled.Chat, Icons.Outlined.Chat)
    )
    val navTabs = remember(state.navItems, state.language, s, hasVerifiedAdminTab) {
        val cmsByRoute = state.navItems.associateBy { it.route }
        val primary = basePrimaryOrder.mapNotNull { route ->
            val base = baseTabMap[route] ?: return@mapNotNull null
            val cfg = cmsByRoute[route]
            if (cfg != null && !cfg.enabled && route != Routes.HOME) return@mapNotNull null
            val labelOverride = if (cfg != null) {
                if (state.language == AppLanguage.AR) cfg.labelAr else cfg.labelEn
            } else ""
            if (labelOverride.isNotBlank()) base.copy(labelProvider = { labelOverride }) else base
        }.ifEmpty { basePrimaryOrder.mapNotNull { baseTabMap[it] } }

        if (hasVerifiedAdminTab) {
            primary + NavTab(Routes.ADMIN, { s.navAdmin }, Icons.Filled.AdminPanelSettings, Icons.Outlined.AdminPanelSettings)
        } else {
            primary
        }
    }

    val chromeRoutes = setOf(
        Routes.HOME, Routes.GAMES, Routes.RANKED, Routes.PLAYERS, Routes.MESSAGES,
        Routes.WALLET, Routes.REWARDS, Routes.PROFILE
    )
    val isSignedOut = state.allPlayers.any {
        it.id != com.example.domain.model.OFFICIAL_SUPPORT_USER_ID && !it.isBot && it.adminRole == AdminRole.NONE
    } && state.currentUser == null
    val isAdminRoute = currentRoute == Routes.ADMIN_AUTH || currentRoute == Routes.ADMIN
    val showChrome = currentRoute in chromeRoutes && !isSignedOut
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
        viewModel.playSfx(SfxCue.NAVIGATE)
        if (route == Routes.ADMIN) {
            navController.navigate(Routes.ADMIN) { launchSingleTop = true }
            return
        }
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    fun launchGameRoute(gameId: GameId) {
        viewModel.playSfx(SfxCue.MATCH_START)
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
        viewModel.playSfx(SfxCue.CLICK)
        if (game.isChanceDemoOnly) launchGameRoute(game.id) else matchmakingGame = game
    }

    fun startVoiceCall(peerId: String, peerName: String) {
        viewModel.playSfx(SfxCue.CLICK)
        navController.navigate("voice_call/${Uri.encode(peerId)}/${Uri.encode(peerName)}/OUTGOING")
    }

    val avatarPath = remember(state.currentUser?.avatarMediaId, state.mediaAssets) {
        state.mediaAssets.firstOrNull { it.id == state.currentUser?.avatarMediaId }?.filePath
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        gesturesEnabled = showChrome,
        drawerContent = {
            ClubSidebarDrawerContent(
                user = state.currentUser,
                points = state.wallet.currentPoints,
                language = state.language,
                avatarMediaPath = avatarPath,
                unreadNotifications = totalUnreadNotifications,
                musicEnabled = state.audioSettings.musicEnabled && !state.audioSettings.muteAll,
                showAdminEntry = hasVerifiedAdminTab,
                onNavigate = { target -> navController.navigate(target) { launchSingleTop = true } },
                onOpenSupport = {
                    viewModel.chatActions.openOfficialSupport { cid ->
                        navController.navigate("chat_thread/$cid")
                    }
                },
                onToggleMusic = {
                    viewModel.playSfx(SfxCue.CLICK)
                    viewModel.toggleMusicEnabled()
                },
                onToggleLanguage = {
                    viewModel.playSfx(SfxCue.CLICK)
                    viewModel.toggleLanguage()
                },
                onClose = { coroutineScope.launch { drawerState.close() } }
            )
        }
    ) {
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
                                if (showChrome) {
                                    ClubUnifiedTopHeader(
                                        user = state.currentUser,
                                        points = state.wallet.currentPoints,
                                        language = state.language,
                                        avatarMediaPath = avatarPath,
                                        unreadNotifications = totalUnreadNotifications,
                                        musicEnabled = state.audioSettings.musicEnabled && !state.audioSettings.muteAll,
                                        onOpenDrawer = {
                                            viewModel.playSfx(SfxCue.MENU_OPEN)
                                            coroutineScope.launch { drawerState.open() }
                                        },
                                        onOpenRewards = {
                                            viewModel.playSfx(SfxCue.CLICK)
                                            navController.navigate(Routes.REWARDS) { launchSingleTop = true }
                                        },
                                        onOpenNotifications = {
                                            viewModel.playSfx(SfxCue.CLICK)
                                            navController.navigate(Routes.NOTIFICATIONS) { launchSingleTop = true }
                                        },
                                        onOpenSettings = {
                                            viewModel.playSfx(SfxCue.CLICK)
                                            navController.navigate(Routes.SETTINGS) { launchSingleTop = true }
                                        },
                                        onOpenWallet = {
                                            viewModel.playSfx(SfxCue.CLICK)
                                            navController.navigate(Routes.WALLET) { launchSingleTop = true }
                                        },
                                        onOpenProfile = {
                                            viewModel.playSfx(SfxCue.CLICK)
                                            navController.navigate(Routes.PROFILE) { launchSingleTop = true }
                                        }
                                    )
                                }
                                if (showChrome && state.platformSettings.maintenanceMode) {
                                    Surface(
                                        color = AmberGold.copy(alpha = 0.22f),
                                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 2.dp),
                                        shape = androidx.compose.foundation.shape.RoundedCornerShape(8.dp)
                                    ) {
                                        val notice = if (state.language == AppLanguage.AR) {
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

                                if (isSignedOut && !isAdminRoute && !pendingAdminRoute) {
                                    AuthScreen(
                                        state = state,
                                        onToggleLanguage = { viewModel.toggleLanguage() },
                                        onLogin = { id, pw, done -> viewModel.loginPlayer(id, pw, done) },
                                        onRegister = { u, e, p, pw, ref, done -> viewModel.registerPlayer(u, e, p, pw, ref, done) },
                                        onRecoverPassword = { id, key, npw, done -> viewModel.recoverPassword(id, key, npw, done) },
                                        onDismissRecoveryKey = { viewModel.clearRecoveryKey() },
                                        onOpenSeparatedAdminPortal = { pendingAdminRoute = true }
                                    )
                                } else {
                                    NavHost(
                                        navController = navController,
                                        startDestination = initialStartDestination,
                                        enterTransition = { fadeIn() },
                                        exitTransition = { fadeOut() },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        composable(Routes.HOME) {
                                            HomeScreen(
                                                state = state,
                                                onOpenGameMatchmaking = ::onSelectGame,
                                                onNavigateToGames = { navigateTopTab(Routes.GAMES) },
                                                onNavigateToRanked = { navigateTopTab(Routes.RANKED) },
                                                onNavigateToRewards = { navController.navigate(Routes.REWARDS) { launchSingleTop = true } },
                                                onOpenWallet = { navController.navigate(Routes.WALLET) { launchSingleTop = true } },
                                                onOpenProfile = { navController.navigate(Routes.PROFILE) { launchSingleTop = true } },
                                                onToggleLanguage = { viewModel.toggleLanguage() },
                                                onClaimDailyLogin = { viewModel.claimDailyLogin() },
                                                onClaimMission = { viewModel.claimMission(it) },
                                                onRegisterTournament = { viewModel.registerForTournament(it) },
                                                onOpenNotifications = { navController.navigate(Routes.NOTIFICATIONS) },
                                                onNavigateToPlayers = { navigateTopTab(Routes.PLAYERS) },
                                                onToggleMusic = {
                                                    viewModel.playSfx(SfxCue.CLICK)
                                                    viewModel.toggleMusicEnabled()
                                                },
                                                onOpenPlayerProfile = { pid -> navController.navigate("player_profile/${Uri.encode(pid)}") }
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
                                                onRegisterTournament = { viewModel.registerForTournament(it) },
                                                onOpenPlayerProfile = { pid -> navController.navigate("player_profile/${Uri.encode(pid)}") },
                                                onStartQuickBattle = ::onSelectGame,
                                                onOpenPlayersDirectory = { navigateTopTab(Routes.PLAYERS) }
                                            )
                                        }
                                        composable(Routes.PLAYERS) {
                                            PlayersDirectoryScreen(
                                                state = state,
                                                chatActions = viewModel.chatActions,
                                                onOpenPublicProfile = { pid -> navController.navigate("player_profile/${Uri.encode(pid)}") },
                                                onOpenConversation = { cid -> navController.navigate("chat_thread/$cid") },
                                                onChallengePlayer = { player ->
                                                    viewModel.chatActions.openDirectChat(player.id) { cid ->
                                                        viewModel.chatActions.sendChallengeInvite(cid, player.favoriteGame)
                                                        navController.navigate("chat_thread/$cid")
                                                    }
                                                },
                                                onStartCall = ::startVoiceCall
                                            )
                                        }
                                        composable(Routes.PLAYER_PROFILE) { entry ->
                                            val pid = Uri.decode(entry.arguments?.getString("playerId").orEmpty())
                                            val app = androidx.compose.ui.platform.LocalContext.current.applicationContext as OneVOneApplication
                                            val statsFlow = remember(pid) { app.container.matchRepository.observeUserGameStats(pid) }
                                            PlayerPublicProfileScreen(
                                                playerId = pid,
                                                state = state,
                                                userGameStatsFlow = statsFlow,
                                                chatActions = viewModel.chatActions,
                                                onOpenConversation = { cid -> navController.navigate("chat_thread/$cid") },
                                                onChallengePlayer = { player ->
                                                    viewModel.chatActions.openDirectChat(player.id) { cid ->
                                                        viewModel.chatActions.sendChallengeInvite(cid, player.favoriteGame)
                                                        navController.navigate("chat_thread/$cid")
                                                    }
                                                },
                                                onStartCall = ::startVoiceCall,
                                                onBack = { navController.popBackStack() }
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
                                                    viewModel.updateMatchSetup(
                                                        com.example.ui.MatchSetup(
                                                            gameId = gId,
                                                            mode = com.example.domain.model.GameMode.PRACTICE,
                                                            playStyle = com.example.domain.model.PlayStyle.REAL_TIME,
                                                            matchmakingKind = com.example.domain.model.MatchmakingKind.PRIVATE_MATCH,
                                                            bot = null,
                                                            inviteCode = roomCode
                                                        )
                                                    )
                                                    launchGameRoute(gId)
                                                },
                                                onOpenFriendOrProfile = { targetId ->
                                                    navController.navigate("player_profile/${Uri.encode(targetId)}")
                                                },
                                                onStartCall = ::startVoiceCall,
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
                                        composable(Routes.SETTINGS) {
                                            SettingsScreen(
                                                state = state,
                                                onSetLanguage = { viewModel.setLanguage(it) },
                                                onSetDarkTheme = { viewModel.setDarkThemeEnabled(it) },
                                                onUpdateAudioSettings = { viewModel.updateAudioSettings(it) },
                                                onPlayTestSfx = { viewModel.playSfx(it) },
                                                onOpenAccountSecurity = { navController.navigate(Routes.ACCOUNT_SECURITY) },
                                                onOpenCallHistory = { navController.navigate(Routes.CALL_HISTORY) },
                                                onOpenAdminPortal = { navController.navigate(Routes.ADMIN_AUTH) },
                                                onBack = { navController.popBackStack() }
                                            )
                                        }
                                        composable(Routes.CALL_HISTORY) {
                                            CallHistoryScreen(
                                                state = state,
                                                onRetryCall = ::startVoiceCall,
                                                onBack = { navController.popBackStack() }
                                            )
                                        }
                                        composable(Routes.ACTIVE_CALL) { entry ->
                                            val peerId = Uri.decode(entry.arguments?.getString("peerId").orEmpty())
                                            val peerName = Uri.decode(entry.arguments?.getString("peerName").orEmpty())
                                            val dirStr = entry.arguments?.getString("direction").orEmpty()
                                            val dir = CallDirection.entries.firstOrNull { it.name == dirStr } ?: CallDirection.OUTGOING
                                            CallScreen(
                                                peerId = peerId,
                                                peerName = peerName,
                                                direction = dir,
                                                state = state,
                                                onLogCallRecord = { pId, pName, d, st, err ->
                                                    viewModel.logCallRecord(pId, pName, d, st, 0, err)
                                                },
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
                                                onNavigateToWallet = { navController.navigate(Routes.WALLET) { launchSingleTop = true } },
                                                onNavigateToProfile = { navController.navigate(Routes.PROFILE) { launchSingleTop = true } }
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
                                                onLogout = {
                                                    viewModel.logoutPlayer()
                                                    if (isFirebaseAvailable) {
                                                        ProductionAuthManager.signOut(
                                                            context = context,
                                                            scope = coroutineScope,
                                                            beforeFirebaseSignOut = { viewModel.clearLocalOnSignOut() }
                                                        )
                                                    }
                                                },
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
                                                onBack = {
                                                    if (!navController.popBackStack()) {
                                                        pendingAdminRoute = false
                                                    }
                                                }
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
                                                onBack = {
                                                    if (!navController.popBackStack()) {
                                                        navigateTopTab(Routes.HOME)
                                                    }
                                                },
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
                                            val liveMatch by remember(setup.matchSessionId) {
                                                viewModel.observeActiveMatch(setup.matchSessionId.orEmpty())
                                            }.collectAsStateWithLifecycle(initialValue = null)
                                            val oppScoreLive = liveMatch?.let { m ->
                                                if (setup.isHost) m.guestScore.toInt() else m.hostScore.toInt()
                                            }
                                            val oppName = setup.opponentName?.takeIf { it.isNotBlank() }
                                                ?: setup.bot?.nameEn
                                                ?: if (!setup.matchSessionId.isNullOrBlank()) "Opponent" else "Solo Practice"
                                            GameBrainDuelScreen(
                                                state = state,
                                                setup = setup,
                                                onPublishScore = { score, seq ->
                                                    setup.matchSessionId?.let { viewModel.publishOnlineScore(it, setup.isHost, score, seq) }
                                                },
                                                remoteOpponentScore = oppScoreLive,
                                                onSettleMatch = { pScore, bScore ->
                                                    viewModel.settleSkillMatch(GameId.BRAIN_DUEL, setup.mode, setup.playStyle, oppName, setup.bot != null, setup.opponentRating, pScore, bScore)
                                                },
                                                onBack = { navController.popBackStack() }
                                            )
                                        }
                                        composable(Routes.TANK_BATTLE) {
                                            val setup = state.activeMatchSetup
                                            val liveMatch by remember(setup.matchSessionId) {
                                                viewModel.observeActiveMatch(setup.matchSessionId.orEmpty())
                                            }.collectAsStateWithLifecycle(initialValue = null)
                                            val oppScoreLive = liveMatch?.let { m ->
                                                if (setup.isHost) m.guestScore.toInt() else m.hostScore.toInt()
                                            }
                                            val oppName = setup.opponentName?.takeIf { it.isNotBlank() }
                                                ?: setup.bot?.nameEn
                                                ?: if (!setup.matchSessionId.isNullOrBlank()) "Opponent" else "Solo Practice"
                                            GameTankBattleScreen(
                                                state = state,
                                                setup = setup,
                                                initialShopOpen = false,
                                                onPurchaseOrEquipUpgrade = { viewModel.purchaseOrEquipUpgrade(it) },
                                                onUpgradeNextTier = { viewModel.upgradeItemNextLevel(it) },
                                                onToggleEquip = { viewModel.toggleEquipItem(it) },
                                                onUpdateControls = { viewModel.updateControlSettings(it) },
                                                onSetGraphicsQuality = { viewModel.setGraphicsQuality(it) },
                                                onPublishScore = { score, seq ->
                                                    setup.matchSessionId?.let { viewModel.publishOnlineScore(it, setup.isHost, score, seq) }
                                                },
                                                remoteOpponentScore = oppScoreLive,
                                                onSettleMatch = { pScore, bScore ->
                                                    viewModel.settleSkillMatch(GameId.TANK_BATTLE, setup.mode, setup.playStyle, oppName, setup.bot != null, setup.opponentRating, pScore, bScore)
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
                                            val liveMatch by remember(setup.matchSessionId) {
                                                viewModel.observeActiveMatch(setup.matchSessionId.orEmpty())
                                            }.collectAsStateWithLifecycle(initialValue = null)
                                            val oppScoreLive = liveMatch?.let { m ->
                                                if (setup.isHost) m.guestScore.toInt() else m.hostScore.toInt()
                                            }
                                            val oppName = setup.opponentName?.takeIf { it.isNotBlank() }
                                                ?: setup.bot?.nameEn
                                                ?: if (!setup.matchSessionId.isNullOrBlank()) "Opponent" else "Solo Practice"
                                            GameArenaFightScreen(
                                                state = state,
                                                setup = setup,
                                                onPurchaseOrEquipUpgrade = { viewModel.purchaseOrEquipUpgrade(it) },
                                                onUpgradeNextTier = { viewModel.upgradeItemNextLevel(it) },
                                                onToggleEquip = { viewModel.toggleEquipItem(it) },
                                                onUpdateControls = { viewModel.updateControlSettings(it) },
                                                onSetGraphicsQuality = { viewModel.setGraphicsQuality(it) },
                                                onPublishScore = { score, seq ->
                                                    setup.matchSessionId?.let { viewModel.publishOnlineScore(it, setup.isHost, score, seq) }
                                                },
                                                remoteOpponentScore = oppScoreLive,
                                                onSettleMatch = { pScore, bScore ->
                                                    viewModel.settleSkillMatch(GameId.ARENA_FIGHT, setup.mode, setup.playStyle, oppName, setup.bot != null, setup.opponentRating, pScore, bScore)
                                                },
                                                onBack = { navController.popBackStack() }
                                            )
                                        }
                                        composable(Routes.ROCKET_DUEL) {
                                            val setup = state.activeMatchSetup
                                            val liveMatch by remember(setup.matchSessionId) {
                                                viewModel.observeActiveMatch(setup.matchSessionId.orEmpty())
                                            }.collectAsStateWithLifecycle(initialValue = null)
                                            val oppScoreLive = liveMatch?.let { m ->
                                                if (setup.isHost) m.guestScore.toInt() else m.hostScore.toInt()
                                            }
                                            val oppName = setup.opponentName?.takeIf { it.isNotBlank() }
                                                ?: setup.bot?.nameEn
                                                ?: if (!setup.matchSessionId.isNullOrBlank()) "Opponent" else "Solo Practice"
                                            GameRocketDuelScreen(
                                                state = state,
                                                setup = setup,
                                                onPurchaseOrEquipUpgrade = { viewModel.purchaseOrEquipUpgrade(it) },
                                                onUpgradeNextTier = { viewModel.upgradeItemNextLevel(it) },
                                                onToggleEquip = { viewModel.toggleEquipItem(it) },
                                                onUpdateControls = { viewModel.updateControlSettings(it) },
                                                onSetGraphicsQuality = { viewModel.setGraphicsQuality(it) },
                                                onPublishScore = { score, seq ->
                                                    setup.matchSessionId?.let { viewModel.publishOnlineScore(it, setup.isHost, score, seq) }
                                                },
                                                remoteOpponentScore = oppScoreLive,
                                                onSettleMatch = { pScore, bScore ->
                                                    viewModel.settleSkillMatch(GameId.ROCKET_DUEL, setup.mode, setup.playStyle, oppName, setup.bot != null, setup.opponentRating, pScore, bScore)
                                                },
                                                onBack = { navController.popBackStack() }
                                            )
                                        }
                                        composable(Routes.BILLIARDS) {
                                            val setup = state.activeMatchSetup
                                            val liveMatch by remember(setup.matchSessionId) {
                                                viewModel.observeActiveMatch(setup.matchSessionId.orEmpty())
                                            }.collectAsStateWithLifecycle(initialValue = null)
                                            val oppScoreLive = liveMatch?.let { m ->
                                                if (setup.isHost) m.guestScore.toInt() else m.hostScore.toInt()
                                            }
                                            val oppName = setup.opponentName?.takeIf { it.isNotBlank() }
                                                ?: setup.bot?.nameEn
                                                ?: if (!setup.matchSessionId.isNullOrBlank()) "Opponent" else "Solo Practice"
                                            GameBilliardsScreen(
                                                state = state,
                                                setup = setup,
                                                onPurchaseOrEquipUpgrade = { viewModel.purchaseOrEquipUpgrade(it) },
                                                onUpgradeNextTier = { viewModel.upgradeItemNextLevel(it) },
                                                onToggleEquip = { viewModel.toggleEquipItem(it) },
                                                onPublishScore = { score, seq ->
                                                    setup.matchSessionId?.let { viewModel.publishOnlineScore(it, setup.isHost, score, seq) }
                                                },
                                                remoteOpponentScore = oppScoreLive,
                                                onSettleMatch = { pScore, bScore ->
                                                    viewModel.settleSkillMatch(GameId.BILLIARDS, setup.mode, setup.playStyle, oppName, setup.bot != null, setup.opponentRating, pScore, bScore)
                                                },
                                                onBack = { navController.popBackStack() }
                                            )
                                        }
                                        composable(Routes.COLOR_CLASH) {
                                            val setup = state.activeMatchSetup
                                            val liveMatch by remember(setup.matchSessionId) {
                                                viewModel.observeActiveMatch(setup.matchSessionId.orEmpty())
                                            }.collectAsStateWithLifecycle(initialValue = null)
                                            val oppScoreLive = liveMatch?.let { m ->
                                                if (setup.isHost) m.guestScore.toInt() else m.hostScore.toInt()
                                            }
                                            val oppName = setup.opponentName?.takeIf { it.isNotBlank() }
                                                ?: setup.bot?.nameEn
                                                ?: if (!setup.matchSessionId.isNullOrBlank()) "Opponent" else "Solo Practice"
                                            GameColorClashScreen(
                                                state = state,
                                                setup = setup,
                                                onPurchaseOrEquipUpgrade = { viewModel.purchaseOrEquipUpgrade(it) },
                                                onUpgradeNextTier = { viewModel.upgradeItemNextLevel(it) },
                                                onToggleEquip = { viewModel.toggleEquipItem(it) },
                                                onUpdateControls = { viewModel.updateControlSettings(it) },
                                                onSetGraphicsQuality = { viewModel.setGraphicsQuality(it) },
                                                onPublishScore = { score, seq ->
                                                    setup.matchSessionId?.let { viewModel.publishOnlineScore(it, setup.isHost, score, seq) }
                                                },
                                                remoteOpponentScore = oppScoreLive,
                                                onSettleMatch = { pScore, bScore ->
                                                    viewModel.settleSkillMatch(GameId.COLOR_CLASH, setup.mode, setup.playStyle, oppName, setup.bot != null, setup.opponentRating, pScore, bScore)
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
    }

    val mmGame = matchmakingGame
    if (mmGame != null) {
        RealMatchmakingScreen(
            game = mmGame,
            state = state,
            onJoinQueue = { g, mode, style, onRes -> viewModel.joinOnlineMatchmaking(g, mode, style, onRes) },
            onCancelQueue = { gId, isTimeout -> viewModel.cancelOnlineMatchmaking(gId, isTimeout) },
            observeQueueTicket = { gId, uid -> viewModel.observeQueueTicket(gId, uid) },
            observeActiveMatch = { mId -> viewModel.observeActiveMatch(mId) },
            onSetMatchReady = { mId, isHostFlag -> viewModel.setOnlineMatchReady(mId, isHostFlag) },
            onCancelPreparingMatch = { mId -> viewModel.cancelPreparingMatch(mId) },
            onDismiss = { matchmakingGame = null },
            onStartMatch = { setup ->
                matchmakingGame = null
                viewModel.updateMatchSetup(setup)
                launchGameRoute(setup.gameId)
            }
        )
    }
}

