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
import androidx.compose.foundation.layout.offset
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
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.foundation.border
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
 * 鄰居 (0.80.17): a round button on the left of the island page, with the neighbours' faces.
 * One neighbour: straight there. Several 摯友: a list to pick whose island to visit.
 */
@Composable
fun NeighborButton(vm: GameViewModel, modifier: Modifier = Modifier) {
    val list = vm.neighbors
    if (list.isEmpty()) return
    Surface(
        onClick = vm::openNeighbors,
        color = LocalGameTokens.current.mapScrim,
        shape = RoundedCornerShape(20.dp),
        modifier = modifier.heightIn(min = TouchTarget).coachMark("neighbor-handle").testTag("neighbor-handle"),
    ) {
        Column(Modifier.padding(horizontal = Spacing.sm, vertical = Spacing.sm), horizontalAlignment = Alignment.CenterHorizontally) {
            // Up to three faces, overlapping a little.
            Box {
                list.take(3).forEachIndexed { i, n ->
                    NeighborFace(vm, n, Modifier.padding(start = (i * 18).dp).size(32.dp).border(2.dp, Color.White, CircleShape))
                }
            }
            Spacer(Modifier.size(2.dp))
            Text(
                if (list.size > 1) tr("鄰居 ${list.size}", "Next door ${list.size}") else tr("鄰居", "Next door"),
                style = MaterialTheme.typography.labelMedium,
                color = Color.White,
            )
        }
    }
}

/**
 * 朋友 and 信箱 (0.82.3): two round buttons at the top of the map's right-hand column, in the
 * same style as the map controls under them (they used to be big tiles at the bottom left, over
 * the island). The red badge counts unread mail and friend requests waiting for an answer.
 */
@Composable
fun HomeCornerButtons(vm: GameViewModel) {
    BadgeMapButton(Glyph.MAIL, tr("信箱", "Inbox"), count = vm.inboxUnread, tag = "home-inbox", onClick = vm::openInbox)
    BadgeMapButton(Glyph.PEOPLE, tr("朋友", "Friends"), count = vm.friendRequestsWaiting, tag = "home-friends", onClick = vm::openFriends)
}

@Composable
private fun BadgeMapButton(glyph: Glyph, label: String, count: Int, tag: String, onClick: () -> Unit) {
    Box {
        androidx.compose.material3.FilledIconButton(
            onClick = onClick,
            colors = androidx.compose.material3.IconButtonDefaults.filledIconButtonColors(
                containerColor = LocalGameTokens.current.mapScrim,
                contentColor = Color.White,
            ),
            modifier = Modifier.size(TouchTarget).coachMark(tag).testTag(tag),
        ) { GlyphIcon(glyph, contentDescription = if (count > 0) tr("$label（$count）", "$label ($count)") else label, size = IconSize.md) }
        if (count > 0) {
            Box(
                Modifier.align(Alignment.TopEnd).offset(x = 4.dp, y = (-4).dp)
                    .size(20.dp).clip(CircleShape).background(Color(0xFFE53935))
                    .border(2.dp, Color.White, CircleShape).testTag("$tag-dot"),
                contentAlignment = Alignment.Center,
            ) {
                Text(if (count > 9) "9+" else "$count", style = MaterialTheme.typography.labelSmall, color = Color.White, maxLines = 1)
            }
        }
    }
}

/** Whose island to visit, when there are several 摯友. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NeighborPicker(vm: GameViewModel) {
    ModalBottomSheet(
        onDismissRequest = { vm.neighborPickerOpen = false },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        modifier = Modifier.buttonSounds(),
    ) {
        Column(
            Modifier.fillMaxWidth().padding(start = Spacing.lg, end = Spacing.lg, bottom = Spacing.xl).testTag("neighbor-picker"),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            Text(tr("要去誰的島？", "Whose island?"), style = MaterialTheme.typography.titleLarge)
            HelpText(tr("你的摯友住在隔壁，可以幫忙蓋建築、在留言板留言。", "Your best friends live next door: help them build and write on their board."))
            vm.neighbors.forEachIndexed { i, n ->
                val island = vm.neighborIslands[n.key]
                val bond = (n as? Neighbor.BestFriend)?.let { vm.bonds[it.friend.userId] }
                Surface(
                    onClick = { vm.neighborPickerOpen = false; vm.openNeighbor(i) },
                    shape = MaterialTheme.shapes.large,
                    color = if (vm.neighborIndex == i) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth().testTag("neighbor-pick-$i"),
                ) {
                    Row(Modifier.padding(Spacing.md), verticalAlignment = Alignment.CenterVertically) {
                        NeighborFace(vm, n, Modifier.size(48.dp))
                        Spacer(Modifier.width(Spacing.md))
                        Column(Modifier.weight(1f)) {
                            Text(n.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                listOfNotNull(
                                    island?.islandName?.let { tr("「$it」", "“$it”") },
                                    island?.let { "Lv ${it.level}" },
                                    bond?.let { tr("友誼 Lv${it.level}", "Friendship Lv${it.level}") },
                                ).joinToString(tr("・", " · ")).ifEmpty { if (n is Neighbor.Npc) tr("NPC 鄰居", "NPC neighbour") else tr("摯友", "Best friend") },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Text(tr("前往 ›", "Go ›"), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
    }
}

/** A neighbour's face: the 摯友's own island owner, or 汐川's portrait. */
@Composable
private fun NeighborFace(vm: GameViewModel, n: Neighbor, modifier: Modifier = Modifier) {
    when (n) {
        Neighbor.Npc -> Box(modifier.clip(CircleShape).background(Color(0xFFDCEFC8)), contentAlignment = Alignment.Center) {
            PixelArt(NpcNeighbor.art, Modifier.fillMaxSize().padding(3.dp).semantics { contentDescription = n.name })
        }
        is Neighbor.BestFriend -> OwnerFace(vm.friendAvatars[n.friend.userId], modifier.semantics { contentDescription = n.name })
    }
}

