package com.islandsurvival.app.ui

import com.islandsurvival.app.domain.tr
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.islandsurvival.app.domain.BestFriendRules
import com.islandsurvival.app.domain.BoardRules
import com.islandsurvival.app.domain.Neighbor
import com.islandsurvival.app.domain.NpcNeighbor
import com.islandsurvival.app.domain.isAnimal

/**
 * A strip along one edge of the map: a horizontal swipe away from the edge calls [onSwipe]
 * (the map itself keeps every other drag for panning). It is kept out of the system back
 * gesture, so with gesture navigation the swipe reaches the app.
 */
@Composable
fun EdgeSwipe(fromRight: Boolean, onSwipe: () -> Unit, modifier: Modifier = Modifier) {
    val threshold = with(LocalDensity.current) { 48.dp.toPx() }
    var dragged by remember { mutableFloatStateOf(0f) }
    Box(
        modifier
            .width(16.dp)
            // Android lets an app keep at most 200dp of each edge from the system back gesture.
            .height(200.dp)
            .systemGestureExclusion()
            .pointerInput(fromRight) {
                detectHorizontalDragGestures(
                    onDragStart = { dragged = 0f },
                    onDragEnd = {
                        if ((fromRight && dragged < -threshold) || (!fromRight && dragged > threshold)) onSwipe()
                        dragged = 0f
                    },
                    onDragCancel = { dragged = 0f },
                ) { change, amount ->
                    change.consume()
                    dragged += amount
                }
            }
            .testTag(if (fromRight) "edge-swipe-right" else "edge-swipe-left"),
    )
}

/** The tab on the right edge of the player's island that slides over to the neighbours. */
@Composable
fun NeighborHandle(vm: GameViewModel, modifier: Modifier = Modifier) {
    val first = vm.neighbors.firstOrNull() ?: return
    Surface(
        onClick = { vm.openNeighbor(0) },
        color = LocalGameTokens.current.mapScrim,
        shape = RoundedCornerShape(topStart = 16.dp, bottomStart = 16.dp),
        modifier = modifier.heightIn(min = TouchTarget).testTag("neighbor-handle"),
    ) {
        Column(Modifier.padding(horizontal = Spacing.sm, vertical = Spacing.sm), horizontalAlignment = Alignment.CenterHorizontally) {
            NeighborFace(first, Modifier.size(28.dp))
            Text(tr("鄰居", "Next door"), style = MaterialTheme.typography.labelSmall, color = Color.White)
            Text("‹", style = MaterialTheme.typography.titleMedium, color = Color.White)
        }
    }
}

@Composable
private fun NeighborFace(n: Neighbor, modifier: Modifier = Modifier) {
    when (n) {
        Neighbor.Npc -> PixelArt(NpcNeighbor.art, modifier.semantics { contentDescription = n.name })
        is Neighbor.BestFriend -> Box(
            modifier.clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Text(n.name.take(1), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onPrimaryContainer)
        }
    }
}

/**
 * A neighbour's island, one swipe from the player's own: look around, help build from your bag
 * (a few a day) and open its message board. Swipe from the left edge, or 我的島, to go back.
 */
