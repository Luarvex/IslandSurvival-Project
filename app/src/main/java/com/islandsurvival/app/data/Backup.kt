package com.islandsurvival.app.data

import com.islandsurvival.app.domain.tr
import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import org.json.JSONArray
import org.json.JSONObject

/**
 * A save file: every game table plus the settings worth carrying to a new phone, as one JSON
 * document the player keeps wherever they like (no network). Importing replaces the whole save.
 *
 * Older saves import into the current database: columns the file doesn't have get their defaults
 * (every column added by a migration has one) and columns the database no longer has are skipped.
 */
object Backup {
    const val APP = "islandsurvival"
    /** Save files written before the 0.36.0 rename still import. */
    private const val LEGACY_APP = "islandrebirth"
    /**
     * 2 (0.85.0): the history tables ([PACKED]) travel gzipped in "packed". An app that only
     * knows 1 refuses such a save ("please update") instead of reading it without its history.
     */
    const val FORMAT = 2

    /** Game tables, in an order that keeps references valid. */
    val TABLES = listOf("player", "blocked_app", "focus_session", "focus_event", "building", "tile", "ledger", "inventory")

    /**
     * Tables that only grow (every session and every coin earned or spent): a year of daily play
     * is over 2 MB as JSON, the server's limit for a save, and about 0.2 MB gzipped. They are
     * kept whole: achievements and one-time rewards count them from the start. The island itself
     * (tile, building) stays plain: the server reads it for the leaderboard and friends' visits.
     */
    val PACKED = listOf("focus_session", "focus_event", "ledger")

    /** A packed history larger than this when unzipped is refused (a broken or hostile file). */
    private const val MAX_UNPACKED_BYTES = 64L * 1024 * 1024

    /** [tables] (name → rows) gzipped and base64'd, for the "packed" field. */
    fun pack(tables: JSONObject): String {
        val bytes = java.io.ByteArrayOutputStream()
        // GZIPOutputStream writes no timestamp: the same history packs to the same text, so an
        // unchanged island keeps the same fingerprint and isn't uploaded again.
        java.util.zip.GZIPOutputStream(bytes).use { it.write(tables.toString().toByteArray(Charsets.UTF_8)) }
        return java.util.Base64.getEncoder().encodeToString(bytes.toByteArray())
    }

    /** The tables in a "packed" field; null when it can't be read. */
    fun unpack(packed: String): JSONObject? = runCatching {
        val zipped = java.util.Base64.getDecoder().decode(packed)
        val out = java.io.ByteArrayOutputStream()
        java.util.zip.GZIPInputStream(zipped.inputStream()).use { input ->
            val buf = ByteArray(64 * 1024)
            while (true) {
                val n = input.read(buf)
                if (n < 0) break
                out.write(buf, 0, n)
                if (out.size() > MAX_UNPACKED_BYTES) error("too big")
            }
        }
        JSONObject(out.toString(Charsets.UTF_8.name()))
    }.getOrNull()

    /** SharedPreferences carried along. Not "block_state" (live guard state) or "dev" (test tools). */
    private val PREFS = listOf("sleep", "ui")

    /** Keys that describe this phone rather than the game; a new phone sets them up again. */
    private val DEVICE_KEYS = setOf("onboarded")

    sealed interface ImportResult {
        data object Ok : ImportResult
        data class Failed(val reason: String) : ImportResult
    }

    fun export(db: GameDatabase, context: Context, versionName: String, nowMs: Long): String {
        val sql = db.openHelper.readableDatabase
        val tables = JSONObject()
        for (t in TABLES) {
            val rows = JSONArray()
            sql.query("SELECT * FROM `$t`").use { c ->
                while (c.moveToNext()) {
                    val row = JSONObject()
                    for (i in 0 until c.columnCount) {
                        row.put(
                            c.getColumnName(i),
                            when (c.getType(i)) {
                                Cursor.FIELD_TYPE_NULL -> JSONObject.NULL
                                Cursor.FIELD_TYPE_INTEGER -> c.getLong(i)
                                Cursor.FIELD_TYPE_FLOAT -> c.getDouble(i)
                                else -> c.getString(i)
                            },
                        )
                    }
                    rows.put(row)
                }
            }
            tables.put(t, rows)
        }
        val history = JSONObject()
        for (t in PACKED) history.put(t, tables.remove(t))
        val prefs = JSONObject()
        for (name in PREFS) {
            val out = JSONObject()
            context.getSharedPreferences(name, Context.MODE_PRIVATE).all.forEach { (k, v) ->
                if (k in DEVICE_KEYS) return@forEach
                val typed = when (v) {
                    is Boolean -> JSONObject().put("t", "b").put("v", v)
                    is Int -> JSONObject().put("t", "i").put("v", v)
                    is Long -> JSONObject().put("t", "l").put("v", v)
                    is Float -> JSONObject().put("t", "f").put("v", v.toDouble())
                    is String -> JSONObject().put("t", "s").put("v", v)
                    is Set<*> -> JSONObject().put("t", "ss").put("v", JSONArray(v.map { it.toString() }))
                    else -> null
                }
                if (typed != null) out.put(k, typed)
            }
            prefs.put(name, out)
        }
        return JSONObject()
            .put("app", APP)
            .put("format", FORMAT)
            .put("dbVersion", sql.version)
            .put("appVersion", versionName)
            .put("exportedAtMs", nowMs)
            // 島嶼繁榮度 (0.84.0): the server's leaderboard reads it (leaderboard_prosperity.sql).
            .put("prosperity", prosperityOf(tables))
            .put("tables", tables)
            .put("packed", pack(history))
            .put("prefs", prefs)
            .toString()
    }

