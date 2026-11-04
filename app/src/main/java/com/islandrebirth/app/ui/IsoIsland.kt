package com.islandrebirth.app.ui

import androidx.compose.animation.core.Animatable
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
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import com.islandrebirth.app.domain.BuildingCategory
import com.islandrebirth.app.domain.BuildingType
import com.islandrebirth.app.domain.DayPhase
import com.islandrebirth.app.domain.EconomyRules
import com.islandrebirth.app.domain.HpRules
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
        val w = viewport.width / VIEW_TILES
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
        /** Tile width is the viewport width over this many tiles (at scale 1). The world itself has no edge. */
        const val VIEW_TILES = 16f
        const val MIN_SCALE = 0.5f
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
    // Scorched land: brown earth with dark char specks.
    val burntTop = Color(0xFF8D5B3A)
    val burntTopOdd = Color(0xFF7E4F31)
    val burntL = Color(0xFF5D3A24)
    val burntR = Color(0xFF4A2D1B)
    val char = Color(0xFF3E2723)
    val ember = Color(0xFFFF7043)
    val flameOuter = Color(0xFFE64A19)
    val flameMid = Color(0xFFFF9800)
    val flameCore = Color(0xFFFFEB3B)
    val smoke = Color(0xFF757575)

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
    maxHp: Int = EconomyRules.HP_MAX_START,
    /** A tile picked for repair: outlined until it is repaired or cancelled. */
    highlightTile: Tile? = null,
    frontier: Set<Tile>,
    modifier: Modifier = Modifier,
    highlightId: Long? = null,
    onTileTap: ((Int, Int) -> Unit)? = null,
    animate: Boolean = true,
    camera: IsoCameraState = rememberIsoCamera(),
    /** Tiles a wildfire just burned: the fire sweeps across them once, then [onFireDone]. */
    fire: Set<Tile>? = null,
    /** Time of day: tints the map; lamps glow after dark. */
    phase: DayPhase = DayPhase.DAY,
    onFireDone: () -> Unit = {},
) {
    val size = camera.viewport
    val tapHandler by rememberUpdatedState(onTileTap)
    val currentMode by rememberUpdatedState(mode)
    val currentFrontier by rememberUpdatedState(frontier)
    val ownedSet = remember(world) { world.filter { it.owned }.map { it.tile }.toSet() }
    val currentOwned by rememberUpdatedState(ownedSet)

    val geo = remember(size) { IsoGeometry(if (size.width == 0) 1f else size.width / IsoCameraState.VIEW_TILES) }

    if (camera.scale == 0f && size.width > 0) camera.reset()
    val scale = camera.scale
    val pan = camera.pan

    val tLive by rememberInfiniteTransition(label = "iso").animateFloat(
        0f, 1f, infiniteRepeatable(tween(2600, easing = LinearEasing), RepeatMode.Restart), label = "t",
    )
    val t = if (animate) tLive else 0.25f // reduced motion: a still frame

    // Wildfire: a front sweeps diagonally across the burned tiles; each one catches fire,
    // flares up, turns brown and smokes. Reduced motion skips straight to the result.
    val fireProgress = remember { Animatable(0f) }
    val fireDone by rememberUpdatedState(onFireDone)
    LaunchedEffect(fire) {
        if (fire == null) return@LaunchedEffect
        if (animate) {
            fireProgress.snapTo(0f)
            fireProgress.animateTo(1f, tween(FIRE_MS, easing = LinearEasing))
        }
        fireDone()
    }
    val fireP = if (fire != null && animate) fireProgress.value else 1f
    val ignite = remember(fire) { fire?.let(::fireSchedule).orEmpty() }

    // Only the territory is drawn; the ring of claimable land appears in expand mode only.
    val sorted = remember(world, frontier, mode) {
        val ring = if (mode == IsoMode.EXPAND) {
            frontier.map { WorldTile(it.x, it.y, World.terrainAt(it.x, it.y), owned = false, damaged = false) }
        } else {
            emptyList()
        }
        (world.filter { it.owned } + ring).sortedWith(compareBy({ it.x + it.y }, { it.x }))
    }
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
                    // 0 = still burning toward it, 0..1 = on fire, ≥1 = burned out.
                    val local = ignite[tile.tile]?.let { (fireP - it) / FIRE_BURN }
                    val burn = if (tile.damaged) (local ?: 1f).coerceIn(0f, 1f) else 0f
                    drawBlock(geo, tile, odd, t, burn)
                    if (mode == IsoMode.BUILD) {
                        drawDiamond(geo.center(tile.x, tile.y, geo.ownedElev), geo.w, Color.White.copy(alpha = 0.22f), stroke = 1.2f / scale)
                    }
                    byTile[tile.tile]?.let { b ->
                        val c = geo.center(tile.x, tile.y, geo.ownedElev)
                        if (b.id == highlightId) drawDiamond(c, geo.w, Color(0xFFFFEB3B), stroke = 3f / scale)
                        val s = geo.w * 0.95f
                        with(Sprites) { drawSprite(b.type, Offset(c.x - s / 2f, c.y + geo.w / 8f - s), s) }
                    }
                    if (local != null) drawWildfire(geo, tile, local, t)
                } else {
                    // A claimable tile next to the territory (expand mode only).
                    val c = geo.center(tile.x, tile.y, 0f)
                    drawDiamond(c, geo.w, IsoColors.top(tile.terrain, odd).copy(alpha = 0.78f))
                    drawDiamond(c, geo.w, Color.White.copy(alpha = 0.08f), stroke = 1f / scale)
                    val pulse = 0.45f + 0.55f * (if (t < 0.5f) t * 2 else (1 - t) * 2)
                    drawDiamond(c, geo.w, IslandColors.Sand.copy(alpha = pulse), stroke = 3f / scale)
                    drawFlag(c, geo.w)
                }
            }
            highlightTile?.let { h ->
                val pulse = 0.55f + 0.45f * (if (t < 0.5f) t * 2 else (1 - t) * 2)
                drawDiamond(geo.center(h.x, h.y, geo.ownedElev), geo.w, Color(0xFFFFEB3B).copy(alpha = pulse), stroke = 3f / scale)
            }
            drawHpEffects(geo, buildings, sorted, hp, maxHp, t)
        }
        // Day and night: tint the whole view, then let the lamps glow through the dark.
        val tint = when (phase) {
            DayPhase.LATE_NIGHT -> Color(0xFF0A1633) to 0.45f
            DayPhase.NIGHT -> Color(0xFF14204A) to 0.32f
            DayPhase.DUSK -> Color(0xFFFF8A3D) to 0.14f
            DayPhase.DAWN -> Color(0xFFFFB3C7) to 0.08f
            DayPhase.DAY -> null
        }
        tint?.let { (c, a) -> drawRect(c, alpha = a) }
        if (phase == DayPhase.NIGHT || phase == DayPhase.LATE_NIGHT || phase == DayPhase.DUSK) {
            val glowAlpha = if (phase == DayPhase.DUSK) 0.25f else 0.45f
            withTransform({
                translate(pan.x, pan.y)
                scale(scale, scale, pivot = Offset.Zero)
            }) {
                for (b in buildings) {
                    if (BuildingCategory.of(b.type) != BuildingCategory.LIGHT) continue
                    val c = geo.center(b.x, b.y, geo.ownedElev)
                    val flicker = 0.85f + 0.15f * (if (((t * 3 + b.x * 0.37f) % 1f) > 0.5f) 1f else 0f)
                    drawCircle(Color(0xFFFFE08A), radius = geo.w * 0.7f, center = Offset(c.x, c.y - geo.w * 0.45f), alpha = glowAlpha * 0.35f * flicker)
                    drawCircle(Color(0xFFFFF4C2), radius = geo.w * 0.35f, center = Offset(c.x, c.y - geo.w * 0.5f), alpha = glowAlpha * 0.6f * flicker)
                }
            }
        }
        if (phase == DayPhase.LATE_NIGHT || phase == DayPhase.NIGHT) {
            val px = size.width / 96f
            for (i in 0 until 30) {
                val x = (i * 61 % 97) / 97f * size.width
                val y = (i * 29 % 41) / 41f * size.height * 0.35f
                val tw = if (((t * 2 + i * 0.13f) % 1f) > 0.5f) 0.9f else 0.4f
                drawRect(Color(0xFFFFF4C2), Offset(x, y), Size(px * 0.8f, px * 0.8f), alpha = tw)
            }
        }
        if (fire != null && fireP < 1f) {
            // The whole view glows orange while the island burns.
            val glow = kotlin.math.sin(fireP * Math.PI).toFloat()
            drawRect(IsoColors.flameOuter, alpha = 0.22f * glow)
        }
    }
}

