package com.islandsurvival.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class StallServiceTest {
    private val stalls = listOf(BuildingType.SEAFOOD_STALL, BuildingType.HONEY_STALL)

    @Test
    fun `the till becomes a few customers whose orders add up to it`() {
        for (till in listOf(1, 4, 5, 23, 60, 600)) {
            val orders = StallService.orders(till, stalls, listOf("阿海", "旅人"), Random(till))
            assertTrue(orders.size in 1..StallService.MAX_CUSTOMERS)
            assertEquals(till, orders.sumOf { it.coins })
            orders.forEach { o ->
                assertTrue(o.wants in StallService.menu(o.stall))
                assertEquals(3, o.choices.size)
                assertEquals(3, o.choices.toSet().size)
                assertTrue(o.wants in o.choices)
            }
        }
        assertTrue(StallService.orders(0, stalls, listOf("阿海"), Random(1)).isEmpty())
        assertTrue(StallService.orders(50, emptyList(), listOf("阿海"), Random(1)).isEmpty())
    }

    @Test
    fun `only the right item can earn a tip, and never more than the cap`() {
        val order = StallService.orders(40, stalls, listOf("阿海"), Random(7)).first()
        val wrong = order.choices.first { it != order.wants }
        repeat(50) { assertEquals(0, StallService.tip(order, wrong, Random(it))) }
        val tips = (0 until 200).map { StallService.tip(order, order.wants, Random(it)) }
        assertTrue(tips.any { it > 0 } && tips.any { it == 0 })
        assertTrue(tips.all { it <= StallService.maxTip(order.coins) })
    }
}
