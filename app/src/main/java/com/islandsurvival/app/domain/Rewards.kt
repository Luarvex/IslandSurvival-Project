package com.islandsurvival.app.domain

import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

// ---- Session length: longer focus pays more, giving up early costs more -------------------

object FocusRewards {
    /** Sessions up to this long keep raising the bonus. */
    const val BONUS_CAP_MINUTES = 120

    /**
     * XP, coins and healing of a completed session are multiplied by 1 + min(m, 120) / 120:
     * 15 min ×1.13, 25 min ×1.21, 45 min ×1.38, 60 min ×1.5, 120 min ×2.
     */
    fun lengthMultiplier(sessionMinutes: Int): Double =
        1.0 + sessionMinutes.coerceIn(0, BONUS_CAP_MINUTES) / BONUS_CAP_MINUTES.toDouble()

    fun boosted(amount: Int, sessionMinutes: Int): Int = Math.round(amount * lengthMultiplier(sessionMinutes)).toInt()

    /** Whole minutes still left when the session ended (rounded up). */
    fun remainingMinutes(activeMs: Long, targetMs: Long): Int =
        (((targetMs - activeMs).coerceAtLeast(0) + 59_999) / 60_000).toInt()

    /** Giving up: HP −(5 + remaining ÷ 2), up to −40. 25-min session quit at 3 min → −16. */
    fun abandonHp(remainingMinutes: Int): Int = (5 + Math.round(remainingMinutes * 0.5).toInt()).coerceAtMost(40)

    /** Giving up also costs 1.5 coins per remaining minute (never below 0 coins). */
    fun abandonCoins(remainingMinutes: Int): Int = Math.round(remainingMinutes * 1.5).toInt()
}

// ---- Day and night ------------------------------------------------------------------------

/**
 * Phases of the local day, each with its own bonus for sessions started in it:
 * 清晨 5–8, 白天 8–12, 下午 12–18, 夜晚 18–23, 深夜 23–5 (across midnight).
 */
enum class DayPhase(private val labelText: Txt, val startHour: Int, val endHour: Int, private val effectText: Txt) {
    DAWN(Txt("清晨", "Dawn"), 5, 8, Txt("晨光加成：專注 XP 提升", "Morning light: more XP from focus")),
    DAY(Txt("白天", "Day"), 8, 12, Txt("陽光充足：專注補充更多土地養分", "Sunshine: focus feeds the soil more")),
    AFTERNOON(Txt("下午", "Afternoon"), 12, 18, Txt("午後市集：專注金幣提升", "Afternoon market: more coins from focus")),
    NIGHT(Txt("夜晚", "Evening"), 18, 23, Txt("燈火通明：島上的燈飾越多，專注金幣越多", "Lights on: the more lights on the island, the more coins from focus")),
    LATE_NIGHT(Txt("深夜", "Late night"), 23, 5, Txt("月光療癒：專注回復的 HP 更多", "Moonlight: focus restores more HP")),
    ;

    val label: String get() = labelText.toString()
    val effect: String get() = effectText.toString()


    /** "05:00–08:00" */
    val hours: String get() = "%02d:00–%02d:00".format(startHour, endHour)

    companion object {
        const val LIGHT_BONUS_PERCENT = 2
        const val LIGHT_BONUS_MAX_PERCENT = 20

        fun at(hour: Int): DayPhase {
            val h = Math.floorMod(hour, 24)
            return entries.firstOrNull { it.startHour < it.endHour && h >= it.startHour && h < it.endHour } ?: LATE_NIGHT
        }

        fun at(ms: Long, zone: ZoneId): DayPhase = at(Instant.ofEpochMilli(ms).atZone(zone).hour)

        fun lightBonusPercent(lights: Int): Int = (lights * LIGHT_BONUS_PERCENT).coerceIn(0, LIGHT_BONUS_MAX_PERCENT)
    }
}

// ---- Buffs --------------------------------------------------------------------------------

