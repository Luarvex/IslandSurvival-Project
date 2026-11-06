package com.islandsurvival.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.islandsurvival.app.domain.Friend
import com.islandsurvival.app.domain.GiftRules
import com.islandsurvival.app.domain.ShopItem

/** Settings → 好友: add friends, answer requests, visit, send gifts, invite to build. */
@Composable
fun FriendsCard(vm: GameViewModel, onSignIn: () -> Unit) {
    LaunchedEffect(vm.cloudSignedIn) { vm.loadFriends() }
    if (!vm.cloudSignedIn) {
        AppCard(Modifier.testTag("friends")) {
            SectionTitle("好友")
            HelpText("登入後就能加好友：參觀彼此的島、互送物資，還能邀請好友來你的島一起建造。")
            Button(onClick = onSignIn, shapes = ButtonDefaults.shapes(), modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget)) { Text("去登入") }
        }
        return
    }
    AppCard(Modifier.testTag("friends")) {
        SectionTitle("加好友") { if (vm.friendsLoading) LoadingIndicator(Modifier.size(24.dp)) }
        var name by rememberSaveable { mutableStateOf("") }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it.trim().lowercase().take(20) },
                label = { Text("對方的玩家 ID") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                modifier = Modifier.weight(1f).testTag("friend-username"),
            )
            Button(
                onClick = { vm.addFriend(name); name = "" },
                enabled = name.length >= 3 && !vm.friendsLoading,
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier.heightIn(min = TouchTarget).testTag("friend-add"),
            ) { Text("邀請") }
        }
        HelpText(if (vm.myUsername == null) "先到 設定 → 帳號 設定你的玩家 ID，朋友才能找到你。輸入對方的玩家 ID，對方接受後你們就是好友。" else "輸入對方的玩家 ID（你的是 @${vm.myUsername}）。對方接受後，你們就是好友。")
        vm.friendsError?.let { HelpText(it, color = MaterialTheme.colorScheme.error) }
    }

    val incoming = vm.friends.filter { it.incoming }
    if (incoming.isNotEmpty()) {
        AppCard(Modifier.testTag("friend-requests")) {
            SectionTitle("好友邀請（${incoming.size}）")
            incoming.forEachIndexed { i, f ->
                if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                ListRow(
                    title = f.name,
                    supporting = listOfNotNull(f.username?.let { "@$it" }, "Lv ${f.level}").joinToString("・"),
                    glyph = Glyph.VERIFIED,
                    trailing = {
                        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                            TextButton(onClick = { vm.answerFriend(f, false) }) { Text("拒絕") }
                            Button(onClick = { vm.answerFriend(f, true) }, shapes = ButtonDefaults.shapes(), modifier = Modifier.testTag("friend-accept")) { Text("接受") }
                        }
                    },
                )
            }
        }
    }

    val accepted = vm.friends.filter { it.accepted }
    var giftTo by remember { mutableStateOf<Friend?>(null) }
    var removing by remember { mutableStateOf<Friend?>(null) }
    AppCard(Modifier.testTag("friend-list")) {
        SectionTitle("我的好友（${accepted.size}）") {
            TextButton(onClick = vm::loadFriends, enabled = !vm.friendsLoading) { Text("重新整理") }
        }
        if (accepted.isEmpty()) HelpText("還沒有好友。從上面輸入玩家 ID 邀請朋友吧！")
        accepted.forEachIndexed { i, f ->
            if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            FriendRow(vm, f, onGift = { giftTo = f }, onRemove = { removing = f })
        }
        val outgoing = vm.friends.filter { !it.accepted && !it.incoming }
        if (outgoing.isNotEmpty()) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            HelpText("等待對方回覆")
            outgoing.forEach { f ->
                ListRow(
                    title = f.name,
                    supporting = f.username?.let { "@$it" },
                    glyph = Glyph.BELL,
                    trailing = { TextButton(onClick = { vm.removeFriend(f) }) { Text("取消邀請") } },
                )
            }
        }
    }

    giftTo?.let { f -> GiftDialog(vm, f, onDismiss = { giftTo = null }) }
    removing?.let { f ->
        AlertDialog(
            onDismissRequest = { removing = null },
            title = { Text("解除和 ${f.name} 的好友關係？") },
            text = { Text("彼此的建造邀請也會一起取消。") },
            confirmButton = { TextButton(onClick = { vm.removeFriend(f); removing = null }) { Text("解除", color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { removing = null }) { Text("取消") } },
        )
    }
}

@Composable
private fun FriendRow(vm: GameViewModel, f: Friend, onGift: () -> Unit, onRemove: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(vertical = Spacing.xs).testTag("friend-${f.username ?: f.userId}"), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(f.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                HelpText(
                    listOfNotNull(f.islandName?.let { "「$it」" }, "Lv ${f.level}", if (f.iCanBuild) "邀請你一起建造" else null).joinToString("・"),
                )
            }
            TextButton(onClick = onRemove) { Text("解除") }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            Button(
                onClick = { vm.visitFriend(f) },
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier.weight(1f).heightIn(min = TouchTarget).testTag("friend-visit"),
            ) { Text(if (f.iCanBuild) "參觀・一起蓋" else "參觀") }
            FilledTonalButton(
                onClick = onGift,
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier.weight(1f).heightIn(min = TouchTarget).testTag("friend-gift"),
            ) { Text("送禮") }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("讓他來我的島一起建造", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            Switch(checked = f.theyCanBuild, onCheckedChange = { vm.inviteToBuild(f, it) }, modifier = Modifier.testTag("friend-invite"))
        }
    }
}

