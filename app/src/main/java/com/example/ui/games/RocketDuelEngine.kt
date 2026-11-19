package com.example.ui.games

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp
import com.example.domain.model.*
import com.example.ui.theme.*
import kotlin.math.*

enum class SpaceZone(val titleAr: String, val titleEn: String, val bgTop: Color, val bgBottom: Color, val nebulaColor: Color) {
    ORBITAL_RIFT("صدع المدار", "Orbital Rift", Color(0xFF0A1226), Color(0xFF04060D), ElectricPurpleGlow),
    SOLAR_CORONA("الإكليل الشمسي", "Solar Corona", Color(0xFF1D1022), Color(0xFF070911), AmberGold)
}

data class StarfighterActor(
    val x: Float, // 0f..1f normalized
    val y: Float, // 0f..1f normalized
    val aimAngleDeg: Float,
    val hp: Int,
    val maxHp: Int,
    val ammo: Int,
    val maxAmmo: Int,
    val reloadMs: Int = 0,
    val shieldMs: Int = 0,
    val shieldCooldownMs: Int = 0,
    val hitFlashMs: Int = 0
)

data class GuidedMissile(
    val x: Float,
    val y: Float,
    val vx: Float,
    val vy: Float,
    val fromPlayer: Boolean,
    val damage: Int,
    val turnRate: Float,
    val homing: Boolean,
    val color: Color,
    val trail: List<Offset> = emptyList()
)

data class RocketWorldState(
    val player: StarfighterActor,
    val enemy: StarfighterActor,
    val missiles: List<GuidedMissile> = emptyList(),
    val targetLocked: Boolean = true,
    val botMoveDirY: Float = 1f,
    val botMoveDirX: Float = 0.5f,
    val botFireAccumMs: Int = 0,
    val matchTimerSec: Int = 75,
    val subSecAccum: Float = 0f,
    val lastPlayerHitMs: Long = 0L,
    val telemetry: CompetitiveFairnessTelemetry = CompetitiveFairnessTelemetry()
)

object RocketDuelPhysics {

    fun createInitialWorld(stats: MissileEffectiveStats, difficulty: BotDifficulty, equalMode: Boolean): RocketWorldState {
        val enemyHp = if (equalMode) stats.maxHp else (110 + difficulty.ordinal * 20)
        return RocketWorldState(
            player = StarfighterActor(0.16f, 0.50f, 0f, stats.maxHp, stats.maxHp, stats.ammoCapacity, stats.ammoCapacity),
            enemy = StarfighterActor(0.84f, 0.50f, 180f, enemyHp, enemyHp, 8, 8),
            telemetry = CompetitiveFairnessTelemetry(pingMs = 22, equalEquipmentActive = equalMode)
        )
    }

