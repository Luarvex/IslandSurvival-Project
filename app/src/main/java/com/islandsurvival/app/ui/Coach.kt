package com.islandsurvival.app.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.runtime.State
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloat
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.islandsurvival.app.domain.Guide
import com.islandsurvival.app.domain.tr
import kotlin.math.roundToInt

/**
 * Coach marks (競賽版 0.80.9): the tour points at the one thing to tap next — the screen dims
 * around it, a ring pulses on it, and 露米 says in one line what to do there.
 *
 * Anything the tour may point at carries [coachMark] with a key; the tour picks the key
 * ([GameViewModel.coach]) and [CoachOverlay] cuts the hole where that mark is. A mark that is
 * not on screen (scrolled away, not composed yet) has no bounds, and the tour falls back to its
 * card with 帶我去, so a player is never left with nothing to tap.
 */
object CoachMarks {
    /** Where each mark is, in the activity's root coordinates. */
    val bounds = mutableStateMapOf<String, Rect>()

    /** The tour is on: marks report where they are (nothing is tracked otherwise). */
    var enabled by mutableStateOf(false)

    /** The mark the tour points at now (it pulses), or null. */
    var active by mutableStateOf<String?>(null)
}

/** What the tour points at: a [CoachMarks] key and the one line said there. */
data class Coach(
    val key: String,
    val hint: String,
    /**
     * The mark is in a bottom sheet (its own window): the sheet already dims the screen, so only
     * the ring and the hint inside the sheet show.
     */
    val inSheet: Boolean = false,
)

/**
 * Makes this element something the tour can point at under [key]. When it is the
 * [CoachMarks.active] one, a ring pulses around it (drawn here, so it shows inside sheets too).
 */
fun Modifier.coachMark(key: String): Modifier = composed {
    if (!CoachMarks.enabled) return@composed this
    DisposableEffect(key) { onDispose { CoachMarks.bounds.remove(key) } }
    val on = CoachMarks.active == key
    val ring = MaterialTheme.colorScheme.primary
    val pulse = coachPulse(on)
    val density = LocalDensity.current
    this
        .onGloballyPositioned { c -> if (c.isAttached) CoachMarks.bounds[key] = c.boundsInRoot() }
        .then(
            if (!on) Modifier else Modifier.drawWithContent {
                drawContent()
                val p = pulse?.value ?: 0f
                val pad = with(density) { 3.dp.toPx() }
                val grow = with(density) { 10.dp.toPx() } * p
                val r = with(density) { 14.dp.toPx() }
                drawRoundRect(
                    color = ring,
                    topLeft = Offset(-pad, -pad),
                    size = Size(size.width + 2 * pad, size.height + 2 * pad),
                    cornerRadius = CornerRadius(r),
                    style = Stroke(with(density) { 3.dp.toPx() }),
                )
                if (pulse != null) drawRoundRect(
                    color = ring.copy(alpha = (1f - p) * 0.8f),
                    topLeft = Offset(-pad - grow, -pad - grow),
                    size = Size(size.width + 2 * (pad + grow), size.height + 2 * (pad + grow)),
                    cornerRadius = CornerRadius(r + grow),
                    style = Stroke(with(density) { 2.dp.toPx() }),
                )
            },
        )
}

/** 0 → 1 over and over while [on] (null with reduced motion: the ring then just stays). */
@Composable
private fun coachPulse(on: Boolean): State<Float>? {
    if (!on || LocalReducedMotion.current) return null
    return rememberInfiniteTransition(label = "coach").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1_100, easing = LinearEasing), RepeatMode.Restart),
        label = "coach-pulse",
    )
}

/**
 * The dimmed screen with a hole over [target] (root coordinates), a bouncing arrow and 露米's
 * bubble with [coach]'s line. Taps outside the hole are swallowed, so the one thing to do is
 * clear; 跳過教學 on the bubble always gets out.
 */
