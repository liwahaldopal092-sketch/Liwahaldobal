package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.domain.model.*
import com.example.i18n.AppLanguage
import com.example.i18n.LocalStrings
import com.example.ui.ClubUiState
import com.example.ui.MatchSetup
import com.example.ui.components.*
import com.example.ui.theme.*
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

private data class TankProjectile(
    val x: Float,
    val y: Float,
    val vx: Float,
    val vy: Float,
    val fromPlayer: Boolean,
    val damage: Int,
    val color: Color
)

private enum class TankMap(val titleAr: String, val titleEn: String, val obstacles: List<Rect>) {
    CYBER_GRID("الشبكة السيبرانية", "Cyber Grid", listOf(Rect(0.32f, 0.30f, 0.44f, 0.70f), Rect(0.56f, 0.30f, 0.68f, 0.70f))),
    OBSIDIAN_CANYON("وادي الأوبسيديان", "Obsidian Canyon", listOf(Rect(0.44f, 0.16f, 0.56f, 0.44f), Rect(0.44f, 0.56f, 0.56f, 0.84f))),
    NEON_FORTRESS("قلعة النيون", "Neon Fortress", listOf(Rect(0.24f, 0.22f, 0.36f, 0.38f), Rect(0.64f, 0.62f, 0.76f, 0.78f), Rect(0.45f, 0.43f, 0.55f, 0.57f)))
}

private enum class TankAmmo(val titleAr: String, val titleEn: String, val dmg: Int, val speed: Float, val color: Color) {
    STANDARD("قذيفة قياسية", "Standard", 22, 0.025f, ElectricBlue),
    PLASMA_AP("بلازما خارقة", "Plasma AP", 30, 0.030f, ElectricPurpleGlow),
    EMP("نبضة EMP", "EMP Blast", 18, 0.034f, ElectricCyan)
}

