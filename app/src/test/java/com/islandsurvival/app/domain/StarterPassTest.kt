package com.islandsurvival.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StarterPassTest {
    @Test
    fun `fourteen cells, day 14 gives the exclusive boat`() {
        assertEquals(StarterPass.DAYS, StarterPass.CELLS.size)
        StarterPass.CELLS.forEachIndexed { i, c -> assertEquals(i + 1, c.day) }
        assertTrue(BuildingType.STARTER_BOAT in StarterPass.cell(14)!!.buildings)
        assertFalse(BuildingType.STARTER_BOAT.purchasable)
    }

    @Test
    fun `visible while there is something to earn or claim`() {
        val s = StarterPassState(days = 20, claimed = emptySet(), windowEndMs = 100)
        assertEquals(14, s.opened)
        assertTrue(s.visible(200)) // window over, but cells to claim
        val done = s.copy(claimed = (1..14).toSet())
        assertTrue(done.finished)
        assertFalse(done.visible(50))
        assertFalse(StarterPassState(3, setOf(1, 2, 3), 100).visible(200))
    }
}
