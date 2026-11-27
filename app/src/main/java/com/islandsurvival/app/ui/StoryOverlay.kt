package com.islandsurvival.app.ui

import com.islandsurvival.app.domain.tr
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.islandsurvival.app.domain.IslandName
import com.islandsurvival.app.domain.StoryChapter
import com.islandsurvival.app.domain.StoryScene
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val Ink = Color(0xFF0B1426)
private val Paper = Color(0xFFF7EBD3)

/**
 * A story chapter, full screen: a pixel scene that moves, the text typed out underneath, tap to
 * go on. The opening ends by naming the island. Back or 略過 closes it.
 */
@Composable
fun StoryOverlay(vm: GameViewModel, chapter: StoryChapter) {
    var page by remember(chapter) { mutableIntStateOf(0) }
    val p = chapter.pages[page]
    val reduced = LocalReducedMotion.current
    var shown by remember(chapter, page) { mutableIntStateOf(if (reduced) p.text.length else 0) }
    LaunchedEffect(chapter, page) {
        while (shown < p.text.length) {
            delay(45)
            shown++
        }
    }
    val typing = shown < p.text.length
    val last = page == chapter.pages.lastIndex
    val naming = p.scene == StoryScene.NAMING
    var name by remember(chapter) { mutableStateOf(vm.islandName) }

    fun next() {
        when {
            typing -> shown = p.text.length
            naming -> Unit // the name field has its own button
            last -> vm.finishStory()
            else -> page++
        }
    }
    BackHandler { vm.finishStory() }

    Box(
        Modifier
            .fillMaxSize()
            .background(Ink)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { next() }
            .testTag("story"),
    ) {
        Column(
            Modifier.fillMaxSize().safeDrawingPadding().padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    chapter.title,
                    color = Paper.copy(alpha = 0.8f),
                    fontSize = 15.sp,
                    modifier = Modifier.weight(1f).semantics { heading() },
                )
                if (!naming) {
                    TextButton(onClick = vm::finishStory, modifier = Modifier.testTag("story-skip")) {
                        Text(tr("略過", "Skip"), color = Paper.copy(alpha = 0.7f))
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            StoryScenePicture(p.scene, animate = !reduced, modifier = Modifier.widthIn(max = 560.dp).fillMaxWidth())
            Spacer(Modifier.height(24.dp))
            Text(
                p.text.take(shown),
                color = Paper,
                fontSize = 18.sp,
                lineHeight = 28.sp,
                modifier = Modifier.widthIn(max = 560.dp).fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite }.testTag("story-text"),
            )
            Spacer(Modifier.weight(1f))
            if (naming && !typing) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { if (it.length <= IslandName.MAX_LENGTH + 4) name = it },
                    singleLine = true,
                    placeholder = { Text(IslandName.DEFAULT) },
                    label = { Text(tr("島的名字（最多 ${IslandName.MAX_LENGTH} 個字）", "Island name (up to ${IslandName.MAX_LENGTH} characters)")) },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Paper, unfocusedTextColor = Paper,
                        focusedLabelColor = Paper, unfocusedLabelColor = Paper.copy(alpha = 0.7f),
                        focusedBorderColor = Color(0xFFFFCF4D), unfocusedBorderColor = Paper.copy(alpha = 0.5f),
                        cursorColor = Color(0xFFFFCF4D), unfocusedPlaceholderColor = Paper.copy(alpha = 0.4f),
                        focusedPlaceholderColor = Paper.copy(alpha = 0.4f),
                    ),
                    modifier = Modifier.widthIn(max = 560.dp).fillMaxWidth().testTag("story-name"),
                )
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = {
                        if (vm.renameIsland(name.ifBlank { IslandName.DEFAULT })) vm.finishStory()
                    },
                    shapes = ButtonDefaults.shapes(),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFFCF4D), contentColor = Color(0xFF3B2A12)),
                    modifier = Modifier.widthIn(max = 560.dp).fillMaxWidth().heightIn(min = 56.dp).testTag("story-name-done"),
                ) { Text(tr("就叫這個名字", "That’s the name"), fontSize = 17.sp, fontWeight = FontWeight.Bold) }
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    chapter.pages.indices.forEach { i ->
                        Box(
                            Modifier
                                .clip(RoundedCornerShape(50))
                                .background(if (i == page) Color(0xFFFFCF4D) else Paper.copy(alpha = 0.3f))
                                .padding(horizontal = if (i == page) 10.dp else 4.dp, vertical = 4.dp),
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    if (typing) tr("點一下顯示全部", "Tap to show all") else if (last) tr("點一下繼續", "Tap to continue") else tr("點一下看下一頁", "Tap for the next page"),
                    color = Paper.copy(alpha = 0.5f),
                    fontSize = 13.sp,
                    modifier = Modifier.testTag("story-hint"),
                )
            }
        }
    }
}

