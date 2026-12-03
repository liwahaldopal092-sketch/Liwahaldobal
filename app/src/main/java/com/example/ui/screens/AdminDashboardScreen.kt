package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.domain.model.AdminRole
import com.example.domain.security.AdminPermission
import com.example.domain.security.AdminPermissionMatrix
import com.example.i18n.AppLanguage
import com.example.i18n.LocalStrings
import com.example.ui.ChatViewModelActions
import com.example.ui.ClubUiState
import com.example.ui.V2ViewModelActions
import com.example.ui.components.EsportsScreenBackground
import com.example.ui.components.GlassCard
import com.example.ui.components.SubScreenTopBar
import com.example.ui.theme.*

enum class AdminModule(
    val id: Int,
    val permission: AdminPermission,
    val titleAr: String,
    val titleEn: String,
    val icon: ImageVector
) {
    OVERVIEW(0, AdminPermission.VIEW_OVERVIEW, "نظرة عامة", "Overview", Icons.Default.Dashboard),
    USERS(1, AdminPermission.MANAGE_USERS, "المستخدمون", "Users", Icons.Default.Group),
    GAMES(2, AdminPermission.MANAGE_GAMES, "إدارة الألعاب", "Games", Icons.Default.SportsEsports),
    GAME_SETTINGS(3, AdminPermission.MANAGE_GAME_DEEP_SETTINGS, "إعدادات لعبة", "Game Settings", Icons.Default.Tune),
    LUCK(4, AdminPermission.MANAGE_LUCK, "أنشطة الحظ", "Luck Engine", Icons.Default.Casino),
    ECONOMY(5, AdminPermission.MANAGE_WALLET_ECONOMY, "الاقتصاد والمحفظة", "Economy", Icons.Default.AccountBalanceWallet),
    PACKAGES(6, AdminPermission.MANAGE_PACKAGES, "باقات النقاط", "Packages", Icons.Default.Inventory2),
    REFERRALS(7, AdminPermission.MANAGE_REFERRALS, "الإحالات", "Referrals", Icons.Default.GroupAdd),
    REWARDS(8, AdminPermission.MANAGE_REWARDS, "المكافآت", "Rewards", Icons.Default.CardGiftcard),
    PROMOS(9, AdminPermission.MANAGE_PROMOS, "الحملات", "Campaigns", Icons.Default.Campaign),
    MEDIA(10, AdminPermission.MANAGE_MEDIA, "مكتبة الصور", "Media", Icons.Default.PhotoLibrary),
    CMS(11, AdminPermission.MANAGE_CMS, "إدارة الواجهة", "Interface CMS", Icons.Default.ViewQuilt),
    TRANSACTIONS(12, AdminPermission.VIEW_TRANSACTIONS, "المعاملات", "Transactions", Icons.Default.ReceiptLong),
    REPORTS(13, AdminPermission.VIEW_REPORTS, "التقارير", "Reports", Icons.Default.Assessment),
    SECURITY(14, AdminPermission.MANAGE_SECURITY, "الأمان والصلاحيات", "Security", Icons.Default.Security),
    AUDIT_LOGS(15, AdminPermission.VIEW_AUDIT_LOGS, "سجل التدقيق", "Audit Logs", Icons.Default.FactCheck),
    ARSENAL(16, AdminPermission.MANAGE_GAME_DEEP_SETTINGS, "الترسانة والمعدات", "Arsenal & Gear", Icons.Default.MilitaryTech),
    CHAT_MANAGEMENT(17, AdminPermission.MANAGE_CHAT, "إدارة الدردشة", "Chat Moderation", Icons.Default.Forum),
    CURRENCY_MIGRATION(18, AdminPermission.MANAGE_WALLET_ECONOMY, "ترحيل الليرة السورية", "SYP Migration", Icons.Default.CurrencyExchange),
    PLATFORM_SETTINGS(19, AdminPermission.MANAGE_SECURITY, "إعدادات المنصة", "Platform Settings", Icons.Default.SettingsSuggest)
}

