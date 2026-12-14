package com.islandsurvival.app.domain

/** What an achievement counts. */
enum class AchievementMetric(private val labelText: Txt, private val unitText: Txt) {
    MINUTES(Txt("專注時間", "Focus time"), Txt("分鐘", "minutes")),
    SESSIONS(Txt("完成的專注", "Sessions completed"), Txt("場", "sessions")),
    STREAK(Txt("最長連續", "Longest streak"), Txt("天", "days")),
    LEVEL(Txt("島嶼等級", "Island level"), Txt("級", "levels")),
    LAND(Txt("領土", "Land"), Txt("格", "tiles")),
    COLLECTION(Txt("收集的建築", "Buildings collected"), Txt("種", "kinds")),
    // 競賽版: 20 more achievements over five new things to count.
    LONG_SESSIONS(Txt("一小時以上的專注", "Sessions of an hour or more"), Txt("場", "sessions")),
    BUILDINGS(Txt("島上的建築", "Buildings on the island"), Txt("棟", "buildings")),
    ANIMALS(Txt("島上的動物", "Animals on the island"), Txt("隻", "animals")),
    CUSTOMERS(Txt("招呼過的客人", "Customers served"), Txt("位", "customers")),
    QUESTS(Txt("完成的每日任務", "Daily quests finished"), Txt("個", "quests")),
    // 1.0.0: long-term goals for the new ways to focus.
    FOCUS_DAYS(Txt("有專注的日子", "Days with focus"), Txt("天", "days")),
    STUDY_ROOM(Txt("讀書室一起專注", "Focused together in a study room"), Txt("場", "sessions")),
    SEALED(Txt("封印 App 完成的專注", "Sessions with apps sealed"), Txt("場", "sessions")),
    MORNING(Txt("早上 5–9 點開始的專注", "Sessions started 5–9 am"), Txt("場", "sessions")),
    ;

    val label: String get() = labelText.toString()
    val unit: String get() = unitText.toString()

}

