package com.islandsurvival.app.ui

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The shield in a short window (split screen) with 1.3× text: every button is still reachable. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w320dp-h300dp-mdpi")
class ShieldLayoutTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private fun bigText(content: @androidx.compose.runtime.Composable () -> Unit) {
        org.robolectric.RuntimeEnvironment.setFontScale(1.3f)
        compose.setContent { IslandTheme { content() } }
    }

    @Test
    fun focusShieldButtonsFitOnASmallScreenWithLargeText() {
        bigText {
            ShieldScreen(
                state = ShieldUiState(
                    appLabel = "一個名稱非常長的社群媒體應用程式", appIcon = null,
                    focusRemainingMs = 18 * 60_000L, targetMs = 25 * 60_000L,
                    pausesLeft = 2, pauseBudgetLeftMs = 5 * 60_000L,
                ),
                onClose = {}, onUseAnyway = {}, onOpenIsland = {},
            )
        }
        compose.onNodeWithText("關閉 一個名稱非常長的社群媒體應用程式").assertIsDisplayed()
        compose.onNodeWithTag("shield-use-anyway").assertIsDisplayed().performClick()
        compose.onNodeWithTag("shield-confirm-use").assertIsDisplayed()
        compose.onNodeWithText("回到孤島求生").assertIsDisplayed()
    }

    @Test
    fun sleepShieldButtonsFitOnASmallScreenWithLargeText() {
        bigText {
            SleepShieldScreen(appLabel = "YouTube", window = "23:00–07:00", reward = 30, onHome = {}, onUseAnyway = {})
        }
        compose.onNodeWithText("好，去睡覺").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("仍要使用 YouTube（今晚不領睡眠獎勵）").performScrollTo().assertIsDisplayed()
    }
}
