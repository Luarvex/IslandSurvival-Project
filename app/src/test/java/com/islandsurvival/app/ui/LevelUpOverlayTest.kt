package com.islandsurvival.app.ui

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import com.islandsurvival.app.domain.LevelRewards
import com.islandsurvival.app.domain.Progression
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class LevelUpOverlayTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun `no new level means no celebration`() {
        assertNull(LevelUpUi.of(0, Progression.xpForLevel(2) - 1))
    }

    @Test
    fun `gifts add up over every level reached`() {
        val ui = LevelUpUi.of(Progression.xpForLevel(4), Progression.xpForLevel(6))!!
        assertEquals(4, ui.from)
        assertEquals(6, ui.to)
        assertEquals(LevelRewards.coins(5) + LevelRewards.coins(6), ui.coins)
        assertEquals(LevelRewards.flags(5) + LevelRewards.flags(6), ui.flags) // Lv5 gives 3
        assertEquals(10, ui.maxHpGain) // +5 at Lv5 and Lv6 (5–20 a level, rising with the level)
        assertEquals(20, ui.hungerGain)
        // With what was actually given: diamonds at Lv5, the extra max HP and hunger cap, the member bonus.
        val gifts = listOf(LevelRewards.gift(5, 1L, true), LevelRewards.gift(6, 1L, true))
        val shown = ui.with(gifts)
        assertEquals(gifts.sumOf { it.coins }, shown.coins)
        assertEquals(LevelRewards.diamonds(5, true), shown.diamonds)
        assertEquals(10 + gifts.sumOf { it.maxHp }, shown.maxHpGain)
        assertEquals(20 + gifts.sumOf { it.hungerCap }, shown.hungerGain)
        assertTrue(shown.member)
    }

    @Test
    fun `celebration shows the level and closes on tap`() {
        var shown by mutableStateOf<LevelUpUi?>(LevelUpUi.of(Progression.xpForLevel(2) - 1, Progression.xpForLevel(2)))
        compose.setContent {
            IslandTheme { shown?.let { LevelUpOverlay(it, onDismiss = { shown = null }) } }
        }
        compose.mainClock.advanceTimeBy(2_000)
        compose.onNodeWithTag("level-up-level", useUnmergedTree = true).assertExists()
        System.getenv("SCREENSHOT_DIR")?.let { dir ->
            val view = compose.activity.window.decorView
            val bmp = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            compose.runOnUiThread { view.draw(android.graphics.Canvas(bmp)) }
            File(dir).mkdirs()
            File(dir, "16_level_up.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
        compose.onNodeWithTag("level-up-ok", useUnmergedTree = true).performClick()
        compose.waitForIdle()
        assertNull(shown)
    }
}
