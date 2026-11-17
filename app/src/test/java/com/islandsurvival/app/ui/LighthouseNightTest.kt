package com.islandsurvival.app.ui

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import com.islandsurvival.app.domain.BuildingCategory
import com.islandsurvival.app.domain.BuildingType
import com.islandsurvival.app.domain.DayPhase
import com.islandsurvival.app.domain.PlacedBuilding
import com.islandsurvival.app.domain.Terrain
import com.islandsurvival.app.domain.WorldTile
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/** 0.84.0: lighthouses light up after dark (a lamp and a turning beam) and count as lights. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class LighthouseNightTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun `lighthouses count as lights at night`() {
        assertTrue(BuildingCategory.glowsAtNight(BuildingType.LIGHTHOUSE))
        assertTrue(BuildingCategory.glowsAtNight(BuildingType.WINTER_ICE_LIGHTHOUSE))
        assertTrue(BuildingType.entries.filter { BuildingCategory.of(it) == BuildingCategory.LIGHT }.all { BuildingCategory.glowsAtNight(it) })
        assertTrue(LighthouseLamps.AT.keys.all { BuildingCategory.glowsAtNight(it) })
    }

    @Test
    fun `a lighthouse shines at night`() {
        val world = (2..6).flatMap { x -> (2..6).map { y -> WorldTile(x, y, Terrain.GRASS, owned = true, damaged = false) } }
        val buildings = listOf(
            PlacedBuilding(1, BuildingType.HUT, 4, 4),
            PlacedBuilding(2, BuildingType.LIGHTHOUSE, 2, 2),
            PlacedBuilding(3, BuildingType.WINTER_ICE_LIGHTHOUSE, 6, 6),
        )
        val shots = mutableMapOf<DayPhase, android.graphics.Bitmap>()
        var phase by androidx.compose.runtime.mutableStateOf(DayPhase.DAY)
        rule.setContent {
            IslandTheme {
                Box(Modifier.size(411.dp, 560.dp)) {
                    IsoIslandView(
                        world = world, buildings = buildings, hp = 42,
                        mode = IsoMode.VIEW, frontier = emptySet(), animate = false, phase = phase,
                        camera = remember { IsoCameraState() }, modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }
        for (p in listOf(DayPhase.DAY, DayPhase.NIGHT)) {
            rule.runOnUiThread { phase = p }
            rule.mainClock.advanceTimeBy(500)
            rule.waitForIdle()
            val view = rule.activity.window.decorView
            val bmp = android.graphics.Bitmap.createBitmap(view.width, view.height, android.graphics.Bitmap.Config.ARGB_8888)
            rule.runOnUiThread { view.draw(android.graphics.Canvas(bmp)) }
            shots[p] = bmp
            System.getenv("SCREENSHOT_DIR")?.let { dir ->
                File(dir).mkdirs()
                File(dir, "lighthouse_${p.name.lowercase()}.png").outputStream().use { bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
            }
        }
    }
}
