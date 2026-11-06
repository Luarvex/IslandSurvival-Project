package com.islandsurvival.app.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

abstract class IslandActionsPreviewFlow : FlowTestBase("preview-") {
    @Test
    fun actionsFocusReturnAndFoldedBuildPanel() {
        waitTag("btn-focus", 30_000)
        rule.onNodeWithTag("btn-build").assertIsDisplayed()
        rule.onNodeWithTag("btn-focus").assertIsDisplayed()
        shot("island")
        tapUntil("btn-focus", "focus-back")
        shot("focus")
        rule.onNodeWithContentDescription("返回").performClick()
        waitTag("btn-build")
        tapUntil("btn-build", "build-done")
        rule.onNodeWithTag("build-done").assertIsDisplayed()
        shot("build")
        rule.onNodeWithTag("sheet-handle").performClick()
        waitTag("build-folded")
        shot("build-folded")
        tapUntil("build-done", "btn-focus")
        rule.onNodeWithTag("btn-focus").assertIsDisplayed()
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class IslandActionsPreviewTest : IslandActionsPreviewFlow()

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w1280dp-h800dp-mdpi")
class IslandActionsTabletPreviewTest : IslandActionsPreviewFlow()
