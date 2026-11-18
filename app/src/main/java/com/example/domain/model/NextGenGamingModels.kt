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

enum class WeaponArchetype(
    val code: String,
    val titleAr: String,
    val titleEn: String,
    val burstCount: Int,
    val baseFireRatePerSec: Float,
    val baseRangeMeters: Int,
    val isBeam: Boolean = false,
    val isExplosive: Boolean = false,
    val projectileSpeedFactor: Float = 1.0f
) {
    CANNON("CANNON", "مدفع رئيسي", "Cannon", 1, 1.05f, 95, isExplosive = true, projectileSpeedFactor = 1.0f),
    MACHINE_GUN("MACHINE_GUN", "رشاش آلي سريع", "Machine Gun", 3, 4.2f, 70, projectileSpeedFactor = 1.25f),
    HEAVY_MG("HEAVY_MG", "رشاش ثقيل", "Heavy Machine Gun", 2, 3.1f, 82, projectileSpeedFactor = 1.18f),
    LASER_CANNON("LASER_CANNON", "مدفع ليزري", "Laser Cannon", 1, 1.35f, 130, isBeam = true, projectileSpeedFactor = 2.0f),
    LASER_WEAPON("LASER_WEAPON", "سلاح ليزر دقيق", "Laser Weapon", 2, 2.6f, 120, isBeam = true, projectileSpeedFactor = 1.85f),
    ROCKET_LAUNCHER("ROCKET_LAUNCHER", "قاذف صواريخ", "Rocket Launcher", 2, 0.9f, 110, isExplosive = true, projectileSpeedFactor = 0.92f),
    ENERGY_WEAPON("ENERGY_WEAPON", "سلاح طاقة بلازمي", "Energy Weapon", 2, 2.2f, 105, isExplosive = false, projectileSpeedFactor = 1.4f);

    companion object {
        fun fromCode(code: String): WeaponArchetype =
            entries.firstOrNull { it.code.equals(code.trim(), ignoreCase = true) } ?: CANNON
    }
}

enum class EquipmentKind(
    val titleAr: String,
    val titleEn: String,
    val isExclusiveSlot: Boolean
) {
    TANK_MODEL("دبابة قتالية", "Tank Model", true),
    TANK_WEAPON("سلاح الدبابة", "Tank Weapon", true),
    TANK_UPGRADE("تطوير دبابة", "Tank Upgrade", false),
    TANK_EQUIPMENT("تجهيزات الدبابة", "Tank Equipment", false),
    TANK_CAMO("تمويه دبابة", "Tank Camouflage", true),
    TANK_TURRET("تصميم برج", "Turret Design", true),
    TANK_SKIN("مظهر دبابة", "Tank Skin", true),
    MISSILE_MODEL("منظومة صواريخ", "Missile Model", true),
    MISSILE_WEAPON("قاذف وسلاح فضائي", "Space Weapon", true),
    MISSILE_UPGRADE("تطوير صواريخ", "Missile Upgrade", false),
    MISSILE_EQUIPMENT("تجهيزات الطيران", "Flight Equipment", false),
    MISSILE_SKIN("مظهر صاروخي", "Missile Skin", true),
    COMBAT_SWORD("سيف قتالي", "Combat Sword", true),
    COMBAT_ENERGY_WEAPON("سلاح طاقة وليزر", "Laser / Energy Weapon", true),
    COMBAT_SHIELD("درع دفاعي", "Combat Shield", true),
    COMBAT_ARMOR("درع جسد", "Body Armor", true),
    COMBAT_HELMET("خوذة واقية", "Protective Helmet", true),
    COMBAT_UPGRADE("تطوير قتالي", "Combat Upgrade", false),
    COMBAT_EQUIPMENT("عتاد وتجهيزات قتالية", "Tactical Equipment", false),
    COMBAT_SKIN("مظهر مقاتل", "Fighter Skin", true),
    BILLIARDS_CUE("عصا بلياردو 3D", "3D Pool Cue", true),
    BILLIARDS_TABLE("طاولة بلياردو", "Billiards Table Felt", true),
    BILLIARDS_BALLS("طقم كرات بلياردو", "Billiards Ball Set", true),
    COLOR_CLASH_WEAPON("سلاح صراع الألوان", "Color Clash Weapon", false),
    COLOR_CLASH_TURRET("برج دفاعي", "Defense Turret", true),
    COLOR_CLASH_EQUIPMENT("تجهيزات صراع الألوان", "Color Clash Equipment", false);

    val isTankItem: Boolean get() = name.startsWith("TANK_")
    val isMissileItem: Boolean get() = name.startsWith("MISSILE_")
    val isCombatItem: Boolean get() = name.startsWith("COMBAT_")
    val isBilliardsItem: Boolean get() = name.startsWith("BILLIARDS_")
    val isColorClashItem: Boolean get() = name.startsWith("COLOR_CLASH_")
    val isWeaponCategory: Boolean
        get() = this == TANK_WEAPON || this == MISSILE_WEAPON || this == COMBAT_SWORD ||
            this == COMBAT_ENERGY_WEAPON || this == COLOR_CLASH_WEAPON
    val isEquipmentCategory: Boolean
        get() = this == TANK_UPGRADE || this == TANK_EQUIPMENT || this == MISSILE_UPGRADE ||
            this == MISSILE_EQUIPMENT || this == COMBAT_UPGRADE || this == COMBAT_EQUIPMENT ||
            this == COMBAT_SHIELD || this == COMBAT_ARMOR || this == COMBAT_HELMET ||
            this == COLOR_CLASH_TURRET || this == COLOR_CLASH_EQUIPMENT
}

