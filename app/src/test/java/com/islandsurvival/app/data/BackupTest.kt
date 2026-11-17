package com.islandsurvival.app.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.islandsurvival.app.domain.BuildingType
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class BackupTest {
    private val ctx: Context = ApplicationProvider.getApplicationContext()
    private lateinit var db: GameDatabase
    private lateinit var repo: GameRepository
    private val t0 = 1_800_000_000_000L

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(ctx, GameDatabase::class.java).allowMainThreadQueries().build()
        repo = GameRepository(db)
        runBlocking { repo.ensureInitialized(t0) }
        ctx.getSharedPreferences("ui", Context.MODE_PRIVATE).edit().clear().putBoolean("onboarded", true).commit()
        ctx.getSharedPreferences("sleep", Context.MODE_PRIVATE).edit().clear().commit()
    }

    @After
    fun tearDown() = db.close()

    @Test
    fun `a save file brings the island back exactly`() = runBlocking {
        val dao = db.dao()
        dao.updatePlayer(dao.player()!!.copy(coins = 1234, diamonds = 7, xp = 900, streakCount = 4))
        val tile = dao.tiles().first { it.owned }
        dao.insertBuilding(BuildingEntity(type = BuildingType.PALM.name, x = tile.x, y = tile.y, createdAtMs = t0))
        ctx.getSharedPreferences("ui", Context.MODE_PRIVATE).edit().putString("palette", "OCEAN").commit()
        ctx.getSharedPreferences("sleep", Context.MODE_PRIVATE).edit().putBoolean("enabled", true).putInt("start", 1380).commit()

        val buildingsBefore = dao.buildings().map { it.type }.sorted()
        assertTrue(BuildingType.PALM.name in buildingsBefore) // the hut is there from the start too
        val json = Backup.export(db, ctx, "0.24.0", t0)
        val root = JSONObject(json)
        assertEquals(Backup.APP, root.getString("app"))
        // 島嶼繁榮度 rides along for the server's leaderboard (0.84.0): the palm and the land.
        val owned = dao.tiles().count { it.owned }
        assertEquals(com.islandsurvival.app.domain.Prosperity.score(listOf(BuildingType.PALM), owned), root.getInt("prosperity"))
        assertTrue(root.getInt("prosperity") > owned * com.islandsurvival.app.domain.Prosperity.LAND_POINTS)
        // The first-launch setup belongs to the phone, not the save.
        assertFalse(root.getJSONObject("prefs").getJSONObject("ui").has("onboarded"))

        // Play on, then go back to the save.
        dao.updatePlayer(dao.player()!!.copy(coins = 5, diamonds = 0, xp = 0, streakCount = 0))
        dao.buildings().forEach { dao.deleteBuilding(it.id) }
        ctx.getSharedPreferences("ui", Context.MODE_PRIVATE).edit().putString("palette", "AMBER").commit()

        assertEquals(Backup.ImportResult.Ok, Backup.import(db, ctx, json))
        val p = dao.player()!!
        assertEquals(1234, p.coins)
        assertEquals(7, p.diamonds)
        assertEquals(900, p.xp)
        assertEquals(4, p.streakCount)
        assertEquals(buildingsBefore, dao.buildings().map { it.type }.sorted())
        assertEquals(1234, repo.player.first().coins) // observers see the new save
        assertEquals("OCEAN", ctx.getSharedPreferences("ui", Context.MODE_PRIVATE).getString("palette", null))
        assertEquals(1380, ctx.getSharedPreferences("sleep", Context.MODE_PRIVATE).getInt("start", 0))
        assertTrue(ctx.getSharedPreferences("ui", Context.MODE_PRIVATE).getBoolean("onboarded", false))
    }

    @Test
    fun `a broken or foreign file leaves the save alone`() = runBlocking {
        val dao = db.dao()
        dao.updatePlayer(dao.player()!!.copy(coins = 42))
        assertTrue(Backup.import(db, ctx, "not json") is Backup.ImportResult.Failed)
        assertTrue(Backup.import(db, ctx, """{"app":"other"}""") is Backup.ImportResult.Failed)
        val newer = JSONObject(Backup.export(db, ctx, "9.9", t0)).put("dbVersion", 999).toString()
        assertTrue(Backup.import(db, ctx, newer) is Backup.ImportResult.Failed)
        // A row that can't be written rolls the whole import back.
        val bad = JSONObject(Backup.export(db, ctx, "0.24.0", t0))
        bad.getJSONObject("tables").getJSONArray("building").put(JSONObject().put("type", JSONObject.NULL))
        bad.getJSONObject("tables").getJSONArray("player").getJSONObject(0).put("coins", 1)
        assertTrue(Backup.import(db, ctx, bad.toString()) is Backup.ImportResult.Failed)
        assertEquals(42, dao.player()!!.coins)
    }

    @Test
    fun `columns a save doesn't have get their defaults`() = runBlocking {
        val json = JSONObject(Backup.export(db, ctx, "0.24.0", t0))
        val b = JSONObject().put("id", 1).put("type", BuildingType.PALM.name).put("x", 0).put("y", 0).put("createdAtMs", t0)
        json.getJSONObject("tables").put("building", org.json.JSONArray().put(b)) // no "flipped"
        assertEquals(Backup.ImportResult.Ok, Backup.import(db, ctx, json.toString()))
        assertEquals(false, db.dao().buildings().single().flipped)
    }

    /** A year-like history: settled sessions, their ledger rows and a violation. */
    private suspend fun playSomeHistory(days: Int) {
        val dao = db.dao()
        for (d in 0 until days) {
            val start = t0 + d * 86_400_000L
            val id = dao.insertSession(
                FocusSessionEntity(
                    targetMinutes = 45, status = "COMPLETED", wallStartMs = start, elapsedStartMs = 0, bootCount = 1,
                    pausedTotalMs = 0, pauseCount = 0, pauseStartElapsedMs = null, pauseStartWallMs = null, pausesWall = "",
                    endWallMs = start + 2_700_000, activeMsAtEnd = 2_700_000, crossedReboot = false, clockChanged = false,
                    emergencyReason = null, settled = true, effectiveMinutes = 45, xpGained = 120, coinsGained = 300, hpDelta = 4,
                    notes = "今日首次完成：HP +10\n島嶼繁榮加成：金幣 +10%",
                ),
            )
            for (cur in listOf("XP", "COINS", "HP")) {
                dao.insertLedger(LedgerEntity(currency = cur, delta = 100, reason = "COMPLETED", sessionId = id, idempotencyKey = "settle:$id:$cur", createdAtMs = start))
            }
            if (d % 7 == 0) dao.insertEvent(FocusEventEntity(sessionId = id, type = "VIOLATION", packageName = "com.instagram.android", startMs = start, endMs = start + 30_000, confidence = "HIGH"))
        }
    }

    @Test
    fun `the history travels packed and comes back whole`() = runBlocking {
        playSomeHistory(60)
        val dao = db.dao()
        val sessions = dao.settledSessionsBetween(0, Long.MAX_VALUE).size
        val ledger = dao.ledgerKeysWithPrefix("settle:").sorted()
        suspend fun allEvents() = dao.settledSessionsBetween(0, Long.MAX_VALUE).sumOf { dao.events(it.id).size }
        val events = allEvents()
        assertEquals(9, events) // days 0, 7, … 56
        val json = Backup.export(db, ctx, "0.85.0", t0)
        val root = JSONObject(json)
        assertEquals(Backup.FORMAT, root.getInt("format"))
        // Packed, not plain; the island itself stays readable for the server.
        Backup.PACKED.forEach { assertFalse(it, root.getJSONObject("tables").has(it)) }
        assertTrue(root.getJSONObject("tables").has("tile") && root.getJSONObject("tables").has("building"))
        assertEquals(60, Backup.unpack(root.getString("packed"))!!.getJSONArray("focus_session").length())
        // The same island packs to the same text: unchanged, it isn't uploaded again.
        assertEquals(
            com.islandsurvival.app.platform.AutoSaveRules.fingerprint(json),
            com.islandsurvival.app.platform.AutoSaveRules.fingerprint(Backup.export(db, ctx, "0.85.0", t0 + 999)),
        )

        // Lose it all, then load the save: every session, ledger row and violation is back.
        db.clearAllTables()
        assertEquals(Backup.ImportResult.Ok, Backup.import(db, ctx, json))
        assertEquals(sessions, dao.settledSessionsBetween(0, Long.MAX_VALUE).size)
        assertEquals(ledger, dao.ledgerKeysWithPrefix("settle:").sorted())
        assertEquals(60 * 45, dao.completedMinutes())
        assertEquals(events, allEvents())
    }

    @Test
    fun `packing makes a long history several times smaller`() = runBlocking {
        playSomeHistory(365)
        val packed = JSONObject(Backup.export(db, ctx, "0.85.0", t0))
        val plain = JSONObject(packed.toString())
        val history = Backup.unpack(plain.getString("packed"))!!
        Backup.PACKED.forEach { plain.getJSONObject("tables").put(it, history.getJSONArray(it)) }
        plain.remove("packed")
        val packedBytes = com.islandsurvival.app.platform.AutoSaveRules.serverBytes(packed.toString())
        val plainBytes = com.islandsurvival.app.platform.AutoSaveRules.serverBytes(plain.toString())
        assertTrue("$packedBytes vs $plainBytes", packedBytes * 5 < plainBytes)
    }

    @Test
    fun `saves from before packing still import, and broken packing is refused whole`() = runBlocking {
        playSomeHistory(3)
        val dao = db.dao()
        // A format 1 save (0.84 and older): everything plain.
        val root = JSONObject(Backup.export(db, ctx, "0.84.2", t0))
        val history = Backup.unpack(root.getString("packed"))!!
        Backup.PACKED.forEach { root.getJSONObject("tables").put(it, history.getJSONArray(it)) }
        root.remove("packed")
        root.put("format", 1)
        db.clearAllTables()
        assertEquals(Backup.ImportResult.Ok, Backup.import(db, ctx, root.toString()))
        assertEquals(3, dao.settledSessionsBetween(0, Long.MAX_VALUE).size)

        // Packing that can't be read, or a format 2 save without it: refused, nothing changes.
        dao.updatePlayer(dao.player()!!.copy(coins = 77))
        val broken = JSONObject(Backup.export(db, ctx, "0.85.0", t0)).put("packed", "not base64 gzip")
        assertTrue(Backup.import(db, ctx, broken.toString()) is Backup.ImportResult.Failed)
        val missing = JSONObject(Backup.export(db, ctx, "0.85.0", t0)).apply { remove("packed") }
        assertTrue(Backup.import(db, ctx, missing.toString()) is Backup.ImportResult.Failed)
        assertEquals(77, dao.player()!!.coins)
        assertEquals(3, dao.settledSessionsBetween(0, Long.MAX_VALUE).size)
        // An app that only knows format 1 would refuse this save rather than drop its history.
        assertEquals(2, JSONObject(Backup.export(db, ctx, "0.85.0", t0)).getInt("format"))
    }

    @Test
    fun `save files from before the rename still import`() = runBlocking {
        val json = JSONObject(Backup.export(db, ctx, "0.35.0", t0)).put("app", "islandrebirth").toString()
        assertEquals(Backup.ImportResult.Ok, Backup.import(db, ctx, json))
    }
}
