package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.model.*
import com.example.i18n.AppLanguage
import com.example.i18n.LocalStrings
import com.example.ui.ClubUiState
import com.example.ui.components.*
import com.example.ui.games.parseHexColor
import com.example.ui.theme.*

import com.example.domain.economy.SypCurrencyFormatter

enum class ArsenalTab(val titleAr: String, val titleEn: String) {
    TANK_GARAGE("مرآب الدبابات", "Tank Garage"),
    MISSILE_ARSENAL("ترسانة الصواريخ", "Missiles"),
    COMBAT_GEAR("الأسلحة والدروع", "Combat Gear"),
    BILLIARDS_SHOP("متجر البلياردو", "Billiards Shop"),
    COLOR_CLASH_SHOP("ترسانة صراع الألوان", "Color Clash"),
    INVENTORY("المخزون والمقارنة", "Inventory")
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
    var inventoryFilter by remember { mutableStateOf("ALL") } // ALL, OWNED, LOCKED

    val tankStats = remember(state.upgrades) { NextGenLoadoutResolver.resolveTankStats(state.upgrades, false) }
    val missileStats = remember(state.upgrades) { NextGenLoadoutResolver.resolveMissileStats(state.upgrades, false) }
    val combatStats = remember(state.upgrades) { NextGenLoadoutResolver.resolveCombatStats(state.upgrades, false) }
    val mediaById = remember(state.mediaAssets) { state.mediaAssets.associateBy { it.id } }

