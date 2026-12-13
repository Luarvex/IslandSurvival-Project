package com.islandsurvival.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ComebackTest {
    private val d = LocalDate.of(2026, 12, 1)

    @Test
    fun `days away leave out both ends and vacation`() {
        assertEquals(0, ComebackRules.awayDays(d, d.plusDays(1), 0))
        assertEquals(20, ComebackRules.awayDays(d, d.plusDays(21), 0))
        assertEquals(15, ComebackRules.awayDays(d, d.plusDays(21), 5))
    }

    @Test
    fun `due after 20 days, once per 60`() {
        assertFalse(ComebackRules.due(19, null, d))
        assertTrue(ComebackRules.due(20, null, d))
        assertFalse(ComebackRules.due(40, d.minusDays(59), d))
        assertTrue(ComebackRules.due(40, d.minusDays(60), d))
    }

    @Test
    fun `the gift grows with the level and is capped`() {
        val low = ComebackRules.gift(1, 20)
        val high = ComebackRules.gift(60, 20)
        assertTrue(high.coins > low.coins && high.diamonds > low.diamonds && high.restTickets > low.restTickets)
        assertEquals(2_000, ComebackRules.gift(500, 20).coins)
        assertEquals(4, ComebackRules.gift(500, 20).restTickets)
    }

    @Test
    fun `the welcome back buff lifts focus coins and XP`() {
        assertEquals(ComebackRules.BUFF_DAYS * 24, BuffType.WELCOME_BACK.hours)
    }
}
