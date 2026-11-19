package com.example.ui.games

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.example.domain.model.*
import com.example.ui.theme.*
import kotlin.math.abs
import kotlin.math.sign

enum class CyberFighterStyle(
    val titleAr: String,
    val titleEn: String,
    val speedFactor: Float,
    val damageBonus: Int,
    val accent: Color
) {
    BLADEMASTER("سيد النصل السريع", "Blademaster", 1.12f, 2, ElectricCyan),
    BRAWLER("الملاكم الهجومي", "Cyber Striker", 1.05f, 4, ElectricPurpleGlow),
    GUARDIAN("حارس الدرع الثقيل", "Titan Guardian", 0.92f, 5, AmberGold)
}

enum class ArenaStageTheme(val titleAr: String, val titleEn: String, val top: Color, val bottom: Color, val floorEdge: Color) {
    NEON_COLOSSEUM("كولوسيوم النيون", "Neon Colosseum", Color(0xFF19123B), Color(0xFF0A0C14), ElectricPurpleGlow),
    CYBER_DOJO("دوجو السايبر", "Cyber Dojo", Color(0xFF0C2238), Color(0xFF070B12), ElectricCyan)
}

enum class CombatMoveKind(
    val labelAr: String,
    val labelEn: String,
    val baseDamage: Int,
    val rangeNorm: Float,
    val durationMs: Int,
    val staminaCost: Int,
    val knockbackX: Float,
    val isLow: Boolean = false,
    val isHeavy: Boolean = false
) {
    IDLE("جاهز", "Idle", 0, 0f, 0, 0, 0f),
    LEFT_PUNCH("لكمة يسار", "Left Punch", 9, 0.14f, 230, 6, 0.03f),
    RIGHT_PUNCH("لكمة يمين", "Right Punch", 12, 0.15f, 260, 8, 0.04f),
    HEAVY_PUNCH("لكمة ثقيلة", "Heavy Punch", 20, 0.17f, 420, 18, 0.09f, isHeavy = true),
    NORMAL_KICK("ركلة عادية", "Kick", 13, 0.16f, 280, 10, 0.05f),
    LOW_KICK("ركلة منخفضة", "Low Kick", 11, 0.16f, 270, 9, 0.04f, isLow = true),
    HEAVY_KICK("ركلة ثقيلة", "Heavy Kick", 22, 0.18f, 450, 20, 0.11f, isHeavy = true),
    JUMP_ATTACK("ضربة قفز", "Jump Strike", 19, 0.17f, 380, 15, 0.08f, isHeavy = true),
    WEAPON_SLASH("ضربة سيف", "Sword Slash", 17, 0.21f, 310, 12, 0.06f),
    WEAPON_FIRE("إطلاق طاقة", "Energy Fire", 16, 0.68f, 250, 10, 0.04f),
    SPECIAL_ATTACK("هجوم خاص", "Special Surge", 32, 0.24f, 520, 45, 0.15f, isHeavy = true),
    COUNTERATTACK("هجوم مضاد!", "Counterstrike!", 24, 0.20f, 320, 8, 0.11f, isHeavy = true)
}

data class FighterActor(
    val x: Float,          // 0.08f .. 0.92f
    val yOffset: Float,    // 0 = floor, > 0 airborne height
    val vy: Float,
    val facing: Int,       // +1 right, -1 left
    val hp: Int,
    val maxHp: Int,
    val stamina: Int,
    val maxStamina: Int,
    val energy: Int,
    val crouching: Boolean = false,
    val sprinting: Boolean = false,
    val blocking: Boolean = false,
    val dodgeFramesMs: Int = 0,
    val recoveryStunMs: Int = 0,
    val counterWindowMs: Int = 0,
    val activeMove: CombatMoveKind = CombatMoveKind.IDLE,
    val moveTimerMs: Int = 0,
    val moveHitApplied: Boolean = false,
    val punchToggle: Boolean = false,
    val comboCount: Int = 0,
    val hitFlashMs: Int = 0,
    val walkPhase: Float = 0f
)

