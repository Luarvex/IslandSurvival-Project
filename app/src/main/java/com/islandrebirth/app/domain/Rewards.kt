package com.islandrebirth.app.domain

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
enum class DayPhase(val label: String, val startHour: Int, val endHour: Int, val effect: String) {
    DAWN("清晨", 5, 8, "晨光加成：專注 XP 提升"),
    DAY("白天", 8, 12, "陽光充足：專注更能消除飢餓"),
    AFTERNOON("下午", 12, 18, "午後市集：專注金幣提升"),
    NIGHT("夜晚", 18, 23, "燈火通明：島上的燈飾越多，專注金幣越多"),
    LATE_NIGHT("深夜", 23, 5, "月光療癒：專注回復的 HP 更多"),
    ;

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
enum class BuffType(val label: String, val description: String, val hours: Int = 0, val charges: Int = 0) {
    FOCUS_TEA("專注之茶", "接下來幾場專注的 XP 提升", charges = 3),
    COIN_MAGNET("金幣磁鐵", "一段時間內專注的金幣提升", hours = 24),
    XP_BOOK("經驗之書", "下一場專注的 XP 翻倍", charges = 1),
    GUARD_SHIELD("守護盾", "一段時間內違規扣的 HP 減少", hours = 24),
    LUCKY_CLOVER("幸運草", "打開寶箱時多得漂流物", hours = 24),
    VITALITY_DEW("回春露", "接下來幾場專注的 HP 回復更多", charges = 3),
    MINER_LAMP("礦工頭燈", "下次星期一礦坑挖到更多鑽石", charges = 1),
    GRIT_BADGE("堅毅徽章", "一段時間內放棄的扣分減少", hours = 24),
    FLAG_COUPON("雙倍旗幟券", "一段時間內每日任務的開拓旗翻倍", hours = 24),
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
 * Coin packs: NT$1 buys about 12 coins (a 25-minute focus earns roughly 90), so buying coins
 * skips some grinding without making it pointless. Prices climb gradually (NT$30 → 450) and
 * bigger packs add a growing bonus (0% → 20%).
 */
data class CoinPack(val id: String, val coins: Int, val bonus: Int, val priceTwd: Int, val tag: String? = null) {
    val total: Int get() = coins + bonus
}

object CoinShop {
    const val COINS_PER_TWD = 12

    private fun pack(priceTwd: Int, bonusPercent: Int, tag: String? = null): CoinPack {
        val base = priceTwd * COINS_PER_TWD
        return CoinPack("coins_$base", base, Math.round(base * bonusPercent / 100.0).toInt(), priceTwd, tag)
    }

    val PACKS = listOf(
        pack(30, 0),
        pack(60, 5),
        pack(120, 10, tag = "熱門"),
        pack(240, 15),
        pack(450, 20, tag = "最划算"),
    )
}
