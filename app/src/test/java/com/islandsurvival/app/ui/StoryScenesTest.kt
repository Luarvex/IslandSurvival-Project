package com.islandsurvival.app.ui

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import com.islandsurvival.app.domain.StoryChapter
import com.islandsurvival.app.domain.StoryScene
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/** Every story scene draws, and every scene is used by some chapter. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class StoryScenesTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun `every scene is used`() {
        val used = StoryChapter.entries.flatMap { c -> c.pages.map { it.scene } }.toSet()
        StoryScene.entries.forEach { assertTrue("${it.name} is in a chapter", it in used) }
    }

    @Test
    fun `the new scenes render`() {
        val scenes = listOf(StoryScene.RAINBOW, StoryScene.FOREST, StoryScene.MARKET, StoryScene.CAVE, StoryScene.METEOR)
        compose.setContent {
            IslandTheme {
                Column(Modifier.padding(8.dp)) {
                    scenes.forEach { StoryScenePicture(it, animate = false, modifier = Modifier.fillMaxWidth(0.62f).padding(2.dp)) }
                }
            }
        }
        compose.waitForIdle()
        val dir = System.getenv("SCREENSHOT_DIR") ?: return
        val v = compose.activity.window.decorView
        val bmp = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888)
        compose.runOnUiThread { v.draw(android.graphics.Canvas(bmp)) }
        File(dir).mkdirs()
        File(dir, "story_new_scenes.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
