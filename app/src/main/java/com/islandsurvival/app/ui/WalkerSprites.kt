package com.islandsurvival.app.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.DrawScope
import com.islandsurvival.app.domain.Critter
import com.islandsurvival.app.domain.Islander

/** Something drawn walking on the island: two frames of pixel art (the second for the step). */
data class WalkerSprite(
    val id: String,
    val frameA: List<String>,
    val frameB: List<String> = frameA,
    /** Where it sets off from (an animal's tile); null = anywhere. */
    val home: com.islandsurvival.app.domain.Tile? = null,
    /**
     * The house an islander lives in: their walk starts at its door, they step out of it when
     * they come out and walk back in when they go home (0.60.17).
     */
    val house: com.islandsurvival.app.domain.Tile? = null,
    /** The art is drawn facing left (head on the left), so it is mirrored the other way. */
    val facesLeft: Boolean = false,
)

/**
 * Animals whose pixel art faces left: without this they walk backwards (0.60.20). Penguin and
 * panda face the viewer, so either way looks the same.
 */
internal val leftFacingAnimals = setOf(
    com.islandsurvival.app.domain.BuildingType.PIGLET,
    com.islandsurvival.app.domain.BuildingType.SHIBA,
    com.islandsurvival.app.domain.BuildingType.CORGI,
    com.islandsurvival.app.domain.BuildingType.CAPYBARA,
    com.islandsurvival.app.domain.BuildingType.FOX,
    com.islandsurvival.app.domain.BuildingType.ALPACA,
)
internal val leftFacingCritters = setOf(Critter.CAT, Critter.DOG, Critter.RABBIT)

/** Hat/hair and shirt colours (sprite palette letters) for each islander's little walking figure. */
private val islanderColours: Map<Islander, Pair<Char, Char>> = mapOf(
    Islander.FISHER to ('B' to 'b'),
    Islander.BAKER to ('V' to 'e'),
    Islander.CARPENTER to ('G' to 'T'),
    Islander.FLORIST to ('h' to 'Z'),
    Islander.CAPTAIN to ('N' to 'A'),
    Islander.PAINTER to ('M' to 'q'),
)

// Two separate eyes (0.56.0: the old pair of touching pixels read as a black bar across the face).
private val figure = listOf(
    "..HHHH..",
    ".HHHHHH.",
    ".oooooo.",
    ".okooko.",
    "..oooo..",
    ".SSSSSS.",
    "oSSSSSSo",
    ".SSSSSS.",
    "..KKKK..",
)
private val legsA = "..K..K.."
private val legsB = ".K....K."

/** An islander's walking figure, two frames. */
fun islanderWalker(who: Islander, house: com.islandsurvival.app.domain.Tile? = null): WalkerSprite {
    val (hat, shirt) = islanderColours[who] ?: ('D' to 'B')
    fun frame(legs: String) = (figure + legs).map { row -> row.replace('H', hat).replace('S', shirt) }
    return WalkerSprite(who.name, frame(legsA), frame(legsB), house = house)
}

/** Hat and shirt colours for the villagers, so no two in a row look alike. */
private val villagerColours = listOf('R' to 'Y', 'k' to 'G', 'T' to 'h', 'M' to 'V', 'B' to 'O', 'H' to 'N', 'd' to 'Q', 'C' to 'R', 'l' to 'M', 'G' to 'B')

/** The [i]-th villager walking around (0.58.0). */
fun villagerWalker(i: Int): WalkerSprite {
    val (hat, shirt) = villagerColours[i % villagerColours.size]
    fun frame(legs: String) = (figure + legs).map { row -> row.replace('H', hat).replace('S', shirt) }
    return WalkerSprite("VILLAGER-$i", frame(legsA), frame(legsB))
}

/** A bought animal walking from its tile (0.58.0): its picture, legs shuffling on the bottom row. */
fun animalWalker(b: com.islandsurvival.app.domain.PlacedBuilding): WalkerSprite? {
    val art = ExtraSprites.sprites[b.type] ?: return null
    val trimmed = art.dropWhile { it.all { c -> c == '.' } }
    val step = trimmed.dropLast(1) + trimmed.last().let { it.drop(1) + it.first() }
    return WalkerSprite("ANIMAL-${b.id}", trimmed, step, home = com.islandsurvival.app.domain.Tile(b.x, b.y), facesLeft = b.type in leftFacingAnimals)
}

/** The island owner (主角), dressed as the player chose. */
fun ownerWalker(a: com.islandsurvival.app.domain.Avatar): WalkerSprite =
    WalkerSprite("OWNER", com.islandsurvival.app.domain.Avatar.rows(a), com.islandsurvival.app.domain.Avatar.rows(a, step = true))

/** An animal: its legs shuffle by shifting the bottom row one pixel. */
fun critterWalker(c: Critter): WalkerSprite {
    val b = c.art.dropLast(1) + c.art.last().let { it.drop(1) + it.first() }
    return WalkerSprite(c.name, c.art, b, facesLeft = c in leftFacingCritters)
}

/**
 * Draws [rows] standing on [ground] (screen position of the walker's feet), [px] per pixel,
 * mirrored when facing left.
 */
fun DrawScope.drawWalker(rows: List<String>, ground: Offset, px: Float, facingRight: Boolean) {
    val width = rows.maxOf { it.length }
    val left = ground.x - width * px / 2f
    val top = ground.y - rows.size * px
    // A soft shadow under the feet
    drawOval(
        androidx.compose.ui.graphics.Color.Black,
        Offset(ground.x - width * px * 0.4f, ground.y - px * 0.6f),
        Size(width * px * 0.8f, px * 1.2f),
        alpha = 0.18f,
    )
    rows.forEachIndexed { y, row ->
        row.forEachIndexed { x, ch ->
            val c = Sprites.palette[ch] ?: return@forEachIndexed
            val col = if (facingRight) x else width - 1 - x
            drawRect(c, Offset(left + col * px, top + y * px), Size(px + 0.4f, px + 0.4f))
        }
    }
}
