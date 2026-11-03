package com.islandrebirth.app.domain

import java.time.LocalDate
import kotlin.random.Random

/** Tunable starting values. All of them are guesses to be adjusted through playtesting. */
object EconomyRules {
    const val START_COINS = 100
    // Focus XP/coins per minute: see DailyRules (diminishing past the daily goal).

    const val HP_MAX = 100
    const val HP_DAILY_FIRST_COMPLETION = 20
    const val HP_COMPLETE_SHORT = 5 // 15..44 min
    const val HP_COMPLETE_LONG = 10 // 45+ min
    const val HP_VIOLATION = -15
    const val MAX_PENALIZED_VIOLATIONS = 2
    const val HP_ABANDON = -10

    const val EMERGENCY_PER_DAY = 2

    const val HP_SMOKE_BELOW = 60
    const val HP_FIRE_BELOW = 20
    const val HP_AFTER_DISASTER = 50
    const val DISASTER_COOLDOWN_MS = 72 * 3_600_000L
    const val NEWBIE_PROTECTION_MS = 3 * 24 * 3_600_000L
}

data class PlayerState(
    val xp: Int,
    val hp: Int,
    val coins: Int,
    val createdAtMs: Long,
    val lastDailyBonusDate: LocalDate? = null,
    val focusCoinsDate: LocalDate? = null,
    val focusCoinsToday: Int = 0,
    val emergencyDate: LocalDate? = null,
    val emergencyCountToday: Int = 0,
    val lastDisasterAtMs: Long? = null,
    val dailyGoalMinutes: Int = DailyRules.DEFAULT_GOAL,
    /** Completed focus minutes on [focusCoinsDate]. */
    val focusMinutesToday: Int = 0,
    val streak: Streak = Streak(),
    /** Spent to claim land next to the territory; earned from daily quests. */
    val flags: Int = Territory.START_FLAGS,
) {
    fun emergencyLeft(today: LocalDate): Int =
        EconomyRules.EMERGENCY_PER_DAY - if (emergencyDate == today) emergencyCountToday else 0

    fun goalReached(): Boolean = focusMinutesToday >= dailyGoalMinutes

    /** Resets per-day counters and settles the streak when the local date changed. Idempotent. */
    fun rolledTo(today: LocalDate): PlayerState = copy(
        focusCoinsDate = today,
        focusCoinsToday = if (focusCoinsDate == today) focusCoinsToday else 0,
        focusMinutesToday = if (focusCoinsDate == today) focusMinutesToday else 0,
        emergencyDate = today,
        emergencyCountToday = if (emergencyDate == today) emergencyCountToday else 0,
        streak = StreakRules.rollover(streak, today).streak,
    )

    companion object {
        fun new(nowMs: Long) = PlayerState(
            xp = 0,
            hp = EconomyRules.HP_MAX,
            coins = EconomyRules.START_COINS,
            createdAtMs = nowMs,
        )
    }
}

data class LedgerDelta(val currency: String, val delta: Int, val reason: String)

data class SettlementResult(
    val status: FocusStatus,
    val effectiveMinutes: Int,
    val xp: Int,
    val coins: Int,
    val hpDelta: Int,
    val penalized: List<Violation>,
    val scorched: List<Tile>,
    val repaired: List<Tile>,
    val disaster: Boolean,
    val notes: List<String>,
    val newPlayer: PlayerState,
    val ledger: List<LedgerDelta>,
    /** Minutes this session added to today's goal. */
    val goalMinutesAdded: Int = 0,
    val goalReachedNow: Boolean = false,
    /** Streak milestone building earned by this session, if any. */
    val milestone: Pair<Int, BuildingType>? = null,
)

object Settlement {

