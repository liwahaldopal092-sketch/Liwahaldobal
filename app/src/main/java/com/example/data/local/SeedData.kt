package com.example.data.local

import com.example.domain.model.*

object SeedData {

    val aiBots: List<BotProfile> = listOf(
        BotProfile("bot_rookie", "روبوت-ألفا (مبتدئ)", "Bot-Alpha (Beginner)", "B1", 4, 980, BotDifficulty.BEGINNER, GameId.BRAIN_DUEL, 12, 18),
        BotProfile("bot_cipher", "روبوت-سايفر (متوسط)", "Bot-Cipher (Inter.)", "B2", 9, 1320, BotDifficulty.INTERMEDIATE, GameId.BRAIN_DUEL, 34, 24),
        BotProfile("bot_vortex", "روبوت-فورتكس (متوسط)", "Bot-Vortex (Inter.)", "B3", 11, 1410, BotDifficulty.INTERMEDIATE, GameId.TANK_BATTLE, 41, 29),
        BotProfile("bot_nova", "روبوت-نوفا (متقدم)", "Bot-Nova (Advanced)", "B4", 16, 1690, BotDifficulty.ADVANCED, GameId.ARENA_FIGHT, 68, 22),
        BotProfile("bot_titan", "روبوت-تايتان (متقدم)", "Bot-Titan (Advanced)", "B5", 18, 1780, BotDifficulty.ADVANCED, GameId.ROCKET_DUEL, 74, 25),
        BotProfile("bot_apex", "روبوت-أبيكس (خبير)", "Bot-Apex (Expert)", "B6", 25, 2120, BotDifficulty.EXPERT, GameId.BRAIN_DUEL, 120, 19)
    )

    fun initialPlayers(): List<PlayerAccount> = listOf(
        PlayerAccount(
            id = "player_current",
            username = "KareemX",
            displayNameAr = "كريم إكس (حساب تجريبي)",
            displayNameEn = "KareemX (Demo)",
            avatarTag = "KX",
            level = 12,
            xp = 2450,
            eloRating = 1460,
            wins = 28,
            losses = 11,
            winStreak = 4,
            lossStreak = 0,
            isCurrentUser = true,
            isDemoAccount = true,
            badges = listOf("Brain Tactician", "Tank Commander", "Early Challenger"),
            favoriteGame = GameId.BRAIN_DUEL
        ),
        PlayerAccount("demo_1", "Tariq_GM", "طارق غراند", "Tariq_GM", "TG", 29, 8900, 2340, 142, 24, 9, 0, badges = listOf("Grandmaster S1", "100 Wins"), favoriteGame = GameId.BRAIN_DUEL),
        PlayerAccount("demo_2", "LinaPulse", "لينا بالس", "LinaPulse", "LP", 24, 6400, 2060, 98, 29, 5, 0, badges = listOf("Reflex Queen"), favoriteGame = GameId.ARENA_FIGHT),
        PlayerAccount("demo_3", "OmarTank", "عمر تانك", "OmarTank", "OT", 21, 5200, 1840, 81, 31, 3, 0, badges = listOf("Armor Ace"), favoriteGame = GameId.TANK_BATTLE),
        PlayerAccount("demo_4", "ZaidOrbit", "زيد أوربت", "ZaidOrbit", "ZO", 18, 4100, 1660, 64, 33, 2, 0, badges = listOf("Rocket Pilot"), favoriteGame = GameId.ROCKET_DUEL),
        PlayerAccount("demo_5", "NourLogic", "نور لوجيك", "NourLogic", "NL", 15, 3200, 1520, 52, 28, 0, 1, badges = listOf("Math Master"), favoriteGame = GameId.BRAIN_DUEL),
        PlayerAccount("demo_6", "RamiShadow", "رامي شادو", "RamiShadow", "RS", 13, 2700, 1380, 39, 30, 1, 0, badges = listOf("Arena Duelist"), favoriteGame = GameId.ARENA_FIGHT),
        PlayerAccount("demo_7", "HudaSpark", "هدى سبارك", "HudaSpark", "HS", 9, 1700, 1180, 21, 25, 0, 2, badges = listOf("Rising Star"), favoriteGame = GameId.NUMBER_DRAW)
    )

