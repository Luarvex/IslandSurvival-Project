package com.islandsurvival.app.domain

/** Land types of the wider world. Cosmetic for now; production buildings may use them later. */
enum class Terrain(private val labelText: Txt) {
    GRASS(Txt("草地", "Grass")),
    MEADOW(Txt("花草地", "Meadow")),
    FOREST(Txt("森林", "Forest")),
    HILL(Txt("丘陵", "Hills")),
    SAND(Txt("沙灘", "Beach")),
    // 0.58.0: more kinds of land (new tiles only; land already claimed keeps its look).
    BAMBOO(Txt("竹林", "Bamboo grove")),
    ROCKY(Txt("岩地", "Rocky ground")),
    FLOWERS(Txt("花田", "Flower field")),
    MUSHROOM(Txt("蘑菇地", "Mushroom patch")),
    ;

    val label: String get() = labelText.toString()

}

data class WorldTile(
    val x: Int,
    val y: Int,
    val terrain: Terrain,
    val owned: Boolean,
    val damaged: Boolean,
) {
    val tile: Tile get() = Tile(x, y)
}

/**
 * An unbounded world. New players start on a 5×5 island at 2..6; the territory grows one
 * claimed tile at a time in any direction. Only owned tiles are stored; the terrain of
 * any other tile is derived from its coordinates. Older saves keep the land they own.
 */
object World {
    fun isStart(x: Int, y: Int): Boolean = IslandRules.inBounds(x, y)

    /** Deterministic terrain: grass at the start, clumps of forest, hills, meadows and sand elsewhere. */
    fun terrainAt(x: Int, y: Int): Terrain {
        if (isStart(x, y)) return Terrain.GRASS
        val coarse = hash(Math.floorDiv(x, 3), Math.floorDiv(y, 3))
        val fine = hash(x * 7 + 3, y * 13 + 5)
        val n = (coarse * 6 + fine * 4) / 10
        // A second, independent pattern splits each kind of land into variants.
        val v = hash(Math.floorDiv(x * 5 + 11, 2), Math.floorDiv(y * 3 + 7, 2))
        return when {
            n < 28 -> if (v < 35) Terrain.BAMBOO else Terrain.FOREST
            n < 40 -> if (v < 40) Terrain.ROCKY else Terrain.HILL
            n < 56 -> if (v < 30) Terrain.FLOWERS else Terrain.MEADOW
            n < 86 -> if (v < 8) Terrain.MUSHROOM else Terrain.GRASS
            else -> Terrain.SAND
        }
    }

    private fun hash(x: Int, y: Int): Int {
        var h = x * 374_761_393 + y * 668_265_263
        h = (h xor (h ushr 13)) * 1_274_126_177
        return ((h xor (h ushr 16)) and 0x7fffffff) % 100
    }
}

enum class ClaimCheck(private val messageText: Txt) {
    OK(Txt("OK", "OK")),
    ALREADY_OWNED(Txt("這裡已經是你的領土", "This land is already yours")),
    NOT_ADJACENT(Txt("只能開拓和領土相鄰的土地", "You can only claim land next to your island")),
    NO_FLAGS(Txt("開拓旗不夠：完成每日任務可以獲得", "Not enough flags: daily quests give more")),
    NEXT_TO_BURNT(Txt("燒焦的土地旁邊不能插旗，先把焦土修好", "You can’t plant a flag next to burnt land. Repair it first")),
    ;

    val message: String get() = messageText.toString()

}