fun UpgradeItem.resolvedWeaponArchetype(): WeaponArchetype? =
    if (unitClass.isNotBlank() && WeaponArchetype.entries.any { it.code.equals(unitClass, true) }) {
        WeaponArchetype.fromCode(unitClass)
    } else null

fun UpgradeItem.displayFireRatePerSec(): Float {
    val arch = resolvedWeaponArchetype()
    val base = arch?.baseFireRatePerSec ?: 1.0f
    return (base * (1f + reloadBonus * 0.025f)).coerceIn(0.6f, 8.5f)
}

fun UpgradeItem.displayRangeMeters(): Int {
    val arch = resolvedWeaponArchetype()
    val base = arch?.baseRangeMeters ?: 75
    return (base + speedBonus * 2 + accuracyBonus).coerceIn(30, 220)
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
    val muzzleFxKey: String,
    val weaponArchetype: WeaponArchetype = WeaponArchetype.CANNON,
    val weaponNameAr: String = "مدفع 120مم قياسي",
    val weaponNameEn: String = "Standard 120mm Cannon",
    val fireRatePerSec: Float = 1.1f,
    val rangeMeters: Int = 100,
    val coolingFactor: Float = 1.0f,
    val hasLaserAim: Boolean = false,
    val hasScope: Boolean = false,
    val specialAmmoBonus: Int = 0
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
    val skinColorHex: String,
    val weaponArchetype: WeaponArchetype = WeaponArchetype.ROCKET_LAUNCHER,
    val fireRatePerSec: Float = 1.3f,
    val rangeMeters: Int = 120,
    val coolingFactor: Float = 1.0f,
    val hasLaserAim: Boolean = false,
    val hasScope: Boolean = false,
    val shieldDurationMs: Int = 2400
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
    val bladeHex: String,
    val weaponArchetype: WeaponArchetype = WeaponArchetype.ENERGY_WEAPON,
    val rangedWeaponNameAr: String = "بندقية نبض الطاقة",
    val rangedWeaponNameEn: String = "Pulse Energy Blaster",
    val coolingFactor: Float = 1.0f,
    val hasLaserAim: Boolean = false,
    val hasScope: Boolean = false,
    val rangeBonus: Float = 0f,
    val specialAmmoDamage: Int = 0
)

