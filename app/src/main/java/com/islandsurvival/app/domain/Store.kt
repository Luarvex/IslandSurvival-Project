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
    private val labelText: Txt,
    val kind: ItemKind,
    /** HP healed, fertilizer radius, hunger removed... depending on [kind]. */
    val power: Int,
    val coinCost: Int,
    val unlockLevel: Int,
    /** For [ItemKind.BUFF]: the effect it starts. */
    val buff: BuffType? = null,
) {
    FLAG(Txt("開拓旗", "Flag"), ItemKind.FLAG, 1, 120, 1),
    REST_TICKET(Txt("休息券", "Rest ticket"), ItemKind.REST, 1, 300, 1),
    VACATION_TICKET(Txt("休假券", "Day-off ticket"), ItemKind.VACATION, 1, 400, 1),
    POTION_SMALL(Txt("小傷藥", "Small potion"), ItemKind.HEAL, 20, 60, 1),
    RICEBALL(Txt("堆肥", "Compost"), ItemKind.FOOD, 30, 40, 2),
    FERTILIZER_SMALL(Txt("小焦土修復劑", "Small land mender"), ItemKind.FERTILIZE, 1, 80, 3),
    FOCUS_TEA(Txt("專注之茶", "Focus tea"), ItemKind.BUFF, 0, 180, 4, BuffType.FOCUS_TEA),
    FIRE_CHARM(Txt("防火護符", "Fire charm"), ItemKind.CHARM, 1, 500, 5),
    FULLNESS_PILL(Txt("養分藥丸", "Nutrient pill"), ItemKind.FULL, 12, 220, 5),
    COIN_MAGNET(Txt("金幣磁鐵", "Coin magnet"), ItemKind.BUFF, 0, 300, 6, BuffType.COIN_MAGNET),
    FLAG_BOX(Txt("開拓旗禮盒", "Flag box"), ItemKind.FLAG, 3, 330, 6),
    LUCKY_CLOVER(Txt("幸運草", "Lucky clover"), ItemKind.BUFF, 0, 280, 7, BuffType.LUCKY_CLOVER),
    BENTO(Txt("有機肥料", "Organic fertilizer"), ItemKind.FOOD, 80, 100, 8),
    XP_BOOK(Txt("經驗之書", "Book of XP"), ItemKind.BUFF, 0, 260, 8, BuffType.XP_BOOK),
    GRIT_BADGE(Txt("堅毅徽章", "Grit badge"), ItemKind.BUFF, 0, 240, 9, BuffType.GRIT_BADGE),
    POTION_MEDIUM(Txt("中傷藥", "Medium potion"), ItemKind.HEAL, 50, 150, 10),
    GUARD_SHIELD(Txt("守護盾", "Guard shield"), ItemKind.BUFF, 0, 350, 10, BuffType.GUARD_SHIELD),
    FLAG_COUPON(Txt("雙倍旗幟券", "Double flag coupon"), ItemKind.BUFF, 0, 300, 11, BuffType.FLAG_COUPON),
    COIN_BOOST(Txt("雙倍金幣券", "Double coin coupon"), ItemKind.BOOST, 1, 250, 12),
    VITALITY_DEW(Txt("回春露", "Vitality dew"), ItemKind.BUFF, 0, 320, 12, BuffType.VITALITY_DEW),
    CAKE(Txt("黃金沃土", "Golden soil"), ItemKind.FOOD, 150, 160, 14),
    FERTILIZER_MEDIUM(Txt("中焦土修復劑", "Medium land mender"), ItemKind.FERTILIZE, 2, 200, 15),
    MINER_LAMP(Txt("礦工頭燈", "Miner’s lamp"), ItemKind.BUFF, 0, 400, 15, BuffType.MINER_LAMP),
    ELIXIR(Txt("萬用藥水", "Elixir"), ItemKind.ELIXIR, 40, 350, 18),
    POTION_LARGE(Txt("大傷藥", "Large potion"), ItemKind.HEAL, 100, 280, 25),
    FERTILIZER_LARGE(Txt("大焦土修復劑", "Large land mender"), ItemKind.FERTILIZE, 3, 400, 30),
    ;

    val label: String get() = labelText.toString()


    val key: String get() = "ITEM_$name"

    /** Kept in the bag rather than applied on purchase. */
    val stored: Boolean get() = kind != ItemKind.FLAG && kind != ItemKind.REST

    /** Fertilizer covers a (2r+1)×(2r+1) square around the tapped tile. */
    val areaSide: Int get() = 2 * power + 1

    val description: String
        get() = when (kind) {
            ItemKind.FLAG -> if (power > 1) tr("一整盒開拓旗", "A whole box of flags") else tr("開拓一塊相鄰的土地", "Claims one tile next to your island")
            ItemKind.REST -> tr("今天剩下的時間土地不會貧瘠", "The land won’t go barren for the rest of today")
            ItemKind.HEAL -> when {
                power <= 20 -> tr("回復少量 HP", "Restores a little HP")
                power <= 50 -> tr("回復不少 HP", "Restores a fair amount of HP")
                else -> tr("回復大量 HP", "Restores a lot of HP")
            }
            ItemKind.FERTILIZE -> when (power) {
                1 -> tr("點一塊地，恢復周圍一小片焦土", "Tap a tile to repair a small patch of burnt land around it")
                2 -> tr("點一塊地，恢復周圍一片焦土", "Tap a tile to repair a patch of burnt land around it")
                else -> tr("點一塊地，恢復周圍一大片焦土", "Tap a tile to repair a large patch of burnt land around it")
            }
            ItemKind.FOOD -> when {
                power <= 30 -> tr("補充一些土地養分", "Adds some soil nutrients")
                power <= 80 -> tr("補充不少土地養分", "Adds a fair amount of soil nutrients")
                else -> tr("補充大量土地養分", "Adds a lot of soil nutrients")
            }
            ItemKind.CHARM -> tr("HP 歸零時自動使用，擋下一次大火", "Used by itself when HP hits 0, stopping one fire")
            ItemKind.BOOST -> tr("下一場專注的金幣翻倍", "Double coins from the next session")
            ItemKind.BUFF -> buff?.description.orEmpty()
            ItemKind.FULL -> tr("一段時間內土地不會貧瘠", "The land won’t go barren for a while")
            ItemKind.ELIXIR -> tr("回復 HP，也補充土地養分", "Restores HP and feeds the soil")
            ItemKind.VACATION -> tr("今天不做任務，連續天數也不中斷", "No quest needed today: the streak doesn’t break")
        }

    val isBuffItem: Boolean get() = kind == ItemKind.BUFF || kind == ItemKind.FULL

    companion object {
        fun fromKey(key: String): ShopItem? =
            if (key.startsWith("ITEM_")) entries.firstOrNull { it.name == key.removePrefix("ITEM_") } else null
    }
}