data class ArenaWorldState(
    val player: FighterActor,
    val enemy: FighterActor,
    val stageTimerSec: Int = 90,
    val subSecAccum: Float = 0f,
    val statusLogAr: String = "المواجهة جاهزة — تحرك، صد، راوغ واضرب!",
    val statusLogEn: String = "Combat Ready — Move, Block, Dodge & Combo!",
    val botAiAccumMs: Int = 0,
    val lastPlayerHitMs: Long = 0L,
    val telemetry: CompetitiveFairnessTelemetry = CompetitiveFairnessTelemetry()
)

object ArenaFightPhysics {

    fun createInitialWorld(stats: CombatEffectiveStats, difficulty: BotDifficulty, equalMode: Boolean): ArenaWorldState {
        val enemyHp = if (equalMode) stats.maxHp else (125 + difficulty.ordinal * 25)
        return ArenaWorldState(
            player = FighterActor(0.28f, 0f, 0f, 1, stats.maxHp, stats.maxHp, stats.maxStamina, stats.maxStamina, 40),
            enemy = FighterActor(0.72f, 0f, 0f, -1, enemyHp, enemyHp, 120, 120, 30),
            telemetry = CompetitiveFairnessTelemetry(pingMs = 19, equalEquipmentActive = equalMode)
        )
    }

    fun triggerMove(
        world: ArenaWorldState,
        requested: CombatMoveKind,
        stats: CombatEffectiveStats,
        style: CyberFighterStyle,
        fx: FxWorldState,
        quality: GraphicsQuality
    ): ArenaWorldState {
        var p = world.player
        if (p.recoveryStunMs > 0 || p.activeMove != CombatMoveKind.IDLE) return world

        // Contextual upgrades: counter window or airborne jump attack or crouching low kick
        val actual = when {
            p.counterWindowMs > 0 && (requested == CombatMoveKind.LEFT_PUNCH || requested == CombatMoveKind.WEAPON_SLASH) -> CombatMoveKind.COUNTERATTACK
            p.yOffset > 0.05f && requested != CombatMoveKind.SPECIAL_ATTACK -> CombatMoveKind.JUMP_ATTACK
            p.crouching && requested == CombatMoveKind.NORMAL_KICK -> CombatMoveKind.LOW_KICK
            requested == CombatMoveKind.LEFT_PUNCH -> if (p.punchToggle) CombatMoveKind.RIGHT_PUNCH else CombatMoveKind.LEFT_PUNCH
            else -> requested
        }

        if (actual == CombatMoveKind.SPECIAL_ATTACK && p.energy < 60) return world
        if (p.stamina < actual.staminaCost) return world

        val speedBoost = stats.attackSpeedMultiplier * style.speedFactor * (if (actual == CombatMoveKind.WEAPON_FIRE) stats.coolingFactor else 1f)
        val adjustedDuration = (actual.durationMs / speedBoost).toInt().coerceAtLeast(130)
        p = p.copy(
            stamina = (p.stamina - actual.staminaCost).coerceAtLeast(0),
            energy = if (actual == CombatMoveKind.SPECIAL_ATTACK) p.energy - 60 else p.energy,
            blocking = false,
            counterWindowMs = 0,
            activeMove = actual,
            moveTimerMs = adjustedDuration,
            moveHitApplied = false,
            punchToggle = if (actual == CombatMoveKind.LEFT_PUNCH || actual == CombatMoveKind.RIGHT_PUNCH) !p.punchToggle else p.punchToggle,
            comboCount = p.comboCount + 1
        )
        if (actual == CombatMoveKind.SPECIAL_ATTACK || actual == CombatMoveKind.WEAPON_FIRE) {
            fx.spawnExplosion(p.x * 1000f, 340f, style.accent, PureWhite, if (actual == CombatMoveKind.SPECIAL_ATTACK) 0.9f else 0.55f, quality)
        }
        return world.copy(
            player = p,
            statusLogAr = "${actual.labelAr}!",
            statusLogEn = "${actual.labelEn}!"
        )
    }

