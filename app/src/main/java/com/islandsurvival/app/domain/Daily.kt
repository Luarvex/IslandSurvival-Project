package com.islandsurvival.app.domain

import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.random.Random

/**
 * Daily pacing: a daily focus goal, diminishing returns past it, a forgiving streak,
 * a daily chest and three daily quests. Goal: a reason to come back every day,
 * without making one long binge day worth more than several normal days.
 */
object DailyRules {
    val GOAL_OPTIONS = listOf(30, 45, 60, 90, 120)
    const val DEFAULT_GOAL = 60

    // Per focused minute, by how far into today's focus it falls.
    const val COINS_IN_GOAL = 3 // [0, goal)
    const val COINS_OVER_GOAL = 1 // [goal, 2 × goal)
    const val COINS_FAR_OVER = 0 // ≥ 2 × goal
    const val XP_PER_MIN = 2
    const val XP_FAR_OVER = 1 // ≥ 2 × goal

    const val CHEST_COINS = 40

    data class FocusReward(val xp: Int, val coins: Int, val overGoal: Boolean, val farOver: Boolean)

    /** Reward for [minutes] focused when [before] minutes were already focused today. */
    fun focusReward(before: Int, minutes: Int, goal: Int): FocusReward {
        if (minutes <= 0) return FocusReward(0, 0, false, false)
        val end = before + minutes
        fun overlap(lo: Int, hi: Int) = (minOf(end, hi) - maxOf(before, lo)).coerceAtLeast(0)
        val inGoal = overlap(0, goal)
        val over = overlap(goal, goal * 2)
        val far = overlap(goal * 2, Int.MAX_VALUE)
        return FocusReward(
            xp = (inGoal + over) * XP_PER_MIN + far * XP_FAR_OVER,
            coins = inGoal * COINS_IN_GOAL + over * COINS_OVER_GOAL + far * COINS_FAR_OVER,
            overGoal = over > 0,
            farOver = far > 0,
        )
    }
}

/**
 * Streak of days on which at least one daily quest was done (0.18.0; before that, the daily
 * focus goal). A vacation ticket marks today as "on vacation": it doesn't count, but it doesn't
 * break the streak either. Rest tickets are kept here too; they stop hunger for a day.
 */
data class Streak(
    val count: Int = 0,
    val best: Int = 0,
    val restTickets: Int = StreakRules.START_TICKETS,
    /** Last day that counted (or was a vacation day). */
    val lastDate: LocalDate? = null,
)

object StreakRules {
    const val START_TICKETS = 0
    /** Rest tickets can be stockpiled up to this many. */
    const val MAX_TICKETS = 3
    const val TICKET_EVERY = 7

    /** Special buildings that can only be earned through streaks, in the order they come. */
    val MILESTONE_TYPES: List<BuildingType> = listOf(BuildingType.CAMPFIRE, BuildingType.LIGHTHOUSE, BuildingType.WINDMILL)

    /** One round of the streak: 營火 on day 3, 燈塔 on day 7, 風車 on day 14 of it. */
    const val MILESTONE_ROUND_DAYS = 14
    private val ROUND: Map<Int, BuildingType> = mapOf(3 to BuildingType.CAMPFIRE, 7 to BuildingType.LIGHTHOUSE, 14 to BuildingType.WINDMILL)

    /**
     * The building reaching a [day]-day streak earns, or null. The round repeats (0.85.11):
     * 3 營火, 7 燈塔, 14 風車, 17 營火, 21 燈塔, 28 風車, 31 營火 … Each day pays once per island ("milestone:<day>").
     */
    fun milestone(day: Int): BuildingType? =
        if (day <= 0) null else ROUND[(day - 1) % MILESTONE_ROUND_DAYS + 1]

    /** The day of the round [type] comes on (3, 7 or 14), or null if it isn't a streak building. */
    fun firstDay(type: BuildingType): Int? = ROUND.entries.firstOrNull { it.value == type }?.key

    data class Rollover(val streak: Streak, val ticketsUsed: Int, val broken: Boolean)

    /**
     * Settles the days between the last counted day and [today] (today itself is still open).
     * A missed day restarts the streak (rest tickets now pause hunger instead).
     * Idempotent: running it twice on the same day changes nothing.
     */
    fun rollover(s: Streak, today: LocalDate): Rollover {
        val last = s.lastDate ?: return Rollover(s, 0, false)
        val missed = ChronoUnit.DAYS.between(last, today) - 1
        if (missed <= 0) return Rollover(s, 0, false)
        return Rollover(s.copy(count = 0, lastDate = null), 0, s.count > 0)
    }

    fun addTickets(s: Streak, n: Int): Streak = s.copy(restTickets = (s.restTickets + n).coerceIn(0, MAX_TICKETS))

    /** Today counts: one of today's daily quests is done. Once per day. */
    fun countDay(s: Streak, today: LocalDate): Streak {
        if (s.lastDate == today) return s
        val count = s.count + 1
        val tickets = if (count % TICKET_EVERY == 0) minOf(MAX_TICKETS, s.restTickets + 1) else s.restTickets
        return s.copy(count = count, best = maxOf(s.best, count), restTickets = tickets, lastDate = today)
    }