    fun initialGames(): List<GameCatalogItem> = listOf(
        GameCatalogItem(
            id = GameId.BRAIN_DUEL,
            titleAr = "مبارزة العقول القصوى",
            titleEn = "ULTIMATE BRAIN DUEL",
            subtitleAr = "اللعبة الرئيسية • 10 جولات",
            subtitleEn = "Flagship • 10 Rounds",
            descAr = "مواجهة ذهنية من 10 جولات عبر 5 فئات: الذاكرة، الرياضيات، المنطق، الإدراك البصري، وردة الفعل.",
            descEn = "10-round flagship mind duel across Memory, Math, Logic, Vision, and Reflex with timed scoring.",
            category = GameCategory.SKILL_DUEL,
            featured = true,
            entryFeeDemo = 100,
            defaultRewardDemo = 150
        ),
        GameCatalogItem(
            id = GameId.TANK_BATTLE,
            titleAr = "معركة الدبابات",
            titleEn = "TANK BATTLE",
            subtitleAr = "قتال تكتيكي ثنائي الأبعاد",
            subtitleEn = "2D Tactical Tank Arena",
            descAr = "قتال دبابات 1 ضد 1 مع خرائط متعددة، دروع، ذخائر خاصة، ومتجر تطويرات كامل.",
            descEn = "Top-down 2D tank duel with cover obstacles, armor, special shells, real-time or turn-based modes, and upgrade shop.",
            category = GameCategory.SKILL_DUEL,
            featured = true,
            entryFeeDemo = 100,
            defaultRewardDemo = 150
        ),
        GameCatalogItem(
            id = GameId.ARENA_FIGHT,
            titleAr = "قتال الساحة",
            titleEn = "ARENA FIGHT",
            subtitleAr = "مبارزة قتالية مستقبلية",
            subtitleEn = "Futuristic 1v1 Fighter",
            descAr = "اختر مقاتلك والساحة واستخدم الهجوم والدفاع والاندفاع والقدرات الخاصة لهزيمة خصمك.",
            descEn = "Select cyber duelists and arenas; chain strikes, blocks, dashes, and ultimate abilities.",
            category = GameCategory.SKILL_DUEL,
            featured = true,
            entryFeeDemo = 100,
            defaultRewardDemo = 150
        ),
        GameCatalogItem(
            id = GameId.ROCKET_DUEL,
            titleAr = "مبارزة الصواريخ",
            titleEn = "ROCKET DUEL",
            subtitleAr = "قتال فضائي 1 ضد 1",
            subtitleEn = "Orbital Interceptor Duel",
            descAr = "ناور بمركبتك الفضائية، أطلق الصواريخ الموجهة، وفعل دروع الطاقة في خرائط مدارية.",
            descEn = "Maneuver orbital interceptors, fire homing rockets, manage shield energy, and equip weapon upgrades.",
            category = GameCategory.SKILL_DUEL,
            featured = false,
            entryFeeDemo = 100,
            defaultRewardDemo = 150
        ),
        GameCatalogItem(
            id = GameId.NUMBER_DRAW,
            titleAr = "سحب الأرقام (1–80)",
            titleEn = "NUMBER DRAW (1–80)",
            subtitleAr = "تحدي الأرقام التجريبي",
            subtitleEn = "Free Demo Number Challenge",
            descAr = "اختر 5 أرقام من 1 إلى 80 وقارن نتائجك مع سحب الخصم في وضع ترفيهي مجاني.",
            descEn = "Pick 5 numbers from 1 to 80 against an AI draw. Free demo entertainment with configurable rules.",
            category = GameCategory.CHANCE_DEMO,
            featured = false,
            supportsRanked = false,
            supportsTournament = false,
            supportsRealTime = false,
            entryFeeDemo = 0,
            defaultRewardDemo = 60,
            isChanceDemoOnly = true
        ),
        GameCatalogItem(
            id = GameId.SCRATCHY,
            titleAr = "امسح واربح (Scratchy)",
            titleEn = "SCRATCHY SCRATCHY",
            subtitleAr = "بطاقات كشط رقمية مجانية",
            subtitleEn = "Free Daily Scratch Cards",
            descAr = "اكشط البطاقات الرقمية بتصاميم متعددة واكشف مكافآتك التجريبية اليومية.",
            descEn = "Interactive touch-scratch digital foil cards with themed visuals, daily free cards, and demo rewards.",
            category = GameCategory.CHANCE_DEMO,
            featured = false,
            supportsRanked = false,
            supportsTournament = false,
            supportsRealTime = false,
            entryFeeDemo = 0,
            defaultRewardDemo = 80,
            isChanceDemoOnly = true
        ),
        GameCatalogItem(
            id = GameId.SPIN_WHEEL,
            titleAr = "عجلة الحظ",
            titleEn = "SPIN WHEEL",
            subtitleAr = "عجلة مكافآت مجانية",
            subtitleEn = "Free Daily Spin Wheel",
            descAr = "عجلة متحركة بقطاعات قابلة للتخصيص وتوليد نتيجة مستقل وموثق عن الحركة البصرية.",
            descEn = "Animated wheel with configurable segments; outcome is generated independently before animation.",
            category = GameCategory.CHANCE_DEMO,
            featured = false,
            supportsRanked = false,
            supportsTournament = false,
            supportsRealTime = false,
            entryFeeDemo = 0,
            defaultRewardDemo = 100,
            isChanceDemoOnly = true
        ),
        GameCatalogItem(
            id = GameId.LUCKY_777,
            titleAr = "777 جاكبوت المحظوظ",
            titleEn = "777 LUCKY JACKPOT",
            subtitleAr = "بكرات 0–9 مستقلة ومجانية",
            subtitleEn = "Independent 3-Reel Demo",
            descAr = "لعبة مستقلة بثلاث بكرات أرقام (0–9) وتوليفات ثلاثية مع محاولات مجانية يومية.",
            descEn = "Dedicated 3-reel 0–9 combination game with 777 theme, reward table, and daily free attempts.",
            category = GameCategory.CHANCE_DEMO,
            featured = false,
            supportsRanked = false,
            supportsTournament = false,
            supportsRealTime = false,
            entryFeeDemo = 0,
            defaultRewardDemo = 150,
            isChanceDemoOnly = true
        )
    )

