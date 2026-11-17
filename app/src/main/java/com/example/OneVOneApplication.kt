package com.example

import android.app.Application
import com.example.data.local.*
import com.example.domain.repository.*

class AppContainer(application: Application) {
    val database: OneVOneDatabase = OneVOneDatabase.build(application)

    val authRepository: AuthRepository = LocalAuthRepository(application)
    val settingsRepository: SettingsRepository = LocalSettingsRepository(application)
    val walletRepository: WalletRepository = LocalWalletRepository(database)
    val userRepository: UserRepository = LocalUserRepository(database)
    val gameCatalogRepository: GameCatalogRepository = LocalGameCatalogRepository(database, walletRepository)
    val matchRepository: MatchRepository = LocalMatchRepository(database)
    val rankingRepository: RankingRepository = LocalRankingRepository(database)
    val tournamentRepository: TournamentRepository = LocalTournamentRepository(database)
    val rewardsRepository: RewardsRepository = LocalRewardsRepository(database, walletRepository)
    val adminRepository: AdminRepository = LocalAdminRepository(database)

    init {
        LocalDatabaseInitializer(database).seedIfNeeded()
    }
}

class OneVOneApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
