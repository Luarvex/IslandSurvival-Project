package com.islandsurvival.app.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.DrawScope
import com.islandsurvival.app.domain.Fish

/**
 * What each catch looks like (0.82.1): 12×12 pixel art in the island's palette ([Sprites.palette]),
 * facing left like the fish coming in to the dock. Before, every catch was the same little fish
 * in a different colour (a squid was a pink fish); now a squid has its tentacles, a puffer its
 * spikes, a crab its claws. Used on the line, for the catch and in the fish log.
 */
object FishSprites {
    fun of(f: Fish): List<String> = when (f) {
        Fish.OLD_BOOT -> listOf(
            "............", "...wwwww....", "...wWVWw....", "...wWWWw....",
            "...wWVWw....", "...wWWWw....", "...wWWWwww..", "..wWWWWWWWw.",
            ".wWWWWWWWWWw", ".wwwwwwwwwww", ".kkkkkkkkkkk", "............",
        )
        Fish.SARDINE -> listOf(
            "............", "............", "............", "....vvvvv...",
            "..vvvvvvvv.v", ".vkvvvvvvvvv", ".lllllllllv.", "..llllllll.v",
            "....llll....", "............", "............", "............",
        )
        Fish.MACKEREL -> listOf(
            "............", "............", "....NBNBN...", "..BNBNBNBN.B",
            ".BkBNBNBNBBB", ".BBBBBBBBBB.", ".iiiiiiiiiBB", "..iiiiiiii.B",
            "....iiii....", "............", "............", "............",
        )
        Fish.CLOWNFISH -> listOf(
            "............", "............", "....UUk.....", "...UVUUVUk..",
            "..UUVUUVUUkU", ".UkVUUUVUUUU", ".UUVUUUVUUUU", "..UUVUUVUUkU",
            "...UVUUVUk..", "....UUk.....", "............", "............",
        )
        Fish.SQUID -> listOf(
            ".....hh.....", "....hhhh....", "...hhLhhh...", "..hhhhhhhh..",
            "...hLhhhh...", "...hhhhLh...", "...hhhhhh...", "...VkhhVk...",
            "...hhhhhh...", "..h.hh.hh.h.", ".h..h..h..h.", "h..h....h..h",
        )
        Fish.PUFFER -> listOf(
            "............", "....e..e....", "..e.YYYY.e..", "...YYYYYY...",
            ".eYkYYYYYYe.", "..YYYYYYYY.Y", ".eYYYYYYYYYY", "..yyyyyyyy.Y",
            ".eyyyyyyyye.", "...yyyyyy...", "..e..yy..e..", "............",
        )
        Fish.TUNA -> listOf(
            "............", "......N.....", "....NNNN....", "..NNNNNNNN.N",
            ".NkNNNNNNNNN", "NNNNNNNNNYNN", "NiiiiiiiiYNN", ".iiiiiiiiiNN",
            "..iiiiiii..N", "......i.....", "............", "............",
        )
        Fish.GOLDEN_BREAM -> listOf(
            "............", ".....A......", "...AAAAA...V", "..AHHHHHA.AA",
            ".AkHyHHHHAAA", ".AHHHHyHHHA.", ".AHyHHHHHHAA", "..AHHHHHyA.A",
            "...AAAAAA...", ".V..........", "............", "............",
        )
        Fish.DIAMOND_CRAB -> listOf(
            "............", ".cc......cc.", "cCc......cCc", ".cC..V...Cc.",
            "..C.k..k.C..", "..CCCCCCCC..", ".CCcCCCCcCC.", "CCCCCVCCCCCC",
            ".CCcCCCCcCC.", ".C.C....C.C.", "C..C....C..C", "............",
        )
    }
}

/** Draws [rows] (12×12 pixel art) [size] wide, centred on [c]. */
fun DrawScope.drawPixelSprite(rows: List<String>, c: Offset, size: Float) {
    val px = size / 12f
    val left = c.x - size / 2f
    val top = c.y - size / 2f
    rows.forEachIndexed { y, row ->
        row.forEachIndexed { x, ch ->
            val color = Sprites.palette[ch] ?: return@forEachIndexed
            drawRect(color, topLeft = Offset(left + x * px, top + y * px), size = Size(px + 0.5f, px + 0.5f))
        }
    }
}
