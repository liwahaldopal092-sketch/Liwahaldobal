package com.example.data.local

import com.example.domain.model.*

object SeedDataV2 {

    fun initialReferralConfig(): ReferralConfig = ReferralConfig(
        enabled = true,
        referrerRewardPoints = 250,
        inviteeWelcomePoints = 150,
        maxReferralsPerUser = 25,
        rewardCategory = PointCategory.PROMO
    )

    fun initialReferralRecords(): List<ReferralRecord> = listOf(
        ReferralRecord(
            id = "ref_seed_1",
            referrerUserId = "player_current",
            referrerUsername = "KareemX",
            referredUserId = "demo_5",
            referredUsername = "NourLogic",
            codeUsed = "1V1-KAR2026",
            referrerReward = 250,
            inviteeReward = 150,
            status = ReferralStatus.COMPLETED,
            timestamp = System.currentTimeMillis() - 86_400_000L * 4
        )
    )

    fun initialCmsSections(): List<CmsSection> = listOf(
        CmsSection("cms_hero", CmsSectionType.HERO_BANNER, "1V1 CLUB — عقلك. مبارزتك.", "1V1 CLUB — YOUR MIND. YOUR DUEL.", "ساحة المنافسات الفاخرة", "Premium 1v1 Esports Arena", "flash", visible = true, sortOrder = 1, actionRoute = "games"),
        CmsSection("cms_promos", CmsSectionType.PROMO_CAROUSEL, "إعلانات وحملات نشطة", "Active Campaigns", "عروض الموسم الجديد", "Seasonal Announcements", "campaign", visible = true, sortOrder = 2, actionRoute = "rewards"),
        CmsSection("cms_missions", CmsSectionType.DAILY_MISSIONS, "المهام اليومية", "Daily Missions", "اكسب نقاطاً يومية", "Complete daily objectives", "gift", visible = true, sortOrder = 3, actionRoute = "rewards"),
        CmsSection("cms_featured", CmsSectionType.FEATURED_GAMES, "المنافسات المميزة", "Featured Competitions", "ألعاب المهارة 1 ضد 1", "Top 1v1 Skill Duels", "esports", visible = true, sortOrder = 4, actionRoute = "games"),
        CmsSection("cms_recommended", CmsSectionType.RECOMMENDED_GAMES, "ألعاب موصى بها", "Recommended Games", "مبارزات وتحديات الحظ", "Skill & Luck Games", "star", visible = true, sortOrder = 5, actionRoute = "games"),
        CmsSection("cms_tournaments", CmsSectionType.TOURNAMENTS, "البطولات النشطة", "Active Tournaments", "شارك في البطولات الرسمية", "Join Bracket Tournaments", "trophy", visible = true, sortOrder = 6, actionRoute = "ranked"),
        CmsSection("cms_leaderboard", CmsSectionType.LEADERBOARD, "أبرز المتصدرين", "Leaderboard Preview", "ترتيب النخبة", "Top Elo Contenders", "leaderboard", visible = true, sortOrder = 7, actionRoute = "ranked"),
        CmsSection("cms_matches", CmsSectionType.RECENT_MATCHES, "آخر المباريات", "Recent Matches", "نتائجك الأخيرة", "Your Latest Duels", "history", visible = true, sortOrder = 8, actionRoute = "profile")
    )

    fun initialLuckConfigs(): List<LuckActivityConfig> = listOf(
        LuckActivityConfig(
            gameId = GameId.SPIN_WHEEL,
            titleAr = "عجلة الحظ اليومية",
            titleEn = "Daily Spin Wheel",
            enabled = true,
            entryCostPoints = 0,
            dailyAttemptLimit = 5,
            dailyBudgetPoints = 2000,
            dailyBudgetSpent = 0,
            rulesAr = "احتمالات منشورة بدقة 100% ومولدة عبر SecureRandom قبل دوران العجلة.",
            rulesEn = "Published probabilities sum strictly to 100%, drawn via SecureRandom before animation."
        ),
        LuckActivityConfig(
            gameId = GameId.SCRATCHY,
            titleAr = "بطاقات امسح واربح",
            titleEn = "Scratchy Foil Cards",
            enabled = true,
            entryCostPoints = 0,
            dailyAttemptLimit = 5,
            dailyBudgetPoints = 1800,
            dailyBudgetSpent = 0,
            rulesAr = "كل بطاقة كشط تسحب جائزة موثقة من جدول الاحتمالات المنشور.",
            rulesEn = "Each card draws a transparent audited prize tier from the published table."
        ),
        LuckActivityConfig(
            gameId = GameId.LUCKY_777,
            titleAr = "777 جاكبوت المحظوظ",
            titleEn = "777 Lucky Jackpot",
            enabled = true,
            entryCostPoints = 0,
            dailyAttemptLimit = 5,
            dailyBudgetPoints = 2500,
            dailyBudgetSpent = 0,
            rulesAr = "جاكبوت ثلاثي الأرقام باحتمالات شفافة ومخزون جوائز كبرى مضبوط إدارياً.",
            rulesEn = "3-reel jackpot driven by published weighted tiers and finite grand-prize stock."
        ),
        LuckActivityConfig(
            gameId = GameId.NUMBER_DRAW,
            titleAr = "سحب الأرقام (1–80)",
            titleEn = "Number Draw (1–80)",
            enabled = true,
            entryCostPoints = 0,
            dailyAttemptLimit = 10,
            dailyBudgetPoints = 2000,
            dailyBudgetSpent = 0,
            rulesAr = "سحب أرقام شفاف 1–80 مع جوائز مطابقة محكومة باحتمالات وميزانية محددة.",
            rulesEn = "Audited 1–80 number draw with transparent reward budget and probabilities."
        )
    )