/** The moving pixel picture for a story page (96 × 64 pixels). */
@Composable
fun StoryScenePicture(scene: StoryScene, animate: Boolean, modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "story")
    val fast by transition.animateFloat(0f, 1f, infiniteRepeatable(tween(2_400, easing = LinearEasing), RepeatMode.Restart), label = "fast")
    val slow by transition.animateFloat(0f, 1f, infiniteRepeatable(tween(16_000, easing = LinearEasing), RepeatMode.Restart), label = "slow")
    val t = if (animate) fast else 0.3f
    val s = if (animate) slow else 0.5f
    Canvas(modifier.aspectRatio(96f / 64f).clip(RoundedCornerShape(16.dp))) {
        when (scene) {
            StoryScene.STORM -> storm(t, s)
            StoryScene.SHORE -> shore(t)
            StoryScene.SPIRIT -> spirit(t)
            StoryScene.EMBERS -> embers(t)
            StoryScene.NAMING -> naming(t)
            StoryScene.SHIP -> ship(t, s)
            StoryScene.FESTIVAL -> festival(t, s)
            StoryScene.LIGHTHOUSE -> lighthouse(t, s)
            StoryScene.WHALE -> whale(t, s)
            StoryScene.SUNRISE -> sunrise(t, s)
            StoryScene.FAREWELL -> farewell(t, s)
            StoryScene.RAINBOW -> rainbow(t, s)
            StoryScene.FOREST -> forest(t, s)
            StoryScene.MARKET -> market(t, s)
            StoryScene.CAVE -> cave(t, s)
            StoryScene.METEOR -> meteor(t, s)
        }
    }
}

// ---- Pixel helpers: a 96 × 64 grid scaled to the canvas -------------------------------------

private fun DrawScope.u(): Float = size.width / 96f

private fun DrawScope.px(x: Float, y: Float, w: Float, h: Float, c: Color, a: Float = 1f) {
    val u = u()
    drawRect(c, Offset(x * u, y * u), Size(w * u + 0.5f, h * u + 0.5f), alpha = a.coerceIn(0f, 1f))
}

private fun DrawScope.sky(bands: List<Color>, horizon: Float = 40f) {
    val h = horizon / bands.size
    bands.forEachIndexed { i, c -> px(0f, i * h, 96f, h + 0.5f, c) }
}

private fun DrawScope.sea(t: Float, top: Float = 40f, deep: Color = Color(0xFF1E5F8F), light: Color = Color(0xFF2E7DB5), foam: Color = Color(0xFF8FD0F2), foamAlpha: Float = 0.6f) {
    px(0f, top, 96f, 64f - top, deep)
    px(0f, top, 96f, 3f, light)
    for (i in 0 until 9) {
        val x = ((i * 23 + t * 12f * (if (i % 2 == 0) 1 else -1)) % 104f + 104f) % 104f - 8f
        val y = top + 4f + (i * 7 % 19)
        px(x, y, 5f, 1f, foam, foamAlpha)
    }
}

private fun DrawScope.stars(t: Float, count: Int = 22) {
    for (i in 0 until count) {
        val x = (i * 37 % 94).toFloat() + 1f
        val y = (i * 13 % 30).toFloat() + 1f
        val tw = 0.4f + 0.6f * ((sin((t + i * 0.17f) * 2 * PI).toFloat() + 1f) / 2f)
        px(x, y, 1f, 1f, Color(0xFFFFF4C2), tw)
    }
}

