package com.islandsurvival.app.platform

import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.view.View
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.islandsurvival.app.R
import com.islandsurvival.app.domain.BuildingType
import com.islandsurvival.app.domain.DayPhase
import com.islandsurvival.app.domain.PlacedBuilding
import com.islandsurvival.app.domain.Terrain
import com.islandsurvival.app.domain.WorldTile
import com.islandsurvival.app.ui.IslandTheme
import com.islandsurvival.app.ui.IsoCameraState
import com.islandsurvival.app.ui.IsoIslandView
import com.islandsurvival.app.ui.IsoMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/**
 * The home-screen widgets drawn from their real layouts. Every kind, normal and during a
 * session, must lay out; with WIDGET_ART_DIR set it also writes the pictures (the starter island
 * the layouts show before the first snapshot, and the previews in the widget picker).
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class WidgetRenderTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val ctx get() = ApplicationProvider.getApplicationContext<Context>()
    private val out = System.getenv("WIDGET_ART_DIR")?.let(::File)

    private val today = IslandWidget.State("椰子島", level = 12, minutes = 45, goal = 60, streak = 6, hp = 42, maxHp = 50)
    private val focusing = today.copy(focus = IslandWidget.Focus(remainingMs = 18 * 60_000L + 42_000, targetMs = 30 * 60_000L, paused = false))

    private fun save(bmp: Bitmap, name: String) {
        val dir = out ?: return
        dir.mkdirs()
        File(dir, "$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    /** A widget [cols]×[rows] cells as a launcher on a 411-dp phone gives it. */
    private fun draw(kind: IslandWidget.Kind, state: IslandWidget.State, island: Bitmap?, cols: Int, rows: Int, night: Boolean = false, widthDp: Int? = null, compact: Boolean = false): Bitmap {
        val conf = Configuration(ctx.resources.configuration).apply {
            uiMode = (uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or if (night) Configuration.UI_MODE_NIGHT_YES else Configuration.UI_MODE_NIGHT_NO
        }
        val c = ctx.createConfigurationContext(conf)
        val badge = island?.let(WidgetSnapshot::roundBadge)
        val views = IslandWidget.views(c, kind, state, island, badge, elapsedNow = 0, compact = compact)
        val density = c.resources.displayMetrics.density
        val w = ((widthDp ?: (96 * cols - 12)) * density).toInt()
        val h = ((112 * rows - 16) * density).toInt()
        val parent = FrameLayout(c)
        val v = views.apply(c, parent)
        v.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
        v.layout(0, 0, w, h)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        v.draw(android.graphics.Canvas(bmp))
        return bmp
    }

    /** The island screen's map, [w]×[h] dp, as the app would save it. */
    private fun island(grown: Boolean, w: Int = 411, h: Int = 560, phase: DayPhase = DayPhase.DAY): Bitmap {
        val owned = buildSet {
            for (x in 2..6) for (y in 2..6) add(x to y)
            if (grown) {
                for (y in 2..6) add(7 to y)
                for (x in 2..6) add(x to 7)
                add(1 to 3); add(1 to 4); add(1 to 5); add(4 to 1); add(5 to 1)
            }
        }
        val world = (-2..10).flatMap { x ->
            (-2..10).map { y ->
                WorldTile(x, y, com.islandsurvival.app.domain.World.terrainAt(x, y).takeIf { (x to y) !in owned } ?: Terrain.GRASS, owned = (x to y) in owned, damaged = false)
            }
        }
        val buildings = if (grown) listOf(
            PlacedBuilding(1, BuildingType.HUT, 4, 4), PlacedBuilding(2, BuildingType.PALM, 2, 2),
            PlacedBuilding(3, BuildingType.PALM, 7, 6), PlacedBuilding(4, BuildingType.CHERRY, 2, 6),
            PlacedBuilding(5, BuildingType.WELL, 5, 3), PlacedBuilding(6, BuildingType.FLOWERS, 3, 3),
            PlacedBuilding(7, BuildingType.LAMP, 5, 5), PlacedBuilding(8, BuildingType.BENCH, 3, 5),
            PlacedBuilding(9, BuildingType.VEGGIE, 6, 2), PlacedBuilding(10, BuildingType.SUNFLOWER, 1, 4),
            PlacedBuilding(11, BuildingType.PINE, 7, 3), PlacedBuilding(12, BuildingType.MAILBOX, 5, 7),
            PlacedBuilding(13, BuildingType.TENT, 3, 7),
        ) else listOf(PlacedBuilding(1, BuildingType.HUT, 4, 4), PlacedBuilding(2, BuildingType.PALM, 3, 2))
        rule.setContent {
            IslandTheme {
                Box(Modifier.size(w.dp, h.dp)) {
                    IsoIslandView(
                        world = world, buildings = buildings, hp = 42, mode = IsoMode.VIEW, frontier = emptySet(),
                        animate = false, camera = remember { IsoCameraState() }, phase = phase,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }
        // The camera lays out on the first frame and the island draws on the next.
        rule.mainClock.advanceTimeBy(500)
        rule.waitForIdle()
        val view = rule.activity.window.decorView
        val full = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        rule.runOnUiThread { view.draw(android.graphics.Canvas(full)) }
        val d = view.resources.displayMetrics.density
        return Bitmap.createBitmap(full, 0, 0, (w * d).toInt(), (h * d).toInt())
    }

    @Test
    fun `the starter island the widgets show before the first snapshot`() {
        val starter = island(grown = false)
        save(starter, "widget_island_sample")
        save(WidgetSnapshot.roundBadge(starter), "widget_island_badge_sample")
        assertEquals(160, WidgetSnapshot.roundBadge(starter).width)
    }

    @Test
    fun `every widget lays out, today and during a session, light and dark`() {
        val grown = island(grown = true)
        val kinds = listOf(
            Triple(IslandWidget.Kind.ISLAND_SMALL, 2, 2), Triple(IslandWidget.Kind.ISLAND_WIDE, 4, 2),
            Triple(IslandWidget.Kind.ISLAND_LARGE, 4, 3), Triple(IslandWidget.Kind.PROGRESS, 2, 2),
            Triple(IslandWidget.Kind.BUTTON, 2, 1),
        )
        for ((kind, cols, rows) in kinds) {
            for ((state, label) in listOf(today to "today", focusing to "focus")) {
                for (night in listOf(false, true)) {
                    val bmp = draw(kind, state, grown, cols, rows, night)
                    assertTrue(bmp.width > 0)
                    save(bmp, "real_${kind.name.lowercase()}_${label}_${if (night) "night" else "day"}")
                }
            }
        }
        // 今日進度 fills taller spaces too, and an hour or more of focus left still fits the ring.
        val long = today.copy(focus = IslandWidget.Focus(remainingMs = 2 * 3_600_000L + 59 * 60_000L, targetMs = 3 * 3_600_000L, paused = false))
        save(draw(IslandWidget.Kind.PROGRESS, focusing, grown, 2, 3), "real_progress_focus_2x3")
        save(draw(IslandWidget.Kind.PROGRESS, today, grown, 3, 3), "real_progress_today_3x3")
        save(draw(IslandWidget.Kind.PROGRESS, long, grown, 2, 2), "real_progress_long_2x2")
        // 專注按鈕 on a narrow phone: the countdown stays on one line.
        save(draw(IslandWidget.Kind.BUTTON, focusing, grown, 2, 1, widthDp = 150, compact = true), "real_button_focus_narrow")
        save(draw(IslandWidget.Kind.BUTTON, focusing, grown, 2, 1, widthDp = 120, compact = true), "real_button_focus_narrowest")
        // The widget picker's previews.
        save(draw(IslandWidget.Kind.ISLAND_WIDE, today, grown, 4, 2), "widget_preview_island")
        save(draw(IslandWidget.Kind.PROGRESS, today, grown, 2, 2), "widget_preview_progress")
        save(draw(IslandWidget.Kind.BUTTON, today, grown, 2, 1), "widget_preview_button")
    }

    @Test
    fun `the island widget picks its layout by size`() {
        assertEquals(IslandWidget.Kind.ISLAND_SMALL, IslandWidget.islandKindFor(170, 190))
        assertEquals(IslandWidget.Kind.ISLAND_WIDE, IslandWidget.islandKindFor(360, 190))
        assertEquals(IslandWidget.Kind.ISLAND_LARGE, IslandWidget.islandKindFor(360, 300))
        assertEquals(IslandWidget.Kind.ISLAND_SMALL, IslandWidget.islandKindFor(170, 400))
        assertEquals(IslandWidget.Kind.ISLAND_SMALL, IslandWidget.islandKindFor(50, 50))
        assertTrue(R.layout.widget_island_wide != 0)
    }
}
