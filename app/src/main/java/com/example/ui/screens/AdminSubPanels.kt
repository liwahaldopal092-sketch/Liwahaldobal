package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.domain.model.*
import com.example.i18n.AppLanguage
import com.example.i18n.LocalStrings
import com.example.ui.ClubUiState
import com.example.ui.components.GlassCard
import com.example.ui.components.NeonGradientButton
import com.example.ui.components.StatusBadge
import com.example.ui.theme.*
import java.util.UUID

@Composable
fun AdminGamesAndUpgradesPanel(
    state: ClubUiState,
    onToggleGame: (GameCatalogItem) -> Unit,
    onUpdateGameFees: (GameCatalogItem, Int, Int) -> Unit,
    onUpsertUpgrade: (UpgradeItem, Int, Boolean) -> Unit
) {
    val lang = state.language
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { Text("Games Configuration", style = MaterialTheme.typography.titleMedium, color = PureWhite) }
        items(state.games, key = { it.id.code }) { game ->
            var entryInput by remember(game.entryFeeDemo) { mutableStateOf(game.entryFeeDemo.toString()) }
            GlassCard(accentColor = if (game.enabled) ElectricBlue else CrimsonAlert) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(if (lang == AppLanguage.AR) game.titleAr else game.titleEn, style = MaterialTheme.typography.titleSmall, color = PureWhite)
                        Text("Entry: ${game.entryFeeDemo} • Reward: ${game.defaultRewardDemo}", style = MaterialTheme.typography.bodySmall, color = MutedSlate)
                    }
                    Switch(checked = game.enabled, onCheckedChange = { onToggleGame(game) })
                }
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = entryInput,
                        onValueChange = { entryInput = it.filter { c -> c.isDigit() } },
                        label = { Text("Entry") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            val e = entryInput.toIntOrNull() ?: game.entryFeeDemo
                            onUpdateGameFees(game, e, (e * 2 * state.economyConfig.winnerPercent) / 100)
                        },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                    ) { Text("Update") }
                }
            }
        }
        item { Text("Equipment & Upgrade Prices", style = MaterialTheme.typography.titleMedium, color = PureWhite) }
        items(state.upgrades, key = { it.id }) { upg ->
            GlassCard {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(if (lang == AppLanguage.AR) upg.nameAr else upg.nameEn, style = MaterialTheme.typography.titleSmall, color = PureWhite)
                        Text("${upg.gameId.code} • ${upg.pricePoints} PTS", style = MaterialTheme.typography.bodySmall, color = ElectricCyan)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(onClick = { onUpsertUpgrade(upg, (upg.pricePoints + 25), upg.available) }) { Text("+25") }
                        Switch(checked = upg.available, onCheckedChange = { onUpsertUpgrade(upg, upg.pricePoints, it) })
                    }
                }
            }
        }
    }
}

