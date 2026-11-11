package com.islandsurvival.app.domain

/** How the shop shows a building or item for the player's level (競賽版 0.60.9). */
enum class ShopReveal {
    /** Unlocked (or already owned): shown as usual. */
    OPEN,
    /** Unlocks at the very next level: shown, but see-through and locked. */
    NEXT,
    /** Two or more levels away: a "？" card with only the level it unlocks at. */
    HIDDEN,
    ;

    companion object {
        fun of(unlockLevel: Int, level: Int, owned: Boolean = false): ShopReveal = when {
            owned || unlockLevel <= level -> OPEN
            unlockLevel == level + 1 -> NEXT
            else -> HIDDEN
        }

        /** See-through for [NEXT]. */
        const val NEXT_ALPHA = 0.5f
        val HIDDEN_NAME: String get() = tr("？？？", "???")
    }
}
