package com.islandsurvival.app.domain

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.ZoneId

/**
 * Pass points rules (1.0.0, set on the admin site per pass). Several rules can be on at once and
 * they add up; each can be limited to dates, weekdays and hours. Without rules from the server,
 * the monthly pass uses [PassSeasons.DEFAULT_RULES] (focus every 5 minutes +3, up to 200 a day;
 * quests 15 each and 30 for all three; weekly goals 140).
 */
enum class PassRuleKind(val code: String) {
    /** Every [PassRule.minutes] minutes of focus in the day → [PassRule.points], up to [PassRule.cap] a day. */
    FOCUS_RATE("focus_rate"),
    /** One session of at least [PassRule.minutes] minutes → [PassRule.points] more. */
    SESSION_BONUS("session_bonus"),
    /** The day's first finished focus → [PassRule.points]. */
    FIRST_FOCUS("first_focus"),
    /** Opening the app, once a day → [PassRule.points]. */
    DAILY_OPEN("daily_open"),
    /** Each daily quest claimed → [PassRule.points]. */
    QUEST("quest"),
    /** All three daily quests → [PassRule.points]. */
    ALL_QUESTS("all_quests"),
    /** Each weekly goal claimed → [PassRule.points]. */
    WEEKLY_GOAL("weekly_goal"),
    /** +[PassRule.percent]% on the points earned while it applies (focus only, or everything with scope all). */
    BONUS_PERCENT("bonus_percent"),
    ;

    val focus: Boolean get() = this == FOCUS_RATE || this == SESSION_BONUS || this == FIRST_FOCUS

    companion object {
        fun from(code: String?): PassRuleKind? = entries.firstOrNull { it.code == code }
    }
}

data class PassRule(
    /** Stable id, part of the ledger keys (the built-in rules keep the keys older versions wrote). */
    val id: String,
    val kind: PassRuleKind,
    val minutes: Int = 0,
    val points: Int = 0,
    val percent: Int = 0,
    /** Most points this rule gives in a day (0: no limit). */
    val cap: Int = 0,
    val from: LocalDate? = null,
    val to: LocalDate? = null,
    /** Weekdays it applies on (empty: every day). */
    val days: Set<DayOfWeek> = emptySet(),
    /** Hours it applies in, [fromHour, toHour) local time; toHour may be past midnight (22 → 2). Null: all day. */
    val fromHour: Int? = null,
    val toHour: Int? = null,
    /** [BONUS_PERCENT]: true adds to quests, weekly goals and daily opens too, not only focus. */
    val allPoints: Boolean = false,
    /** A short text for players, set on the admin site (optional). */
    val label: String? = null,
) {
    fun onDay(day: LocalDate): Boolean =
        (from == null || !day.isBefore(from)) && (to == null || !day.isAfter(to)) && (days.isEmpty() || day.dayOfWeek in days)

    fun at(t: LocalDateTime): Boolean {
        if (!onDay(t.toLocalDate())) return false
        val f = fromHour ?: return true
        val e = toHour ?: return true
        val h = t.hour
        return if (f <= e) h in f until e else h >= f || h < e
    }

    /** Applies every hour of every day it's on: the whole day's focus counts (as before 1.0.0). */
    val wholeDay: Boolean get() = fromHour == null || toHour == null

    /** What players read about this rule. */
    fun describe(): String = label?.takeIf { it.isNotBlank() } ?: buildString {
        append(
            when (kind) {
                PassRuleKind.FOCUS_RATE -> tr("專注每 $minutes 分鐘 +$points 點", "Every $minutes min of focus +$points pts")
                PassRuleKind.SESSION_BONUS -> tr("單場專注滿 $minutes 分鐘再 +$points 點", "A $minutes-min session: +$points more")
                PassRuleKind.FIRST_FOCUS -> tr("每天第一場專注 +$points 點", "First focus of the day +$points pts")
                PassRuleKind.DAILY_OPEN -> tr("每天打開 App +$points 點", "Open the app each day +$points pts")
                PassRuleKind.QUEST -> tr("每日任務每個 +$points 點", "Each daily quest +$points pts")
                PassRuleKind.ALL_QUESTS -> tr("三個任務都完成再 +$points 點", "All three quests +$points more")
                PassRuleKind.WEEKLY_GOAL -> tr("週目標每個 +$points 點", "Each weekly goal +$points pts")
                PassRuleKind.BONUS_PERCENT -> if (allPoints) tr("所有點數 +$percent%", "All points +$percent%") else tr("專注點數 +$percent%", "Focus points +$percent%")
            },
        )
        if (cap > 0) append(tr("（每天最多 $cap 點）", " (up to $cap a day)"))
        val whenText = buildList {
            if (days.isNotEmpty() && days.size < 7) add(days.sorted().joinToString(tr("、", ", ")) { weekdayName(it) })
            if (!wholeDay) add(tr("$fromHour:00～$toHour:00", "$fromHour:00–$toHour:00"))
            if (from != null || to != null) add("${from?.let { "${it.monthValue}/${it.dayOfMonth}" } ?: ""}～${to?.let { "${it.monthValue}/${it.dayOfMonth}" } ?: ""}")
        }
        if (whenText.isNotEmpty()) append(tr("・", " · ") + whenText.joinToString(tr("・", " · ")))
    }

    private fun weekdayName(d: DayOfWeek) = tr(
        listOf("一", "二", "三", "四", "五", "六", "日")[d.value - 1].let { "週$it" },
        d.getDisplayName(java.time.format.TextStyle.SHORT, java.util.Locale.ENGLISH),
    )
}

