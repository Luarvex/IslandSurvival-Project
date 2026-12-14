package com.islandsurvival.app.ui

import com.islandsurvival.app.domain.tr
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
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
        vm.loadNeighbors()
    }
    if (!vm.cloudSignedIn) {
        AppCard(Modifier.testTag("friends")) {
            SectionTitle(tr("好友", "Friends"))
            HelpText(tr("登入後可加好友：參觀島嶼、送禮。", "Sign in to add friends: visit islands, send gifts."))
            Button(onClick = onSignIn, shapes = ButtonDefaults.shapes(), modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget)) { Text(tr("去登入", "Sign in")) }
        }
        return
    }
    AppCard(Modifier.testTag("friends")) {
        vm.activeBan?.let { SocialBanNotice(it) }
        SectionTitle(tr("加好友", "Add a friend")) { if (vm.friendsLoading) LoadingIndicator(Modifier.size(24.dp)) }
        var name by rememberSaveable { mutableStateOf("") }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it.trim().lowercase().take(20) },
                label = { Text(tr("對方的玩家 ID", "Their player ID")) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                modifier = Modifier.weight(1f).testTag("friend-username"),
            )
            Button(
                onClick = { vm.addFriend(name); name = "" },
                enabled = name.length >= 3 && !vm.friendsLoading,
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier.heightIn(min = TouchTarget).testTag("friend-add"),
            ) { Text(tr("邀請", "Invite")) }
        }
        // 1.0.0: in person, a QR code is quicker than typing an ID.
        val context = androidx.compose.ui.platform.LocalContext.current
        var showQr by remember { mutableStateOf(false) }
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            OutlinedButton(
                onClick = { vm.scanJoinCode(context) },
                modifier = Modifier.weight(1f).heightIn(min = TouchTarget).testTag("friend-scan"),
            ) { Text(tr("掃 QR code", "Scan QR code")) }
            OutlinedButton(
                onClick = { showQr = true },
                enabled = vm.myUsername != null,
                modifier = Modifier.weight(1f).heightIn(min = TouchTarget).testTag("friend-my-qr"),
            ) { Text(tr("我的 QR code", "My QR code")) }
        }
        val me = vm.myUsername
        if (showQr && me != null) {
            QrDialog(
                title = "@$me",
                text = com.islandsurvival.app.domain.JoinLink.friendUrl(me),
                caption = tr("請朋友用孤島求生的「掃 QR code」掃這個，就會送出好友邀請", "Have your friend scan this in Island Survival to send you a friend request"),
                onDismiss = { showQr = false },
            )
        }
        HelpText(if (vm.myUsername == null) tr("先到 設定 → 帳號 設定你的玩家 ID", "Set your player ID first in Settings → Account") else tr("你的玩家 ID：@${vm.myUsername}", "Your player ID: @${vm.myUsername}"))
        vm.friendsError?.let { HelpText(it, color = MaterialTheme.colorScheme.error) }
    }

    // 檢舉／封鎖 one player (a friend or someone asking to be one).
    var acting by remember { mutableStateOf<Friend?>(null) }
    val incoming = vm.friends.filter { it.incoming }
    if (incoming.isNotEmpty()) {
        AppCard(Modifier.testTag("friend-requests")) {
            SectionTitle(tr("好友邀請（${incoming.size}）", "Friend requests (${incoming.size})"))
            incoming.forEachIndexed { i, f ->
                if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                ListRow(
                    title = f.name,
                    supporting = listOfNotNull(f.username?.let { "@$it" }, "Lv ${f.level}").joinToString(tr("・", " · ")),
                    glyph = Glyph.VERIFIED,
                    trailing = {
                        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                            TextButton(onClick = { vm.answerFriend(f, false) }) { Text(tr("拒絕", "Decline")) }
                            if (f.username != null) TextButton(onClick = { acting = f }, modifier = Modifier.testTag("request-report")) { Text(tr("檢舉", "Report")) }
                            Button(onClick = { vm.answerFriend(f, true) }, shapes = ButtonDefaults.shapes(), modifier = Modifier.testTag("friend-accept")) { Text(tr("接受", "Accept")) }
                        }
                    },
                )
            }
        }
    }

    val accepted = vm.friends.filter { it.accepted }
    var removing by remember { mutableStateOf<Friend?>(null) }
    androidx.compose.runtime.LaunchedEffect(vm.friends) { vm.loadFriendAvatars() }
    AppCard(Modifier.testTag("friend-list")) {
        SectionTitle(tr("我的好友（${accepted.size}）", "My friends (${accepted.size})")) {
            if (vm.bondsReady) TextButton(onClick = { vm.bondInfoOpen = true }, modifier = Modifier.testTag("bond-info-open")) { Text(tr("友誼等級", "Friendship")) }
            TextButton(onClick = vm::loadFriends, enabled = !vm.friendsLoading) { Text(tr("重新整理", "Refresh")) }
        }
        if (accepted.isEmpty()) HelpText(tr("還沒有好友", "No friends yet"))
        // 友誼加成 (0.80.20): lasting, from the closest friendship.
        if (vm.bondsReady) {
            val buff = vm.bondBuff
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = if (buff.none) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.tertiaryContainer,
                modifier = Modifier.fillMaxWidth().testTag("bond-buff"),
            ) {
                Column(Modifier.padding(Spacing.sm)) {
                    val from = vm.bondBuffFriend
                    Text(
                        if (buff.none || from == null) tr("友誼加成：還沒有", "Friendship bonus: none yet")
                        else tr("友誼加成：來自和 ${from.name} 的友誼（Lv${vm.bestBondLevel}）", "Friendship bonus: from ${from.name} (Lv${vm.bestBondLevel})"),
                        style = MaterialTheme.typography.titleSmall,
                    )
                    Text(
                        if (buff.none || from == null) tr("和任一位好友的友誼到 Lv2，就會有永久加成，等級越高越多，雙方都有。", "Reach friendship Lv2 with anyone for a lasting bonus that grows with the level, for both of you.")
                        else buff.lines().joinToString(tr("、", ", ")) + tr("。加成不會疊加，只算友誼最高的那一位；每位好友的加成寫在各自的友誼欄位裡。", ". Bonuses don’t stack: only your closest friendship counts. Each friend’s bonus is under their friendship."),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        }
        accepted.forEachIndexed { i, f ->
            if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            FriendRow(vm, f, onGift = { vm.openGift(f) }, onRemove = { removing = f }, onReport = { acting = f })
        }
        val outgoing = vm.friends.filter { !it.accepted && !it.incoming }
        if (outgoing.isNotEmpty()) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            HelpText(tr("等待對方回覆", "Waiting for them to reply"))
            outgoing.forEach { f ->
                ListRow(
                    title = f.name,
                    supporting = f.username?.let { "@$it" },
                    glyph = Glyph.BELL,
                    trailing = { TextButton(onClick = { vm.removeFriend(f) }) { Text(tr("取消邀請", "Cancel request")) } },
                )
            }
        }
    }

    acting?.let { f ->
        PlayerActionsDialog(vm, f.username ?: return@let, f.name) { acting = null }
    }
    if (vm.bondInfoOpen) BondInfoSheet(onDismiss = { vm.bondInfoOpen = false })
    BlockedCard(vm)

    removing?.let { f ->
        AlertDialog(
            modifier = Modifier.buttonSounds(),
            onDismissRequest = { removing = null },
            title = { Text(tr("解除和 ${f.name} 的好友關係？", "Remove ${f.name} from your friends?")) },
            confirmButton = { TextButton(onClick = { vm.removeFriend(f); removing = null }) { Text(tr("解除", "Remove"), color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { removing = null }) { Text(tr("取消", "Cancel")) } },
        )
    }
}

@Composable
private fun FriendRow(vm: GameViewModel, f: Friend, onGift: () -> Unit, onRemove: () -> Unit, onReport: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(vertical = Spacing.xs).testTag("friend-${f.username ?: f.userId}"), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            // Their island owner, as they dressed them (0.80.17).
            OwnerFace(vm.friendAvatars[f.userId], Modifier.size(44.dp).testTag("friend-face"))
            Spacer(Modifier.size(Spacing.sm))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(f.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                }
                HelpText(
                    listOfNotNull(f.islandName?.let { tr("「$it」", "“$it”") }, "Lv ${f.level}").joinToString(tr("・", " · ")),
                )
            }
            if (f.username != null) {
                TextButton(onClick = onReport, modifier = Modifier.testTag("friend-report")) { Text(tr("檢舉", "Report")) }
            }
            TextButton(onClick = onRemove) { Text(tr("解除", "Remove")) }
        }
        vm.bonds[f.userId]?.let { BondRow(vm, f, it) }
        // 0.81.9: who may help build on the player's island.
        when {
            vm.friendAsksToBuild(f.userId) -> Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = MaterialTheme.shapes.small, modifier = Modifier.fillMaxWidth().testTag("build-ask")) {
                Row(Modifier.padding(start = Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                    Text(tr("${f.name} 想幫你蓋建築", "${f.name} wants to help build"), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSecondaryContainer, modifier = Modifier.weight(1f))
                    TextButton(onClick = { vm.revokeBuild(f) }, modifier = Modifier.testTag("build-decline")) { Text(tr("拒絕", "Decline")) }
                    TextButton(onClick = { vm.allowBuild(f) }, modifier = Modifier.testTag("build-allow")) { Text(tr("同意", "Agree")) }
                }
            }
            vm.friendMayBuild(f.userId) -> Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.testTag("build-allowed")) {
                HelpText(tr("${f.name} 可以幫你蓋建築", "${f.name} can help build on your island"), modifier = Modifier.weight(1f))
                TextButton(onClick = { vm.revokeBuild(f) }, modifier = Modifier.testTag("build-revoke")) { Text(tr("取消權限", "Take back")) }
            }
            else -> TextButton(onClick = { vm.allowBuild(f) }, modifier = Modifier.testTag("build-allow")) {
                Text(tr("允許 ${f.name} 幫我蓋建築", "Let ${f.name} build on my island"))
            }
        }
        // 0.81.7: focused at the same time today.
        vm.cofocusToday[f.userId]?.let { m ->
            Surface(color = MaterialTheme.colorScheme.tertiaryContainer, shape = MaterialTheme.shapes.small, modifier = Modifier.testTag("friend-cofocus")) {
                Text(
                    tr("今天一起專注了 $m 分鐘 ✓", "Focused together for $m min today ✓"),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                    modifier = Modifier.padding(horizontal = Spacing.sm, vertical = Spacing.xs),
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            Button(
                onClick = { vm.visitFriendIsland(f) },
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier.weight(1f).heightIn(min = TouchTarget).testTag("friend-visit"),
            ) { Text(tr("拜訪島嶼", "Visit island"), maxLines = 1) }
            FilledTonalButton(
                onClick = { vm.openFriendFocus(f) },
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier.weight(1f).heightIn(min = TouchTarget).testTag("friend-focus-open"),
            ) { Text(tr("專注紀錄", "Focus"), maxLines = 1) }
            FilledTonalButton(
                onClick = onGift,
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier.weight(1f).heightIn(min = TouchTarget).testTag("friend-gift"),
            ) { Text(tr("送禮", "Gift")) }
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
            title = island?.islandName?.let { tr("「$it」", "“$it”") } ?: tr("${f.name} 的島", "${f.name}’s island"),
            subtitle = island?.let { tr("${it.name} 的島・Lv ${it.level}", "${it.name}’s island・Lv ${it.level}") },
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
                    OutlinedButton(onClick = { vm.closeVisit(home = true) }, modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget).testTag("visit-home")) { Text(tr("回到我的島", "Back to my island")) }
                    Spacer(Modifier.size(0.dp))
                }
            }
        }
    }
}

