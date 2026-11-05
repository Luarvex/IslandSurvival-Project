package com.islandsurvival.app.ui

import androidx.compose.ui.geometry.Offset
import com.islandsurvival.app.domain.Tile
import org.junit.Assert.assertEquals
import org.junit.Test

class IsoGeometryTest {
    private val geo = IsoGeometry(40f)

    @Test
    fun `tapping a tile centre maps back to that tile on both layers`() {
        for (t in (-30..30).flatMap { x -> (-30..30).map { y -> Tile(x, y) } }) {
            assertEquals(t, geo.tileAt(geo.center(t.x, t.y, geo.ownedElev), geo.ownedElev))
            assertEquals(t, geo.tileAt(geo.center(t.x, t.y, 0f), 0f))
        }
    }

    @Test
    fun `points inside the diamond near its corners stay on the tile`() {
        val c = geo.center(3, 5, 0f)
        val w = geo.w
        listOf(
            Offset(0f, -w / 4f * 0.8f), Offset(w / 2f * 0.8f, 0f),
            Offset(0f, w / 4f * 0.8f), Offset(-w / 2f * 0.8f, 0f),
        ).forEach { d -> assertEquals(Tile(3, 5), geo.tileAt(c + d, 0f)) }
        // Just past the upper-right edge is the neighbour (x, y − 1).
        assertEquals(Tile(3, 4), geo.tileAt(c + Offset(w / 2f * 1.2f, -w / 8f), 0f))
        // Just past the lower-right edge is the neighbour (x + 1, y).
        assertEquals(Tile(4, 5), geo.tileAt(c + Offset(w / 2f * 1.2f, w / 8f), 0f))
    }
}
