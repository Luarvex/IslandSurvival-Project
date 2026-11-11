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

/** Settings → 好友: add friends, answer requests, visit, send gifts, invite to build. */
@Composable
fun FriendsCard(vm: GameViewModel, onSignIn: () -> Unit) {
    LaunchedEffect(vm.cloudSignedIn) {
        vm.loadFriends()
        vm.loadBlocked()
    }
    if (!vm.cloudSignedIn) {
        AppCard(Modifier.testTag("friends")) {
            SectionTitle("好友")
            HelpText("登入後可加好友：參觀島嶼、送禮。")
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
        HelpText(if (vm.myUsername == null) "先到 設定 → 帳號 設定你的玩家 ID" else "你的玩家 ID：@${vm.myUsername}")
        vm.friendsError?.let { HelpText(it, color = MaterialTheme.colorScheme.error) }
    }

    // 檢舉／封鎖 one player (a friend or someone asking to be one).
    var acting by remember { mutableStateOf<Friend?>(null) }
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
                            if (f.username != null) TextButton(onClick = { acting = f }, modifier = Modifier.testTag("request-report")) { Text("檢舉") }
                            Button(onClick = { vm.answerFriend(f, true) }, shapes = ButtonDefaults.shapes(), modifier = Modifier.testTag("friend-accept")) { Text("接受") }
                        }
                    },
                )
            }
        }
    }

    val accepted = vm.friends.filter { it.accepted }
    var removing by remember { mutableStateOf<Friend?>(null) }
    AppCard(Modifier.testTag("friend-list")) {
        SectionTitle("我的好友（${accepted.size}）") {
            TextButton(onClick = vm::loadFriends, enabled = !vm.friendsLoading) { Text("重新整理") }
        }
        if (accepted.isEmpty()) HelpText("還沒有好友")
        accepted.forEachIndexed { i, f ->
            if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            FriendRow(vm, f, onGift = { vm.openGift(f) }, onRemove = { removing = f }, onReport = { acting = f })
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

    acting?.let { f ->
        PlayerActionsDialog(vm, f.username ?: return@let, f.name) { acting = null }
    }
    BlockedCard(vm)

    removing?.let { f ->
        AlertDialog(
            modifier = Modifier.buttonSounds(),
            onDismissRequest = { removing = null },
            title = { Text("解除和 ${f.name} 的好友關係？") },
            confirmButton = { TextButton(onClick = { vm.removeFriend(f); removing = null }) { Text("解除", color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { removing = null }) { Text("取消") } },
        )
    }
}

@Composable
private fun FriendRow(vm: GameViewModel, f: Friend, onGift: () -> Unit, onRemove: () -> Unit, onReport: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(vertical = Spacing.xs).testTag("friend-${f.username ?: f.userId}"), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(f.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                HelpText(
                    listOfNotNull(f.islandName?.let { "「$it」" }, "Lv ${f.level}").joinToString("・"),
                )
            }
            if (f.username != null) {
                TextButton(onClick = onReport, modifier = Modifier.testTag("friend-report")) { Text("檢舉") }
            }
            TextButton(onClick = onRemove) { Text("解除") }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            Button(
                onClick = { vm.visitFriend(f) },
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier.weight(1f).heightIn(min = TouchTarget).testTag("friend-visit"),
            ) { Text("參觀") }
            FilledTonalButton(
                onClick = { vm.openFriendFocus(f) },
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier.weight(1f).heightIn(min = TouchTarget).testTag("friend-focus-open"),
            ) { Text("專注紀錄", maxLines = 1) }
            FilledTonalButton(
                onClick = onGift,
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier.weight(1f).heightIn(min = TouchTarget).testTag("friend-gift"),
            ) { Text("送禮") }
        }
    }
}

/** A friend's island, full screen, to look around (friends can't build on each other's islands). */
@Composable
fun VisitScreen(vm: GameViewModel) {
    val f = vm.visiting ?: return
    val island = vm.visitIsland
    androidx.activity.compose.BackHandler { vm.closeVisit() }
    // The friend's island shows the same time of day as home (sky, light, lamps after dark).
    var phase by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(vm.dayPhase()) }
    androidx.compose.runtime.LaunchedEffect(Unit) {
        while (true) {
            kotlinx.coroutines.delay(60_000)
            phase = vm.dayPhase()
        }
    }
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
                    mode = IsoMode.VIEW,
                    frontier = emptySet(),
                    onTileTap = null,
                    phase = phase,
                    modifier = Modifier.fillMaxSize().testTag("visit-map"),
                )
            }
        }
        if (island != null) {
            Surface(color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    OutlinedButton(onClick = { vm.closeVisit(home = true) }, modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget).testTag("visit-home")) { Text("回到我的島") }
                    Spacer(Modifier.size(0.dp))
                }
            }
        }
    }
}