/** 友誼等級 with this friend: the level and its name, the bar to the next, and a waiting gift. */
@Composable
private fun BondRow(vm: GameViewModel, f: Friend, b: com.islandsurvival.app.domain.Bond) {
    val rules = com.islandsurvival.app.domain.BondRules
    Column(Modifier.fillMaxWidth().testTag("bond-${f.username ?: f.userId}"), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            GlyphIcon(Glyph.HEART, contentDescription = null, size = IconSize.sm, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.size(Spacing.xs))
            Text(
                tr("友誼 Lv${b.level}・${rules.title(b.level)}", "Friendship Lv${b.level} · ${rules.title(b.level)}"),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f),
            )
            Text(
                b.toNext?.let { tr("再 $it 點升級", "$it to go") } ?: tr("已滿級", "Max level"),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        LinearMeter(b.progress, MaterialTheme.colorScheme.primary)
        HelpText(
            if (b.todayLeft > 0) tr("今天一起累積了 ${b.today} 點，還能再拿 ${b.todayLeft} 點", "${b.today} points together today; ${b.todayLeft} more to go")
            else tr("今天的 ${rules.DAILY_CAP} 點拿滿了，明天再一起加油", "Today’s ${rules.DAILY_CAP} points are in. More tomorrow"),
        )
        BondBuffLine(vm, f, b)
        b.unclaimed.firstOrNull()?.let { level ->
            FilledTonalButton(
                onClick = { vm.claimBond(f) },
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget).testTag("bond-claim"),
            ) {
                Text(
                    tr("領 Lv$level 友誼禮：", "Take the Lv$level gift: ") + rules.reward(level).lines().joinToString(tr("、", ", ")),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/**
 * 0.85.14: the 友誼加成 this friendship gives, on the friend's own row, and whether it is the
 * one in effect (bonuses don't stack: only the closest friendship counts).
 */
@Composable
private fun BondBuffLine(vm: GameViewModel, f: Friend, b: com.islandsurvival.app.domain.Bond) {
    val rules = com.islandsurvival.app.domain.BondRules
    val buff = rules.buff(b.level)
    val tag = Modifier.testTag("bond-buff-${f.username ?: f.userId}")
    if (buff.none) {
        HelpText(tr("友誼到 Lv2，你們倆都會有加成：", "At friendship Lv2 you both get: ") + rules.buff(2).lines().joinToString(tr("、", ", ")), modifier = tag)
        return
    }
    val active = vm.bondBuffFriend
    val lines = buff.lines().joinToString(tr("、", ", "))
    if (active?.userId == f.userId) {
        Surface(color = MaterialTheme.colorScheme.tertiaryContainer, shape = MaterialTheme.shapes.small, modifier = tag) {
            Text(
                tr("友誼加成生效中：$lines（你們倆都有）", "Friendship bonus active: $lines (both of you)"),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onTertiaryContainer,
                modifier = Modifier.padding(horizontal = Spacing.sm, vertical = Spacing.xs),
            )
        }
    } else {
        HelpText(
            tr("友誼加成：$lines（沒生效：加成不疊加，現在用的是和 ${active?.name ?: ""} 的）", "Friendship bonus: $lines (not in use: bonuses don’t stack, ${active?.name ?: ""}’s counts now)"),
            modifier = tag,
        )
    }
}

/** How friendship grows and what each level gives. */
@Composable
private fun BondInfoSheet(onDismiss: () -> Unit) {
    val rules = com.islandsurvival.app.domain.BondRules
    AlertDialog(
        modifier = Modifier.buttonSounds().testTag("bond-info"),
        onDismissRequest = onDismiss,
        title = { Text(tr("友誼等級", "Friendship levels")) },
        text = {
            Column(
                Modifier.heightIn(max = 480.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(Spacing.xs),
            ) {
                HelpText(tr("你和每位好友各有一條友誼值，兩個人一起累積、看到的一樣。每天最多 ${rules.DAILY_CAP} 點。", "You and each friend share one friendship score, built together. Up to ${rules.DAILY_CAP} a day."))
                Text(tr("怎麼提升", "How it grows"), style = MaterialTheme.typography.titleSmall)
                com.islandsurvival.app.domain.BondSource.entries.forEach { src ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(src.label, style = MaterialTheme.typography.bodyMedium)
                            Text(src.note, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text("+${src.points}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    }
                }
                Spacer(Modifier.size(Spacing.xs))
                Text(tr("友誼加成", "Friendship bonus"), style = MaterialTheme.typography.titleSmall)
                Text(
                    tr("看你和所有好友中最高的友誼等級，永久生效（解除好友就沒了）；兩人等級一樣，所以雙方都有。", "Comes from your highest friendship level and lasts (until you unfriend); you share the level, so you both get it."),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.size(Spacing.xs))
                Text(tr("升級後", "Each level"), style = MaterialTheme.typography.titleSmall)
                (2..rules.MAX_LEVEL).forEach { lv ->
                    Column(Modifier.fillMaxWidth()) {
                        Text(
                            tr("Lv$lv ${rules.title(lv)}（${rules.pointsFor(lv)} 點）", "Lv$lv ${rules.title(lv)} (${rules.pointsFor(lv)})"),
                            style = MaterialTheme.typography.labelLarge,
                        )
                        Text(
                            (listOf(tr("兩人各得 ", "Each gets ") + rules.reward(lv).lines().joinToString(tr("、", ", "))) + listOfNotNull(rules.perk(lv))).joinToString(tr("；", "; ")),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss, modifier = Modifier.testTag("bond-info-close")) { Text(tr("知道了", "Got it")) } },
    )
}

/** 0.81.7: 一起專注 paid — the two island owners side by side, the minutes and the reward. */
@Composable
fun CoFocusDialog(vm: GameViewModel, news: com.islandsurvival.app.domain.CoFocusNews) {
    androidx.compose.ui.window.Dialog(onDismissRequest = vm::dismissCofocusNews) {
        Surface(
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.widthIn(max = 420.dp).testTag("cofocus").buttonSounds(),
        ) {
            Column(
                Modifier.padding(Spacing.lg),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(Spacing.md),
            ) {
                Text(tr("一起專注！", "Focused together!"), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
                    OwnerFace(vm.avatar, Modifier.size(56.dp))
                    GlyphIcon(Glyph.HEART, contentDescription = null, size = IconSize.md, tint = MaterialTheme.colorScheme.error)
                    OwnerFace(vm.friendAvatars[news.friendId], Modifier.size(56.dp))
                }
                Text(
                    tr("你和 ${news.friendName} 同時專注了 ${news.minutes} 分鐘", "You and ${news.friendName} focused at the same time for ${news.minutes} minutes"),
                    style = MaterialTheme.typography.titleLarge,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                )
                Text(
                    tr("獲得 ${news.reward.label()}，友誼 +${news.bond}", "You got ${news.reward.label()}, friendship +${news.bond}"),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    modifier = Modifier.testTag("cofocus-reward"),
                )
                HelpText(tr("${news.friendName} 那邊也會收到一樣的獎勵。", "${news.friendName} gets the same reward too."))
                Button(onClick = vm::dismissCofocusNews, modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget).testTag("cofocus-ok")) {
                    Text(tr("太棒了", "Great"))
                }
            }
        }
    }
}