/** One pass: the monthly one or a special one (一週年慶…) set on the admin site. */
data class PassSeason(
    /** The month ("2026-12") for the monthly pass; "sp-<slug>" for a special one. Part of the ledger keys. */
    val key: String,
    val special: Boolean,
    val titleZh: String,
    val titleEn: String,
    val startMs: Long,
    val endMs: Long,
    val tiers: Int = MonthlyPass.TIERS,
    val pointsPerTier: Int = MonthlyPass.POINTS_PER_TIER,
    /** Rewards per tier from the admin site; null: the built-in formula (monthly only). */
    val free: List<PassGift>? = null,
    val premium: List<PassGift>? = null,
    val hasPremium: Boolean = true,
    val rules: List<PassRule> = PassSeasons.DEFAULT_RULES,
    /** Optional text for players from the admin site. */
    val noteZh: String? = null,
) {
    val title: String get() = tr(titleZh, titleEn)
    val month: YearMonth? get() = if (special) null else runCatching { YearMonth.parse(key) }.getOrNull()

    fun tier(points: Int): Int = (points / pointsPerTier.coerceAtLeast(1)).coerceIn(0, tiers)
    fun pointsIntoTier(points: Int): Int = if (tier(points) >= tiers) 0 else points % pointsPerTier.coerceAtLeast(1)

    fun gift(tier: Int, deluxe: Boolean): PassGift {
        val list = if (deluxe) premium else free
        if (list != null) return list.getOrNull(tier - 1) ?: PassGift()
        val m = month?.takeIf { tier in 1..MonthlyPass.TIERS } ?: return PassGift()
        return if (deluxe) MonthlyPass.premium(tier, m) else MonthlyPass.free(tier, m)
    }

    fun open(nowMs: Long): Boolean = nowMs in startMs until endMs

    /** Days left, counting today. */
    fun daysLeft(nowMs: Long, zone: ZoneId = ZoneId.systemDefault()): Int {
        val today = Instant.ofEpochMilli(nowMs).atZone(zone).toLocalDate()
        val last = Instant.ofEpochMilli(endMs - 1).atZone(zone).toLocalDate()
        return (last.toEpochDay() - today.toEpochDay() + 1).toInt().coerceAtLeast(0)
    }

    /** The day's focus points cap from the rules (0 when some focus rule has no cap). */
    fun focusCap(day: LocalDate): Int {
        val r = rules.filter { it.kind == PassRuleKind.FOCUS_RATE && it.onDay(day) }
        return if (r.isEmpty() || r.any { it.cap <= 0 }) 0 else r.sumOf { it.cap }
    }
}

