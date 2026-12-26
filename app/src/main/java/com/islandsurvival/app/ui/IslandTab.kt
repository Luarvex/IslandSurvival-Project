package com.islandsurvival.app.ui

import com.islandsurvival.app.domain.tr
import com.islandsurvival.app.domain.isAnimal

import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.RowScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FloatingToolbarDefaults
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.TextButton
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.alpha
import kotlinx.coroutines.launch
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.islandsurvival.app.domain.BuildingCategory
import com.islandsurvival.app.domain.BuildingType
import com.islandsurvival.app.domain.EconomyRules
import com.islandsurvival.app.domain.HungerRules
import com.islandsurvival.app.domain.HpRules
import com.islandsurvival.app.domain.IslandRules
import com.islandsurvival.app.domain.Progression
import com.islandsurvival.app.domain.Territory

/**
 * Island tab: the player's island, and on the same map to its right the neighbours' (摯友, or
 * the NPC 阿潮; 競賽版 0.80.0). Drag over or tap 鄰居 to go there.
 */
@Composable
fun IslandTab(vm: GameViewModel, modifier: Modifier = Modifier, statusBar: androidx.compose.ui.unit.Dp = 0.dp) =
    HomeIsland(vm, modifier.fillMaxSize(), statusBar)

/** A neighbour's island where it sits on the player's map: [index] in [GameViewModel.neighbors], shifted by [off]. */
private data class NeighborOnMap(
    val index: Int,
    val island: com.islandsurvival.app.domain.VisitedIsland,
    val off: com.islandsurvival.app.domain.Tile,
) {
    val tiles: Set<com.islandsurvival.app.domain.Tile> = island.tiles.map { com.islandsurvival.app.domain.Tile(it.x + off.x, it.y + off.y) }.toSet()
}

/** The middle of [tiles], in tile units. */
private fun middle(tiles: Collection<com.islandsurvival.app.domain.Tile>): Pair<Float, Float> =
    if (tiles.isEmpty()) {
        val c = (IslandRules.START_MIN + IslandRules.START_MAX) / 2f
        c to c
    } else {
        (tiles.minOf { it.x } + tiles.maxOf { it.x }) / 2f to (tiles.minOf { it.y } + tiles.maxOf { it.y }) / 2f
    }

