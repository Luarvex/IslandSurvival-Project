package com.islandsurvival.app.ui

import androidx.compose.ui.graphics.graphicsLayer
import com.islandsurvival.app.domain.tr
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.sp
import com.islandsurvival.app.domain.BuildingType

data class ShieldUiState(
    val appLabel: String,
    val appIcon: ImageBitmap?,
    val focusRemainingMs: Long,
    val targetMs: Long,
    val pausesLeft: Int,
    val pauseBudgetLeftMs: Long,
) {
    val canPause: Boolean get() = pausesLeft > 0 && pauseBudgetLeftMs > 0
    val progress: Float get() = if (targetMs <= 0) 0f else (1f - focusRemainingMs.toFloat() / targetMs).coerceIn(0f, 1f)
}

private val NightTop = Color(0xFF06182A)
private val NightMid = Color(0xFF0B2E4A)
private val SeaTop = Color(0xFF124A70)
private val SeaDeep = Color(0xFF0A3554)
private val Foam = Color(0xFF7FC4EA)
private val Star = Color(0xFFFFF4C2)

/**
 * Full-screen shield shown on top of a sealed app during a focus session.
 * Nothing is closed automatically: the user decides what to do.
 */
@Composable
fun ShieldScreen(
    state: ShieldUiState,
    onClose: () -> Unit,
    /** The player insists on using the app: the session fails (asked to confirm first). */
    onUseAnyway: () -> Unit,
    onOpenIsland: () -> Unit,
) {
    var confirming by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
    val reduced = LocalReducedMotion.current
    val enter = remember { Animatable(if (reduced) 1f else 0f) }
    LaunchedEffect(Unit) { if (!reduced) enter.animateTo(1f, tween(420, easing = FastOutSlowInEasing)) }

    Box(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(NightTop, NightMid, Color(0xFF0F3D60)))),
    ) {
        NightSky(Modifier.fillMaxSize(), animate = !reduced)
        SeaBand(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(340.dp), animate = !reduced)

        Column(
            Modifier
                .align(Alignment.Center)
                .fillMaxHeight()
                .widthIn(max = Adaptive.ReadableMax) // tablets: a centred column over the full-screen sky
                .fillMaxWidth()
                .safeDrawingPadding()
                .graphicsLayer { alpha = enter.value },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Scrolls when it doesn't fit (small screens, split screen, large text), so the
            // buttons below always stay on screen.
            androidx.compose.foundation.layout.BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .heightIn(min = maxHeight)
                    .padding(horizontal = 28.dp)
                    // Read in layout, so the entry slide doesn't recompose the screen every frame.
                    .offset { androidx.compose.ui.unit.IntOffset(0, ((1f - enter.value) * 24).dp.roundToPx()) },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                AppBadge(state, Modifier.scale(0.92f + 0.08f * enter.value))
                Spacer(Modifier.height(26.dp))
                Text(
                    state.appLabel,
                    fontSize = 30.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    tr("封印中", "Sealed"),
                    fontSize = 15.sp,
                    letterSpacing = 6.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = IslandColors.Sand,
                )
                Spacer(Modifier.height(16.dp))
                Text(
                    if (com.islandsurvival.app.domain.Exp.on) tr("專注結束前，先讓它休息一下。", "Give it a rest until the session ends.") else tr("專注結束前，先讓它休息一下。\n你的小島正在等你。", "Give it a rest until the session ends.\nYour island is waiting for you."),
                    fontSize = 15.sp,
                    lineHeight = 22.sp,
                    color = Color.White.copy(alpha = 0.72f),
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(20.dp))
                Box(
                    Modifier
                        .clip(RoundedCornerShape(50))
                        .background(Color.White.copy(alpha = 0.10f))
                        .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(50))
                        .padding(horizontal = 18.dp, vertical = 8.dp),
                ) {
                    Text(
                        tr("專注還剩  ${formatMs(state.focusRemainingMs)}", "Focus left  ${formatMs(state.focusRemainingMs)}"),
                        fontSize = 16.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                    )
                }
                Spacer(Modifier.height(90.dp)) // room for the island on the horizon
            }
            }

            // Bottom sheet with the actions
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                    .background(Color(0xE6071B2D))
                    .border(1.dp, Color.White.copy(alpha = 0.06f), RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                    .padding(start = 24.dp, end = 24.dp, top = 22.dp, bottom = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Button(
                    onClick = onClose,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                    shape = RoundedCornerShape(18.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = IslandColors.Sand, contentColor = Color(0xFF3B2A12)),
                ) { Text(tr("關閉 ${state.appLabel}", "Close ${state.appLabel}"), fontSize = 17.sp, fontWeight = FontWeight.Bold, maxLines = 2, textAlign = TextAlign.Center) }

                Spacer(Modifier.height(12.dp))
                if (!confirming) {
                    Button(
                        onClick = { confirming = true },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("shield-use-anyway"),
                        shape = RoundedCornerShape(18.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color.White.copy(alpha = 0.10f), contentColor = Color.White),
                    ) { Text(tr("一定要使用", "I need it"), fontSize = 15.sp) }
                    Text(
                        if (com.islandsurvival.app.domain.Exp.on) tr("一定要用，這場專注就失敗", "Using it fails this session") else tr("打開不扣分；一定要用，這場專注就失敗", "Opening it costs nothing; using it fails this session"),
                        fontSize = 12.sp,
                        color = Color.White.copy(alpha = 0.5f),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                } else {
                    Text(
                        if (com.islandsurvival.app.domain.Exp.on) tr("使用 ${state.appLabel}？這場專注會失敗。", "Use ${state.appLabel}? This session will fail.") else tr("使用 ${state.appLabel}？這場專注會失敗並扣分。", "Use ${state.appLabel}? This session will fail and cost HP."),
                        fontSize = 14.sp,
                        color = Color.White,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(bottom = 8.dp),
                    )
                    androidx.compose.foundation.layout.Row(horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp)) {
                        Button(
                            onClick = { confirming = false },
                            modifier = Modifier.weight(1f).heightIn(min = 52.dp),
                            shape = RoundedCornerShape(18.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color.White.copy(alpha = 0.10f), contentColor = Color.White),
                        ) { Text(tr("算了", "Never mind"), fontSize = 15.sp) }
                        Button(
                            onClick = onUseAnyway,
                            modifier = Modifier.weight(1f).heightIn(min = 52.dp).testTag("shield-confirm-use"),
                            shape = RoundedCornerShape(18.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE53935), contentColor = Color.White),
                        ) { Text(tr("確定使用", "Use it"), fontSize = 15.sp, fontWeight = FontWeight.Bold) }
                    }
                }
                TextButton(onClick = onOpenIsland, modifier = Modifier.padding(top = 2.dp)) {
                    Text(tr("回到孤島求生", "Back to Island Survival"), color = Color.White.copy(alpha = 0.8f), fontSize = 14.sp)
                }
            }
        }
    }
}

