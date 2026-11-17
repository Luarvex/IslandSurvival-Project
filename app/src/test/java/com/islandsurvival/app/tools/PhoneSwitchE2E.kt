package com.islandsurvival.app.tools

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.islandsurvival.app.data.Backup
import com.islandsurvival.app.data.GameDatabase
import com.islandsurvival.app.data.GameRepository
import com.islandsurvival.app.domain.BuildingType
import com.islandsurvival.app.domain.Confidence
import com.islandsurvival.app.domain.FocusEngine
import com.islandsurvival.app.domain.ShopItem
import com.islandsurvival.app.domain.TimeReading
import com.islandsurvival.app.domain.Violation
import com.islandsurvival.app.platform.AutoSaveRules
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File
import java.time.LocalDate
import java.time.ZoneId

/**
 * 換手機 end to end (0.85.0), around a real Postgres running docs/supabase's SQL:
 *
 * 1. [phoneA_playsAndSaves] (E2E_DIR set): a fresh phone plays a month through the game's own
 *    code (focus sessions settled, a sealed app used, buildings bought and placed, an item) and
 *    writes the exact upload payload, the save_game arguments and a snapshot of everything.
 * 2. Outside: psql uploads it with public.save_game, then reads the row back as PostgREST does.
 * 3. [phoneB_restoresFromServer] (E2E_SERVER_ROWS set): a blank phone parses that reply the way
 *    CloudClient.fetchSave does, imports it, and must match the snapshot exactly.
 *
 * Skipped unless those variables are set, like the other tools.
 */
@RunWith(RobolectricTestRunner::class)
class PhoneSwitchE2E {
    private val ctx: Context get() = ApplicationProvider.getApplicationContext()
    private val zone = ZoneId.of("Asia/Taipei")
    private val day0 = LocalDate.of(2026, 10, 1)

    private fun freshPhone() {
        GameDatabase.resetForTests()
        ctx.deleteDatabase("island.db")
        for (p in listOf("ui", "sleep", "autosave", "cloud", "island")) ctx.getSharedPreferences(p, Context.MODE_PRIVATE).edit().clear().commit()
    }

    /** Every table's rows (sorted) and the carried preferences: what "the same island" means. */
    private fun snapshot(): JSONObject {
        val db = GameDatabase.get(ctx).openHelper.readableDatabase
        val tables = JSONObject()
        for (t in Backup.TABLES) {
            val rows = mutableListOf<String>()
            db.query("SELECT * FROM `$t`").use { c ->
                while (c.moveToNext()) {
                    val row = JSONObject()
                    for (i in 0 until c.columnCount) row.put(c.getColumnName(i), if (c.isNull(i)) "null" else c.getString(i))
                    rows += row.toString()
                }
            }
            tables.put(t, JSONArray(rows.sorted()))
        }
        val prefs = JSONObject()
        for (p in listOf("ui", "sleep")) {
            val all = ctx.getSharedPreferences(p, Context.MODE_PRIVATE).all.filterKeys { it != "onboarded" }
            prefs.put(p, JSONObject(all.mapValues { it.value.toString() }.toSortedMap()))
        }
        val stats = runBlocking { GameRepository(GameDatabase.get(ctx)).achievementStats() }
        return JSONObject().put("tables", tables).put("prefs", prefs).put("stats", stats.toString())
    }

