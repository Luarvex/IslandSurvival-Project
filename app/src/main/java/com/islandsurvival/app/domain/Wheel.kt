package com.islandsurvival.app.domain

import java.time.LocalDate
import kotlin.random.Random

// 競賽版 0.80.2: the daily login wheel. Once a day, the first time the app is opened, a wheel of
// small prizes pops up; one spin, whatever it lands on goes straight to the player.

/**
 * One slice of the wheel. [weight]: how often it comes up (out of [DailyWheel.total]). Coins are
 * the Lv1 amount and grow with the level ([LevelScale]). The two item slices (0.81.4) give what
 * the player's level has opened in the shop: [item] at that level and day.
 */
enum class WheelPrize(
    val weight: Int,
    val coins: Int = 0,
    val diamonds: Int = 0,
    val flags: Int = 0,
    private val slot: WheelItemSlot? = null,
) {
    COINS_S(24, coins = 30),
    /** The best food the level has opened (堆肥 → 有機肥料 → 黃金沃土); a small potion before Lv2. */
    FOOD(13, slot = WheelItemSlot.FOOD),
    DIAMONDS_S(14, diamonds = 3),
    COINS_M(17, coins = 60),
    FLAG(10, flags = 1),
    /** One of the useful items the level has opened (potions, tonics, buffs...), a different one each day. */
    ITEM(10, slot = WheelItemSlot.ITEM),
    COINS_L(9, coins = 150),
    DIAMONDS_L(3, diamonds = 15),
    ;

    /** The item this slice gives at [level] on [date] (null for coins, diamonds, flags). */
    fun item(level: Int, date: LocalDate): ShopItem? = slot?.pick(level, date)

    /** How many of [item]. */
    val itemCount: Int get() = if (slot != null) 1 else 0

    /** The big ones, worth a fanfare. */
    val jackpot: Boolean get() = this == DIAMONDS_L || this == COINS_L

    /** What it says on the slice, at [level] on [date]. */
    fun label(level: Int, date: LocalDate = LocalDate.now()): String {
        val item = item(level, date)
        return when {
            coins > 0 -> tr("金幣 ×${LevelScale.coins(coins, level)}", "${LevelScale.coins(coins, level)} coins")
            diamonds > 0 -> tr("鑽石 ×$diamonds", "$diamonds diamonds")
            flags > 0 -> tr("開拓旗 ×$flags", "$flags flag")
            item != null -> tr("${item.label} ×$itemCount", "${item.label} ×$itemCount")
            else -> ""
        }
    }
}

/** Where a wheel item comes from: only what the shop sells at the player's level. */
enum class WheelItemSlot {
    FOOD, ITEM;

    fun pick(level: Int, date: LocalDate): ShopItem {
        val open = ShopItem.entries.filter { it.unlockLevel <= level.coerceAtLeast(1) }
        return when (this) {
            FOOD -> open.filter { it.kind == ItemKind.FOOD }.maxByOrNull { it.unlockLevel } ?: ShopItem.POTION_SMALL
            ITEM -> {
                val pool = open.filter { it.kind in USEFUL }
                pool[Math.floorMod(date.toEpochDay(), pool.size.toLong()).toInt()]
            }
        }
    }

    private companion object {
        /** Not food (its own slice), flags (their own slice) or the rest / day-off tickets. */
        val USEFUL = setOf(ItemKind.HEAL, ItemKind.FERTILIZE, ItemKind.BUFF, ItemKind.FULL, ItemKind.CHARM, ItemKind.BOOST, ItemKind.ELIXIR)
    }
}

object DailyWheel {
    val total: Int get() = WheelPrize.entries.sumOf { it.weight }

    fun key(date: LocalDate) = "wheel:$date"

    /** A fair spin by the weights. */
    fun spin(random: Random = Random.Default): WheelPrize {
        var roll = random.nextInt(total)
        for (p in WheelPrize.entries) {
            if (roll < p.weight) return p
            roll -= p.weight
        }
        return WheelPrize.COINS_S
    }

    /** Slices are equal on the wheel (the odds are not): each is this many degrees. */
    val sliceDegrees: Float get() = 360f / WheelPrize.entries.size

    /**
     * How far to turn the wheel (clockwise, degrees, from 0) so the pointer at the top ends on
     * [prize]: [turns] whole turns, then the slice, landing at [within] (0..1) across it so it
     * doesn't always stop dead centre.
     */
    fun stopAngle(prize: WheelPrize, turns: Int = 6, within: Float = 0.5f): Float {
        val centre = prize.ordinal * sliceDegrees + sliceDegrees * within.coerceIn(0.15f, 0.85f)
        // Slice i is drawn from i×slice clockwise from the top; turning the wheel clockwise by
        // (360 − centre) brings that point under the pointer.
        return turns * 360f + (360f - centre)
    }

    /** The slice under the pointer when the wheel has turned [angle] degrees. */
    fun under(angle: Float): WheelPrize {
        val at = ((360f - angle % 360f) % 360f + 360f) % 360f
        return WheelPrize.entries[(at / sliceDegrees).toInt().coerceIn(0, WheelPrize.entries.size - 1)]
    }
}