/** Active effects from buff items: either time-limited ([BuffState.untilMs]) or charge-based. */
enum class BuffType(private val labelText: Txt, private val descriptionText: Txt, val hours: Int = 0, val charges: Int = 0) {
    FOCUS_TEA(Txt("專注之茶", "Focus tea"), Txt("接下來幾場專注的 XP 提升", "More XP for the next few sessions"), charges = 3),
    COIN_MAGNET(Txt("金幣磁鐵", "Coin magnet"), Txt("一段時間內專注的金幣提升", "More coins from focus for a while"), hours = 24),
    XP_BOOK(Txt("經驗之書", "Book of XP"), Txt("下一場專注的 XP 翻倍", "Double XP for the next session"), charges = 1),
    GUARD_SHIELD(Txt("守護盾", "Guard shield"), Txt("一段時間內，堅持使用封印 App 而失敗時扣分減少", "For a while, using a sealed app and failing costs less"), hours = 24),
    LUCKY_CLOVER(Txt("幸運草", "Lucky clover"), Txt("打開寶箱時多得漂流物", "More driftwood finds from chests"), hours = 24),
    VITALITY_DEW(Txt("回春露", "Vitality dew"), Txt("接下來幾場專注的 HP 回復更多", "More HP back from the next few sessions"), charges = 3),
    MINER_LAMP(Txt("礦工頭燈", "Miner’s lamp"), Txt("下次星期一礦坑挖到更多鑽石", "More diamonds in the next Monday mine"), charges = 1),
    GRIT_BADGE(Txt("堅毅徽章", "Grit badge"), Txt("一段時間內放棄的扣分減少", "Giving up costs less for a while"), hours = 24),
    FLAG_COUPON(Txt("雙倍旗幟券", "Double flag coupon"), Txt("一段時間內每日任務的開拓旗翻倍", "Double flags from daily quests for a while"), hours = 24),
    /** From a 禮包碼 (競賽版): everything in the shop at [ShopSale.PERCENT]% for a while. */
    SHOP_SALE(Txt("商店半價", "Shop sale"), Txt("一段時間內，商店的建築和道具都是半價", "Buildings and items in the shop are half price for a while"), hours = 24),
    /** 回歸獎勵 (1.0.0, [ComebackRules]): focus XP and coins +[ComebackRules.BUFF_PERCENT]% for a week. */
    WELCOME_BACK(Txt("歡迎回來", "Welcome back"), Txt("一週內專注的經驗與金幣提升", "More XP and coins from focus for a week"), hours = ComebackRules.BUFF_DAYS * 24),
    ;

    val label: String get() = labelText.toString()
    val description: String get() = descriptionText.toString()

}

/** The shop's prices while [BuffType.SHOP_SALE] is on: half, rounded up (a 5-coin path costs 3). */
object ShopSale {
    const val PERCENT = 50

    fun price(base: Int, onSale: Boolean): Int = if (!onSale || base <= 0) base else (base * PERCENT + 99) / 100
}

data class BuffState(val untilMs: Long = 0, val charges: Int = 0) {
    fun active(nowMs: Long): Boolean = untilMs > nowMs || charges > 0
}

object Buffs {
    fun active(buffs: Map<BuffType, BuffState>, type: BuffType, nowMs: Long): Boolean = buffs[type]?.active(nowMs) == true

    /** Adds one use of a buff item: time stacks on top of what is left, charges add up. */
    fun activate(buffs: Map<BuffType, BuffState>, type: BuffType, nowMs: Long): Map<BuffType, BuffState> {
        val cur = buffs[type] ?: BuffState()
        val next = if (type.hours > 0) {
            cur.copy(untilMs = maxOf(cur.untilMs, nowMs) + type.hours * 3_600_000L)
        } else {
            cur.copy(charges = cur.charges + type.charges)
        }
        return buffs + (type to next)
    }

    /** Uses up one charge (time-based buffs are not consumed). */
    fun consume(buffs: Map<BuffType, BuffState>, type: BuffType): Map<BuffType, BuffState> {
        val cur = buffs[type] ?: return buffs
        if (cur.charges <= 0) return buffs
        return buffs + (type to cur.copy(charges = cur.charges - 1))
    }

    /** Drops expired, used-up buffs. */
    fun prune(buffs: Map<BuffType, BuffState>, nowMs: Long): Map<BuffType, BuffState> = buffs.filterValues { it.active(nowMs) }

    fun encode(buffs: Map<BuffType, BuffState>): String =
        buffs.entries.joinToString(";") { (t, s) -> "${t.name}:${s.untilMs}:${s.charges}" }

    fun decode(s: String?): Map<BuffType, BuffState> = s.orEmpty().split(';').mapNotNull { part ->
        val f = part.split(':')
        val type = BuffType.entries.firstOrNull { it.name == f.getOrNull(0) } ?: return@mapNotNull null
        type to BuffState(f.getOrNull(1)?.toLongOrNull() ?: 0, f.getOrNull(2)?.toIntOrNull() ?: 0)
    }.toMap()
}

// ---- Sleep mode ---------------------------------------------------------------------------

/**
 * Sleep mode blocks every app during the chosen hours. A night with no app opened earns coins
 * the next day: 15 × hours^1.4 (6 h 184, 7 h 229, 8 h 276, 9 h 325; counted up to 10 h), plus
 * 10% for every consecutive rewarded night, up to +50%. Opening an app just forfeits that
 * night's reward; there is no penalty.
 */
