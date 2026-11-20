package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.domain.model.*
import com.example.i18n.AppLanguage
import com.example.ui.ClubUiState
import com.example.ui.V2ViewModelActions
import com.example.ui.components.GlassCard
import com.example.ui.components.NeonGradientButton
import com.example.ui.components.StatusBadge
import com.example.ui.theme.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private fun fmtReleaseTime(ts: Long): String {
    if (ts <= 0L) return "--"
    return SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date(ts))
}

@Composable
fun AdminCmsVersionsSubPanel(state: ClubUiState, actions: V2ViewModelActions) {
    val isAr = state.language == AppLanguage.AR
    var summaryEn by remember { mutableStateOf("Seasonal Arena & SYP Refresh") }
    var summaryAr by remember { mutableStateOf("تحديث الواجهة واقتصاد الليرة السورية") }
    var notes by remember { mutableStateOf("Admin CMS snapshot") }

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("admin_cms_versions_panel"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            GlassCard(accentColor = ElectricCyan) {
                Text(
                    text = if (isAr) "مسودات الواجهة والنشر المجدول" else "CMS Draft, Preview, Publish & Scheduling",
                    style = MaterialTheme.typography.titleMedium,
                    color = OneVOneTheme.colors.textPrimary
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = if (isAr)
                        "الأقسام الحالية (${state.cmsSections.count { it.visible }}/${state.cmsSections.size} ظاهر) • التغييرات تُحفظ كإصدارات قابلة للاستعادة."
                    else
                        "Active Sections (${state.cmsSections.count { it.visible }}/${state.cmsSections.size} visible) • Snapshots can be restored anytime.",
                    style = MaterialTheme.typography.bodySmall,
                    color = OneVOneTheme.colors.textSecondary
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(value = summaryEn, onValueChange = { summaryEn = it }, label = { Text("Release Label (EN)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = summaryAr, onValueChange = { summaryAr = it }, label = { Text("وصف الإصدار (AR)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Change Notes") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = { actions.saveCmsDraft(summaryAr, summaryEn, notes) },
                        modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp).testTag("cms_save_draft_btn")
                    ) { Text(if (isAr) "حفظ مسودة" else "Save Draft", maxLines = 1) }
                    NeonGradientButton(
                        text = if (isAr) "نشر مباشر" else "Publish Live",
                        icon = Icons.Default.Publish,
                        onClick = { actions.publishCmsNow(summaryAr, summaryEn, notes) },
                        modifier = Modifier.weight(1f),
                        testTag = "cms_publish_now_btn"
                    )
                }
            }
        }
        items(state.cmsVersions, key = { it.id }) { ver ->
            val accent = when (ver.status) {
                CmsVersionStatus.PUBLISHED -> EmeraldWin
                CmsVersionStatus.SCHEDULED -> AmberGold
                CmsVersionStatus.DRAFT -> ElectricBlue
                CmsVersionStatus.ARCHIVED -> OneVOneTheme.colors.mutedText
            }
            val timeMeta = buildString {
                append(ver.actorName)
                if ((ver.publishedAt ?: 0L) > 0L) append(" • Pub: ${fmtReleaseTime(ver.publishedAt!!)}")
                if ((ver.scheduledFor ?: 0L) > 0L) append(" • Sched: ${fmtReleaseTime(ver.scheduledFor!!)}")
            }
            GlassCard(accentColor = accent) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(if (isAr) ver.titleSummaryAr else ver.titleSummaryEn, style = MaterialTheme.typography.titleSmall, color = OneVOneTheme.colors.textPrimary)
                        Text(text = timeMeta, style = MaterialTheme.typography.labelSmall, color = OneVOneTheme.colors.mutedText)
                        if (ver.notes.isNotBlank()) Text(ver.notes, style = MaterialTheme.typography.bodySmall, color = OneVOneTheme.colors.textSecondary)
                    }
                    StatusBadge(ver.status.name, accent)
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    if (ver.status == CmsVersionStatus.DRAFT) {
                        OutlinedButton(
                            onClick = { actions.scheduleCmsVersion(ver.id, 6) },
                            modifier = Modifier.weight(1f).defaultMinSize(minHeight = 44.dp)
                        ) { Text(if (isAr) "جدولة +6س" else "Schedule +6h", maxLines = 1) }
                    }
                    Button(
                        onClick = { actions.restoreCmsVersion(ver.id) },
                        modifier = Modifier.weight(1f).defaultMinSize(minHeight = 44.dp).testTag("cms_restore_${ver.id}")
                    ) { Text(if (isAr) "استعادة ونشر" else "Restore & Publish", maxLines = 1) }
                }
            }
        }
    }
}