/** The player's island: the full-screen 3D map with a HUD; build and expand panels slide up over it. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HomeIsland(vm: GameViewModel, modifier: Modifier = Modifier, statusBar: androidx.compose.ui.unit.Dp = 0.dp) {
    val player by vm.player.collectAsStateWithLifecycle()
    val buildings by vm.buildings.collectAsStateWithLifecycle()
    val world by vm.world.collectAsStateWithLifecycle()
    val damaged by vm.damaged.collectAsStateWithLifecycle()
    val p = player ?: return
    val owned = remember(world) { world.filter { it.owned }.map { it.tile }.toSet() }
    val frontier = remember(owned, damaged) { Territory.frontier(owned, damaged) }
    val blocked = remember(owned, damaged) { Territory.blockedByBurnt(owned, damaged).size }
    val game = LocalGameTokens.current
    val level = Progression.levelFor(p.xp)
    val hungerMax = HungerRules.max(level) + p.hungerCapBonus
    val maxHp = p.maxHp(level)
    val starving = HungerRules.starving(p.hunger, level, p.hungerCapBonus)
    val camera = rememberIsoCamera()
    var phase by remember { mutableStateOf(vm.dayPhase()) }
    LaunchedEffect(Unit) {
        while (true) {
            phase = vm.dayPhase()
            kotlinx.coroutines.delay(60_000)
        }
    }
    val reduced = LocalReducedMotion.current
    // The map draws through this layer too, so 分享 can take a picture of exactly what is shown.
    val mapLayer = rememberGraphicsLayer()
    // The home-screen widgets show the island as last seen here: a picture a few seconds after
    // it settles (not while building), at most once a minute.
    val widgetContext = androidx.compose.ui.platform.LocalContext.current.applicationContext
    val viewing = !vm.buildMode && !vm.expandMode && vm.fertilizing == null
    androidx.compose.runtime.LaunchedEffect(viewing, world, buildings) {
        if (!viewing) return@LaunchedEffect
        kotlinx.coroutines.delay(3_000)
        if (!com.islandsurvival.app.platform.WidgetSnapshot.due()) return@LaunchedEffect
        val bmp = runCatching { mapLayer.toImageBitmap().asAndroidBitmap() }.getOrNull() ?: return@LaunchedEffect
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            runCatching { com.islandsurvival.app.platform.WidgetSnapshot.save(widgetContext, bmp) }
        }
    }
    val sheetIn = if (reduced) EnterTransition.None else slideInVertically { it } + fadeIn()
    val sheetOut = if (reduced) ExitTransition.None else slideOutVertically { it } + fadeOut()

    Box(modifier.fillMaxSize().background(IslandColors.OceanDeep)) {
        // Who is out walking changes through the day: checked once a minute.
        val minute by androidx.compose.runtime.produceState(System.currentTimeMillis() / 60_000) {
            while (true) {
                kotlinx.coroutines.delay(60_000 - System.currentTimeMillis() % 60_000)
                value = System.currentTimeMillis() / 60_000
            }
        }
        val (islandersOut, villagersOut) = remember(owned.size, vm.village.islanders.size, minute) {
            com.islandsurvival.app.domain.WalkerRules.walking(owned.size, vm.village.islanders.size, minute)
        }
        // The neighbours' islands on the same map, to the right of the player's.
        val neighborList = vm.neighbors
        val onMap = remember(owned, vm.neighborIslands, neighborList) {
            val shown = neighborList.withIndex().mapNotNull { (i, n) -> vm.neighborIslands[n.key]?.let { i to it } }
            val offs = com.islandsurvival.app.domain.NeighborMap.offsets(owned, shown.map { it.second })
            shown.mapIndexed { k, (i, isl) -> NeighborOnMap(i, isl, offs[k]) }
        }
        // 0.80.4: one island at a time. The map shows the player's own island, or (after 鄰居 ›)
        // only the neighbour's; the switch happens under a sea crossing, never both at once.
        var shown by remember { mutableStateOf<Int?>(null) }
        val focused = onMap.firstOrNull { it.index == shown }
        // Tests: whether the map is on a friend's island now.
        androidx.compose.runtime.SideEffect { vm.mapOnFriendIsland = shown != null && focused != null }
        val mapWorld = remember(world, focused, shown) {
            if (shown == null || focused == null) world else com.islandsurvival.app.domain.NeighborMap.shiftTiles(focused.island, focused.off)
        }
        val mapBuildings = remember(buildings, focused, shown) {
            if (shown == null || focused == null) buildings else com.islandsurvival.app.domain.NeighborMap.shiftBuildings(focused.island, focused.off, 0)
        }
        // 阿潮 keeps pace with the player.
        if (!com.islandsurvival.app.domain.Exp.on) LaunchedEffect(owned.size, buildings.size, level) { vm.refreshNpcIsland() }
        // The crossing: the sea covers the map, the island is swapped and the camera put on it,
        // then the sea clears.
        val cover = remember { androidx.compose.animation.core.Animatable(0f) }
        val target = vm.neighborIndex
        val targetLoaded = target == null || onMap.any { it.index == target }
        LaunchedEffect(target, targetLoaded) {
            if (target == shown) return@LaunchedEffect
            if (!reduced) cover.animateTo(1f, androidx.compose.animation.core.tween(280))
            if (!targetLoaded) return@LaunchedEffect // waits under the sea until the island arrives
            shown = target
            val (cx, cy) = middle(onMap.firstOrNull { it.index == target }?.tiles ?: owned)
            camera.pan = camera.panFor(cx, cy)
            if (!reduced) {
                kotlinx.coroutines.delay(220)
                cover.animateTo(0f, androidx.compose.animation.core.tween(420))
            }
        }
        // A new island (account reset, a save imported, signed out): the camera goes home to it.
        // 0.82.1: only when the tick changes while the map is up — it used to run again each time
        // the island page came back (e.g. from 拜訪島嶼 on the Friends page) and cancel the trip.
        var homeTickSeen by remember { androidx.compose.runtime.mutableIntStateOf(vm.homeCameraTick) }
        LaunchedEffect(vm.homeCameraTick) {
            if (vm.homeCameraTick == homeTickSeen) return@LaunchedEffect
            homeTickSeen = vm.homeCameraTick
            shown = null
            cover.snapTo(0f)
            val (cx, cy) = middle(owned)
            camera.pan = camera.panFor(cx, cy)
        }
        val mapTap: (Int, Int) -> Unit = { x, y ->
            when {
                // On a neighbour's island only it can be tapped (the sea around it does nothing).
                shown != null -> focused?.takeIf { com.islandsurvival.app.domain.Tile(x, y) in it.tiles }?.let { vm.neighborTap(x - it.off.x, y - it.off.y) }
                vm.buildMode || vm.expandMode || vm.fertilizing != null -> vm.onTileTap(x, y)
                else -> vm.inspectTile(x, y)
            }
        }
        IsoIslandView(
            world = mapWorld,
            buildings = mapBuildings,
            walkArea = owned,
            hp = p.hp,
            maxHp = maxHp,
            highlightTile = vm.repairTarget,
            mode = when {
                vm.expandMode -> IsoMode.EXPAND
                vm.buildMode || vm.fertilizing != null || vm.helpBuilding -> IsoMode.BUILD
                else -> IsoMode.VIEW
            },
            frontier = frontier,
            highlightId = vm.movingId,
            onTileTap = mapTap,
            dragPlaceType = vm.dragPlaceType(),
            onDragPlace = if (vm.buildMode) vm::onTileTap else null,
            onDragMove = if (vm.buildMode) vm::dragMove else null,
            animate = !reduced,
            camera = camera,
            fire = vm.pendingFire,
            phase = phase,
            onFireDone = { vm.pendingFire = null },
            walkers = remember(owned.size, vm.village.islanders, vm.avatar, buildings, vm.buildMode, islandersOut, shown) {
                if (shown != null) return@remember emptyList()
                buildList {
                    // The island owner is always out walking.
                    add(ownerWalker(vm.avatar))
                    // Bought animals walk from where they were placed (in build mode they stand still on it).
                    if (!vm.buildMode) buildings.filter { it.type.isAnimal }.forEach { b -> animalWalker(b)?.let(::add) }
                    // Islanders living in houses take turns going home (never all out at once);
                    // villagers come with the land; at most 15 out with the owner.
                    // Each lives in a house (the i-th islander in the i-th one built) and walks out of
                    // and back into it.
                    val houses = buildings.filter { com.islandsurvival.app.domain.BuildingCategory.of(it.type) == com.islandsurvival.app.domain.BuildingCategory.HOUSE }
                        .sortedBy { it.id }
                    islandersOut.forEach { i ->
                        vm.village.islanders.getOrNull(i)?.let { add(islanderWalker(it.who, houses.getOrNull(i)?.let { h -> com.islandsurvival.app.domain.Tile(h.x, h.y) })) }
                    }
                    repeat(villagersOut) { add(villagerWalker(it)) }
                    com.islandsurvival.app.domain.WalkerRules.critters(owned.size).forEach { add(critterWalker(it)) }
                }
            },
            modifier = Modifier
                .fillMaxSize()
                .drawWithContent {
                    mapLayer.record { this@drawWithContent.drawContent() }
                    drawLayer(mapLayer)
                }
                .testTag("island-map"),
        )
        // 天氣 (0.82.4): the chosen city's weather over the map; taps go through to it.
        WeatherLayer(vm.weather, animate = !reduced)
        // 1.0.15: fireworks all of 2027-01-01 (not under the 2027 animation, which has its own);
        // taps go through to the map.
        FireworksLayer(vm.newYearFireworks && !vm.newYearOpen, animate = !reduced)
        // The tour's place step points at a free tile near the middle (0.80.9). The mark has no
        // tap handling of its own, so a tap on it lands on the map underneath.
        if (shown == null && vm.buildMode && vm.coach()?.key == "tile") {
            val free = remember(owned, buildings, damaged) { freeTileFor(com.islandsurvival.app.domain.BuildingType.PALM, owned, buildings, damaged) }
            val w = camera.viewport.width / IsoCameraState.VIEW_TILES
            if (free != null && camera.scale > 0f && w > 0f) {
                // The middle of the tile's top (IsoGeometry.center, on raised land).
                val mid = androidx.compose.ui.geometry.Offset((free.x - free.y) * w / 2f, (free.x + free.y) * w / 4f - w * 0.22f)
                val c = camera.pan + mid * camera.scale
                val tw = w * camera.scale
                val d = androidx.compose.ui.platform.LocalDensity.current
                Box(
                    Modifier
                        .offset { androidx.compose.ui.unit.IntOffset((c.x - tw / 2f).toInt(), (c.y - tw / 4f).toInt()) }
                        .size(with(d) { tw.toDp() }, with(d) { (tw / 2f).toDp() })
                        .coachMark("tile"),
                )
            }
        }
        // The sea crossing between islands.
        if (cover.value > 0f) {
            Box(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = cover.value }
                    .background(IslandColors.OceanDeep)
                    .testTag("neighbor-crossing"),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    GlyphIcon(Glyph.ISLAND, contentDescription = null, size = IconSize.lg, tint = androidx.compose.ui.graphics.Color.White)
                    Text(
                        vm.currentNeighbor?.let { tr("航向 ${it.name} 的島……", "Sailing to ${it.name}’s island…") } ?: tr("回到我的島……", "Back to my island…"),
                        style = MaterialTheme.typography.titleMedium,
                        color = androidx.compose.ui.graphics.Color.White,
                    )
                    vm.neighborError?.takeIf { target != null && !targetLoaded }?.let {
                        Text(it, style = MaterialTheme.typography.bodyMedium, color = androidx.compose.ui.graphics.Color.White)
                    }
                }
            }
        }

        // The round buttons on the right (0.82.6: zoom, recentre and share are gone; pinch and drag the map).
        if (!com.islandsurvival.app.domain.Exp.on) Column(
            Modifier.align(Alignment.TopEnd).padding(top = statusBar + 152.dp, end = Spacing.md),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            // 信箱 and 朋友 first (0.82.3; they were big tiles at the bottom left, over the island).
            if (!vm.buildMode && !vm.expandMode && vm.fertilizing == null && vm.neighborIndex == null) {
                HomeCornerButtons(vm)
                LaunchedEffect(vm.friends) { vm.loadFriendAvatars() }
            }
            // The island's message board (0.81.6: 露米 is no longer on the map; she runs the tutorial).
            if (vm.cloudSignedIn) MapButton(Glyph.CHAT, tr("我的留言板", "My message board")) { vm.openBoard(GameViewModel.BoardOwner.Mine) }
            // 天氣 (0.82.6): an icon of the weather now; tap it for the city and what it is.
            val city = vm.weatherCity
            val now = vm.weather
            if (city != null && now != null) WeatherMapButton(city, now, onClick = vm::showWeather)
        }

        // HUD: level + XP, HP, coins, flags (on a scrim so it reads over the map)
        Column(
            Modifier.align(Alignment.TopStart).fillMaxWidth().padding(top = statusBar).padding(Spacing.md),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            Surface(color = game.mapScrim, shape = MaterialTheme.shapes.medium) {
                // The island's name on its own line, then level, HP and hunger side by side so
                // their labels and bars line up.
                Column(
                    Modifier.padding(horizontal = Spacing.md, vertical = Spacing.sm).semantics(mergeDescendants = true) {},
                    verticalArrangement = Arrangement.spacedBy(Spacing.xs),
                ) {
                    Text(
                        vm.shownIslandName,
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White.copy(alpha = 0.85f),
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("island-name"),
                    )
                    Row(
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(Spacing.md),
                    ) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                BadgeIcon(Badge.STAR, contentDescription = null, size = IconSize.sm)
                                Spacer(Modifier.width(Spacing.xs))
                                Text("Lv $level", style = MaterialTheme.typography.labelLarge, color = Color.White)
                                if (vm.subscribed()) {
                                    Spacer(Modifier.width(Spacing.xs))
                                    BadgeIcon(Badge.CROWN, contentDescription = tr("會員", "Member"), size = IconSize.sm)
                                }
                            }
                            LinearMeter(Progression.progress(p.xp), IslandColors.Sand, height = 6.dp)
                        }
                        // HP and soil stand still in the research build: not shown.
                        if (!com.islandsurvival.app.domain.Exp.on) Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                BadgeIcon(Badge.HEART, contentDescription = tr("HP", "HP"), size = IconSize.sm)
                                Spacer(Modifier.width(Spacing.xs))
                                HudNumber("${p.hp}/$maxHp", Modifier.testTag("hud-hp"))
                            }
                            LinearMeter(
                                (p.hp / maxHp.toFloat()).coerceIn(0f, 1f),
                                when {
                                    HpRules.onFire(p.hp, maxHp) -> IslandColors.Hp
                                    HpRules.smoking(p.hp, maxHp) -> IslandColors.Warn
                                    else -> IslandColors.HpOk
                                },
                                height = 6.dp,
                            )
                        }
                        // HP and soil stand still in the research build: not shown.
                        if (!com.islandsurvival.app.domain.Exp.on) Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                BadgeIcon(Badge.SPROUT, contentDescription = tr("土地養分", "Soil nutrients"), size = IconSize.sm)
                                Spacer(Modifier.width(Spacing.xs))
                                // Shown as fullness, like HP: full when fed, running down as hunger
                                // grows (the rules still count hunger; only the display turns over).
                                HudNumber("${(hungerMax - p.hunger.hunger).coerceIn(0, hungerMax)}/$hungerMax", Modifier.testTag("hud-fullness"))
                            }
                            LinearMeter(
                                ((hungerMax - p.hunger.hunger) / hungerMax.toFloat()).coerceIn(0f, 1f),
                                when {
                                    starving -> IslandColors.Hp
                                    p.hunger.hunger * 10 >= hungerMax * 8 -> IslandColors.Warn
                                    else -> IslandColors.HpOk
                                },
                                height = 6.dp,
                            )
                        }
                    }
                }
            }
            // Pills wrap onto a new line when a long number would squeeze them.
            // Centered in each row: the event pill is clickable, so it takes a 48dp touch box around
            // its 32dp pill and would sit 8dp lower than the 清晨 pill next to it.
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                verticalArrangement = Arrangement.spacedBy(Spacing.sm),
                itemVerticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.testTag("hud-pills"),
            ) {
                StatPill(Badge.MONEY, vm.amount(p.coins), tr("金幣", "Coins"), container = game.mapScrim, content = Color.White)
                if (!com.islandsurvival.app.domain.Exp.on) StatPill(
                    Badge.DIAMOND, vm.amount(p.diamonds), tr("鑽石，點一下開啟鑽石商店", "Diamonds; tap to open the diamond shop"),
                    modifier = Modifier.clickable(onClick = vm::openDiamondShop).testTag("pill-diamonds"),
                    container = game.mapScrim, content = Color.White,
                )
                StatPill(Badge.FLAG, vm.amount(p.flags), tr("開拓旗", "Flags"), container = game.mapScrim, content = Color.White)
                if (!com.islandsurvival.app.domain.Exp.on) StatPill(Badge.FLAME, "${vm.daily?.streak?.count ?: 0}", tr("連續天數", "Streak"), container = game.mapScrim, content = Color.White)
                Surface(color = game.mapScrim, shape = RoundedCornerShape(50), modifier = Modifier.testTag("day-phase")) {
                    Text(
                        phase.label,
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = Spacing.md, vertical = Spacing.xs + 2.dp),
                    )
                }
                // 限時活動 (0.85.2): the admins' event on now.
                if (!com.islandsurvival.app.domain.Exp.on) vm.livePill(minute * 60_000)?.let { LiveEventPill(it, onClick = vm::showLiveEvents) }
            }
            // Today's events (0.80.18: 3–5 a day at random times): re-checked every minute.
            LaunchedEffect(minute) { vm.refreshEvents() }
            val waitingEvent = vm.eventSlot.takeIf { !com.islandsurvival.app.domain.Exp.on }
            // 0.81.6: played or its time over, the chip just goes (no word on the next one).
            if (waitingEvent != null && !vm.buildMode && !vm.expandMode) {
                // Today's event: its picture and a word or two, never wider than the chip.
                val e = waitingEvent.event
                // Same shape as the pills above (0.80.12): 32dp tall, 12dp in from the edge, so its
                // picture sits right under the coin. The clickable Surface still gives it a 48dp
                // touch area around that (minimumInteractiveComponentSize), just not drawn.
                Surface(
                    onClick = vm::openIslandEvent,
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    shape = RoundedCornerShape(50),
                    // Up by the invisible part of the touch area ((48 − 32) / 2), so the gap above it
                    // matches the gaps between the other rows of the HUD.
                    modifier = Modifier.offset(y = -(TouchTarget - 32.dp) / 2).widthIn(max = 240.dp).coachMark("island-event-chip").testTag("island-event-chip"),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Spacing.xs + 2.dp),
                        modifier = Modifier.heightIn(min = 32.dp).padding(horizontal = Spacing.md, vertical = Spacing.xs),
                    ) {
                        SpriteIcon(e.art, Modifier.size(IconSize.lg))
                        Text(
                            tr("今日事件・${e.short}", "Today・${e.short}"),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                            maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        Text("›", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onTertiaryContainer)
                    }
                }
            }
            when {
                p.hp == 0 && damaged.isNotEmpty() -> MapNotice(tr("大火燒過全島：專注回復 HP，再修復焦土", "A fire swept the island: focus to restore HP, then repair the burnt land"))
                damaged.isNotEmpty() -> MapNotice(tr("${damaged.size} 塊焦土：專注或用焦土修復劑修復", "${damaged.size} burnt tiles: focus or use a land mender to repair"))
                starving -> MapNotice(tr("土地貧瘠了，正在扣 HP：去專注", "The land is barren and losing HP: go focus"))
                HpRules.onFire(p.hp, maxHp) -> MapNotice(tr("島上起火了：專注回復 HP", "The island is on fire: focus to restore HP"))
                HpRules.smoking(p.hp, maxHp) -> MapNotice(tr("小屋冒煙了：專注一下", "The hut is smoking: focus for a bit"))
                p.hunger.hunger * 10 >= hungerMax * 8 -> MapNotice(tr("土地快要貧瘠了：去專注", "The soil is running out of nutrients: go focus"))
            }
        }

        // Bottom: mode buttons, or the build / expand panel. They share one spot (a Box, not a
        // Column), so the toolbar fading back in doesn't sit on top of the sheet sliding away
        // and then drop down once it has gone.
        Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
            AnimatedVisibility(visible = vm.neighborIndex != null && !vm.buildMode, enter = sheetIn, exit = sheetOut) {
                NeighborBar(vm)
            }
            AnimatedVisibility(
                visible = !vm.buildMode && !vm.expandMode && vm.fertilizing == null && vm.neighborIndex == null,
                enter = if (reduced) EnterTransition.None else fadeIn(),
                exit = if (reduced) ExitTransition.None else fadeOut(),
            ) {
                Column(Modifier.fillMaxWidth().padding(Spacing.lg), horizontalAlignment = Alignment.CenterHorizontally) {
                    // Expressive floating toolbar: build (開拓 is one of its tools) and focus.
                    HorizontalFloatingToolbar(
                        expanded = true,
                        colors = FloatingToolbarDefaults.vibrantFloatingToolbarColors(),
                        modifier = Modifier.testTag("island-toolbar"),
                    ) {
                        ToolbarAction(tr("建造", "Build"), { GlyphIcon(Glyph.HAMMER, contentDescription = null) }, "btn-build", vm::enterBuildMode)
                        ToolbarAction(tr("專注", "Focus"), { GlyphIcon(Glyph.HOURGLASS, contentDescription = null) }, "btn-focus") { vm.selectTab(Tab.FOCUS) }
                    }
                }
            }
            AnimatedVisibility(visible = vm.buildMode, enter = sheetIn, exit = sheetOut) {
                BuildSheet(vm, p.coins, p.diamonds, level, p.flags, frontier.size, blocked)
            }
            val fert = vm.fertilizing
            AnimatedVisibility(visible = fert != null, enter = sheetIn, exit = sheetOut) {
                if (fert != null) BottomSheetCard { FertilizeSheetContent(vm, fert) }
            }
        }
    }
}

/** One labelled action inside the island's floating toolbar (shape morphs when pressed). */
@Composable
private fun ToolbarAction(label: String, icon: @Composable () -> Unit, tag: String, onClick: () -> Unit) {
    TextButton(
        onClick = onClick,
        shapes = ButtonDefaults.shapes(),
        colors = ButtonDefaults.textButtonColors(contentColor = LocalContentColor.current),
        contentPadding = PaddingValues(horizontal = Spacing.md),
        modifier = Modifier.heightIn(min = TouchTarget).coachMark(tag).testTag(tag),
    ) {
        icon()
        Spacer(Modifier.width(Spacing.sm))
        Text(label, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
private fun MapButton(glyph: Glyph, label: String, enabled: Boolean = true, onClick: () -> Unit) {
    FilledIconButton(
        onClick = onClick,
        enabled = enabled,
        colors = IconButtonDefaults.filledIconButtonColors(
            containerColor = LocalGameTokens.current.mapScrim,
            contentColor = Color.White,
            disabledContainerColor = LocalGameTokens.current.mapScrim.copy(alpha = 0.4f),
            disabledContentColor = Color.White.copy(alpha = 0.4f),
        ),
        modifier = Modifier.size(TouchTarget),
    ) { GlyphIcon(glyph, contentDescription = label, size = IconSize.md) }
}

@Composable
private fun MapNotice(text: String) {
    Surface(color = MaterialTheme.colorScheme.errorContainer, shape = MaterialTheme.shapes.small) {
        Text(
            text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onErrorContainer,
            modifier = Modifier.padding(horizontal = Spacing.md, vertical = Spacing.sm),
        )
    }
}

@Composable
private fun BottomSheetCard(onHandle: (() -> Unit)? = null, handleLabel: String? = null, content: @Composable () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            Modifier.padding(start = Spacing.md, end = Spacing.md, bottom = Spacing.md),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            // The handle: tapping it folds or unfolds the sheet when that is offered.
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(20.dp)
                    .then(
                        if (onHandle != null) {
                            Modifier.clickable(onClickLabel = handleLabel, onClick = onHandle).testTag("sheet-handle")
                        } else {
                            Modifier
                        },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Box(Modifier.size(width = 36.dp, height = 4.dp).clip(RoundedCornerShape(50)).background(MaterialTheme.colorScheme.outlineVariant))
            }
            content()
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BuildSheet(vm: GameViewModel, coins: Int, diamonds: Int, level: Int, flags: Int, frontier: Int, blocked: Int) {
    val inventory by vm.inventory.collectAsStateWithLifecycle()
    if (vm.buildTool == BuildTool.PLACE && vm.paletteCollapsed && vm.selectedFromBag) {
        CollapsedPlaceBar(vm, inventory[vm.selectedType] ?: 0)
        return
    }
    // Folded: one row (tool, undo/redo, done) so the island stays in view while working on it.
    var folded by rememberSaveable { mutableStateOf(false) }
    val expanding = vm.buildTool == BuildTool.EXPAND
    BottomSheetCard(onHandle = { folded = !folded }, handleLabel = if (folded) tr("展開建造選單", "Open the build menu") else tr("收起建造選單", "Close the build menu")) {
        if (folded) {
            BuildActions(vm, expanding, leading = {
                FilterChip(selected = true, onClick = { folded = false }, label = { Text(vm.buildTool.label) }, modifier = Modifier.testTag("build-folded"))
                if (expanding) StatPill(Badge.FLAG, vm.amount(flags), tr("開拓旗", "Flags"))
            })
            return@BottomSheetCard
        }
        // Tools get the whole row, so the last one (開拓) is never pushed out of sight.
        LazyRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            items(BuildTool.entries, key = { "t-${it.name}" }) { tool ->
                FilterChip(
                    selected = vm.buildTool == tool,
                    onClick = { vm.selectTool(tool) },
                    label = { Text(tool.label) },
                    modifier = Modifier.coachMark("tool-${tool.name}").testTag("tool-${tool.name}"),
                )
            }
        }
        // The hint, with the balance that matters for this tool beside it.
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        HelpText(
            modifier = Modifier.weight(1f),
            text = when (vm.buildTool) {
                BuildTool.PLACE -> tr("選背包裡的建築，再點空地（也可以長按拖曳）", "Pick a building from your bag, then tap empty land (or long-press and drag)")
                BuildTool.MOVE -> if (vm.movingId == null) tr("點要移動的建築，或長按直接拖曳", "Tap the building to move, or long-press and drag it") else tr("再點目的地", "Now tap where it goes")
                BuildTool.REMOVE -> tr("點建築收回背包", "Tap a building to put it back in the bag")
                BuildTool.REPAIR -> tr("點焦土看價格", "Tap burnt land to see the price")
                BuildTool.EXPAND -> (if (flags > 0) tr("點閃爍的土地開拓（目前 $frontier 格）", "Tap the blinking land to claim it ($frontier tiles)") else tr("開拓旗用完了，做每日任務可以拿", "Out of flags: daily quests give more")) +
                    tr("。點自己的土地可以收回，退回開拓旗", ". Tap your own land to give it back for its flag")
            },
            color = if (expanding && flags == 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (expanding) StatPill(Badge.FLAG, vm.amount(flags), tr("開拓旗", "Flags")) else StatPill(Badge.MONEY, vm.amount(coins), tr("金幣", "Coins"))
        }
        if (vm.releaseTarget != null) {
            AlertDialog(
                modifier = Modifier.buttonSounds().testTag("release-ask"),
                onDismissRequest = vm::cancelRelease,
                title = { Text(tr("收回這塊地？", "Give this land back?")) },
                text = { Text(tr("這塊地會變回未開拓的土地，退回 1 面開拓旗。之後可以再用開拓旗開拓回來。", "This land becomes unclaimed again and you get 1 expansion flag back. You can claim it again later with a flag.")) },
                confirmButton = {
                    androidx.compose.material3.TextButton(onClick = { vm.confirmRelease() }, modifier = Modifier.testTag("release-ok")) { Text(tr("收回", "Give back")) }
                },
                dismissButton = { androidx.compose.material3.TextButton(onClick = vm::cancelRelease) { Text(tr("取消", "Cancel")) } },
            )
        }
        if (expanding && blocked > 0) {
            HelpText(tr("焦土旁的 $blocked 格不能開拓", "$blocked tiles next to burnt land can’t be claimed"), color = MaterialTheme.colorScheme.error)
        }
        val target = vm.repairTarget
        val quote = vm.repairQuote
        if (vm.buildTool == BuildTool.REPAIR && target != null && quote != null) {
            Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    Text(tr("修復這塊土地", "Repair this land"), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSecondaryContainer)
                    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                        StatPill(Badge.MONEY, "${quote.coins}", tr("金幣", "Coins"))
                        if (quote.diamonds > 0) StatPill(Badge.DIAMOND, "${quote.diamonds}", tr("鑽石", "Diamonds"))
                    }
                    val enough = coins >= quote.coins && diamonds >= quote.diamonds
                    if (!enough) HelpText(tr("金幣或鑽石不夠", "Not enough coins or diamonds"), color = MaterialTheme.colorScheme.error)
                    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
                        OutlinedButton(onClick = vm::cancelRepair, modifier = Modifier.weight(1f).heightIn(min = TouchTarget)) { Text(tr("取消", "Cancel")) }
                        Button(
                            onClick = { vm.confirmRepair() },
                            enabled = enough,
                            modifier = Modifier.weight(1f).heightIn(min = TouchTarget).testTag("confirm-repair"),
                        ) { Text(tr("確認修復", "Repair")) }
                    }
                }
            }
        }
        if (vm.buildTool == BuildTool.PLACE) {
            // Only the bag: buildings are bought in the shop, then placed from here.
            val bag = BuildingType.entries.filter { it.removable && (inventory[it] ?: 0) > 0 }
            // Only the chips with something in the bag, each with its count (0.83.5).
            val chips = BuildingFilter.PALETTE.mapNotNull { f -> bag.count { f.matchesOwned(it) }.takeIf { it > 0 }?.let { f to it } }
            val filter = vm.paletteFilter.takeIf { f -> chips.any { it.first == f } } ?: BuildingFilter.All
            val shown = bag.filter { filter.matchesOwned(it) }
            if (bag.isEmpty()) {
                HelpText(tr("背包裡還沒有建築", "No buildings in your bag yet"), color = MaterialTheme.colorScheme.error)
                OutlinedButton(
                    onClick = { vm.openShop(ShopSection.BUILDINGS) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget).testTag("build-go-shop"),
                ) { Text(tr("去商店買建築", "Buy buildings in the shop")) }
            } else {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    items(chips, key = { "f-${it.first.label}" }) { (f, n) ->
                        FilterChip(
                            selected = filter == f,
                            onClick = { vm.paletteFilter = f },
                            label = { Text("${f.label} $n") },
                            modifier = Modifier.testTag("palette-filter-${f.label}"),
                        )
                    }
                }
                if (shown.isEmpty()) HelpText(tr("背包裡沒有這一類的建築", "No buildings of this kind in your bag"))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    items(shown, key = { "c-${it.name}" }) { type ->
                        Box(Modifier.coachMark("palette-${type.name}").testTag("palette-${type.name}")) {
                            PaletteTile(type, vm.selectedType == type && vm.selectedFromBag, false, tr("背包 ×${inventory[type] ?: 0}", "Bag ×${inventory[type] ?: 0}")) {
                                vm.selectBuilding(type)
                            }
                        }
                    }
                }
            }
        }
        BuildActions(vm, expanding)
    }
}

