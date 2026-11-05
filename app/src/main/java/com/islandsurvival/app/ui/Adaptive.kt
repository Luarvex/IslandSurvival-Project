package com.islandsurvival.app.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp

/**
 * Tablets, unfolded foldables and other wide windows (600 dp and up, the Material "medium"
 * width class): the tabs move to a navigation rail on the side, and text-heavy pages keep a
 * readable width instead of stretching across the screen.
 */
object Adaptive {
    /** Narrowest window that counts as wide. */
    const val WIDE_MIN_DP = 600

    /** Text and list pages never grow past this. */
    val ReadableMax = 720.dp

    /** Phones stay upright; anything this wide on its short side may turn. */
    fun isTablet(smallestWidthDp: Int): Boolean = smallestWidthDp >= WIDE_MIN_DP
}

/** The window is wide enough for the rail layout. */
@Composable
fun isWideWindow(): Boolean = LocalConfiguration.current.screenWidthDp >= Adaptive.WIDE_MIN_DP

/**
 * Centres [content] in a column at most [Adaptive.ReadableMax] wide. On a phone it simply fills
 * the screen, so pages can always wrap themselves in it.
 */
@Composable
fun ReadableWidth(content: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Box(Modifier.widthIn(max = Adaptive.ReadableMax).fillMaxWidth().fillMaxHeight()) { content() }
    }
}
