package com.example.domain.model

import kotlin.math.min

enum class GraphicsQuality(
    val titleAr: String,
    val titleEn: String,
    val maxParticles: Int,
    val enableShadows: Boolean,
    val enableLightingBloom: Boolean
) {
    LOW("منخفضة (أداء أقصى)", "Low (Max FPS)", 22, false, false),
    MEDIUM("متوسطة (متوازنة)", "Medium (Balanced)", 52, true, false),
    HIGH("عالية (سينمائية)", "High (Ultra FX)", 105, true, true)
}

enum class UpgradeTierLevel(
    val level: Int,
    val titleAr: String,
    val titleEn: String,
    val statMultiplier: Float
) {
    BASIC(1, "أساسي", "Basic", 1.0f),
    IMPROVED(2, "محسّن", "Improved", 1.35f),
    ADVANCED(3, "متقدم", "Advanced", 1.75f),
    PROFESSIONAL(4, "احترافي", "Professional", 2.25f),
    ELITE(5, "نخبة", "Elite", 2.85f);

    companion object {
        fun fromLevel(lvl: Int): UpgradeTierLevel =
            entries.firstOrNull { it.level == lvl } ?: if (lvl <= 1) BASIC else ELITE
    }
}

enum class EquipmentKind(
    val titleAr: String,
    val titleEn: String,
    val isExclusiveSlot: Boolean
) {
    TANK_MODEL("دبابة قتالية", "Tank Model", true),
    TANK_UPGRADE("تطوير دبابة", "Tank Upgrade", false),
    TANK_CAMO("تمويه دبابة", "Tank Camouflage", true),
    TANK_TURRET("تصميم برج", "Turret Design", true),
    TANK_SKIN("مظهر دبابة", "Tank Skin", true),
    MISSILE_MODEL("منظومة صواريخ", "Missile Model", true),
    MISSILE_UPGRADE("تطوير صواريخ", "Missile Upgrade", false),
    MISSILE_SKIN("مظهر صاروخي", "Missile Skin", true),
    COMBAT_SWORD("سيف / سلاح قتالي", "Combat Sword", true),
    COMBAT_SHIELD("درع دفاعي", "Combat Shield", true),
    COMBAT_ARMOR("درع جسد", "Body Armor", true),
    COMBAT_HELMET("خوذة واقية", "Protective Helmet", true),
    COMBAT_UPGRADE("تطوير قتالي", "Combat Upgrade", false),
    COMBAT_SKIN("مظهر مقاتل", "Fighter Skin", true);

    val isTankItem: Boolean get() = name.startsWith("TANK_")
    val isMissileItem: Boolean get() = name.startsWith("MISSILE_")
    val isCombatItem: Boolean get() = name.startsWith("COMBAT_")
}

enum class TankClass(val code: String, val titleAr: String, val titleEn: String) {
    LIGHT("LIGHT", "دبابة خفيفة", "Light Tank"),
    HEAVY("HEAVY", "دبابة ثقيلة", "Heavy Tank"),
    ADVANCED("ADVANCED", "دبابة قتال متقدمة", "Advanced Combat"),
    ELITE("ELITE", "دبابة نخبة مميزة", "Elite Premium"),
    LIMITED("LIMITED", "إصدار محدود", "Limited Edition");

    companion object {
        fun fromCode(code: String): TankClass = entries.firstOrNull { it.code.equals(code, true) } ?: LIGHT
    }
}

enum class CamoPattern(val code: String, val titleAr: String, val titleEn: String) {
    NONE("NONE", "قياسي معدني", "Metallic Standard"),
    DIGITAL("DIGITAL", "تمويه سيبراني رقمي", "Digital Cyber"),
    DESERT("DESERT", "تمويه صحراوي", "Desert Storm"),
    ARCTIC("ARCTIC", "تمويه جليدي", "Arctic Frost"),
    CARBON("CARBON", "ألياف كربون ملكي", "Stealth Carbon");

    companion object {
        fun fromCode(code: String): CamoPattern = entries.firstOrNull { it.code.equals(code, true) } ?: NONE
    }
}

enum class TurretDesign(val code: String, val titleAr: String, val titleEn: String) {
    STANDARD("STANDARD", "برج قياسي", "Standard Cannon"),
    TWIN_RAIL("TWIN_RAIL", "مدفع كهرومغناطيسي مزدوج", "Twin Railgun"),
    SIEGE_HEAVY("SIEGE_HEAVY", "برج حصار ثقيل", "Heavy Siege"),
    STEALTH_APEX("STEALTH_APEX", "برج شبح متطور", "Stealth Apex");