/** Pick coins or an item from the bag, and how many; sent at once. */
@Composable
private fun GiftDialog(vm: GameViewModel, f: Friend, onDismiss: () -> Unit) {
    val player by vm.player.collectAsStateWithLifecycle()
    val items by vm.items.collectAsStateWithLifecycle()
    val owned = GiftRules.ITEMS.filter { (items[it] ?: 0) > 0 }
    var item by remember { mutableStateOf<ShopItem?>(null) }
    val max = if (item == null) minOf(GiftRules.MAX_COINS, player?.coins ?: 0) else minOf(GiftRules.MAX_ITEMS, items[item] ?: 0)
    var amount by remember(item) { mutableIntStateOf(if (item == null) minOf(100, max) else 1) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("送禮給 ${f.name}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    item { FilterChip(selected = item == null, onClick = { item = null }, label = { Text("金幣") }) }
                    items(owned, key = { it.name }) { s ->
                        FilterChip(selected = item == s, onClick = { item = s }, label = { Text("${s.label} ×${items[s] ?: 0}") })
                    }
                }
                if (max <= 0) {
                    HelpText(if (item == null) "金幣不夠" else "背包裡沒有", color = MaterialTheme.colorScheme.error)
                } else {
                    QuantityStepper(amount.coerceIn(1, max), { amount = it }, 1..max, tag = "gift")
                    HelpText("每天最多送 ${GiftRules.PER_DAY} 次；金幣一次最多 ${GiftRules.MAX_COINS}，道具一次最多 ${GiftRules.MAX_ITEMS} 個。對方下次打開 App 就會收到。")
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { vm.sendGift(f, item, amount.coerceIn(1, max)); onDismiss() },
                enabled = max > 0,
                modifier = Modifier.testTag("gift-send"),
            ) { Text("送出") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } },
    )
}

/** A friend's island, full screen: look around, and build there when invited. */
@Composable
fun VisitScreen(vm: GameViewModel) {
    val f = vm.visiting ?: return
    val island = vm.visitIsland
    val inventory by vm.inventory.collectAsStateWithLifecycle()
    androidx.activity.compose.BackHandler { vm.closeVisit() }
    Column(Modifier.fillMaxSize().testTag("visit")) {
        ScreenHeader(
            title = island?.islandName?.let { "「$it」" } ?: "${f.name} 的島",
            subtitle = island?.let { "${it.name} 的島・Lv ${it.level}" },
            onBack = { vm.closeVisit() },
        )
        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            when {
                vm.visitError != null -> HelpText(vm.visitError!!, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(Spacing.lg))
                island == null -> LoadingIndicator(Modifier.size(56.dp))
                else -> IsoIslandView(
                    world = island.tiles,
                    buildings = island.buildings,
                    hp = 1,
                    maxHp = 1,
                    mode = if (island.canBuild && vm.visitBuilding != null) IsoMode.BUILD else IsoMode.VIEW,
                    frontier = emptySet(),
                    onTileTap = if (island.canBuild) { x, y -> vm.buildOnFriendIsland(x, y) } else null,
                    modifier = Modifier.fillMaxSize().testTag("visit-map"),
                )
            }
        }
        if (island != null) {
            Surface(color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    if (!island.canBuild) {
                        HelpText("這是 ${f.name} 最近一次備份到雲端的島。對方在好友頁打開「讓他來我的島一起建造」，你就能在這裡幫忙蓋。")
                    } else {
                        val bag = com.islandsurvival.app.domain.BuildingType.entries.filter { it.removable && (inventory[it] ?: 0) > 0 }
                        HelpText(
                            if (vm.visitBuilding == null) "選一個背包裡的建築，再點對方的空地。建築會從你的背包送出。"
                            else "點空地放下「${vm.visitBuilding!!.label}」",
                        )
                        if (bag.isEmpty()) {
                            HelpText("你的背包裡還沒有建築", color = MaterialTheme.colorScheme.error)
                        } else {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                                items(bag, key = { it.name }) { type ->
                                    FilterChip(
                                        selected = vm.visitBuilding == type,
                                        onClick = { vm.visitBuilding = if (vm.visitBuilding == type) null else type },
                                        leadingIcon = { SpriteIcon(type, Modifier.size(28.dp)) },
                                        label = { Text("${type.label} ×${inventory[type] ?: 0}") },
                                        modifier = Modifier.heightIn(min = TouchTarget).testTag("visit-pick-${type.name}"),
                                    )
                                }
                            }
                        }
                    }
                    OutlinedButton(onClick = { vm.closeVisit(home = true) }, modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget).testTag("visit-home")) { Text("回到我的島") }
                    Spacer(Modifier.size(0.dp))
                }
            }
        }
    }
}
