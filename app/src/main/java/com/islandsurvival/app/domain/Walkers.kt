package com.islandsurvival.app.domain

import kotlin.random.Random

/** Animals that roam a big enough island. [land] = owned tiles needed. Art: 8×8, sprite palette. */
enum class Critter(private val labelText: Txt, val land: Int, val art: List<String>) {
    CHICKEN(
        Txt("雞", "Chicken"), 50,
        listOf(
            "....RR..", "...VVVV.", "...VkVVY", "..VVVVV.", ".VVVVVV.", "VVVVVVV.", ".VVVVV..", "..Y..Y..",
        ),
    ),
    CAT(
        Txt("貓", "Cat"), 50,
        listOf(
            ".O....O.", ".OO..OO.", ".OOOOOO.", ".OkOOkO.", ".OOrrOO.", "..OOOO.O", ".OOOOOOO", ".O.O.O..",
        ),
    ),
    DOG(
        Txt("狗", "Dog"), 80,
        listOf(
            "WW....WW", "WWWWWWW.", ".WkWWkW.", ".WWWkWW.", "..WWWW.W", ".WWWWWWW", ".WWWWWW.", ".W.W.W.W",
        ),
    ),
    RABBIT(
        Txt("兔子", "Rabbit"), 120,
        listOf(
            ".V..V...", ".Vh.Vh..", ".V..V...", ".VVVV...", ".VkVkV..", ".VVVVVV.", "..VVVVVV", "..V..V..",
        ),
    ),
    ;

    val label: String get() = labelText.toString()
}

/** Something walking: who it is, and the route of tiles it goes back and forth on. */
data class WalkerPlan(val id: String, val route: List<Tile>)

object WalkerRules {
    /** The free tile beside [house] where its islander steps out and goes back in; null if none. */
    fun door(house: Tile, free: Set<Tile>): Tile? =
        listOf(Tile(house.x, house.y + 1), Tile(house.x + 1, house.y), Tile(house.x - 1, house.y), Tile(house.x, house.y - 1))
            .firstOrNull { it in free }

    /** Tiles in one walk (one way): long enough to wander across the whole island (0.56.0, was 6). */
    const val ROUTE_STEPS = 40
    /** A new island's tiles (5×5): on it only the owner walks. */
    val START_LAND: Int get() = IslandRules.SIZE * IslandRules.SIZE
    /** One more villager out walking for every this many tiles beyond the start (0.60.16). */
    const val TILES_PER_PERSON = 9
    /** At most this many villagers; islanders living in houses don't count (0.60.17). */
    const val MAX_VILLAGERS = 10
    /** Everyone out at once, the owner included, outside special events (0.60.17). */
    const val MAX_OUT = 15

    fun critters(land: Int): List<Critter> = Critter.entries.filter { land >= it.land }

    /** Villagers the land allows: none on a new island, one more every [TILES_PER_PERSON] tiles. */
    fun people(land: Int): Int = ((land - START_LAND) / TILES_PER_PERSON).coerceIn(0, MAX_VILLAGERS)

    /**
     * Which of the [residents] islanders living in the player's houses are out walking at
     * [nowMinute] (minutes since the epoch), as indexes. Each keeps their own rhythm, out for
     * about 3/5 of a 30–50 minute cycle and home for the rest; and they are never all out at
     * once: when the rhythms line up, one of them (a different one every 15 minutes) stays in.
     * So a single islander stays home, and on a new island only the owner walks.
     */
    fun islandersOut(residents: Int, nowMinute: Long): List<Int> {
        if (residents <= 1) return emptyList()
        val out = (0 until residents).filter { i ->
            val period = 30 + (i * 7) % 21
            val offset = (i * 13 + 5) % period
            ((nowMinute + offset) % period) < period * 3 / 5
        }
        if (out.size < residents) return out
        val stays = ((nowMinute / 15) % residents).toInt()
        return out - stays
    }

    /**
     * Who is out at [nowMinute] besides the owner: the islanders' indexes ([islandersOut]) and
     * how many villagers ([people]), together never more than [MAX_OUT] with the owner;
     * islanders first.
     */
    fun walking(land: Int, residents: Int, nowMinute: Long): Pair<List<Int>, Int> {
        val islanders = islandersOut(residents, nowMinute).take(MAX_OUT - 1)
        val villagers = people(land).coerceAtMost(MAX_OUT - 1 - islanders.size)
        return islanders to villagers
    }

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
        return at(route, along, forward = p < 0.5f)
    }

    /** How far along [route] (in tiles from its start) a walker is at [phase]. */
    fun along(route: List<Tile>, phase: Float): Float {
        val legs = (route.size - 1).coerceAtLeast(0)
        val p = ((phase % 1f) + 1f) % 1f
        return if (p < 0.5f) p * 2f * legs else (1f - p) * 2f * legs
    }

    /**
     * A walker [along] tiles from the start of [route], heading away from the start ([forward])
     * or back towards it; as [position]. Islanders going home walk back to the start, their door.
     */
    fun at(route: List<Tile>, along: Float, forward: Boolean): Triple<Float, Float, Boolean> {
        if (route.isEmpty()) return Triple(0f, 0f, true)
        if (route.size == 1) return Triple(route[0].x.toFloat(), route[0].y.toFloat(), true)
        val legs = route.size - 1
        @Suppress("NAME_SHADOWING") val along = along.coerceIn(0f, legs.toFloat())
        val i = along.toInt().coerceIn(0, legs - 1)
        val f = along - i
        val a = route[i]
        val b = route[i + 1]
        val x = a.x + (b.x - a.x) * f
        val y = a.y + (b.y - a.y) * f
        val dx = (b.x - a.x) - (b.y - a.y) // screen x grows with x − y
        return Triple(x, y, if (forward) dx >= 0 else dx < 0)
    }
}