@Composable
fun CoachOverlay(coach: Coach, target: Rect, onSkip: () -> Unit, title: String) {
    var origin by remember { mutableStateOf(Offset.Zero) }
    val density = LocalDensity.current
    val pulse = coachPulse(true)
    val scrim = Color.Black.copy(alpha = 0.6f)
    val arrow = MaterialTheme.colorScheme.primary
    Box(
        Modifier.fillMaxSize()
            .onGloballyPositioned { origin = it.boundsInRoot().topLeft }
            .testTag("coach"),
    ) {
        val pad = with(density) { 6.dp.toPx() }
        val hole = target.translate(-origin.x, -origin.y).inflate(pad)
        // The dim is the four bands around the hole; they also swallow taps outside it.
        Blocker(Rect(0f, 0f, Float.MAX_VALUE, hole.top), scrim)
        Blocker(Rect(0f, hole.bottom, Float.MAX_VALUE, Float.MAX_VALUE), scrim)
        Blocker(Rect(0f, hole.top, hole.left, hole.bottom), scrim)
        Blocker(Rect(hole.right, hole.top, Float.MAX_VALUE, hole.bottom), scrim)
        Canvas(Modifier.fillMaxSize()) {
            // The arrow, between the hole and the bubble, nudging towards the hole.
            val below = hole.center.y < size.height / 2
            val bob = with(density) { 6.dp.toPx() } * (pulse?.value?.let { kotlin.math.sin(it * Math.PI * 2).toFloat() } ?: 0f)
            val tipY = if (below) hole.bottom + with(density) { 6.dp.toPx() } + bob else hole.top - with(density) { 6.dp.toPx() } - bob
            val baseY = if (below) tipY + with(density) { 18.dp.toPx() } else tipY - with(density) { 18.dp.toPx() }
            val half = with(density) { 12.dp.toPx() }
            val x = hole.center.x.coerceIn(half, size.width - half)
            drawPath(
                Path().apply {
                    moveTo(x, tipY)
                    lineTo(x - half, baseY)
                    lineTo(x + half, baseY)
                    close()
                },
                arrow,
            )
        }
        // 露米's bubble, on the far side of the arrow.
        CoachBubbleLayout(hole) {
            CoachBubble(title, coach.hint, onSkip)
        }
    }
}

/** A dimmed band of the screen (clipped to it) that takes taps and does nothing with them. */
@Composable
private fun Blocker(r: Rect, color: Color) {
    val l = r.left.coerceAtLeast(0f)
    val t = r.top.coerceAtLeast(0f)
    Box(
        Modifier
            .offset { IntOffset(l.roundToInt(), t.roundToInt()) }
            .layout { m, c ->
                val w = (r.right.coerceAtMost(c.maxWidth.toFloat()) - l).coerceAtLeast(0f).roundToInt()
                val h = (r.bottom.coerceAtMost(c.maxHeight.toFloat()) - t).coerceAtLeast(0f).roundToInt()
                val p = m.measure(Constraints.fixed(w, h))
                layout(w, h) { p.place(0, 0) }
            }
            .background(color)
            .pointerInput(Unit) { detectTapGestures { } },
    )
}

/** Places the bubble below the hole when the hole is in the top half, else above it. */
@Composable
private fun CoachBubbleLayout(hole: Rect, content: @Composable () -> Unit) {
    val density = LocalDensity.current
    Layout(content = content, modifier = Modifier.fillMaxSize()) { measurables, c ->
        val side = with(density) { 16.dp.roundToPx() }
        val gap = with(density) { 30.dp.roundToPx() }
        val maxW = minOf(c.maxWidth - 2 * side, with(density) { 380.dp.roundToPx() }).coerceAtLeast(0)
        val p = measurables.first().measure(Constraints(maxWidth = maxW))
        val below = hole.center.y < c.maxHeight / 2f
        val x = (hole.center.x - p.width / 2f).roundToInt().coerceIn(side, (c.maxWidth - side - p.width).coerceAtLeast(side))
        val y = if (below) (hole.bottom + gap).roundToInt() else (hole.top - gap - p.height).roundToInt()
        layout(c.maxWidth, c.maxHeight) { p.place(x, y.coerceIn(0, (c.maxHeight - p.height).coerceAtLeast(0))) }
    }
}

@Composable
private fun CoachBubble(title: String, hint: String, onSkip: () -> Unit) {
    val on = MaterialTheme.colorScheme.onPrimaryContainer
    Surface(
        color = MaterialTheme.colorScheme.primaryContainer,
        shape = RoundedCornerShape(20.dp),
        shadowElevation = 6.dp,
        modifier = Modifier.testTag("coach-bubble"),
    ) {
        Row(
            Modifier.padding(start = Spacing.md, end = Spacing.xs, top = Spacing.sm, bottom = Spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PixelArt(Guide.art, Modifier.size(32.dp))
            Spacer(Modifier.width(Spacing.sm))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.labelMedium, color = on)
                Text(
                    hint,
                    style = MaterialTheme.typography.titleSmall,
                    color = on,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }.testTag("coach-hint"),
                )
            }
            TextButton(onClick = onSkip, modifier = Modifier.heightIn(min = TouchTarget).testTag("coach-skip")) {
                Text(tr("跳過", "Skip"), color = on)
            }
        }
    }
}

/** The hint inside a sheet, above the ringed button (the overlay can't draw over a sheet). */
@Composable
fun CoachSheetHint(vm: GameViewModel, key: String) {
    val c = vm.coach() ?: return
    if (c.key != key) return
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = Spacing.xs).testTag("coach-sheet-hint")) {
        PixelArt(Guide.art, Modifier.size(28.dp))
        Spacer(Modifier.width(Spacing.sm))
        Text(c.hint, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
    }
}
