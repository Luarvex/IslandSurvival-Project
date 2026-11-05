package com.islandsurvival.app.data

import androidx.room.testing.MigrationTestHelper
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class MigrationTest {
    @get:Rule
    val helper = MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), GameDatabase::class.java)

    @Test
    fun `v1 to v2 keeps the island and adds daily defaults`() {
        helper.createDatabase("mig.db", 1).apply {
            execSQL(
                "INSERT INTO player (id, xp, hp, coins, createdAtMs, lastDailyBonusDate, focusCoinsDate, focusCoinsToday, " +
                    "emergencyDate, emergencyCountToday, lastDisasterAtMs) VALUES (1, 250, 80, 345, 0, NULL, NULL, 0, NULL, 0, NULL)",
            )
            execSQL("INSERT INTO building (type, x, y, createdAtMs) VALUES ('PALM', 2, 2, 0)")
            close()
        }
        val db = helper.runMigrationsAndValidate("mig.db", 2, true, GameDatabase.MIGRATION_1_2)

        db.query("SELECT coins, xp, dailyGoalMinutes, focusMinutesToday, streakCount, restTickets, streakDate FROM player").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals(345, c.getInt(0))
            assertEquals(250, c.getInt(1))
            assertEquals(60, c.getInt(2))
            assertEquals(0, c.getInt(3))
            assertEquals(0, c.getInt(4))
            assertEquals(1, c.getInt(5))
            assertTrue(c.isNull(6))
        }
        db.query("SELECT COUNT(*) FROM building").use { c -> c.moveToFirst(); assertEquals(1, c.getInt(0)) }
        db.query("SELECT COUNT(*) FROM inventory").use { c -> c.moveToFirst(); assertEquals(0, c.getInt(0)) }
    }

    @Test
    fun `v2 to v3 keeps existing tiles owned and gives three flags`() {
        helper.createDatabase("mig3.db", 2).apply {
            execSQL(
                "INSERT INTO player (id, xp, hp, coins, createdAtMs, lastDailyBonusDate, focusCoinsDate, focusCoinsToday, " +
                    "emergencyDate, emergencyCountToday, lastDisasterAtMs) VALUES (1, 0, 100, 50, 0, NULL, NULL, 0, NULL, 0, NULL)",
            )
            execSQL("INSERT INTO tile (x, y, terrain, damaged) VALUES (2, 3, 'GRASS', 0)")
            close()
        }
        val db = helper.runMigrationsAndValidate("mig3.db", 3, true, GameDatabase.MIGRATION_2_3)
        db.query("SELECT owned FROM tile WHERE x = 2 AND y = 3").use { c -> c.moveToFirst(); assertEquals(1, c.getInt(0)) }
        db.query("SELECT expansionFlags, coins FROM player").use { c ->
            c.moveToFirst()
            assertEquals(3, c.getInt(0))
            assertEquals(50, c.getInt(1))
        }
    }

    @Test
    fun `v3 upgrades to the latest with diamonds, hunger, membership and only owned land`() {
        helper.createDatabase("mig4.db", 3).apply {
            execSQL(
                "INSERT INTO player (id, xp, hp, coins, createdAtMs, lastDailyBonusDate, focusCoinsDate, focusCoinsToday, " +
                    "emergencyDate, emergencyCountToday, lastDisasterAtMs) VALUES (1, 500, 70, 120, 0, NULL, NULL, 0, NULL, 0, NULL)",
            )
            execSQL("INSERT INTO tile (x, y, terrain, damaged, owned) VALUES (3, 3, 'GRASS', 0, 1)")
            execSQL("INSERT INTO tile (x, y, terrain, damaged, owned) VALUES (-4, -4, 'SAND', 0, 0)")
            execSQL("INSERT INTO building (type, x, y, createdAtMs) VALUES ('HUT', 3, 3, 0)")
            close()
        }
        // Opening through Room runs the migration and validates the schema against the entities.
        val ctx = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val db = androidx.room.Room.databaseBuilder(ctx, GameDatabase::class.java, "mig4.db")
            .addMigrations(GameDatabase.MIGRATION_1_2, GameDatabase.MIGRATION_2_3, GameDatabase.MIGRATION_3_4, GameDatabase.MIGRATION_4_5, GameDatabase.MIGRATION_5_6, GameDatabase.MIGRATION_6_7, GameDatabase.MIGRATION_7_8, GameDatabase.MIGRATION_8_9, GameDatabase.MIGRATION_9_10)
            .allowMainThreadQueries()
            .build()
        kotlinx.coroutines.runBlocking {
            val p = db.dao().player()!!
            assertEquals(0, p.diamonds)
            assertEquals(0, p.hunger)
            assertEquals(0L, p.hungerAtMs)
            assertEquals(0L, p.subscriptionUntilMs)
            assertEquals(0, p.coinBoosts)
            assertEquals("", p.buffs)
            assertEquals(120, p.coins)
            assertEquals(70, p.hp)
            val tiles = db.dao().tiles()
            assertEquals(1, tiles.size)
            assertTrue(tiles.single().owned)
            assertEquals(1, db.dao().buildings().size)
        }
        db.close()
    }

    @Test
    fun `v1 upgrades straight to v3`() {
        helper.createDatabase("mig13.db", 1).close()
        helper.runMigrationsAndValidate("mig13.db", 3, true, GameDatabase.MIGRATION_1_2, GameDatabase.MIGRATION_2_3).close()
    }

    @Test
    fun `v6 to v7 keeps buildings and has them all face the usual way`() {
        helper.createDatabase("mig67.db", 6).apply {
            execSQL("INSERT INTO building (type, x, y, createdAtMs) VALUES ('PALM', 3, 3, 0)")
            close()
        }
        val db = helper.runMigrationsAndValidate("mig67.db", 7, true, GameDatabase.MIGRATION_6_7)
        db.query("SELECT type, flipped FROM building").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals("PALM", c.getString(0))
            assertEquals(0, c.getInt(1))
        }
        db.close()
    }

    @Test
    fun `v7 to v8 keeps sessions, untagged`() {
        helper.createDatabase("mig78.db", 7).apply {
            execSQL(
                "INSERT INTO focus_session (targetMinutes, status, wallStartMs, elapsedStartMs, bootCount, pausedTotalMs, " +
                    "pauseCount, pausesWall, crossedReboot, clockChanged, settled, disaster, effectiveMinutes) " +
                    "VALUES (25, 'COMPLETED', 1000, 0, 1, 0, 0, '', 0, 0, 1, 0, 25)",
            )
            close()
        }
        val db = helper.runMigrationsAndValidate("mig78.db", 8, true, GameDatabase.MIGRATION_7_8)
        db.query("SELECT effectiveMinutes, tag FROM focus_session").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals(25, c.getInt(0))
            assertTrue(c.isNull(1))
        }
        db.close()
    }

    @Test
    fun `v8 to v9 keeps the player with an empty till`() {
        helper.createDatabase("mig89.db", 8).apply {
            execSQL(
                "INSERT INTO player (id, xp, hp, coins, createdAtMs, focusCoinsToday, emergencyCountToday) " +
                    "VALUES (1, 500, 40, 321, 0, 0, 0)",
            )
            close()
        }
        val db = helper.runMigrationsAndValidate("mig89.db", 9, true, GameDatabase.MIGRATION_8_9)
        db.query("SELECT coins, harvestCoins FROM player").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals(321, c.getInt(0))
            assertEquals(0, c.getInt(1))
        }
        db.close()
    }

    @Test
    fun `v9 to v10 adds the pass bonuses at zero`() {
        helper.createDatabase("mig910.db", 9).apply {
            execSQL(
                "INSERT INTO player (id, xp, hp, coins, createdAtMs, focusCoinsToday, emergencyCountToday) " +
                    "VALUES (1, 500, 40, 321, 0, 0, 0)",
            )
            close()
        }
        val db = helper.runMigrationsAndValidate("mig910.db", 10, true, GameDatabase.MIGRATION_9_10)
        db.query("SELECT coins, maxHpBonus, hungerCapBonus FROM player").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals(321, c.getInt(0))
            assertEquals(0, c.getInt(1))
            assertEquals(0, c.getInt(2))
        }
        db.close()
    }
}
