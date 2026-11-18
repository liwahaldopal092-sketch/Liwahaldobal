package com.example.data.local

import com.example.domain.model.*
import com.example.domain.security.PasswordHasher

object SeedData {

    val aiBots: List<BotProfile> = listOf(
        BotProfile("bot_rookie", "روبوت-ألفا (مبتدئ)", "Bot-Alpha (Beginner)", "B1", 4, 980, BotDifficulty.BEGINNER, GameId.BRAIN_DUEL, 12, 18),
        BotProfile("bot_cipher", "روبوت-سايفر (متوسط)", "Bot-Cipher (Inter.)", "B2", 9, 1320, BotDifficulty.INTERMEDIATE, GameId.BRAIN_DUEL, 34, 24),
        BotProfile("bot_vortex", "روبوت-فورتكس (متوسط)", "Bot-Vortex (Inter.)", "B3", 11, 1410, BotDifficulty.INTERMEDIATE, GameId.TANK_BATTLE, 41, 29),
        BotProfile("bot_nova", "روبوت-نوفا (متقدم)", "Bot-Nova (Advanced)", "B4", 16, 1690, BotDifficulty.ADVANCED, GameId.ARENA_FIGHT, 68, 22),
        BotProfile("bot_titan", "روبوت-تايتان (متقدم)", "Bot-Titan (Advanced)", "B5", 18, 1780, BotDifficulty.ADVANCED, GameId.ROCKET_DUEL, 74, 25),
        BotProfile("bot_apex", "روبوت-أبيكس (خبير)", "Bot-Apex (Expert)", "B6", 25, 2120, BotDifficulty.EXPERT, GameId.BRAIN_DUEL, 120, 19),
        BotProfile("bot_cue_pro", "روبوت-كيو ماستر (متوسط)", "Bot-CueMaster (Inter.)", "B7", 14, 1490, BotDifficulty.INTERMEDIATE, GameId.BILLIARDS, 45, 21),
        BotProfile("bot_clash_ai", "روبوت-كلاش تكتيكي (متقدم)", "Bot-ClashBot (Advanced)", "B8", 17, 1720, BotDifficulty.ADVANCED, GameId.COLOR_CLASH, 61, 27)
    )

    private fun hashedPlayer(
        id: String,
        username: String,
        displayNameAr: String,
        displayNameEn: String,
        avatarTag: String,
        level: Int,
        xp: Int,
        elo: Int,
        wins: Int,
        losses: Int,
        winStreak: Int,
        lossStreak: Int,
        isCurrentUser: Boolean = false,
        email: String,
        phone: String = "",
        referralCode: String,
        rawPassword: String,
        rawRecoveryKey: String,
        role: AdminRole = AdminRole.NONE,
        badges: List<String> = emptyList(),
        favoriteGame: GameId = GameId.BRAIN_DUEL,
        isPrimarySuperAdmin: Boolean = false
    ): PlayerAccount {
        val salt = PasswordHasher.generateSaltHex()
        val hash = PasswordHasher.hashPassword(rawPassword, salt)
        val recHash = PasswordHasher.sha256Hex(rawRecoveryKey.trim().uppercase())
        val now = System.currentTimeMillis()
        return PlayerAccount(
            id = id, username = username, displayNameAr = displayNameAr, displayNameEn = displayNameEn,
            avatarTag = avatarTag, level = level, xp = xp, eloRating = elo, wins = wins, losses = losses,
            winStreak = winStreak, lossStreak = lossStreak, isCurrentUser = isCurrentUser, isDemoAccount = false,
            isBot = false, isSuspended = false, adminRole = role, badges = badges, favoriteGame = favoriteGame,
            email = email, phone = phone, accountStatus = AccountStatus.ACTIVE,
            referralCode = referralCode, passwordHash = hash, passwordSalt = salt,
            recoveryKeyHash = recHash, createdAt = now, lastLoginAt = now,
            isPrimarySuperAdmin = isPrimarySuperAdmin
        )
    }

    fun officialSupportPlayer(): PlayerAccount {
        val now = System.currentTimeMillis()
        val salt = PasswordHasher.generateSaltHex()
        val hash = PasswordHasher.hashPassword("1V1_OFFICIAL_CHANNEL_LOCKED", salt)
        return PlayerAccount(
            id = OFFICIAL_SUPPORT_USER_ID,
            username = "1V1_SUPPORT",
            displayNameAr = OFFICIAL_SUPPORT_DISPLAY_NAME,
            displayNameEn = OFFICIAL_SUPPORT_DISPLAY_NAME,
            avatarTag = "1V1",
            level = 99,
            xp = 99_999,
            eloRating = 3000,
            wins = 0,
            losses = 0,
            winStreak = 0,
            lossStreak = 0,
            isCurrentUser = false,
            isDemoAccount = false,
            isBot = false,
            isSuspended = false,
            adminRole = AdminRole.NONE,
            badges = listOf("Verified Official", "Support Channel"),
            favoriteGame = GameId.BRAIN_DUEL,
            email = "support@1v1club.local",
            phone = "",
            accountStatus = AccountStatus.ACTIVE,
            referralCode = "1V1-SUPPORT",
            passwordHash = hash,
            passwordSalt = salt,
            recoveryKeyHash = "",
            createdAt = now,
            lastLoginAt = now
        )
    }

