package com.islandsurvival.app.ui

import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import com.islandsurvival.app.domain.Achievement
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** 1.0.0: the achievements page leads with the next goals and claims everything reached at once. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class AchievementsFlowTest : FlowTestBase("ach_") {

    @Test
    fun nextGoalsAndClaimAll() {
        waitTag("island-map")
        val dao = com.islandsurvival.app.data.GameDatabase.get(ApplicationProvider.getApplicationContext()).dao()
        // Two completed sessions on two mornings, one of them in a study room with apps sealed.
        val day = 86_400_000L
        val morning = java.time.LocalDate.now().minusDays(2).atTime(7, 0).atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
        kotlinx.coroutines.runBlocking {
            listOf(morning, morning + day).forEach { start ->
                val id = dao.insertSession(
                    com.islandsurvival.app.data.FocusSessionEntity(
                        targetMinutes = 70, status = "COMPLETED", wallStartMs = start, elapsedStartMs = 0, bootCount = 0,
                        pausedTotalMs = 0, pauseCount = 0, pauseStartElapsedMs = null, pauseStartWallMs = null, pausesWall = "",
                        endWallMs = start + 70 * 60_000L, activeMsAtEnd = 70 * 60_000L, crossedReboot = false, clockChanged = false,
                        emergencyReason = null, effectiveMinutes = 70, settled = true,
                    ),
                )
                if (start == morning) {
                    dao.insertLedger(com.islandsurvival.app.data.LedgerEntity(currency = "STAT", delta = 0, reason = "SEALED", sessionId = id, idempotencyKey = "stat:sealed:$id", createdAtMs = start))
                    dao.insertLedger(com.islandsurvival.app.data.LedgerEntity(currency = "STAT", delta = 0, reason = "STUDY_ROOM", sessionId = id, idempotencyKey = "stat:room:$id", createdAtMs = start))
                }
            }
        }
        val vm = androidx.lifecycle.ViewModelProvider(rule.activity)[GameViewModel::class.java]
        repeat(100) {
            if (vm.village.stats.morning == 2) return@repeat
            rule.runOnUiThread { vm.refreshDaily() }
            rule.waitForIdle()
            Thread.sleep(100)
        }
        assertTrue("stats: ${vm.village.stats}", vm.village.stats.morning == 2 && vm.village.stats.sealed == 1 && vm.village.stats.studyRoom == 1)
        rule.runOnUiThread { vm.openAchievements() }
        waitTag("ach-next")
        waitTag("claim-all-achievements")
        shot("next")
        val before = kotlinx.coroutines.runBlocking { dao.player()!!.coins }
        rule.onNodeWithTag("claim-all-achievements").performClick()
        waitText("個成就：金幣 +")
        rule.waitUntil(10_000) { rule.onAllNodesWithTag("claim-all-achievements").fetchSemanticsNodes().isEmpty() }
        val claimed = kotlinx.coroutines.runBlocking { dao.ledgerKeysWithPrefix("ach:") }.toSet()
        for (a in listOf(Achievement.MORNING_1, Achievement.SEALED_1, Achievement.ROOM_1, Achievement.LONG_1, Achievement.SESSIONS_1, Achievement.MINUTES_1)) {
            assertTrue("$a not claimed: $claimed", a.key in claimed)
        }
        assertTrue(kotlinx.coroutines.runBlocking { dao.player()!!.coins } > before)
        rule.onNodeWithTag("achievements-list").performScrollToNode(hasTestTag("ach-MORNING_1"))
    }
}