/**
 * The sheet's last row: 上一步 and 下一步 as icon buttons, then 完成. [leading] goes first (the
 * folded sheet puts the current tool there).
 */
@Composable
private fun BuildActions(vm: GameViewModel, expanding: Boolean, leading: @Composable RowScope.() -> Unit = {}) {
    // 上一步／下一步 follow the tool: claims while expanding, build steps otherwise.
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        leading()
        Spacer(Modifier.weight(1f))
        OutlinedIconButton(
            onClick = { if (expanding) vm.undoExpand() else vm.undo() },
            enabled = if (expanding) vm.canUndoExpand else vm.canUndo,
            shapes = IconButtonDefaults.shapes(),
            modifier = Modifier.size(TouchTarget).testTag(if (expanding) "expand-undo" else "build-undo"),
        ) { GlyphIcon(Glyph.UNDO, contentDescription = tr("上一步", "Undo"), size = IconSize.md) }
        OutlinedIconButton(
            onClick = { if (expanding) vm.redoExpand() else vm.redo() },
            enabled = if (expanding) vm.canRedoExpand else vm.canRedo,
            shapes = IconButtonDefaults.shapes(),
            modifier = Modifier.size(TouchTarget).testTag(if (expanding) "expand-redo" else "build-redo"),
        ) { GlyphIcon(Glyph.REDO, contentDescription = tr("下一步", "Redo"), size = IconSize.md) }
        Button(
            onClick = vm::exitBuildMode,
            shapes = ButtonDefaults.shapes(),
            modifier = Modifier.heightIn(min = TouchTarget).coachMark("build-done").testTag("build-done"),
        ) { Text(tr("完成", "Done")) }
    }
}

