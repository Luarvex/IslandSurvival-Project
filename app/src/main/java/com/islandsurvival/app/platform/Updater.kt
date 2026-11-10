package com.islandsurvival.app.platform

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import org.json.JSONArray
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/*
 * In-app updates for test builds (BuildConfig.IN_APP_UPDATE). The GitHub repo is private, so the
 * releases are read with a token the tester pastes in Settings. The token is never built into the
 * APK: it lives only in this phone's "updater" prefs, which backups leave out.
 */

/** A dotted version such as "0.30.3" (a leading "v" is ignored); null when it isn't one. */
data class AppVersion(val parts: List<Int>) : Comparable<AppVersion> {
    override fun compareTo(other: AppVersion): Int {
        for (i in 0 until maxOf(parts.size, other.parts.size)) {
            val c = parts.getOrElse(i) { 0 }.compareTo(other.parts.getOrElse(i) { 0 })
            if (c != 0) return c
        }
        return 0
    }

    override fun toString() = parts.joinToString(".")

    companion object {
        fun parse(text: String): AppVersion? {
            val parts = text.trim().removePrefix("v").split('.').map { it.toIntOrNull() ?: return null }
            return if (parts.isEmpty()) null else AppVersion(parts)
        }
    }
}

/** One GitHub release that carries an APK. */
data class ReleaseInfo(
    val tag: String,
    val version: AppVersion,
    val notes: String,
    val apkAssetId: Long,
    val apkName: String,
    val apkSize: Long,
    val sumsAssetId: Long?,
)

object UpdateRules {
    /**
     * The app checks every time it comes to the front; this only keeps a quick back-and-forth
     * (e.g. returning from the "install unknown apps" page) from asking GitHub again and again.
     * The Settings button always checks.
     */
    const val AUTO_CHECK_EVERY_MS = 60_000L

    /**
     * The competition build only updates to competition releases ("competition-v0.60.0"), never
     * to the full version's "v…" releases, which have the paid features.
     */
    const val TAG_PREFIX = "competition-v"

    /** Competition releases with an APK from the GitHub "list releases" JSON; drafts are skipped. */
    fun parseReleases(json: String): List<ReleaseInfo> {
        val arr = JSONArray(json)
        return (0 until arr.length()).mapNotNull { i ->
            val r = arr.getJSONObject(i)
            if (r.optBoolean("draft")) return@mapNotNull null
            val tag = r.optString("tag_name")
            if (!tag.startsWith(TAG_PREFIX)) return@mapNotNull null
            val version = AppVersion.parse(tag.removePrefix(TAG_PREFIX)) ?: return@mapNotNull null
            val assets = r.optJSONArray("assets") ?: JSONArray()
            val list = (0 until assets.length()).map { assets.getJSONObject(it) }
            val apk = list.firstOrNull { it.optString("name").endsWith(".apk") } ?: return@mapNotNull null
            val sums = list.firstOrNull { it.optString("name") == "SHA256SUMS.txt" }
            ReleaseInfo(
                tag = tag,
                version = version,
                notes = r.optString("body").takeUnless { it == "null" }.orEmpty(),
                apkAssetId = apk.getLong("id"),
                apkName = apk.getString("name"),
                apkSize = apk.optLong("size"),
                sumsAssetId = sums?.getLong("id"),
            )
        }
    }

    /** The newest release above [current], or null when this build is already the newest. */
    fun newer(releases: List<ReleaseInfo>, current: AppVersion): ReleaseInfo? =
        releases.maxByOrNull { it.version }?.takeIf { it.version > current }

    /** The hash listed for [fileName] in a `sha256sum` output, lower case. */
    fun sha256For(sums: String, fileName: String): String? = sums.lineSequence()
        .map { it.trim().split(Regex("\\s+"), limit = 2) }
        .firstOrNull { it.size == 2 && it[1].removePrefix("*") == fileName }
        ?.get(0)?.lowercase()

    fun shouldAutoCheck(lastCheckMs: Long, nowMs: Long): Boolean =
        nowMs - lastCheckMs >= AUTO_CHECK_EVERY_MS || nowMs < lastCheckMs
}

/** The tester's token and when we last looked. Kept out of backups (see backup_rules.xml and data_extraction_rules.xml). */
class UpdateStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("updater", Context.MODE_PRIVATE)

    var token: String?
        get() = prefs.getString("token", null)?.takeIf { it.isNotBlank() }
        set(v) = prefs.edit().apply { if (v.isNullOrBlank()) remove("token") else putString("token", v.trim()) }.apply()

    var lastCheckMs: Long
        get() = prefs.getLong("last_check", 0)
        set(v) = prefs.edit().putLong("last_check", v).apply()
}

/** What went wrong, worded for the Settings card. */
class UpdateException(message: String) : IOException(message)