@Composable
fun NeighborIslandPage(vm: GameViewModel, statusBar: androidx.compose.ui.unit.Dp) {
    val n = vm.currentNeighbor ?: return
    val island = vm.neighborIsland
    val inventory by vm.inventory.collectAsStateWithLifecycle()
    val count = vm.neighbors.size
    var phase by remember { mutableStateOf(vm.dayPhase()) }
    LaunchedEffect(Unit) {
        while (true) {
            phase = vm.dayPhase()
            kotlinx.coroutines.delay(60_000)
        }
    }
    val game = LocalGameTokens.current
    Box(Modifier.fillMaxSize().background(IslandColors.OceanDeep).testTag("neighbor-page")) {
        when {
            vm.neighborError != null -> HelpText(vm.neighborError!!, color = Color.White, modifier = Modifier.align(Alignment.Center).padding(Spacing.lg).testTag("neighbor-error"))
            island == null -> androidx.compose.material3.LoadingIndicator(Modifier.align(Alignment.Center).size(56.dp))
            else -> IsoIslandView(
                world = island.tiles,
                buildings = island.buildings,
                hp = 1,
                maxHp = 1,
                mode = if (vm.helpBuilding) IsoMode.BUILD else IsoMode.VIEW,
                frontier = emptySet(),
                onTileTap = vm::neighborTap,
                phase = phase,
                walkers = remember(n.key) { listOf(villagerWalker(n.key.hashCode() and 7)) },
                modifier = Modifier.fillMaxSize().testTag("neighbor-map"),
            )
        }

        // Header: who lives here, and ‹ › between several 摯友.
        Surface(
            color = game.mapScrim,
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier.align(Alignment.TopStart).fillMaxWidth().padding(top = statusBar).padding(Spacing.md),
        ) {
            Row(Modifier.padding(horizontal = Spacing.sm, vertical = Spacing.xs), verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = vm::closeNeighbor, modifier = Modifier.heightIn(min = TouchTarget).testTag("neighbor-home")) {
                    Text(tr("‹ 我的島", "‹ My island"), color = Color.White)
                }
                NeighborFace(n, Modifier.size(32.dp))
                Spacer(Modifier.width(Spacing.sm))
                Column(Modifier.weight(1f)) {
                    Text(
                        island?.islandName?.let { tr("「$it」", "“$it”") } ?: tr("${n.name} 的島", "${n.name}’s island"),
                        style = MaterialTheme.typography.titleSmall,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        (if (n is Neighbor.Npc) tr("NPC 鄰居・", "NPC neighbour・") else tr("摯友・", "Best friend・")) +
                            "${n.name}" + (island?.let { "・Lv ${it.level}" } ?: ""),
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White.copy(alpha = 0.85f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (count > 1) {
                    IconButton(onClick = { vm.openNeighbor((vm.neighborIndex ?: 0) - 1) }) { Text("‹", color = Color.White, style = MaterialTheme.typography.titleLarge) }
                    Text("${(vm.neighborIndex ?: 0) + 1}/$count", color = Color.White, style = MaterialTheme.typography.labelMedium)
                    IconButton(onClick = { vm.openNeighbor((vm.neighborIndex ?: 0) + 1) }) { Text("›", color = Color.White, style = MaterialTheme.typography.titleLarge) }
                }
            }
        }

        EdgeSwipe(fromRight = false, onSwipe = vm::closeNeighbor, modifier = Modifier.align(Alignment.CenterStart))
        if (count > 1) EdgeSwipe(fromRight = true, onSwipe = { vm.openNeighbor((vm.neighborIndex ?: 0) + 1) }, modifier = Modifier.align(Alignment.CenterEnd))

        // Bottom: help build / the board, or the bag to build from.
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainer,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth(),
        ) {
            Column(Modifier.padding(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                if (!vm.helpBuilding) {
                    HelpText(
                        when (n) {
                            Neighbor.Npc -> tr(
                                "阿潮跟你同等級，島跟著你一起長大。找個好友互設摯友，對方的島就會取代這裡。",
                                "Chao is your level and his island grows with yours. Make a friend your best friend and their island takes this spot.",
                            )
                            is Neighbor.BestFriend -> tr("你蓋的建築，對方下次打開 App 就會出現在島上。", "What you build shows up on their island next time they open the app.")
                        },
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                        Button(
                            onClick = vm::startHelpBuild,
                            enabled = island != null && (vm.neighborHelpLeft ?: 1) > 0,
                            shapes = ButtonDefaults.shapes(),
                            modifier = Modifier.weight(1f).heightIn(min = TouchTarget).testTag("help-build"),
                        ) {
                            GlyphIcon(Glyph.HAMMER, contentDescription = null, size = IconSize.sm)
                            Spacer(Modifier.width(Spacing.xs))
                            Text(tr("幫忙蓋", "Help build") + (vm.neighborHelpLeft?.let { tr("（剩 $it）", " ($it left)") } ?: ""))
                        }
                        FilledTonalButton(
                            onClick = vm::openNeighborBoard,
                            shapes = ButtonDefaults.shapes(),
                            modifier = Modifier.weight(1f).heightIn(min = TouchTarget).testTag("neighbor-board"),
                        ) {
                            GlyphIcon(Glyph.CHAT, contentDescription = null, size = IconSize.sm)
                            Spacer(Modifier.width(Spacing.xs))
                            Text(tr("留言板", "Board"))
                        }
                    }
                } else {
                    val bag = inventory.filter { (t, c) -> c > 0 && !t.isAnimal }.keys.sortedBy { it.cost }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            if (vm.helpType == null) tr("從背包選一個送給 ${n.name}", "Pick something from your bag for ${n.name}") else tr("點空地放下「${vm.helpType!!.label}」", "Tap an empty tile to place the ${vm.helpType!!.label}"),
                            style = MaterialTheme.typography.titleSmall,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = vm::stopHelpBuild, modifier = Modifier.heightIn(min = TouchTarget).testTag("help-build-done")) { Text(tr("完成", "Done")) }
                    }
                    if (bag.isEmpty()) {
                        HelpText(tr("背包是空的：先到商店買建築", "Your bag is empty: buy something in the shop first"))
                    } else {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), contentPadding = PaddingValues(vertical = Spacing.xs)) {
                            items(bag, key = { it.name }) { t ->
                                FilterChip(
                                    selected = vm.helpType == t,
                                    onClick = { vm.helpType = t },
                                    label = { Text("${t.label} ×${inventory[t] ?: 0}") },
                                    leadingIcon = { SpriteIcon(t, Modifier.size(24.dp)) },
                                    modifier = Modifier.testTag("help-pick-${t.name}"),
                                )
                            }
                        }
                    }
                    HelpText(
                        tr("每座島每天 ${BestFriendRules.HELP_PER_DAY} 次；送出的建築從你的背包扣掉，每天前 ${BestFriendRules.HELP_PER_DAY} 次有金幣謝禮。", "${BestFriendRules.HELP_PER_DAY} a day per island; it comes out of your bag, and your first ${BestFriendRules.HELP_PER_DAY} a day earn a coin thank-you."),
                    )
                }
            }
        }
    }
}

