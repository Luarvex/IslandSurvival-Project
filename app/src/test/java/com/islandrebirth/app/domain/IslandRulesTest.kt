package com.islandrebirth.app.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class IslandRulesTest {
    private val hut = PlacedBuilding(1, BuildingType.HUT, 4, 4)
    private val tree = PlacedBuilding(2, BuildingType.PALM, 3, 3)
    private val buildings = listOf(hut, tree)

    @Test
    fun `placement checks bounds, overlap, damage and coins`() {
        val damaged = setOf(Tile(5, 5))
        assertEquals(PlaceCheck.OK, IslandRules.checkPlace(BuildingType.PALM, 3, 4, buildings, damaged, 100))
        assertEquals(PlaceCheck.OUT_OF_BOUNDS, IslandRules.checkPlace(BuildingType.PALM, 6, 4, buildings, damaged, 100))
        assertEquals(PlaceCheck.OUT_OF_BOUNDS, IslandRules.checkPlace(BuildingType.PALM, 2, 4, buildings, damaged, 100))
        assertEquals(PlaceCheck.OUT_OF_BOUNDS, IslandRules.checkPlace(BuildingType.PALM, 0, 0, buildings, damaged, 100))
        assertEquals(PlaceCheck.OCCUPIED, IslandRules.checkPlace(BuildingType.PALM, 4, 4, buildings, damaged, 100))
        assertEquals(PlaceCheck.DAMAGED_TILE, IslandRules.checkPlace(BuildingType.PALM, 5, 5, buildings, damaged, 100))
        assertEquals(PlaceCheck.NOT_ENOUGH_COINS, IslandRules.checkPlace(BuildingType.WELL, 3, 4, buildings, damaged, 100))
        assertEquals(PlaceCheck.NOT_PURCHASABLE, IslandRules.checkPlace(BuildingType.HUT, 3, 4, buildings, damaged, 100))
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
        assertEquals(1, Progression.levelFor(0))
        assertEquals(1, Progression.levelFor(99))
        assertEquals(2, Progression.levelFor(100))
        assertEquals(3, Progression.levelFor(300))
        assertEquals(0.5f, Progression.progress(200), 0.001f)
    }
}
