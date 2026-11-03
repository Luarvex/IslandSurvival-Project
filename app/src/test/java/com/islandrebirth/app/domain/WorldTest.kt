package com.islandrebirth.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WorldTest {
    private val start = IslandRules.allTiles().toSet()

    @Test
    fun `world is 16 by 16 with the start island in the middle`() {
        assertEquals(16, World.SIZE)
        assertEquals(256, World.allTiles().size)
        assertTrue(start.all { World.inWorld(it.x, it.y) && World.isStart(it.x, it.y) })
        // 4 tiles of unexplored land on every side
        assertTrue(World.inWorld(-4, -4) && World.inWorld(11, 11))
    }

    @Test
    fun `terrain is deterministic, grass at the start, beaches on the rim, varied elsewhere`() {
        assertTrue(start.all { World.terrainAt(it.x, it.y) == Terrain.GRASS })
        assertEquals(Terrain.SAND, World.terrainAt(-4, 5))
        assertEquals(Terrain.SAND, World.terrainAt(11, 0))
        val wild = World.allTiles().filter { !World.isStart(it.x, it.y) }.map { World.terrainAt(it.x, it.y) }
        assertTrue(Terrain.FOREST in wild && Terrain.HILL in wild && Terrain.MEADOW in wild)
        assertEquals(World.terrainAt(9, -2), World.terrainAt(9, -2))
    }

    @Test
    fun `frontier is the ring of world tiles touching the territory`() {
        val f = Territory.frontier(start)
        assertEquals(32, f.size) // 8 per side, no corners
        assertTrue(Tile(-1, 0) in f && Tile(8, 7) in f && Tile(3, -1) in f)
        assertTrue(Tile(-1, -1) !in f)
    }

    @Test
    fun `claims need an adjacent world tile and a flag`() {
        assertEquals(ClaimCheck.OK, Territory.checkClaim(Tile(-1, 3), start, 1))
        assertEquals(ClaimCheck.NO_FLAGS, Territory.checkClaim(Tile(-1, 3), start, 0))
        assertEquals(ClaimCheck.NOT_ADJACENT, Territory.checkClaim(Tile(-2, 3), start, 5))
        assertEquals(ClaimCheck.ALREADY_OWNED, Territory.checkClaim(Tile(2, 2), start, 5))
        val edge = (start + Tile(-1, 3) + Tile(-2, 3) + Tile(-3, 3)).toSet()
        assertEquals(ClaimCheck.OK, Territory.checkClaim(Tile(-4, 3), edge, 1))
        assertEquals(ClaimCheck.OUT_OF_WORLD, Territory.checkClaim(Tile(-5, 3), edge + Tile(-4, 3), 1))
    }

    @Test
    fun `buildings go on owned land only`() {
        val land = start + Tile(-1, 3)
        assertEquals(PlaceCheck.OK, IslandRules.checkPlace(BuildingType.PALM, -1, 3, emptyList(), emptySet(), 100, land = land))
        assertEquals(PlaceCheck.OUT_OF_BOUNDS, IslandRules.checkPlace(BuildingType.PALM, -2, 3, emptyList(), emptySet(), 100, land = land))
    }
}
