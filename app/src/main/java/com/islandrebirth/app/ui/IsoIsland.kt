package com.islandrebirth.app.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import com.islandrebirth.app.domain.BuildingType
import com.islandrebirth.app.domain.EconomyRules
import com.islandrebirth.app.domain.IslandRules
import com.islandrebirth.app.domain.PlacedBuilding
import com.islandrebirth.app.domain.Terrain
import com.islandrebirth.app.domain.Tile
import com.islandrebirth.app.domain.World
import com.islandrebirth.app.domain.WorldTile
import kotlin.math.floor

enum class IsoMode { VIEW, BUILD, EXPAND }

/** Camera (zoom + pan) hoisted so on-screen buttons can drive it too, not only gestures. */
@Stable
class IsoCameraState {
    var scale by mutableFloatStateOf(0f) // 0 = not laid out yet
    var pan by mutableStateOf(Offset.Zero)
    var viewport by mutableStateOf(IntSize.Zero)

    fun reset() {
        if (viewport.width == 0) return
        val w = viewport.width / World.SIZE.toFloat()
        scale = DEFAULT_SCALE
        val c = IslandRules.START_MIN + IslandRules.START_MAX // x + y of the starting island's centre
        val focus = Offset(0f, c * w / 4f - w * 0.22f)
        pan = Offset(viewport.width / 2f, viewport.height / 2f) - focus * scale
    }

    fun zoomBy(factor: Float, centroid: Offset = Offset(viewport.width / 2f, viewport.height / 2f)) {
        if (scale == 0f) return
        val ns = (scale * factor).coerceIn(MIN_SCALE, MAX_SCALE)
        pan = (pan - centroid) * (ns / scale) + centroid
        scale = ns
    }

    val canZoomIn get() = scale < MAX_SCALE
    val canZoomOut get() = scale > MIN_SCALE

    companion object {
        const val MIN_SCALE = 0.8f
        const val MAX_SCALE = 4.5f
        const val DEFAULT_SCALE = 1.9f
    }
}

@Composable
fun rememberIsoCamera(): IsoCameraState = remember { IsoCameraState() }

/**
 * Isometric (2.5D) projection of the world. Tile (x, y) has its top centre at
 * ((x − y)·W/2, (x + y)·W/4 − elevation) in world space; the camera scales and pans that.
 */
class IsoGeometry(val w: Float) {
    val ownedElev = w * 0.22f

    fun center(x: Int, y: Int, elev: Float) = Offset((x - y) * w / 2f, (x + y) * w / 4f - elev)

    /** Inverse projection for a point in world space on the plane at [elev]. */
    fun tileAt(p: Offset, elev: Float): Tile {
        val a = p.x / (w / 2f)
        val b = (p.y + elev) / (w / 4f)
        return Tile(floor((a + b) / 2f + 0.5f).toInt(), floor((b - a) / 2f + 0.5f).toInt())
    }
}

private object IsoColors {
    val sea = listOf(Color(0xFF0D4F80), Color(0xFF1B6CA8), Color(0xFF2384C6))
    val foam = Color(0xFF7FC4EA)
    val dirtL = Color(0xFF8D6E63)
    val dirtR = Color(0xFF6D4C41)
    val sandL = Color(0xFFD4A84B)
    val sandR = Color(0xFFB98F3A)
    val burnt = Color(0xFF3E2723)
    val ember = Color(0xFFFF7043)

    fun top(t: Terrain, odd: Boolean): Color = when (t) {
        Terrain.GRASS -> if (odd) Color(0xFF7CB342) else Color(0xFF8BC34A)
        Terrain.MEADOW -> if (odd) Color(0xFF9CCC65) else Color(0xFFA5D46A)
        Terrain.FOREST -> if (odd) Color(0xFF558B2F) else Color(0xFF5E9732)
        Terrain.HILL -> if (odd) Color(0xFF8D9A5B) else Color(0xFF97A463)
        Terrain.SAND -> if (odd) Color(0xFFE9C46A) else Color(0xFFEFCD7A)
    }
}