    val displayedItems = remember(state.upgrades, selectedTab, inventoryFilter) {
        when (selectedTab) {
            ArsenalTab.TANK_GARAGE -> state.upgrades.filter { it.itemKind.isTankItem }
            ArsenalTab.MISSILE_ARSENAL -> state.upgrades.filter { it.itemKind.isMissileItem }
            ArsenalTab.COMBAT_GEAR -> state.upgrades.filter { it.itemKind.isCombatItem }
            ArsenalTab.BILLIARDS_SHOP -> state.upgrades.filter {
                it.itemKind == EquipmentKind.BILLIARDS_CUE ||
                    it.itemKind == EquipmentKind.BILLIARDS_TABLE ||
                    it.itemKind == EquipmentKind.BILLIARDS_BALLS
            }
            ArsenalTab.COLOR_CLASH_SHOP -> state.upgrades.filter {
                it.itemKind == EquipmentKind.COLOR_CLASH_WEAPON ||
                    it.itemKind == EquipmentKind.COLOR_CLASH_TURRET
            }
            ArsenalTab.INVENTORY -> when (inventoryFilter) {
                "OWNED" -> state.upgrades.filter { it.owned }
                "LOCKED" -> state.upgrades.filter { !it.owned }
                else -> state.upgrades
            }
        }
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
                title = if (isAr) "الترسانة والمخزون" else "ARMORY & INVENTORY",
                subtitle = "${SypCurrencyFormatter.formatSyp(availablePoints, lang)} • ${s.levelLabel} $playerLevel",
                onBack = onBack
            )
        }

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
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

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("tank_armory_list"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Active Loadout Summary Card
            item {
                GlassCard(accentColor = ElectricCyan) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = when (selectedTab) {
                                ArsenalTab.TANK_GARAGE -> "${if (isAr) tankStats.tankNameAr else tankStats.tankNameEn} (${tankStats.tankClass.code})"
                                ArsenalTab.MISSILE_ARSENAL -> if (isAr) missileStats.modelNameAr else missileStats.modelNameEn
                                ArsenalTab.COMBAT_GEAR -> "${if (isAr) combatStats.swordNameAr else combatStats.swordNameEn} + ${if (isAr) combatStats.shieldNameAr else combatStats.shieldNameEn}"
                                ArsenalTab.BILLIARDS_SHOP -> if (isAr) "عصي وطاولات وكرات البلياردو ثلاثي الأبعاد" else "3D Billiards Cues, Table Felts & Balls"
                                ArsenalTab.COLOR_CLASH_SHOP -> if (isAr) "أسلحة وأبراج معركة صراع الألوان ثلاثية الأبعاد" else "Color Clash 3D Weapons & Defensive Turrets"
                                ArsenalTab.INVENTORY -> "${if (isAr) "المقتنيات المملوكة" else "Owned Gear"}: ${state.upgrades.count { it.owned }}/${state.upgrades.size}"
                            },
                            style = MaterialTheme.typography.titleSmall,
                            color = PureWhite,
                            modifier = Modifier.weight(1f)
                        )
                        StatusBadge(SypCurrencyFormatter.formatSyp(availablePoints, lang), AmberGold)
                    }
                    Spacer(Modifier.height(6.dp))
                    val summaryLine = when (selectedTab) {
                        ArsenalTab.TANK_GARAGE -> "HP ${tankStats.maxHp} • ARM ${tankStats.maxArmor} • DMG ${tankStats.cannonDamage} • REL ${tankStats.reloadMs}ms • TURRET ${tankStats.turretRotationDegPerSec.toInt()}°/s"
                        ArsenalTab.MISSILE_ARSENAL -> "HP ${missileStats.maxHp} • DMG ${missileStats.missileDamage} • ACC ${missileStats.accuracyPercent}% • AMMO ${missileStats.ammoCapacity} • SPD x${"%.2f".format(missileStats.speedMultiplier)}"
                        ArsenalTab.COMBAT_GEAR -> "HP ${combatStats.maxHp} • STA ${combatStats.maxStamina} • ATK ${combatStats.attackPower} • BLK ${combatStats.blockReductionPercent}% • SPD x${"%.2f".format(combatStats.attackSpeedMultiplier)}"
                        ArsenalTab.BILLIARDS_SHOP -> if (isAr) "جهّز عصا بلياردو احترافية وزد دقة التسديد والسبين" else "Equip pro cues, emerald/blue felt & crystal ball sets"
                        ArsenalTab.COLOR_CLASH_SHOP -> if (isAr) "قم بترقية المدافع والليزر والأبراج لفرض السيطرة" else "Upgrade cannons, lasers & bastion turrets for territory control"
                        ArsenalTab.INVENTORY -> if (isAr) "قارن الإحصائيات وبدّل الدبابات والسيوف والدروع بحرية" else "Compare stats side-by-side & switch tanks, missiles, swords and armor"
                    }
                    Text(summaryLine, style = MaterialTheme.typography.labelSmall, color = ElectricCyan)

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

            items(displayedItems, key = { it.id }) { item ->
                val equippedInSlot = remember(state.upgrades, item.itemKind) {
                    if (item.itemKind.isExclusiveSlot) {
                        state.upgrades.firstOrNull { it.itemKind == item.itemKind && it.equipped && it.id != item.id }
                    } else null
                }
                ArsenalEquipmentCard(
                    item = item,
                    equippedComparison = equippedInSlot,
                    mediaPath = mediaById[item.mediaAssetId]?.filePath,
                    playerLevel = playerLevel,
                    availablePoints = availablePoints,
                    language = lang,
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
                        color = PureWhite
                    )
                }
                items(purchaseHistory, key = { it.id }) { tx ->
                    GlassCard {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(if (isAr) tx.descriptionAr else tx.descriptionEn, color = PureWhite, style = MaterialTheme.typography.bodyMedium)
                                Text(tx.txRef, color = MutedSlate, style = MaterialTheme.typography.labelSmall)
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
    equippedComparison: UpgradeItem?,
    mediaPath: String?,
    playerLevel: Int,
    availablePoints: Int,
    language: AppLanguage,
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
        item.equipped -> EmeraldWin
        item.isLimitedEdition -> AmberGold
        item.owned -> ElectricBlue
        else -> parseHexColor(item.primaryColorHex, GlassBorder)
    }

    GlassCard(accentColor = accent) {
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
                        color = PureWhite,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    StatusBadge(item.category, ElectricPurpleGlow)
                    if (item.isSpecialOffer) StatusBadge(if (isAr) "عرض" else "OFFER", AmberGold)
                    if (item.isLimitedEdition) StatusBadge("LE", CrimsonAlert)
                }

                Text(if (isAr) item.descAr else item.descEn, style = MaterialTheme.typography.bodySmall, color = SoftSilver)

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
                                equippedComparison != null && delta > 0 -> EmeraldWin
                                equippedComparison != null && delta < 0 -> CrimsonAlert
                                else -> ElectricCyan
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
                            color = if (item.currentLevel >= item.maxLevel) AmberGold else ElectricBlue
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                            for (lv in 1..item.maxLevel) {
                                Box(
                                    modifier = Modifier
                                        .width(16.dp)
                                        .height(5.dp)
                                        .clip(RoundedCornerShape(3.dp))
                                        .background(if (lv <= item.currentLevel) EmeraldWin else SubtleDivider)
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
                onClick = { if (item.owned) onToggleEquip(item.id) else onPurchaseOrEquip(item.id) },
                enabled = if (item.owned) true else canBuy,
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("upgrade_btn_${item.id}"),
                colors = ButtonDefaults.buttonColors(
                    containerColor = when {
                        !item.available -> MutedSlate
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
                    border = BorderStroke(1.dp, if (maxed) AmberGold else ElectricCyan),
                    modifier = Modifier
                        .weight(1.1f)
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("upgrade_tier_btn_${item.id}")
                ) {
                    Text(
                        text = if (maxed) {
                            if (isAr) "نخبة MAX" else "MAX ELITE"
                        } else {
                            "${if (isAr) "ترقية م${item.currentLevel + 1}" else "Lv.${item.currentLevel + 1}"} • ${nextCost ?: 0}"
                        },
                        color = if (maxed) AmberGold else ElectricCyan,
                        maxLines = 1
                    )
                }
            }
        }
    }
}
