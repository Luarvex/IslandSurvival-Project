package com.islandsurvival.app.domain

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.TemporalAdjusters
import kotlin.random.Random

/** What one tier of the monthly pass gives. */
data class PassGift(
    val coins: Int = 0,
    val diamonds: Int = 0,
    val flags: Int = 0,
    val xp: Int = 0,
    /** Permanent extra max HP. */
    val maxHp: Int = 0,
    /** Permanent extra hunger cap (more time before starving). */
    val hungerCap: Int = 0,
    val items: List<Pair<ShopItem, Int>> = emptyList(),
    /** A building pack: these go into the bag. */
    val buildings: List<BuildingType> = emptyList(),
    /** 副本 into the bag (1.0.0). */
    val raids: List<RaidKind> = emptyList(),
) {
    fun lines(): List<String> = buildList {
        raids.forEach { add(tr("副本「${it.label}」", "Raid: ${it.label}")) }
        if (buildings.isNotEmpty()) add(tr("建物禮包：", "Building bundle: ") + buildings.joinToString(tr("、", ", ")) { it.label })
        if (maxHp > 0) add(tr("最大 HP +$maxHp（永久）", "Max HP +$maxHp (permanent)"))
        if (hungerCap > 0) add(tr("土地養分上限 +$hungerCap（永久）", "Soil nutrient cap +$hungerCap (permanent)"))
        if (diamonds > 0) add(tr("鑽石 ×$diamonds", "Diamonds ×$diamonds"))
        if (xp > 0) add(tr("經驗值 +$xp", "XP +$xp"))
        if (coins > 0) add(tr("金幣 ×$coins", "Coins ×$coins"))
        if (flags > 0) add(tr("開拓旗 ×$flags", "Flags ×$flags"))
        items.forEach { (item, n) -> add("${item.label} ×$n") }
    }

    operator fun plus(o: PassGift) = PassGift(
        coins + o.coins, diamonds + o.diamonds, flags + o.flags, xp + o.xp, maxHp + o.maxHp, hungerCap + o.hungerCap,
        (items + o.items).groupBy({ it.first }, { it.second }).map { (item, n) -> item to n.sum() },
        buildings + o.buildings,
        raids + o.raids,
    )
}

/**
 * The monthly pass (月通行證). Points come from daily quests and this week's goals; every
 * [POINTS_PER_TIER] points opens a tier, up to [TIERS]. The normal track is free; 豪華版 adds a
 * richer second track, bought on its own ([PREMIUM_PRICE_TWD]) or included in the membership.
 * Points and tiers start over each calendar month.
 */
object MonthlyPass {
    const val TIERS = 50
    /** 1.0.13: 70 (was 100), so a player focusing about an hour a day finishes around the 20th. */
    const val POINTS_PER_TIER = 70
    /** NT$150 (1.0.0; was 250). First-purchase discounts apply. */
    const val PREMIUM_PRICE_TWD = 150
    const val PREMIUM_PRODUCT = "pass_premium"

    /** Focus earns points too: 3 for every 5 minutes focused today, at most 200 a day. */
    const val FOCUS_STEP_MINUTES = 5
    const val FOCUS_STEP_POINTS = 3
    const val FOCUS_DAILY_MAX = 200

    /** Points today's [minutesToday] of focus are worth. */
    fun focusPoints(minutesToday: Int): Int =
        (minutesToday.coerceAtLeast(0) / FOCUS_STEP_MINUTES * FOCUS_STEP_POINTS).coerceAtMost(FOCUS_DAILY_MAX)

    /** Points for each daily quest, and for finishing all three. */
    const val QUEST_POINTS = 15
    const val ALL_QUESTS_POINTS = 30

    fun season(date: LocalDate): YearMonth = YearMonth.from(date)

    fun tier(points: Int): Int = (points / POINTS_PER_TIER).coerceIn(0, TIERS)

    /** Points into the next tier (0 once every tier is open). */
    fun pointsIntoTier(points: Int): Int = if (tier(points) >= TIERS) 0 else points % POINTS_PER_TIER

    fun daysLeft(today: LocalDate): Int = season(today).atEndOfMonth().toEpochDay().toInt() - today.toEpochDay().toInt() + 1