/** The folded build menu: what is being placed, how many are left, and a way back to the list. */
@Composable
private fun CollapsedPlaceBar(vm: GameViewModel, left: Int) {
    val type = vm.selectedType
    BottomSheetCard {
        Row(
            Modifier.fillMaxWidth().testTag("build-collapsed"),
            horizontalArrangement = Arrangement.spacedBy(Spacing.md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SpriteIcon(type, Modifier.size(44.dp))
            Column(Modifier.weight(1f)) {
                Text(type.label, style = MaterialTheme.typography.titleSmall)
                HelpText(tr("背包 ×$left", "Bag ×$left"))
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            OutlinedButton(
                onClick = vm::undo,
                enabled = vm.canUndo,
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier.weight(1f).heightIn(min = TouchTarget),
            ) { Text(tr("上一步", "Undo"), maxLines = 1) }
            OutlinedButton(
                onClick = vm::expandPalette,
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier.weight(1f).heightIn(min = TouchTarget).testTag("build-change"),
            ) { Text(tr("換一個", "Change"), maxLines = 1) }
            Button(
                onClick = vm::exitBuildMode,
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier.weight(1f).heightIn(min = TouchTarget).coachMark("build-done").testTag("build-done"),
            ) { Text(tr("完成", "Done"), maxLines = 1) }
        }
    }
}

@Composable
private fun PaletteTile(
    type: BuildingType,
    selected: Boolean,
    locked: Boolean,
    caption: String,
    warn: Boolean = false,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = if (selected) colors.primaryContainer else colors.surfaceContainerHigh,
        border = if (selected) BorderStroke(2.dp, colors.primary) else null,
        modifier = Modifier
            .width(84.dp)
            .clickable(onClick = onClick)
            .semantics(mergeDescendants = true) {
                role = Role.RadioButton
                this.selected = selected
                contentDescription = tr("${type.label}，$caption", "${type.label}, $caption")
            },
    ) {
        Column(Modifier.padding(Spacing.sm), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(48.dp).alpha(if (locked) 0.35f else 1f), contentAlignment = Alignment.Center) {
                SpriteIcon(type, Modifier.size(44.dp))
                if (locked) GlyphIcon(Glyph.LOCK, contentDescription = null, size = IconSize.md, tint = colors.onSurface)
            }
            Text(type.label, style = MaterialTheme.typography.labelLarge, maxLines = 1, textAlign = TextAlign.Center)
            Text(
                caption,
                style = MaterialTheme.typography.bodySmall,
                color = if (warn) colors.error else colors.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}

/**
 * A HUD number next to its icon. It shrinks to fit a narrow column instead of being cut off
 * (the labels "HP" and "土地養分" were dropped for room in 0.71.0; the icons say what they are).
 */
@Composable
private fun HudNumber(text: String, modifier: Modifier = Modifier) {
    androidx.compose.foundation.text.BasicText(
        text,
        modifier = modifier,
        style = MaterialTheme.typography.labelLarge.copy(color = Color.White),
        maxLines = 1,
        softWrap = false,
        autoSize = androidx.compose.foundation.text.TextAutoSize.StepBased(
            minFontSize = 9.sp,
            maxFontSize = MaterialTheme.typography.labelLarge.fontSize,
        ),
    )
}
