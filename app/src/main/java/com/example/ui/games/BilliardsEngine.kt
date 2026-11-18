package com.example.ui.games

import androidx.compose.ui.graphics.toArgb
import com.example.domain.model.BotDifficulty
import com.example.domain.model.EquipmentKind
import com.example.domain.model.GraphicsQuality
import com.example.domain.model.UpgradeItem
import com.example.ui.games3d.Gl3dPrimitive
import com.example.ui.games3d.Gl3dSceneSnapshot
import com.example.ui.games3d.GlMeshShape
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

const val BILLIARDS_TABLE_W = 20f
const val BILLIARDS_TABLE_D = 10f
const val BILLIARDS_BALL_R = 0.34f

enum class BilliardsSpin(val titleAr: String, val titleEn: String, val followFactor: Float, val sideDeflectDeg: Float) {
    CENTER("توازن", "Center", 0f, 0f),
    TOPSPIN("تقدم أمامي", "Topspin", 0.35f, 0f),
    BACKSPIN("سحب خلفي", "Backspin", -0.45f, 0f),
    LEFT_ENGLISH("انحراف يسار", "Left Spin", 0.05f, -5.5f),
    RIGHT_ENGLISH("انحراف يمين", "Right Spin", 0.05f, 5.5f)
}

enum class BilliardsGroup { UNASSIGNED, SOLIDS, STRIPES }

data class PoolBall(
    val number: Int, // 0 = cue, 1..7 solids, 8 black, 9..15 stripes
    val x: Float,
    val z: Float,
    val vx: Float = 0f,
    val vz: Float = 0f,
    val pocketed: Boolean = false,
    val colorArgb: Long
)

data class BilliardsCosmetics(
    val cueNameAr: String = "عصا كلاسيكية",
    val cueNameEn: String = "Classic Maple Cue",
    val cueColorArgb: Long = 0xFFD7CCC8,
    val feltColorArgb: Long = 0xFF0E5A3E,
    val rimColorArgb: Long = 0xFF4E342E,
    val accuracyBonus: Float = 0f
)

data class BilliardsWorldState(
    val balls: List<PoolBall>,
    val isPlayerTurn: Boolean = true,
    val playerGroup: BilliardsGroup = BilliardsGroup.UNASSIGNED,
    val botGroup: BilliardsGroup = BilliardsGroup.UNASSIGNED,
    val playerPocketedCount: Int = 0,
    val botPocketedCount: Int = 0,
    val ballsMoving: Boolean = false,
    val shotCount: Int = 0,
    val lastEventAr: String = "وجّه العصا واضبط القوة ثم سدد!",
    val lastEventEn: String = "Aim the cue, adjust power & shoot!",
    val matchEnded: Boolean = false,
    val playerWon: Boolean = false,
    val timerSec: Int = 180,
    val subSecAccum: Float = 0f,
    val botThinkTimerSec: Float = 0f,
    val pocketedThisTurn: List<Int> = emptyList()
)

object BilliardsEngine {

    private val pocketPositions = listOf(
        -BILLIARDS_TABLE_W / 2f + 0.35f to -BILLIARDS_TABLE_D / 2f + 0.35f,
        0f to -BILLIARDS_TABLE_D / 2f + 0.2f,
        BILLIARDS_TABLE_W / 2f - 0.35f to -BILLIARDS_TABLE_D / 2f + 0.35f,
        -BILLIARDS_TABLE_W / 2f + 0.35f to BILLIARDS_TABLE_D / 2f - 0.35f,
        0f to BILLIARDS_TABLE_D / 2f - 0.2f,
        BILLIARDS_TABLE_W / 2f - 0.35f to BILLIARDS_TABLE_D / 2f - 0.35f
    )

