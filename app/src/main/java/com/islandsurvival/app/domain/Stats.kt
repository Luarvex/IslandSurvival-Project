package com.islandsurvival.app.domain

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/** What a focus session was for (picked before starting; optional). */
enum class FocusTag(private val labelText: Txt) {
    STUDY(Txt("讀書", "Study")),
    WORK(Txt("工作", "Work")),
    READING(Txt("閱讀", "Reading")),
    WRITING(Txt("寫作", "Writing")),
    CREATIVE(Txt("創作", "Creative")),
    EXERCISE(Txt("運動", "Exercise")),
    CHORES(Txt("家事", "Chores")),
    OTHER(Txt("其他", "Other")),
    ;

    val label: String get() = labelText.toString()


    companion object {
        fun from(name: String?): FocusTag? = entries.firstOrNull { it.name == name }
    }
}

/**
 * What a session was for (0.80.3): a category, or one of the player's own subcategories under it
 * (讀書 › 數學). Saved on the session as "STUDY" or "STUDY/數學".
 */
data class FocusLabel(val tag: FocusTag, val sub: String? = null) {
    val key: String get() = if (sub == null) tag.name else "${tag.name}/$sub"
    val label: String get() = if (sub == null) tag.label else "${tag.label}・$sub"

    companion object {
        fun parse(key: String?): FocusLabel? {
            // A 星期一礦坑 run keeps the category it was focused on after "MINE:".
            val k = key?.removePrefix(MineRules.TAG + ":")
            if (k.isNullOrBlank()) return null
            val tag = FocusTag.from(k.substringBefore('/')) ?: return null
            return FocusLabel(tag, k.substringAfter('/', "").trim().ifBlank { null })
        }
    }
}

/** The player's own subcategories (科目、專案…) under each category. */
object FocusSubs {
    const val MAX_LENGTH = 10
    const val MAX_PER_TAG = 12

    /** Why [name] can't be added to [existing], or null. */
    fun problem(name: String, existing: List<String>): String? {
        val n = name.trim()
        return when {
            n.isEmpty() -> tr("請輸入名稱", "Enter a name")
            n.length > MAX_LENGTH -> tr("最多 $MAX_LENGTH 個字", "At most $MAX_LENGTH characters")
            '/' in n -> tr("名稱不能有「/」", "Names can’t contain “/”")
            existing.any { it.equals(n, ignoreCase = true) } -> tr("已經有「$n」了", "“$n” is already there")
            existing.size >= MAX_PER_TAG -> tr("每個類別最多 $MAX_PER_TAG 個子分類", "At most $MAX_PER_TAG per category")
            else -> null
        }
    }

    fun encode(subs: Map<FocusTag, List<String>>): String {
        val o = org.json.JSONObject()
        subs.filterValues { it.isNotEmpty() }.forEach { (t, list) -> o.put(t.name, org.json.JSONArray(list)) }
        return o.toString()
    }

    fun decode(json: String?): Map<FocusTag, List<String>> {
        val o = runCatching { org.json.JSONObject(json ?: "") }.getOrNull() ?: return emptyMap()
        return FocusTag.entries.mapNotNull { t ->
            val a = o.optJSONArray(t.name) ?: return@mapNotNull null
            t to (0 until a.length()).mapNotNull { a.optString(it).trim().ifBlank { null }?.take(MAX_LENGTH) }.distinct().take(MAX_PER_TAG)
        }.filter { it.second.isNotEmpty() }.toMap()
    }
}

/** One settled session, as the statistics see it. */
data class SessionRecord(
    val startMs: Long,
    /** Focused minutes that counted (0 unless the session was completed). */
    val minutes: Int,
    val completed: Boolean,
    val tag: FocusTag? = null,
    /** The subcategory under [tag], if one was picked (0.80.3). */
    val sub: String? = null,
)

data class DayTotal(val day: LocalDate, val minutes: Int, val sessions: Int)

data class TagTotal(
    val tag: FocusTag?,
    val minutes: Int,
    val sessions: Int,
    /** Its subcategories' share (0.80.3), most time first; the category alone is left out. */
    val subs: List<SubTotal> = emptyList(),
)