    fun stepWorld(
        world: RocketWorldState,
        dtSec: Float,
        moveInput: Offset,
        aimAngleDeg: Float,
        stats: MissileEffectiveStats,
        difficulty: BotDifficulty,
        quality: GraphicsQuality,
        fx: FxWorldState,
        nowMs: Long
    ): RocketWorldState {
        val dtMs = (dtSec * 1000f).toInt().coerceAtLeast(1)
        var p = world.player.copy(
            aimAngleDeg = aimAngleDeg,
            reloadMs = (world.player.reloadMs - dtMs).coerceAtLeast(0),
            shieldMs = (world.player.shieldMs - dtMs).coerceAtLeast(0),
            shieldCooldownMs = (world.player.shieldCooldownMs - dtMs).coerceAtLeast(0),
            hitFlashMs = (world.player.hitFlashMs - dtMs).coerceAtLeast(0)
        )

        // Auto-refill ammo when reload finishes
        if (p.ammo == 0 && p.reloadMs == 0) {
            p = p.copy(ammo = p.maxAmmo)
        }

        // Player 2D thrust movement across landscape sky
        val moveSpd = 0.44f * stats.speedMultiplier.coerceIn(0.8f, 1.5f)
        p = p.copy(
            x = (p.x + moveInput.x * moveSpd * dtSec).coerceIn(0.08f, 0.46f),
            y = (p.y + moveInput.y * moveSpd * 1.15f * dtSec).coerceIn(0.12f, 0.88f)
        )

        // Enemy AI maneuvering
        var e = world.enemy.copy(hitFlashMs = (world.enemy.hitFlashMs - dtMs).coerceAtLeast(0))
        var bDirY = world.botMoveDirY
        var bDirX = world.botMoveDirX
        val botSpd = when (difficulty) {
            BotDifficulty.EXPERT -> 0.44f
            BotDifficulty.ADVANCED -> 0.38f
            BotDifficulty.INTERMEDIATE -> 0.31f
            BotDifficulty.BEGINNER -> 0.24f
        }
        var nextEy = e.y + bDirY * botSpd * dtSec
        if (nextEy !in 0.14f..0.86f) {
            bDirY = -bDirY
            nextEy = nextEy.coerceIn(0.14f, 0.86f)
        }
        var nextEx = e.x + bDirX * botSpd * 0.45f * dtSec
        if (nextEx !in 0.62f..0.91f) {
            bDirX = -bDirX
            nextEx = nextEx.coerceIn(0.62f, 0.91f)
        }
        val bAim = atan2(p.y - nextEy, p.x - nextEx) * 180f / PI.toFloat()
        e = e.copy(x = nextEx, y = nextEy, aimAngleDeg = bAim)

        var fireAccum = world.botFireAccumMs + dtMs
        val list = world.missiles.toMutableList()
        val fireCadence = when (difficulty) {
            BotDifficulty.EXPERT -> 1150
            BotDifficulty.ADVANCED -> 1400
            BotDifficulty.INTERMEDIATE -> 1700
            BotDifficulty.BEGINNER -> 2100
        }
        if (fireAccum >= fireCadence && e.hp > 0) {
            fireAccum = 0
            val r = bAim * PI.toFloat() / 180f
            val mSpd = 0.52f
            list.add(
                GuidedMissile(
                    x = e.x - 0.04f, y = e.y,
                    vx = cos(r) * mSpd, vy = sin(r) * mSpd,
                    fromPlayer = false,
                    damage = if (world.telemetry.equalEquipmentActive) 20 else (15 + difficulty.ordinal * 3),
                    turnRate = if (difficulty == BotDifficulty.EXPERT || difficulty == BotDifficulty.ADVANCED) 1.4f else 0.7f,
                    homing = difficulty != BotDifficulty.BEGINNER,
                    color = CrimsonAlert
                )
            )
        }

        // Advance missiles with smooth homing steering
        var telemetry = world.telemetry
        var lastHitMs = world.lastPlayerHitMs
        val survivors = mutableListOf<GuidedMissile>()
        for (m in list) {
            var vx = m.vx
            var vy = m.vy
            if (m.homing) {
                val tx = if (m.fromPlayer) e.x else p.x
                val ty = if (m.fromPlayer) e.y else p.y
                val desiredAng = atan2(ty - m.y, tx - m.x)
                val curAng = atan2(vy, vx)
                val speed = hypot(vx, vy).coerceAtLeast(0.01f)
                var diff = desiredAng - curAng
                while (diff > PI) diff -= (2f * PI.toFloat())
                while (diff < -PI) diff += (2f * PI.toFloat())
                val nextAng = curAng + diff.coerceIn(-m.turnRate * dtSec, m.turnRate * dtSec)
                vx = cos(nextAng) * speed
                vy = sin(nextAng) * speed
            }
            val nx = m.x + vx * dtSec
            val ny = m.y + vy * dtSec
            if (nx !in -0.05f..1.05f || ny !in -0.05f..1.05f) continue

            if (m.fromPlayer && hypot(nx - e.x, ny - e.y) < 0.055f) {
                val ok = NextGenLoadoutResolver.validateHitDelta(m.damage, 85, nowMs - lastHitMs, 20L)
                if (ok) {
                    e = e.copy(hp = (e.hp - m.damage).coerceAtLeast(0), hitFlashMs = 150)
                    lastHitMs = nowMs
                    telemetry = telemetry.copy(serverValidatedHits = telemetry.serverValidatedHits + 1)
                    fx.spawnExplosion(nx * 1000f, ny * 600f, m.color, AmberGold, 1.1f, quality)
                } else {
                    telemetry = telemetry.copy(rejectedAnomalies = telemetry.rejectedAnomalies + 1)
                }
                continue
            }
            if (!m.fromPlayer && hypot(nx - p.x, ny - p.y) < 0.052f) {
                val dmg = if (p.shieldMs > 0) (m.damage * 0.25f).toInt() else m.damage
                p = p.copy(hp = (p.hp - dmg).coerceAtLeast(0), hitFlashMs = 150)
                fx.spawnExplosion(nx * 1000f, ny * 600f, if (p.shieldMs > 0) ElectricCyan else CrimsonAlert, PureWhite, 0.9f, quality)
                continue
            }
            val trail = (m.trail + Offset(m.x, m.y)).takeLast(if (quality == GraphicsQuality.LOW) 4 else 9)
            survivors.add(m.copy(x = nx, y = ny, vx = vx, vy = vy, trail = trail))
        }

        var timer = world.matchTimerSec
        var sub = world.subSecAccum + dtSec
        if (sub >= 1f) {
            sub -= 1f
            if (timer > 0) timer--
        }

        return world.copy(
            player = p,
            enemy = e,
            missiles = survivors,
            botMoveDirY = bDirY,
            botMoveDirX = bDirX,
            botFireAccumMs = fireAccum,
            matchTimerSec = timer,
            subSecAccum = sub,
            lastPlayerHitMs = lastHitMs,
            telemetry = telemetry
        )
    }