/**
 * The bar under a neighbour's island while the camera is on it (0.80.0: the islands share one
 * map): who lives there, ‹ › between several, help build from your bag, the board, and back home.
 */
@Composable
fun NeighborBar(vm: GameViewModel) {
    val n = vm.currentNeighbor ?: return
    val island = vm.neighborIsland
    val inventory by vm.inventory.collectAsStateWithLifecycle()
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        modifier = Modifier.fillMaxWidth().testTag("neighbor-bar"),
    ) {
        Column(Modifier.padding(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                NeighborFace(vm, n, Modifier.size(40.dp))
                Spacer(Modifier.width(Spacing.sm))
                Column(Modifier.weight(1f)) {
                    Text(
                        island?.islandName?.let { tr("「$it」", "“$it”") } ?: tr("${n.name} 的島", "${n.name}’s island"),
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("neighbor-name"),
                    )
                    Text(
                        tr("朋友・", "Friend・") +
                            n.name + (island?.let { "・Lv ${it.level}" } ?: "") +
                            ((n as? Neighbor.BestFriend)?.let { vm.bonds[it.friend.userId] }?.let { tr("・友誼 Lv${it.level}", " · Friendship Lv${it.level}") } ?: ""),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                TextButton(onClick = vm::leaveNeighbor, modifier = Modifier.heightIn(min = TouchTarget).coachMark("neighbor-home").testTag("neighbor-home")) {
                    Text(tr("‹ 返回", "‹ Back"))
                }
            }
            vm.neighborError?.let { HelpText(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.testTag("neighbor-error")) }
            if (!vm.helpBuilding) {
                HelpText(
                    when (n) {
                        Neighbor.Npc -> tr(
                            "汐川跟你同等級，島跟著你一起長大。找個好友互設摯友，對方的島就會出現在這裡。",
                            "Shio is your level and his island grows with yours. Make a friend your best friend and their island appears here.",
                        )
                        is Neighbor.BestFriend -> when {
                            vm.canHelpBuild(n.friend.userId) -> tr("你蓋的建築，對方下次打開 App 就會出現在島上。", "What you build shows up on their island next time they open the app.")
                            vm.askedToBuild(n.friend.userId) -> tr("已經申請了，${n.name} 同意後就能幫忙蓋。", "Asked; you can build once ${n.name} agrees.")
                            else -> tr("要幫 ${n.name} 蓋建築，得先經過對方同意。", "${n.name} has to agree before you can build here.")
                        }
                    },
                )
                // 0.81.9: helping build needs the owner's yes first.
                val friendId = (n as? Neighbor.BestFriend)?.friend?.userId
                val allowed = friendId == null || vm.canHelpBuild(friendId)
                val asked = friendId != null && vm.askedToBuild(friendId)
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    Button(
                        onClick = vm::startHelpBuild,
                        enabled = island != null && !asked && (!allowed || (vm.neighborHelpLeft ?: 1) > 0),
                        shapes = ButtonDefaults.shapes(),
                        modifier = Modifier.weight(1f).heightIn(min = TouchTarget).testTag("help-build"),
                    ) {
                        GlyphIcon(Glyph.HAMMER, contentDescription = null, size = IconSize.sm)
                        Spacer(Modifier.width(Spacing.xs))
                        Text(
                            when {
                                allowed -> tr("幫忙蓋", "Help build") + (vm.neighborHelpLeft?.let { tr("（剩 $it）", " ($it left)") } ?: "")
                                asked -> tr("等對方同意", "Waiting for a yes")
                                else -> tr("申請幫忙蓋", "Ask to help build")
                            },
                            maxLines = 1,
                        )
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
                    if (vm.canUndoHelp) HelpUndoButton(vm)
                }
            } else {
                val bag = inventory.filter { (t, c) -> c > 0 && !t.isAnimal }.keys.sortedBy { it.cost }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (vm.helpType == null) tr("從背包選一個送給 ${n.name}", "Pick something from your bag for ${n.name}") else tr("點對方島上的空地放下「${vm.helpType!!.label}」", "Tap an empty tile on their island to place the ${vm.helpType!!.label}"),
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.weight(1f),
                    )
                    HelpUndoButton(vm)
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
                val limit = vm.helpLimit(n)
                HelpText(
                    tr("這座島每天 $limit 次（友誼等級越高越多）；送出的建築從你的背包扣掉，每天前 ${BestFriendRules.HELP_PER_DAY} 次有金幣謝禮。離開這座島之前，對方還沒收下的可以按上一步收回。", "$limit a day on this island (more as your friendship grows); it comes out of your bag, and your first ${BestFriendRules.HELP_PER_DAY} a day earn a coin thank-you. Until you leave, Undo takes back what they haven’t received yet."),
                )
            }
        }
    }
}

/** 上一步 on a neighbour's island: takes back the last building placed there this visit. */
@Composable
private fun HelpUndoButton(vm: GameViewModel) {
    androidx.compose.material3.OutlinedIconButton(
        onClick = vm::undoHelp,
        enabled = vm.canUndoHelp,
        shapes = androidx.compose.material3.IconButtonDefaults.shapes(),
        modifier = Modifier.size(TouchTarget).testTag("help-undo"),
    ) { GlyphIcon(Glyph.UNDO, contentDescription = tr("上一步", "Undo"), size = IconSize.md) }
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
