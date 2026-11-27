package com.islandsurvival.app.ui

import com.islandsurvival.app.domain.DayPhase
import com.islandsurvival.app.platform.Bgm
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MusicChoiceTest {
    private fun t(signIn: Boolean = false, gameOver: Boolean = false, focusing: Boolean = false, tab: Tab = Tab.ISLAND, phase: DayPhase = DayPhase.DAY) =
        MusicChoice.track(signIn, gameOver, focusing, tab, phase)

    @Test
    fun `each screen has its tune`() {
        assertEquals(Bgm.TITLE, t(signIn = true))
        assertEquals(Bgm.ISLAND, t())
        assertEquals(Bgm.ISLAND, t(tab = Tab.TODAY, phase = DayPhase.AFTERNOON))
        assertEquals(Bgm.NIGHT, t(phase = DayPhase.NIGHT))
        assertEquals(Bgm.NIGHT, t(tab = Tab.SETTINGS, phase = DayPhase.LATE_NIGHT))
        assertEquals(Bgm.SHOP, t(tab = Tab.SHOP, phase = DayPhase.NIGHT))
        assertEquals(Bgm.FOCUS, t(tab = Tab.FOCUS))
        assertEquals(Bgm.FOCUS, t(focusing = true, tab = Tab.SHOP))
        assertNull(t(gameOver = true, focusing = true)) // the Game Over jingle plays alone
    }

    @Test
    fun `the focus music is the quietest`() {
        assertEquals(Bgm.FOCUS, Bgm.entries.minBy { it.volume })
    }
}
