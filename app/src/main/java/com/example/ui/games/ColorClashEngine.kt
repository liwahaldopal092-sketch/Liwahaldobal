package com.example.ui.games

import androidx.compose.ui.graphics.Color
import com.example.domain.model.*
import com.example.ui.games3d.Gl3dPrimitive
import com.example.ui.games3d.Gl3dSceneSnapshot
import com.example.ui.games3d.GlMeshShape
import com.example.ui.theme.*
import kotlin.math.abs
import kotlin.math.hypot

const val CC_COLS = 14
const val CC_ROWS = 7

enum class ColorClashWeaponKind(
    val id: String,
    val titleAr: String,
    val titleEn: String,
    val energyCost: Int,
    val cooldownMs: Int,
    val paintRadius: Int,
    val baseDamage: Int,
    val isLaser: Boolean = false,
    val isBarrier: Boolean = false,
    val accentColor: Color
) {
    PAINT_CANNON("paint_cannon", "مدفع الصبغ", "Paint Cannon", 2, 1600, 1, 18, accentColor = ElectricBlue),
    TWIN_BLASTER("twin_blaster", "رشاش مزدوج", "Twin Blaster", 3, 2200, 1, 24, accentColor = ElectricCyan),
    SHIELD_BARRIER("shield_barrier", "حاجز الطاقة", "Flux Barrier", 3, 4500, 1, 0, isBarrier = true, accentColor = EmeraldWin),
    PHOTON_LASER("photon_laser", "شعاع الليزر", "Photon Laser", 5, 5500, 0, 34, isLaser = true, accentColor = ElectricPurpleGlow),
    SIEGE_MORTAR("siege_mortar", "هاون الحصار", "Siege Mortar", 6, 6500, 2, 42, accentColor = AmberGold),
    OVERDRIVE_SURGE("overdrive_surge", "انفجار السيطرة", "Surge Wave", 8, 8500, 3, 55, accentColor = CrimsonAlert)
}

data class ClashProjectile(
    val id: String,
    val x: Float,      // 0..CC_COLS-1 grid space
    val row: Float,    // 0..CC_ROWS-1
    val vx: Float,
    val isBluePlayer: Boolean,
    val kind: ColorClashWeaponKind,
    val damage: Int,
    val paintRadius: Int
)

data class ClashBarrier(
    val col: Int,
    val row: Int,
    val isBluePlayer: Boolean,
    val hp: Int,
    val lifeMs: Int
)

data class ColorClashWorldState(
    val owners: List<Int>, // size = CC_COLS * CC_ROWS; +1 = BLUE (Player), -1 = RED (Bot)
    val playerBaseHp: Int = 240,
    val playerBaseMaxHp: Int = 240,
    val enemyBaseHp: Int = 240,
    val enemyBaseMaxHp: Int = 240,
    val playerEnergy: Float = 5f,
    val enemyEnergy: Float = 4f,
    val cooldownsMs: Map<String, Int> = emptyMap(),
    val selectedLane: Int = 3, // 0..CC_ROWS-1
    val projectiles: List<ClashProjectile> = emptyList(),
    val barriers: List<ClashBarrier> = emptyList(),
    val laserFlashMs: Int = 0,
    val laserLane: Int = 3,
    val laserIsBlue: Boolean = true,
    val timerSec: Int = 75,
    val subSecAccum: Float = 0f,
    val turretAccumMs: Int = 0,
    val botAiAccumMs: Int = 0,
    val weaponUpgradeLevel: Int = 1,
    val turretUpgradeLevel: Int = 1,
    val matchEnded: Boolean = false
) {
    val blueTileCount: Int get() = owners.count { it > 0 }
    val redTileCount: Int get() = owners.count { it < 0 }
    val bluePercent: Int get() = (blueTileCount * 100) / owners.size.coerceAtLeast(1)
    val redPercent: Int get() = 100 - bluePercent
}

object ColorClashEngine {

