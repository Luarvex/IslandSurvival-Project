package com.islandsurvival.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WalkersTest {
    private val square = (0 until 6).flatMap { x -> (0 until 6).map { y -> Tile(x, y) } }.toSet()

    @Test
    fun `islanders and animals come out as the island grows`() {
        assertFalse(WalkerRules.islandersOut(29))
        assertTrue(WalkerRules.islandersOut(30))
        assertTrue(WalkerRules.critters(49).isEmpty())
        assertEquals(listOf(Critter.CHICKEN, Critter.CAT), WalkerRules.critters(50))
        assertEquals(Critter.entries, WalkerRules.critters(500))
        assertTrue(Critter.entries.all { c -> c.art.size == 8 && c.art.all { it.length == 8 } })
        assertEquals(Critter.entries.size, Critter.entries.map { it.art }.toSet().size)
    }

    @Test
    fun `a route steps between neighbouring free tiles and is the same each time`() {
        val r = WalkerRules.route(square, seed = 3)
        assertEquals(r, WalkerRules.route(square, seed = 3))
        assertTrue(r.size in 2..WalkerRules.ROUTE_STEPS + 1)
        assertTrue(r.all { it in square })
        r.zipWithNext().forEach { (a, b) -> assertEquals(1, kotlin.math.abs(a.x - b.x) + kotlin.math.abs(a.y - b.y)) }
        assertEquals(listOf(Tile(2, 2)), WalkerRules.route(setOf(Tile(2, 2)), seed = 1))
        assertTrue(WalkerRules.route(emptySet(), seed = 1).isEmpty())
    }

    @Test
    fun `a walker goes there and back`() {
        val route = listOf(Tile(0, 0), Tile(1, 0), Tile(2, 0))
        assertEquals(Triple(0f, 0f, true), WalkerRules.position(route, 0f))
        val mid = WalkerRules.position(route, 0.25f) // half way out
        assertEquals(1f, mid.first, 0.001f)
        assertTrue(mid.third) // heading +x: right on screen
        val back = WalkerRules.position(route, 0.75f)
        assertEquals(1f, back.first, 0.001f)
        assertFalse(back.third)
    }
}