/** A small island: sand, grass, optionally a palm and the hut (broken or whole). */
private fun DrawScope.island(cx: Float, top: Float, w: Float, palm: Boolean = true, hut: Int = 1, lush: Boolean = false) {
    px(cx - w / 2f, top + 4f, w, 3f, Color(0xFFE9C46A))
    px(cx - w / 2f + 2f, top + 3f, w - 4f, 1f, Color(0xFFE9C46A))
    px(cx - w / 2f + 3f, top + 1f, w - 6f, 2f, Color(0xFF4CAF50))
    px(cx - w / 2f + 5f, top, w - 10f, 1f, Color(0xFF66BB6A))
    px(cx - w / 2f + 1f, top + 7f, w - 2f, 1f, Color(0xFFD4A84B))
    if (lush) {
        for (i in 0 until 6) {
            val fx = cx - w / 2f + 5f + i * (w - 10f) / 6f
            px(fx, top - 1f, 1f, 1f, listOf(Color(0xFFE57373), Color(0xFFFFD54F), Color(0xFFCE93D8))[i % 3])
        }
    }
    if (palm) {
        val px0 = cx - w / 2f + 6f
        px(px0, top - 7f, 1f, 7f, Color(0xFF8D5A2B))
        px(px0 - 3f, top - 9f, 7f, 1f, Color(0xFF2E7D32))
        px(px0 - 4f, top - 8f, 2f, 1f, Color(0xFF2E7D32))
        px(px0 + 3f, top - 8f, 2f, 1f, Color(0xFF2E7D32))
        px(px0 - 1f, top - 10f, 3f, 1f, Color(0xFF66BB6A))
    }
    if (hut > 0) {
        val hx = cx + 2f
        val wall = if (hut == 1) Color(0xFF9E8B74) else Color(0xFFFFF1D6)
        val roof = if (hut == 1) Color(0xFF6D6D6D) else Color(0xFFE0503F)
        px(hx, top - 5f, 7f, 5f, wall)
        px(hx - 1f, top - 7f, 9f, 2f, roof)
        px(hx + 1f, top - 8f, 5f, 1f, roof)
        px(hx + 2f, top - 3f, 2f, 3f, Color(0xFF5D3A1A))
        if (hut == 1) px(hx + 4f, top - 7f, 2f, 1f, Color(0xFF3B3B3B)) // a hole in the roof
        else px(hx + 5f, top - 4f, 1f, 1f, Color(0xFF7EC8F0))
    }
}

private fun DrawScope.flame(x: Float, y: Float, t: Float, seed: Int, scale: Float = 1f) {
    for (col in 0 until 3) {
        val h = (3f + (if (col == 1) 2f else 0f)) * scale * (0.8f + 0.3f * sin((t * 3 + col * 0.3f + seed * 0.21f) * 2 * PI).toFloat())
        px(x + col, y - h, 1f, h, Color(0xFFE64A19))
        if (col == 1) px(x + col, y - h * 0.6f, 1f, h * 0.6f, Color(0xFFFFEB3B))
    }
}

// ---- Scenes ------------------------------------------------------------------------------

private fun DrawScope.storm(t: Float, s: Float) {
    sky(listOf(Color(0xFF141B2B), Color(0xFF1C2638), Color(0xFF253247), Color(0xFF2E3D55)))
    // Lightning: a flash for a moment each loop, and a bolt.
    val flash = if (t in 0.02f..0.08f) 1f - (t - 0.02f) / 0.06f else 0f
    if (flash > 0f) {
        px(0f, 0f, 96f, 40f, Color.White, flash * 0.5f)
        val bolt = listOf(70f to 2f, 67f to 8f, 71f to 9f, 66f to 18f, 70f to 19f, 64f to 30f)
        bolt.zipWithNext().forEach { (a, b) -> px(minOf(a.first, b.first), a.second, 1f + kotlin.math.abs(a.first - b.first), b.second - a.second, Color(0xFFFFF59D), flash) }
    }
    // Rain
    for (i in 0 until 40) {
        val x = ((i * 29) % 100 + t * 30f) % 100f - 2f
        val y = ((i * 17) % 64 + t * 64f * 2f) % 64f
        px(x, y, 0.6f, 3f, Color(0xFF9FB6D0), 0.5f)
    }
    // Rolling sea and a raft riding it
    px(0f, 40f, 96f, 24f, Color(0xFF13324D))
    for (i in 0 until 12) {
        val phase = sin(((i / 12f) + t) * 2 * PI).toFloat()
        px(i * 8f, 38f + phase * 3f, 8f, 4f, Color(0xFF1D4A6E))
        px(i * 8f + 2f, 38f + phase * 3f, 3f, 1f, Color(0xFFBFD8EA), 0.7f)
    }
    val rx = 30f + s * 10f
    val ry = 40f + sin(t * 2 * PI).toFloat() * 3f
    px(rx, ry, 12f, 2f, Color(0xFF8D5A2B))
    px(rx + 5f, ry - 4f, 2f, 4f, Color(0xFFFFCC80)) // you
    px(rx + 5f, ry - 5f, 2f, 1f, Color(0xFF5D3A1A))
}

