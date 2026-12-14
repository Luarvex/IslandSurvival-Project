package com.islandsurvival.app.domain

import java.time.LocalDate
import kotlin.random.Random

/** Tunable starting values. All of them are guesses to be adjusted through playtesting. */
object EconomyRules {
    const val START_COINS = 50
    /** Diamonds come only from the Monday mine (and purchases), not from levelling up. */
    const val START_DIAMONDS = 0
    // Focus XP/coins per minute: see DailyRules (diminishing past the daily goal).

    /** Max HP starts at 50 and grows by 2 per level (Lv100: 248); see [HpRules.max]. */
    const val HP_MAX_START = 50
    /** Max HP gained on reaching a level: 5 at Lv2, rising evenly to 20 at Lv100 (see [HpRules.gain]). */
    const val HP_GAIN_MIN = 5
    const val HP_GAIN_MAX = 20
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
 * - Using a sealed app is not punished by itself (the shield covers it). Only choosing
 *   「一定要使用」 on the shield fails the session, settled like giving up. Time spent in a
 *   sealed app still doesn't count as focus.
 * - Giving up costs less the closer the session was to done.
 */
/** HP 0 sends a wildfire over the whole territory: every intact tile burns. */
object Wildfire {
    fun burn(intact: List<Tile>, spared: List<Tile> = emptyList()): List<Tile> = intact.filter { it !in spared }
}

object HpRules {
    /** +1 HP per this many focused minutes, before the comeback bonus. */
    const val MINUTES_PER_HP = 5
    const val HEAL_BASE_MAX = 30
    const val VIOLATION_STEP = 10

    /** Max HP for a level: 50 at Lv1, +1 per level. */
    fun max(level: Int): Int = MAX_BY_LEVEL[level.coerceIn(1, Progression.MAX_LEVEL)]

    /** Max HP added on reaching [level] (≥ 2): 5 at Lv2 up to 20 at Lv100 (Lv10 +6, Lv50 +12). */
    fun gain(level: Int): Int {
        val span = EconomyRules.HP_GAIN_MAX - EconomyRules.HP_GAIN_MIN
        return EconomyRules.HP_GAIN_MIN + span * (level.coerceIn(2, Progression.MAX_LEVEL) - 2) / (Progression.MAX_LEVEL - 2)
    }

    /** Lv1 = 50, then each level adds [gain]: Lv10 = 97, Lv50 = 451, Lv100 = 1,239. */
    private val MAX_BY_LEVEL: IntArray = IntArray(Progression.MAX_LEVEL + 1).also { a ->
        a[0] = EconomyRules.HP_MAX_START
        a[1] = EconomyRules.HP_MAX_START
        for (l in 2..Progression.MAX_LEVEL) a[l] = a[l - 1] + gain(l)
    }

    fun smoking(hp: Int, max: Int): Boolean = hp * 100 < max * EconomyRules.HP_SMOKE_PERCENT
    fun onFire(hp: Int, max: Int): Boolean = hp * 100 < max * EconomyRules.HP_FIRE_PERCENT

    /** 1.0 at full HP up to 2.0 at zero: the lower the HP, the faster it recovers. */
    fun comebackMultiplier(hp: Int, max: Int = EconomyRules.HP_MAX_START): Double =
        1.0 + (max - hp).coerceIn(0, max) / max.toDouble()

    /**
     * +1 HP per 5 focused minutes, times the session-length bonus (longer sessions heal more
     * than linearly; capped at +30), times the comeback bonus when HP is low.
     */
    fun completionHeal(focusedMinutes: Int, hp: Int, max: Int = EconomyRules.HP_MAX_START): Int {
        val base = FocusRewards.boosted(focusedMinutes / MINUTES_PER_HP, focusedMinutes).coerceIn(0, HEAL_BASE_MAX)
        return Math.round(base * comebackMultiplier(hp, max)).toInt()
    }

    /** Cost of the [k]-th violation in one session (1-based). */
    fun violationCost(k: Int): Int = VIOLATION_STEP * k