    fun createInitialWorld(
        upgrades: List<UpgradeItem>,
        difficulty: BotDifficulty,
        equalMode: Boolean,
        stats: ColorClashEffectiveStats = com.example.domain.model.NextGenLoadoutResolver.resolveColorClashStats(upgrades, equalMode)
    ): ColorClashWorldState {
        val weaponLv = stats.weaponUpgradeLevel
        val turretLv = stats.turretUpgradeLevel
        val pBaseMax = stats.baseMaxHp
        val eBaseMax = if (equalMode) 220 else (200 + difficulty.ordinal * 40)
        val grid = MutableList(CC_COLS * CC_ROWS) { idx ->
            val col = idx % CC_COLS
            if (col < CC_COLS / 2) 1 else -1
        }
        return ColorClashWorldState(
            owners = grid,
            playerBaseHp = pBaseMax,
            playerBaseMaxHp = pBaseMax,
            enemyBaseHp = eBaseMax,
            enemyBaseMaxHp = eBaseMax,
            weaponUpgradeLevel = weaponLv,
            turretUpgradeLevel = turretLv
        )
    }

    fun fireWeaponCard(
        world: ColorClashWorldState,
        kind: ColorClashWeaponKind,
        laneRow: Int = world.selectedLane,
        stats: ColorClashEffectiveStats? = null
    ): ColorClashWorldState {
        if (world.matchEnded) return world
        val cd = world.cooldownsMs[kind.id] ?: 0
        if (cd > 0 || world.playerEnergy < kind.energyCost) return world

        val row = laneRow.coerceIn(0, CC_ROWS - 1)
        val dmgBoost = stats?.damageMultiplier ?: (1f + (world.weaponUpgradeLevel - 1) * 0.14f)
        val cdMult = stats?.cooldownMultiplier ?: 1f
        val effectiveCd = (kind.cooldownMs * cdMult).toInt().coerceAtLeast(450)
        val newEnergy = (world.playerEnergy - kind.energyCost).coerceAtLeast(0f)
        val nextCds = world.cooldownsMs.toMutableMap().apply { put(kind.id, effectiveCd) }
        val mutableOwners = world.owners.toMutableList()

        if (kind.isBarrier) {
            val frontCol = ((0 until CC_COLS).lastOrNull { c -> mutableOwners[row * CC_COLS + c] > 0 } ?: 4).coerceAtMost(CC_COLS - 3)
            paintRadius(mutableOwners, frontCol, row, 1, 1)
            val barrierHp = 90 + world.turretUpgradeLevel * 20 + (if (stats?.hasShieldBoost == true) 35 else 0)
            val newBarriers = world.barriers + ClashBarrier(frontCol, row, true, barrierHp, 9000)
            return world.copy(owners = mutableOwners, playerEnergy = newEnergy, cooldownsMs = nextCds, barriers = newBarriers)
        }

        if (kind.isLaser) {
            for (c in 0 until CC_COLS) {
                mutableOwners[row * CC_COLS + c] = 1
            }
            val dmg = (kind.baseDamage * dmgBoost).toInt()
            val nextEnemyHp = (world.enemyBaseHp - dmg).coerceAtLeast(0)
            return world.copy(
                owners = mutableOwners,
                playerEnergy = newEnergy,
                cooldownsMs = nextCds,
                enemyBaseHp = nextEnemyHp,
                laserFlashMs = 450,
                laserLane = row,
                laserIsBlue = true,
                matchEnded = nextEnemyHp <= 0
            )
        }

        val speedFactor = stats?.weaponArchetype?.projectileSpeedFactor ?: 1f
        val projCount = if (kind == ColorClashWeaponKind.TWIN_BLASTER || (stats?.weaponArchetype?.burstCount ?: 1) > 1) 2 else 1
        val spawned = (0 until projCount).map { idx ->
            ClashProjectile(
                id = "cc_${System.nanoTime()}_$idx",
                x = 1.2f + idx * 0.45f,
                row = row.toFloat(),
                vx = (if (kind == ColorClashWeaponKind.TWIN_BLASTER) 9.5f else 7.2f) * speedFactor,
                isBluePlayer = true,
                kind = kind,
                damage = ((kind.baseDamage * dmgBoost) / (if (projCount > 1) 1.35f else 1f)).toInt().coerceAtLeast(8),
                paintRadius = kind.paintRadius
            )
        }
        return world.copy(
            playerEnergy = newEnergy,
            cooldownsMs = nextCds,
            projectiles = world.projectiles + spawned
        )
    }