    fun initialPlayers(): List<PlayerAccount> = listOf(
        hashedPlayer(
            id = "player_current", username = "KareemX", displayNameAr = "كريم إكس", displayNameEn = "KareemX",
            avatarTag = "KX", level = 12, xp = 2450, elo = 1460, wins = 28, losses = 11, winStreak = 4, lossStreak = 0,
            isCurrentUser = true, email = "kareem@1v1club.local", phone = "+963900001001",
            referralCode = "1V1-KAR2026", rawPassword = "1v1player", rawRecoveryKey = "1V1-KARE-EM26",
            role = AdminRole.NONE, badges = listOf("Brain Tactician", "Tank Commander", "Early Challenger"),
            favoriteGame = GameId.BRAIN_DUEL
        ),
        hashedPlayer(
            id = "demo_1", username = "Tariq_GM", displayNameAr = "طارق غراند", displayNameEn = "Tariq_GM",
            avatarTag = "TG", level = 29, xp = 8900, elo = 2340, wins = 142, losses = 24, winStreak = 9, lossStreak = 0,
            email = "tariq@1v1club.local", referralCode = "1V1-TRQ2340", rawPassword = "1v1player", rawRecoveryKey = "1V1-TRQG-M234",
            badges = listOf("Grandmaster S1", "100 Wins"), favoriteGame = GameId.BRAIN_DUEL
        ),
        hashedPlayer(
            id = "demo_2", username = "LinaPulse", displayNameAr = "لينا بالس", displayNameEn = "LinaPulse",
            avatarTag = "LP", level = 24, xp = 6400, elo = 2060, wins = 98, losses = 29, winStreak = 5, lossStreak = 0,
            email = "lina@1v1club.local", referralCode = "1V1-LIN2060", rawPassword = "1v1player", rawRecoveryKey = "1V1-LINA-2060",
            badges = listOf("Reflex Queen"), favoriteGame = GameId.ARENA_FIGHT
        ),
        hashedPlayer(
            id = "demo_3", username = "OmarTank", displayNameAr = "عمر تانك", displayNameEn = "OmarTank",
            avatarTag = "OT", level = 21, xp = 5200, elo = 1840, wins = 81, losses = 31, winStreak = 3, lossStreak = 0,
            email = "omar@1v1club.local", referralCode = "1V1-OMR1840", rawPassword = "1v1player", rawRecoveryKey = "1V1-OMAR-1840",
            badges = listOf("Armor Ace"), favoriteGame = GameId.TANK_BATTLE
        ),
        hashedPlayer(
            id = "demo_4", username = "ZaidOrbit", displayNameAr = "زيد أوربت", displayNameEn = "ZaidOrbit",
            avatarTag = "ZO", level = 18, xp = 4100, elo = 1660, wins = 64, losses = 33, winStreak = 2, lossStreak = 0,
            email = "zaid@1v1club.local", referralCode = "1V1-ZAD1660", rawPassword = "1v1player", rawRecoveryKey = "1V1-ZAID-1660",
            badges = listOf("Rocket Pilot"), favoriteGame = GameId.ROCKET_DUEL
        ),
        hashedPlayer(
            id = "demo_5", username = "NourLogic", displayNameAr = "نور لوجيك", displayNameEn = "NourLogic",
            avatarTag = "NL", level = 15, xp = 3200, elo = 1520, wins = 52, losses = 28, winStreak = 0, lossStreak = 1,
            email = "nour@1v1club.local", referralCode = "1V1-NOR1520", rawPassword = "1v1player", rawRecoveryKey = "1V1-NOUR-1520",
            badges = listOf("Math Master"), favoriteGame = GameId.BRAIN_DUEL
        ),
        // Separated Administrative Operator Accounts (never active as default player)
        hashedPlayer(
            id = "admin_super", username = "RootCommander", displayNameAr = "المدير الأعلى للنظام", displayNameEn = "Root Commander",
            avatarTag = "SA", level = 50, xp = 15000, elo = 2500, wins = 0, losses = 0, winStreak = 0, lossStreak = 0,
            email = "superadmin@1v1club.local", phone = "+963900009999",
            referralCode = "1V1-ROOT001", rawPassword = "1v1@SuperAdmin", rawRecoveryKey = "1V1-ROOT-9999",
            role = AdminRole.SUPER_ADMIN, badges = listOf("System Architect"),
            isPrimarySuperAdmin = true
        ),
        hashedPlayer(
            id = "admin_ops", username = "OpsModerator", displayNameAr = "مشرف العمليات", displayNameEn = "Operations Admin",
            avatarTag = "AD", level = 35, xp = 9500, elo = 1900, wins = 0, losses = 0, winStreak = 0, lossStreak = 0,
            email = "admin@1v1club.local", phone = "+963900008888",
            referralCode = "1V1-ADMN002", rawPassword = "1v1@AdminOps", rawRecoveryKey = "1V1-ADMN-8888",
            role = AdminRole.ADMIN, badges = listOf("Arena Moderator")
        ),
        hashedPlayer(
            id = "admin_cms", username = "ContentManager", displayNameAr = "مدير المحتوى والحملات", displayNameEn = "Content Manager",
            avatarTag = "MG", level = 30, xp = 8000, elo = 1700, wins = 0, losses = 0, winStreak = 0, lossStreak = 0,
            email = "manager@1v1club.local", phone = "+963900007777",
            referralCode = "1V1-MGR0003", rawPassword = "1v1@ManagerCms", rawRecoveryKey = "1V1-MGRC-7777",
            role = AdminRole.MANAGER, badges = listOf("CMS Curator")
        )
    )

