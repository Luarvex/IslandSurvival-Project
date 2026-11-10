package com.islandsurvival.app.domain

/** What an achievement counts. */
enum class AchievementMetric(val label: String, val unit: String) {
    MINUTES("專注時間", "分鐘"),
    SESSIONS("完成的專注", "場"),
    STREAK("最長連續", "天"),
    LEVEL("島嶼等級", "級"),
    LAND("領土", "格"),
    COLLECTION("收集的建築", "種"),
    // 競賽版: 20 more achievements over five new things to count.
    LONG_SESSIONS("一小時以上的專注", "場"),
    BUILDINGS("島上的建築", "棟"),
    ANIMALS("島上的動物", "隻"),
    CUSTOMERS("招呼過的客人", "位"),
    QUESTS("完成的每日任務", "個"),
}

/** Long-term goals; each is claimed once for its reward. */
enum class Achievement(val title: String, val metric: AchievementMetric, val target: Int, val coins: Int, val diamonds: Int = 0) {
    MINUTES_1("初次靜心", AchievementMetric.MINUTES, 60, 50),
    MINUTES_2("十小時", AchievementMetric.MINUTES, 600, 200),
    MINUTES_3("五十小時", AchievementMetric.MINUTES, 3_000, 600, 5),
    MINUTES_4("一百小時", AchievementMetric.MINUTES, 6_000, 1_200, 10),
    MINUTES_5("五百小時", AchievementMetric.MINUTES, 30_000, 5_000, 30),
    SESSIONS_1("第一場專注", AchievementMetric.SESSIONS, 1, 30),
    SESSIONS_2("十場專注", AchievementMetric.SESSIONS, 10, 100),
    SESSIONS_3("專注常客", AchievementMetric.SESSIONS, 50, 400, 3),
    SESSIONS_4("專注達人", AchievementMetric.SESSIONS, 200, 1_200, 10),
    SESSIONS_5("千場修行", AchievementMetric.SESSIONS, 1_000, 5_000, 30),
    STREAK_1("三天不間斷", AchievementMetric.STREAK, 3, 60),
    STREAK_2("一週不間斷", AchievementMetric.STREAK, 7, 150),
    STREAK_3("一個月不間斷", AchievementMetric.STREAK, 30, 800, 8),
    STREAK_4("一百天", AchievementMetric.STREAK, 100, 3_000, 25),
    STREAK_5("整整一年", AchievementMetric.STREAK, 365, 10_000, 60),
    LEVEL_1("小有規模", AchievementMetric.LEVEL, 5, 100),
    LEVEL_2("熱鬧小島", AchievementMetric.LEVEL, 10, 300),
    LEVEL_3("繁榮之島", AchievementMetric.LEVEL, 25, 1_000, 8),
    LEVEL_4("海上王國", AchievementMetric.LEVEL, 50, 3_000, 20),
    LEVEL_5("傳說之島", AchievementMetric.LEVEL, 100, 10_000, 60),
    LAND_1("開疆拓土", AchievementMetric.LAND, 30, 100),
    LAND_2("一望無際", AchievementMetric.LAND, 60, 300),
    LAND_3("大地主", AchievementMetric.LAND, 120, 800, 5),
    LAND_4("群島之主", AchievementMetric.LAND, 250, 2_000, 15),
    LAND_5("新大陸", AchievementMetric.LAND, 500, 6_000, 40),
    COLLECTION_1("收藏入門", AchievementMetric.COLLECTION, 10, 100),
    COLLECTION_2("小小收藏家", AchievementMetric.COLLECTION, 50, 400, 3),
    COLLECTION_3("收藏家", AchievementMetric.COLLECTION, 150, 1_500, 10),
    COLLECTION_4("博物館長", AchievementMetric.COLLECTION, 300, 4_000, 25),
    COLLECTION_5("應有盡有", AchievementMetric.COLLECTION, 450, 10_000, 60),
    LONG_1("一小時的專注", AchievementMetric.LONG_SESSIONS, 1, 80),
    LONG_2("專注馬拉松", AchievementMetric.LONG_SESSIONS, 10, 400, 3),
    LONG_3("深度工作者", AchievementMetric.LONG_SESSIONS, 50, 1_500, 10),
    LONG_4("心如止水", AchievementMetric.LONG_SESSIONS, 200, 5_000, 30),
    BUILDINGS_1("小小村落", AchievementMetric.BUILDINGS, 10, 80),
    BUILDINGS_2("熱鬧街區", AchievementMetric.BUILDINGS, 50, 400, 3),
    BUILDINGS_3("繁華城鎮", AchievementMetric.BUILDINGS, 150, 1_500, 10),
    BUILDINGS_4("建築大師", AchievementMetric.BUILDINGS, 400, 5_000, 30),
    ANIMALS_1("第一位動物朋友", AchievementMetric.ANIMALS, 1, 60),
    ANIMALS_2("小小動物園", AchievementMetric.ANIMALS, 5, 300),
    ANIMALS_3("動物樂園", AchievementMetric.ANIMALS, 12, 1_000, 8),
    ANIMALS_4("萬獸之島", AchievementMetric.ANIMALS, 30, 3_000, 20),
    CUSTOMERS_1("開張大吉", AchievementMetric.CUSTOMERS, 10, 80),
    CUSTOMERS_2("生意興隆", AchievementMetric.CUSTOMERS, 100, 500, 3),
    CUSTOMERS_3("人氣攤販", AchievementMetric.CUSTOMERS, 500, 1_800, 12),
    CUSTOMERS_4("市集傳奇", AchievementMetric.CUSTOMERS, 2_000, 6_000, 35),
    QUESTS_1("任務新手", AchievementMetric.QUESTS, 10, 80),
    QUESTS_2("任務好手", AchievementMetric.QUESTS, 50, 400, 3),
    QUESTS_3("任務專家", AchievementMetric.QUESTS, 200, 1_500, 10),
    QUESTS_4("任務之王", AchievementMetric.QUESTS, 600, 5_000, 30),
    ;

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
    }
}

object AchievementRules {
    fun reached(a: Achievement, s: AchievementStats): Boolean = s.value(a.metric) >= a.target

    /** 0..1 toward [a]. */
    fun progress(a: Achievement, s: AchievementStats): Float = (s.value(a.metric).toFloat() / a.target).coerceIn(0f, 1f)

    /** Reached but not yet claimed. */
    fun claimable(s: AchievementStats, claimed: Set<String>): List<Achievement> =
        Achievement.entries.filter { reached(it, s) && it.key !in claimed }

    /**
     * Building types that count for the collection: everything that can be bought or earned
     * (shop, drift items, milestones), whether placed or in the bag.
     */
    fun collectible(t: BuildingType): Boolean = t.purchasable || t.collectible
}