private fun DrawScope.shore(t: Float) {
    sky(listOf(Color(0xFF5B6FA8), Color(0xFF9A88B8), Color(0xFFE6A2A0), Color(0xFFF6C39A)))
    px(14f, 30f, 10f, 10f, Color(0xFFFFE08A)) // rising sun
    sea(t, foamAlpha = 0.4f)
    island(52f, 36f, 40f, palm = true, hut = 1)
    // You, lying on the sand
    px(36f, 39f, 6f, 2f, Color(0xFFFFCC80))
    px(35f, 39f, 2f, 2f, Color(0xFF5D3A1A))
    // Gulls
    for (i in 0 until 2) {
        val gx = 20f + i * 30f + t * 8f
        val wing = if ((t * 4 + i) % 1f > 0.5f) 1f else 0f
        px(gx, 12f + i * 4f - wing, 2f, 1f, Color.White)
        px(gx + 2f, 12f + i * 4f, 2f, 1f, Color.White)
    }
}

private fun DrawScope.spirit(t: Float) {
    sky(listOf(Color(0xFF060E1F), Color(0xFF0B1A33), Color(0xFF12284A), Color(0xFF173356)))
    stars(t)
    sea(t, deep = Color(0xFF0D2A45), light = Color(0xFF143A5E), foamAlpha = 0.25f)
    island(48f, 36f, 44f, palm = true, hut = 1)
    // The guardian: a glow that breathes, a small figure, a little hourglass under it.
    val pulse = (sin(t * 2 * PI).toFloat() + 1f) / 2f
    val u = u()
    drawCircle(Color(0xFFFFE9A8), radius = (9f + pulse * 3f) * u, center = Offset(48f * u, 22f * u), alpha = 0.18f)
    drawCircle(Color(0xFFFFE9A8), radius = (5f + pulse * 1.5f) * u, center = Offset(48f * u, 22f * u), alpha = 0.3f)
    px(46f, 18f, 4f, 3f, Color(0xFFFFF8E1))
    px(45f, 21f, 6f, 6f, Color(0xFFFFF3C4))
    px(47f, 19f, 1f, 1f, Color(0xFF5C6BC0))
    px(49f, 19f, 1f, 1f, Color(0xFF5C6BC0))
    px(46f, 29f, 4f, 1f, Color(0xFFB8860B))
    px(47f, 30f, 2f, 2f, Color(0xFFFFE08A))
    px(46f, 32f, 4f, 1f, Color(0xFFB8860B))
    for (k in 0 until 5) {
        val ph = (t + k / 5f) % 1f
        px(48f + cos((ph + k) * 2 * PI).toFloat() * 8f, 30f - ph * 20f, 1f, 1f, Color(0xFFFFF59D), 1f - ph)
    }
}

private fun DrawScope.embers(t: Float) {
    sky(listOf(Color(0xFF2A1022), Color(0xFF4A1A26), Color(0xFF7A2A26), Color(0xFFB2442A)))
    sea(t, deep = Color(0xFF3A1E2A), light = Color(0xFF5A2A30), foam = Color(0xFFFF9E80), foamAlpha = 0.3f)
    island(48f, 36f, 46f, palm = true, hut = 1)
    flame(34f, 36f, t, 0)
    flame(56f, 36f, t, 3, 1.3f)
    flame(64f, 37f, t, 5, 0.8f)
    for (k in 0 until 6) {
        val ph = (t + k / 6f) % 1f
        px(40f + k * 5f + sin(ph * 6f).toFloat() * 2f, 34f - ph * 26f, 1f, 1f, if (k % 2 == 0) Color(0xFFFFCA28) else Color(0xFFFF7043), 1f - ph)
        px(50f + k * 2f + ph * 6f, 26f - ph * 20f, 2f + ph * 2f, 2f + ph * 2f, Color(0xFF616161), (1f - ph) * 0.4f)
    }
}

private fun DrawScope.naming(t: Float) {
    sky(listOf(Color(0xFF4FA3E0), Color(0xFF6DB6E8), Color(0xFF8CC8EF), Color(0xFFB4DDF5)))
    px(74f, 6f, 8f, 8f, Color(0xFFFFD54F))
    sea(t)
    island(48f, 34f, 48f, palm = true, hut = 2)
    // A sparkle over the island
    val k = (t * 2) % 1f
    px(48f, 12f, 1f, 5f, Color.White, 1f - k)
    px(46f, 14f, 5f, 1f, Color.White, 1f - k)
}

