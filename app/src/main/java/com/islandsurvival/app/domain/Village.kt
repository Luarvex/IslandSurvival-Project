package com.islandsurvival.app.domain

import java.time.LocalDate
import kotlin.random.Random

/**
 * Production: every stall (攤位) on the island earns coins while the player focuses. Only
 * completed focus minutes count; the takings wait in a till until collected, and the till of
 * each stall holds at most [CAP_PER_STALL].
 */
object HarvestRules {
    const val COINS_PER_HOUR_PER_STALL = 12
    const val CAP_PER_STALL = 60

    fun capacity(stalls: Int): Int = stalls.coerceAtLeast(0) * CAP_PER_STALL

    /** The till after [minutes] of completed focus with [stalls] stalls on the island. */
    fun after(till: Int, minutes: Int, stalls: Int): Int {
        if (stalls <= 0 || minutes <= 0) return till.coerceAtMost(capacity(stalls).coerceAtLeast(till))
        val produced = minutes * stalls * COINS_PER_HOUR_PER_STALL / 60
        return (till + produced).coerceAtMost(capacity(stalls)).coerceAtLeast(till)
    }

    fun key(nowMs: Long) = "harvest:$nowMs"
}

/** One customer at a stall: who, what they ask for, and what they pay for it. */
data class StallOrder(
    val customer: String,
    val stall: BuildingType,
    val wants: String,
    /** What the player can hand over: [wants] and two others, shuffled. */
    val choices: List<String>,
    val coins: Int,
)

/**
 * Collecting the stalls' takings is serving customers (競賽版), not a single tap: the till is
 * split into a few orders; each customer asks for something from one of the island's stalls and
 * the player hands it over. The right thing earns a chance of a tip; the wrong one is still
 * paid for (the till was earned by focusing), just without a tip.
 */
object StallService {
    const val MAX_CUSTOMERS = 6
    const val MIN_ORDER = 5
    /** A tip is this share of the order, with [TIP_CHANCE] percent chance, only for the right item. */
    const val TIP_PERCENT = 25
    const val TIP_CHANCE = 60

    private val GENERIC = listOf("飯糰", "烤玉米", "鮮榨果汁", "手作餅乾", "烤地瓜", "冰紅茶", "章魚燒", "棉花糖")

    /** What a stall sells, by its kind. */
    fun menu(stall: BuildingType): List<String> {
        val n = stall.name
        return when {
            "SEAFOOD" in n -> listOf("烤魷魚", "鮮蝦串", "海鮮粥")
            "HONEY" in n -> listOf("蜂蜜檸檬", "蜂蜜蛋糕", "蜂蜜鬆餅")
            "COCOA" in n -> listOf("熱可可", "棉花糖可可", "可可餅乾")
            "ICE_CREAM" in n -> listOf("香草冰淇淋", "芒果雪酪", "巧克力甜筒")
            "CHESTNUT" in n -> listOf("糖炒栗子", "栗子蛋糕", "烤栗子")
            "HOTPOT" in n -> listOf("小火鍋", "關東煮", "熱湯圓")
            "TENT" in n -> listOf("椰子水", "仙人掌果汁", "烤餅")
            "CART" in n -> listOf("烤香腸", "爆米花", "雞蛋糕")
            else -> listOf("飯糰", "烤玉米", "鮮榨果汁")
        }
    }

    /** [till] split into a few orders from [stalls] for [customers] (both must not be empty). */
    fun orders(till: Int, stalls: List<BuildingType>, customers: List<String>, random: kotlin.random.Random): List<StallOrder> {
        if (till <= 0 || stalls.isEmpty() || customers.isEmpty()) return emptyList()
        val count = minOf(MAX_CUSTOMERS, (till + MIN_ORDER - 1) / MIN_ORDER).coerceAtLeast(1)
        val base = till / count
        return (0 until count).map { i ->
            val stall = stalls[random.nextInt(stalls.size)]
            val wants = menu(stall).let { it[random.nextInt(it.size)] }
            val others = (stalls.flatMap(::menu) + GENERIC).distinct().filter { it != wants }.shuffled(random).take(2)
            StallOrder(
                customer = customers[random.nextInt(customers.size)],
                stall = stall,
                wants = wants,
                choices = (others + wants).shuffled(random),
                // The last customer pays what is left, so the orders add up to the till exactly.
                coins = if (i == count - 1) till - base * (count - 1) else base,
            )
        }
    }

