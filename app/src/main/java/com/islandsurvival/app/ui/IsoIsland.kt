package com.islandsurvival.app.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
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
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import com.islandsurvival.app.domain.BuildingCategory
import com.islandsurvival.app.domain.BuildingType
import com.islandsurvival.app.domain.DayPhase
import com.islandsurvival.app.domain.EconomyRules
import com.islandsurvival.app.domain.HpRules
import com.islandsurvival.app.domain.IslandRules
import com.islandsurvival.app.domain.PlacedBuilding
import com.islandsurvival.app.domain.Terrain
import com.islandsurvival.app.domain.Tile
import com.islandsurvival.app.domain.World
import com.islandsurvival.app.domain.WorldTile
import com.islandsurvival.app.domain.isFloor
import com.islandsurvival.app.domain.isAnimal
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

    /** Where the camera would be to put tile ([x], [y]) (tile units) in the middle of the screen at today's zoom. */
    fun panFor(x: Float, y: Float): Offset {
        val w = viewport.width / VIEW_TILES
        val s = if (scale == 0f) DEFAULT_SCALE else scale
        val focus = Offset((x - y) * w / 2f, (x + y) * w / 4f - w * 0.22f)
        return Offset(viewport.width / 2f, viewport.height / 2f) - focus * s
    }

    /** When the zoom last changed (System.nanoTime); not state, so it never recomposes. */
    var lastZoomNanos = 0L
        private set

    /** The zoom is still changing (a pinch in progress, or a button tap just now). */
    fun zooming(now: Long = System.nanoTime()): Boolean = now - lastZoomNanos < ZOOM_SETTLE_NANOS

    fun zoomBy(factor: Float, centroid: Offset = Offset(viewport.width / 2f, viewport.height / 2f)) {
        if (scale == 0f) return
        if (factor != 1f) lastZoomNanos = System.nanoTime()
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
        /** How long the zoom has to rest before the map is re-drawn sharp at the new zoom. */
        const val ZOOM_SETTLE_NANOS = 250_000_000L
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
        Terrain.BAMBOO -> if (odd) Color(0xFF6E9E3A) else Color(0xFF78A942)
        Terrain.ROCKY -> if (odd) Color(0xFF9E9A88) else Color(0xFFA8A491)
        Terrain.FLOWERS -> if (odd) Color(0xFF8FC45A) else Color(0xFF99CD62)
        Terrain.MUSHROOM -> if (odd) Color(0xFF6F9B43) else Color(0xFF79A54A)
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
    /** Islanders and animals walking around (a big enough island has them). */
    walkers: List<WalkerSprite> = emptyList(),
    /** Land the walkers keep to (the player's island when a neighbour's is on the same map); null: all of it. */
    walkArea: Set<Tile>? = null,
    /** Build mode: long-press and drag places this bag building where the finger is let go. */
    dragPlaceType: BuildingType? = null,
    onDragPlace: ((Int, Int) -> Unit)? = null,
    /** Build mode: long-press a building and drag it somewhere else. */
    onDragMove: ((PlacedBuilding, Int, Int) -> Unit)? = null,
) {
    val size = camera.viewport
    val tapHandler by rememberUpdatedState(onTileTap)
    val currentMode by rememberUpdatedState(mode)
    val currentFrontier by rememberUpdatedState(frontier)
    val ownedSet = remember(world) { world.filter { it.owned }.map { it.tile }.toSet() }
    val currentOwned by rememberUpdatedState(ownedSet)
    val currentPlaceType by rememberUpdatedState(dragPlaceType)
    val currentOnPlace by rememberUpdatedState(onDragPlace)
    val currentOnMove by rememberUpdatedState(onDragMove)
    val currentBuildings by rememberUpdatedState(buildings)
    /** What is being dragged and where it would go now (drawn see-through under the finger). */
    var ghost by remember { mutableStateOf<DragGhost?>(null) }

    val geo = remember(size) { IsoGeometry(if (size.width == 0) 1f else size.width / IsoCameraState.VIEW_TILES) }

    // The camera is read only while drawing, so panning and zooming redraw the map without
    // recomposing it.
    LaunchedEffect(size) { if (camera.scale == 0f && size.width > 0) camera.reset() }
    val context = androidx.compose.ui.platform.LocalContext.current
    val cacheMaxPx = remember { MapCache.maxSidePx(context) }

    // Animation clocks are read only while drawing, so a frame redraws the map without
    // recomposing it.
    val tState = rememberInfiniteTransition(label = "iso").animateFloat(
        0f, 1f, infiniteRepeatable(tween(2600, easing = LinearEasing), RepeatMode.Restart), label = "t",
    )
    // A slow clock for clouds, mist and birds drifting across the sky.
    // The sea's own slow clock: everything on it turns a whole number of times per loop, so the
    // restart is invisible and the water just keeps flowing.
    val seaState = rememberInfiniteTransition(label = "sea").animateFloat(
        0f, 1f, infiniteRepeatable(tween(SEA_LOOP_MS, easing = LinearEasing), RepeatMode.Restart), label = "s",
    )
    val driftState = rememberInfiniteTransition(label = "drift").animateFloat(
        0f, 1f, infiniteRepeatable(tween(90_000, easing = LinearEasing), RepeatMode.Restart), label = "d",
    )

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
    // A tile can hold a floor (drawn flat on it) and one thing standing on top.
    val floorByTile = remember(buildings) { buildings.filter { it.type.isFloor }.associateBy { Tile(it.x, it.y) } }
    // Every tile a standing building covers (a big one covers 2×2) → that building.
    val byTile = remember(buildings) {
        buildings.filter { !it.type.isFloor }.flatMap { b -> b.tiles.map { it to b } }.toMap()
    }
    // Standing buildings back to front, by the front-most tile they cover.
    val standingOrder = remember(buildings) {
        buildings.filter { !it.type.isFloor }
            .sortedWith(compareBy({ it.x + it.y + 2 * (it.type.size - 1) }, { it.x + it.type.size - 1 }))
    }

    // Walkers: each has a short route over free land and walks it there and back.
    // Animals walk instead of standing on their tile, except in build mode (to move or remove them).
    val showAnimals = mode == IsoMode.BUILD
    val standing = remember(byTile) { byTile.filterValues { !it.type.isAnimal } }
    val freeTiles = remember(world, standing, walkArea) { world.filter { it.owned && !it.damaged && (walkArea == null || it.tile in walkArea) }.map { it.tile }.toSet() - standing.keys }
    val routes = remember(freeTiles, walkers) {
        // Seeded by who it is, not where in the list, so nobody jumps when someone goes home.
        // An islander's walk starts at their front door.
        walkers.map { w ->
            val start = w.home ?: w.house?.let { com.islandsurvival.app.domain.WalkerRules.door(it, freeTiles) }
            w to com.islandsurvival.app.domain.WalkerRules.route(freeTiles, w.id.hashCode() * 31, start = start)
        }.filter { it.second.isNotEmpty() }
    }
    // Islanders coming out and going home (0.60.17): who stepped out of their door while the map
    // was showing (and when), and who is walking back to it. Plain maps, read while drawing.
    val doors = remember { DoorWalks() }
    LaunchedEffect(routes) { doors.update(routes, System.currentTimeMillis(), animate) }
    val walkState = rememberInfiniteTransition(label = "walk").animateFloat(
        0f, 1f, infiniteRepeatable(tween(WALK_LOOP_MS, easing = LinearEasing), RepeatMode.Restart), label = "w",
    )

    // Performance: land, floors and buildings only change when the island does, so they are
    // recorded once into a layer and replayed every frame; only the moving bits are drawn live.
    val staticLayer = rememberGraphicsLayer()
    val recorded = remember { arrayOfNulls<Any>(7) }
    val damagedTiles = remember(sorted) { sorted.filter { it.owned && it.damaged } }
    val fireSpots = remember(sorted) {
        sorted.filter { it.owned && !it.damaged }.sortedBy { ((it.x * 73_856_093) xor (it.y * 19_349_663)) and 0xFFFF }.take(4)
    }
    val hut = remember(buildings) { buildings.firstOrNull { it.type == BuildingType.HUT } }
    val lights = remember(buildings) { buildings.filter { BuildingCategory.of(it.type) == BuildingCategory.LIGHT } }
    // 0.84.0: lighthouses light up at night too, with a turning beam.
    val beacons = remember(buildings) { buildings.filter { it.type in LighthouseLamps.AT } }
    val ringTiles = remember(sorted) { sorted.filter { !it.owned } }
    // Where the recorded content sits in world space (buildings stand up to a tile above their tile).
    val bounds = remember(sorted, geo) {
        if (sorted.isEmpty()) {
            androidx.compose.ui.geometry.Rect(0f, 0f, 1f, 1f)
        } else {
            val cs = sorted.map { geo.center(it.x, it.y, 0f) }
            androidx.compose.ui.geometry.Rect(
                cs.minOf { it.x } - geo.w, cs.minOf { it.y } - geo.ownedElev - geo.w * 1.6f,
                cs.maxOf { it.x } + geo.w, cs.maxOf { it.y } + geo.ownedElev + geo.w,
            )
        }
    }

    /** One standing building on its tile. */
    /** The centre of an n×n footprint whose top tile is (x, y), on the raised land. */
    fun footCenter(x: Int, y: Int, n: Int): Offset {
        val fx = x + (n - 1) / 2f
        val fy = y + (n - 1) / 2f
        return Offset((fx - fy) * geo.w / 2f, (fx + fy) * geo.w / 4f - geo.ownedElev)
    }

    /** A [type] standing at (x, y): one tile, or a big one drawn twice as large over its 2×2 tiles. */
    fun DrawScope.drawStanding(type: BuildingType, x: Int, y: Int) {
        val n = type.size
        val c = footCenter(x, y, n)
        val s = geo.w * 0.95f * n
        with(Sprites) { drawSprite(type, Offset(c.x - s / 2f, c.y + geo.w / 8f * n - s), s) }
    }

    fun DrawScope.drawBuilding(b: PlacedBuilding) = drawStanding(b.type, b.x, b.y)

    /** Land, floors, the build grid, claimable tiles and buildings ([burnAt] for the wildfire). */
    fun DrawScope.drawLand(
        burnAt: (WorldTile) -> Float?,
        liveT: Float,
        strokeScale: Float,
        /** Only tiles whose centre falls in here (world space); null = all of them. */
        visible: androidx.compose.ui.geometry.Rect? = null,
    ) {
        for (tile in sorted) {
            if (visible != null && !visible.contains(geo.center(tile.x, tile.y, 0f))) continue
            val odd = (tile.x + tile.y) % 2 != 0
            if (tile.owned) {
                val local = burnAt(tile)
                val burn = if (tile.damaged) (local ?: 1f).coerceIn(0f, 1f) else 0f
                drawBlock(geo, tile, odd, liveT, burn)
                floorByTile[tile.tile]?.let { f ->
                    val c = geo.center(tile.x, tile.y, geo.ownedElev)
                    with(FloorTextures) { drawFloor(f.type, c, geo.w) }
                    if (burn > 0f) drawDiamond(c, geo.w, if (odd) IsoColors.burntTopOdd else IsoColors.burntTop, alpha = 0.75f * burn)
                    if (f.id == highlightId && byTile[tile.tile] == null) drawDiamond(c, geo.w, Color(0xFFFFEB3B), stroke = 3f / strokeScale)
                }
                if (mode == IsoMode.BUILD) {
                    drawDiamond(geo.center(tile.x, tile.y, geo.ownedElev), geo.w, Color.White.copy(alpha = 0.22f), stroke = 1.2f / strokeScale)
                }
            } else {
                // A claimable tile next to the territory (expand mode only); its pulse is drawn live.
                val c = geo.center(tile.x, tile.y, 0f)
                drawDiamond(c, geo.w, IsoColors.top(tile.terrain, odd).copy(alpha = 0.78f))
                drawDiamond(c, geo.w, Color.White.copy(alpha = 0.08f), stroke = 1f / strokeScale)
                drawFlag(c, geo.w)
            }
        }
        // Then everything standing, back to front, on top of all the ground: a tile drawn later
        // can no longer paint its ground over the lower part of a building beside it.
        for (b in standingOrder) {
            if (!showAnimals && b.type.isAnimal) continue
            if (visible != null && b.tiles.none { visible.contains(geo.center(it.x, it.y, 0f)) }) continue
            if (b.id == highlightId) b.tiles.forEach { drawDiamond(geo.center(it.x, it.y, geo.ownedElev), geo.w, Color(0xFFFFEB3B), stroke = 3f / strokeScale) }
            // Buildings face the viewer; fences run along the tile edges (Sprites.drawSprite).
            drawBuilding(b)
        }
    }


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
            }
            // Build mode: long-press, then drag a building (or the picked bag building) to a tile.
            // Last in the chain, so it sees the moves first and keeps the map from panning.
            .pointerInput(Unit) {
                fun tileAt(p: Offset): Tile {
                    val wp = (p - camera.pan) / camera.scale
                    val raised = geo.tileAt(wp, geo.ownedElev)
                    return if (raised in currentOwned) raised else geo.tileAt(wp, 0f)
                }
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    if (currentMode != IsoMode.BUILD) return@awaitEachGesture
                    val held = awaitLongPressOrCancellation(down.id) ?: return@awaitEachGesture
                    val start = tileAt(held.position)
                    val here = currentBuildings.filter { it.covers(start.x, start.y) }
                        .minByOrNull { if (it.type.isFloor) 1 else 0 }
                    val picked = when {
                        here != null && currentOnMove != null -> DragGhost(here.type, start, here)
                        currentPlaceType != null && start in currentOwned -> DragGhost(currentPlaceType!!, start, null)
                        else -> null
                    } ?: return@awaitEachGesture
                    ghost = picked
                    held.consume()
                    while (true) {
                        val event = awaitPointerEvent()
                        if (event.changes.size > 1) break // a second finger: zooming, not dragging
                        val change = event.changes.first()
                        if (!change.pressed) {
                            val to = ghost?.tile ?: break
                            val moving = picked.moving
                            if (moving != null) {
                                if (to.x != moving.x || to.y != moving.y) currentOnMove?.invoke(moving, to.x, to.y)
                            } else {
                                currentOnPlace?.invoke(to.x, to.y)
                            }
                            change.consume()
                            break
                        }
                        change.consume()
                        ghost = picked.copy(tile = tileAt(change.position))
                    }
                    ghost = null
                }
            },
    ) {
        val t = if (animate) tState.value else 0.25f // reduced motion: a still frame
        val drift = if (animate) driftState.value else 0.3f
        val walkT = if (animate) walkState.value else 0.2f
        val fireP = if (fire != null && animate) fireProgress.value else 1f
        val sea = if (animate) seaState.value else 0.3f
        val scale = camera.scale
        val pan = camera.pan
        drawSeaColour(phase)
        if (scale == 0f) return@Canvas
        // The swells and foam stay put on screen (0.80.0): dragging moves the islands, not the sea.
        drawSeaPattern(sea, phase, Offset.Zero, this@Canvas.size, this@Canvas.size)
        // Sun, moon, clouds, birds and stars are far away: drawn under the island, so zooming in
        // makes the land cover them instead of the sky lying on the ground.
        drawPhaseScenery(phase, t, drift, sky = true)
        // The part of the world on screen, with room for buildings standing above their tile.
        val view = androidx.compose.ui.geometry.Rect(
            (0f - pan.x) / scale - geo.w * 1.5f, (0f - pan.y) / scale - geo.w * 1.5f,
            (this.size.width - pan.x) / scale + geo.w * 1.5f, (this.size.height - pan.y) / scale + geo.w * 2.5f,
        )
        withTransform({
            translate(pan.x, pan.y)
            scale(scale, scale, pivot = Offset.Zero)
        }) {
            val burning = ignite.isNotEmpty() && fireP < 1f
            if (burning) {
                // A wildfire sweeping across: tiles change every frame, so draw them live.
                drawLand({ tile -> ignite[tile.tile]?.let { (fireP - it) / FIRE_BURN } }, t, scale, view)
                for (tile in sorted) {
                    val local = ignite[tile.tile]?.let { (fireP - it) / FIRE_BURN } ?: continue
                    drawWildfire(geo, tile, local, t)
                }
            } else {
                // The still island is rasterised once into a texture at a resolution close to
                // the zoom (in steps of √2) and only re-drawn when the island or the zoom step
                // changes; every other frame just blits it. Zoomed in past what fits in a
                // texture, the tiles on screen (few at that zoom) are drawn directly instead.
                val wanted = MapCache.resolution(scale, bounds.width, bounds.height, cacheMaxPx)
                // While a pinch is still going, keep scaling the picture already made rather than
                // re-drawing the whole island mid-gesture (that cost a dropped frame at every
                // zoom step); it is re-drawn sharp once the zoom rests.
                val made = recorded[6] as? Float
                val sameIsland = recorded[0] === sorted && recorded[1] === floorByTile && recorded[2] === byTile &&
                    recorded[3] == mode && recorded[4] == highlightId && recorded[5] === geo
                val res = if (camera.zooming() && made != null && sameIsland) made else wanted
                if (res != null) {
                    val key = arrayOf<Any?>(sorted, floorByTile, byTile, mode, highlightId, geo, res)
                    if ((0 until 7).any { recorded[it] !== key[it] && recorded[it] != key[it] }) {
                        staticLayer.compositingStrategy = androidx.compose.ui.graphics.layer.CompositingStrategy.Offscreen
                        staticLayer.record(
                            this,
                            layoutDirection,
                            IntSize(kotlin.math.ceil(bounds.width * res).toInt().coerceAtLeast(1), kotlin.math.ceil(bounds.height * res).toInt().coerceAtLeast(1)),
                        ) {
                            scale(res, res, pivot = Offset.Zero) {
                                translate(-bounds.left, -bounds.top) { drawLand({ null }, 0.25f, res) }
                            }
                        }
                        key.copyInto(recorded)
                    }
                    translate(bounds.left, bounds.top) {
                        scale(1f / res, 1f / res, pivot = Offset.Zero) { drawLayer(staticLayer) }
                    }
                } else {
                    drawLand({ null }, 0.25f, scale, view)
                }
                // Embers glowing on burnt land.
                for (tile in damagedTiles) drawEmber(geo, tile, t)
            }
            // Walkers, then any building just in front of them again so it still covers them.
            val now = System.currentTimeMillis()
            val placed = (
                routes.map { (w, route) -> w to doors.position(w, route, walkT, now) } +
                    doors.goingHome(now)
                ).sortedBy { (_, p) -> p.first + p.second }
            for ((w, p) in placed) {
                val (fx, fy, right) = p
                val ground = Offset((fx - fy) * geo.w / 2f, (fx + fy) * geo.w / 4f - geo.ownedElev + geo.w * 0.05f)
                val step = ((t * 6f) % 1f) > 0.5f
                val bob = if (step) geo.w * 0.02f else 0f
                drawWalker(if (step) w.frameB else w.frameA, ground.copy(y = ground.y - bob), geo.w * 0.045f, right != w.facesLeft)
                // Anything standing in front (deeper on screen) whose picture reaches the walker
                // covers it: tall houses up to three rows ahead, fences and trees right beside it.
                val wx = kotlin.math.floor(fx).toInt()
                val wy = kotlin.math.floor(fy).toInt()
                val front = LinkedHashSet<PlacedBuilding>()
                for (dx in -3..5) for (dy in -3..5) {
                    val b = standing[Tile(wx + dx, wy + dy)] ?: continue
                    val n = b.type.size
                    // Depth of its front tile; big buildings reach further up and wider.
                    val depth = (b.x + b.y + 2 * (n - 1)) - (fx + fy)
                    val across = kotlin.math.abs((b.x - b.y) - (fx - fy))
                    if (depth > 0f && depth < 3.6f * n && across < 1.5f * n) front += b
                }
                front.sortedWith(compareBy({ it.x + it.y + 2 * (it.type.size - 1) }, { it.x })).forEach { drawBuilding(it) }
            }
            if (ringTiles.isNotEmpty()) {
                val pulse = 0.45f + 0.55f * (if (t < 0.5f) t * 2 else (1 - t) * 2)
                for (tile in ringTiles) {
                    drawDiamond(geo.center(tile.x, tile.y, 0f), geo.w, IslandColors.Sand.copy(alpha = pulse), stroke = 3f / scale)
                }
            }
            // The building being dragged, see-through on the tile under the finger.
            ghost?.let { g ->
                for (t in com.islandsurvival.app.domain.IslandRules.footprint(g.type, g.tile.x, g.tile.y)) {
                    val c = geo.center(t.x, t.y, geo.ownedElev)
                    drawDiamond(c, geo.w, Color.White.copy(alpha = 0.35f))
                    drawDiamond(c, geo.w, Color.White, stroke = 3f / scale)
                }
                val c = footCenter(g.tile.x, g.tile.y, g.type.size)
                val s = geo.w * 0.95f * g.type.size
                drawContext.canvas.saveLayer(androidx.compose.ui.geometry.Rect(c.x - s, c.y - s * 1.5f, c.x + s, c.y + s), androidx.compose.ui.graphics.Paint().apply { alpha = 0.7f })
                drawStanding(g.type, g.tile.x, g.tile.y)
                drawContext.canvas.restore()
            }
            highlightTile?.let { h ->
                val pulse = 0.55f + 0.45f * (if (t < 0.5f) t * 2 else (1 - t) * 2)
                drawDiamond(geo.center(h.x, h.y, geo.ownedElev), geo.w, Color(0xFFFFEB3B).copy(alpha = pulse), stroke = 3f / scale)
            }
            drawHpEffects(geo, hut, fireSpots, hp, maxHp, t)
        }
        // Time of day: each phase has its own light, sky and life over the island.
        drawPhaseScenery(phase, t, drift, sky = false)
        if (phase == DayPhase.NIGHT || phase == DayPhase.LATE_NIGHT) {
            val glowAlpha = if (phase == DayPhase.LATE_NIGHT) 0.55f else 0.45f
            withTransform({
                translate(pan.x, pan.y)
                scale(scale, scale, pivot = Offset.Zero)
            }) {
                for (b in lights) {
                    val c = geo.center(b.x, b.y, geo.ownedElev)
                    val flicker = 0.85f + 0.15f * (if (((t * 3 + b.x * 0.37f) % 1f) > 0.5f) 1f else 0f)
                    drawCircle(Color(0xFFFFE08A), radius = geo.w * 0.7f, center = Offset(c.x, c.y - geo.w * 0.45f), alpha = glowAlpha * 0.35f * flicker)
                    drawCircle(Color(0xFFFFF4C2), radius = geo.w * 0.35f, center = Offset(c.x, c.y - geo.w * 0.5f), alpha = glowAlpha * 0.6f * flicker)
                }
                for (b in beacons) {
                    val c = geo.center(b.x, b.y, geo.ownedElev)
                    val at = LighthouseLamps.AT.getValue(b.type)
                    drawLighthouseBeam(Offset(c.x + at.x * geo.w, c.y + at.y * geo.w), geo.w, t + (b.x * 0.13f + b.y * 0.29f), glowAlpha)
                }
            }
        }
        if (fire != null && fireP < 1f) {
            // The whole view glows orange while the island burns.
            val glow = kotlin.math.sin(fireP * Math.PI).toFloat()
            drawRect(IsoColors.flameOuter, alpha = 0.22f * glow)
        }
    }
}

