package com.islandsurvival.app.domain

/** Land types of the wider world. Cosmetic for now; production buildings may use them later. */
enum class Terrain(val label: String) {
    GRASS("草地"),
    MEADOW("花草地"),
    FOREST("森林"),
    HILL("丘陵"),
    SAND("沙灘"),
    // 0.58.0: more kinds of land (new tiles only; land already claimed keeps its look).
    BAMBOO("竹林"),
    ROCKY("岩地"),
    FLOWERS("花田"),
    MUSHROOM("蘑菇地"),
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

enum class ClaimCheck(val message: String) {
    OK("OK"),
    ALREADY_OWNED("這裡已經是你的領土"),
    NOT_ADJACENT("只能開拓和領土相鄰的土地"),
    NO_FLAGS("開拓旗不夠：完成每日任務可以獲得"),
    NEXT_TO_BURNT("燒焦的土地旁邊不能插旗，先把焦土修好"),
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

    fun checkClaim(t: Tile, owned: Set<Tile>, flags: Int, damaged: Set<Tile> = emptySet()): ClaimCheck = when {
        t in owned -> ClaimCheck.ALREADY_OWNED
        neighbors(t).none { it in owned } -> ClaimCheck.NOT_ADJACENT
        nextToBurnt(t, damaged) -> ClaimCheck.NEXT_TO_BURNT
        flags <= 0 -> ClaimCheck.NO_FLAGS
        else -> ClaimCheck.OK
    }
}
