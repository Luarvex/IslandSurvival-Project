package com.islandrebirth.app.domain

import java.time.DayOfWeek
import java.time.LocalDate
import kotlin.math.abs

// ---- Shop items (consumables and resources) ----------------------------------------------

enum class ItemKind { FLAG, REST, HEAL, FERTILIZE, FOOD, CHARM, BOOST }

/**
 * Everything the item shop sells besides buildings. Flags and rest tickets go straight to the
 * player; the rest are kept in the bag (inventory, stored as "ITEM_<name>") until used.
 */
enum class ShopItem(
    val label: String,
    val kind: ItemKind,
    /** HP healed, fertilizer radius, hunger removed... depending on [kind]. */
    val power: Int,
    val coinCost: Int,
    val unlockLevel: Int,
) {
    FLAG("開拓旗", ItemKind.FLAG, 1, 120, 1),
    REST_TICKET("休息券", ItemKind.REST, 1, 300, 1),
    POTION_SMALL("小傷藥", ItemKind.HEAL, 20, 60, 1),
    RICEBALL("飯糰", ItemKind.FOOD, 30, 40, 2),
    FERTILIZER_SMALL("小土地營養劑", ItemKind.FERTILIZE, 1, 80, 3),
    FIRE_CHARM("防火護符", ItemKind.CHARM, 1, 500, 5),
    BENTO("便當", ItemKind.FOOD, 80, 100, 8),
    POTION_MEDIUM("中傷藥", ItemKind.HEAL, 50, 150, 10),
    COIN_BOOST("雙倍金幣券", ItemKind.BOOST, 1, 250, 12),
    FERTILIZER_MEDIUM("中土地營養劑", ItemKind.FERTILIZE, 2, 200, 15),
    POTION_LARGE("大傷藥", ItemKind.HEAL, 100, 280, 25),
    FERTILIZER_LARGE("大土地營養劑", ItemKind.FERTILIZE, 3, 400, 30),
    ;

    val key: String get() = "ITEM_$name"

    /** Kept in the bag rather than applied on purchase. */
    val stored: Boolean get() = kind != ItemKind.FLAG && kind != ItemKind.REST

    /** Fertilizer covers a (2r+1)×(2r+1) square around the tapped tile. */
    val areaSide: Int get() = 2 * power + 1

    val description: String
        get() = when (kind) {
            ItemKind.FLAG -> "開拓 1 塊相鄰土地"
            ItemKind.REST -> "今天剩下的時間不會飢餓（最多存 ${StreakRules.MAX_TICKETS} 張）"
            ItemKind.HEAL -> "HP +$power"
            ItemKind.FERTILIZE -> "點一塊地，周圍 $areaSide×$areaSide 的焦土全部恢復"
            ItemKind.FOOD -> "飢餓 −$power"
            ItemKind.CHARM -> "HP 歸零時自動使用：HP 留 1，不會起火"
            ItemKind.BOOST -> "下一場完成的專注金幣 ×2"
        }

    companion object {
        fun fromKey(key: String): ShopItem? =
            if (key.startsWith("ITEM_")) entries.firstOrNull { it.name == key.removePrefix("ITEM_") } else null
    }
}

enum class ItemCheck(val message: String) {
    OK("OK"),
    LOCKED("等級不夠，還沒解鎖"),
    NOT_ENOUGH_COINS("金幣不足"),
    NONE_OWNED("背包裡沒有這個道具"),
    HP_FULL("HP 已經是滿的"),
    NOT_HUNGRY("現在不餓"),
    TICKETS_FULL("休息券最多存 ${StreakRules.MAX_TICKETS} 張"),
    NOTHING_TO_RESTORE("這附近沒有焦土"),
    ALREADY_RESTING("今天已經在休息了"),
    NOT_USABLE("這個道具會自動生效"),
}

object ItemRules {
    fun price(item: ShopItem, subscribed: Boolean): Int =
        if (subscribed) item.coinCost * (100 - Subscription.ITEM_DISCOUNT_PERCENT) / 100 else item.coinCost

    fun checkBuy(item: ShopItem, level: Int, coins: Int, restTickets: Int, subscribed: Boolean): ItemCheck = when {
        level < item.unlockLevel -> ItemCheck.LOCKED
        coins < price(item, subscribed) -> ItemCheck.NOT_ENOUGH_COINS
        item.kind == ItemKind.REST && restTickets >= StreakRules.MAX_TICKETS -> ItemCheck.TICKETS_FULL
        else -> ItemCheck.OK
    }

    /** Damaged tiles a fertilizer restores when used on [center]. */
    fun fertilized(item: ShopItem, center: Tile, damaged: Set<Tile>): Set<Tile> =
        damaged.filter { abs(it.x - center.x) <= item.power && abs(it.y - center.y) <= item.power }.toSet()

    /** Local midnight after [nowMs]: a rest ticket lasts for the rest of today. */
    fun restUntil(today: LocalDate, zone: java.time.ZoneId): Long =
        today.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
}

// ---- Monday mine: the only free source of diamonds ---------------------------------------

