package com.islandrebirth.app.domain

data class Tile(val x: Int, val y: Int)

enum class BuildingType(
    val label: String,
    val cost: Int,
    val removable: Boolean = true,
    val purchasable: Boolean = true,
    /** Level needed to buy it (shop items only). */
    val unlockLevel: Int = 1,
) {
    HUT("島主小屋", 0, removable = false, purchasable = false),

    // Shop
    PATH("石板路", 5),
    FENCE("木柵欄", 8),
    ROCK("岩石", 10),
    FLOWERS("花圃", 15),
    PALM("椰子樹", 20),
    PINE("松樹", 25, unlockLevel = 2),
    BENCH("長椅", 30, unlockLevel = 2),
    LAMP("路燈", 40, unlockLevel = 3),
    TENT("帳篷", 80, unlockLevel = 4),
    WELL("水井", 120, unlockLevel = 5),

    // Daily chest (drift items)
    SHELL("貝殼", 0, purchasable = false),
    STARFISH("海星", 0, purchasable = false),
    CRAB("螃蟹", 0, purchasable = false),
    BOTTLE("漂流瓶", 0, purchasable = false),
    FLAG("小旗子", 0, purchasable = false),
    SANDCASTLE("沙堡", 0, purchasable = false),

    // Streak milestones
    CAMPFIRE("營火", 0, purchasable = false),
    LIGHTHOUSE("燈塔", 0, purchasable = false),
    WINDMILL("風車", 0, purchasable = false),
    ;

    /** Owned in the collection and placed from it instead of being bought. */
    val collectible: Boolean get() = !purchasable && removable
}

data class PlacedBuilding(val id: Long, val type: BuildingType, val x: Int, val y: Int)

enum class PlaceCheck(val message: String) {
    OK("OK"),
    OUT_OF_BOUNDS("這裡還不是你的領土"),
    OCCUPIED("這格已經有建築"),
    DAMAGED_TILE("這塊地焦黑了，先修復才能建造"),
    NOT_ENOUGH_COINS("金幣不足"),
    NOT_PURCHASABLE("這個建築不能購買"),
    NOT_REMOVABLE("島主小屋不能移除"),
    NOT_DAMAGED("這塊地沒有受損"),
    LOCKED("等級不夠，還沒解鎖"),
    NOT_IN_COLLECTION("收藏裡沒有這個了"),
}

object IslandRules {
    /** Side of the starting island. It sits in the middle of the world, at [START_MIN]..[START_MAX]. */
    const val SIZE = 3
    const val START_MIN = 3
    const val START_MAX = START_MIN + SIZE - 1
    const val REPAIR_COST = 50
    val HUT_START = Tile(4, 4)

    fun inBounds(x: Int, y: Int): Boolean = x in START_MIN..START_MAX && y in START_MIN..START_MAX

    /** On the player's land: the owned tiles when known, otherwise the starting 3×3. */
    fun onLand(x: Int, y: Int, land: Set<Tile>?): Boolean = land?.contains(Tile(x, y)) ?: inBounds(x, y)

    private fun occupied(x: Int, y: Int, buildings: List<PlacedBuilding>, ignoreId: Long?): Boolean =
        buildings.any { it.id != ignoreId && it.x == x && it.y == y }

    fun checkPlace(
        type: BuildingType,
        x: Int,
        y: Int,
        buildings: List<PlacedBuilding>,
        damaged: Set<Tile>,
        coins: Int,
        level: Int = Int.MAX_VALUE,
        land: Set<Tile>? = null,
    ): PlaceCheck = when {
        !type.purchasable -> PlaceCheck.NOT_PURCHASABLE
        level < type.unlockLevel -> PlaceCheck.LOCKED
        !onLand(x, y, land) -> PlaceCheck.OUT_OF_BOUNDS
        occupied(x, y, buildings, null) -> PlaceCheck.OCCUPIED
        Tile(x, y) in damaged -> PlaceCheck.DAMAGED_TILE
        coins < type.cost -> PlaceCheck.NOT_ENOUGH_COINS
        else -> PlaceCheck.OK
    }

    /** Placing a collected item costs nothing but one copy from the collection. */
    fun checkPlaceCollected(
        type: BuildingType,
        x: Int,
        y: Int,
        buildings: List<PlacedBuilding>,
        damaged: Set<Tile>,
        owned: Int,
        land: Set<Tile>? = null,
    ): PlaceCheck = when {
        !type.collectible -> PlaceCheck.NOT_PURCHASABLE
        owned <= 0 -> PlaceCheck.NOT_IN_COLLECTION
        !onLand(x, y, land) -> PlaceCheck.OUT_OF_BOUNDS
        occupied(x, y, buildings, null) -> PlaceCheck.OCCUPIED
        Tile(x, y) in damaged -> PlaceCheck.DAMAGED_TILE
        else -> PlaceCheck.OK
    }

    /** Moving an owned building is always free. */
    fun checkMove(
        building: PlacedBuilding,
        x: Int,
        y: Int,
        buildings: List<PlacedBuilding>,
        damaged: Set<Tile>,
        land: Set<Tile>? = null,
    ): PlaceCheck = when {
        !onLand(x, y, land) -> PlaceCheck.OUT_OF_BOUNDS
        occupied(x, y, buildings, building.id) -> PlaceCheck.OCCUPIED
        Tile(x, y) in damaged -> PlaceCheck.DAMAGED_TILE
        else -> PlaceCheck.OK
    }

    fun checkRemove(building: PlacedBuilding): PlaceCheck =
        if (building.type.removable) PlaceCheck.OK else PlaceCheck.NOT_REMOVABLE

    /** Shop items refund half; collected items go back to the collection instead. */
    fun removeRefund(type: BuildingType): Int = if (type.collectible) 0 else type.cost / 2

    fun checkRepair(tile: Tile, damaged: Set<Tile>, coins: Int): PlaceCheck = when {
        tile !in damaged -> PlaceCheck.NOT_DAMAGED
        coins < REPAIR_COST -> PlaceCheck.NOT_ENOUGH_COINS
        else -> PlaceCheck.OK
    }

    fun allTiles(): List<Tile> = (START_MIN..START_MAX).flatMap { y -> (START_MIN..START_MAX).map { x -> Tile(x, y) } }
}

object Progression {
    const val XP_BASE = 60
    const val XP_EXPONENT = 1.3

    /**
     * XP from [level] to the next: 60·L^1.3 → 60, 148, 250, 364, 486 ...
     * The first level comes after one 30-minute session; later ones grow a little faster than linear.
     */
    fun xpToNext(level: Int): Int = Math.round(XP_BASE * Math.pow(level.toDouble(), XP_EXPONENT)).toInt()

    /** Total XP needed to reach [level]: L1=0, L2=60, L3=208, L4=458, L5=822, L10=4617 ... */
    fun xpForLevel(level: Int): Int = (1 until level).sumOf { xpToNext(it) }

    fun levelFor(xp: Int): Int {
        var level = 1
        var total = 0
        while (total + xpToNext(level) <= xp) {
            total += xpToNext(level)
            level++
        }
        return level
    }

    /** Progress inside the current level in [0, 1). */
    fun progress(xp: Int): Float {
        val level = levelFor(xp)
        val base = xpForLevel(level)
        val next = xpForLevel(level + 1)
        return (xp - base).toFloat() / (next - base)
    }
}
