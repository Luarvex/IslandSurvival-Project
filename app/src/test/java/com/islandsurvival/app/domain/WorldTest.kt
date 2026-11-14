package com.islandsurvival.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WorldTest {
    private val start = IslandRules.allTiles().toSet()

    @Test
    fun `the start is a 5 by 5 island centred on the hut`() {
        assertEquals(25, start.size)
        assertEquals((2..6).toSet(), start.map { it.x }.toSet())
        assertEquals((2..6).toSet(), start.map { it.y }.toSet())
        assertTrue(IslandRules.HUT_START in start)
        assertTrue(start.all { World.isStart(it.x, it.y) })
    }

    @Test
    fun `terrain is deterministic, grass at the start, varied elsewhere and far away`() {
        assertTrue(start.all { World.terrainAt(it.x, it.y) == Terrain.GRASS })
        val wild = (-40..40).flatMap { x -> (-40..40).map { y -> World.terrainAt(x, y) } }
        assertTrue(Terrain.entries.all { it in wild })
        assertEquals(World.terrainAt(9, -2), World.terrainAt(9, -2))
        assertEquals(World.terrainAt(-1000, 5000), World.terrainAt(-1000, 5000))
    }

    @Test
    fun `frontier is the ring of tiles touching the territory`() {
        val f = Territory.frontier(start)
        assertEquals(20, f.size) // 5 per side, no corners
        assertTrue(Tile(1, 2) in f && Tile(7, 6) in f && Tile(4, 1) in f && Tile(4, 7) in f)
        assertTrue(Tile(1, 1) !in f)
    }

    @Test
    fun `claims need an adjacent tile and a flag, and the world has no edge`() {
        assertEquals(ClaimCheck.OK, Territory.checkClaim(Tile(1, 4), start, 1))
        assertEquals(ClaimCheck.NO_FLAGS, Territory.checkClaim(Tile(1, 4), start, 0))
        assertEquals(ClaimCheck.NOT_ADJACENT, Territory.checkClaim(Tile(0, 4), start, 5))
        assertEquals(ClaimCheck.ALREADY_OWNED, Territory.checkClaim(Tile(4, 4), start, 5))
        // A long arm westwards keeps going past where the old 16×16 world ended (−4).
        val arm = start + (-300..1).map { Tile(it, 4) }
        assertEquals(ClaimCheck.OK, Territory.checkClaim(Tile(-301, 4), arm, 1))
        assertTrue(arm.size > 256)
    }

    @Test
    fun `land claimed with a flag can be given back unless it is needed`() {
        val arm = start + Tile(1, 4) + Tile(0, 4) // an arm sticking out west
        // The tip goes back; the tile holding the tip on would cut it off.
        assertEquals(ReleaseCheck.OK, Territory.checkRelease(Tile(0, 4), arm, claimedWithFlag = true, hasBuilding = false))
        assertEquals(ReleaseCheck.SPLITS, Territory.checkRelease(Tile(1, 4), arm, claimedWithFlag = true, hasBuilding = false))
        // A ring around a corner: any one tile of it can go, the rest still reaches home.
        assertEquals(ReleaseCheck.OK, Territory.checkRelease(Tile(1, 4), start + Tile(1, 4), claimedWithFlag = true, hasBuilding = false))
        assertEquals(ReleaseCheck.START, Territory.checkRelease(Tile(2, 2), arm, claimedWithFlag = true, hasBuilding = false))
        assertEquals(ReleaseCheck.NOT_OWNED, Territory.checkRelease(Tile(-5, 4), arm, claimedWithFlag = true, hasBuilding = false))
        assertEquals(ReleaseCheck.NOT_FLAG, Territory.checkRelease(Tile(0, 4), arm, claimedWithFlag = false, hasBuilding = false))
        assertEquals(ReleaseCheck.BUILDING, Territory.checkRelease(Tile(0, 4), arm, claimedWithFlag = true, hasBuilding = true))
        assertEquals(ReleaseCheck.BURNT, Territory.checkRelease(Tile(0, 4), arm, claimedWithFlag = true, hasBuilding = false, damaged = setOf(Tile(0, 4))))
        assertTrue(Territory.connected(arm))
        assertTrue(!Territory.connected(start + Tile(0, 4)))
    }

    @Test
    fun `buildings go on owned land only`() {
        val land = start + Tile(1, 4)
        assertEquals(PlaceCheck.OK, IslandRules.checkPlace(BuildingType.PALM, 1, 4, emptyList(), emptySet(), 100, land = land))
        assertEquals(PlaceCheck.OUT_OF_BOUNDS, IslandRules.checkPlace(BuildingType.PALM, 0, 4, emptyList(), emptySet(), 100, land = land))
    }

    @Test
    fun `no flag can go next to scorched land`() {
        val owned = setOf(Tile(0, 0), Tile(1, 0))
        val damaged = setOf(Tile(1, 0))
        assertEquals(ClaimCheck.NEXT_TO_BURNT, Territory.checkClaim(Tile(2, 0), owned, 3, damaged))
        assertEquals(ClaimCheck.NEXT_TO_BURNT, Territory.checkClaim(Tile(1, 1), owned, 3, damaged))
        assertEquals(ClaimCheck.OK, Territory.checkClaim(Tile(-1, 0), owned, 3, damaged))
        assertEquals(setOf(Tile(-1, 0), Tile(0, 1), Tile(0, -1)), Territory.frontier(owned, damaged))
        assertEquals(setOf(Tile(2, 0), Tile(1, 1), Tile(1, -1)), Territory.blockedByBurnt(owned, damaged))
        assertEquals(0, Territory.START_FLAGS)
    }
}