    fun initialUpgrades(): List<UpgradeItem> = listOf(
        // Tank Battle Upgrades & Skins
        UpgradeItem("tank_aim", GameId.TANK_BATTLE, "جهاز التوجيه الليزري", "Laser Aim-Assist", "يزيد دقة التصويب واستقرار المدفع +12%", "Improves cannon lock-on precision +12%", "Targeting", 180, 1, 1, 3, "الدقة", "Accuracy", 12, "crosshair", owned = true, equipped = true),
        UpgradeItem("tank_scope", GameId.TANK_BATTLE, "منظار المدى الحراري", "Thermal Long Scope", "يرفع سرعة القذيفة ومدى الرؤية +15%", "Increases projectile velocity & range +15%", "Scope", 260, 4, 0, 3, "المدى", "Range", 15, "visibility", owned = false, equipped = false),
        UpgradeItem("tank_reload", GameId.TANK_BATTLE, "ملقم آلي فائق", "Hyper Auto-Loader", "يقلص زمن إعادة التلقيم بنسبة 25%", "Reduces shell reload cooldown by 25%", "Reload", 320, 6, 0, 3, "سرعة التلقيم", "Reload Speed", 25, "speed", owned = false, equipped = false),
        UpgradeItem("tank_armor", GameId.TANK_BATTLE, "دروع تيتانيوم مركبة", "Composite Titanium Armor", "يضيف +40 نقطة درع أمامي", "Adds +40 bonus hull armor", "Armor", 300, 5, 0, 3, "الدرع", "Armor", 40, "shield", owned = false, equipped = false),
        UpgradeItem("tank_engine", GameId.TANK_BATTLE, "محرك توربيني مزدوج", "Twin-Turbo Engine", "يعزز سرعة المناورة والحركة +20%", "Boosts tank movement speed +20%", "Engine", 240, 3, 0, 3, "السرعة", "Speed", 20, "bolt", owned = false, equipped = false),
        UpgradeItem("tank_plasma", GameId.TANK_BATTLE, "قذائف البلازما الخارقة", "Plasma AP Shells", "ضرر إضافي +12 لكل إصابة مباشرة", "Deals +12 bonus damage per direct hit", "Projectile", 420, 8, 0, 3, "الضرر", "Damage", 12, "flare", owned = false, equipped = false),
        UpgradeItem("tank_skin_cyber", GameId.TANK_BATTLE, "مظهر النيون السيبراني", "Neon Cyber Tank Skin", "هيكل أزرق كهربائي مع توهج بنفسجي", "Electric blue chassis with purple trails", "Skin", 350, 1, 1, 1, "مظهر بصري", "Visual FX", 10, "palette", owned = true, equipped = false, isSkin = true),
        UpgradeItem("tank_skin_obsidian", GameId.TANK_BATTLE, "مظهر الأوبسيديان الملكي", "Obsidian Apex Skin", "طلاء كربوني أسود مع هالة ذهبية", "Carbon stealth hull with gold muzzle flash", "Skin", 500, 10, 0, 1, "مظهر نادر", "Mythic FX", 20, "palette", owned = false, equipped = false, isSkin = true),
        // Arena Fight Upgrades & Skins
        UpgradeItem("arena_blade", GameId.ARENA_FIGHT, "نصل الطاقة المزدوج", "Dual Energy Blade", "يزيد ضرر الضربات القتالية +10", "Increases strike damage +10", "Weapon", 220, 1, 1, 3, "الهجوم", "Attack", 10, "swords", owned = true, equipped = true),
        UpgradeItem("arena_aegis", GameId.ARENA_FIGHT, "درع النانو التفاعلي", "Reactive Nano Aegis", "يمتص 35% إضافية عند الصد", "Absorbs 35% extra damage while blocking", "Defense", 280, 4, 0, 3, "الدفاع", "Defense", 35, "shield", owned = false, equipped = false),
        UpgradeItem("arena_skin_volt", GameId.ARENA_FIGHT, "زي فولت البنفسجي", "Volt Phantom Skin", "زي قتالي مضيء بتأثيرات برق", "Electric purple cyber-suit aura", "Skin", 380, 1, 0, 1, "مظهر قتالي", "Aura FX", 15, "palette", owned = false, equipped = false, isSkin = true),
        // Rocket Duel Upgrades & Skins
        UpgradeItem("rocket_thruster", GameId.ROCKET_DUEL, "دافعات الأيون السريعة", "Ion Thruster Array", "مناورة أسرع +22% في المدار", "Faster orbital maneuvering +22%", "Thruster", 250, 1, 1, 3, "المناورة", "Agility", 22, "rocket", owned = true, equipped = true),
        UpgradeItem("rocket_warhead", GameId.ROCKET_DUEL, "رأس حربي موجه", "Guided Hyper-Warhead", "يزيد ضرر الصاروخ +15", "Increases rocket blast damage +15", "Weapon", 340, 5, 0, 3, "القوة", "Power", 15, "flare", owned = false, equipped = false),
        UpgradeItem("rocket_skin_nova", GameId.ROCKET_DUEL, "طلاء النجم الأزرق", "Blue Nova Hull", "هيكل كوني بتأثير شراري أزرق", "Blue starlight thruster trail", "Skin", 300, 1, 0, 1, "مظهر مركبة", "Trail FX", 10, "palette", owned = false, equipped = false, isSkin = true)
    )