    private val ballPalette = mapOf(
        0 to 0xFFF8FAFC,
        1 to 0xFFFACC15,
        2 to 0xFF2563EB,
        3 to 0xFFEF4444,
        4 to 0xFF7C3AED,
        5 to 0xFFF97316,
        6 to 0xFF16A34A,
        7 to 0xFF991B1B,
        8 to 0xFF111827,
        9 to 0xFFFDE047,
        10 to 0xFF60A5FA,
        11 to 0xFFF87171,
        12 to 0xFFA78BFA,
        13 to 0xFFFB923C,
        14 to 0xFF4ADE80,
        15 to 0xFFDC2626
    )

    fun resolveCosmetics(upgrades: List<UpgradeItem>, equalMode: Boolean): BilliardsCosmetics {
        if (equalMode) return BilliardsCosmetics()
        val cue = upgrades.firstOrNull { it.itemKind == EquipmentKind.BILLIARDS_CUE && it.equipped }
        val table = upgrades.firstOrNull { it.itemKind == EquipmentKind.BILLIARDS_TABLE && it.equipped }
        val accBonus = ((cue?.accuracyBonus ?: 0) + (cue?.currentLevel ?: 1) * 2) * 0.02f
        return BilliardsCosmetics(
            cueNameAr = cue?.nameAr ?: "عصا كلاسيكية",
            cueNameEn = cue?.nameEn ?: "Classic Maple Cue",
            cueColorArgb = parseHexToArgb(cue?.primaryColorHex, 0xFFD7CCC8),
            feltColorArgb = parseHexToArgb(table?.primaryColorHex, 0xFF0E5A3E),
            rimColorArgb = parseHexToArgb(table?.secondaryColorHex, 0xFF4E342E),
            accuracyBonus = accBonus
        )
    }

    private fun parseHexToArgb(hex: String?, fallback: Long): Long {
        if (hex.isNullOrBlank()) return fallback
        return try {
            val clean = hex.trim().removePrefix("#")
            when (clean.length) {
                6 -> ("FF$clean").toLong(16)
                8 -> clean.toLong(16)
                else -> fallback
            }
        } catch (_: Exception) { fallback }
    }

    fun createInitialWorld(): BilliardsWorldState {
        val list = ArrayList<PoolBall>(16)
        list += PoolBall(0, -5.6f, 0f, colorArgb = ballPalette[0]!!)
        val rackOrder = listOf(1, 9, 2, 10, 8, 3, 11, 4, 12, 5, 13, 6, 14, 7, 15)
        var idx = 0
        val startX = 4.2f
        val spacing = BILLIARDS_BALL_R * 2.12f
        for (row in 0..4) {
            for (col in 0..row) {
                val num = rackOrder[idx++]
                val x = startX + row * spacing * 0.87f
                val z = (col - row / 2f) * spacing
                list += PoolBall(num, x, z, colorArgb = ballPalette[num] ?: 0xFF35A9FF)
            }
        }
        return BilliardsWorldState(balls = list)
    }

    fun shootCueBall(
        world: BilliardsWorldState,
        aimAngleDeg: Float,
        powerNormalized: Float,
        spin: BilliardsSpin,
        cosmetics: BilliardsCosmetics
    ): BilliardsWorldState {
        if (world.ballsMoving || world.matchEnded) return world
        val clampedPower = powerNormalized.coerceIn(0.15f, 1.0f)
        val effectiveDeg = aimAngleDeg + spin.sideDeflectDeg * (1f - cosmetics.accuracyBonus.coerceAtMost(0.6f))
        val rad = effectiveDeg * PI.toFloat() / 180f
        val speed = (8.5f + clampedPower * 19.5f) * (1f + spin.followFactor * 0.15f)
        val updated = world.balls.map { b ->
            if (b.number == 0) {
                b.copy(
                    pocketed = false,
                    vx = cos(rad) * speed,
                    vz = sin(rad) * speed
                )
            } else b
        }
        return world.copy(
            balls = updated,
            ballsMoving = true,
            shotCount = world.shotCount + 1,
            pocketedThisTurn = emptyList(),
            lastEventAr = if (world.isPlayerTurn) "ضربة قوية!" else "الروبوت يسدد...",
            lastEventEn = if (world.isPlayerTurn) "Shot fired!" else "Bot taking shot..."
        )
    }

