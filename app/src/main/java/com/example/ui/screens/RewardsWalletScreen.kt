package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.model.*
import com.example.i18n.AppLanguage
import com.example.i18n.LocalStrings
import com.example.ui.ClubUiState
import com.example.ui.components.GlassCard
import com.example.ui.components.NeonGradientButton
import com.example.ui.components.StatusBadge
import com.example.ui.theme.*

@Composable
fun RewardsWalletScreen(
    state: ClubUiState,
    initialTab: Int = 0,
    onClaimDailyLogin: () -> Unit,
    onClaimMission: (String) -> Unit,
    onClaimDemoPackage: (PointPackage) -> Unit,
    onSubmitShamCashEvidence: (Int, String) -> Unit
) {
    val s = LocalStrings.current
    val lang = state.language
    var tabIndex by remember(initialTab) { mutableIntStateOf(initialTab) }
    var shamEvidence by remember { mutableStateOf("") }
    var shamAmount by remember { mutableStateOf("500") }

    Column(modifier = Modifier.fillMaxSize().testTag("rewards_wallet_screen")) {
        TabRow(selectedTabIndex = tabIndex, containerColor = DeepNavySurface, contentColor = PureWhite) {
            Tab(selected = tabIndex == 0, onClick = { tabIndex = 0 }, text = { Text(s.rewardsHubTitle) })
            Tab(selected = tabIndex == 1, onClick = { tabIndex = 1 }, text = { Text(s.walletTitle) })
        }

        if (tabIndex == 0) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    GlassCard(accentColor = AmberGold) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.CardGiftcard, contentDescription = null, tint = AmberGold)
                                    Text(s.dailyLoginReward, style = MaterialTheme.typography.titleMedium, color = PureWhite)
                                }
                                Text("+150 ${s.pointsLabel} • +80 XP", style = MaterialTheme.typography.bodySmall, color = AmberGold)
                            }
                            Button(
                                onClick = onClaimDailyLogin,
                                enabled = !state.dailyLoginClaimed,
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                            ) { Text(if (state.dailyLoginClaimed) s.claimed else s.claim) }
                        }
                    }
                }

                items(state.missions.filter { it.active }, key = { it.id }) { m ->
                    val ready = m.progress >= m.target && !m.claimed
                    GlassCard(accentColor = if (ready) EmeraldWin else GlassBorder) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                StatusBadge(m.type.name, ElectricBlue)
                                Text(if (lang == AppLanguage.AR) m.titleAr else m.titleEn, style = MaterialTheme.typography.titleMedium, color = PureWhite)
                                Text(if (lang == AppLanguage.AR) m.descAr else m.descEn, style = MaterialTheme.typography.bodySmall, color = SoftSilver)
                                LinearProgressIndicator(
                                    progress = { (m.progress.toFloat() / m.target.coerceAtLeast(1)).coerceIn(0f, 1f) },
                                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(4.dp)),
                                    color = ElectricPurple,
                                    trackColor = SubtleDivider
                                )
                                Text(
                                    text = "${m.progress}/${m.target} • +${m.rewardPoints} ${s.pointsLabel} • +${m.rewardXp} XP",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ElectricCyan
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            FilledTonalButton(
                                onClick = { onClaimMission(m.id) },
                                enabled = ready,
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                            ) {
                                Text(if (m.claimed) s.claimed else s.claim)
                            }
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    GlassCard(accentColor = ElectricPurple) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.AccountBalanceWallet, contentDescription = null, tint = ElectricCyan)
                            Text(s.walletTitle, style = MaterialTheme.typography.titleLarge, color = PureWhite)
                        }
                        Spacer(Modifier.height(6.dp))
                        Text("${state.wallet.currentPoints} ${s.pointsLabel}", style = MaterialTheme.typography.displayLarge, color = PureWhite)
                        Spacer(Modifier.height(10.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            WalletStatMini(s.availableLabel, state.wallet.availablePoints, EmeraldWin)
                            WalletStatMini(s.reservedLabel, state.wallet.reservedPoints, AmberGold)
                            WalletStatMini(s.earnedLabel, state.wallet.totalEarned, ElectricBlue)
                            WalletStatMini(s.spentLabel, state.wallet.totalSpent, CrimsonAlert)
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(s.paymentDisabledNotice, style = MaterialTheme.typography.bodySmall, color = MutedSlate)
                    }
                }

                // Demo Point Packages
                item {
                    Text(s.demoPackagesTitle, style = MaterialTheme.typography.titleMedium, color = PureWhite)
                    Spacer(Modifier.height(8.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        state.packages.filter { it.enabled }.forEach { pkg ->
                            GlassCard(accentColor = ElectricBlue) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Column {
                                        Text("${pkg.points} + ${pkg.bonusPoints} ${s.pointsLabel}", style = MaterialTheme.typography.titleMedium, color = PureWhite)
                                        Text(if (lang == AppLanguage.AR) pkg.priceLabelAr else pkg.priceLabelEn, style = MaterialTheme.typography.bodySmall, color = ElectricCyan)
                                    }
                                    NeonGradientButton(
                                        text = s.claim,
                                        onClick = { onClaimDemoPackage(pkg) },
                                        testTag = "claim_pkg_${pkg.points}"
                                    )
                                }
                            }
                        }
                    }
                }

                // Configurable Syrian Sham Cash Future Verification Workflow (Disabled by Default)
                item {
                    GlassCard(accentColor = AmberGold) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Verified, contentDescription = null, tint = AmberGold)
                            Text(s.shamCashTitle, style = MaterialTheme.typography.titleMedium, color = PureWhite)
                        }
                        Spacer(Modifier.height(6.dp))
                        StatusBadge(
                            text = if (state.economyConfig.shamCashEnabled) "ENABLED (SANDBOX)" else "DISABLED BY DEFAULT",
                            color = if (state.economyConfig.shamCashEnabled) EmeraldWin else CrimsonAlert
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(s.shamCashDisabledNote, style = MaterialTheme.typography.bodySmall, color = SoftSilver)
                        Spacer(Modifier.height(10.dp))
                        OutlinedTextField(
                            value = shamAmount,
                            onValueChange = { shamAmount = it.filter { c -> c.isDigit() } },
                            label = { Text(s.pointsLabel) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            value = shamEvidence,
                            onValueChange = { shamEvidence = it },
                            label = { Text(if (lang == AppLanguage.AR) "مرجع إيصال شام كاش (للمراجعة الإدارية فقط)" else "Sham Cash Receipt Reference (Admin review only)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = {
                                val amt = shamAmount.toIntOrNull() ?: 500
                                if (shamEvidence.isNotBlank()) {
                                    onSubmitShamCashEvidence(amt, shamEvidence)
                                    shamEvidence = ""
                                }
                            },
                            enabled = shamEvidence.isNotBlank(),
                            modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp)
                        ) { Text(s.submitEvidence) }
                    }
                }

                // Transaction Ledger
                item {
                    Text(s.txLedgerTitle, style = MaterialTheme.typography.titleMedium, color = PureWhite)
                }
                items(state.transactions, key = { it.id }) { tx ->
                    val amtCol = if (tx.amount >= 0) EmeraldWin else CrimsonAlert
                    GlassCard {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(if (lang == AppLanguage.AR) tx.descriptionAr else tx.descriptionEn, style = MaterialTheme.typography.titleSmall, color = PureWhite)
                                Text("${tx.txRef} • ${tx.status.name}", style = MaterialTheme.typography.labelSmall, color = MutedSlate)
                            }
                            Text(
                                text = if (tx.amount >= 0) "+${tx.amount}" else "${tx.amount}",
                                style = MaterialTheme.typography.titleMedium,
                                color = amtCol,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WalletStatMini(label: String, value: Int, color: androidx.compose.ui.graphics.Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MutedSlate)
        Text("$value", style = MaterialTheme.typography.titleSmall, color = color, fontWeight = FontWeight.Bold)
    }
}