/** An island's message board: newest first, a field to write, and delete for your own (or on your island, anyone's). */
@Composable
fun BoardSheet(vm: GameViewModel, b: GameViewModel.BoardUi) {
    androidx.compose.material3.ModalBottomSheet(
        modifier = Modifier.buttonSounds(),
        onDismissRequest = vm::closeBoard,
        sheetState = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        var text by remember(b.owner) { mutableStateOf("") }
        val ownBoard = b.owner == GameViewModel.BoardOwner.Mine
        Column(
            Modifier.fillMaxWidth().padding(start = Spacing.lg, end = Spacing.lg, bottom = Spacing.lg).imePadding().testTag("board-sheet"),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            Text(b.title, style = MaterialTheme.typography.titleLarge)
            OutlinedTextField(
                value = text,
                onValueChange = { if (it.length <= BoardRules.MAX_LENGTH + 20) text = it },
                label = { Text(tr("寫點什麼", "Write something")) },
                supportingText = { Text("${text.trim().length} / ${BoardRules.MAX_LENGTH}") },
                isError = text.trim().length > BoardRules.MAX_LENGTH,
                modifier = Modifier.fillMaxWidth().testTag("board-input"),
            )
            Button(
                onClick = { vm.postBoard(text) { text = "" } },
                enabled = text.isNotBlank() && !b.sending,
                modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget).testTag("board-post"),
            ) { Text(if (b.sending) tr("送出中……", "Sending……") else tr("留言", "Post")) }
            HelpText(tr("不能有髒話、連結或聯絡方式；看到不適合的留言可以到好友頁檢舉或封鎖對方。", "No swearing, links or contact details. Report or block someone from the friends page if you see something wrong."))
            when {
                b.loading -> androidx.compose.material3.LoadingIndicator(Modifier.align(Alignment.CenterHorizontally).size(40.dp))
                b.error != null -> HelpText(b.error, color = MaterialTheme.colorScheme.error, modifier = Modifier.testTag("board-error"))
                b.messages.isEmpty() -> HelpText(tr("還沒有留言，當第一個吧！", "No messages yet. Be the first!"))
                else -> LazyColumn(Modifier.heightIn(max = 360.dp), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    items(b.messages, key = { it.id }) { m ->
                        Row(verticalAlignment = Alignment.Top, modifier = Modifier.fillMaxWidth().testTag("board-msg")) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    m.author + if (m.atMs > 0) "・" + java.time.format.DateTimeFormatter.ofPattern("M/d HH:mm").format(java.time.Instant.ofEpochMilli(m.atMs).atZone(java.time.ZoneId.systemDefault())) else "",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (m.mine) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(m.body, style = MaterialTheme.typography.bodyLarge)
                            }
                            if ((m.mine || ownBoard) && m.id >= 0) {
                                TextButton(onClick = { vm.deleteBoardMessage(m) }, modifier = Modifier.heightIn(min = TouchTarget)) { Text(tr("刪除", "Delete")) }
                            }
                        }
                    }
                }
            }
            OutlinedButton(onClick = vm::closeBoard, modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget)) { Text(tr("關閉", "Close")) }
        }
    }
}