    fun launchPlayerMissile(
        world: RocketWorldState,
        stats: MissileEffectiveStats,
        salvoTriple: Boolean = false
    ): RocketWorldState {
        val p = world.player
        if (p.ammo <= 0 || p.reloadMs > 0) return world
        val arch = stats.weaponArchetype
        val angles = when {
            salvoTriple && p.ammo >= 3 -> listOf(-8f, 0f, 8f)
            arch.burstCount >= 2 && p.ammo >= 2 -> listOf(-4f, 4f)
            else -> listOf(0f)
        }
        val launched = mutableListOf<GuidedMissile>()
        val color = parseHexColor(stats.trailColorHex, ElectricCyan)
        val mSpd = 0.62f * stats.speedMultiplier * arch.projectileSpeedFactor

        for ((idx, offsetDeg) in angles.withIndex()) {
            val spread = if (stats.accuracyPercent >= 90) 0f else ((-3..3).random() * (100 - stats.accuracyPercent) / 35f)
            val rad = (p.aimAngleDeg + offsetDeg + spread) * PI.toFloat() / 180f
            val spd = mSpd * (1f + idx * 0.07f)
            launched.add(
                GuidedMissile(
                    x = p.x + cos(rad) * (0.045f + idx * 0.012f),
                    y = p.y + sin(rad) * (0.045f + idx * 0.012f),
                    vx = cos(rad) * spd,
                    vy = sin(rad) * spd,
                    fromPlayer = true,
                    damage = if (angles.size > 1) (stats.missileDamage * 0.72f).toInt() else stats.missileDamage,
                    turnRate = if (world.targetLocked) stats.homingTurnRate else 0.35f,
                    homing = world.targetLocked && !arch.isBeam,
                    color = color
                )
            )
        }
        val ammoSpent = if (salvoTriple) angles.size else 1
        val remaining = (p.ammo - ammoSpent).coerceAtLeast(0)
        return world.copy(
            player = p.copy(
                ammo = remaining,
                reloadMs = if (remaining == 0) stats.reloadMs * 2 else stats.reloadMs
            ),
            missiles = world.missiles + launched
        )
    }

    fun triggerShield(world: RocketWorldState, shieldDurationMs: Int = 2400): RocketWorldState {
        if (world.player.shieldCooldownMs > 0) return world
        return world.copy(player = world.player.copy(shieldMs = shieldDurationMs, shieldCooldownMs = 6000))
    }

    fun manualReload(world: RocketWorldState, stats: MissileEffectiveStats): RocketWorldState {
        if (world.player.ammo >= stats.ammoCapacity) return world
        return world.copy(player = world.player.copy(ammo = 0, reloadMs = stats.reloadMs))
    }
}

