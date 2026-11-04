package com.islandrebirth.app.ui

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
import com.islandrebirth.app.domain.BuildingCategory
import com.islandrebirth.app.domain.BuildingType
import com.islandrebirth.app.domain.EconomyRules
import com.islandrebirth.app.domain.HungerRules
import com.islandrebirth.app.domain.HpRules
import com.islandrebirth.app.domain.IslandRules
import com.islandrebirth.app.domain.Progression
import com.islandrebirth.app.domain.Territory
import com.islandrebirth.app.domain.canTurn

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
    val hungerMax = HungerRules.max(level)
    val maxHp = HpRules.max(level)
    val starving = HungerRules.starving(p.hunger, level)
    val camera = rememberIsoCamera()
    var phase by remember { mutableStateOf(vm.dayPhase()) }
    LaunchedEffect(Unit) {
        while (true) {
            phase = vm.dayPhase()
            kotlinx.coroutines.delay(60_000)
        }
    }
    val reduced = LocalReducedMotion.current
    val sheetIn = if (reduced) EnterTransition.None else slideInVertically { it } + fadeIn()
    val sheetOut = if (reduced) ExitTransition.None else slideOutVertically { it } + fadeOut()

    Box(modifier.fillMaxSize().background(IslandColors.OceanDeep)) {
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
            onTileTap = if (vm.buildMode || vm.expandMode || vm.fertilizing != null) vm::onTileTap else null,
            animate = !reduced,
            camera = camera,
            fire = vm.pendingFire,
            phase = phase,
            onFireDone = { vm.pendingFire = null },
            modifier = Modifier.fillMaxSize().testTag("island-map"),
        )

        // Button alternatives to pinch / drag / double-tap
        Column(
            Modifier.align(Alignment.TopEnd).padding(top = 152.dp, end = Spacing.md),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            MapButton(Glyph.PLUS, "放大地圖", enabled = camera.canZoomIn) { camera.zoomBy(1.4f) }
            MapButton(Glyph.MINUS, "縮小地圖", enabled = camera.canZoomOut) { camera.zoomBy(1 / 1.4f) }
            MapButton(Glyph.TARGET, "回到島中央") { camera.reset() }
        }

        // HUD: level + XP, HP, coins, flags (on a scrim so it reads over the map)
        Column(
            Modifier.align(Alignment.TopStart).fillMaxWidth().padding(Spacing.md),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            Surface(color = game.mapScrim, shape = MaterialTheme.shapes.medium) {
                Row(
                    Modifier.padding(horizontal = Spacing.md, vertical = Spacing.sm).semantics(mergeDescendants = true) {},
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Spacing.md),
                ) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            BadgeIcon(Badge.STAR, contentDescription = null, size = IconSize.sm)
                            Spacer(Modifier.width(Spacing.xs))
                            Text("Lv $level", style = MaterialTheme.typography.labelLarge, color = Color.White)
                            if (vm.subscribed()) {
                                Spacer(Modifier.width(Spacing.xs))
                                BadgeIcon(Badge.CROWN, contentDescription = "會員", size = IconSize.sm)
                            }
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
            // Pills wrap onto a new line when a long number would squeeze them.
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                verticalArrangement = Arrangement.spacedBy(Spacing.sm),
                modifier = Modifier.testTag("hud-pills"),
            ) {
                StatPill(Badge.COIN, formatAmount(p.coins), "金幣", container = game.mapScrim, content = Color.White)
                StatPill(
                    Badge.DIAMOND, "${p.diamonds}", "鑽石，點一下開啟鑽石商店",
                    modifier = Modifier.clickable(onClick = vm::openDiamondShop).testTag("pill-diamonds"),
                    container = game.mapScrim, content = Color.White,
                )
                StatPill(Badge.FLAG, "${p.flags}", "開拓旗", container = game.mapScrim, content = Color.White)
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
                p.hp == 0 && damaged.isNotEmpty() -> MapNotice("大火燒過了整座島，${damaged.size} 塊土地燒焦。完成專注回復 HP 並修復 1 塊，或用土地營養劑、在建造模式修復。焦土旁邊不能插旗")
                damaged.isNotEmpty() -> MapNotice("有 ${damaged.size} 塊燒焦的土地：完成一次專注修 1 塊，或用土地營養劑、在建造模式修復。焦土旁邊不能插旗")
                starving -> MapNotice("島嶼餓壞了，會一直扣 HP！完成專注就能餵飽它")
                HpRules.onFire(p.hp, maxHp) -> MapNotice("島上起火了！HP 歸零時大火會燒過整座島，完成專注可以回復 HP")
                HpRules.smoking(p.hp, maxHp) -> MapNotice("小屋冒煙了，完成一次專注讓島嶼恢復元氣")
                p.hunger.hunger * 10 >= hungerMax * 8 -> MapNotice("島嶼肚子很餓了，再不專注就會開始扣 HP。去專注一下吧")
            }
        }

        // Bottom: mode buttons, or the build / expand panel
        Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth()) {
            AnimatedVisibility(
                visible = !vm.buildMode && !vm.expandMode && !vm.bagOpen && vm.fertilizing == null,
                enter = if (reduced) EnterTransition.None else fadeIn(),
                exit = if (reduced) ExitTransition.None else fadeOut(),
            ) {
                Column(Modifier.fillMaxWidth().padding(Spacing.lg), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        "雙指縮放・拖曳移動・點兩下回到中心",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.85f),
                        modifier = Modifier.padding(bottom = Spacing.sm),
                    )
                    // Expressive floating toolbar: the island's three actions in one pill.
                    HorizontalFloatingToolbar(
                        expanded = true,
                        colors = FloatingToolbarDefaults.vibrantFloatingToolbarColors(),
                        modifier = Modifier.testTag("island-toolbar"),
                    ) {
                        ToolbarAction("建造", { GlyphIcon(Glyph.HAMMER, contentDescription = null) }, "btn-build", vm::enterBuildMode)
                        ToolbarAction("背包", { BadgeIcon(Badge.POTION, contentDescription = null, size = IconSize.md) }, "btn-bag") { vm.bagOpen = true }
                        ToolbarAction("開拓（${p.flags}）", { GlyphIcon(Glyph.FLAG, contentDescription = null) }, "btn-expand", vm::enterExpandMode)
                    }
                }
            }
            AnimatedVisibility(visible = vm.buildMode, enter = sheetIn, exit = sheetOut) { BuildSheet(vm, p.coins, p.diamonds, level) }
            AnimatedVisibility(visible = vm.expandMode, enter = sheetIn, exit = sheetOut) { ExpandSheet(vm, p.flags, frontier.size, blocked) }
            AnimatedVisibility(visible = vm.bagOpen, enter = sheetIn, exit = sheetOut) { BottomSheetCard { BagSheetContent(vm) } }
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
private fun BottomSheetCard(content: @Composable () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(Spacing.lg), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            Box(
                Modifier.align(Alignment.CenterHorizontally).size(width = 36.dp, height = 4.dp)
                    .clip(RoundedCornerShape(50)).background(MaterialTheme.colorScheme.outlineVariant),
            )
            content()
        }
    }
}

