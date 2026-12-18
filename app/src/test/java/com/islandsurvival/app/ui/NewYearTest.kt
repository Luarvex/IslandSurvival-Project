package com.islandsurvival.app.ui

import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import com.islandsurvival.app.domain.NewYear2027
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

/** 1.0.15: only on 2027-01-01, only until it has been seen. */
class NewYear2027RulesTest {
    @Test
    fun onlyOnNewYearsDay2027AndOnlyOnce() {
        assertTrue(NewYear2027.show(LocalDate.of(2027, 1, 1), seen = false))
        assertFalse(NewYear2027.show(LocalDate.of(2027, 1, 1), seen = true))
        assertFalse(NewYear2027.show(LocalDate.of(2026, 12, 31), seen = false)) // 跨年 is the 今日 card's
        assertFalse(NewYear2027.show(LocalDate.of(2027, 1, 2), seen = false))
        assertFalse(NewYear2027.show(LocalDate.of(2028, 1, 1), seen = false)) // not every new year
    }
}

/** 1.0.15: the animation counts down, a tap skips to 2027, 迎接 2027 closes it for good. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class NewYearFlowTest : FlowTestBase("newyear_") {
    private val prefs get() = rule.activity.getSharedPreferences("ui", android.content.Context.MODE_PRIVATE)

    @Test
    fun itPlaysOnceOnNewYearsDay() {
        waitTag("island-map")
        val vm = androidx.lifecycle.ViewModelProvider(rule.activity)[GameViewModel::class.java]
        prefs.edit().putBoolean("new_year_2027_seen", false).commit()
        // Not on New Year's Eve.
        rule.runOnUiThread { vm.checkNewYear(LocalDate.of(2026, 12, 31)) }
        rule.waitForIdle()
        assertTrue(rule.onAllNodesWithTag("new-year").fetchSemanticsNodes().isEmpty())

        // The clock goes by hand from here: an idle wait would run the whole countdown at once.
        rule.mainClock.autoAdvance = false
        rule.runOnUiThread {
            vm.checkNewYear(NewYear2027.DAY)
            androidx.compose.runtime.snapshots.Snapshot.sendApplyNotifications()
        }
        rule.waitForIdle()
        rule.mainClock.advanceTimeBy(1_000) // the sky is up, 3 is landing
        assertTrue(rule.onAllNodesWithTag("new-year").fetchSemanticsNodes().isNotEmpty())
        assertTrue(prefs.getBoolean("new_year_2027_seen", false)) // seen as soon as it shows
        assertTrue(rule.onAllNodesWithTag("new-year-count", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty())
        shot("countdown")

        // A tap before the reveal skips straight to 2027.
        rule.onNodeWithTag("new-year").performClick()
        rule.mainClock.advanceTimeBy(300)
        assertTrue(rule.onAllNodesWithTag("new-year-count", useUnmergedTree = true).fetchSemanticsNodes().isEmpty())
        rule.onNodeWithTag("new-year-year", useUnmergedTree = true).assertContentDescriptionEquals("2027")
        rule.mainClock.advanceTimeBy(1_500) // a few fireworks in the air
        shot("2027")
        rule.mainClock.autoAdvance = true
        waitText("新年快樂！")

        rule.onNodeWithTag("new-year-ok", useUnmergedTree = true).performClick()
        rule.waitUntil(5_000) { rule.onAllNodesWithTag("new-year").fetchSemanticsNodes().isEmpty() }
        assertFalse(vm.newYearOpen)

        // Opening the game again that day doesn't bring it back.
        rule.runOnUiThread { vm.checkNewYear(NewYear2027.DAY) }
        rule.waitForIdle()
        assertFalse(vm.newYearOpen)
        assertTrue(rule.onAllNodesWithTag("new-year").fetchSemanticsNodes().isEmpty())
    }
}
