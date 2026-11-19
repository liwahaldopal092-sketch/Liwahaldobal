package com.example.ui.games3d

import androidx.compose.ui.graphics.toArgb
import com.example.domain.model.*
import com.example.ui.games.*
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

object Combat3dSceneMappers {

    private fun hexToArgb(hex: String, fallback: Long): Long =
        try {
            val clean = hex.trim().removePrefix("#")
            when (clean.length) {
                6 -> ("FF$clean").toLong(16)
                8 -> clean.toLong(16)
                else -> fallback
            }
        } catch (_: Exception) { fallback }

    fun mapUpgradeItemPreviewTo3d(
        item: UpgradeItem,
        quality: GraphicsQuality
    ): Gl3dSceneSnapshot {
        val primary = hexToArgb(item.primaryColorHex, 0xFF35A9FF)
        val secondary = hexToArgb(item.secondaryColorHex, 0xFF7665F5)
        val arch = item.resolvedWeaponArchetype()
        val prims = ArrayList<Gl3dPrimitive>(16)

        // Turntable pedestal
        prims += Gl3dPrimitive(GlMeshShape.CYLINDER, 0f, 0.25f, 0f, 4.6f, 0.45f, 4.6f, colorArgb = 0xFF1E293B, emissiveBoost = 0.08f)
        prims += Gl3dPrimitive(GlMeshShape.CYLINDER, 0f, 0.50f, 0f, 4.2f, 0.08f, 4.2f, colorArgb = secondary, emissiveBoost = 0.35f, castShadow = false)

        when {
            item.itemKind.isTankItem -> {
                prims += Gl3dPrimitive(GlMeshShape.CUBE, 0f, 0.88f, 0f, 3.0f, 0.65f, 2.2f, colorArgb = 0xFF111827)
                prims += Gl3dPrimitive(GlMeshShape.CUBE, 0f, 1.38f, 0f, 2.7f, 0.72f, 1.7f, colorArgb = primary, emissiveBoost = 0.16f)
                prims += Gl3dPrimitive(GlMeshShape.CYLINDER, 0f, 2.02f, 0f, 1.5f, 0.58f, 1.5f, colorArgb = secondary, emissiveBoost = 0.22f)
                when (arch) {
                    WeaponArchetype.MACHINE_GUN, WeaponArchetype.HEAVY_MG -> {
                        val spreadZ = if (arch == WeaponArchetype.HEAVY_MG) 0.26f else 0.16f
                        prims += Gl3dPrimitive(GlMeshShape.CUBE, 1.6f, 2.05f, -spreadZ, 2.4f, 0.16f, 0.16f, colorArgb = 0xFFE2E8F0, emissiveBoost = 0.25f)
                        prims += Gl3dPrimitive(GlMeshShape.CUBE, 1.6f, 2.05f, spreadZ, 2.4f, 0.16f, 0.16f, colorArgb = 0xFFE2E8F0, emissiveBoost = 0.25f)
                    }
                    WeaponArchetype.LASER_CANNON, WeaponArchetype.LASER_WEAPON -> {
                        prims += Gl3dPrimitive(GlMeshShape.CUBE, 1.7f, 2.05f, 0f, 2.8f, 0.22f, 0.28f, colorArgb = secondary, emissiveBoost = 0.75f)
                        prims += Gl3dPrimitive(GlMeshShape.SPHERE, 3.1f, 2.05f, 0f, 0.35f, 0.35f, 0.35f, colorArgb = 0xFF22D3EE, emissiveBoost = 0.9f, castShadow = false)
                    }
                    WeaponArchetype.ROCKET_LAUNCHER -> {
                        prims += Gl3dPrimitive(GlMeshShape.CUBE, 0.4f, 2.35f, 0f, 1.5f, 0.65f, 1.2f, colorArgb = 0xFFF59E0B, emissiveBoost = 0.3f)
                    }
                    else -> {
                        prims += Gl3dPrimitive(GlMeshShape.CUBE, 1.75f, 2.05f, 0f, 2.6f, 0.26f, 0.26f, colorArgb = 0xFFE2E8F0, emissiveBoost = 0.2f)
                    }
                }
                if (item.id.contains("scope") || item.id.contains("aim") || item.itemKind == EquipmentKind.TANK_EQUIPMENT) {
                    prims += Gl3dPrimitive(GlMeshShape.CYLINDER, 0.35f, 2.45f, 0.35f, 0.32f, 0.32f, 0.6f, colorArgb = 0xFFEF4444, emissiveBoost = 0.65f)
                    prims += Gl3dPrimitive(GlMeshShape.CUBE, 2.4f, 2.05f, 0.3f, 2.8f, 0.05f, 0.05f, colorArgb = 0xFFEF4444, emissiveBoost = 0.95f, castShadow = false)
                }
            }

            item.itemKind.isMissileItem -> {
                prims += Gl3dPrimitive(GlMeshShape.CYLINDER, 0f, 1.85f, 0f, 1.0f, 3.0f, 1.0f, rotZ = 90f, colorArgb = primary, emissiveBoost = 0.25f)
                prims += Gl3dPrimitive(GlMeshShape.CUBE, -0.2f, 1.85f, 0f, 1.0f, 0.18f, 3.2f, colorArgb = 0xFFE2E8F0, emissiveBoost = 0.18f)
                prims += Gl3dPrimitive(GlMeshShape.SPHERE, -1.7f, 1.85f, 0f, 0.65f, 0.65f, 0.65f, colorArgb = secondary, emissiveBoost = 0.85f, castShadow = false)
                prims += Gl3dPrimitive(GlMeshShape.CUBE, 0.4f, 1.75f, -1.1f, 1.3f, 0.22f, 0.22f, colorArgb = secondary, emissiveBoost = 0.45f)
                prims += Gl3dPrimitive(GlMeshShape.CUBE, 0.4f, 1.75f, 1.1f, 1.3f, 0.22f, 0.22f, colorArgb = secondary, emissiveBoost = 0.45f)
            }

            item.itemKind.isCombatItem -> {
                when (item.itemKind) {
                    EquipmentKind.COMBAT_SHIELD -> {
                        prims += Gl3dPrimitive(GlMeshShape.CUBE, 0f, 2.05f, 0f, 0.36f, 2.5f, 1.9f, colorArgb = primary, emissiveBoost = 0.35f)
                        prims += Gl3dPrimitive(GlMeshShape.SPHERE, 0.22f, 2.05f, 0f, 0.7f, 0.7f, 0.3f, colorArgb = secondary, emissiveBoost = 0.65f)
                    }
                    EquipmentKind.COMBAT_HELMET -> {
                        prims += Gl3dPrimitive(GlMeshShape.SPHERE, 0f, 2.0f, 0f, 1.75f, 1.85f, 1.75f, colorArgb = primary, emissiveBoost = 0.25f)
                        prims += Gl3dPrimitive(GlMeshShape.CUBE, 0.7f, 2.05f, 0f, 0.65f, 0.35f, 1.35f, colorArgb = secondary, emissiveBoost = 0.75f)
                    }
                    EquipmentKind.COMBAT_ARMOR -> {
                        prims += Gl3dPrimitive(GlMeshShape.CUBE, 0f, 1.9f, 0f, 1.35f, 2.1f, 1.75f, colorArgb = primary, emissiveBoost = 0.22f)
                        prims += Gl3dPrimitive(GlMeshShape.CUBE, 0f, 2.75f, -1.0f, 0.75f, 0.55f, 0.65f, colorArgb = secondary, emissiveBoost = 0.4f)
                        prims += Gl3dPrimitive(GlMeshShape.CUBE, 0f, 2.75f, 1.0f, 0.75f, 0.55f, 0.65f, colorArgb = secondary, emissiveBoost = 0.4f)
                    }
                    else -> {
                        // Blade or energy blaster
                        prims += Gl3dPrimitive(GlMeshShape.CUBE, -0.7f, 1.9f, 0f, 0.9f, 0.32f, 0.32f, colorArgb = 0xFFCBD5E1, emissiveBoost = 0.15f)
                        prims += Gl3dPrimitive(GlMeshShape.CUBE, 0.85f, 1.9f, 0f, 2.7f, 0.26f, 0.34f, colorArgb = primary, emissiveBoost = 0.65f)
                        prims += Gl3dPrimitive(GlMeshShape.SPHERE, 2.25f, 1.9f, 0f, 0.4f, 0.4f, 0.4f, colorArgb = secondary, emissiveBoost = 0.9f, castShadow = false)
                    }
                }
            }

            item.itemKind.isColorClashItem -> {
                if (item.itemKind == EquipmentKind.COLOR_CLASH_TURRET) {
                    prims += Gl3dPrimitive(GlMeshShape.CYLINDER, 0f, 1.45f, 0f, 1.6f, 1.9f, 1.6f, colorArgb = primary, emissiveBoost = 0.25f)
                    prims += Gl3dPrimitive(GlMeshShape.SPHERE, 0f, 2.55f, 0f, 1.1f, 1.1f, 1.1f, colorArgb = secondary, emissiveBoost = 0.6f)
                } else {
                    prims += Gl3dPrimitive(GlMeshShape.CUBE, 0f, 1.6f, 0f, 1.9f, 1.2f, 1.4f, colorArgb = primary, emissiveBoost = 0.25f)
                    prims += Gl3dPrimitive(GlMeshShape.CUBE, 1.4f, 1.85f, 0f, 2.1f, 0.32f, 0.32f, colorArgb = secondary, emissiveBoost = 0.7f)
                }
            }

            else -> {
                // Billiards Cue / Felt / Ball Set
                prims += Gl3dPrimitive(GlMeshShape.CUBE, 0f, 1.1f, 0f, 3.8f, 0.28f, 2.2f, colorArgb = primary, emissiveBoost = 0.15f)
                prims += Gl3dPrimitive(GlMeshShape.CYLINDER, 0f, 1.55f, 0f, 0.16f, 3.6f, 0.16f, rotZ = 82f, colorArgb = secondary, emissiveBoost = 0.35f)
                prims += Gl3dPrimitive(GlMeshShape.SPHERE, -0.8f, 1.48f, 0.4f, 0.45f, 0.45f, 0.45f, colorArgb = 0xFFFFFFFF, emissiveBoost = 0.3f)
                prims += Gl3dPrimitive(GlMeshShape.SPHERE, 0.6f, 1.48f, -0.3f, 0.45f, 0.45f, 0.45f, colorArgb = 0xFFF59E0B, emissiveBoost = 0.3f)
            }
        }

        return Gl3dSceneSnapshot(
            camX = 0f, camY = 4.6f, camZ = 7.4f,
            targetX = 0f, targetY = 1.55f, targetZ = 0f,
            fovDeg = 42f,
            bgColorArgb = 0xFF0A0F1E,
            floorColorArgb = 0xFF141B2D,
            floorAccentArgb = secondary,
            floorWidth = 10f,
            floorDepth = 10f,
            quality = quality,
            primitives = prims
        )
    }

