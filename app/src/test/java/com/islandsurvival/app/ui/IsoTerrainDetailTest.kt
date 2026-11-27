package com.islandsurvival.app.ui

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import com.islandsurvival.app.domain.BuildingType
import com.islandsurvival.app.domain.PlacedBuilding
import com.islandsurvival.app.domain.Terrain
import com.islandsurvival.app.domain.WorldTile
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Land claimed west or north of the start has negative coordinates, and the terrain details
 * (flowers, meadow dots, bamboo…) pick colours and offsets from them. 0.60.11 crashed on every
 * frame once the player owned a 花田 with a negative x (`petals[(k + x) % 5]` gave index −3).
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class IsoTerrainDetailTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun `owned land of every terrain at negative coordinates draws`() {
        // The 5×5 start, plus a strip west of it (negative x) and north of it (negative y) where
        // each terrain appears several times.
        val start = (2..6).flatMap { x -> (2..6).map { y -> WorldTile(x, y, Terrain.GRASS, owned = true, damaged = false) } }
        val kinds = Terrain.entries
        val west = (-7..1).flatMap { x -> (2..6).map { y -> WorldTile(x, y, kinds[Math.floorMod(x * 5 + y, kinds.size)], owned = true, damaged = false) } }
        val north = (2..6).flatMap { x -> (-7..1).map { y -> WorldTile(x, y, kinds[Math.floorMod(x + y * 3, kinds.size)], owned = true, damaged = false) } }
        val world = start + west + north

        rule.setContent {
            IslandTheme {
                Box(Modifier.size(411.dp, 560.dp)) {
                    IsoIslandView(
                        world = world, buildings = listOf(PlacedBuilding(1, BuildingType.HUT, 4, 4)), hp = 42,
                        mode = IsoMode.VIEW, frontier = emptySet(), animate = false,
                        camera = remember { IsoCameraState() }, modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }
        // The camera lays out on the first frame and the island draws on the next.
        rule.mainClock.advanceTimeBy(500)
        rule.waitForIdle()
        val view = rule.activity.window.decorView
        val bmp = android.graphics.Bitmap.createBitmap(view.width, view.height, android.graphics.Bitmap.Config.ARGB_8888)
        rule.runOnUiThread { view.draw(android.graphics.Canvas(bmp)) }
    }
}