    /** Items get better further along: tiers 1–15, 16–35, 36–50. */
    private val FREE_ITEMS = listOf(
        listOf(ShopItem.POTION_SMALL, ShopItem.RICEBALL, ShopItem.FERTILIZER_SMALL, ShopItem.FOCUS_TEA),
        listOf(ShopItem.BENTO, ShopItem.POTION_MEDIUM, ShopItem.COIN_MAGNET, ShopItem.LUCKY_CLOVER),
        listOf(ShopItem.CAKE, ShopItem.XP_BOOK, ShopItem.FLAG_COUPON, ShopItem.VITALITY_DEW),
    )
    private val PREMIUM_ITEMS = listOf(
        listOf(ShopItem.FOCUS_TEA, ShopItem.FIRE_CHARM, ShopItem.FULLNESS_PILL, ShopItem.COIN_MAGNET),
        listOf(ShopItem.XP_BOOK, ShopItem.GRIT_BADGE, ShopItem.GUARD_SHIELD, ShopItem.COIN_BOOST),
        listOf(ShopItem.POTION_LARGE, ShopItem.CAKE, ShopItem.VITALITY_DEW, ShopItem.FLAG_COUPON, ShopItem.REST_TICKET),
    )

    private fun band(tier: Int) = when {
        tier <= 15 -> 0
        tier <= 35 -> 1
        else -> 2
    }

    private fun itemFor(list: List<List<ShopItem>>, tier: Int): Pair<ShopItem, Int> {
        val pool = list[band(tier)]
        return pool[tier % pool.size] to (1 + tier / 15)
    }

    /** Buildings a pack can hold: ordinary shop buildings (not diamond, member or seasonal ones). */
    private val PACK_POOL = BuildingType.entries
        .filter { it.purchasable && it.removable && it.diamondCost == 0 && !it.subscriberOnly && it.season == null }
        .sortedBy { it.cost }

    /**
     * [count] different buildings for one tier of one month. Later tiers draw from pricier
     * buildings; each month has its own picks.
     */
    fun buildingPack(tier: Int, count: Int, month: YearMonth): List<BuildingType> {
        val upTo = (PACK_POOL.size * (0.4 + 0.6 * tier / TIERS)).toInt().coerceIn(count, PACK_POOL.size)
        val window = PACK_POOL.take(upTo).takeLast(maxOf(count * 4, upTo / 2))
        return window.shuffled(Random(month.year * 100L + month.monthValue + tier * 7919L)).take(count)
    }

    /**
     * The free track grows with the tier: coins on odd tiers, items on even ones, XP every
     * 5, a little more max HP or hunger cap every 10, building packs at 25 and 45, and
     * diamonds only in the last few tiers.
     */
    fun free(tier: Int, month: YearMonth = YearMonth.of(2026, 1)): PassGift {
        require(tier in 1..TIERS)
        var g = if (tier % 2 == 1) PassGift(coins = 30 + 6 * tier) else PassGift(items = listOf(itemFor(FREE_ITEMS, tier)))
        if (tier % 5 == 0) g += PassGift(xp = 40 + 12 * tier, flags = 1 + tier / 25)
        when (tier) {
            10, 30 -> g += PassGift(maxHp = 1)
            20, 40 -> g += PassGift(hungerCap = 5)
            25 -> g += PassGift(buildings = buildingPack(tier, 1, month))
            45 -> g += PassGift(buildings = buildingPack(tier, 2, month))
        }
        if (tier >= 46) g += PassGift(diamonds = if (tier == TIERS) 30 else 5 * (tier - 45))
        if (tier == TIERS) g += PassGift(coins = 800, flags = 3, maxHp = 2, buildings = buildingPack(tier, 2, month))
        return g
    }

    /**
     * 豪華版: coins and an item on every tier, XP every 3, diamonds every 5, permanent max HP
     * and hunger cap, building packs at 15, 30, 45 and 50, all growing toward tier 50.
     */
    fun premium(tier: Int, month: YearMonth = YearMonth.of(2026, 1)): PassGift {
        require(tier in 1..TIERS)
        var g = PassGift(coins = 60 + 12 * tier, items = listOf(itemFor(PREMIUM_ITEMS, tier)))
        if (tier % 3 == 0) g += PassGift(xp = 80 + 20 * tier)
        if (tier % 5 == 0) g += PassGift(diamonds = if (tier % 10 == 0) 20 + tier else 10 + tier / 5, flags = 2 + tier / 10)
        when (tier) {
            10, 20, 30, 40 -> g += PassGift(maxHp = 2)
            15, 35 -> g += PassGift(hungerCap = 10)
        }
        when (tier) {
            15 -> g += PassGift(buildings = buildingPack(tier, 2, month))
            30 -> g += PassGift(buildings = buildingPack(tier, 3, month))
            45 -> g += PassGift(buildings = buildingPack(tier, 4, month))
        }
        // The month's theme: one limited building at 15, 30 and 50 (domain/PassThemes.kt).
        PassThemes.building(month, tier)?.let { g += PassGift(buildings = listOf(it)) }
        // The month's 副本 (1.0.0, [RaidItems]).
        if (tier == RaidItems.PASS_TIER) RaidItems.forMonth(month)?.let { g += PassGift(raids = listOf(it)) }
        if (tier == TIERS) {
            g += PassGift(
                coins = 3_000, diamonds = 230, xp = 1_000, maxHp = 3, hungerCap = 20,
                items = listOf(ShopItem.FLAG_BOX to 2, ShopItem.VACATION_TICKET to 1),
                buildings = buildingPack(tier, 5, month),
            )
        }
        return g
    }
}