/** App icon inside a focus-progress ring, with a small padlock badge. */
@Composable
private fun AppBadge(state: ShieldUiState, modifier: Modifier = Modifier) {
    val glow = rememberInfiniteTransition(label = "glow")
    val pulseLive by glow.animateFloat(
        0.35f, 0.7f,
        infiniteRepeatable(tween(1800, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "pulse",
    )
    val pulse = if (LocalReducedMotion.current) 0.5f else pulseLive
    Box(modifier.size(176.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = 9.dp.toPx()
            val inset = stroke / 2 + 6.dp.toPx()
            val arc = Size(size.width - inset * 2, size.height - inset * 2)
            drawCircle(IslandColors.Sand.copy(alpha = 0.10f * pulse), radius = size.minDimension / 2)
            drawArc(Color.White.copy(alpha = 0.12f), 0f, 360f, false, Offset(inset, inset), arc, style = Stroke(stroke))
            drawArc(
                Brush.sweepGradient(listOf(IslandColors.Leaf, IslandColors.Sand, IslandColors.Leaf)),
                -90f, 360f * state.progress, false, Offset(inset, inset), arc,
                style = Stroke(stroke, cap = StrokeCap.Round),
            )
        }
        Box(
            Modifier
                .size(96.dp)
                .clip(RoundedCornerShape(26.dp))
                .background(Color(0xFF16344F)),
            contentAlignment = Alignment.Center,
        ) {
            if (state.appIcon != null) {
                Image(
                    state.appIcon,
                    contentDescription = null,
                    modifier = Modifier.size(96.dp).clip(RoundedCornerShape(26.dp)).alpha(0.55f),
                )
            } else {
                Text(state.appLabel.take(1), fontSize = 40.sp, fontWeight = FontWeight.Bold, color = Color.White.copy(alpha = 0.6f))
            }
        }
        Box(
            Modifier
                .align(Alignment.BottomEnd)
                .offset(x = (-18).dp, y = (-18).dp)
                .size(42.dp)
                .clip(CircleShape)
                .background(IslandColors.Sand)
                .border(3.dp, NightMid, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(Modifier.size(20.dp)) { drawPadlock(Color(0xFF3B2A12)) }
        }
    }
}

private fun DrawScope.drawPadlock(color: Color) {
    val w = size.width
    val h = size.height
    drawArc(
        color, 180f, 180f, false,
        topLeft = Offset(w * 0.22f, h * 0.05f), size = Size(w * 0.56f, h * 0.62f),
        style = Stroke(w * 0.13f),
    )
    drawRoundRect(color, topLeft = Offset(w * 0.1f, h * 0.42f), size = Size(w * 0.8f, h * 0.55f),
        cornerRadius = androidx.compose.ui.geometry.CornerRadius(w * 0.12f))
    drawCircle(IslandColors.Sand, radius = w * 0.08f, center = Offset(w / 2, h * 0.66f))
}

/** Stars and a moon, kept to the upper sky so they never sit behind text. */
@Composable
private fun NightSky(modifier: Modifier, animate: Boolean) {
    val tLive by rememberInfiniteTransition(label = "sky").animateFloat(
        0f, 1f, infiniteRepeatable(tween(5200, easing = LinearEasing)), label = "t",
    )
    val t = if (animate) tLive else 0.25f
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val px = w / 96f
        for (i in 0 until 22) {
            val x = ((i * 37 + 11) % 97) / 97f * w
            val y = ((i * 53 + 7) % 89) / 89f * h * 0.2f + px * 2
            val tw = ((t * 2 + i * 0.137f) % 1f)
            val a = 0.2f + 0.6f * (if (tw < 0.5f) tw * 2 else (1 - tw) * 2)
            val s = if (i % 5 == 0) px * 1.2f else px * 0.7f
            drawRect(Star, Offset(x, y), Size(s, s), alpha = a)
        }
        drawCircle(Color(0xFFFFF1C1), radius = px * 5f, center = Offset(w * 0.84f, h * 0.09f), alpha = 0.9f)
        drawCircle(NightTop, radius = px * 4.4f, center = Offset(w * 0.82f, h * 0.082f))
    }
}

/** Horizon band: a small pixel island with a lit window, moonlight and rolling waves. */
@Composable
private fun SeaBand(modifier: Modifier, animate: Boolean) {
    val tLive by rememberInfiniteTransition(label = "sea").animateFloat(
        0f, 1f, infiniteRepeatable(tween(5200, easing = LinearEasing)), label = "t",
    )
    val t = if (animate) tLive else 0.25f
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val px = w / 96f
        val seaY = px * 16

        drawRect(Brush.verticalGradient(listOf(SeaTop, SeaDeep), startY = seaY, endY = h), Offset(0f, seaY), Size(w, h - seaY))

        // The study shows an empty sea to every group: the plain timer must not hint at the game.
        if (!com.islandsurvival.app.domain.Exp.on) {
            val islandW = px * 30
            val ix = w * 0.5f - islandW / 2
            val iy = seaY - px * 2
            drawRect(Color(0xFFD4A84B), Offset(ix, iy + px * 2), Size(islandW, px * 1.5f))
            drawRect(Color(0xFFE9C46A), Offset(ix + px * 2, iy), Size(islandW - px * 4, px * 2))
            drawRect(Color(0xFF6EA43A), Offset(ix + px * 6, iy - px), Size(islandW - px * 12, px))
            with(Sprites) {
                drawSprite(BuildingType.PALM, Offset(ix + px * 3, iy - px * 13), px * 12)
                drawSprite(BuildingType.HUT, Offset(ix + px * 15, iy - px * 10.5f), px * 10)
            }
            drawRect(Color(0xFFFFD27A), Offset(ix + px * 16.6f, iy - px * 4.2f), Size(px * 1.6f, px * 1.6f), alpha = 0.95f)
            // island reflection
            drawRect(Color(0xFFE9C46A), Offset(ix + px * 4, seaY + px * 2.5f), Size(islandW - px * 8, px * 0.6f), alpha = 0.18f)
        }

        // waves
        for (row in 0 until 9) {
            val y = seaY + px * (2 + row * 4f)
            val speed = if (row % 2 == 0) 1f else -0.7f
            val period = px * 22
            val shift = ((t * speed * w * 0.25f) % period + period) % period
            var x = -period + shift + row * px * 7
            while (x < w) {
                drawRect(Foam, Offset(x, y), Size(px * 5, px * 0.7f), alpha = (0.42f - row * 0.035f).coerceAtLeast(0.08f))
                x += period
            }
        }
        // moonlight path
        for (k in 0 until 4) {
            val rw = px * (6 - k)
            drawRect(Color(0xFFFFF1C1), Offset(w * 0.84f - rw / 2, seaY + px * (1.5f + k * 2.6f)), Size(rw, px * 0.6f), alpha = 0.3f)
        }
    }
}

/**
 * Sleep-mode shield: shown over any app opened during the sleep hours. Going back home keeps
 * tonight's reward; "use anyway" just gives it up (no penalty).
 */
@Composable
fun SleepShieldScreen(
    appLabel: String,
    window: String,
    reward: Int,
    onHome: () -> Unit,
    onUseAnyway: () -> Unit,
) {
    val reduced = LocalReducedMotion.current
    Box(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(NightTop, NightMid, Color(0xFF0F3D60)))),
    ) {
        NightSky(Modifier.fillMaxSize(), animate = !reduced)
        SeaBand(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(300.dp), animate = !reduced)
        androidx.compose.foundation.layout.BoxWithConstraints(
            Modifier.align(Alignment.Center).fillMaxHeight().widthIn(max = Adaptive.ReadableMax).fillMaxWidth().safeDrawingPadding(),
        ) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).heightIn(min = maxHeight).padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Box(Modifier.size(96.dp).clip(CircleShape).background(Star.copy(alpha = 0.15f)), contentAlignment = Alignment.Center) {
                Text("☾", fontSize = 56.sp, color = Star)
            }
            Spacer(Modifier.height(20.dp))
            Text(tr("睡覺時間到了", "Time for bed"), fontSize = 28.sp, fontWeight = FontWeight.Bold, color = Color.White)
            Spacer(Modifier.height(8.dp))
            Text(tr("睡眠模式 $window", "Sleep mode $window"), fontSize = 16.sp, color = Color.White.copy(alpha = 0.8f))
            Spacer(Modifier.height(16.dp))
            Text(
                tr("今晚不打開 App，明早可領睡眠獎勵", "Leave apps closed tonight for a sleep reward in the morning"),
                fontSize = 16.sp, color = Star, textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(32.dp))
            Button(
                onClick = onHome,
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(containerColor = IslandColors.Sand, contentColor = Color(0xFF3B2A12)),
            ) { Text(tr("好，去睡覺", "OK, off to bed"), fontSize = 17.sp, fontWeight = FontWeight.Bold) }
            Spacer(Modifier.height(8.dp))
            TextButton(onClick = onUseAnyway) {
                Text(tr("仍要使用 $appLabel（今晚不領睡眠獎勵）", "Use $appLabel anyway (no sleep reward tonight)"), color = Color.White.copy(alpha = 0.75f), maxLines = 2, textAlign = TextAlign.Center)
            }
        }
        }
    }
}