/** A building being dragged: what it is, the tile under the finger, and (when moving) which one. */
private data class DragGhost(val type: BuildingType, val tile: Tile, val moving: PlacedBuilding?)

/** One there-and-back walk on a route of [com.islandsurvival.app.domain.WalkerRules.ROUTE_STEPS] tiles: about a tile a second. */
internal const val WALK_LOOP_MS = 80_000

/**
 * Islanders stepping out of their house and walking back in (0.60.17). Someone who appears while
 * the map is showing starts at their door ([since]); someone who leaves the walker list turns
 * round and walks back to it at the usual pace ([leaving]), then goes in. Those already out
 * when the map opens are mid-walk, as before.
 */
internal class DoorWalks {
    private class Leaving(val sprite: WalkerSprite, val route: List<com.islandsurvival.app.domain.Tile>, val along: Float, val atMs: Long)

    private var known: Map<String, Pair<WalkerSprite, List<com.islandsurvival.app.domain.Tile>>>? = null
    /** The shared walking clock as last drawn, so someone leaving turns round where they were seen. */
    private var walkT = 0f
    private val since = HashMap<String, Long>()
    private val leaving = HashMap<String, Leaving>()

    /** A walker's usual clock: from when they stepped out, or the shared one. */
    private fun phase(w: WalkerSprite, walkT: Float, now: Long): Float =
        since[w.id]?.let { ((now - it).toFloat() / WALK_LOOP_MS) } ?: (walkT + (w.id.hashCode() and 0xFFFF) / 65_536f)

