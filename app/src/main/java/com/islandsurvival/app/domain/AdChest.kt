package com.islandsurvival.app.domain

import java.time.LocalDate

/**
 * 廣告禮包 (1.0.0): up to [AdChestRules.PER_DAY] a day. After the ad, three closed chests; the
 * player picks one and gets what is inside, then sees what the other two held. Members (島主月卡)
 * skip the ad and get twice as much.
 */
enum class AdPrizeKind { COINS, FLAGS, DIAMONDS, ITEM, REST_TICKET }

data class AdPrize(val kind: AdPrizeKind, val amount: Int, val item: ShopItem? = null) {
    fun times(n: Int): AdPrize = copy(amount = amount * n)

    val label: String
        get() = when (kind) {
            AdPrizeKind.COINS -> tr("金幣 ×$amount", "Coins ×$amount")
            AdPrizeKind.FLAGS -> tr("開拓旗 ×$amount", "Flags ×$amount")
            AdPrizeKind.DIAMONDS -> tr("鑽石 ×$amount", "Diamonds ×$amount")
            AdPrizeKind.ITEM -> tr("${item?.label} ×$amount", "${item?.label} ×$amount")
            AdPrizeKind.REST_TICKET -> tr("休息券 ×$amount", "Rest tickets ×$amount")
        }

    /** Worth making a fuss about when it comes out. */
    val rare: Boolean get() = kind == AdPrizeKind.DIAMONDS || kind == AdPrizeKind.REST_TICKET
}

object AdChestRules {
    const val PER_DAY = 3
    const val CHESTS = 3

    /** The ledger key of the [n]th (1-based) 廣告禮包 of [day]: each is paid once. */
    fun key(day: LocalDate, n: Int) = "ad:$day:$n"

    /** What can be in a chest, and how often (out of the weights' total). */
    private data class Entry(val weight: Int, val make: (level: Int) -> AdPrize)

    private val TABLE = listOf(
        Entry(30) { lv -> AdPrize(AdPrizeKind.COINS, LevelScale.coins(40, lv)) },
        Entry(18) { lv -> AdPrize(AdPrizeKind.COINS, LevelScale.coins(80, lv)) },
        Entry(6) { lv -> AdPrize(AdPrizeKind.COINS, LevelScale.coins(150, lv)) },
        Entry(14) { _ -> AdPrize(AdPrizeKind.FLAGS, 1) },
        Entry(10) { _ -> AdPrize(AdPrizeKind.ITEM, 1, ShopItem.POTION_SMALL) },
        Entry(8) { _ -> AdPrize(AdPrizeKind.ITEM, 2, ShopItem.RICEBALL) },
        Entry(5) { _ -> AdPrize(AdPrizeKind.ITEM, 1, ShopItem.FOCUS_TEA) },
        Entry(5) { _ -> AdPrize(AdPrizeKind.DIAMONDS, 2) },
        Entry(2) { _ -> AdPrize(AdPrizeKind.DIAMONDS, 5) },
        Entry(2) { _ -> AdPrize(AdPrizeKind.REST_TICKET, 1) },
    )

    /** Each prize and its chance, in percent, for the odds line (at [level]). */
    fun odds(level: Int): List<Pair<AdPrize, Double>> {
        val total = TABLE.sumOf { it.weight }.toDouble()
        return TABLE.map { it.make(level) to it.weight * 100 / total }
    }

    /**
     * The three chests of the [n]th 廣告禮包 of [day], in order. Fixed by the day, [n] and the
     * island ([salt]), so closing the chests and coming back shows the same three.
     */
    fun chests(day: LocalDate, n: Int, level: Int, salt: Long): List<AdPrize> {
        val rnd = java.util.Random(day.toEpochDay() * 1_000_003L + n * 7_919L + salt)
        val total = TABLE.sumOf { it.weight }
        return List(CHESTS) {
            var r = rnd.nextInt(total)
            val e = TABLE.first { r -= it.weight; r < 0 }
            e.make(level)
        }
    }
}
