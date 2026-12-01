package com.example.ui.games

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.core.graphics.toColorInt
import com.example.domain.model.GraphicsQuality
import com.example.ui.theme.*
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

enum class ParticleKind { SPARK, SMOKE, FIRE, DUST, ENERGY }

data class FxParticle(
    val x: Float,
    val y: Float,
    val vx: Float,
    val vy: Float,
    val radius: Float,
    val life: Float,
    val maxLife: Float,
    val color: Color,
    val kind: ParticleKind
)

data class ShockwaveRing(
    val x: Float,
    val y: Float,
    val maxRadius: Float,
    val life: Float,
    val maxLife: Float,
    val color: Color
)

class FxWorldState {
    val particles = mutableListOf<FxParticle>()
    val rings = mutableListOf<ShockwaveRing>()

    fun spawnExplosion(
        x: Float,
        y: Float,
        primary: Color = AmberGold,
        secondary: Color = CrimsonAlert,
        scale: Float = 1f,
        quality: GraphicsQuality = GraphicsQuality.HIGH
    ) {
        val count = when (quality) {
            GraphicsQuality.LOW -> 8
            GraphicsQuality.MEDIUM -> 18
            GraphicsQuality.HIGH -> 30
        }
        rings.add(ShockwaveRing(x, y, maxRadius = 62f * scale, life = 0f, maxLife = 0.42f, color = primary))
        if (quality != GraphicsQuality.LOW) {
            rings.add(ShockwaveRing(x, y, maxRadius = 38f * scale, life = 0f, maxLife = 0.30f, color = PureWhite))
        }
        for (i in 0 until count) {
            val ang = Random.nextFloat() * 2f * PI.toFloat()
            val spd = (45f + Random.nextFloat() * 195f) * scale
            val kind = when {
                i % 3 == 0 -> ParticleKind.FIRE
                i % 3 == 1 -> ParticleKind.SPARK
                else -> ParticleKind.SMOKE
            }
            val c = when (kind) {
                ParticleKind.FIRE -> primary
                ParticleKind.SPARK -> if (i % 2 == 0) secondary else PureWhite
                ParticleKind.SMOKE -> Color(0xFF475569)
                else -> primary
            }
            particles.add(
                FxParticle(
                    x = x,
                    y = y,
                    vx = cos(ang) * spd,
                    vy = sin(ang) * spd,
                    radius = (if (kind == ParticleKind.SMOKE) 10f else 4.5f) * scale,
                    life = 0f,
                    maxLife = if (kind == ParticleKind.SMOKE) 0.72f else 0.48f,
                    color = c,
                    kind = kind
                )
            )
        }
        trim(quality.maxParticles)
    }

    fun spawnMuzzleFlash(x: Float, y: Float, angleRad: Float, color: Color, quality: GraphicsQuality) {
        val n = if (quality == GraphicsQuality.LOW) 4 else 10
        rings.add(ShockwaveRing(x, y, maxRadius = 22f, life = 0f, maxLife = 0.16f, color = color))
        for (i in 0 until n) {
            val spread = angleRad + (Random.nextFloat() - 0.5f) * 0.55f
            val spd = 120f + Random.nextFloat() * 160f
            particles.add(
                FxParticle(
                    x = x,
                    y = y,
                    vx = cos(spread) * spd,
                    vy = sin(spread) * spd,
                    radius = 3.2f,
                    life = 0f,
                    maxLife = 0.22f,
                    color = if (i % 2 == 0) PureWhite else color,
                    kind = ParticleKind.SPARK
                )
            )
        }
        trim(quality.maxParticles)
    }

    fun spawnDust(x: Float, y: Float, color: Color = Color(0xFF94A3B8), quality: GraphicsQuality) {
        if (quality == GraphicsQuality.LOW && particles.size > 12) return
        particles.add(
            FxParticle(
                x = x + (Random.nextFloat() - 0.5f) * 10f,
                y = y + (Random.nextFloat() - 0.5f) * 10f,
                vx = (Random.nextFloat() - 0.5f) * 18f,
                vy = (Random.nextFloat() - 0.5f) * 18f,
                radius = 5.5f + Random.nextFloat() * 4f,
                life = 0f,
                maxLife = 0.52f,
                color = color,
                kind = ParticleKind.DUST
            )
        )
        trim(quality.maxParticles)
    }

    fun spawnHitSparks(x: Float, y: Float, color: Color, quality: GraphicsQuality) {
        val count = if (quality == GraphicsQuality.LOW) 5 else 14
        for (i in 0 until count) {
            val a = Random.nextFloat() * 2f * PI.toFloat()
            val s = 60f + Random.nextFloat() * 150f
            particles.add(
                FxParticle(x, y, cos(a) * s, sin(a) * s, 3.4f, 0f, 0.30f, color, ParticleKind.ENERGY)
            )
        }
        trim(quality.maxParticles)
    }

    fun step(dtSec: Float) {
        val pIt = particles.listIterator()
        while (pIt.hasNext()) {
            val p = pIt.next()
            val nextLife = p.life + dtSec
            if (nextLife >= p.maxLife) {
                pIt.remove()
            } else {
                val drag = if (p.kind == ParticleKind.SMOKE || p.kind == ParticleKind.DUST) 0.94f else 0.97f
                pIt.set(
                    p.copy(
                        x = p.x + p.vx * dtSec,
                        y = p.y + p.vy * dtSec,
                        vx = p.vx * drag,
                        vy = p.vy * drag,
                        life = nextLife
                    )
                )
            }
        }
        val rIt = rings.listIterator()
        while (rIt.hasNext()) {
            val r = rIt.next()
            val nextLife = r.life + dtSec
            if (nextLife >= r.maxLife) rIt.remove() else rIt.set(r.copy(life = nextLife))
        }
    }

    fun draw(scope: DrawScope, toScreen: (Float, Float) -> Offset, quality: GraphicsQuality, scalePx: Float = 1f) {
        for (ring in rings) {
            val t = (ring.life / ring.maxLife).coerceIn(0f, 1f)
            val c = toScreen(ring.x, ring.y)
            val rad = ring.maxRadius * scalePx * (0.25f + 0.75f * t)
            scope.drawCircle(
                color = ring.color.copy(alpha = (1f - t) * 0.75f),
                radius = rad,
                center = c,
                style = Stroke(width = (3.5f * (1f - t) + 1f))
            )
        }
        for (p in particles) {
            val t = (p.life / p.maxLife).coerceIn(0f, 1f)
            val c = toScreen(p.x, p.y)
            val alpha = (1f - t) * if (p.kind == ParticleKind.SMOKE || p.kind == ParticleKind.DUST) 0.45f else 0.92f
            val r = p.radius * scalePx * (if (p.kind == ParticleKind.SMOKE) 1f + t * 1.4f else (1f - t * 0.4f))
            if (quality.enableLightingBloom && (p.kind == ParticleKind.FIRE || p.kind == ParticleKind.ENERGY)) {
                scope.drawCircle(
                    brush = Brush.radialGradient(listOf(p.color.copy(alpha = alpha), Color.Transparent), center = c, radius = r * 2.2f),
                    radius = r * 2.2f,
                    center = c
                )
            }
            scope.drawCircle(color = p.color.copy(alpha = alpha), radius = r, center = c)
        }
    }

    private fun trim(cap: Int) {
        while (particles.size > cap) particles.removeAt(0)
    }
}

fun parseHexColor(hex: String, fallback: Color = ElectricBlue): Color = try {
    Color(hex.ifBlank { return fallback }.toColorInt())
} catch (_: Throwable) {
    fallback
}