    fun initialGames(): List<GameCatalogItem> = listOf(
        GameCatalogItem(
            id = GameId.BRAIN_DUEL, titleAr = "مبارزة العقول القصوى", titleEn = "ULTIMATE BRAIN DUEL",
            subtitleAr = "اللعبة الرئيسية • 10 جولات", subtitleEn = "Flagship • 10 Rounds",
            descAr = "مواجهة ذهنية من 10 جولات عبر 5 فئات: الذاكرة، الرياضيات، المنطق، الإدراك البصري، وردة الفعل.",
            descEn = "10-round flagship mind duel across Memory, Math, Logic, Vision, and Reflex with timed scoring.",
            category = GameCategory.SKILL_DUEL, featured = true, entryFeeDemo = 100, defaultRewardDemo = 150,
            rulesAr = "10 جولات بأسئلة متعددة الفئات؛ كل إجابة أسرع تمنح نقاطاً أعلى. عمولة المنصة 25% تُحسب مرة واحدة على إجمالي الوعاء.",
            rulesEn = "10 rounds across 5 cognitive categories. Faster accurate answers earn higher score. 25% platform fee applies once per match.",
            difficultyLevel = 2, stagesCount = 5, roundsCount = 10, roundDurationSec = 14, minLevelRequired = 1,
            matchmakingTimeoutSec = 20, botsEnabled = true, sortOrder = 1
        ),
        GameCatalogItem(
            id = GameId.TANK_BATTLE, titleAr = "معركة الدبابات", titleEn = "TANK BATTLE",
            subtitleAr = "قتال تكتيكي ثنائي الأبعاد", subtitleEn = "2D Tactical Tank Arena",
            descAr = "قتال دبابات 1 ضد 1 مع خرائط متعددة، دروع، ذخائر خاصة، ومتجر تطويرات كامل.",
            descEn = "Top-down 2D tank duel with cover obstacles, armor, special shells, real-time or turn-based modes, and upgrade shop.",
            category = GameCategory.SKILL_DUEL, featured = true, entryFeeDemo = 100, defaultRewardDemo = 150,
            rulesAr = "دمّر درع وصحة دبابة الخصم قبل انتهاء الوقت. التطويرات تزيد الدرع والسرعة والقوة.",
            rulesEn = "Deplete opponent hull & armor before timer ends. Armory upgrades enhance armor, reload speed, and damage.",
            difficultyLevel = 2, stagesCount = 3, roundsCount = 1, roundDurationSec = 75, minLevelRequired = 1,
            matchmakingTimeoutSec = 20, botsEnabled = true, sortOrder = 2
        ),
        GameCatalogItem(
            id = GameId.ARENA_FIGHT, titleAr = "قتال الساحة", titleEn = "ARENA FIGHT",
            subtitleAr = "مبارزة قتالية مستقبلية", subtitleEn = "Futuristic 1v1 Fighter",
            descAr = "اختر مقاتلك والساحة واستخدم الهجوم والدفاع والاندفاع والقدرات الخاصة لهزيمة خصمك.",
            descEn = "Select cyber duelists and arenas; chain strikes, blocks, dashes, and ultimate abilities.",
            category = GameCategory.SKILL_DUEL, featured = true, entryFeeDemo = 100, defaultRewardDemo = 150,
            rulesAr = "اقترب من الخصم، صد الهجمات لتقليص الضرر، واشحن الطاقة لتفعيل الضربة القاضية.",
            rulesEn = "Close distance, time blocks to mitigate strikes, and charge energy for your special ability.",
            difficultyLevel = 3, stagesCount = 2, roundsCount = 3, roundDurationSec = 60, minLevelRequired = 1,
            matchmakingTimeoutSec = 20, botsEnabled = true, sortOrder = 3
        ),
        GameCatalogItem(
            id = GameId.ROCKET_DUEL, titleAr = "مبارزة الصواريخ", titleEn = "ROCKET DUEL",
            subtitleAr = "قتال فضائي 1 ضد 1", subtitleEn = "Orbital Interceptor Duel",
            descAr = "ناور بمركبتك الفضائية، أطلق الصواريخ الموجهة، وفعل دروع الطاقة في خرائط مدارية.",
            descEn = "Maneuver orbital interceptors, fire homing rockets, manage shield energy, and equip weapon upgrades.",
            category = GameCategory.SKILL_DUEL, featured = false, entryFeeDemo = 100, defaultRewardDemo = 150,
            rulesAr = "وجّه الصواريخ المدارية وأدر طاقة الدرع للانتصار في المعركة الفضائية.",
            rulesEn = "Pilot orbital interceptors, launch guided rockets, and manage shield energy.",
            difficultyLevel = 3, stagesCount = 2, roundsCount = 1, roundDurationSec = 60, minLevelRequired = 2,
            matchmakingTimeoutSec = 20, botsEnabled = true, sortOrder = 4
        ),
        GameCatalogItem(
            id = GameId.NUMBER_DRAW, titleAr = "سحب الأرقام (1–80)", titleEn = "NUMBER DRAW (1–80)",
            subtitleAr = "تحدي الأرقام الموثق", subtitleEn = "Audited Number Challenge",
            descAr = "اختر 5 أرقام من 1 إلى 80 مع نظام سحب شفاف واحتمالات معلنة.",
            descEn = "Pick 5 numbers from 1 to 80 with published payout tiers and auditable randomization.",
            category = GameCategory.CHANCE_DEMO, featured = false, supportsRanked = false, supportsTournament = false,
            supportsRealTime = false, entryFeeDemo = 0, defaultRewardDemo = 60, isChanceDemoOnly = true,
            rulesAr = "احتمالات الفوز منشورة ونتيجة كل محاولة مسجلة ببصمة تحقق.",
            rulesEn = "Published odds and cryptographic digest verification recorded for every draw.",
            difficultyLevel = 1, stagesCount = 1, roundsCount = 1, roundDurationSec = 30, minLevelRequired = 1,
            matchmakingTimeoutSec = 10, botsEnabled = false, sortOrder = 5
        ),
        GameCatalogItem(
            id = GameId.SCRATCHY, titleAr = "امسح واربح (Scratchy)", titleEn = "SCRATCHY SCRATCHY",
            subtitleAr = "بطاقات كشط رقمية", subtitleEn = "Digital Scratch Cards",
            descAr = "اكشط البطاقات الرقمية واكشف مكافآتك وفق جدول الاحتمالات المنشور.",
            descEn = "Interactive foil scratch cards governed by transparent prize probability tiers.",
            category = GameCategory.CHANCE_DEMO, featured = false, supportsRanked = false, supportsTournament = false,
            supportsRealTime = false, entryFeeDemo = 0, defaultRewardDemo = 80, isChanceDemoOnly = true,
            difficultyLevel = 1, stagesCount = 3, roundsCount = 1, roundDurationSec = 20, sortOrder = 6
        ),
        GameCatalogItem(
            id = GameId.SPIN_WHEEL, titleAr = "عجلة الحظ", titleEn = "SPIN WHEEL",
            subtitleAr = "عجلة المكافآت الموثقة", subtitleEn = "Audited Spin Wheel",
            descAr = "عجلة متحركة بقطاعات مخصصة من لوحة الإدارة وتوليد نتيجة مستقل قبل الحركة.",
            descEn = "Admin-configurable wheel segments; outcome is selected by SecureRandom prior to wheel rotation.",
            category = GameCategory.CHANCE_DEMO, featured = false, supportsRanked = false, supportsTournament = false,
            supportsRealTime = false, entryFeeDemo = 0, defaultRewardDemo = 100, isChanceDemoOnly = true,
            difficultyLevel = 1, stagesCount = 1, roundsCount = 1, roundDurationSec = 15, sortOrder = 7
        ),
        GameCatalogItem(
            id = GameId.LUCKY_777, titleAr = "777 جاكبوت المحظوظ", titleEn = "777 LUCKY JACKPOT",
            subtitleAr = "بكرات 0–9 الموثقة", subtitleEn = "Audited 3-Reel Jackpot",
            descAr = "لعبة مستقلة بثلاث بكرات أرقام (0–9) وجوائز واحتمالات مدققة ومعلنة.",
            descEn = "3-reel 0–9 game driven by published prize tiers and immutable result logs.",
            category = GameCategory.CHANCE_DEMO, featured = false, supportsRanked = false, supportsTournament = false,
            supportsRealTime = false, entryFeeDemo = 0, defaultRewardDemo = 150, isChanceDemoOnly = true,
            difficultyLevel = 1, stagesCount = 1, roundsCount = 1, roundDurationSec = 15, sortOrder = 8
        ),
        GameCatalogItem(
            id = GameId.BILLIARDS, titleAr = "تحدي البلياردو 3D", titleEn = "BILLIARDS CHALLENGE 3D",
            subtitleAr = "بلياردو 8-Ball ثلاثي الأبعاد", subtitleEn = "3D 8-Ball Physics Pool",
            descAr = "طاولة بلياردو 3D حقيقية مع فيزياء تصادم دقيقة، دوران الكرة، وعصي مخصصة 1 ضد 1.",
            descEn = "Interactive 3D 8-Ball pool with real cue aiming, spin English, pocket physics, and cosmetic cue shop.",
            category = GameCategory.SKILL_DUEL, featured = true, entryFeeDemo = 100, defaultRewardDemo = 150,
            rulesAr = "قواعد 8-Ball القياسية: أدخل مجموعتك كاملة ثم الكرة السوداء 8، وتجنب أخطاء إسقاط الكرة البيضاء.",
            rulesEn = "Standard 8-Ball rules: pocket your suit group then legally sink the 8-ball while avoiding scratches.",
            difficultyLevel = 2, stagesCount = 1, roundsCount = 1, roundDurationSec = 180, minLevelRequired = 1,
            matchmakingTimeoutSec = 20, botsEnabled = true, sortOrder = 9
        ),
        GameCatalogItem(
            id = GameId.COLOR_CLASH, titleAr = "صراع الألوان 3D (Color Clash)", titleEn = "COLOR CLASH 3D",
            subtitleAr = "حرب الأراضي والأبراج 1 ضد 1", subtitleEn = "3D Territory & Turret Warfare",
            descAr = "معركة 3D تكتيكية بين الفريق الأحمر والأزرق: أطلق الأسلحة من البطاقات السفلية واستولِ على الساحة.",
            descEn = "3D RED vs BLUE tactical territory battle with bottom weapon deck, turrets, barriers, and base siege.",
            category = GameCategory.SKILL_DUEL, featured = true, entryFeeDemo = 100, defaultRewardDemo = 150,
            rulesAr = "انشر الأسلحة والأبراج عبر طاقة الساحة للاستيلاء على المنطقة الزرقاء/الحمراء وتدمير القاعدة الرئيسية للخصم.",
            rulesEn = "Deploy tactical weapons & turrets with arena energy to capture opponent territory and destroy their base.",
            difficultyLevel = 2, stagesCount = 3, roundsCount = 1, roundDurationSec = 120, minLevelRequired = 1,
            matchmakingTimeoutSec = 20, botsEnabled = true, sortOrder = 10
        )
    )

