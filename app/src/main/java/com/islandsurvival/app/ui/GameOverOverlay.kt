package com.islandsurvival.app.ui

import com.islandsurvival.app.domain.tr
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.islandsurvival.app.domain.GameOver
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.sin

/**
 * HP fell to 0 ([com.islandsurvival.app.domain.GameOverRules]): the screen goes dark red, the
 * heart shakes and turns grey, "GAME OVER" drops in letter by letter over rising embers, then the
 * level ticks down and the XP bar drains. With "remove animations" on, it simply appears.
 */
@Composable
fun GameOverOverlay(g: GameOver, onDismiss: () -> Unit) {
    val reduced = LocalReducedMotion.current
    fun start() = Animatable(if (reduced) 1f else 0f)
    val scrim = remember { start() }
    val heart = remember { start() } // 0 → 1: shake, then fade to grey
    val letters = remember { List(TITLE.length) { start() } }
    val level = remember { start() } // the level chip, then the number ticking down
    val drain = remember { start() } // the XP bar emptying
    val button = remember { start() }

    LaunchedEffect(g) {
        if (reduced) return@LaunchedEffect
        launch { scrim.animateTo(1f, tween(500)) }
        launch {
            heart.animateTo(1f, keyframes { durationMillis = 900; 0.15f at 120; 0.5f at 450 })
        }
        delay(450)
        letters.forEach { l ->
            if (l.value == 0f) launch { l.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMediumLow)) }
            delay(70)
        }
        delay(350)
        level.animateTo(1f, tween(700, easing = FastOutSlowInEasing))
        drain.animateTo(1f, tween(900, easing = FastOutSlowInEasing))
        button.animateTo(1f, tween(300))
    }
    BackHandler(onBack = onDismiss)

    // Embers drifting up for as long as the screen is up (not with reduced motion).
    val t by if (reduced) {
        remember { mutableFloatStateOf(0f) }
    } else {
        rememberInfiniteTransition(label = "gameover").animateFloat(
            initialValue = 0f, targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(6_000, easing = LinearEasing), RepeatMode.Restart),
            label = "embers",
        )
    }

    val summary = com.islandsurvival.app.domain.GameOverRules.note(g)
    Box(
        Modifier
            .fillMaxSize()
            .testTag("game-over")
            .background(Brush.verticalGradient(listOf(Color(0xFF12060A), Color(0xFF3A0B0E), Color(0xFF5A1508))))
            .alpha(scrim.value.coerceIn(0f, 1f))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                // Taps go nowhere until the button shows, so the screen isn't skipped by accident.
                if (button.value >= 1f) onDismiss()
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val n = 26
            for (i in 0 until n) {
                val seed = (i * 7919) % 1000 / 1000f
                val phase = (t + seed) % 1f
                val x = size.width * ((i * 37 % n) / n.toFloat() + 0.02f * sin((phase * 6.28f + i).toDouble()).toFloat())
                val y = size.height * (1.05f - phase * 1.1f)
                val fade = (1f - phase) * scrim.value
                drawCircle(
                    (if (i % 3 == 0) Color(0xFFFFB74D) else Color(0xFFFF7043)).copy(alpha = 0.55f * fade),
                    radius = (2 + i % 3).dp.toPx(),
                    center = Offset(x, y),
                )
            }
        }
        Column(
            Modifier
                .safeDrawingPadding()
                .verticalScroll(rememberScrollState())
                .padding(24.dp)
                .widthIn(max = 420.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // The heart: a quick shake, then it drains to grey.
            val h = heart.value
            val shake = if (h < 0.5f) sin(h * 60f) * 10f * (1f - h * 2f) else 0f
            val grey = ((h - 0.5f) * 2f).coerceIn(0f, 1f)
            Box(
                Modifier
                    .size(104.dp)
                    .rotate(shake)
                    .graphicsLayer { scaleX = 1f - 0.12f * grey; scaleY = 1f - 0.12f * grey },
                contentAlignment = Alignment.Center,
            ) {
                // The pixel heart (Badge.HEART), each pixel fading to its own grey.
                Canvas(Modifier.fillMaxSize().alpha(1f - 0.35f * grey)) {
                    val px = size.width / 12f
                    Badge.HEART.grid.forEachIndexed { y, row ->
                        row.forEachIndexed { x, c ->
                            val color = Badge.palette[c] ?: return@forEachIndexed
                            val l = 0.3f * color.red + 0.59f * color.green + 0.11f * color.blue
                            drawRect(
                                androidx.compose.ui.graphics.lerp(color, Color(l, l, l), grey),
                                Offset(x * px, y * px),
                                androidx.compose.ui.geometry.Size(px + 0.5f, px + 0.5f),
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(Spacing.lg))
            Row(
                Modifier.semantics(mergeDescendants = true) {
                    heading()
                    liveRegion = LiveRegionMode.Assertive
                    contentDescription = tr("Game Over。$summary", "Game Over. $summary")
                },
            ) {
                TITLE.forEachIndexed { i, c ->
                    val v = letters[i].value
                    Text(
                        c.toString(),
                        fontSize = 44.sp,
                        fontWeight = FontWeight.Black,
                        fontFamily = FontFamily.Monospace,
                        color = Blood,
                        modifier = Modifier
                            .width(if (c == ' ') 16.dp else 28.dp)
                            .graphicsLayer {
                                alpha = v.coerceIn(0f, 1f)
                                translationY = (1f - v) * -120.dp.toPx()
                                rotationZ = (1f - v) * (if (i % 2 == 0) -25f else 25f)
                            },
                        textAlign = TextAlign.Center,
                    )
                }
            }
            Spacer(Modifier.height(Spacing.sm))
            Text(
                tr("HP 歸零了，島上燃起大火", "HP hit 0 and a fire swept the island"),
                style = MaterialTheme.typography.titleMedium,
                color = Color.White.copy(alpha = 0.9f),
                modifier = Modifier.alpha(letters.last().value.coerceIn(0f, 1f)),
            )
            Spacer(Modifier.height(Spacing.xl))

            // Level: from → to, the number sliding down.
            Column(
                Modifier.alpha(level.value.coerceIn(0f, 1f)).testTag("game-over-level"),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                val dropped = g.fromLevel > g.toLevel
                val shown = if (dropped && level.value >= 0.5f) g.toLevel else g.fromLevel
                val slide = if (!dropped) 0f else if (level.value < 0.5f) level.value * 2f else (level.value - 0.5f) * 2f - 1f
                Text(
                    "Lv $shown",
                    fontSize = 56.sp,
                    fontWeight = FontWeight.Black,
                    color = if (dropped && level.value >= 0.5f) Color(0xFFB0BEC5) else Ember,
                    modifier = Modifier.graphicsLayer { translationY = slide * 28.dp.toPx(); alpha = 1f - kotlin.math.abs(slide) * 0.6f },
                )
                Text(
                    if (dropped) tr("等級 −1（Lv ${g.fromLevel} → Lv ${g.toLevel}）", "Level −1 (Lv ${g.fromLevel} → Lv ${g.toLevel})") else tr("已經是 Lv 1，等級不再下降", "Already Lv 1: the level doesn’t drop further"),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.85f),
                )
            }
            Spacer(Modifier.height(Spacing.md))
            // XP bar: full of what was earned, draining to 0.
            Column(Modifier.fillMaxWidth().alpha(level.value.coerceIn(0f, 1f)), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    Modifier
                        .fillMaxWidth(0.8f)
                        .height(14.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Color.White.copy(alpha = 0.12f)),
                ) {
                    Box(
                        Modifier
                            .fillMaxWidth((1f - drain.value).coerceIn(0f, 1f))
                            .height(14.dp)
                            .clip(RoundedCornerShape(50))
                            .background(Brush.horizontalGradient(listOf(Ember, Color(0xFFFFCF4D)))),
                    )
                }
                Spacer(Modifier.height(Spacing.xs))
                val xpShown = (g.xpLost * (1f - drain.value)).toInt()
                Text(
                    if (drain.value >= 1f) tr("經驗值歸零（−${g.xpLost} XP）", "XP reset (−${g.xpLost} XP)") else "XP $xpShown",
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White.copy(alpha = 0.8f),
                )
            }
            Spacer(Modifier.height(Spacing.xl))
            Text(
                tr("完成專注回復 HP，再修復燒焦的土地。\n已經拿過的升級禮不會再發，建築都還在。", "Finish a focus session to restore HP, then repair the burnt land.\nLevel-up gifts already received won’t come again; your buildings are all still here."),
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.7f),
                textAlign = TextAlign.Center,
                modifier = Modifier.alpha(button.value.coerceIn(0f, 1f)),
            )
            Spacer(Modifier.height(Spacing.lg))
            Button(
                onClick = onDismiss,
                enabled = button.value >= 1f,
                shapes = ButtonDefaults.shapes(),
                colors = ButtonDefaults.buttonColors(containerColor = Ember, contentColor = Color(0xFF2B0A04)),
                modifier = Modifier.heightIn(min = TouchTarget).alpha(button.value.coerceIn(0f, 1f)).testTag("game-over-ok"),
            ) { Text(tr("重新出發", "Start again"), fontWeight = FontWeight.Bold) }
            Spacer(Modifier.height(Spacing.sm))
        }
    }
}

private const val TITLE = "GAME OVER"
private val Blood = Color(0xFFFF5252)
private val Ember = Color(0xFFFF8A50)