    fun dodge(world: ArenaWorldState, dir: Int, fx: FxWorldState, quality: GraphicsQuality): ArenaWorldState {
        val p = world.player
        if (p.recoveryStunMs > 0 || p.dodgeFramesMs > 0 || p.stamina < 14) return world
        val nx = (p.x + dir * 0.14f).coerceIn(0.08f, 0.92f)
        fx.spawnDust(p.x * 1000f, 440f, ElectricCyan, quality)
        return world.copy(
            player = p.copy(
                x = nx,
                stamina = p.stamina - 14,
                dodgeFramesMs = 340,
                blocking = false
            ),
            statusLogAr = if (dir < 0) "مراوغة للخلف" else "اندفاع مراوغة",
            statusLogEn = if (dir < 0) "Dodged Left" else "Dodged Right"
        )
    }

    fun jump(world: ArenaWorldState): ArenaWorldState {
        val p = world.player
        if (p.yOffset > 0.01f || p.recoveryStunMs > 0 || p.stamina < 10) return world
        return world.copy(
            player = p.copy(vy = 1.45f, yOffset = 0.015f, crouching = false, stamina = p.stamina - 10)
        )
    }

    fun stepWorld(
        world: ArenaWorldState,
        dtSec: Float,
        moveXInput: Float,
        crouching: Boolean,
        blockingHold: Boolean,
        stats: CombatEffectiveStats,
        style: CyberFighterStyle,
        difficulty: BotDifficulty,
        quality: GraphicsQuality,
        fx: FxWorldState,
        nowMs: Long
    ): ArenaWorldState {
        val dtMs = (dtSec * 1000f).toInt().coerceAtLeast(1)
        var p = tickActorTimers(world.player, dtSec, dtMs)
        var e = tickActorTimers(world.enemy, dtSec, dtMs)

        // Update player stance & sprint/walk
        val sprinting = abs(moveXInput) > 0.78f && p.stamina > 8 && !crouching && !blockingHold
        p = p.copy(
            crouching = crouching && p.yOffset <= 0.01f,
            sprinting = sprinting,
            blocking = blockingHold && p.recoveryStunMs <= 0 && p.activeMove == CombatMoveKind.IDLE,
            facing = if (e.x >= p.x) 1 else -1
        )
        e = e.copy(facing = if (p.x >= e.x) 1 else -1)

        if (p.recoveryStunMs <= 0 && abs(moveXInput) > 0.1f && p.activeMove == CombatMoveKind.IDLE) {
            val spd = (if (sprinting) 0.44f else 0.27f) * stats.moveSpeedMultiplier * style.speedFactor
            val nx = (p.x + moveXInput * spd * dtSec).coerceIn(0.08f, 0.92f)
            p = p.copy(
                x = nx,
                walkPhase = p.walkPhase + abs(moveXInput) * dtSec * 10f
            )
            if (sprinting && p.yOffset <= 0.01f) fx.spawnDust(nx * 1000f, 445f, ElectricBlue, quality)
        }

        // Stamina regeneration
        if (p.activeMove == CombatMoveKind.IDLE && !p.sprinting) {
            p = p.copy(stamina = (p.stamina + (22f * dtSec).toInt().coerceAtLeast(1)).coerceAtMost(p.maxStamina))
        }

        var logAr = world.statusLogAr
        var logEn = world.statusLogEn
        var telemetry = world.telemetry
        var lastHitMs = world.lastPlayerHitMs

        // Player hit detection mid-swing
        if (p.activeMove != CombatMoveKind.IDLE && !p.moveHitApplied && p.moveTimerMs < p.activeMove.durationMs * 0.65f) {
            val move = p.activeMove
            val dist = abs(e.x - p.x)
            val effectiveRange = move.rangeNorm + stats.rangeBonus + (if (move == CombatMoveKind.WEAPON_FIRE && stats.hasLaserAim) 0.08f else 0f)
            val verticalOk = if (move.isLow) e.yOffset < 0.15f else abs(e.yOffset - p.yOffset) < 0.34f
            if (dist <= effectiveRange && verticalOk && e.dodgeFramesMs <= 0) {
                val rangedBonus = if (move == CombatMoveKind.WEAPON_FIRE) stats.specialAmmoDamage else 0
                val rawDmg = move.baseDamage + (stats.attackPower / 2) + style.damageBonus + rangedBonus
                val finalDmg = if (e.blocking && !move.isLow) (rawDmg * 0.38f).toInt().coerceAtLeast(2) else rawDmg
                val ok = NextGenLoadoutResolver.validateHitDelta(finalDmg, 85, nowMs - lastHitMs, 45L)
                if (ok) {
                    val push = p.facing * move.knockbackX
                    e = e.copy(
                        x = (e.x + push).coerceIn(0.08f, 0.92f),
                        hp = (e.hp - finalDmg).coerceAtLeast(0),
                        recoveryStunMs = if (move.isHeavy) 320 else 160,
                        hitFlashMs = 150,
                        blocking = false
                    )
                    p = p.copy(
                        moveHitApplied = true,
                        energy = (p.energy + 12).coerceAtMost(100)
                    )
                    lastHitMs = nowMs
                    telemetry = telemetry.copy(serverValidatedHits = telemetry.serverValidatedHits + 1)
                    fx.spawnHitSparks(((p.x + e.x) * 0.5f) * 1000f, 340f - e.yOffset * 200f, parseHexColor(stats.bladeHex, ElectricCyan), quality)
                    logAr = "${move.labelAr}: -$finalDmg صحة للخصم!"
                    logEn = "${move.labelEn}: -$finalDmg HP!"
                } else {
                    telemetry = telemetry.copy(rejectedAnomalies = telemetry.rejectedAnomalies + 1)
                    p = p.copy(moveHitApplied = true)
                }
            }
        }

        // Bot AI decision & attack
        var botAiAccum = world.botAiAccumMs + dtMs
        if (e.recoveryStunMs <= 0 && e.activeMove == CombatMoveKind.IDLE) {
            val dist = abs(p.x - e.x)
            if (dist > 0.16f) {
                val approachSpd = when (difficulty) {
                    BotDifficulty.EXPERT -> 0.30f
                    BotDifficulty.ADVANCED -> 0.25f
                    BotDifficulty.INTERMEDIATE -> 0.21f
                    BotDifficulty.BEGINNER -> 0.17f
                }
                val step = e.facing * approachSpd * dtSec
                e = e.copy(x = (e.x + step).coerceIn(0.08f, 0.92f), walkPhase = e.walkPhase + dtSec * 8f)
            }
            val attackInterval = when (difficulty) {
                BotDifficulty.EXPERT -> 720
                BotDifficulty.ADVANCED -> 880
                BotDifficulty.INTERMEDIATE -> 1080
                BotDifficulty.BEGINNER -> 1350
            }
            if (botAiAccum >= attackInterval) {
                botAiAccum = 0
                if (dist <= 0.19f) {
                    val botMoves = listOf(CombatMoveKind.LEFT_PUNCH, CombatMoveKind.NORMAL_KICK, CombatMoveKind.WEAPON_SLASH, CombatMoveKind.HEAVY_KICK)
                    val chosen = botMoves.random()
                    e = e.copy(activeMove = chosen, moveTimerMs = chosen.durationMs, moveHitApplied = false, blocking = false)
                } else if (difficulty != BotDifficulty.BEGINNER && (0..100).random() < 35) {
                    e = e.copy(blocking = true)
                }
            }
        }

        // Enemy hit detection
        if (e.activeMove != CombatMoveKind.IDLE && !e.moveHitApplied && e.moveTimerMs < e.activeMove.durationMs * 0.65f) {
            val move = e.activeMove
            val dist = abs(p.x - e.x)
            val verticalOk = if (move.isLow) p.yOffset < 0.15f else abs(p.yOffset - e.yOffset) < 0.32f
            if (dist <= move.rangeNorm && verticalOk && p.dodgeFramesMs <= 0) {
                val baseEnemy = move.baseDamage + (if (telemetry.equalEquipmentActive) 2 else difficulty.ordinal * 3)
                val reduced = if (p.blocking && !(move.isLow && !stats.hasHeavyShield)) {
                    ((baseEnemy - stats.defenseFlat) * (1f - stats.blockReductionPercent / 100f)).toInt().coerceAtLeast(1)
                } else {
                    (baseEnemy - stats.defenseFlat / 2).coerceAtLeast(3)
                }
                val countered = p.blocking
                p = p.copy(
                    x = (p.x + e.facing * move.knockbackX * (if (p.blocking) 0.35f else 1f)).coerceIn(0.08f, 0.92f),
                    hp = (p.hp - reduced).coerceAtLeast(0),
                    hitFlashMs = 150,
                    recoveryStunMs = if (p.blocking) 0 else 180,
                    counterWindowMs = if (countered) 750 else 0,
                    energy = (p.energy + 8).coerceAtMost(100)
                )
                e = e.copy(moveHitApplied = true)
                fx.spawnHitSparks(p.x * 1000f, 340f, if (countered) ElectricCyan else CrimsonAlert, quality)
                logAr = if (countered) "صد ناجح! نافذة هجوم مضاد (-$reduced)" else "ضربة الخصم (-$reduced)"
                logEn = if (countered) "Blocked! Counter Window Open (-$reduced)" else "Enemy Hit (-$reduced HP)"
            }
        }

        var timer = world.stageTimerSec
        var sub = world.subSecAccum + dtSec
        if (sub >= 1f) {
            sub -= 1f
            if (timer > 0) timer--
        }

        return world.copy(
            player = p,
            enemy = e,
            stageTimerSec = timer,
            subSecAccum = sub,
            statusLogAr = logAr,
            statusLogEn = logEn,
            botAiAccumMs = botAiAccum,
            lastPlayerHitMs = lastHitMs,
            telemetry = telemetry
        )
    }

