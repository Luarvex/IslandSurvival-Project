package com.islandsurvival.app.domain

/**
 * Fences are the only buildings with a direction (0.23.0; general turning was removed). Each
 * fence is sold in six shapes, drawn along the tile's edges so neighbouring pieces join up:
 * two straight runs and four corners. An arm runs from the tile centre towards a neighbour:
 * +x is the tile to the lower right on screen, −x upper left, +y lower left, −y upper right.
 */
enum class FenceArm { MINUS_X, MINUS_Y, PLUS_X, PLUS_Y }

enum class FenceShape(private val labelText: Txt, val arms: Set<FenceArm>) {
    ALONG_X(Txt("╲", "╲"), setOf(FenceArm.MINUS_X, FenceArm.PLUS_X)),
    ALONG_Y(Txt("╱", "╱"), setOf(FenceArm.MINUS_Y, FenceArm.PLUS_Y)),
    /** Arms run down to the lower left and lower right: the corner points up. */
    CORNER_TOP(Txt("轉角（上）", "Corner (top)"), setOf(FenceArm.PLUS_X, FenceArm.PLUS_Y)),
    CORNER_BOTTOM(Txt("轉角（下）", "Corner (bottom)"), setOf(FenceArm.MINUS_X, FenceArm.MINUS_Y)),
    CORNER_LEFT(Txt("轉角（左）", "Corner (left)"), setOf(FenceArm.PLUS_X, FenceArm.MINUS_Y)),
    CORNER_RIGHT(Txt("轉角（右）", "Corner (right)"), setOf(FenceArm.MINUS_X, FenceArm.PLUS_Y)),
    ;

    val label: String get() = labelText.toString()
}

/** A fence piece: the fence whose pixel art it uses, and its shape. */
data class FencePiece(val art: BuildingType, val shape: FenceShape)

object Fences {
    val PIECES: Map<BuildingType, FencePiece> by lazy {
        fun set(art: BuildingType, vararg pieces: Pair<BuildingType, FenceShape>) =
            pieces.map { (t, shape) -> t to FencePiece(art, shape) }
        (
            set(
                BuildingType.FENCE,
                BuildingType.FENCE to FenceShape.ALONG_X,
                BuildingType.FENCE_Y to FenceShape.ALONG_Y,
                BuildingType.FENCE_CORNER_TOP to FenceShape.CORNER_TOP,
                BuildingType.FENCE_CORNER_BOTTOM to FenceShape.CORNER_BOTTOM,
                BuildingType.FENCE_CORNER_LEFT to FenceShape.CORNER_LEFT,
                BuildingType.FENCE_CORNER_RIGHT to FenceShape.CORNER_RIGHT,
            ) + set(
                BuildingType.WINTER_ICICLE_FENCE,
                BuildingType.WINTER_ICICLE_FENCE to FenceShape.ALONG_X,
                BuildingType.WINTER_ICICLE_FENCE_Y to FenceShape.ALONG_Y,
                BuildingType.WINTER_ICICLE_FENCE_CORNER_TOP to FenceShape.CORNER_TOP,
                BuildingType.WINTER_ICICLE_FENCE_CORNER_BOTTOM to FenceShape.CORNER_BOTTOM,
                BuildingType.WINTER_ICICLE_FENCE_CORNER_LEFT to FenceShape.CORNER_LEFT,
                BuildingType.WINTER_ICICLE_FENCE_CORNER_RIGHT to FenceShape.CORNER_RIGHT,
            )
        ).toMap()
    }

    fun of(type: BuildingType): FencePiece? = PIECES[type]

    /** Another shape of a fence: it borrows that fence's pixel art instead of having its own. */
    fun isExtraShape(type: BuildingType): Boolean = PIECES[type]?.let { it.art != type } == true
}