    fun computeBotShot(world: BilliardsWorldState, difficulty: BotDifficulty): Pair<Float, Float> {
        val cue = world.balls.firstOrNull { it.number == 0 && !it.pocketed } ?: return 0f to 0.7f
        val targets = world.balls.filter { b ->
            !b.pocketed && b.number != 0 && when (world.botGroup) {
                BilliardsGroup.SOLIDS -> b.number in 1..7
                BilliardsGroup.STRIPES -> b.number in 9..15
                BilliardsGroup.UNASSIGNED -> b.number != 8
            }
        }.ifEmpty {
            world.balls.filter { !it.pocketed && bIsEightOrValid(it) }
        }
        val target = targets.minByOrNull { hypot(it.x - cue.x, it.z - cue.z) } ?: return 0f to 0.65f
        val rawDeg = atan2(target.z - cue.z, target.x - cue.x) * 180f / PI.toFloat()
        val jitter = when (difficulty) {
            BotDifficulty.BEGINNER -> 6.5f
            BotDifficulty.INTERMEDIATE -> 3.0f
            BotDifficulty.ADVANCED -> 1.8f
            BotDifficulty.EXPERT -> 0.8f
        }
        val offset = ((world.shotCount % 3) - 1) * jitter
        return (rawDeg + offset) to 0.74f
    }

    private fun bIsEightOrValid(b: PoolBall): Boolean = b.number == 8

