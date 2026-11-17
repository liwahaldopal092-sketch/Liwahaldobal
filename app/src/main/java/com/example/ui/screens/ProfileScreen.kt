package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.domain.economy.CompetitionEconomy
import com.example.domain.model.AdminRole
import com.example.i18n.AppLanguage
import com.example.i18n.LocalStrings
import com.example.ui.ClubUiState
import com.example.ui.components.GlassCard
import com.example.ui.components.NeonGradientButton
import com.example.ui.components.StatusBadge
import com.example.ui.components.divisionColor
import com.example.ui.theme.*

@Composable
fun ProfileScreen(
    state: ClubUiState,
    onSetLanguage: (AppLanguage) -> Unit,
    onAuthenticateAdmin: (AdminRole, String, (Boolean) -> Unit) -> Unit,
    onOpenAdminDashboard: () -> Unit
) {
    val s = LocalStrings.current
    val lang = state.language
    val user = state.currentUser
    val division = CompetitionEconomy.resolveDivision(user?.eloRating ?: 1200, state.economyConfig.divisionThresholds)

    var selectedRole by remember { mutableStateOf(AdminRole.SUPER_ADMIN) }
    var pinInput by remember { mutableStateOf("") }
    var pinError by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("profile_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            GlassCard(accentColor = ElectricPurple) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(user?.username ?: "KareemX", style = MaterialTheme.typography.headlineMedium, color = PureWhite)
                            StatusBadge(s.demoAccountBadge, ElectricBlue)
                        }
                        Text("${s.levelLabel} ${user?.level ?: 1} • ${user?.xp ?: 0} XP", style = MaterialTheme.typography.bodyMedium, color = ElectricCyan)
                    }
                    StatusBadge(if (lang == AppLanguage.AR) division.titleAr else division.titleEn, divisionColor(division))
                }
                Spacer(Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Elo: ${user?.eloRating ?: 1460}", color = PureWhite, style = MaterialTheme.typography.titleSmall)
                    Text("W: ${user?.wins ?: 0} / L: ${user?.losses ?: 0}", color = EmeraldWin, style = MaterialTheme.typography.titleSmall)
                    Text("${s.winStreakLabel}: ${user?.winStreak ?: 0}", color = AmberGold, style = MaterialTheme.typography.titleSmall)
                }
            }
        }

        // Language Switcher (Arabic RTL Default <-> English LTR)
        item {
            GlassCard {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.Language, contentDescription = null, tint = ElectricBlue)
                    Text(s.languageSwitcher, style = MaterialTheme.typography.titleMedium, color = PureWhite)
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    FilterChip(
                        selected = lang == AppLanguage.AR,
                        onClick = { onSetLanguage(AppLanguage.AR) },
                        label = { Text("العربية (RTL)") },
                        modifier = Modifier.weight(1f).testTag("lang_chip_ar")
                    )
                    FilterChip(
                        selected = lang == AppLanguage.EN,
                        onClick = { onSetLanguage(AppLanguage.EN) },
                        label = { Text("English (LTR)") },
                        modifier = Modifier.weight(1f).testTag("lang_chip_en")
                    )
                }
            }
        }

        // Badges & Owned Inventory
        item {
            GlassCard {
                Text(s.badgesTitle, style = MaterialTheme.typography.titleMedium, color = PureWhite)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    (user?.badges ?: emptyList()).forEach { b ->
                        StatusBadge(b, AmberGold)
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text(s.inventoryTitle, style = MaterialTheme.typography.titleMedium, color = PureWhite)
                Spacer(Modifier.height(6.dp))
                val ownedUpgrades = state.upgrades.filter { it.owned }
                ownedUpgrades.forEach { u ->
                    Text(
                        text = "• ${if (lang == AppLanguage.AR) u.nameAr else u.nameEn} (${if (u.equipped) s.equipped else s.owned})",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (u.equipped) EmeraldWin else SoftSilver
                    )
                }
            }
        }

        // Role-Protected Admin Portal Access
        item {
            GlassCard(accentColor = ElectricCyan) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.AdminPanelSettings, contentDescription = null, tint = ElectricCyan)
                    Text(s.adminPortal, style = MaterialTheme.typography.titleLarge, color = PureWhite)
                }
                Spacer(Modifier.height(4.dp))
                Text(s.adminLoginHint, style = MaterialTheme.typography.bodySmall, color = SoftSilver)
                Spacer(Modifier.height(8.dp))

                if (state.activeAdminRole != AdminRole.NONE) {
                    StatusBadge(
                        text = "${if (lang == AppLanguage.AR) state.activeAdminRole.titleAr else state.activeAdminRole.titleEn} (ACTIVE)",
                        color = EmeraldWin
                    )
                    Spacer(Modifier.height(10.dp))
                    NeonGradientButton(
                        text = s.adminDashboardTitle,
                        icon = Icons.Default.Shield,
                        onClick = onOpenAdminDashboard,
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "open_admin_dashboard_btn"
                    )
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        listOf(AdminRole.SUPER_ADMIN, AdminRole.ADMIN, AdminRole.MANAGER).forEach { role ->
                            FilterChip(
                                selected = selectedRole == role,
                                onClick = { selectedRole = role; pinError = false },
                                label = { Text(role.name.replace("_", " "), maxLines = 1) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Demo PINs — SuperAdmin: 7777 • Admin: 2222 • Manager: 1111",
                        style = MaterialTheme.typography.labelSmall,
                        color = AmberGold
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = pinInput,
                        onValueChange = { pinInput = it; pinError = false },
                        label = { Text("PIN") },
                        isError = pinError,
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("admin_pin_input")
                    )
                    Spacer(Modifier.height(10.dp))
                    NeonGradientButton(
                        text = s.adminDashboardTitle,
                        icon = Icons.Default.AdminPanelSettings,
                        onClick = {
                            onAuthenticateAdmin(selectedRole, pinInput) { ok ->
                                if (ok) {
                                    pinInput = ""
                                    onOpenAdminDashboard()
                                } else {
                                    pinError = true
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "admin_login_submit_btn"
                    )
                }
            }
        }
    }
}
