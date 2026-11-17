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
            category = "Targeting Accuracy", pricePoints = 180, requiredLevel = 1, currentLevel = 1, maxLevel = 5,
            statLabelAr = "الدقة", statLabelEn = "Accuracy", statBonus = 12, iconKey = "crosshair",
            owned = true, equipped = true, itemKind = EquipmentKind.TANK_UPGRADE,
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
            category = "Skin & FX", pricePoints = 260, requiredLevel = 1, currentLevel = 1, maxLevel = 1,
            statLabelAr = "تأثير بصري", statLabelEn = "Visual FX", statBonus = 10, iconKey = "palette",
            owned = true, equipped = false, isSkin = true, itemKind = EquipmentKind.TANK_SKIN,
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
            category = "Missile Speed", pricePoints = 220, requiredLevel = 1, currentLevel = 1, maxLevel = 5,
            statLabelAr = "سرعة الصاروخ", statLabelEn = "Missile Speed", statBonus = 14, iconKey = "bolt",
            owned = true, equipped = true, itemKind = EquipmentKind.MISSILE_UPGRADE,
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
        )
    )
}
