package com.islandsurvival.app.domain

import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** What 歡迎回來 gave: shown on its full screen. */
data class ComebackGift(
    val awayDays: Int,
    val coins: Int,
    val diamonds: Int,
    val restTickets: Int,
    val xpBack: Int = 0,
    val repaired: Int = 0,
) {
    fun lines(): List<String> = buildList {
        add(tr("HP 回滿、飢餓歸零", "HP refilled, hunger reset"))
        if (repaired > 0) add(tr("修好 $repaired 塊燒毀的土地", "$repaired burnt tiles repaired"))
        if (xpBack > 0) add(tr("找回 Game Over 失去的經驗 +$xpBack", "XP lost to Game Over returned: +$xpBack"))
        add(tr("金幣 ×$coins", "Coins ×$coins"))
        add(tr("鑽石 ×$diamonds", "Diamonds ×$diamonds"))
        add(tr("休息券 ×$restTickets", "Rest tickets ×$restTickets"))
        add(
            tr(
                "${ComebackRules.BUFF_DAYS} 天內專注經驗與金幣 +${ComebackRules.BUFF_PERCENT}%",
                "Focus XP and coins +${ComebackRules.BUFF_PERCENT}% for ${ComebackRules.BUFF_DAYS} days",
            ),
        )
    }
}

/**
 * 回歸獎勵 (1.0.0): a player away for [AWAY_DAYS] days or more (vacation days don't count) gets
 * the island back in shape and a gift that grows with the level, once every [COOLDOWN_DAYS] days.
 * "Away" is read from the server's daily_active (comeback.sql), or this phone's last open.
 */
object ComebackRules {
    const val AWAY_DAYS = 20
    const val COOLDOWN_DAYS = 60L
    const val BUFF_DAYS = 7
    const val BUFF_PERCENT = 30
    const val KEY = "comeback"

    fun key(today: LocalDate) = "$KEY:$today"

    /** Whole days missed between [lastActive] and [today] (both excluded), minus vacation days. */
    fun awayDays(lastActive: LocalDate, today: LocalDate, vacationDays: Int): Int =
        (ChronoUnit.DAYS.between(lastActive, today).toInt() - 1 - vacationDays).coerceAtLeast(0)

    fun due(awayDays: Int, lastComeback: LocalDate?, today: LocalDate): Boolean =
        awayDays >= AWAY_DAYS && (lastComeback == null || ChronoUnit.DAYS.between(lastComeback, today) >= COOLDOWN_DAYS)

    fun gift(level: Int, awayDays: Int): ComebackGift = ComebackGift(
        awayDays = awayDays,
        coins = (200 + 30 * level).coerceAtMost(2_000),
        diamonds = (10 + level / 2).coerceAtMost(50),
        restTickets = (1 + level / 10).coerceAtMost(4),
    )
}
