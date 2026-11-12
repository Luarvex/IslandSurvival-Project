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
    RICEBALL(Txt("飯糰", "Rice ball"), ItemKind.FOOD, 30, 40, 2),
    FERTILIZER_SMALL(Txt("小土地營養劑", "Small land tonic"), ItemKind.FERTILIZE, 1, 80, 3),
    FOCUS_TEA(Txt("專注之茶", "Focus tea"), ItemKind.BUFF, 0, 180, 4, BuffType.FOCUS_TEA),
    FIRE_CHARM(Txt("防火護符", "Fire charm"), ItemKind.CHARM, 1, 500, 5),
    FULLNESS_PILL(Txt("飽足藥丸", "Fullness pill"), ItemKind.FULL, 12, 220, 5),
    COIN_MAGNET(Txt("金幣磁鐵", "Coin magnet"), ItemKind.BUFF, 0, 300, 6, BuffType.COIN_MAGNET),
    FLAG_BOX(Txt("開拓旗禮盒", "Flag box"), ItemKind.FLAG, 3, 330, 6),
    LUCKY_CLOVER(Txt("幸運草", "Lucky clover"), ItemKind.BUFF, 0, 280, 7, BuffType.LUCKY_CLOVER),
    BENTO(Txt("便當", "Bento"), ItemKind.FOOD, 80, 100, 8),
    XP_BOOK(Txt("經驗之書", "Book of XP"), ItemKind.BUFF, 0, 260, 8, BuffType.XP_BOOK),
    GRIT_BADGE(Txt("堅毅徽章", "Grit badge"), ItemKind.BUFF, 0, 240, 9, BuffType.GRIT_BADGE),
    POTION_MEDIUM(Txt("中傷藥", "Medium potion"), ItemKind.HEAL, 50, 150, 10),
    GUARD_SHIELD(Txt("守護盾", "Guard shield"), ItemKind.BUFF, 0, 350, 10, BuffType.GUARD_SHIELD),
    FLAG_COUPON(Txt("雙倍旗幟券", "Double flag coupon"), ItemKind.BUFF, 0, 300, 11, BuffType.FLAG_COUPON),
    COIN_BOOST(Txt("雙倍金幣券", "Double coin coupon"), ItemKind.BOOST, 1, 250, 12),
    VITALITY_DEW(Txt("回春露", "Vitality dew"), ItemKind.BUFF, 0, 320, 12, BuffType.VITALITY_DEW),
    CAKE(Txt("蛋糕", "Cake"), ItemKind.FOOD, 150, 160, 14),
    FERTILIZER_MEDIUM(Txt("中土地營養劑", "Medium land tonic"), ItemKind.FERTILIZE, 2, 200, 15),
    MINER_LAMP(Txt("礦工頭燈", "Miner’s lamp"), ItemKind.BUFF, 0, 400, 15, BuffType.MINER_LAMP),
    ELIXIR(Txt("萬用藥水", "Elixir"), ItemKind.ELIXIR, 40, 350, 18),
    POTION_LARGE(Txt("大傷藥", "Large potion"), ItemKind.HEAL, 100, 280, 25),
    FERTILIZER_LARGE(Txt("大土地營養劑", "Large land tonic"), ItemKind.FERTILIZE, 3, 400, 30),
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
            ItemKind.REST -> tr("今天剩下的時間不會飢餓", "No hunger for the rest of today")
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
                power <= 30 -> tr("消除一些飢餓", "Eases some hunger")
                power <= 80 -> tr("消除不少飢餓", "Eases a fair amount of hunger")
                else -> tr("消除大量飢餓", "Eases a lot of hunger")
            }
            ItemKind.CHARM -> tr("HP 歸零時自動使用，擋下一次大火", "Used by itself when HP hits 0, stopping one fire")
            ItemKind.BOOST -> tr("下一場專注的金幣翻倍", "Double coins from the next session")
            ItemKind.BUFF -> buff?.description.orEmpty()
            ItemKind.FULL -> tr("一段時間內不會飢餓", "No hunger for a while")
            ItemKind.ELIXIR -> tr("回復 HP，也消除飢餓", "Restores HP and eases hunger")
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
    NOT_HUNGRY(Txt("現在不餓", "Not hungry right now")),
    TICKETS_FULL(Txt("休息券已經存滿了", "You can’t hold more rest tickets")),
    NOTHING_TO_RESTORE(Txt("這附近沒有焦土", "No burnt land around here")),
    ALREADY_RESTING(Txt("今天已經在休息了", "Already resting today")),
    NOTHING_TO_DO(Txt("HP 已滿，也不餓", "HP is full and you’re not hungry")),
    NOT_USABLE(Txt("這個道具會自動生效", "This item works by itself")),
    NO_STREAK(Txt("目前沒有連續天數，不需要休假", "No streak right now, so no day off needed")),
    ALREADY_COUNTED(Txt("今天已經算進連續天數了，不需要休假", "Today already counts for your streak; no day off needed")),
    ALREADY_ON_VACATION(Txt("今天已經在休假了", "Already on a day off today")),
    ;

    val message: String get() = messageText.toString()

}

object ItemRules {
    fun price(item: ShopItem, onSale: Boolean = false): Int = ShopSale.price(item.coinCost, onSale)

    fun checkBuy(item: ShopItem, level: Int, coins: Int, restTickets: Int, quantity: Int = 1, onSale: Boolean = false): ItemCheck = when {
        quantity < 1 -> ItemCheck.NOT_USABLE
        level < item.unlockLevel -> ItemCheck.LOCKED
        coins < price(item, onSale) * quantity -> ItemCheck.NOT_ENOUGH_COINS
        item.kind == ItemKind.REST && restTickets + quantity > StreakRules.MAX_TICKETS -> ItemCheck.TICKETS_FULL
        else -> ItemCheck.OK
    }

    /** The most of [item] one purchase can buy now (0 when none). */
    fun maxQuantity(item: ShopItem, coins: Int, restTickets: Int, onSale: Boolean = false): Int {
        val byCoins = coins / price(item, onSale).coerceAtLeast(1)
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
 * Monday. Levelling up gives no diamonds.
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
    fun dig(before: Int, minutes: Int): Dig {
        val after = (before + minutes).coerceAtMost(MAX_LAYERS * LAYER_MINUTES)
        val from = layers(before)
        val to = layers(after)
        val diamonds = (from until to).sumOf { DIAMONDS_BY_LAYER[it] }
        return Dig(after, to - from, diamonds, (to - from) * COINS_PER_LAYER)
    }
}

// ---- Newbie quests -----------------------------------------------------------------------

enum class NewbieTask(private val labelText: Txt) {
    FIRST_FOCUS(Txt("完成第一次專注", "Finish your first focus session")),
    FIRST_BUILD(Txt("買一個建築放到島上", "Buy a building and place it on the island")),
    FIRST_CLAIM(Txt("用開拓旗開拓一塊土地", "Claim a tile with a flag")),
    BLOCK_APP(Txt("選一個要封印的 App", "Pick an app to seal")),
    FIRST_ITEM(Txt("在商店買一個道具", "Buy an item in the shop")),
    // 競賽版 0.80.0: things to try once the tutorial is over.
    FIRST_FISH(Txt("去海邊釣一次魚", "Go fishing once")),
    MEET_NEIGHBOR(Txt("到鄰居的島看看", "Visit a neighbour’s island")),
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
