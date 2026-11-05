package com.islandsurvival.app.ui

import com.islandsurvival.app.domain.BuildingCategory
import com.islandsurvival.app.domain.BuildingType
import com.islandsurvival.app.domain.Fences
import com.islandsurvival.app.domain.Season
import com.islandsurvival.app.domain.isFloor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SpritesTest {
    @Test
    fun `every standing building has a 12 by 12 sprite drawn only with palette colours`() {
        for (type in BuildingType.entries) {
            if (type.isFloor && FloorTextures.has(type)) continue
            if (Fences.isExtraShape(type)) continue // borrows its fence's art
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
        val byArt = BuildingType.entries.filter { it in Sprites.sprites }.groupBy { Sprites.sprites.getValue(it) }
        val shared = byArt.values.filter { it.size > 1 }
        assertTrue("buildings sharing a sprite: $shared", shared.isEmpty())
    }

    @Test
    fun `every floor lies flat with its own 8 by 8 texture`() {
        val floors = BuildingType.entries.filter { BuildingCategory.of(it) == BuildingCategory.FLOOR }
        assertTrue(floors.size >= 27)
        for (type in floors) {
            val rows = FloorTextures.textures[type]
            assertTrue("missing floor texture for $type", rows != null)
            assertEquals("$type rows", FloorTextures.SIZE, rows!!.size)
            rows.forEachIndexed { i, row ->
                assertEquals("$type row $i", FloorTextures.SIZE, row.length)
                row.forEach { c -> assertTrue("$type uses '$c'", c in Sprites.palette) }
            }
        }
        val shared = floors.groupBy { FloorTextures.textures.getValue(it) }.values.filter { it.size > 1 }
        assertTrue("floors sharing a texture: $shared", shared.isEmpty())
    }

    @Test
    fun `winter has 50 limited buildings, each with its own art`() {
        // The extra fence shapes are the same fence turned, not new buildings.
        val winter = BuildingType.entries.filter { it.season == Season.WINTER && !Fences.isExtraShape(it) }
        assertEquals(50, winter.size)
        assertEquals(15, winter.count { it.premium })
        assertEquals(5, winter.count { it.subscriberOnly })
        assertEquals(30, winter.count { !it.premium && !it.subscriberOnly })
        for (t in winter) assertTrue("$t has no art", t in Sprites.sprites || FloorTextures.has(t))
        // Every fence piece draws from art that exists.
        for (t in BuildingType.entries) Fences.of(t)?.let { assertTrue("$t", it.art in Sprites.sprites) }
    }
}