/** This week's pass goals. A new set every Monday. */
enum class WeeklyGoal(private val titleText: Txt, val target: Int) {
    SESSIONS(Txt("本週完成 10 場專注", "Finish 10 focus sessions this week"), 10),
    MINUTES(Txt("本週累積專注 300 分鐘", "Focus 300 minutes in total this week"), 300),
    GOAL_DAYS(Txt("本週有 4 天達成每日目標", "Reach your daily goal on 4 days this week"), 4),
    QUESTS(Txt("本週完成 12 個每日任務", "Finish 12 daily quests this week"), 12),
    LONG(Txt("本週完成 3 場 45 分鐘以上的專注", "Finish 3 sessions of 45+ minutes this week"), 3),
    NO_PAUSE(Txt("本週完成 5 場不暫停的專注", "Finish 5 sessions without pausing this week"), 5),
    MORNING(Txt("本週有 3 場專注在中午前完成", "Finish 3 sessions before noon this week"), 3),
    BUILD(Txt("本週在島上放 5 個新東西", "Place 5 new things on the island this week"), 5),
    ACTIVE_DAYS(Txt("本週有 5 天完成專注", "Focus on 5 days this week"), 5),
    ;

    val title: String get() = titleText.toString()

}

/** One settled focus session, as the weekly goals see it. */
data class WeekSession(
    val day: LocalDate,
    val completed: Boolean,
    val targetMinutes: Int,
    val effectiveMinutes: Int,
    val pauseCount: Int,
    val startHour: Int,
)

data class WeekDigest(
    val sessions: List<WeekSession>,
    val placed: Int,
    val questsDone: Int,
    val dailyGoal: Int,
)

data class WeeklyGoalProgress(val goal: WeeklyGoal, val current: Int) {
    val done: Boolean get() = current >= goal.target
    val shown: Int get() = minOf(current, goal.target)
}

object WeeklyGoals {
    const val PER_WEEK = 5
    const val POINTS = 140

    fun weekStart(date: LocalDate): LocalDate = date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

    /** Days until next Monday's new goals (1 on Sunday). */
    fun daysToRefresh(today: LocalDate): Int = (weekStart(today).plusDays(7).toEpochDay() - today.toEpochDay()).toInt()

    /** The same five goals for everyone in a given week. */
    fun forWeek(start: LocalDate): List<WeeklyGoal> =
        WeeklyGoal.entries.shuffled(Random(start.toEpochDay() * 6271 + 31)).take(PER_WEEK)

    fun progress(goal: WeeklyGoal, w: WeekDigest): WeeklyGoalProgress {
        val done = w.sessions.filter { it.completed }
        val value = when (goal) {
            WeeklyGoal.SESSIONS -> done.size
            WeeklyGoal.MINUTES -> w.sessions.sumOf { it.effectiveMinutes }
            WeeklyGoal.GOAL_DAYS -> w.sessions.groupBy { it.day }.count { (_, s) -> s.sumOf { it.effectiveMinutes } >= w.dailyGoal }
            WeeklyGoal.QUESTS -> w.questsDone
            WeeklyGoal.LONG -> done.count { it.targetMinutes >= 45 }
            WeeklyGoal.NO_PAUSE -> done.count { it.pauseCount == 0 && it.targetMinutes >= 15 }
            WeeklyGoal.MORNING -> done.count { it.startHour < 12 }
            WeeklyGoal.BUILD -> w.placed
            WeeklyGoal.ACTIVE_DAYS -> done.map { it.day }.distinct().size
        }
        return WeeklyGoalProgress(goal, value)
    }
}