    fun initialBrainQuestions(): List<BrainQuestion> = listOf(
        // MEMORY (5+)
        BrainQuestion("q_mem_1", BrainCategory.MEMORY, 1, 14, "احفظ تسلسل الرموز ثم اختره بالترتيب الصحيح:", "Memorize the code sequence and pick the exact match:", listOf("7 - 3 - 9 - 2", "7 - 9 - 3 - 2", "3 - 7 - 9 - 2", "7 - 3 - 2 - 9"), listOf("7 - 3 - 9 - 2", "7 - 9 - 3 - 2", "3 - 7 - 9 - 2", "7 - 3 - 2 - 9"), 0, "التسلسل الظاهر كان 7 ثم 3 ثم 9 ثم 2.", "The flashed sequence was 7 - 3 - 9 - 2.", visualHint = "7 • 3 • 9 • 2"),
        BrainQuestion("q_mem_2", BrainCategory.MEMORY, 2, 14, "تذكر ترتيب الألوان الكهربائية المعروضة:", "Recall the exact sequence of cyber nodes:", listOf("بنفسجي - أزرق - ذهبي - أخضر", "أزرق - بنفسجي - ذهبي - أخضر", "بنفسجي - ذهبي - أزرق - أخضر", "أخضر - أزرق - بنفسجي - ذهبي"), listOf("Purple - Blue - Gold - Green", "Blue - Purple - Gold - Green", "Purple - Gold - Blue - Green", "Green - Blue - Purple - Gold"), 0, "الترتيب يبدأ بالبنفسجي ثم الأزرق فالذهبي فالأخضر.", "Order starts with Purple, then Blue, Gold, Green.", visualHint = "⚡💜 • 💠💙 • ⭐💛 • 🔋💚"),
        BrainQuestion("q_mem_3", BrainCategory.MEMORY, 2, 14, "ما هو الرقم الرابع في التسلسل التالي؟", "Which symbol was 4th in the flashed sequence?", listOf("K", "9", "X", "4"), listOf("K", "9", "X", "4"), 1, "التسلسل هو A - 4 - X - 9 - K والرابع هو 9.", "Sequence was A - 4 - X - 9 - K; 4th item is 9.", visualHint = "A • 4 • X • 9 • K"),
        BrainQuestion("q_mem_4", BrainCategory.MEMORY, 3, 15, "اختر التسلسل العكسي للرموز المعروضة:", "Select the REVERSE order of the flashed sequence:", listOf("8 - 1 - 6 - 4", "4 - 6 - 1 - 8", "8 - 6 - 1 - 4", "4 - 1 - 6 - 8"), listOf("8 - 1 - 6 - 4", "4 - 6 - 1 - 8", "8 - 6 - 1 - 4", "4 - 1 - 6 - 8"), 0, "الأصل 4-6-1-8 وعكسه 8-1-6-4.", "Original 4-6-1-8 reversed is 8-1-6-4.", visualHint = "4 • 6 • 1 • 8"),
        BrainQuestion("q_mem_5", BrainCategory.MEMORY, 1, 14, "احفظ رمز الدخول السريع:", "Recall the arena access code:", listOf("1V1-88", "1V1-89", "1V2-88", "V11-88"), listOf("1V1-88", "1V1-89", "1V2-88", "V11-88"), 0, "الرمز المعروض هو 1V1-88.", "The flashed code was 1V1-88.", visualHint = "1V1-88"),

        // MATH (5+)
        BrainQuestion("q_math_1", BrainCategory.MATH, 1, 12, "ما ناتج: (18 × 3) - 14 ؟", "Compute: (18 × 3) - 14", listOf("40", "42", "38", "44"), listOf("40", "42", "38", "44"), 0, "18×3 = 54، و 54 - 14 = 40.", "18×3 = 54, and 54 - 14 = 40."),
        BrainQuestion("q_math_2", BrainCategory.MATH, 2, 12, "إذا كان مجموع الجوائز 200 نقطة وعمولة المنصة 25%، فما مكافأة الفائز؟", "If total pool is 200 pts and platform fee is 25%, what is the winner's reward?", listOf("150", "140", "160", "125"), listOf("150", "140", "160", "125"), 0, "75% من 200 يساوي 150 نقطة.", "75% of 200 equals 150 points."),
        BrainQuestion("q_math_3", BrainCategory.MATH, 2, 12, "أوجد قيمة X:  3X + 7 = 34", "Solve for X:  3X + 7 = 34", listOf("8", "9", "11", "7"), listOf("8", "9", "11", "7"), 1, "3X = 27 ومنها X = 9.", "3X = 27, therefore X = 9."),
        BrainQuestion("q_math_4", BrainCategory.MATH, 3, 14, "ما ناتج: 15% من 400 + 25؟", "What is 15% of 400 + 25?", listOf("75", "85", "95", "80"), listOf("75", "85", "95", "80"), 1, "15% من 400 = 60، و60 + 25 = 85.", "15% of 400 = 60, plus 25 = 85."),
        BrainQuestion("q_math_5", BrainCategory.MATH, 1, 12, "أكمل الناتج: 144 ÷ 12 + 19 = ؟", "Calculate: 144 ÷ 12 + 19", listOf("31", "29", "33", "30"), listOf("31", "29", "33", "30"), 0, "144 ÷ 12 = 12، و12 + 19 = 31.", "144 ÷ 12 = 12, plus 19 = 31."),

        // LOGIC (5+)
        BrainQuestion("q_logic_1", BrainCategory.LOGIC, 1, 15, "أكمل المتتالية: 2، 6، 12، 20، 30، ...", "Complete the sequence: 2, 6, 12, 20, 30, ...", listOf("40", "42", "44", "38"), listOf("40", "42", "44", "38"), 1, "الفروقات تزيد بمقدار 2 كل مرة (+4، +6، +8، +10، +12).", "Differences increase by 2 each step (+4, +6, +8, +10, +12)."),
        BrainQuestion("q_logic_2", BrainCategory.LOGIC, 2, 15, "كل الأبطال يملكون سرعة، وبعض السريعين أذكياء. أي عبارة صحيحة دائماً؟", "All champions have speed; some fast players are tacticians. Which must be true?", listOf("بعض الأبطال قد يكونون أذكياء", "كل الأذكياء أبطال", "لا يوجد بطل ذكي", "كل السريعين أبطال"), listOf("Some champions may be tacticians", "All tacticians are champions", "No champion is a tactician", "All fast players are champions"), 0, "لا يمكن الجزم بأن الكل أبطال، لكن التقاطع ممكن.", "Only the possibility of intersection holds universally."),
        BrainQuestion("q_logic_3", BrainCategory.LOGIC, 2, 15, "إذا سبقتَ المتسابق في المركز الثاني، فما مركزك الآن؟", "If you overtake the player in 2nd place, what place are you in?", listOf("الأول", "الثاني", "الثالث", "الرابع"), listOf("1st", "2nd", "3rd", "4th"), 1, "أنت أخذت مكان صاحب المركز الثاني فأصبحت الثاني.", "You take the 2nd place spot, so you are 2nd."),
        BrainQuestion("q_logic_4", BrainCategory.LOGIC, 3, 16, "أكمل النمط: A1, C3, F6, J10, ...", "Find the next term: A1, C3, F6, J10, ...", listOf("O15", "N14", "P16", "M13"), listOf("O15", "N14", "P16", "M13"), 0, "الأعداد المثلثية 1، 3، 6، 10، 15 والحرف رقم 15 هو O.", "Triangular positions 1, 3, 6, 10, 15 -> 15th letter is O."),
        BrainQuestion("q_logic_5", BrainCategory.LOGIC, 1, 14, "أي عنصر لا ينتمي للمجموعة؟", "Which item is the odd one out?", listOf("برونز", "فضة", "ذهب", "دبابة"), listOf("Bronze", "Silver", "Gold", "Tank"), 3, "الأولى أقسام تصنيف، والدبابة اسم لعبة.", "Bronze, Silver, Gold are rank divisions; Tank is a combat unit."),

        // VISION (5+)
        BrainQuestion("q_vis_1", BrainCategory.VISION, 1, 12, "في شبكة البصريات أدناه، كم عدد المثلثات الزرقاء (🔷)؟", "In the visual grid below, count the Blue Diamonds (🔷):", listOf("4", "5", "3", "6"), listOf("4", "5", "3", "6"), 1, "يوجد 5 رموز 🔷 وسط المجموعة.", "There are exactly 5 🔷 icons in the grid.", visualHint = "🔷 🟣 🔷 ⭐ 🔷 🟣 🔷 ⭐ 🔷"),
        BrainQuestion("q_vis_2", BrainCategory.VISION, 2, 12, "حدد الرمز الفريد المختلف في السطر البصري:", "Spot the single unique target symbol in the grid:", listOf("🔺", "🟣", "💠", "⚡"), listOf("🔺", "🟣", "💠", "⚡"), 0, "الرمز 🔺 ظهر مرة واحدة فقط.", "Only 🔺 appears once in the matrix.", visualHint = "💠 💠 🟣 💠 🔺 🟣 💠 🟣"),
        BrainQuestion("q_vis_3", BrainCategory.VISION, 2, 12, "أي لون متكرر أكثر في مصفوفة الطاقة؟", "Which energy node appears most frequently?", listOf("بنفسجي (🟣)", "أزرق (🔵)", "ذهبي (🟡)", "أخضر (🟢)"), listOf("Purple (🟣)", "Blue (🔵)", "Gold (🟡)", "Green (🟢)"), 1, "الأزرق 🔵 يتكرر 4 مرات مقابل 2 للبنفسجي.", "Blue 🔵 appears 4 times vs 2 for Purple.", visualHint = "🔵 🟣 🔵 🟡 🔵 🟢 🟣 🔵"),
        BrainQuestion("q_vis_4", BrainCategory.VISION, 3, 13, "كم عدداً زوجياً يوجد داخل المصفوفة البصرية؟", "How many EVEN numbers appear in the visual radar?", listOf("3", "4", "5", "2"), listOf("3", "4", "5", "2"), 1, "الأعداد الزوجية هي 14، 8، 22، 6 (المجموع 4).", "Even numbers are 14, 8, 22, 6 -> 4 total.", visualHint = "17 • 14 • 9 • 8 • 31 • 22 • 5 • 6"),
        BrainQuestion("q_vis_5", BrainCategory.VISION, 1, 12, "ما هي الزاوية الموجودة في الصف السفلي جهة اليمين؟", "Which symbol sits at the bottom-right radar slot?", listOf("🛡️", "⚔️", "🚀", "🎯"), listOf("🛡️", "⚔️", "🚀", "🎯"), 2, "الصف الثاني ينتهي برمز الصاروخ 🚀.", "Row 2 ends with 🚀.", visualHint = "Row1: 🛡️ ⚔️ 🎯\nRow2: ⚡ 💎 🚀"),

        // REFLEX (5+)
        BrainQuestion("q_ref_1", BrainCategory.REFLEX, 1, 10, "اختبار سرعة الاستجابة! اضغط فور تحول المفاعل إلى الأخضر.", "Reaction test! Tap immediately when the reactor turns GREEN.", listOf("ضغط فوري", "تأخير", "تفويت", "خطأ"), listOf("Instant Tap", "Delayed", "Missed", "Fault"), 0, "الضغط خلال أقل من 350ms يمنحك العلامة الكاملة.", "Tapping under 350ms awards maximum reflex points."),
        BrainQuestion("q_ref_2", BrainCategory.REFLEX, 2, 10, "تحدي ردة الفعل المزدوج! التقط الإشارة الكهربائية.", "Hyper-Reflex test! Lock onto the green signal.", listOf("ضغط فوري", "تأخير", "تفويت", "خطأ"), listOf("Instant Tap", "Delayed", "Missed", "Fault"), 0, "سرعة استجابتك تحدد تفوقك في جولة ردة الفعل.", "Your reaction millisecond score determines round points."),
        BrainQuestion("q_ref_3", BrainCategory.REFLEX, 2, 10, "اضغط الهدف المضيء لحظة ظهوره!", "Hit the illuminated target the instant it activates!", listOf("ضغط فوري", "تأخير", "تفويت", "خطأ"), listOf("Instant Tap", "Delayed", "Missed", "Fault"), 0, "تجنب الضغط المبكر قبل الإشارة الخضراء.", "Avoid false starts before the green signal."),
        BrainQuestion("q_ref_4", BrainCategory.REFLEX, 3, 10, "اختبار قناص النخبة — استجب في أقل من 300ms!", "Elite sniper reflex — react under 300ms!", listOf("ضغط فوري", "تأخير", "تفويت", "خطأ"), listOf("Instant Tap", "Delayed", "Missed", "Fault"), 0, "استجابة النخبة تمنح نقاطاً إضافية.", "Sub-300ms reaction yields maximum score."),
        BrainQuestion("q_ref_5", BrainCategory.REFLEX, 1, 10, "الجولة الحاسمة: اضغط عند رؤية الضوء الأخضر!", "Final reflex pulse: strike on green flash!", listOf("ضغط فوري", "تأخير", "تفويت", "خطأ"), listOf("Instant Tap", "Delayed", "Missed", "Fault"), 0, "التركيز المستمر يضمن الفوز.", "Steady focus locks in the round victory.")
    )

