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
import androidx.compose.ui.test.onAllNodesWithTag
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

class GuestBackupRulesTest {
    private val day = 24L * 60 * 60 * 1000

    @Test
    fun `asks guests from Lv3, and 之後再說 waits two weeks`() {
        val now = 100 * day
        val rules = com.islandsurvival.app.domain.GuestBackupRules
        assertFalse(rules.show(signedIn = false, cloudConfigured = true, level = 2, snoozedAtMs = 0, nowMs = now))
        assertTrue(rules.show(signedIn = false, cloudConfigured = true, level = 3, snoozedAtMs = 0, nowMs = now))
        assertFalse(rules.show(signedIn = true, cloudConfigured = true, level = 9, snoozedAtMs = 0, nowMs = now))
        assertFalse(rules.show(signedIn = false, cloudConfigured = false, level = 9, snoozedAtMs = 0, nowMs = now))
        assertFalse(rules.show(signedIn = false, cloudConfigured = true, level = 9, snoozedAtMs = now - 13 * day, nowMs = now))
        assertTrue(rules.show(signedIn = false, cloudConfigured = true, level = 9, snoozedAtMs = now - 14 * day, nowMs = now))
    }
}

/** 1.0.0: 今日 asks a guest with an island worth keeping to sign in; 之後再說 hides it. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class GuestBackupFlowTest : FlowTestBase("guest_") {

    @Test
    fun aGuestAtLv3SeesTheBackupCardUntilLater() {
        waitTag("island-map")
        val vm = androidx.lifecycle.ViewModelProvider(rule.activity)[GameViewModel::class.java]
        tab("today")
        rule.waitForIdle()
        assertTrue(rule.onAllNodesWithTag("guest-backup").fetchSemanticsNodes().isEmpty())
        rule.runOnUiThread { vm.setLevelForTest(5) }
        waitTag("guest-backup")
        rule.runOnUiThread { vm.dismissLevelUp(); while (vm.story != null) vm.finishStory() }
        rule.waitForIdle()
        waitText("把島備份到雲端")
        shot("guest_backup")
        rule.onNodeWithTag("guest-backup-later").performClick()
        rule.waitUntil(5_000) { rule.onAllNodesWithTag("guest-backup").fetchSemanticsNodes().isEmpty() }
    }
}