private fun DrawScope.ship(t: Float, s: Float) {
    sky(listOf(Color(0xFF6FB4E6), Color(0xFF92C8EC), Color(0xFFBFE0F3), Color(0xFFF2E3C2)))
    sea(t)
    island(22f, 36f, 34f, palm = true, hut = 2)
    // The boat sails in from the right
    val bx = 86f - s * 40f
    val by = 40f + sin(t * 2 * PI).toFloat()
    px(bx, by, 12f, 3f, Color(0xFF6D4C41))
    px(bx + 1f, by + 3f, 10f, 1f, Color(0xFF4E342E))
    px(bx + 5f, by - 12f, 1f, 12f, Color(0xFF5D3A1A))
    px(bx + 6f, by - 11f, 5f, 8f, Color(0xFFFFFFFF))
    px(bx, by - 10f, 5f, 7f, Color(0xFFF5F5F5))
    px(bx + 5f, by - 13f, 3f, 1f, Color(0xFFE53935))
}

private fun DrawScope.festival(t: Float, s: Float) {
    sky(listOf(Color(0xFF0A1530), Color(0xFF14244A), Color(0xFF1F3563), Color(0xFF2C4A7E)))
    stars(t, 14)
    sea(t, deep = Color(0xFF0E2A48), light = Color(0xFF173E66), foamAlpha = 0.25f)
    island(48f, 36f, 62f, palm = true, hut = 2, lush = true)
    // A string of lanterns and some floating up
    for (i in 0 until 8) {
        val x = 22f + i * 7f
        val y = 30f + sin((t + i * 0.13f) * 2 * PI).toFloat() * 0.6f
        px(x, y, 2f, 2f, Color(0xFFFF8A65))
        px(x, y, 2f, 1f, Color(0xFFFFCC80))
    }
    for (k in 0 until 5) {
        val ph = (s * 3 + k / 5f) % 1f
        val x = 18f + k * 15f + sin((ph + k) * 4f).toFloat() * 3f
        px(x, 30f - ph * 30f, 2f, 3f, Color(0xFFFFB74D), 1f - ph * 0.8f)
    }
}

private fun DrawScope.lighthouse(t: Float, s: Float) {
    sky(listOf(Color(0xFF07122A), Color(0xFF0C1C3C), Color(0xFF12284F), Color(0xFF173360)))
    stars(t, 16)
    sea(t, deep = Color(0xFF0C2440), light = Color(0xFF12345A), foamAlpha = 0.25f)
    island(30f, 36f, 40f, palm = false, hut = 0)
    // The lighthouse
    val lx = 28f
    for (i in 0 until 6) px(lx, 14f + i * 4f, 5f, 4f, if (i % 2 == 0) Color(0xFFF5F5F5) else Color(0xFFE53935))
    px(lx - 1f, 10f, 7f, 4f, Color(0xFF37474F))
    px(lx, 11f, 5f, 2f, Color(0xFFFFF59D))
    px(lx - 1f, 9f, 7f, 1f, Color(0xFF263238))
    // The beam sweeps across the sea
    val u = u()
    val angle = (s * 4f % 1f) * 2 * PI.toFloat()
    val dir = cos(angle)
    if (dir > -0.2f) {
        val reach = 70f * u
        val cx = (lx + 2.5f) * u
        val cy = 12f * u
        val spread = 6f * u
        drawPath(
            Path().apply {
                moveTo(cx, cy)
                lineTo(cx + reach * dir, cy - spread + sin(angle) * 6f * u)
                lineTo(cx + reach * dir, cy + spread + sin(angle) * 6f * u)
                close()
            },
            Color(0xFFFFF59D),
            alpha = 0.25f * ((dir + 0.2f) / 1.2f),
        )
    }
}

private fun DrawScope.whale(t: Float, s: Float) {
    sky(listOf(Color(0xFF050B1A), Color(0xFF0A1630), Color(0xFF0F2246), Color(0xFF142D58)))
    stars(t, 24)
    px(76f, 6f, 7f, 7f, Color(0xFFFFF8E1)) // moon
    px(78f, 7f, 2f, 2f, Color(0xFFE0D7B8))
    sea(t, deep = Color(0xFF0A2038), light = Color(0xFF103050), foamAlpha = 0.2f)
    // The whale rises and sinks once per slow loop
    val rise = sin(s * 2 * PI).toFloat().coerceAtLeast(0f)
    val wx = 30f
    val wy = 46f - rise * 6f
    px(wx, wy, 30f, 5f, Color(0xFF37475A))
    px(wx + 2f, wy - 2f, 24f, 2f, Color(0xFF455A70))
    px(wx + 26f, wy - 1f, 4f, 2f, Color(0xFF455A70))
    px(wx + 6f, wy + 2f, 2f, 1f, Color.White)
    px(wx - 4f, wy - 3f, 4f, 2f, Color(0xFF37475A)) // tail
    if (rise > 0.6f) {
        val sp = (rise - 0.6f) / 0.4f
        for (k in 0 until 6) px(wx + 14f + (k - 2.5f) * sp * 1.5f, wy - 4f - sp * 10f + kotlin.math.abs(k - 2.5f) * 1.2f, 1f, 1f, Color(0xFFCFE8FF), sp)
    }
    // Ripples
    for (k in 0 until 3) {
        val ph = (t + k / 3f) % 1f
        px(wx + 15f - ph * 20f, 46f + k, ph * 40f, 0.6f, Color(0xFF8FD0F2), (1f - ph) * 0.4f)
    }
}

