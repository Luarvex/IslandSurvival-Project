package com.islandsurvival.app.domain

import kotlin.random.Random

/** Animals that roam a big enough island. [land] = owned tiles needed. Art: 8×8, sprite palette. */
enum class Critter(val label: String, val land: Int, val art: List<String>) {
    CHICKEN(
        "雞", 50,
        listOf(
            "....RR..", "...VVVV.", "...VkVVY", "..VVVVV.", ".VVVVVV.", "VVVVVVV.", ".VVVVV..", "..Y..Y..",
        ),
    ),
    CAT(
        "貓", 50,
        listOf(
            ".O....O.", ".OO..OO.", ".OOOOOO.", ".OkOOkO.", ".OOrrOO.", "..OOOO.O", ".OOOOOOO", ".O.O.O..",
        ),
    ),
    DOG(
        "狗", 80,
        listOf(
            "WW....WW", "WWWWWWW.", ".WkWWkW.", ".WWWkWW.", "..WWWW.W", ".WWWWWWW", ".WWWWWW.", ".W.W.W.W",
        ),
    ),
    RABBIT(
        "兔子", 120,
        listOf(
            ".V..V...", ".Vh.Vh..", ".V..V...", ".VVVV...", ".VkVkV..", ".VVVVVV.", "..VVVVVV", "..V..V..",
        ),
    ),
}

/** Something walking: who it is, and the route of tiles it goes back and forth on. */
data class WalkerPlan(val id: String, val route: List<Tile>)

object WalkerRules {
    /** Owned tiles needed before the islanders come out to walk. */
    const val ISLANDERS_LAND = 30
    /** Tiles in one walk (one way): long enough to wander across the whole island (0.56.0, was 6). */
    const val ROUTE_STEPS = 40

    fun islandersOut(land: Int): Boolean = land >= ISLANDERS_LAND

    fun critters(land: Int): List<Critter> = Critter.entries.filter { land >= it.land }

    /** Villagers out and about: one on a small island, one more for every 12 tiles, up to 10 (0.58.0). */
    fun villagers(land: Int): Int = if (land < 9) 0 else (1 + (land - 9) / 12).coerceAtMost(10)

    /**
     * A random walk over [free] tiles (owned, not burnt, nothing standing on them), moving to a
     * side neighbour each step and not stepping straight back; the same for the same [seed].
     * Returns one tile when there is nowhere to go, nothing when [free] is empty.
     */
    fun route(free: Set<Tile>, seed: Int, steps: Int = ROUTE_STEPS, start: Tile? = null): List<Tile> {
        if (free.isEmpty()) return emptyList()
        val r = Random(seed * 7919L + 13)
        val sorted = free.sortedWith(compareBy({ it.x }, { it.y }))
        // An animal sets off from where it was placed (when that tile is free to walk on).
        val path = mutableListOf(start?.takeIf { it in free } ?: sorted[r.nextInt(sorted.size)])
        repeat(steps) {
            val cur = path.last()
            val prev = path.getOrNull(path.size - 2)
            val next = listOf(Tile(cur.x + 1, cur.y), Tile(cur.x - 1, cur.y), Tile(cur.x, cur.y + 1), Tile(cur.x, cur.y - 1))
                .filter { it in free && it != prev }
            if (next.isEmpty()) return path
            path += next[r.nextInt(next.size)]
        }
        return path
    }

    /**
     * Where a walker on [route] is at [phase] (0..1 for a full there-and-back), in tile units,
     * and whether it is heading right on screen (+x or −y).
     */
    fun position(route: List<Tile>, phase: Float): Triple<Float, Float, Boolean> {
        if (route.isEmpty()) return Triple(0f, 0f, true)
        if (route.size == 1) return Triple(route[0].x.toFloat(), route[0].y.toFloat(), true)
        val legs = route.size - 1
        val p = ((phase % 1f) + 1f) % 1f
        val along = if (p < 0.5f) p * 2f * legs else (1f - p) * 2f * legs
        val i = along.toInt().coerceIn(0, legs - 1)
        val f = along - i
        val a = route[i]
        val b = route[i + 1]
        val x = a.x + (b.x - a.x) * f
        val y = a.y + (b.y - a.y) * f
        val forward = p < 0.5f
        val dx = (b.x - a.x) - (b.y - a.y) // screen x grows with x − y
        return Triple(x, y, if (forward) dx >= 0 else dx < 0)
    }
}
