package com.example

import android.app.Application
import com.example.data.local.*
import com.example.domain.repository.*

class AppContainer(
    application: Application,
    revokeStaleAdminSessions: Boolean = false
) {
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

    private val initializer = LocalDatabaseInitializer(database, revokeStaleAdminSessions)

    init {
        initializer.seedIfNeeded()
    }

    suspend fun awaitInitialized() = initializer.awaitSeeded()
}

class OneVOneApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this, revokeStaleAdminSessions = true)
    }
}
