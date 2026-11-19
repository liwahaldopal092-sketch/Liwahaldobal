package com.example.ui.games

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import com.example.domain.model.*
import com.example.ui.theme.*
import kotlin.math.*
import kotlin.random.Random

const val TANK_WORLD_W = 1600f
const val TANK_WORLD_H = 960f

enum class TankEnvironment(
    val titleAr: String,
    val titleEn: String,
    val groundTop: Color,
    val groundBottom: Color,
    val gridColor: Color,
    val obstacleFill: Color,
    val obstacleEdge: Color,
    val dustColor: Color,
    val obstacles: List<Rect>
) {
    CYBER_FOUNDRY(
        "مصنع السايبر", "Cyber Foundry",
        Color(0xFF0E1526), Color(0xFF080C17), Color(0xFF1D4ED8),
        Color(0xFF1E293B), Color(0xFF38BDF8), Color(0xFF64748B),
        listOf(
            Rect(360f, 240f, 490f, 440f),
            Rect(360f, 540f, 490f, 720f),
            Rect(750f, 380f, 860f, 580f),
            Rect(1110f, 240f, 1240f, 440f),
            Rect(1110f, 540f, 1240f, 720f)
        )
    ),
    DESERT_CANYON(
        "وادي الصحراء", "Desert Canyon",
        Color(0xFF2B2118), Color(0xFF1A130D), Color(0xFFD97706),
        Color(0xFF57402D), Color(0xFFF59E0B), Color(0xFFD6B27A),
        listOf(
            Rect(420f, 170f, 580f, 320f),
            Rect(420f, 640f, 580f, 790f),
            Rect(760f, 410f, 860f, 550f),
            Rect(1020f, 170f, 1180f, 320f),
            Rect(1020f, 640f, 1180f, 790f)
        )
    ),
    ARCTIC_OUTPOST(
        "القاعدة القطبية", "Arctic Outpost",
        Color(0xFF132436), Color(0xFF0B1622), Color(0xFF38BDF8),
        Color(0xFF334155), Color(0xFFBAE6FD), Color(0xFFCBD5E1),
        listOf(
            Rect(350f, 360f, 470f, 600f),
            Rect(720f, 190f, 880f, 310f),
            Rect(720f, 650f, 880f, 770f),
            Rect(1130f, 360f, 1250f, 600f)
        )
    )
}

enum class TankRoundAmmo(
    val titleAr: String,
    val titleEn: String,
    val bonusDamage: Int,
    val speed: Float,
    val color: Color,
    val isEmp: Boolean = false
) {
    STANDARD("قذيفة خفيفة", "AP Shell", 0, 680f, ElectricCyan),
    PLASMA_HE("بلازما ثقيلة", "Plasma HE", 8, 600f, ElectricPurpleGlow),
    EMP_PULSE("صدمة EMP", "EMP Shock", -2, 740f, AmberGold, isEmp = true)
}

data class TankActor(
    val x: Float,
    val y: Float,
    val hullAngleDeg: Float,
    val turretAngleDeg: Float,
    val targetTurretAngleDeg: Float,
    val hp: Int,
    val maxHp: Int,
    val armor: Int,
    val maxArmor: Int,
    val reloadMs: Int = 0,
    val specialCooldownMs: Int = 0,
    val recoilPx: Float = 0f,
    val treadOffset: Float = 0f,
    val empStunMs: Int = 0,
    val hitFlashMs: Int = 0
)

data class TankShell(
    val x: Float,
    val y: Float,
    val vx: Float,
    val vy: Float,
    val fromPlayer: Boolean,
    val damage: Int,
    val color: Color,
    val isEmp: Boolean,
    val trail: List<Offset> = emptyList()
)

data class TankWorldState(
    val player: TankActor,
    val enemy: TankActor,
    val shells: List<TankShell> = emptyList(),
    val camX: Float = 260f,
    val camY: Float = TANK_WORLD_H / 2f,
    val timerSec: Int = 90,
    val subSecAccum: Float = 0f,
    val botDirY: Float = 1f,
    val botFireAccumMs: Int = 0,
    val lastValidatedHitTimeMs: Long = 0L,
    val telemetry: CompetitiveFairnessTelemetry = CompetitiveFairnessTelemetry()
)

object TankBattlePhysics {

    fun normalizeAngleDeg(deg: Float): Float {
        var d = deg % 360f
        if (d > 180f) d -= 360f
        if (d < -180f) d += 360f
        return d
    }

