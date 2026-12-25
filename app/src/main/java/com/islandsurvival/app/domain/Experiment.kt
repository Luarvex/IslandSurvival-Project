package com.islandsurvival.app.domain

import com.islandsurvival.app.BuildConfig
import org.json.JSONArray
import org.json.JSONObject

/**
 * The research build (branch exp-version, never merged into main). Three groups see the same
 * timer, sealed apps and records; only what surrounds them differs:
 * A plain timer, B the game with "finish and get N coins", C the game with "N coins are already
 * yours; give up and they're taken back". B and C pay exactly the same.
 */
object Exp {
    /** Off in the unit tests written for the normal app (build.gradle.kts sets the property). */
    @Volatile
    var on: Boolean = BuildConfig.EXPERIMENT && System.getProperty("islandsurvival.exp") != "off"

    /** What the screen shows now, kept in step by the view model (settling needs it too). */
    @Volatile
    var ui: ExpUi = ExpUi.A

    /** Only the study's own functions; everything else is the normal app's. */
    fun mayCall(path: String): Boolean = path.startsWith("/rest/v1/rpc/exp_")

    /**
     * The researchers' own code: pick any group, leave, pick another, as often as wanted. It works
     * only on the phone (no server, no upload), so none of it can end up in the study's data.
     */
    const val FREE_CODE = "010090"

    // Everyone has their own clock: it starts when they send the first questionnaire (experiment.sql has the same numbers).
    /** The plain timer for everybody. */
    const val BASELINE_MS = 7 * 24 * 3_600_000L
    /** 504 hours, a week of plain timer and two in the group: then the last questionnaire comes. */
    const val STUDY_DAYS = 21
    const val STUDY_MS = STUDY_DAYS * 24 * 3_600_000L
    /** The notification for the last questionnaire: once a day at the same time until it's answered, this many days. */
    const val REMIND_DAYS = 7

    /** When the next notification for a questionnaire due at [dueMs] comes; null after the last one. */
    fun remindAt(dueMs: Long, nowMs: Long): Long? {
        val day = 24 * 3_600_000L
        val n = if (nowMs < dueMs) 0 else (nowMs - dueMs) / day + 1
        return if (n < REMIND_DAYS) dueMs + n * day else null
    }

    const val COINS_PER_MINUTE = 2
    const val XP_PER_MINUTE = 2

    /** The coins a session of [minutes] is worth: the number promised is exactly the number paid. */
    fun coins(minutes: Int): Int = minutes * COINS_PER_MINUTE
}

/** The three screens. In their first week everybody gets [A]. */
enum class ExpUi { A, B, C;
    val game: Boolean get() = this != A
}

/** WAITING: joined, the first questionnaire not sent yet. */
enum class ExpPhase { NOT_JOINED, WAITING, BASELINE, TREATMENT, ENDED, WITHDRAWN }