    fun mapTankWorldTo3d(
        world: TankWorldState,
        stats: TankEffectiveStats,
        env: TankEnvironment,
        quality: GraphicsQuality,
        fx: FxWorldState,
        overviewZoom: Boolean
    ): Gl3dSceneSnapshot {
        val floorW = 32f
        val floorD = 19.2f
        fun to3dX(wx: Float) = (wx / TANK_WORLD_W - 0.5f) * floorW
        fun to3dZ(wy: Float) = (wy / TANK_WORLD_H - 0.5f) * floorD

        val prims = ArrayList<Gl3dPrimitive>(72)

        val coverPts = listOf(-6.5f to -4.2f, -6.5f to 4.2f, 0f to 0f, 6.5f to -4.2f, 6.5f to 4.2f)
        coverPts.forEach { (cx, cz) ->
            prims += Gl3dPrimitive(GlMeshShape.CUBE, cx, 0.7f, cz, 2.2f, 1.4f, 1.8f, colorArgb = 0xFF334155)
            prims += Gl3dPrimitive(GlMeshShape.CUBE, cx, 1.42f, cz, 2.3f, 0.12f, 1.9f, colorArgb = env.gridColor.toArgb().toLong() and 0xFFFFFFFFL, emissiveBoost = 0.25f, castShadow = false)
        }

        fun addTank(
            actor: TankActor,
            bodyArgb: Long,
            accentArgb: Long,
            weaponArch: WeaponArchetype,
            hasScope: Boolean,
            hasLaserAim: Boolean
        ) {
            val tx = to3dX(actor.x)
            val tz = to3dZ(actor.y)
            val flashBoost = if (actor.hitFlashMs > 0) 0.55f else 0f
            prims += Gl3dPrimitive(GlMeshShape.CUBE, tx, 0.32f, tz, 2.5f, 0.55f, 1.9f, rotY = -actor.hullAngleDeg, colorArgb = 0xFF1E293B)
            prims += Gl3dPrimitive(GlMeshShape.CUBE, tx, 0.72f, tz, 2.2f, 0.62f, 1.45f, rotY = -actor.hullAngleDeg, colorArgb = bodyArgb, emissiveBoost = flashBoost)
            prims += Gl3dPrimitive(GlMeshShape.CYLINDER, tx, 1.25f, tz, 1.25f, 0.48f, 1.25f, rotY = -actor.turretAngleDeg, colorArgb = accentArgb, emissiveBoost = 0.15f + flashBoost)
            val rad = actor.turretAngleDeg * PI.toFloat() / 180f
            val bx = tx + cos(rad) * (1.25f - actor.recoilPx * 0.02f)
            val bz = tz + sin(rad) * (1.25f - actor.recoilPx * 0.02f)

            when (weaponArch) {
                WeaponArchetype.MACHINE_GUN, WeaponArchetype.HEAVY_MG -> {
                    val perpX = -sin(rad) * 0.22f
                    val perpZ = cos(rad) * 0.22f
                    prims += Gl3dPrimitive(GlMeshShape.CUBE, bx + perpX, 1.28f, bz + perpZ, 1.9f, 0.14f, 0.14f, rotY = -actor.turretAngleDeg, colorArgb = 0xFFE2E8F0, emissiveBoost = 0.25f)
                    prims += Gl3dPrimitive(GlMeshShape.CUBE, bx - perpX, 1.28f, bz - perpZ, 1.9f, 0.14f, 0.14f, rotY = -actor.turretAngleDeg, colorArgb = 0xFFE2E8F0, emissiveBoost = 0.25f)
                }
                WeaponArchetype.LASER_CANNON, WeaponArchetype.LASER_WEAPON -> {
                    prims += Gl3dPrimitive(GlMeshShape.CUBE, bx, 1.28f, bz, 2.2f, 0.22f, 0.28f, rotY = -actor.turretAngleDeg, colorArgb = accentArgb, emissiveBoost = 0.75f)
                }
                WeaponArchetype.ROCKET_LAUNCHER -> {
                    prims += Gl3dPrimitive(GlMeshShape.CUBE, tx + cos(rad) * 0.35f, 1.52f, tz + sin(rad) * 0.35f, 1.2f, 0.42f, 0.95f, rotY = -actor.turretAngleDeg, colorArgb = 0xFFF59E0B, emissiveBoost = 0.35f)
                }
                else -> {
                    prims += Gl3dPrimitive(GlMeshShape.CUBE, bx, 1.28f, bz, 1.9f, 0.2f, 0.22f, rotY = -actor.turretAngleDeg, colorArgb = 0xFFE2E8F0, emissiveBoost = 0.2f)
                }
            }

            if (hasScope) {
                prims += Gl3dPrimitive(GlMeshShape.CYLINDER, tx + cos(rad) * 0.25f, 1.62f, tz + sin(rad) * 0.25f, 0.28f, 0.26f, 0.28f, colorArgb = 0xFF22D3EE, emissiveBoost = 0.6f)
            }
            if (hasLaserAim) {
                val lx = tx + cos(rad) * 4.5f
                val lz = tz + sin(rad) * 4.5f
                prims += Gl3dPrimitive(GlMeshShape.CUBE, lx, 1.28f, lz, 6.2f, 0.04f, 0.04f, rotY = -actor.turretAngleDeg, colorArgb = 0xFFEF4444, emissiveBoost = 0.95f, castShadow = false)
            }
        }

        val pPrimary = hexToArgb(stats.primaryColorHex, 0xFF22D3EE)
        val pAccent = hexToArgb(stats.secondaryColorHex, 0xFF7665F5)
        addTank(world.player, pPrimary, pAccent, stats.weaponArchetype, stats.hasScope, stats.hasLaserAim)
        addTank(world.enemy, 0xFFEF4444, 0xFFF59E0B, WeaponArchetype.CANNON, hasScope = false, hasLaserAim = false)

        world.shells.forEach { sh ->
            prims += Gl3dPrimitive(
                shape = GlMeshShape.SPHERE,
                x = to3dX(sh.x),
                y = 1.25f,
                z = to3dZ(sh.y),
                sx = if (sh.isEmp) 0.55f else 0.36f,
                sy = if (sh.isEmp) 0.55f else 0.36f,
                sz = if (sh.isEmp) 0.55f else 0.36f,
                colorArgb = sh.color.toArgb().toLong() and 0xFFFFFFFFL,
                emissiveBoost = 0.7f
            )
        }

        fx.particles.take(30).forEach { pt ->
            val px = (pt.x / TANK_WORLD_W - 0.5f) * floorW
            val pz = (pt.y / TANK_WORLD_H - 0.5f) * floorD
            val lifeAlpha = (pt.life / pt.maxLife.coerceAtLeast(0.01f)).coerceIn(0.1f, 1f)
            val rad = (0.18f + (1f - lifeAlpha) * 0.45f).coerceAtMost(0.7f)
            prims += Gl3dPrimitive(
                shape = GlMeshShape.SPHERE,
                x = px, y = 1.0f + (1f - lifeAlpha) * 1.3f, z = pz,
                sx = rad, sy = rad, sz = rad,
                colorArgb = pt.color.toArgb().toLong() and 0xFFFFFFFFL,
                emissiveBoost = 0.8f,
                castShadow = false
            )
        }

        val focusX = if (overviewZoom) 0f else to3dX(world.player.x) * 0.45f
        val focusZ = if (overviewZoom) 0f else to3dZ(world.player.y) * 0.35f
        return Gl3dSceneSnapshot(
            camX = focusX,
            camY = if (overviewZoom) 22f else 15.5f,
            camZ = focusZ + if (overviewZoom) 20f else 16.5f,
            targetX = focusX,
            targetY = 0.6f,
            targetZ = focusZ,
            fovDeg = 46f,
            bgColorArgb = env.groundTop.toArgb().toLong() and 0xFFFFFFFFL,
            floorColorArgb = env.groundBottom.toArgb().toLong() and 0xFFFFFFFFL,
            floorAccentArgb = env.gridColor.toArgb().toLong() and 0xFFFFFFFFL,
            floorWidth = floorW,
            floorDepth = floorD,
            quality = quality,
            primitives = prims
        )
    }