    fun initialPackages(): List<PointPackage> = listOf(
        PointPackage("pkg_100", 100, 10, "باقة تجريبية مجانية", "Free Demo Starter", enabled = true),
        PointPackage("pkg_500", 500, 75, "باقة تنافسية تجريبية", "Free Demo Pro", enabled = true),
        PointPackage("pkg_1000", 1000, 200, "باقة النخبة التجريبية", "Free Demo Elite", enabled = true)
    )

    fun initialWallet(): WalletStateEntity = WalletStateEntity(
        id = "primary_wallet",
        currentPoints = 2500,
        availablePoints = 2500,
        reservedPoints = 0,
        totalEarned = 3450,
        totalSpent = 950,
        platformCommissionPool = 350
    )

    fun initialTransactions(): List<WalletTransaction> {
        val now = System.currentTimeMillis()
        return listOf(
            WalletTransaction("tx_1", "TX-DEMO-1001", TxType.DEMO_PACKAGE_GRANT, 1500, 1500, "رصيد ترحيبي للحساب التجريبي", "Demo Account Welcome Grant", TxStatus.COMPLETED, "DEMO_VIRTUAL", "", now - 86_400_000L * 3),
            WalletTransaction("tx_2", "TX-BD-1002", TxType.MATCH_REWARD_PAYOUT, 150, 1650, "فوز في مبارزة العقول (75% من 200)", "Brain Duel Win Payout (75% of 200)", TxStatus.COMPLETED, "DEMO_VIRTUAL", "", now - 86_400_000L * 2),
            WalletTransaction("tx_3", "TX-UPG-1003", TxType.UPGRADE_PURCHASE, -180, 1470, "شراء جهاز التوجيه الليزري للدبابة", "Purchased Tank Laser Aim-Assist", TxStatus.COMPLETED, "DEMO_VIRTUAL", "", now - 86_400_000L),
            WalletTransaction("tx_4", "TX-PKG-1004", TxType.DEMO_PACKAGE_GRANT, 1030, 2500, "منحة باقة تجريبية للتجربة", "Demo Testing Package Grant", TxStatus.COMPLETED, "DEMO_VIRTUAL", "", now - 3_600_000L * 6)
        )
    }

