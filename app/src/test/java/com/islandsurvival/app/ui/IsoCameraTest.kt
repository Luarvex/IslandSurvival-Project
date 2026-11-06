package com.islandsurvival.app.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.IntSize
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class IsoCameraTest {
    private fun camera() = IsoCameraState().apply { viewport = IntSize(1000, 900); reset() }

    @Test
    fun `buttons zoom around the centre within limits`() {
        val c = camera()
        val centre = Offset(500f, 450f)
        val worldAtCentre = (centre - c.pan) / c.scale
        c.zoomBy(1.4f)
        // The point under the screen centre stays under it.
        val after = (centre - c.pan) / c.scale
        assertEquals(worldAtCentre.x, after.x, 0.01f)
        assertEquals(worldAtCentre.y, after.y, 0.01f)
        repeat(20) { c.zoomBy(1.4f) }
        assertEquals(IsoCameraState.MAX_SCALE, c.scale, 0.001f)
        assertFalse(c.canZoomIn)
        repeat(40) { c.zoomBy(1 / 1.4f) }
        assertEquals(IsoCameraState.MIN_SCALE, c.scale, 0.001f)
        assertFalse(c.canZoomOut)
    }

    @Test
    fun `opening a panel keeps the viewed world point and zoom`() {
        val c = camera()
        c.setObstructions(180f, 72f)
        c.pan += Offset(80f, -30f)
        c.zoomBy(1.4f)
        val zoom = c.scale
        val point = (c.visibleCentre - c.pan) / c.scale
        c.setObstructions(180f, 400f)
        assertEquals(Offset(500f, 340f), c.visibleCentre)
        val after = (c.visibleCentre - c.pan) / c.scale
        assertEquals(point.x, after.x, 0.01f)
        assertEquals(point.y, after.y, 0.01f)
        assertEquals(zoom, c.scale, 0.001f)
        c.setObstructions(180f, 72f)
        val folded = (c.visibleCentre - c.pan) / c.scale
        assertEquals(point.x, folded.x, 0.01f)
        assertEquals(point.y, folded.y, 0.01f)
    }

    @Test
    fun `reset and button zoom use the unobstructed map centre`() {
        val c = camera()
        val oldPan = c.pan
        c.setObstructions(180f, 400f)
        c.reset()
        assertEquals(oldPan.y - 110f, c.pan.y, 0.01f)
        val point = (c.visibleCentre - c.pan) / c.scale
        c.zoomBy(1.4f)
        val after = (c.visibleCentre - c.pan) / c.scale
        assertEquals(point.x, after.x, 0.01f)
        assertEquals(point.y, after.y, 0.01f)
    }

    @Test
    fun `recentre restores the default view`() {
        val c = camera()
        val start = c.pan
        c.pan += Offset(300f, -200f)
        c.zoomBy(2f)
        c.reset()
        assertEquals(IsoCameraState.DEFAULT_SCALE, c.scale, 0.001f)
        assertEquals(start, c.pan)
        assertTrue(c.canZoomIn && c.canZoomOut)
    }
}
