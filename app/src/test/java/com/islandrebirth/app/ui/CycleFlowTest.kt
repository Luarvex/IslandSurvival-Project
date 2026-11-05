package com.islandrebirth.app.ui

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowSystemClock
import java.time.Duration

/** Focus cycles: two 1-minute rounds with a break in between, then the cycle is over. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class CycleFlowTest : FlowTestBase("cycle_") {

    private fun finishOneMinute() {
        ShadowSystemClock.advanceBy(Duration.ofSeconds(20))
        rule.mainClock.advanceTimeBy(1_000)
        ShadowSystemClock.advanceBy(Duration.ofSeconds(45))
        rule.mainClock.advanceTimeBy(1_000)
        waitText("專注完成")
    }

    @Test
    fun twoRoundsWithABreakBetween() {
        waitTag("island-map")
        tab("focus")
        waitTag("btn-start")
        rule.onNodeWithText("1 分（測試）").performClick()
        rule.onNodeWithTag("focus-list").performScrollToNode(hasTestTag("rounds-2"))
        rule.onNodeWithTag("rounds-2").performClick()
        waitText("× 2 輪")
        shot("1_settings")

        rule.onNodeWithTag("btn-start").performClick()
        waitText("第 1 / 2 輪")
        finishOneMinute()
        waitTag("cycle-break")
        waitText("開始第 2 輪")
        shot("2_break")

        rule.onNodeWithTag("next-round").performClick()
        waitText("第 2 / 2 輪")
        finishOneMinute()
        // The last round ends the cycle: no break after it.
        rule.waitUntil(5_000) { rule.onAllNodesWithTag("cycle-break").fetchSemanticsNodes().isEmpty() }
        shot("3_done")
    }
}
