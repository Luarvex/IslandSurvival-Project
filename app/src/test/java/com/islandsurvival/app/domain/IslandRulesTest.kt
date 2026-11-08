package com.islandsurvival.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
    fun `buildings unlock at every level up to 100, with a diamond collection`() {
        val shop = BuildingType.entries.filter { it.purchasable }
        val coin = shop.filter { !it.premium && !it.subscriberOnly }
        assertEquals((1..100).toSet(), coin.map { it.unlockLevel }.toSet()) // something new at every level
        assertTrue(coin.size >= 146)
        assertTrue(shop.count { it.premium } >= 55)
        assertTrue(shop.all { it.premium == (it.cost == 0) })
        assertEquals(100, Progression.levelFor(Int.MAX_VALUE / 2)) // capped at 100
        assertEquals(1f, Progression.progress(Int.MAX_VALUE / 2))
    }

    @Test
    fun `every building has a category and every category has buildings`() {
        val byCategory = BuildingType.entries.groupBy { BuildingCategory.of(it) }
        assertTrue(BuildingCategory.entries.all { (byCategory[it]?.size ?: 0) > 0 })
        assertEquals(BuildingCategory.PLANT, BuildingCategory.of(BuildingType.APPLE_TREE))
        assertEquals(BuildingCategory.WATER, BuildingCategory.of(BuildingType.UNICORN_SPRING))
        assertEquals(BuildingCategory.TOWER, BuildingCategory.of(BuildingType.ARCHMAGE_TOWER))
        assertEquals(BuildingCategory.COLLECTIBLE, BuildingCategory.of(BuildingType.SHELL))
        assertEquals(BuildingCategory.FURNITURE, BuildingCategory.of(BuildingType.BENCH))
        assertEquals(BuildingCategory.FLOOR, BuildingCategory.of(BuildingType.WOOD_FLOOR))
        assertTrue((byCategory[BuildingCategory.FLOOR]?.size ?: 0) >= 6 && (byCategory[BuildingCategory.FURNITURE]?.size ?: 0) >= 6)
        assertTrue(BuildingType.entries.filter { it.purchasable }.none { BuildingCategory.of(it) == BuildingCategory.COLLECTIBLE })
    }

    @Test
    fun `members-only buildings need a membership`() {
        assertEquals(PlaceCheck.MEMBERS_ONLY, IslandRules.checkPlace(BuildingType.MEMBER_TEMPLE, 3, 4, buildings, emptySet(), 999, subscribed = false))
        assertEquals(PlaceCheck.OK, IslandRules.checkPlace(BuildingType.MEMBER_TEMPLE, 3, 4, buildings, emptySet(), 999, subscribed = true))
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
        val bare = IslandRules.repairCost(null)
        val precious = IslandRules.repairCost(BuildingType.UNICORN)
        assertEquals(PlaceCheck.OK, IslandRules.checkRepair(Tile(1, 1), d, 10, 0, bare))
        assertEquals(PlaceCheck.NOT_ENOUGH_COINS, IslandRules.checkRepair(Tile(1, 1), d, 9, 0, bare))
        assertEquals(PlaceCheck.NOT_ENOUGH_DIAMONDS, IslandRules.checkRepair(Tile(1, 1), d, 50, 9, precious))
        assertEquals(PlaceCheck.NOT_DAMAGED, IslandRules.checkRepair(Tile(2, 2), d, 500, 500, bare))
    }

    @Test
    fun `repair costs 10-50 coins, and diamonds only under buildings worth over 500 coins`() {
        assertEquals(IslandRules.RepairCost(10, 0), IslandRules.repairCost(null))
        assertEquals(IslandRules.RepairCost(10, 0), IslandRules.repairCost(BuildingType.PATH)) // Lv1, 5 coins
        assertEquals(IslandRules.RepairCost(26, 0), IslandRules.repairCost(BuildingType.HUT))
        assertEquals(IslandRules.RepairCost(50, 10), IslandRules.repairCost(BuildingType.HEART_OF_ISLAND)) // Lv100
        assertEquals(IslandRules.RepairCost(50, 10), IslandRules.repairCost(BuildingType.UNICORN)) // diamond building
        assertEquals(IslandRules.RepairCost(25, 5), IslandRules.repairCost(BuildingType.UNICORN, subscribed = true)) // members half
        // 500 coins exactly is not "over 500"
        val at500 = BuildingType.entries.filter { !it.premium && it.cost == 500 }
        at500.forEach { assertEquals(0, IslandRules.repairCost(it).diamonds) }
        for (t in BuildingType.entries) {
            val c = IslandRules.repairCost(t)
            assertTrue(c.coins in 10..50)
            if (t.premium || t.cost > 500) assertTrue("$t", c.diamonds in 5..10) else assertEquals("$t", 0, c.diamonds)
        }
        assertTrue(IslandRules.repairCost(BuildingType.WORLD_TREE).coins > IslandRules.repairCost(BuildingType.PALM).coins)
        assertEquals("10 金幣", IslandRules.RepairCost(10, 0).toString())
        // A floor with something on it: the more valuable one sets the price.
        assertEquals(BuildingType.UNICORN, IslandRules.mostValuable(listOf(BuildingType.WOOD_FLOOR, BuildingType.UNICORN)))
    }

    @Test
    fun `repair prices rise slowly with the player's level`() {
        assertEquals(IslandRules.RepairCost(10, 0), IslandRules.repairCost(null, level = 1))
        assertEquals(IslandRules.RepairCost(12, 0), IslandRules.repairCost(null, level = 10)) // 10 × 1.18
        assertEquals(IslandRules.RepairCost(20, 0), IslandRules.repairCost(null, level = 50)) // 10 × 1.98
        assertEquals(IslandRules.RepairCost(30, 0), IslandRules.repairCost(null, level = 100)) // 10 × 2.98
        assertEquals(IslandRules.RepairCost(149, 20), IslandRules.repairCost(BuildingType.UNICORN, level = 100))
        assertEquals(IslandRules.RepairCost(75, 10), IslandRules.repairCost(BuildingType.UNICORN, subscribed = true, level = 100))
        // Never cheaper at a higher level, for anything on the tile.
        for (t in listOf(null, BuildingType.PALM, BuildingType.HUT, BuildingType.UNICORN, BuildingType.HEART_OF_ISLAND)) {
            val costs = (1..100).map { IslandRules.repairCost(t, level = it) }
            costs.zipWithNext().forEach { (a, b) -> assertTrue(b.coins >= a.coins && b.diamonds >= a.diamonds) }
        }
    }

    @Test
    fun `fences come in six shapes that join up along tile edges`() {
        val wood = BuildingType.entries.filter { Fences.of(it)?.art == BuildingType.FENCE }
        val ice = BuildingType.entries.filter { Fences.of(it)?.art == BuildingType.WINTER_ICICLE_FENCE }
        assertEquals(6, wood.size)
        assertEquals(6, ice.size)
        assertEquals(FenceShape.entries.toSet(), wood.map { Fences.of(it)!!.shape }.toSet())
        assertTrue((wood + ice).all { BuildingCategory.of(it) == BuildingCategory.FENCE })
        assertTrue(ice.all { it.season == Season.WINTER })
        // Straight runs cover both halves of one axis; corners one half of each.
        assertEquals(setOf(FenceArm.MINUS_X, FenceArm.PLUS_X), FenceShape.ALONG_X.arms)
        FenceShape.entries.forEach { assertEquals(2, it.arms.size) }
        assertTrue(Fences.isExtraShape(BuildingType.FENCE_Y))
        assertFalse(Fences.isExtraShape(BuildingType.FENCE))
        assertEquals(null, Fences.of(BuildingType.PALM))
    }

    @Test
    fun `a tile holds one floor plus one building on top`() {
        val floor = PlacedBuilding(1, BuildingType.WOOD_FLOOR, 3, 3)
        val land = IslandRules.allTiles().toSet()
        assertEquals(PlaceCheck.OK, IslandRules.checkPlace(BuildingType.PALM, 3, 3, listOf(floor), emptySet(), 1000, land = land))
        assertEquals(PlaceCheck.OCCUPIED, IslandRules.checkPlace(BuildingType.STONE_TILE, 3, 3, listOf(floor), emptySet(), 1000, land = land))
        val palm = PlacedBuilding(2, BuildingType.PALM, 3, 4)
        assertEquals(PlaceCheck.OK, IslandRules.checkPlace(BuildingType.WOOD_FLOOR, 3, 4, listOf(palm), emptySet(), 1000, land = land))
        assertEquals(PlaceCheck.OCCUPIED, IslandRules.checkPlace(BuildingType.ROCK, 3, 4, listOf(palm), emptySet(), 1000, land = land))
        assertEquals(PlaceCheck.OK, IslandRules.checkMove(floor, 3, 4, listOf(floor, palm), emptySet(), land))
        assertEquals(PlaceCheck.OCCUPIED, IslandRules.checkMove(palm, 3, 3, listOf(floor, palm, PlacedBuilding(3, BuildingType.ROCK, 3, 3)), emptySet(), land))
    }

    @Test
    fun `winter buildings are sold from November to February only`() {
        val land = IslandRules.allTiles().toSet()
        val nov = java.time.LocalDate.of(2026, 11, 4)
        val feb = java.time.LocalDate.of(2027, 2, 28)
        val mar = java.time.LocalDate.of(2027, 3, 1)
        val oct = java.time.LocalDate.of(2026, 10, 31)
        fun check(day: java.time.LocalDate) =
            IslandRules.checkPlace(BuildingType.WINTER_SNOWBALLS, 3, 3, emptyList(), emptySet(), 1000, land = land, today = day)
        assertEquals(PlaceCheck.OK, check(nov))
        assertEquals(PlaceCheck.OK, check(feb))
        assertEquals(PlaceCheck.OUT_OF_SEASON, check(mar))
        assertEquals(PlaceCheck.OUT_OF_SEASON, check(oct))
        assertTrue(IslandRules.inSeason(BuildingType.PALM, mar))
    }

    @Test
    fun `a big building covers 2 by 2 tiles and needs all of them`() {
        val land = (0..5).flatMap { x -> (0..5).map { y -> Tile(x, y) } }.toSet()
        val wheel = BuildingType.FERRIS_WHEEL
        assertEquals(2, wheel.size)
        assertEquals(listOf(Tile(1, 1), Tile(1, 2), Tile(2, 1), Tile(2, 2)), IslandRules.footprint(wheel, 1, 1))
        fun place(type: BuildingType, x: Int, y: Int, b: List<PlacedBuilding> = emptyList(), damaged: Set<Tile> = emptySet()) =
            IslandRules.checkPlaceCollected(type, x, y, b, damaged, owned = 1, land = land)
        assertEquals(PlaceCheck.OK, place(wheel, 1, 1))
        assertEquals(PlaceCheck.OUT_OF_BOUNDS, place(wheel, 5, 5)) // its other tiles are off the land
        assertEquals(PlaceCheck.DAMAGED_TILE, place(wheel, 1, 1, damaged = setOf(Tile(2, 2))))
        val placed = PlacedBuilding(1, wheel, 1, 1)
        assertTrue(placed.covers(2, 2) && !placed.covers(3, 1))
        // Nothing else stands on any of its tiles; a floor still fits under it.
        assertEquals(PlaceCheck.OCCUPIED, place(BuildingType.PALM, 2, 2, listOf(placed)))
        assertEquals(PlaceCheck.OCCUPIED, place(wheel, 2, 2, listOf(placed)))
        assertEquals(PlaceCheck.OK, place(BuildingType.WOOD_FLOOR, 2, 2, listOf(placed)))
        assertEquals(PlaceCheck.OK, place(BuildingType.PALM, 3, 1, listOf(placed)))
        // Moving it next to itself is fine (its own tiles don't block it).
        assertEquals(PlaceCheck.OK, IslandRules.checkMove(placed, 2, 1, listOf(placed), emptySet(), land))
    }

    @Test
    fun `levels follow the xp curve`() {
        assertEquals(listOf(60, 143, 237, 339, 449), (1..5).map { Progression.xpToNext(it) }) // 0.56.0: 60·L^1.25
        assertEquals(0, Progression.xpForLevel(1))
        assertEquals(60, Progression.xpForLevel(2))
        assertEquals(779, Progression.xpForLevel(5))
        assertEquals(4216, Progression.xpForLevel(10))
        assertEquals(1, Progression.levelFor(0))
        assertEquals(1, Progression.levelFor(59))
        assertEquals(2, Progression.levelFor(60)) // one completed 25-minute session
        assertEquals(3, Progression.levelFor(213))
        assertEquals(10, Progression.levelFor(4216))
        assertEquals(0f, Progression.progress(60), 0.001f)
        assertEquals(0.5f, Progression.progress(60 + 143 / 2), 0.01f)
        // Each level takes longer than the last.
        assertTrue((1..30).zipWithNext().all { (a, b) -> Progression.xpToNext(b) > Progression.xpToNext(a) })
    }
}