    fun stepWorld(
        world: ColorClashWorldState,
        dtSec: Float,
        difficulty: BotDifficulty,
        stats: ColorClashEffectiveStats? = null
    ): ColorClashWorldState {
        if (world.matchEnded) return world

        val dtMs = (dtSec * 1000f).toInt()
        var subAcc = world.subSecAccum + dtSec
        var timer = world.timerSec
        while (subAcc >= 1f) {
            subAcc -= 1f
            timer = (timer - 1).coerceAtLeast(0)
        }

        val owners = world.owners.toMutableList()
        var pHp = world.playerBaseHp
        var eHp = world.enemyBaseHp
        val regenRate = stats?.energyRegenPerSec ?: 1.45f
        val pEnergy = (world.playerEnergy + dtSec * regenRate).coerceAtMost(10f)
        var eEnergy = (world.enemyEnergy + dtSec * (1.05f + difficulty.ordinal * 0.25f)).coerceAtMost(10f)

        val nextCds = world.cooldownsMs.mapValues { (_, v) -> (v - dtMs).coerceAtLeast(0) }
        val activeBarriers = world.barriers.mapNotNull { b ->
            val left = b.lifeMs - dtMs
            if (left > 0 && b.hp > 0) b.copy(lifeMs = left) else null
        }.toMutableList()

        val nextProjectiles = mutableListOf<ClashProjectile>()
        for (p in world.projectiles) {
            val nx = p.x + p.vx * dtSec
            val col = nx.toInt().coerceIn(0, CC_COLS - 1)
            val row = p.row.toInt().coerceIn(0, CC_ROWS - 1)

            val hitBarrierIdx = activeBarriers.indexOfFirst { it.isBluePlayer != p.isBluePlayer && abs(it.col - col) <= 0 && abs(it.row - row) <= 1 }
            if (hitBarrierIdx >= 0) {
                val b = activeBarriers[hitBarrierIdx]
                activeBarriers[hitBarrierIdx] = b.copy(hp = b.hp - p.damage)
                continue
            }

            val teamVal = if (p.isBluePlayer) 1 else -1
            if (nx >= 1f && nx <= CC_COLS - 2f) {
                if (owners[row * CC_COLS + col] != teamVal) {
                    paintRadius(owners, col, row, p.paintRadius, teamVal)
                    if (p.kind == ColorClashWeaponKind.SIEGE_MORTAR || p.kind == ColorClashWeaponKind.OVERDRIVE_SURGE) {
                        continue
                    }
                }
            }

            if (p.isBluePlayer && nx >= CC_COLS - 0.8f) {
                paintRadius(owners, CC_COLS - 2, row, p.paintRadius, 1)
                eHp = (eHp - p.damage).coerceAtLeast(0)
            } else if (!p.isBluePlayer && nx <= 0.8f) {
                paintRadius(owners, 1, row, p.paintRadius, -1)
                pHp = (pHp - p.damage).coerceAtLeast(0)
            } else if (nx in -0.5f..(CC_COLS + 0.5f)) {
                nextProjectiles += p.copy(x = nx)
            }
        }

        // Defensive turret auto-fire every 2.2s
        var turretAcc = world.turretAccumMs + dtMs
        if (turretAcc >= 2200) {
            turretAcc = 0
            val pTurretDmg = stats?.turretDamage ?: (10 + world.turretUpgradeLevel * 3)
            nextProjectiles += ClashProjectile("bt_${System.nanoTime()}", 1.5f, 1f, 6.4f, true, ColorClashWeaponKind.PAINT_CANNON, pTurretDmg, 0)
            nextProjectiles += ClashProjectile("rt_${System.nanoTime()}", CC_COLS - 2.5f, 5f, -6.4f, false, ColorClashWeaponKind.PAINT_CANNON, 10 + difficulty.ordinal * 3, 0)
        }

        // AI Bot wave deployment
        var botAcc = world.botAiAccumMs + dtMs
        val botCadence = when (difficulty) {
            BotDifficulty.BEGINNER -> 2600
            BotDifficulty.INTERMEDIATE -> 1950
            BotDifficulty.ADVANCED -> 1450
            BotDifficulty.EXPERT -> 1050
        }
        if (botAcc >= botCadence && eEnergy >= 2f) {
            botAcc = 0
            val lane = ((timer + activeBarriers.size) % CC_ROWS)
            val botWeapon = when {
                eEnergy >= 6f -> ColorClashWeaponKind.SIEGE_MORTAR
                eEnergy >= 3f -> ColorClashWeaponKind.TWIN_BLASTER
                else -> ColorClashWeaponKind.PAINT_CANNON
            }
            eEnergy -= botWeapon.energyCost
            nextProjectiles += ClashProjectile(
                id = "bot_cc_${System.nanoTime()}",
                x = CC_COLS - 1.6f,
                row = lane.toFloat(),
                vx = -6.8f,
                isBluePlayer = false,
                kind = botWeapon,
                damage = botWeapon.baseDamage,
                paintRadius = botWeapon.paintRadius
            )
        }

        val ended = pHp <= 0 || eHp <= 0 || timer <= 0
        return world.copy(
            owners = owners,
            playerBaseHp = pHp,
            enemyBaseHp = eHp,
            playerEnergy = pEnergy,
            enemyEnergy = eEnergy,
            cooldownsMs = nextCds,
            projectiles = nextProjectiles,
            barriers = activeBarriers.filter { it.hp > 0 },
            laserFlashMs = (world.laserFlashMs - dtMs).coerceAtLeast(0),
            timerSec = timer,
            subSecAccum = subAcc,
            turretAccumMs = turretAcc,
            botAiAccumMs = botAcc,
            matchEnded = ended
        )
    }