object SleepRules {
    const val MAX_COUNTED_HOURS = 10.0
    const val STREAK_BONUS_PERCENT = 10
    const val STREAK_BONUS_MAX_PERCENT = 50
    const val BYPASS_MINUTES = 15

    /** Window length in minutes for [startMin]..[endMin] (minutes of the day), crossing midnight if needed. */
    fun durationMinutes(startMin: Int, endMin: Int): Int = ((endMin - startMin) + 24 * 60) % (24 * 60)

    /** Minutes from [minuteOfDay] until the sleep hours next start (0 right at the start). */
    fun minutesUntilStart(minuteOfDay: Int, startMin: Int): Int = ((startMin - minuteOfDay) % (24 * 60) + 24 * 60) % (24 * 60)

    /**
     * The seal guard runs in the sleep hours and the [leadMin] minutes before them (0.80.11);
     * the rest of the day it is off, with no notification, and an alarm brings it back.
     */
    fun guardTime(minuteOfDay: Int, startMin: Int, endMin: Int, leadMin: Int): Boolean =
        isAsleep(minuteOfDay, startMin, endMin) || (startMin != endMin && minutesUntilStart(minuteOfDay, startMin) <= leadMin)

    /** When the guard has to come up next: [leadMin] before the sleep hours, strictly after [now]. */
    fun nextGuardStart(now: LocalDateTime, startMin: Int, leadMin: Int): LocalDateTime {
        var t = now.toLocalDate().atStartOfDay().plusMinutes((startMin - leadMin).toLong())
        while (!t.isAfter(now)) t = t.plusDays(1)
        return t
    }

    fun isAsleep(minuteOfDay: Int, startMin: Int, endMin: Int): Boolean {
        if (startMin == endMin) return false
        return if (startMin < endMin) minuteOfDay in startMin until endMin
        else minuteOfDay >= startMin || minuteOfDay < endMin
    }

    /** The night is named after the morning it ends on. */
    fun nightOf(t: LocalDateTime, startMin: Int, endMin: Int): LocalDate {
        val m = t.hour * 60 + t.minute
        return if (startMin > endMin && m >= startMin) t.toLocalDate().plusDays(1) else t.toLocalDate()
    }

    /** When the night that ends on [wakeDate] began. */
    fun nightStart(wakeDate: LocalDate, startMin: Int, endMin: Int): LocalDateTime {
        val day = if (startMin > endMin) wakeDate.minusDays(1) else wakeDate
        return day.atStartOfDay().plusMinutes(startMin.toLong())
    }

    fun nightEnd(wakeDate: LocalDate, endMin: Int): LocalDateTime = wakeDate.atStartOfDay().plusMinutes(endMin.toLong())

    fun baseReward(startMin: Int, endMin: Int): Int {
        val hours = (durationMinutes(startMin, endMin) / 60.0).coerceAtMost(MAX_COUNTED_HOURS)
        return Math.round(15 * Math.pow(hours, 1.4)).toInt()
    }

    fun streakBonusPercent(streakBefore: Int): Int = (streakBefore * STREAK_BONUS_PERCENT).coerceIn(0, STREAK_BONUS_MAX_PERCENT)

    fun reward(startMin: Int, endMin: Int, streakBefore: Int): Int =
        baseReward(startMin, endMin) * (100 + streakBonusPercent(streakBefore)) / 100

    fun format(min: Int): String = "%02d:%02d".format(min / 60, min % 60)
}

// ---- Coins for money ----------------------------------------------------------------------

/**
 * Coin packs: NT$1 buys about 9–11 coins (a 25-minute focus earns roughly 90), so buying coins
 * skips some grinding without making it pointless. 0.19.0 kept the coins and raised the prices
 * about 1.3× (NT$40 → 590); bigger packs add a growing bonus (0% → 20%).
 */
data class CoinPack(val id: String, val coins: Int, val bonus: Int, val priceTwd: Int, val tag: Txt? = null) {
    val total: Int get() = coins + bonus
}

object CoinShop {
    val PACKS = listOf(
        CoinPack("coins_360", 360, 0, 40),
        CoinPack("coins_720", 720, 36, 80),
        CoinPack("coins_1440", 1_440, 144, 160, tag = Txt("熱門", "Popular")),
        CoinPack("coins_2880", 2_880, 432, 320),
        CoinPack("coins_5400", 5_400, 1_080, 590, tag = Txt("最划算", "Best value")),
    )
}
