package com.islandsurvival.app.ui

import com.islandsurvival.app.domain.Tile
import com.islandsurvival.app.domain.isAnimal
import com.islandsurvival.app.domain.WalkerRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Islanders step out of their door and walk back in to it (0.60.17). */
class DoorWalksTest {
    private val route = (0..10).map { Tile(it, 0) } // the door is Tile(0, 0)
    private val fisher = WalkerSprite("FISHER", listOf("x"), house = Tile(0, -1))
    private val villager = WalkerSprite("VILLAGER-0", listOf("x"))

    @Test
    fun `the door is a free tile beside the house`() {
        val free = setOf(Tile(5, 6), Tile(6, 5))
        assertEquals(Tile(5, 6), WalkerRules.door(Tile(5, 5), free))
        assertEquals(Tile(6, 5), WalkerRules.door(Tile(5, 5), setOf(Tile(6, 5))))
        assertNull(WalkerRules.door(Tile(5, 5), setOf(Tile(9, 9))))
    }

    @Test
    fun `along and at agree with position`() {
        for (phase in listOf(0f, 0.1f, 0.3f, 0.5f, 0.7f, 0.95f)) {
            val p = WalkerRules.position(route, phase)
            val a = WalkerRules.at(route, WalkerRules.along(route, phase), forward = phase < 0.5f)
            assertEquals(p.first, a.first, 0.001f)
            assertEquals(p.second, a.second, 0.001f)
        }
        // Heading back to the door faces the other way.
        assertTrue(WalkerRules.at(route, 3f, forward = true).third)
        assertFalse(WalkerRules.at(route, 3f, forward = false).third)
    }

    @Test
    fun `someone coming out starts at the door and walks away from it`() {
        val d = DoorWalks()
        d.update(listOf(villager to route), now = 0, animate = true) // the map opens
        d.update(listOf(villager to route, fisher to route), now = 1_000, animate = true)
        assertEquals(0f, d.position(fisher, route, walkT = 0.4f, now = 1_000).first, 0.001f)
        // Four seconds later, one tile out (walks take the same 80 s there and back: 0.25 tile/s here).
        assertEquals(1f, d.position(fisher, route, walkT = 0.4f, now = 5_000).first, 0.05f)
        // Villagers don't use doors: they keep the shared clock.
        assertEquals(WalkerRules.position(route, 0.4f + ("VILLAGER-0".hashCode() and 0xFFFF) / 65_536f).first,
            d.position(villager, route, walkT = 0.4f, now = 2_000).first, 0.001f)
    }

    @Test
    fun `someone going home walks back to the door and goes in`() {
        val d = DoorWalks()
        d.update(listOf(fisher to route), now = 0, animate = true)
        // Seen 4 tiles out on the shared clock (no door start: they were out when the map opened).
        val walkT = 0.2f - ("FISHER".hashCode() and 0xFFFF) / 65_536f
        val seen = d.position(fisher, route, walkT, now = 10_000).first
        d.update(emptyList(), now = 10_000, animate = true)
        val first = d.goingHome(now = 10_000).single()
        assertEquals(seen, first.second.first, 0.05f)
        assertFalse(first.second.third) // facing home
        // At the usual pace (0.25 tile/s on this 10-tile walk): 8 s on, 2 tiles nearer the door;
        // once there, gone inside.
        assertEquals(seen - 2f, d.goingHome(now = 18_000).single().second.first, 0.05f)
        assertTrue(d.goingHome(now = 10_000 + (seen * 4_000).toLong() + 100).isEmpty())
    }

    @Test
    fun `nobody walks in or out when the map opens, or with reduced motion`() {
        val d = DoorWalks()
        d.update(listOf(fisher to route), now = 0, animate = true)
        d.update(emptyList(), now = 1_000, animate = false)
        assertTrue(d.goingHome(now = 1_000).isEmpty())
    }

    @Test
    fun `animals drawn facing left are flipped so they walk forwards`() {
        val left = com.islandsurvival.app.domain.BuildingType.FOX
        val right = com.islandsurvival.app.domain.BuildingType.DUCKLING
        val fox = animalWalker(com.islandsurvival.app.domain.PlacedBuilding(1, left, 2, 2))!!
        val duck = animalWalker(com.islandsurvival.app.domain.PlacedBuilding(2, right, 3, 3))!!
        assertTrue(fox.facesLeft)
        assertFalse(duck.facesLeft)
        assertTrue(critterWalker(com.islandsurvival.app.domain.Critter.CAT).facesLeft)
        assertFalse(critterWalker(com.islandsurvival.app.domain.Critter.CHICKEN).facesLeft)
        // Every buyable animal has a decided direction: its head (eyes, not paws) sits on that side.
        com.islandsurvival.app.domain.BuildingType.entries.filter { it.isAnimal }.forEach { type ->
            val art = ExtraSprites.sprites[type] ?: return@forEach
            val eyes = art.dropLast(2).flatMapIndexed { _, row -> row.withIndex().filter { it.value == 'k' }.map { it.index } }
            if (eyes.isEmpty()) return@forEach
            val mid = (art[0].length - 1) / 2f
            val headLeft = eyes.average() < mid - 0.5
            if (headLeft) assertTrue("$type looks left", type in leftFacingAnimals)
        }
    }
}
