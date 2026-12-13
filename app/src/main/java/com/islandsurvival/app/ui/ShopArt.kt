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

/** Several pixel badges drawn together: a pile of coins, a chest with gems, a bundle's contents. */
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

/**
 * Shop pictures. Diamond and coin packs grow from a single one to an overflowing chest as the pack gets
 * bigger; each bundle shows a few of the things inside it instead of a plain gift box.
 */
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

    /** The pile level for the [index]-th of [count] packs, so the biggest pack is always the heap. */
    fun levelFor(index: Int, count: Int): Int = when {
        count <= 1 -> 0
        index >= count - 1 -> 5
        index == count - 2 -> 4
        else -> index.coerceAtMost(3)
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

    /** A few things from each bundle, arranged around its main one. */
    fun bundle(id: String): List<ArtPart> = when (id) {
        "bundle_pouch" -> listOf(
            ArtPart(Badge.COINS, 0.02f, 0.4f, 0.5f), ArtPart(Badge.POTION, 0.55f, 0.36f, 0.45f),
            ArtPart(Badge.ONIGIRI, 0.22f, 0.18f, 0.62f),
        )
        "bundle_starter" -> listOf(
            ArtPart(Badge.FLAG, 0.56f, 0.02f, 0.44f), ArtPart(Badge.ONIGIRI, 0.0f, 0.44f, 0.46f),
            ArtPart(Badge.SPROUT, 0.2f, 0.16f, 0.66f), ArtPart(Badge.STAR, 0.62f, 0.56f, 0.36f),
        )
        "bundle_survival" -> listOf(
            ArtPart(Badge.BENTO, 0.0f, 0.46f, 0.48f), ArtPart(Badge.POTION, 0.56f, 0.44f, 0.44f),
            ArtPart(Badge.HEART, 0.16f, 0.06f, 0.68f),
        )
        "bundle_explorer" -> listOf(
            ArtPart(Badge.FLAG, 0.0f, 0.12f, 0.5f), ArtPart(Badge.FLAG, 0.5f, 0.12f, 0.5f),
            ArtPart(Badge.FLAG, 0.24f, 0.0f, 0.56f), ArtPart(Badge.SPROUT, 0.28f, 0.48f, 0.48f),
        )
        "bundle_focus" -> listOf(
            ArtPart(Badge.TEA, 0.0f, 0.44f, 0.46f), ArtPart(Badge.MAGNET, 0.58f, 0.46f, 0.42f),
            ArtPart(Badge.BOOK, 0.18f, 0.04f, 0.66f),
        )
        "bundle_daily" -> listOf(
            ArtPart(Badge.COINS, 0.0f, 0.46f, 0.48f), ArtPart(Badge.CLOVER, 0.58f, 0.0f, 0.42f),
            ArtPart(Badge.CAKE, 0.2f, 0.14f, 0.66f), ArtPart(Badge.DIAMOND, 0.62f, 0.56f, 0.36f),
        )
        "bundle_rebuild" -> listOf(
            ArtPart(Badge.DROP, 0.0f, 0.44f, 0.46f), ArtPart(Badge.ELIXIR, 0.58f, 0.42f, 0.42f),
            ArtPart(Badge.SPROUT, 0.18f, 0.04f, 0.66f),
        )
        "bundle_spring" -> listOf(
            ArtPart(Badge.FLAG, 0.56f, 0.02f, 0.42f), ArtPart(Badge.CLOVER, 0.0f, 0.44f, 0.46f),
            ArtPart(Badge.SPROUT, 0.18f, 0.12f, 0.66f), ArtPart(Badge.BOOK, 0.6f, 0.54f, 0.38f),
        )
        "bundle_summer" -> listOf(
            ArtPart(Badge.CHARM, 0.0f, 0.44f, 0.46f), ArtPart(Badge.VACATION, 0.58f, 0.46f, 0.42f),
            ArtPart(Badge.TEA, 0.18f, 0.06f, 0.64f), ArtPart(Badge.FLAME, 0.66f, 0.0f, 0.3f),
        )
        "bundle_autumn" -> listOf(
            ArtPart(Badge.MAGNET, 0.0f, 0.44f, 0.46f), ArtPart(Badge.CAKE, 0.58f, 0.46f, 0.42f),
            ArtPart(Badge.COINS, 0.18f, 0.06f, 0.64f), ArtPart(Badge.CLOVER, 0.66f, 0.0f, 0.3f),
        )
        "bundle_winter" -> listOf(
            ArtPart(Badge.TEA, 0.0f, 0.42f, 0.46f), ArtPart(Badge.VACATION, 0.58f, 0.46f, 0.42f),
            ArtPart(Badge.CAKE, 0.18f, 0.06f, 0.64f), ArtPart(Badge.STAR, 0.66f, 0.0f, 0.3f),
        )
        "bundle_gems" -> listOf(ArtPart(Badge.CHEST, 0.06f, 0.16f, 0.84f)) +
            listOf(ArtPart(Badge.DIAMOND, 0.12f, 0.02f, 0.4f), ArtPart(Badge.DIAMOND, 0.48f, 0.02f, 0.4f), ArtPart(Badge.DIAMOND, 0.3f, 0.0f, 0.42f))
        "bundle_deluxe" -> listOf(ArtPart(Badge.CHEST, 0.06f, 0.18f, 0.82f)) + listOf(
            ArtPart(Badge.COINS, 0.0f, 0.08f, 0.42f), ArtPart(Badge.DIAMOND, 0.58f, 0.08f, 0.4f),
            ArtPart(Badge.CROWN, 0.26f, 0.0f, 0.5f),
        )
        else -> listOf(ArtPart(Badge.GIFT, 0.12f, 0.12f, 0.76f))
    }
}
