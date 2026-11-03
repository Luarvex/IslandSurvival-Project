package com.islandrebirth.app.domain

import java.time.LocalDate
import kotlin.random.Random

/** Tunable starting values. All of them are guesses to be adjusted through playtesting. */
object EconomyRules {
    const val START_COINS = 100
    const val XP_PER_MIN = 2
    const val COINS_PER_MIN = 3
    const val DAILY_FIRST_COMPLETION_COINS = 30
    const val DAILY_FOCUS_COIN_CAP = 600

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
) {
    fun emergencyLeft(today: LocalDate): Int =
        EconomyRules.EMERGENCY_PER_DAY - if (emergencyDate == today) emergencyCountToday else 0

    /** Resets per-day counters when the local date changed. */
    fun rolledTo(today: LocalDate): PlayerState = copy(
        focusCoinsDate = today,
        focusCoinsToday = if (focusCoinsDate == today) focusCoinsToday else 0,
        emergencyDate = today,
        emergencyCountToday = if (emergencyDate == today) emergencyCountToday else 0,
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

        fun focusCoins(minutes: Int) {
            val raw = minutes * R.COINS_PER_MIN
            val left = (R.DAILY_FOCUS_COIN_CAP - p.focusCoinsToday).coerceAtLeast(0)
            val granted = minOf(raw, left)
            if (granted < raw) notes += "已達每日專注金幣上限（${R.DAILY_FOCUS_COIN_CAP}），XP 仍照常計算"
            coins += granted
            p = p.copy(focusCoinsToday = p.focusCoinsToday + granted)
        }

        when (session.status) {
            FocusStatus.COMPLETED -> {
                xp = effectiveMinutes * R.XP_PER_MIN
                focusCoins(effectiveMinutes)
                if (p.lastDailyBonusDate != today) {
                    coins += R.DAILY_FIRST_COMPLETION_COINS
                    hp += R.HP_DAILY_FIRST_COMPLETION
                    p = p.copy(lastDailyBonusDate = today)
                    notes += "今日首次完成：+${R.DAILY_FIRST_COMPLETION_COINS} 金幣、HP +${R.HP_DAILY_FIRST_COMPLETION}（HP 上限 ${R.HP_MAX}）"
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
                xp = effectiveMinutes * R.XP_PER_MIN
                focusCoins(effectiveMinutes)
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
        )
    }
}
