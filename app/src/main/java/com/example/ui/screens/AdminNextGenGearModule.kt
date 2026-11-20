package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.domain.economy.SypCurrencyFormatter
import com.example.domain.model.*
import com.example.i18n.AppLanguage
import com.example.ui.ClubUiState
import com.example.ui.V2ViewModelActions
import com.example.ui.components.GlassCard
import com.example.ui.components.NeonGradientButton
import com.example.ui.components.StatusBadge
import com.example.ui.theme.*
import java.util.UUID

private enum class AdminGearGroup(val titleAr: String, val titleEn: String, val filter: (UpgradeItem) -> Boolean) {
    TANKS("الدبابات والتطويرات", "Tanks & Upgrades", { it.itemKind.isTankItem }),
    MISSILES("الصواريخ", "Missiles", { it.itemKind.isMissileItem }),
    COMBAT("الأسلحة والدروع", "Weapons & Armor", { it.itemKind.isCombatItem }),
    COLOR_CLASH("صراع الألوان", "Color Clash", { it.itemKind.isColorClashItem }),
    BILLIARDS("البلياردو 3D", "Billiards 3D", { it.itemKind.isBilliardsItem })
}

@Composable
fun AdminNextGenGearModule(state: ClubUiState, actions: V2ViewModelActions) {
    val isAr = state.language == AppLanguage.AR
    var selectedGroup by remember { mutableStateOf(AdminGearGroup.TANKS) }
    var editingItem by remember { mutableStateOf<UpgradeItem?>(null) }

    // Create new equipment form state
    var showCreateForm by remember { mutableStateOf(false) }
    var newNameEn by remember { mutableStateOf("") }
    var newNameAr by remember { mutableStateOf("") }
    var newPrice by remember { mutableStateOf("400") }
    var newDmg by remember { mutableStateOf("12") }
    var newArm by remember { mutableStateOf("10") }
    var newSpd by remember { mutableStateOf("8") }
    var newKind by remember { mutableStateOf(EquipmentKind.TANK_MODEL) }
    var newArchetype by remember { mutableStateOf(WeaponArchetype.CANNON) }

    val actionGames = remember(state.games) {
        state.games.filter {
            it.id == GameId.TANK_BATTLE ||
                it.id == GameId.ARENA_FIGHT ||
                it.id == GameId.ROCKET_DUEL ||
                it.id == GameId.COLOR_CLASH ||
                it.id == GameId.BILLIARDS
        }
    }
    val items = remember(state.upgrades, selectedGroup) {
        state.upgrades.filter(selectedGroup.filter)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("admin_arsenal_module"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Competitive Fair Mode Controls
        item {
            GlassCard(accentColor = EmeraldWin) {
                Text(
                    text = if (isAr) "إعدادات التنافسية العادلة والمعدات المتكافئة" else "Competitive Balance & Equal-Equipment Mode",
                    style = MaterialTheme.typography.titleMedium,
                    color = OneVOneTheme.colors.textPrimary
                )
                Spacer(Modifier.height(6.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(if (isAr) "افتراضي لجميع المباريات المصنفة" else "Global Default Equal-Equipment Mode", color = OneVOneTheme.colors.textSecondary, modifier = Modifier.weight(1f))
                    Switch(
                        checked = state.economyConfig.competitiveEqualModeDefault,
                        onCheckedChange = { actions.saveEconomy(state.economyConfig.copy(competitiveEqualModeDefault = it)) },
                        modifier = Modifier.testTag("admin_global_equal_mode_switch")
                    )
                }
                actionGames.forEach { g ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(if (isAr) g.titleAr else g.titleEn, color = OneVOneTheme.colors.textPrimary, style = MaterialTheme.typography.bodyMedium)
                        Switch(
                            checked = g.equalEquipmentMode,
                            onCheckedChange = { actions.toggleEqualEquipmentMode(g) },
                            modifier = Modifier.testTag("admin_equal_mode_${g.id.code}")
                        )
                    }
                }
            }
        }

        // Admin Default Controls & 3D Graphics Quality Card
        item {
            GlassCard(accentColor = ElectricCyan) {
                Text(
                    text = if (isAr) "ضبط التحكم الافتراضي وجودة الرسوميات 3D" else "Default Touch Controls & 3D Graphics Tuning",
                    style = MaterialTheme.typography.titleMedium,
                    color = OneVOneTheme.colors.textPrimary
                )
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    GraphicsQuality.entries.forEach { q ->
                        FilterChip(
                            selected = state.graphicsQuality == q,
                            onClick = { actions.adminUpdateDefaultGraphics(q) },
                            label = { Text(if (isAr) q.titleAr else q.titleEn, maxLines = 1) },
                            modifier = Modifier.weight(1f).testTag("admin_gfx_${q.name}")
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(if (isAr) "تخطيط اليد اليسرى الافتراضي" else "Default Left-Handed Controls", color = OneVOneTheme.colors.textSecondary)
                    Switch(
                        checked = state.controlSettings.leftHandedLayout,
                        onCheckedChange = { actions.adminUpdateDefaultControls(state.controlSettings.copy(leftHandedLayout = it)) },
                        modifier = Modifier.testTag("admin_default_left_hand_switch")
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = { actions.adminUpdateDefaultControls(ControlSettings()) },
                        modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp)
                    ) { Text(if (isAr) "إعادة ضبط الأزرار" else "Reset Controls") }
                    OutlinedButton(
                        onClick = {
                            val nextScale = if (state.controlSettings.buttonScale >= 1.15f) 1.0f else 1.2f
                            actions.adminUpdateDefaultControls(state.controlSettings.copy(buttonScale = nextScale))
                        },
                        modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp)
                    ) { Text("${if (isAr) "حجم الأزرار" else "Scale"}: ${"%.2f".format(state.controlSettings.buttonScale)}x") }
                }
            }
        }

        // Category Filter + Add Button
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                LazyRow(modifier = Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(AdminGearGroup.entries) { grp ->
                        FilterChip(
                            selected = selectedGroup == grp,
                            onClick = { selectedGroup = grp },
                            label = { Text(if (isAr) grp.titleAr else grp.titleEn) },
                            modifier = Modifier.testTag("admin_gear_group_${grp.name}")
                        )
                    }
                }
                FilledTonalButton(onClick = { showCreateForm = !showCreateForm }, modifier = Modifier.testTag("admin_add_gear_toggle")) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (isAr) "إضافة" else "New")
                }
            }
        }

        if (showCreateForm) {
            item {
                GlassCard(accentColor = ElectricCyan) {
                    Text(if (isAr) "إضافة عنصر / دبابة / سلاح جديد" else "Create Custom Equipment / Tank / Weapon", style = MaterialTheme.typography.titleSmall, color = OneVOneTheme.colors.textPrimary)
                    OutlinedTextField(value = newNameEn, onValueChange = { newNameEn = it }, label = { Text("Name (EN)") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = newNameAr, onValueChange = { newNameAr = it }, label = { Text("الاسم (AR)") }, modifier = Modifier.fillMaxWidth())
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(EquipmentKind.entries) { k ->
                            FilterChip(selected = newKind == k, onClick = { newKind = k }, label = { Text(k.titleEn, maxLines = 1) })
                        }
                    }
                    if (newKind.isWeaponCategory) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(WeaponArchetype.entries) { arch ->
                                FilterChip(selected = newArchetype == arch, onClick = { newArchetype = arch }, label = { Text(if (isAr) arch.titleAr else arch.titleEn, maxLines = 1) })
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(value = newPrice, onValueChange = { newPrice = it.filter(Char::isDigit) }, label = { Text("Price (SYP)") }, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = newDmg, onValueChange = { newDmg = it.filter(Char::isDigit) }, label = { Text("DMG") }, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = newArm, onValueChange = { newArm = it.filter(Char::isDigit) }, label = { Text("ARM") }, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = newSpd, onValueChange = { newSpd = it.filter(Char::isDigit) }, label = { Text("SPD") }, modifier = Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(6.dp))
                    NeonGradientButton(
                        text = if (isAr) "حفظ في الترسانة" else "Publish to Arsenal",
                        enabled = newNameEn.isNotBlank(),
                        onClick = {
                            val gId = when {
                                newKind.isTankItem -> GameId.TANK_BATTLE
                                newKind.isMissileItem -> GameId.ROCKET_DUEL
                                newKind.isColorClashItem -> GameId.COLOR_CLASH
                                newKind.isBilliardsItem -> GameId.BILLIARDS
                                else -> GameId.ARENA_FIGHT
                            }
                            val basePrice = newPrice.toIntOrNull() ?: 350
                            actions.upsertUpgrade(
                                UpgradeItem(
                                    id = "custom_${UUID.randomUUID().toString().take(6)}",
                                    gameId = gId,
                                    nameAr = newNameAr.ifBlank { newNameEn },
                                    nameEn = newNameEn,
                                    descAr = "عنصر مضاف ديناميكياً من لوحة الإدارة",
                                    descEn = "Dynamically configured via Admin Arsenal Center",
                                    category = newKind.titleEn,
                                    pricePoints = basePrice,
                                    requiredLevel = 1,
                                    currentLevel = 0,
                                    maxLevel = 5,
                                    statLabelAr = "قدرة مخصصة",
                                    statLabelEn = "Custom Stat",
                                    statBonus = (newDmg.toIntOrNull() ?: 10) + (newArm.toIntOrNull() ?: 10),
                                    iconKey = "star",
                                    owned = false,
                                    equipped = false,
                                    itemKind = newKind,
                                    unitClass = if (newKind.isWeaponCategory) newArchetype.code else "",
                                    damageBonus = newDmg.toIntOrNull() ?: 0,
                                    armorBonus = newArm.toIntOrNull() ?: 0,
                                    speedBonus = newSpd.toIntOrNull() ?: 0,
                                    levelCosts = listOf(basePrice, (basePrice * 1.3).toInt(), (basePrice * 1.7).toInt(), (basePrice * 2.2).toInt(), (basePrice * 2.8).toInt())
                                )
                            )
                            newNameEn = ""; newNameAr = ""; showCreateForm = false
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        items(items, key = { it.id }) { item ->
            GlassCard(accentColor = if (item.available) ElectricBlue else CrimsonAlert) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(if (isAr) item.nameAr else item.nameEn, color = OneVOneTheme.colors.textPrimary, style = MaterialTheme.typography.titleSmall)
                            if (item.isSpecialOffer) StatusBadge("OFFER", AmberGold)
                            if (item.isLimitedEdition) StatusBadge("LE", CrimsonAlert)
                        }
                        Text(
                            text = "${SypCurrencyFormatter.formatSyp(item.pricePoints, state.language)} • LvCosts: ${item.levelCosts.joinToString(",")} • DMG+${item.damageBonus} ARM+${item.armorBonus} SPD+${item.speedBonus}",
                            color = OneVOneTheme.colors.textSecondary,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(
                            onClick = { editingItem = item },
                            modifier = Modifier.testTag("admin_edit_gear_${item.id}")
                        ) { Text(if (isAr) "تعديل" else "Tune", color = ElectricCyan) }
                        Switch(
                            checked = item.available,
                            onCheckedChange = { actions.upsertUpgrade(item.copy(available = it)) },
                            modifier = Modifier.testTag("admin_toggle_gear_${item.id}")
                        )
                        if (item.id.startsWith("custom_")) {
                            IconButton(onClick = { actions.deleteUpgrade(item.id) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete", tint = CrimsonAlert)
                            }
                        }
                    }
                }
            }
        }
    }

    val target = editingItem
    if (target != null) {
        AdminEditGearDialog(
            item = target,
            mediaAssets = state.mediaAssets,
            language = state.language,
            onSave = { updated ->
                actions.upsertUpgrade(updated)
                editingItem = null
            },
            onDismiss = { editingItem = null }
        )
    }
}

@Composable
private fun AdminEditGearDialog(
    item: UpgradeItem,
    mediaAssets: List<MediaAsset>,
    language: AppLanguage,
    onSave: (UpgradeItem) -> Unit,
    onDismiss: () -> Unit
) {
    val isAr = language == AppLanguage.AR
    var price by remember(item.id) { mutableStateOf(item.pricePoints.toString()) }
    var reqLvl by remember(item.id) { mutableStateOf(item.requiredLevel.toString()) }
    var dmg by remember(item.id) { mutableStateOf(item.damageBonus.toString()) }
    var arm by remember(item.id) { mutableStateOf(item.armorBonus.toString()) }
    var spd by remember(item.id) { mutableStateOf(item.speedBonus.toString()) }
    var acc by remember(item.id) { mutableStateOf(item.accuracyBonus.toString()) }
    var rel by remember(item.id) { mutableStateOf(item.reloadBonus.toString()) }
    var mob by remember(item.id) { mutableStateOf(item.mobilityBonus.toString()) }
    var levelCostsCsv by remember(item.id) { mutableStateOf(item.levelCosts.joinToString(",")) }
    var selectedArch by remember(item.id) { mutableStateOf(item.resolvedWeaponArchetype() ?: WeaponArchetype.CANNON) }
    var specialOffer by remember(item.id) { mutableStateOf(item.isSpecialOffer) }
    var limited by remember(item.id) { mutableStateOf(item.isLimitedEdition) }
    var mediaId by remember(item.id) { mutableStateOf(item.mediaAssetId) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isAr) "تخصيص: ${item.nameAr}" else "Tune: ${item.nameEn}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(value = price, onValueChange = { price = it.filter(Char::isDigit) }, label = { Text("Price (SYP)") }, modifier = Modifier.weight(1f).testTag("admin_gear_price_input"))
                    OutlinedTextField(value = reqLvl, onValueChange = { reqLvl = it.filter(Char::isDigit) }, label = { Text("Min Lv") }, modifier = Modifier.weight(1f))
                }
                OutlinedTextField(value = levelCostsCsv, onValueChange = { levelCostsCsv = it }, label = { Text("5-Tier Costs CSV (Lv1..5)") }, modifier = Modifier.fillMaxWidth())
                if (item.itemKind.isWeaponCategory) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        items(WeaponArchetype.entries) { arch ->
                            FilterChip(
                                selected = selectedArch == arch,
                                onClick = { selectedArch = arch },
                                label = { Text(if (isAr) arch.titleAr else arch.titleEn, maxLines = 1) }
                            )
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(value = dmg, onValueChange = { dmg = it.filter(Char::isDigit) }, label = { Text("DMG") }, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = arm, onValueChange = { arm = it.filter(Char::isDigit) }, label = { Text("ARM") }, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = spd, onValueChange = { spd = it.filter(Char::isDigit) }, label = { Text("SPD") }, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(value = acc, onValueChange = { acc = it.filter(Char::isDigit) }, label = { Text("ACC") }, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = rel, onValueChange = { rel = it.filter(Char::isDigit) }, label = { Text("REL") }, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = mob, onValueChange = { mob = it.filter(Char::isDigit) }, label = { Text("MOB") }, modifier = Modifier.weight(1f))
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(if (isAr) "عرض خاص" else "Special Offer")
                    Switch(checked = specialOffer, onCheckedChange = { specialOffer = it })
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(if (isAr) "إصدار محدود" else "Limited Edition")
                    Switch(checked = limited, onCheckedChange = { limited = it })
                }
                if (mediaAssets.isNotEmpty()) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        items(mediaAssets) { m ->
                            FilterChip(selected = mediaId == m.id, onClick = { mediaId = if (mediaId == m.id) "" else m.id }, label = { Text(m.titleEn, maxLines = 1) })
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val parsedCosts = levelCostsCsv.split(",").mapNotNull { it.trim().toIntOrNull() }.takeIf { it.isNotEmpty() } ?: item.levelCosts
                    onSave(
                        item.copy(
                            pricePoints = price.toIntOrNull() ?: item.pricePoints,
                            requiredLevel = (reqLvl.toIntOrNull() ?: item.requiredLevel).coerceAtLeast(1),
                            unitClass = if (item.itemKind.isWeaponCategory) selectedArch.code else item.unitClass,
                            damageBonus = dmg.toIntOrNull() ?: item.damageBonus,
                            armorBonus = arm.toIntOrNull() ?: item.armorBonus,
                            speedBonus = spd.toIntOrNull() ?: item.speedBonus,
                            accuracyBonus = acc.toIntOrNull() ?: item.accuracyBonus,
                            reloadBonus = rel.toIntOrNull() ?: item.reloadBonus,
                            mobilityBonus = mob.toIntOrNull() ?: item.mobilityBonus,
                            levelCosts = parsedCosts,
                            isSpecialOffer = specialOffer,
                            isLimitedEdition = limited,
                            mediaAssetId = mediaId
                        )
                    )
                },
                modifier = Modifier.testTag("admin_save_gear_dialog_btn")
            ) { Text(if (isAr) "حفظ" else "Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(if (isAr) "إلغاء" else "Cancel") } }
    )
}