/** Long-term goals; each is claimed once for its reward. */
enum class Achievement(private val titleText: Txt, val metric: AchievementMetric, val target: Int, val coins: Int, val diamonds: Int = 0) {
    MINUTES_1(Txt("初次靜心", "First calm"), AchievementMetric.MINUTES, 60, 50),
    MINUTES_2(Txt("十小時", "Ten hours"), AchievementMetric.MINUTES, 600, 200),
    MINUTES_3(Txt("五十小時", "Fifty hours"), AchievementMetric.MINUTES, 3_000, 600, 5),
    MINUTES_4(Txt("一百小時", "A hundred hours"), AchievementMetric.MINUTES, 6_000, 1_200, 10),
    MINUTES_5(Txt("五百小時", "Five hundred hours"), AchievementMetric.MINUTES, 30_000, 5_000, 30),
    SESSIONS_1(Txt("第一場專注", "First session"), AchievementMetric.SESSIONS, 1, 30),
    SESSIONS_2(Txt("十場專注", "Ten sessions"), AchievementMetric.SESSIONS, 10, 100),
    SESSIONS_3(Txt("專注常客", "Regular"), AchievementMetric.SESSIONS, 50, 400, 3),
    SESSIONS_4(Txt("專注達人", "Focus pro"), AchievementMetric.SESSIONS, 200, 1_200, 10),
    SESSIONS_5(Txt("千場修行", "A thousand sessions"), AchievementMetric.SESSIONS, 1_000, 5_000, 30),
    STREAK_1(Txt("三天不間斷", "Three days straight"), AchievementMetric.STREAK, 3, 60),
    STREAK_2(Txt("一週不間斷", "A week straight"), AchievementMetric.STREAK, 7, 150),
    STREAK_3(Txt("一個月不間斷", "A month straight"), AchievementMetric.STREAK, 30, 800, 8),
    STREAK_4(Txt("一百天", "A hundred days"), AchievementMetric.STREAK, 100, 3_000, 25),
    STREAK_5(Txt("整整一年", "A whole year"), AchievementMetric.STREAK, 365, 10_000, 60),
    LEVEL_1(Txt("小有規模", "Taking shape"), AchievementMetric.LEVEL, 5, 100),
    LEVEL_2(Txt("熱鬧小島", "Lively isle"), AchievementMetric.LEVEL, 10, 300),
    LEVEL_3(Txt("繁榮之島", "Thriving isle"), AchievementMetric.LEVEL, 25, 1_000, 8),
    LEVEL_4(Txt("海上王國", "Sea kingdom"), AchievementMetric.LEVEL, 50, 3_000, 20),
    LEVEL_5(Txt("傳說之島", "Legendary isle"), AchievementMetric.LEVEL, 100, 10_000, 60),
    LAND_1(Txt("開疆拓土", "Pioneer"), AchievementMetric.LAND, 30, 100),
    LAND_2(Txt("一望無際", "As far as the eye can see"), AchievementMetric.LAND, 60, 300),
    LAND_3(Txt("大地主", "Landowner"), AchievementMetric.LAND, 120, 800, 5),
    LAND_4(Txt("群島之主", "Lord of the isles"), AchievementMetric.LAND, 250, 2_000, 15),
    LAND_5(Txt("新大陸", "New continent"), AchievementMetric.LAND, 500, 6_000, 40),
    COLLECTION_1(Txt("收藏入門", "First finds"), AchievementMetric.COLLECTION, 10, 100),
    COLLECTION_2(Txt("小小收藏家", "Little collector"), AchievementMetric.COLLECTION, 50, 400, 3),
    COLLECTION_3(Txt("收藏家", "Collector"), AchievementMetric.COLLECTION, 150, 1_500, 10),
    COLLECTION_4(Txt("博物館長", "Museum curator"), AchievementMetric.COLLECTION, 300, 4_000, 25),
    COLLECTION_5(Txt("應有盡有", "Got it all"), AchievementMetric.COLLECTION, 450, 10_000, 60),
    LONG_1(Txt("一小時的專注", "An hour of focus"), AchievementMetric.LONG_SESSIONS, 1, 80),
    LONG_2(Txt("專注馬拉松", "Focus marathon"), AchievementMetric.LONG_SESSIONS, 10, 400, 3),
    LONG_3(Txt("深度工作者", "Deep worker"), AchievementMetric.LONG_SESSIONS, 50, 1_500, 10),
    LONG_4(Txt("心如止水", "Still as water"), AchievementMetric.LONG_SESSIONS, 200, 5_000, 30),
    BUILDINGS_1(Txt("小小村落", "Little village"), AchievementMetric.BUILDINGS, 10, 80),
    BUILDINGS_2(Txt("熱鬧街區", "Busy street"), AchievementMetric.BUILDINGS, 50, 400, 3),
    BUILDINGS_3(Txt("繁華城鎮", "Bustling town"), AchievementMetric.BUILDINGS, 150, 1_500, 10),
    BUILDINGS_4(Txt("建築大師", "Master builder"), AchievementMetric.BUILDINGS, 400, 5_000, 30),
    ANIMALS_1(Txt("第一位動物朋友", "First animal friend"), AchievementMetric.ANIMALS, 1, 60),
    ANIMALS_2(Txt("小小動物園", "Little zoo"), AchievementMetric.ANIMALS, 5, 300),
    ANIMALS_3(Txt("動物樂園", "Animal paradise"), AchievementMetric.ANIMALS, 12, 1_000, 8),
    ANIMALS_4(Txt("萬獸之島", "Isle of beasts"), AchievementMetric.ANIMALS, 30, 3_000, 20),
    CUSTOMERS_1(Txt("開張大吉", "Grand opening"), AchievementMetric.CUSTOMERS, 10, 80),
    CUSTOMERS_2(Txt("生意興隆", "Business is booming"), AchievementMetric.CUSTOMERS, 100, 500, 3),
    CUSTOMERS_3(Txt("人氣攤販", "Popular stall"), AchievementMetric.CUSTOMERS, 500, 1_800, 12),
    CUSTOMERS_4(Txt("市集傳奇", "Market legend"), AchievementMetric.CUSTOMERS, 2_000, 6_000, 35),
    QUESTS_1(Txt("任務新手", "Quest rookie"), AchievementMetric.QUESTS, 10, 80),
    QUESTS_2(Txt("任務好手", "Quest regular"), AchievementMetric.QUESTS, 50, 400, 3),
    QUESTS_3(Txt("任務專家", "Quest expert"), AchievementMetric.QUESTS, 200, 1_500, 10),
    QUESTS_4(Txt("任務之王", "Quest king"), AchievementMetric.QUESTS, 600, 5_000, 30),
    DAYS_1(Txt("專注的一週", "A week of focus"), AchievementMetric.FOCUS_DAYS, 7, 100),
    DAYS_2(Txt("專注的一個月", "A month of focus"), AchievementMetric.FOCUS_DAYS, 30, 400, 3),
    DAYS_3(Txt("百日修行", "A hundred days of practice"), AchievementMetric.FOCUS_DAYS, 100, 1_500, 10),
    DAYS_4(Txt("專注的一年", "A year of focus"), AchievementMetric.FOCUS_DAYS, 365, 6_000, 40),
    ROOM_1(Txt("一起讀書", "Studying together"), AchievementMetric.STUDY_ROOM, 1, 60),
    ROOM_2(Txt("讀書夥伴", "Study buddies"), AchievementMetric.STUDY_ROOM, 10, 300),
    ROOM_3(Txt("自習室常客", "Study hall regular"), AchievementMetric.STUDY_ROOM, 50, 1_200, 8),
    ROOM_4(Txt("讀書會會長", "Study club president"), AchievementMetric.STUDY_ROOM, 200, 4_000, 25),
    SEALED_1(Txt("封印初體驗", "First seal"), AchievementMetric.SEALED, 1, 60),
    SEALED_2(Txt("遠離誘惑", "Out of temptation's way"), AchievementMetric.SEALED, 20, 400, 3),
    SEALED_3(Txt("心無旁騖", "Undistracted"), AchievementMetric.SEALED, 100, 1_500, 10),
    SEALED_4(Txt("數位斷捨離", "Digital declutter"), AchievementMetric.SEALED, 300, 5_000, 30),
    MORNING_1(Txt("早起的鳥兒", "Early bird"), AchievementMetric.MORNING, 1, 50),
    MORNING_2(Txt("晨型人", "Morning person"), AchievementMetric.MORNING, 10, 300),
    MORNING_3(Txt("晨光修行", "Dawn practice"), AchievementMetric.MORNING, 50, 1_200, 8),
    MORNING_4(Txt("日出之島", "Isle of sunrise"), AchievementMetric.MORNING, 200, 4_000, 25),
    ;

