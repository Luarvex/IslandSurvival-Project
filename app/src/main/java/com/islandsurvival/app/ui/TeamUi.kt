package com.islandsurvival.app.ui

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.islandsurvival.app.domain.JoinLink
import com.islandsurvival.app.domain.Raid
import com.islandsurvival.app.domain.RaidClaim
import com.islandsurvival.app.domain.RaidKind
import com.islandsurvival.app.domain.RaidPay
import com.islandsurvival.app.domain.StudyRooms
import com.islandsurvival.app.domain.Team
import com.islandsurvival.app.domain.TeamMember
import com.islandsurvival.app.domain.Teams
import com.islandsurvival.app.domain.tr

/** 1.0.0: the 團隊 card on the focus page: the team, its raid, and one tap to its open 讀書室. */
@Composable
fun TeamCard(vm: GameViewModel) {
    LaunchedEffect(Unit) { vm.refreshTeam() }
    val t = vm.team
    val now = System.currentTimeMillis()
    AppCard(Modifier.testTag("team-card")) {
        SectionTitle(tr("團隊", "Team"))
        if (t == null) {
            HelpText(tr(
                "最多 ${Teams.MAX_MEMBERS} 人的固定團隊：一起開讀書室，也一起打副本，打贏拿專屬建築。",
                "A lasting team of up to ${Teams.MAX_MEMBERS}: open study rooms together and fight raids for exclusive buildings.",
            ))
        } else {
            Text(t.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            val raid = t.raid?.takeIf { it.running(now) }
            HelpText(
                if (raid != null) tr("副本「${raid.kind.label}」剩 ${raid.left} 分・${Teams.timeLeft(raid.endsMs, now)}", "Raid “${raid.kind.label}”: ${raid.left} min to go · ${Teams.timeLeft(raid.endsMs, now)}")
                else tr("${t.members.size} 人・現在沒有副本", "${t.members.size} members · no raid right now"),
            )
            if (raid != null) LinearMeter(raid.progress, MaterialTheme.colorScheme.error, Modifier.testTag("team-card-raid"))
            if (t.unclaimed.isNotEmpty()) {
                Text(tr("有 ${t.unclaimed.size} 個副本獎勵可以領！", "${t.unclaimed.size} raid reward(s) to claim!"), color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
            }
        }
        OutlinedButton(
            onClick = { vm.route = Route.Team },
            modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget).testTag("team-open"),
        ) { Text(if (t == null) tr("建立或加入團隊", "Make or join a team") else tr("進入團隊", "Go to the team")) }
    }
}

/** 1.0.0: the 團隊 page: make or join one, or the team, its 讀書室 and its 副本. */
@Composable
fun TeamScreen(vm: GameViewModel) {
    LaunchedEffect(Unit) { vm.refreshTeam(force = true) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            kotlinx.coroutines.delay(30_000)
            now = System.currentTimeMillis()
            vm.refreshTeam()
        }
    }
    val t = vm.team
    LazyColumn(
        Modifier.fillMaxSize().testTag("team"),
        contentPadding = PaddingValues(start = Spacing.lg, end = Spacing.lg, bottom = Spacing.xl),
        verticalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        item { ScreenHeader(tr("團隊", "Team"), onBack = { vm.route = Route.Tabs }, modifier = Modifier.bleed(Spacing.lg)) }
        when {
            !vm.roomSignedIn -> item {
                AppCard {
                    HelpText(tr("登入 Google 帳號才能組團隊。", "Sign in with Google to join a team."))
                    val context = LocalContext.current
                    Button(
                        onClick = { vm.signInWithGoogle(context) },
                        modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget),
                    ) { Text(tr("用 Google 登入", "Sign in with Google")) }
                }
            }
            t == null -> {
                item(key = "join") { JoinTeamCard(vm) }
                item(key = "create") { CreateTeamCard(vm) }
                item(key = "about") { RaidAboutCard() }
            }
            else -> {
                item(key = "head") { TeamHeadCard(t) }
                items(t.unclaimed, key = { "claim-${it.id}" }) { c -> RaidClaimCard(vm, c) }
                item(key = "room") { TeamRoomCard(vm, t) }
                item(key = "raid") { TeamRaidCard(vm, t, now) }
                item(key = "members-title") { SectionTitle(tr("隊員（${t.members.size} / ${Teams.MAX_MEMBERS}）", "Members (${t.members.size} / ${Teams.MAX_MEMBERS})")) }
                items(t.members, key = { it.id }) { m -> TeamMemberRow(vm, t, m) }
                item(key = "leave") { LeaveTeam(vm) }
            }
        }
    }
    RaidStartDialog(vm)
}