enum class ItemCheck(private val messageText: Txt) {
    OK(Txt("OK", "OK")),
    LOCKED(Txt("等級不夠，還沒解鎖", "Your level is too low; not unlocked yet")),
    NOT_ENOUGH_COINS(Txt("金幣不足", "Not enough coins")),
    NONE_OWNED(Txt("背包裡沒有這個道具", "You don’t have this item")),
    HP_FULL(Txt("HP 已經是滿的", "HP is already full")),
    NOT_HUNGRY(Txt("土地養分還很充足", "The soil has plenty of nutrients")),
    TICKETS_FULL(Txt("休息券已經存滿了", "You can’t hold more rest tickets")),
    NOTHING_TO_RESTORE(Txt("這附近沒有焦土", "No burnt land around here")),
    ALREADY_RESTING(Txt("今天已經在休息了", "Already resting today")),
    NOTHING_TO_DO(Txt("HP 已滿，土地養分也充足", "HP is full and the soil is rich")),
    NOT_USABLE(Txt("這個道具會自動生效", "This item works by itself")),
    NO_STREAK(Txt("目前沒有連續天數，不需要休假", "No streak right now, so no day off needed")),
    ALREADY_COUNTED(Txt("今天已經算進連續天數了，不需要休假", "Today already counts for your streak; no day off needed")),
    ALREADY_ON_VACATION(Txt("今天已經在休假了", "Already on a day off today")),
    ;

    val message: String get() = messageText.toString()

}

object ItemRules {
    /** Members (島主月卡) pay less; a 禮包碼 sale halves what is left. */
    fun price(item: ShopItem, subscribed: Boolean = false, onSale: Boolean = false): Int =
        ShopSale.price(if (subscribed) item.coinCost * (100 - Subscription.ITEM_DISCOUNT_PERCENT) / 100 else item.coinCost, onSale)

