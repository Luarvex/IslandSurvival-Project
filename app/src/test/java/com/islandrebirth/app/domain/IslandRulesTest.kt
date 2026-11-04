package com.islandrebirth.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class IslandRulesTest {
    private val hut = PlacedBuilding(1, BuildingType.HUT, 4, 4)
    private val tree = PlacedBuilding(2, BuildingType.PALM, 3, 3)
    private val buildings = listOf(hut, tree)

    @Test
    fun `placement checks bounds, overlap, damage and coins`() {
        val damaged = setOf(Tile(5, 5))
        assertEquals(PlaceCheck.OK, IslandRules.checkPlace(BuildingType.PALM, 3, 4, buildings, damaged, 100))
        assertEquals(PlaceCheck.OUT_OF_BOUNDS, IslandRules.checkPlace(BuildingType.PALM, 7, 4, buildings, damaged, 100))
        assertEquals(PlaceCheck.OUT_OF_BOUNDS, IslandRules.checkPlace(BuildingType.PALM, 1, 4, buildings, damaged, 100))
        assertEquals(PlaceCheck.OUT_OF_BOUNDS, IslandRules.checkPlace(BuildingType.PALM, 0, 0, buildings, damaged, 100))
        assertEquals(PlaceCheck.OCCUPIED, IslandRules.checkPlace(BuildingType.PALM, 4, 4, buildings, damaged, 100))
        assertEquals(PlaceCheck.DAMAGED_TILE, IslandRules.checkPlace(BuildingType.PALM, 5, 5, buildings, damaged, 100))
        assertEquals(PlaceCheck.NOT_ENOUGH_COINS, IslandRules.checkPlace(BuildingType.WELL, 3, 4, buildings, damaged, 100))
        assertEquals(PlaceCheck.NOT_PURCHASABLE, IslandRules.checkPlace(BuildingType.HUT, 3, 4, buildings, damaged, 100))
    }

    @Test
    fun `premium items cost diamonds and go back to the collection`() {
        assertEquals(PlaceCheck.NOT_ENOUGH_DIAMONDS, IslandRules.checkPlace(BuildingType.UNICORN, 3, 4, buildings, emptySet(), 999, level = 5, diamonds = 29))
        assertEquals(PlaceCheck.OK, IslandRules.checkPlace(BuildingType.UNICORN, 3, 4, buildings, emptySet(), 0, level = 5, diamonds = 30))
        assertEquals(PlaceCheck.LOCKED, IslandRules.checkPlace(BuildingType.UNICORN, 3, 4, buildings, emptySet(), 0, level = 2, diamonds = 999))
        assertTrue(BuildingType.UNICORN.returnsToCollection)
        assertEquals(0, IslandRules.removeRefund(BuildingType.UNICORN))
    }

    @Test
    fun `about fifty buildings unlock gradually up to level 20`() {
        val shop = BuildingType.entries.filter { it.purchasable }
        assertTrue(shop.size in 45..60)
        assertEquals((1..20).toSet(), shop.map { it.unlockLevel }.toSet()) // something new at every level
        assertTrue(shop.all { it.premium == (it.cost == 0) })
        val coinItems = shop.filter { !it.premium }
        assertTrue(coinItems.zipWithNext().all { (a, b) -> a.unlockLevel <= b.unlockLevel })
    }

    @Test
    fun `moving onto own tile or empty tile is fine, onto another building is not`() {
        assertEquals(PlaceCheck.OK, IslandRules.checkMove(tree, 3, 3, buildings, emptySet()))
        assertEquals(PlaceCheck.OK, IslandRules.checkMove(tree, 5, 5, buildings, emptySet()))
        assertEquals(PlaceCheck.OCCUPIED, IslandRules.checkMove(tree, 4, 4, buildings, emptySet()))
    }

    @Test
    fun `hut cannot be removed and refunds are half`() {
        assertEquals(PlaceCheck.NOT_REMOVABLE, IslandRules.checkRemove(hut))
        assertEquals(PlaceCheck.OK, IslandRules.checkRemove(tree))
        assertEquals(10, IslandRules.removeRefund(BuildingType.PALM))
    }

    @Test
    fun `repair requires a damaged tile and coins`() {
        val d = setOf(Tile(1, 1))
        assertEquals(PlaceCheck.OK, IslandRules.checkRepair(Tile(1, 1), d, 50))
        assertEquals(PlaceCheck.NOT_ENOUGH_COINS, IslandRules.checkRepair(Tile(1, 1), d, 49))
        assertEquals(PlaceCheck.NOT_DAMAGED, IslandRules.checkRepair(Tile(2, 2), d, 500))
    }

    @Test
    fun `levels follow the xp curve`() {
        assertEquals(listOf(60, 148, 250, 364, 486), (1..5).map { Progression.xpToNext(it) })
        assertEquals(0, Progression.xpForLevel(1))
        assertEquals(60, Progression.xpForLevel(2))
        assertEquals(822, Progression.xpForLevel(5))
        assertEquals(4617, Progression.xpForLevel(10))
        assertEquals(1, Progression.levelFor(0))
        assertEquals(1, Progression.levelFor(59))
        assertEquals(2, Progression.levelFor(60)) // one 30-minute session
        assertEquals(3, Progression.levelFor(208))
        assertEquals(10, Progression.levelFor(4617))
        assertEquals(0.5f, Progression.progress(134), 0.001f) // halfway from 60 to 208
        // Each level takes longer than the last.
        assertTrue((1..30).zipWithNext().all { (a, b) -> Progression.xpToNext(b) > Progression.xpToNext(a) })
    }
}
