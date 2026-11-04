package com.islandrebirth.app.domain

import java.time.LocalDate
import kotlin.random.Random

/** Tunable starting values. All of them are guesses to be adjusted through playtesting. */
object EconomyRules {
    /** New islands start with no coins: the first focus session pays for the first building. */
    const val START_COINS = 0
    /** Diamonds come only from the Monday mine (and purchases), not from levelling up. */
    const val START_DIAMONDS = 0
    // Focus XP/coins per minute: see DailyRules (diminishing past the daily goal).

    /** Max HP starts at 50 and grows by 1 per level (Lv100: 149); see [HpRules.max]. */
    const val HP_MAX_START = 50
    const val HP_MAX_PER_LEVEL = 1
    /** New islands start at full HP (the Lv1 max). */
    const val HP_START = 50
    const val HP_DAILY_FIRST_COMPLETION = 20
    const val MAX_PENALIZED_VIOLATIONS = 2
    // Healing, violation and abandon amounts: see HpRules.

    const val EMERGENCY_PER_DAY = 2

    /** The hut smokes below 40% of max HP, the island catches fire below 20%. */
    const val HP_SMOKE_PERCENT = 40
    const val HP_FIRE_PERCENT = 20
    // HP 0 means a wildfire: every intact tile of the territory burns, and HP stays at 0
    // until focus brings it back. No newbie protection or cooldown.
}

/**
 * HP curves instead of flat amounts:
 * - Healing grows with focused minutes and is boosted when HP is low (a comeback bonus).
 * - Violations escalate within a session: the k-th one costs 10·k.
 * - Giving up costs less the closer the session was to done.
 */
/** HP 0 sends a wildfire over the whole territory: every intact tile burns. */
object Wildfire {
    fun burn(intact: List<Tile>, spared: List<Tile> = emptyList()): List<Tile> = intact.filter { it !in spared }
}

object HpRules {
    /** +1 HP per this many focused minutes, before the comeback bonus. */
    const val MINUTES_PER_HP = 5
    const val HEAL_BASE_MAX = 12
    const val VIOLATION_STEP = 10
    const val ABANDON_MIN = 5
    const val ABANDON_MAX = 15

    /** Max HP for a level: 50 at Lv1, +1 per level. */
    fun max(level: Int): Int =
        EconomyRules.HP_MAX_START + EconomyRules.HP_MAX_PER_LEVEL * (level.coerceIn(1, Progression.MAX_LEVEL) - 1)

    fun smoking(hp: Int, max: Int): Boolean = hp * 100 < max * EconomyRules.HP_SMOKE_PERCENT
    fun onFire(hp: Int, max: Int): Boolean = hp * 100 < max * EconomyRules.HP_FIRE_PERCENT

    /** 1.0 at full HP up to 2.0 at zero: the lower the HP, the faster it recovers. */
    fun comebackMultiplier(hp: Int, max: Int = EconomyRules.HP_MAX_START): Double =
        1.0 + (max - hp).coerceIn(0, max) / max.toDouble()

    fun completionHeal(focusedMinutes: Int, hp: Int, max: Int = EconomyRules.HP_MAX_START): Int {
        val base = (focusedMinutes / MINUTES_PER_HP).coerceIn(0, HEAL_BASE_MAX)
        return Math.round(base * comebackMultiplier(hp, max)).toInt()
    }

    /** Cost of the [k]-th violation in one session (1-based). */
    fun violationCost(k: Int): Int = VIOLATION_STEP * k

    /** Total HP lost for [count] violations in one session: −10, −30, ... */
    fun violationPenalty(count: Int): Int = -(1..count).sumOf { violationCost(it) }