@Composable
fun AdminNavigationEditorSubPanel(state: ClubUiState, actions: V2ViewModelActions) {
    val isAr = state.language == AppLanguage.AR
    val itemsSorted = remember(state.navItems) { state.navItems.sortedBy { it.sortOrder } }

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("admin_nav_editor_panel"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            GlassCard(accentColor = ElectricBlue) {
                Text(
                    text = if (isAr) "إدارة شريط التنقل السفلي" else "Bottom Navigation Bar Manager",
                    style = MaterialTheme.typography.titleMedium,
                    color = OneVOneTheme.colors.textPrimary
                )
                Text(
                    text = if (isAr)
                        "خصّص عناوين التبويبات والترتيب والظهور للمستخدمين (الشاشات الأساسية محمية من التعطيل الكامل)."
                    else
                        "Customize tab labels (AR/EN), display order, and toggle secondary tabs live.",
                    style = MaterialTheme.typography.bodySmall,
                    color = OneVOneTheme.colors.textSecondary
                )
            }
        }
        items(itemsSorted, key = { it.route }) { nav ->
            var ar by remember(nav.route, nav.labelAr) { mutableStateOf(nav.labelAr) }
            var en by remember(nav.route, nav.labelEn) { mutableStateOf(nav.labelEn) }
            val protectedCore = nav.route in setOf("home", "games", "wallet", "profile")

            GlassCard(accentColor = if (nav.enabled) ElectricPurple else OneVOneTheme.colors.mutedText) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${nav.sortOrder}. /${nav.route}", style = MaterialTheme.typography.labelLarge, color = ElectricCyan)
                        if (protectedCore) Text(if (isAr) "تبويب أساسي محمي" else "Core Tab", style = MaterialTheme.typography.labelSmall, color = AmberGold)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { actions.upsertNavItem(nav.copy(sortOrder = (nav.sortOrder - 1).coerceAtLeast(1))) }) {
                            Icon(Icons.Default.ArrowUpward, contentDescription = "Up", tint = OneVOneTheme.colors.textPrimary)
                        }
                        IconButton(onClick = { actions.upsertNavItem(nav.copy(sortOrder = nav.sortOrder + 1)) }) {
                            Icon(Icons.Default.ArrowDownward, contentDescription = "Down", tint = OneVOneTheme.colors.textPrimary)
                        }
                        Switch(
                            checked = nav.enabled,
                            enabled = !protectedCore,
                            onCheckedChange = { actions.upsertNavItem(nav.copy(enabled = it)) }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(value = ar, onValueChange = { ar = it }, label = { Text("AR") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = en, onValueChange = { en = it }, label = { Text("EN") }, singleLine = true, modifier = Modifier.weight(1f))
                    Button(
                        onClick = { actions.upsertNavItem(nav.copy(labelAr = ar.ifBlank { nav.labelAr }, labelEn = en.ifBlank { nav.labelEn })) },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                    ) { Text(if (isAr) "حفظ" else "Save") }
                }
            }
        }
    }
}