@Composable
fun AdminQuestionBankPanel(
    state: ClubUiState,
    onUpsertQuestion: (BrainQuestion) -> Unit,
    onDeleteQuestion: (String) -> Unit
) {
    val s = LocalStrings.current
    val lang = state.language
    var showAddForm by remember { mutableStateOf(false) }
    var promptAr by remember { mutableStateOf("") }
    var promptEn by remember { mutableStateOf("") }
    var opt1 by remember { mutableStateOf("") }
    var opt2 by remember { mutableStateOf("") }
    var opt3 by remember { mutableStateOf("") }
    var opt4 by remember { mutableStateOf("") }
    var explanationAr by remember { mutableStateOf("") }
    var explanationEn by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf(BrainCategory.LOGIC) }
    var correctIdx by remember { mutableIntStateOf(0) }
    var exportPreview by remember { mutableStateOf(false) }
    var randomizedOrder by remember { mutableStateOf(false) }

    val displayed = remember(state.questions, randomizedOrder) {
        if (randomizedOrder) state.questions.shuffled() else state.questions
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                NeonGradientButton(
                    text = s.addQuestion,
                    icon = Icons.Default.Add,
                    onClick = { showAddForm = !showAddForm },
                    modifier = Modifier.weight(1f),
                    testTag = "admin_add_question_toggle"
                )
                OutlinedButton(
                    onClick = { randomizedOrder = !randomizedOrder },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Icon(Icons.Default.Shuffle, contentDescription = null)
                }
                OutlinedButton(
                    onClick = { exportPreview = !exportPreview },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) { Text("JSON") }
            }
        }

        if (exportPreview) {
            item {
                GlassCard(accentColor = ElectricCyan) {
                    Text("Exported ${state.questions.size} Brain Duel questions (AR/EN):", style = MaterialTheme.typography.labelLarge, color = ElectricCyan)
                    Text(
                        text = state.questions.take(4).joinToString("\n") { "{\"id\":\"${it.id}\",\"cat\":\"${it.category}\",\"en\":\"${it.promptEn}\"}" },
                        style = MaterialTheme.typography.labelSmall,
                        color = SoftSilver
                    )
                }
            }
        }

        if (showAddForm) {
            item {
                GlassCard(accentColor = ElectricPurple) {
                    Text(s.addQuestion, style = MaterialTheme.typography.titleMedium, color = PureWhite)
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        BrainCategory.entries.forEach { cat ->
                            FilterChip(selected = selectedCategory == cat, onClick = { selectedCategory = cat }, label = { Text(cat.name.take(3)) })
                        }
                    }
                    OutlinedTextField(value = promptAr, onValueChange = { promptAr = it }, label = { Text("السؤال بالعربية") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = promptEn, onValueChange = { promptEn = it }, label = { Text("Question (English)") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = opt1, onValueChange = { opt1 = it }, label = { Text("Choice 1 (Correct if idx 0)") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = opt2, onValueChange = { opt2 = it }, label = { Text("Choice 2") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = opt3, onValueChange = { opt3 = it }, label = { Text("Choice 3") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = opt4, onValueChange = { opt4 = it }, label = { Text("Choice 4") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = explanationEn, onValueChange = { explanationEn = it }, label = { Text("Explanation (EN)") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = explanationAr, onValueChange = { explanationAr = it }, label = { Text("التفسير (AR)") }, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(8.dp))
                    NeonGradientButton(
                        text = s.save,
                        enabled = promptEn.isNotBlank() && opt1.isNotBlank() && opt2.isNotBlank(),
                        onClick = {
                            val opts = listOf(opt1, opt2, opt3, opt4).filter { it.isNotBlank() }
                            onUpsertQuestion(
                                BrainQuestion(
                                    id = "q_custom_${UUID.randomUUID().toString().take(6)}",
                                    category = selectedCategory,
                                    difficulty = 2,
                                    timeLimitSec = 14,
                                    promptAr = promptAr.ifBlank { promptEn },
                                    promptEn = promptEn,
                                    optionsAr = opts,
                                    optionsEn = opts,
                                    correctIndex = correctIdx.coerceIn(0, opts.lastIndex),
                                    explanationAr = explanationAr.ifBlank { "إجابة مخصصة" },
                                    explanationEn = explanationEn.ifBlank { "Custom admin question" }
                                )
                            )
                            promptAr = ""; promptEn = ""; opt1 = ""; opt2 = ""; opt3 = ""; opt4 = ""
                            showAddForm = false
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        items(displayed, key = { it.id }) { q ->
            GlassCard {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    StatusBadge(q.category.name, ElectricBlue)
                    Row {
                        Switch(checked = q.active, onCheckedChange = { onUpsertQuestion(q.copy(active = it)) })
                        IconButton(onClick = { onDeleteQuestion(q.id) }) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete", tint = CrimsonAlert)
                        }
                    }
                }
                Text(if (lang == AppLanguage.AR) q.promptAr else q.promptEn, style = MaterialTheme.typography.titleSmall, color = PureWhite)
                Text("Correct: ${(if (lang == AppLanguage.AR) q.optionsAr else q.optionsEn).getOrNull(q.correctIndex) ?: ""}", style = MaterialTheme.typography.bodySmall, color = EmeraldWin)
            }
        }
    }
}

@Composable
fun AdminEconomyPanel(
    state: ClubUiState,
    onSaveEconomy: (EconomyConfig) -> Unit,
    onReviewShamCash: (String, Boolean) -> Unit,
    onAdjustBalance: (Int, String) -> Unit,
    onUpsertPackage: (PointPackage) -> Unit
) {
    val s = LocalStrings.current
    var commission by remember(state.economyConfig) { mutableStateOf(state.economyConfig.commissionPercent.toString()) }
    var shamEnabled by remember(state.economyConfig) { mutableStateOf(state.economyConfig.shamCashEnabled) }
    var adjustDelta by remember { mutableStateOf("200") }
    var adjustReason by remember { mutableStateOf("Admin QA Test") }
    val pendingSham = remember(state.transactions) {
        state.transactions.filter { it.type == TxType.SHAM_CASH_REQUEST && it.status == TxStatus.PENDING_REVIEW }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            GlassCard(accentColor = ElectricPurple) {
                Text("Commission & Payment Gate", style = MaterialTheme.typography.titleMedium, color = PureWhite)
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = commission,
                    onValueChange = { commission = it.filter { c -> c.isDigit() } },
                    label = { Text("Platform Commission % (Default 25)") },
                    modifier = Modifier.fillMaxWidth()
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Sham Cash Sandbox Mode", color = SoftSilver)
                    Switch(checked = shamEnabled, onCheckedChange = { shamEnabled = it })
                }
                NeonGradientButton(
                    text = s.save,
                    onClick = {
                        val c = (commission.toIntOrNull() ?: 25).coerceIn(0, 50)
                        onSaveEconomy(state.economyConfig.copy(commissionPercent = c, winnerPercent = 100 - c, shamCashEnabled = shamEnabled))
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        item {
            GlassCard(accentColor = AmberGold) {
                Text("Adjust Demo Player Balance", style = MaterialTheme.typography.titleMedium, color = PureWhite)
                OutlinedTextField(value = adjustDelta, onValueChange = { adjustDelta = it }, label = { Text("Points Delta (+/-)") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = adjustReason, onValueChange = { adjustReason = it }, label = { Text("Audit Reason") }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                Button(onClick = { onAdjustBalance(adjustDelta.toIntOrNull() ?: 0, adjustReason) }, modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp)) {
                    Text("Apply & Log")
                }
            }
        }

        item {
            Text("Demo Packages Config", style = MaterialTheme.typography.titleMedium, color = PureWhite)
        }
        items(state.packages, key = { it.id }) { pkg ->
            GlassCard {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("${pkg.points} + ${pkg.bonusPoints} Bonus", color = PureWhite)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { onUpsertPackage(pkg.copy(bonusPoints = pkg.bonusPoints + 25)) }) { Text("+25 Bonus") }
                        Switch(checked = pkg.enabled, onCheckedChange = { onUpsertPackage(pkg.copy(enabled = it)) })
                    }
                }
            }
        }

        if (pendingSham.isNotEmpty()) {
            item { Text("Pending Sham Cash Evidence Review", style = MaterialTheme.typography.titleMedium, color = AmberGold) }
            items(pendingSham, key = { it.id }) { tx ->
                GlassCard(accentColor = AmberGold) {
                    Text("${tx.txRef} • ${tx.amount} ${s.pointsLabel}", color = PureWhite, style = MaterialTheme.typography.titleSmall)
                    Text("Evidence: ${tx.evidenceNote}", color = SoftSilver, style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(onClick = { onReviewShamCash(tx.id, true) }, colors = ButtonDefaults.buttonColors(containerColor = EmeraldWin), modifier = Modifier.weight(1f)) {
                            Text(s.approveAction)
                        }
                        OutlinedButton(onClick = { onReviewShamCash(tx.id, false) }, modifier = Modifier.weight(1f)) {
                            Text(s.rejectAction, color = CrimsonAlert)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AdminPlayersPanel(
    state: ClubUiState,
    onToggleSuspendPlayer: (PlayerAccount) -> Unit
) {
    val s = LocalStrings.current
    var search by remember { mutableStateOf("") }
    val filtered = remember(state.allPlayers, search) {
        state.allPlayers.filter { it.username.contains(search, ignoreCase = true) }
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                label = { Text("Search Players") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }
        items(filtered, key = { it.id }) { p ->
            GlassCard(accentColor = if (p.isSuspended) CrimsonAlert else GlassBorder) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${p.username} (Elo ${p.eloRating})", style = MaterialTheme.typography.titleSmall, color = PureWhite)
                        Text("LVL ${p.level} • W:${p.wins} / L:${p.losses} • ${if (p.isSuspended) "SUSPENDED" else "ACTIVE"}", style = MaterialTheme.typography.bodySmall, color = MutedSlate)
                    }
                    if (!p.isCurrentUser) {
                        OutlinedButton(onClick = { onToggleSuspendPlayer(p) }) {
                            Text(if (p.isSuspended) s.reactivateAction else s.suspendAction)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AdminPromosAndTournamentsPanel(
    state: ClubUiState,
    onUpsertPromo: (PromoBanner) -> Unit,
    onCreateTournament: (TournamentItem) -> Unit,
    onPublishTournamentWinner: (String, String) -> Unit,
    onUpsertMission: (MissionItem) -> Unit
) {
    val lang = state.language
    var promoTitleEn by remember { mutableStateOf("") }
    var promoTitleAr by remember { mutableStateOf("") }
    var tourTitleEn by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            GlassCard(accentColor = ElectricPurple) {
                Text("Create Promotional Campaign", style = MaterialTheme.typography.titleMedium, color = PureWhite)
                OutlinedTextField(value = promoTitleEn, onValueChange = { promoTitleEn = it }, label = { Text("Banner Title (EN)") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = promoTitleAr, onValueChange = { promoTitleAr = it }, label = { Text("عنوان الحملة (AR)") }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                NeonGradientButton(
                    text = "Publish Promo",
                    enabled = promoTitleEn.isNotBlank(),
                    onClick = {
                        onUpsertPromo(
                            PromoBanner(
                                id = "promo_${UUID.randomUUID().toString().take(6)}",
                                titleAr = promoTitleAr.ifBlank { promoTitleEn },
                                titleEn = promoTitleEn,
                                subtitleAr = "حملة جديدة من لوحة الإدارة",
                                subtitleEn = "New campaign launched from Admin Studio",
                                ctaAr = "استكشف الآن",
                                ctaEn = "Explore Now",
                                placement = PromoPlacement.HOME,
                                priority = 1,
                                active = true,
                                audience = "All Players",
                                startDate = "2026-11-16",
                                endDate = "2026-12-31"
                            )
                        )
                        promoTitleEn = ""; promoTitleAr = ""
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
        items(state.promoBanners, key = { it.id }) { b ->
            GlassCard {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(if (lang == AppLanguage.AR) b.titleAr else b.titleEn, color = PureWhite, style = MaterialTheme.typography.titleSmall)
                        Text("${b.placement.name} • Priority ${b.priority}", color = MutedSlate, style = MaterialTheme.typography.bodySmall)
                    }
                    Switch(checked = b.active, onCheckedChange = { onUpsertPromo(b.copy(active = it)) })
                }
            }
        }
        item {
            GlassCard(accentColor = ElectricBlue) {
                Text("Quick Create Tournament", style = MaterialTheme.typography.titleMedium, color = PureWhite)
                OutlinedTextField(value = tourTitleEn, onValueChange = { tourTitleEn = it }, label = { Text("Tournament Title") }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                Button(
                    enabled = tourTitleEn.isNotBlank(),
                    onClick = {
                        onCreateTournament(
                            TournamentItem(
                                id = "tour_${UUID.randomUUID().toString().take(6)}",
                                titleAr = tourTitleEn,
                                titleEn = tourTitleEn,
                                gameId = GameId.BRAIN_DUEL,
                                format = TournamentFormat.SINGLE_ELIMINATION,
                                maxPlayers = 8,
                                registeredPlayers = listOf("Tariq_GM", "Bot-Apex"),
                                userRegistered = false,
                                entryFeeDemo = 100,
                                prizePoolDemo = 600,
                                minDivision = RankDivision.BRONZE,
                                scheduleAr = "غداً • 20:00",
                                scheduleEn = "Tomorrow • 20:00",
                                status = "OPEN",
                                bracketPairs = listOf("Tariq_GM vs Bot-Apex")
                            )
                        )
                        tourTitleEn = ""
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Create Tournament") }
            }
        }
        items(state.tournaments, key = { it.id }) { t ->
            GlassCard {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(if (lang == AppLanguage.AR) t.titleAr else t.titleEn, color = PureWhite, modifier = Modifier.weight(1f))
                    if (t.status != "COMPLETED") {
                        OutlinedButton(onClick = { onPublishTournamentWinner(t.id, t.registeredPlayers.firstOrNull() ?: "Tariq_GM") }) {
                            Text("Publish Winner")
                        }
                    }
                }
            }
        }
        item {
            Text("Missions Control", style = MaterialTheme.typography.titleMedium, color = PureWhite)
        }
        items(state.missions, key = { it.id }) { m ->
            GlassCard {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(if (lang == AppLanguage.AR) m.titleAr else m.titleEn, color = PureWhite, modifier = Modifier.weight(1f))
                    Switch(checked = m.active, onCheckedChange = { onUpsertMission(m.copy(active = it)) })
                }
            }
        }
    }
}