/** Why a piece of land can or can't be given back for its flag (開拓 tool, tapping your own land). */
enum class ReleaseCheck(private val messageText: Txt) {
    OK(Txt("OK", "OK")),
    NOT_OWNED(Txt("這塊地還不是你的領土", "This land isn’t yours yet")),
    START(Txt("一開始的島不能收回", "Your starting island can’t be given back")),
    NOT_FLAG(Txt("這塊地不是用開拓旗開拓的，不能收回", "This land wasn’t claimed with a flag, so it can’t be given back")),
    BUILDING(Txt("上面還有建築，先用「移除」收回背包", "There’s a building on it. Put it back in the bag with Remove first")),
    BURNT(Txt("焦土要先修好才能收回", "Repair the burnt land before giving it back")),
    SPLITS(Txt("收回這塊地會把領土切開，先收回外側的土地", "Giving this back would split your land. Give back the outer tiles first")),
    ;

    val message: String get() = messageText.toString()
}

/** Territory grows one tile at a time, paid with expansion flags earned from daily quests. */
object Territory {
    const val START_FLAGS = 0
    const val FLAGS_PER_QUEST = 1
    const val FLAGS_ALL_QUESTS = 2

    fun neighbors(t: Tile): List<Tile> =
        listOf(Tile(t.x + 1, t.y), Tile(t.x - 1, t.y), Tile(t.x, t.y + 1), Tile(t.x, t.y - 1))

    /**
     * Unowned tiles that touch the territory (4-neighbourhood) and can take a flag: a tile next
     * to scorched land cannot be claimed until that land is repaired. The world has no edge.
     */
    fun frontier(owned: Set<Tile>, damaged: Set<Tile> = emptySet()): Set<Tile> =
        owned.asSequence().flatMap { neighbors(it) }
            .filter { it !in owned && !nextToBurnt(it, damaged) }
            .toSet()

    /** Unowned tiles next to the territory that are blocked by scorched land. */
    fun blockedByBurnt(owned: Set<Tile>, damaged: Set<Tile>): Set<Tile> =
        owned.asSequence().flatMap { neighbors(it) }
            .filter { it !in owned && nextToBurnt(it, damaged) }
            .toSet()

    fun nextToBurnt(t: Tile, damaged: Set<Tile>): Boolean = neighbors(t).any { it in damaged }

    /**
     * Whether [t] can be given back for its flag: claimed with a flag ([claimedWithFlag]), not
     * part of the starting island, empty, not burnt, and the rest of the land still in one piece
     * with the starting island.
     */
    fun checkRelease(t: Tile, owned: Set<Tile>, claimedWithFlag: Boolean, hasBuilding: Boolean, damaged: Set<Tile> = emptySet()): ReleaseCheck = when {
        t !in owned -> ReleaseCheck.NOT_OWNED
        World.isStart(t.x, t.y) -> ReleaseCheck.START
        !claimedWithFlag -> ReleaseCheck.NOT_FLAG
        hasBuilding -> ReleaseCheck.BUILDING
        t in damaged -> ReleaseCheck.BURNT
        !connected(owned - t) -> ReleaseCheck.SPLITS
        else -> ReleaseCheck.OK
    }

    /** Every tile of [land] reachable from the starting island (or from one tile, without it). */
    fun connected(land: Set<Tile>): Boolean {
        if (land.isEmpty()) return true
        val seeds = land.filter { World.isStart(it.x, it.y) }.ifEmpty { listOf(land.first()) }
        val seen = HashSet<Tile>(seeds)
        val queue = ArrayDeque(seeds)
        while (queue.isNotEmpty()) {
            neighbors(queue.removeFirst()).forEach { n -> if (n in land && seen.add(n)) queue.addLast(n) }
        }
        return seen.size == land.size
    }

    fun checkClaim(t: Tile, owned: Set<Tile>, flags: Int, damaged: Set<Tile> = emptySet()): ClaimCheck = when {
        t in owned -> ClaimCheck.ALREADY_OWNED
        neighbors(t).none { it in owned } -> ClaimCheck.NOT_ADJACENT
        nextToBurnt(t, damaged) -> ClaimCheck.NEXT_TO_BURNT
        flags <= 0 -> ClaimCheck.NO_FLAGS
        else -> ClaimCheck.OK
    }
}
