package com.islandsurvival.app.domain

import java.time.DayOfWeek
import java.time.LocalDate
import kotlin.math.abs

// ---- Shop items (consumables and resources) ----------------------------------------------

enum class ItemKind { FLAG, REST, HEAL, FERTILIZE, FOOD, CHARM, BOOST, BUFF, FULL, ELIXIR, VACATION }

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
    /** For [ItemKind.BUFF]: the effect it starts. */
    val buff: BuffType? = null,
) {
    FLAG("開拓旗", ItemKind.FLAG, 1, 120, 1),
    REST_TICKET("休息券", ItemKind.REST, 1, 300, 1),
    VACATION_TICKET("休假券", ItemKind.VACATION, 1, 400, 1),
    POTION_SMALL("小傷藥", ItemKind.HEAL, 20, 60, 1),
    RICEBALL("飯糰", ItemKind.FOOD, 30, 40, 2),
    FERTILIZER_SMALL("小土地營養劑", ItemKind.FERTILIZE, 1, 80, 3),
    FOCUS_TEA("專注之茶", ItemKind.BUFF, 0, 180, 4, BuffType.FOCUS_TEA),
    FIRE_CHARM("防火護符", ItemKind.CHARM, 1, 500, 5),
    FULLNESS_PILL("飽足藥丸", ItemKind.FULL, 12, 220, 5),
    COIN_MAGNET("金幣磁鐵", ItemKind.BUFF, 0, 300, 6, BuffType.COIN_MAGNET),
    FLAG_BOX("開拓旗禮盒", ItemKind.FLAG, 3, 330, 6),
    LUCKY_CLOVER("幸運草", ItemKind.BUFF, 0, 280, 7, BuffType.LUCKY_CLOVER),
    BENTO("便當", ItemKind.FOOD, 80, 100, 8),
    XP_BOOK("經驗之書", ItemKind.BUFF, 0, 260, 8, BuffType.XP_BOOK),
    GRIT_BADGE("堅毅徽章", ItemKind.BUFF, 0, 240, 9, BuffType.GRIT_BADGE),
    POTION_MEDIUM("中傷藥", ItemKind.HEAL, 50, 150, 10),
    GUARD_SHIELD("守護盾", ItemKind.BUFF, 0, 350, 10, BuffType.GUARD_SHIELD),
    FLAG_COUPON("雙倍旗幟券", ItemKind.BUFF, 0, 300, 11, BuffType.FLAG_COUPON),
    COIN_BOOST("雙倍金幣券", ItemKind.BOOST, 1, 250, 12),
    VITALITY_DEW("回春露", ItemKind.BUFF, 0, 320, 12, BuffType.VITALITY_DEW),
    CAKE("蛋糕", ItemKind.FOOD, 150, 160, 14),
    FERTILIZER_MEDIUM("中土地營養劑", ItemKind.FERTILIZE, 2, 200, 15),
    MINER_LAMP("礦工頭燈", ItemKind.BUFF, 0, 400, 15, BuffType.MINER_LAMP),
    ELIXIR("萬用藥水", ItemKind.ELIXIR, 40, 350, 18),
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
            ItemKind.FLAG -> if (power > 1) "一整盒開拓旗" else "開拓一塊相鄰的土地"
            ItemKind.REST -> "今天剩下的時間不會飢餓"
            ItemKind.HEAL -> when {
                power <= 20 -> "回復少量 HP"
                power <= 50 -> "回復不少 HP"
                else -> "回復大量 HP"
            }
            ItemKind.FERTILIZE -> when (power) {
                1 -> "點一塊地，恢復周圍一小片焦土"
                2 -> "點一塊地，恢復周圍一片焦土"
                else -> "點一塊地，恢復周圍一大片焦土"
            }
            ItemKind.FOOD -> when {
                power <= 30 -> "消除一些飢餓"
                power <= 80 -> "消除不少飢餓"
                else -> "消除大量飢餓"
            }
            ItemKind.CHARM -> "HP 歸零時自動使用，擋下一次大火"
            ItemKind.BOOST -> "下一場專注的金幣翻倍"
            ItemKind.BUFF -> buff?.description.orEmpty()
            ItemKind.FULL -> "一段時間內不會飢餓"
            ItemKind.ELIXIR -> "回復 HP，也消除飢餓"
            ItemKind.VACATION -> "今天不做任務，連續天數也不中斷"
        }

    val isBuffItem: Boolean get() = kind == ItemKind.BUFF || kind == ItemKind.FULL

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
    TICKETS_FULL("休息券已經存滿了"),
    NOTHING_TO_RESTORE("這附近沒有焦土"),
    ALREADY_RESTING("今天已經在休息了"),
    NOTHING_TO_DO("HP 已滿，也不餓"),
    NOT_USABLE("這個道具會自動生效"),
    NO_STREAK("目前沒有連續天數，不需要休假"),
    ALREADY_COUNTED("今天已經算進連續天數了，不需要休假"),
    ALREADY_ON_VACATION("今天已經在休假了"),
}

object ItemRules {
    fun price(item: ShopItem, subscribed: Boolean): Int =
        if (subscribed) item.coinCost * (100 - Subscription.ITEM_DISCOUNT_PERCENT) / 100 else item.coinCost

    fun checkBuy(item: ShopItem, level: Int, coins: Int, restTickets: Int, subscribed: Boolean, quantity: Int = 1): ItemCheck = when {
        quantity < 1 -> ItemCheck.NOT_USABLE
        level < item.unlockLevel -> ItemCheck.LOCKED
        coins < price(item, subscribed) * quantity -> ItemCheck.NOT_ENOUGH_COINS
        item.kind == ItemKind.REST && restTickets + quantity > StreakRules.MAX_TICKETS -> ItemCheck.TICKETS_FULL
        else -> ItemCheck.OK
    }

    /** The most of [item] one purchase can buy now (0 when none). */
    fun maxQuantity(item: ShopItem, coins: Int, restTickets: Int, subscribed: Boolean): Int {
        val byCoins = coins / price(item, subscribed).coerceAtLeast(1)
        val cap = if (item.kind == ItemKind.REST) StreakRules.MAX_TICKETS - restTickets else MAX_PER_PURCHASE
        return minOf(byCoins, cap, MAX_PER_PURCHASE).coerceAtLeast(0)
    }

    /** Upper bound for the quantity picker. */
    const val MAX_PER_PURCHASE = 99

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
    /** 0.39.0: NT$250 → 300, now including 豪華通行證. */
    const val PRICE_TWD = 300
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
        "開通／續訂立即送多種實用道具",
        "包含每個月的豪華通行證",
        "每天可以領會員禮包",
        "專注得到的 XP 與金幣提升",
        "飢餓上升變慢",
        "星期一礦坑挖得更多",
        "鑽石、金幣儲值 8 折",
        "商店道具享折扣",
        "修復燒焦土地享折扣",
        "每天第一次完成專注，額外回復 HP",
        "廣告獎勵免看廣告，而且更多",
        "會員限定建築",
        "島嶼畫面顯示會員徽章",
    )

    fun active(untilMs: Long, nowMs: Long): Boolean = untilMs > nowMs

    fun extend(untilMs: Long, nowMs: Long): Long = maxOf(untilMs, nowMs) + PERIOD_MS

    fun dailyKey(day: LocalDate) = "member-daily:$day"
}
