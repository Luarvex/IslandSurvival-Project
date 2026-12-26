package com.islandsurvival.app.domain

import com.islandsurvival.app.BuildConfig
import org.json.JSONArray
import org.json.JSONObject

/**
 * The research build (branch exp-version, never merged into main). Three groups see the same
 * timer, sealed apps and records; only what surrounds them differs:
 * A plain timer, B the game with a vault that fills as you focus, C the game with a full vault
 * that drains unless you focus. The same minutes leave B and C with exactly the same diamonds ([ExpVault]).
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

    // Everyone has their own clock, in whole Taiwan days: day 1 is the day they send the first
    // questionnaire (experiment.sql has the same numbers).
    private const val DAY_MS = 24 * 3_600_000L
    private const val TAIPEI_MS = 8 * 3_600_000L
    /** The plain timer for everybody. */
    const val BASELINE_DAYS = 7
    /** A week of plain timer and two in the group: then the last questionnaire comes. */
    const val STUDY_DAYS = 21
    const val STUDY_MS = STUDY_DAYS * DAY_MS

    /** Days since 1970 in Taiwan (no summer time), whatever the phone's own time zone. */
    fun day(ms: Long): Long = Math.floorDiv(ms + TAIPEI_MS, DAY_MS)
    fun dayStart(day: Long): Long = day * DAY_MS - TAIPEI_MS

    /** When the groups begin and end for someone who started at [startMs]: always a midnight. */
    fun treatMs(startMs: Long): Long = dayStart(day(startMs) + BASELINE_DAYS)
    fun endMs(startMs: Long): Long = dayStart(day(startMs) + STUDY_DAYS)

    /** The vault of B and C: finished minutes only, settled every midnight. */
    const val VAULT_DAYS = STUDY_DAYS - BASELINE_DAYS
    const val VAULT_RATE = 8
    const val VAULT_MINUTES = 90
    const val VAULT_DAY = VAULT_RATE * VAULT_MINUTES
    const val VAULT_TOTAL = VAULT_DAY * VAULT_DAYS

    /** The notification for the last questionnaire: once a day at the same time until it's answered, this many days. */
    const val REMIND_DAYS = 7

    /** When the next notification for a questionnaire due at [dueMs] comes; null after the last one. */
    fun remindAt(dueMs: Long, nowMs: Long): Long? {
        val day = 24 * 3_600_000L
        val n = if (nowMs < dueMs) 0 else (nowMs - dueMs) / day + 1
        return if (n < REMIND_DAYS) dueMs + n * day else null
    }

    const val TICKET_GEMS = 500

    /** The notification that the study is explained comes in the afternoon, after school. */
    const val TOLD_HOUR = 17

    const val COINS_PER_MINUTE = 2
    const val XP_PER_MINUTE = 2

    /** The coins for building a session of [minutes] is worth, the same in B and C. */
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
    /** Finished minutes the server has for each day in the groups ([Exp.day]). */
    val focus: Map<Long, Int> = emptyMap(),
    /** The deadline: from then on everyone gets [debrief], whatever they have or haven't done. */
    val revealMs: Long? = null,
    /** The whole study explained: the study is over for this phone, even without the last questionnaire. */
    val debrief: ExpDebrief? = null,
) {
    val endMs: Long? get() = startMs?.let(Exp::endMs)

    fun phase(nowMs: Long): ExpPhase = when {
        !joined -> ExpPhase.NOT_JOINED
        withdrawn -> ExpPhase.WITHDRAWN
        test -> ExpPhase.TREATMENT
        startMs == null -> ExpPhase.WAITING
        nowMs >= Exp.endMs(startMs) -> ExpPhase.ENDED
        nowMs >= Exp.treatMs(startMs) -> ExpPhase.TREATMENT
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
                focus = o.optJSONObject("focus")?.let { f -> f.keys().asSequence().associate { it.toLong() to f.getInt(it) } }.orEmpty(),
                revealMs = ms("reveal_ms"),
                debrief = o.optJSONObject("debrief")?.let(ExpDebrief::parse),
            )
        }

        fun free(group: ExpUi): String = """{"joined":true,"test":true,"free":true,"group":"${group.name}"}"""
    }
}

