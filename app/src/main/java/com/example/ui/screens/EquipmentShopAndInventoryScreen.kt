package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.economy.SypCurrencyFormatter
import com.example.domain.model.*
import com.example.i18n.AppLanguage
import com.example.i18n.LocalStrings
import com.example.ui.ClubUiState
import com.example.ui.components.*
import com.example.ui.games.parseHexColor
import com.example.ui.games3d.Combat3dSceneMappers
import com.example.ui.games3d.Gl3dViewport
import com.example.ui.theme.*

enum class ArsenalTab(val titleAr: String, val titleEn: String) {
    TANK_GARAGE("مرآب الدبابات", "Tank Garage"),
    MISSILE_ARSENAL("ترسانة الصواريخ", "Missiles"),
    COMBAT_GEAR("الأسلحة والدروع", "Combat Gear"),
    BILLIARDS_SHOP("متجر البلياردو", "Billiards Shop"),
    COLOR_CLASH_SHOP("ترسانة صراع الألوان", "Color Clash"),
    INVENTORY("المخزون والمقارنة", "Inventory")
}

private enum class GearSubFilter(val titleAr: String, val titleEn: String) {
    ALL("الكل", "All"),
    WEAPONS("الأسلحة", "Weapons"),
    EQUIPMENT("التجهيزات والمعدات", "Equipment"),
    MODELS_SKINS("المركبات والمظاهر", "Models & Skins")
}