    /** Today has been settled for the streak: counted, or taken as a vacation day. */
    fun reachedToday(s: Streak, today: LocalDate) = s.lastDate == today

    /**
     * Uses a vacation ticket for [today]: today won't count, and the streak carries over to
     * tomorrow as if today had been kept. Not possible once today has already counted.
     */
    fun takeVacation(s: Streak, today: LocalDate, onVacation: Boolean): Pair<ItemCheck, Streak> = when {
        onVacation -> ItemCheck.ALREADY_ON_VACATION to s
        s.lastDate == today -> ItemCheck.ALREADY_COUNTED to s
        s.count <= 0 -> ItemCheck.NO_STREAK to s
        else -> ItemCheck.OK to s.copy(lastDate = today)
    }

    fun vacationKey(day: LocalDate) = "vacation:$day"

    fun nextMilestone(count: Int): Pair<Int, BuildingType>? =
        ((count + 1)..(count + MILESTONE_ROUND_DAYS)).firstNotNullOfOrNull { d -> milestone(d)?.let { d to it } }
}

/** Decorations from the daily chest. Probabilities are shown to the player. */
object DriftLoot {
    val TABLE: List<Pair<BuildingType, Int>> = listOf(
        BuildingType.SHELL to 25,
        BuildingType.STARFISH to 25,
        BuildingType.CRAB to 20,
        BuildingType.BOTTLE to 15,
        BuildingType.FLAG to 10,
        BuildingType.SANDCASTLE to 5,
    )
    private val total = TABLE.sumOf { it.second }

    fun percent(type: BuildingType): Int = (TABLE.firstOrNull { it.first == type }?.second ?: 0) * 100 / total

    fun roll(random: Random): BuildingType {
        var r = random.nextInt(total)
        for ((type, w) in TABLE) {
            if (r < w) return type
            r -= w
        }
        return TABLE.first().first
    }
}

enum class QuestType(private val titleText: Txt, val target: Int, val reward: Int) {
    SESSION_25(Txt("完成一場 25 分鐘以上的專注", "Finish a focus session of 25 minutes or more"), 1, 20),
    SESSION_45(Txt("完成一場 45 分鐘以上的專注", "Finish a focus session of 45 minutes or more"), 1, 30),
    TWO_SESSIONS(Txt("完成 2 場專注", "Finish 2 focus sessions"), 2, 20),
    TOTAL_45(Txt("今天累積專注 45 分鐘", "Focus 45 minutes in total today"), 45, 20),
    NO_PAUSE(Txt("完成一場不暫停、15 分鐘以上的專注", "Finish a session of 15+ minutes without pausing"), 1, 20),
    MORNING(Txt("中午 12 點前完成一場專注", "Finish a focus session before noon"), 1, 20),
    NOT_BLOCKED(Txt("完成一場沒被封印畫面擋下的專注", "Finish a session without hitting the seal screen"), 1, 20),
    BUILD(Txt("在島上放一個新東西", "Place something new on the island"), 1, 15),
    ;

    val title: String get() = titleText.toString()

}

/** What happened today, enough to evaluate quests. */
data class SessionDigest(
    val completed: Boolean,
    val targetMinutes: Int,
    val pauseCount: Int,
    val startHour: Int,
    val blockedCount: Int,
)

data class DayDigest(val sessions: List<SessionDigest>, val focusMinutes: Int, val placed: Int)

data class QuestProgress(val type: QuestType, val current: Int) {
    val done: Boolean get() = current >= type.target
    val shown: Int get() = minOf(current, type.target)
}

object DailyQuests {
    const val PER_DAY = 3
    const val ALL_DONE_BONUS = 40

    /** Same three quests for everyone on a given date; never two of the same flavour. */
    fun forDate(date: LocalDate): List<QuestType> {
        val pool = QuestType.entries.shuffled(Random(date.toEpochDay() * 7919 + 17))
        val picked = mutableListOf<QuestType>()
        for (q in pool) {
            if (picked.size == PER_DAY) break
            val clash = (q == QuestType.SESSION_45 && QuestType.SESSION_25 in picked) ||
                (q == QuestType.SESSION_25 && QuestType.SESSION_45 in picked)
            if (!clash) picked += q
        }
        return picked
    }

    fun progress(type: QuestType, day: DayDigest): QuestProgress {
        val done = day.sessions.filter { it.completed }
        val value = when (type) {
            QuestType.SESSION_25 -> done.count { it.targetMinutes >= 25 }
            QuestType.SESSION_45 -> done.count { it.targetMinutes >= 45 }
            QuestType.TWO_SESSIONS -> done.size
            QuestType.TOTAL_45 -> day.focusMinutes
            QuestType.NO_PAUSE -> done.count { it.pauseCount == 0 && it.targetMinutes >= 15 }
            QuestType.MORNING -> done.count { it.startHour < 12 }
            QuestType.NOT_BLOCKED -> done.count { it.blockedCount == 0 }
            QuestType.BUILD -> day.placed
        }
        return QuestProgress(type, value)
    }
}