/** A plain HTTP GET; a seam so tests can answer without a network. */
fun interface HttpGet {
    /** Opens [url] with [headers]; redirects are NOT followed (the caller decides). */
    fun open(url: String, headers: Map<String, String>): HttpReply
}

class HttpReply(val code: Int, val location: String?, val length: Long, val body: () -> InputStream, val close: () -> Unit = {})

object UrlConnectionGet : HttpGet {
    override fun open(url: String, headers: Map<String, String>): HttpReply {
        val c = URL(url).openConnection() as HttpURLConnection
        c.instanceFollowRedirects = false
        c.connectTimeout = 15_000
        c.readTimeout = 30_000
        headers.forEach { (k, v) -> c.setRequestProperty(k, v) }
        val code = c.responseCode
        return HttpReply(
            code = code,
            location = c.getHeaderField("Location"),
            length = c.contentLengthLong,
            body = { if (code >= 400) (c.errorStream ?: "".byteInputStream()) else c.inputStream },
            close = { c.disconnect() },
        )
    }
}

/** Reads releases and downloads assets of one private repo with the tester's token. */
class GitHubReleases(
    private val repo: String,
    private val token: String,
    private val http: HttpGet = UrlConnectionGet,
) {
    private val api = "https://api.github.com/repos/$repo"

    private fun headers(accept: String) = mapOf(
        "Authorization" to "Bearer $token",
        "Accept" to accept,
        "X-GitHub-Api-Version" to "2022-11-28",
        "User-Agent" to "island-survival-updater",
    )

    fun releases(): List<ReleaseInfo> {
        val r = http.open("$api/releases?per_page=20", headers("application/vnd.github+json"))
        try {
            check(r.code)
            return UpdateRules.parseReleases(r.body().bufferedReader().use { it.readText() })
        } finally {
            r.close()
        }
    }

    /**
     * Streams one release asset. GitHub answers with a redirect to signed storage, which must be
     * fetched WITHOUT the token (the storage rejects a second form of authorisation).
     */
    fun <T> asset(id: Long, read: (InputStream, Long) -> T): T {
        val first = http.open("$api/releases/assets/$id", headers("application/octet-stream"))
        val reply = if (first.code in 300..399 && first.location != null) {
            first.close()
            http.open(first.location, mapOf("User-Agent" to "island-survival-updater"))
        } else {
            first
        }
        try {
            check(reply.code)
            return reply.body().use { read(it, reply.length) }
        } finally {
            reply.close()
        }
    }

    private fun check(code: Int) {
        when {
            code in 200..299 -> Unit
            code == 401 -> throw UpdateException("Token 無效或已過期，請重新產生一個")
            code == 403 -> throw UpdateException("Token 沒有權限，或暫時被 GitHub 限制了次數")
            code == 404 -> throw UpdateException("找不到 $repo：Token 要能讀取這個 repo")
            else -> throw UpdateException("GitHub 回應 $code，請稍後再試")
        }
    }

    /**
     * Downloads [release]'s APK into [dir], checks it against SHA256SUMS.txt when the release has
     * one, and returns the file. [onProgress] gets 0..1.
     */
    fun download(release: ReleaseInfo, dir: File, onProgress: (Float) -> Unit): File {
        val expected = release.sumsAssetId?.let { id ->
            val sums = asset(id) { s, _ -> s.bufferedReader().readText() }
            UpdateRules.sha256For(sums, release.apkName)
        }
        dir.mkdirs()
        dir.listFiles()?.forEach { it.delete() } // only the newest download is kept
        val out = File(dir, release.apkName)
        val digest = MessageDigest.getInstance("SHA-256")
        asset(release.apkAssetId) { input, length ->
            val total = if (length > 0) length else release.apkSize
            out.outputStream().use { o ->
                val buf = ByteArray(64 * 1024)
                var done = 0L
                while (true) {
                    val n = input.read(buf)
                    if (n < 0) break
                    o.write(buf, 0, n)
                    digest.update(buf, 0, n)
                    done += n
                    if (total > 0) onProgress((done.toFloat() / total).coerceIn(0f, 1f))
                }
            }
        }
        val actual = digest.digest().joinToString("") { "%02x".format(it) }
        if (expected != null && expected != actual) {
            out.delete()
            throw UpdateException("下載的檔案驗證失敗，請重新下載")
        }
        onProgress(1f)
        return out
    }
}

/** Hands a downloaded APK to the system installer. */
object ApkInstaller {
    fun updatesDir(context: Context) = File(context.cacheDir, "updates")

    /** Android 8+ asks once per app to allow "install unknown apps". */
    fun canInstall(context: Context): Boolean = context.packageManager.canRequestPackageInstalls()

    fun openInstallPermission(context: Context) {
        runCatching {
            context.startActivity(
                Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        }
    }

    fun install(context: Context, apk: File) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", apk)
        @Suppress("DEPRECATION")
        val intent = Intent(Intent.ACTION_INSTALL_PACKAGE, uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }
}
