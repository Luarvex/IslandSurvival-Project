package com.islandsurvival.app.platform

import com.islandsurvival.app.domain.tr
import android.content.Context
import android.content.Intent
import android.os.Build
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Keeps the last few crashes on the phone, so 設定 → 關於 → 回報問題 can attach them. From
 * 0.54.0 each one is also sent once, anonymously, the next time the app starts (unless the
 * player turned that off; see [pending] and docs/supabase/crash_reports.sql).
 */
object CrashLog {
    private const val DIR = "crashes"
    private const val KEEP = 3
    private val stamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)

    /** Wraps the default handler: write the crash, then let the system close the app as usual. */
    fun install(context: Context) {
        val app = context.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        if (previous is Handler) return
        Thread.setDefaultUncaughtExceptionHandler(Handler(app, previous))
    }

    private class Handler(val app: Context, val previous: Thread.UncaughtExceptionHandler?) : Thread.UncaughtExceptionHandler {
        override fun uncaughtException(t: Thread, e: Throwable) {
            runCatching { write(app, t, e) }
            previous?.uncaughtException(t, e)
        }
    }

    fun write(context: Context, thread: Thread, error: Throwable, nowMs: Long = System.currentTimeMillis()) {
        val dir = File(context.filesDir, DIR).apply { mkdirs() }
        val trace = StringWriter().also { error.printStackTrace(PrintWriter(it)) }.toString()
        File(dir, "crash-$nowMs.txt").writeText(
            "時間：${stamp.format(Date(nowMs))}\n執行緒：${thread.name}\n${deviceLine(context)}\n\n${trace.take(16_000)}",
        )
        dir.listFiles()?.sortedByDescending { it.name }?.drop(KEEP)?.forEach { it.delete() }
    }

    /** Saved crashes not yet sent ([sent] are the file names already sent), oldest first. */
    fun pending(context: Context, sent: Set<String>): List<Pair<String, String>> =
        File(context.filesDir, DIR).listFiles()?.filter { it.name !in sent }?.sortedBy { it.name }
            ?.map { it.name to it.readText() }.orEmpty()

    /** The phone model, for the anonymous report. */
    val device: String get() = "${Build.MANUFACTURER} ${Build.MODEL}"

    /** The saved crashes, newest first. */
    fun recent(context: Context): List<String> =
        File(context.filesDir, DIR).listFiles()?.sortedByDescending { it.name }?.map { it.readText() }.orEmpty()

    fun clear(context: Context) {
        File(context.filesDir, DIR).listFiles()?.forEach { it.delete() }
    }

    fun deviceLine(context: Context): String =
        "App ${appVersion(context)}・Android ${Build.VERSION.RELEASE}（API ${Build.VERSION.SDK_INT}）・${Build.MANUFACTURER} ${Build.MODEL}"

    private fun appVersion(context: Context): String =
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() ?: "?"

    /**
     * The report text: what happened (typed by the player), the phone, and the last crash when
     * [withCrash]. [title] is 問題回報 or 建議回饋.
     */
    fun report(context: Context, note: String, title: String = tr("問題回報", "Problem report"), withCrash: Boolean = true): String = buildString {
        appendLine(tr("【孤島求生 $title】", "[Island Survival: $title]"))
        appendLine(deviceLine(context))
        appendLine()
        appendLine(if (title == com.islandsurvival.app.domain.FeedbackKind.BUG.label) tr("發生了什麼：", "What happened:") else tr("內容：", "Message:"))
        appendLine(note.ifBlank { tr("（沒有填寫）", "(left blank)") })
        val crashes = if (withCrash) recent(context) else emptyList()
        if (crashes.isNotEmpty()) {
            appendLine()
            appendLine(tr("最近一次閃退紀錄：", "Latest crash log:"))
            appendLine(crashes.first())
        }
    }

    /**
     * Hands the report to an app the player picks (mail, LINE, …): the way out when the server
     * can't take it. Mail apps get the support address (gradle.properties supportEmail).
     */
    fun share(context: Context, note: String, title: String = tr("問題回報", "Problem report"), withCrash: Boolean = true) {
        val send = Intent(Intent.ACTION_SEND)
            .setType("text/plain")
            .putExtra(Intent.EXTRA_SUBJECT, tr("孤島求生 $title", "Island Survival: $title"))
            .putExtra(Intent.EXTRA_TEXT, report(context, note, title, withCrash))
        com.islandsurvival.app.BuildConfig.SUPPORT_EMAIL.takeIf { it.isNotBlank() }?.let {
            send.putExtra(Intent.EXTRA_EMAIL, arrayOf(it))
        }
        context.startActivity(Intent.createChooser(send, tr("傳送$title", "Send $title")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