    fun stepWorld(
        world: BilliardsWorldState,
        dtSec: Float,
        difficulty: BotDifficulty,
        cosmetics: BilliardsCosmetics
    ): BilliardsWorldState {
        if (world.matchEnded) return world

        var newAccum = world.subSecAccum + dtSec
        var timer = world.timerSec
        while (newAccum >= 1f) {
            newAccum -= 1f
            timer = (timer - 1).coerceAtLeast(0)
        }
        if (timer <= 0) {
            val pWins = world.playerPocketedCount >= world.botPocketedCount
            return world.copy(
                timerSec = 0,
                matchEnded = true,
                playerWon = pWins,
                lastEventAr = if (pWins) "انتهى الوقت — فزت بعدد الكرات!" else "انتهى الوقت — فاز الخصم!",
                lastEventEn = if (pWins) "Time up — You win on pocketed balls!" else "Time up — Opponent wins!"
            )
        }

        // Bot thinking when it's bot's turn and balls stopped
        if (!world.isPlayerTurn && !world.ballsMoving) {
            val think = world.botThinkTimerSec + dtSec
            if (think >= 1.15f) {
                val (angle, power) = computeBotShot(world, difficulty)
                return shootCueBall(world.copy(botThinkTimerSec = 0f, timerSec = timer, subSecAccum = newAccum), angle, power, BilliardsSpin.CENTER, cosmetics)
            }
            return world.copy(botThinkTimerSec = think, timerSec = timer, subSecAccum = newAccum)
        }

        if (!world.ballsMoving) {
            return world.copy(timerSec = timer, subSecAccum = newAccum)
        }

        val mutable = world.balls.map { it.copy() }.toMutableList()
        val halfW = BILLIARDS_TABLE_W / 2f - BILLIARDS_BALL_R
        val halfD = BILLIARDS_TABLE_D / 2f - BILLIARDS_BALL_R
        val newlyPocketed = ArrayList<Int>()

        // Sub-steps for accurate elastic collisions
        val subSteps = 3
        val subDt = dtSec / subSteps
        repeat(subSteps) {
            for (i in mutable.indices) {
                val b = mutable[i]
                if (b.pocketed) continue
                var nx = b.x + b.vx * subDt
                var nz = b.z + b.vz * subDt
                var nvx = b.vx
                var nvz = b.vz

                // Rail bounce
                if (nx < -halfW) { nx = -halfW; nvx = -nvx * 0.86f }
                if (nx > halfW) { nx = halfW; nvx = -nvx * 0.86f }
                if (nz < -halfD) { nz = -halfD; nvz = -nvz * 0.86f }
                if (nz > halfD) { nz = halfD; nvz = -nvz * 0.86f }

                mutable[i] = b.copy(x = nx, z = nz, vx = nvx, vz = nvz)
            }

            // Ball-to-ball elastic collisions
            val minDist = BILLIARDS_BALL_R * 2f
            for (i in 0 until mutable.size) {
                val a = mutable[i]
                if (a.pocketed) continue
                for (j in i + 1 until mutable.size) {
                    val b = mutable[j]
                    if (b.pocketed) continue
                    val dx = b.x - a.x
                    val dz = b.z - a.z
                    val dist = hypot(dx, dz)
                    if (dist > 0.0001f && dist < minDist) {
                        val nx = dx / dist
                        val nz = dz / dist
                        val overlap = (minDist - dist) * 0.5f
                        mutable[i] = mutable[i].copy(x = a.x - nx * overlap, z = a.z - nz * overlap)
                        mutable[j] = mutable[j].copy(x = b.x + nx * overlap, z = b.z + nz * overlap)

                        val rvx = b.vx - a.vx
                        val rvz = b.vz - a.vz
                        val velAlongNormal = rvx * nx + rvz * nz
                        if (velAlongNormal < 0f) {
                            val impulse = -0.96f * velAlongNormal
                            mutable[i] = mutable[i].copy(vx = mutable[i].vx - impulse * nx, vz = mutable[i].vz - impulse * nz)
                            mutable[j] = mutable[j].copy(vx = mutable[j].vx + impulse * nx, vz = mutable[j].vz + impulse * nz)
                        }
                    }
                }
            }

            // Pocket detection
            for (i in mutable.indices) {
                val b = mutable[i]
                if (b.pocketed) continue
                val inPocket = pocketPositions.any { (px, pz) -> hypot(b.x - px, b.z - pz) < 0.78f }
                if (inPocket) {
                    mutable[i] = b.copy(pocketed = true, vx = 0f, vz = 0f)
                    newlyPocketed += b.number
                }
            }
        }

        // Friction decay
        val friction = (1f - 1.38f * dtSec).coerceIn(0.85f, 0.995f)
        var anyMoving = false
        for (i in mutable.indices) {
            val b = mutable[i]
            if (b.pocketed) continue
            val vx = b.vx * friction
            val vz = b.vz * friction
            val spd = hypot(vx, vz)
            if (spd < 0.22f) {
                mutable[i] = b.copy(vx = 0f, vz = 0f)
            } else {
                mutable[i] = b.copy(vx = vx, vz = vz)
                anyMoving = true
            }
        }

        val allPocketedThisTurn = (world.pocketedThisTurn + newlyPocketed).distinct()
        var pCount = world.playerPocketedCount
        var bCount = world.botPocketedCount
        newlyPocketed.filter { it != 0 && it != 8 }.forEach {
            if (world.isPlayerTurn) pCount++ else bCount++
        }

        var nextPlayerGroup = world.playerGroup
        var nextBotGroup = world.botGroup
        if (nextPlayerGroup == BilliardsGroup.UNASSIGNED) {
            val firstObj = newlyPocketed.firstOrNull { it != 0 && it != 8 }
            if (firstObj != null) {
                val solid = firstObj in 1..7
                if (world.isPlayerTurn) {
                    nextPlayerGroup = if (solid) BilliardsGroup.SOLIDS else BilliardsGroup.STRIPES
                    nextBotGroup = if (solid) BilliardsGroup.STRIPES else BilliardsGroup.SOLIDS
                } else {
                    nextBotGroup = if (solid) BilliardsGroup.SOLIDS else BilliardsGroup.STRIPES
                    nextPlayerGroup = if (solid) BilliardsGroup.STRIPES else BilliardsGroup.SOLIDS
                }
            }
        }

        // Check 8-ball sunk
        val eightSunk = 8 in newlyPocketed
        if (eightSunk) {
            val activeGroup = if (world.isPlayerTurn) nextPlayerGroup else nextBotGroup
            val remainingOwn = when (activeGroup) {
                BilliardsGroup.SOLIDS -> mutable.count { !it.pocketed && it.number in 1..7 }
                BilliardsGroup.STRIPES -> mutable.count { !it.pocketed && it.number in 9..15 }
                BilliardsGroup.UNASSIGNED -> 7
            }
            val turnMakerWins = remainingOwn == 0 && 0 !in allPocketedThisTurn
            val playerWon = if (world.isPlayerTurn) turnMakerWins else !turnMakerWins
            return world.copy(
                balls = mutable,
                ballsMoving = false,
                playerGroup = nextPlayerGroup,
                botGroup = nextBotGroup,
                playerPocketedCount = pCount,
                botPocketedCount = bCount,
                matchEnded = true,
                playerWon = playerWon,
                timerSec = timer,
                subSecAccum = newAccum,
                lastEventAr = if (playerWon) "كرة 8 قانونية! انتصار!" else "خطأ كرة 8 مبكرة!",
                lastEventEn = if (playerWon) "Clean 8-Ball Pocket! Victory!" else "Early 8-Ball Foul!"
            )
        }

        // Turn resolution once balls stop rolling
        var nextTurn = world.isPlayerTurn
        var eventAr = world.lastEventAr
        var eventEn = world.lastEventEn
        if (!anyMoving) {
            val scratched = 0 in allPocketedThisTurn
            if (scratched) {
                // Respawn cue ball at head spot
                val cueIdx = mutable.indexOfFirst { it.number == 0 }
                if (cueIdx >= 0) {
                    mutable[cueIdx] = mutable[cueIdx].copy(x = -5.6f, z = 0f, vx = 0f, vz = 0f, pocketed = false)
                }
                nextTurn = !world.isPlayerTurn
                eventAr = "خطأ سقوط الكرة البيضاء — انتقال الدور"
                eventEn = "Scratch foul — Turn switched"
            } else {
                val pocketedScored = allPocketedThisTurn.any { it != 0 && it != 8 }
                nextTurn = if (pocketedScored) world.isPlayerTurn else !world.isPlayerTurn
                eventAr = if (nextTurn) "دورك للتسديد" else "دور روبوت البلياردو"
                eventEn = if (nextTurn) "Your Turn to Shoot" else "Bot Turn"
            }
        }

        return world.copy(
            balls = mutable,
            isPlayerTurn = nextTurn,
            playerGroup = nextPlayerGroup,
            botGroup = nextBotGroup,
            playerPocketedCount = pCount,
            botPocketedCount = bCount,
            ballsMoving = anyMoving,
            pocketedThisTurn = if (anyMoving) allPocketedThisTurn else emptyList(),
            lastEventAr = eventAr,
            lastEventEn = eventEn,
            timerSec = timer,
            subSecAccum = newAccum
        )
    }