    fun rotateTowards(currentDeg: Float, targetDeg: Float, maxDeltaDeg: Float): Float {
        val diff = normalizeAngleDeg(targetDeg - currentDeg)
        return if (abs(diff) <= maxDeltaDeg) targetDeg else normalizeAngleDeg(currentDeg + diff.sign * maxDeltaDeg)
    }

    fun createInitialWorld(playerStats: TankEffectiveStats, botDifficulty: BotDifficulty, equalMode: Boolean): TankWorldState {
        val botHp = when {
            equalMode -> playerStats.maxHp
            botDifficulty == BotDifficulty.EXPERT -> 150
            botDifficulty == BotDifficulty.ADVANCED -> 135
            botDifficulty == BotDifficulty.INTERMEDIATE -> 120
            else -> 105
        }
        val botArmor = if (equalMode) playerStats.maxArmor else 48
        return TankWorldState(
            player = TankActor(
                x = 220f, y = TANK_WORLD_H * 0.5f,
                hullAngleDeg = 0f, turretAngleDeg = 0f, targetTurretAngleDeg = 0f,
                hp = playerStats.maxHp, maxHp = playerStats.maxHp,
                armor = playerStats.maxArmor, maxArmor = playerStats.maxArmor
            ),
            enemy = TankActor(
                x = TANK_WORLD_W - 220f, y = TANK_WORLD_H * 0.5f,
                hullAngleDeg = 180f, turretAngleDeg = 180f, targetTurretAngleDeg = 180f,
                hp = botHp, maxHp = botHp, armor = botArmor, maxArmor = botArmor
            ),
            camX = 220f,
            camY = TANK_WORLD_H * 0.5f,
            telemetry = CompetitiveFairnessTelemetry(pingMs = 24, equalEquipmentActive = equalMode)
        )
    }

    fun isColliding(x: Float, y: Float, radius: Float, env: TankEnvironment): Boolean {
        if (x < radius || x > TANK_WORLD_W - radius || y < radius || y > TANK_WORLD_H - radius) return true
        return env.obstacles.any { r ->
            x in (r.left - radius)..(r.right + radius) && y in (r.top - radius)..(r.bottom + radius)
        }
    }