@Composable
fun AdminThemeEditorSubPanel(state: ClubUiState, actions: V2ViewModelActions) {
    val isAr = state.language == AppLanguage.AR
    val cfg = state.themeConfig
    var primaryHex by remember(cfg) { mutableStateOf(cfg.primaryHex) }
    var secondaryHex by remember(cfg) { mutableStateOf(cfg.secondaryHex) }
    var accentHex by remember(cfg) { mutableStateOf(cfg.accentCyanHex) }
    var bgHex by remember(cfg) { mutableStateOf(cfg.backgroundHex) }
    var surfHex by remember(cfg) { mutableStateOf(cfg.surfaceHex) }
    var cornerDp by remember(cfg) { mutableFloatStateOf(cfg.cardCornerRadiusDp.toFloat()) }

    val presets = listOf(
        Triple("1V1 Default", "#7665F5", "#35A9FF"),
        Triple("Cyber Emerald", "#10B981", "#22D3EE"),
        Triple("Crimson Arena", "#EF4444", "#F59E0B"),
        Triple("Royal Gold", "#8B5CF6", "#FFD166")
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("admin_theme_editor_panel"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            GlassCard(accentColor = parseThemeHexOrDefault(primaryHex, ElectricPurple)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(if (isAr) "محرر المظهر العام والألوان" else "Visual Theme & Brand Studio", style = MaterialTheme.typography.titleMedium, color = OneVOneTheme.colors.textPrimary)
                        Text("Published: ${!cfg.isDraft} • ${cfg.updatedBy}", style = MaterialTheme.typography.labelSmall, color = EmeraldWin)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(primaryHex, secondaryHex, accentHex, bgHex).forEach { hex ->
                            Box(
                                modifier = Modifier
                                    .size(22.dp)
                                    .clip(CircleShape)
                                    .background(parseThemeHexOrDefault(hex, ElectricPurple))
                            )
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(presets) { (name, pHex, sHex) ->
                        FilterChip(
                            selected = primaryHex.equals(pHex, true) && secondaryHex.equals(sHex, true),
                            onClick = { primaryHex = pHex; secondaryHex = sHex; accentHex = sHex },
                            label = { Text(name) }
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = primaryHex, onValueChange = { primaryHex = it }, label = { Text("Primary Hex") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = secondaryHex, onValueChange = { secondaryHex = it }, label = { Text("Secondary Hex") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = accentHex, onValueChange = { accentHex = it }, label = { Text("Accent Hex") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = bgHex, onValueChange = { bgHex = it }, label = { Text("Background Hex") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                OutlinedTextField(value = surfHex, onValueChange = { surfHex = it }, label = { Text("Surface Card Hex") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(6.dp))
                Text("${if (isAr) "استدارة البطاقات" else "Card Corner Radius"}: ${cornerDp.toInt()} dp", color = OneVOneTheme.colors.textSecondary, style = MaterialTheme.typography.labelMedium)
                Slider(value = cornerDp, onValueChange = { cornerDp = it }, valueRange = 8f..28f)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = { actions.resetThemeDefaults() },
                        modifier = Modifier.weight(0.9f).defaultMinSize(minHeight = 48.dp)
                    ) { Text(if (isAr) "الافتراضي" else "Reset", maxLines = 1) }
                    NeonGradientButton(
                        text = if (isAr) "نشر المظهر" else "Publish Theme",
                        icon = Icons.Default.Palette,
                        onClick = {
                            actions.saveTheme(
                                cfg.copy(
                                    primaryHex = primaryHex,
                                    secondaryHex = secondaryHex,
                                    accentCyanHex = accentHex,
                                    backgroundHex = bgHex,
                                    surfaceHex = surfHex,
                                    cardCornerRadiusDp = cornerDp.toInt()
                                ),
                                isPublish = true
                            )
                        },
                        modifier = Modifier.weight(1.3f),
                        testTag = "publish_theme_btn"
                    )
                }
            }
        }
    }
}

@Composable
fun AdminPlatformSettingsModule(state: ClubUiState, actions: V2ViewModelActions) {
    val isAr = state.language == AppLanguage.AR
    val ps = state.platformSettings
    var platformTitleAr by remember(ps) { mutableStateOf(ps.platformTitleAr) }
    var platformTitleEn by remember(ps) { mutableStateOf(ps.platformTitleEn) }
    var maintAr by remember(ps) { mutableStateOf(ps.maintenanceMessageAr) }
    var maintEn by remember(ps) { mutableStateOf(ps.maintenanceMessageEn) }
    var maintenance by remember(ps) { mutableStateOf(ps.maintenanceMode) }
    var regOpen by remember(ps) { mutableStateOf(ps.allowRegistrations) }
    var enforceBots by remember(ps) { mutableStateOf(ps.enforceBotLabeling) }

    val labelTitleAr = if (isAr) "اسم المنصة (AR)" else "Platform Name (AR)"
    val labelTitleEn = if (isAr) "اسم المنصة (EN)" else "Platform Name (EN)"
    val labelBannerAr = if (isAr) "شريط التنبيه العام (AR)" else "Maintenance Banner (AR)"
    val labelBannerEn = if (isAr) "رسالة الصيانة العامة (EN)" else "Maintenance Banner (EN)"

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("admin_platform_settings_module"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            GlassCard(accentColor = ElectricCyan) {
                Text(if (isAr) "الإعدادات العامة للمنصة والهوية" else "General Platform Settings & Controls", style = MaterialTheme.typography.titleMedium, color = OneVOneTheme.colors.textPrimary)
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(value = platformTitleAr, onValueChange = { platformTitleAr = it }, label = { Text(labelTitleAr) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = platformTitleEn, onValueChange = { platformTitleEn = it }, label = { Text(labelTitleEn) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = maintAr, onValueChange = { maintAr = it }, label = { Text(labelBannerAr) }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = maintEn, onValueChange = { maintEn = it }, label = { Text(labelBannerEn) }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                SettingToggleRow(if (isAr) "وضع الصيانة (إظهار تنبيه للاعبين)" else "Maintenance Banner Mode", maintenance) { maintenance = it }
                SettingToggleRow(if (isAr) "فتح التسجيل للحسابات الجديدة" else "Allow New Player Registration", regOpen) { regOpen = it }
                SettingToggleRow(if (isAr) "إلزام وسم حسابات الروبوتات [BOT]" else "Enforce Transparent Bot Labeling", enforceBots) { enforceBots = it }
                Spacer(Modifier.height(8.dp))
                NeonGradientButton(
                    text = if (isAr) "حفظ إعدادات المنصة" else "Save Platform Settings",
                    icon = Icons.Default.Save,
                    onClick = {
                        actions.updatePlatformSettings(
                            ps.copy(
                                platformTitleAr = platformTitleAr.ifBlank { "1V1 CLUB" },
                                platformTitleEn = platformTitleEn.ifBlank { "1V1 CLUB" },
                                maintenanceMessageAr = maintAr,
                                maintenanceMessageEn = maintEn,
                                maintenanceMode = maintenance,
                                allowRegistrations = regOpen,
                                enforceBotLabeling = enforceBots
                            )
                        )
                    },
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "save_platform_settings_btn"
                )
            }
        }
    }
}

@Composable
private fun SettingToggleRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = OneVOneTheme.colors.textSecondary, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