    val title: String get() = titleText.toString()


    val key: String get() = "ach:$name"
}

/** Everything the achievements look at. */
data class AchievementStats(
    val minutes: Int = 0,
    val sessions: Int = 0,
    val bestStreak: Int = 0,
    val level: Int = 1,
    val land: Int = 0,
    val collection: Int = 0,
    val longSessions: Int = 0,
    val buildings: Int = 0,
    val animals: Int = 0,
    val customers: Int = 0,
    val quests: Int = 0,
    val focusDays: Int = 0,
    val studyRoom: Int = 0,
    val sealed: Int = 0,
    val morning: Int = 0,
) {
    fun value(m: AchievementMetric): Int = when (m) {
        AchievementMetric.MINUTES -> minutes
        AchievementMetric.SESSIONS -> sessions
        AchievementMetric.STREAK -> bestStreak
        AchievementMetric.LEVEL -> level
        AchievementMetric.LAND -> land
        AchievementMetric.COLLECTION -> collection
        AchievementMetric.LONG_SESSIONS -> longSessions
        AchievementMetric.BUILDINGS -> buildings
        AchievementMetric.ANIMALS -> animals
        AchievementMetric.CUSTOMERS -> customers
        AchievementMetric.QUESTS -> quests
        AchievementMetric.FOCUS_DAYS -> focusDays
        AchievementMetric.STUDY_ROOM -> studyRoom
        AchievementMetric.SEALED -> sealed
        AchievementMetric.MORNING -> morning
    }
}

object AchievementRules {
    fun reached(a: Achievement, s: AchievementStats): Boolean = s.value(a.metric) >= a.target

    /** 0..1 toward [a]. */
    fun progress(a: Achievement, s: AchievementStats): Float = (s.value(a.metric).toFloat() / a.target).coerceIn(0f, 1f)

    /** 1.0.0: hours a session may start in to count as a morning one (5:00–8:59). */
    val MORNING_HOURS = 5..8

    /**
     * 1.0.0: the next goals to chase: the first unreached achievement of each count, closest to
     * done first.
     */
    fun next(s: AchievementStats, count: Int = 3): List<Achievement> =
        Achievement.entries.groupBy { it.metric }.values
            .mapNotNull { tier -> tier.firstOrNull { !reached(it, s) } }
            .sortedByDescending { progress(it, s) }
            .take(count)

    /** Days with focus and morning sessions, from when the completed sessions started. */
    fun fromStarts(startsMs: List<Long>, zone: java.time.ZoneId): Pair<Int, Int> {
        val times = startsMs.map { java.time.Instant.ofEpochMilli(it).atZone(zone) }
        return times.map { it.toLocalDate() }.distinct().size to times.count { it.hour in MORNING_HOURS }
    }

    /** Reached but not yet claimed. */
    fun claimable(s: AchievementStats, claimed: Set<String>): List<Achievement> =
        Achievement.entries.filter { reached(it, s) && it.key !in claimed }

    /**
     * Building types that count for the collection: everything that can be bought or earned
     * (shop, drift items, milestones), whether placed or in the bag.
     */
    fun collectible(t: BuildingType): Boolean = t.purchasable || t.collectible
}