    private fun tickActorTimers(a: FighterActor, dtSec: Float, dtMs: Int): FighterActor {
        var y = a.yOffset
        var vy = a.vy
        if (y > 0f || vy > 0f) {
            vy -= 4.2f * dtSec
            y += vy * dtSec
            if (y <= 0f) {
                y = 0f
                vy = 0f
            }
        }
        val nextMoveTime = (a.moveTimerMs - dtMs).coerceAtLeast(0)
        return a.copy(
            yOffset = y,
            vy = vy,
            dodgeFramesMs = (a.dodgeFramesMs - dtMs).coerceAtLeast(0),
            recoveryStunMs = (a.recoveryStunMs - dtMs).coerceAtLeast(0),
            counterWindowMs = (a.counterWindowMs - dtMs).coerceAtLeast(0),
            hitFlashMs = (a.hitFlashMs - dtMs).coerceAtLeast(0),
            moveTimerMs = nextMoveTime,
            activeMove = if (nextMoveTime == 0) CombatMoveKind.IDLE else a.activeMove
        )
    }
}

fun DrawScope.drawArenaFightWorld(
    world: ArenaWorldState,
    stats: CombatEffectiveStats,
    style: CyberFighterStyle,
    stage: ArenaStageTheme,
    quality: GraphicsQuality,
    fx: FxWorldState
) {
    drawRect(Brush.verticalGradient(listOf(stage.top, stage.bottom)))
    val floorY = size.height * 0.78f

    // Overhead Colosseum Spotlights
    if (quality.enableLightingBloom) {
        for (spotX in listOf(0.25f, 0.50f, 0.75f)) {
            val beam = Path().apply {
                moveTo(size.width * spotX - 18.dp.toPx(), 0f)
                lineTo(size.width * spotX + 18.dp.toPx(), 0f)
                lineTo(size.width * spotX + 85.dp.toPx(), floorY)
                lineTo(size.width * spotX - 85.dp.toPx(), floorY)
                close()
            }
            drawPath(beam, Brush.verticalGradient(listOf(stage.floorEdge.copy(alpha = 0.16f), Color.Transparent)))
        }
    }

    // Arena Floor Platform
    drawRect(
        brush = Brush.verticalGradient(listOf(Color(0xFF141B2D), Color(0xFF070A12))),
        topLeft = Offset(0f, floorY),
        size = Size(size.width, size.height - floorY)
    )
    drawLine(stage.floorEdge, Offset(0f, floorY), Offset(size.width, floorY), strokeWidth = 3.dp.toPx())

    // Draw Articulated Enemy & Player Fighters
    drawArticulatedFighter(
        actor = world.enemy,
        floorY = floorY,
        primary = CrimsonAlert,
        bladeColor = AmberGold,
        hasHelmet = true,
        hasArmor = true,
        hasHeavySword = false,
        hasHeavyShield = false,
        quality = quality
    )
    drawArticulatedFighter(
        actor = world.player,
        floorY = floorY,
        primary = parseHexColor(stats.accentHex, style.accent),
        bladeColor = parseHexColor(stats.bladeHex, ElectricCyan),
        hasHelmet = stats.hasHelmet,
        hasArmor = stats.hasArmorPlate,
        hasHeavySword = stats.hasHeavySword,
        hasHeavyShield = stats.hasHeavyShield,
        quality = quality
    )

    fx.draw(this, { wx, wy -> Offset(wx / 1000f * size.width, wy / 560f * size.height) }, quality, scalePx = size.height / 560f)
}