private fun DrawScope.sunrise(t: Float, s: Float) {
    sky(listOf(Color(0xFF3E5DA8), Color(0xFF7D86C4), Color(0xFFE59BA0), Color(0xFFFFC08A)))
    val sunY = 34f - s * 8f
    val u = u()
    drawCircle(Color(0xFFFFE08A), radius = 9f * u, center = Offset(70f * u, (sunY + 4f) * u), alpha = 0.3f)
    px(65f, sunY, 10f, 8f, Color(0xFFFFD54F))
    sea(t, foam = Color(0xFFFFE0B2), foamAlpha = 0.5f)
    island(40f, 34f, 60f, palm = true, hut = 2, lush = true)
    // Islanders, birds
    for (i in 0 until 4) px(26f + i * 8f, 31f, 1f, 3f, listOf(Color(0xFF42A5F5), Color(0xFFE57373), Color(0xFF66BB6A), Color(0xFFFFCA28))[i])
    for (i in 0 until 3) {
        val gx = (10f + i * 18f + t * 20f) % 96f
        val wing = if ((t * 4 + i) % 1f > 0.5f) 1f else 0f
        px(gx, 10f + i * 3f - wing, 2f, 1f, Color(0xFF3E2723))
        px(gx + 2f, 10f + i * 3f, 2f, 1f, Color(0xFF3E2723))
    }
}

private fun DrawScope.farewell(t: Float, s: Float) {
    sky(listOf(Color(0xFF1B1F4A), Color(0xFF3B2F6B), Color(0xFF8A4B7A), Color(0xFFE08A6A)))
    sea(t, deep = Color(0xFF2A2F5A), light = Color(0xFF3B4378), foam = Color(0xFFFFCCBC), foamAlpha = 0.4f)
    island(48f, 36f, 40f, palm = true, hut = 2, lush = true)
    // Fireworks
    val colors = listOf(Color(0xFFFFD54F), Color(0xFFF06292), Color(0xFF4FC3F7), Color(0xFFAED581))
    for (k in 0 until 3) {
        val ph = (s * 4 + k / 3f) % 1f
        val cx = 20f + k * 28f
        val cy = 10f + (k % 2) * 6f
        val r = ph * 10f
        for (i in 0 until 12) {
            val a = i / 12f * 2 * PI.toFloat()
            px(cx + cos(a) * r, cy + sin(a) * r, 1f, 1f, colors[(k + i) % colors.size], 1f - ph)
        }
    }
}

// ---- Scenes added with the chapter-every-five-levels story (0.46.0) ---------------------------

/** After the rain: a rainbow over the green island, last drops falling, gulls about. */
private fun DrawScope.rainbow(t: Float, s: Float) {
    sky(listOf(Color(0xFF7FB3D5), Color(0xFF9CC7E3), Color(0xFFB9D9EE), Color(0xFFD6EBF7)))
    val bands = listOf(Color(0xFFE57373), Color(0xFFFFB74D), Color(0xFFFFF176), Color(0xFF81C784), Color(0xFF64B5F6), Color(0xFF9575CD))
    // An arc of rows: each band a ring, drawn as short steps.
    bands.forEachIndexed { i, c ->
        val r = 34f - i * 2f
        var a = 0f
        while (a <= PI.toFloat()) {
            val x = 48f + kotlin.math.cos(a) * r
            val y = 40f - kotlin.math.sin(a) * r * 0.75f
            px(x, y, 2f, 2f, c, 0.75f)
            a += 0.06f
        }
    }
    sea(t, foamAlpha = 0.4f)
    island(48f, 34f, 46f, palm = true, hut = 2, lush = true)
    // The last raindrops, thinning out over the loop.
    for (i in 0 until 10) {
        val x = (i * 41 % 92).toFloat() + 2f
        val y = ((i * 11) % 30 + t * 40f) % 40f
        px(x, y, 0.6f, 2f, Color(0xFFE3F2FD), 0.5f * (1f - s))
    }
    val gx = 8f + s * 80f
    px(gx, 8f, 2f, 1f, Color.White); px(gx + 2f, 9f, 2f, 1f, Color.White)
}