    /** −15 when giving up right away, down to −5 just before the end. */
    fun abandonPenalty(activeMs: Long, targetMs: Long): Int {
        val done = if (targetMs <= 0) 0.0 else (activeMs.toDouble() / targetMs).coerceIn(0.0, 1.0)
        return -Math.round(ABANDON_MAX - (ABANDON_MAX - ABANDON_MIN) * done).toInt()
    }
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
    /** Premium currency: dug up in the Monday mine (or bought). */
    val diamonds: Int = 0,
    val hunger: HungerState = HungerState(),
    /** Membership (月卡) end time; 0 = never subscribed. */
    val subscriptionUntilMs: Long = 0,
    /** A rest ticket pauses hunger until this time (the end of the day it was used). */
    val restUntilMs: Long = 0,
    /** Minutes dug in the mine on [mineDate] (a Monday). */
    val mineDate: LocalDate? = null,
    val mineMinutes: Int = 0,
    /** Charges from 雙倍金幣券: the next completed sessions pay double coins. */
    val coinBoosts: Int = 0,
) {
    fun subscribed(nowMs: Long): Boolean = Subscription.active(subscriptionUntilMs, nowMs)

    fun mineMinutesOn(day: LocalDate): Int = if (mineDate == day) mineMinutes else 0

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
            hp = EconomyRules.HP_START,
            coins = EconomyRules.START_COINS,
            createdAtMs = nowMs,
            diamonds = EconomyRules.START_DIAMONDS,
            hunger = HungerState(updatedAtMs = nowMs),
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
    val diamonds: Int = 0,
    /** The new level, when this session levelled up. */
    val levelUp: Int? = null,
    val hungerHpLoss: Int = 0,
    /** A fire charm saved the island from the wildfire (the caller removes one from the bag). */
    val charmUsed: Boolean = false,
    val mineLayers: Int = 0,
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
        hasFireCharm: Boolean = false,
    ): SettlementResult {
        require(session.status.isTerminal) { "Session ${session.id} is not finished" }
        val R = EconomyRules
        var p = player.rolledTo(today)
        val notes = mutableListOf<String>()
        val subscribed = p.subscribed(nowMs)
        val levelBefore = Progression.levelFor(p.xp)
        val maxHp = HpRules.max(levelBefore)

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

        // Hunger: it rises until the session starts, pauses while focusing, the session feeds
        // the island (completed or unverified), then it rises again from the session's end.
        val sessionEnd = (session.endWallMs ?: nowMs).coerceIn(session.wallStartMs, maxOf(session.wallStartMs, nowMs))
        val beforeSession = HungerRules.advance(p.hunger, session.wallStartMs, levelBefore, p.restUntilMs, subscribed)
        var hungerState = beforeSession.state
        if (hungerState.updatedAtMs < sessionEnd) hungerState = hungerState.copy(updatedAtMs = sessionEnd)
        val fed = session.status == FocusStatus.COMPLETED || session.status == FocusStatus.UNVERIFIED
        val hungerBeforeFeed = hungerState.hunger
        if (fed) hungerState = HungerRules.feed(hungerState, effectiveMinutes)
        val afterSession = HungerRules.advance(hungerState, nowMs, levelBefore, p.restUntilMs, subscribed)
        p = p.copy(hunger = afterSession.state)
        val hungerHpLoss = beforeSession.hpLoss + afterSession.hpLoss
        if (hungerHpLoss > 0) notes += "太久沒專注，島嶼餓壞了：HP −$hungerHpLoss"
        if (fed && hungerBeforeFeed > hungerState.hunger) notes += "專注餵飽了島嶼：飢餓 −${hungerBeforeFeed - hungerState.hunger}"

        var xp = 0
        var coins = 0
        var hp = -hungerHpLoss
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
                    val bonus = R.HP_DAILY_FIRST_COMPLETION + if (subscribed) Subscription.EXTRA_DAILY_HP else 0
                    hp += bonus
                    p = p.copy(lastDailyBonusDate = today)
                    notes += "今日首次完成：HP +$bonus（HP 上限 $maxHp）"
                }
                val heal = HpRules.completionHeal(effectiveMinutes, p.hp, maxHp)
                hp += heal
                val boost = HpRules.comebackMultiplier(p.hp, maxHp)
                if (heal > 0 && boost >= 1.3) {
                    notes += "HP 偏低，專注回復加成 ×${Math.round(boost * 10) / 10.0}"
                }
                if (trustworthy) {
                    penalized = violations.filter { it.confidence == Confidence.HIGH }
                        .take(R.MAX_PENALIZED_VIOLATIONS)
                    hp += HpRules.violationPenalty(penalized.size)
                    if (penalized.size >= 2) notes += "同一場違規越多扣越重：第 2 次扣 ${HpRules.violationCost(2)}"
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
                val cost = HpRules.abandonPenalty(activeMs, session.targetMs)
                hp += cost
                notes += "主動放棄：已專注的時間給一半 XP，不給金幣，HP $cost（越接近完成扣越少）"
            }

            FocusStatus.EMERGENCY -> {
                p = p.copy(emergencyCountToday = p.emergencyCountToday + 1)
                notes += "緊急退出：不扣 HP，也不發獎勵（今日剩 ${p.emergencyLeft(today).coerceAtLeast(0)} 次）"
            }

            FocusStatus.RUNNING, FocusStatus.PAUSED -> error("unreachable")
        }

        if (fed && subscribed && (xp > 0 || coins > 0)) {
            xp += xp * Subscription.FOCUS_BONUS_PERCENT / 100
            coins += coins * Subscription.FOCUS_BONUS_PERCENT / 100
            notes += "會員加成：XP 與金幣 +${Subscription.FOCUS_BONUS_PERCENT}%"
        }
        if (session.status == FocusStatus.COMPLETED && coins > 0 && p.coinBoosts > 0) {
            coins *= 2
            p = p.copy(coinBoosts = p.coinBoosts - 1)
            notes += "雙倍金幣券：金幣 ×2（剩 ${p.coinBoosts} 張）"
        }

        // Monday mine: focus digs layers that pay coins and the only free diamonds.
        var mineDiamonds = 0
        var mineLayers = 0
        if (fed && MineRules.isOpen(today) && effectiveMinutes > 0) {
            val dig = MineRules.dig(p.mineMinutesOn(today), effectiveMinutes, subscribed)
            p = p.copy(mineDate = today, mineMinutes = dig.minutesToday, diamonds = p.diamonds + dig.diamonds)
            coins += dig.coins
            mineDiamonds = dig.diamonds
            mineLayers = dig.newLayers
            if (dig.newLayers > 0) {
                notes += "星期一礦坑挖到第 ${MineRules.layers(dig.minutesToday)} 層：鑽石 +${dig.diamonds}、金幣 +${dig.coins}"
            }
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

        // HP + wildfire: at 0 HP the fire sweeps over the whole territory.
        var newHp = (p.hp + hp).coerceIn(0, maxHp)
        var disaster = false
        var scorched = emptyList<Tile>()
        var charmUsed = false
        if (newHp == 0 && p.hp > 0 && hasFireCharm) {
            newHp = 1
            charmUsed = true
            notes += "防火護符擋下了大火：HP 留 1"
        }
        if (newHp == 0) {
            scorched = Wildfire.burn(intactTiles, spared = repaired)
            if (scorched.isNotEmpty()) {
                disaster = true
                p = p.copy(lastDisasterAtMs = nowMs)
                notes += "HP 歸零，大火燒過整座島！${scorched.size} 塊土地燒焦了（建築都還在，可以修復）"
            } else {
                notes += "HP 歸零，島上的土地都已經燒焦。完成專注回復 HP、修復土地"
            }
        }
        val hpDelta = newHp - p.hp
        p = p.copy(xp = p.xp + xp, coins = p.coins + coins, hp = newHp)

        val levelAfter = Progression.levelFor(p.xp)
        if (levelAfter > levelBefore) {
            notes += "升到 Lv $levelAfter！飢餓上限提高到 ${HungerRules.max(levelAfter)}" +
                if (levelAfter < Progression.MAX_LEVEL) "，看看商店解鎖了什麼" else "，已達最高等級"
        }

        val ledger = buildList {
            if (mineDiamonds != 0) add(LedgerDelta("DIAMONDS", mineDiamonds, "MINE"))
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
            diamonds = mineDiamonds,
            levelUp = levelAfter.takeIf { it > levelBefore },
            hungerHpLoss = hungerHpLoss,
            charmUsed = charmUsed,
            mineLayers = mineLayers,
        )
    }
}