@Composable
fun GameTankBattleScreen(
    state: ClubUiState,
    setup: MatchSetup,
    initialShopOpen: Boolean = false,
    onPurchaseOrEquipUpgrade: (String) -> Unit,
    onSettleMatch: (playerScore: Int, opponentScore: Int) -> MatchRecord?,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val s = LocalStrings.current
    val lang = state.language
    val bot = setup.bot ?: state.aiBots.first()
    val tankUpgrades = remember(state.upgrades) { state.upgrades.filter { it.gameId == GameId.TANK_BATTLE } }

    // Equipped stat bonuses
    val bonusArmor = tankUpgrades.filter { it.equipped && it.category == "Armor" }.sumOf { it.statBonus }
    val bonusDamage = tankUpgrades.filter { it.equipped && it.category == "Projectile" }.sumOf { it.statBonus }
    val bonusSpeed = tankUpgrades.filter { it.equipped && it.category == "Engine" }.sumOf { it.statBonus }
    val bonusReload = tankUpgrades.filter { it.equipped && it.category == "Reload" }.sumOf { it.statBonus }
    val hasCyberSkin = tankUpgrades.any { it.id == "tank_skin_cyber" && it.equipped }
    val hasObsidianSkin = tankUpgrades.any { it.id == "tank_skin_obsidian" && it.equipped }

    var showArmoryTab by remember { mutableStateOf(initialShopOpen) }
    var selectedMap by remember { mutableStateOf(TankMap.CYBER_GRID) }
    var selectedAmmo by remember { mutableStateOf(TankAmmo.STANDARD) }
    var playStyle by remember { mutableStateOf(setup.playStyle) }

    var sessionKey by remember { mutableIntStateOf(0) }
    var pX by remember(sessionKey) { mutableFloatStateOf(0.14f) }
    var pY by remember(sessionKey) { mutableFloatStateOf(0.50f) }
    var pAngleDeg by remember(sessionKey) { mutableFloatStateOf(0f) }
    var pHp by remember(sessionKey) { mutableIntStateOf(100) }
    var pArmor by remember(sessionKey, bonusArmor) { mutableIntStateOf(50 + bonusArmor) }

    var bX by remember(sessionKey) { mutableFloatStateOf(0.86f) }
    var bY by remember(sessionKey) { mutableFloatStateOf(0.50f) }
    var bHp by remember(sessionKey) { mutableIntStateOf(100) }
    var bArmor by remember(sessionKey) { mutableIntStateOf(40) }
    var bDirY by remember(sessionKey) { mutableFloatStateOf(1f) }

    var projectiles by remember(sessionKey) { mutableStateOf<List<TankProjectile>>(emptyList()) }
    var reloadCooldownMs by remember(sessionKey) { mutableIntStateOf(0) }
    var matchTimerSec by remember(sessionKey) { mutableIntStateOf(75) }
    var playerTurnsTaken by remember(sessionKey) { mutableIntStateOf(0) }
    var settledRecord by remember(sessionKey) { mutableStateOf<MatchRecord?>(null) }

    val baseReloadMs = (1100 - bonusReload * 12).coerceAtLeast(500)
    val moveStep = 0.045f * (1f + bonusSpeed / 100f)

    fun isBlocked(nx: Float, ny: Float): Boolean {
        if (nx !in 0.06f..0.94f || ny !in 0.08f..0.92f) return true
        return selectedMap.obstacles.any { rect ->
            nx in (rect.left - 0.04f)..(rect.right + 0.04f) &&
                ny in (rect.top - 0.04f)..(rect.bottom + 0.04f)
        }
    }

    fun movePlayer(dx: Float, dy: Float) {
        if (settledRecord != null) return
        val nx = (pX + dx * moveStep).coerceIn(0.06f, 0.94f)
        val ny = (pY + dy * moveStep).coerceIn(0.08f, 0.92f)
        if (!isBlocked(nx, ny)) {
            pX = nx
            pY = ny
        }
    }

    fun firePlayer() {
        if (settledRecord != null || reloadCooldownMs > 0) return
        val rad = pAngleDeg * PI.toFloat() / 180f
        val proj = TankProjectile(
            x = pX + cos(rad) * 0.05f,
            y = pY + sin(rad) * 0.05f,
            vx = cos(rad) * selectedAmmo.speed,
            vy = sin(rad) * selectedAmmo.speed,
            fromPlayer = true,
            damage = selectedAmmo.dmg + bonusDamage,
            color = selectedAmmo.color
        )
        projectiles = projectiles + proj
        reloadCooldownMs = baseReloadMs
        playerTurnsTaken++
        if (playStyle == PlayStyle.TURN_BASED) {
            // Bot takes an immediate tactical return shot in turn-based mode
            val aim = atan2(pY - bY, pX - bX)
            val botProj = TankProjectile(
                x = bX + cos(aim) * 0.05f,
                y = bY + sin(aim) * 0.05f,
                vx = cos(aim) * 0.025f,
                vy = sin(aim) * 0.025f,
                fromPlayer = false,
                damage = 16,
                color = CrimsonAlert
            )
            projectiles = projectiles + botProj
            val nextBy = bY + (if (bY < pY) 0.06f else -0.06f)
            if (!isBlocked(bX, nextBy)) bY = nextBy
        }
    }

    // Physics, AI Bot & Match Timer Loop
    LaunchedEffect(sessionKey, showArmoryTab, settledRecord) {
        if (showArmoryTab || settledRecord != null) return@LaunchedEffect
        var tickCounter = 0
        while (settledRecord == null && !showArmoryTab) {
            delay(50)
            tickCounter++
            if (reloadCooldownMs > 0) reloadCooldownMs = (reloadCooldownMs - 50).coerceAtLeast(0)

            // Match countdown every 20 ticks (1 second)
            if (tickCounter % 20 == 0 && matchTimerSec > 0) {
                matchTimerSec--
            }

            // Real-Time Bot Movement & Firing
            if (playStyle == PlayStyle.REAL_TIME) {
                val candY = bY + bDirY * 0.008f
                if (isBlocked(bX, candY)) bDirY = -bDirY else bY = candY
                if (tickCounter % 36 == 0) {
                    val aim = atan2(pY - bY, pX - bX) + ((-8..8).random() * 0.02f)
                    projectiles = projectiles + TankProjectile(
                        x = bX + cos(aim) * 0.05f,
                        y = bY + sin(aim) * 0.05f,
                        vx = cos(aim) * 0.022f,
                        vy = sin(aim) * 0.022f,
                        fromPlayer = false,
                        damage = 15,
                        color = CrimsonAlert
                    )
                }
            }

            // Advance Projectiles & Check Collisions
            val nextList = mutableListOf<TankProjectile>()
            for (proj in projectiles) {
                val nx = proj.x + proj.vx
                val ny = proj.y + proj.vy
                if (nx !in 0f..1f || ny !in 0f..1f) continue
                val hitObstacle = selectedMap.obstacles.any { rect ->
                    nx in rect.left..rect.right && ny in rect.top..rect.bottom
                }
                if (hitObstacle) continue

                if (proj.fromPlayer && hypot(nx - bX, ny - bY) < 0.06f) {
                    val armorAbsorb = minOf(bArmor, proj.damage / 2)
                    bArmor -= armorAbsorb
                    bHp = (bHp - (proj.damage - armorAbsorb)).coerceAtLeast(0)
                    continue
                }
                if (!proj.fromPlayer && hypot(nx - pX, ny - pY) < 0.06f) {
                    val armorAbsorb = minOf(pArmor, proj.damage / 2)
                    pArmor -= armorAbsorb
                    pHp = (pHp - (proj.damage - armorAbsorb)).coerceAtLeast(0)
                    continue
                }
                nextList.add(proj.copy(x = nx, y = ny))
            }
            projectiles = nextList

            // Check End Conditions
            if (pHp <= 0 || bHp <= 0 || matchTimerSec <= 0) {
                val pScore = pHp + pArmor
                val bScore = bHp + bArmor
                settledRecord = onSettleMatch(pScore, bScore)
            }
        }
    }

    EsportsScreenBackground {
        Column(modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            SubScreenTopBar(
                title = if (lang == AppLanguage.AR) "معركة الدبابات" else "TANK BATTLE",
                subtitle = "${if (lang == AppLanguage.AR) selectedMap.titleAr else selectedMap.titleEn} • ${matchTimerSec}s",
                onBack = onBack,
                trailing = {
                    FilterChip(
                        selected = showArmoryTab,
                        onClick = { showArmoryTab = !showArmoryTab },
                        label = { Text(s.upgradeShop) },
                        leadingIcon = { Icon(Icons.Default.Build, contentDescription = null, modifier = Modifier.size(16.dp)) }
                    )
                }
            )

            if (showArmoryTab) {
                TankUpgradeShopContent(
                    upgrades = tankUpgrades,
                    playerLevel = state.currentUser?.level ?: 1,
                    availablePoints = state.wallet.availablePoints,
                    language = lang,
                    onPurchaseOrEquip = onPurchaseOrEquipUpgrade
                )
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val finalRec = settledRecord
                    if (finalRec != null) {
                        MatchSettlementCard(
                            record = finalRec,
                            onPlayAgain = { sessionKey++ },
                            onExit = onBack
                        )
                    } else {
                        // HUD Health & Armor Bars
                        GlassCard(accentColor = ElectricBlue) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${state.currentUser?.username ?: "KareemX"} (${s.healthLabel}: $pHp | ${s.armorLabel}: $pArmor)", style = MaterialTheme.typography.labelMedium, color = ElectricBlue)
                                    LinearProgressIndicator(
                                        progress = { pHp / 100f },
                                        modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(4.dp)),
                                        color = EmeraldWin,
                                        trackColor = SubtleDivider
                                    )
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                                    Text("${if (lang == AppLanguage.AR) bot.nameAr else bot.nameEn} ($bHp)", style = MaterialTheme.typography.labelMedium, color = CrimsonAlert)
                                    LinearProgressIndicator(
                                        progress = { bHp / 100f },
                                        modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(4.dp)),
                                        color = CrimsonAlert,
                                        trackColor = SubtleDivider
                                    )
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                StatusBadge(if (playStyle == PlayStyle.REAL_TIME) s.styleRealTime else s.styleTurnBased, ElectricPurpleGlow)
                                StatusBadge(s.aiBotBadge, AmberGold)
                                TextButton(onClick = {
                                    playStyle = if (playStyle == PlayStyle.REAL_TIME) PlayStyle.TURN_BASED else PlayStyle.REAL_TIME
                                }) {
                                    Text(if (playStyle == PlayStyle.REAL_TIME) s.styleTurnBased else s.styleRealTime, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }

                        // Map & Projectile Selectors
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            TankMap.entries.forEach { m ->
                                FilterChip(
                                    selected = selectedMap == m,
                                    onClick = { selectedMap = m },
                                    label = { Text(if (lang == AppLanguage.AR) m.titleAr else m.titleEn, maxLines = 1) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            TankAmmo.entries.forEach { ammo ->
                                FilterChip(
                                    selected = selectedAmmo == ammo,
                                    onClick = { selectedAmmo = ammo },
                                    label = { Text(if (lang == AppLanguage.AR) ammo.titleAr else ammo.titleEn, maxLines = 1) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        // 2D Top-Down Arena Canvas
                        val playerHullColor = when {
                            hasObsidianSkin -> AmberGold
                            hasCyberSkin -> ElectricCyan
                            else -> ElectricBlue
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(250.dp)
                                .clip(RoundedCornerShape(18.dp))
                        ) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                drawRect(Color(0xFF0A0F1D))
                                // Grid lines
                                val step = 32.dp.toPx()
                                var gx = step
                                while (gx < size.width) {
                                    drawLine(GlassBorder.copy(alpha = 0.22f), Offset(gx, 0f), Offset(gx, size.height))
                                    gx += step
                                }
                                var gy = step
                                while (gy < size.height) {
                                    drawLine(GlassBorder.copy(alpha = 0.22f), Offset(0f, gy), Offset(size.width, gy))
                                    gy += step
                                }

                                // Obstacles
                                selectedMap.obstacles.forEach { r ->
                                    val tl = Offset(r.left * size.width, r.top * size.height)
                                    val sz = Size((r.right - r.left) * size.width, (r.bottom - r.top) * size.height)
                                    drawRoundRect(ElevatedNavyCard, topLeft = tl, size = sz, cornerRadius = CornerRadius(6.dp.toPx()))
                                    drawRoundRect(ElectricPurple.copy(alpha = 0.6f), topLeft = tl, size = sz, cornerRadius = CornerRadius(6.dp.toPx()), style = Stroke(2.dp.toPx()))
                                }

                                // Player Tank
                                val pc = Offset(pX * size.width, pY * size.height)
                                drawCircle(playerHullColor.copy(alpha = 0.25f), radius = 22.dp.toPx(), center = pc)
                                drawCircle(playerHullColor, radius = 14.dp.toPx(), center = pc)
                                val prad = pAngleDeg * PI.toFloat() / 180f
                                drawLine(
                                    color = PureWhite,
                                    start = pc,
                                    end = Offset(pc.x + cos(prad) * 24.dp.toPx(), pc.y + sin(prad) * 24.dp.toPx()),
                                    strokeWidth = 4.dp.toPx()
                                )

                                // AI Bot Tank
                                val bc = Offset(bX * size.width, bY * size.height)
                                drawCircle(CrimsonAlert.copy(alpha = 0.25f), radius = 22.dp.toPx(), center = bc)
                                drawCircle(CrimsonAlert, radius = 14.dp.toPx(), center = bc)
                                val brad = atan2(pY - bY, pX - bX)
                                drawLine(
                                    color = AmberGold,
                                    start = bc,
                                    end = Offset(bc.x + cos(brad) * 24.dp.toPx(), bc.y + sin(brad) * 24.dp.toPx()),
                                    strokeWidth = 4.dp.toPx()
                                )

                                // Projectiles
                                projectiles.forEach { p ->
                                    drawCircle(p.color, radius = 5.dp.toPx(), center = Offset(p.x * size.width, p.y * size.height))
                                }
                            }
                        }

                        // Tank Movement, Aim Slider & Fire Controls
                        GlassCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                // D-Pad
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    IconButton(
                                        onClick = { movePlayer(0f, -1f) },
                                        modifier = Modifier.size(48.dp)
                                    ) { Icon(Icons.Default.KeyboardArrowUp, contentDescription = "Move Up", tint = PureWhite) }
                                    Row {
                                        IconButton(
                                            onClick = { movePlayer(-1f, 0f) },
                                            modifier = Modifier.size(48.dp)
                                        ) { Icon(Icons.Default.KeyboardArrowLeft, contentDescription = "Move Left", tint = PureWhite) }
                                        IconButton(
                                            onClick = { movePlayer(1f, 0f) },
                                            modifier = Modifier.size(48.dp)
                                        ) { Icon(Icons.Default.KeyboardArrowRight, contentDescription = "Move Right", tint = PureWhite) }
                                    }
                                    IconButton(
                                        onClick = { movePlayer(0f, 1f) },
                                        modifier = Modifier.size(48.dp)
                                    ) { Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Move Down", tint = PureWhite) }
                                }

                                Column(
                                    modifier = Modifier.weight(1f).padding(start = 12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text("${s.reloadLabel}: ${if (reloadCooldownMs == 0) "READY" else "${reloadCooldownMs}ms"}", style = MaterialTheme.typography.labelMedium, color = ElectricCyan)
                                    Slider(
                                        value = pAngleDeg,
                                        onValueChange = { pAngleDeg = it },
                                        valueRange = -90f..90f
                                    )
                                    NeonGradientButton(
                                        text = s.fireWeapon,
                                        icon = Icons.Default.GpsFixed,
                                        enabled = reloadCooldownMs == 0,
                                        onClick = { firePlayer() },
                                        modifier = Modifier.fillMaxWidth(),
                                        testTag = "tank_fire_button"
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun TankUpgradeShopContent(
    upgrades: List<UpgradeItem>,
    playerLevel: Int,
    availablePoints: Int,
    language: AppLanguage,
    onPurchaseOrEquip: (String) -> Unit
) {
    val s = LocalStrings.current
    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("tank_armory_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            GlassCard(accentColor = ElectricCyan) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("${s.upgradeShop} • ${s.pointsLabel}: $availablePoints", style = MaterialTheme.typography.titleMedium, color = PureWhite)
                    StatusBadge("${s.levelLabel} $playerLevel", ElectricBlue)
                }
            }
        }
        items(upgrades, key = { it.id }) { item ->
            val meetsLevel = playerLevel >= item.requiredLevel
            val canBuy = !item.owned && item.available && meetsLevel && availablePoints >= item.pricePoints
            GlassCard(accentColor = if (item.equipped) EmeraldWin else if (item.owned) ElectricBlue else GlassBorder) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(if (language == AppLanguage.AR) item.nameAr else item.nameEn, style = MaterialTheme.typography.titleMedium, color = PureWhite)
                            StatusBadge(item.category, ElectricPurpleGlow)
                        }
                        Text(if (language == AppLanguage.AR) item.descAr else item.descEn, style = MaterialTheme.typography.bodySmall, color = SoftSilver)
                        Text(
                            text = "${if (language == AppLanguage.AR) item.statLabelAr else item.statLabelEn}: +${item.statBonus} • ${s.levelLabel} ${item.requiredLevel}+ • ${item.currentLevel}/${item.maxLevel}",
                            style = MaterialTheme.typography.labelSmall,
                            color = ElectricCyan
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Button(
                        onClick = { onPurchaseOrEquip(item.id) },
                        enabled = if (item.owned) true else canBuy,
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("upgrade_btn_${item.id}"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = when {
                                item.equipped -> EmeraldWin
                                item.owned -> ElectricBlue
                                else -> ElectricPurple
                            }
                        )
                    ) {
                        Text(
                            when {
                                item.equipped -> s.equipped
                                item.owned -> s.equip
                                !meetsLevel -> "LVL ${item.requiredLevel}"
                                else -> "${item.pricePoints} ${s.pointsLabel}"
                            }
                        )
                    }
                }
            }
        }
    }
}
