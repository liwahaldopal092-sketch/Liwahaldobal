package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.domain.model.*
import com.example.i18n.AppLanguage
import com.example.i18n.LocalStrings
import com.example.ui.ClubUiState
import com.example.ui.components.EsportsScreenBackground
import com.example.ui.components.GlassCard
import com.example.ui.components.StatusBadge
import com.example.ui.components.SubScreenTopBar
import com.example.ui.theme.*

@Composable
fun AdminDashboardScreen(
    state: ClubUiState,
    onExitAdminRole: () -> Unit,
    onToggleGame: (GameCatalogItem) -> Unit,
    onUpdateGameFees: (GameCatalogItem, Int, Int) -> Unit,
    onUpsertUpgrade: (UpgradeItem, Int, Boolean) -> Unit,
    onUpsertQuestion: (BrainQuestion) -> Unit,
    onDeleteQuestion: (String) -> Unit,
    onSaveEconomy: (EconomyConfig) -> Unit,
    onReviewShamCash: (String, Boolean) -> Unit,
    onAdjustBalance: (Int, String) -> Unit,
    onUpsertPackage: (PointPackage) -> Unit,
    onToggleSuspendPlayer: (PlayerAccount) -> Unit,
    onUpsertPromo: (PromoBanner) -> Unit,
    onCreateTournament: (TournamentItem) -> Unit,
    onPublishTournamentWinner: (String, String) -> Unit,
    onUpsertMission: (MissionItem) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val s = LocalStrings.current
    val lang = state.language
    val role = state.activeAdminRole

    // Role-based permissions check
    if (role == AdminRole.NONE) {
        EsportsScreenBackground {
            Column(modifier = Modifier.fillMaxSize().statusBarsPadding().padding(24.dp)) {
                SubScreenTopBar(title = s.adminPortal, onBack = onBack)
                GlassCard(accentColor = CrimsonAlert) {
                    Text("Access Denied — Authenticate via Profile Admin Portal", color = CrimsonAlert)
                }
            }
        }
        return
    }

    val availableTabs = remember(role) {
        buildList {
            add(0 to s.adminOverview)
            if (role == AdminRole.SUPER_ADMIN || role == AdminRole.ADMIN) {
                add(1 to s.adminGames)
                add(2 to s.adminQuestions)
                add(4 to s.adminPlayers)
            }
            if (role == AdminRole.SUPER_ADMIN) {
                add(3 to s.adminEconomy)
            }
            add(5 to s.adminPromos)
            add(6 to s.adminAuditLog)
        }
    }
    var selectedTab by remember(role) { mutableIntStateOf(availableTabs.first().first) }

    EsportsScreenBackground {
        Column(modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().testTag("admin_dashboard_screen")) {
            SubScreenTopBar(
                title = s.adminDashboardTitle,
                subtitle = if (lang == AppLanguage.AR) role.titleAr else role.titleEn,
                onBack = onBack,
                trailing = {
                    IconButton(onClick = {
                        onExitAdminRole()
                        onBack()
                    }) {
                        Icon(Icons.Default.Logout, contentDescription = "Exit Admin", tint = CrimsonAlert)
                    }
                }
            )

            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(availableTabs) { (tabId, label) ->
                    FilterChip(
                        selected = selectedTab == tabId,
                        onClick = { selectedTab = tabId },
                        label = { Text(label) },
                        modifier = Modifier.testTag("admin_tab_$tabId")
                    )
                }
            }

            Spacer(Modifier.height(8.dp))

            when (selectedTab) {
                0 -> AdminOverviewPanel(state = state)
                1 -> AdminGamesAndUpgradesPanel(
                    state = state,
                    onToggleGame = onToggleGame,
                    onUpdateGameFees = onUpdateGameFees,
                    onUpsertUpgrade = onUpsertUpgrade
                )
                2 -> AdminQuestionBankPanel(
                    state = state,
                    onUpsertQuestion = onUpsertQuestion,
                    onDeleteQuestion = onDeleteQuestion
                )
                3 -> AdminEconomyPanel(
                    state = state,
                    onSaveEconomy = onSaveEconomy,
                    onReviewShamCash = onReviewShamCash,
                    onAdjustBalance = onAdjustBalance,
                    onUpsertPackage = onUpsertPackage
                )
                4 -> AdminPlayersPanel(
                    state = state,
                    onToggleSuspendPlayer = onToggleSuspendPlayer
                )
                5 -> AdminPromosAndTournamentsPanel(
                    state = state,
                    onUpsertPromo = onUpsertPromo,
                    onCreateTournament = onCreateTournament,
                    onPublishTournamentWinner = onPublishTournamentWinner,
                    onUpsertMission = onUpsertMission
                )
                6 -> AdminAuditLogPanel(state = state)
            }
        }
    }
}

