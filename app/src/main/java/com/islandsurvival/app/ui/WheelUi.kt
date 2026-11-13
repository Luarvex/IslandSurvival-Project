package com.islandsurvival.app.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.islandsurvival.app.domain.DailyWheel
import com.islandsurvival.app.domain.WheelPrize
import com.islandsurvival.app.domain.tr
import com.islandsurvival.app.platform.Sfx
import com.islandsurvival.app.platform.Sounds
import kotlin.math.cos
import kotlin.math.sin

/** The slices' colours, round the wheel. */
private val SLICE = listOf(
    Color(0xFFF6C445), Color(0xFFEF7E5B), Color(0xFF5EC4C1), Color(0xFFF59E3D),
    Color(0xFF8AC25B), Color(0xFFE86A8A), Color(0xFFFFD86B), Color(0xFF6C8EE8),
)
private val RIM = Color(0xFF7A3F12)
private val BULB = Color(0xFFFFF4C2)

private fun badgeOf(p: WheelPrize, level: Int): Badge {
    val item = p.item(level, java.time.LocalDate.now())
    return when {
        p.coins > 0 -> Badge.COIN
        p.diamonds > 0 -> Badge.DIAMOND
        p.flags > 0 -> Badge.FLAG
        item != null -> itemBadge(item)
        else -> Badge.CHEST
    }
}

/** What the slice says under its picture: "×30", "×1". */
private fun amount(p: WheelPrize, level: Int): String = when {
    p.coins > 0 -> "×${com.islandsurvival.app.domain.LevelScale.coins(p.coins, level)}"
    p.diamonds > 0 -> "×${p.diamonds}"
    p.flags > 0 -> "×${p.flags}"
    else -> "×${p.itemCount}"
}

/**
 * 每日幸運轉盤: pops up the first time the island is opened each day. 轉！ draws the prize (and
 * gives it) at once; the wheel then spins about four seconds, ticking past each slice, and slows
 * to a stop on it.
 */
@Composable
fun DailyWheelDialog(vm: GameViewModel, w: GameViewModel.WheelUi) {
    Dialog(
        onDismissRequest = vm::closeWheel,
        properties = DialogProperties(dismissOnClickOutside = false, usePlatformDefaultWidth = false),
    ) {
        Surface(
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.padding(Spacing.lg).widthIn(max = 420.dp).testTag("daily-wheel").buttonSounds(),
        ) {
            Column(
                Modifier.padding(Spacing.lg),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(Spacing.md),
            ) {
                Text(tr("每日幸運轉盤", "Daily lucky wheel"), style = MaterialTheme.typography.headlineSmall)
                HelpText(tr("每天第一次打開孤島求生，就能免費轉一次！", "Open the island each day for one free spin!"))
                WheelFace(vm, w)
                val prize = w.prize
                when {
                    prize == null -> {
                        Button(
                            onClick = vm::spinWheel,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).testTag("wheel-spin"),
                        ) { Text(tr("轉！", "Spin!"), style = MaterialTheme.typography.titleLarge) }
                        TextButton(onClick = vm::closeWheel, modifier = Modifier.testTag("wheel-later")) {
                            Text(tr("稍後再轉", "Later"))
                        }
                    }
                    !w.landed -> Text(
                        tr("轉呀轉……", "Spinning…"),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.heightIn(min = 56.dp),
                    )
                    else -> {
                        Text(
                            tr("恭喜獲得 ${prize.label(w.level)}！", "You won ${prize.label(w.level)}!"),
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.primary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.testTag("wheel-prize"),
                        )
                        HelpText(
                            if (prize.itemCount > 0) tr("已經放進背包，明天再來轉！", "It’s in your bag. Spin again tomorrow!")
                            else tr("已經入帳，明天再來轉！", "Added. Spin again tomorrow!"),
                        )
                        Button(
                            onClick = vm::closeWheel,
                            modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget).testTag("wheel-ok"),
                        ) { Text(tr("收下", "Collect")) }
                    }
                }
            }
        }
    }
}

