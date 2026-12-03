package com.example

import android.app.Activity
import android.app.Application
import android.os.Bundle
import com.example.data.local.*
import com.example.data.remote.FirebaseProductionRepository
import com.example.domain.repository.*
import com.google.firebase.FirebaseApp
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class AppContainer(
    private val application: Application,
    revokeStaleAdminSessions: Boolean = false
) {
    internal val appContext: Application get() = application
    val database: OneVOneDatabase = OneVOneDatabase.build(application)
    val adminGuard: AdminAuthorizationGuard = AdminAuthorizationGuard(database)

    val authRepository: AuthRepository = LocalAuthRepository(database, adminGuard)
    val settingsRepository: SettingsRepository = LocalSettingsRepository(application)
    val walletRepository: WalletRepository = LocalWalletRepository(database, adminGuard)
    val userRepository: UserRepository = LocalUserRepository(database, adminGuard)
    val gameCatalogRepository: GameCatalogRepository = LocalGameCatalogRepository(database, walletRepository, adminGuard)
    val referralRepository: ReferralRepository = LocalReferralRepository(database, walletRepository, adminGuard)
    val cmsRepository: CmsRepository = LocalCmsRepository(application, database, adminGuard)
    val luckRepository: LuckRepository = LocalLuckRepository(database, walletRepository, adminGuard)
    val matchRepository: MatchRepository = LocalMatchRepository(database)
    val rankingRepository: RankingRepository = LocalRankingRepository(database)
    val tournamentRepository: TournamentRepository = LocalTournamentRepository(database, adminGuard)
    val rewardsRepository: RewardsRepository = LocalRewardsRepository(database, walletRepository, adminGuard)
    val adminRepository: AdminRepository = LocalAdminRepository(database, adminGuard)
    val messagingRepository: MessagingRepository = LocalMessagingRepository(application, database, adminGuard)
    val dynamicUiRepository: DynamicUiRepository = LocalDynamicUiRepository(database, adminGuard)
    val currencyMigrationRepository: CurrencyMigrationRepository = LocalCurrencyMigrationRepository(database, adminGuard)

    val isFirebaseAvailable: Boolean
        get() = if (android.os.Build.FINGERPRINT.equals("robolectric", ignoreCase = true)) {
            false
        } else try {
            if (FirebaseApp.getApps(application).isEmpty()) {
                FirebaseApp.initializeApp(application) != null
            } else true
        } catch (_: Throwable) {
            false
        }

    val productionRepository: FirebaseProductionRepository by lazy {
        if (FirebaseApp.getApps(application).isEmpty()) {
            FirebaseApp.initializeApp(application)
        }
        FirebaseProductionRepository(application, database)
    }

    private val _isAppInForeground = MutableStateFlow(true)
    val isAppInForeground: StateFlow<Boolean> = _isAppInForeground.asStateFlow()

    internal fun setForegroundState(inForeground: Boolean) {
        _isAppInForeground.value = inForeground
    }

    private val initializer = LocalDatabaseInitializer(database, revokeStaleAdminSessions)

    init {
        initializer.seedIfNeeded()
    }

    suspend fun awaitInitialized() = initializer.awaitSeeded()
}

class OneVOneApplication : Application(), Application.ActivityLifecycleCallbacks {
    lateinit var container: AppContainer
        private set

    private var startedActivityCount: Int = 0

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this, revokeStaleAdminSessions = true)
        container.setForegroundState(false)
        registerActivityLifecycleCallbacks(this)
    }

    override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit

    override fun onActivityStarted(activity: Activity) {
        startedActivityCount += 1
        container.setForegroundState(true)
    }

    override fun onActivityResumed(activity: Activity) {
        if (!container.isAppInForeground.value) {
            container.setForegroundState(true)
        }
    }

    override fun onActivityPaused(activity: Activity) = Unit

    override fun onActivityStopped(activity: Activity) {
        startedActivityCount = (startedActivityCount - 1).coerceAtLeast(0)
        if (startedActivityCount == 0 && !activity.isChangingConfigurations) {
            container.setForegroundState(false)
        }
    }

    override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit

    override fun onActivityDestroyed(activity: Activity) = Unit
}