    companion object {
        fun fromCode(code: String): TurretDesign = entries.firstOrNull { it.code.equals(code, true) } ?: STANDARD
    }
}

data class ControlSettings(
    val joystickSensitivity: Float = 1.0f,
    val aimSensitivity: Float = 1.0f,
    val buttonScale: Float = 1.0f,
    val buttonOpacity: Float = 0.86f,
    val leftHandedLayout: Boolean = false,
    val vibrationEnabled: Boolean = true,
    val leftClusterOffsetX: Float = 0f,
    val leftClusterOffsetY: Float = 0f,
    val rightClusterOffsetX: Float = 0f,
    val rightClusterOffsetY: Float = 0f
)

data class CompetitiveFairnessTelemetry(
    val pingMs: Int = 24,
    val serverValidatedHits: Int = 0,
    val rejectedAnomalies: Int = 0,
    val equalEquipmentActive: Boolean = false,
    val antiCheatVerified: Boolean = true
)

data class TankEffectiveStats(
    val tankNameAr: String,
    val tankNameEn: String,
    val tankClass: TankClass,
    val maxHp: Int,
    val maxArmor: Int,
    val moveSpeed: Float,
    val cannonDamage: Int,
    val accuracyBonus: Int,
    val reloadMs: Int,
    val turretRotationDegPerSec: Float,
    val mobilityMultiplier: Float,
    val specialReadyMs: Int,
    val primaryColorHex: String,
    val secondaryColorHex: String,
    val camoPattern: CamoPattern,
    val turretDesign: TurretDesign,
    val muzzleFxKey: String
)

data class MissileEffectiveStats(
    val modelNameAr: String,
    val modelNameEn: String,
    val maxHp: Int,
    val speedMultiplier: Float,
    val missileDamage: Int,
    val accuracyPercent: Int,
    val homingTurnRate: Float,
    val reloadMs: Int,
    val ammoCapacity: Int,
    val trailColorHex: String,
    val skinColorHex: String
)

data class CombatEffectiveStats(
    val swordNameAr: String,
    val swordNameEn: String,
    val shieldNameAr: String,
    val shieldNameEn: String,
    val maxHp: Int,
    val maxStamina: Int,
    val attackPower: Int,
    val attackSpeedMultiplier: Float,
    val moveSpeedMultiplier: Float,
    val defenseFlat: Int,
    val blockReductionPercent: Int,
    val hasHeavySword: Boolean,
    val hasFastSword: Boolean,
    val hasHeavyShield: Boolean,
    val hasArmorPlate: Boolean,
    val hasHelmet: Boolean,
    val accentHex: String,
    val bladeHex: String
)

object NextGenLoadoutResolver {

    private fun UpgradeItem.scaled(base: Int): Int {
        if (base == 0 || !owned || !equipped) return 0
        val mult = UpgradeTierLevel.fromLevel(currentLevel.coerceAtLeast(1)).statMultiplier
        return (base * mult).toInt()
    }