    private fun paintRadius(owners: MutableList<Int>, centerCol: Int, centerRow: Int, radius: Int, teamVal: Int) {
        for (r in (centerRow - radius)..(centerRow + radius)) {
            if (r !in 0 until CC_ROWS) continue
            for (c in (centerCol - radius)..(centerCol + radius)) {
                if (c !in 0 until CC_COLS) continue
                if (hypot((c - centerCol).toFloat(), (r - centerRow).toFloat()) <= radius + 0.45f) {
                    owners[r * CC_COLS + c] = teamVal
                }
            }
        }
    }

    fun mapTo3dScene(
        world: ColorClashWorldState,
        quality: GraphicsQuality,
        portraitMode: Boolean = false
    ): Gl3dSceneSnapshot {
        val prims = ArrayList<Gl3dPrimitive>(CC_COLS * CC_ROWS + 30)

        if (portraitMode) {
            // Vertical orientation: Blue base at bottom (+Z), Red base at top (-Z), Lanes horizontal (-X..+X)
            val boardW = 12.6f
            val boardD = 22.4f
            val cellX = boardW / CC_ROWS
            val cellZ = boardD / CC_COLS
            fun pX(row: Float) = (row + 0.5f) * cellX - boardW / 2f
            fun pZ(col: Float) = boardD / 2f - (col + 0.5f) * cellZ

            for (r in 0 until CC_ROWS) {
                for (c in 0 until CC_COLS) {
                    val isBlue = world.owners[r * CC_COLS + c] > 0
                    val isSelLane = r == world.selectedLane
                    prims += Gl3dPrimitive(
                        shape = GlMeshShape.CUBE,
                        x = pX(r.toFloat()),
                        y = if (isBlue) 0.14f else 0.10f,
                        z = pZ(c.toFloat()),
                        sx = cellX * 0.92f,
                        sy = if (isBlue) 0.24f else 0.18f,
                        sz = cellZ * 0.92f,
                        colorArgb = if (isBlue) 0xFF2563EB else 0xFFDC2626,
                        emissiveBoost = if (isSelLane) 0.26f else 0.05f,
                        castShadow = false
                    )
                }
            }

            val blueBaseZ = boardD / 2f - 1.0f
            val redBaseZ = -boardD / 2f + 1.0f
            prims += Gl3dPrimitive(GlMeshShape.CUBE, 0f, 1.3f, blueBaseZ, 3.2f, 2.4f, 1.9f, colorArgb = 0xFF1D4ED8, emissiveBoost = 0.22f)
            prims += Gl3dPrimitive(GlMeshShape.SPHERE, 0f, 2.8f, blueBaseZ, 1.2f, 1.2f, 1.2f, colorArgb = 0xFF22D3EE, emissiveBoost = 0.65f)
            prims += Gl3dPrimitive(GlMeshShape.CUBE, 0f, 1.3f, redBaseZ, 3.2f, 2.4f, 1.9f, colorArgb = 0xFFB91C1C, emissiveBoost = 0.22f)
            prims += Gl3dPrimitive(GlMeshShape.SPHERE, 0f, 2.8f, redBaseZ, 1.2f, 1.2f, 1.2f, colorArgb = 0xFFF59E0B, emissiveBoost = 0.65f)

            listOf(1f, 5f).forEach { r ->
                prims += Gl3dPrimitive(GlMeshShape.CYLINDER, pX(r), 0.9f, pZ(1.3f), 1.0f, 1.5f, 1.0f, colorArgb = 0xFF35A9FF, emissiveBoost = 0.28f)
                prims += Gl3dPrimitive(GlMeshShape.CYLINDER, pX(r), 0.9f, pZ(CC_COLS - 2.3f), 1.0f, 1.5f, 1.0f, colorArgb = 0xFFEF4444, emissiveBoost = 0.28f)
            }

            world.barriers.forEach { b ->
                prims += Gl3dPrimitive(GlMeshShape.CUBE, pX(b.row.toFloat()), 0.95f, pZ(b.col.toFloat()), cellX * 1.4f, 1.6f, 0.35f, colorArgb = if (b.isBluePlayer) 0xFF22C55E else 0xFFF59E0B, emissiveBoost = 0.45f)
            }

            world.projectiles.forEach { p ->
                prims += Gl3dPrimitive(
                    shape = GlMeshShape.SPHERE,
                    x = pX(p.row), y = 1.15f, z = pZ(p.x),
                    sx = 0.58f, sy = 0.58f, sz = 0.58f,
                    colorArgb = if (p.isBluePlayer) 0xFF38BDF8 else 0xFFF97316,
                    emissiveBoost = 0.85f
                )
            }

            if (world.laserFlashMs > 0) {
                prims += Gl3dPrimitive(
                    shape = GlMeshShape.CUBE,
                    x = pX(world.laserLane.toFloat()), y = 1.2f, z = 0f,
                    sx = 0.48f, sy = 0.28f, sz = boardD - 1.5f,
                    colorArgb = if (world.laserIsBlue) 0xFF22D3EE else 0xFFEF4444,
                    emissiveBoost = 1.0f,
                    castShadow = false
                )
            }

            return Gl3dSceneSnapshot(
                camX = 0f, camY = 20.5f, camZ = 16.5f,
                targetX = 0f, targetY = 0.5f, targetZ = 0f,
                fovDeg = 46f,
                bgColorArgb = 0xFF0B1020,
                floorColorArgb = 0xFF141B2D,
                floorAccentArgb = 0xFF35A9FF,
                floorWidth = boardW,
                floorDepth = boardD,
                quality = quality,
                primitives = prims
            )
        }

        val boardW = 24f
        val boardD = 12f
        val cellW = boardW / CC_COLS
        val cellD = boardD / CC_ROWS
        fun toX(col: Float) = (col + 0.5f) * cellW - boardW / 2f
        fun toZ(row: Float) = (row + 0.5f) * cellD - boardD / 2f

        for (r in 0 until CC_ROWS) {
            for (c in 0 until CC_COLS) {
                val isBlue = world.owners[r * CC_COLS + c] > 0
                val isSelLane = r == world.selectedLane
                prims += Gl3dPrimitive(
                    shape = GlMeshShape.CUBE,
                    x = toX(c.toFloat()),
                    y = if (isBlue) 0.14f else 0.10f,
                    z = toZ(r.toFloat()),
                    sx = cellW * 0.92f,
                    sy = if (isBlue) 0.24f else 0.18f,
                    sz = cellD * 0.92f,
                    colorArgb = if (isBlue) 0xFF2563EB else 0xFFDC2626,
                    emissiveBoost = if (isSelLane) 0.22f else 0.05f,
                    castShadow = false
                )
            }
        }

        val blueBaseX = -boardW / 2f + 1.1f
        val redBaseX = boardW / 2f - 1.1f
        prims += Gl3dPrimitive(GlMeshShape.CUBE, blueBaseX, 1.3f, 0f, 1.9f, 2.4f, 3.2f, colorArgb = 0xFF1D4ED8, emissiveBoost = 0.2f)
        prims += Gl3dPrimitive(GlMeshShape.SPHERE, blueBaseX, 2.8f, 0f, 1.2f, 1.2f, 1.2f, colorArgb = 0xFF22D3EE, emissiveBoost = 0.6f)
        prims += Gl3dPrimitive(GlMeshShape.CUBE, redBaseX, 1.3f, 0f, 1.9f, 2.4f, 3.2f, colorArgb = 0xFFB91C1C, emissiveBoost = 0.2f)
        prims += Gl3dPrimitive(GlMeshShape.SPHERE, redBaseX, 2.8f, 0f, 1.2f, 1.2f, 1.2f, colorArgb = 0xFFF59E0B, emissiveBoost = 0.6f)

        listOf(1f, 5f).forEach { r ->
            prims += Gl3dPrimitive(GlMeshShape.CYLINDER, toX(1.3f), 0.9f, toZ(r), 1.0f, 1.5f, 1.0f, colorArgb = 0xFF35A9FF, emissiveBoost = 0.25f)
            prims += Gl3dPrimitive(GlMeshShape.CYLINDER, toX(CC_COLS - 2.3f), 0.9f, toZ(r), 1.0f, 1.5f, 1.0f, colorArgb = 0xFFEF4444, emissiveBoost = 0.25f)
        }

        world.barriers.forEach { b ->
            prims += Gl3dPrimitive(GlMeshShape.CUBE, toX(b.col.toFloat()), 0.95f, toZ(b.row.toFloat()), 0.35f, 1.6f, cellD * 1.4f, colorArgb = if (b.isBluePlayer) 0xFF22C55E else 0xFFF59E0B, emissiveBoost = 0.45f)
        }

        world.projectiles.forEach { p ->
            prims += Gl3dPrimitive(
                shape = GlMeshShape.SPHERE,
                x = toX(p.x), y = 1.15f, z = toZ(p.row),
                sx = 0.55f, sy = 0.55f, sz = 0.55f,
                colorArgb = if (p.isBluePlayer) 0xFF38BDF8 else 0xFFF97316,
                emissiveBoost = 0.8f
            )
        }

        if (world.laserFlashMs > 0) {
            prims += Gl3dPrimitive(
                shape = GlMeshShape.CUBE,
                x = 0f, y = 1.2f, z = toZ(world.laserLane.toFloat()),
                sx = boardW - 1.5f, sy = 0.28f, sz = 0.45f,
                colorArgb = if (world.laserIsBlue) 0xFF22D3EE else 0xFFEF4444,
                emissiveBoost = 1.0f,
                castShadow = false
            )
        }

        return Gl3dSceneSnapshot(
            camX = 0f, camY = 15.5f, camZ = 14.2f,
            targetX = 0f, targetY = 0.6f, targetZ = 0f,
            fovDeg = 46f,
            bgColorArgb = 0xFF0B1020,
            floorColorArgb = 0xFF141B2D,
            floorAccentArgb = 0xFF35A9FF,
            floorWidth = boardW,
            floorDepth = boardD,
            quality = quality,
            primitives = prims
        )
    }
}