fun DrawScope.drawRocketDuelWorld(
    world: RocketWorldState,
    stats: MissileEffectiveStats,
    zone: SpaceZone,
    quality: GraphicsQuality,
    fx: FxWorldState,
    parallaxShift: Float
) {
    drawRect(Brush.verticalGradient(listOf(zone.bgTop, zone.bgBottom)))
    // Nebula glow
    if (quality != GraphicsQuality.LOW) {
        drawCircle(
            brush = Brush.radialGradient(listOf(zone.nebulaColor.copy(alpha = 0.22f), Color.Transparent), center = Offset(size.width * 0.62f, size.height * 0.34f), radius = size.width * 0.42f),
            radius = size.width * 0.42f,
            center = Offset(size.width * 0.62f, size.height * 0.34f)
        )
    }
    // Scrolling parallax starfield
    for (i in 0..34) {
        val sx = (((i * 79 + parallaxShift * (1 + i % 3) * 18f) % 1000f) / 1000f).let { if (it < 0f) it + 1f else it } * size.width
        val sy = ((i * 53) % 100) / 100f * size.height
        val r = if (i % 4 == 0) 2.2f else 1.2f
        drawCircle(PureWhite.copy(alpha = 0.25f + (i % 5) * 0.14f), radius = r, center = Offset(sx, sy))
    }

    val pCenter = Offset(world.player.x * size.width, world.player.y * size.height)
    val eCenter = Offset(world.enemy.x * size.width, world.enemy.y * size.height)
    val shipCol = parseHexColor(stats.skinColorHex, ElectricBlue)
    val trailCol = parseHexColor(stats.trailColorHex, ElectricCyan)

    // Aim trajectory guide line & 360 target lock diamond
    val aimRad = world.player.aimAngleDeg * PI.toFloat() / 180f
    drawLine(
        color = trailCol.copy(alpha = 0.42f),
        start = pCenter,
        end = Offset(pCenter.x + cos(aimRad) * 140.dp.toPx(), pCenter.y + sin(aimRad) * 140.dp.toPx()),
        strokeWidth = 2.dp.toPx()
    )
    if (world.targetLocked) {
        drawCircle(AmberGold.copy(alpha = 0.72f), radius = 26.dp.toPx(), center = eCenter, style = Stroke(2.dp.toPx()))
        drawLine(AmberGold, Offset(eCenter.x - 32.dp.toPx(), eCenter.y), Offset(eCenter.x - 20.dp.toPx(), eCenter.y), strokeWidth = 2.dp.toPx())
        drawLine(AmberGold, Offset(eCenter.x + 20.dp.toPx(), eCenter.y), Offset(eCenter.x + 32.dp.toPx(), eCenter.y), strokeWidth = 2.dp.toPx())
    }

    // Draw Player Starfighter
    drawStarfighter(pCenter, world.player.aimAngleDeg, shipCol, trailCol, world.player.hitFlashMs > 0, world.player.shieldMs > 0)
    // Draw Enemy Starfighter
    drawStarfighter(eCenter, world.enemy.aimAngleDeg, CrimsonAlert, AmberGold, world.enemy.hitFlashMs > 0, false)

    // Draw Missiles & Glowing Contrails
    world.missiles.forEach { m ->
        val mc = Offset(m.x * size.width, m.y * size.height)
        m.trail.forEachIndexed { idx, pt ->
            val ratio = (idx + 1f) / (m.trail.size + 1f)
            drawCircle(m.color.copy(alpha = ratio * 0.55f), radius = 4.dp.toPx() * ratio, center = Offset(pt.x * size.width, pt.y * size.height))
        }
        val mAng = atan2(m.vy, m.vx) * 180f / PI.toFloat()
        rotate(mAng, pivot = mc) {
            drawLine(m.color, Offset(mc.x - 10.dp.toPx(), mc.y), Offset(mc.x + 8.dp.toPx(), mc.y), strokeWidth = 4.dp.toPx(), cap = StrokeCap.Round)
            drawCircle(PureWhite, radius = 3.dp.toPx(), center = Offset(mc.x + 7.dp.toPx(), mc.y))
        }
    }

    fx.draw(this, { wx, wy -> Offset(wx / 1000f * size.width, wy / 600f * size.height) }, quality, scalePx = size.height / 600f)
}

private fun DrawScope.drawStarfighter(
    center: Offset,
    angleDeg: Float,
    hullColor: Color,
    glowColor: Color,
    hitFlash: Boolean,
    shielded: Boolean
) {
    rotate(angleDeg, pivot = center) {
        val c = if (hitFlash) PureWhite else hullColor
        // Thruster exhaust
        drawCircle(
            brush = Brush.radialGradient(listOf(glowColor.copy(alpha = 0.85f), Color.Transparent), center = Offset(center.x - 20.dp.toPx(), center.y), radius = 16.dp.toPx()),
            radius = 16.dp.toPx(),
            center = Offset(center.x - 20.dp.toPx(), center.y)
        )
        // Wing delta silhouette
        val shipPath = Path().apply {
            moveTo(center.x + 24.dp.toPx(), center.y)
            lineTo(center.x - 16.dp.toPx(), center.y - 18.dp.toPx())
            lineTo(center.x - 10.dp.toPx(), center.y)
            lineTo(center.x - 16.dp.toPx(), center.y + 18.dp.toPx())
            close()
        }
        drawPath(shipPath, brush = Brush.linearGradient(listOf(c, c.copy(alpha = 0.55f))))
        drawPath(shipPath, color = glowColor, style = Stroke(2.dp.toPx()))
        drawCircle(PureWhite.copy(alpha = 0.9f), radius = 5.dp.toPx(), center = Offset(center.x + 6.dp.toPx(), center.y))
    }
    if (shielded) {
        drawCircle(ElectricCyan.copy(alpha = 0.25f), radius = 32.dp.toPx(), center = center)
        drawCircle(ElectricCyan, radius = 32.dp.toPx(), center = center, style = Stroke(2.8.dp.toPx()))
    }
}