    fun initialMatches(): List<MatchRecord> {
        val now = System.currentTimeMillis()
        return listOf(
            MatchRecord("m_1", "TX-BD-1002", GameId.BRAIN_DUEL, GameMode.RANKED, PlayStyle.TURN_BASED, "Bot-Cipher (Inter.)", true, 1320, 840, 690, true, false, 100, 200, 50, 150, 14, now - 86_400_000L * 2),
            MatchRecord("m_2", "TX-TB-1005", GameId.TANK_BATTLE, GameMode.PRACTICE, PlayStyle.REAL_TIME, "Bot-Vortex (Inter.)", true, 1410, 3, 1, true, false, 0, 0, 0, 0, 0, now - 86_400_000L),
            MatchRecord("m_3", "TX-AF-1006", GameId.ARENA_FIGHT, GameMode.RANKED, PlayStyle.REAL_TIME, "Bot-Nova (Advanced)", true, 1690, 1, 2, false, false, 100, 200, 50, 150, -9, now - 3_600_000L * 10)
        )
    }

    fun initialMissions(): List<MissionItem> = listOf(
        MissionItem("mis_d1", MissionType.DAILY, "مبارز العقول اليومي", "Daily Mind Duelist", "أكمل مباراة واحدة في مبارزة العقول", "Complete 1 Ultimate Brain Duel match", 1, 1, 120, 150, claimed = false),
        MissionItem("mis_d2", MissionType.DAILY, "قائد الدبابات", "Tank Skirmisher", "العب مواجهة في معركة الدبابات", "Play 1 Tank Battle match", 0, 1, 100, 120, claimed = false),
        MissionItem("mis_w1", MissionType.WEEKLY, "نجم السلسلة الأسبوعي", "Weekly Streak Star", "حقق 3 انتصارات في أي لعبة مهارة", "Win 3 skill-based 1v1 matches", 2, 3, 350, 500, cosmeticReward = "Neon Frame", claimed = false),
        MissionItem("mis_a1", MissionType.ACHIEVEMENT, "خبير التجهيز", "Armory Tactician", "امتلك 3 تطويرات قتالية", "Own 3 equipment upgrades", 3, 3, 250, 300, cosmeticReward = "Armory Badge", claimed = false),
        MissionItem("mis_m1", MissionType.MILESTONE, "الوصول للقسم الذهبي", "Gold Division Milestone", "بلوغ تصنيف 1300 Elo على الأقل", "Reach 1300+ Elo rating", 1460, 1300, 400, 600, cosmeticReward = "Gold Crest", claimed = true)
    )

