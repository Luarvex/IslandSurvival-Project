package com.islandsurvival.app.domain

/**
 * How much bigger the numbers get with the island's level. Lv1 is ×1 everywhere, so a new
 * player's numbers are the ones in PLAN. Applied where focus pays out and where it costs:
 *
 * - XP from focus: ×(1 + (level − 1) / 20) → Lv21 ×2, Lv100 ×5.95 (levels take far more XP later).
 * - Coins from focus, and coins lost by giving up: ×(1 + (level − 1) / 50) → Lv51 ×2, Lv100 ×2.98.
 * - HP gained and lost (completion heal, the daily first-session bonus, giving up, starving,
 *   healing items): ×(max HP ÷ 50), so they stay the same share of the bar as max HP grows
 *   (Lv10 ×1.94, Lv50 ×9.02, Lv100 ×24.78).
 */
object LevelScale {
    fun xpFactor(level: Int): Double = 1.0 + (lv(level) - 1) / 20.0
    fun coinFactor(level: Int): Double = 1.0 + (lv(level) - 1) / 50.0
    fun hpFactor(level: Int): Double = HpRules.max(lv(level)).toDouble() / EconomyRules.HP_MAX_START

    fun xp(amount: Int, level: Int): Int = scale(amount, xpFactor(level))
    fun coins(amount: Int, level: Int): Int = scale(amount, coinFactor(level))
    fun hp(amount: Int, level: Int): Int = scale(amount, hpFactor(level))

    private fun lv(level: Int) = level.coerceIn(1, Progression.MAX_LEVEL)
    private fun scale(amount: Int, f: Double): Int = Math.round(amount * f).toInt()
}