    fun mapArenaFightTo3d(
        world: ArenaWorldState,
        stats: CombatEffectiveStats,
        style: CyberFighterStyle,
        stage: ArenaStageTheme,
        quality: GraphicsQuality,
        fx: FxWorldState
    ): Gl3dSceneSnapshot {
        val arenaW = 24f
        val arenaD = 12f
        val prims = ArrayList<Gl3dPrimitive>(56)

        listOf(-10f to -4.8f, 10f to -4.8f, -10f to 4.8f, 10f to 4.8f).forEach { (cx, cz) ->
            prims += Gl3dPrimitive(GlMeshShape.CYLINDER, cx, 2.2f, cz, 1.0f, 4.4f, 1.0f, colorArgb = 0xFF283044)
            prims += Gl3dPrimitive(GlMeshShape.CUBE, cx, 4.6f, cz, 1.3f, 0.3f, 1.3f, colorArgb = stage.floorEdge.toArgb().toLong() and 0xFFFFFFFFL, emissiveBoost = 0.45f)
        }

        fun addFighter(
            actor: FighterActor,
            bodyHex: Long,
            bladeHex: Long,
            isPlayer: Boolean,
            hasArmor: Boolean,
            hasHelmet: Boolean,
            hasLaserAim: Boolean
        ) {
            val fx3 = (actor.x - 0.5f) * 18f
            val fy3 = (actor.yOffset * 10f).coerceAtLeast(0f)
            val crouchScale = if (actor.crouching) 0.68f else 1f
            val flash = if (actor.hitFlashMs > 0) 0.6f else 0f
            val dir = actor.facing.toFloat()

            prims += Gl3dPrimitive(GlMeshShape.CUBE, fx3 - 0.32f * dir, 0.7f * crouchScale + fy3, -0.35f, 0.45f, 1.3f * crouchScale, 0.45f, colorArgb = 0xFF1E293B)
            prims += Gl3dPrimitive(GlMeshShape.CUBE, fx3 + 0.32f * dir, 0.7f * crouchScale + fy3, 0.35f, 0.45f, 1.3f * crouchScale, 0.45f, colorArgb = 0xFF1E293B)
            prims += Gl3dPrimitive(GlMeshShape.CUBE, fx3, 1.95f * crouchScale + fy3, 0f, 0.95f, 1.45f * crouchScale, 1.15f, colorArgb = bodyHex, emissiveBoost = 0.1f + flash)
            if (hasArmor) {
                prims += Gl3dPrimitive(GlMeshShape.CUBE, fx3, 2.45f * crouchScale + fy3, -0.75f, 0.55f, 0.42f, 0.45f, colorArgb = bladeHex, emissiveBoost = 0.3f)
                prims += Gl3dPrimitive(GlMeshShape.CUBE, fx3, 2.45f * crouchScale + fy3, 0.75f, 0.55f, 0.42f, 0.45f, colorArgb = bladeHex, emissiveBoost = 0.3f)
            }
            prims += Gl3dPrimitive(GlMeshShape.SPHERE, fx3, 3.05f * crouchScale + fy3, 0f, 0.78f, 0.78f, 0.78f, colorArgb = 0xFFE2E8F0, emissiveBoost = flash)
            if (hasHelmet) {
                prims += Gl3dPrimitive(GlMeshShape.CUBE, fx3 + dir * 0.25f, 3.08f * crouchScale + fy3, 0f, 0.55f, 0.22f, 0.68f, colorArgb = bladeHex, emissiveBoost = 0.7f)
            }
            val lunge = if (actor.activeMove != CombatMoveKind.IDLE) 1.3f else 0.55f
            prims += Gl3dPrimitive(GlMeshShape.CUBE, fx3 + dir * lunge, 2.0f * crouchScale + fy3, 0.7f, if (actor.activeMove == CombatMoveKind.WEAPON_SLASH) 2.2f else 1.25f, 0.18f, 0.18f, colorArgb = bladeHex, emissiveBoost = 0.65f)
            if (actor.activeMove == CombatMoveKind.WEAPON_FIRE) {
                prims += Gl3dPrimitive(GlMeshShape.CUBE, fx3 + dir * 4.5f, 2.05f * crouchScale + fy3, 0f, 7.2f, 0.24f, 0.24f, colorArgb = bladeHex, emissiveBoost = 0.95f, castShadow = false)
            } else if (hasLaserAim && isPlayer) {
                prims += Gl3dPrimitive(GlMeshShape.CUBE, fx3 + dir * 3.0f, 2.05f * crouchScale + fy3, 0.5f, 4.4f, 0.04f, 0.04f, colorArgb = 0xFFEF4444, emissiveBoost = 0.9f, castShadow = false)
            }
            if (actor.blocking) {
                prims += Gl3dPrimitive(GlMeshShape.CUBE, fx3 + dir * 0.85f, 2.0f * crouchScale + fy3, 0f, 0.25f, 1.7f, 1.4f, colorArgb = if (isPlayer) 0xFF22D3EE else 0xFFF59E0B, emissiveBoost = 0.4f)
            }
        }

        addFighter(
            actor = world.player,
            bodyHex = style.accent.toArgb().toLong() and 0xFFFFFFFFL,
            bladeHex = hexToArgb(stats.bladeHex, 0xFF22D3EE),
            isPlayer = true,
            hasArmor = stats.hasArmorPlate,
            hasHelmet = stats.hasHelmet,
            hasLaserAim = stats.hasLaserAim
        )
        addFighter(
            actor = world.enemy,
            bodyHex = 0xFFEF4444,
            bladeHex = 0xFFF59E0B,
            isPlayer = false,
            hasArmor = true,
            hasHelmet = true,
            hasLaserAim = false
        )

        fx.rings.forEach { sw ->
            val sx3 = (sw.x / 1000f - 0.5f) * 18f
            prims += Gl3dPrimitive(GlMeshShape.CYLINDER, sx3, 0.25f, 0f, 2.5f, 0.15f, 2.5f, colorArgb = sw.color.toArgb().toLong() and 0xFFFFFFFFL, emissiveBoost = 0.75f, castShadow = false)
        }

        return Gl3dSceneSnapshot(
            camX = 0f, camY = 7.2f, camZ = 14.8f,
            targetX = 0f, targetY = 1.8f, targetZ = 0f,
            fovDeg = 46f,
            bgColorArgb = stage.top.toArgb().toLong() and 0xFFFFFFFFL,
            floorColorArgb = stage.bottom.toArgb().toLong() and 0xFFFFFFFFL,
            floorAccentArgb = stage.floorEdge.toArgb().toLong() and 0xFFFFFFFFL,
            floorWidth = arenaW,
            floorDepth = arenaD,
            quality = quality,
            primitives = prims
        )
    }

