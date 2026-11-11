package com.islandsurvival.app.ui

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
import com.islandsurvival.app.domain.BuildingCategory
import com.islandsurvival.app.domain.BuildingType
import com.islandsurvival.app.domain.EconomyRules
import com.islandsurvival.app.domain.HungerRules
import com.islandsurvival.app.domain.HpRules
import com.islandsurvival.app.domain.IslandRules
import com.islandsurvival.app.domain.Progression
import com.islandsurvival.app.domain.Territory

/** Island tab: the full-screen 3D map with a HUD; build and expand panels slide up over it. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun IslandTab(vm: GameViewModel, modifier: Modifier = Modifier) {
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
    val scope = androidx.compose.runtime.rememberCoroutineScope()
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
        IsoIslandView(
            world = world,
            buildings = buildings,
            hp = p.hp,
            maxHp = maxHp,
            highlightTile = vm.repairTarget,
            mode = when {
                vm.expandMode -> IsoMode.EXPAND
                vm.buildMode || vm.fertilizing != null -> IsoMode.BUILD
                else -> IsoMode.VIEW
            },
            frontier = frontier,
            highlightId = vm.movingId,
            onTileTap = if (vm.buildMode || vm.expandMode || vm.fertilizing != null) vm::onTileTap else vm::inspectTile,
            dragPlaceType = vm.dragPlaceType(),
            onDragPlace = if (vm.buildMode) vm::onTileTap else null,
            onDragMove = if (vm.buildMode) vm::dragMove else null,
            animate = !reduced,
            camera = camera,
            fire = vm.pendingFire,
            phase = phase,
            onFireDone = { vm.pendingFire = null },
            walkers = remember(owned.size, vm.village.islanders, vm.avatar, buildings, vm.buildMode, islandersOut) {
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

        // Button alternatives to pinch / drag / double-tap
        Column(
            Modifier.align(Alignment.TopEnd).padding(top = 152.dp, end = Spacing.md),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            MapButton(Glyph.PLUS, "放大地圖", enabled = camera.canZoomIn) { camera.zoomBy(1.4f) }
            MapButton(Glyph.MINUS, "縮小地圖", enabled = camera.canZoomOut) { camera.zoomBy(1 / 1.4f) }
            MapButton(Glyph.TARGET, "回到島中央") { camera.reset() }
            MapButton(Glyph.SHARE, "分享島嶼") {
                scope.launch {
                    val bmp = runCatching { mapLayer.toImageBitmap().asAndroidBitmap() }.getOrNull()
                    vm.shareIsland(bmp)
                }
            }
        }

        // HUD: level + XP, HP, coins, flags (on a scrim so it reads over the map)
        Column(
            Modifier.align(Alignment.TopStart).fillMaxWidth().padding(Spacing.md),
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
                            }
                            LinearMeter(Progression.progress(p.xp), IslandColors.Sand, height = 6.dp)
                        }
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                BadgeIcon(Badge.HEART, contentDescription = null, size = IconSize.sm)
                                Spacer(Modifier.width(Spacing.xs))
                                Text("HP ${p.hp}/$maxHp", style = MaterialTheme.typography.labelLarge, color = Color.White, maxLines = 1)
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
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                BadgeIcon(Badge.FOOD, contentDescription = null, size = IconSize.sm)
                                Spacer(Modifier.width(Spacing.xs))
                                Text("飢餓 ${p.hunger.hunger}/$hungerMax", style = MaterialTheme.typography.labelLarge, color = Color.White, maxLines = 1)
                            }
                            LinearMeter(
                                p.hunger.hunger / hungerMax.toFloat(),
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
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                verticalArrangement = Arrangement.spacedBy(Spacing.sm),
                modifier = Modifier.testTag("hud-pills"),
            ) {
                StatPill(Badge.COIN, vm.amount(p.coins), "金幣", container = game.mapScrim, content = Color.White)
                StatPill(
                    Badge.DIAMOND, vm.amount(p.diamonds), "鑽石",
                    modifier = Modifier.testTag("pill-diamonds"),
                    container = game.mapScrim, content = Color.White,
                )
                StatPill(Badge.FLAG, vm.amount(p.flags), "開拓旗", container = game.mapScrim, content = Color.White)
                StatPill(Badge.FLAME, "${vm.daily?.streak?.count ?: 0}", "連續天數", container = game.mapScrim, content = Color.White)
                Surface(color = game.mapScrim, shape = RoundedCornerShape(50), modifier = Modifier.testTag("day-phase")) {
                    Text(
                        phase.label,
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = Spacing.md, vertical = Spacing.xs + 2.dp),
                    )
                }
            }
            when {
                p.hp == 0 && damaged.isNotEmpty() -> MapNotice("大火燒過全島：專注回復 HP，再修復焦土")
                damaged.isNotEmpty() -> MapNotice("${damaged.size} 塊焦土：專注或用營養劑修復")
                starving -> MapNotice("島嶼餓壞了，正在扣 HP：去專注")
                HpRules.onFire(p.hp, maxHp) -> MapNotice("島上起火了：專注回復 HP")
                HpRules.smoking(p.hp, maxHp) -> MapNotice("小屋冒煙了：專注一下")
                p.hunger.hunger * 10 >= hungerMax * 8 -> MapNotice("島嶼快餓壞了：去專注")
            }
        }

        // Bottom: mode buttons, or the build / expand panel. They share one spot (a Box, not a
        // Column), so the toolbar fading back in doesn't sit on top of the sheet sliding away
        // and then drop down once it has gone.
        Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
            AnimatedVisibility(
                visible = !vm.buildMode && !vm.expandMode && vm.fertilizing == null,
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
                        ToolbarAction("建造", { GlyphIcon(Glyph.HAMMER, contentDescription = null) }, "btn-build", vm::enterBuildMode)
                        ToolbarAction("專注", { GlyphIcon(Glyph.HOURGLASS, contentDescription = null) }, "btn-focus") { vm.selectTab(Tab.FOCUS) }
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
        modifier = Modifier.heightIn(min = TouchTarget).testTag(tag),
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
    BottomSheetCard(onHandle = { folded = !folded }, handleLabel = if (folded) "展開建造選單" else "收起建造選單") {
        if (folded) {
            BuildActions(vm, expanding, leading = {
                FilterChip(selected = true, onClick = { folded = false }, label = { Text(vm.buildTool.label) }, modifier = Modifier.testTag("build-folded"))
                if (expanding) StatPill(Badge.FLAG, vm.amount(flags), "開拓旗")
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
                    modifier = Modifier.testTag("tool-${tool.name}"),
                )
            }
        }
        // The hint, with the balance that matters for this tool beside it.
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        HelpText(
            modifier = Modifier.weight(1f),
            text = when (vm.buildTool) {
                BuildTool.PLACE -> "選背包裡的建築，再點空地（也可以長按拖曳）"
                BuildTool.MOVE -> if (vm.movingId == null) "點要移動的建築，或長按直接拖曳" else "再點目的地"
                BuildTool.REMOVE -> "點建築收回背包"
                BuildTool.REPAIR -> "點焦土看價格"
                BuildTool.EXPAND -> if (flags > 0) "點閃爍的土地開拓（目前 $frontier 格）" else "開拓旗用完了，做每日任務可以拿"
            },
            color = if (expanding && flags == 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (expanding) StatPill(Badge.FLAG, vm.amount(flags), "開拓旗") else StatPill(Badge.COIN, vm.amount(coins), "金幣")
        }
        if (expanding && blocked > 0) {
            HelpText("焦土旁的 $blocked 格不能開拓", color = MaterialTheme.colorScheme.error)
        }
        val target = vm.repairTarget
        val quote = vm.repairQuote
        if (vm.buildTool == BuildTool.REPAIR && target != null && quote != null) {
            Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    Text("修復這塊土地", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSecondaryContainer)
                    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                        StatPill(Badge.COIN, "${quote.coins}", "金幣")
                        if (quote.diamonds > 0) StatPill(Badge.DIAMOND, "${quote.diamonds}", "鑽石")
                    }
                    val enough = coins >= quote.coins && diamonds >= quote.diamonds
                    if (!enough) HelpText("金幣或鑽石不夠", color = MaterialTheme.colorScheme.error)
                    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
                        OutlinedButton(onClick = vm::cancelRepair, modifier = Modifier.weight(1f).heightIn(min = TouchTarget)) { Text("取消") }
                        Button(
                            onClick = { vm.confirmRepair() },
                            enabled = enough,
                            modifier = Modifier.weight(1f).heightIn(min = TouchTarget).testTag("confirm-repair"),
                        ) { Text("確認修復") }
                    }
                }
            }
        }
        if (vm.buildTool == BuildTool.PLACE) {
            // Only the bag: buildings are bought in the shop, then placed from here.
            val filter = vm.paletteFilter
            val bag = BuildingType.entries.filter { it.removable && (inventory[it] ?: 0) > 0 }
            val shown = bag.filter { filter.matches(it) }
            if (bag.isEmpty()) {
                HelpText("背包裡還沒有建築", color = MaterialTheme.colorScheme.error)
                OutlinedButton(
                    onClick = { vm.openShop(ShopSection.BUILDINGS) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget).testTag("build-go-shop"),
                ) { Text("去商店買建築") }
            } else {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    items(vm.buildingFilters.filter { it != BuildingFilter.Category(BuildingCategory.COLLECTIBLE) }, key = { "f-${it.label}" }) { f ->
                        FilterChip(
                            selected = filter == f,
                            onClick = { vm.paletteFilter = f },
                            label = { Text(f.label) },
                        )
                    }
                }
                if (shown.isEmpty()) HelpText("背包裡沒有這一類的建築")
                LazyRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    items(shown, key = { "c-${it.name}" }) { type ->
                        PaletteTile(type, vm.selectedType == type && vm.selectedFromBag, false, "背包 ×${inventory[type] ?: 0}") {
                            vm.selectBuilding(type)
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
        ) { GlyphIcon(Glyph.UNDO, contentDescription = "上一步", size = IconSize.md) }
        OutlinedIconButton(
            onClick = { if (expanding) vm.redoExpand() else vm.redo() },
            enabled = if (expanding) vm.canRedoExpand else vm.canRedo,
            shapes = IconButtonDefaults.shapes(),
            modifier = Modifier.size(TouchTarget).testTag(if (expanding) "expand-redo" else "build-redo"),
        ) { GlyphIcon(Glyph.REDO, contentDescription = "下一步", size = IconSize.md) }
        Button(
            onClick = vm::exitBuildMode,
            shapes = ButtonDefaults.shapes(),
            modifier = Modifier.heightIn(min = TouchTarget).testTag("build-done"),
        ) { Text("完成") }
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
                HelpText("背包 ×$left")
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            OutlinedButton(
                onClick = vm::undo,
                enabled = vm.canUndo,
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier.weight(1f).heightIn(min = TouchTarget),
            ) { Text("上一步", maxLines = 1) }
            OutlinedButton(
                onClick = vm::expandPalette,
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier.weight(1f).heightIn(min = TouchTarget).testTag("build-change"),
            ) { Text("換一個", maxLines = 1) }
            Button(
                onClick = vm::exitBuildMode,
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier.weight(1f).heightIn(min = TouchTarget).testTag("build-done"),
            ) { Text("完成", maxLines = 1) }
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
                contentDescription = "${type.label}，$caption"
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
