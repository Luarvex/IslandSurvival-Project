package com.islandsurvival.app.platform

import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import com.islandsurvival.app.data.GameDatabase
import com.islandsurvival.app.data.GameRepository
import com.islandsurvival.app.domain.FocusSession
import com.islandsurvival.app.domain.FocusStatus
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import android.os.Looper

/** 暫停 and 繼續專注 on the focus notification change the real session. */
@RunWith(RobolectricTestRunner::class)
class FocusActionReceiverTest {
    private val ctx: Context = ApplicationProvider.getApplicationContext()

    @Before
    fun fresh() {
        GameDatabase.resetForTests()
        ctx.deleteDatabase("island.db")
    }

    private fun status(repo: GameRepository): FocusStatus? = runBlocking { repo.activeSession()?.status }

    private fun send(action: String) {
        FocusActionReceiver().onReceive(ctx, Intent(action))
        // The receiver works on a coroutine: let it finish.
        repeat(50) {
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(20)
        }
    }

    @Test
    fun `pause then resume from the notification`() {
        val repo = GameRepository(GameDatabase.get(ctx))
        val now = AndroidTimeSource(ctx).now()
        runBlocking {
            repo.ensureInitialized(now.wallMs)
            repo.insertSession(
                FocusSession(
                    targetMinutes = 25, status = FocusStatus.RUNNING,
                    wallStartMs = now.wallMs, elapsedStartMs = now.elapsedMs, bootCount = now.bootCount,
                ),
            )
        }
        send(FocusLive.ACTION_PAUSE)
        assertEquals(FocusStatus.PAUSED, status(repo))
        send(FocusLive.ACTION_RESUME)
        assertEquals(FocusStatus.RUNNING, status(repo))
    }
}