    fun compute(
        session: FocusSession,
        violations: List<Violation>,
        monitoringAvailable: Boolean,
        player: PlayerState,
        today: LocalDate,
        nowMs: Long,
        damagedTiles: List<Tile>,
        intactTiles: List<Tile>,
        random: Random,
    ): SettlementResult {
        require(session.status.isTerminal) { "Session ${session.id} is not finished" }
        val R = EconomyRules
        var p = player.rolledTo(today)
        val notes = mutableListOf<String>()

        // The usage window is in wall time: unusable if the clock was changed mid-session.
        val windowReliable = monitoringAvailable && !session.clockChanged
        // HP penalties additionally require an uninterrupted (no reboot) session.
        val trustworthy = windowReliable && !session.crossedReboot
        val activeMs = session.activeMsAtEnd ?: 0
        val violationMs = if (windowReliable) {
            violations.filter { it.confidence == Confidence.HIGH }.sumOf { it.durationMs }.coerceAtMost(activeMs)
        } else {
            0L
        }
        val effectiveMinutes = ((activeMs - violationMs).coerceAtLeast(0) / 60_000L).toInt()

        var xp = 0
        var coins = 0
        var hp = 0
        var penalized = emptyList<Violation>()
        val repaired = mutableListOf<Tile>()

        var goalAdded = 0
        var goalReachedNow = false
        var milestone: Pair<Int, BuildingType>? = null

        /** Focus rewards with diminishing returns, and progress toward today's goal. */
        fun focusTime(minutes: Int) {
            val before = p.focusMinutesToday
            val goal = p.dailyGoalMinutes
            val r = DailyRules.focusReward(before, minutes, goal)
            xp += r.xp
            coins += r.coins
            if (r.farOver) {
                notes += "今天已專注超過目標兩倍：不再給金幣、XP 減半。好好休息，明天再來收成！"
            } else if (r.overGoal) {
                notes += "超過今日目標的時間，金幣改為每分鐘 ${DailyRules.COINS_OVER_GOAL}"
            }
            goalAdded = minutes
            p = p.copy(focusMinutesToday = before + minutes)
            if (before + minutes >= goal && !StreakRules.reachedToday(p.streak, today)) {
                goalReachedNow = true
                val streak = StreakRules.onGoalReached(p.streak, today)
                p = p.copy(streak = streak)
                notes += "達成今日目標 $goal 分鐘！連續 ${streak.count} 天。回島上打開今日寶箱"
                StreakRules.MILESTONES[streak.count]?.let { milestone = streak.count to it }
            }
        }

        when (session.status) {
            FocusStatus.COMPLETED -> {
                focusTime(effectiveMinutes)
                if (p.lastDailyBonusDate != today) {
                    hp += R.HP_DAILY_FIRST_COMPLETION
                    p = p.copy(lastDailyBonusDate = today)
                    notes += "今日首次完成：HP +${R.HP_DAILY_FIRST_COMPLETION}（HP 上限 ${R.HP_MAX}）"
                }
                hp += when {
                    session.targetMinutes >= 45 -> R.HP_COMPLETE_LONG
                    session.targetMinutes >= 15 -> R.HP_COMPLETE_SHORT
                    else -> 0
                }
                if (trustworthy) {
                    penalized = violations.filter { it.confidence == Confidence.HIGH }
                        .take(R.MAX_PENALIZED_VIOLATIONS)
                    hp += penalized.size * R.HP_VIOLATION
                }
                damagedTiles.firstOrNull()?.let {
                    repaired += it
                    notes += "專注的力量修復了一塊焦黑土地"
                }
            }

            FocusStatus.UNVERIFIED -> {
                focusTime(effectiveMinutes)
                notes += "專注期間裝置重開機，時間無法完整驗證：只發基本獎勵，不影響 HP"
            }

            FocusStatus.ABANDONED -> {
                xp = effectiveMinutes
                hp += R.HP_ABANDON
                notes += "主動放棄：已專注的時間給一半 XP，不給金幣，HP ${R.HP_ABANDON}"
            }

            FocusStatus.EMERGENCY -> {
                p = p.copy(emergencyCountToday = p.emergencyCountToday + 1)
                notes += "緊急退出：不扣 HP，也不發獎勵（今日剩 ${p.emergencyLeft(today).coerceAtLeast(0)} 次）"
            }

            FocusStatus.RUNNING, FocusStatus.PAUSED -> error("unreachable")
        }

        if (!monitoringAvailable) {
            notes += "未開啟「使用情況存取」或未設定黑名單，本次沒有監測，不會扣 HP"
        } else if (session.clockChanged && violations.isNotEmpty()) {
            notes += "專注期間系統時間被更改，違規紀錄僅供參考，不扣 HP"
        }
        val unpenalizedHigh = violations.count { it.confidence == Confidence.HIGH } - penalized.size
        if (session.status == FocusStatus.COMPLETED && trustworthy && unpenalizedHigh > 0) {
            notes += "同一場最多計 ${R.MAX_PENALIZED_VIOLATIONS} 次違規扣血"
        }

        // HP + disaster
        var newHp = (p.hp + hp).coerceIn(0, R.HP_MAX)
        var disaster = false
        var scorched = emptyList<Tile>()
        if (newHp <= 0) {
            val newbie = nowMs - p.createdAtMs < R.NEWBIE_PROTECTION_MS
            val cooling = p.lastDisasterAtMs?.let { nowMs - it < R.DISASTER_COOLDOWN_MS } ?: false
            when {
                newbie -> {
                    newHp = 1
                    notes += "新手保護期：HP 保留 1，不會發生災害"
                }
                cooling -> {
                    newHp = 1
                    notes += "災害冷卻中：HP 保留 1"
                }
                else -> {
                    disaster = true
                    val candidates = intactTiles.filter { it !in repaired }
                    scorched = candidates.shuffled(random).take(1 + random.nextInt(3))
                    newHp = R.HP_AFTER_DISASTER
                    p = p.copy(lastDisasterAtMs = nowMs)
                    notes += "HP 歸零，島上發生火災！${scorched.size} 塊地變焦黑（建築都還在，可以修復）"
                }
            }
        }
        val hpDelta = newHp - p.hp
        p = p.copy(xp = p.xp + xp, coins = p.coins + coins, hp = newHp)

        val ledger = buildList {
            if (xp != 0) add(LedgerDelta("XP", xp, session.status.name))
            if (coins != 0) add(LedgerDelta("COINS", coins, session.status.name))
            if (hpDelta != 0) add(LedgerDelta("HP", hpDelta, session.status.name))
        }

        return SettlementResult(
            status = session.status,
            effectiveMinutes = effectiveMinutes,
            xp = xp,
            coins = coins,
            hpDelta = hpDelta,
            penalized = penalized,
            scorched = scorched,
            repaired = repaired,
            disaster = disaster,
            notes = notes,
            newPlayer = p,
            ledger = ledger,
            goalMinutesAdded = goalAdded,
            goalReachedNow = goalReachedNow,
            milestone = milestone,
        )
    }
}