@Composable
private fun AdminOverviewPanel(state: ClubUiState) {
    val s = LocalStrings.current
    val lang = state.language
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                KpiCard("Users", "${state.allPlayers.size}", ElectricBlue, Modifier.weight(1f))
                KpiCard("Matches", "${state.matchHistory.size}", ElectricPurpleGlow, Modifier.weight(1f))
                KpiCard("Games", "${state.games.count { it.enabled }}/${state.games.size}", EmeraldWin, Modifier.weight(1f))
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                KpiCard("Points Issued", "${state.wallet.totalEarned}", AmberGold, Modifier.weight(1f))
                KpiCard("Platform 25%", "${state.wallet.platformCommissionPool}", ElectricCyan, Modifier.weight(1f))
                KpiCard("Health", "100% OK", EmeraldWin, Modifier.weight(1f))
            }
        }
        item {
            GlassCard(accentColor = ElectricCyan) {
                Text("Active Tournaments: ${state.tournaments.size} • Active Promos: ${state.promoBanners.count { it.active }}", color = PureWhite, style = MaterialTheme.typography.titleSmall)
                Text("Questions in Bank: ${state.questions.size} • Sham Cash: ${if (state.economyConfig.shamCashEnabled) "SANDBOX" else "DISABLED"}", color = SoftSilver, style = MaterialTheme.typography.bodySmall)
            }
        }
        item {
            Text(s.txLedgerTitle, style = MaterialTheme.typography.titleMedium, color = PureWhite)
        }
        items(state.transactions.take(6), key = { it.id }) { tx ->
            GlassCard {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(if (lang == AppLanguage.AR) tx.descriptionAr else tx.descriptionEn, style = MaterialTheme.typography.bodyMedium, color = PureWhite)
                        Text("${tx.txRef} • ${tx.status.name}", style = MaterialTheme.typography.labelSmall, color = MutedSlate)
                    }
                    Text("${tx.amount}", color = if (tx.amount >= 0) EmeraldWin else CrimsonAlert, style = MaterialTheme.typography.titleSmall)
                }
            }
        }
    }
}

@Composable
private fun KpiCard(title: String, value: String, color: androidx.compose.ui.graphics.Color, modifier: Modifier = Modifier) {
    GlassCard(accentColor = color, modifier = modifier) {
        Text(title, style = MaterialTheme.typography.labelSmall, color = MutedSlate, maxLines = 1)
        Spacer(Modifier.height(4.dp))
        Text(value, style = MaterialTheme.typography.titleLarge, color = color, maxLines = 1)
    }
}

@Composable
private fun AdminAuditLogPanel(state: ClubUiState) {
    val lang = state.language
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(state.auditLogs, key = { it.id }) { log ->
            GlassCard {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    StatusBadge(log.actorRole.name, ElectricCyan)
                    Text(log.actorName, style = MaterialTheme.typography.labelSmall, color = MutedSlate)
                }
                Spacer(Modifier.height(4.dp))
                Text(if (lang == AppLanguage.AR) log.actionAr else log.actionEn, style = MaterialTheme.typography.bodyMedium, color = PureWhite)
                Text("Target: ${log.targetId}", style = MaterialTheme.typography.labelSmall, color = MutedSlate)
            }
        }
    }
}