/** This phone in the study, as the server last said (exp_state). */
data class ExpState(
    val joined: Boolean = false,
    val no: Int = 0,
    val test: Boolean = false,
    val withdrawn: Boolean = false,
    /** Null until the groups start: the phone isn't told before that. */
    val group: ExpUi? = null,
    /** When this participant sent the first questionnaire: the study starts then. */
    val startMs: Long? = null,
    /** Trying a group out with [Exp.FREE_CODE]. */
    val free: Boolean = false,
    /** The questionnaires the server has. */
    val preDone: Boolean = false,
    val postDone: Boolean = false,
    /** The thank-you gift code for the normal app; only told once the last questionnaire has arrived (or to a test code). */
    val gift: String? = null,
) {
    val endMs: Long? get() = startMs?.plus(Exp.STUDY_MS)

    fun phase(nowMs: Long): ExpPhase = when {
        !joined -> ExpPhase.NOT_JOINED
        withdrawn -> ExpPhase.WITHDRAWN
        test -> ExpPhase.TREATMENT
        startMs == null -> ExpPhase.WAITING
        nowMs >= startMs + Exp.STUDY_MS -> ExpPhase.ENDED
        nowMs >= startMs + Exp.BASELINE_MS -> ExpPhase.TREATMENT
        else -> ExpPhase.BASELINE
    }

    /** The plain timer unless the groups have started and this phone has heard which one it is. */
    fun ui(nowMs: Long): ExpUi = if (phase(nowMs) == ExpPhase.TREATMENT) group ?: ExpUi.A else ExpUi.A

    companion object {
        fun parse(json: String?): ExpState {
            val o = runCatching { JSONObject(json ?: "") }.getOrNull() ?: return ExpState()
            fun ms(k: String) = if (o.isNull(k)) null else o.optLong(k).takeIf { it > 0 }
            return ExpState(
                joined = o.optBoolean("joined"), no = o.optInt("no"), test = o.optBoolean("test"), withdrawn = o.optBoolean("withdrawn"),
                group = if (o.isNull("group")) null else ExpUi.entries.firstOrNull { it.name == o.optString("group") },
                startMs = ms("start_ms"),
                free = o.optBoolean("free"), preDone = o.optBoolean("pre_done"), postDone = o.optBoolean("post_done"),
                gift = if (o.isNull("gift")) null else o.optString("gift").ifBlank { null },
            )
        }

        fun free(group: ExpUi): String = """{"joined":true,"test":true,"free":true,"group":"${group.name}"}"""
    }
}

/** One finished session as the study keeps it: counts only, never which apps. */
data class ExpRecord(
    val startMs: Long, val endMs: Long?, val targetMin: Int, val activeSec: Int, val status: String,
    val sealed: Int, val blocked: Int, val used: Int, val forced: Boolean, val pauses: Int,
    val rating: Int?, val ui: ExpUi, val version: String,
    /** Whether usage access and the seal guard were on for the whole session: without them "0 blocked" says nothing. Null = not known. */
    val usageOk: Boolean? = null, val guardOk: Boolean? = null,
) {
    fun json(): JSONObject = JSONObject()
        .put("s", startMs).put("e", endMs ?: JSONObject.NULL).put("target", targetMin).put("active", activeSec).put("status", status)
        .put("sealed", sealed).put("blocked", blocked).put("used", used).put("forced", forced).put("pauses", pauses)
        .put("rating", rating ?: JSONObject.NULL).put("ui", ui.name).put("v", version)
        .put("usage", usageOk ?: JSONObject.NULL).put("guard", guardOk ?: JSONObject.NULL)

    companion object {
        fun parse(o: JSONObject) = ExpRecord(
            o.getLong("s"), if (o.isNull("e")) null else o.getLong("e"), o.getInt("target"), o.getInt("active"), o.getString("status"),
            o.optInt("sealed"), o.optInt("blocked"), o.optInt("used"), o.optBoolean("forced"), o.optInt("pauses"),
            if (o.isNull("rating")) null else o.getInt("rating"), ExpUi.valueOf(o.getString("ui")), o.optString("v"),
            if (o.isNull("usage")) null else o.getBoolean("usage"), if (o.isNull("guard")) null else o.getBoolean("guard"),
        )

        fun list(json: String?): List<ExpRecord> = runCatching {
            val a = JSONArray(json ?: "[]")
            (0 until a.length()).map { parse(a.getJSONObject(it)) }
        }.getOrDefault(emptyList())

        fun encode(list: List<ExpRecord>): String = JSONArray().apply { list.forEach { put(it.json()) } }.toString()
    }
}

/** The words that differ between B and C (and nothing else does). */
object ExpText {
    fun before(ui: ExpUi, minutes: Int): String? = when (ui) {
        ExpUi.A -> null
        ExpUi.B -> tr("完成這場專注，可以得到 ${Exp.coins(minutes)} 金幣", "Finish this session to get ${Exp.coins(minutes)} coins")
        ExpUi.C -> tr("先給你 ${Exp.coins(minutes)} 金幣，中途放棄就收回", "Here are ${Exp.coins(minutes)} coins up front; give up and they’re taken back")
    }