/** Deep in the forest at dusk: dark trunks, fireflies drifting, a fox peeking out. */
private fun DrawScope.forest(t: Float, s: Float) {
    sky(listOf(Color(0xFF243B2F), Color(0xFF2E4A37), Color(0xFF38573F), Color(0xFF426447)), horizon = 64f)
    // Back row of trees, then a front row: trunks and layered crowns.
    for (row in 0..1) {
        val dark = if (row == 0) Color(0xFF1B3A26) else Color(0xFF2E6B3A)
        val light = if (row == 0) Color(0xFF24502F) else Color(0xFF3F8A4C)
        for (i in 0 until 7) {
            val x = i * 15f + (if (row == 0) 4f else -3f)
            val base = if (row == 0) 46f else 58f
            px(x + 5f, base - 10f, 2f, 10f, Color(0xFF4E342E))
            px(x, base - 24f, 12f, 6f, dark)
            px(x + 2f, base - 30f, 8f, 6f, light)
            px(x + 4f, base - 34f, 4f, 4f, dark)
        }
    }
    px(0f, 58f, 96f, 6f, Color(0xFF2F5233))
    // The fox, peeking from behind a trunk and back.
    val peek = (sin(t * 2 * PI).toFloat() + 1f) / 2f
    val fx = 44f + peek * 3f
    px(fx, 52f, 5f, 3f, Color(0xFFE07B39))
    px(fx + 4f, 50f, 3f, 3f, Color(0xFFE07B39))
    px(fx + 4f, 49f, 1f, 1f, Color(0xFFE07B39)); px(fx + 6f, 49f, 1f, 1f, Color(0xFFE07B39))
    px(fx + 6f, 51f, 1f, 1f, Color(0xFF212121))
    px(fx - 2f, 53f, 2f, 1f, Color(0xFFFFFFFF))
    // Fireflies
    for (i in 0 until 14) {
        val x = ((i * 31 % 90) + sin((s * 4 + i * 0.37f) * 2 * PI).toFloat() * 4f)
        val y = ((i * 17 % 40) + 10f + kotlin.math.cos((s * 3 + i * 0.23f) * 2 * PI).toFloat() * 3f)
        val glow = 0.3f + 0.7f * ((sin((t * 2 + i * 0.29f) * 2 * PI).toFloat() + 1f) / 2f)
        px(x, y, 1f, 1f, Color(0xFFF4FF81), glow)
    }
}

/** A beach market at noon: striped stalls, a merchant ship moored, people walking past. */
private fun DrawScope.market(t: Float, s: Float) {
    sky(listOf(Color(0xFF4FC3F7), Color(0xFF81D4FA), Color(0xFFB3E5FC), Color(0xFFE1F5FE)), horizon = 34f)
    sea(t, top = 34f)
    // The merchant ship, rocking a little at the jetty.
    val bob = sin(t * 2 * PI).toFloat() * 0.8f
    px(62f, 36f + bob, 26f, 5f, Color(0xFF6D4C41))
    px(64f, 41f + bob, 22f, 2f, Color(0xFF4E342E))
    px(74f, 16f + bob, 2f, 20f, Color(0xFF5D4037))
    px(66f, 18f + bob, 8f, 12f, Color(0xFFFFF8E1)); px(76f, 20f + bob, 7f, 10f, Color(0xFFFFF8E1))
    px(74f, 15f + bob, 6f, 2f, Color(0xFFE53935))
    // Sand and the stalls.
    px(0f, 44f, 60f, 20f, Color(0xFFE9C46A))
    px(52f, 42f, 30f, 2f, Color(0xFF8D6E63)) // jetty
    val awnings = listOf(Color(0xFFE53935), Color(0xFF1E88E5), Color(0xFF43A047))
    for (k in 0 until 3) {
        val x = 4f + k * 17f
        for (sx in 0 until 7) px(x + sx * 2f, 38f, 2f, 3f, if (sx % 2 == 0) awnings[k] else Color.White)
        px(x, 41f, 1f, 9f, Color(0xFF6D4C41)); px(x + 13f, 41f, 1f, 9f, Color(0xFF6D4C41))
        px(x + 1f, 46f, 12f, 4f, Color(0xFF8D6E63))
        px(x + 3f, 44f, 2f, 2f, listOf(Color(0xFFFFB300), Color(0xFFE91E63), Color(0xFF8BC34A))[k])
        px(x + 8f, 44f, 3f, 2f, listOf(Color(0xFFFF7043), Color(0xFF7E57C2), Color(0xFFFFEB3B))[k])
    }
    // Two people strolling between the stalls.
    for (i in 0 until 2) {
        val x = ((s * 70f + i * 35f) % 70f) - 4f
        px(x, 53f, 2f, 4f, if (i == 0) Color(0xFF3949AB) else Color(0xFFD81B60))
        px(x, 51f, 2f, 2f, Color(0xFFFFCC80))
        val step = if ((t * 6 + i) % 1f > 0.5f) 1f else 0f
        px(x - step, 57f, 1f, 1f, Color(0xFF3E2723)); px(x + 1f + step, 57f, 1f, 1f, Color(0xFF3E2723))
    }
}

