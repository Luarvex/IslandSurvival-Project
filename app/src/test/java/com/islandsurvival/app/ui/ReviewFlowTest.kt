package com.islandsurvival.app.ui

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.islandsurvival.app.domain.ReviewRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

class ReviewRulesTest {
    private val day = 24L * 60 * 60 * 1000

    @Test
    fun `asks after three finished sessions, then at most once a week`() {
        val now = 100 * day
        assertFalse(ReviewRules.due(now, 0, 2))
        assertTrue(ReviewRules.due(now, 0, 3))
        assertFalse(ReviewRules.due(now, now - 6 * day, 50))
        assertTrue(ReviewRules.due(now, now - 7 * day, 50))
        // A clock set back doesn't lock it out forever.
        assertTrue(ReviewRules.due(now, now + 3 * day, 50))
    }
}

/** 1.0.0: Google Play's rating card after a good focus session, at most once a week. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class ReviewFlowTest : FlowTestBase("review_") {

    @Test
    fun theRatingCardComesAfterTheThirdSessionAndThenWaitsAWeek() {
        waitTag("island-map")
        val vm = androidx.lifecycle.ViewModelProvider(rule.activity)[GameViewModel::class.java]
        var asked = 0
        rule.runOnUiThread {
            vm.reviewAllowed = { true }
            vm.reviewLauncher = { asked++ }
        }
        fun session() {
            rule.runOnUiThread { vm.skipFocusForTest(30) }
            waitTag("btn-back-island")
            rule.runOnUiThread { vm.dismissLevelUp() }
            rule.onNodeWithTag("btn-back-island").performClick()
            waitTag("island-map")
            rule.waitForIdle()
        }
        session()
        session()
        assertEquals(0, asked)
        session()
        settle { asked == 1 }
        // Within the week: no second card.
        session()
        Thread.sleep(300)
        rule.waitForIdle()
        assertEquals(1, asked)
        // A week later it may ask again.
        ApplicationProvider.getApplicationContext<Context>().getSharedPreferences("ui", Context.MODE_PRIVATE).edit()
            .putLong("review_asked", System.currentTimeMillis() - 8L * 24 * 60 * 60 * 1000).commit()
        session()
        settle { asked == 2 }
    }

    private fun settle(done: () -> Boolean) {
        repeat(200) {
            if (done()) return
            rule.waitForIdle()
            Thread.sleep(50)
        }
        assertTrue("condition not met", done())
    }
}