/** One award a rule gives: the points and the ledger key suffix after `pass-pt:<season>:`. */
data class PassAward(val ruleId: String, val points: Int, val source: String)

/** A finished focus for the points rules: when it started and the minutes it counted. */
data class PassFocus(val startAt: LocalDateTime, val minutes: Int)

object PassRulesEngine {
    /**
     * The points one finished session earns in [season]. [earlier]: the day's other finished
     * sessions; [minutesToday]: the day's credited focus minutes (this one included), used by
     * rules that cover the whole day; [given]: points a rule has already given today.
     */
    fun focus(
        season: PassSeason,
        session: PassFocus,
        sessionId: Long,
        earlier: List<PassFocus>,
        minutesToday: Int,
        /** The player's day the session counts for (the day [minutesToday] is for). */
        day: LocalDate = session.startAt.toLocalDate(),
        given: (ruleId: String) -> Int,
    ): List<PassAward> {
        val out = mutableListOf<PassAward>()
        fun capped(r: PassRule, want: Int): Int {
            val room = if (r.cap > 0) r.cap - given(r.id) else Int.MAX_VALUE
            return want.coerceAtMost(room).coerceAtLeast(0)
        }
        for (r in season.rules) {
            when (r.kind) {
                PassRuleKind.FOCUS_RATE -> {
                    if (r.minutes <= 0 || !r.onDay(day)) continue
                    val minutes = if (r.wholeDay) minutesToday
                    else (earlier + session).filter { r.at(it.startAt) }.sumOf { it.minutes }
                    var total = minutes.coerceAtLeast(0) / r.minutes * r.points
                    if (r.cap > 0) total = total.coerceAtMost(r.cap)
                    val add = total - given(r.id)
                    if (add > 0) out += PassAward(r.id, add, "${r.id}:$day:$sessionId")
                }
                PassRuleKind.SESSION_BONUS -> if (r.at(session.startAt) && session.minutes >= r.minutes.coerceAtLeast(1)) {
                    capped(r, r.points).takeIf { it > 0 }?.let { out += PassAward(r.id, it, "${r.id}:$day:$sessionId") }
                }
                PassRuleKind.FIRST_FOCUS -> if (r.at(session.startAt) && session.minutes > 0 && given(r.id) == 0) {
                    capped(r, r.points).takeIf { it > 0 }?.let { out += PassAward(r.id, it, "${r.id}:$day:first") }
                }
                else -> Unit
            }
        }
        val base = out.sumOf { it.points }
        return out + bonus(season, base, session.startAt, focus = true, suffix = "$sessionId", given = given, day = day)
    }

    /** [BONUS_PERCENT] rules on [base] points earned at [at]. */
    fun bonus(season: PassSeason, base: Int, at: LocalDateTime, focus: Boolean, suffix: String, given: (String) -> Int, day: LocalDate = at.toLocalDate()): List<PassAward> {
        if (base <= 0) return emptyList()
        return season.rules.filter { it.kind == PassRuleKind.BONUS_PERCENT && it.percent > 0 && (focus || it.allPoints) && it.at(at) }.mapNotNull { r ->
            var add = base * r.percent / 100
            if (r.cap > 0) add = add.coerceAtMost(r.cap - given(r.id))
            if (add > 0) PassAward(r.id, add, "${r.id}:$day:$suffix") else null
        }
    }

    /**
     * Points for a quest, all quests, a weekly goal or opening the app at [at]. [keyDay] goes into
     * the ledger key (the week's Monday for weekly goals), [what] names it.
     */
    fun event(season: PassSeason, kind: PassRuleKind, at: LocalDateTime, keyDay: LocalDate, what: String, given: (String) -> Int): List<PassAward> {
        val out = season.rules.filter { it.kind == kind && it.points > 0 && it.at(at) }.mapNotNull { r ->
            val add = if (r.cap > 0) r.points.coerceAtMost(r.cap - given(r.id)) else r.points
            if (add > 0) PassAward(r.id, add, "${r.id}:$keyDay:$what") else null
        }
        return out + bonus(season, out.sumOf { it.points }, at, focus = false, suffix = "${kind.code}-$what", given = given, day = keyDay)
    }
}