data class ColorClashEffectiveStats(
    val weaponNameAr: String,
    val weaponNameEn: String,
    val weaponArchetype: WeaponArchetype,
    val weaponUpgradeLevel: Int,
    val turretUpgradeLevel: Int,
    val damageMultiplier: Float,
    val cooldownMultiplier: Float,
    val energyRegenPerSec: Float,
    val baseMaxHp: Int,
    val turretDamage: Int,
    val hasShieldBoost: Boolean,
    val hasScope: Boolean,
    val hasLaserAim: Boolean,
    val primaryColorHex: String,
    val secondaryColorHex: String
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
        val tankWeapon = active.firstOrNull { it.itemKind == EquipmentKind.TANK_WEAPON }
        val tankClass = TankClass.fromCode(tankModel?.unitClass ?: "LIGHT")
        val weaponArch = tankWeapon?.resolvedWeaponArchetype() ?: WeaponArchetype.CANNON
        val skin = active.firstOrNull { it.itemKind == EquipmentKind.TANK_SKIN }
        val camo = active.firstOrNull { it.itemKind == EquipmentKind.TANK_CAMO }
        val turret = active.firstOrNull { it.itemKind == EquipmentKind.TANK_TURRET }

        val dmgBonus = min(48, active.sumOf { it.scaled(it.damageBonus) })
        val spdBonus = min(55, active.sumOf { it.scaled(it.speedBonus) })
        val armBonus = min(125, active.sumOf { it.scaled(it.armorBonus) })
        val accBonus = min(45, active.sumOf { it.scaled(it.accuracyBonus) })
        val relBonus = min(55, active.sumOf { it.scaled(it.reloadBonus) })
        val mobBonus = min(55, active.sumOf { it.scaled(it.mobilityBonus) })

        val hasCooling = active.any { it.id.contains("cooling") || it.category.contains("Cooling", true) }
        val hasLaserAim = active.any { it.id.contains("laser_aim") || it.id == "tank_aim" || it.category.contains("Laser Aim", true) }
        val hasScope = active.any { it.id.contains("scope") || it.category.contains("Scope", true) }
        val specialAmmoDmg = active.filter { it.id.contains("special_ammo") || it.category.contains("Special Ammo", true) }
            .sumOf { it.scaled(it.damageBonus).coerceAtLeast(3) }

        val coolingFactor = if (hasCooling) 1.24f else 1.0f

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

        val baseReloadByArch = (1050f / weaponArch.baseFireRatePerSec).toInt().coerceIn(240, 1250)
        val computedReload = ((baseReloadByArch - relBonus * 9) / coolingFactor).toInt().coerceIn(190, 1300)
        val baseDmgByArch = when (weaponArch) {
            WeaponArchetype.MACHINE_GUN -> 8
            WeaponArchetype.HEAVY_MG -> 11
            WeaponArchetype.LASER_WEAPON -> 14
            WeaponArchetype.ENERGY_WEAPON -> 16
            WeaponArchetype.LASER_CANNON -> 24
            WeaponArchetype.ROCKET_LAUNCHER -> 22
            WeaponArchetype.CANNON -> 20
        }

        return TankEffectiveStats(
            tankNameAr = tankModel?.nameAr ?: "فايبر LT-1",
            tankNameEn = tankModel?.nameEn ?: "Viper LT-1",
            tankClass = tankClass,
            maxHp = classHp + armBonus / 3,
            maxArmor = 45 + armBonus,
            moveSpeed = (classBaseSpeed * (1f + spdBonus / 140f)).coerceIn(0.75f, 1.85f),
            cannonDamage = baseDmgByArch + dmgBonus,
            accuracyBonus = accBonus + (if (hasScope) 8 else 0) + (if (hasLaserAim) 6 else 0),
            reloadMs = computedReload,
            turretRotationDegPerSec = classTurretTurn + mobBonus * 2.1f,
            mobilityMultiplier = (1f + mobBonus / 120f).coerceIn(0.85f, 1.75f),
            specialReadyMs = ((9500 - relBonus * 60) / coolingFactor).toInt().coerceIn(3800, 10000),
            primaryColorHex = skin?.primaryColorHex?.ifBlank { tankModel?.primaryColorHex }
                ?: tankModel?.primaryColorHex?.ifBlank { "#3B82F6" } ?: "#3B82F6",
            secondaryColorHex = skin?.secondaryColorHex?.ifBlank { tankModel?.secondaryColorHex }
                ?: tankModel?.secondaryColorHex?.ifBlank { "#06B6D4" } ?: "#06B6D4",
            camoPattern = camo?.camoPattern ?: tankModel?.camoPattern ?: CamoPattern.NONE,
            turretDesign = turret?.turretDesign ?: tankModel?.turretDesign ?: TurretDesign.STANDARD,
            muzzleFxKey = skin?.iconKey ?: weaponArch.code.lowercase(),
            weaponArchetype = weaponArch,
            weaponNameAr = tankWeapon?.nameAr ?: weaponArch.titleAr,
            weaponNameEn = tankWeapon?.nameEn ?: weaponArch.titleEn,
            fireRatePerSec = (1000f / computedReload).coerceIn(0.7f, 6.0f),
            rangeMeters = weaponArch.baseRangeMeters + accBonus + (if (hasScope) 25 else 0),
            coolingFactor = coolingFactor,
            hasLaserAim = hasLaserAim,
            hasScope = hasScope,
            specialAmmoBonus = specialAmmoDmg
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
        val weapon = active.firstOrNull { it.itemKind == EquipmentKind.MISSILE_WEAPON }
        val skin = active.firstOrNull { it.itemKind == EquipmentKind.MISSILE_SKIN }
        val weaponArch = weapon?.resolvedWeaponArchetype() ?: WeaponArchetype.ROCKET_LAUNCHER

        val dmg = min(42, active.sumOf { it.scaled(it.damageBonus) })
        val spd = min(55, active.sumOf { it.scaled(it.speedBonus) })
        val acc = min(38, active.sumOf { it.scaled(it.accuracyBonus) })
        val rel = min(50, active.sumOf { it.scaled(it.reloadBonus) })
        val mob = min(48, active.sumOf { it.scaled(it.mobilityBonus) })
        val arm = min(70, active.sumOf { it.scaled(it.armorBonus) })

        val hasCooling = active.any { it.id.contains("cooling") || it.category.contains("Cooling", true) }
        val hasLaserAim = active.any { it.id.contains("laser_aim") || it.category.contains("Laser Aim", true) }
        val hasScope = active.any { it.id.contains("scope") || it.category.contains("Scope", true) }
        val hasShieldBoost = active.any { it.id.contains("shield") || it.category.contains("Shield", true) }
        val coolingFactor = if (hasCooling) 1.25f else 1.0f
        val computedReload = ((850 - rel * 8) / coolingFactor).toInt().coerceIn(220, 1000)

        return MissileEffectiveStats(
            modelNameAr = weapon?.nameAr ?: model?.nameAr ?: "صاروخ دارت-S1",
            modelNameEn = weapon?.nameEn ?: model?.nameEn ?: "Dart-S1 Micro",
            maxHp = 110 + arm,
            speedMultiplier = (0.95f + spd / 120f).coerceIn(0.85f, 1.85f),
            missileDamage = 18 + dmg,
            accuracyPercent = (72 + acc + if (hasScope) 6 else 0).coerceIn(65, 99),
            homingTurnRate = (1.6f + mob / 24f + if (hasLaserAim) 0.4f else 0f).coerceIn(1.2f, 5.2f),
            reloadMs = computedReload,
            ammoCapacity = (6 + arm / 15 + rel / 12).coerceIn(6, 18),
            trailColorHex = skin?.secondaryColorHex?.ifBlank { "#06B6D4" } ?: weapon?.secondaryColorHex?.ifBlank { "#06B6D4" } ?: "#06B6D4",
            skinColorHex = skin?.primaryColorHex?.ifBlank { model?.primaryColorHex } ?: model?.primaryColorHex ?: "#3B82F6",
            weaponArchetype = weaponArch,
            fireRatePerSec = (1000f / computedReload).coerceIn(0.8f, 5.5f),
            rangeMeters = weaponArch.baseRangeMeters + spd + (if (hasScope) 25 else 0),
            coolingFactor = coolingFactor,
            hasLaserAim = hasLaserAim,
            hasScope = hasScope,
            shieldDurationMs = if (hasShieldBoost) 3600 else 2400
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
        val energyWpn = active.firstOrNull { it.itemKind == EquipmentKind.COMBAT_ENERGY_WEAPON }
        val shield = active.firstOrNull { it.itemKind == EquipmentKind.COMBAT_SHIELD }
        val armor = active.firstOrNull { it.itemKind == EquipmentKind.COMBAT_ARMOR }
        val helmet = active.firstOrNull { it.itemKind == EquipmentKind.COMBAT_HELMET }
        val skin = active.firstOrNull { it.itemKind == EquipmentKind.COMBAT_SKIN }

        val atk = min(38, active.sumOf { it.scaled(it.damageBonus) })
        val atkSpd = min(50, active.sumOf { it.scaled(it.reloadBonus) })
        val movSpd = min(48, active.sumOf { it.scaled(it.speedBonus) })
        val def = min(75, active.sumOf { it.scaled(it.armorBonus) })
        val mob = min(48, active.sumOf { it.scaled(it.mobilityBonus) })

        val hasCooling = active.any { it.id.contains("cooling") || it.category.contains("Cooling", true) }
        val hasLaserAim = active.any { it.id.contains("laser_aim") || it.category.contains("Laser Aim", true) }
        val hasScope = active.any { it.id.contains("scope") || it.category.contains("Scope", true) }
        val specAmmo = active.filter { it.id.contains("special_ammo") || it.category.contains("Special Ammo", true) }
            .sumOf { it.scaled(it.damageBonus).coerceAtLeast(3) }

        return CombatEffectiveStats(
            swordNameAr = sword?.nameAr ?: "سيف فولاذي أساسي",
            swordNameEn = sword?.nameEn ?: "Steel Edge",
            shieldNameAr = shield?.nameAr ?: "درع خفيف",
            shieldNameEn = shield?.nameEn ?: "Nano Buckler",
            maxHp = 120 + def,
            maxStamina = 100 + mob,
            attackPower = 11 + atk,
            attackSpeedMultiplier = (1f + atkSpd / 110f).coerceIn(0.8f, 1.85f),
            moveSpeedMultiplier = (1f + movSpd / 115f).coerceIn(0.85f, 1.75f),
            defenseFlat = (def / 6).coerceIn(0, 16),
            blockReductionPercent = if (shield?.unitClass == "HEAVY") 82 else 68,
            hasHeavySword = sword?.unitClass == "HEAVY" || sword?.unitClass == "ADVANCED",
            hasFastSword = sword?.unitClass == "FAST" || sword?.unitClass == "ADVANCED",
            hasHeavyShield = shield?.unitClass == "HEAVY",
            hasArmorPlate = armor != null,
            hasHelmet = helmet != null,
            accentHex = skin?.primaryColorHex?.ifBlank { "#7C3AED" } ?: "#7C3AED",
            bladeHex = energyWpn?.primaryColorHex?.ifBlank { sword?.primaryColorHex } ?: sword?.primaryColorHex?.ifBlank { "#06B6D4" } ?: "#06B6D4",
            weaponArchetype = energyWpn?.resolvedWeaponArchetype() ?: WeaponArchetype.ENERGY_WEAPON,
            rangedWeaponNameAr = energyWpn?.nameAr ?: "سلاح طاقة مدمج",
            rangedWeaponNameEn = energyWpn?.nameEn ?: "Pulse Energy Blaster",
            coolingFactor = if (hasCooling) 1.25f else 1.0f,
            hasLaserAim = hasLaserAim,
            hasScope = hasScope,
            rangeBonus = if (hasScope) 0.04f else 0f,
            specialAmmoDamage = specAmmo
        )
    }

    fun resolveColorClashStats(upgrades: List<UpgradeItem>, equalMode: Boolean): ColorClashEffectiveStats {
        if (equalMode) {
            return ColorClashEffectiveStats(
                weaponNameAr = "قاذف البطولة القياسي",
                weaponNameEn = "Standard Tournament Blaster",
                weaponArchetype = WeaponArchetype.CANNON,
                weaponUpgradeLevel = 1,
                turretUpgradeLevel = 1,
                damageMultiplier = 1.0f,
                cooldownMultiplier = 1.0f,
                energyRegenPerSec = 1.45f,
                baseMaxHp = 230,
                turretDamage = 12,
                hasShieldBoost = false,
                hasScope = false,
                hasLaserAim = false,
                primaryColorHex = "#35A9FF",
                secondaryColorHex = "#7665F5"
            )
        }
        val active = upgrades.filter { it.gameId == GameId.COLOR_CLASH && it.owned && it.equipped }
        val wpn = active.firstOrNull { it.itemKind == EquipmentKind.COLOR_CLASH_WEAPON }
        val turret = active.firstOrNull { it.itemKind == EquipmentKind.COLOR_CLASH_TURRET }
        val dmgTotal = active.sumOf { it.scaled(it.damageBonus) }
        val armTotal = active.sumOf { it.scaled(it.armorBonus) }
        val relTotal = active.sumOf { it.scaled(it.reloadBonus) }
        val hasCooling = active.any { it.id.contains("cooling") || it.category.contains("Cooling", true) }
        val hasScope = active.any { it.id.contains("scope") || it.category.contains("Scope", true) }
        val hasLaserAim = active.any { it.id.contains("laser_aim") || it.category.contains("Laser Aim", true) }

        val wpnLvl = wpn?.currentLevel?.coerceAtLeast(1) ?: 1
        val turretLvl = turret?.currentLevel?.coerceAtLeast(1) ?: 1
        val cdMult = ((1f - (relTotal / 180f).coerceAtMost(0.32f)) * (if (hasCooling) 0.84f else 1f)).coerceIn(0.55f, 1.0f)

        return ColorClashEffectiveStats(
            weaponNameAr = wpn?.nameAr ?: "قاذف الصبغة القياسي",
            weaponNameEn = wpn?.nameEn ?: "Standard Color Blaster",
            weaponArchetype = wpn?.resolvedWeaponArchetype() ?: WeaponArchetype.CANNON,
            weaponUpgradeLevel = wpnLvl,
            turretUpgradeLevel = turretLvl,
            damageMultiplier = (1f + dmgTotal / 95f).coerceIn(1f, 2.15f),
            cooldownMultiplier = cdMult,
            energyRegenPerSec = (1.45f + relTotal * 0.015f).coerceIn(1.45f, 2.35f),
            baseMaxHp = 220 + (turretLvl - 1) * 35 + armTotal,
            turretDamage = 10 + turretLvl * 3 + dmgTotal / 8,
            hasShieldBoost = turret != null || armTotal > 0,
            hasScope = hasScope,
            hasLaserAim = hasLaserAim,
            primaryColorHex = wpn?.primaryColorHex?.ifBlank { "#35A9FF" } ?: "#35A9FF",
            secondaryColorHex = wpn?.secondaryColorHex?.ifBlank { "#7665F5" } ?: "#7665F5"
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
