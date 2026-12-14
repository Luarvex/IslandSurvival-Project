package com.islandsurvival.app.domain

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

/**
 * 1.0.0: Taiwan's holidays, built in. On each one 今日 shows a greeting; the rewards come from the
 * admin site's 節日活動 (the same calendar is in luarvex-admin js/holidays.js), so they can change
 * without an app update.
 */
data class Holiday(
    val id: String,
    val title: String,
    val greeting: String,
    val start: LocalDate,
    /** The last day (inclusive). */
    val end: LocalDate,
) {
    /** Unique per year, for putting the greeting away. */
    val key: String get() = "$id:${start.year}"

    fun on(date: LocalDate): Boolean = !date.isBefore(start) && !date.isAfter(end)
}

object Holidays {
    /** Lunar-calendar days by year: 春節 (初一), 元宵, 端午, 七夕, 中秋. */
    private val LUNAR: Map<Int, List<String>> = mapOf(
        2026 to listOf("2026-02-17", "2026-03-03", "2026-06-19", "2026-08-19", "2026-09-25"),
        2027 to listOf("2027-02-06", "2027-02-20", "2027-06-09", "2027-08-08", "2027-09-15"),
        2028 to listOf("2028-01-26", "2028-02-09", "2028-05-28", "2028-08-26", "2028-10-03"),
        2029 to listOf("2029-02-13", "2029-02-27", "2029-06-16", "2029-08-16", "2029-09-22"),
        2030 to listOf("2030-02-03", "2030-02-17", "2030-06-05", "2030-08-05", "2030-09-12"),
    )

    /** The last year the lunar days are known for (solar holidays go on after it). */
    val lastLunarYear: Int get() = LUNAR.keys.max()

    fun forYear(y: Int): List<Holiday> = buildList {
        fun d(m: Int, day: Int) = LocalDate.of(y, m, day)
        add(Holiday("newyear", tr("新年快樂", "Happy New Year"), tr("新的一年，島上也要一起變得更好！", "A new year: here's to a better island too!"), d(1, 1), d(1, 1)))
        LUNAR[y]?.map(LocalDate::parse)?.let { (cny, lantern, duanwu, qixi, moon) ->
            add(Holiday("lunar_new_year", tr("新春快樂", "Happy Lunar New Year"), tr("除夕到初五，島民們也在過年！記得領紅包。", "The islanders are celebrating too. Don't miss your red envelope!"), cny.minusDays(1), cny.plusDays(4)))
            add(Holiday("lantern", tr("元宵節快樂", "Happy Lantern Festival"), tr("今晚島上掛滿了燈籠。", "Lanterns light up the island tonight."), lantern, lantern))
            add(Holiday("dragon_boat", tr("端午節快樂", "Happy Dragon Boat Festival"), tr("吃顆粽子，再專注一回合！", "Have a rice dumpling, then one more focus round!"), duanwu.minusDays(1), duanwu.plusDays(1)))
            add(Holiday("qixi", tr("七夕快樂", "Happy Qixi"), tr("和喜歡的人一起專注吧。", "Focus together with someone you like."), qixi, qixi))
            add(Holiday("mid_autumn", tr("中秋節快樂", "Happy Mid-Autumn Festival"), tr("月亮最圓的一天，島上也在烤肉。", "The fullest moon of the year, and a barbecue on the island."), moon.minusDays(1), moon.plusDays(1)))
        }
        add(Holiday("valentine", tr("情人節快樂", "Happy Valentine's Day"), tr("今天也好好照顧自己。", "Take good care of yourself today too."), d(2, 14), d(2, 14)))
        add(Holiday("children", tr("兒童節快樂", "Happy Children's Day"), tr("今天當個小孩，玩得開心！", "Be a kid today and have fun!"), d(4, 4), d(4, 4)))
        val mother = d(5, 1).with(TemporalAdjusters.dayOfWeekInMonth(2, DayOfWeek.SUNDAY))
        add(Holiday("mother", tr("母親節快樂", "Happy Mother's Day"), tr("記得跟媽媽說聲謝謝。", "Remember to thank your mom."), mother.minusDays(1), mother))
        add(Holiday("father", tr("父親節快樂", "Happy Father's Day"), tr("記得跟爸爸說聲謝謝。", "Remember to thank your dad."), d(8, 8), d(8, 8)))
        add(Holiday("teacher", tr("教師節快樂", "Happy Teachers' Day"), tr("謝謝每一位老師，今天專注加油！", "Thanks to every teacher. Good luck focusing today!"), d(9, 28), d(9, 28)))
        add(Holiday("national", tr("國慶日快樂", "Happy National Day"), tr("放假也別忘了顧島。", "A day off: don't forget your island."), d(10, 10), d(10, 10)))
        add(Holiday("halloween", tr("萬聖節快樂", "Happy Halloween"), tr("不給糖就搗蛋！島上來了小妖怪。", "Trick or treat! Little monsters on the island."), d(10, 31), d(10, 31)))
        add(Holiday("christmas", tr("聖誕快樂", "Merry Christmas"), tr("聖誕老人也來島上了！", "Santa came to the island too!"), d(12, 24), d(12, 25)))
        add(Holiday("new_year_eve", tr("跨年快樂", "Happy New Year's Eve"), tr("一起倒數，迎接新的一年！", "Count down together to the new year!"), d(12, 31), d(12, 31)))
    }.sortedBy { it.start }

    /** The holiday on [date] (the first if two fall on one day), or null. */
    fun on(date: LocalDate): Holiday? =
        (forYear(date.year - 1) + forYear(date.year)).firstOrNull { it.on(date) }
}