@Composable
fun IsoIslandView(
    world: List<WorldTile>,
    buildings: List<PlacedBuilding>,
    hp: Int,
    mode: IsoMode,
    frontier: Set<Tile>,
    modifier: Modifier = Modifier,
    highlightId: Long? = null,
    onTileTap: ((Int, Int) -> Unit)? = null,
    animate: Boolean = true,
    camera: IsoCameraState = rememberIsoCamera(),
) {
    val size = camera.viewport
    val tapHandler by rememberUpdatedState(onTileTap)
    val currentMode by rememberUpdatedState(mode)
    val currentFrontier by rememberUpdatedState(frontier)
    val ownedSet = remember(world) { world.filter { it.owned }.map { it.tile }.toSet() }
    val currentOwned by rememberUpdatedState(ownedSet)

    val geo = remember(size) { IsoGeometry(if (size.width == 0) 1f else size.width / World.SIZE.toFloat()) }

    if (camera.scale == 0f && size.width > 0) camera.reset()
    val scale = camera.scale
    val pan = camera.pan

    val tLive by rememberInfiniteTransition(label = "iso").animateFloat(
        0f, 1f, infiniteRepeatable(tween(2600, easing = LinearEasing), RepeatMode.Restart), label = "t",
    )
    val t = if (animate) tLive else 0.25f // reduced motion: a still frame

    val sorted = remember(world) { world.sortedWith(compareBy({ it.x + it.y }, { it.x })) }
    val byTile = remember(buildings) { buildings.associateBy { Tile(it.x, it.y) } }

    Canvas(
        modifier
            .clipToBounds()
            .onSizeChanged { camera.viewport = it }
            .pointerInput(Unit) {
                detectTransformGestures { centroid, panChange, zoom, _ ->
                    camera.zoomBy(zoom, centroid)
                    camera.pan += panChange
                }
            }
            .pointerInput(Unit) {
                detectTapGestures(
                    onDoubleTap = { camera.reset() },
                    onTap = { p ->
                        val handler = tapHandler ?: return@detectTapGestures
                        val wp = (p - camera.pan) / camera.scale
                        val raised = geo.tileAt(wp, geo.ownedElev)
                        val flat = geo.tileAt(wp, 0f)
                        val hit = when (currentMode) {
                            IsoMode.EXPAND -> if (flat in currentFrontier) flat else raised
                            else -> if (raised in currentOwned) raised else flat
                        }
                        handler(hit.x, hit.y)
                    },
                )
            },
    ) {
        drawSea(t)
        if (scale == 0f) return@Canvas
        withTransform({
            translate(pan.x, pan.y)
            scale(scale, scale, pivot = Offset.Zero)
        }) {
            for (tile in sorted) {
                val odd = (tile.x + tile.y) % 2 != 0
                if (tile.owned) {
                    drawBlock(geo, tile, odd, t)
                    if (mode == IsoMode.BUILD) {
                        drawDiamond(geo.center(tile.x, tile.y, geo.ownedElev), geo.w, Color.White.copy(alpha = 0.22f), stroke = 1.2f / scale)
                    }
                    byTile[tile.tile]?.let { b ->
                        val c = geo.center(tile.x, tile.y, geo.ownedElev)
                        if (b.id == highlightId) drawDiamond(c, geo.w, Color(0xFFFFEB3B), stroke = 3f / scale)
                        val s = geo.w * 0.95f
                        with(Sprites) { drawSprite(b.type, Offset(c.x - s / 2f, c.y + geo.w / 8f - s), s) }
                    }
                } else {
                    val c = geo.center(tile.x, tile.y, 0f)
                    val claimable = mode == IsoMode.EXPAND && tile.tile in frontier
                    drawDiamond(c, geo.w, IsoColors.top(tile.terrain, odd).copy(alpha = if (claimable) 0.78f else 0.45f))
                    drawDiamond(c, geo.w, Color.White.copy(alpha = 0.08f), stroke = 1f / scale)
                    if (claimable) {
                        val pulse = 0.45f + 0.55f * (if (t < 0.5f) t * 2 else (1 - t) * 2)
                        drawDiamond(c, geo.w, IslandColors.Sand.copy(alpha = pulse), stroke = 3f / scale)
                        drawFlag(c, geo.w)
                    }
                }
            }
            drawHpEffects(geo, buildings, sorted, hp, t)
        }
    }
}

