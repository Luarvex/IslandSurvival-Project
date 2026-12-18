package com.islandsurvival.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.withInfiniteAnimationFrameMillis
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.islandsurvival.app.domain.NewYear2027
import com.islandsurvival.app.domain.tr
import com.islandsurvival.app.platform.Sfx
import com.islandsurvival.app.platform.Sounds
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

/**
 * 1.0.15: the 2027 new-year animation, over everything, once ([NewYear2027]).
 *
 * A night sky fades in, 3‧2‧1 counts down, 2026 shows and its last digit rolls up to 7, then
 * fireworks go off behind 新年快樂 for as long as it stays up. Before the reveal a tap skips to
 * it; after the reveal a tap (or back) closes it. With "remove animations" on it simply appears,
 * already 2027, with the stars still and no fireworks.
 */
@Composable
fun NewYearOverlay(onSeen: () -> Unit, onDismiss: () -> Unit) {
    val reduced = LocalReducedMotion.current
    val start = if (reduced) 1f else 0f
    val sky = remember { Animatable(start) }
    val countPulse = remember { Animatable(0f) }
    var count by remember { mutableIntStateOf(if (reduced) 0 else 3) }
    val year = remember { Animatable(start) }
    val roll = remember { Animatable(start) }
    val title = remember { Animatable(start) }
    val greeting = remember { Animatable(start) }
    val button = remember { Animatable(start) }
    var revealed by remember { mutableStateOf(reduced) }
    // Frame clock for the stars and fireworks; fireStart is when the first rocket leaves.
    var now by remember { mutableLongStateOf(0L) }
    var fireStart by remember { mutableLongStateOf(-1L) }
    val scope = rememberCoroutineScope()
    var sequence by remember { mutableStateOf<Job?>(null) }

    fun reveal() {
        if (revealed) return
        revealed = true
        count = 0
        fireStart = now
        Sounds.play(Sfx.LEVEL_UP)
    }

    // On screen: it never comes back, even if the app is closed halfway.
    LaunchedEffect(Unit) { onSeen() }

    LaunchedEffect(Unit) {
        if (reduced) return@LaunchedEffect Sounds.play(Sfx.LEVEL_UP)
        launch {
            while (true) withInfiniteAnimationFrameMillis { now = it }
        }
        sequence = launch {
            launch { sky.animateTo(1f, tween(500)) }
            delay(400)
            for (n in 3 downTo 1) {
                count = n
                countPulse.snapTo(0f)
                countPulse.animateTo(1f, tween(750, easing = FastOutSlowInEasing))
            }
            count = 0
            year.animateTo(1f, tween(300))
            delay(300)
            reveal()
            launch { roll.animateTo(1f, spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessMediumLow)) }
            delay(200)
            launch { title.animateTo(1f, spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMediumLow)) }
            delay(300)
            launch { greeting.animateTo(1f, tween(400)) }
            delay(350)
            button.animateTo(1f, tween(300))
        }
    }

    // Before the reveal a tap skips to it; after, it closes.
    fun tap() {
        if (revealed && button.value > 0.5f) return onDismiss()
        sequence?.cancel()
        reveal()
        scope.launch {
            listOf(sky, year, roll, title, greeting, button).forEach { it.snapTo(1f) }
        }
    }
    BackHandler(onBack = onDismiss)

    Box(
        Modifier
            .fillMaxSize()
            .testTag("new-year")
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = { tap() }),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val a = sky.value
            drawRect(Brush.verticalGradient(listOf(NightTop.copy(alpha = 0.96f * a), NightBottom.copy(alpha = 0.92f * a))))
            // Stars: fixed places, a slow twinkle.
            for (i in 0 until 48) {
                val x = hash(i, 1) * size.width
                val y = hash(i, 2) * size.height * 0.75f
                val tw = if (reduced) 0.7f else 0.45f + 0.55f * ((sin(now / 600.0 + i * 1.7) + 1) / 2).toFloat()
                drawCircle(Color.White.copy(alpha = a * tw * (0.35f + 0.5f * hash(i, 3))), radius = (0.8f + 1.6f * hash(i, 4)).dp.toPx(), center = Offset(x, y))
            }
            if (fireStart < 0 || reduced) return@Canvas
            val t = now - fireStart
            for (shell in 0 until SHELLS) {
                val local = t - shell * 330L
                if (local < 0) continue
                val cycle = (local / PERIOD).toInt()
                val phase = (local % PERIOD).toFloat() / PERIOD
                val seed = shell * 31 + cycle * 7
                val x = (0.12f + 0.76f * hash(seed, 5)) * size.width
                val top = (0.10f + 0.30f * hash(seed, 6)) * size.height
                val color = Sparks[(seed % Sparks.size + Sparks.size) % Sparks.size]
                if (phase < RISE) {
                    // The rocket going up, with a short trail.
                    val q = phase / RISE
                    val y = size.height - (size.height - top) * (1 - (1 - q).pow(2))
                    drawLine(color.copy(alpha = 0.5f), Offset(x, y), Offset(x, y + 22.dp.toPx()), strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
                    drawCircle(Color.White, radius = 2.5.dp.toPx(), center = Offset(x, y))
                } else {
                    val q = (phase - RISE) / (1 - RISE)
                    val c = Offset(x, top)
                    val reach = size.minDimension * (0.14f + 0.08f * hash(seed, 7)) * (1 - (1 - q).pow(3))
                    val fall = q * q * 48.dp.toPx()
                    val alpha = (1 - q).pow(1.3f)
                    // A short white flash where it bursts.
                    if (q < 0.12f) drawCircle(Color.White.copy(alpha = 0.5f * (1 - q / 0.12f)), radius = 6.dp.toPx() + reach * 0.3f, center = c)
                    for (k in 0 until 36) {
                        val ang = (2 * PI * k / 36 + hash(seed, k) * 0.25).toFloat()
                        // Three shells of sparks, so it fills out instead of reading as a ring.
                        val d = reach * (when (k % 3) { 0 -> 1f; 1 -> 0.68f; else -> 0.4f }) * (0.88f + 0.12f * hash(seed + k, 8))
                        val p = c + Offset(cos(ang) * d, sin(ang) * d + fall)
                        drawCircle((if (k % 5 == 0) Color.White else color).copy(alpha = alpha), radius = (2.6f - 1.2f * q).dp.toPx(), center = p)
                    }
                }
            }
        }

        Column(
            Modifier.safeDrawingPadding().padding(24.dp).widthIn(max = 420.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(Modifier.heightIn(min = 140.dp), contentAlignment = Alignment.Center) {
                if (count > 0) {
                    // 3‧2‧1: each lands big and fades.
                    val p = countPulse.value
                    Text(
                        "$count",
                        fontSize = 120.sp,
                        fontWeight = FontWeight.Black,
                        color = Color.White,
                        modifier = Modifier.testTag("new-year-count").graphicsLayer {
                            val s = 1.6f - 0.6f * p.coerceAtMost(0.5f) * 2
                            scaleX = s; scaleY = s
                            alpha = if (p < 0.7f) (p / 0.15f).coerceAtMost(1f) else (1 - p) / 0.3f
                        },
                    )
                } else {
                    YearRoll(year.value, roll.value)
                }
            }
            Column(
                Modifier.graphicsLayer {
                    alpha = title.value.coerceIn(0f, 1f)
                    translationY = (1f - title.value) * 24.dp.toPx()
                    val s = 0.8f + 0.2f * title.value
                    scaleX = s; scaleY = s
                },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    tr("新年快樂！", "Happy New Year!"),
                    fontSize = 32.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    modifier = Modifier.semantics { heading(); liveRegion = LiveRegionMode.Polite },
                )
            }
            Spacer(Modifier.height(Spacing.sm))
            Text(
                tr("2027，島上也要一起變得更好。", "2027: here's to a better island, together."),
                style = MaterialTheme.typography.bodyLarge,
                color = Color.White.copy(alpha = 0.85f),
                modifier = Modifier.alpha(greeting.value.coerceIn(0f, 1f)),
            )
            Spacer(Modifier.height(Spacing.xl))
            Button(
                onClick = onDismiss,
                enabled = button.value > 0.5f,
                shapes = ButtonDefaults.shapes(),
                colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = NightTop),
                modifier = Modifier.heightIn(min = TouchTarget).alpha(button.value.coerceIn(0f, 1f)).testTag("new-year-ok"),
            ) { Text(tr("迎接 2027", "Into 2027")) }
        }
        if (!revealed) {
            Text(
                tr("點一下跳過", "Tap to skip"),
                style = MaterialTheme.typography.labelMedium,
                color = Color.White.copy(alpha = 0.5f * sky.value),
                modifier = Modifier.align(Alignment.BottomCenter).safeDrawingPadding().padding(bottom = Spacing.xl),
            )
        }
    }
}

