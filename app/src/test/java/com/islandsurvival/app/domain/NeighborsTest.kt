package com.islandsurvival.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NeighborsTest {
    private fun friend(id: String, status: String = "accepted") =
        Friend(id, id, id.uppercase(), null, 10, status, incoming = false, iCanBuild = false, theyCanBuild = false, saveUpdatedAt = null)

    @Test
    fun `with no best friend the neighbour is the NPC`() {
        assertEquals(listOf(Neighbor.Npc), BestFriendRules.neighbors(listOf(friend("a")), emptyList()))
        // A request that hasn't been accepted doesn't count either.
        assertEquals(listOf(Neighbor.Npc), BestFriendRules.neighbors(listOf(friend("a")), listOf(BestFriendLink("a", "pending", incoming = true))))
    }

    @Test
    fun `accepted best friends replace the NPC`() {
        val n = BestFriendRules.neighbors(
            listOf(friend("a"), friend("b"), friend("c", status = "pending")),
            listOf(BestFriendLink("a", "accepted", false), BestFriendLink("c", "accepted", false)),
        )
        // c is not (or no longer) a friend: left out.
        assertEquals(listOf("friend:a"), n.map { it.key })
    }

    @Test
    fun `board accepts plain messages and rejects bad words, links and contact details`() {
        assertEquals(BoardCheck.OK, BoardRules.check("今天專注了 50 分鐘，一起加油！"))
        assertEquals(BoardCheck.EMPTY, BoardRules.check("   \n "))
        assertEquals(BoardCheck.TOO_LONG, BoardRules.check("好".repeat(BoardRules.MAX_LENGTH + 1)))
        assertEquals(BoardCheck.OK, BoardRules.check("好".repeat(BoardRules.MAX_LENGTH)))
        assertEquals(BoardCheck.BAD_WORDS, BoardRules.check("你這個 智 障"))
        assertEquals(BoardCheck.BAD_WORDS, BoardRules.check("F.U.C.K this"))
        assertEquals(BoardCheck.LINK, BoardRules.check("來看 https://example.com"))
        assertEquals(BoardCheck.LINK, BoardRules.check("加我 line: abc123"))
        assertEquals(BoardCheck.LINK, BoardRules.check("打給我 0912-345-678"))
        assertEquals("a b", BoardRules.clean("  a \n  b "))
    }

    @Test
    fun `server board errors are worded`() {
        assertEquals(BoardCheck.BAD_WORDS.message, BoardRules.error("bad_words"))
        assertEquals(BoardCheck.LINK.message, BoardRules.error("has_link"))
        assertTrue(BoardRules.error("help_limit")!!.contains("明天再來")) // the limit grows with the 友誼等級, so no number
        assertEquals(null, BoardRules.error("something_else"))
    }

    @Test
    fun `npc island matches the player and only grows`() {
        val small = NpcNeighbor.island(level = 5, land = 30, buildings = 6)
        val big = NpcNeighbor.island(level = 5, land = 60, buildings = 6)
        assertEquals(5, small.level)
        assertEquals(30, small.tiles.size)
        assertEquals(60, big.tiles.size)
        // The same seed: the bigger island contains the smaller one.
        assertTrue(big.tiles.map { it.tile }.containsAll(small.tiles.map { it.tile }))
        // The hut plus about as many buildings as the player has, all on its land, none above its level.
        assertEquals(7, small.buildings.size)
        val land = small.tiles.map { it.tile }.toSet()
        assertTrue(small.buildings.all { b -> b.tiles.all { it in land } })
        assertTrue(small.buildings.all { it.type == BuildingType.HUT || it.type.unlockLevel <= 5 })
        assertEquals(small, NpcNeighbor.island(level = 5, land = 30, buildings = 6))
    }

    @Test
    fun `what the player built for the npc stays, unless the tile is taken`() {
        val base = NpcNeighbor.island(level = 3, land = 25, buildings = 3)
        val land = base.tiles.map { it.tile }.toSet()
        val free = land.first { t -> base.buildings.none { it.covers(t.x, t.y) } }
        val taken = base.buildings.first { it.type != BuildingType.HUT }
        val helped = listOf(
            PlacedBuilding(0, BuildingType.PALM, free.x, free.y),
            PlacedBuilding(0, BuildingType.PALM, taken.x, taken.y),
            PlacedBuilding(0, BuildingType.PALM, 99, 99),
        )
        val island = NpcNeighbor.island(level = 3, land = 25, buildings = 3, helped = helped)
        assertEquals(base.buildings.size + 1, island.buildings.size)
        assertTrue(island.buildings.any { it.type == BuildingType.PALM && it.x == free.x && it.y == free.y })
    }

    @Test
    fun `helper coins are a fifth of the price within bounds`() {
        assertEquals(10, BestFriendRules.helperCoins(BuildingType.PALM))
        assertEquals(300, BestFriendRules.helperCoins(BuildingType.DATE_PALM))
    }

    @Test
    fun `neighbour islands sit to the right on screen with sea between, never touching home`() {
        val home = NpcNeighbor.land(60).map { it.tile }.toSet()
        val a = NpcNeighbor.island(10, 40, 5)
        val b = NpcNeighbor.island(10, 90, 5)
        val offs = NeighborMap.offsets(home, listOf(a, b))
        val la = NeighborMap.shiftTiles(a, offs[0]).map { it.tile }.toSet()
        val lb = NeighborMap.shiftTiles(b, offs[1]).map { it.tile }.toSet()
        fun u(t: Tile) = t.x - t.y
        // To the right on screen, in order, with at least the gap of sea between.
        assertTrue(la.minOf(::u) - home.maxOf(::u) > 2 * NeighborMap.GAP)
        assertTrue(lb.minOf(::u) - la.maxOf(::u) > 2 * NeighborMap.GAP)
        // No tile of one touches another island (so fences, walkers and claims stay apart).
        val all = listOf(home, la, lb)
        all.forEachIndexed { i, x -> all.forEachIndexed { j, y -> if (i != j) assertTrue(x.none { t -> t in y || Territory.neighbors(t).any { it in y } }) } }
        // Ids can't clash with the player's buildings.
        assertTrue(NeighborMap.shiftBuildings(a, offs[0], 0).all { it.id < 0 })
    }
}

/** NpcBoard uses org.json, which needs Android (Robolectric). */
@org.junit.runner.RunWith(org.robolectric.RobolectricTestRunner::class)
class NpcBoardTest {
    @Test
    fun `npc board and helped buildings survive a round trip`() {
        val msgs = listOf(BoardMessage(5, "我", null, "嗨", 1000, mine = true), BoardMessage(6, "阿潮", null, "你好", 1001, mine = false))
        assertEquals(msgs, NpcBoard.decode(NpcBoard.encode(msgs)))
        assertEquals(emptyList<BoardMessage>(), NpcBoard.decode("not json"))
        val helped = listOf(PlacedBuilding(0, BuildingType.PALM, 3, 4), PlacedBuilding(0, BuildingType.ROCK, -1, 7))
        val back = NpcBoard.decodeHelped(NpcBoard.encodeHelped(helped))
        assertEquals(helped.map { Triple(it.type, it.x, it.y) }, back.map { Triple(it.type, it.x, it.y) })
        assertEquals(emptyList<PlacedBuilding>(), NpcBoard.decodeHelped("NOPE,1,2;PALM,x,2"))
    }
}