data class SubTotal(val name: String, val minutes: Int, val sessions: Int)

data class StatsSummary(
    /** Every day from the first to the last of the range, empty days included. */
    val days: List<DayTotal>,
    val totalMinutes: Int,
    val sessions: Int,
    val completed: Int,
    val activeDays: Int,
    val longestSession: Int,
    val byTag: List<TagTotal>,
) {
    val averagePerDay: Int get() = if (days.isEmpty()) 0 else totalMinutes / days.size
    val completionPercent: Int get() = if (sessions == 0) 0 else completed * 100 / sessions
    val bestDay: DayTotal? get() = days.filter { it.minutes > 0 }.maxWithOrNull(compareBy<DayTotal> { it.minutes }.thenBy { it.day })
}

/** Ranges the statistics page offers. */
enum class StatsRange(private val labelText: Txt, val days: Int) {
    WEEK(Txt("近 7 天", "Last 7 days"), 7),
    MONTH(Txt("近 30 天", "Last 30 days"), 30),
    QUARTER(Txt("近 12 週", "Last 12 weeks"), 84),
    ;

    val label: String get() = labelText.toString()

}

object FocusStats {
    fun dayOf(ms: Long, zone: ZoneId): LocalDate = Instant.ofEpochMilli(ms).atZone(zone).toLocalDate()

    /** First day of [range] ending [today]; the 12-week view starts on a Monday so its grid lines up. */
    fun rangeStart(range: StatsRange, today: LocalDate): LocalDate = when (range) {
        StatsRange.QUARTER -> today.with(DayOfWeek.MONDAY).minusWeeks(11)
        else -> today.minusDays(range.days - 1L)
    }

    fun summarize(records: List<SessionRecord>, from: LocalDate, to: LocalDate, zone: ZoneId): StatsSummary {
        val inRange = records.filter { dayOf(it.startMs, zone) in from..to }
        val byDay = inRange.groupBy { dayOf(it.startMs, zone) }
        val n = ChronoUnit.DAYS.between(from, to).toInt() + 1
        val days = (0 until n.coerceAtLeast(0)).map { i ->
            val d = from.plusDays(i.toLong())
            val rs = byDay[d].orEmpty()
            DayTotal(d, rs.sumOf { it.minutes }, rs.size)
        }
        val byTag = inRange.groupBy { it.tag }
            .map { (tag, rs) ->
                val subs = rs.filter { it.sub != null }.groupBy { it.sub!! }
                    .map { (name, ss) -> SubTotal(name, ss.sumOf { it.minutes }, ss.size) }
                    .sortedWith(compareByDescending<SubTotal> { it.minutes }.thenBy { it.name })
                TagTotal(tag, rs.sumOf { it.minutes }, rs.size, subs)
            }
            .sortedWith(compareByDescending<TagTotal> { it.minutes }.thenBy { it.tag?.ordinal ?: Int.MAX_VALUE })
        return StatsSummary(
            days = days,
            totalMinutes = inRange.sumOf { it.minutes },
            sessions = inRange.size,
            completed = inRange.count { it.completed },
            activeDays = days.count { it.minutes > 0 },
            longestSession = inRange.maxOfOrNull { it.minutes } ?: 0,
            byTag = byTag,
        )
    }

    /** Heat level 0–4 for a day's minutes against the daily [goal]: none, some, half, goal, double. */
    fun heat(minutes: Int, goal: Int): Int = when {
        minutes <= 0 -> 0
        minutes * 2 < goal -> 1
        minutes < goal -> 2
        minutes < goal * 2 -> 3
        else -> 4
    }

    /** Minutes as "1 小時 25 分" / "40 分". */
    fun formatMinutes(m: Int): String = when {
        m >= 60 && m % 60 == 0 -> tr("${m / 60} 小時", "${m / 60} h")
        m >= 60 -> tr("${m / 60} 小時 ${m % 60} 分", "${m / 60} h ${m % 60} min")
        else -> tr("$m 分", "$m min")
    }
}
