package com.islandsurvival.app.platform

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.islandsurvival.app.domain.Exp
import com.islandsurvival.app.domain.ExpPhase
import com.islandsurvival.app.domain.ExpRecord
import com.islandsurvival.app.domain.ExpState
import com.islandsurvival.app.domain.ExpSurvey
import com.islandsurvival.app.domain.ExpSurveyKind
import com.islandsurvival.app.domain.ExpUi
import com.islandsurvival.app.domain.ExpVault
import com.islandsurvival.app.domain.tr
import org.json.JSONObject

/** The study's server calls (docs/supabase/experiment.sql); tests stand in for it. */
interface ExpApi {
    suspend fun expState(device: String): String
    suspend fun expJoin(device: String, code: String): String
    suspend fun expLog(device: String, records: List<ExpRecord>)
    suspend fun expLeave(device: String): String
    suspend fun expAnswer(device: String, kind: ExpSurveyKind, answers: JSONObject, atMs: Long)
}

/**
 * This phone's side of the study: which phase and screen it is, and the finished sessions still
 * to be sent. Everything is kept on the phone first, so a session without a network isn't lost.
 */
class ExpStore(private val context: Context, private val api: ExpApi, private val nowMs: () -> Long = System::currentTimeMillis) {
    private val prefs = context.applicationContext.getSharedPreferences("study", Context.MODE_PRIVATE)
    private val sending = kotlinx.coroutines.sync.Mutex()

    var state by mutableStateOf(ExpState.parse(prefs.getString("state", null))); private set
    var phase by mutableStateOf(ExpPhase.NOT_JOINED); private set
    var ui by mutableStateOf(ExpUi.A); private set
    var waiting by mutableStateOf(pending().size); private set

    /** The questionnaire to fill in now, if any. */
    var survey by mutableStateOf<ExpSurveyKind?>(null); private set
    /** Answers that haven't reached the server. */
    var surveyWaiting by mutableStateOf(false); private set

    /** The diamonds of groups B and C, from their first day in the group; null for everyone else. */
    var vault by mutableStateOf<ExpVault?>(null); private set

    /** The vault's rules are explained once, when the group begins. */
    var introDue by mutableStateOf(false); private set

    private var planned = -1L
    private var toldAt = -1L

    init { touch() }

    /** This phone's key: 32 random bytes made on first use, kept only here. No account is involved. */
    private val device: String by lazy {
        prefs.getString("device", null) ?: ByteArray(32).also { java.security.SecureRandom().nextBytes(it) }
            .joinToString("") { "%02x".format(java.util.Locale.ROOT, it) }.also { prefs.edit().putString("device", it).commit() }
    }

    /** The state with the start this phone knows of, before the server has heard about it. */
    private fun own(): ExpState = state.copy(startMs = state.startMs ?: answers(ExpSurveyKind.PRE)?.optLong("at"))

    // ---- The vault of B and C -----------------------------------------------------------

    /** Test codes only: how many midnights have been skipped to see the vault change. */
    private val skipped: Long get() = if (state.test) prefs.getLong("vault_skip", 0) else 0

    fun skipDay() {
        prefs.edit().putLong("vault_skip", skipped + 1).commit()
        touch()
    }

    /** The finished sessions on this phone: start → its day and minutes. */
    private fun vaultLog(): Map<Long, Pair<Long, Int>> = JSONObject(prefs.getString("vault_log", "{}")!!).let { o ->
        o.keys().asSequence().associate { k -> k.toLong() to o.getString(k).split(':').let { it[0].toLong() to it[1].toInt() } }
    }

    private fun vaultNow(now: Long): ExpVault? {
        val s = own()
        val group = s.group?.takeIf { it.game && s.joined && !s.withdrawn } ?: return null
        val first = if (s.test) prefs.getLong("vault_first", Exp.day(now)) else Exp.day(s.startMs ?: return null) + Exp.BASELINE_DAYS
        val today = Exp.day(now) + skipped
        if (today < first) return null
        val here = vaultLog().values.groupBy({ it.first }, { it.second }).mapValues { it.value.sum() }
        // After reinstalling, the server knows more than this phone; before uploading, less.
        val minutes = (here.keys + s.focus.keys).associateWith { maxOf(here[it] ?: 0, s.focus[it] ?: 0) }
        return ExpVault(group, first, today, minutes)
    }

    private fun vaultReset() = prefs.edit().remove("vault_log").remove("vault_skip").remove("vault_intro").putLong("vault_first", Exp.day(nowMs())).commit()