@Composable
private fun JoinTeamCard(vm: GameViewModel) {
    var code by rememberSaveable { mutableStateOf("") }
    AppCard(Modifier.testTag("team-join")) {
        SectionTitle(tr("加入團隊", "Join a team"))
        OutlinedTextField(
            value = code,
            onValueChange = { code = StudyRooms.normalize(it).take(6) },
            label = { Text(tr("6 碼團隊代碼", "6-letter team code")) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
            modifier = Modifier.fillMaxWidth().testTag("team-code"),
        )
        Button(
            onClick = { vm.joinTeam(code) },
            enabled = StudyRooms.isCode(code) && !vm.teamBusy,
            modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget).testTag("team-join-go"),
        ) { Text(tr("加入", "Join")) }
    }
}

@Composable
private fun CreateTeamCard(vm: GameViewModel) {
    var name by rememberSaveable { mutableStateOf("") }
    AppCard(Modifier.testTag("team-create")) {
        SectionTitle(tr("建立團隊", "Make a team"))
        HelpText(tr("最多 ${Teams.MAX_MEMBERS} 人。建好後把代碼或邀請連結給隊友，你就是隊長。", "Up to ${Teams.MAX_MEMBERS}. Share the code or invite link; you lead it."))
        OutlinedTextField(
            value = name,
            onValueChange = { name = it.take(Teams.NAME_MAX) },
            label = { Text(tr("團隊名稱（最多 ${Teams.NAME_MAX} 字）", "Team name (up to ${Teams.NAME_MAX})")) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("team-name"),
        )
        Button(
            onClick = { vm.createTeam(name) },
            enabled = name.isNotBlank() && !vm.teamBusy,
            modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget).testTag("team-create-go"),
        ) { Text(tr("建立團隊", "Make the team")) }
    }
}

@Composable
private fun RaidAboutCard() {
    AppCard {
        SectionTitle(tr("副本是什麼？", "What are raids?"))
        HelpText(tr(
            "到商店的「副本」挑一隻魔王，全隊完成的專注分鐘就是對牠的傷害。時間內打倒牠，每個有出力的隊員都拿到獎勵和只有副本才有的建築。",
            "Pick a boss under 副本 (Raids) in the shop. Every minute the team focuses hits it. Beat it in time: everyone who helped gets rewards and a building found only there.",
        ))
    }
}

@Composable
private fun TeamHeadCard(t: Team) {
    val context = LocalContext.current
    AppCard(Modifier.testTag("team-head"), color = MaterialTheme.colorScheme.secondaryContainer) {
        Text(t.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        HelpText(tr("團隊代碼", "Team code"))
        Text(
            t.code.chunked(3).joinToString(" "),
            style = MaterialTheme.typography.displaySmall,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.testTag("team-code-shown"),
        )
        if (t.members.size < Teams.MAX_MEMBERS) {
            OutlinedButton(
                onClick = {
                    val text = tr("加入我的「孤島求生」團隊「${t.name}」！代碼 ${t.code}\n", "Join my Island Survival team “${t.name}”! Code ${t.code}\n") + JoinLink.teamUrl(t.code)
                    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
                    runCatching { context.startActivity(Intent.createChooser(send, tr("邀請隊友", "Invite teammates"))) }
                },
                modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget).testTag("team-share"),
            ) { Text(tr("分享邀請連結", "Share invite link")) }
        }
    }
}