    /** The most a tip for [coins] can be. */
    fun maxTip(coins: Int): Int = (coins * TIP_PERCENT + 99) / 100

    /** The tip for handing over [given] for [order]: none for the wrong item. */
    fun tip(order: StallOrder, given: String, random: kotlin.random.Random): Int =
        if (given == order.wants && random.nextInt(100) < TIP_CHANCE) maxTip(order.coins).coerceAtLeast(1) else 0
}

/** Someone who moves to the island once there are enough houses. [art] is a 12×12 portrait. */
enum class Islander(val label: String, val role: String, val houses: Int, val coins: Int, val flags: Int, val art: List<String>) {
    FISHER(
        "阿海", "漁夫", 1, 30, 0,
        listOf(
            "...BBBBBB...", "..BBBBBBBB..", ".bbbbbbbbbb.", "..oooooooo..",
            "..okkookko..", "..oooooooo..", "..oWWooWWo..", "...WWWWWW...",
            "....WWWW....", "..BBBBBBBB..", ".BBbBBBBbBB.", ".BBBBBBBBBB.",
        ),
    ),
    BAKER(
        "小麥", "麵包師", 2, 35, 0,
        listOf(
            "..VVV..VVV..", ".VVVVVVVVVV.", ".VVVVVVVVVV.", "..vvvvvvvv..",
            "..oooooooo..", "..okoooook..", "..roooooor..", "...oorroo...",
            "....oooo....", "..VVVVVVVV..", ".VVVeVVeVVV.", ".VVVVVVVVVV.",
        ),
    ),
    CARPENTER(
        "阿杉", "木匠", 4, 40, 1,
        listOf(
            "..GGGGGGGG..", ".GGgGGGGgGGG", ".DDDDDDDDDD.", "..oooooooo..",
            "..okkookko..", "..oooooooo..", "...oossoo...", "....oooo....",
            "..TTTTTTTT..", ".TTtTTTTtTT.", ".TTTTSSTTTT.", ".TTTTTTTTTT.",
        ),
    ),
    FLORIST(
        "小葵", "花農", 6, 45, 0,
        listOf(
            "..hhhhhhYY..", ".hhhhhhhYyY.", ".hhhhhhhhYh.", ".hoooooooohh",
            ".hokooookoh.", ".hoooooooohh", ".hrooRRoorh.", "..hoooooo...",
            "....oooo....", "..ZZZZZZZZ..", ".ZZzZPPZzZZ.", ".ZZZZZZZZZZ.",
        ),
    ),
    CAPTAIN(
        "老船長", "船長", 9, 55, 1,
        listOf(
            "...NNNNNN...", "..NNNAANNN..", ".kkkkkkkkkk.", "..oooooooo..",
            "..okooooko..", "..oooooooo..", ".VVoVVVVoVV.", ".VVVVVVVVVV.",
            "..VVVVVVVV..", "..NNNNNNNN..", ".NNANNNNANN.", ".NNNNNNNNNN.",
        ),
    ),
    PAINTER(
        "小彩", "畫家", 12, 60, 1,
        listOf(
            "....MMMM....", "..MMMMMMMm..", ".MMMMMMMMMM.", "..DDoooooD..",
            "..DkkooookD.", "..DooooooD..", "..DooRRooD..", "...oooooo...",
            "..RRRRRRRR..", ".qqRqqqqRqq.", ".qqqqCqqqqq.", ".qqqqqqqqqq.",
        ),
    ),
    ;

    companion object {
        /** Houses on the island (the hut counts) → who lives there. */
        fun livingWith(houses: Int): List<Islander> = entries.filter { houses >= it.houses }

        fun next(houses: Int): Islander? = entries.firstOrNull { houses < it.houses }

        /**
         * Each islander asks for one thing a day, never one of today's daily quests, and the
         * same for everyone on that date.
         */
        fun requestFor(who: Islander, date: LocalDate): QuestType {
            val taken = DailyQuests.forDate(date).toSet()
            val pool = QuestType.entries.filter { it !in taken }.ifEmpty { QuestType.entries }
            return pool[Random(date.toEpochDay() * 131 + who.ordinal * 7 + 3).nextInt(pool.size)]
        }

        fun key(who: Islander, date: LocalDate) = "islander:$date:${who.name}"
    }
}