    fun initialTournaments(): List<TournamentItem> = listOf(
        TournamentItem(
            id = "tour_brain_s1",
            titleAr = "بطولة النخبة لمبارزة العقول",
            titleEn = "Brain Duel Masters Cup",
            gameId = GameId.BRAIN_DUEL,
            format = TournamentFormat.SINGLE_ELIMINATION,
            maxPlayers = 8,
            registeredPlayers = listOf("Tariq_GM", "LinaPulse", "NourLogic", "Bot-Apex", "Bot-Cipher"),
            userRegistered = false,
            entryFeeDemo = 100,
            prizePoolDemo = 600,
            minDivision = RankDivision.SILVER,
            scheduleAr = "تبدأ اليوم • 21:00 بتوقيت دمشق",
            scheduleEn = "Starts Today • 21:00 Local",
            status = "OPEN",
            bracketPairs = listOf("Tariq_GM vs Bot-Cipher", "LinaPulse vs NourLogic", "Bot-Apex vs TBD", "QF4: Open Slot")
        ),
        TournamentItem(
            id = "tour_tank_s1",
            titleAr = "كأس الدروع الثقيلة للدبابات",
            titleEn = "Heavy Armor Tank Clash",
            gameId = GameId.TANK_BATTLE,
            format = TournamentFormat.DOUBLE_ELIMINATION,
            maxPlayers = 8,
            registeredPlayers = listOf("OmarTank", "Bot-Vortex", "KareemX", "Bot-Titan"),
            userRegistered = true,
            entryFeeDemo = 100,
            prizePoolDemo = 600,
            minDivision = RankDivision.BRONZE,
            scheduleAr = "مباشر الآن • ربع النهائي",
            scheduleEn = "Live Now • Quarterfinals",
            status = "ACTIVE",
            bracketPairs = listOf("OmarTank vs Bot-Titan", "KareemX vs Bot-Vortex", "Lower Bracket R1 Ready")
        ),
        TournamentItem(
            id = "tour_arena_rr",
            titleAr = "دوري أبطال الساحة المداري",
            titleEn = "Arena & Rocket Round Robin",
            gameId = GameId.ARENA_FIGHT,
            format = TournamentFormat.ROUND_ROBIN,
            maxPlayers = 6,
            registeredPlayers = listOf("LinaPulse", "RamiShadow", "ZaidOrbit", "Bot-Nova"),
            userRegistered = false,
            entryFeeDemo = 50,
            prizePoolDemo = 300,
            minDivision = RankDivision.BRONZE,
            scheduleAr = "نهاية الأسبوع • دوري كامل",
            scheduleEn = "Weekend League • Round Robin",
            status = "OPEN",
            bracketPairs = listOf("LinaPulse vs RamiShadow", "ZaidOrbit vs Bot-Nova", "LinaPulse vs ZaidOrbit")
        )
    )