@Composable
private fun TeamRoomCard(vm: GameViewModel, t: Team) {
    val inRoom = vm.inStudyRoom && vm.studyRoom != null
    AppCard(Modifier.testTag("team-room")) {
        SectionTitle(tr("團隊讀書室", "Team study room"))
        val room = t.room
        HelpText(
            when {
                room != null -> tr("「${room.name}」開著：${room.members} 人・${room.focusing} 人專注中", "“${room.name}” is open: ${room.members} in it · ${room.focusing} focusing")
                else -> tr("現在沒有開著的團隊讀書室。開一間，隊友都會看到。", "No team study room is open. Open one and the team will see it.")
            },
        )
        Button(
            onClick = { if (inRoom && vm.studyRoom?.code == room?.code) vm.route = Route.StudyRoom else vm.openTeamRoom() },
            enabled = !vm.teamBusy,
            modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget).testTag("team-room-go"),
        ) {
            Text(
                when {
                    room != null && inRoom && vm.studyRoom?.code == room.code -> tr("進入讀書室", "Go to the room")
                    room != null -> tr("加入團隊讀書室", "Join the team room")
                    else -> tr("開團隊讀書室", "Open a team room")
                },
            )
        }
    }
}

@Composable
private fun TeamRaidCard(vm: GameViewModel, t: Team, now: Long) {
    val raid = t.raid
    AppCard(Modifier.testTag("team-raid"), color = if (raid?.running(now) == true) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surfaceContainerLow) {
        SectionTitle(tr("副本", "Raid"))
        if (raid != null && raid.running(now)) {
            RaidProgress(raid, now)
            HelpText(tr("完成的專注會自動打牠（每人每天最多 ${Teams.DAY_CAP} 分）。", "Finished sessions hit it on their own (up to ${Teams.DAY_CAP} min a day each)."))
            Button(
                onClick = { vm.openFocusFromRoom() },
                modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget).testTag("team-raid-focus"),
            ) { Text(if (vm.active != null) tr("回到專注", "Back to my session") else tr("開始專注，出一份力", "Focus and help out")) }
        } else {
            if (raid != null) {
                Text(
                    if (raid.won) tr("上一場：打倒了「${raid.kind.label}」！", "Last raid: “${raid.kind.label}” beaten!")
                    else tr("上一場：「${raid.kind.label}」逃走了（${raid.done} / ${raid.hp}）", "Last raid: “${raid.kind.label}” got away (${raid.done} / ${raid.hp})"),
                    fontWeight = FontWeight.Bold,
                )
            }
            HelpText(tr("挑一隻魔王，全隊一起打。", "Pick a boss and fight it as a team."))
            Button(
                onClick = { vm.openShop(ShopSection.RAIDS) },
                modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget).testTag("team-raid-shop"),
            ) { Text(tr("到商店挑副本", "Pick a raid in the shop")) }
            if (t.tickets > 0) HelpText(tr("你有副本券 ×${t.tickets}", "You have raid tickets ×${t.tickets}"))
        }
    }
}

@Composable
private fun RaidProgress(raid: Raid, now: Long) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
        SpriteIcon(raid.kind.reward.building, Modifier.size(48.dp))
        Column(Modifier.weight(1f)) {
            Text(raid.kind.label, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            HelpText(tr("${raid.by} 開的・${Teams.timeLeft(raid.endsMs, now)}", "Started by ${raid.by} · ${Teams.timeLeft(raid.endsMs, now)}"))
        }
    }
    LinearMeter(1f - raid.progress, MaterialTheme.colorScheme.error, Modifier.testTag("raid-hp"))
    Text(
        tr("魔王剩 ${raid.left} / ${raid.hp} 分・你打了 ${raid.mine} 分", "Boss HP ${raid.left} / ${raid.hp} · you did ${raid.mine}"),
        style = MaterialTheme.typography.bodyMedium,
        modifier = Modifier.testTag("raid-hp-text"),
    )
}

@Composable
private fun RaidClaimCard(vm: GameViewModel, c: RaidClaim) {
    AppCard(Modifier.testTag("raid-claim-${c.id}"), color = MaterialTheme.colorScheme.primaryContainer) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
            if (c.won) SpriteIcon(c.kind.reward.building, Modifier.size(48.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    if (c.won) tr("打倒了「${c.kind.label}」！", "“${c.kind.label}” beaten!") else tr("「${c.kind.label}」逃走了", "“${c.kind.label}” got away"),
                    style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
                )
                HelpText(
                    if (c.won) tr("金幣 ${c.kind.reward.coins}、鑽石 ${c.kind.reward.diamonds}、${c.kind.reward.building.label}", "Coins ${c.kind.reward.coins}, diamonds ${c.kind.reward.diamonds}, ${c.kind.reward.building.label}")
                    else tr("你專注了 ${c.minutes} 分：金幣 ${Teams.consolation(c.minutes)}", "Your ${c.minutes} min: coins ${Teams.consolation(c.minutes)}"),
                )
            }
        }
        Button(
            onClick = { vm.claimRaid(c) },
            enabled = !vm.teamBusy,
            modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget).testTag("raid-claim-go-${c.id}"),
        ) { Text(tr("領取", "Claim")) }
    }
}