object PassSeasons {
    /** The monthly pass before the admin site sets anything; the ids keep the ledger keys older versions wrote. */
    val DEFAULT_RULES = listOf(
        PassRule("focus", PassRuleKind.FOCUS_RATE, minutes = MonthlyPass.FOCUS_STEP_MINUTES, points = MonthlyPass.FOCUS_STEP_POINTS, cap = MonthlyPass.FOCUS_DAILY_MAX),
        PassRule("quest", PassRuleKind.QUEST, points = MonthlyPass.QUEST_POINTS),
        PassRule("quest", PassRuleKind.ALL_QUESTS, points = MonthlyPass.ALL_QUESTS_POINTS),
        PassRule("week", PassRuleKind.WEEKLY_GOAL, points = WeeklyGoals.POINTS),
    )

    /** The special pass's 豪華版: one Play product for every special pass. */
    const val SPECIAL_PRODUCT = "pass_special"
    const val SPECIAL_PRICE_TWD = 150

    /** Bought 豪華版 for a special pass that already had it (two phones at once): diamonds instead. */
    const val SPECIAL_REFUND_DIAMONDS = 150

    /**
     * Days after any pass (monthly or special) ends that its reached tiers can still be claimed;
     * no more points are earned then, and after it nothing can be claimed.
     */
    const val CLAIM_GRACE_DAYS = 7
    const val GRACE_MS = CLAIM_GRACE_DAYS * 86_400_000L

    /** [season]'s rewards can still be claimed at [nowMs] (open, or ended less than 7 days ago). */
    fun claimable(season: PassSeason, nowMs: Long): Boolean = nowMs < season.endMs + GRACE_MS

    /** Days left to claim an ended pass (counting today). */
    fun graceDaysLeft(season: PassSeason, nowMs: Long): Int =
        ((season.endMs + GRACE_MS - nowMs + 86_399_999L) / 86_400_000L).toInt().coerceAtLeast(0)

    /** Last month's pass while its rewards can still be claimed (the first 7 days of a month). */
    fun lastMonthly(today: java.time.LocalDate, nowMs: Long, zone: ZoneId = ZoneId.systemDefault()): PassSeason? =
        monthly(YearMonth.from(today).minusMonths(1), zone).takeIf { nowMs >= it.endMs && claimable(it, nowMs) }

    /** What the server sent (pass_seasons_now), cached on the phone. */
    @Volatile var server: List<PassSeason> = emptyList()

    fun monthly(month: YearMonth, zone: ZoneId = ZoneId.systemDefault()): PassSeason =
        server.firstOrNull { !it.special && it.key == month.toString() } ?: PassSeason(
            key = month.toString(), special = false,
            titleZh = "${month.monthValue} 月通行證",
            titleEn = "${java.time.Month.of(month.monthValue).getDisplayName(java.time.format.TextStyle.FULL, java.util.Locale.ENGLISH)} pass",
            startMs = month.atDay(1).atStartOfDay(zone).toInstant().toEpochMilli(),
            endMs = month.plusMonths(1).atDay(1).atStartOfDay(zone).toInstant().toEpochMilli(),
        )

    /** Special passes open at [nowMs]. */
    fun specials(nowMs: Long): List<PassSeason> = server.filter { it.special && it.open(nowMs) }

    /** Special passes to show: open ones, and ended ones whose tiers can still be claimed. */
    fun shown(nowMs: Long): List<PassSeason> =
        server.filter { it.special && nowMs >= it.startMs && nowMs < it.endMs + GRACE_MS }

    /** Every pass a point earned at [atMs] counts for: this month's and the open special ones. */
    fun earning(atMs: Long, zone: ZoneId = ZoneId.systemDefault()): List<PassSeason> =
        listOf(monthly(YearMonth.from(Instant.ofEpochMilli(atMs).atZone(zone)), zone)) + specials(atMs)

    fun find(key: String, zone: ZoneId = ZoneId.systemDefault()): PassSeason? =
        server.firstOrNull { it.key == key } ?: runCatching { monthly(YearMonth.parse(key), zone) }.getOrNull()
}
