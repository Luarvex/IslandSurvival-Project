package com.islandsurvival.app.ui

import com.islandsurvival.app.domain.BuildingCategory
import com.islandsurvival.app.domain.BuildingType
import com.islandsurvival.app.domain.FocusEngine
import com.islandsurvival.app.domain.FocusRules
import com.islandsurvival.app.domain.TimeReading
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 0.83.5: the pause button says why it can't be used, and the build menu lists every piece in the bag. */
class PauseAndPaletteTest {
    private fun at(ms: Long) = TimeReading(wallMs = 1_800_000_000_000L + ms, elapsedMs = 50_000L + ms, bootCount = 3)

    @Test
    fun `a pause left to run out uses the whole budget, and the button says so`() {
        var s = FocusEngine.start(45, at(0))
        assertEquals("暫停（剩 2 次・05:00）", pauseLabel(s))
        s = FocusEngine.pause(s, at(60_000))
        // Left paused past the budget: it resumes by itself with one pause still counted as left.
        s = FocusEngine.normalize(s, at(60_000 + FocusRules.PAUSE_BUDGET_MS + 30_000))
        assertEquals(1, FocusRules.MAX_PAUSES - s.pauseCount)
        assertFalse(FocusEngine.canPause(s))
        assertEquals("暫停時間用完了（共 5 分鐘）", pauseLabel(s))
    }

    @Test
    fun `a short pause leaves the rest of the budget for the next`() {
        var s = FocusEngine.start(45, at(0))
        s = FocusEngine.pause(s, at(60_000))
        s = FocusEngine.resume(s, at(60_000 + 90_000))
        assertTrue(FocusEngine.canPause(s))
        assertEquals("暫停（剩 1 次・03:30）", pauseLabel(s))
        s = FocusEngine.pause(s, at(200_000))
        s = FocusEngine.resume(s, at(230_000))
        assertEquals("暫停次數用完了", pauseLabel(s))
    }

    @Test
    fun `the build menu shows earned pieces the shop doesn't sell`() {
        val shell = BuildingType.SHELL
        assertFalse(shell.purchasable)
        // The shop's rule leaves it out; the build menu's doesn't.
        assertFalse(BuildingFilter.All.matches(shell))
        assertTrue(BuildingFilter.All.matchesOwned(shell))
        val collectibles = BuildingFilter.Category(BuildingCategory.COLLECTIBLE)
        assertTrue(collectibles in BuildingFilter.PALETTE)
        assertFalse(collectibles in BuildingFilter.ALL)
        assertTrue(collectibles.matchesOwned(shell))
        assertTrue(collectibles.matchesOwned(BuildingType.FRIEND_TREE))
        assertFalse(collectibles.matchesOwned(BuildingType.PALM))
        // Everything sold still matches the same way in both.
        BuildingType.entries.filter { it.purchasable }.forEach { t ->
            BuildingFilter.PALETTE.filter { it in BuildingFilter.ALL }.forEach { f ->
                assertEquals("$f $t", f.matches(t), f.matchesOwned(t))
            }
        }
    }
}