class LevelRewardsTest {
    @org.junit.Test
    fun `each new level pays coins and flags, more flags every fifth level`() {
        org.junit.Assert.assertEquals(50, LevelRewards.coins(2))
        org.junit.Assert.assertEquals(1, LevelRewards.flags(2))
        org.junit.Assert.assertEquals(3, LevelRewards.flags(5))
        org.junit.Assert.assertEquals(2..3, LevelRewards.reached(0, Progression.xpForLevel(3)))
        org.junit.Assert.assertTrue(LevelRewards.reached(100, 120).isEmpty())
    }

    @org.junit.Test
    fun `diamonds every fifth level, max HP and hunger cap every level, a bit more for members`() {
        org.junit.Assert.assertEquals(0, LevelRewards.diamonds(4))
        org.junit.Assert.assertEquals(3, LevelRewards.diamonds(5))
        org.junit.Assert.assertEquals(8, LevelRewards.diamonds(50))
        org.junit.Assert.assertEquals(13, LevelRewards.diamonds(100))
        for (level in 2..100) {
            val plain = LevelRewards.gift(level, 7L, member = false)
            val member = LevelRewards.gift(level, 7L, member = true)
            org.junit.Assert.assertTrue(plain.maxHp >= 1 && plain.hungerCap >= 2)
            org.junit.Assert.assertTrue(member.coins > plain.coins)
            org.junit.Assert.assertTrue(member.maxHp > plain.maxHp && member.hungerCap > plain.hungerCap)
            org.junit.Assert.assertTrue(member.diamonds >= plain.diamonds && member.flags >= plain.flags)
            org.junit.Assert.assertTrue(member.items.size >= plain.items.size)
            org.junit.Assert.assertEquals(level % 5 == 0, plain.diamonds > 0)
        }
        // Later levels give more.
        org.junit.Assert.assertTrue(LevelRewards.gift(60, 7L, false).coins > LevelRewards.gift(10, 7L, false).coins)
        org.junit.Assert.assertTrue(LevelRewards.gift(60, 7L, false).maxHp > LevelRewards.gift(10, 7L, false).maxHp)
    }
}