    fun mapTo3dScene(
        world: BilliardsWorldState,
        aimAngleDeg: Float,
        powerNormalized: Float,
        cosmetics: BilliardsCosmetics,
        quality: GraphicsQuality,
        overheadView: Boolean
    ): Gl3dSceneSnapshot {
        val prims = ArrayList<Gl3dPrimitive>(40)

        // 6 dark pocket rings
        pocketPositions.forEach { (px, pz) ->
            prims += Gl3dPrimitive(GlMeshShape.CYLINDER, px, 0.04f, pz, 1.15f, 0.08f, 1.15f, colorArgb = 0xFF07090E, castShadow = false)
        }

        // Pool balls in 3D
        world.balls.filter { !it.pocketed }.forEach { b ->
            prims += Gl3dPrimitive(
                shape = GlMeshShape.SPHERE,
                x = b.x,
                y = BILLIARDS_BALL_R,
                z = b.z,
                sx = BILLIARDS_BALL_R * 2f,
                sy = BILLIARDS_BALL_R * 2f,
                sz = BILLIARDS_BALL_R * 2f,
                colorArgb = b.colorArgb,
                emissiveBoost = if (b.number == 0) 0.18f else 0.08f
            )
            // Stripe band indicator for balls 9..15
            if (b.number in 9..15) {
                prims += Gl3dPrimitive(
                    shape = GlMeshShape.CYLINDER,
                    x = b.x,
                    y = BILLIARDS_BALL_R,
                    z = b.z,
                    sx = BILLIARDS_BALL_R * 2.04f,
                    sy = BILLIARDS_BALL_R * 0.72f,
                    sz = BILLIARDS_BALL_R * 2.04f,
                    colorArgb = 0xFFF8FAFC,
                    emissiveBoost = 0.05f,
                    castShadow = false
                )
            }
        }

        // Cue stick & laser aim line when waiting for shot
        val cue = world.balls.firstOrNull { it.number == 0 && !it.pocketed }
        if (cue != null && !world.ballsMoving && world.isPlayerTurn) {
            val rad = aimAngleDeg * PI.toFloat() / 180f
            val pullDist = 0.8f + powerNormalized * 1.6f
            val stickLen = 5.4f
            val stickCenterX = cue.x - cos(rad) * (pullDist + stickLen * 0.5f)
            val stickCenterZ = cue.z - sin(rad) * (pullDist + stickLen * 0.5f)
            prims += Gl3dPrimitive(
                shape = GlMeshShape.CYLINDER,
                x = stickCenterX,
                y = BILLIARDS_BALL_R + 0.16f,
                z = stickCenterZ,
                sx = 0.14f,
                sy = stickLen,
                sz = 0.14f,
                rotY = -aimAngleDeg,
                rotZ = 90f,
                colorArgb = cosmetics.cueColorArgb,
                emissiveBoost = 0.15f
            )
            // Aim trajectory dots
            for (step in 1..4) {
                val ax = cue.x + cos(rad) * (step * 1.15f)
                val az = cue.z + sin(rad) * (step * 1.15f)
                if (ax in (-BILLIARDS_TABLE_W / 2f + 0.4f)..(BILLIARDS_TABLE_W / 2f - 0.4f) &&
                    az in (-BILLIARDS_TABLE_D / 2f + 0.4f)..(BILLIARDS_TABLE_D / 2f - 0.4f)
                ) {
                    prims += Gl3dPrimitive(
                        shape = GlMeshShape.SPHERE,
                        x = ax, y = 0.12f, z = az,
                        sx = 0.14f, sy = 0.14f, sz = 0.14f,
                        colorArgb = 0xFF22D3EE, emissiveBoost = 0.75f, castShadow = false
                    )
                }
            }
        }

        return Gl3dSceneSnapshot(
            camX = if (overheadView) 0f else -2f,
            camY = if (overheadView) 21f else 13.5f,
            camZ = if (overheadView) 4.5f else 12.8f,
            targetX = 0f,
            targetY = 0f,
            targetZ = 0f,
            fovDeg = 44f,
            bgColorArgb = 0xFF0E131F,
            floorColorArgb = cosmetics.feltColorArgb,
            floorAccentArgb = cosmetics.rimColorArgb,
            floorWidth = BILLIARDS_TABLE_W,
            floorDepth = BILLIARDS_TABLE_D,
            quality = quality,
            primitives = prims
        )
    }
}