    fun stepWorld(
        world: TankWorldState,
        dtSec: Float,
        moveInput: Offset,
        aimTargetDeg: Float,
        stats: TankEffectiveStats,
        env: TankEnvironment,
        playStyle: PlayStyle,
        botDifficulty: BotDifficulty,
        quality: GraphicsQuality,
        fx: FxWorldState,
        nowMs: Long
    ): TankWorldState {
        val dtMs = (dtSec * 1000f).toInt().coerceAtLeast(1)
        var p = world.player.copy(
            reloadMs = (world.player.reloadMs - dtMs).coerceAtLeast(0),
            specialCooldownMs = (world.player.specialCooldownMs - dtMs).coerceAtLeast(0),
            recoilPx = (world.player.recoilPx - dtSec * 38f).coerceAtLeast(0f),
            empStunMs = (world.player.empStunMs - dtMs).coerceAtLeast(0),
            hitFlashMs = (world.player.hitFlashMs - dtMs).coerceAtLeast(0),
            targetTurretAngleDeg = aimTargetDeg
        )

        // Independent 360 turret rotation toward target angle
        p = p.copy(
            turretAngleDeg = rotateTowards(
                p.turretAngleDeg,
                p.targetTurretAngleDeg,
                stats.turretRotationDegPerSec * dtSec
            )
        )

        // Hull movement + smooth directional steering
        val mag = hypot(moveInput.x, moveInput.y)
        if (mag > 0.08f && p.empStunMs <= 0) {
            val desiredHullDeg = atan2(moveInput.y, moveInput.x) * 180f / PI.toFloat()
            val newHull = rotateTowards(p.hullAngleDeg, desiredHullDeg, 260f * stats.mobilityMultiplier * dtSec)
            val spdPx = 225f * stats.moveSpeed * mag.coerceAtMost(1f)
            val stepX = moveInput.x.coerceIn(-1f, 1f) * spdPx * dtSec
            val stepY = moveInput.y.coerceIn(-1f, 1f) * spdPx * dtSec
            val nx = if (!isColliding(p.x + stepX, p.y, 34f, env)) p.x + stepX else p.x
            val ny = if (!isColliding(nx, p.y + stepY, 34f, env)) p.y + stepY else p.y
            p = p.copy(
                x = nx, y = ny,
                hullAngleDeg = newHull,
                treadOffset = (p.treadOffset + spdPx * dtSec * 0.25f) % 16f
            )
            if (Random.nextFloat() < 0.35f) {
                fx.spawnDust(nx, ny, env.dustColor, quality)
            }
        }

        // Enemy AI
        var e = world.enemy.copy(
            reloadMs = (world.enemy.reloadMs - dtMs).coerceAtLeast(0),
            recoilPx = (world.enemy.recoilPx - dtSec * 38f).coerceAtLeast(0f),
            empStunMs = (world.enemy.empStunMs - dtMs).coerceAtLeast(0),
            hitFlashMs = (world.enemy.hitFlashMs - dtMs).coerceAtLeast(0)
        )
        val aimAtPlayerDeg = atan2(p.y - e.y, p.x - e.x) * 180f / PI.toFloat()
        e = e.copy(
            targetTurretAngleDeg = aimAtPlayerDeg,
            turretAngleDeg = rotateTowards(e.turretAngleDeg, aimAtPlayerDeg, 165f * dtSec)
        )

        var botDirY = world.botDirY
        var botFireAccum = world.botFireAccumMs
        val shellsOut = world.shells.toMutableList()
        if (playStyle == PlayStyle.REAL_TIME && e.empStunMs <= 0) {
            val botSpd = when (botDifficulty) {
                BotDifficulty.EXPERT -> 175f
                BotDifficulty.ADVANCED -> 150f
                BotDifficulty.INTERMEDIATE -> 125f
                BotDifficulty.BEGINNER -> 100f
            }
            val candY = e.y + botDirY * botSpd * dtSec
            val nextEy = if (isColliding(e.x, candY, 34f, env)) {
                botDirY = -botDirY
                e.y
            } else candY
            // Slight range maintenance on X
            val distToP = hypot(p.x - e.x, p.y - e.y)
            val desiredDirX = when {
                distToP > 640f -> -1f
                distToP < 310f -> 1f
                else -> 0f
            }
            val candX = e.x + desiredDirX * botSpd * 0.6f * dtSec
            val nextEx = if (!isColliding(candX, nextEy, 34f, env)) candX else e.x
            e = e.copy(
                x = nextEx, y = nextEy,
                hullAngleDeg = rotateTowards(e.hullAngleDeg, if (botDirY > 0) 90f else -90f, 180f * dtSec),
                treadOffset = (e.treadOffset + botSpd * dtSec * 0.2f) % 16f
            )

            botFireAccum += dtMs
            val fireCadence = when (botDifficulty) {
                BotDifficulty.EXPERT -> 1200
                BotDifficulty.ADVANCED -> 1450
                BotDifficulty.INTERMEDIATE -> 1750
                BotDifficulty.BEGINNER -> 2250
            }
            if (botFireAccum >= fireCadence && e.hp > 0) {
                botFireAccum = 0
                val jitter = ((-6..6).random()).toFloat()
                val rad = (e.turretAngleDeg + jitter) * PI.toFloat() / 180f
                val bx = e.x + cos(rad) * 44f
                val by = e.y + sin(rad) * 44f
                shellsOut.add(
                    TankShell(
                        x = bx, y = by,
                        vx = cos(rad) * 580f, vy = sin(rad) * 580f,
                        fromPlayer = false,
                        damage = if (world.telemetry.equalEquipmentActive) 22 else (16 + botDifficulty.ordinal * 3),
                        color = CrimsonAlert,
                        isEmp = false
                    )
                )
                e = e.copy(recoilPx = 10f)
                fx.spawnMuzzleFlash(bx, by, rad, CrimsonAlert, quality)
            }
        }

        // Advance shells & check hits
        var telemetry = world.telemetry
        var lastHitTime = world.lastValidatedHitTimeMs
        val survivingShells = mutableListOf<TankShell>()

        for (sh in shellsOut) {
            val nx = sh.x + sh.vx * dtSec
            val ny = sh.y + sh.vy * dtSec
            if (nx !in 0f..TANK_WORLD_W || ny !in 0f..TANK_WORLD_H) continue
            val hitWall = env.obstacles.any { nx in it.left..it.right && ny in it.top..it.bottom }
            if (hitWall) {
                fx.spawnExplosion(nx, ny, sh.color, AmberGold, scale = 0.72f, quality = quality)
                continue
            }
            if (sh.fromPlayer && hypot(nx - e.x, ny - e.y) < 36f) {
                val valid = NextGenLoadoutResolver.validateHitDelta(sh.damage, maxAllowedSingleHit = 90, nowMs - lastHitTime, minIntervalMs = 20L)
                if (valid) {
                    val absorb = minOf(e.armor, sh.damage / 2)
                    e = e.copy(
                        armor = e.armor - absorb,
                        hp = (e.hp - (sh.damage - absorb)).coerceAtLeast(0),
                        empStunMs = if (sh.isEmp) 1600 else e.empStunMs,
                        hitFlashMs = 160
                    )
                    lastHitTime = nowMs
                    telemetry = telemetry.copy(serverValidatedHits = telemetry.serverValidatedHits + 1)
                    fx.spawnExplosion(nx, ny, sh.color, PureWhite, scale = 1.15f, quality = quality)
                } else {
                    telemetry = telemetry.copy(rejectedAnomalies = telemetry.rejectedAnomalies + 1)
                }
                continue
            }
            if (!sh.fromPlayer && hypot(nx - p.x, ny - p.y) < 36f) {
                val absorb = minOf(p.armor, sh.damage / 2)
                p = p.copy(
                    armor = p.armor - absorb,
                    hp = (p.hp - (sh.damage - absorb)).coerceAtLeast(0),
                    hitFlashMs = 160
                )
                fx.spawnExplosion(nx, ny, CrimsonAlert, AmberGold, scale = 1.0f, quality = quality)
                continue
            }
            val nextTrail = (sh.trail + Offset(sh.x, sh.y)).takeLast(if (quality == GraphicsQuality.LOW) 3 else 7)
            survivingShells.add(sh.copy(x = nx, y = ny, trail = nextTrail))
        }

        // Camera smooth tracking with slight turret lookahead
        val lookRad = p.turretAngleDeg * PI.toFloat() / 180f
        val targetCamX = (p.x + cos(lookRad) * 68f).coerceIn(220f, TANK_WORLD_W - 220f)
        val targetCamY = (p.y + sin(lookRad) * 45f).coerceIn(140f, TANK_WORLD_H - 140f)
        val nextCamX = world.camX + (targetCamX - world.camX) * min(1f, dtSec * 6.5f)
        val nextCamY = world.camY + (targetCamY - world.camY) * min(1f, dtSec * 6.5f)

        var timer = world.timerSec
        var subSec = world.subSecAccum + dtSec
        if (subSec >= 1f) {
            subSec -= 1f
            if (timer > 0) timer--
        }

        return world.copy(
            player = p,
            enemy = e,
            shells = survivingShells,
            camX = nextCamX,
            camY = nextCamY,
            timerSec = timer,
            subSecAccum = subSec,
            botDirY = botDirY,
            botFireAccumMs = botFireAccum,
            lastValidatedHitTimeMs = lastHitTime,
            telemetry = telemetry
        )
    }

