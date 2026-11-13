package com.islandsurvival.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BondsTest {
    @Test
    fun `levels follow the same table as bonds sql`() {
        // docs/supabase/bonds.sql: bond_level()
        val sql = listOf(0 to 1, 19 to 1, 20 to 2, 59 to 2, 60 to 3, 119 to 3, 120 to 4, 199 to 4, 200 to 5,
            299 to 5, 300 to 6, 419 to 6, 420 to 7, 559 to 7, 560 to 8, 719 to 8, 720 to 9, 899 to 9, 900 to 10, 5000 to 10)
        sql.forEach { (points, level) -> assertEquals("$points", level, BondRules.level(points)) }
        assertEquals(10, BondRules.MAX_LEVEL)
    }

    @Test
    fun `progress, the next level and what is left today`() {
        val b = Bond("f", points = 90, today = 12, claimed = setOf(2))
        assertEquals(3, b.level)
        assertEquals(0.5f, b.progress, 0.001f) // 60 → 120
        assertEquals(30, b.toNext)
        assertEquals(18, b.todayLeft)
        assertEquals(listOf(3), b.unclaimed)
        val top = Bond("f", points = 1200, today = 30, claimed = emptySet())
        assertEquals(1f, top.progress, 0f)
        assertNull(top.toNext)
        assertEquals(0, top.todayLeft)
        assertEquals((2..10).toList(), top.unclaimed)
    }

    @Test
    fun `every level gives something and best friends help more as it grows`() {
        (2..10).forEach { assertTrue("Lv$it", BondRules.reward(it).lines().isNotEmpty()) }
        assertEquals(listOf(3, 3, 4, 4, 4, 5, 5, 5, 5, 5), (1..10).map { BondRules.helpPerDay(it) })
        assertEquals(setOf(BuildingType.FRIEND_BENCH, BuildingType.FRIEND_TREE), BondRules.BUILDINGS)
        assertEquals(5, BondRules.levelOf(BuildingType.FRIEND_BENCH))
        assertEquals(10, BondRules.levelOf(BuildingType.FRIEND_TREE))
        // Only friendship gives them.
        BondRules.BUILDINGS.forEach { assertTrue(it.collectible) }
    }
}

/** The server's rows (org.json needs Android, so Robolectric). */
@org.junit.runner.RunWith(org.robolectric.RobolectricTestRunner::class)
class BondsParseTest {
    @Test
    fun `the server's rows are read`() {
        val json = """[{"friend":"u1","points":75,"level":3,"today":8,"claimed":[2]},{"friend":"u2","points":0,"level":1,"today":0,"claimed":[]},{"points":3}]"""
        val bonds = com.islandsurvival.app.platform.CloudClient.parseBonds(json)
        assertEquals(2, bonds.size)
        assertEquals(Bond("u1", 75, 8, setOf(2)), bonds[0])
        assertEquals(emptySet<Int>(), bonds[1].claimed)
        assertEquals(emptyList<Bond>(), com.islandsurvival.app.platform.CloudClient.parseBonds("not json"))
    }

    @Test
    fun `friendship bonuses grow with the level and never shrink`() {
        assertTrue(BondRules.buff(1).none)
        var last = BondRules.buff(1)
        for (lv in 2..BondRules.MAX_LEVEL) {
            val b = BondRules.buff(lv)
            assertTrue("Lv$lv", b.coinPercent >= last.coinPercent && b.xpPercent >= last.xpPercent && b.extraCasts >= last.extraCasts)
            last = b
        }
        assertEquals(BondBuff(coinPercent = 15, xpPercent = 15, extraCasts = 3), BondRules.buff(10))
        // Every level gives something, and items come too.
        (2..BondRules.MAX_LEVEL).forEach { assertTrue(BondRules.reward(it).lines().size >= 2) }
        assertTrue(BondRules.perk(5)!!.contains("每天釣魚 +1 次"))
    }
}