@Composable
private fun TeamMemberRow(vm: GameViewModel, t: Team, m: TeamMember) {
    var confirmKick by remember { mutableStateOf(false) }
    AppCard(Modifier.testTag("team-member-${m.username ?: m.id}")) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
            Box(
                Modifier.size(40.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHighest),
                contentAlignment = Alignment.Center,
            ) { Text(m.name.take(1), style = MaterialTheme.typography.titleMedium) }
            Column(Modifier.weight(1f)) {
                Text(
                    m.name + (if (m.me) tr("（你）", " (you)") else "") + (if (m.leader) tr("・隊長", " · leader") else ""),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
                if (t.raid != null && t.raid.running(System.currentTimeMillis())) HelpText(tr("這場副本打了 ${m.raidMinutes} 分", "${m.raidMinutes} min in this raid"))
            }
            if (t.mine && !m.me) {
                TextButton(onClick = { confirmKick = true }, modifier = Modifier.heightIn(min = TouchTarget)) { Text(tr("請離開", "Remove")) }
            }
        }
    }
    if (confirmKick) {
        AlertDialog(
            onDismissRequest = { confirmKick = false },
            title = { Text(tr("請 ${m.name} 離開團隊？", "Remove ${m.name} from the team?")) },
            text = { Text(tr("對方打過的副本分鐘會留著，獎勵也照樣能領。", "Their raid minutes stay, and they can still claim rewards.")) },
            confirmButton = { TextButton(onClick = { confirmKick = false; vm.kickTeamMember(m) }) { Text(tr("請離開", "Remove")) } },
            dismissButton = { TextButton(onClick = { confirmKick = false }) { Text(tr("取消", "Cancel")) } },
        )
    }
}

@Composable
private fun LeaveTeam(vm: GameViewModel) {
    var confirm by remember { mutableStateOf(false) }
    TextButton(
        onClick = { confirm = true },
        enabled = !vm.teamBusy,
        modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget).testTag("team-leave"),
    ) { Text(tr("離開團隊", "Leave the team")) }
    if (confirm) {
        AlertDialog(
            onDismissRequest = { confirm = false },
            title = { Text(tr("離開團隊？", "Leave the team?")) },
            text = { Text(tr("之後可以用代碼再加入。隊長離開時，最早加入的隊員接任隊長；最後一個人離開時團隊就解散了。", "You can join again with the code. If the leader leaves, the longest-standing member leads; the team ends when the last one leaves.")) },
            confirmButton = { TextButton(onClick = { confirm = false; vm.leaveTeam() }, modifier = Modifier.testTag("team-leave-ok")) { Text(tr("離開", "Leave")) } },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text(tr("取消", "Cancel")) } },
        )
    }
}