private const val FIRE_MS = 4200
/** Share of the animation the front takes to cross the island; the rest is each tile's burn time. */
private const val FIRE_SPREAD = 0.7f
private const val FIRE_BURN = 1f - FIRE_SPREAD

/** When each tile catches fire (0..FIRE_SPREAD): a diagonal front from the top corner, slightly ragged. */
private fun fireSchedule(tiles: Set<Tile>): Map<Tile, Float> {
    if (tiles.isEmpty()) return emptyMap()
    val lo = tiles.minOf { it.x + it.y }
    val hi = tiles.maxOf { it.x + it.y }
    val span = (hi - lo).coerceAtLeast(1)
    return tiles.associateWith {
        val jitter = ((it.x * 7 + it.y * 13) % 5) / 5f * 0.08f
        ((it.x + it.y - lo).toFloat() / span * (FIRE_SPREAD - 0.08f) + jitter).coerceIn(0f, FIRE_SPREAD)
    }
}

/** Flames while a tile burns (local 0..1), then smoke drifting up as it cools (1..1.8). */
private fun DrawScope.drawWildfire(geo: IsoGeometry, tile: WorldTile, local: Float, t: Float) {
    if (local < 0f || local > 1.8f) return
    val w = geo.w
    val c = geo.center(tile.x, tile.y, geo.ownedElev)
    if (local <= 1f) {
        val power = kotlin.math.sin(local * Math.PI).toFloat()
        for (k in 0 until 3) {
            val flick = if (((t * 6 + k * 0.37f + tile.x * 0.13f) % 1f) > 0.5f) 1f else 0.82f
            val ox = (k - 1) * w * 0.16f
            val h = w * (0.34f + 0.22f * ((tile.x + tile.y + k) % 3) / 2f) * power * flick
            val bw = w * 0.16f
            drawRect(IsoColors.flameOuter, Offset(c.x + ox - bw / 2f, c.y - h), Size(bw, h))
            drawRect(IsoColors.flameMid, Offset(c.x + ox - bw * 0.32f, c.y - h * 0.72f), Size(bw * 0.64f, h * 0.72f))
            drawRect(IsoColors.flameCore, Offset(c.x + ox - bw * 0.16f, c.y - h * 0.4f), Size(bw * 0.32f, h * 0.4f))
        }
        // sparks
        for (k in 0 until 2) {
            val ph = (t * 3 + k * 0.5f + tile.y * 0.21f) % 1f
            drawRect(IsoColors.flameCore, Offset(c.x + (k * 2 - 1) * w * 0.1f, c.y - w * (0.4f + ph * 0.5f) * power), Size(w / 20f, w / 20f), alpha = 1f - ph)
        }
    } else {
        val cool = (local - 1f) / 0.8f
        for (k in 0 until 2) {
            val s = w * (0.1f + cool * 0.14f)
            drawRect(IsoColors.smoke, Offset(c.x + (k - 0.5f) * w * 0.2f - s / 2f, c.y - w * (0.3f + cool * 0.7f) - s), Size(s, s), alpha = (1f - cool) * 0.6f)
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

private fun DrawScope.drawDiamond(c: Offset, w: Float, color: Color, stroke: Float? = null, alpha: Float = 1f) {
    val p = diamond(c, w)
    if (stroke == null) drawPath(p, color, alpha = alpha) else drawPath(p, color, alpha = alpha, style = Stroke(width = stroke))
}

/** A raised land block: top diamond plus two side faces. */
private fun DrawScope.drawBlock(geo: IsoGeometry, tile: WorldTile, odd: Boolean, t: Float, burn: Float = 0f) {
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
    drawPath(left, lerp(if (sand) IsoColors.sandL else IsoColors.dirtL, IsoColors.burntL, burn))
    drawPath(right, lerp(if (sand) IsoColors.sandR else IsoColors.dirtR, IsoColors.burntR, burn))
    // a strip of grass over the dirt sides (burned away by fire)
    if (!sand && burn < 1f) {
        val lip = e * 0.28f
        drawPath(Path().apply {
            moveTo(c.x - w / 2f, c.y); lineTo(c.x, c.y + w / 4f); lineTo(c.x, c.y + w / 4f + lip); lineTo(c.x - w / 2f, c.y + lip); close()
        }, IsoColors.top(tile.terrain, true).copy(alpha = 0.9f * (1f - burn)))
        drawPath(Path().apply {
            moveTo(c.x, c.y + w / 4f); lineTo(c.x + w / 2f, c.y); lineTo(c.x + w / 2f, c.y + lip); lineTo(c.x, c.y + w / 4f + lip); close()
        }, IsoColors.top(tile.terrain, false).copy(alpha = 0.75f * (1f - burn)))
    }

    if (burn >= 1f) {
        drawBurntTop(c, w, tile, odd, t)
        return
    }
    drawDiamond(c, w, IsoColors.top(tile.terrain, odd))
    if (burn > 0f) {
        // Catching fire: decorations stay visible under a browning top.
        drawTerrainDetail(c, w, tile)
        drawDiamond(c, w, if (odd) IsoColors.burntTopOdd else IsoColors.burntTop, alpha = burn)
        return
    }
    drawTerrainDetail(c, w, tile)
}

/** Scorched land: brown earth, char specks and one faint ember. */
private fun DrawScope.drawBurntTop(c: Offset, w: Float, tile: WorldTile, odd: Boolean, t: Float) {
    drawDiamond(c, w, if (odd) IsoColors.burntTopOdd else IsoColors.burntTop)
    for (k in 0 until 4) {
        val ox = ((tile.x * 5 + tile.y * 3 + k * 4) % 7 - 3) * w / 14f
        val oy = ((tile.x * 7 + tile.y * 11 + k * 3) % 5 - 2) * w / 24f
        drawRect(IsoColors.char, Offset(c.x + ox, c.y + oy), Size(w / 14f, w / 22f), alpha = 0.7f)
    }
    val glow = if (((t * 2 + tile.x * 0.3f + tile.y * 0.17f) % 1f) > 0.7f) 0.9f else 0.25f
    drawRect(IsoColors.ember, Offset(c.x + ((tile.x * 3 + tile.y) % 5 - 2) * w / 16f, c.y), Size(w / 20f, w / 20f), alpha = glow)
}

private fun DrawScope.drawTerrainDetail(c: Offset, w: Float, tile: WorldTile) {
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

private fun DrawScope.drawHpEffects(geo: IsoGeometry, buildings: List<PlacedBuilding>, tiles: List<WorldTile>, hp: Int, maxHp: Int, t: Float) {
    val w = geo.w
    val hut = buildings.firstOrNull { it.type == BuildingType.HUT }
    if (HpRules.smoking(hp, maxHp) && hut != null) {
        val c = geo.center(hut.x, hut.y, geo.ownedElev)
        for (k in 0 until 3) {
            val phase = (t + k / 3f) % 1f
            val s = w * (0.08f + phase * 0.12f)
            drawRect(Color(0xFF9E9E9E), Offset(c.x + w * 0.15f + phase * w * 0.1f - s / 2, c.y - w * 0.8f - phase * w), Size(s, s), alpha = (1f - phase) * 0.8f)
        }
    }
    if (HpRules.onFire(hp, maxHp)) {
        tiles.filter { it.owned && !it.damaged }.filterIndexed { i, _ -> i % 17 == 5 }.take(3).forEachIndexed { i, tile ->
            val c = geo.center(tile.x, tile.y, geo.ownedElev)
            val flick = if (((t * 4 + i * 0.3f) % 1f) > 0.5f) 1f else 0f
            drawRect(Color(0xFFFF5722), Offset(c.x - w * 0.12f, c.y - w * (0.3f + 0.05f * flick)), Size(w * 0.24f, w * (0.3f + 0.05f * flick)))
            drawRect(Color(0xFFFFC107), Offset(c.x - w * 0.06f, c.y - w * (0.18f + 0.04f * flick)), Size(w * 0.12f, w * (0.18f + 0.04f * flick)))
        }
    }
}
