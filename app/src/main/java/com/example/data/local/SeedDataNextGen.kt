package com.example.data.local

import com.example.domain.model.*

object SeedDataNextGen {

    fun initialUpgrades(): List<UpgradeItem> = listOf(
        // ==================== TANK GARAGE: TANK MODELS ====================
        UpgradeItem(
            id = "tank_model_light", gameId = GameId.TANK_BATTLE,
            nameAr = "دبابة فايبر الخفيفة LT-1", nameEn = "Viper LT-1 (Light)",
            descAr = "مركبة استطلاع فائقة السرعة بدوران برج 210°/ث", descEn = "High-velocity scout tank with 210°/s rapid turret tracking",
            category = "Light Tank", pricePoints = 0, requiredLevel = 1, currentLevel = 1, maxLevel = 5,
            statLabelAr = "سرعة + درع", statLabelEn = "Speed + Armor", statBonus = 18, iconKey = "tank",
            owned = true, equipped = true, itemKind = EquipmentKind.TANK_MODEL, unitClass = TankClass.LIGHT.code,
            damageBonus = 2, speedBonus = 14, armorBonus = 10, mobilityBonus = 16,
            primaryColorHex = "#3B82F6", secondaryColorHex = "#06B6D4",
            camoPattern = CamoPattern.DIGITAL, turretDesign = TurretDesign.STANDARD,
            levelCosts = listOf(180, 240, 320, 440, 620)
        ),
        UpgradeItem(
            id = "tank_model_heavy", gameId = GameId.TANK_BATTLE,
            nameAr = "دبابة تايتان الثقيلة HT-4", nameEn = "Titan HT-4 (Heavy)",
            descAr = "درع تيتانيوم كثيف ومدفع حصار عيار 155مم", descEn = "Reinforced composite hull with 155mm high-impact cannon",
            category = "Heavy Tank", pricePoints = 480, requiredLevel = 2, currentLevel = 0, maxLevel = 5,
            statLabelAr = "درع + ضرر", statLabelEn = "Armor + Damage", statBonus = 36, iconKey = "shield",
            owned = false, equipped = false, itemKind = EquipmentKind.TANK_MODEL, unitClass = TankClass.HEAVY.code,
            damageBonus = 12, speedBonus = 0, armorBonus = 35, mobilityBonus = 4,
            primaryColorHex = "#6366F1", secondaryColorHex = "#F59E0B",
            camoPattern = CamoPattern.CARBON, turretDesign = TurretDesign.SIEGE_HEAVY,
            levelCosts = listOf(480, 560, 700, 880, 1100)
        ),
        UpgradeItem(
            id = "tank_model_advanced", gameId = GameId.TANK_BATTLE,
            nameAr = "سبكتر القتالية المتقدمة MBT-7", nameEn = "Specter MBT-7 (Advanced)",
            descAr = "دبابة قتال رئيسية متوازنة بنظام تثبيت ليزري", descEn = "Balanced main battle tank with gyro-stabilized twin barrel",
            category = "Advanced Tank", pricePoints = 680, requiredLevel = 5, currentLevel = 0, maxLevel = 5,
            statLabelAr = "توازن قتالي", statLabelEn = "Combat Power", statBonus = 44, iconKey = "tank",
            owned = false, equipped = false, itemKind = EquipmentKind.TANK_MODEL, unitClass = TankClass.ADVANCED.code,
            damageBonus = 14, speedBonus = 12, armorBonus = 24, accuracyBonus = 12, mobilityBonus = 12,
            primaryColorHex = "#0EA5E9", secondaryColorHex = "#A855F7",
            camoPattern = CamoPattern.DIGITAL, turretDesign = TurretDesign.TWIN_RAIL,
            levelCosts = listOf(680, 780, 920, 1120, 1380)
        ),
        UpgradeItem(
            id = "tank_model_elite", gameId = GameId.TANK_BATTLE,
            nameAr = "فالكيري برايم X (نخبة)", nameEn = "Valkyrie Prime X (Elite)",
            descAr = "مركبة نخبة بمحرك توربيني مزدوج ومدفع ريلغن", descEn = "Elite premium chassis with dual railgun & reactive plating",
            category = "Elite Tank", pricePoints = 950, requiredLevel = 8, currentLevel = 0, maxLevel = 5,
            statLabelAr = "نخبة فائقة", statLabelEn = "Elite Rating", statBonus = 58, iconKey = "star",
            owned = false, equipped = false, itemKind = EquipmentKind.TANK_MODEL, unitClass = TankClass.ELITE.code,
            damageBonus = 18, speedBonus = 18, armorBonus = 30, accuracyBonus = 14, reloadBonus = 12, mobilityBonus = 16,
            primaryColorHex = "#8B5CF6", secondaryColorHex = "#22D3EE",
            camoPattern = CamoPattern.ARCTIC, turretDesign = TurretDesign.TWIN_RAIL,
            levelCosts = listOf(950, 1050, 1250, 1500, 1850), isSpecialOffer = true
        ),
        UpgradeItem(
            id = "tank_model_limited", gameId = GameId.TANK_BATTLE,
            nameAr = "الملك الذهبي LE (إصدار محدود)", nameEn = "Obsidian Sovereign LE",
            descAr = "إصدار بطولة نادر مطلي بالذهب والكربون السيبراني", descEn = "Limited championship stealth tank with gold plasma vents",
            category = "Limited Edition", pricePoints = 1200, requiredLevel = 10, currentLevel = 0, maxLevel = 5,
            statLabelAr = "إصدار خاص", statLabelEn = "Collector Power", statBonus = 65, iconKey = "crown",
            owned = false, equipped = false, itemKind = EquipmentKind.TANK_MODEL, unitClass = TankClass.LIMITED.code,
            damageBonus = 20, speedBonus = 20, armorBonus = 34, accuracyBonus = 16, reloadBonus = 15, mobilityBonus = 20,
            primaryColorHex = "#18181B", secondaryColorHex = "#FBBF24",
            camoPattern = CamoPattern.CARBON, turretDesign = TurretDesign.STEALTH_APEX,
            levelCosts = listOf(1200, 1350, 1550, 1850, 2200), isLimitedEdition = true
        ),

        // ==================== TANK GARAGE: 8 UPGRADE CATEGORIES ====================
        UpgradeItem(
            id = "tank_aim", gameId = GameId.TANK_BATTLE,
            nameAr = "جهاز التوجيه الليزري", nameEn = "Laser Targeting System",
            descAr = "يرفع دقة التصويب واستقرار السبطانة عبر 5 مستويات", descEn = "Enhances targeting accuracy & trajectory reticle across 5 tiers",
            category = "Targeting Accuracy", pricePoints = 180, requiredLevel = 1, currentLevel = 0, maxLevel = 5,
            statLabelAr = "الدقة", statLabelEn = "Accuracy", statBonus = 12, iconKey = "crosshair",
            owned = false, equipped = false, itemKind = EquipmentKind.TANK_UPGRADE,
            accuracyBonus = 10, levelCosts = listOf(180, 240, 340, 460, 620)
        ),
        UpgradeItem(
            id = "tank_engine", gameId = GameId.TANK_BATTLE,
            nameAr = "محرك الدفع التوربيني", nameEn = "Twin-Turbo Engine",
            descAr = "يعزز سرعة المحرك والتسارع في التضاريس الوعرة", descEn = "Boosts tank engine top speed & acceleration",
            category = "Engine Speed", pricePoints = 240, requiredLevel = 1, currentLevel = 0, maxLevel = 5,
            statLabelAr = "السرعة", statLabelEn = "Engine Speed", statBonus = 16, iconKey = "bolt",
            owned = false, equipped = false, itemKind = EquipmentKind.TANK_UPGRADE,
            speedBonus = 12, levelCosts = listOf(240, 310, 420, 560, 740)
        ),
        UpgradeItem(
            id = "tank_armor", gameId = GameId.TANK_BATTLE,
            nameAr = "تدريع تيتانيوم تفاعلي", nameEn = "Composite Reactive Armor",
            descAr = "يضيف نقاط درع أمامية وجانبية لامتصاص القذائف", descEn = "Adds reactive composite hull armor against direct hits",
            category = "Armor Strength", pricePoints = 280, requiredLevel = 1, currentLevel = 0, maxLevel = 5,
            statLabelAr = "الدرع", statLabelEn = "Armor", statBonus = 25, iconKey = "shield",
            owned = false, equipped = false, itemKind = EquipmentKind.TANK_UPGRADE,
            armorBonus = 22, levelCosts = listOf(280, 360, 480, 640, 840)
        ),
        UpgradeItem(
            id = "tank_plasma", gameId = GameId.TANK_BATTLE,
            nameAr = "سبطانة قذائف البلازما", nameEn = "Plasma Cannon Core",
            descAr = "يزيد ضرر القذائف واختراق الدروع الثقيلة", descEn = "Increases cannon shell damage and armor penetration",
            category = "Cannon Damage", pricePoints = 320, requiredLevel = 2, currentLevel = 0, maxLevel = 5,
            statLabelAr = "الضرر", statLabelEn = "Cannon Damage", statBonus = 10, iconKey = "flare",
            owned = false, equipped = false, itemKind = EquipmentKind.TANK_UPGRADE,
            damageBonus = 8, levelCosts = listOf(320, 420, 550, 720, 950)
        ),
        UpgradeItem(
            id = "tank_reload", gameId = GameId.TANK_BATTLE,
            nameAr = "ملقم أوتوماتيكي فائق", nameEn = "Hyper Auto-Loader",
            descAr = "يقلص زمن إعادة التلقيم بين الطلقات بشكل ملحوظ", descEn = "Cuts cannon reload delay between consecutive rounds",
            category = "Reload Speed", pricePoints = 260, requiredLevel = 1, currentLevel = 0, maxLevel = 5,
            statLabelAr = "سرعة التلقيم", statLabelEn = "Reload Speed", statBonus = 14, iconKey = "speed",
            owned = false, equipped = false, itemKind = EquipmentKind.TANK_UPGRADE,
            reloadBonus = 11, levelCosts = listOf(260, 340, 450, 600, 790)
        ),
        UpgradeItem(
            id = "tank_turret_servo", gameId = GameId.TANK_BATTLE,
            nameAr = "مؤازر دوران البرج 360°", nameEn = "Servo Turret Ring",
            descAr = "يسرّع التفاف البرج 360 درجة لتتبع الأهداف السريعة", descEn = "Accelerates 360-degree turret rotation speed",
            category = "Turret Rotation", pricePoints = 210, requiredLevel = 1, currentLevel = 0, maxLevel = 5,
            statLabelAr = "سرعة البرج", statLabelEn = "Turret Speed", statBonus = 15, iconKey = "radar",
            owned = false, equipped = false, itemKind = EquipmentKind.TANK_UPGRADE,
            mobilityBonus = 14, levelCosts = listOf(210, 280, 380, 510, 680)
        ),
        UpgradeItem(
            id = "tank_mobility", gameId = GameId.TANK_BATTLE,
            nameAr = "جنازير تعليق هيدروليكية", nameEn = "Hydraulic All-Terrain Tracks",
            descAr = "مناورة وانعطاف أسرع على الرمال والجليد والصخور", descEn = "Superior steering torque and drift stability",
            category = "Mobility", pricePoints = 220, requiredLevel = 1, currentLevel = 0, maxLevel = 5,
            statLabelAr = "المناورة", statLabelEn = "Mobility", statBonus = 14, iconKey = "bolt",
            owned = false, equipped = false, itemKind = EquipmentKind.TANK_UPGRADE,
            speedBonus = 6, mobilityBonus = 12, levelCosts = listOf(220, 290, 390, 520, 690)
        ),
        UpgradeItem(
            id = "tank_special_emp", gameId = GameId.TANK_BATTLE,
            nameAr = "وحدة قذيفة EMP الفائقة", nameEn = "EMP Overdrive Module",
            descAr = "يشحن السلاح الخاص لإطلاق قذيفة صدمة كهرومغناطيسية", descEn = "Powers the special cannon ability with EMP blast shockwaves",
            category = "Special Ability", pricePoints = 350, requiredLevel = 3, currentLevel = 0, maxLevel = 5,
            statLabelAr = "قدرة خاصة", statLabelEn = "Special Power", statBonus = 20, iconKey = "flare",
            owned = false, equipped = false, itemKind = EquipmentKind.TANK_UPGRADE,
            damageBonus = 6, reloadBonus = 8, levelCosts = listOf(350, 450, 590, 770, 990), isSpecialOffer = true
        ),

        // ==================== TANK CUSTOMIZATION (CAMO, TURRET, SKINS) ====================
        UpgradeItem(
            id = "tank_camo_desert", gameId = GameId.TANK_BATTLE,
            nameAr = "تمويه عاصفة الصحراء", nameEn = "Desert Storm Camo",
            descAr = "نقشة تمويه صحراوية للهيكل والبرج", descEn = "Tactical desert sand camouflage pattern",
            category = "Camouflage", pricePoints = 160, requiredLevel = 1, currentLevel = 0, maxLevel = 1,
            statLabelAr = "تمويه", statLabelEn = "Camo", statBonus = 5, iconKey = "palette",
            owned = false, equipped = false, isSkin = true, itemKind = EquipmentKind.TANK_CAMO,
            camoPattern = CamoPattern.DESERT, primaryColorHex = "#C29B61", secondaryColorHex = "#785A32"
        ),
        UpgradeItem(
            id = "tank_camo_arctic", gameId = GameId.TANK_BATTLE,
            nameAr = "تمويه الصقيع القطبي", nameEn = "Arctic Frost Camo",
            descAr = "تمويه ثلجي عالي التباين مع حواف جليدية", descEn = "Crisp glacial white and ice-blue camouflage",
            category = "Camouflage", pricePoints = 190, requiredLevel = 1, currentLevel = 0, maxLevel = 1,
            statLabelAr = "تمويه", statLabelEn = "Camo", statBonus = 5, iconKey = "palette",
            owned = false, equipped = false, isSkin = true, itemKind = EquipmentKind.TANK_CAMO,
            camoPattern = CamoPattern.ARCTIC, primaryColorHex = "#CBD5E1", secondaryColorHex = "#38BDF8"
        ),
        UpgradeItem(
            id = "tank_turret_rail", gameId = GameId.TANK_BATTLE,
            nameAr = "تصميم برج الريلغن المزدوج", nameEn = "Twin-Barrel Rail Turret",
            descAr = "تصميم برج هندسي مزدوج السبطانة مع وميض أزرق", descEn = "Dual-barrel railgun turret geometry & muzzle FX",
            category = "Turret Design", pricePoints = 290, requiredLevel = 2, currentLevel = 0, maxLevel = 1,
            statLabelAr = "تصميم برج", statLabelEn = "Turret", statBonus = 10, iconKey = "build",
            owned = false, equipped = false, isSkin = true, itemKind = EquipmentKind.TANK_TURRET,
            turretDesign = TurretDesign.TWIN_RAIL, damageBonus = 4
        ),
        UpgradeItem(
            id = "tank_skin_cyber", gameId = GameId.TANK_BATTLE,
            nameAr = "مظهر النيون السيبراني", nameEn = "Neon Cyber Tank Skin",
            descAr = "هيكل أزرق كهربائي مع إضاءة وحواف سماوية", descEn = "Electric blue chassis with cyan thruster & muzzle glow",
            category = "Skin & FX", pricePoints = 260, requiredLevel = 1, currentLevel = 0, maxLevel = 1,
            statLabelAr = "تأثير بصري", statLabelEn = "Visual FX", statBonus = 10, iconKey = "palette",
            owned = false, equipped = false, isSkin = true, itemKind = EquipmentKind.TANK_SKIN,
            primaryColorHex = "#06B6D4", secondaryColorHex = "#A855F7"
        ),
        UpgradeItem(
            id = "tank_skin_obsidian", gameId = GameId.TANK_BATTLE,
            nameAr = "مظهر الأوبسيديان الذهبي", nameEn = "Obsidian Gold Skin",
            descAr = "طلاء كربوني أسود مع هالة ذهبية وشرارات نارية", descEn = "Black carbon finish with molten gold muzzle FX",
            category = "Skin & FX", pricePoints = 420, requiredLevel = 4, currentLevel = 0, maxLevel = 1,
            statLabelAr = "تأثير نادر", statLabelEn = "Mythic FX", statBonus = 15, iconKey = "palette",
            owned = false, equipped = false, isSkin = true, itemKind = EquipmentKind.TANK_SKIN,
            primaryColorHex = "#1E293B", secondaryColorHex = "#F59E0B"
        ),

        // ==================== MISSILE ARSENAL (MODELS, UPGRADES, SKINS) ====================
        UpgradeItem(
            id = "rocket_model_dart", gameId = GameId.ROCKET_DUEL,
            nameAr = "منظومة دارت-S1 الدقيقة", nameEn = "Dart-S1 Micro Interceptor",
            descAr = "صواريخ سريعة برشاقة عالية وذخيرة متوازنة", descEn = "Agile light missile pod with high velocity & rapid lock",
            category = "Missile Model", pricePoints = 0, requiredLevel = 1, currentLevel = 1, maxLevel = 5,
            statLabelAr = "رشاقة + سرعة", statLabelEn = "Velocity", statBonus = 15, iconKey = "rocket",
            owned = true, equipped = true, itemKind = EquipmentKind.MISSILE_MODEL, unitClass = "LIGHT",
            damageBonus = 2, speedBonus = 12, mobilityBonus = 10,
            primaryColorHex = "#3B82F6", secondaryColorHex = "#06B6D4",
            levelCosts = listOf(180, 250, 340, 460, 620)
        ),
        UpgradeItem(
            id = "rocket_model_falco", gameId = GameId.ROCKET_DUEL,
            nameAr = "صواريخ فالكو-V الموجهة", nameEn = "Falco-V Seeker",
            descAr = "نظام توجيه حراري يتتبع حركة العدو 360°", descEn = "Precision infrared guidance missiles with 360° tracking",
            category = "Missile Model", pricePoints = 420, requiredLevel = 2, currentLevel = 0, maxLevel = 5,
            statLabelAr = "تتبع + ضرر", statLabelEn = "Homing", statBonus = 28, iconKey = "rocket",
            owned = false, equipped = false, itemKind = EquipmentKind.MISSILE_MODEL, unitClass = "GUIDED",
            damageBonus = 8, accuracyBonus = 14, mobilityBonus = 16,
            primaryColorHex = "#8B5CF6", secondaryColorHex = "#22D3EE",
            levelCosts = listOf(420, 520, 650, 820, 1040)
        ),
        UpgradeItem(
            id = "rocket_model_hydra", gameId = GameId.ROCKET_DUEL,
            nameAr = "قاذفة هيدرا-X الثقيلة", nameEn = "Hydra-X Heavy Salvo",
            descAr = "قدرة انفجار واسعة وسعة ذخيرة مضاعفة", descEn = "Heavy explosive warhead pod with expanded magazine",
            category = "Missile Model", pricePoints = 640, requiredLevel = 4, currentLevel = 0, maxLevel = 5,
            statLabelAr = "قوة انفجار", statLabelEn = "Blast Power", statBonus = 36, iconKey = "flare",
            owned = false, equipped = false, itemKind = EquipmentKind.MISSILE_MODEL, unitClass = "HEAVY",
            damageBonus = 14, armorBonus = 20, reloadBonus = 8,
            primaryColorHex = "#F59E0B", secondaryColorHex = "#EF4444",
            levelCosts = listOf(640, 760, 920, 1120, 1400)
        ),
        UpgradeItem(
            id = "rocket_thruster", gameId = GameId.ROCKET_DUEL,
            nameAr = "دافعات الأيون الفرط صوتية", nameEn = "Hypersonic Missile Boosters",
            descAr = "يرفع سرعة الصاروخ ومناورة الانطلاق عبر 5 مستويات", descEn = "Boosts missile speed & flight thrusters across 5 tiers",
            category = "Missile Speed", pricePoints = 220, requiredLevel = 1, currentLevel = 0, maxLevel = 5,
            statLabelAr = "سرعة الصاروخ", statLabelEn = "Missile Speed", statBonus = 14, iconKey = "bolt",
            owned = false, equipped = false, itemKind = EquipmentKind.MISSILE_UPGRADE,
            speedBonus = 12, levelCosts = listOf(220, 290, 390, 520, 690)
        ),
        UpgradeItem(
            id = "rocket_warhead", gameId = GameId.ROCKET_DUEL,
            nameAr = "رأس حربي بلازمي متفجر", nameEn = "Plasma Blast Warhead",
            descAr = "يزيد ضرر الارتطام ونطاق موجة الانفجار", descEn = "Increases missile explosion damage and shock radius",
            category = "Warhead Damage", pricePoints = 300, requiredLevel = 1, currentLevel = 0, maxLevel = 5,
            statLabelAr = "الضرر", statLabelEn = "Damage", statBonus = 12, iconKey = "flare",
            owned = false, equipped = false, itemKind = EquipmentKind.MISSILE_UPGRADE,
            damageBonus = 9, levelCosts = listOf(300, 390, 510, 670, 880)
        ),
        UpgradeItem(
            id = "rocket_guidance", gameId = GameId.ROCKET_DUEL,
            nameAr = "شريحة التوجيه والملاحقة الذكية", nameEn = "Smart Homing Guidance",
            descAr = "تزيد دقة القفل على الهدف والالتفاف الذاتي نحو العدو", descEn = "Enhances targeting accuracy & active homing turn rate",
            category = "Guidance & Accuracy", pricePoints = 280, requiredLevel = 1, currentLevel = 0, maxLevel = 5,
            statLabelAr = "التوجيه", statLabelEn = "Guidance", statBonus = 16, iconKey = "crosshair",
            owned = false, equipped = false, itemKind = EquipmentKind.MISSILE_UPGRADE,
            accuracyBonus = 12, mobilityBonus = 14, levelCosts = listOf(280, 370, 490, 650, 850)
        ),
        UpgradeItem(
            id = "rocket_magazine", gameId = GameId.ROCKET_DUEL,
            nameAr = "مخزن ذخيرة وتلقيم سريع", nameEn = "Extended Salvo Pod & Auto-Reload",
            descAr = "يزيد سعة الصواريخ ويسرع إعادة التلقيم المداري", descEn = "Expands missile ammo capacity and reduces reload cooldown",
            category = "Ammo & Reload", pricePoints = 250, requiredLevel = 1, currentLevel = 0, maxLevel = 5,
            statLabelAr = "الذخيرة", statLabelEn = "Ammo + Reload", statBonus = 14, iconKey = "speed",
            owned = false, equipped = false, itemKind = EquipmentKind.MISSILE_UPGRADE,
            armorBonus = 12, reloadBonus = 12, levelCosts = listOf(250, 330, 440, 580, 760)
        ),
        UpgradeItem(
            id = "rocket_skin_nova", gameId = GameId.ROCKET_DUEL,
            nameAr = "مظهر شهاب النوفا البنفسجي", nameEn = "Nova Comet FX Skin",
            descAr = "أثر دخاني نيوني بنفسجي مع توهج محرك أزرق", descEn = "Violet plasma contrail & starlight missile hull",
            category = "Missile Skin", pricePoints = 260, requiredLevel = 1, currentLevel = 0, maxLevel = 1,
            statLabelAr = "تأثير مقذوف", statLabelEn = "Trail FX", statBonus = 10, iconKey = "palette",
            owned = false, equipped = false, isSkin = true, itemKind = EquipmentKind.MISSILE_SKIN,
            primaryColorHex = "#A855F7", secondaryColorHex = "#22D3EE"
        ),

        // ==================== COMBAT ARENA: SWORDS, SHIELDS, ARMOR, HELMETS & STATS ====================
        UpgradeItem(
            id = "arena_blade", gameId = GameId.ARENA_FIGHT,
            nameAr = "سيف النصل الفولاذي الأساسي", nameEn = "Cyber Steel Edge (Basic)",
            descAr = "سيف قتالي متوازن لضربات الساحة السريعة", descEn = "Balanced tactical sword for clean 1v1 slashes",
            category = "Basic Sword", pricePoints = 0, requiredLevel = 1, currentLevel = 1, maxLevel = 5,
            statLabelAr = "الهجوم", statLabelEn = "Attack", statBonus = 10, iconKey = "swords",
            owned = true, equipped = true, itemKind = EquipmentKind.COMBAT_SWORD, unitClass = "BASIC",
            damageBonus = 6, reloadBonus = 6, primaryColorHex = "#06B6D4",
            levelCosts = listOf(180, 240, 330, 450, 610)
        ),
        UpgradeItem(
            id = "arena_sword_katana", gameId = GameId.ARENA_FIGHT,
            nameAr = "كاتانا النبض السريع", nameEn = "Pulse Katana (Fast Sword)",
            descAr = "نصل فائق الخفة يسرع الضربات المتتابعة والكومبو", descEn = "Ultra-light blade accelerating slash & combo speed",
            category = "Fast Sword", pricePoints = 360, requiredLevel = 2, currentLevel = 0, maxLevel = 5,
            statLabelAr = "سرعة + هجوم", statLabelEn = "Speed + ATK", statBonus = 24, iconKey = "swords",
            owned = false, equipped = false, itemKind = EquipmentKind.COMBAT_SWORD, unitClass = "FAST",
            damageBonus = 9, reloadBonus = 16, speedBonus = 8, primaryColorHex = "#22D3EE",
            levelCosts = listOf(360, 450, 580, 740, 950)
        ),
        UpgradeItem(
            id = "arena_sword_heavy", gameId = GameId.ARENA_FIGHT,
            nameAr = "سيف تايتان الثقيل", nameEn = "Titan Claymore (Heavy Sword)",
            descAr = "سيف ثقيل بضربات ساحقة تدفع الخصم للخلف بقوة", descEn = "High-impact heavy sword dealing massive knockback damage",
            category = "Heavy Sword", pricePoints = 520, requiredLevel = 4, currentLevel = 0, maxLevel = 5,
            statLabelAr = "ضرر ثقيل", statLabelEn = "Heavy DMG", statBonus = 34, iconKey = "swords",
            owned = false, equipped = false, itemKind = EquipmentKind.COMBAT_SWORD, unitClass = "HEAVY",
            damageBonus = 16, armorBonus = 6, primaryColorHex = "#F59E0B",
            levelCosts = listOf(520, 640, 800, 1000, 1250)
        ),
        UpgradeItem(
            id = "arena_sword_plasma", gameId = GameId.ARENA_FIGHT,
            nameAr = "النصل المزدوج الفائق", nameEn = "Arcane Plasma Twinblade (Advanced)",
            descAr = "سلاح طاقة متقدم يجمع سرعة الكاتانا وقوة الضربة الثقيلة", descEn = "Advanced cyber blade combining speed and critical energy strikes",
            category = "Advanced Weapon", pricePoints = 780, requiredLevel = 7, currentLevel = 0, maxLevel = 5,
            statLabelAr = "سلاح متقدم", statLabelEn = "Elite Weapon", statBonus = 45, iconKey = "swords",
            owned = false, equipped = false, itemKind = EquipmentKind.COMBAT_SWORD, unitClass = "ADVANCED",
            damageBonus = 18, reloadBonus = 14, mobilityBonus = 10, primaryColorHex = "#A855F7",
            levelCosts = listOf(780, 900, 1100, 1360, 1680), isSpecialOffer = true
        ),
        UpgradeItem(
            id = "arena_aegis", gameId = GameId.ARENA_FIGHT,
            nameAr = "درع النانو التفاعلي", nameEn = "Reactive Nano Shield",
            descAr = "درع خفيف يمتص الضربات ويهيئ لهجوم مضاد سريع", descEn = "Agile energy buckler primed for quick counterattacks",
            category = "Shield", pricePoints = 240, requiredLevel = 1, currentLevel = 0, maxLevel = 5,
            statLabelAr = "الدفاع", statLabelEn = "Shield DEF", statBonus = 22, iconKey = "shield",
            owned = false, equipped = false, itemKind = EquipmentKind.COMBAT_SHIELD, unitClass = "LIGHT",
            armorBonus = 14, mobilityBonus = 6, levelCosts = listOf(240, 310, 410, 540, 710)
        ),
        UpgradeItem(
            id = "arena_shield_heavy", gameId = GameId.ARENA_FIGHT,
            nameAr = "درع الحصن الثقيل", nameEn = "Bastion Tower Shield (Heavy)",
            descAr = "يصد 82% من ضرر الضربات القوية ويحمي من الإطاحة", descEn = "Blocks 82% incoming strike damage with knockback resistance",
            category = "Heavy Shield", pricePoints = 460, requiredLevel = 3, currentLevel = 0, maxLevel = 5,
            statLabelAr = "صد ثقيل", statLabelEn = "Heavy Block", statBonus = 38, iconKey = "shield",
            owned = false, equipped = false, itemKind = EquipmentKind.COMBAT_SHIELD, unitClass = "HEAVY",
            armorBonus = 26, levelCosts = listOf(460, 580, 730, 920, 1180)
        ),
        UpgradeItem(
            id = "arena_armor_exo", gameId = GameId.ARENA_FIGHT,
            nameAr = "درع الجسد التيتانيومي", nameEn = "Titanium Exo-Chestplate",
            descAr = "يرفع الصحة القصوى ومقاومة الضربات المتتالية", descEn = "Increases max health pool and reduces combo damage",
            category = "Body Armor", pricePoints = 340, requiredLevel = 2, currentLevel = 0, maxLevel = 5,
            statLabelAr = "صحة + دفاع", statLabelEn = "HP + Armor", statBonus = 30, iconKey = "shield",
            owned = false, equipped = false, itemKind = EquipmentKind.COMBAT_ARMOR, unitClass = "ARMOR",
            armorBonus = 24, levelCosts = listOf(340, 440, 570, 740, 960)
        ),
        UpgradeItem(
            id = "arena_helmet_visor", gameId = GameId.ARENA_FIGHT,
            nameAr = "خوذة الرؤية القتالية", nameEn = "Juggernaut Tactical Helmet",
            descAr = "تحمي الرأس من الضربات الحرجة وتزيد القدرة على التحمل", descEn = "Protects against critical hits and reinforces stamina recovery",
            category = "Helmet", pricePoints = 280, requiredLevel = 1, currentLevel = 0, maxLevel = 5,
            statLabelAr = "تحمل + حماية", statLabelEn = "Helm DEF", statBonus = 20, iconKey = "shield",
            owned = false, equipped = false, itemKind = EquipmentKind.COMBAT_HELMET, unitClass = "HELM",
            armorBonus = 14, mobilityBonus = 10, levelCosts = listOf(280, 360, 480, 630, 820)
        ),
        UpgradeItem(
            id = "arena_upg_power", gameId = GameId.ARENA_FIGHT,
            nameAr = "ترقية القوة الهجومية", nameEn = "Combat Power Amplifier",
            descAr = "تعزز ضرر اللكمات والركلات وضربات الأسلحة (5 مستويات)", descEn = "Amplifies punch, kick, and weapon attack power across 5 tiers",
            category = "Attack Power", pricePoints = 210, requiredLevel = 1, currentLevel = 0, maxLevel = 5,
            statLabelAr = "قوة الهجوم", statLabelEn = "ATK Power", statBonus = 10, iconKey = "bolt",
            owned = false, equipped = false, itemKind = EquipmentKind.COMBAT_UPGRADE,
            damageBonus = 8, levelCosts = listOf(210, 280, 380, 500, 660)
        ),
        UpgradeItem(
            id = "arena_upg_stamina", gameId = GameId.ARENA_FIGHT,
            nameAr = "ترقية اللياقة والرشاقة والمراوغة", nameEn = "Agility & Stamina Core",
            descAr = "ترفع سرعة الحركة والتحمل وتجدد الطاقة والقدرات الخاصة", descEn = "Boosts movement speed, stamina pool, dodge recovery, and special recharge",
            category = "Speed & Stamina", pricePoints = 200, requiredLevel = 1, currentLevel = 0, maxLevel = 5,
            statLabelAr = "رشاقة + لياقة", statLabelEn = "Agility", statBonus = 14, iconKey = "speed",
            owned = false, equipped = false, itemKind = EquipmentKind.COMBAT_UPGRADE,
            speedBonus = 12, mobilityBonus = 14, reloadBonus = 8, levelCosts = listOf(200, 270, 360, 480, 640)
        ),
        UpgradeItem(
            id = "arena_skin_volt", gameId = GameId.ARENA_FIGHT,
            nameAr = "زي فولت الشبح البنفسجي", nameEn = "Volt Phantom Suit & Weapon Skin",
            descAr = "زي قتالي مضيء مع هالة برق بنفسجية وتأثيرات سيف متوهجة", descEn = "Luminous electric-purple battle armor & glowing sword aura",
            category = "Weapon & Suit Skin", pricePoints = 350, requiredLevel = 1, currentLevel = 0, maxLevel = 1,
            statLabelAr = "مظهر قتالي", statLabelEn = "Aura FX", statBonus = 12, iconKey = "palette",
            owned = false, equipped = false, isSkin = true, itemKind = EquipmentKind.COMBAT_SKIN,
            primaryColorHex = "#A855F7", secondaryColorHex = "#38BDF8"
        ),

        // ==================== BILLIARDS CHALLENGE: FAIR COSMETIC SHOP ====================
        UpgradeItem(
            id = "pool_cue_classic", gameId = GameId.BILLIARDS,
            nameAr = "عصا القيقب الكلاسيكية", nameEn = "Classic Maple Cue",
            descAr = "عصا بلياردو خشبية متوازنة (تجميلية بدون ميزة غير عادلة)", descEn = "Balanced tournament maple cue (cosmetic only — fair competitive play)",
            category = "Cue Stick", pricePoints = 0, requiredLevel = 1, currentLevel = 1, maxLevel = 1,
            statLabelAr = "تجميلي", statLabelEn = "Cosmetic", statBonus = 0, iconKey = "palette",
            owned = true, equipped = true, isSkin = true, itemKind = EquipmentKind.BILLIARDS_CUE,
            primaryColorHex = "#D97706", secondaryColorHex = "#FDE68A"
        ),
        UpgradeItem(
            id = "pool_cue_neon_carbon", gameId = GameId.BILLIARDS,
            nameAr = "عصا الكربون السيبرانية", nameEn = "Cyber Carbon Neon Cue",
            descAr = "تصميم كربوني أسود مع خط نيون أزرق وتأثير أثر الضربة", descEn = "Matte carbon fiber shaft with electric-blue glow trail (cosmetic)",
            category = "Cue Stick", pricePoints = 320, requiredLevel = 1, currentLevel = 0, maxLevel = 1,
            statLabelAr = "مظهر + أثر", statLabelEn = "Neon Trail", statBonus = 0, iconKey = "palette",
            owned = false, equipped = false, isSkin = true, itemKind = EquipmentKind.BILLIARDS_CUE,
            primaryColorHex = "#1E293B", secondaryColorHex = "#35A9FF"
        ),
        UpgradeItem(
            id = "pool_cue_gold_royal", gameId = GameId.BILLIARDS,
            nameAr = "عصا التاج الذهبي الملكية", nameEn = "Royal Crown Gold Cue",
            descAr = "إصدار فاخر مطعم بالذهب البنفسجي", descEn = "Luxury violet-gold championship cue stick (cosmetic)",
            category = "Cue Stick", pricePoints = 550, requiredLevel = 3, currentLevel = 0, maxLevel = 1,
            statLabelAr = "فاخر", statLabelEn = "Royal Skin", statBonus = 0, iconKey = "crown",
            owned = false, equipped = false, isSkin = true, itemKind = EquipmentKind.BILLIARDS_CUE,
            primaryColorHex = "#7665F5", secondaryColorHex = "#FBBF24", isSpecialOffer = true
        ),
        UpgradeItem(
            id = "pool_table_emerald", gameId = GameId.BILLIARDS,
            nameAr = "طاولة الجوخ الملكي الداكن", nameEn = "Midnight Navy Championship Table",
            descAr = "بساط أزرق ليلي احترافي مع حواف مضيئة", descEn = "Championship midnight felt with subtle LED rails",
            category = "Table Skin", pricePoints = 400, requiredLevel = 1, currentLevel = 0, maxLevel = 1,
            statLabelAr = "طاولة 3D", statLabelEn = "3D Table", statBonus = 0, iconKey = "palette",
            owned = false, equipped = false, isSkin = true, itemKind = EquipmentKind.BILLIARDS_TABLE,
            primaryColorHex = "#0F4C5C", secondaryColorHex = "#35A9FF"
        ),
        UpgradeItem(
            id = "pool_balls_crystal", gameId = GameId.BILLIARDS,
            nameAr = "طقم الكرات الكريستالية اللامعة", nameEn = "Glossy Crystal Ball Set",
            descAr = "انعكاسات إضاءة ثلاثية الأبعاد على سطح الكرات", descEn = "High-gloss 3D specular championship ball textures",
            category = "Ball Design", pricePoints = 290, requiredLevel = 1, currentLevel = 0, maxLevel = 1,
            statLabelAr = "كرات 3D", statLabelEn = "Gloss FX", statBonus = 0, iconKey = "star",
            owned = false, equipped = false, isSkin = true, itemKind = EquipmentKind.BILLIARDS_BALLS,
            primaryColorHex = "#E11D48", secondaryColorHex = "#FFFFFF"
        ),

        // ==================== COLOR CLASH: WEAPON CARDS & TURRETS ====================
        UpgradeItem(
            id = "cc_wpn_standard", gameId = GameId.COLOR_CLASH,
            nameAr = "قاذف الصبغة القياسي", nameEn = "Standard Color Blaster",
            descAr = "سلاح متوازن بتكلفة طاقة منخفضة لاحتلال الأراضي سريعاً", descEn = "Low-cost rapid capture projectile launcher",
            category = "Weapon Card", pricePoints = 0, requiredLevel = 1, currentLevel = 1, maxLevel = 5,
            statLabelAr = "احتلال + ضرر", statLabelEn = "Capture + DMG", statBonus = 14, iconKey = "bolt",
            owned = true, equipped = true, itemKind = EquipmentKind.COLOR_CLASH_WEAPON,
            damageBonus = 8, reloadBonus = 10, levelCosts = listOf(160, 230, 320, 440, 600),
            primaryColorHex = "#35A9FF", secondaryColorHex = "#7665F5"
        ),
        UpgradeItem(
            id = "cc_wpn_heavy", gameId = GameId.COLOR_CLASH,
            nameAr = "مدفعية الصبغة الثقيلة", nameEn = "Heavy Siege Artillery",
            descAr = "قذيفة ثقيلة تفتح رقعة لونية كبيرة وتدمّر الأبراج الدفاعية", descEn = "High-impact artillery that blasts wide territory zones and turrets",
            category = "Heavy Artillery", pricePoints = 320, requiredLevel = 1, currentLevel = 0, maxLevel = 5,
            statLabelAr = "مساحة + ضرر", statLabelEn = "Blast Radius", statBonus = 26, iconKey = "flare",
            owned = false, equipped = false, itemKind = EquipmentKind.COLOR_CLASH_WEAPON,
            damageBonus = 18, speedBonus = 4, levelCosts = listOf(320, 410, 540, 710, 920),
            primaryColorHex = "#7665F5", secondaryColorHex = "#38BDF8"
        ),
        UpgradeItem(
            id = "cc_wpn_laser", gameId = GameId.COLOR_CLASH,
            nameAr = "شعاع الليزر اللوني", nameEn = "Prism Laser Cannon",
            descAr = "شعاع يخترق خطوط العدو ويضرب القاعدة مباشرة", descEn = "Piercing line beam that paints corridors and damages base HP",
            category = "Laser Weapon", pricePoints = 460, requiredLevel = 2, currentLevel = 0, maxLevel = 5,
            statLabelAr = "اختراق ليزري", statLabelEn = "Beam Power", statBonus = 32, iconKey = "crosshair",
            owned = false, equipped = false, itemKind = EquipmentKind.COLOR_CLASH_WEAPON,
            damageBonus = 22, accuracyBonus = 14, levelCosts = listOf(460, 580, 740, 960, 1200),
            primaryColorHex = "#06B6D4", secondaryColorHex = "#A855F7"
        ),
        UpgradeItem(
            id = "cc_turret_bastion", gameId = GameId.COLOR_CLASH,
            nameAr = "برج الدفاع التكتيكي (Bastion)", nameEn = "Bastion Defense Turret",
            descAr = "يقوي دروع الأبراج الدفاعية وحصانة القاعدة الرئيسية", descEn = "Reinforces base shield strength & autonomous turret firepower",
            category = "Defense Turret", pricePoints = 360, requiredLevel = 1, currentLevel = 0, maxLevel = 5,
            statLabelAr = "دفاع القاعدة", statLabelEn = "Base DEF", statBonus = 28, iconKey = "shield",
            owned = false, equipped = false, itemKind = EquipmentKind.COLOR_CLASH_TURRET,
            armorBonus = 30, damageBonus = 10, levelCosts = listOf(360, 460, 600, 790, 1020),
            primaryColorHex = "#3B82F6", secondaryColorHex = "#10B981"
        ),

        // ==================== NEW EXPANDED WEAPONS & TACTICAL EQUIPMENT (SYP) ====================
        // Tank Battle Primary Weapons (Cannons, MG, Heavy MG, Laser Cannon, Rocket Launcher, Energy Weapon)
        UpgradeItem(
            id = "tank_wpn_cannon_120", gameId = GameId.TANK_BATTLE,
            nameAr = "مدفع 120مم قياسي", nameEn = "120mm Siege Cannon",
            descAr = "مدفع دبابة رئيسي متفجر بمدى بعيد وقوة اختراق مستقرة", descEn = "High-impact explosive 120mm cannon with balanced range",
            category = "Cannons", pricePoints = 0, requiredLevel = 1, currentLevel = 1, maxLevel = 5,
            statLabelAr = "مدفع متفجر", statLabelEn = "Cannon", statBonus = 14, iconKey = "flare",
            owned = true, equipped = true, itemKind = EquipmentKind.TANK_WEAPON, unitClass = WeaponArchetype.CANNON.code,
            damageBonus = 6, accuracyBonus = 4, speedBonus = 4, reloadBonus = 4,
            primaryColorHex = "#38BDF8", secondaryColorHex = "#3B82F6",
            levelCosts = listOf(220, 310, 430, 580, 780)
        ),
        UpgradeItem(
            id = "tank_wpn_mg", gameId = GameId.TANK_BATTLE,
            nameAr = "رشاش الدبابة السريع", nameEn = "Vulcan Rapid Machine Gun",
            descAr = "رشاش آلي يطلق زخات متتالية بمعدل نار فائق لتمزيق الدروع الخفيفة", descEn = "High fire-rate automatic machine gun firing rapid 3-round bursts",
            category = "Machine Guns", pricePoints = 340, requiredLevel = 1, currentLevel = 0, maxLevel = 5,
            statLabelAr = "معدل نار فائق", statLabelEn = "Rapid Fire", statBonus = 22, iconKey = "bolt",
            owned = false, equipped = false, itemKind = EquipmentKind.TANK_WEAPON, unitClass = WeaponArchetype.MACHINE_GUN.code,
            damageBonus = 4, reloadBonus = 22, speedBonus = 8,
            primaryColorHex = "#22D3EE", secondaryColorHex = "#0EA5E9",
            levelCosts = listOf(340, 440, 580, 760, 980)
        ),
        UpgradeItem(
            id = "tank_wpn_heavy_mg", gameId = GameId.TANK_BATTLE,
            nameAr = "رشاش ثقيل عيار 50", nameEn = "Titan .50 Heavy Machine Gun",
            descAr = "رشاش ثقيل مزدوج السبطانة بضرر مستمر ودقة ثابتة", descEn = "Sustained heavy caliber twin-barrel machine gun",
            category = "Heavy Machine Guns", pricePoints = 490, requiredLevel = 2, currentLevel = 0, maxLevel = 5,
            statLabelAr = "رشاش ثقيل", statLabelEn = "Heavy MG", statBonus = 28, iconKey = "bolt",
            owned = false, equipped = false, itemKind = EquipmentKind.TANK_WEAPON, unitClass = WeaponArchetype.HEAVY_MG.code,
            damageBonus = 9, reloadBonus = 18, accuracyBonus = 6,
            primaryColorHex = "#F59E0B", secondaryColorHex = "#EF4444",
            levelCosts = listOf(490, 620, 790, 1020, 1300)
        ),
        UpgradeItem(
            id = "tank_wpn_laser_cannon", gameId = GameId.TANK_BATTLE,
            nameAr = "مدفع الليزر السيبراني", nameEn = "Helios Laser Cannon",
            descAr = "يطلق حزمة ليزر فائقة السرعة بدقة جراحية واختراق مباشر", descEn = "Fires high-velocity coherent laser beams with pinpoint accuracy",
            category = "Laser Cannons", pricePoints = 720, requiredLevel = 3, currentLevel = 0, maxLevel = 5,
            statLabelAr = "شعاع ليزر", statLabelEn = "Laser Beam", statBonus = 38, iconKey = "crosshair",
            owned = false, equipped = false, itemKind = EquipmentKind.TANK_WEAPON, unitClass = WeaponArchetype.LASER_CANNON.code,
            damageBonus = 16, accuracyBonus = 16, speedBonus = 14,
            primaryColorHex = "#06B6D4", secondaryColorHex = "#A855F7",
            levelCosts = listOf(720, 880, 1100, 1380, 1720), isSpecialOffer = true
        ),
        UpgradeItem(
            id = "tank_wpn_rocket_pod", gameId = GameId.TANK_BATTLE,
            nameAr = "قاذف صواريخ الدبابة", nameEn = "Salvo Tank Rocket Launcher",
            descAr = "قاذف صواريخ مزدوج ينفجر بقوة تدميرية وموجة صدمة واسعة", descEn = "Dual-tube tank rocket launcher with explosive blast shells",
            category = "Rocket Launchers", pricePoints = 650, requiredLevel = 3, currentLevel = 0, maxLevel = 5,
            statLabelAr = "قوة انفجار", statLabelEn = "Rocket Salvo", statBonus = 34, iconKey = "rocket",
            owned = false, equipped = false, itemKind = EquipmentKind.TANK_WEAPON, unitClass = WeaponArchetype.ROCKET_LAUNCHER.code,
            damageBonus = 18, armorBonus = 8,
            primaryColorHex = "#EF4444", secondaryColorHex = "#F59E0B",
            levelCosts = listOf(650, 800, 990, 1240, 1550)
        ),
        UpgradeItem(
            id = "tank_wpn_energy_arc", gameId = GameId.TANK_BATTLE,
            nameAr = "سلاح القوس البلازمي", nameEn = "Arc-Pulse Energy Weapon",
            descAr = "سلاح طاقة متطور يطلق نبضات بلازما كهرومغناطيسية عالية الضرر", descEn = "Advanced plasma arc launcher disrupting enemy armor",
            category = "Energy Weapons", pricePoints = 820, requiredLevel = 4, currentLevel = 0, maxLevel = 5,
            statLabelAr = "طاقة بلازمية", statLabelEn = "Energy Arc", statBonus = 40, iconKey = "flare",
            owned = false, equipped = false, itemKind = EquipmentKind.TANK_WEAPON, unitClass = WeaponArchetype.ENERGY_WEAPON.code,
            damageBonus = 15, reloadBonus = 14, speedBonus = 10,
            primaryColorHex = "#A855F7", secondaryColorHex = "#22D3EE",
            levelCosts = listOf(820, 980, 1200, 1490, 1840)
        ),

        // Tank Battle Equipment (Scopes, Laser Aim, Shields, Special Ammo, Cooling)
        UpgradeItem(
            id = "tank_eqp_scope", gameId = GameId.TANK_BATTLE,
            nameAr = "منظار التصويب المحسن x8", nameEn = "Tactical Optical Scope x8",
            descAr = "يوسع مدى الرؤية والاستهداف البعيد بدقة عالية", descEn = "Extends long-range firing sightline & shell precision",
            category = "Improved Scopes", pricePoints = 280, requiredLevel = 1, currentLevel = 0, maxLevel = 5,
            statLabelAr = "مدى + دقة", statLabelEn = "Range + Scope", statBonus = 18, iconKey = "crosshair",
            owned = false, equipped = false, itemKind = EquipmentKind.TANK_EQUIPMENT,
            accuracyBonus = 12, speedBonus = 8,
            levelCosts = listOf(280, 360, 470, 620, 810)
        ),
        UpgradeItem(
            id = "tank_eqp_laser_aim", gameId = GameId.TANK_BATTLE,
            nameAr = "جهاز تصويب ليزري نشط", nameEn = "Active Laser Aiming Device",
            descAr = "يرسم خط ليزر توجيهي مباشر نحو الهدف لتقليل الانحراف", descEn = "Projects a visible tactical laser sight reducing shell spread",
            category = "Laser Aiming Devices", pricePoints = 310, requiredLevel = 1, currentLevel = 0, maxLevel = 5,
            statLabelAr = "توجيه ليزري", statLabelEn = "Laser Aim", statBonus = 18, iconKey = "crosshair",
            owned = false, equipped = false, itemKind = EquipmentKind.TANK_EQUIPMENT,
            accuracyBonus = 15, mobilityBonus = 6,
            levelCosts = listOf(310, 400, 520, 680, 890)
        ),
        UpgradeItem(
            id = "tank_eqp_cooling", gameId = GameId.TANK_BATTLE,
            nameAr = "نظام التبريد الكريوجيني", nameEn = "Cryo Weapon Cooling System",
            descAr = "يبرد السبطانة بسرعة لتقليص وقت إعادة التلقيم والقدرة الخاصة بنسبة 24%", descEn = "Accelerates barrel heat dissipation for faster reload & EMP cooldown",
            category = "Weapon Cooling Systems", pricePoints = 330, requiredLevel = 1, currentLevel = 0, maxLevel = 5,
            statLabelAr = "تبريد السلاح", statLabelEn = "Cooling", statBonus = 20, iconKey = "speed",
            owned = false, equipped = false, itemKind = EquipmentKind.TANK_EQUIPMENT,
            reloadBonus = 16, mobilityBonus = 6,
            levelCosts = listOf(330, 430, 560, 730, 950)
        ),
        UpgradeItem(
            id = "tank_eqp_shield", gameId = GameId.TANK_BATTLE,
            nameAr = "درع الطاقة الدفاعي للدبابة", nameEn = "Reactive Dome Defense Shield",
            descAr = "يضيف طبقة درع طاقة إضافية لامتصاص قذائف الخصم", descEn = "Projects a defensive hull barrier increasing total armor points",
            category = "Defensive Shields", pricePoints = 390, requiredLevel = 2, currentLevel = 0, maxLevel = 5,
            statLabelAr = "درع دفاعي", statLabelEn = "Defense Shield", statBonus = 28, iconKey = "shield",
            owned = false, equipped = false, itemKind = EquipmentKind.TANK_EQUIPMENT,
            armorBonus = 26, levelCosts = listOf(390, 500, 650, 840, 1080)
        ),
        UpgradeItem(
            id = "tank_eqp_special_ammo", gameId = GameId.TANK_BATTLE,
            nameAr = "ذخيرة اليورانيوم الخارقة", nameEn = "Depleted Core Special Ammo",
            descAr = "ذخيرة خاصة ترفع ضرر كل طلقة وتضاعف اختراق الدروع", descEn = "Armor-piercing special rounds boosting damage across all weapons",
            category = "Special Ammunition", pricePoints = 410, requiredLevel = 2, currentLevel = 0, maxLevel = 5,
            statLabelAr = "ذخيرة خاصة", statLabelEn = "Special Ammo", statBonus = 22, iconKey = "flare",
            owned = false, equipped = false, itemKind = EquipmentKind.TANK_EQUIPMENT,
            damageBonus = 12, speedBonus = 6, levelCosts = listOf(410, 520, 680, 880, 1120)
        ),

        // Rocket Duel Weapons & Tactical Equipment
        UpgradeItem(
            id = "rocket_wpn_vulcan", gameId = GameId.ROCKET_DUEL,
            nameAr = "مدفع رشاش النيزك الفضائي", nameEn = "Meteor Heavy MG Pod",
            descAr = "يطلق زخات سريعة فائقة الكثافة لاعتراض المقاتلة الخصم", descEn = "High-cadence dual heavy machine gun pod for space dogfights",
            category = "Heavy Machine Guns", pricePoints = 380, requiredLevel = 1, currentLevel = 0, maxLevel = 5,
            statLabelAr = "نار مستمرة", statLabelEn = "Rapid Burst", statBonus = 24, iconKey = "bolt",
            owned = false, equipped = false, itemKind = EquipmentKind.MISSILE_WEAPON, unitClass = WeaponArchetype.HEAVY_MG.code,
            damageBonus = 8, reloadBonus = 18, speedBonus = 10,
            primaryColorHex = "#38BDF8", secondaryColorHex = "#F59E0B",
            levelCosts = listOf(380, 480, 620, 800, 1040)
        ),
        UpgradeItem(
            id = "rocket_wpn_prism_laser", gameId = GameId.ROCKET_DUEL,
            nameAr = "سلاح الليزر المداري", nameEn = "Orbital Prism Laser Weapon",
            descAr = "شعاع ليزر عالي الطاقة بسرعة انطلاق خارقة وتصويب محكم", descEn = "High-velocity orbital laser weapon cutting across the rift",
            category = "Laser Weapons", pricePoints = 590, requiredLevel = 2, currentLevel = 0, maxLevel = 5,
            statLabelAr = "ليزر مداري", statLabelEn = "Laser Beam", statBonus = 32, iconKey = "crosshair",
            owned = false, equipped = false, itemKind = EquipmentKind.MISSILE_WEAPON, unitClass = WeaponArchetype.LASER_WEAPON.code,
            damageBonus = 14, accuracyBonus = 14, speedBonus = 14,
            primaryColorHex = "#22D3EE", secondaryColorHex = "#A855F7",
            levelCosts = listOf(590, 740, 940, 1190, 1490)
        ),
        UpgradeItem(
            id = "rocket_wpn_ion_pulse", gameId = GameId.ROCKET_DUEL,
            nameAr = "مدفع نبض الأيون الطاقة", nameEn = "Ion-Pulse Energy Weapon",
            descAr = "قذائف طاقة بلازمية متوازنة تخترق الدروع المدارية", descEn = "High-charge plasma energy weapon built for sustained duels",
            category = "Energy Weapons", pricePoints = 680, requiredLevel = 3, currentLevel = 0, maxLevel = 5,
            statLabelAr = "نبض الطاقة", statLabelEn = "Energy Bolt", statBonus = 36, iconKey = "flare",
            owned = false, equipped = false, itemKind = EquipmentKind.MISSILE_WEAPON, unitClass = WeaponArchetype.ENERGY_WEAPON.code,
            damageBonus = 16, reloadBonus = 12, mobilityBonus = 10,
            primaryColorHex = "#A855F7", secondaryColorHex = "#38BDF8",
            levelCosts = listOf(680, 850, 1060, 1340, 1680)
        ),
        UpgradeItem(
            id = "rocket_eqp_scope", gameId = GameId.ROCKET_DUEL,
            nameAr = "منظار التتبع البعيد", nameEn = "Deep-Space Optical Scope",
            descAr = "يزيد مدى القفل ودقة الإصابة من المسافات البعيدة", descEn = "Extends targeting range and missile lock precision",
            category = "Improved Scopes", pricePoints = 270, requiredLevel = 1, currentLevel = 0, maxLevel = 5,
            statLabelAr = "منظار بعيد", statLabelEn = "Scope", statBonus = 16, iconKey = "crosshair",
            owned = false, equipped = false, itemKind = EquipmentKind.MISSILE_EQUIPMENT,
            accuracyBonus = 12, speedBonus = 6, levelCosts = listOf(270, 350, 460, 600, 790)
        ),
        UpgradeItem(
            id = "rocket_eqp_laser_aim", gameId = GameId.ROCKET_DUEL,
            nameAr = "مؤشر ليزر الإقفال الحراري", nameEn = "Thermal Laser Aiming Module",
            descAr = "يرسم مسار التصويب الليزري ويعزز زاوية التفاف الصاروخ", descEn = "Projects tactical aim laser and sharpens homing lock response",
            category = "Laser Aiming Devices", pricePoints = 300, requiredLevel = 1, currentLevel = 0, maxLevel = 5,
            statLabelAr = "تصويب ليزر", statLabelEn = "Laser Aim", statBonus = 18, iconKey = "crosshair",
            owned = false, equipped = false, itemKind = EquipmentKind.MISSILE_EQUIPMENT,
            accuracyBonus = 10, mobilityBonus = 12, levelCosts = listOf(300, 390, 510, 670, 870)
        ),
        UpgradeItem(
            id = "rocket_eqp_cooling", gameId = GameId.ROCKET_DUEL,
            nameAr = "مبرد القاذفات الفضائي", nameEn = "Zero-G Launcher Cooling Unit",
            descAr = "يقلل زمن إعادة شحن القاذفات وتبريد السلاح بنسبة 25%", descEn = "Boosts missile bay cooling for rapid firing cadence",
            category = "Weapon Cooling Systems", pricePoints = 320, requiredLevel = 1, currentLevel = 0, maxLevel = 5,
            statLabelAr = "تبريد فائق", statLabelEn = "Cooling", statBonus = 18, iconKey = "speed",
            owned = false, equipped = false, itemKind = EquipmentKind.MISSILE_EQUIPMENT,
            reloadBonus = 16, levelCosts = listOf(320, 410, 540, 710, 920)
        ),
        UpgradeItem(
            id = "rocket_eqp_shield", gameId = GameId.ROCKET_DUEL,
            nameAr = "درع البلازما الواقي", nameEn = "Orbital Deflector Shield",
            descAr = "يطيل مدة الحماية الكهرومغناطيسية ويرفع درع المقاتلة", descEn = "Extends active shield barrier duration and ship hull strength",
            category = "Defensive Shields", pricePoints = 370, requiredLevel = 2, currentLevel = 0, maxLevel = 5,
            statLabelAr = "درع فضائي", statLabelEn = "Shield", statBonus = 24, iconKey = "shield",
            owned = false, equipped = false, itemKind = EquipmentKind.MISSILE_EQUIPMENT,
            armorBonus = 22, levelCosts = listOf(370, 480, 620, 810, 1050)
        ),
        UpgradeItem(
            id = "rocket_eqp_special_ammo", gameId = GameId.ROCKET_DUEL,
            nameAr = "رؤوس المادة المظلمة الخاصة", nameEn = "Dark-Matter Special Ammo",
            descAr = "ذخيرة خاصة ترفع قوة الانفجار وضرر القذائف", descEn = "High-energy payload warheads boosting damage per volley",
            category = "Special Ammunition", pricePoints = 430, requiredLevel = 2, currentLevel = 0, maxLevel = 5,
            statLabelAr = "ذخيرة خاصة", statLabelEn = "Special Ammo", statBonus = 22, iconKey = "flare",
            owned = false, equipped = false, itemKind = EquipmentKind.MISSILE_EQUIPMENT,
            damageBonus = 14, levelCosts = listOf(430, 550, 710, 920, 1180)
        ),

        // Arena Combat Weapons & Tactical Equipment
        UpgradeItem(
            id = "arena_wpn_smg", gameId = GameId.ARENA_FIGHT,
            nameAr = "رشاش السايبر التكتيكي", nameEn = "Cyber Pulse Submachine Gun",
            descAr = "سلاح رشاش خفيف يطلق زخات متتالية على الخصم من المسافة المتوسطة", descEn = "Rapid-fire submachine gun delivering burst energy volleys",
            category = "Machine Guns", pricePoints = 390, requiredLevel = 1, currentLevel = 0, maxLevel = 5,
            statLabelAr = "رشاش قتالي", statLabelEn = "SMG Burst", statBonus = 22, iconKey = "bolt",
            owned = false, equipped = false, itemKind = EquipmentKind.COMBAT_ENERGY_WEAPON, unitClass = WeaponArchetype.MACHINE_GUN.code,
            damageBonus = 8, reloadBonus = 16, speedBonus = 8,
            primaryColorHex = "#38BDF8", secondaryColorHex = "#22D3EE",
            levelCosts = listOf(390, 490, 640, 830, 1070)
        ),
        UpgradeItem(
            id = "arena_wpn_laser_carbine", gameId = GameId.ARENA_FIGHT,
            nameAr = "بندقية الليزر القتالية", nameEn = "Specter Laser Carbine",
            descAr = "سلاح ليزر دقيق يخترق الساحة بضربة فورية بعيدة المدى", descEn = "Precision arena laser weapon hitting targets across the stage",
            category = "Laser Weapons", pricePoints = 540, requiredLevel = 2, currentLevel = 0, maxLevel = 5,
            statLabelAr = "سلاح ليزر", statLabelEn = "Laser Fire", statBonus = 30, iconKey = "crosshair",
            owned = false, equipped = false, itemKind = EquipmentKind.COMBAT_ENERGY_WEAPON, unitClass = WeaponArchetype.LASER_WEAPON.code,
            damageBonus = 14, accuracyBonus = 14, speedBonus = 8,
            primaryColorHex = "#06B6D4", secondaryColorHex = "#A855F7",
            levelCosts = listOf(540, 680, 860, 1100, 1390)
        ),
        UpgradeItem(
            id = "arena_wpn_plasma_blaster", gameId = GameId.ARENA_FIGHT,
            nameAr = "مدفع الطاقة البلازمي", nameEn = "Hyper-Core Energy Blaster",
            descAr = "سلاح طاقة متفجر يدفع الخصم ويحدث شرارات صدمة قوية", descEn = "Heavy plasma energy blaster dealing knockback impact",
            category = "Energy Weapons", pricePoints = 640, requiredLevel = 3, currentLevel = 0, maxLevel = 5,
            statLabelAr = "سلاح طاقة", statLabelEn = "Plasma Blast", statBonus = 34, iconKey = "flare",
            owned = false, equipped = false, itemKind = EquipmentKind.COMBAT_ENERGY_WEAPON, unitClass = WeaponArchetype.ENERGY_WEAPON.code,
            damageBonus = 16, mobilityBonus = 8, reloadBonus = 10,
            primaryColorHex = "#A855F7", secondaryColorHex = "#F59E0B",
            levelCosts = listOf(640, 790, 990, 1250, 1560)
        ),
        UpgradeItem(
            id = "arena_eqp_targeting", gameId = GameId.ARENA_FIGHT,
            nameAr = "نظام الاستهداف القتالي المتقدم", nameEn = "Neural Targeting System",
            descAr = "يرفع دقة الضربات الحرجة ومدى الأسلحة في الساحة", descEn = "Boosts strike accuracy, counter timing, and weapon lock",
            category = "Advanced Targeting Systems", pricePoints = 290, requiredLevel = 1, currentLevel = 0, maxLevel = 5,
            statLabelAr = "استهداف ذكي", statLabelEn = "Targeting", statBonus = 18, iconKey = "crosshair",
            owned = false, equipped = false, itemKind = EquipmentKind.COMBAT_EQUIPMENT,
            accuracyBonus = 14, damageBonus = 4, levelCosts = listOf(290, 380, 490, 640, 840)
        ),
        UpgradeItem(
            id = "arena_eqp_laser_aim", gameId = GameId.ARENA_FIGHT,
            nameAr = "مؤشر التصويب الليزري للمبارز", nameEn = "Combat Laser Aiming Sight",
            descAr = "يوجه الضربات والطلقات بدقة ليزرية واضحة في الساحة", descEn = "Projects combat laser aim guide increasing critical precision",
            category = "Laser Aiming Devices", pricePoints = 260, requiredLevel = 1, currentLevel = 0, maxLevel = 5,
            statLabelAr = "تصويب ليزر", statLabelEn = "Laser Aim", statBonus = 16, iconKey = "crosshair",
            owned = false, equipped = false, itemKind = EquipmentKind.COMBAT_EQUIPMENT,
            accuracyBonus = 12, speedBonus = 6, levelCosts = listOf(260, 340, 450, 590, 770)
        ),
        UpgradeItem(
            id = "arena_eqp_fast_reload", gameId = GameId.ARENA_FIGHT,
            nameAr = "نظام شحن وتلقيم الطاقة السريع", nameEn = "Kinetic Fast-Reload Core",
            descAr = "يسرع شحن السلاح والتعافي بين الهجمات المتتالية", descEn = "Shortens weapon recovery & reload cycles during intense combos",
            category = "Faster Reloading Systems", pricePoints = 280, requiredLevel = 1, currentLevel = 0, maxLevel = 5,
            statLabelAr = "تلقيم سريع", statLabelEn = "Fast Reload", statBonus = 18, iconKey = "speed",
            owned = false, equipped = false, itemKind = EquipmentKind.COMBAT_EQUIPMENT,
            reloadBonus = 16, mobilityBonus = 6, levelCosts = listOf(280, 360, 470, 620, 810)
        ),
        UpgradeItem(
            id = "arena_eqp_cooling", gameId = GameId.ARENA_FIGHT,
            nameAr = "مبدد الحرارة والتبريد القتالي", nameEn = "Thermo-Flux Weapon Cooling",
            descAr = "يمنع ارتفاع حرارة سلاح الطاقة ويزيد سرعة الضربات الخاصة", descEn = "Reduces energy weapon heat buildup & special surge cooldown",
            category = "Weapon Cooling Systems", pricePoints = 300, requiredLevel = 1, currentLevel = 0, maxLevel = 5,
            statLabelAr = "تبريد السلاح", statLabelEn = "Cooling", statBonus = 18, iconKey = "speed",
            owned = false, equipped = false, itemKind = EquipmentKind.COMBAT_EQUIPMENT,
            reloadBonus = 14, armorBonus = 6, levelCosts = listOf(300, 390, 510, 660, 860)
        ),
        UpgradeItem(
            id = "arena_eqp_special_ammo", gameId = GameId.ARENA_FIGHT,
            nameAr = "شحنات البلازما الخاصة", nameEn = "Overcharged Special Ammo",
            descAr = "تزيد الضرر الإضافي لأسلحة الطاقة والليزر في الساحة", descEn = "Adds high-voltage bonus damage to ranged energy & laser attacks",
            category = "Special Ammunition", pricePoints = 350, requiredLevel = 2, currentLevel = 0, maxLevel = 5,
            statLabelAr = "ذخيرة خاصة", statLabelEn = "Special Ammo", statBonus = 20, iconKey = "flare",
            owned = false, equipped = false, itemKind = EquipmentKind.COMBAT_EQUIPMENT,
            damageBonus = 12, levelCosts = listOf(350, 450, 590, 770, 990)
        ),

        // Color Clash Expanded Equipment
        UpgradeItem(
            id = "cc_eqp_scope", gameId = GameId.COLOR_CLASH,
            nameAr = "منظار المدى اللوني المحسن", nameEn = "Chromatic Tactical Scope",
            descAr = "يعزز دقة تصويب البطاقات وإصابة القاعدة من أقصى المسار", descEn = "Boosts lane projectile targeting accuracy and turret lock range",
            category = "Improved Scopes", pricePoints = 250, requiredLevel = 1, currentLevel = 0, maxLevel = 5,
            statLabelAr = "مدى + دقة", statLabelEn = "Scope", statBonus = 16, iconKey = "crosshair",
            owned = false, equipped = false, itemKind = EquipmentKind.COLOR_CLASH_EQUIPMENT,
            accuracyBonus = 12, damageBonus = 6, levelCosts = listOf(250, 330, 440, 580, 760)
        ),
        UpgradeItem(
            id = "cc_eqp_cooling", gameId = GameId.COLOR_CLASH,
            nameAr = "نظام تبريد وتسريع البطاقات", nameEn = "Photon Matrix Cooling System",
            descAr = "يقلل زمن انتظار البطاقات ويسرع شحن الطاقة اللونية ⚡", descEn = "Reduces weapon card cooldowns & speeds up energy regeneration",
            category = "Weapon Cooling Systems", pricePoints = 310, requiredLevel = 1, currentLevel = 0, maxLevel = 5,
            statLabelAr = "تبريد + طاقة", statLabelEn = "Cooling + Regen", statBonus = 22, iconKey = "speed",
            owned = false, equipped = false, itemKind = EquipmentKind.COLOR_CLASH_EQUIPMENT,
            reloadBonus = 18, levelCosts = listOf(310, 400, 520, 680, 890)
        ),
        UpgradeItem(
            id = "cc_eqp_special_ammo", gameId = GameId.COLOR_CLASH,
            nameAr = "كبسولات الصبغة البلازمية الخاصة", nameEn = "Hyper-Chroma Special Ammo",
            descAr = "تزيد ضرر القذائف والليزر ضد القاعدة والأبراج الدفاعية", descEn = "Infuses all Color Clash projectiles with bonus base damage",
            category = "Special Ammunition", pricePoints = 340, requiredLevel = 2, currentLevel = 0, maxLevel = 5,
            statLabelAr = "ذخيرة خاصة", statLabelEn = "Special Ammo", statBonus = 20, iconKey = "flare",
            owned = false, equipped = false, itemKind = EquipmentKind.COLOR_CLASH_EQUIPMENT,
            damageBonus = 14, levelCosts = listOf(340, 440, 570, 740, 960)
        )
    )
}
