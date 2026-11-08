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

    @org.junit.Test
    fun `villagers come with land, animals set off from their own tile`() {
        assertEquals(0, WalkerRules.villagers(8))
        assertEquals(1, WalkerRules.villagers(9))
        assertEquals(3, WalkerRules.villagers(33))
        assertEquals(10, WalkerRules.villagers(10_000))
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
}