    fun initialUpgrades(): List<UpgradeItem> = SeedDataNextGen.initialUpgrades()

    fun initialBrainQuestions(): List<BrainQuestion> = listOf(
        BrainQuestion("q_mem_1", BrainCategory.MEMORY, 1, 14, "احفظ تسلسل الرموز ثم اختره بالترتيب الصحيح:", "Memorize the code sequence and pick the exact match:", listOf("7 - 3 - 9 - 2", "7 - 9 - 3 - 2", "3 - 7 - 9 - 2", "7 - 3 - 2 - 9"), listOf("7 - 3 - 9 - 2", "7 - 9 - 3 - 2", "3 - 7 - 9 - 2", "7 - 3 - 2 - 9"), 0, "التسلسل الظاهر كان 7 ثم 3 ثم 9 ثم 2.", "The flashed sequence was 7 - 3 - 9 - 2.", visualHint = "7 • 3 • 9 • 2"),
        BrainQuestion("q_mem_2", BrainCategory.MEMORY, 2, 14, "تذكر ترتيب الألوان الكهربائية المعروضة:", "Recall the exact sequence of cyber nodes:", listOf("بنفسجي - أزرق - ذهبي - أخضر", "أزرق - بنفسجي - ذهبي - أخضر", "بنفسجي - ذهبي - أزرق - أخضر", "أخضر - أزرق - بنفسجي - ذهبي"), listOf("Purple - Blue - Gold - Green", "Blue - Purple - Gold - Green", "Purple - Gold - Blue - Green", "Green - Blue - Purple - Gold"), 0, "الترتيب يبدأ بالبنفسجي ثم الأزرق فالذهبي فالأخضر.", "Order starts with Purple, then Blue, Gold, Green.", visualHint = "⚡💜 • 💠💙 • ⭐💛 • 🔋💚"),
        BrainQuestion("q_mem_3", BrainCategory.MEMORY, 2, 14, "ما هو الرقم الرابع في التسلسل التالي؟", "Which symbol was 4th in the flashed sequence?", listOf("K", "9", "X", "4"), listOf("K", "9", "X", "4"), 1, "التسلسل هو A - 4 - X - 9 - K والرابع هو 9.", "Sequence was A - 4 - X - 9 - K; 4th item is 9.", visualHint = "A • 4 • X • 9 • K"),
        BrainQuestion("q_mem_4", BrainCategory.MEMORY, 3, 15, "اختر التسلسل العكسي للرموز المعروضة:", "Select the REVERSE order of the flashed sequence:", listOf("8 - 1 - 6 - 4", "4 - 6 - 1 - 8", "8 - 6 - 1 - 4", "4 - 1 - 6 - 8"), listOf("8 - 1 - 6 - 4", "4 - 6 - 1 - 8", "8 - 6 - 1 - 4", "4 - 1 - 6 - 8"), 0, "الأصل 4-6-1-8 وعكسه 8-1-6-4.", "Original 4-6-1-8 reversed is 8-1-6-4.", visualHint = "4 • 6 • 1 • 8"),
        BrainQuestion("q_mem_5", BrainCategory.MEMORY, 1, 14, "احفظ رمز الدخول السريع:", "Recall the arena access code:", listOf("1V1-88", "1V1-89", "1V2-88", "V11-88"), listOf("1V1-88", "1V1-89", "1V2-88", "V11-88"), 0, "الرمز المعروض هو 1V1-88.", "The flashed code was 1V1-88.", visualHint = "1V1-88"),
        BrainQuestion("q_math_1", BrainCategory.MATH, 1, 12, "ما ناتج: (18 × 3) - 14 ؟", "Compute: (18 × 3) - 14", listOf("40", "42", "38", "44"), listOf("40", "42", "38", "44"), 0, "18×3 = 54، و 54 - 14 = 40.", "18×3 = 54, and 54 - 14 = 40."),
        BrainQuestion("q_math_2", BrainCategory.MATH, 2, 12, "إذا كان مجموع الجوائز 200 نقطة وعمولة المنصة 25%، فما مكافأة الفائز؟", "If total pool is 200 pts and platform fee is 25%, what is the winner's reward?", listOf("150", "140", "160", "125"), listOf("150", "140", "160", "125"), 0, "75% من 200 يساوي 150 نقطة.", "75% of 200 equals 150 points."),
        BrainQuestion("q_math_3", BrainCategory.MATH, 2, 12, "أوجد قيمة X:  3X + 7 = 34", "Solve for X:  3X + 7 = 34", listOf("8", "9", "11", "7"), listOf("8", "9", "11", "7"), 1, "3X = 27 ومنها X = 9.", "3X = 27, therefore X = 9."),
        BrainQuestion("q_math_4", BrainCategory.MATH, 3, 14, "ما ناتج: 15% من 400 + 25؟", "What is 15% of 400 + 25?", listOf("75", "85", "95", "80"), listOf("75", "85", "95", "80"), 1, "15% من 400 = 60، و60 + 25 = 85.", "15% of 400 = 60, plus 25 = 85."),
        BrainQuestion("q_math_5", BrainCategory.MATH, 1, 12, "أكمل الناتج: 144 ÷ 12 + 19 = ؟", "Calculate: 144 ÷ 12 + 19", listOf("31", "29", "33", "30"), listOf("31", "29", "33", "30"), 0, "144 ÷ 12 = 12، و12 + 19 = 31.", "144 ÷ 12 = 12, plus 19 = 31."),
        BrainQuestion("q_logic_1", BrainCategory.LOGIC, 1, 15, "أكمل المتتالية: 2، 6، 12، 20، 30، ...", "Complete the sequence: 2, 6, 12, 20, 30, ...", listOf("40", "42", "44", "38"), listOf("40", "42", "44", "38"), 1, "الفروقات تزيد بمقدار 2 كل مرة.", "Differences increase by 2 each step."),
        BrainQuestion("q_logic_2", BrainCategory.LOGIC, 2, 15, "كل الأبطال يملكون سرعة، وبعض السريعين أذكياء. أي عبارة صحيحة دائماً؟", "All champions have speed; some fast players are tacticians. Which must be true?", listOf("بعض الأبطال قد يكونون أذكياء", "كل الأذكياء أبطال", "لا يوجد بطل ذكي", "كل السريعين أبطال"), listOf("Some champions may be tacticians", "All tacticians are champions", "No champion is a tactician", "All fast players are champions"), 0, "التقاطع ممكن منطقياً.", "Intersection is logically possible."),
        BrainQuestion("q_logic_3", BrainCategory.LOGIC, 2, 15, "إذا سبقتَ المتسابق في المركز الثاني، فما مركزك الآن؟", "If you overtake the player in 2nd place, what place are you in?", listOf("الأول", "الثاني", "الثالث", "الرابع"), listOf("1st", "2nd", "3rd", "4th"), 1, "أنت أخذت مكان صاحب المركز الثاني فأصبحت الثاني.", "You take the 2nd place spot."),
        BrainQuestion("q_logic_4", BrainCategory.LOGIC, 3, 16, "أكمل النمط: A1, C3, F6, J10, ...", "Find the next term: A1, C3, F6, J10, ...", listOf("O15", "N14", "P16", "M13"), listOf("O15", "N14", "P16", "M13"), 0, "الأعداد المثلثية 1، 3، 6، 10، 15 والحرف رقم 15 هو O.", "Triangular positions -> O15."),
        BrainQuestion("q_logic_5", BrainCategory.LOGIC, 1, 14, "أي عنصر لا ينتمي للمجموعة؟", "Which item is the odd one out?", listOf("برونز", "فضة", "ذهب", "دبابة"), listOf("Bronze", "Silver", "Gold", "Tank"), 3, "الدبابة وحدة قتالية وليست رتبة تصنيف.", "Tank is not a rank division."),
        BrainQuestion("q_vis_1", BrainCategory.VISION, 1, 12, "في شبكة البصريات أدناه، كم عدد المثلثات الزرقاء (🔷)؟", "In the visual grid below, count the Blue Diamonds (🔷):", listOf("4", "5", "3", "6"), listOf("4", "5", "3", "6"), 1, "يوجد 5 رموز 🔷 وسط المجموعة.", "There are 5 🔷 icons.", visualHint = "🔷 🟣 🔷 ⭐ 🔷 🟣 🔷 ⭐ 🔷"),
        BrainQuestion("q_vis_2", BrainCategory.VISION, 2, 12, "حدد الرمز الفريد المختلف في السطر البصري:", "Spot the single unique target symbol in the grid:", listOf("🔺", "🟣", "💠", "⚡"), listOf("🔺", "🟣", "💠", "⚡"), 0, "الرمز 🔺 ظهر مرة واحدة فقط.", "Only 🔺 appears once.", visualHint = "💠 💠 🟣 💠 🔺 🟣 💠 🟣"),
        BrainQuestion("q_vis_3", BrainCategory.VISION, 2, 12, "أي لون متكرر أكثر في مصفوفة الطاقة؟", "Which energy node appears most frequently?", listOf("بنفسجي (🟣)", "أزرق (🔵)", "ذهبي (🟡)", "أخضر (🟢)"), listOf("Purple (🟣)", "Blue (🔵)", "Gold (🟡)", "Green (🟢)"), 1, "الأزرق 🔵 يتكرر 4 مرات.", "Blue 🔵 appears 4 times.", visualHint = "🔵 🟣 🔵 🟡 🔵 🟢 🟣 🔵"),
        BrainQuestion("q_vis_4", BrainCategory.VISION, 3, 13, "كم عدداً زوجياً يوجد داخل المصفوفة البصرية؟", "How many EVEN numbers appear in the visual radar?", listOf("3", "4", "5", "2"), listOf("3", "4", "5", "2"), 1, "الأعداد الزوجية هي 14، 8، 22، 6.", "Even numbers: 14, 8, 22, 6.", visualHint = "17 • 14 • 9 • 8 • 31 • 22 • 5 • 6"),
        BrainQuestion("q_vis_5", BrainCategory.VISION, 1, 12, "ما هي الزاوية الموجودة في الصف السفلي جهة اليمين؟", "Which symbol sits at the bottom-right radar slot?", listOf("🛡️", "⚔️", "🚀", "🎯"), listOf("🛡️", "⚔️", "🚀", "🎯"), 2, "الصف الثاني ينتهي برمز الصاروخ 🚀.", "Row 2 ends with 🚀.", visualHint = "Row1: 🛡️ ⚔️ 🎯\nRow2: ⚡ 💎 🚀"),
        BrainQuestion("q_ref_1", BrainCategory.REFLEX, 1, 10, "اختبار سرعة الاستجابة! اضغط فور تحول المفاعل إلى الأخضر.", "Reaction test! Tap immediately when the reactor turns GREEN.", listOf("ضغط فوري", "تأخير", "تفويت", "خطأ"), listOf("Instant Tap", "Delayed", "Missed", "Fault"), 0, "الضغط السريع يمنحك العلامة الكاملة.", "Fast reaction awards full points."),
        BrainQuestion("q_ref_2", BrainCategory.REFLEX, 2, 10, "تحدي ردة الفعل المزدوج! التقط الإشارة الكهربائية.", "Hyper-Reflex test! Lock onto the green signal.", listOf("ضغط فوري", "تأخير", "تفويت", "خطأ"), listOf("Instant Tap", "Delayed", "Missed", "Fault"), 0, "سرعة استجابتك تحدد تفوقك.", "Your millisecond score wins."),
        BrainQuestion("q_ref_3", BrainCategory.REFLEX, 2, 10, "اضغط الهدف المضيء لحظة ظهوره!", "Hit the illuminated target the instant it activates!", listOf("ضغط فوري", "تأخير", "تفويت", "خطأ"), listOf("Instant Tap", "Delayed", "Missed", "Fault"), 0, "تجنب الضغط المبكر.", "Avoid false starts."),
        BrainQuestion("q_ref_4", BrainCategory.REFLEX, 3, 10, "اختبار قناص النخبة — استجب في أقل من 300ms!", "Elite sniper reflex — react under 300ms!", listOf("ضغط فوري", "تأخير", "تفويت", "خطأ"), listOf("Instant Tap", "Delayed", "Missed", "Fault"), 0, "استجابة النخبة تمنح نقاطاً إضافية.", "Sub-300ms reaction yields max score."),
        BrainQuestion("q_ref_5", BrainCategory.REFLEX, 1, 10, "الجولة الحاسمة: اضغط عند رؤية الضوء الأخضر!", "Final reflex pulse: strike on green flash!", listOf("ضغط فوري", "تأخير", "تفويت", "خطأ"), listOf("Instant Tap", "Delayed", "Missed", "Fault"), 0, "التركيز المستمر يضمن الفوز.", "Steady focus wins.")
    )

