package com.islandsurvival.app.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** When the map is drawn from one cached texture, and at which resolution. */
class MapCacheTest {
    @Test
    fun `resolution snaps to steps of root two`() {
        assertEquals(1f, MapCache.resolution(1f, 1000f, 500f, 4096)!!, 1e-4f)
        assertEquals(2f, MapCache.resolution(1.9f, 1000f, 500f, 4096)!!, 1e-4f) // default zoom
        assertEquals(1.4142f, MapCache.resolution(1.3f, 1000f, 500f, 4096)!!, 1e-3f)
        assertEquals(0.5f, MapCache.resolution(0.5f, 1000f, 500f, 4096)!!, 1e-4f)
    }

    @Test
    fun `a texture too big for the phone falls back to drawing what is on screen`() {
        // A 31×31 island on a 1080-px-wide phone is about 2000×1100 world units.
        assertEquals(2f, MapCache.resolution(1.9f, 2030f, 1100f, 4096)!!, 1e-4f) // 4060 px: fits
        assertNull(MapCache.resolution(4.5f, 2030f, 1100f, 4096)) // zoomed right in
        assertNull(MapCache.resolution(1.9f, 2030f, 1100f, 2048)) // low-memory phone
        assertNull(MapCache.resolution(2f, 3000f, 3000f, 8192)) // over ~10 M pixels
    }

    @Test
    fun `nothing to cache before layout`() {
        assertNull(MapCache.resolution(0f, 1000f, 500f, 4096))
        assertNull(MapCache.resolution(1f, 0f, 500f, 4096))
    }

    @Test
    fun `a pinch counts as zooming until it rests a quarter second`() {
        val cam = IsoCameraState().apply {
            viewport = androidx.compose.ui.unit.IntSize(1080, 2000)
            reset()
        }
        org.junit.Assert.assertFalse(cam.zooming())
        cam.zoomBy(1.1f)
        val at = cam.lastZoomNanos
        org.junit.Assert.assertTrue(cam.zooming(at + 100_000_000L))
        org.junit.Assert.assertFalse(cam.zooming(at + IsoCameraState.ZOOM_SETTLE_NANOS + 1))
        cam.zoomBy(1f) // a gesture frame that didn't zoom
        assertEquals(at, cam.lastZoomNanos)
    }
}
