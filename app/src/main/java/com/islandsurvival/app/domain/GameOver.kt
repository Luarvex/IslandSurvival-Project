package com.islandsurvival.app.domain

/** HP fell to 0: the island drops from Lv [fromLevel] to Lv [toLevel] and starts that level's XP over. */
data class GameOver(val fromLevel: Int, val toLevel: Int, val xpLost: Int)

/**
 * Game Over (競賽版 0.60.9): when HP goes from above 0 to 0 (a failed focus, or starving), the
 * player loses one level and all XP inside it: the XP goes back to the start of the level below
 * (Lv1 stays Lv1 with 0 XP). A fire charm that keeps HP at 1 also keeps the level. HP already at
 * 0 doesn't count again until it has come back up. Level-up gifts are once per level ever, so
 * climbing back gives no second set.
 */
object GameOverRules {
    fun happens(hpBefore: Int, hpAfter: Int): Boolean = hpBefore > 0 && hpAfter <= 0

    /** The XP after a Game Over at [xp], and what was lost. */
    fun penalty(xp: Int): Pair<Int, GameOver> {
        val level = Progression.levelFor(xp)
        val to = (level - 1).coerceAtLeast(1)
        val newXp = Progression.xpForLevel(to)
        return newXp to GameOver(level, to, (xp - newXp).coerceAtLeast(0))
    }

    fun note(g: GameOver): String =
        if (g.fromLevel > g.toLevel) tr("HP 歸零，Game Over：等級 Lv ${g.fromLevel} → Lv ${g.toLevel}，經驗值歸零", "HP hit 0, Game Over: Lv ${g.fromLevel} → Lv ${g.toLevel}, XP reset")
        else tr("HP 歸零，Game Over：經驗值歸零", "HP hit 0, Game Over: XP reset")
}