    fun checkBuy(item: ShopItem, level: Int, coins: Int, restTickets: Int, subscribed: Boolean = false, quantity: Int = 1, onSale: Boolean = false): ItemCheck = when {
        quantity < 1 -> ItemCheck.NOT_USABLE
        level < item.unlockLevel -> ItemCheck.LOCKED
        coins < price(item, subscribed, onSale) * quantity -> ItemCheck.NOT_ENOUGH_COINS
        item.kind == ItemKind.REST && restTickets + quantity > StreakRules.MAX_TICKETS -> ItemCheck.TICKETS_FULL
        else -> ItemCheck.OK
    }

    /** The most of [item] one purchase can buy now (0 when none). */
    fun maxQuantity(item: ShopItem, coins: Int, restTickets: Int, subscribed: Boolean = false, onSale: Boolean = false): Int {
        val byCoins = coins / price(item, subscribed, onSale).coerceAtLeast(1)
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
 * 星期一礦坑 (reworked in 0.80.21): once each Monday, a stopwatch focus — no target, the clock
 * counts up — and every [MINUTES_PER_DIAMOND] minutes focused digs out a diamond, up to the
 * longest session ([FocusRules.MAX_MINUTES]). Stopping it, pausing (0.80.22: that ends it) or the
 * emergency exit pay the diamonds dug so far; giving up or opening a sealed app pay none. One
 * try a Monday.
 * 島主月卡 members dig twice the diamonds.
 */
object MineRules {
    /** Minutes per diamond at Lv1; higher levels dig faster ([percent]). Never shown to players. */
    const val MINUTES_PER_DIAMOND = 5
    val MAX_MINUTES: Int get() = FocusRules.MAX_MINUTES
    /** Diamonds a full run digs at Lv1 (36). */
    val MAX_DIAMONDS: Int get() = maxDiamonds(1)
    /** focus_session.tag of a mine run (1.0.0: "MINE:<focus category key>" when one was picked). */
    const val TAG = "MINE"

    fun isOpen(day: LocalDate): Boolean = day.dayOfWeek == DayOfWeek.MONDAY

    fun nextMonday(day: LocalDate): LocalDate {
        var d = day.plusDays(1)
        while (!isOpen(d)) d = d.plusDays(1)
        return d
    }

    /** 1.0.0: the island's level speeds up the digging: +1% every 2 levels (Lv100 ≈ ×1.5). */
    fun percent(level: Int): Int = 100 + (level.coerceIn(1, Progression.MAX_LEVEL) - 1) / 2

    /** Diamonds for [minutes] focused in one run at [level]. */
    fun diamonds(minutes: Int, level: Int = 1): Int =
        minutes.coerceIn(0, MAX_MINUTES) * percent(level) / (MINUTES_PER_DIAMOND * 100)

    fun maxDiamonds(level: Int): Int = diamonds(MAX_MINUTES, level)

    /** Focus time per diamond at [level]. */
    fun msPerDiamond(level: Int): Long = MINUTES_PER_DIAMOND * 60_000L * 100 / percent(level)

    /** Diamonds dug after [activeMs] of focus (the running stopwatch). */
    fun dugAt(activeMs: Long, level: Int = 1): Int =
        (activeMs.coerceIn(0, MAX_MINUTES * 60_000L) / msPerDiamond(level)).toInt()

    /** Milliseconds of focus still needed for the next diamond, after [activeMs]. */
    fun toNextMs(activeMs: Long, level: Int = 1): Long {
        val step = msPerDiamond(level)
        return step - activeMs.coerceAtLeast(0) % step
    }

    /** The session tag of a mine run focused on [label]. */
    fun tag(label: FocusLabel?): String = if (label == null) TAG else "$TAG:${label.key}"

    fun isMine(tag: String?): Boolean = tag == TAG || tag?.startsWith("$TAG:") == true
}

// ---- Newbie quests -----------------------------------------------------------------------

enum class NewbieTask(private val labelText: Txt) {
    FIRST_FOCUS(Txt("完成第一次專注", "Finish your first focus session")),
    FIRST_BUILD(Txt("買一個建築放到島上", "Buy a building and place it on the island")),
    FIRST_CLAIM(Txt("用開拓旗開拓一塊土地", "Claim a tile with a flag")),
    BLOCK_APP(Txt("選一個要封印的 App", "Pick an app to seal")),
    FIRST_ITEM(Txt("在商店買一個道具", "Buy an item in the shop")),
    // 競賽版 0.80.0: things to try once the tutorial is over.
    // 1.0.0: took the place of 釣一次魚 (fishing is gone).
    FIRST_EVENT(Txt("玩一次今日事件", "Play an island event")),
    MEET_NEIGHBOR(Txt("拜訪一位朋友的島", "Visit a friend’s island")),
    ;

    val label: String get() = labelText.toString()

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

// ---- Subscription ------------------------------------------------------------------------

/** Monthly membership (月卡). The test build grants it after a confirmation dialog, no payment. */
/**
 * 島主月卡免費試用 (1.0.0, member_trial.sql): an open one this account may take ([claimed] false),
 * or the one it took in the last 30 days (paid again on a new island if missing).
 */
data class MemberTrial(val id: Long, val days: Int, val endsAt: String, val claimed: Boolean) {
    companion object {
        fun message(code: String?): String? {
            val e = code.orEmpty()
            return when {
                "trial_already_used" in e -> tr("你已經試用過島主月卡了", "You've already had a free trial")
                "trial_already_member" in e -> tr("買過島主月卡的帳號不能再試用", "Free trials are for players who haven't subscribed before")
                "trial_closed" in e -> tr("這次的免費試用已經結束了", "This free trial has ended")
                else -> null
            }
        }
    }
}

/**
 * 1.0.7: a subscription's price month by month (an introductory offer set in Play Console, e.g.
 * the first month 75%, the second 80%, then the full price).
 */
object SubscriptionSteps {
    /** One phase of a Play offer: [price] for [months] months, or for good when [endless]. */
    data class Phase(val price: Int, val months: Int, val endless: Boolean)

    /** The monthly prices from the first month; the last one is what it costs from then on. */
    fun months(phases: List<Phase>): List<Int> {
        val out = mutableListOf<Int>()
        for (p in phases) {
            if (p.endless) {
                out += p.price
                break
            }
            repeat(p.months.coerceIn(1, 12)) { out += p.price }
            if (out.size >= 12) break
        }
        return out
    }

    /** E.g. "第 1 個月 NT$188、第 2 個月 NT$200，之後每月 NT$250"; null when it is one price all along. */
    fun text(steps: List<Int>): String? {
        if (steps.size < 2) return null
        val regular = steps.last()
        val intro = steps.dropLast(1).dropLastWhile { it == regular }
        if (intro.isEmpty()) return null
        val zh = mutableListOf<String>()
        val en = mutableListOf<String>()
        var i = 0
        while (i < intro.size) {
            var j = i
            while (j + 1 < intro.size && intro[j + 1] == intro[i]) j++
            val m = if (i == j) "${i + 1}" else "${i + 1}～${j + 1}"
            val mEn = if (i == j) "${i + 1}" else "${i + 1}-${j + 1}"
            zh += "第 $m 個月 NT\$${intro[i]}"
            en += "month $mEn NT\$${intro[i]}"
            i = j + 1
        }
        return tr(
            zh.joinToString("、") + "，之後每月 NT\$$regular",
            en.joinToString(", ").replaceFirstChar { it.uppercase() } + ", then NT\$$regular a month",
        )
    }
}

object Subscription {
    /** 0.39.0: NT$250 → 300, now including 豪華通行證; 1.0.0: NT$250. */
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

    val PERKS get() = listOf(
        tr("開通／續訂立即送多種實用道具", "Useful items every time you join or renew"),
        tr("包含每個月的豪華通行證", "The deluxe pass every month"),
        tr("每天可以領會員禮包", "A member gift every day"),
        tr("專注得到的 XP 與金幣提升", "More XP and coins from focus"),
        tr("飢餓上升變慢", "Hunger rises more slowly"),
        tr("星期一礦坑挖得更多", "Dig more in the Monday mine"),
        tr("鑽石、金幣儲值 8 折", "20% off diamond and coin top-ups"),
        tr("商店道具享折扣", "Discounts on shop items"),
        tr("修復燒焦土地享折扣", "Discounts on repairing burnt land"),
        tr("每天第一次完成專注，額外回復 HP", "Extra HP from your first focus each day"),
        tr("廣告獎勵免看廣告，而且更多", "Ad rewards without ads, and more of them"),
        tr("會員限定建築", "Members-only buildings"),
        tr("過季的通行證限定建築可以用鑽石買", "Buy past pass buildings with diamonds"),
        tr("島嶼畫面顯示會員徽章", "A member badge on your island"),
        tr("名字旁邊的會員勳章，訂閱越久等級越高", "A medal by your name, finer the longer you subscribe"),
    )

    fun active(untilMs: Long, nowMs: Long): Boolean = untilMs > nowMs

    fun extend(untilMs: Long, nowMs: Long): Long = maxOf(untilMs, nowMs) + PERIOD_MS

    fun dailyKey(day: LocalDate) = "member-daily:$day"
}