    fun mapRocketDuelTo3d(
        world: RocketWorldState,
        stats: MissileEffectiveStats,
        zone: SpaceZone,
        quality: GraphicsQuality,
        fx: FxWorldState
    ): Gl3dSceneSnapshot {
        val spaceW = 28f
        val spaceD = 16f
        fun sx(nx: Float) = (nx - 0.5f) * spaceW
        fun sz(ny: Float) = (ny - 0.5f) * spaceD
        val prims = ArrayList<Gl3dPrimitive>(64)

        listOf(-5f to -4f, 0f to 4.2f, 5f to -4f).forEach { (ax, az) ->
            prims += Gl3dPrimitive(GlMeshShape.SPHERE, ax, 1.3f, az, 1.4f, 1.4f, 1.4f, colorArgb = 0xFF334155)
        }

        fun addShip(actor: StarfighterActor, primaryArgb: Long, shieldArgb: Long, hasLaserAim: Boolean, isPlayer: Boolean) {
            val x3 = sx(actor.x)
            val z3 = sz(actor.y)
            val yaw = -actor.aimAngleDeg
            val rad = actor.aimAngleDeg * PI.toFloat() / 180f
            val flash = if (actor.hitFlashMs > 0) 0.55f else 0f
            prims += Gl3dPrimitive(GlMeshShape.CYLINDER, x3, 1.35f, z3, 0.85f, 2.3f, 0.85f, rotY = yaw, rotZ = 90f, colorArgb = primaryArgb, emissiveBoost = 0.25f + flash)
            prims += Gl3dPrimitive(GlMeshShape.CUBE, x3, 1.35f, z3, 0.8f, 0.16f, 2.5f, rotY = yaw, colorArgb = 0xFFE2E8F0, emissiveBoost = 0.15f)
            // Wing weapon pods
            val perpX = -sin(rad) * 1.15f
            val perpZ = cos(rad) * 1.15f
            prims += Gl3dPrimitive(GlMeshShape.CUBE, x3 + perpX, 1.3f, z3 + perpZ, 0.95f, 0.22f, 0.22f, rotY = yaw, colorArgb = shieldArgb, emissiveBoost = 0.45f)
            prims += Gl3dPrimitive(GlMeshShape.CUBE, x3 - perpX, 1.3f, z3 - perpZ, 0.95f, 0.22f, 0.22f, rotY = yaw, colorArgb = shieldArgb, emissiveBoost = 0.45f)
            if (isPlayer && hasLaserAim) {
                prims += Gl3dPrimitive(GlMeshShape.CUBE, x3 + cos(rad) * 4.5f, 1.35f, z3 + sin(rad) * 4.5f, 7.5f, 0.04f, 0.04f, rotY = yaw, colorArgb = 0xFFEF4444, emissiveBoost = 0.95f, castShadow = false)
            }
            if (actor.shieldMs > 0) {
                prims += Gl3dPrimitive(GlMeshShape.SPHERE, x3, 1.35f, z3, 2.8f, 2.2f, 2.8f, colorArgb = shieldArgb, emissiveBoost = 0.45f, castShadow = false)
            }
        }

        addShip(world.player, hexToArgb(stats.skinColorHex, 0xFF35A9FF), 0xFF22D3EE, stats.hasLaserAim, isPlayer = true)
        addShip(world.enemy, 0xFFEF4444, 0xFFF59E0B, hasLaserAim = false, isPlayer = false)

        world.missiles.forEach { m ->
            val mx = sx(m.x)
            val mz = sz(m.y)
            prims += Gl3dPrimitive(GlMeshShape.SPHERE, mx, 1.4f, mz, 0.46f, 0.46f, 0.46f, colorArgb = m.color.toArgb().toLong() and 0xFFFFFFFFL, emissiveBoost = 0.85f)
            m.trail.takeLast(3).forEachIndexed { idx, pt ->
                val szScale = 0.15f + idx * 0.08f
                prims += Gl3dPrimitive(GlMeshShape.SPHERE, sx(pt.x), 1.4f, sz(pt.y), szScale, szScale, szScale, colorArgb = 0xFFF59E0B, emissiveBoost = 0.7f, castShadow = false)
            }
        }

        fx.particles.take(20).forEach { pt ->
            prims += Gl3dPrimitive(GlMeshShape.SPHERE, (pt.x / 1000f - 0.5f) * spaceW, 1.5f, (pt.y / 600f - 0.5f) * spaceD, 0.35f, 0.35f, 0.35f, colorArgb = pt.color.toArgb().toLong() and 0xFFFFFFFFL, emissiveBoost = 0.8f, castShadow = false)
        }

        return Gl3dSceneSnapshot(
            camX = 0f, camY = 14.5f, camZ = 15.5f,
            targetX = 0f, targetY = 1.0f, targetZ = 0f,
            fovDeg = 48f,
            bgColorArgb = zone.bgTop.toArgb().toLong() and 0xFFFFFFFFL,
            floorColorArgb = zone.bgBottom.toArgb().toLong() and 0xFFFFFFFFL,
            floorAccentArgb = zone.nebulaColor.toArgb().toLong() and 0xFFFFFFFFL,
            floorWidth = spaceW,
            floorDepth = spaceD,
            quality = quality,
            primitives = prims
        )
    }
}

