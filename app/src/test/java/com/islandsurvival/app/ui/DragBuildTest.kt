package com.islandsurvival.app.ui

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import com.islandsurvival.app.domain.BuildingType
import com.islandsurvival.app.domain.PlacedBuilding
import com.islandsurvival.app.domain.Terrain
import com.islandsurvival.app.domain.WorldTile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Long-press and drag in build mode moves a building, or places the picked bag building. */
@RunWith(RobolectricTestRunner::class)
class DragBuildTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val world = (0..8).flatMap { x -> (0..8).map { y -> WorldTile(x, y, Terrain.GRASS, owned = true, damaged = false) } }

    /** Where tile (x, y) is on screen, once the camera is laid out. */
    private fun screenOf(camera: IsoCameraState, x: Int, y: Int): Offset {
        val geo = IsoGeometry(camera.viewport.width / IsoCameraState.VIEW_TILES)
        return geo.center(x, y, geo.ownedElev) * camera.scale + camera.pan
    }

    @Test
    fun `long press and drag moves a building, or places one`() {
        var moved: Triple<Long, Int, Int>? = null
        var placed: Pair<Int, Int>? = null
        val camera = IsoCameraState()
        val palm = PlacedBuilding(7, BuildingType.PALM, 4, 4)
        compose.setContent {
            IslandTheme {
                IsoIslandView(
                    world = world,
                    buildings = listOf(palm),
                    hp = 50,
                    mode = IsoMode.BUILD,
                    frontier = emptySet(),
                    animate = false,
                    camera = camera,
                    dragPlaceType = BuildingType.BENCH,
                    onDragPlace = { x, y -> placed = x to y },
                    onDragMove = { b, x, y -> moved = Triple(b.id, x, y) },
                    modifier = Modifier.fillMaxSize().testTag("map"),
                )
            }
        }
        compose.waitForIdle()
        check(camera.scale > 0f) { "camera not laid out: ${camera.viewport}" }
        // A building: long-press it, drag two tiles over, let go.
        compose.onNodeWithTag("map").performTouchInput {
            down(screenOf(camera, 4, 4))
            advanceEventTime(800)
            moveTo(screenOf(camera, 5, 4))
            moveTo(screenOf(camera, 6, 4))
            up()
        }
        compose.waitForIdle()
        assertEquals(Triple(7L, 6, 4), moved)
        assertNull(placed)
        // An empty tile with a bag building picked: it goes where the finger lets go.
        compose.onNodeWithTag("map").performTouchInput {
            down(screenOf(camera, 2, 2))
            advanceEventTime(800)
            moveTo(screenOf(camera, 2, 3))
            up()
        }
        compose.waitForIdle()
        assertEquals(2 to 3, placed)
        // A quick drag (no long press) only pans the map.
        placed = null
        val before = camera.pan
        compose.onNodeWithTag("map").performTouchInput {
            down(screenOf(camera, 2, 2))
            moveTo(screenOf(camera, 2, 2) + Offset(200f, 0f))
            up()
        }
        compose.waitForIdle()
        assertNull(placed)
        assertEquals(true, camera.pan != before)
    }
}
