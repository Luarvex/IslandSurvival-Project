package com.islandrebirth.app.ui

import com.islandrebirth.app.domain.BuildingType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SpritesTest {
    @Test
    fun `every building has a 12 by 12 sprite drawn only with palette colours`() {
        for (type in BuildingType.entries) {
            val rows = Sprites.sprites[type]
            assertTrue("missing sprite for $type", rows != null)
            assertEquals("$type rows", 12, rows!!.size)
            rows.forEachIndexed { i, row ->
                assertEquals("$type row $i", 12, row.length)
                row.forEach { c -> assertTrue("$type uses '$c'", c == '.' || c in Sprites.palette) }
            }
        }
    }

    @Test
    fun `every building has its own art, no two sprites are the same`() {
        val byArt = BuildingType.entries.groupBy { Sprites.sprites.getValue(it) }
        val shared = byArt.values.filter { it.size > 1 }
        assertTrue("buildings sharing a sprite: $shared", shared.isEmpty())
    }
}