    @Test
    fun phoneA_playsAndSaves() = runBlocking {
        val dir = System.getenv("E2E_DIR")
        assumeTrue("set E2E_DIR to run", dir != null)
        freshPhone()
        val repo = GameRepository(GameDatabase.get(ctx))
        val start = day0.atTime(8, 0).atZone(zone).toInstant().toEpochMilli()
        repo.ensureInitialized(start)
        ctx.getSharedPreferences("ui", Context.MODE_PRIVATE).edit().putString("palette", "OCEAN").putString("island_name", "測試島").commit()
        ctx.getSharedPreferences("sleep", Context.MODE_PRIVATE).edit().putBoolean("enabled", true).putInt("start", 1380).commit()

        // A month: three 45-minute sessions a day, one in ten with a sealed app opened.
        var boot = 0
        for (d in 0 until 30) {
            val today = day0.plusDays(d.toLong())
            for (k in 0 until 3) {
                val wall = today.atTime(9 + 3 * k, 0).atZone(zone).toInstant().toEpochMilli()
                boot++
                fun at(ms: Long) = TimeReading(wallMs = wall + ms, elapsedMs = 1_000_000L + ms, bootCount = boot)
                val s = FocusEngine.start(45, at(0))
                val id = repo.insertSession(s)
                val done = FocusEngine.normalize(s.copy(id = id), at(46 * 60_000L))
                repo.saveSession(done)
                val violations = if ((d * 3 + k) % 10 == 0) {
                    listOf(Violation("com.instagram.android", wall + 600_000, wall + 660_000, Confidence.HIGH))
                } else emptyList()
                repo.settle(id, violations, true, today, wall + 46 * 60_000L, zone)
            }
            // Spend some of it: a building now and then, placed; an item.
            val evening = today.atTime(21, 0).atZone(zone).toInstant().toEpochMilli()
            if (d % 3 == 0) repo.buyBuilding(BuildingType.PALM, evening, zone = zone)
            if (d % 10 == 0) repo.buyItem(ShopItem.FOCUS_TEA, evening)
        }
        // Place what the bag has on free owned land.
        val db = GameDatabase.get(ctx).dao()
        val free = db.tiles().filter { it.owned }.map { it.x to it.y }.filter { (x, y) -> db.buildings().none { it.x == x && it.y == y } }
        free.take(5).forEach { (x, y) -> repo.placeCollected(BuildingType.PALM, x, y, start + 31L * 86_400_000L) }

        val json = Backup.export(GameDatabase.get(ctx), ctx, "0.85.0", start + 31L * 86_400_000L)
        val stats = repo.achievementStats()
        File(dir!!).mkdirs()
        File(dir, "upload.json").writeText(json)
        File(dir, "args.txt").writeText("${GameDatabase.get(ctx).openHelper.readableDatabase.version} ${stats.level} ${stats.minutes}")
        File(dir, "snapshot.json").writeText(snapshot().toString(2))
        File(dir, "fingerprint.txt").writeText(AutoSaveRules.fingerprint(json))
        println("phone A: ${db.settledSessionsBetween(0, Long.MAX_VALUE).size} sessions, ${db.buildings().size} buildings, " +
            "${AutoSaveRules.megabytes(AutoSaveRules.serverBytes(json))}, level ${stats.level}, ${stats.minutes} min")
    }

    @Test
    fun phoneB_restoresFromServer() = runBlocking {
        val dir = System.getenv("E2E_DIR")
        val rowsFile = System.getenv("E2E_SERVER_ROWS")
        assumeTrue("set E2E_DIR and E2E_SERVER_ROWS to run", dir != null && rowsFile != null)
        freshPhone()
        GameRepository(GameDatabase.get(ctx)).ensureInitialized(System.currentTimeMillis()) // a new phone's starter island

        // The server's reply, read the way CloudClient.fetchSave does.
        val rows = JSONArray(File(rowsFile!!).readText())
        assertEquals(1, rows.length())
        val data = rows.getJSONObject(0).get("data").toString()
        // On a background thread, as GameViewModel.applySave does (Room refuses the main thread).
        val result = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { Backup.import(GameDatabase.get(ctx), ctx, data) }
        assertEquals(Backup.ImportResult.Ok, result)

        val expected = JSONObject(File(dir!!, "snapshot.json").readText())
        val actual = snapshot()
        for (t in Backup.TABLES) {
            assertEquals("table $t", expected.getJSONObject("tables").getJSONArray(t).toString(), actual.getJSONObject("tables").getJSONArray(t).toString())
        }
        assertEquals("prefs", expected.getJSONObject("prefs").toString(), actual.getJSONObject("prefs").toString())
        assertEquals("achievements, level, focus minutes", expected.getString("stats"), actual.getString("stats"))
        // Saved again on phone B, it is the very same save: nothing new to upload.
        val again = Backup.export(GameDatabase.get(ctx), ctx, "0.85.0", 1L)
        assertEquals("fingerprint", File(dir, "fingerprint.txt").readText(), AutoSaveRules.fingerprint(again))
        println("phone B: every table, preference and achievement matches phone A")
    }
}