private fun DrawScope.drawSea(t: Float) {
    drawRect(Brush.verticalGradient(IsoColors.sea))
    val px = size.width / 96f
    for (i in 0 until 26) {
        val period = size.width + px * 20
        val x = ((i * 53 % 97) / 97f * size.width + t * px * 18 * (if (i % 2 == 0) 1 else -1) + period) % period - px * 10
        val y = (i * 37 % 89) / 89f * size.height
        drawRect(IsoColors.foam, Offset(x, y), Size(px * 5, px * 0.8f), alpha = 0.35f)
    }
}

private fun diamond(c: Offset, w: Float): Path = Path().apply {
    moveTo(c.x, c.y - w / 4f)
    lineTo(c.x + w / 2f, c.y)
    lineTo(c.x, c.y + w / 4f)
    lineTo(c.x - w / 2f, c.y)
    close()
}

private fun DrawScope.drawDiamond(c: Offset, w: Float, color: Color, stroke: Float? = null) {
    val p = diamond(c, w)
    if (stroke == null) drawPath(p, color) else drawPath(p, color, style = Stroke(width = stroke))
}

/** A raised land block: top diamond plus two side faces. */
private fun DrawScope.drawBlock(geo: IsoGeometry, tile: WorldTile, odd: Boolean, t: Float) {
    val w = geo.w
    val e = geo.ownedElev
    val c = geo.center(tile.x, tile.y, e)
    val sand = tile.terrain == Terrain.SAND
    val left = Path().apply {
        moveTo(c.x - w / 2f, c.y); lineTo(c.x, c.y + w / 4f); lineTo(c.x, c.y + w / 4f + e); lineTo(c.x - w / 2f, c.y + e); close()
    }
    val right = Path().apply {
        moveTo(c.x, c.y + w / 4f); lineTo(c.x + w / 2f, c.y); lineTo(c.x + w / 2f, c.y + e); lineTo(c.x, c.y + w / 4f + e); close()
    }
    drawPath(left, if (sand) IsoColors.sandL else IsoColors.dirtL)
    drawPath(right, if (sand) IsoColors.sandR else IsoColors.dirtR)
    // a strip of grass over the dirt sides
    if (!sand) {
        val lip = e * 0.28f
        drawPath(Path().apply {
            moveTo(c.x - w / 2f, c.y); lineTo(c.x, c.y + w / 4f); lineTo(c.x, c.y + w / 4f + lip); lineTo(c.x - w / 2f, c.y + lip); close()
        }, IsoColors.top(tile.terrain, true).copy(alpha = 0.9f))
        drawPath(Path().apply {
            moveTo(c.x, c.y + w / 4f); lineTo(c.x + w / 2f, c.y); lineTo(c.x + w / 2f, c.y + lip); lineTo(c.x, c.y + w / 4f + lip); close()
        }, IsoColors.top(tile.terrain, false).copy(alpha = 0.75f))
    }

    if (tile.damaged) {
        drawDiamond(c, w, IsoColors.burnt)
        for (k in 0 until 3) {
            val glow = if (((t * 3 + k * 0.33f) % 1f) > 0.5f) 1f else 0.4f
            val ox = ((tile.x * 5 + tile.y * 3 + k * 4) % 7 - 3) * w / 14f
            val oy = ((tile.x * 7 + tile.y * 11 + k * 3) % 5 - 2) * w / 22f
            drawRect(IsoColors.ember, Offset(c.x + ox, c.y + oy), Size(w / 16f, w / 16f), alpha = glow)
        }
        return
    }
    drawDiamond(c, w, IsoColors.top(tile.terrain, odd))
    when (tile.terrain) {
        Terrain.FOREST -> {
            drawPine(Offset(c.x - w * 0.16f, c.y + w * 0.02f), w * 0.22f)
            drawPine(Offset(c.x + w * 0.14f, c.y - w * 0.04f), w * 0.18f)
        }
        Terrain.HILL -> {
            drawOval(Color(0xFF7C8A4D), Offset(c.x - w * 0.2f, c.y - w * 0.09f), Size(w * 0.4f, w * 0.18f))
            drawOval(Color(0xFF9E9E9E), Offset(c.x + w * 0.04f, c.y - w * 0.02f), Size(w * 0.14f, w * 0.08f))
        }
        Terrain.MEADOW -> {
            val dots = listOf(Color(0xFFFFF59D), Color(0xFFF48FB1), Color.White)
            for (k in 0 until 4) {
                val ox = ((tile.x * 3 + k * 5) % 7 - 3) * w / 16f
                val oy = ((tile.y * 5 + k * 3) % 5 - 2) * w / 26f
                drawRect(dots[k % 3], Offset(c.x + ox, c.y + oy), Size(w / 22f, w / 22f))
            }
        }
        Terrain.SAND -> drawRect(Color(0xFFFFF1C1), Offset(c.x - w * 0.1f, c.y), Size(w / 24f, w / 24f), alpha = 0.8f)
        Terrain.GRASS -> drawRect(Color(0xFF689F38), Offset(c.x + ((tile.x * 3 + tile.y) % 5 - 2) * w / 14f, c.y - w / 24f), Size(w / 26f, w / 14f))
    }
}

