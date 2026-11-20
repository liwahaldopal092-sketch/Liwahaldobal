package com.example.data.local

import com.example.domain.model.*
import com.example.domain.security.PasswordHasher

object SeedData {

    val aiBots: List<BotProfile> = emptyList()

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

    fun initialPlayers(): List<PlayerAccount> = emptyList()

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
            matchmakingTimeoutSec = 25, botsEnabled = false, sortOrder = 1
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
            matchmakingTimeoutSec = 25, botsEnabled = false, sortOrder = 2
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
            matchmakingTimeoutSec = 25, botsEnabled = false, sortOrder = 3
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
            matchmakingTimeoutSec = 25, botsEnabled = false, sortOrder = 4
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
            difficultyLevel = 1, stagesCount = 3, roundsCount = 1, roundDurationSec = 20, botsEnabled = false, sortOrder = 6
        ),
        GameCatalogItem(
            id = GameId.SPIN_WHEEL, titleAr = "عجلة الحظ", titleEn = "SPIN WHEEL",
            subtitleAr = "عجلة المكافآت الموثقة", subtitleEn = "Audited Spin Wheel",
            descAr = "عجلة متحركة بقطاعات مخصصة من لوحة الإدارة وتوليد نتيجة مستقل قبل الحركة.",
            descEn = "Admin-configurable wheel segments; outcome is selected by SecureRandom prior to wheel rotation.",
            category = GameCategory.CHANCE_DEMO, featured = false, supportsRanked = false, supportsTournament = false,
            supportsRealTime = false, entryFeeDemo = 0, defaultRewardDemo = 100, isChanceDemoOnly = true,
            difficultyLevel = 1, stagesCount = 1, roundsCount = 1, roundDurationSec = 15, botsEnabled = false, sortOrder = 7
        ),
        GameCatalogItem(
            id = GameId.LUCKY_777, titleAr = "777 جاكبوت المحظوظ", titleEn = "777 LUCKY JACKPOT",
            subtitleAr = "بكرات 0–9 الموثقة", subtitleEn = "Audited 3-Reel Jackpot",
            descAr = "لعبة مستقلة بثلاث بكرات أرقام (0–9) وجوائز واحتمالات مدققة ومعلنة.",
            descEn = "3-reel 0–9 game driven by published prize tiers and immutable result logs.",
            category = GameCategory.CHANCE_DEMO, featured = false, supportsRanked = false, supportsTournament = false,
            supportsRealTime = false, entryFeeDemo = 0, defaultRewardDemo = 150, isChanceDemoOnly = true,
            difficultyLevel = 1, stagesCount = 1, roundsCount = 1, roundDurationSec = 15, botsEnabled = false, sortOrder = 8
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
            matchmakingTimeoutSec = 25, botsEnabled = false, sortOrder = 9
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
            matchmakingTimeoutSec = 25, botsEnabled = false, sortOrder = 10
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

    fun initialWallet(userId: String = ""): WalletStateEntity = WalletStateEntity(
        id = userId,
        userId = userId,
        currentPoints = 0,
        availablePoints = 0,
        reservedPoints = 0,
        totalEarned = 0,
        totalSpent = 0,
        platformCommissionPool = 0,
        purchasedPoints = 0,
        promoPoints = 0,
        competitionPoints = 0
    )

    fun initialTransactions(): List<WalletTransaction> = emptyList()

    fun initialMatches(): List<MatchRecord> = emptyList()

    fun initialMissions(): List<MissionItem> = listOf(
        MissionItem("mis_d1", MissionType.DAILY, "مبارز العقول اليومي", "Daily Mind Duelist", "أكمل مباراة واحدة في مبارزة العقول", "Complete 1 Ultimate Brain Duel match", 0, 1, 120, 150, claimed = false),
        MissionItem("mis_d2", MissionType.DAILY, "قائد الدبابات", "Tank Skirmisher", "العب مواجهة في معركة الدبابات", "Play 1 Tank Battle match", 0, 1, 100, 120, claimed = false),
        MissionItem("mis_w1", MissionType.WEEKLY, "نجم السلسلة الأسبوعي", "Weekly Streak Star", "حقق 3 انتصارات في أي لعبة مهارة", "Win 3 skill-based 1v1 matches", 0, 3, 350, 500, cosmeticReward = "Neon Frame", claimed = false),
        MissionItem("mis_a1", MissionType.ACHIEVEMENT, "خبير التجهيز", "Armory Tactician", "امتلك 3 تطويرات قتالية", "Own 3 equipment upgrades", 0, 3, 250, 300, cosmeticReward = "Armory Badge", claimed = false),
        MissionItem("mis_m1", MissionType.MILESTONE, "الوصول للقسم الذهبي", "Gold Division Milestone", "بلوغ تصنيف 1300 Elo على الأقل", "Reach 1300+ Elo rating", 0, 1300, 400, 600, cosmeticReward = "Gold Crest", claimed = false)
    )

    fun initialTournaments(): List<TournamentItem> = listOf(
        TournamentItem("tour_brain_s1", "بطولة النخبة لمبارزة العقول", "Brain Duel Masters Cup", GameId.BRAIN_DUEL, TournamentFormat.SINGLE_ELIMINATION, 8, emptyList(), false, 100, 600, RankDivision.SILVER, "التسجيل مفتوح", "Registration Open", "OPEN", emptyList()),
        TournamentItem("tour_tank_s1", "كأس الدروع الثقيلة للدبابات", "Heavy Armor Tank Clash", GameId.TANK_BATTLE, TournamentFormat.DOUBLE_ELIMINATION, 8, emptyList(), false, 100, 600, RankDivision.BRONZE, "التسجيل مفتوح", "Registration Open", "OPEN", emptyList()),
        TournamentItem("tour_arena_rr", "دوري أبطال الساحة المداري", "Arena & Rocket Round Robin", GameId.ARENA_FIGHT, TournamentFormat.ROUND_ROBIN, 6, emptyList(), false, 50, 300, RankDivision.BRONZE, "التسجيل مفتوح", "Registration Open", "OPEN", emptyList())
    )

    fun initialPromos(): List<PromoBanner> = listOf(
        PromoBanner("promo_1", "الموسم الأول: نهضة الساحة", "SEASON 1: ARENA ASCENDANCY", "تنافس في مبارزة العقول من 10 جولات وارفع تصنيفك!", "Compete in 10-round Brain Duel and climb divisions!", "ادخل المبارزة", "Enter Duel", PromoPlacement.HOME, 1, true, "All Players", "2026-11-01", "2027-03-01", "games", "ALWAYS"),
        PromoBanner("promo_2", "تحديث ترسانة الدبابات 2.0", "TANK ARMORY 2.0 LIVE", "افتح قذائف البلازما ومظهر الأوبسيديان بنقاطك الآن.", "Unlock Plasma AP Shells and Neon Cyber Skins now.", "متجر التطويرات", "Upgrade Shop", PromoPlacement.GAMES, 2, true, "Tank Commanders", "2026-11-10", "2027-02-15", "games", "DAILY"),
        PromoBanner("promo_3", "تنويه قواعد اقتصاد المنصة", "PLATFORM ECONOMY RULES", "النقاط للاستخدام الداخلي فقط ولا يمكن سحبها أو تحويلها لمستخدم آخر.", "Points are for internal use only; cashouts & user transfers are disabled.", "عرض المحفظة", "View Wallet", PromoPlacement.WALLET, 3, true, "All Players", "2026-11-01", "2027-12-31", "wallet", "ALWAYS")
    )
}