    /** 島嶼繁榮度 of a save's tables: its buildings and owned tiles ([com.islandsurvival.app.domain.Prosperity]). */
    fun prosperityOf(tables: JSONObject): Int {
        val buildings = tables.optJSONArray("building") ?: JSONArray()
        val types = (0 until buildings.length()).mapNotNull { i ->
            buildings.optJSONObject(i)?.optString("type")?.let { t -> com.islandsurvival.app.domain.BuildingType.entries.firstOrNull { it.name == t } }
        }
        val tiles = tables.optJSONArray("tile") ?: JSONArray()
        val owned = (0 until tiles.length()).count { i ->
            tiles.optJSONObject(i)?.let { r -> r.opt("owned").let { it == true || it == 1 || it == 1L || it == "1" || it == "true" } } == true
        }
        return com.islandsurvival.app.domain.Prosperity.score(types, owned)
    }

    /** Replaces the save with [json]. All or nothing: on any problem the current save is kept. */
    fun import(db: GameDatabase, context: Context, json: String): ImportResult {
        val root = runCatching { JSONObject(json) }.getOrNull() ?: return ImportResult.Failed(tr("這不是孤島求生的存檔", "This isn’t an Island Survival save"))
        if (root.optString("app") !in setOf(APP, LEGACY_APP)) return ImportResult.Failed(tr("這不是孤島求生的存檔", "This isn’t an Island Survival save"))
        if (root.optInt("format", 0) !in 1..FORMAT) return ImportResult.Failed(tr("存檔格式太新，請先更新 App", "This save is from a newer format. Please update the app first"))
        val sql = db.openHelper.writableDatabase
        if (root.optInt("dbVersion", Int.MAX_VALUE) > sql.version) return ImportResult.Failed(tr("存檔來自較新的版本，請先更新 App", "This save is from a newer version. Please update the app first"))
        val tables = root.optJSONObject("tables") ?: return ImportResult.Failed(tr("存檔內容不完整", "This save is incomplete"))
        if ((tables.optJSONArray("player")?.length() ?: 0) == 0) return ImportResult.Failed(tr("存檔內容不完整", "This save is incomplete"))
        // Format 2: the history comes packed; a save that says it has one but can't be read is
        // refused whole, never imported without it.
        if (root.has("packed")) {
            val history = unpack(root.optString("packed")) ?: return ImportResult.Failed(tr("存檔讀取失敗，原本的進度沒有變動", "The save couldn’t be read. Your progress is unchanged"))
            for (t in PACKED) history.optJSONArray(t)?.let { tables.put(t, it) }
        } else if (root.optInt("format", 1) >= 2) {
            return ImportResult.Failed(tr("存檔內容不完整", "This save is incomplete"))
        }

        val ok = runCatching {
            db.runInTransaction(Runnable {
                for (t in TABLES) {
                    val columns = columnsOf(db, t)
                    sql.execSQL("DELETE FROM `$t`")
                    val rows = tables.optJSONArray(t) ?: continue
                    for (r in 0 until rows.length()) {
                        val row = rows.getJSONObject(r)
                        val cv = ContentValues()
                        for (key in row.keys()) {
                            if (key !in columns) continue
                            when (val v = row.get(key)) {
                                JSONObject.NULL -> cv.putNull(key)
                                is Boolean -> cv.put(key, if (v) 1 else 0)
                                is Int -> cv.put(key, v.toLong())
                                is Long -> cv.put(key, v)
                                is Double -> cv.put(key, v)
                                is Number -> cv.put(key, v.toLong())
                                else -> cv.put(key, v.toString())
                            }
                        }
                        sql.insert(t, android.database.sqlite.SQLiteDatabase.CONFLICT_REPLACE, cv)
                    }
                }
            })
        }.isSuccess
        if (!ok) return ImportResult.Failed(tr("存檔讀取失敗，原本的進度沒有變動", "The save couldn’t be read. Your progress is unchanged"))

        val prefs = root.optJSONObject("prefs")
        for (name in PREFS) {
            val p = prefs?.optJSONObject(name) ?: continue
            val keep = context.getSharedPreferences(name, Context.MODE_PRIVATE).all.filterKeys { it in DEVICE_KEYS }
            val e = context.getSharedPreferences(name, Context.MODE_PRIVATE).edit().clear()
            keep.forEach { (k, v) -> if (v is Boolean) e.putBoolean(k, v) }
            for (k in p.keys()) {
                val o = p.optJSONObject(k) ?: continue
                when (o.optString("t")) {
                    "b" -> e.putBoolean(k, o.optBoolean("v"))
                    "i" -> e.putInt(k, o.optInt("v"))
                    "l" -> e.putLong(k, o.optLong("v"))
                    "f" -> e.putFloat(k, o.optDouble("v").toFloat())
                    "s" -> e.putString(k, o.optString("v"))
                    "ss" -> {
                        val a = o.optJSONArray("v") ?: JSONArray()
                        e.putStringSet(k, (0 until a.length()).map { a.getString(it) }.toSet())
                    }
                }
            }
            e.commit()
        }
        return ImportResult.Ok
    }

    private fun columnsOf(db: GameDatabase, table: String): Set<String> {
        val out = mutableSetOf<String>()
        db.openHelper.readableDatabase.query("PRAGMA table_info(`$table`)").use { c ->
            val name = c.getColumnIndexOrThrow("name")
            while (c.moveToNext()) out += c.getString(name)
        }
        return out
    }
}