/** A sea cave full of glowing crystals, their light pulsing; a figure with a lantern. */
private fun DrawScope.cave(t: Float, s: Float) {
    px(0f, 0f, 96f, 64f, Color(0xFF1A1426))
    // Rock walls: a ragged arch.
    for (i in 0 until 24) {
        val x = i * 4f
        val top = 6f + ((i * 7) % 5) + (if (i in 6..17) 0f else 8f)
        px(x, 0f, 4f, top, Color(0xFF2E2440))
    }
    px(0f, 52f, 96f, 12f, Color(0xFF2B2238))
    px(0f, 56f, 96f, 2f, Color(0xFF3A6EA5), 0.5f) // shallow water at the mouth
    // Crystals: clusters that brighten and dim in turn.
    val colors = listOf(Color(0xFF80DEEA), Color(0xFFB39DDB), Color(0xFFF48FB1))
    for (k in 0 until 9) {
        val x = 6f + k * 10f
        val h = 6f + (k * 5 % 7)
        val glow = 0.45f + 0.55f * ((sin((t + k * 0.13f) * 2 * PI).toFloat() + 1f) / 2f)
        val c = colors[k % 3]
        px(x - 2f, 52f - h - 4f, 7f, h + 6f, c, 0.12f * glow) // halo
        px(x, 52f - h, 2f, h, c, glow)
        px(x + 2f, 52f - h * 0.6f, 1f, h * 0.6f, c, glow * 0.8f)
        px(x - 1f, 52f - h * 0.4f, 1f, h * 0.4f, c, glow * 0.8f)
    }
    // You, holding a lantern, walking in slowly.
    val x = 30f + s * 20f
    px(x, 44f, 3f, 6f, Color(0xFF5C6BC0)); px(x, 42f, 3f, 2f, Color(0xFFFFCC80))
    px(x + 3f, 44f, 2f, 2f, Color(0xFFFFE082))
    px(x + 1f, 41f, 7f, 7f, Color(0xFFFFE082), 0.15f)
}

/** A meteor shower over the night sea; the island's lit windows below. */
private fun DrawScope.meteor(t: Float, s: Float) {
    sky(listOf(Color(0xFF0B1026), Color(0xFF131A3A), Color(0xFF1C2550), Color(0xFF263066)))
    stars(t, 30)
    // Meteors: several streaks, each crossing at its own time in the loop.
    for (i in 0 until 6) {
        val phase = ((t * 1.5f + i * 0.19f) % 1f)
        if (phase > 0.55f) continue
        val p = phase / 0.55f
        val sx = 20f + i * 14f - p * 30f
        val sy = 2f + i * 3f + p * 22f
        for (k in 0 until 8) px(sx + k * 1.2f, sy - k * 0.9f, 1f, 1f, Color(0xFFFFF8E1), (1f - k / 8f) * (1f - p * 0.6f))
    }
    sea(t, deep = Color(0xFF0E2340), light = Color(0xFF1B3A63), foam = Color(0xFF6C8DBA), foamAlpha = 0.35f)
    island(48f, 36f, 44f, palm = true, hut = 2)
    // Lit windows and a few people on the roofs.
    px(55f, 32f, 1f, 1f, Color(0xFFFFE082))
    for (i in 0 until 3) px(40f + i * 6f, 33f, 1f, 2f, Color(0xFFFFCC80), 0.9f)
    // The reflection of the falling stars on the water.
    px(30f + s * 30f, 46f, 6f, 1f, Color(0xFFFFF8E1), 0.25f)
}