/** 202 and a last digit that rolls from 6 up to 7. */
@Composable
private fun YearRoll(shown: Float, roll: Float) {
    val style = TextStyle(
        fontSize = 96.sp,
        fontWeight = FontWeight.Black,
        color = Gold,
        shadow = Shadow(Gold.copy(alpha = 0.55f), blurRadius = 28f),
    )
    val label = if (roll >= 0.5f) "${NewYear2027.TO}" else "${NewYear2027.FROM}"
    Row(
        Modifier
            .testTag("new-year-year")
            .clearAndSetSemantics { contentDescription = label }
            .graphicsLayer { alpha = shown.coerceIn(0f, 1f) },
    ) {
        Text("${NewYear2027.TO / 10}", style = style)
        Box(Modifier.clipToBounds()) {
            Text(
                "${NewYear2027.FROM % 10}",
                style = style,
                modifier = Modifier.graphicsLayer { translationY = -roll * size.height; alpha = (1 - roll).coerceIn(0f, 1f) },
            )
            Text(
                "${NewYear2027.TO % 10}",
                style = style,
                modifier = Modifier.graphicsLayer { translationY = (1 - roll) * size.height; alpha = roll.coerceIn(0f, 1f) },
            )
        }
    }
}

/** A steady 0..1 for (a, b): the same stars and shells every time. */
private fun hash(a: Int, b: Int): Float {
    var h = a * 374_761_393 + b * 668_265_263
    h = (h xor (h ushr 13)) * 1_274_126_177
    h = h xor (h ushr 16)
    return (h and 0xFFFFFF) / 16_777_215f
}

private const val SHELLS = 7
private const val PERIOD = 2_300L
/** The share of a shell's period spent going up. */
private const val RISE = 0.24f

private val Gold = Color(0xFFFFCF4D)
private val NightTop = Color(0xFF0B1033)
private val NightBottom = Color(0xFF231A52)
private val Sparks = listOf(Gold, Color(0xFFFF7A7A), Color(0xFF7AE0FF), Color(0xFFFF9BE0), Color(0xFF9BFFB0), Color(0xFFFFB86B))
