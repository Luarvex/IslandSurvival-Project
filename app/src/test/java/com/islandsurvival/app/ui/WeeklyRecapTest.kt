package com.islandsurvival.app.ui

import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import com.islandsurvival.app.domain.WeekDigest
import com.islandsurvival.app.domain.WeekSession
import com.islandsurvival.app.domain.WeeklyRecaps
import com.islandsurvival.app.platform.RecapImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.time.DayOfWeek
import java.time.LocalDate

class WeeklyRecapRulesTest {
    private val mon = LocalDate.of(2026, 12, 7)

    private fun s(day: Long, min: Int, done: Boolean = true) =
        WeekSession(mon.plusDays(day), done, min, min, 0, 9)

    private fun week(vararg s: WeekSession, placed: Int = 0) = WeekDigest(s.toList(), placed, 0, 60)

    @Test
    fun showsMondayToWednesdayAboutTheWeekBefore() {
        assertTrue(WeeklyRecaps.showing(LocalDate.of(2026, 12, 14))) // Monday
        assertTrue(WeeklyRecaps.showing(LocalDate.of(2026, 12, 16))) // Wednesday
        assertFalse(WeeklyRecaps.showing(LocalDate.of(2026, 12, 17))) // Thursday
        assertEquals(mon, WeeklyRecaps.lastWeek(LocalDate.of(2026, 12, 16)))
    }

    @Test
    fun countsOnlyFinishedSessions() {
        val r = WeeklyRecaps.build(mon, week(s(0, 25), s(0, 50), s(2, 30), s(3, 90, done = false), placed = 4), week(s(0, 50)))!!
        assertEquals(105, r.minutes)
        assertEquals(3, r.sessions)
        assertEquals(2, r.focusDays)
        assertEquals(DayOfWeek.MONDAY, r.bestDay)
        assertEquals(75, r.bestMinutes)
        assertEquals(4, r.placed)
        assertEquals(110, r.changePercent)
        assertEquals("1 小時 45 分", r.hoursText)
    }

    @Test
    fun noFocusNoCardAndNoComparisonWithAnEmptyWeek() {
        assertNull(WeeklyRecaps.build(mon, week(s(1, 30, done = false)), week()))
        assertNull(WeeklyRecaps.build(mon, week(s(1, 30)), week())!!.changePercent)
    }
}

/** 1.0.0: 今日 shows last week's recap; 分享 makes a picture, 收起 puts it away for that week. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class WeeklyRecapFlowTest : FlowTestBase("recap_") {

    @Test
    fun theRecapCardSharesAPictureAndPutsAway() {
        waitTag("island-map")
        val vm = androidx.lifecycle.ViewModelProvider(rule.activity)[GameViewModel::class.java]
        val mon = LocalDate.of(2026, 12, 7)
        val r = WeeklyRecaps.build(
            mon,
            WeekDigest(listOf(WeekSession(mon, true, 50, 50, 0, 9), WeekSession(mon.plusDays(3), true, 120, 120, 0, 20)), 3, 0, 60),
            WeekDigest(listOf(WeekSession(mon.minusDays(5), true, 100, 100, 0, 9)), 0, 0, 60),
        )!!
        rule.runOnUiThread { vm.setRecapForTest(r) }
        tab("today")
        waitTag("recap")
        waitText("2 小時 50 分")
        waitText("比前一週多了 70%，繼續保持！")
        shot("card")

        val image = RecapImage.render(r, "測試島")
        assertEquals(RecapImage.W, image.width)
        assertEquals(RecapImage.H, image.height)
        System.getenv("SCREENSHOT_DIR")?.let { dir ->
            File(dir).mkdirs()
            File(dir, "recap_image.png").outputStream().use { image.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
        }

        rule.onNodeWithTag("recap-dismiss").performClick()
        rule.waitUntil(5_000) { rule.onAllNodesWithTag("recap").fetchSemanticsNodes().isEmpty() }
        val prefs = rule.activity.getSharedPreferences("ui", android.content.Context.MODE_PRIVATE)
        assertEquals("2026-12-07", prefs.getString("recap_dismissed", ""))
    }
}

class HolidaysTest {
    @Test
    fun knowsTheLunarAndSolarHolidays() {
        val h = com.islandsurvival.app.domain.Holidays
        assertEquals("lunar_new_year", h.on(LocalDate.of(2027, 2, 5))?.id) // 除夕
        assertEquals("lunar_new_year", h.on(LocalDate.of(2027, 2, 10))?.id) // 初五
        assertNull(h.on(LocalDate.of(2027, 2, 11)))
        assertEquals("mid_autumn", h.on(LocalDate.of(2028, 10, 3))?.id)
        assertEquals("dragon_boat", h.on(LocalDate.of(2029, 6, 17))?.id)
        assertEquals("christmas", h.on(LocalDate.of(2026, 12, 24))?.id)
        assertEquals("mother", h.on(LocalDate.of(2027, 5, 9))?.id) // 2nd Sunday of May
        assertEquals("newyear", h.on(LocalDate.of(2031, 1, 1))?.id) // solar ones go on after the table
        assertNull(h.on(LocalDate.of(2026, 12, 14)))
        // Every year in the table has all five lunar holidays.
        (2027..h.lastLunarYear).forEach { y -> assertEquals(5, h.forYear(y).count { it.id in setOf("lunar_new_year", "lantern", "dragon_boat", "qixi", "mid_autumn") }) }
    }
}

/** 1.0.0: on a holiday 今日 greets the player; 收起 puts it away until the next one. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class HolidayFlowTest : FlowTestBase("holiday_") {
    @Test
    fun theGreetingShowsAndPutsAway() {
        waitTag("island-map")
        val vm = androidx.lifecycle.ViewModelProvider(rule.activity)[GameViewModel::class.java]
        val xmas = com.islandsurvival.app.domain.Holidays.on(LocalDate.of(2026, 12, 25))!!
        rule.runOnUiThread { vm.setHolidayForTest(xmas) }
        tab("today")
        waitTag("holiday")
        waitText("聖誕快樂")
        shot("card")
        waitTag("holiday-dismiss")
        rule.onNodeWithTag("holiday-dismiss").performClick()
        rule.waitUntil(5_000) { rule.onAllNodesWithTag("holiday").fetchSemanticsNodes().isEmpty() }
        val prefs = rule.activity.getSharedPreferences("ui", android.content.Context.MODE_PRIVATE)
        assertEquals("christmas:2026", prefs.getString("holiday_dismissed", ""))
    }
}

/** 1.0.0: the focus tab says what the sealed apps add, and which most-used app is still missing. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class SealBonusFlowTest : FlowTestBase("seal_") {
    @Test
    fun theFocusTabShowsTheSealBonus() {
        waitTag("island-map")
        val vm = androidx.lifecycle.ViewModelProvider(rule.activity)[GameViewModel::class.java]
        rule.runOnUiThread { vm.setHeavyAppsForTest(listOf("com.google.android.youtube" to "YouTube", "com.instagram.android" to "Instagram")) }
        tab("focus")
        waitText("封印 App 可以拿封印加成：經驗和金幣更多")
        rule.runOnUiThread { vm.setBlocked(com.islandsurvival.app.platform.InstalledApp("com.instagram.android", "Instagram", null, false), true) }
        waitText("封印加成 +2%。再封印 YouTube 加成更高")
        rule.runOnUiThread { vm.setBlocked(com.islandsurvival.app.platform.InstalledApp("com.google.android.youtube", "YouTube", null, false), true) }
        waitText("封印加成 +20%（常用 App 全部封印）！完成時經驗和金幣都提升")
        shot("focus")
    }
}