@Composable
fun EquipmentShopAndInventoryScreen(
    state: ClubUiState,
    initialTab: ArsenalTab = ArsenalTab.TANK_GARAGE,
    onPurchaseOrEquip: (String) -> Unit,
    onUpgradeNextTier: (String) -> Unit,
    onToggleEquip: (String) -> Unit,
    onBack: (() -> Unit)? = null
) {
    val s = LocalStrings.current
    val lang = state.language
    val isAr = lang == AppLanguage.AR
    val playerLevel = state.currentUser?.level ?: 1
    val availablePoints = state.wallet.availablePoints
    var selectedTab by remember(initialTab) { mutableStateOf(initialTab) }
    var subFilter by remember(selectedTab) { mutableStateOf(GearSubFilter.ALL) }
    var inventoryFilter by remember { mutableStateOf("ALL") } // ALL, OWNED, LOCKED
    var selectedPreviewId by remember(selectedTab) { mutableStateOf<String?>(null) }
    var previewYaw by remember { mutableFloatStateOf(28f) }
    var previewPitch by remember { mutableFloatStateOf(24f) }

    val tankStats = remember(state.upgrades) { NextGenLoadoutResolver.resolveTankStats(state.upgrades, false) }
    val missileStats = remember(state.upgrades) { NextGenLoadoutResolver.resolveMissileStats(state.upgrades, false) }
    val combatStats = remember(state.upgrades) { NextGenLoadoutResolver.resolveCombatStats(state.upgrades, false) }
    val colorClashStats = remember(state.upgrades) { NextGenLoadoutResolver.resolveColorClashStats(state.upgrades, false) }
    val mediaById = remember(state.mediaAssets) { state.mediaAssets.associateBy { it.id } }

    val displayedItems = remember(state.upgrades, selectedTab, subFilter, inventoryFilter) {
        val tabItems = when (selectedTab) {
            ArsenalTab.TANK_GARAGE -> state.upgrades.filter { it.itemKind.isTankItem }
            ArsenalTab.MISSILE_ARSENAL -> state.upgrades.filter { it.itemKind.isMissileItem }
            ArsenalTab.COMBAT_GEAR -> state.upgrades.filter { it.itemKind.isCombatItem }
            ArsenalTab.BILLIARDS_SHOP -> state.upgrades.filter { it.itemKind.isBilliardsItem }
            ArsenalTab.COLOR_CLASH_SHOP -> state.upgrades.filter { it.itemKind.isColorClashItem }
            ArsenalTab.INVENTORY -> when (inventoryFilter) {
                "OWNED" -> state.upgrades.filter { it.owned }
                "LOCKED" -> state.upgrades.filter { !it.owned }
                else -> state.upgrades
            }
        }
        when (subFilter) {
            GearSubFilter.ALL -> tabItems
            GearSubFilter.WEAPONS -> tabItems.filter { it.itemKind.isWeaponCategory }
            GearSubFilter.EQUIPMENT -> tabItems.filter { it.itemKind.isEquipmentCategory }
            GearSubFilter.MODELS_SKINS -> tabItems.filter { !it.itemKind.isWeaponCategory && !it.itemKind.isEquipmentCategory }
        }
    }

    val previewItem = remember(displayedItems, selectedPreviewId) {
        displayedItems.firstOrNull { it.id == selectedPreviewId }
            ?: displayedItems.firstOrNull { it.equipped }
            ?: displayedItems.firstOrNull()
    }

    val purchaseHistory = remember(state.transactions) {
        state.transactions.filter { it.type == TxType.UPGRADE_PURCHASE }.take(10)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("equipment_arsenal_screen")
    ) {
        if (onBack != null) {
            SubScreenTopBar(
                title = if (isAr) "متجر الأسلحة والترسانة" else "WEAPONS & EQUIPMENT SHOP",
                subtitle = "${SypCurrencyFormatter.formatSyp(availablePoints, lang)} • ${s.levelLabel} $playerLevel",
                onBack = onBack
            )
        }

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(ArsenalTab.entries) { tab ->
                FilterChip(
                    selected = selectedTab == tab,
                    onClick = { selectedTab = tab },
                    label = { Text(if (isAr) tab.titleAr else tab.titleEn, maxLines = 1) },
                    modifier = Modifier.testTag("arsenal_tab_${tab.name}")
                )
            }
        }

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items(GearSubFilter.entries) { sf ->
                FilterChip(
                    selected = subFilter == sf,
                    onClick = { subFilter = sf },
                    label = { Text(if (isAr) sf.titleAr else sf.titleEn, maxLines = 1) },
                    modifier = Modifier.testTag("arsenal_subfilter_${sf.name}")
                )
            }
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("tank_armory_list"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Interactive 3D Preview Card
            if (previewItem != null) {
                item {
                    GlassCard(accentColor = parseHexColor(previewItem.primaryColorHex, ElectricCyan)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isAr) previewItem.nameAr else previewItem.nameEn,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (isAr) "اسحب لتدوير النموذج ثلاثي الأبعاد 360°" else "Drag to inspect 3D weapon & gear model",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            StatusBadge(SypCurrencyFormatter.formatSyp(availablePoints, lang), AmberGold)
                        }
                        Spacer(Modifier.height(8.dp))
                        val previewScene = remember(previewItem.id, previewItem.primaryColorHex, previewItem.secondaryColorHex, state.graphicsQuality) {
                            Combat3dSceneMappers.mapUpgradeItemPreviewTo3d(previewItem, state.graphicsQuality)
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(168.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(ObsidianGraphite)
                        ) {
                            Gl3dViewport(
                                scene = previewScene,
                                cameraYawDeg = previewYaw,
                                cameraPitchDeg = previewPitch,
                                onCameraOrbit = { dy, dp ->
                                    previewYaw = (previewYaw + dy) % 360f
                                    previewPitch = (previewPitch + dp).coerceIn(10f, 65f)
                                },
                                modifier = Modifier.fillMaxSize(),
                                testTag = "shop_3d_preview_viewport"
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        val summaryLine = when (selectedTab) {
                            ArsenalTab.TANK_GARAGE -> "${if (isAr) tankStats.weaponNameAr else tankStats.weaponNameEn} • ${tankStats.cannonDamage} DMG • ${"%.1f".format(tankStats.fireRatePerSec)}/s • ${tankStats.rangeMeters}m • REL ${tankStats.reloadMs}ms"
                            ArsenalTab.MISSILE_ARSENAL -> "${if (isAr) missileStats.modelNameAr else missileStats.modelNameEn} • ${missileStats.missileDamage} DMG • ${"%.1f".format(missileStats.fireRatePerSec)}/s • ACC ${missileStats.accuracyPercent}%"
                            ArsenalTab.COMBAT_GEAR -> "${if (isAr) combatStats.swordNameAr else combatStats.swordNameEn} + ${if (isAr) combatStats.rangedWeaponNameAr else combatStats.rangedWeaponNameEn} • ATK ${combatStats.attackPower} • BLK ${combatStats.blockReductionPercent}%"
                            ArsenalTab.BILLIARDS_SHOP -> if (isAr) "عصي وطاولات وكرات البلياردو ثلاثية الأبعاد" else "3D Billiards Cues, Table Felts & Balls"
                            ArsenalTab.COLOR_CLASH_SHOP -> "${if (isAr) colorClashStats.weaponNameAr else colorClashStats.weaponNameEn} • Base HP ${colorClashStats.baseMaxHp} • Energy ${"%.2f".format(colorClashStats.energyRegenPerSec)}/s"
                            ArsenalTab.INVENTORY -> "${if (isAr) "المقتنيات المملوكة" else "Owned Gear"}: ${state.upgrades.count { it.owned }}/${state.upgrades.size}"
                        }
                        Text(summaryLine, style = MaterialTheme.typography.labelSmall, color = OneVOneTheme.colors.cyan)

                        if (selectedTab == ArsenalTab.INVENTORY) {
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(
                                    "ALL" to (if (isAr) "الكل" else "All"),
                                    "OWNED" to (if (isAr) "المملوك" else "Owned"),
                                    "LOCKED" to (if (isAr) "المقفل" else "Locked")
                                ).forEach { (k, label) ->
                                    FilterChip(
                                        selected = inventoryFilter == k,
                                        onClick = { inventoryFilter = k },
                                        label = { Text(label) }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            items(displayedItems, key = { it.id }) { item ->
                val equippedInSlot = remember(state.upgrades, item.itemKind) {
                    if (item.itemKind.isExclusiveSlot) {
                        state.upgrades.firstOrNull { it.itemKind == item.itemKind && it.equipped && it.id != item.id }
                    } else null
                }
                ArsenalEquipmentCard(
                    item = item,
                    isSelectedForPreview = previewItem?.id == item.id,
                    equippedComparison = equippedInSlot,
                    mediaPath = mediaById[item.mediaAssetId]?.filePath,
                    playerLevel = playerLevel,
                    availablePoints = availablePoints,
                    language = lang,
                    onSelectPreview = { selectedPreviewId = item.id },
                    onPurchaseOrEquip = onPurchaseOrEquip,
                    onUpgradeNextTier = onUpgradeNextTier,
                    onToggleEquip = onToggleEquip
                )
            }

            if (selectedTab == ArsenalTab.INVENTORY && purchaseHistory.isNotEmpty()) {
                item {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = if (isAr) "سجل مشتريات وترقيات المعدات" else "Equipment Purchase & Upgrade History",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                items(purchaseHistory, key = { it.id }) { tx ->
                    GlassCard {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(if (isAr) tx.descriptionAr else tx.descriptionEn, color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.bodyMedium)
                                Text(tx.txRef, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
                            }
                            Text(SypCurrencyFormatter.formatSignedSyp(tx.amount, lang), color = AmberGold, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ArsenalEquipmentCard(
    item: UpgradeItem,
    isSelectedForPreview: Boolean,
    equippedComparison: UpgradeItem?,
    mediaPath: String?,
    playerLevel: Int,
    availablePoints: Int,
    language: AppLanguage,
    onSelectPreview: () -> Unit,
    onPurchaseOrEquip: (String) -> Unit,
    onUpgradeNextTier: (String) -> Unit,
    onToggleEquip: (String) -> Unit
) {
    val s = LocalStrings.current
    val isAr = language == AppLanguage.AR
    val meetsLevel = playerLevel >= item.requiredLevel
    val nextCost = item.costForNextLevel()
    val canBuy = !item.owned && item.available && meetsLevel && availablePoints >= item.pricePoints
    val canTierUp = item.owned && item.available && item.currentLevel < item.maxLevel && nextCost != null && availablePoints >= nextCost
    val accent = when {
        isSelectedForPreview -> ElectricCyan
        item.equipped -> EmeraldWin
        item.isLimitedEdition -> AmberGold
        item.owned -> ElectricBlue
        else -> parseHexColor(item.primaryColorHex, GlassBorder)
    }

    GlassCard(
        accentColor = accent,
        modifier = Modifier.clickable(onClick = onSelectPreview)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (!mediaPath.isNullOrBlank()) {
                Box(modifier = Modifier.size(56.dp).clip(RoundedCornerShape(12.dp))) {
                    LocalMediaAssetImage(filePath = mediaPath, contentDescription = item.nameEn, modifier = Modifier.fillMaxSize())
                }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = if (isAr) item.nameAr else item.nameEn,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    StatusBadge(item.category, ElectricPurpleGlow)
                    if (item.isSpecialOffer) StatusBadge(if (isAr) "عرض" else "OFFER", AmberGold)
                    if (item.isLimitedEdition) StatusBadge("LE", CrimsonAlert)
                }

                Text(
                    text = if (isAr) item.descAr else item.descEn,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                val arch = item.resolvedWeaponArchetype()
                if (arch != null || item.itemKind.isWeaponCategory) {
                    val rateStr = "%.1f/s".format(item.displayFireRatePerSec())
                    val rangeStr = "${item.displayRangeMeters()}m"
                    val reloadMsEst = (1000f / item.displayFireRatePerSec()).toInt()
                    Text(
                        text = if (isAr) {
                            "النوع: ${arch?.titleAr ?: item.category} • سرعة الإطلاق: $rateStr • المدى: $rangeStr • التلقيم: ${reloadMsEst}ms"
                        } else {
                            "Type: ${arch?.titleEn ?: item.category} • Fire Rate: $rateStr • Range: $rangeStr • Reload: ${reloadMsEst}ms"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = AmberGold
                    )
                }

                // Stat badges + side-by-side comparison delta
                val statChips = buildList {
                    if (item.damageBonus != 0) add("DMG +${item.damageBonus}" to (item.damageBonus - (equippedComparison?.damageBonus ?: 0)))
                    if (item.armorBonus != 0) add("ARM +${item.armorBonus}" to (item.armorBonus - (equippedComparison?.armorBonus ?: 0)))
                    if (item.speedBonus != 0) add("SPD +${item.speedBonus}" to (item.speedBonus - (equippedComparison?.speedBonus ?: 0)))
                    if (item.accuracyBonus != 0) add("ACC +${item.accuracyBonus}" to (item.accuracyBonus - (equippedComparison?.accuracyBonus ?: 0)))
                    if (item.reloadBonus != 0) add("REL +${item.reloadBonus}" to (item.reloadBonus - (equippedComparison?.reloadBonus ?: 0)))
                    if (item.mobilityBonus != 0) add("MOB +${item.mobilityBonus}" to (item.mobilityBonus - (equippedComparison?.mobilityBonus ?: 0)))
                }
                if (statChips.isNotEmpty()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        statChips.take(4).forEach { (label, delta) ->
                            val deltaStr = if (equippedComparison != null && delta != 0) {
                                if (delta > 0) " (▲+$delta)" else " (▼$delta)"
                            } else ""
                            val col = when {
                                equippedComparison != null && delta > 0 -> OneVOneTheme.colors.win
                                equippedComparison != null && delta < 0 -> OneVOneTheme.colors.alert
                                else -> OneVOneTheme.colors.cyan
                            }
                            Text(label + deltaStr, style = MaterialTheme.typography.labelSmall, color = col)
                        }
                    }
                }

                // 5-Level Tier Stepper
                if (item.maxLevel > 1) {
                    val tier = UpgradeTierLevel.fromLevel(item.currentLevel.coerceAtLeast(1))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = if (item.owned) "${if (isAr) tier.titleAr else tier.titleEn} (${item.currentLevel}/${item.maxLevel})" else "${s.levelLabel} ${item.requiredLevel}+",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (item.currentLevel >= item.maxLevel) OneVOneTheme.colors.gold else OneVOneTheme.colors.blue
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                            for (lv in 1..item.maxLevel) {
                                Box(
                                    modifier = Modifier
                                        .width(16.dp)
                                        .height(5.dp)
                                        .clip(RoundedCornerShape(3.dp))
                                        .background(if (lv <= item.currentLevel) EmeraldWin else MaterialTheme.colorScheme.outlineVariant)
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(8.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = {
                    onSelectPreview()
                    if (item.owned) onToggleEquip(item.id) else onPurchaseOrEquip(item.id)
                },
                enabled = if (item.owned) true else canBuy,
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("upgrade_btn_${item.id}"),
                colors = ButtonDefaults.buttonColors(
                    containerColor = when {
                        !item.available -> OneVOneTheme.colors.mutedText
                        item.equipped -> EmeraldWin
                        item.owned -> ElectricBlue
                        else -> ElectricPurple
                    }
                )
            ) {
                Text(
                    when {
                        !item.available -> if (isAr) "غير متاح" else "Locked"
                        item.equipped -> s.equipped
                        item.owned -> s.equip
                        !meetsLevel -> "${s.levelLabel} ${item.requiredLevel}"
                        else -> SypCurrencyFormatter.formatSyp(item.pricePoints, language)
                    },
                    maxLines = 1
                )
            }

            if (item.owned && item.maxLevel > 1) {
                val maxed = item.currentLevel >= item.maxLevel
                OutlinedButton(
                    onClick = { onUpgradeNextTier(item.id) },
                    enabled = !maxed && canTierUp,
                    border = BorderStroke(1.dp, if (maxed) OneVOneTheme.colors.gold else OneVOneTheme.colors.cyan),
                    modifier = Modifier
                        .weight(1.1f)
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("upgrade_tier_btn_${item.id}")
                ) {
                    Text(
                        text = if (maxed) {
                            if (isAr) "نخبة MAX" else "MAX ELITE"
                        } else {
                            "${if (isAr) "ترقية م${item.currentLevel + 1}" else "Lv.${item.currentLevel + 1}"} • ${SypCurrencyFormatter.formatSyp(nextCost ?: 0, language)}"
                        },
                        color = if (maxed) OneVOneTheme.colors.gold else OneVOneTheme.colors.cyan,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

