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

    @Test
    fun `save files from before the rename still import`() = runBlocking {
        val json = JSONObject(Backup.export(db, ctx, "0.35.0", t0)).put("app", "islandrebirth").toString()
        assertEquals(Backup.ImportResult.Ok, Backup.import(db, ctx, json))
    }
}