    fun initialPromos(): List<PromoBanner> = listOf(
        PromoBanner(
            id = "promo_1",
            titleAr = "الموسم الأول: نهضة الساحة",
            titleEn = "SEASON 1: ARENA ASCENDANCY",
            subtitleAr = "تنافس في مبارزة العقول من 10 جولات وارفع تصنيفك إلى غراند ماستر!",
            subtitleEn = "Compete in 10-round Brain Duel and climb divisions from Bronze to Grandmaster.",
            ctaAr = "ادخل المبارزة",
            ctaEn = "Enter Duel",
            placement = PromoPlacement.HOME,
            priority = 1,
            active = true,
            audience = "All Players",
            startDate = "2026-11-01",
            endDate = "2026-12-31"
        ),
        PromoBanner(
            id = "promo_2",
            titleAr = "تحديث ترسانة الدبابات 2.0",
            titleEn = "TANK ARMORY 2.0 LIVE",
            subtitleAr = "افتح قذائف البلازما ومظهر الأوبسيديان بنقاطك التجريبية الآن.",
            subtitleEn = "Unlock Plasma AP Shells and Neon Cyber Skins using your demo points.",
            ctaAr = "متجر التطويرات",
            ctaEn = "Upgrade Shop",
            placement = PromoPlacement.GAMES,
            priority = 2,
            active = true,
            audience = "Tank Commanders",
            startDate = "2026-11-10",
            endDate = "2026-12-15"
        ),
        PromoBanner(
            id = "promo_3",
            titleAr = "تنويه النظام الاقتصادي التجريبي",
            titleEn = "DEMO ECONOMY NOTICE",
            subtitleAr = "توزيع الجوائز يتم بنسبة 75% للفائز و25% للمنصة مرة واحدة لكل مباراة كاملة.",
            subtitleEn = "Skill match payouts apply 75% winner / 25% platform ONCE per completed match.",
            ctaAr = "تفاصيل المحفظة",
            ctaEn = "View Wallet",
            placement = PromoPlacement.WALLET,
            priority = 3,
            active = true,
            audience = "All Players",
            startDate = "2026-11-01",
            endDate = "2027-01-01"
        )
    )
}