/** 1.0.0: the shop's 副本 section: every raid, what it costs and what it gives. */
@Composable
fun RaidsSection(vm: GameViewModel) {
    LaunchedEffect(Unit) { vm.refreshTeam() }
    val t = vm.team
    val now = System.currentTimeMillis()
    val running = t?.raid?.takeIf { it.running(now) }
    LazyColumn(
        Modifier.fillMaxSize().testTag("shop-raids"),
        contentPadding = PaddingValues(Spacing.lg),
        verticalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        item(key = "intro") {
            AppCard(color = MaterialTheme.colorScheme.secondaryContainer) {
                SectionTitle(tr("和團隊一起打副本", "Raids with your team"))
                HelpText(
                    when {
                        t == null -> tr("副本要組團隊才能打：先建立或加入一個團隊（最多 ${Teams.MAX_MEMBERS} 人）。", "Raids need a team: make or join one first (up to ${Teams.MAX_MEMBERS}).")
                        running != null -> tr("「${t.name}」正在打「${running.kind.label}」：剩 ${running.left} 分・${Teams.timeLeft(running.endsMs, now)}。", "“${t.name}” is fighting “${running.kind.label}”: ${running.left} min to go · ${Teams.timeLeft(running.endsMs, now)}.")
                        else -> tr("魔王的血量是專注分鐘（依隊員人數）。時間內打倒：有出力的隊員都拿到獎勵和專屬建築；沒打倒也有安慰獎。", "A boss's HP is focus minutes (by team size). Beat it in time: everyone who helped gets rewards and its building; if not, a small consolation.")
                    },
                )
                OutlinedButton(
                    onClick = { vm.route = Route.Team },
                    modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget).testTag("raids-team"),
                ) { Text(if (t == null) tr("建立或加入團隊", "Make or join a team") else tr("到團隊頁", "Go to the team")) }
            }
        }
        val kinds = RaidKind.entries.filter { it.pay != RaidPay.TICKET || vm.payments }
        items(kinds, key = { it.wire }) { k -> RaidOffer(vm, k, t, running != null) }
    }
    RaidStartDialog(vm)
}

@Composable
private fun RaidOffer(vm: GameViewModel, k: RaidKind, t: Team?, busy: Boolean) {
    AppCard(Modifier.testTag("raid-${k.wire}"), color = if (k.limited) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.surfaceContainerLow) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
            SpriteIcon(k.reward.building, Modifier.size(56.dp))
            Column(Modifier.weight(1f)) {
                Text(k.label + if (k.limited) tr("（限定）", " (limited)") else "", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                HelpText(k.story)
            }
        }
        val members = t?.members?.size ?: 2
        HelpText(tr(
            "血量 ${k.hp(members)} 分（每人 ${k.perMember} 分）・限時 ${k.timeText}",
            "HP ${k.hp(members)} min (${k.perMember} per member) · ${k.timeText} to beat it",
        ))
        Text(
            tr("打倒獎勵：金幣 ${k.reward.coins}、鑽石 ${k.reward.diamonds}、${k.reward.building.label}", "Reward: coins ${k.reward.coins}, diamonds ${k.reward.diamonds}, ${k.reward.building.label}"),
            style = MaterialTheme.typography.bodyMedium,
        )
        val label = when {
            k.pay == RaidPay.TICKET && (t?.tickets ?: 0) > 0 -> tr("用副本券開打（有 ${t?.tickets}）", "Start with a ticket (${t?.tickets} left)")
            k.pay == RaidPay.TICKET -> tr("買副本券 NT$${vm.priceNow(Purchase.RaidTicket)} 開打", "Buy a ticket NT$${vm.priceNow(Purchase.RaidTicket)} and start")
            else -> tr("${k.priceText}開打", "Start for ${k.priceText}")
        }
        Button(
            onClick = { vm.askStartRaid(k) },
            enabled = !busy && !vm.teamBusy,
            modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget).testTag("raid-start-${k.wire}"),
        ) { Text(if (busy) tr("團隊正在打副本", "Your team is in a raid") else label) }
    }
}

/** The 開打 confirm: who pays and what happens. */
@Composable
fun RaidStartDialog(vm: GameViewModel) {
    val k = vm.raidToStart ?: return
    val members = vm.team?.members?.size ?: 1
    AlertDialog(
        onDismissRequest = { vm.raidToStart = null },
        title = { Text(tr("開打「${k.label}」？", "Start “${k.label}”?")) },
        text = {
            Text(tr(
                "花 ${k.priceText}，全隊 ${k.timeText} 內要一起專注 ${k.hp(members)} 分。開打後就不能取消。",
                "Costs ${k.priceText}. The team has ${k.timeText} to focus ${k.hp(members)} minutes together. It can't be cancelled once started.",
            ))
        },
        confirmButton = { TextButton(onClick = { vm.startRaid(k) }, modifier = Modifier.testTag("raid-start-ok")) { Text(tr("開打", "Start")) } },
        dismissButton = { TextButton(onClick = { vm.raidToStart = null }) { Text(tr("取消", "Cancel")) } },
    )
}