    /** Total HP lost for [count] violations in one session: −10, −30, ... */
    fun violationPenalty(count: Int): Int = -(1..count).sumOf { violationCost(it) }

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
    /** The Monday of the last mine run ([mineMinutes] focused in it). */
    val mineDate: LocalDate? = null,
    val mineMinutes: Int = 0,
    /** Charges from 雙倍金幣券: the next completed sessions pay double coins. */
    val coinBoosts: Int = 0,
    /** Active buff items (time-limited or charge-based). */
    val buffs: Map<BuffType, BuffState> = emptyMap(),
    /** The old stalls' till (before progress bars), paid out once by GameRepository.cashOldTill. */
    val harvestCoins: Int = 0,
    /** Permanent extra max HP and hunger cap from the monthly pass. */
    val maxHpBonus: Int = 0,
    val hungerCapBonus: Int = 0,
) {
    /** Max HP: the level's ([HpRules.max]) plus the pass bonus. */
    fun maxHp(level: Int = Progression.levelFor(xp)): Int = HpRules.max(level) + maxHpBonus

    fun buff(type: BuffType, nowMs: Long): Boolean = Buffs.active(buffs, type, nowMs)

    fun subscribed(nowMs: Long): Boolean = Subscription.active(subscriptionUntilMs, nowMs)

    /** The shop is half price ([ShopSale]). */
    fun onSale(nowMs: Long): Boolean = buff(BuffType.SHOP_SALE, nowMs)

    fun mineMinutesOn(day: LocalDate): Int = if (mineDate == day) mineMinutes else 0

    /** This Monday's one mine run has been used (started). */
    fun mineTried(day: LocalDate): Boolean = mineDate == day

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
    val diamonds: Int = 0,
    /** The new level, when this session levelled up. */
    val levelUp: Int? = null,
    val hungerHpLoss: Int = 0,
    /** A fire charm saved the island from the wildfire (the caller removes one from the bag). */
    val charmUsed: Boolean = false,
    val mineLayers: Int = 0,
    val phase: DayPhase = DayPhase.DAY,
    /** HP fell to 0 in this settlement ([GameOverRules]): a level and its XP were lost. */
    val gameOver: GameOver? = null,
    /** 1.0.0: the 封印加成 / 讀書室 bonus was given (counted for achievements). */
    val sealApplied: Boolean = false,
    val roomApplied: Boolean = false,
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
        zone: java.time.ZoneId = java.time.ZoneId.systemDefault(),
        /** Light buildings on the island (the night bonus). */
        lights: Int = 0,
        /** 友誼加成 (0.80.20) from the player's closest friendship. */
        bond: BondBuff = BondBuff(),
        /** A 星期一礦坑 run (0.80.21): diamonds for the minutes focused. */
        mine: Boolean = false,
        /** 繁榮等級 bonuses (0.84.0) from the island's buildings and land ([Prosperity]). */
        prosperity: ProsperityBonus = ProsperityBonus(),
        /** 限時活動 (0.85.2) the admins have on now ([LiveOps.boost]). */
        live: LiveBoost = LiveBoost(),
        /** 封印加成 (1.0.0) for the apps sealed when the session started ([SealBonus]). */
        seal: SealBoost = SealBoost(),
        /** 讀書室加成 (1.0.0): others in the study room focused for at least half of the session. */
        studyRoom: Boolean = false,
        /** 防禦值 (1.0.0): the island's unburnt owned land ([Defense]). */
        defenseLand: Int = 0,
    ): SettlementResult {
        require(session.status.isTerminal) { "Session ${session.id} is not finished" }
        val R = EconomyRules
        var p = player.rolledTo(today)
        val notes = mutableListOf<String>()
        val subscribed = p.subscribed(nowMs)
        val levelBefore = Progression.levelFor(p.xp)
        val maxHp = p.maxHp(levelBefore)
        val phase = DayPhase.at(session.wallStartMs, zone)
        // 1.0.0 防禦值: the island's unburnt land softens every HP loss.
        val defense = Defense.percent(defenseLand)
        val completed = session.status == FocusStatus.COMPLETED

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
        val beforeSession = HungerRules.advance(p.hunger, session.wallStartMs, levelBefore, p.restUntilMs, subscribed, p.hungerCapBonus, defense)
        var hungerState = beforeSession.state
        if (hungerState.updatedAtMs < sessionEnd) hungerState = hungerState.copy(updatedAtMs = sessionEnd)
        val fed = session.status == FocusStatus.COMPLETED || session.status == FocusStatus.UNVERIFIED
        val hungerBeforeFeed = hungerState.hunger
        if (fed) {
            val feedMinutes = if (phase == DayPhase.DAY) effectiveMinutes * 3 / 2 else effectiveMinutes
            hungerState = HungerRules.feed(hungerState, feedMinutes, levelBefore)
        }
        val afterSession = HungerRules.advance(hungerState, nowMs, levelBefore, p.restUntilMs, subscribed, p.hungerCapBonus, defense)
        p = p.copy(hunger = afterSession.state)
        val hungerHpLoss = beforeSession.hpLoss + afterSession.hpLoss
        if (hungerHpLoss > 0) notes += tr("太久沒專注，土地貧瘠了：HP −$hungerHpLoss" + (if (defense > 0) "（防禦值讓扣血慢了 $defense%）" else ""), "No focus for too long, the land went barren: HP −$hungerHpLoss" + (if (defense > 0) " (defense slowed it by $defense%)" else ""))
        if (fed && hungerBeforeFeed > hungerState.hunger) notes += tr("專注補充了土地養分：土地養分 +${hungerBeforeFeed - hungerState.hunger}", "Focus fed the soil: soil nutrients +${hungerBeforeFeed - hungerState.hunger}")

        var xp = 0
        var coins = 0
        var hp = -hungerHpLoss
        var penalized = emptyList<Violation>()
        val repaired = mutableListOf<Tile>()

        var goalAdded = 0
        var goalReachedNow = false

        /** Focus rewards with diminishing returns, and progress toward today's goal. */
        fun focusTime(minutes: Int) {
            val before = p.focusMinutesToday
            val goal = p.dailyGoalMinutes
            val r = DailyRules.focusReward(before, minutes, goal)
            // Completed sessions earn the length bonus: the longer the session, the more per minute.
            // ... and the island's level scales both (LevelScale).
            xp += LevelScale.xp(if (completed) FocusRewards.boosted(r.xp, minutes) else r.xp, levelBefore)
            coins += LevelScale.coins(if (completed) FocusRewards.boosted(r.coins, minutes) else r.coins, levelBefore)
            if (r.farOver) {
                notes += tr("今天專注很久了，獎勵變少，明天再來！", "Lots of focus today already: rewards are smaller now. Come back tomorrow!")
            } else if (r.overGoal) {
                notes += tr("超過今日目標的時間，金幣會變少", "Time past today’s goal earns fewer coins")
            }
            goalAdded = minutes
            p = p.copy(focusMinutesToday = before + minutes)
            // The streak now follows daily quests (see GameRepository.updateStreak).
            if (before < goal && before + minutes >= goal) {
                goalReachedNow = true
                notes += tr("達成今日目標 $goal 分鐘！回島上打開今日寶箱", "Today’s $goal-minute goal reached! Open today’s chest on the island")
            }
        }

        when (session.status) {
            FocusStatus.COMPLETED -> {
                focusTime(effectiveMinutes)
                if (p.lastDailyBonusDate != today) {
                    val bonus = LevelScale.hp(R.HP_DAILY_FIRST_COMPLETION + if (subscribed) Subscription.EXTRA_DAILY_HP else 0, levelBefore)
                    hp += bonus
                    p = p.copy(lastDailyBonusDate = today)
                    notes += tr("今日首次完成：HP +$bonus（HP 上限 $maxHp）", "First session today: HP +$bonus (max HP $maxHp)")
                }
                var heal = LevelScale.hp(HpRules.completionHeal(effectiveMinutes, p.hp, maxHp), levelBefore)
                if (phase == DayPhase.LATE_NIGHT && heal > 0) {
                    heal = heal * 3 / 2
                    notes += "${phase.effect}"
                }
                if (heal > 0 && p.buff(BuffType.VITALITY_DEW, nowMs)) {
                    heal *= 2
                    p = p.copy(buffs = Buffs.consume(p.buffs, BuffType.VITALITY_DEW))
                    notes += tr("回春露生效：HP 回復更多", "Vitality dew: more HP back")
                }
                if (heal > 0 && prosperity.healPercent > 0) heal = heal * (100 + prosperity.healPercent) / 100
                hp += heal
                if (effectiveMinutes >= 45) notes += tr("長時間專注，獎勵更多", "Long session, bigger rewards")
                val boost = HpRules.comebackMultiplier(p.hp, maxHp)
                if (heal > 0 && boost >= 1.3) {
                    notes += tr("HP 偏低，專注回復有加成", "Low HP: focus restores more")
                }
                if (trustworthy && violations.any { it.confidence == Confidence.HIGH }) {
                    notes += tr("用了封印 App 的時間不算進專注，但不扣 HP", "Time spent in sealed apps doesn’t count as focus, but costs no HP")
                }
                damagedTiles.firstOrNull()?.let {
                    repaired += it
                    notes += tr("專注的力量修復了一塊焦黑土地", "The power of focus repaired a patch of burnt land")
                }
            }

            FocusStatus.UNVERIFIED -> {
                focusTime(effectiveMinutes)
                notes += tr("專注中手機重開機，只發基本獎勵，不影響 HP", "The phone restarted during focus: basic rewards only, HP unaffected")
            }

            FocusStatus.ABANDONED -> {
                xp = LevelScale.xp(effectiveMinutes, levelBefore)
                val remaining = FocusRewards.remainingMinutes(activeMs, session.targetMs)
                val sealedApp = FocusRules.sealedAppLabel(session)
                val grit = p.buff(BuffType.GRIT_BADGE, nowMs)
                val guard = sealedApp != null && p.buff(BuffType.GUARD_SHIELD, nowMs)
                val soften = grit || guard
                val hpCost = LevelScale.hp(FocusRewards.abandonHp(remaining), levelBefore).let { if (soften) it / 2 else it }.let { Defense.reduce(it, defense) }
                val coinCost = LevelScale.coins(FocusRewards.abandonCoins(remaining), levelBefore).let { if (soften) it / 2 else it }.coerceAtMost(p.coins)
                hp -= hpCost
                coins -= coinCost
                notes += if (sealedApp != null) {
                    tr("選擇使用「$sealedApp」，這場專注失敗（還剩 $remaining 分鐘）：HP −$hpCost、金幣 −$coinCost", "You chose to use “$sealedApp”, so this session failed ($remaining min left): HP −$hpCost, coins −$coinCost")
                } else {
                    tr("主動放棄（還剩 $remaining 分鐘）：HP −$hpCost、金幣 −$coinCost，已專注的時間只給部分 XP。剩下的時間越多扣越多", "Gave up ($remaining min left): HP −$hpCost, coins −$coinCost; the time focused gives only part of its XP. The more time left, the more it costs")
                }
                if (defense > 0) notes += tr("防禦值減傷 $defense%", "Defense took $defense% off the HP lost")
                if (guard) notes += tr("守護盾生效：失敗扣分減少", "Guard shield: the failure cost less") else if (grit) notes += tr("堅毅徽章生效：放棄扣分減少", "Grit badge: giving up cost less")
            }

            FocusStatus.EMERGENCY -> {
                p = p.copy(emergencyCountToday = p.emergencyCountToday + 1)
                notes += tr("緊急退出：不扣 HP，也不發獎勵（今日剩 ${p.emergencyLeft(today).coerceAtLeast(0)} 次）", "Emergency exit: no HP lost and no rewards (${p.emergencyLeft(today).coerceAtLeast(0)} left today)")
            }

            FocusStatus.RUNNING, FocusStatus.PAUSED -> error("unreachable")
        }

        // Time of day and buff items.
        if (fed && (xp > 0 || coins > 0)) {
            when (phase) {
                DayPhase.DAWN -> { xp = xp * 6 / 5; notes += phase.effect }
                DayPhase.AFTERNOON -> { coins = coins * 11 / 10; notes += phase.effect }
                DayPhase.NIGHT -> {
                    val bonus = DayPhase.lightBonusPercent(lights)
                    if (bonus > 0) {
                        coins = coins * (100 + bonus) / 100
                        notes += tr("燈火通明：島上的燈飾讓金幣變多", "Lights on: the island’s lights brought more coins")
                    }
                }
                else -> Unit
            }
            if (p.buff(BuffType.XP_BOOK, nowMs)) {
                xp *= 2
                p = p.copy(buffs = Buffs.consume(p.buffs, BuffType.XP_BOOK))
                notes += tr("經驗之書生效：XP 翻倍", "Book of XP: double XP")
            }
            if (p.buff(BuffType.FOCUS_TEA, nowMs)) {
                xp = xp * 3 / 2
                p = p.copy(buffs = Buffs.consume(p.buffs, BuffType.FOCUS_TEA))
                notes += tr("專注之茶生效：XP 提升", "Focus tea: more XP")
            }
            if (!mine && p.buff(BuffType.COIN_MAGNET, nowMs)) {
                coins = coins * 3 / 2
                notes += tr("金幣磁鐵生效：金幣提升", "Coin magnet: more coins")
            }
            if (p.buff(BuffType.WELCOME_BACK, nowMs)) {
                if (!mine) coins = coins * (100 + ComebackRules.BUFF_PERCENT) / 100
                xp = xp * (100 + ComebackRules.BUFF_PERCENT) / 100
                notes += tr("歡迎回來：經驗與金幣 +${ComebackRules.BUFF_PERCENT}%", "Welcome back: XP and coins +${ComebackRules.BUFF_PERCENT}%")
            }
            if (!bond.none && ((bond.coinPercent > 0 && !mine) || bond.xpPercent > 0)) {
                if (!mine) coins = coins * (100 + bond.coinPercent) / 100
                xp = xp * (100 + bond.xpPercent) / 100
                notes += tr("友誼加成：", "Friendship bonus: ") + listOfNotNull(
                    tr("金幣 +${bond.coinPercent}%", "coins +${bond.coinPercent}%").takeIf { bond.coinPercent > 0 && !mine },
                    tr("經驗 +${bond.xpPercent}%", "XP +${bond.xpPercent}%").takeIf { bond.xpPercent > 0 },
                ).joinToString(tr("、", ", "))
            }
        }
        var sealApplied = false
        var roomApplied = false
        // 封印加成 (1.0.0): a finished session with apps sealed, checked to have kept away from them.
        if (completed && !seal.none && (xp > 0 || coins > 0)) {
            when {
                !windowReliable -> notes += tr("沒辦法確認有沒有用封印的 App，這場沒有封印加成", "Couldn’t check the sealed apps, so no seal bonus this time")
                violations.any { it.confidence == Confidence.HIGH } -> notes += tr("用了封印的 App，這場沒有封印加成", "A sealed app was used, so no seal bonus this time")
                else -> {
                    sealApplied = true
                    if (!mine) coins = coins * (100 + seal.percent) / 100
                    xp = xp * (100 + seal.percent) / 100
                    notes += seal.label + tr("：經驗與金幣提升", ": more XP and coins")
                }
            }
        }
        if (completed && studyRoom && xp > 0) {
            roomApplied = true
            xp = xp * (100 + StudyRooms.XP_PERCENT) / 100
            notes += tr("讀書室一起專注：經驗 +${StudyRooms.XP_PERCENT}%", "Focused together in the study room: XP +${StudyRooms.XP_PERCENT}%")
        }
        if (fed && subscribed && (xp > 0 || coins > 0)) {
            xp += xp * Subscription.FOCUS_BONUS_PERCENT / 100
            coins += coins * Subscription.FOCUS_BONUS_PERCENT / 100
            notes += tr("會員加成：XP 與金幣提升", "Member bonus: more XP and coins")
        }
        // 繁榮等級 (0.84.0): what the island is built up to adds to every session that fed it.
        if (fed && !prosperity.none) {
            val coinPct = if (mine) 0 else prosperity.coinPercent
            if (coinPct > 0 && coins > 0) coins = coins * (100 + coinPct) / 100
            if (prosperity.xpPercent > 0 && xp > 0) xp = xp * (100 + prosperity.xpPercent) / 100
            val shown = prosperity.copy(coinPercent = coinPct, healPercent = if (completed) prosperity.healPercent else 0)
            if (!shown.none) notes += tr("島嶼繁榮加成：", "Island prosperity: ") + Prosperity.describe(shown)
        }
        // 限時活動 (0.85.2): the admins' event on now adds its share too.
        if (fed && !live.none && (xp > 0 || coins > 0)) {
            val coinPct = if (mine) 0 else live.coinPercent
            if (coinPct > 0 && coins > 0) coins = coins * (100 + coinPct) / 100
            if (live.xpPercent > 0 && xp > 0) xp = xp * (100 + live.xpPercent) / 100
            if (coinPct > 0 || live.xpPercent > 0) {
                notes += tr("限時活動「${live.titles.joinToString("、")}」：", "Event “${live.titles.joinToString(", ")}”: ") + listOfNotNull(
                    tr("金幣 +$coinPct%", "coins +$coinPct%").takeIf { coinPct > 0 },
                    tr("經驗 +${live.xpPercent}%", "XP +${live.xpPercent}%").takeIf { live.xpPercent > 0 },
                ).joinToString(tr("、", ", "))
            }
        }
        // 星期一礦坑 (0.80.23): a mine run pays HP, diamonds and XP — no coins.
        if (mine && coins > 0) coins = 0
        if (session.status == FocusStatus.COMPLETED && coins > 0 && p.coinBoosts > 0) {
            coins *= 2
            p = p.copy(coinBoosts = p.coinBoosts - 1)
            notes += tr("雙倍金幣券生效：金幣翻倍", "Double coin coupon: double coins")
        }

        // 星期一礦坑: a stopwatch run pays diamonds for the minutes focused, faster at higher levels (none when it failed).
        var mineDiamonds = 0
        var mineLayers = 0
        if (mine) {
            val day = java.time.Instant.ofEpochMilli(session.wallStartMs).atZone(zone).toLocalDate()
            // Stopped, paused (it ends the run) or the emergency exit: the diamonds dug so far.
            // Given up or a sealed app opened: none.
            val paid = fed || session.status == FocusStatus.EMERGENCY
            val minutes = if (paid) effectiveMinutes.coerceAtMost(MineRules.MAX_MINUTES) else 0
            // 島主月卡: members dig twice the diamonds.
            var found = MineRules.diamonds(minutes, levelBefore) * (if (subscribed) 2 else 1)
            if (found > 0 && p.buff(BuffType.MINER_LAMP, nowMs)) {
                found = found * 3 / 2
                p = p.copy(buffs = Buffs.consume(p.buffs, BuffType.MINER_LAMP))
                notes += tr("礦工頭燈生效：挖到更多鑽石", "Miner’s lamp: more diamonds dug up")
            }
            p = p.copy(mineDate = day, mineMinutes = minutes, diamonds = p.diamonds + found)
            mineDiamonds = found
            mineLayers = MineRules.diamonds(minutes, levelBefore)
            notes += when {
                !paid -> tr("礦坑挑戰失敗：這次沒有挖到鑽石，下星期一再來", "The mine run failed: no diamonds this time. Try again next Monday")
                found > 0 -> tr("礦坑挑戰：連續專注 $minutes 分鐘，挖到鑽石 +$found", "Mine run: $minutes minutes focused, diamonds +$found")
                else -> tr("礦坑挑戰：專注 $minutes 分鐘，還沒挖到鑽石。下次專注久一點", "Mine run: $minutes minutes, not deep enough for a diamond yet. Stay longer next time")
            }
        }

        if (!monitoringAvailable) {
            notes += tr("這場沒有監測封印 App，不會扣 HP", "Sealed apps weren’t watched this session, so no HP is lost")
        } else if (session.clockChanged && violations.isNotEmpty()) {
            notes += tr("專注期間系統時間被更改，違規紀錄僅供參考，不扣 HP", "The system clock changed during focus: slips are for reference only, no HP lost")
        }

        // HP + wildfire: at 0 HP the fire sweeps over the whole territory.
        var newHp = (p.hp + hp).coerceIn(0, maxHp)
        var disaster = false
        var scorched = emptyList<Tile>()
        var charmUsed = false
        if (newHp == 0 && p.hp > 0 && hasFireCharm) {
            newHp = 1
            charmUsed = true
            notes += tr("防火護符擋下了大火", "The fire charm stopped the fire")
        }
        if (newHp == 0) {
            scorched = Wildfire.burn(intactTiles, spared = repaired)
            if (scorched.isNotEmpty()) {
                disaster = true
                p = p.copy(lastDisasterAtMs = nowMs)
                notes += tr("HP 歸零，大火燒過整座島！${scorched.size} 塊土地燒焦了（建築都還在，可以修復）", "HP hit 0 and a fire swept the island! ${scorched.size} tiles burnt (buildings are all still there and can be repaired)")
            } else {
                notes += tr("HP 歸零，島上的土地都已經燒焦。完成專注回復 HP、修復土地", "HP hit 0 and the land is all burnt already. Focus to restore HP and repair the land")
            }
        }
        val hpDelta = newHp - p.hp
        // Game Over: the level drops by one and its XP starts over (after this session's XP).
        val gameOver = if (GameOverRules.happens(p.hp, newHp)) GameOverRules.penalty(p.xp + xp) else null
        gameOver?.let { notes += GameOverRules.note(it.second) }
        p = p.copy(xp = gameOver?.first ?: (p.xp + xp), coins = (p.coins + coins).coerceAtLeast(0), hp = newHp, buffs = Buffs.prune(p.buffs, nowMs))

        val levelAfter = Progression.levelFor(p.xp)
        if (levelAfter > levelBefore) {
            notes += tr("升到 Lv $levelAfter！土地更不容易貧瘠了", "Reached Lv $levelAfter! The land holds its nutrients longer") +
                if (levelAfter < Progression.MAX_LEVEL) tr("，看看商店解鎖了什麼", "; see what’s new in the shop") else tr("，已達最高等級", "; that’s the top level")
        }

        val ledger = buildList {
            if (mineDiamonds != 0) add(LedgerDelta("DIAMONDS", mineDiamonds, "MINE"))
            if (xp != 0) add(LedgerDelta("XP", xp, session.status.name))
            if (coins != 0) add(LedgerDelta("COINS", coins, session.status.name))
            if (hpDelta != 0) add(LedgerDelta("HP", hpDelta, session.status.name))
            gameOver?.let { if (it.second.xpLost > 0) add(LedgerDelta("XP_LOST", -it.second.xpLost, "GAME_OVER")) }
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
            diamonds = mineDiamonds,
            levelUp = levelAfter.takeIf { it > levelBefore },
            hungerHpLoss = hungerHpLoss,
            charmUsed = charmUsed,
            mineLayers = mineLayers,
            phase = phase,
            gameOver = gameOver?.second,
            sealApplied = sealApplied,
            roomApplied = roomApplied,
        )
    }
}
