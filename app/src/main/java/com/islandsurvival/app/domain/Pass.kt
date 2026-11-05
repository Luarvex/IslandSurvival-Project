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
    val items: List<Pair<ShopItem, Int>> = emptyList(),
) {
    fun lines(): List<String> = buildList {
        if (coins > 0) add("金幣 ×$coins")
        if (diamonds > 0) add("鑽石 ×$diamonds")
        if (flags > 0) add("開拓旗 ×$flags")
        items.forEach { (item, n) -> add("${item.label} ×$n") }
    }
}

/**
 * The monthly pass (月通行證). Points come from daily quests and this week's goals; every
 * [POINTS_PER_TIER] points opens a tier, up to [TIERS]. The normal track is free; 豪華版 adds a
 * richer second track, bought on its own ([PREMIUM_PRICE_TWD]) or included in the membership.
 * Points and tiers start over each calendar month.
 */
object MonthlyPass {
    const val TIERS = 50
    const val POINTS_PER_TIER = 100
    const val PREMIUM_PRICE_TWD = 200
    const val PREMIUM_PRODUCT = "pass_premium"

    /** Points for each daily quest, and for finishing all three. */
    const val QUEST_POINTS = 15
    const val ALL_QUESTS_POINTS = 30

    fun season(date: LocalDate): YearMonth = YearMonth.from(date)

    fun tier(points: Int): Int = (points / POINTS_PER_TIER).coerceIn(0, TIERS)

    /** Points into the next tier (0 once every tier is open). */
    fun pointsIntoTier(points: Int): Int = if (tier(points) >= TIERS) 0 else points % POINTS_PER_TIER

    fun daysLeft(today: LocalDate): Int = season(today).atEndOfMonth().toEpochDay().toInt() - today.toEpochDay().toInt() + 1

    private val FREE_ITEMS = listOf(ShopItem.POTION_SMALL, ShopItem.RICEBALL, ShopItem.FERTILIZER_SMALL, ShopItem.FOCUS_TEA)
    private val PREMIUM_ITEMS = listOf(
        ShopItem.FOCUS_TEA, ShopItem.FIRE_CHARM, ShopItem.FULLNESS_PILL, ShopItem.COIN_MAGNET,
        ShopItem.LUCKY_CLOVER, ShopItem.BENTO, ShopItem.XP_BOOK, ShopItem.REST_TICKET,
    )

    /** The free track: coins and small items, flags every 5 tiers, diamonds every 10. */
    fun free(tier: Int): PassGift {
        require(tier in 1..TIERS)
        return when {
            tier == TIERS -> PassGift(coins = 500, diamonds = 30, flags = 3)
            tier % 10 == 0 -> PassGift(diamonds = 10, flags = 2)
            tier % 5 == 0 -> PassGift(flags = 2)
            tier % 2 == 1 -> PassGift(coins = 40 + 4 * tier)
            else -> PassGift(items = listOf(FREE_ITEMS[(tier / 2) % FREE_ITEMS.size] to 1))
        }
    }

    /** 豪華版: more coins and an item on every tier, diamonds every 5, a big final tier. */
    fun premium(tier: Int): PassGift {
        require(tier in 1..TIERS)
        val item = PREMIUM_ITEMS[tier % PREMIUM_ITEMS.size] to (1 + tier / 20)
        return when {
            tier == TIERS -> PassGift(
                coins = 2_000, diamonds = 200, flags = 5,
                items = listOf(ShopItem.FLAG_BOX to 2, ShopItem.VACATION_TICKET to 1),
            )
            tier % 10 == 0 -> PassGift(coins = 80 + 8 * tier, diamonds = 50, flags = 3, items = listOf(item))
            tier % 5 == 0 -> PassGift(coins = 80 + 8 * tier, diamonds = 20, flags = 3, items = listOf(item))
            else -> PassGift(coins = 80 + 8 * tier, items = listOf(item))
        }
    }
}

/** This week's pass goals. A new set every Monday. */
enum class WeeklyGoal(val title: String, val target: Int) {
    SESSIONS("本週完成 10 場專注", 10),
    MINUTES("本週累積專注 300 分鐘", 300),
    GOAL_DAYS("本週有 4 天達成每日目標", 4),
    QUESTS("本週完成 12 個每日任務", 12),
    LONG("本週完成 3 場 45 分鐘以上的專注", 3),
    NO_PAUSE("本週完成 5 場不暫停的專注", 5),
    MORNING("本週有 3 場專注在中午前完成", 3),
    BUILD("本週在島上放 5 個新東西", 5),
    ACTIVE_DAYS("本週有 5 天完成專注", 5),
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