    fun resolveTankStats(upgrades: List<UpgradeItem>, equalMode: Boolean): TankEffectiveStats {
        if (equalMode) {
            return TankEffectiveStats(
                tankNameAr = "دبابة البطولة القياسية",
                tankNameEn = "Competitive Standard MBT",
                tankClass = TankClass.ADVANCED,
                maxHp = 130,
                maxArmor = 65,
                moveSpeed = 1.0f,
                cannonDamage = 24,
                accuracyBonus = 10,
                reloadMs = 950,
                turretRotationDegPerSec = 175f,
                mobilityMultiplier = 1.0f,
                specialReadyMs = 9000,
                primaryColorHex = "#3B82F6",
                secondaryColorHex = "#06B6D4",
                camoPattern = CamoPattern.DIGITAL,
                turretDesign = TurretDesign.STANDARD,
                muzzleFxKey = "standard"
            )
        }
        val active = upgrades.filter { it.gameId == GameId.TANK_BATTLE && it.owned && it.equipped }
        val tankModel = active.firstOrNull { it.itemKind == EquipmentKind.TANK_MODEL }
        val tankClass = TankClass.fromCode(tankModel?.unitClass ?: "LIGHT")
        val skin = active.firstOrNull { it.itemKind == EquipmentKind.TANK_SKIN }
        val camo = active.firstOrNull { it.itemKind == EquipmentKind.TANK_CAMO }
        val turret = active.firstOrNull { it.itemKind == EquipmentKind.TANK_TURRET }

        val dmgBonus = min(42, active.sumOf { it.scaled(it.damageBonus) })
        val spdBonus = min(55, active.sumOf { it.scaled(it.speedBonus) })
        val armBonus = min(110, active.sumOf { it.scaled(it.armorBonus) })
        val accBonus = min(40, active.sumOf { it.scaled(it.accuracyBonus) })
        val relBonus = min(45, active.sumOf { it.scaled(it.reloadBonus) })
        val mobBonus = min(50, active.sumOf { it.scaled(it.mobilityBonus) })

        val classHp = when (tankClass) {
            TankClass.LIGHT -> 105
            TankClass.HEAVY -> 160
            TankClass.ADVANCED -> 135
            TankClass.ELITE -> 148
            TankClass.LIMITED -> 152
        }
        val classBaseSpeed = when (tankClass) {
            TankClass.LIGHT -> 1.18f
            TankClass.HEAVY -> 0.84f
            TankClass.ADVANCED -> 1.02f
            TankClass.ELITE -> 1.12f
            TankClass.LIMITED -> 1.15f
        }
        val classTurretTurn = when (tankClass) {
            TankClass.LIGHT -> 210f
            TankClass.HEAVY -> 135f
            TankClass.ADVANCED -> 180f
            TankClass.ELITE -> 225f
            TankClass.LIMITED -> 235f
        }

        return TankEffectiveStats(
            tankNameAr = tankModel?.nameAr ?: "فايبر LT-1",
            tankNameEn = tankModel?.nameEn ?: "Viper LT-1",
            tankClass = tankClass,
            maxHp = classHp + armBonus / 3,
            maxArmor = 45 + armBonus,
            moveSpeed = (classBaseSpeed * (1f + spdBonus / 140f)).coerceIn(0.75f, 1.85f),
            cannonDamage = 20 + dmgBonus,
            accuracyBonus = accBonus,
            reloadMs = (1150 - relBonus * 11).coerceIn(480, 1400),
            turretRotationDegPerSec = classTurretTurn + mobBonus * 2.1f,
            mobilityMultiplier = (1f + mobBonus / 120f).coerceIn(0.85f, 1.75f),
            specialReadyMs = (9500 - relBonus * 60).coerceIn(4500, 10000),
            primaryColorHex = skin?.primaryColorHex?.ifBlank { tankModel?.primaryColorHex }
                ?: tankModel?.primaryColorHex?.ifBlank { "#3B82F6" } ?: "#3B82F6",
            secondaryColorHex = skin?.secondaryColorHex?.ifBlank { tankModel?.secondaryColorHex }
                ?: tankModel?.secondaryColorHex?.ifBlank { "#06B6D4" } ?: "#06B6D4",
            camoPattern = camo?.camoPattern ?: tankModel?.camoPattern ?: CamoPattern.NONE,
            turretDesign = turret?.turretDesign ?: tankModel?.turretDesign ?: TurretDesign.STANDARD,
            muzzleFxKey = skin?.iconKey ?: "standard"
        )
    }

    fun resolveMissileStats(upgrades: List<UpgradeItem>, equalMode: Boolean): MissileEffectiveStats {
        if (equalMode) {
            return MissileEffectiveStats(
                modelNameAr = "فالكو-V القياسي",
                modelNameEn = "Falco-V Standard",
                maxHp = 120,
                speedMultiplier = 1.05f,
                missileDamage = 22,
                accuracyPercent = 82,
                homingTurnRate = 2.6f,
                reloadMs = 750,
                ammoCapacity = 8,
                trailColorHex = "#06B6D4",
                skinColorHex = "#3B82F6"
            )
        }
        val active = upgrades.filter { it.gameId == GameId.ROCKET_DUEL && it.owned && it.equipped }
        val model = active.firstOrNull { it.itemKind == EquipmentKind.MISSILE_MODEL }
        val skin = active.firstOrNull { it.itemKind == EquipmentKind.MISSILE_SKIN }

        val dmg = min(38, active.sumOf { it.scaled(it.damageBonus) })
        val spd = min(55, active.sumOf { it.scaled(it.speedBonus) })
        val acc = min(35, active.sumOf { it.scaled(it.accuracyBonus) })
        val rel = min(45, active.sumOf { it.scaled(it.reloadBonus) })
        val mob = min(45, active.sumOf { it.scaled(it.mobilityBonus) })
        val arm = min(60, active.sumOf { it.scaled(it.armorBonus) })

        return MissileEffectiveStats(
            modelNameAr = model?.nameAr ?: "صاروخ دارت-S1",
            modelNameEn = model?.nameEn ?: "Dart-S1 Micro",
            maxHp = 110 + arm,
            speedMultiplier = (0.95f + spd / 120f).coerceIn(0.85f, 1.8f),
            missileDamage = 18 + dmg,
            accuracyPercent = (72 + acc).coerceIn(65, 99),
            homingTurnRate = (1.6f + mob / 24f).coerceIn(1.2f, 4.8f),
            reloadMs = (880 - rel * 8).coerceIn(360, 1000),
            ammoCapacity = (6 + arm / 15 + rel / 12).coerceIn(6, 16),
            trailColorHex = skin?.secondaryColorHex?.ifBlank { "#06B6D4" } ?: "#06B6D4",
            skinColorHex = skin?.primaryColorHex?.ifBlank { model?.primaryColorHex } ?: "#3B82F6"
        )
    }

