package com.islandsurvival.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WalkersTest {
    private val square = (0 until 6).flatMap { x -> (0 until 6).map { y -> Tile(x, y) } }.toSet()

    @Test
    fun `islanders and animals come out as the island grows`() {
        // A new island (5×5): only the owner. Then one more villager every 9 tiles, up to 10.
        assertEquals(25, WalkerRules.START_LAND)
        assertEquals(0, WalkerRules.people(25))
        assertEquals(0, WalkerRules.people(33))
        assertEquals(1, WalkerRules.people(34))
        assertEquals(2, WalkerRules.people(43))
        assertEquals(10, WalkerRules.people(500))
        assertEquals(0, WalkerRules.people(9))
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

    @org.junit.Test
    fun `animals set off from their own tile`() {
        val square = (0..5).flatMap { x -> (0..5).map { y -> Tile(x, y) } }.toSet()
        assertEquals(Tile(4, 1), WalkerRules.route(square, seed = 9, start = Tile(4, 1)).first())
        // A start that isn't free to walk on is ignored.
        assertTrue(WalkerRules.route(square, seed = 9, start = Tile(40, 40)).first() in square)
    }

    @org.junit.Test
    fun `new kinds of land appear and bought animals are their own category`() {
        val seen = (-60..60).flatMap { x -> (-60..60).map { y -> World.terrainAt(x, y) } }.toSet()
        assertTrue(seen.containsAll(listOf(Terrain.BAMBOO, Terrain.ROCKY, Terrain.FLOWERS, Terrain.MUSHROOM)))
        assertTrue(BuildingType.SHIBA.isAnimal && !BuildingType.PALM.isAnimal)
        assertEquals(12, BuildingType.entries.count { BuildingCategory.of(it) == BuildingCategory.FUNNY })
        assertEquals(12, BuildingType.entries.count { it.isAnimal })
    }

    @Test
    fun `islanders from houses take turns going home, never all out, and 15 at most`() {
        val day = (0L until 24 * 60).map { 29_000_000L + it }
        // One islander (the hut's) always stays home: a new island has only the owner walking.
        assertTrue(day.all { WalkerRules.islandersOut(1, it).isEmpty() })
        assertEquals(0 to 0, WalkerRules.walking(25, residents = 1, nowMinute = day[0]).let { it.first.size to it.second })
        for (n in listOf(2, 3, 5, 12, 30)) {
            val counts = day.map { WalkerRules.islandersOut(n, it) }
            // Never everyone at once, and over a day each one is both out and home.
            assertTrue(counts.all { it.size < n && it.all { i -> i in 0 until n } })
            assertTrue((0 until n).all { i -> counts.any { i in it } && counts.any { i !in it } })
            // Some minutes some go home: not the same crowd all day.
            assertTrue(counts.map { it.size }.toSet().size > 1 || n == 2)
        }
        // Islanders aren't held to the 10 villagers; with the owner, 15 at most.
        val busy = day.map { WalkerRules.walking(500, residents = 30, nowMinute = it) }
        assertTrue(busy.all { (islanders, villagers) -> 1 + islanders.size + villagers <= WalkerRules.MAX_OUT })
        assertTrue(busy.any { (islanders, _) -> islanders.size > 10 })
        val few = WalkerRules.walking(43, residents = 0, nowMinute = day[0])
        assertEquals(emptyList<Int>() to 2, few)
    }
}