@Composable
private fun ExpandSheet(vm: GameViewModel, flags: Int, frontier: Int, blocked: Int) {
    BottomSheetCard {
        SectionTitle("開拓領土") {
            StatPill(Badge.FLAG, "$flags", "開拓旗")
        }
        HelpText(
            if (flags > 0) "點地圖上插旗閃爍的土地開拓，每塊用 1 面旗。只能開拓和領土相鄰的地（目前 $frontier 格可開拓）。"
            else "開拓旗用完了。完成每日任務可以拿到更多開拓旗。",
            color = if (flags > 0) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error,
        )
        if (blocked > 0) {
            HelpText("有 $blocked 格因為旁邊是燒焦的土地，不能插旗。修好焦土後就能開拓。", color = MaterialTheme.colorScheme.error)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            OutlinedButton(
                onClick = { vm.undoExpand() },
                enabled = vm.canUndoExpand,
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier.weight(1f).heightIn(min = TouchTarget).testTag("expand-undo"),
            ) {
                GlyphIcon(Glyph.UNDO, contentDescription = null, size = IconSize.md)
                Spacer(Modifier.width(Spacing.sm))
                Text("上一步", maxLines = 1)
            }
            OutlinedButton(
                onClick = { vm.redoExpand() },
                enabled = vm.canRedoExpand,
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier.weight(1f).heightIn(min = TouchTarget).testTag("expand-redo"),
            ) {
                Text("下一步", maxLines = 1)
                Spacer(Modifier.width(Spacing.sm))
                GlyphIcon(Glyph.REDO, contentDescription = null, size = IconSize.md)
            }
        }
        Button(
            onClick = vm::exitExpandMode,
            shapes = ButtonDefaults.shapes(),
            modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget).testTag("expand-done"),
        ) { Text("完成") }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BuildSheet(vm: GameViewModel, coins: Int, diamonds: Int, level: Int) {
    val inventory by vm.inventory.collectAsStateWithLifecycle()
    if (vm.buildTool == BuildTool.PLACE && vm.paletteCollapsed && vm.selectedFromBag) {
        CollapsedPlaceBar(vm, inventory[vm.selectedType] ?: 0)
        return
    }
    BottomSheetCard {
        SectionTitle("建造") {
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                StatPill(Badge.COIN, "$coins", "金幣")
                StatPill(Badge.DIAMOND, "$diamonds", "鑽石")
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            BuildTool.entries.forEach { tool ->
                FilterChip(
                    selected = vm.buildTool == tool,
                    onClick = { vm.selectTool(tool) },
                    label = { Text(tool.label) },
                    modifier = Modifier.heightIn(min = TouchTarget),
                )
            }
        }
        HelpText(
            when (vm.buildTool) {
                BuildTool.PLACE -> "從背包選一個建築，選好後選單會收起來，直接點地圖上的空地放置。地板可以鋪在建築底下"
                BuildTool.MOVE -> if (vm.movingId == null) "點要移動的建築" else "再點目的地（移動免費）"
                BuildTool.FLIP -> "點一個建築讓它轉 90 度，改沿地格的另一條邊站（| ↔ —）；再點一次轉回來（免費）。房屋不用轉向"
                BuildTool.REMOVE -> "點建築收回背包，之後隨時可以再放回島上"
                BuildTool.REPAIR -> "先點一塊燒焦的土地看修復價格，再按確認修復。上面的建築越高級、島主等級越高，修復越貴，貴重建築還要鑽石"
            },
        )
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
                HelpText("背包裡還沒有建築。到商店買好，再回來放到島上。", color = MaterialTheme.colorScheme.error)
                OutlinedButton(
                    onClick = { vm.openShop(ShopSection.BUILDINGS) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget).testTag("build-go-shop"),
                ) { Text("去商店買建築") }
            } else {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    items(BuildingFilter.ALL.filter { it != BuildingFilter.Category(BuildingCategory.COLLECTIBLE) }, key = { "f-${it.label}" }) { f ->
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
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            OutlinedButton(
                onClick = vm::undo,
                enabled = vm.canUndo,
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier.weight(1f).heightIn(min = TouchTarget).testTag("build-undo"),
            ) {
                GlyphIcon(Glyph.UNDO, contentDescription = null, size = IconSize.md)
                Spacer(Modifier.width(Spacing.sm))
                Text("上一步", maxLines = 1)
            }
            OutlinedButton(
                onClick = vm::redo,
                enabled = vm.canRedo,
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier.weight(1f).heightIn(min = TouchTarget).testTag("build-redo"),
            ) {
                Text("下一步", maxLines = 1)
                Spacer(Modifier.width(Spacing.sm))
                GlyphIcon(Glyph.REDO, contentDescription = null, size = IconSize.md)
            }
        }
        Button(
            onClick = vm::exitBuildMode,
            shapes = ButtonDefaults.shapes(),
            modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget).testTag("build-done"),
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
            SpriteIcon(type, Modifier.size(44.dp), flipped = vm.placeFlipped && type.canTurn, iso = type.canTurn)
            Column(Modifier.weight(1f)) {
                Text(type.label, style = MaterialTheme.typography.titleSmall)
                HelpText("背包 ×$left・點地圖上的空地放置")
            }
            if (type.canTurn) {
                OutlinedButton(
                    onClick = vm::togglePlaceFlipped,
                    shapes = ButtonDefaults.shapes(),
                    modifier = Modifier.heightIn(min = TouchTarget).testTag("place-flip"),
                ) { Text("轉向", maxLines = 1) }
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
