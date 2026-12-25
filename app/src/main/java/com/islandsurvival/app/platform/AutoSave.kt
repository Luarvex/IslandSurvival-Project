package com.islandsurvival.app.platform

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import com.islandsurvival.app.BuildConfigInfo
import com.islandsurvival.app.data.Backup
import com.islandsurvival.app.data.GameDatabase
import com.islandsurvival.app.data.GameRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest

/** Pure rules for the autosave (unit-tested). */
object AutoSaveRules {
    /** A local save every 5 minutes while the app is open. */
    const val INTERVAL_MS = 5 * 60_000L

    /** Every this many local saves, an upload too when the island changed (15 minutes, 0.84.2). */
    const val UPLOAD_EVERY_TICKS = 3

    /** After a purchase, a finished session or a level-up: uploaded once things are quiet this long. */
    const val UPLOAD_SOON_MS = 30_000L

    /** The server's limit for one save (save_game in docs/supabase/schema.sql). */
    const val MAX_BYTES = 2 * 1024 * 1024

    /** From here on the backup page warns that the save is getting big. */
    const val WARN_BYTES = MAX_BYTES * 3 / 4

    /**
     * The save's size as the server measures it: Postgres prints the JSON back with a space after
     * every ':' and ',' (counting those inside text too, so this errs a little on the big side).
     */
    fun serverBytes(json: String): Long =
        json.toByteArray(Charsets.UTF_8).size.toLong() + json.count { it == ':' || it == ',' }

    /** "0.43 MB". */
    fun megabytes(bytes: Long): String = "%.2f MB".format(java.util.Locale.ROOT, bytes / 1_048_576.0)

    /**
     * After the server said the save is too large ([tooLargeAt] bytes then), uploading the same
     * size again would fail the same way and waste the player's data: it is tried again only
     * once the save got smaller.
     */
    fun skipTooLarge(tooLargeAt: Long, bytesNow: Long): Boolean = tooLargeAt > 0 && bytesNow >= tooLargeAt

    /**
     * What a save holds, without the moment it was written: two saves of an unchanged island
     * have the same fingerprint, so an unchanged island is never uploaded again.
     */
    fun fingerprint(json: String): String {
        val o = JSONObject(json)
        o.remove("exportedAtMs")
        return MessageDigest.getInstance("SHA-256").digest(o.toString().toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
    }

    /** A failure worth trying again once the phone is online (anything but a conflict or being signed out). */
    fun retryLater(errorCode: String): Boolean =
        !errorCode.contains("save_conflict") && !errorCode.contains("not_signed_in") &&
            // Too large stays too large: retrying in the background forever hid that the cloud
            // had stopped backing the island up (0.84.2).
            !errorCode.contains("save_too_large")
}

/**
 * [FOREIGN_ISLAND]: this phone's island belongs to another account; it is not uploaded.
 * [TOO_LARGE]: over the server's [AutoSaveRules.MAX_BYTES]; the backup page says so.
 */
enum class UploadResult { UPLOADED, UNCHANGED, OFFLINE, CONFLICT, SIGNED_OUT, FAILED, FOREIGN_ISLAND, TOO_LARGE }

/**
 * Autosave (競賽版): the island is written to a local save file every [AutoSaveRules.INTERVAL_MS]
 * and when the app is closed, and then uploaded to the Supabase cloud save. Without a network
 * the local save stays and a job uploads it as soon as the phone is online again, even if the
 * app is closed by then.
 */
class AutoSave(context: Context) {
    private val app = context.applicationContext
    private val prefs = app.getSharedPreferences("autosave", Context.MODE_PRIVATE)
    private val store = CloudStore(app)

    /** When the island was last saved on this phone (0 = never). */
    val lastLocalMs: Long get() = prefs.getLong("last_local", 0)

    /** The last save differs from what the cloud has: an upload is waiting (for the network). */
    val pending: Boolean get() = store.signedIn && prefs.getString("local_fp", null) != prefs.getString("uploaded_fp", null)

    /** Size of the last local save as the server counts it ([AutoSaveRules.serverBytes]), 0 before the first one. */
    val saveBytes: Long get() = prefs.getLong("save_bytes", 0)

    /** The size the server last refused as too large; 0 when the last upload went through. */
    val tooLargeAt: Long get() = prefs.getLong("too_large_at", 0)

    /** Another phone saved in between; the player has to choose which island to keep. */
    var conflict: Boolean
        get() = prefs.getBoolean("conflict", false)
        set(v) = prefs.edit().putBoolean("conflict", v).apply()

    /** The local save file (the latest island as JSON). */
    val file: File get() = File(app.filesDir, "autosave/island.json")

    /** Writes the island to [file] (atomically) and returns the save's JSON. */
    suspend fun saveLocal(nowMs: Long = System.currentTimeMillis()): String = withContext(Dispatchers.IO) {
        lock.withLock {
            val json = Backup.export(GameDatabase.get(app), app, BuildConfigInfo.versionName(app), nowMs)
            val dir = file.parentFile!!.apply { mkdirs() }
            val tmp = File(dir, "island.json.tmp")
            tmp.writeText(json)
            if (!tmp.renameTo(file)) { file.delete(); tmp.renameTo(file) }
            prefs.edit().putLong("last_local", nowMs).putString("local_fp", AutoSaveRules.fingerprint(json))
                .putLong("save_bytes", AutoSaveRules.serverBytes(json)).apply()
            json
        }
    }