/** What a participant learns when the study is explained: their group, and how the draw went for them. */
data class ExpDebrief(
    val group: ExpUi,
    /** The groups there were: "ABC" or "AB". */
    val groups: String = "ABC",
    /** Their focus time in diamonds, by the same rule in every group. */
    val gems: Int = 0,
    /** 0 without the last questionnaire. */
    val tickets: Int = 0,
    /** Whether the prizes have been drawn yet. */
    val drawn: Boolean = false,
    val won: Boolean = false,
    /** Where to get the prize, as typed on the admin site. */
    val note: String? = null,
) {
    companion object {
        /** One for the last questionnaire and one for every 500 diamonds: at most 21. The server counts the same way. */
        fun tickets(gems: Int): Int = 1 + gems / Exp.TICKET_GEMS

        fun parse(o: JSONObject): ExpDebrief? = ExpUi.entries.firstOrNull { it.name == o.optString("group") }?.let { g ->
            ExpDebrief(
                g, o.optString("groups", "ABC"), o.optInt("gems"), o.optInt("tickets"), o.optBoolean("drawn"), o.optBoolean("won"),
                if (o.isNull("note")) null else o.optString("note").ifBlank { null },
            )
        }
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

/**
 * The diamonds of B and C. B starts empty and every midnight gets what the day's focus earned; C starts
 * full and every midnight loses what the day's focus didn't earn. So the same minutes always end
 * with the same diamonds, and only gaining or losing them differs.
 */
data class ExpVault(val ui: ExpUi, val firstDay: Long, val today: Long, val minutes: Map<Long, Int>) {
    private fun earned(day: Long): Int = (minutes[day] ?: 0).coerceIn(0, Exp.VAULT_MINUTES) * Exp.VAULT_RATE

    /** How many of the days have been settled. */
    val settled: Int get() = (today - firstDay).coerceIn(0, Exp.VAULT_DAYS.toLong()).toInt()
    val over: Boolean get() = settled == Exp.VAULT_DAYS

    /** The diamonds once [days] have been settled. */
    fun after(days: Int): Int {
        val sum = (0 until days).sumOf { earned(firstDay + it) }
        return if (ui == ExpUi.C) Exp.VAULT_TOTAL - days * Exp.VAULT_DAY + sum else sum
    }

    val diamonds: Int get() = after(settled)
    /** Added (B) or taken (C) at the end of today, as things stand. */
    val tonight: Int get() = if (ui == ExpUi.C) Exp.VAULT_DAY - earned(today) else earned(today)
    val minutesToday: Int get() = minutes[today] ?: 0
    /** What the last midnight added or took; null on the first day. */
    val last: Int? get() = if (settled == 0) null else Math.abs(after(settled) - after(settled - 1))

    /** What finishing [more] minutes changes about [day]: 0 once it is full. */
    fun gain(more: Int, day: Long = today): Int {
        if (day - firstDay !in 0 until Exp.VAULT_DAYS) return 0
        val had = (minutes[day] ?: 0).coerceAtMost(Exp.VAULT_MINUTES)
        return ((had + more).coerceAtMost(Exp.VAULT_MINUTES) - had) * Exp.VAULT_RATE
    }

    /** What a session of [mine] minutes, already in [minutes], changed about [day]. */
    fun gained(mine: Int, day: Long): Int = copy(minutes = minutes + (day to ((minutes[day] ?: 0) - mine).coerceAtLeast(0))).gain(mine, day)
}

/** The words that differ between B and C (and nothing else does): one adds, the other takes less. */
object ExpText {
    private val full get() = tr("今天已經滿 ${Exp.VAULT_MINUTES} 分鐘，寶庫的鑽石不會再變", "Today’s ${Exp.VAULT_MINUTES} minutes are full; the vault won’t change any more")
    private val total = "%,d".format(java.util.Locale.ROOT, Exp.VAULT_TOTAL)

    fun introTitle(ui: ExpUi): String = if (ui == ExpUi.C) tr("送你 $total 鑽石", "$total diamonds for you") else tr("你有一個寶庫了", "You have a vault")

    /** Opened for the first time some days into the group, it also says what has happened since. */
    fun intro(v: ExpVault): String {
        val now = "%,d".format(java.util.Locale.ROOT, v.diamonds)
        val late = v.settled > 0
        return if (v.ui == ExpUi.C) {
            if (late) tr("這 $total 鑽石一開始就放在你的寶庫裡，一共 ${Exp.VAULT_DAYS} 天，每天會扣 ${Exp.VAULT_DAY} 鑽石。已經過了 ${v.settled} 天，現在剩 $now 鑽石。", "These $total diamonds were in your vault at the start. For ${Exp.VAULT_DAYS} days it loses ${Exp.VAULT_DAY} diamonds a day. ${v.settled} have passed, and $now diamonds are left.")
            else tr("這 $total 鑽石放在你的寶庫裡。接下來 ${Exp.VAULT_DAYS} 天，寶庫每天會扣 ${Exp.VAULT_DAY} 鑽石。", "These $total diamonds are in your vault. For the next ${Exp.VAULT_DAYS} days it loses ${Exp.VAULT_DAY} diamonds a day.")
        } else {
            if (late) tr("寶庫一開始是空的，一共 ${Exp.VAULT_DAYS} 天，每天最多加 ${Exp.VAULT_DAY} 鑽石，全部加滿是 $total 鑽石。已經過了 ${v.settled} 天，現在有 $now 鑽石。", "Your vault was empty at the start. For ${Exp.VAULT_DAYS} days it gains up to ${Exp.VAULT_DAY} diamonds a day, $total in all. ${v.settled} have passed, and it has $now diamonds.")
            else tr("寶庫現在是空的。接下來 ${Exp.VAULT_DAYS} 天，寶庫每天最多加 ${Exp.VAULT_DAY} 鑽石，全部加滿是 $total 鑽石。", "Your vault is empty. For the next ${Exp.VAULT_DAYS} days it gains up to ${Exp.VAULT_DAY} diamonds a day, $total in all.")
        }
    }

    fun rule(ui: ExpUi): String =
        if (ui == ExpUi.C) tr("每專注 1 分鐘，少扣 ${Exp.VAULT_RATE} 鑽石。滿 ${Exp.VAULT_MINUTES} 分鐘，那天就不扣。", "Each minute of focus means ${Exp.VAULT_RATE} fewer diamonds taken. After ${Exp.VAULT_MINUTES} minutes none are taken that day.")
        else tr("每專注 1 分鐘，多加 ${Exp.VAULT_RATE} 鑽石。滿 ${Exp.VAULT_MINUTES} 分鐘，那天就加滿。", "Each minute of focus means ${Exp.VAULT_RATE} more diamonds added. After ${Exp.VAULT_MINUTES} minutes that day is full.")

    /** Word for word the same for both. What the use is stays unsaid until everyone has finished. */
    val common: String get() = tr("每晚 12 點結算，只算有完成的專注，算在開始的那一天。鑽石現在不能花，實驗結束時會有用處。", "Settled every midnight. Only finished sessions count, on the day they started. Diamonds can’t be spent now; they’ll be useful when the study ends.")

    fun tonight(v: ExpVault): String = when {
        v.over -> tr("寶庫已經結算完了", "The vault is settled")
        v.ui == ExpUi.C -> tr("今晚 12 點會扣 ${v.tonight} 鑽石", "${v.tonight} diamonds will be taken at midnight")
        else -> tr("今晚 12 點會加 ${v.tonight} 鑽石", "${v.tonight} diamonds will be added at midnight")
    }

    fun last(v: ExpVault): String? = v.last?.let { if (v.ui == ExpUi.C) tr("昨天扣了 $it 鑽石", "$it diamonds were taken yesterday") else tr("昨天加了 $it 鑽石", "$it diamonds were added yesterday") }

    fun before(ui: ExpUi, minutes: Int, gain: Int): String? = when {
        !ui.game -> null
        gain == 0 -> full
        ui == ExpUi.C -> tr("專注 $minutes 分鐘，少扣 $gain 鑽石", "Focus $minutes minutes: $gain fewer diamonds taken")
        else -> tr("專注 $minutes 分鐘，多加 $gain 鑽石", "Focus $minutes minutes: $gain more diamonds added")
    }

    fun running(ui: ExpUi, gain: Int): String? = when {
        !ui.game -> null
        gain == 0 -> full
        ui == ExpUi.C -> tr("完成後，寶庫少扣 $gain 鑽石", "Finish, and the vault loses $gain fewer diamonds")
        else -> tr("完成後，寶庫多加 $gain 鑽石", "Finish, and the vault gains $gain more diamonds")
    }

    fun giveUp(ui: ExpUi, gain: Int): String? = when {
        !ui.game || gain == 0 -> null
        ui == ExpUi.C -> tr("現在放棄，寶庫就不會少扣這 $gain 鑽石。", "Give up now and the vault won’t lose $gain fewer diamonds.")
        else -> tr("現在放棄，寶庫就不會多加這 $gain 鑽石。", "Give up now and the vault won’t gain these $gain diamonds.")
    }

    /** [gain] null: the session wasn't finished. */
    fun result(ui: ExpUi, gain: Int?): String? = when {
        !ui.game -> null
        gain == 0 -> full
        ui == ExpUi.C -> if (gain != null) tr("寶庫少扣 $gain 鑽石", "The vault loses $gain fewer diamonds") else tr("沒有完成，要扣的鑽石沒有變少", "Not finished: just as many diamonds will be taken")
        else -> if (gain != null) tr("寶庫多加 $gain 鑽石", "The vault gains $gain more diamonds") else tr("沒有完成，要加的鑽石沒有變多", "Not finished: no more diamonds will be added")
    }
}

/**
 * Settling in the research build: no HP, hunger, buffs, streaks or bonuses, and B and C
 * pay the same coins for building: [Exp.coins] of a finished session's target, nothing for any other.
 * What differs between them is the vault, which is kept apart ([ExpVault]).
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
