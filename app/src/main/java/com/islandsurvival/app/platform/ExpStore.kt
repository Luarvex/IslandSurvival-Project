package com.islandsurvival.app.platform

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.islandsurvival.app.domain.Exp
import com.islandsurvival.app.domain.ExpPhase
import com.islandsurvival.app.domain.ExpRecord
import com.islandsurvival.app.domain.ExpState
import com.islandsurvival.app.domain.ExpUi
import com.islandsurvival.app.domain.tr
import org.json.JSONObject

/** The study's server calls (docs/supabase/experiment.sql); tests stand in for it. */
interface ExpApi {
    suspend fun expState(device: String): String
    suspend fun expJoin(device: String, code: String): String
    suspend fun expLog(device: String, records: List<ExpRecord>)
    suspend fun expLeave(device: String): String
}

/**
 * This phone's side of the study: which phase and screen it is, and the finished sessions still
 * to be sent. Everything is kept on the phone first, so a session without a network isn't lost.
 */
class ExpStore(context: Context, private val api: ExpApi, private val nowMs: () -> Long = System::currentTimeMillis) {
    private val prefs = context.applicationContext.getSharedPreferences("study", Context.MODE_PRIVATE)
    private val sending = kotlinx.coroutines.sync.Mutex()

    var state by mutableStateOf(ExpState.parse(prefs.getString("state", null))); private set
    var phase by mutableStateOf(ExpPhase.NOT_JOINED); private set
    var ui by mutableStateOf(ExpUi.A); private set
    var waiting by mutableStateOf(pending().size); private set

    init { touch() }

    /** This phone's key: 32 random bytes made on first use, kept only here. No account is involved. */
    private val device: String by lazy {
        prefs.getString("device", null) ?: ByteArray(32).also { java.security.SecureRandom().nextBytes(it) }
            .joinToString("") { "%02x".format(java.util.Locale.ROOT, it) }.also { prefs.edit().putString("device", it).commit() }
    }

    /** Works out the phase again (the dates pass while the app is open). */
    fun touch() {
        val now = nowMs()
        phase = state.phase(now)
        ui = state.ui(now)
        Exp.ui = ui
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
        val no = ExpState.parse(json).no
        if (prefs.getInt("no", no) != no) savePending(emptyList())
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
        keep(ExpState.free(group))
    }

    fun endTry() = keep("""{"joined":false}""")

    suspend fun leave() {
        flush()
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
            "exp_join_closed" -> tr("已經開始分組，現在不能再加入了", "The groups have started; joining is closed")
            else -> tr("發生錯誤，請稍後再試", "Something went wrong. Please try again later")
        }
    }
}