    /**
     * Saves locally, then uploads unless the cloud already has this island. [expectedRevision]:
     * the cloud revision this phone last saw (null: the one it last synced, read once the upload
     * lock is held, so two uploads in a row never both send the same old revision). [force]
     * uploads even when unchanged, e.g. to keep this phone's island after a conflict. Offline, a
     * job uploads once the network is back.
     *
     * A "save_conflict" whose newer cloud save came from this phone itself (an earlier upload
     * whose answer was lost) is settled here by uploading again on top of it: only two different
     * phones are a real conflict for the player to settle (0.80.11).
     */
    suspend fun upload(expectedRevision: Long? = null, force: Boolean = false, retryJob: Boolean = true): UploadResult {
        if (com.islandsurvival.app.domain.Exp.on || !CloudConfig.configured || !store.signedIn) return UploadResult.SIGNED_OUT
        // Another account's island never goes into this one (GameViewModel swaps in this
        // account's own island). This also stops the background job.
        if (com.islandsurvival.app.domain.SyncRules.foreign(store.islandOwner, store.userId)) return UploadResult.FOREIGN_ISLAND
        resultForTest?.let { return it }
        val json = saveLocal()
        val fp = AutoSaveRules.fingerprint(json)
        val bytes = AutoSaveRules.serverBytes(json)
        return uploadLock.withLock {
            if (!force && fp == prefs.getString("uploaded_fp", null)) return@withLock UploadResult.UNCHANGED
            if (AutoSaveRules.skipTooLarge(tooLargeAt, bytes)) return@withLock UploadResult.TOO_LARGE
            try {
                val stats = GameRepository(GameDatabase.get(app)).achievementStats()
                val dbVersion = withContext(Dispatchers.IO) { GameDatabase.get(app).openHelper.readableDatabase.version }
                val client = CloudClient(store)
                suspend fun send(expected: Long) = client.upload(
                    json, expected, dbVersion, BuildConfigInfo.versionName(app),
                    stats.level, stats.minutes.toLong(), UiPrefs(app).islandName.ifBlank { null },
                )
                val rev = try {
                    send(expectedRevision ?: store.syncedRevision)
                } catch (e: CloudException) {
                    if ("save_conflict" !in e.code) throw e
                    // Our own earlier save? Then carry on from it; else it is a real conflict.
                    val head = runCatching { client.fetchSaveHead() }.getOrNull() ?: throw e
                    if (!com.islandsurvival.app.domain.SyncRules.ownSave(head.second, store.deviceId)) throw e
                    send(head.first)
                }
                store.syncedRevision = rev
                store.lastSyncMs = System.currentTimeMillis()
                store.islandOwner = store.userId
                prefs.edit().putString("uploaded_fp", fp).putBoolean("conflict", false).remove("too_large_at").apply()
                UploadResult.UPLOADED
            } catch (e: CloudException) {
                when {
                    "save_conflict" in e.code -> { conflict = true; UploadResult.CONFLICT }
                    "save_too_large" in e.code -> {
                        prefs.edit().putLong("too_large_at", bytes).apply()
                        cancelJob(app)
                        UploadResult.TOO_LARGE
                    }
                    !AutoSaveRules.retryLater(e.code) -> UploadResult.SIGNED_OUT
                    else -> {
                        if (retryJob) scheduleWhenOnline(app)
                        if (e.code.startsWith("network")) UploadResult.OFFLINE else UploadResult.FAILED
                    }
                }
            }
        }
    }

    /** The cloud save was just loaded onto this phone: it is what the cloud has, nothing to upload. */
    suspend fun markSynced() {
        store.islandOwner = store.userId
        val json = saveLocal()
        prefs.edit().putString("uploaded_fp", AutoSaveRules.fingerprint(json)).putBoolean("conflict", false).apply()
    }

    /** Signed out or the account changed: forget what was uploaded. */
    fun forgetUploads() {
        prefs.edit().remove("uploaded_fp").remove("too_large_at").putBoolean("conflict", false).apply()
        cancelJob(app)
    }

    companion object {
        /**
         * Tests without a server: every upload ends with this instead (null: really upload). The
         * game keeps writing in the background, so "already uploaded" can't be faked with the
         * fingerprint alone.
         */
        @androidx.annotation.VisibleForTesting
        @Volatile
        internal var resultForTest: UploadResult? = null

        private const val JOB_ID = 4_201
        private val lock = Mutex()
        private val uploadLock = Mutex()

        /** Uploads the latest save as soon as the phone has a network (right away when it has one). */
        fun scheduleWhenOnline(context: Context) {
            val js = context.getSystemService(JobScheduler::class.java) ?: return
            val job = JobInfo.Builder(JOB_ID, ComponentName(context, CloudUploadJob::class.java))
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                .setPersisted(true) // still uploads after a reboot
                .build()
            runCatching { js.schedule(job) }
        }

        fun cancelJob(context: Context) {
            context.getSystemService(JobScheduler::class.java)?.cancel(JOB_ID)
        }
    }
}

/** Runs [AutoSave.upload] once the phone is online; tries again later if it still can't. */
class CloudUploadJob : JobService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onStartJob(params: JobParameters?): Boolean {
        scope.launch {
            // The job itself asks to run again (it is the retry), so it doesn't schedule another.
            val r = runCatching { AutoSave(this@CloudUploadJob).upload(retryJob = false) }.getOrDefault(UploadResult.FAILED)
            jobFinished(params, r == UploadResult.OFFLINE || r == UploadResult.FAILED)
        }
        return true
    }

    override fun onStopJob(params: JobParameters?): Boolean = true

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}