    fun resolveCombatStats(upgrades: List<UpgradeItem>, equalMode: Boolean): CombatEffectiveStats {
        if (equalMode) {
            return CombatEffectiveStats(
                swordNameAr = "نصل البطولة المتوازن",
                swordNameEn = "Balanced Arena Blade",
                shieldNameAr = "درع الساحة القياسي",
                shieldNameEn = "Standard Arena Shield",
                maxHp = 140,
                maxStamina = 100,
                attackPower = 14,
                attackSpeedMultiplier = 1.0f,
                moveSpeedMultiplier = 1.0f,
                defenseFlat = 5,
                blockReductionPercent = 65,
                hasHeavySword = false,
                hasFastSword = true,
                hasHeavyShield = false,
                hasArmorPlate = true,
                hasHelmet = true,
                accentHex = "#7C3AED",
                bladeHex = "#06B6D4"
            )
        }
        val active = upgrades.filter { it.gameId == GameId.ARENA_FIGHT && it.owned && it.equipped }
        val sword = active.firstOrNull { it.itemKind == EquipmentKind.COMBAT_SWORD }
        val shield = active.firstOrNull { it.itemKind == EquipmentKind.COMBAT_SHIELD }
        val armor = active.firstOrNull { it.itemKind == EquipmentKind.COMBAT_ARMOR }
        val helmet = active.firstOrNull { it.itemKind == EquipmentKind.COMBAT_HELMET }
        val skin = active.firstOrNull { it.itemKind == EquipmentKind.COMBAT_SKIN }

        val atk = min(34, active.sumOf { it.scaled(it.damageBonus) })
        val atkSpd = min(45, active.sumOf { it.scaled(it.reloadBonus) })
        val movSpd = min(45, active.sumOf { it.scaled(it.speedBonus) })
        val def = min(65, active.sumOf { it.scaled(it.armorBonus) })
        val mob = min(45, active.sumOf { it.scaled(it.mobilityBonus) })

        return CombatEffectiveStats(
            swordNameAr = sword?.nameAr ?: "سيف فولاذي أساسي",
            swordNameEn = sword?.nameEn ?: "Steel Edge",
            shieldNameAr = shield?.nameAr ?: "درع خفيف",
            shieldNameEn = shield?.nameEn ?: "Nano Buckler",
            maxHp = 120 + def,
            maxStamina = 100 + mob,
            attackPower = 11 + atk,
            attackSpeedMultiplier = (1f + atkSpd / 110f).coerceIn(0.8f, 1.75f),
            moveSpeedMultiplier = (1f + movSpd / 115f).coerceIn(0.85f, 1.75f),
            defenseFlat = (def / 6).coerceIn(0, 14),
            blockReductionPercent = if (shield?.unitClass == "HEAVY") 82 else 68,
            hasHeavySword = sword?.unitClass == "HEAVY" || sword?.unitClass == "ADVANCED",
            hasFastSword = sword?.unitClass == "FAST" || sword?.unitClass == "ADVANCED",
            hasHeavyShield = shield?.unitClass == "HEAVY",
            hasArmorPlate = armor != null,
            hasHelmet = helmet != null,
            accentHex = skin?.primaryColorHex?.ifBlank { "#7C3AED" } ?: "#7C3AED",
            bladeHex = sword?.primaryColorHex?.ifBlank { "#06B6D4" } ?: "#06B6D4"
        )
    }

    /**
     * Server-style anti-cheat sanity verification on damage and hit spacing before match settlement.
     */
    fun validateHitDelta(damage: Int, maxAllowedSingleHit: Int, msSinceLastHit: Long, minIntervalMs: Long): Boolean {
        if (damage < 0 || damage > maxAllowedSingleHit) return false
        if (msSinceLastHit < minIntervalMs) return false
        return true
    }
}
