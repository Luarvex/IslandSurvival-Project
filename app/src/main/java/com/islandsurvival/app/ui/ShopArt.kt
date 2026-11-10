package com.islandsurvival.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.Dp

/** One pixel badge placed in a picture: top-left and size as fractions of the picture's side. */
data class ArtPart(val badge: Badge, val x: Float, val y: Float, val size: Float)

/** Several pixel badges drawn together: a pile of coins, a chest with gems. */
@Composable
fun BadgeArt(parts: List<ArtPart>, size: Dp, modifier: Modifier = Modifier) {
    Canvas(modifier.size(size)) {
        val side = this.size.minDimension
        parts.forEach { p -> drawBadge(p.badge, Offset(p.x * side, p.y * side), p.size * side) }
    }
}

private fun DrawScope.drawBadge(badge: Badge, topLeft: Offset, side: Float) {
    val px = side / 12f
    badge.grid.forEachIndexed { y, row ->
        row.forEachIndexed { x, c ->
            val color = Badge.palette[c] ?: return@forEachIndexed
            drawRect(color, Offset(topLeft.x + x * px, topLeft.y + y * px), Size(px + 0.5f, px + 0.5f))
        }
    }
}

/** Pictures of piles of coins or diamonds, growing from a single one to an overflowing chest. */
object ShopArt {
    /** A pile of [base]: level 0 is one, then 3, 6, 10, a full chest, and a chest overflowing into a heap. */
    fun pile(base: Badge, level: Int): List<ArtPart> = when (level.coerceIn(0, 5)) {
        0 -> listOf(ArtPart(base, 0.18f, 0.18f, 0.64f))
        1 -> rows(base, listOf(2, 1), 0.46f)
        2 -> rows(base, listOf(3, 2, 1), 0.37f)
        3 -> rows(base, listOf(4, 3, 2, 1), 0.3f)
        4 -> listOf(ArtPart(Badge.CHEST, 0.08f, 0.16f, 0.84f)) + rows(base, listOf(3, 2), 0.3f, bottom = 0.46f)
        // The biggest: a chest behind, overflowing into a heap in front, and sparkles.
        else -> listOf(ArtPart(Badge.CHEST, 0.17f, 0.06f, 0.66f)) + rows(base, listOf(5, 4, 3), 0.25f) +
            listOf(ArtPart(Badge.STAR, 0.0f, 0.0f, 0.24f), ArtPart(Badge.STAR, 0.8f, 0.04f, 0.2f))
    }

    /**
     * Stacked rows, [counts] from the bottom row up, each badge [c] wide, overlapping a little.
     * Upper rows are drawn first so the front of the pile covers them.
     */
    private fun rows(base: Badge, counts: List<Int>, c: Float, bottom: Float = 0.97f): List<ArtPart> {
        return counts.mapIndexed { r, k ->
            // Overlap a little more when a wide row would not fit the picture.
            val step = if (k > 1) minOf(c * 0.78f, (1f - c) / (k - 1)) else 0f
            val width = c + (k - 1) * step
            val x0 = (1f - width) / 2f
            val y = bottom - c - r * c * 0.5f
            (0 until k).map { i -> ArtPart(base, x0 + i * step, y, c) }
        }.asReversed().flatten()
    }
}