    fun firePlayerCannon(
        world: TankWorldState,
        stats: TankEffectiveStats,
        ammo: TankRoundAmmo,
        isSpecialEmp: Boolean,
        playStyle: PlayStyle,
        quality: GraphicsQuality,
        fx: FxWorldState
    ): TankWorldState {
        val p = world.player
        if (!isSpecialEmp && p.reloadMs > 0) return world
        if (isSpecialEmp && p.specialCooldownMs > 0) return world

        val arch = stats.weaponArchetype
        val baseSpread = if (stats.accuracyBonus >= 25) 0f else ((-3..3).random() * (1f - stats.accuracyBonus / 45f))
        val burstCount = if (isSpecialEmp) 1 else arch.burstCount.coerceIn(1, 3)
        val perShotDmg = if (isSpecialEmp) {
            (stats.cannonDamage * 1.45f).toInt() + stats.specialAmmoBonus
        } else {
            (stats.cannonDamage + ammo.bonusDamage + stats.specialAmmoBonus).coerceAtLeast(5)
        }
        val shellColor = when {
            isSpecialEmp -> ElectricCyan
            arch.isBeam -> parseHexColor(stats.secondaryColorHex, ElectricCyan)
            arch == WeaponArchetype.ENERGY_WEAPON -> ElectricPurpleGlow
            else -> ammo.color
        }

        val newShells = world.shells.toMutableList()
        for (idx in 0 until burstCount) {
            val burstSpread = when {
                burstCount == 1 -> 0f
                burstCount == 2 -> if (idx == 0) -2.4f else 2.4f
                else -> (idx - 1) * 3.0f
            }
            val rad = (p.turretAngleDeg + baseSpread + burstSpread) * PI.toFloat() / 180f
            val spd = ammo.speed * arch.projectileSpeedFactor * (1f + idx * 0.08f)
            val mx = p.x + cos(rad) * (46f + idx * 14f)
            val my = p.y + sin(rad) * (46f + idx * 14f)
            newShells.add(
                TankShell(
                    x = mx, y = my,
                    vx = cos(rad) * spd, vy = sin(rad) * spd,
                    fromPlayer = true, damage = perShotDmg, color = shellColor,
                    isEmp = isSpecialEmp || ammo.isEmp
                )
            )
            if (idx == 0) fx.spawnMuzzleFlash(mx, my, rad, shellColor, quality)
        }

        if (playStyle == PlayStyle.TURN_BASED && world.enemy.hp > 0) {
            val bRad = atan2(p.y - world.enemy.y, p.x - world.enemy.x)
            newShells.add(
                TankShell(
                    x = world.enemy.x + cos(bRad) * 44f,
                    y = world.enemy.y + sin(bRad) * 44f,
                    vx = cos(bRad) * 580f,
                    vy = sin(bRad) * 580f,
                    fromPlayer = false,
                    damage = 19,
                    color = CrimsonAlert,
                    isEmp = false
                )
            )
            fx.spawnMuzzleFlash(world.enemy.x + cos(bRad) * 44f, world.enemy.y + sin(bRad) * 44f, bRad, CrimsonAlert, quality)
        }

        return world.copy(
            player = p.copy(
                reloadMs = if (isSpecialEmp) p.reloadMs else stats.reloadMs,
                specialCooldownMs = if (isSpecialEmp) stats.specialReadyMs else p.specialCooldownMs,
                recoilPx = 12f
            ),
            shells = newShells
        )
    }
}

