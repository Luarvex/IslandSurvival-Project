package com.islandsurvival.app.ui

import android.graphics.Bitmap
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Sale prices on the shop's buttons: each price on one line, never "NT$111" / "8". */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class PriceTextTest {
    @get:Rule
    val rule = createAndroidComposeRule<androidx.activity.ComponentActivity>()

    @Test
    fun narrowButtonsStackTheListPriceAboveAndKeepEachPriceOnOneLine() {
        rule.setContent {
            IslandTheme(dark = true) {
                androidx.compose.material3.Surface {
                // Two packs per row, as in the shop (the diamond packs in the bug report).
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        for ((list, now) in listOf(1490 to 1118, 2990 to 2243)) {
                            Button(onClick = {}, modifier = Modifier.width(150.dp).heightIn(min = 48.dp).testTag("narrow")) { PriceText(list, now) }
                        }
                    }
                    Button(onClick = {}, modifier = Modifier.fillMaxWidth().testTag("wide")) { PriceText(290, 218) }
                    Button(onClick = {}, modifier = Modifier.width(150.dp).testTag("grid")) { PriceText(290, 218, stacked = true) }
                }
                }
            }
        }
        rule.waitForIdle()
        val now = rule.onAllNodesWithTag("price-now", useUnmergedTree = true).fetchSemanticsNodes()
        val list = rule.onAllNodesWithTag("price-list", useUnmergedTree = true).fetchSemanticsNodes()
        assertTrue(now.size == 4 && list.size == 4)
        for (i in 0..3) {
            val n = now[i].boundsInRoot
            val l = list[i].boundsInRoot
            // One line: much wider than tall.
            assertTrue("price-now $i wraps: $n", n.width > n.height * 2)
            assertTrue("price-list $i wraps: $l", l.width > l.height * 2)
            if (i != 2) {
                assertTrue("list price above the sale price on a narrow button", l.bottom <= n.top + 1f)
            } else {
                assertTrue("side by side on a wide button", l.right <= n.left + 1f)
            }
        }
        shot()
    }

    private fun shot() {
        val dir = System.getenv("SCREENSHOT_DIR") ?: return
        val view = rule.activity.window.decorView
        val bmp = Bitmap.createBitmap(view.width, view.height / 3, Bitmap.Config.ARGB_8888)
        rule.runOnUiThread { view.draw(android.graphics.Canvas(bmp)) }
        File(dir).mkdirs()
        File(dir, "price_text.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
