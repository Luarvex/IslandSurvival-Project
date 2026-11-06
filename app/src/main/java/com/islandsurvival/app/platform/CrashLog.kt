package com.islandsurvival.app.platform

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
 * Keeps the last few crashes on the phone (nothing is sent anywhere by itself), so 設定 → 關於 →
 * 回報問題 can attach them when the player chooses to share a report.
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

    /** The report text: what happened (typed by the player), the phone, and the last crash. */
    fun report(context: Context, note: String): String = buildString {
        appendLine("【孤島求生 問題回報】")
        appendLine(deviceLine(context))
        appendLine()
        appendLine("發生了什麼：")
        appendLine(note.ifBlank { "（沒有填寫）" })
        val crashes = recent(context)
        if (crashes.isNotEmpty()) {
            appendLine()
            appendLine("最近一次閃退紀錄：")
            appendLine(crashes.first())
        }
    }

    /** Hands the report to an app the player picks (mail, LINE, …). */
    fun share(context: Context, note: String) {
        val send = Intent(Intent.ACTION_SEND)
            .setType("text/plain")
            .putExtra(Intent.EXTRA_SUBJECT, "孤島求生 問題回報")
            .putExtra(Intent.EXTRA_TEXT, report(context, note))
        context.startActivity(Intent.createChooser(send, "傳送問題回報").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