@Composable
private fun WheelFace(vm: GameViewModel, w: GameViewModel.WheelUi) {
    val turn = remember { Animatable(0f) }
    val prize = w.prize
    // Landed already (the dialog came back): show it stopped on the prize.
    LaunchedEffect(prize) {
        if (prize == null) return@LaunchedEffect
        val stop = DailyWheel.stopAngle(prize, turns = 6, within = w.within)
        if (w.landed) {
            turn.snapTo(stop)
        } else {
            turn.animateTo(stop, tween(durationMillis = 4_200, easing = CubicBezierEasing(0.12f, 0.75f, 0.2f, 1f)))
            vm.wheelLanded()
        }
    }
    // A tick each time a slice passes the pointer.
    LaunchedEffect(Unit) {
        var last = 0
        snapshotFlow { (turn.value / DailyWheel.sliceDegrees).toInt() }.collect { n ->
            if (n != last && turn.isRunning) Sounds.play(Sfx.TAP)
            last = n
        }
    }
    val slice = DailyWheel.sliceDegrees
    Box(Modifier.size(280.dp).testTag("wheel-face"), contentAlignment = Alignment.Center) {
        // The wheel, with its prizes on it, turning.
        Box(Modifier.fillMaxSize().padding(8.dp).graphicsLayer { rotationZ = turn.value }, contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                val r = size.minDimension / 2
                val c = Offset(size.width / 2, size.height / 2)
                drawCircle(RIM, r, c)
                val inner = r * 0.9f
                val tl = Offset(c.x - inner, c.y - inner)
                WheelPrize.entries.forEachIndexed { i, _ ->
                    drawArc(SLICE[i % SLICE.size], startAngle = -90f + i * slice, sweepAngle = slice, useCenter = true, topLeft = tl, size = Size(inner * 2, inner * 2))
                }
                // Dividers and the bulbs round the rim.
                WheelPrize.entries.indices.forEach { i ->
                    val a = Math.toRadians((i * slice - 90).toDouble())
                    drawLine(RIM, c, Offset(c.x + inner * cos(a).toFloat(), c.y + inner * sin(a).toFloat()), strokeWidth = 3f)
                }
                repeat(WheelPrize.entries.size * 2) { i ->
                    val a = Math.toRadians((i * slice / 2 - 90).toDouble())
                    val rr = (r + inner) / 2
                    drawCircle(BULB, r * 0.03f, Offset(c.x + rr * cos(a).toFloat(), c.y + rr * sin(a).toFloat()))
                }
                drawCircle(RIM, inner, c, style = Stroke(width = 4f))
            }
            WheelPrize.entries.forEachIndexed { i, p ->
                val deg = i * slice + slice / 2
                val a = Math.toRadians(deg.toDouble())
                val radius = 84f
                Column(
                    Modifier
                        .offset(x = (sin(a) * radius).dp, y = (-cos(a) * radius).dp)
                        // Upright whichever way the wheel has turned.
                        .graphicsLayer { rotationZ = -turn.value },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    BadgeIcon(badgeOf(p, w.level), contentDescription = null, size = 30.dp)
                    Text(amount(p, w.level), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = Color(0xFF3B2410))
                }
            }
        }
        // The hub.
        Surface(shape = CircleShape, color = RIM, modifier = Modifier.size(52.dp)) {
            Box(contentAlignment = Alignment.Center) { BadgeIcon(Badge.STAR, contentDescription = null, size = 30.dp) }
        }
        // The pointer, fixed at the top.
        Canvas(Modifier.align(Alignment.TopCenter).size(width = 34.dp, height = 40.dp)) {
            val p = Path().apply {
                moveTo(0f, 0f); lineTo(size.width, 0f); lineTo(size.width / 2, size.height); close()
            }
            drawPath(p, Color(0xFFD7263D))
            drawPath(p, Color.White, style = Stroke(width = 4f))
        }
    }
}