@Composable
fun AdminDashboardScreen(
    state: ClubUiState,
    actions: V2ViewModelActions,
    chatActions: ChatViewModelActions,
    onRevokeSession: (String) -> Unit,
    onExitAdminRole: () -> Unit,
    onClearBackupPreview: () -> Unit,
    onBack: () -> Unit,
    onUnauthorizedRedirect: () -> Unit = {},
    onLoadAdminUsersPage: (Boolean) -> Unit = {}
) {
    BackHandler(onBack = onBack)
    val s = LocalStrings.current
    val lang = state.language
    val role = state.activeAdminRole
    val session = state.activeAdminSession
    var didTriggerLogout by remember { mutableStateOf(false) }

    if (session == null || session.revoked || role == AdminRole.NONE) {
        LaunchedEffect(session?.id, session?.revoked, role, didTriggerLogout) {
            if (!didTriggerLogout) {
                kotlinx.coroutines.delay(180)
                onUnauthorizedRedirect()
            }
        }
        EsportsScreenBackground {
            Column(modifier = Modifier.fillMaxSize().statusBarsPadding().padding(24.dp).testTag("admin_access_denied")) {
                SubScreenTopBar(title = s.adminPortal, onBack = onBack)
                GlassCard(accentColor = CrimsonAlert) {
                    Text(
                        text = if (lang == AppLanguage.AR)
                            "تم رفض الوصول: هذه المنطقة محمية وتتطلب جلسة مشغل مصرح بها."
                        else
                            "Access Denied: Protected operator route requires verified Admin session.",
                        color = CrimsonAlert,
                        style = MaterialTheme.typography.titleMedium
                    )
                }
            }
        }
        return
    }

    val currentOperator = remember(state.allPlayers, session.userId) {
        state.allPlayers.firstOrNull { it.id == session.userId }
    }
    val effectivePermissions = remember(currentOperator, role) {
        if (currentOperator != null) {
            AdminPermissionMatrix.effectivePermissions(currentOperator)
        } else {
            AdminPermissionMatrix.permissionsFor(role) - AdminPermissionMatrix.superAdminExclusivePermissions
        }
    }

    val visibleModules = remember(effectivePermissions) {
        AdminModule.entries.filter { it.permission in effectivePermissions }
    }
    var selectedModule by remember(session.id) { mutableStateOf(visibleModules.firstOrNull() ?: AdminModule.OVERVIEW) }

    LaunchedEffect(visibleModules) {
        if (visibleModules.isNotEmpty() && selectedModule !in visibleModules) {
            selectedModule = visibleModules.first()
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWide = maxWidth >= 600.dp

        EsportsScreenBackground {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .testTag("admin_dashboard_screen")
            ) {
                SubScreenTopBar(
                    title = s.adminDashboardTitle,
                    subtitle = "${currentOperator?.username ?: ""} • ${if (lang == AppLanguage.AR) role.titleAr else role.titleEn}",
                    onBack = onBack,
                    trailing = {
                        IconButton(
                            onClick = {
                                didTriggerLogout = true
                                onExitAdminRole()
                                onBack()
                            },
                            modifier = Modifier.size(48.dp).testTag("admin_logout_btn")
                        ) {
                            Icon(Icons.Default.Logout, contentDescription = "Exit Admin", tint = CrimsonAlert)
                        }
                    }
                )

                if (visibleModules.isEmpty()) {
                    GlassCard(accentColor = AmberGold, modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = if (lang == AppLanguage.AR)
                                "لا توجد أقسام إدارية مصرح بها لهذا الحساب حالياً. تواصل مع المدير الأعلى."
                            else
                                "No administrative sections are currently assigned to this operator. Contact Primary Super Admin.",
                            color = AmberGold,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                } else {
                    if (!isWide) {
                        LazyRow(
                            modifier = Modifier.testTag("admin_tabs_row"),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(visibleModules, key = { it.id }) { mod ->
                                FilterChip(
                                    selected = selectedModule == mod,
                                    onClick = { selectedModule = mod },
                                    leadingIcon = { Icon(mod.icon, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                    label = { Text(if (lang == AppLanguage.AR) mod.titleAr else mod.titleEn, maxLines = 1) },
                                    modifier = Modifier.testTag("admin_tab_${mod.id}")
                                )
                            }
                        }
                    }

                    Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        if (isWide) {
                            NavigationRail(
                                containerColor = OneVOneTheme.colors.surfaceBg,
                                contentColor = OneVOneTheme.colors.textPrimary,
                                modifier = Modifier.verticalScroll(rememberScrollState())
                            ) {
                                visibleModules.forEach { mod ->
                                    NavigationRailItem(
                                        selected = selectedModule == mod,
                                        onClick = { selectedModule = mod },
                                        icon = { Icon(mod.icon, contentDescription = mod.titleEn) },
                                        label = { Text(if (lang == AppLanguage.AR) mod.titleAr else mod.titleEn, maxLines = 1) },
                                        modifier = Modifier.testTag("admin_tab_${mod.id}")
                                    )
                                }
                            }
                        }

                        Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                            when (selectedModule) {
                                AdminModule.OVERVIEW -> AdminOverviewModule(state, visibleModules) { selectedModule = it }
                                AdminModule.USERS -> AdminUsersModule(state, actions, onLoadAdminUsersPage)
                                AdminModule.GAMES -> AdminGamesModule(state, actions)
                                AdminModule.GAME_SETTINGS -> AdminIndividualGameSettingsModule(state, actions)
                                AdminModule.LUCK -> AdminLuckActivitiesModule(state, actions)
                                AdminModule.ECONOMY -> AdminWalletEconomyModule(state, actions)
                                AdminModule.PACKAGES -> AdminPackagesModule(state, actions)
                                AdminModule.REFERRALS -> AdminReferralsModule(state, actions)
                                AdminModule.REWARDS -> AdminRewardsModule(state, actions)
                                AdminModule.PROMOS -> AdminPromosModule(state, actions)
                                AdminModule.MEDIA -> AdminMediaLibraryModule(state, actions)
                                AdminModule.CMS -> AdminHomepageCmsModule(state, actions)
                                AdminModule.TRANSACTIONS -> AdminTransactionsModule(state)
                                AdminModule.REPORTS -> AdminReportsModule(state, actions, onClearBackupPreview)
                                AdminModule.SECURITY -> AdminSecurityModule(state, actions, onRevokeSession)
                                AdminModule.AUDIT_LOGS -> AdminAuditLogsModule(state)
                                AdminModule.ARSENAL -> AdminNextGenGearModule(state, actions)
                                AdminModule.CHAT_MANAGEMENT -> AdminChatManagementModule(state, chatActions)
                                AdminModule.CURRENCY_MIGRATION -> AdminCurrencyMigrationModule(state, actions)
                                AdminModule.PLATFORM_SETTINGS -> AdminPlatformSettingsModule(state, actions)
                            }
                        }
                    }
                }
            }
        }
    }
}
