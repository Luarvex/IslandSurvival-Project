package com.islandsurvival.app.ui

import androidx.compose.animation.core.withInfiniteAnimationFrameMillis
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

/**
 * 1.0.15: fireworks, for the 2027 animation ([NewYearOverlay]) and the island on 2027-01-01
 * ([FireworksLayer]). Shells go up one after another, burst into three rings of sparks, drift
 * down and fade, then go up again somewhere else. Where and in what colour come from a fixed
 * hash, so the same time always draws the same picture.
 */
internal class FireworksShow(
    /** Shells in the air at once. */
    val shells: Int,
    /** One shell's whole life: going up, bursting, fading. */
    val periodMs: Long,
    /** How far apart the shells start. */
    val staggerMs: Long,
    /** Where they burst, as a share of the height from the top. */
    val top: ClosedFloatingPointRange<Float>,
    /** The burst's size, as a share of the shorter side. */
    val reach: Float,
    /** Bigger sparks, to show against the island's light daytime sky. */
    val sparkScale: Float = 1f,
) {
    companion object {
        /** The 2027 animation: a new burst about every 0.7 s. */
        val Celebration = FireworksShow(shells = 6, periodMs = 4_200, staggerMs = 700, top = 0.10f..0.40f, reach = 0.15f)

        /** Over the island all of 2027-01-01: gentler, a burst about every 1.3 s. */
        val Island = FireworksShow(shells = 4, periodMs = 5_200, staggerMs = 1_300, top = 0.12f..0.45f, reach = 0.12f, sparkScale = 1.35f)
    }
}

/** The share of a shell's life spent going up. */
private const val RISE = 0.22f

/** Draws [show] [t] ms after the first shell left. */
internal fun DrawScope.drawFireworks(show: FireworksShow, t: Long) {
    if (t < 0) return
    for (shell in 0 until show.shells) {
        val local = t - shell * show.staggerMs
        if (local < 0) continue
        val cycle = (local / show.periodMs).toInt()
        val phase = (local % show.periodMs).toFloat() / show.periodMs
        val seed = shell * 31 + cycle * 7
        val x = (0.12f + 0.76f * fireworkHash(seed, 5)) * size.width
        val top = (show.top.start + (show.top.endInclusive - show.top.start) * fireworkHash(seed, 6)) * size.height
        val color = Sparks[seed % Sparks.size]
        if (phase < RISE) {
            // The rocket going up, slowing near the top, with a short trail.
            val q = phase / RISE
            val y = size.height - (size.height - top) * (1 - (1 - q).pow(2))
            drawLine(color.copy(alpha = 0.5f), Offset(x, y), Offset(x, y + 22.dp.toPx()), strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
            drawCircle(Color.White, radius = 2.5.dp.toPx(), center = Offset(x, y))
        } else {
            val q = (phase - RISE) / (1 - RISE)
            val c = Offset(x, top)
            val reach = size.minDimension * (show.reach + 0.06f * fireworkHash(seed, 7)) * (1 - (1 - q).pow(3))
            val fall = q * q * 40.dp.toPx()
            val alpha = (1 - q).pow(1.6f)
            // A short white flash where it bursts.
            if (q < 0.08f) drawCircle(Color.White.copy(alpha = 0.5f * (1 - q / 0.08f)), radius = 6.dp.toPx() + reach * 0.3f, center = c)
            for (k in 0 until 36) {
                val ang = (2 * PI * k / 36 + fireworkHash(seed, k) * 0.25).toFloat()
                // Three rings of sparks, so it fills out instead of reading as one ring.
                val d = reach * (when (k % 3) { 0 -> 1f; 1 -> 0.68f; else -> 0.4f }) * (0.88f + 0.12f * fireworkHash(seed + k, 8))
                val p = c + Offset(cos(ang) * d, sin(ang) * d + fall)
                drawCircle((if (k % 5 == 0) Color.White else color).copy(alpha = alpha), radius = (2.6f - 1.2f * q).dp.toPx() * show.sparkScale, center = p)
            }
        }
    }
}

/**
 * Fireworks over the island all of 2027-01-01 ([com.islandsurvival.app.domain.NewYear2027.fireworks]).
 * It draws only (taps go through to the map). With reduced motion there are none.
 */
@Composable
fun FireworksLayer(on: Boolean, animate: Boolean, modifier: Modifier = Modifier) {
    if (!on || !animate) return
    var start by remember { mutableLongStateOf(-1L) }
    var now by remember { mutableLongStateOf(0L) }
    LaunchedEffect(Unit) {
        while (true) withInfiniteAnimationFrameMillis {
            if (start < 0) start = it
            now = it
        }
    }
    Canvas(modifier.fillMaxSize().testTag("island-fireworks")) {
        if (start >= 0) drawFireworks(FireworksShow.Island, now - start)
    }
}

/** A steady 0..1 for (a, b): the same stars and shells every time. */
internal fun fireworkHash(a: Int, b: Int): Float {
    var h = a * 374_761_393 + b * 668_265_263
    h = (h xor (h ushr 13)) * 1_274_126_177
    h = h xor (h ushr 16)
    return (h and 0xFFFFFF) / 16_777_215f
}

private val Gold = Color(0xFFFFCF4D)
private val Sparks = listOf(Gold, Color(0xFFFF7A7A), Color(0xFF7AE0FF), Color(0xFFFF9BE0), Color(0xFF9BFFB0), Color(0xFFFFB86B))