fun DrawScope.drawTankBattleWorld(
    world: TankWorldState,
    stats: TankEffectiveStats,
    env: TankEnvironment,
    quality: GraphicsQuality,
    fx: FxWorldState,
    overviewZoom: Boolean
) {
    val zoom = if (overviewZoom) {
        min(size.width / TANK_WORLD_W, size.height / TANK_WORLD_H) * 0.94f
    } else {
        (size.height / 580f).coerceIn(0.62f, 1.35f)
    }
    val camFocusX = if (overviewZoom) TANK_WORLD_W / 2f else world.camX
    val camFocusY = if (overviewZoom) TANK_WORLD_H / 2f else world.camY

    fun toScreen(wx: Float, wy: Float): Offset = Offset(
        size.width / 2f + (wx - camFocusX) * zoom,
        size.height / 2f + (wy - camFocusY) * zoom
    )

    // Terrain Background
    drawRect(Brush.verticalGradient(listOf(env.groundTop, env.groundBottom)))

    // Tactical World Bounds & Grid
    val tl = toScreen(0f, 0f)
    val br = toScreen(TANK_WORLD_W, TANK_WORLD_H)
    drawRect(
        color = env.gridColor.copy(alpha = 0.28f),
        topLeft = tl,
        size = Size(br.x - tl.x, br.y - tl.y),
        style = Stroke(2.5f * zoom)
    )
    var gx = 0f
    while (gx <= TANK_WORLD_W) {
        val a = toScreen(gx, 0f)
        val b = toScreen(gx, TANK_WORLD_H)
        drawLine(env.gridColor.copy(alpha = 0.13f), a, b, strokeWidth = 1f)
        gx += 100f
    }
    var gy = 0f
    while (gy <= TANK_WORLD_H) {
        val a = toScreen(0f, gy)
        val b = toScreen(TANK_WORLD_W, gy)
        drawLine(env.gridColor.copy(alpha = 0.13f), a, b, strokeWidth = 1f)
        gy += 100f
    }

    // 3D-Style Shaded Obstacles & Ground Shadows
    env.obstacles.forEach { r ->
        val p = toScreen(r.left, r.top)
        val w = (r.right - r.left) * zoom
        val h = (r.bottom - r.top) * zoom
        if (quality.enableShadows) {
            drawRoundRect(
                color = Color.Black.copy(alpha = 0.44f),
                topLeft = p + Offset(8f * zoom, 10f * zoom),
                size = Size(w, h),
                cornerRadius = CornerRadius(10f * zoom)
            )
        }
        drawRoundRect(
            brush = Brush.verticalGradient(listOf(env.obstacleFill.copy(alpha = 0.98f), env.obstacleFill.copy(alpha = 0.7f))),
            topLeft = p,
            size = Size(w, h),
            cornerRadius = CornerRadius(10f * zoom)
        )
        drawRoundRect(
            color = env.obstacleEdge.copy(alpha = 0.72f),
            topLeft = p,
            size = Size(w, h),
            cornerRadius = CornerRadius(10f * zoom),
            style = Stroke(2.2f * zoom)
        )
    }

    // Draw Enemy & Player Tanks
    drawDetailedTank(
        actor = world.enemy,
        primary = CrimsonAlert,
        secondary = AmberGold,
        camo = CamoPattern.CARBON,
        turretDesign = TurretDesign.SIEGE_HEAVY,
        tankClass = TankClass.HEAVY,
        zoom = zoom,
        quality = quality,
        toScreen = ::toScreen
    )
    drawDetailedTank(
        actor = world.player,
        primary = parseHexColor(stats.primaryColorHex, ElectricBlue),
        secondary = parseHexColor(stats.secondaryColorHex, ElectricCyan),
        camo = stats.camoPattern,
        turretDesign = stats.turretDesign,
        tankClass = stats.tankClass,
        zoom = zoom,
        quality = quality,
        toScreen = ::toScreen
    )

    // Draw Shells & Energy Trails
    world.shells.forEach { sh ->
        val sc = toScreen(sh.x, sh.y)
        sh.trail.forEachIndexed { idx, pt ->
            val pSc = toScreen(pt.x, pt.y)
            val ratio = (idx + 1f) / (sh.trail.size + 1f)
            drawCircle(sh.color.copy(alpha = ratio * 0.48f), radius = 5f * zoom * ratio, center = pSc)
        }
        if (quality.enableLightingBloom) {
            drawCircle(
                brush = Brush.radialGradient(listOf(sh.color.copy(alpha = 0.65f), Color.Transparent), center = sc, radius = 16f * zoom),
                radius = 16f * zoom,
                center = sc
            )
        }
        drawCircle(sh.color, radius = 6.2f * zoom, center = sc)
        drawCircle(PureWhite, radius = 2.6f * zoom, center = sc)
    }

    // Particle FX Overlay
    fx.draw(this, ::toScreen, quality, scalePx = zoom)
}