class LevelItemTest {
    @org.junit.Test
    fun `level-up items grow in kinds and amount with the level`() {
        org.junit.Assert.assertEquals(1, LevelRewards.itemKinds(2))
        org.junit.Assert.assertEquals(2, LevelRewards.itemKinds(20))
        org.junit.Assert.assertEquals(5, LevelRewards.itemKinds(100))
        org.junit.Assert.assertEquals(1, LevelRewards.itemCount(29))
        org.junit.Assert.assertEquals(2, LevelRewards.itemCount(30))
        org.junit.Assert.assertEquals(4, LevelRewards.itemCount(100))
        val a = LevelRewards.items(45, 42L)
        org.junit.Assert.assertEquals(a, LevelRewards.items(45, 42L)) // the same for an island and level
        org.junit.Assert.assertEquals(3, a.size)
        org.junit.Assert.assertEquals(3, a.map { it.first }.toSet().size) // all different
        org.junit.Assert.assertTrue(a.all { it.second == 2 })
        for (level in 2..100) {
            val items = LevelRewards.items(level, 7L)
            org.junit.Assert.assertEquals(LevelRewards.itemKinds(level), items.size)
            org.junit.Assert.assertTrue(items.all { (it, _) -> it.stored && it.unlockLevel <= level && it.kind != ItemKind.VACATION })
        }
    }
}