    /** What finishing a session of [minutes] that began at [startMs] changes. */
    fun gain(startMs: Long, minutes: Int): Int = vault?.gain(minutes, Exp.day(startMs) + skipped) ?: 0

    /** What the finished session that began at [startMs] changed; null until it is recorded. */
    fun gained(startMs: Long): Int? = vault?.let { v -> vaultLog()[startMs]?.let { (day, min) -> v.gained(min, day) } }

    fun introSeen() {
        prefs.edit().putBoolean("vault_intro", true).commit()
        introDue = false
    }

    /** When the last questionnaire comes; null for tests. */
    val endMs: Long? get() = own().endMs.takeUnless { state.test }

    /** Works out the phase again (time passes while the app is open). */
    fun touch() {
        val now = nowMs()
        val s = own()
        phase = s.phase(now)
        ui = s.ui(now)
        Exp.ui = ui
        survey = when {
            !state.joined || state.free || state.withdrawn || state.debrief != null -> null
            phase == ExpPhase.ENDED -> ExpSurveyKind.POST.takeUnless { state.postDone || answers(it) != null }
            state.test || phase == ExpPhase.WAITING -> ExpSurveyKind.PRE.takeUnless { state.preDone || answers(it) != null }
            else -> null
        }
        surveyWaiting = ExpSurveyKind.entries.any { answers(it)?.optBoolean("sent") == false }
        vault = vaultNow(now)
        introDue = vault?.over == false && ui.game && !prefs.getBoolean("vault_intro", false)
        // The questionnaire opens at midnight; the notification waits for the hour they started at.
        val due = s.startMs?.plus(Exp.STUDY_MS)?.takeUnless { state.test }?.takeIf { state.joined && !state.withdrawn && !state.postDone && state.debrief == null && answers(ExpSurveyKind.POST) == null } ?: 0L
        if (due != planned) {
            planned = due
            prefs.edit().putLong(Reminders.KEY_STUDY_END, due).commit()
            Reminders.scheduleStudyEnd(context, now)
        }
        val told = s.revealMs?.takeIf { state.joined && !state.withdrawn && state.debrief == null }?.plus(Exp.TOLD_HOUR * 3_600_000L) ?: 0L
        if (told != toldAt) {
            toldAt = told
            prefs.edit().putLong(Reminders.KEY_STUDY_TOLD, told).commit()
            Reminders.scheduleStudyTold(context, now)
        }
    }

    // ---- The questionnaires (domain/ExpSurvey.kt) ---------------------------------------

    private fun answers(kind: ExpSurveyKind): JSONObject? = prefs.getString("survey_$kind", null)?.let { JSONObject(it) }

    fun draft(kind: ExpSurveyKind): String = prefs.getString("draft_$kind", null) ?: "{}"

    fun saveDraft(kind: ExpSurveyKind, json: String) = prefs.edit().putString("draft_$kind", json).apply()

    /** Kept here first; [sync] sends it. */
    fun answer(kind: ExpSurveyKind, a: JSONObject) {
        prefs.edit().putString("survey_$kind", JSONObject().put("at", nowMs()).put("sent", false).put("answers", ExpSurvey.final(kind, a)).toString())
            .remove("draft_$kind").commit()
        touch()
    }

    private suspend fun sendAnswers() {
        for (kind in ExpSurveyKind.entries) {
            val a = answers(kind)?.takeUnless { it.optBoolean("sent") } ?: continue
            try {
                api.expAnswer(device, kind, a.getJSONObject("answers"), a.getLong("at"))
            } catch (e: CloudException) {
                if (e.code.startsWith("network")) throw e
                continue // e.g. the server's SQL is older: the sessions still go, this one tries again later
            }
            prefs.edit().putString("survey_$kind", a.put("sent", true).toString()).apply()
        }
        touch()
    }

    private fun keep(json: String) {
        state = ExpState.parse(json)
        prefs.edit().putString("state", json).apply()
        touch()
    }

    /** Sends what waits, then reads the state. Throws when the server can't be reached. */
    suspend fun sync() {
        touch()
        if (!state.joined || state.free) return
        flush()
        sendAnswers()
        val before = state
        val json = api.expState(device)
        if (state == before) keep(json) // another code may have been entered meanwhile
    }