private fun DrawScope.drawDetailedTank(
    actor: TankActor,
    primary: Color,
    secondary: Color,
    camo: CamoPattern,
    turretDesign: TurretDesign,
    tankClass: TankClass,
    zoom: Float,
    quality: GraphicsQuality,
    toScreen: (Float, Float) -> Offset
) {
    val c = toScreen(actor.x, actor.y)
    val hullW = (if (tankClass == TankClass.HEAVY) 68f else if (tankClass == TankClass.LIGHT) 56f else 62f) * zoom
    val hullH = (if (tankClass == TankClass.HEAVY) 48f else 42f) * zoom

    // Ground drop shadow
    if (quality.enableShadows) {
        rotate(degrees = actor.hullAngleDeg, pivot = c + Offset(6f * zoom, 8f * zoom)) {
            drawRoundRect(
                color = Color.Black.copy(alpha = 0.45f),
                topLeft = c + Offset(6f * zoom - hullW / 2f, 8f * zoom - hullH / 2f),
                size = Size(hullW, hullH),
                cornerRadius = CornerRadius(10f * zoom)
            )
        }
    }

    // Hull + Treads
    rotate(degrees = actor.hullAngleDeg, pivot = c) {
        val trackH = 10f * zoom
        // Left & Right animated treads
        for (side in listOf(-hullH / 2f - 2f * zoom, hullH / 2f - trackH + 2f * zoom)) {
            drawRoundRect(
                color = Color(0xFF111827),
                topLeft = Offset(c.x - hullW / 2f - 2f * zoom, c.y + side),
                size = Size(hullW + 4f * zoom, trackH),
                cornerRadius = CornerRadius(4f * zoom)
            )
            var tx = -hullW / 2f + (actor.treadOffset % 10f) * zoom
            while (tx < hullW / 2f - 2f * zoom) {
                drawLine(
                    color = Color(0xFF475569),
                    start = Offset(c.x + tx, c.y + side + 1f),
                    end = Offset(c.x + tx, c.y + side + trackH - 1f),
                    strokeWidth = 2f * zoom
                )
                tx += 10f * zoom
            }
        }

        // Main armored hull gradient
        val hitCol = if (actor.hitFlashMs > 0) PureWhite else primary
        drawRoundRect(
            brush = Brush.verticalGradient(listOf(hitCol.copy(alpha = 0.96f), hitCol.copy(alpha = 0.55f))),
            topLeft = Offset(c.x - hullW / 2f, c.y - hullH / 2f + 4f * zoom),
            size = Size(hullW, hullH - 8f * zoom),
            cornerRadius = CornerRadius(8f * zoom)
        )
        // Camouflage accents
        if (camo != CamoPattern.NONE) {
            drawLine(
                color = secondary.copy(alpha = 0.45f),
                start = Offset(c.x - hullW * 0.25f, c.y - hullH * 0.35f),
                end = Offset(c.x + hullW * 0.1f, c.y + hullH * 0.35f),
                strokeWidth = 6f * zoom
            )
        }
        drawRoundRect(
            color = secondary.copy(alpha = 0.85f),
            topLeft = Offset(c.x - hullW / 2f, c.y - hullH / 2f + 4f * zoom),
            size = Size(hullW, hullH - 8f * zoom),
            cornerRadius = CornerRadius(8f * zoom),
            style = Stroke(width = 1.8f * zoom)
        )

        // Headlight directional cone
        if (quality.enableLightingBloom) {
            val beam = Path().apply {
                moveTo(c.x + hullW / 2f, c.y)
                lineTo(c.x + hullW / 2f + 85f * zoom, c.y - 26f * zoom)
                lineTo(c.x + hullW / 2f + 85f * zoom, c.y + 26f * zoom)
                close()
            }
            drawPath(
                path = beam,
                brush = Brush.horizontalGradient(
                    colors = listOf(secondary.copy(alpha = 0.26f), Color.Transparent),
                    startX = c.x + hullW / 2f,
                    endX = c.x + hullW / 2f + 85f * zoom
                )
            )
        }
    }

    // Independent 360 Turret & Recoiling Barrel
    rotate(degrees = actor.turretAngleDeg, pivot = c) {
        val recoil = actor.recoilPx * zoom
        val barrelLen = (if (turretDesign == TurretDesign.SIEGE_HEAVY) 46f else 42f) * zoom
        if (turretDesign == TurretDesign.TWIN_RAIL) {
            for (dy in listOf(-4.5f * zoom, 4.5f * zoom)) {
                drawLine(
                    color = secondary,
                    start = Offset(c.x + 8f * zoom - recoil, c.y + dy),
                    end = Offset(c.x + barrelLen - recoil, c.y + dy),
                    strokeWidth = 4.2f * zoom,
                    cap = StrokeCap.Round
                )
            }
        } else {
            drawLine(
                color = Color(0xFFCBD5E1),
                start = Offset(c.x + 8f * zoom - recoil, c.y),
                end = Offset(c.x + barrelLen - recoil, c.y),
                strokeWidth = (if (turretDesign == TurretDesign.SIEGE_HEAVY) 7.5f else 5.5f) * zoom,
                cap = StrokeCap.Round
            )
            drawCircle(secondary, radius = 3.5f * zoom, center = Offset(c.x + barrelLen - recoil, c.y))
        }

        val turretR = 16.5f * zoom
        drawCircle(
            brush = Brush.radialGradient(listOf(secondary.copy(alpha = 0.9f), primary), center = c, radius = turretR),
            radius = turretR,
            center = c
        )
        drawCircle(PureWhite.copy(alpha = 0.65f), radius = turretR, center = c, style = Stroke(1.6f * zoom))
        drawCircle(ObsidianGraphite, radius = 5.5f * zoom, center = Offset(c.x - 3f * zoom, c.y))
    }

    if (actor.empStunMs > 0) {
        drawCircle(ElectricCyan.copy(alpha = 0.7f), radius = 34f * zoom, center = c, style = Stroke(2.5f * zoom))
    }
}