private fun DrawScope.drawArticulatedFighter(
    actor: FighterActor,
    floorY: Float,
    primary: Color,
    bladeColor: Color,
    hasHelmet: Boolean,
    hasArmor: Boolean,
    hasHeavySword: Boolean,
    hasHeavyShield: Boolean,
    quality: GraphicsQuality
) {
    val cx = actor.x * size.width
    val jumpPx = actor.yOffset * size.height * 0.45f
    val crouchSquat = if (actor.crouching) 18.dp.toPx() else 0f
    val baseY = floorY - jumpPx
    val bodyH = (if (actor.crouching) 44.dp.toPx() else 60.dp.toPx())
    val col = if (actor.hitFlashMs > 0) PureWhite else if (actor.dodgeFramesMs > 0) ElectricCyan.copy(alpha = 0.55f) else primary
    val dir = actor.facing.toFloat()

    // Floor shadow
    if (quality.enableShadows) {
        drawOval(
            color = Color.Black.copy(alpha = 0.48f),
            topLeft = Offset(cx - 24.dp.toPx(), floorY - 5.dp.toPx()),
            size = Size(48.dp.toPx(), 10.dp.toPx())
        )
    }

    // Legs & Kicks
    val hipY = baseY - 26.dp.toPx() + crouchSquat * 0.4f
    val stride = kotlin.math.sin(actor.walkPhase) * 9.dp.toPx()
    val isKicking = actor.activeMove == CombatMoveKind.NORMAL_KICK || actor.activeMove == CombatMoveKind.HEAVY_KICK || actor.activeMove == CombatMoveKind.LOW_KICK
    val kickHeight = when (actor.activeMove) {
        CombatMoveKind.LOW_KICK -> hipY + 12.dp.toPx()
        CombatMoveKind.HEAVY_KICK -> hipY - 14.dp.toPx()
        else -> hipY - 4.dp.toPx()
    }
    drawLine(col.copy(alpha = 0.85f), Offset(cx - 5.dp.toPx(), hipY), Offset(cx - 8.dp.toPx() - stride, baseY), strokeWidth = 6.dp.toPx(), cap = StrokeCap.Round)
    if (isKicking) {
        drawLine(bladeColor, Offset(cx + 4.dp.toPx() * dir, hipY), Offset(cx + 38.dp.toPx() * dir, kickHeight), strokeWidth = 7.dp.toPx(), cap = StrokeCap.Round)
    } else {
        drawLine(col, Offset(cx + 5.dp.toPx(), hipY), Offset(cx + 8.dp.toPx() + stride, baseY), strokeWidth = 6.dp.toPx(), cap = StrokeCap.Round)
    }

    // Torso / Body Armor
    val shoulderY = baseY - bodyH + 10.dp.toPx()
    drawRoundRect(
        brush = Brush.verticalGradient(listOf(col, col.copy(alpha = 0.5f))),
        topLeft = Offset(cx - 12.dp.toPx(), shoulderY),
        size = Size(24.dp.toPx(), hipY - shoulderY + 4.dp.toPx()),
        cornerRadius = CornerRadius(6.dp.toPx())
    )
    if (hasArmor) {
        drawRoundRect(
            color = PureWhite.copy(alpha = 0.65f),
            topLeft = Offset(cx - 12.dp.toPx(), shoulderY),
            size = Size(24.dp.toPx(), 16.dp.toPx()),
            cornerRadius = CornerRadius(5.dp.toPx()),
            style = Stroke(2.dp.toPx())
        )
    }

    // Head & Helmet Visor
    val headCenter = Offset(cx + (if (actor.sprinting) 4.dp.toPx() * dir else 0f), shoulderY - 12.dp.toPx())
    drawCircle(col, radius = 11.dp.toPx(), center = headCenter)
    if (hasHelmet) {
        drawCircle(PureWhite.copy(alpha = 0.7f), radius = 12.dp.toPx(), center = headCenter, style = Stroke(2.dp.toPx()))
    }
    drawLine(ElectricCyan, Offset(headCenter.x + 2.dp.toPx() * dir, headCenter.y - 2.dp.toPx()), Offset(headCenter.x + 10.dp.toPx() * dir, headCenter.y - 2.dp.toPx()), strokeWidth = 3.dp.toPx(), cap = StrokeCap.Round)

    // Equipped Sword & Attack Arm
    val isPunching = actor.activeMove == CombatMoveKind.LEFT_PUNCH || actor.activeMove == CombatMoveKind.RIGHT_PUNCH || actor.activeMove == CombatMoveKind.HEAVY_PUNCH
    val isSlashing = actor.activeMove == CombatMoveKind.WEAPON_SLASH || actor.activeMove == CombatMoveKind.COUNTERATTACK || actor.activeMove == CombatMoveKind.SPECIAL_ATTACK || actor.activeMove == CombatMoveKind.JUMP_ATTACK
    val armReach = when {
        isPunching -> 34.dp.toPx()
        isSlashing -> 26.dp.toPx()
        else -> 14.dp.toPx()
    }
    val hand = Offset(cx + armReach * dir, shoulderY + (if (isSlashing) 2.dp.toPx() else 10.dp.toPx()))
    drawLine(col, Offset(cx + 6.dp.toPx() * dir, shoulderY + 6.dp.toPx()), hand, strokeWidth = 5.dp.toPx(), cap = StrokeCap.Round)

    val swordLen = (if (hasHeavySword) 36.dp else 26.dp).toPx()
    val swordTip = if (isSlashing) {
        Offset(hand.x + swordLen * dir, hand.y + 8.dp.toPx())
    } else {
        Offset(hand.x + 8.dp.toPx() * dir, hand.y - swordLen * 0.7f)
    }
    drawLine(bladeColor, hand, swordTip, strokeWidth = (if (hasHeavySword) 4.8.dp else 3.2.dp).toPx(), cap = StrokeCap.Round)
    val isFiring = actor.activeMove == CombatMoveKind.WEAPON_FIRE
    if (isSlashing) {
        drawArc(
            color = bladeColor.copy(alpha = 0.65f),
            startAngle = if (dir > 0) -60f else 120f,
            sweepAngle = 120f,
            useCenter = false,
            topLeft = Offset(cx - 10.dp.toPx(), shoulderY - 18.dp.toPx()),
            size = Size(58.dp.toPx(), 58.dp.toPx()),
            style = Stroke(4.dp.toPx())
        )
    }
    if (isFiring) {
        val beamEnd = Offset((cx + 220.dp.toPx() * dir).coerceIn(0f, size.width), shoulderY + 6.dp.toPx())
        drawLine(bladeColor, hand, beamEnd, strokeWidth = 5.5.dp.toPx(), cap = StrokeCap.Round)
        drawLine(PureWhite, hand, beamEnd, strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
    }

    // Shield Defense Aura
    if (actor.blocking) {
        val shieldW = if (hasHeavyShield) 16.dp.toPx() else 10.dp.toPx()
        val sx = cx + 22.dp.toPx() * dir
        drawRoundRect(
            color = ElectricCyan.copy(alpha = 0.35f),
            topLeft = Offset(sx - shieldW / 2f, shoulderY - 8.dp.toPx()),
            size = Size(shieldW, 48.dp.toPx()),
            cornerRadius = CornerRadius(6.dp.toPx())
        )
        drawRoundRect(
            color = ElectricCyan,
            topLeft = Offset(sx - shieldW / 2f, shoulderY - 8.dp.toPx()),
            size = Size(shieldW, 48.dp.toPx()),
            cornerRadius = CornerRadius(6.dp.toPx()),
            style = Stroke(2.5.dp.toPx())
        )
    }
    if (actor.counterWindowMs > 0) {
        drawCircle(AmberGold, radius = 38.dp.toPx(), center = Offset(cx, baseY - bodyH * 0.55f), style = Stroke(2.dp.toPx()))
    }
}