/**
 * Every Monday the mine opens. Focused minutes that day dig it: one layer per 15 minutes, up
 * to 8 layers (120 minutes). Each layer pays coins and diamonds; at most 20 diamonds per
 * Monday (40 for subscribers, who also get double coins). Levelling up gives no diamonds.
 */
object MineRules {
    const val LAYER_MINUTES = 15
    val DIAMONDS_BY_LAYER = listOf(2, 2, 3, 2, 3, 2, 3, 3)
    const val COINS_PER_LAYER = 50
    val MAX_LAYERS: Int get() = DIAMONDS_BY_LAYER.size
    val MAX_DIAMONDS: Int get() = DIAMONDS_BY_LAYER.sum()

    fun isOpen(day: LocalDate): Boolean = day.dayOfWeek == DayOfWeek.MONDAY

    fun layers(minutes: Int): Int = (minutes / LAYER_MINUTES).coerceIn(0, MAX_LAYERS)

    fun nextMonday(day: LocalDate): LocalDate {
        var d = day.plusDays(1)
        while (!isOpen(d)) d = d.plusDays(1)
        return d
    }

    data class Dig(val minutesToday: Int, val newLayers: Int, val diamonds: Int, val coins: Int)

    /** Digging with [minutes] more on a Monday when [before] minutes were already dug. */
    fun dig(before: Int, minutes: Int, subscribed: Boolean): Dig {
        val after = (before + minutes).coerceAtMost(MAX_LAYERS * LAYER_MINUTES)
        val from = layers(before)
        val to = layers(after)
        val mult = if (subscribed) 2 else 1
        val diamonds = (from until to).sumOf { DIAMONDS_BY_LAYER[it] } * mult
        return Dig(after, to - from, diamonds, (to - from) * COINS_PER_LAYER * mult)
    }
}

// ---- Newbie quests -----------------------------------------------------------------------

enum class NewbieTask(val label: String) {
    FIRST_FOCUS("完成第一次專注"),
    FIRST_BUILD("買一個建築放到島上"),
    FIRST_CLAIM("用開拓旗開拓一塊土地"),
    BLOCK_APP("選一個要封印的 App"),
    FIRST_ITEM("在商店買一個道具"),
}

data class NewbieProgress(val done: Set<NewbieTask>, val claimed: Boolean) {
    val allDone: Boolean get() = done.size == NewbieTask.entries.size
}

object NewbieRewards {
    const val REST_TICKETS = 1
    const val DIAMONDS = 20
    const val COINS = 100
    val ITEMS = listOf(ShopItem.POTION_SMALL to 1, ShopItem.FERTILIZER_SMALL to 1)
    const val LEDGER_KEY = "newbie:reward"
}

// ---- Daily ad reward ---------------------------------------------------------------------

object AdReward {
    const val COINS = 50
    const val FLAGS = 1
    fun key(day: LocalDate) = "ad:$day"
}

// ---- Subscription ------------------------------------------------------------------------

/** Monthly membership (月卡). The test build grants it after a confirmation dialog, no payment. */
object Subscription {
    const val PRICE_TWD = 250
    const val PERIOD_MS = 30L * 24 * 3_600_000

    // On every purchase / renewal
    const val WELCOME_REST_TICKETS = 2
    const val WELCOME_FLAGS = 5
    val WELCOME_ITEMS = listOf(ShopItem.POTION_LARGE to 1, ShopItem.FIRE_CHARM to 1)

    // Daily gift while active
    const val DAILY_FLAGS = 1
    val DAILY_ITEMS = listOf(ShopItem.POTION_SMALL to 1, ShopItem.FERTILIZER_SMALL to 1, ShopItem.RICEBALL to 1)

    const val FOCUS_BONUS_PERCENT = 20
    const val ITEM_DISCOUNT_PERCENT = 20
    const val EXTRA_DAILY_HP = 10

    val PERKS = listOf(
        "開通／續訂立即送：休息券 ×$WELCOME_REST_TICKETS、開拓旗 ×$WELCOME_FLAGS、大傷藥 ×1、防火護符 ×1",
        "每日會員禮包：小傷藥、小土地營養劑、飯糰各 1，開拓旗 ×$DAILY_FLAGS",
        "專注得到的 XP 與金幣 +$FOCUS_BONUS_PERCENT%",
        "飢餓上升速度減半",
        "星期一礦坑的鑽石上限 ${MineRules.MAX_DIAMONDS} → ${MineRules.MAX_DIAMONDS * 2}，金幣也加倍",
        "商店道具打 ${(100 - ITEM_DISCOUNT_PERCENT) / 10} 折",
        "修復燒焦土地半價（金幣和鑽石都減半）",
        "每日首次完成專注 HP 再 +$EXTRA_DAILY_HP",
        "每日廣告獎勵免看廣告，獎勵加倍",
        "會員限定建築：會員神殿、會員花園",
        "島嶼畫面顯示會員徽章",
    )

    fun active(untilMs: Long, nowMs: Long): Boolean = untilMs > nowMs

    fun extend(untilMs: Long, nowMs: Long): Long = maxOf(untilMs, nowMs) + PERIOD_MS

    fun dailyKey(day: LocalDate) = "member-daily:$day"
}