    fun initialPackages(): List<PointPackage> = listOf(
        PointPackage("pkg_100", 100, 15, "اختبار افتراضي — $0.99 (محاكاة)", "Virtual Test — $0.99 (Sim)", true, "حزمة البداية السريعة", "Quick Starter Pack", false, "", 10),
        PointPackage("pkg_500", 500, 75, "اختبار افتراضي — $4.99 (محاكاة)", "Virtual Test — $4.99 (Sim)", true, "حزمة الأبطال", "Champion Pack", false, "", 5),
        PointPackage("pkg_1000", 1000, 250, "عرض محدود افتراضي — $9.99 (محاكاة)", "Limited Virtual Offer — $9.99 (Sim)", true, "حزمة النخبة المحدودة", "Elite Limited Pack", true, "2026-12-31", 3)
    )

    fun initialWallet(): WalletStateEntity = WalletStateEntity(
        id = "player_current",
        userId = "player_current",
        currentPoints = 2500,
        availablePoints = 2500,
        reservedPoints = 0,
        totalEarned = 3450,
        totalSpent = 950,
        platformCommissionPool = 350,
        purchasedPoints = 1000,
        promoPoints = 500,
        competitionPoints = 1000
    )

    fun initialTransactions(): List<WalletTransaction> {
        val now = System.currentTimeMillis()
        return listOf(
            WalletTransaction("tx_1", "TX-PR-1001", TxType.DEMO_PACKAGE_GRANT, 500, 500, "رصيد ترويجي ترحيبي للحساب", "Account Welcome Promotional Points", TxStatus.COMPLETED, "PROMO_SYSTEM", "", now - 86_400_000L * 3, "player_current", PointCategory.PROMO, 0, 0, "welcome_grant"),
            WalletTransaction("tx_2", "TX-BD-1002", TxType.MATCH_REWARD_PAYOUT, 150, 1650, "فوز في مبارزة العقول (75% من 200)", "Brain Duel Win Payout (75% of 200)", TxStatus.COMPLETED, "MATCH_SETTLEMENT", "", now - 86_400_000L * 2, "player_current", PointCategory.COMPETITION, 1500, 50, "game=brain_duel"),
            WalletTransaction("tx_3", "TX-UPG-1003", TxType.UPGRADE_PURCHASE, -180, 1470, "شراء جهاز التوجيه الليزري للدبابة", "Purchased Tank Laser Aim-Assist", TxStatus.COMPLETED, "INTERNAL_SHOP", "", now - 86_400_000L, "player_current", PointCategory.COMPETITION, 1650, 0, "upgrade=tank_aim"),
            WalletTransaction("tx_4", "TX-PKG-1004", TxType.PACKAGE_PURCHASE_TEST, 1000, 2500, "شراء باقة نقاط افتراضية (محاكاة اختبارية)", "Virtual Test Package Purchase (Simulated)", TxStatus.COMPLETED, "VIRTUAL_TEST_SIM", "", now - 3_600_000L * 6, "player_current", PointCategory.PURCHASED, 1500, 0, "pkg=pkg_1000")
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
        TournamentItem("tour_brain_s1", "بطولة النخبة لمبارزة العقول", "Brain Duel Masters Cup", GameId.BRAIN_DUEL, TournamentFormat.SINGLE_ELIMINATION, 8, listOf("Tariq_GM", "LinaPulse", "NourLogic", "Bot-Apex", "Bot-Cipher"), false, 100, 600, RankDivision.SILVER, "تبدأ اليوم • 21:00", "Starts Today • 21:00", "OPEN", listOf("Tariq_GM vs Bot-Cipher", "LinaPulse vs NourLogic", "Bot-Apex vs TBD")),
        TournamentItem("tour_tank_s1", "كأس الدروع الثقيلة للدبابات", "Heavy Armor Tank Clash", GameId.TANK_BATTLE, TournamentFormat.DOUBLE_ELIMINATION, 8, listOf("OmarTank", "Bot-Vortex", "KareemX", "Bot-Titan"), true, 100, 600, RankDivision.BRONZE, "مباشر الآن • ربع النهائي", "Live Now • Quarterfinals", "ACTIVE", listOf("OmarTank vs Bot-Titan", "KareemX vs Bot-Vortex")),
        TournamentItem("tour_arena_rr", "دوري أبطال الساحة المداري", "Arena & Rocket Round Robin", GameId.ARENA_FIGHT, TournamentFormat.ROUND_ROBIN, 6, listOf("LinaPulse", "RamiShadow", "ZaidOrbit", "Bot-Nova"), false, 50, 300, RankDivision.BRONZE, "نهاية الأسبوع", "Weekend League", "OPEN", listOf("LinaPulse vs RamiShadow", "ZaidOrbit vs Bot-Nova"))
    )

    fun initialPromos(): List<PromoBanner> = listOf(
        PromoBanner("promo_1", "الموسم الأول: نهضة الساحة", "SEASON 1: ARENA ASCENDANCY", "تنافس في مبارزة العقول من 10 جولات وارفع تصنيفك!", "Compete in 10-round Brain Duel and climb divisions!", "ادخل المبارزة", "Enter Duel", PromoPlacement.HOME, 1, true, "All Players", "2026-11-01", "2027-03-01", "games", "ALWAYS"),
        PromoBanner("promo_2", "تحديث ترسانة الدبابات 2.0", "TANK ARMORY 2.0 LIVE", "افتح قذائف البلازما ومظهر الأوبسيديان بنقاطك الآن.", "Unlock Plasma AP Shells and Neon Cyber Skins now.", "متجر التطويرات", "Upgrade Shop", PromoPlacement.GAMES, 2, true, "Tank Commanders", "2026-11-10", "2027-02-15", "games", "DAILY"),
        PromoBanner("promo_3", "تنويه قواعد اقتصاد المنصة", "PLATFORM ECONOMY RULES", "النقاط للاستخدام الداخلي فقط ولا يمكن سحبها أو تحويلها لمستخدم آخر.", "Points are for internal use only; cashouts & user transfers are disabled.", "عرض المحفظة", "View Wallet", PromoPlacement.WALLET, 3, true, "All Players", "2026-11-01", "2027-12-31", "wallet", "ALWAYS")
    )
}