    fun position(w: WalkerSprite, route: List<com.islandsurvival.app.domain.Tile>, walkT: Float, now: Long): Triple<Float, Float, Boolean> {
        this.walkT = walkT
        return com.islandsurvival.app.domain.WalkerRules.position(route, phase(w, walkT, now))
    }

    /** Islanders still on their way home, where they are now; those who got in are dropped. */
    fun goingHome(now: Long): List<Pair<WalkerSprite, Triple<Float, Float, Boolean>>> {
        if (leaving.isEmpty()) return emptyList()
        val out = ArrayList<Pair<WalkerSprite, Triple<Float, Float, Boolean>>>()
        val it = leaving.values.iterator()
        while (it.hasNext()) {
            val l = it.next()
            val tilesPerMs = 2f * (l.route.size - 1).coerceAtLeast(1) / WALK_LOOP_MS
            val along = l.along - (now - l.atMs) * tilesPerMs
            if (along <= 0f) it.remove() else out += l.sprite to com.islandsurvival.app.domain.WalkerRules.at(l.route, along, forward = false)
        }
        return out
    }

    fun update(routes: List<Pair<WalkerSprite, List<com.islandsurvival.app.domain.Tile>>>, now: Long, animate: Boolean) {
        val next = routes.associate { (w, r) -> w.id to (w to r) }
        val before = known
        known = next
        if (before == null || !animate) return // the map just opened, or no movement wanted
        for ((id, wr) in before) {
            val (w, route) = wr
            if (w.house == null || id in next) continue
            // Gone home: walk back from wherever they were (with the shared clock).
            val along = com.islandsurvival.app.domain.WalkerRules.along(route, phase(w, walkT, now))
            leaving[id] = Leaving(w, route, along, now)
            since -= id
        }
        for ((id, wr) in next) {
            if (wr.first.house == null || id in before) continue
            leaving -= id
            since[id] = now // out of the door just now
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

private fun seaColors(phase: DayPhase): List<Color> = when (phase) {
    DayPhase.DAWN -> listOf(Color(0xFF4A5D9A), Color(0xFF7E86BF), Color(0xFFE9A69B))
    DayPhase.DAY -> IsoColors.sea
    DayPhase.AFTERNOON -> listOf(Color(0xFF1A6FA3), Color(0xFF2F8CBF), Color(0xFF6FB3C8))
    DayPhase.NIGHT -> listOf(Color(0xFF0B2545), Color(0xFF13315C), Color(0xFF1D4E89))
    DayPhase.LATE_NIGHT -> listOf(Color(0xFF040A1C), Color(0xFF0A1633), Color(0xFF0F2244))
}

/** One loop of the sea clock; every motion on the water repeats a whole number of times in it. */
private const val SEA_LOOP_MS = 60_000

/**
 * The sea, flowing: soft swells rolling across, and foam streaks drifting with the current and
 * bobbing on them. [s] is the sea clock (0..1 over [SEA_LOOP_MS]); each motion turns a whole
 * number of times per loop, so it never jumps when the clock starts over.
 */
private fun DrawScope.drawSeaColour(phase: DayPhase) {
    drawRect(Brush.verticalGradient(seaColors(phase)))
}

/**
 * Swells and foam in world space ([view]: the part of the world on screen, [screen]: the canvas
 * size, which sets the size of one repeat of the pattern), so they move and zoom with the island.
 */
private fun DrawScope.drawSeaPattern(s: Float, phase: DayPhase, viewTopLeft: Offset, view: Size, screen: Size) {
    val cellW = screen.width
    val cellH = screen.height
    if (cellW <= 0f || cellH <= 0f) return
    val i0 = kotlin.math.floor(viewTopLeft.x / cellW).toInt()
    val j0 = kotlin.math.floor(viewTopLeft.y / cellH).toInt()
    val i1 = kotlin.math.floor((viewTopLeft.x + view.width) / cellW).toInt()
    val j1 = kotlin.math.floor((viewTopLeft.y + view.height) / cellH).toInt()
    for (i in i0..i1) for (j in j0..j1) {
        translate(i * cellW, j * cellH) { drawSeaCell(s, phase, cellW, cellH) }
    }
}

/**
 * One repeat of the flowing sea: soft swells rolling across, and foam streaks drifting with the
 * current and bobbing on them. [s] is the sea clock (0..1 over [SEA_LOOP_MS]); each motion turns
 * a whole number of times per loop, so it never jumps when the clock starts over.
 */
private fun DrawScope.drawSeaCell(s: Float, phase: DayPhase, w: Float, h: Float) {
    val foamAlpha = when (phase) {
        DayPhase.NIGHT -> 0.2f
        DayPhase.LATE_NIGHT -> 0.12f
        else -> 0.35f
    }
    val px = w / 96f
    val tau = (2 * Math.PI).toFloat()
    // Swells: faint wavy lines rolling sideways, each band at its own pace.
    val swell = Path()
    for (j in 0 until 7) {
        val y0 = h * (j + 0.5f) / 7f
        val laps = 3 + j % 3 // whole turns per loop
        val dir = if (j % 2 == 0) 1f else -1f
        val wave = w / (1.6f + (j % 3) * 0.4f)
        val amp = px * (0.8f + (j % 2) * 0.5f)
        swell.reset()
        var x = 0f
        while (x <= w + px * 4) {
            val y = y0 + amp * kotlin.math.sin(tau * (x / wave + dir * s * laps))
            if (x == 0f) swell.moveTo(x, y) else swell.lineTo(x, y)
            x += px * 4
        }
        drawPath(swell, IsoColors.foam, alpha = foamAlpha * 0.35f, style = Stroke(width = px * 0.5f))
    }
    // Foam: streaks carried by the current (one or two laps a loop), riding the swell.
    val period = w + px * 20
    for (i in 0 until 26) {
        val laps = 1 + i % 2
        val dir = if (i % 2 == 0) 1f else -1f
        val start = (i * 53 % 97) / 97f * period
        val x = ((start + dir * s * laps * period) % period + period) % period - px * 10
        val y0 = (i * 37 % 89) / 89f * h
        val bob = px * 0.9f * kotlin.math.sin(tau * (s * (4 + i % 3) + i * 0.17f))
        val shimmer = 0.75f + 0.25f * kotlin.math.sin(tau * (s * (5 + i % 4) + i * 0.31f))
        drawRect(IsoColors.foam, Offset(x, y0 + bob), Size(px * 5, px * 0.8f), alpha = foamAlpha * shimmer)
    }
}

/**
 * Screen-space light and sky for each phase of the day:
 * 清晨 pink light, a rising sun and drifting morning mist · 白天 bright sun and white clouds ·
 * 下午 warm golden light, a lower sun and seagulls · 夜晚 blue night, a crescent moon and stars ·
 * 深夜 deep dark, a full moon with a halo, many stars and fireflies.
 */
private fun DrawScope.drawPhaseScenery(phase: DayPhase, t: Float, drift: Float, sky: Boolean) {
    val w = size.width
    val h = size.height
    val px = w / 96f
    fun wrap(v: Float) = ((v % 1f) + 1f) % 1f
    when (phase) {
        DayPhase.DAWN -> {
            if (sky) {
                val sun = Offset(w * 0.14f, h * 0.13f)
                drawCircle(Color(0xFFFFC9A3), radius = w * 0.14f, center = sun, alpha = 0.25f)
                drawCircle(Color(0xFFFFB074), radius = w * 0.07f, center = sun, alpha = 0.9f)
                return
            }
            drawRect(Color(0xFFFFB3C7), alpha = 0.10f)
            for (k in 0 until 4) {
                val y = h * (0.5f + k * 0.12f)
                val x = (wrap(drift * (if (k % 2 == 0) 1f else -1f) + k * 0.27f) - 0.5f) * w
                drawRoundRect(Color.White, Offset(x, y), Size(w * 1.2f, h * 0.045f), androidx.compose.ui.geometry.CornerRadius(h * 0.03f), alpha = 0.16f)
            }
            for (i in 0 until 10) {
                val x = (i * 41 % 97) / 97f * w
                val y = h * 0.45f + (i * 23 % 53) / 53f * h * 0.45f
                val tw = if (((t * 2 + i * 0.19f) % 1f) > 0.8f) 0.9f else 0f
                drawRect(Color.White, Offset(x, y), Size(px * 0.6f, px * 0.6f), alpha = tw)
            }
        }
        DayPhase.DAY -> {
            if (!sky) return
            val sun = Offset(w * 0.86f, h * 0.08f)
            drawCircle(Color(0xFFFFF59D), radius = w * 0.16f, center = sun, alpha = 0.18f)
            drawCircle(Color(0xFFFFF176), radius = w * 0.1f, center = sun, alpha = 0.3f)
            drawCircle(Color(0xFFFFEB3B), radius = w * 0.06f, center = sun)
            for (k in 0 until 3) drawCloud(Offset((wrap(drift + k * 0.37f) * 1.4f - 0.2f) * w, h * (0.06f + k * 0.07f)), w * (0.16f + k * 0.03f), Color.White, 0.85f)
        }
        DayPhase.AFTERNOON -> {
            if (!sky) {
                drawRect(Color(0xFFFFB74D), alpha = 0.12f)
                return
            }
            val sun = Offset(w * 0.8f, h * 0.17f)
            drawCircle(Color(0xFFFFCC80), radius = w * 0.15f, center = sun, alpha = 0.22f)
            drawCircle(Color(0xFFFFA726), radius = w * 0.065f, center = sun, alpha = 0.95f)
            for (k in 0 until 2) drawCloud(Offset((wrap(drift * 0.8f + k * 0.5f) * 1.4f - 0.2f) * w, h * (0.07f + k * 0.08f)), w * 0.17f, Color(0xFFFFE0B2), 0.75f)
            for (i in 0 until 3) {
                val x = (1f - wrap(drift * 2f + i * 0.31f)) * w * 1.2f - w * 0.1f
                val y = h * (0.22f + i * 0.05f)
                val flap = if (((t * 2 + i * 0.3f) % 1f) > 0.5f) px * 1.2f else px * 0.4f
                val gull = Path().apply { moveTo(x - px * 2.5f, y - flap); lineTo(x, y); lineTo(x + px * 2.5f, y - flap) }
                drawPath(gull, Color(0xFF4E342E), style = Stroke(width = px * 0.6f))
            }
        }
        DayPhase.NIGHT -> {
            if (!sky) {
                drawRect(Color(0xFF14204A), alpha = 0.32f)
                return
            }
            drawStars(t, 30, 0.35f)
            val moon = Offset(w * 0.84f, h * 0.1f)
            drawCircle(Color(0xFFFFF4C2), radius = w * 0.1f, center = moon, alpha = 0.12f)
            drawCircle(Color(0xFFFFF4C2), radius = w * 0.05f, center = moon)
            drawCircle(Color(0xFF1B2A55), radius = w * 0.045f, center = Offset(moon.x + w * 0.022f, moon.y - w * 0.012f))
        }
        DayPhase.LATE_NIGHT -> {
            if (sky) {
                drawStars(t, 55, 0.5f)
                val moon = Offset(w * 0.18f, h * 0.1f)
            drawCircle(Color(0xFFE3F2FD), radius = w * 0.14f, center = moon, alpha = 0.1f)
            drawCircle(Color(0xFFE3F2FD), radius = w * 0.09f, center = moon, alpha = 0.14f)
            drawCircle(Color(0xFFF5F5F5), radius = w * 0.055f, center = moon)
            drawCircle(Color(0xFFCFD8DC), radius = w * 0.012f, center = Offset(moon.x - w * 0.015f, moon.y - w * 0.01f))
            drawCircle(Color(0xFFCFD8DC), radius = w * 0.008f, center = Offset(moon.x + w * 0.02f, moon.y + w * 0.015f))
                return
            }
            drawRect(Color(0xFF0A1633), alpha = 0.48f)
            // Fireflies float over the island.
            for (i in 0 until 14) {
                val baseX = (i * 37 % 89) / 89f
                val baseY = 0.4f + (i * 53 % 61) / 61f * 0.45f
                val a = (drift * 40f + i * 0.7f) * 6.2832f
                val x = (baseX + kotlin.math.sin(a) * 0.03f) * w
                val y = (baseY + kotlin.math.cos(a * 0.7f) * 0.02f) * h
                val on = if (((t + i * 0.23f) % 1f) > 0.35f) 1f else 0.25f
                drawCircle(Color(0xFFCCFF90), radius = px * 1.6f, center = Offset(x, y), alpha = 0.25f * on)
                drawCircle(Color(0xFFF4FF81), radius = px * 0.6f, center = Offset(x, y), alpha = 0.9f * on)
            }
        }
    }
}

private fun DrawScope.drawStars(t: Float, count: Int, band: Float) {
    val px = size.width / 96f
    for (i in 0 until count) {
        val x = (i * 61 % 97) / 97f * size.width
        val y = (i * 29 % 41) / 41f * size.height * band
        val tw = if (((t * 2 + i * 0.13f) % 1f) > 0.5f) 0.9f else 0.4f
        drawRect(Color(0xFFFFF4C2), Offset(x, y), Size(px * 0.8f, px * 0.8f), alpha = tw)
    }
}

private fun DrawScope.drawCloud(left: Offset, width: Float, color: Color, alpha: Float) {
    val hgt = width * 0.32f
    drawOval(color, Offset(left.x, left.y + hgt * 0.35f), Size(width, hgt * 0.65f), alpha = alpha)
    drawOval(color, Offset(left.x + width * 0.18f, left.y), Size(width * 0.42f, hgt * 0.8f), alpha = alpha)
    drawOval(color, Offset(left.x + width * 0.45f, left.y + hgt * 0.12f), Size(width * 0.38f, hgt * 0.7f), alpha = alpha)
}


private fun DrawScope.drawDiamond(c: Offset, w: Float, color: Color, stroke: Float? = null, alpha: Float = 1f) {
    // Every diamond of a size is the same path: built once, moved into place (no allocation per frame).
    val p = BlockShapes.diamond(w)
    translate(c.x, c.y) {
        if (stroke == null) drawPath(p, color, alpha = alpha) else drawPath(p, color, alpha = alpha, style = Stroke(width = stroke))
    }
}

/**
 * The paths every land block is made of, around the tile's top centre, cached per tile size.
 * Drawing used to build four or five new paths per tile per frame, which on a big island kept
 * the garbage collector busy enough to stutter when zoomed in (where tiles are drawn live).
 */
private class BlockShapes(w: Float, e: Float) {
    val left = Path().apply { moveTo(-w / 2f, 0f); lineTo(0f, w / 4f); lineTo(0f, w / 4f + e); lineTo(-w / 2f, e); close() }
    val right = Path().apply { moveTo(0f, w / 4f); lineTo(w / 2f, 0f); lineTo(w / 2f, e); lineTo(0f, w / 4f + e); close() }
    private val lip = e * 0.28f
    val leftLip = Path().apply { moveTo(-w / 2f, 0f); lineTo(0f, w / 4f); lineTo(0f, w / 4f + lip); lineTo(-w / 2f, lip); close() }
    val rightLip = Path().apply { moveTo(0f, w / 4f); lineTo(w / 2f, 0f); lineTo(w / 2f, lip); lineTo(0f, w / 4f + lip); close() }

    companion object {
        private var last: Pair<Float, BlockShapes>? = null
        private val diamonds = HashMap<Float, Path>()

        fun of(geo: IsoGeometry): BlockShapes {
            last?.let { (w, s) -> if (w == geo.w) return s }
            return BlockShapes(geo.w, geo.ownedElev).also { last = geo.w to it }
        }

        fun diamond(w: Float): Path = diamonds.getOrPut(w) {
            if (diamonds.size > 32) diamonds.clear() // only a handful of sizes are ever used
            Path().apply { moveTo(0f, -w / 4f); lineTo(w / 2f, 0f); lineTo(0f, w / 4f); lineTo(-w / 2f, 0f); close() }
        }
    }
}

/** A raised land block: top diamond plus two side faces. */
private fun DrawScope.drawBlock(geo: IsoGeometry, tile: WorldTile, odd: Boolean, t: Float, burn: Float = 0f) {
    val w = geo.w
    val c = geo.center(tile.x, tile.y, geo.ownedElev)
    val sand = tile.terrain == Terrain.SAND
    // The block's sides are the same shape for every tile: built once, moved into place.
    val shape = BlockShapes.of(geo)
    translate(c.x, c.y) {
        drawPath(shape.left, lerp(if (sand) IsoColors.sandL else IsoColors.dirtL, IsoColors.burntL, burn))
        drawPath(shape.right, lerp(if (sand) IsoColors.sandR else IsoColors.dirtR, IsoColors.burntR, burn))
        // a strip of grass over the dirt sides (burned away by fire)
        if (!sand && burn < 1f) {
            drawPath(shape.leftLip, IsoColors.top(tile.terrain, true).copy(alpha = 0.9f * (1f - burn)))
            drawPath(shape.rightLip, IsoColors.top(tile.terrain, false).copy(alpha = 0.75f * (1f - burn)))
        }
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
}

/** The one ember on burnt land, glowing on and off (drawn every frame over the recorded land). */
private fun DrawScope.drawEmber(geo: IsoGeometry, tile: WorldTile, t: Float) {
    val w = geo.w
    val c = geo.center(tile.x, tile.y, geo.ownedElev)
    val glow = if (((t * 2 + tile.x * 0.3f + tile.y * 0.17f) % 1f) > 0.7f) 0.9f else 0.25f
    drawRect(IsoColors.ember, Offset(c.x + ((tile.x * 3 + tile.y) % 5 - 2) * w / 16f, c.y), Size(w / 20f, w / 20f), alpha = glow)
}

/** Tiles in front of a walker, whose buildings can cover it. */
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
        Terrain.BAMBOO -> {
            // A few green stalks with joints.
            for (k in 0 until 3) {
                val x = c.x + (k - 1) * w * 0.11f + ((tile.x + k) % 3 - 1) * w / 40f
                val h = w * (0.28f + ((tile.y + k) % 3) * 0.05f)
                drawRect(Color(0xFF7CB342), Offset(x, c.y - h), Size(w / 28f, h))
                drawRect(Color(0xFF33691E), Offset(x, c.y - h * 0.55f), Size(w / 28f, w / 70f))
                drawRect(Color(0xFF9CCC65), Offset(x + w / 28f, c.y - h), Size(w / 22f, w / 60f))
            }
        }
        Terrain.ROCKY -> {
            drawOval(Color(0xFF8D8A7A), Offset(c.x - w * 0.18f, c.y - w * 0.06f), Size(w * 0.16f, w * 0.09f))
            drawOval(Color(0xFFBDB9A6), Offset(c.x + w * 0.04f, c.y - w * 0.02f), Size(w * 0.12f, w * 0.07f))
            drawOval(Color(0xFF77746A), Offset(c.x - w * 0.02f, c.y + w * 0.05f), Size(w * 0.08f, w * 0.05f))
        }
        Terrain.FLOWERS -> {
            val petals = listOf(Color(0xFFE53935), Color(0xFFFFEB3B), Color(0xFFAB47BC), Color(0xFFFF8A65), Color.White)
            for (k in 0 until 7) {
                val ox = ((tile.x * 5 + k * 7) % 9 - 4) * w / 20f
                val oy = ((tile.y * 3 + k * 5) % 7 - 3) * w / 32f
                // floorMod: land west of the start has a negative x, and % would give a negative index.
                drawRect(petals[Math.floorMod(k + tile.x, petals.size)], Offset(c.x + ox, c.y + oy), Size(w / 18f, w / 18f))
            }
        }
        Terrain.MUSHROOM -> {
            for (k in 0 until 2) {
                val base = Offset(c.x + (k * 2 - 1) * w * 0.1f, c.y + (k - 0.5f) * w * 0.05f)
                drawRect(Color(0xFFFFF3E0), Offset(base.x - w / 60f, base.y - w * 0.07f), Size(w / 30f, w * 0.07f))
                drawOval(if (k == 0) Color(0xFFE53935) else Color(0xFFFF8F00), Offset(base.x - w * 0.05f, base.y - w * 0.11f), Size(w * 0.1f, w * 0.06f))
                drawRect(Color.White, Offset(base.x - w / 50f, base.y - w * 0.1f), Size(w / 50f, w / 50f))
            }
        }
    }
}

private fun DrawScope.drawPine(base: Offset, h: Float) {
    drawRect(Color(0xFF5D3A1A), Offset(base.x - h * 0.06f, base.y - h * 0.18f), Size(h * 0.12f, h * 0.2f))
    translate(base.x, base.y) { drawPath(pineCrowns.getOrPut(h) {
        if (pineCrowns.size > 32) pineCrowns.clear()
        Path().apply { moveTo(0f, -h); lineTo(h * 0.32f, -h * 0.15f); lineTo(-h * 0.32f, -h * 0.15f); close() }
    }, Color(0xFF2E7D32)) }
}

/** Pine crowns by height, built once (forest tiles have two each). */
private val pineCrowns = HashMap<Float, Path>()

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

private fun DrawScope.drawHpEffects(geo: IsoGeometry, hut: PlacedBuilding?, fireSpots: List<WorldTile>, hp: Int, maxHp: Int, t: Float) {
    val w = geo.w
    if (HpRules.smoking(hp, maxHp) && hut != null) {
        // Soft puffs from the chimney: they swell, drift right and fade.
        val c = geo.center(hut.x, hut.y, geo.ownedElev)
        for (k in 0 until 4) {
            val phase = (t + k / 4f) % 1f
            val r = w * (0.05f + phase * 0.09f)
            val x = c.x + w * 0.16f + phase * w * 0.14f + kotlin.math.sin((phase + k) * 6f) * w * 0.02f
            val y = c.y - w * 0.78f - phase * w * 0.9f
            drawCircle(Color(0xFF8E8E8E), radius = r, center = Offset(x, y), alpha = (1f - phase) * 0.7f)
            drawCircle(Color(0xFFBDBDBD), radius = r * 0.55f, center = Offset(x - r * 0.25f, y - r * 0.25f), alpha = (1f - phase) * 0.5f)
        }
    }
    if (HpRules.onFire(hp, maxHp)) {
        // Small fires: more of them the lower the HP (1 just under the line, up to 4 near 0).
        val ratio = hp.toFloat() / maxHp.coerceAtLeast(1)
        val count = (1 + ((com.islandsurvival.app.domain.EconomyRules.HP_FIRE_PERCENT / 100f - ratio) / 0.05f).toInt()).coerceIn(1, 4)
        fireSpots
            .take(count)
            .forEachIndexed { i, tile -> drawSmallFire(geo.center(tile.x, tile.y, geo.ownedElev), w, t, i) }
    }
}

/**
 * A pixel campfire: two logs, five flame columns that each flicker on their own, a warm glow on
 * the ground, embers rising and a wisp of smoke. [t] loops 0..1, so every motion uses whole
 * multiples of it and the loop is seamless.
 */
private fun DrawScope.drawSmallFire(c: Offset, w: Float, t: Float, seed: Int) {
    val px = w / 18f
    val tau = (2 * Math.PI).toFloat()
    // Glow on the ground
    val glow = 0.22f + 0.08f * kotlin.math.sin(tau * (t * 3 + seed * 0.29f))
    drawOval(IsoColors.flameMid, Offset(c.x - w * 0.3f, c.y - w * 0.11f), Size(w * 0.6f, w * 0.22f), alpha = glow)
    // Logs
    drawRect(Color(0xFF5D3A1A), Offset(c.x - px * 4f, c.y - px), Size(px * 8f, px * 1.4f))
    drawRect(Color(0xFF7A4F2B), Offset(c.x - px * 3f, c.y - px * 2f), Size(px * 6f, px * 1.2f))
    // Flames: five columns, the middle tallest
    val base = floatArrayOf(3f, 6f, 9f, 6f, 3f)
    for (col in 0 until 5) {
        val wave = kotlin.math.sin(tau * (t * 2 + col * 0.21f + seed * 0.37f))
        val h = kotlin.math.round(base[col] * (0.8f + 0.25f * wave)).coerceAtLeast(1f)
        val x = c.x + (col - 2.5f) * px
        val bottom = c.y - px * 1.6f
        drawRect(IsoColors.flameOuter, Offset(x, bottom - h * px), Size(px + 0.5f, h * px))
        if (col in 1..3) {
            val hm = kotlin.math.round(h * 0.7f)
            drawRect(IsoColors.flameMid, Offset(x, bottom - hm * px), Size(px + 0.5f, hm * px))
        }
        if (col == 2) {
            val hc = kotlin.math.round(h * 0.42f)
            drawRect(IsoColors.flameCore, Offset(x, bottom - hc * px), Size(px + 0.5f, hc * px))
        }
    }
    // A flame tip that breaks off now and then
    val tip = (t * 3 + seed * 0.4f) % 1f
    if (tip < 0.5f) {
        drawRect(IsoColors.flameMid, Offset(c.x - px * 0.5f, c.y - px * (12f + tip * 6f)), Size(px, px), alpha = 1f - tip * 2f)
    }
    // Embers
    for (k in 0 until 3) {
        val ph = (t * 2 + k / 3f + seed * 0.23f) % 1f
        val x = c.x + kotlin.math.sin(tau * (ph + k * 0.3f)) * w * 0.07f
        val y = c.y - px * 8f - ph * w * 0.55f
        drawRect(if (k % 2 == 0) IsoColors.flameCore else IsoColors.flameMid, Offset(x, y), Size(px * 0.8f, px * 0.8f), alpha = 1f - ph)
    }
    // Smoke
    for (k in 0 until 2) {
        val ph = (t + k * 0.5f + seed * 0.31f) % 1f
        drawCircle(
            IsoColors.smoke,
            radius = w * (0.035f + 0.06f * ph),
            center = Offset(c.x + ph * w * 0.1f, c.y - w * (0.62f + ph * 0.5f)),
            alpha = (1f - ph) * 0.4f,
        )
    }
}

/** How big the cached picture of the island may get, and at which resolution to draw it. */
internal object MapCache {
    /** Longest side of the cached texture: 4096 px, 2048 on phones Android calls low on memory. */
    fun maxSidePx(context: android.content.Context): Int {
        val am = context.getSystemService(android.app.ActivityManager::class.java)
        return if (am?.isLowRamDevice == true) 2048 else 4096
    }

    /**
     * The zoom the island is rasterised at for [scale]: the nearest step of √2, so zooming
     * re-draws it only now and then. Null when the island at that zoom would not fit in
     * [maxSidePx] (or in about 10 M pixels): then the tiles on screen are drawn directly.
     */
    fun resolution(scale: Float, worldW: Float, worldH: Float, maxSidePx: Int): Float? {
        if (scale <= 0f || worldW <= 0f || worldH <= 0f) return null
        val step = kotlin.math.round(kotlin.math.ln(scale) / kotlin.math.ln(SQRT2))
        val res = Math.pow(SQRT2.toDouble(), step.toDouble()).toFloat()
        val w = worldW * res
        val h = worldH * res
        return if (w <= maxSidePx && h <= maxSidePx && w * h <= MAX_PIXELS) res else null
    }

    private const val SQRT2 = 1.4142135f
    // About 40 MB of texture: a 31×31 island at the default zoom on a 1080-px phone (4060×2200) fits.
    private const val MAX_PIXELS = 1.0e7f
}

/**
 * Where the lamp sits on each lighthouse's sprite, from the tile's centre in tile widths (the
 * sprite is 0.95 of a tile wide, its foot an eighth of a tile below the centre).
 */
internal object LighthouseLamps {
    val AT: Map<BuildingType, Offset> = mapOf(
        BuildingType.LIGHTHOUSE to Offset(0f, -0.71f),
        BuildingType.WINTER_ICE_LIGHTHOUSE to Offset(-0.04f, -0.59f),
    )
}

/**
 * A lighthouse at night: a warm lamp and a beam turning round it once a loop of [t]. The beam
 * lies on the isometric ground (half as tall as wide), brightest at the lamp.
 */
private fun DrawScope.drawLighthouseBeam(lamp: Offset, w: Float, t: Float, alpha: Float) {
    val turn = ((t % 1f) + 1f) % 1f * 2f * Math.PI.toFloat()
    val reach = w * 3.2f
    val spread = 0.16f
    // Two opposite beams, like a real lens.
    for (k in 0..1) {
        val a = turn + k * Math.PI.toFloat()
        val left = Offset(lamp.x + reach * kotlin.math.cos(a - spread), lamp.y + reach * 0.5f * kotlin.math.sin(a - spread))
        val right = Offset(lamp.x + reach * kotlin.math.cos(a + spread), lamp.y + reach * 0.5f * kotlin.math.sin(a + spread))
        val beam = Path().apply {
            moveTo(lamp.x, lamp.y)
            lineTo(left.x, left.y)
            lineTo(right.x, right.y)
            close()
        }
        // Fades out right at the tip: shorter when the beam points up or down the flattened ground.
        val tip = reach * kotlin.math.sqrt(kotlin.math.cos(a) * kotlin.math.cos(a) + 0.25f * kotlin.math.sin(a) * kotlin.math.sin(a))
        drawPath(
            beam,
            Brush.radialGradient(
                listOf(Color(0xFFFFF4C2).copy(alpha = 0.55f * alpha / 0.45f), Color(0xFFFFE08A).copy(alpha = 0f)),
                center = lamp,
                radius = tip.coerceAtLeast(1f),
            ),
        )
    }
    drawCircle(Color(0xFFFFE08A), radius = w * 0.55f, center = lamp, alpha = alpha * 0.45f)
    drawCircle(Color(0xFFFFFDE8), radius = w * 0.16f, center = lamp, alpha = (alpha * 1.8f).coerceAtMost(1f))
}