    /** Null when joined, else what to tell the participant. */
    suspend fun join(code: String): String? {
        val json = api.expJoin(device, code)
        val error = JSONObject(json).optString("error")
        if (error.isNotEmpty()) return errorText(error)
        // Sessions that still wait belong to the participant they were made as.
        val joined = ExpState.parse(json)
        val no = joined.no
        if (prefs.getInt("no", no) != no) savePending(emptyList())
        if (prefs.getInt("no", no) != no || joined.test) {
            prefs.edit().apply { ExpSurveyKind.entries.forEach { remove("survey_$it").remove("draft_$it") } }.commit()
        }
        if (prefs.getInt("no", -1) != no || joined.test) vaultReset()
        prefs.edit().putInt("no", no).apply()
        keep(json)
        if (state.test) tried = true
        return null
    }

    /** The app was tried out on this phone: the island must start over before a real participant uses it. */
    var tried: Boolean
        get() = prefs.getBoolean("tried", false)
        set(v) { prefs.edit().putBoolean("tried", v).commit() }

    /** [Exp.FREE_CODE]: this group from now on, on this phone only. */
    fun tryGroup(group: ExpUi) {
        tried = true
        vaultReset()
        keep(ExpState.free(group))
    }

    fun endTry() = keep("""{"joined":false}""")

    suspend fun leave() {
        flush()
        sendAnswers()
        keep(api.expLeave(device))
    }

    // ---- Which screen a session was started on ------------------------------------------

    fun started(sessionId: Long, usage: Boolean, guard: Boolean) {
        touch()
        val o = JSONObject(prefs.getString("session_ui", "{}")!!)
        prefs.edit().putString("session_ui", o.put("$sessionId", ui.name).toString())
            .putString("session_perm", JSONObject().put("id", sessionId).put("usage", usage).put("guard", guard).toString()).apply()
    }

    /** Usage access and the seal guard when session [id] started; null for one that isn't the last started. */
    fun permsOf(id: Long): Pair<Boolean, Boolean>? {
        val o = JSONObject(prefs.getString("session_perm", "{}")!!)
        return if (o.optLong("id", -1) == id) o.getBoolean("usage") to o.getBoolean("guard") else null
    }

    fun uiOf(sessionId: Long): ExpUi {
        val name = JSONObject(prefs.getString("session_ui", "{}")!!).optString("$sessionId")
        return ExpUi.entries.firstOrNull { it.name == name } ?: ui
    }

    // ---- Records ------------------------------------------------------------------------

    @Synchronized
    fun pending(): List<ExpRecord> = ExpRecord.list(prefs.getString("pending", null))

    @Synchronized
    private fun savePending(list: List<ExpRecord>) {
        prefs.edit().putString("pending", ExpRecord.encode(list)).commit()
        waiting = list.size
    }

    @Synchronized
    fun record(r: ExpRecord) {
        prefs.edit().putString("last", ExpRecord.encode(listOf(r))).apply()
        if (r.status == "COMPLETED" || r.status == "UNVERIFIED") {
            val o = JSONObject(prefs.getString("vault_log", "{}")!!)
            if (!o.has("${r.startMs}")) prefs.edit().putString("vault_log", o.put("${r.startMs}", "${Exp.day(r.startMs) + skipped}:${r.targetMin}").toString()).commit()
            touch()
        }
        if (!state.free) savePending(pending().filterNot { it.startMs == r.startMs } + r)
    }

    /** The self-rating of the session just finished; sent again when the session already went. */
    @Synchronized
    fun rate(startMs: Long, rating: Int) {
        val r = pending().firstOrNull { it.startMs == startMs }
            ?: ExpRecord.list(prefs.getString("last", null)).firstOrNull { it.startMs == startMs } ?: return
        record(r.copy(rating = rating))
    }

    fun ratingOf(startMs: Long): Int? =
        (pending() + ExpRecord.list(prefs.getString("last", null))).firstOrNull { it.startMs == startMs }?.rating

    suspend fun flush() {
        sending.lock()
        try {
            while (true) {
                val batch = pending().take(100)
                if (batch.isEmpty()) return
                api.expLog(device, batch)
                // A rating given meanwhile makes the record differ: it stays and goes next round.
                synchronized(this) { savePending(pending() - batch.toSet()) }
            }
        } finally {
            sending.unlock()
        }
    }

    companion object {
        fun errorText(code: String): String = when (code) {
            "exp_bad_code" -> tr("沒有這組代碼，請再檢查一次", "That code doesn’t exist. Please check it")
            "exp_code_used" -> tr("這組代碼已經用過了。如果是換手機或重裝，請聯絡實驗人員", "That code has already been used. Please contact the researchers")
            "exp_too_many_tries" -> tr("試太多次了，請一小時後再試", "Too many tries. Please wait an hour")
            else -> tr("發生錯誤，請稍後再試", "Something went wrong. Please try again later")
        }
    }
}