private fun DrawScope.drawPine(base: Offset, h: Float) {
    drawRect(Color(0xFF5D3A1A), Offset(base.x - h * 0.06f, base.y - h * 0.18f), Size(h * 0.12f, h * 0.2f))
    drawPath(Path().apply {
        moveTo(base.x, base.y - h); lineTo(base.x + h * 0.32f, base.y - h * 0.15f); lineTo(base.x - h * 0.32f, base.y - h * 0.15f); close()
    }, Color(0xFF2E7D32))
}

private fun DrawScope.drawFlag(c: Offset, w: Float) {
    val pole = Offset(c.x - w * 0.02f, c.y + w * 0.05f)
    drawRect(Color(0xFF5D3A1A), Offset(pole.x, pole.y - w * 0.36f), Size(w * 0.03f, w * 0.36f))
    drawPath(Path().apply {
        moveTo(pole.x + w * 0.03f, pole.y - w * 0.36f)
        lineTo(pole.x + w * 0.2f, pole.y - w * 0.29f)
        lineTo(pole.x + w * 0.03f, pole.y - w * 0.22f)
        close()
    }, Color(0xFFE53935))
}

private fun DrawScope.drawHpEffects(geo: IsoGeometry, buildings: List<PlacedBuilding>, tiles: List<WorldTile>, hp: Int, t: Float) {
    val w = geo.w
    val hut = buildings.firstOrNull { it.type == BuildingType.HUT }
    if (hp < EconomyRules.HP_SMOKE_BELOW && hut != null) {
        val c = geo.center(hut.x, hut.y, geo.ownedElev)
        for (k in 0 until 3) {
            val phase = (t + k / 3f) % 1f
            val s = w * (0.08f + phase * 0.12f)
            drawRect(Color(0xFF9E9E9E), Offset(c.x + w * 0.15f + phase * w * 0.1f - s / 2, c.y - w * 0.8f - phase * w), Size(s, s), alpha = (1f - phase) * 0.8f)
        }
    }
    if (hp < EconomyRules.HP_FIRE_BELOW) {
        tiles.filter { it.owned && !it.damaged }.filterIndexed { i, _ -> i % 17 == 5 }.take(3).forEachIndexed { i, tile ->
            val c = geo.center(tile.x, tile.y, geo.ownedElev)
            val flick = if (((t * 4 + i * 0.3f) % 1f) > 0.5f) 1f else 0f
            drawRect(Color(0xFFFF5722), Offset(c.x - w * 0.12f, c.y - w * (0.3f + 0.05f * flick)), Size(w * 0.24f, w * (0.3f + 0.05f * flick)))
            drawRect(Color(0xFFFFC107), Offset(c.x - w * 0.06f, c.y - w * (0.18f + 0.04f * flick)), Size(w * 0.12f, w * (0.18f + 0.04f * flick)))
        }
    }
}