    fun running(ui: ExpUi, minutes: Int): String? = when (ui) {
        ExpUi.A -> null
        ExpUi.B -> tr("完成後可以得到 ${Exp.coins(minutes)} 金幣", "${Exp.coins(minutes)} coins when you finish")
        ExpUi.C -> tr("你已經拿到 ${Exp.coins(minutes)} 金幣，放棄就收回", "You already have ${Exp.coins(minutes)} coins; giving up loses them")
    }

    fun giveUp(ui: ExpUi, minutes: Int): String? = when (ui) {
        ExpUi.A -> null
        ExpUi.B -> tr("現在放棄，就得不到 ${Exp.coins(minutes)} 金幣。", "Give up now and you won’t get the ${Exp.coins(minutes)} coins.")
        ExpUi.C -> tr("現在放棄，已經給你的 ${Exp.coins(minutes)} 金幣會收回。", "Give up now and the ${Exp.coins(minutes)} coins you have are taken back.")
    }

    fun result(ui: ExpUi, minutes: Int, finished: Boolean): String? = when (ui) {
        ExpUi.A -> null
        ExpUi.B -> if (finished) tr("你得到了 ${Exp.coins(minutes)} 金幣", "You got ${Exp.coins(minutes)} coins") else tr("這場沒有得到金幣", "No coins this time")
        ExpUi.C -> if (finished) tr("${Exp.coins(minutes)} 金幣是你的了", "The ${Exp.coins(minutes)} coins are yours to keep") else tr("${Exp.coins(minutes)} 金幣已收回", "The ${Exp.coins(minutes)} coins were taken back")
    }
}

/**
 * Settling in the research build: no HP, hunger, buffs, streaks or bonuses, so B and C differ in
 * wording only. A finished session pays exactly [Exp.coins] of its target; anything else pays nothing.
 */
object ExpSettlement {
    fun compute(session: FocusSession, violations: List<Violation>, monitoringAvailable: Boolean, player: PlayerState, today: java.time.LocalDate, nowMs: Long, ui: ExpUi): SettlementResult {
        require(session.status.isTerminal) { "Session ${session.id} is not finished" }
        val activeMs = session.activeMsAtEnd ?: 0
        val usedMs = if (monitoringAvailable && !session.clockChanged) {
            violations.filter { it.confidence == Confidence.HIGH }.sumOf { it.durationMs }.coerceAtMost(activeMs)
        } else 0L
        val minutes = ((activeMs - usedMs).coerceAtLeast(0) / 60_000L).toInt()
        val finished = session.status == FocusStatus.COMPLETED || session.status == FocusStatus.UNVERIFIED
        val pays = finished && ui.game
        val coins = if (pays) Exp.coins(session.targetMinutes) else 0
        val xp = if (pays) session.targetMinutes * Exp.XP_PER_MINUTE else 0
        val levelBefore = Progression.levelFor(player.xp)
        var p = player.rolledTo(today)
        val goalBefore = p.focusMinutesToday
        val added = if (finished) minutes else 0
        p = p.copy(
            xp = p.xp + xp, coins = p.coins + coins, focusMinutesToday = goalBefore + added,
            hunger = HungerState(updatedAtMs = nowMs),
            emergencyCountToday = p.emergencyCountToday + if (session.status == FocusStatus.EMERGENCY) 1 else 0,
        )
        val levelAfter = Progression.levelFor(p.xp)
        return SettlementResult(
            status = session.status, effectiveMinutes = minutes, xp = xp, coins = coins, hpDelta = 0,
            penalized = emptyList(), scorched = emptyList(), repaired = emptyList(), disaster = false, notes = emptyList(),
            newPlayer = p,
            ledger = buildList {
                if (xp != 0) add(LedgerDelta("XP", xp, session.status.name))
                if (coins != 0) add(LedgerDelta("COINS", coins, session.status.name))
            },
            goalMinutesAdded = added,
            goalReachedNow = goalBefore < p.dailyGoalMinutes && p.focusMinutesToday >= p.dailyGoalMinutes,
            levelUp = levelAfter.takeIf { it > levelBefore },
        )
    }
}