    // Every game's active probabilities sum to EXACTLY 100%
    fun initialLuckPrizeTiers(): List<LuckPrizeTier> = listOf(
        // SPIN WHEEL (Sum = 30 + 25 + 20 + 15 + 7 + 3 = 100%)
        LuckPrizeTier("sw_1", GameId.SPIN_WHEEL, "جائزة برونزية 15", "15 PTS Bronze", 15, 30, -1, -1, false, false, false, true, "#06B6D4"),
        LuckPrizeTier("sw_2", GameId.SPIN_WHEEL, "جائزة أساسية 25", "25 PTS Base", 25, 25, -1, -1, false, false, false, true, "#7C3AED"),
        LuckPrizeTier("sw_3", GameId.SPIN_WHEEL, "جائزة فضية 50", "50 PTS Silver", 50, 20, -1, -1, false, false, false, true, "#3B82F6"),
        LuckPrizeTier("sw_4", GameId.SPIN_WHEEL, "جائزة ذهبية 75", "75 PTS Gold", 75, 15, 200, 200, false, true, false, true, "#10B981"),
        LuckPrizeTier("sw_5", GameId.SPIN_WHEEL, "مكافأة نادرة 120", "120 PTS Rare", 120, 7, 50, 50, false, true, true, true, "#F59E0B"),
        LuckPrizeTier("sw_6", GameId.SPIN_WHEEL, "الجائزة الكبرى 250", "250 PTS GRAND", 250, 3, 15, 15, true, true, true, true, "#E11D48"),

        // SCRATCHY (Sum = 35 + 30 + 20 + 10 + 5 = 100%)
        LuckPrizeTier("sc_1", GameId.SCRATCHY, "25 نقطة كشط", "25 PTS Foil", 25, 35, -1, -1, false, false, false, true, "#3B82F6"),
        LuckPrizeTier("sc_2", GameId.SCRATCHY, "50 نقطة كشط", "50 PTS Foil", 50, 30, -1, -1, false, false, false, true, "#7C3AED"),
        LuckPrizeTier("sc_3", GameId.SCRATCHY, "75 نقطة كشط", "75 PTS Silver", 75, 20, -1, -1, false, false, false, true, "#06B6D4"),
        LuckPrizeTier("sc_4", GameId.SCRATCHY, "120 نقطة نادرة", "120 PTS Rare", 120, 10, 60, 60, false, true, false, true, "#10B981"),
        LuckPrizeTier("sc_5", GameId.SCRATCHY, "200 نقطة كبرى", "200 PTS Grand", 200, 5, 20, 20, true, true, true, true, "#F59E0B"),

        // LUCKY 777 (Sum = 40 + 28 + 20 + 9 + 3 = 100%)
        LuckPrizeTier("l7_1", GameId.LUCKY_777, "نقاط تشجيعية 15", "15 PTS Spin", 15, 40, -1, -1, false, false, false, true, "#64748B"),
        LuckPrizeTier("l7_2", GameId.LUCKY_777, "ظهور 7 واحدة 30", "Single 7 • 30 PTS", 30, 28, -1, -1, false, false, false, true, "#3B82F6"),
        LuckPrizeTier("l7_3", GameId.LUCKY_777, "ثنائي متطابق 60", "Double Match • 60 PTS", 60, 20, -1, -1, false, false, false, true, "#7C3AED"),
        LuckPrizeTier("l7_4", GameId.LUCKY_777, "ثلاثي X-X-X 150", "Triple X-X-X • 150 PTS", 150, 9, 40, 40, false, true, false, true, "#10B981"),
        LuckPrizeTier("l7_5", GameId.LUCKY_777, "جاكبوت 7-7-7 (350)", "7-7-7 JACKPOT • 350 PTS", 350, 3, 10, 10, true, true, true, true, "#F59E0B"),

        // NUMBER DRAW (Sum = 45 + 30 + 15 + 8 + 2 = 100%)
        LuckPrizeTier("nd_1", GameId.NUMBER_DRAW, "مشاركة سحب 10", "Draw Participation 10", 10, 45, -1, -1, false, false, false, true, "#64748B"),
        LuckPrizeTier("nd_2", GameId.NUMBER_DRAW, "مطابقة رقم 25", "1 Match • 25 PTS", 25, 30, -1, -1, false, false, false, true, "#3B82F6"),
        LuckPrizeTier("nd_3", GameId.NUMBER_DRAW, "مطابقة رقمين 60", "2 Matches • 60 PTS", 60, 15, -1, -1, false, false, false, true, "#06B6D4"),
        LuckPrizeTier("nd_4", GameId.NUMBER_DRAW, "مطابقة 3 أرقام 120", "3 Matches • 120 PTS", 120, 8, 50, 50, false, true, false, true, "#10B981"),
        LuckPrizeTier("nd_5", GameId.NUMBER_DRAW, "سحب ذهبي 250", "Golden Draw • 250 PTS", 250, 2, 12, 12, true, true, true, true, "#F59E0B")
    )
}
