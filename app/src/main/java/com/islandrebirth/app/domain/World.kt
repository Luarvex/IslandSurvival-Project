package com.islandrebirth.app.domain

/** Land types of the wider world. Cosmetic for now; production buildings may use them later. */
enum class Terrain(val label: String) {
    GRASS("草地"),
    MEADOW("花草地"),
    FOREST("森林"),
    HILL("丘陵"),
    SAND("沙灘"),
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
 * A 16×16 world. The starting 8×8 island sits at 0..7 so existing saves keep their
 * coordinates; the unexplored land around it spans −4..11.
 */
object World {
    const val MIN = -4
    const val MAX = 11
    val SIZE = MAX - MIN + 1

    fun inWorld(x: Int, y: Int): Boolean = x in MIN..MAX && y in MIN..MAX

    fun isStart(x: Int, y: Int): Boolean = x in 0 until IslandRules.SIZE && y in 0 until IslandRules.SIZE

    fun allTiles(): List<Tile> = (MIN..MAX).flatMap { y -> (MIN..MAX).map { x -> Tile(x, y) } }

    /** Deterministic terrain: grass at the start, beaches on the rim, clumps of forest and hills. */
    fun terrainAt(x: Int, y: Int): Terrain {
        if (isStart(x, y)) return Terrain.GRASS
        val edge = minOf(x - MIN, MAX - x, y - MIN, MAX - y)
        if (edge == 0) return Terrain.SAND
        val coarse = hash(Math.floorDiv(x, 3), Math.floorDiv(y, 3))
        val fine = hash(x * 7 + 3, y * 13 + 5)
        val n = (coarse * 6 + fine * 4) / 10
        return when {
            n < 30 -> Terrain.FOREST
            n < 42 -> Terrain.HILL
            n < 58 -> Terrain.MEADOW
            else -> Terrain.GRASS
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
    OUT_OF_WORLD("超出世界邊界"),
    ALREADY_OWNED("這裡已經是你的領土"),
    NOT_ADJACENT("只能開拓和領土相鄰的土地"),
    NO_FLAGS("開拓旗不夠：完成每日任務可以獲得"),
}

/** Territory grows one tile at a time, paid with expansion flags earned from daily quests. */
object Territory {
    const val START_FLAGS = 3
    const val FLAGS_PER_QUEST = 1
    const val FLAGS_ALL_QUESTS = 2

    fun neighbors(t: Tile): List<Tile> =
        listOf(Tile(t.x + 1, t.y), Tile(t.x - 1, t.y), Tile(t.x, t.y + 1), Tile(t.x, t.y - 1))

    /** Unowned world tiles that touch the territory (4-neighbourhood). */
    fun frontier(owned: Set<Tile>): Set<Tile> =
        owned.asSequence().flatMap { neighbors(it) }
            .filter { World.inWorld(it.x, it.y) && it !in owned }
            .toSet()

    fun checkClaim(t: Tile, owned: Set<Tile>, flags: Int): ClaimCheck = when {
        !World.inWorld(t.x, t.y) -> ClaimCheck.OUT_OF_WORLD
        t in owned -> ClaimCheck.ALREADY_OWNED
        neighbors(t).none { it in owned } -> ClaimCheck.NOT_ADJACENT
        flags <= 0 -> ClaimCheck.NO_FLAGS
        else -> ClaimCheck.OK
    }
}
