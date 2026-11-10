package com.islandsurvival.app.ui

import androidx.compose.ui.graphics.toPixelMap
import com.islandsurvival.app.domain.BuildingType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertSame
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class SpritesTest {
    @Test
    fun `each sprite becomes one small cached bitmap with its pixel art`() {
        val rows = Sprites.sprites.getValue(BuildingType.PALM)
        val bmp = Sprites.bitmapOf(BuildingType.PALM)
        assertNotNull(bmp)
        assertEquals(rows.maxOf { it.length }, bmp!!.width)
        assertEquals(rows.size, bmp.height)
        assertSame(bmp, Sprites.bitmapOf(BuildingType.PALM)) // drawn once, then reused
        val pixels = bmp.toPixelMap()
        rows.forEachIndexed { y, row ->
            row.forEachIndexed { x, c ->
                val want = Sprites.palette[c]
                if (want == null) {
                    assertEquals("($x,$y) clear", 0f, pixels[x, y].alpha, 0.01f)
                } else {
                    assertEquals("($x,$y) red", want.red, pixels[x, y].red, 0.02f)
                    assertEquals("($x,$y) green", want.green, pixels[x, y].green, 0.02f)
                    assertEquals("($x,$y) blue", want.blue, pixels[x, y].blue, 0.02f)
                }
            }
        }
    }

    @Test
    fun `every stall has its own 12 by 12 art`() {
        val stalls = BuildingType.entries.filter { com.islandsurvival.app.domain.BuildingCategory.of(it) == com.islandsurvival.app.domain.BuildingCategory.STALL }
        stalls.forEach { t ->
            val rows = Sprites.sprites[t]
            assertNotNull("$t", rows)
            assertEquals("$t", 12, rows!!.size)
            rows.forEach { assertEquals("$t", 12, it.length) }
        }
        assertEquals(stalls.size, stalls.map { Sprites.sprites.getValue(it) }.toSet().size)
    }
}
