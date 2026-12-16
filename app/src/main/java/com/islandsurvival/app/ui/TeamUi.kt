package com.islandsurvival.app.ui

import android.content.Intent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.lifecycle.compose.collectAsStateWithLifecycle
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
import com.islandsurvival.app.domain.Raid
import com.islandsurvival.app.domain.RaidClaim
import com.islandsurvival.app.domain.RaidKind
import com.islandsurvival.app.domain.RaidPay
import com.islandsurvival.app.domain.StudyRooms
import com.islandsurvival.app.domain.Team
import com.islandsurvival.app.domain.TeamMember
import com.islandsurvival.app.domain.Teams
import com.islandsurvival.app.domain.tr

/** 1.0.0: the 團隊 card on the focus page: the team, its raid (tap it for the details), and the way in. */
@Composable
fun TeamCard(vm: GameViewModel) {
    LaunchedEffect(Unit) { vm.refreshTeam() }
    val t = vm.team
    val now = System.currentTimeMillis()
    AppCard(Modifier.testTag("team-card")) {
        SectionTitle(tr("團隊", "Team"))
        if (t == null) {
            HelpText(tr(
                "最多 ${Teams.MAX_MEMBERS} 人的固定團隊：一起開讀書室，也一起打 ${RaidKind.entries.size} 種副本，打贏拿專屬建築。",
                "A lasting team of up to ${Teams.MAX_MEMBERS}: open study rooms together and fight ${RaidKind.entries.size} raids for exclusive buildings.",
            ))
        } else {
            Text(t.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            if (t.teams.size > 1) HelpText(tr("你在 ${t.teams.size} 個團隊：${t.teams.joinToString("、") { it.name }}", "In ${t.teams.size} teams: ${t.teams.joinToString(", ") { it.name }}"), modifier = Modifier.testTag("team-card-count"))
            val raid = t.raid?.takeIf { it.ready || it.running(now) }
            if (raid == null) {
                HelpText(tr("${t.members.size} 人・現在沒有副本", "${t.members.size} members · no raid right now"))
            } else {
                Row(
                    Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).clickable { vm.openRaidDetail(raid.kind) }.testTag("team-card-raid-open"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Spacing.md),
                ) {
                    SpriteIcon(raid.kind.reward.building, Modifier.size(40.dp))
                    Column(Modifier.weight(1f)) {
                        Text(raid.kind.label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        HelpText(
                            if (raid.ready) tr("準備中：等 ${if (raid.byMe) "你" else raid.by} 按開始", "Ready: waiting for ${if (raid.byMe) "you" else raid.by} to start")
                            else tr("HP ${raid.left}/${raid.hp}・${Teams.timeLeft(raid.endsMs ?: now, now)}", "HP ${raid.left}/${raid.hp} · ${Teams.timeLeft(raid.endsMs ?: now, now)}"),
                        )
                    }
                }
                if (!raid.ready) LinearMeter(1f - raid.progress, MaterialTheme.colorScheme.error, Modifier.testTag("team-card-raid"))
            }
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
            vm.teamAdding -> {
                // 1.0.1: one more team (up to Teams.TEAM_LIMIT).
                item(key = "switcher") { TeamSwitcher(vm, t) }
                item(key = "adding") {
                    HelpText(tr("最多可以同時參加 ${t.limit} 個團隊（現在 ${t.teams.size} 個）。每個團隊的副本都會被你的專注攻擊。", "You can be in up to ${t.limit} teams (now ${t.teams.size}). Your focus hits every team's raid."))
                }
                item(key = "join") { JoinTeamCard(vm) }
                item(key = "create") { CreateTeamCard(vm) }
            }
            else -> {
                // 1.0.1: my teams, the team's name, then tabs: 副本, 讀書室, 隊員, 群島月卡, 設定.
                item(key = "switcher") { TeamSwitcher(vm, t) }
                item(key = "head") { TeamHeadCard(t) }
                t.suspended?.let { s -> item(key = "suspended") { TeamSuspendedCard(s) } }
                item(key = "sections") { TeamTabs(vm, t) }
                when (vm.teamSection) {
                    TeamSection.RAID -> {
                        items(t.unclaimed, key = { "claim-${it.id}" }) { c -> RaidClaimCard(vm, c) }
                        if (t.suspended == null) item(key = "raid") { TeamRaidCard(vm, t, now) }
                    }
                    TeamSection.ROOM -> if (t.suspended == null) item(key = "room") { TeamRoomCard(vm, t) }
                    TeamSection.MEMBERS -> {
                        item(key = "invite") { TeamInviteCard(t) }
                        if (t.members.any { it.focus != null }) item(key = "focus") { TeamFocusCard(t) }
                        item(key = "members-title") { SectionTitle(tr("隊員（${t.members.size} / ${t.max}）", "Members (${t.members.size} / ${t.max})")) }
                        items(t.members, key = { it.id }) { m -> TeamMemberRow(vm, t, m, now) }
                    }
                    TeamSection.CARD -> item(key = "card") { TeamCardOffer(vm, t, now) }
                    TeamSection.SETTINGS -> {
                        if (t.canManage && t.suspended == null) item(key = "settings") { TeamSettingsCard(vm, t) }
                        item(key = "leave") { LeaveTeam(vm) }
                    }
                }
            }
        }
    }
}

/** 1.0.1: my teams as chips (a dot: a reward waits there), and 加入或建立 for one more. */
@Composable
private fun TeamSwitcher(vm: GameViewModel, t: Team) {
    val teams = t.teams.ifEmpty { listOf(com.islandsurvival.app.domain.TeamBrief(t.code, t.name, true, t.members.size, t.hasCard, t.emblem, t.raid, t.unclaimed.isNotEmpty())) }
    Row(
        Modifier.bleed(Spacing.lg).horizontalScroll(rememberScrollState()).padding(horizontal = Spacing.lg).testTag("team-switcher"),
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        teams.forEach { b ->
            val on = b.current && !vm.teamAdding
            FilterChip(
                selected = on,
                onClick = { vm.switchTeam(b.code) },
                enabled = !vm.teamBusy,
                leadingIcon = {
                    Box(
                        Modifier.size(18.dp).clip(CircleShape)
                            .background(if (b.card) Color(Teams.EMBLEMS[b.emblem]) else MaterialTheme.colorScheme.surfaceContainerHighest),
                        contentAlignment = Alignment.Center,
                    ) { Text(b.name.take(1), style = MaterialTheme.typography.labelSmall, color = if (b.card) Color.White else MaterialTheme.colorScheme.onSurface) }
                },
                label = { Text(b.name + if (b.unclaimed) " •" else "", maxLines = 1) },
                modifier = Modifier.heightIn(min = TouchTarget).testTag("team-switch-${b.code}"),
            )
        }
        if (t.canAddTeam || vm.unlimited) {
            FilterChip(
                selected = vm.teamAdding,
                onClick = { vm.teamAdding = !vm.teamAdding },
                label = { Text(tr("＋ 加入或建立", "+ Join or make"), maxLines = 1) },
                modifier = Modifier.heightIn(min = TouchTarget).testTag("team-add"),
            )
        } else {
            HelpText(tr("最多 ${t.limit} 個團隊", "Up to ${t.limit} teams"), modifier = Modifier.testTag("team-limit"))
        }
    }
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
        HelpText(tr("最多 ${Teams.MAX_MEMBERS} 人。建好後把代碼給隊友，你就是隊長。", "Up to ${Teams.MAX_MEMBERS}. Share the code; you lead it."))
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
            "到商店的「副本」挑一隻魔王，全隊當天在任何地方完成的專注都會自動攻擊牠（1 分鐘 = 1 傷害，不用特地從副本開始）。時間內打倒牠，每個有出力的隊員都拿到獎勵和只有副本才有的建築。",
            "Pick a boss under 副本 (Raids) in the shop. Every minute the team focuses that day hits it, wherever it starts. Beat it in time: everyone who helped gets rewards and a building found only there.",
        ))
    }
}

/** The team page's tabs (1.0.1). */
enum class TeamSection(private val zh: String, private val en: String) {
    RAID("副本", "Raid"), ROOM("讀書室", "Room"), MEMBERS("隊員", "Members"), CARD("月卡", "Card"), SETTINGS("設定", "Settings");

    val label: String get() = tr(zh, en)
}

@Composable
private fun TeamTabs(vm: GameViewModel, t: Team) {
    val shown = TeamSection.entries.filter { t.suspended == null || (it != TeamSection.RAID && it != TeamSection.ROOM) || (it == TeamSection.RAID && t.unclaimed.isNotEmpty()) }
    val selected = vm.teamSection.takeIf { it in shown } ?: shown.first()
    androidx.compose.material3.PrimaryTabRow(
        selectedTabIndex = shown.indexOf(selected),
        modifier = Modifier.bleed(Spacing.lg).testTag("team-sections"),
    ) {
        shown.forEach { sec ->
            androidx.compose.material3.Tab(
                selected = selected == sec,
                onClick = { vm.teamSection = sec },
                text = {
                    // A dot on 副本 when a reward waits.
                    Text(sec.label + if (sec == TeamSection.RAID && t.unclaimed.isNotEmpty()) " •" else "", maxLines = 1, softWrap = false, style = MaterialTheme.typography.labelLarge)
                },
                modifier = Modifier.heightIn(min = TouchTarget).testTag("team-tab-${sec.name.lowercase()}"),
            )
        }
    }
    if (selected != vm.teamSection) androidx.compose.runtime.SideEffect { vm.teamSection = selected }
}

@Composable
private fun TeamHeadCard(t: Team) {
    AppCard(Modifier.testTag("team-head"), color = MaterialTheme.colorScheme.secondaryContainer) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
            TeamEmblem(t, 44.dp)
            Column(Modifier.weight(1f)) {
                Text(t.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                if (t.hasCard) {
                    Text(tr("★ 群島月卡", "★ Archipelago card"), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.tertiary, fontWeight = FontWeight.Bold, modifier = Modifier.testTag("team-card-badge"))
                }
            }
        }
        if (t.notice.isNotBlank()) {
            Surface(color = MaterialTheme.colorScheme.surface, shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth().testTag("team-notice")) {
                Text(tr("📢 ", "📢 ") + t.notice, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(Spacing.md))
            }
        }
    }
}

/** The 隊員 tab's top: the code, and a button to share it. */
@Composable
private fun TeamInviteCard(t: Team) {
    AppCard(Modifier.testTag("team-invite")) {
        HelpText(tr("團隊代碼", "Team code"))
        Text(
            t.code.chunked(3).joinToString(" "),
            style = MaterialTheme.typography.displaySmall,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.testTag("team-code-shown"),
        )
        if (!t.open) HelpText(tr("隊長設定目前不開放加入", "Not taking new members right now"))
        if (!t.full && t.open && t.suspended == null) {
            ShareCodeButton(
                label = tr("分享代碼", "Share code"),
                text = tr("加入我的「孤島求生」團隊「${t.name}」！到「我的 → 社交 → 團隊」輸入代碼 ${t.code}", "Join my Island Survival team “${t.name}”! Enter code ${t.code} under Me → Social → Team"),
                chooserTitle = tr("邀請隊友", "Invite teammates"),
                tag = "team",
            )
        }
    }
}

/** The team's 徽章: its colour (群島月卡) and first letter. */
@Composable
private fun TeamEmblem(t: Team, size: androidx.compose.ui.unit.Dp) {
    val c = Color(Teams.EMBLEMS[t.emblem.coerceIn(0, Teams.EMBLEMS.lastIndex)])
    Box(
        Modifier.size(size).clip(CircleShape).background(if (t.hasCard) c else MaterialTheme.colorScheme.surfaceContainerHighest).testTag("team-emblem"),
        contentAlignment = Alignment.Center,
    ) { Text(t.name.take(1), color = if (t.hasCard) Color.White else MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
}

@Composable
private fun TeamSuspendedCard(s: com.islandsurvival.app.domain.TeamSuspension) {
    AppCard(Modifier.testTag("team-suspended"), color = MaterialTheme.colorScheme.errorContainer) {
        Text(tr("這個團隊被停權了", "This team is suspended"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onErrorContainer)
        if (s.reason.isNotBlank()) Text(tr("原因：${s.reason}", "Reason: ${s.reason}"), color = MaterialTheme.colorScheme.onErrorContainer)
        HelpText(tr("停權期間不能開副本、開讀書室、加新人或改設定，專注也不會打到副本。還是可以離開團隊。有疑問請到「意見回饋」。", "While suspended there are no raids, rooms, new members or settings, and sessions don't hit raids. You can still leave. Questions: send feedback."))
    }
}

/** 群島月卡 (1.0.1 look): a sea-coloured banner with the status or price, the perks as tiles, then subscribe / manage. */
@Composable
private fun TeamCardOffer(vm: GameViewModel, t: Team, now: Long) {
    val card = t.card
    val sea = androidx.compose.ui.graphics.Brush.linearGradient(listOf(Color(0xFF0F4C75), Color(0xFF1B8A8F), Color(0xFF3FB68B)))
    val onSea = Color.White
    Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth().testTag("team-card-offer"),
    ) {
        Column {
            // The banner.
            Column(
                Modifier.fillMaxWidth().background(sea).padding(Spacing.lg).testTag("team-card-hero"),
                verticalArrangement = Arrangement.spacedBy(Spacing.sm),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
                    Box(
                        Modifier.size(52.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.18f)),
                        contentAlignment = Alignment.Center,
                    ) { BadgeIcon(Badge.STAR, null, size = 34.dp) }
                    Column(Modifier.weight(1f)) {
                        Text(tr("群島月卡", "Archipelago card"), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = onSea)
                        Text(tr("一個人訂閱，全隊一起升級", "One subscribes, the whole team levels up"), style = MaterialTheme.typography.bodyMedium, color = onSea.copy(alpha = 0.85f))
                    }
                }
                if (card != null) {
                    val renews = card.renewsMs?.let { java.text.SimpleDateFormat("M/d", java.util.Locale.US).format(java.util.Date(it)) }
                    Surface(shape = CircleShape, color = Color.White.copy(alpha = 0.2f)) {
                        Text(
                            when {
                                card.auto && card.payer -> tr("你訂閱中・每月自動續訂（下次 $renews）", "You subscribe · renews monthly (next $renews)")
                                card.auto -> tr("${card.by} 訂閱中・每月自動續訂", "${card.by} subscribes · renews monthly")
                                else -> tr("${card.by} 的月卡：${Teams.timeLeft(card.untilMs, now)}（不再續訂）", "From ${card.by}: ${Teams.timeLeft(card.untilMs, now)} (not renewing)")
                            },
                            color = onSea, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier.padding(horizontal = Spacing.md, vertical = Spacing.xs).testTag("team-card-left"),
                        )
                    }
                } else {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text("NT$${vm.priceNow(Purchase.TeamCard)}", style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold, color = onSea)
                        Text(tr(" / 月", " / month"), style = MaterialTheme.typography.titleMedium, color = onSea.copy(alpha = 0.85f), modifier = Modifier.padding(bottom = 6.dp))
                    }
                    Text(
                        tr("每月自動續訂・全隊 ${Teams.CARD_MAX_MEMBERS} 人都享有", "Renews monthly · for all ${Teams.CARD_MAX_MEMBERS} teammates"),
                        style = MaterialTheme.typography.labelLarge, color = onSea.copy(alpha = 0.9f),
                    )
                }
            }
            Column(Modifier.padding(Spacing.lg), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
                if (t.passMonth != null) {
                    Text(
                        tr("✓ 你已經拿到 ${t.passMonth.substringAfter('-').toIntOrNull() ?: ""} 月豪華通行證", "✓ You've got this month's deluxe pass"),
                        color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold,
                    )
                }
                Text(tr("全隊享有", "For the whole team"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                // The perks as tiles, two to a row.
                val icons = listOf(Badge.FLAG, Badge.PASS, Badge.SHIELD, Badge.CROWN, Badge.MEDAL, Badge.BOOK)
                Teams.cardPerks().mapIndexed { i, text -> icons.getOrElse(i) { Badge.STAR } to text }.chunked(2).forEachIndexed { row, pair ->
                    Row(
                        Modifier.fillMaxWidth().height(androidx.compose.foundation.layout.IntrinsicSize.Min),
                        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                    ) {
                        pair.forEachIndexed { j, (icon, text) ->
                            Surface(
                                shape = MaterialTheme.shapes.large,
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                modifier = Modifier.weight(1f).fillMaxHeight().testTag("team-card-perk-${row * 2 + j}"),
                            ) {
                                Column(Modifier.padding(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                                    BadgeIcon(icon, null, size = 28.dp)
                                    Text(text, style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                        }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
                HelpText(tr("付款的人離開團隊（或團隊解散）會自動停止續訂，月卡用到他最後付費的那一期結束。", "If the payer leaves the team (or it's disbanded), renewals stop and the card lasts to the end of the last paid month."))
                if (vm.payments && t.suspended == null) {
                    if (card?.auto == true) {
                        if (card.payer) {
                            val context = androidx.compose.ui.platform.LocalContext.current
                            OutlinedButton(
                                onClick = { vm.manageSubscription(context, Teams.CARD_PRODUCT) },
                                modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget).testTag("team-card-manage"),
                            ) { Text(tr("管理訂閱（Google Play）", "Manage subscription (Google Play)")) }
                        }
                    } else {
                        Button(
                            onClick = vm::buyTeamCard,
                            enabled = !vm.teamBusy,
                            colors = androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = Color(0xFF1B8A8F), contentColor = Color.White),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("team-card-buy"),
                        ) {
                            Text(tr("訂閱群島月卡", "Subscribe"), fontWeight = FontWeight.Bold)
                            Spacer(Modifier.width(Spacing.sm))
                            PriceText(Teams.CARD_PRICE_TWD, vm.priceNow(Purchase.TeamCard))
                            Text(tr(" / 月", " / month"))
                        }
                        HelpText(tr("隨時可以在 Google Play 取消", "Cancel any time in Google Play"), modifier = Modifier.align(Alignment.CenterHorizontally))
                    }
                }
            }
        }
    }
}

/** 專注紀錄: this week (or month, with a card) by member; hidden members aren't listed. */
@Composable
private fun TeamFocusCard(t: Team) {
    val shown = t.members.filter { it.focus != null }
    val byMonth = t.hasCard
    val ranked = shown.sortedByDescending { if (byMonth) it.focus?.month ?: it.focus?.week ?: 0 else it.focus?.week ?: 0 }
    AppCard(Modifier.testTag("team-focus")) {
        SectionTitle(if (byMonth) tr("本月專注排行", "Focus this month") else tr("本週專注排行", "Focus this week"))
        if (!t.showFocus) HelpText(tr("隊長設定只看得到自己的紀錄", "The leader set records to be private: you see only yours"))
        ranked.forEachIndexed { i, m ->
            val f = m.focus ?: return@forEachIndexed
            Row(Modifier.fillMaxWidth().testTag("team-focus-${m.username ?: m.id}"), verticalAlignment = Alignment.CenterVertically) {
                Text("${i + 1}.", style = MaterialTheme.typography.labelLarge, modifier = Modifier.widthIn(min = 28.dp))
                Text(m.name + if (m.me) tr("（你）", " (you)") else "", modifier = Modifier.weight(1f), fontWeight = if (m.me) FontWeight.Bold else null)
                Text(
                    if (byMonth) tr("今天 ${f.today}・本月 ${f.month ?: f.week} 分", "Today ${f.today} · month ${f.month ?: f.week} min")
                    else tr("今天 ${f.today}・本週 ${f.week} 分", "Today ${f.today} · week ${f.week} min"),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
        if (!byMonth) HelpText(tr("點隊員看最近 7 天的每一次專注；群島月卡可以看 30 天。", "Tap a member for their sessions in the last 7 days (30 with an archipelago card)."))
    }
}

@Composable
private fun TeamRoomCard(vm: GameViewModel, t: Team) {
    // 1.0.5: several rooms at once (3, or 5 with a 群島月卡). I'm in one room at a time.
    val mine = vm.studyRoom?.code?.takeIf { vm.inStudyRoom }
    AppCard(Modifier.testTag("team-room")) {
        SectionTitle(tr("團隊讀書室", "Team study rooms")) {
            Text(
                "${t.rooms.size}/${t.roomLimit}",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag("team-room-count"),
            )
        }
        if (t.rooms.isEmpty()) {
            HelpText(tr("現在沒有開著的團隊讀書室。開一間，隊友都會看到。", "No team study room is open. Open one and the team will see it."))
        }
        t.rooms.forEach { room ->
            val here = room.code == mine
            Surface(
                color = if (here) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth().testTag("team-room-${room.code}"),
            ) {
                Row(Modifier.padding(Spacing.md), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(room.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                        HelpText(
                            tr("${room.members} 人・${room.focusing} 人專注中", "${room.members} in it · ${room.focusing} focusing") +
                                if (here) tr("・你在這間", " · you're here") else "",
                        )
                    }
                    Spacer(Modifier.width(Spacing.sm))
                    if (here) {
                        Button(onClick = { vm.joinTeamRoom(room.code) }, modifier = Modifier.heightIn(min = TouchTarget).testTag("team-room-go-${room.code}")) { Text(tr("進入", "Go in")) }
                    } else {
                        OutlinedButton(
                            onClick = { vm.joinTeamRoom(room.code) },
                            enabled = !vm.teamBusy && room.members < t.max,
                            modifier = Modifier.heightIn(min = TouchTarget).testTag("team-room-go-${room.code}"),
                        ) { Text(if (room.members >= t.max) tr("滿了", "Full") else tr("加入", "Join")) }
                    }
                }
            }
        }
        if (t.canOpenRoom) {
            var name by rememberSaveable { mutableStateOf("") }
            OutlinedTextField(
                value = name,
                onValueChange = { name = it.take(20) },
                label = { Text(tr("新讀書室的名稱（可以不填）", "New room's name (optional)")) },
                placeholder = { Text(t.name) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("team-room-name"),
            )
            Button(
                onClick = { vm.newTeamRoom(name); name = "" },
                enabled = !vm.teamBusy,
                modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget).testTag("team-room-new"),
            ) { Text(tr("開新的讀書室", "Open a new room")) }
        } else {
            HelpText(
                if (t.hasCard) tr("團隊最多同時開 ${t.roomLimit} 間，加入其中一間吧。", "Up to ${t.roomLimit} rooms at once; join one of them.")
                else tr("免費團隊最多同時開 ${t.roomLimit} 間（有群島月卡 ${Teams.CARD_ROOM_LIMIT} 間），加入其中一間吧。", "Up to ${t.roomLimit} rooms at once (${Teams.CARD_ROOM_LIMIT} with an archipelago card); join one of them."),
                modifier = Modifier.testTag("team-room-full"),
            )
        }
        if (t.rooms.isNotEmpty() || t.canOpenRoom) {
            HelpText(tr("一個人同時只能在一間讀書室，加入別間會自動離開原本那間。", "You're in one room at a time; joining another leaves the one you're in."))
        }
    }
}

@Composable
private fun TeamRaidCard(vm: GameViewModel, t: Team, now: Long) {
    val raid = t.raid
    val running = raid?.running(now) == true
    AppCard(
        Modifier.testTag("team-raid"),
        color = when {
            running -> MaterialTheme.colorScheme.errorContainer
            raid?.ready == true -> MaterialTheme.colorScheme.tertiaryContainer
            else -> MaterialTheme.colorScheme.surfaceContainerLow
        },
    ) {
        SectionTitle(tr("副本", "Raid"))
        when {
            raid != null && raid.ready -> {
                RaidHead(vm, raid.kind, if (raid.byMe) tr("你提供的・準備中", "Provided by you · ready") else tr("${raid.by} 提供的・準備中", "Provided by ${raid.by} · ready"))
                val joinedN = if (raid.joinedCount > 0) raid.joinedCount else t.members.size
                HelpText(tr(
                    "HP 照加入的人數算（現在 $joinedN 人加入 = HP ${raid.kind.hp(joinedN)}，開始後每多一人加入再加一人份）。開始後 ${raid.kind.timeText} 內要打倒牠。加入的人之後完成的專注都會自動攻擊，1 分鐘 = 1 傷害。",
                    "HP follows how many joined (now $joinedN = HP ${raid.kind.hp(joinedN)}; each later joiner adds one share). Once started, beat it within ${raid.kind.timeText}. Sessions joiners finish from then on hit it: 1 minute = 1 damage.",
                ))
                RaidJoinPrompt(vm, raid)
                if (raid.byMe) {
                    Button(
                        onClick = vm::beginRaid,
                        enabled = !vm.teamBusy,
                        modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget).testTag("raid-begin"),
                    ) { Text(tr("隊友到齊了，開始！", "Team's ready: start!")) }
                    var confirm by remember { mutableStateOf(false) }
                    TextButton(
                        onClick = { confirm = true },
                        enabled = !vm.teamBusy,
                        modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget).testTag("raid-cancel"),
                    ) { Text(tr("取消副本（放回背包）", "Cancel the raid (back to your bag)")) }
                    if (confirm) {
                        AlertDialog(
                            onDismissRequest = { confirm = false },
                            title = { Text(tr("取消「${raid.kind.label}」？", "Cancel “${raid.kind.label}”?")) },
                            text = { Text(tr("還沒開始，「${raid.kind.label}」會放回你的背包。", "It hasn't started: “${raid.kind.label}” goes back to your bag.")) },
                            confirmButton = { TextButton(onClick = { confirm = false; vm.cancelRaid() }, modifier = Modifier.testTag("raid-cancel-ok")) { Text(tr("取消副本", "Cancel it")) } },
                            dismissButton = { TextButton(onClick = { confirm = false }) { Text(tr("留著", "Keep it")) } },
                        )
                    }
                } else {
                    Text(tr("等 ${raid.by} 按「開始」就開打，先找隊友一起準備吧！", "It begins when ${raid.by} presses Start. Get ready together!"), fontWeight = FontWeight.Bold)
                }
            }
            raid != null && running -> {
                RaidHead(vm, raid.kind, tr("${raid.by} 提供的・${Teams.timeLeft(raid.endsMs ?: now, now)}", "Provided by ${raid.by} · ${Teams.timeLeft(raid.endsMs ?: now, now)}"))
                RaidProgress(vm, raid, now)
                RaidJoinPrompt(vm, raid)
                HelpText(
                    if (raid.joined) tr("加入後完成的專注都會自動攻擊牠，專注越久傷害越高。", "Every session you finish after joining hits it; the longer, the harder.")
                    else tr("要先加入，你的專注才會打牠、打贏才有獎勵。", "Join first: only then does your focus hit it and earn the reward."),
                )
                Button(
                    onClick = { vm.openFocusFromRoom() },
                    modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget).testTag("team-raid-focus"),
                ) { Text(if (vm.active != null) tr("回到專注", "Back to my session") else tr("開始專注，出一份力", "Focus and help out")) }
            }
            else -> {
                if (raid != null) {
                    Text(
                        if (raid.won) tr("上一場：打倒了「${raid.kind.label}」！", "Last raid: “${raid.kind.label}” beaten!")
                        else tr("上一場：「${raid.kind.label}」逃走了（${raid.done} / ${raid.hp}）", "Last raid: “${raid.kind.label}” got away (${raid.done} / ${raid.hp})"),
                        fontWeight = FontWeight.Bold,
                    )
                }
                TeamRaidPicker(vm, t)
            }
        }
    }
}

/** 1.0.11: 加入 / 不參加 for a raid I haven't joined (whoever provided it is in already). */
@Composable
private fun RaidJoinPrompt(vm: GameViewModel, raid: Raid) {
    if (raid.joined) {
        if (raid.joinedCount > 0) HelpText(tr("你已加入・共 ${raid.joinedCount} 人加入", "You're in · ${raid.joinedCount} joined"), modifier = Modifier.testTag("raid-joined"))
        return
    }
    Text(
        if (raid.declined) tr("你這次沒參加。想加入的話隨時都可以，加入之後完成的專注才算。", "You're sitting this one out. Join any time; only sessions finished after joining count.")
        else tr("${raid.by} 提供了「${raid.kind.label}」，要加入嗎？加入後你的專注才會打牠，打贏才有獎勵（加入後不能退出）。", "${raid.by} provided “${raid.kind.label}”. Join? Only then does your focus hit it and earn the reward (you can't leave once in)."),
        fontWeight = FontWeight.Bold,
        modifier = Modifier.testTag("raid-join-ask"),
    )
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        Button(
            onClick = { vm.joinRaid(true) },
            enabled = !vm.teamBusy,
            modifier = Modifier.weight(1f).heightIn(min = TouchTarget).testTag("raid-join"),
        ) { Text(tr("加入", "Join")) }
        if (!raid.declined) {
            OutlinedButton(
                onClick = { vm.joinRaid(false) },
                enabled = !vm.teamBusy,
                modifier = Modifier.weight(1f).heightIn(min = TouchTarget).testTag("raid-decline"),
            ) { Text(tr("不參加", "Sit out")) }
        }
    }
}

/** No raid on: pick one from the bag to play (or get one in the shop). */
@Composable
private fun TeamRaidPicker(vm: GameViewModel, t: Team) {
    val stock by vm.raidStock.collectAsStateWithLifecycle()
    val bag = com.islandsurvival.app.domain.RaidItems.sorted(stock)
    if (!t.canProvide) {
        HelpText(tr("隊長設定只有隊長和副隊長能提供副本。", "The leader set raids to be provided by the leader and vice leaders."))
    } else if (bag.isEmpty()) {
        HelpText(tr("背包裡還沒有副本。到商店買一個（買了會放進背包）。", "No raids in your bag yet. Buy one in the shop (it goes to your bag)."))
    } else {
        // 1.0.0: one button straight to the bag's 副本, where each raid is provided.
        Button(
            onClick = vm::openBagRaids,
            modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget).testTag("team-provide"),
        ) { Text(tr("提供副本", "Provide a raid")) }
    }
    OutlinedButton(
        onClick = { vm.openShop(ShopSection.RAIDS) },
        modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget).testTag("team-raid-shop"),
    ) { Text(tr("到商店買副本", "Buy raids in the shop")) }
}

/** The boss, its name and a line under it; tapping it opens its details and story. */
@Composable
private fun RaidHead(vm: GameViewModel, kind: RaidKind, line: String) {
    Row(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).clickable { vm.openRaidDetail(kind) }.testTag("raid-head-${kind.wire}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        SpriteIcon(kind.reward.building, Modifier.size(48.dp))
        Column(Modifier.weight(1f)) {
            Text(kind.label, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            HelpText(line)
        }
        Text(tr("細節 ›", "Details ›"), color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
private fun RaidProgress(vm: GameViewModel, raid: Raid, now: Long) {
    LinearMeter(1f - raid.progress, MaterialTheme.colorScheme.error, Modifier.testTag("raid-hp"))
    Text(
        tr("魔王 HP ${raid.left}/${raid.hp}・你造成 ${raid.mine} 傷害", "Boss HP ${raid.left}/${raid.hp} · you dealt ${raid.mine}"),
        style = MaterialTheme.typography.bodyMedium,
        modifier = Modifier.testTag("raid-hp-text"),
    )
    // 1.0.6: the full reward needs 5% of its HP.
    val enough = raid.mine >= raid.need
    Text(
        if (enough) tr("✓ 已達完整獎勵門檻（${raid.need} 傷害）", "✓ Full reward unlocked (${raid.need} damage)")
        else tr("完整獎勵門檻：打出 ${raid.need} 傷害（總血量 ${Teams.FULL_REWARD_PERCENT}%），還差 ${raid.need - raid.mine}",
            "Full reward: deal ${raid.need} (${Teams.FULL_REWARD_PERCENT}% of its HP), ${raid.need - raid.mine} to go"),
        style = MaterialTheme.typography.bodySmall,
        color = if (enough) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.testTag("raid-need"),
    )
    vm.daily?.streak?.count?.let { streak ->
        Text(
            Teams.streakDamageText(streak),
            style = MaterialTheme.typography.bodySmall,
            color = if (Teams.streakPercent(streak) < 100) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
            modifier = Modifier.testTag("raid-streak"),
        )
    }
    if (raid.rageMax > 0) {
        LinearMeter(raid.rageProgress, Color(0xFFE8730C), Modifier.testTag("raid-rage"))
        Text(
            tr("怒氣滿了就會放大招「${raid.kind.ultName}」", "When its rage fills: ${raid.kind.ultName}"),
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.testTag("raid-rage-text"),
        )
    }
    vm.raidPending?.takeIf { it.kind == raid.kind }?.let { pend ->
        Text(
            tr("今天被打了 ${pend.strikes} 次${if (pend.ults > 0) "（含大招）" else ""}：明天結算 HP −${pend.hp}", "Struck ${pend.strikes} time(s) today${if (pend.ults > 0) " (incl. a big move)" else ""}: HP −${pend.hp} tomorrow"),
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold,
            modifier = Modifier.testTag("raid-pending"),
        )
    }
    raid.nextAttackMs(now)?.let { at ->
        HelpText(
            tr("下次「${raid.kind.attackName}」：${Teams.timeLeft(at, now).removePrefix("剩 ")}後（之前有專注就傷得比較輕）",
                "Next ${raid.kind.attackName}: in ${Teams.timeLeft(at, now).removeSuffix(" left")} (focus before it to take less)"),
            modifier = Modifier.testTag("raid-next-attack"),
        )
    }
    val recent = raid.events.sortedByDescending { it.atMs }.take(3)
    if (recent.isNotEmpty()) {
        recent.forEach { e ->
            Text(
                timeAgo(e.atMs, now) + "・" + if (e.ult) tr("大招「${raid.kind.ultName}」", raid.kind.ultName) else tr("「${raid.kind.attackName}」", raid.kind.attackName),
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

private fun timeAgo(atMs: Long, now: Long): String {
    val min = ((now - atMs) / 60_000L).coerceAtLeast(0)
    return when {
        min < 60 -> tr("$min 分前", "${min}m ago")
        min < 1440 -> tr("${min / 60} 小時前", "${min / 60}h ago")
        else -> tr("${min / 1440} 天前", "${min / 1440}d ago")
    }
}

@Composable
private fun RaidClaimCard(vm: GameViewModel, c: RaidClaim) {
    AppCard(Modifier.testTag("raid-claim-${c.id}"), color = MaterialTheme.colorScheme.primaryContainer) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
            if (c.won) SpriteIcon(c.kind.reward.building, Modifier.size(48.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    if (c.teamWon) tr("打倒了「${c.kind.label}」！", "“${c.kind.label}” beaten!") else tr("「${c.kind.label}」逃走了", "“${c.kind.label}” got away"),
                    style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
                )
                HelpText(
                    if (c.won) tr("金幣 ${c.kind.reward.coins}、鑽石 ${c.kind.reward.diamonds}、${c.kind.reward.building.label}", "Coins ${c.kind.reward.coins}, diamonds ${c.kind.reward.diamonds}, ${c.kind.reward.building.label}")
                    else if (c.underNeed) tr("你造成 ${c.minutes} 傷害，沒到完整獎勵的 ${c.need}（總血量 ${Teams.FULL_REWARD_PERCENT}%）：安慰獎金幣 ${Teams.consolation(c.kind, c.minutes)}",
                        "You dealt ${c.minutes}, under the ${c.need} (${Teams.FULL_REWARD_PERCENT}% of its HP) for the full reward: coins ${Teams.consolation(c.kind, c.minutes)}")
                    else tr("你專注了 ${c.minutes} 分：金幣 ${Teams.consolation(c.kind, c.minutes)}", "Your ${c.minutes} min: coins ${Teams.consolation(c.kind, c.minutes)}"),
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
private fun TeamMemberRow(vm: GameViewModel, t: Team, m: TeamMember, now: Long) {
    var confirmKick by remember { mutableStateOf(false) }
    var confirmLead by remember { mutableStateOf(false) }
    var open by rememberSaveable(m.id) { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    // The leader manages everyone; a 副隊長 removes plain members.
    val canKick = !m.me && !m.leader && (t.mine || (t.canManage && !m.vice)) && t.suspended == null
    AppCard(Modifier.clickable(enabled = m.focus != null) { open = !open }.testTag("team-member-${m.username ?: m.id}")) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
            Box(
                Modifier.size(40.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHighest),
                contentAlignment = Alignment.Center,
            ) { Text(m.name.take(1), style = MaterialTheme.typography.titleMedium) }
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        m.name + (if (m.me) tr("（你）", " (you)") else "") + (if (m.leader) tr("・隊長", " · leader") else "") + (if (m.vice) tr("・副隊長", " · vice") else ""),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    GloryMark(vm, m.username)
                }
                m.focus?.let { f -> HelpText(tr("今天 ${f.today} 分・本週 ${f.week} 分", "Today ${f.today} min · week ${f.week} min")) }
                if (t.raid != null && t.raid.state != com.islandsurvival.app.domain.RaidState.READY) HelpText(tr("這場副本打了 ${m.raidMinutes} 分", "${m.raidMinutes} min in this raid"))
            }
            if (canKick || (t.mine && !m.me)) {
                Box {
                    TextButton(onClick = { menu = true }, modifier = Modifier.heightIn(min = TouchTarget).testTag("team-member-menu-${m.username ?: m.id}")) { Text(tr("管理", "Manage")) }
                    androidx.compose.material3.DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        if (t.mine && t.suspended == null) {
                            if (m.vice) {
                                androidx.compose.material3.DropdownMenuItem(text = { Text(tr("取消副隊長", "Remove vice leader")) }, onClick = { menu = false; vm.setTeamVice(m, false) })
                            } else if (t.hasCard) {
                                androidx.compose.material3.DropdownMenuItem(text = { Text(tr("設為副隊長", "Make vice leader")) }, onClick = { menu = false; vm.setTeamVice(m, true) }, modifier = Modifier.testTag("team-vice-${m.username ?: m.id}"))
                            }
                            androidx.compose.material3.DropdownMenuItem(text = { Text(tr("轉讓隊長", "Make leader")) }, onClick = { menu = false; confirmLead = true }, modifier = Modifier.testTag("team-lead-${m.username ?: m.id}"))
                        }
                        if (canKick) {
                            androidx.compose.material3.DropdownMenuItem(text = { Text(tr("請離開", "Remove")) }, onClick = { menu = false; confirmKick = true }, modifier = Modifier.testTag("team-kick-${m.username ?: m.id}"))
                        }
                    }
                }
            }
        }
        if (open) {
            val f = m.focus
            if (f == null || f.sessions.isEmpty()) {
                HelpText(tr("最近沒有專注紀錄", "No recent sessions"))
            } else {
                f.sessions.forEach { x ->
                    Text(
                        java.time.Instant.ofEpochMilli(x.atMs).atZone(java.time.ZoneId.systemDefault()).let { z -> "%d/%d %02d:%02d".format(z.monthValue, z.dayOfMonth, z.hour, z.minute) } +
                            tr("・專注 ${x.minutes} 分", " · ${x.minutes} min"),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        }
    }
    if (confirmKick) {
        AlertDialog(
            onDismissRequest = { confirmKick = false },
            title = { Text(tr("請 ${m.name} 離開團隊？", "Remove ${m.name} from the team?")) },
            text = { Text(tr("對方對副本造成的傷害會留著，獎勵也照樣能領。", "Their raid damage stays, and they can still claim rewards.")) },
            confirmButton = { TextButton(onClick = { confirmKick = false; vm.kickTeamMember(m) }, modifier = Modifier.testTag("team-kick-ok")) { Text(tr("請離開", "Remove")) } },
            dismissButton = { TextButton(onClick = { confirmKick = false }) { Text(tr("取消", "Cancel")) } },
        )
    }
    if (confirmLead) {
        AlertDialog(
            onDismissRequest = { confirmLead = false },
            title = { Text(tr("把隊長交給 ${m.name}？", "Make ${m.name} the leader?")) },
            text = { Text(tr("交出去後你就是一般隊員，設定和管理改由 ${m.name} 負責。", "You'll be a member; ${m.name} manages the team from then on.")) },
            confirmButton = { TextButton(onClick = { confirmLead = false; vm.transferTeamLeader(m) }, modifier = Modifier.testTag("team-lead-ok")) { Text(tr("轉讓", "Hand over")) } },
            dismissButton = { TextButton(onClick = { confirmLead = false }) { Text(tr("取消", "Cancel")) } },
        )
    }
}

/** 團隊設定: the leader's (a 副隊長 edits only the notice). */
@Composable
private fun TeamSettingsCard(vm: GameViewModel, t: Team) {
    var name by rememberSaveable(t.name) { mutableStateOf(t.name) }
    var notice by rememberSaveable(t.notice) { mutableStateOf(t.notice) }
    var newCode by remember { mutableStateOf(false) }
    AppCard(Modifier.testTag("team-settings")) {
        SectionTitle(tr("團隊設定", "Team settings"))
        if (t.mine) {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it.take(Teams.NAME_MAX) },
                label = { Text(tr("團隊名稱", "Team name")) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("team-set-name"),
            )
            if (name.trim() != t.name) {
                Button(onClick = { vm.updateTeam(name = name) }, enabled = name.isNotBlank() && !vm.teamBusy, modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget).testTag("team-set-name-go")) { Text(tr("改名稱", "Rename")) }
            }
            SettingSwitch(tr("隊員可以看彼此的專注紀錄", "Members see each other's focus records"), t.showFocus, "team-set-focus") { vm.updateTeam(showFocus = it) }
            SettingSwitch(tr("開放用代碼加入", "Anyone with the code can join"), t.open, "team-set-open") { vm.updateTeam(open = it) }
            SettingSwitch(tr("只有隊長和副隊長能提供副本", "Only the leader and vice leaders provide raids"), t.raidRule == com.islandsurvival.app.domain.RaidRule.LEADER, "team-set-raid") {
                vm.updateTeam(raidRule = if (it) com.islandsurvival.app.domain.RaidRule.LEADER else com.islandsurvival.app.domain.RaidRule.ALL)
            }
        }
        // 群島月卡 settings.
        Text(tr("月卡功能", "Archipelago card features"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = Spacing.sm))
        if (!t.hasCard) HelpText(tr("團隊公告、徽章顏色和副隊長要有群島月卡才能用。", "The notice, emblem colour and vice leaders need an archipelago card."))
        OutlinedTextField(
            value = notice,
            onValueChange = { notice = it.take(Teams.NOTICE_MAX) },
            label = { Text(tr("團隊公告（最多 ${Teams.NOTICE_MAX} 字）", "Notice (up to ${Teams.NOTICE_MAX})")) },
            enabled = t.hasCard,
            modifier = Modifier.fillMaxWidth().testTag("team-set-notice"),
        )
        if (t.hasCard && notice.trim() != t.notice) {
            Button(onClick = { vm.updateTeam(notice = notice) }, enabled = !vm.teamBusy, modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget).testTag("team-set-notice-go")) { Text(tr("發布公告", "Post the notice")) }
        }
        if (t.mine) {
            Row(Modifier.fillMaxWidth().testTag("team-set-emblem"), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Teams.EMBLEMS.forEachIndexed { i, c ->
                    Box(
                        Modifier.weight(1f).heightIn(min = 28.dp).size(28.dp).clip(CircleShape).background(Color(c).copy(alpha = if (t.hasCard) 1f else 0.3f))
                            .clickable(enabled = t.hasCard && !vm.teamBusy) { vm.updateTeam(emblem = i) }.testTag("team-emblem-$i"),
                        contentAlignment = Alignment.Center,
                    ) { if (t.hasCard && t.emblem == i) Text("✓", color = Color.White, fontWeight = FontWeight.Bold) }
                }
            }
            OutlinedButton(onClick = { newCode = true }, enabled = !vm.teamBusy, modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget).testTag("team-new-code")) { Text(tr("換新的團隊代碼", "Make a new team code")) }
        }
    }
    if (newCode) {
        AlertDialog(
            onDismissRequest = { newCode = false },
            title = { Text(tr("換新的團隊代碼？", "Make a new code?")) },
            text = { Text(tr("舊代碼會失效，已經在團隊的人不受影響。", "The old code stops working; members stay.")) },
            confirmButton = { TextButton(onClick = { newCode = false; vm.newTeamCode() }, modifier = Modifier.testTag("team-new-code-ok")) { Text(tr("換新代碼", "New code")) } },
            dismissButton = { TextButton(onClick = { newCode = false }) { Text(tr("取消", "Cancel")) } },
        )
    }
}

@Composable
private fun SettingSwitch(label: String, on: Boolean, tag: String, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = TouchTarget), verticalAlignment = Alignment.CenterVertically) {
        Text(label, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        androidx.compose.material3.Switch(checked = on, onCheckedChange = onChange, modifier = Modifier.testTag(tag))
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
            text = { Text(tr("之後可以用代碼再加入。隊長離開時，副隊長或最早加入的隊員接任隊長；最後一個人離開時團隊就解散了。", "You can join again with the code. If the leader leaves, the longest-standing member leads; the team ends when the last one leaves.")) },
            confirmButton = { TextButton(onClick = { confirm = false; vm.leaveTeam() }, modifier = Modifier.testTag("team-leave-ok")) { Text(tr("離開", "Leave")) } },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text(tr("取消", "Cancel")) } },
        )
    }
}

private enum class RaidFilter(val label: () -> String) {
    ALL({ tr("全部", "All") }), MINE({ tr("背包", "Bag") }), NORMAL({ tr("一般", "Everyone") }), MEMBER({ tr("會員限定", "Members") }), PASS({ tr("通行證", "Pass") })
}

/** 1.0.0: the shop's 副本 section: 69 raids (37 for everyone, 20 members-only, 12 from the pass); bought ones go to the bag. */
@Composable
fun RaidsSection(vm: GameViewModel) {
    LaunchedEffect(Unit) { vm.refreshTeam() }
    val t = vm.team
    val now = System.currentTimeMillis()
    val current = t?.raid?.takeIf { it.ready || it.running(now) }
    var filter by rememberSaveable { mutableStateOf(RaidFilter.ALL) }
    val stock by vm.raidStock.collectAsStateWithLifecycle()
    val tickets by vm.raidTickets.collectAsStateWithLifecycle()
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
                        t == null -> tr("副本只有團隊能開：先建立或加入一個團隊（最多 ${Teams.MAX_MEMBERS} 人）。", "Only teams can open raids: make or join one first (up to ${Teams.MAX_MEMBERS}).")
                        current != null && current.ready -> tr("「${t.name}」的「${current.kind.label}」準備中，等 ${current.by} 按開始。", "“${t.name}” has “${current.kind.label}” ready; waiting for ${current.by} to start it.")
                        current != null -> tr("「${t.name}」正在打「${current.kind.label}」：HP ${current.left}/${current.hp}・${Teams.timeLeft(current.endsMs ?: now, now)}。", "“${t.name}” is fighting “${current.kind.label}”: HP ${current.left}/${current.hp} · ${Teams.timeLeft(current.endsMs ?: now, now)}.")
                        else -> tr(
                            "買的副本會放進背包，想打時到團隊頁提供給團隊。開打後，大家完成的專注都會攻擊魔王，牠也會反擊扣 HP。",
                            "Raids you buy go to your bag; provide one from the team page when you're ready. Once it starts, everyone's focus hits the boss, and it strikes back at your HP.",
                        )
                    },
                )
                OutlinedButton(
                    onClick = { vm.route = Route.Team },
                    modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget).testTag("raids-team"),
                ) { Text(if (t == null) tr("建立或加入團隊", "Make or join a team") else tr("到團隊頁", "Go to the team")) }
            }
        }
        item(key = "tickets") {
            AppCard {
                SectionTitle(tr("副本券", "Raid tickets")) { StatPill(Badge.RAID_TICKET, tickets.toString(), tr("副本券", "Raid tickets")) }
                HelpText(tr("限定副本要用副本券兌換：先買券放進背包，再到想打的限定副本按「用副本券兌換」，一張換一個。", "Limited raids redeem a raid ticket: buy tickets into your bag, then tap “Redeem” on the limited raid you want, one each."))
                if (vm.payments) OutlinedButton(
                    onClick = { vm.buyRaidTicket() },
                    enabled = vm.pendingPurchase == null,
                    modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget).testTag("shop-ticket-buy"),
                ) {
                    Text(tr("買副本券", "Buy a raid ticket"))
                    Spacer(Modifier.width(Spacing.sm))
                    PriceText(Teams.TICKET_PRICE_TWD, vm.priceNow(Purchase.RaidTicket))
                }
            }
        }
        item(key = "filter") {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                RaidFilter.entries.forEach { f ->
                    FilterChip(
                        selected = filter == f,
                        onClick = { filter = f },
                        label = { Text(f.label()) },
                        modifier = Modifier.heightIn(min = TouchTarget).testTag("raid-filter-${f.name.lowercase()}"),
                    )
                }
            }
        }
        val today = com.islandsurvival.app.domain.PassThemes.today()
        val kinds = RaidKind.entries.filter {
            (it.pay != RaidPay.TICKET || vm.payments) && (com.islandsurvival.app.domain.Reveal.raid(it, today) || (stock[it] ?: 0) > 0) && when (filter) {
                RaidFilter.ALL -> true
                RaidFilter.MINE -> (stock[it] ?: 0) > 0
                RaidFilter.NORMAL -> !it.member && !it.pass
                RaidFilter.MEMBER -> it.member
                RaidFilter.PASS -> it.pass
            }
        }
        if (filter == RaidFilter.PASS) {
            item(key = "pass-help") {
                HelpText(tr(
                    "通行證副本在當月豪華通行證第 ${com.islandsurvival.app.domain.RaidItems.PASS_TIER} 階拿到；過了那個月，會員可以在會員專區用鑽石買。",
                    "Pass raids come with that month's deluxe pass (tier ${com.islandsurvival.app.domain.RaidItems.PASS_TIER}); after the month, members can buy them in the member zone with diamonds.",
                ))
            }
        }
        if (kinds.isEmpty()) item(key = "empty") { HelpText(tr("這裡還沒有副本", "Nothing here yet")) }
        items(kinds, key = { it.wire }) { k -> RaidOffer(vm, k, t, current != null, stock[k] ?: 0) }
    }
}

/** "★★★☆☆" for a raid's tier. */
private fun stars(tier: Int): String = "★".repeat(tier.coerceIn(1, 5)) + "☆".repeat(5 - tier.coerceIn(1, 5))

@Composable
private fun RaidOffer(vm: GameViewModel, k: RaidKind, t: Team?, busy: Boolean, have: Int) {
    AppCard(
        Modifier.clickable { vm.openRaidDetail(k, provide = false) }.testTag("raid-${k.wire}"),
        color = when {
            k.pass -> MaterialTheme.colorScheme.secondaryContainer
            k.member -> MaterialTheme.colorScheme.tertiaryContainer
            k.limited -> MaterialTheme.colorScheme.primaryContainer
            else -> MaterialTheme.colorScheme.surfaceContainerLow
        },
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
            SpriteIcon(k.reward.building, Modifier.size(56.dp))
            Column(Modifier.weight(1f)) {
                Text(k.label, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                    stars(k.tier) + (if (k.member) tr("・會員限定", " · members") else "") + (if (k.limited) tr("・限定", " · limited") else "") +
                        (if (k.pass) tr("・通行證", " · pass") else "") + (if (k.hasRage) tr("・有怒氣", " · rage") else ""),
                    style = MaterialTheme.typography.labelMedium,
                    color = if (k.member) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag("raid-tags-${k.wire}"),
                )
                HelpText(tr("HP ${k.hp(t?.members?.size ?: 2)}・${k.timeText}・${k.priceText}", "HP ${k.hp(t?.members?.size ?: 2)} · ${k.timeText} · ${k.priceText}"))
                if (have > 0) Text(tr("背包裡有 $have 個", "$have in your bag"), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold, modifier = Modifier.testTag("raid-have-${k.wire}"))
            }
            Text(tr("細節 ›", "Details ›"), color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
        }
        RaidBuyButton(vm, k)
    }
}

/** 買進背包 (or how to get a pass raid). */
@Composable
private fun RaidBuyButton(vm: GameViewModel, k: RaidKind) {
    val today = com.islandsurvival.app.domain.PassThemes.today()
    when {
        k.pass && com.islandsurvival.app.domain.RaidItems.buyable(k, today) -> OutlinedButton(
            onClick = { vm.buyRaid(k) },
            enabled = !vm.buyingBuilding,
            modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget).testTag("raid-buy-${k.wire}"),
        ) { Text(if (vm.subscribed()) tr("會員專區：${k.price} 鑽石買進背包", "Member zone: ${k.price} diamonds") else tr("過季了：會員可以用 ${k.price} 鑽石買", "Past season: members buy it for ${k.price} diamonds")) }
        k.pass -> HelpText(
            if (com.islandsurvival.app.domain.RaidItems.forMonth(java.time.YearMonth.from(today)) == k) tr("這個月豪華通行證第 ${com.islandsurvival.app.domain.RaidItems.PASS_TIER} 階就送", "This month's deluxe pass gives it at tier ${com.islandsurvival.app.domain.RaidItems.PASS_TIER}")
            else tr("豪華通行證第 ${com.islandsurvival.app.domain.RaidItems.PASS_TIER} 階取得", "From the deluxe pass (tier ${com.islandsurvival.app.domain.RaidItems.PASS_TIER})"),
            modifier = Modifier.testTag("raid-how-${k.wire}"),
        )
        else -> OutlinedButton(
            onClick = { vm.buyRaid(k) },
            enabled = !vm.buyingBuilding,
            modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget).testTag("raid-buy-${k.wire}"),
        ) {
            when {
                k.member && !vm.subscribed() -> Text(tr("會員限定（加入會員才能買）", "Members only (join to buy)"))
                k.pay == RaidPay.TICKET -> {
                    val tickets by vm.raidTickets.collectAsStateWithLifecycle()
                    Text(if (tickets > 0) tr("用副本券兌換（有 $tickets 張）", "Redeem a raid ticket ($tickets held)") else tr("用副本券兌換（還沒有券）", "Redeem a raid ticket (none yet)"))
                }
                else -> Text(tr("買進背包（${k.priceText}）", "Buy into bag (${k.priceText})"))
            }
        }
    }
}

/** 提供這個副本 (or why not now). */
@Composable
private fun RaidProvideButton(vm: GameViewModel, k: RaidKind, t: Team?, busy: Boolean, have: Int) {
    val label = when {
        t == null -> tr("加入團隊後才能提供（背包有 $have）", "Join a team to provide it ($have in bag)")
        busy -> tr("團隊已經有副本了（背包有 $have）", "Your team has a raid ($have in bag)")
        k.member && !vm.subscribed() -> tr("會員才能提供（隊友提供就能一起打）", "Members provide this (join a teammate's)")
        !t.canProvide -> tr("隊長設定只有隊長和副隊長能提供", "Only the leader and vice leaders provide raids")
        else -> tr("從背包提供給團隊（有 $have）", "Provide to the team ($have in bag)")
    }
    Button(
        onClick = { vm.askStartRaid(k) },
        enabled = !busy && !vm.teamBusy && (t?.canProvide ?: true),
        modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget).testTag("raid-start-${k.wire}"),
    ) { Text(label) }
}

/** 買副本: how many, and the total in coins or diamonds (like buying items). */
@Composable
fun RaidBuyDialog(vm: GameViewModel) {
    val k = vm.raidToBuy ?: return
    val player by vm.player.collectAsStateWithLifecycle()
    val p = player ?: return
    if (k.limited) { RaidRedeemDialog(vm, k); return }
    val diamonds = k.pay != RaidPay.COINS
    val balance = if (diamonds) p.diamonds else p.coins
    val maxQty = if (vm.unlimited) 99 else (balance / k.price.coerceAtLeast(1)).coerceAtMost(99)
    var qty by remember(k) { mutableStateOf(1) }
    AlertDialog(
        onDismissRequest = { vm.raidToBuy = null },
        icon = { SpriteIcon(k.reward.building, Modifier.size(56.dp)) },
        title = { Text(tr("購買「${k.label}」", "Buy “${k.label}”")) },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Spacing.md), modifier = Modifier.fillMaxWidth()) {
                HelpText(tr("買了會放進背包，想打時到團隊頁提供。", "It goes to your bag; provide it from the team page when you're ready."))
                if (maxQty < 1) {
                    HelpText(if (diamonds) tr("鑽石不足", "Not enough diamonds") else tr("金幣不足", "Not enough coins"), color = MaterialTheme.colorScheme.error)
                } else {
                    QuantityStepper(qty, { qty = it }, 1..maxQty, tag = "raid-qty")
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(tr("合計", "Total"), style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.width(Spacing.sm))
                        PriceChip(k.price * qty, if (diamonds) Currency.DIAMONDS else Currency.COINS)
                    }
                    HelpText(tr("最多可買 $maxQty 個", "Up to $maxQty"))
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { vm.confirmBuyRaid(k, qty) },
                enabled = maxQty >= 1 && !vm.buyingBuilding,
                modifier = Modifier.heightIn(min = TouchTarget).testTag("raid-buy-ok"),
            ) { Text(if (qty > 1) tr("購買 ×$qty", "Buy ×$qty") else tr("購買", "Buy")) }
        },
        dismissButton = { TextButton(onClick = { vm.raidToBuy = null }, modifier = Modifier.heightIn(min = TouchTarget)) { Text(tr("取消", "Cancel")) } },
    )
}

/** 用副本券兌換: how many tickets to swap for [k], or buy a ticket first when there's none. */
@Composable
private fun RaidRedeemDialog(vm: GameViewModel, k: RaidKind) {
    val tickets by vm.raidTickets.collectAsStateWithLifecycle()
    val maxQty = tickets.coerceAtMost(99)
    var qty by remember(k) { mutableStateOf(1) }
    if (qty > maxQty && maxQty >= 1) qty = maxQty
    AlertDialog(
        onDismissRequest = { vm.raidToBuy = null },
        icon = { SpriteIcon(k.reward.building, Modifier.size(56.dp)) },
        title = { Text(tr("兌換「${k.label}」", "Redeem “${k.label}”")) },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Spacing.md), modifier = Modifier.fillMaxWidth()) {
                HelpText(tr("一張副本券換一個限定副本，換了放進背包，想打時到團隊頁提供。", "One raid ticket for one limited raid; it goes to your bag, provide it from the team page."))
                Text(tr("副本券：$tickets 張", "Raid tickets: $tickets"), style = MaterialTheme.typography.titleMedium, modifier = Modifier.testTag("raid-tickets"))
                if (maxQty < 1) {
                    HelpText(tr("還沒有副本券：先買一張再來兌換", "No raid tickets yet: buy one first"), color = MaterialTheme.colorScheme.error)
                    if (vm.payments) OutlinedButton(
                        onClick = { vm.buyRaidTicket() },
                        enabled = vm.pendingPurchase == null,
                        modifier = Modifier.heightIn(min = TouchTarget).testTag("raid-ticket-buy"),
                    ) {
                        Text(tr("買副本券", "Buy a raid ticket"))
                        Spacer(Modifier.width(Spacing.sm))
                        PriceText(com.islandsurvival.app.domain.Teams.TICKET_PRICE_TWD, vm.priceNow(Purchase.RaidTicket))
                    }
                } else {
                    QuantityStepper(qty, { qty = it }, 1..maxQty, tag = "raid-qty")
                    HelpText(tr("用掉 $qty 張副本券", "Uses $qty ticket(s)"))
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { vm.confirmBuyRaid(k, qty) },
                enabled = maxQty >= 1 && !vm.buyingBuilding,
                modifier = Modifier.heightIn(min = TouchTarget).testTag("raid-buy-ok"),
            ) { Text(if (qty > 1) tr("兌換 ×$qty", "Redeem ×$qty") else tr("兌換", "Redeem")) }
        },
        dismissButton = { TextButton(onClick = { vm.raidToBuy = null }, modifier = Modifier.heightIn(min = TouchTarget)) { Text(tr("取消", "Cancel")) } },
    )
}

/** The 提供 confirm: who pays and what happens. */
@Composable
fun RaidStartDialog(vm: GameViewModel) {
    val k = vm.raidToStart ?: return
    val members = vm.team?.members?.size ?: 1
    AlertDialog(
        onDismissRequest = { vm.raidToStart = null },
        title = { Text(tr("提供「${k.label}」？", "Provide “${k.label}”?")) },
        text = {
            Text(tr(
                "從背包拿出一個「${k.label}」。等隊友到齊再按「開始」，開始前都能取消放回背包。",
                "Takes one “${k.label}” from your bag. Press Start when the team is ready; until then you can cancel it back to the bag.",
            ))
        },
        confirmButton = { TextButton(onClick = { vm.startRaid(k) }, modifier = Modifier.testTag("raid-start-ok")) { Text(tr("提供", "Provide")) } },
        dismissButton = { TextButton(onClick = { vm.raidToStart = null }) { Text(tr("取消", "Cancel")) } },
    )
}

/** A raid's details, opened from anywhere a raid shows (shop, team page, focus page); its story plays only once it begins. */
@Composable
fun RaidDetailDialog(vm: GameViewModel) {
    val k = vm.raidDetail ?: return
    val t = vm.team
    val members = t?.members?.size ?: 2
    val now = System.currentTimeMillis()
    val current = t?.raid?.takeIf { it.ready || it.running(now) }
    androidx.compose.ui.window.Dialog(
        onDismissRequest = vm::closeRaidDetail,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false),
    ) {
        androidx.compose.material3.Surface(
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.padding(Spacing.lg).widthIn(max = 560.dp).fillMaxWidth().testTag("raid-detail"),
        ) {
            Column(
                Modifier.verticalScroll(rememberScrollState()).padding(Spacing.lg),
                verticalArrangement = Arrangement.spacedBy(Spacing.sm),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
                    BossSprite(k, Modifier.size(72.dp), animate = !LocalReducedMotion.current)
                    Column(Modifier.weight(1f)) {
                        Text(k.label, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, modifier = Modifier.testTag("raid-detail-name"))
                        Text(stars(k.tier) + (if (k.member) tr("・會員限定", " · members-only") else "") + (if (k.limited) tr("・限定", " · limited") else ""), style = MaterialTheme.typography.labelLarge)
                    }
                }
                RaidFact("HP", "${k.hp(members)}")
                RaidFact(tr("時間", "Time"), tr("開始後 ${k.timeText}", "${k.timeText} once started"))
                RaidFact(tr("攻擊", "Attack"), tr("完成專注就會打牠，連續天數越長傷害越高", "Finished sessions hit it; a longer streak hits harder"))
                RaidFact(tr("反擊", "Strikes"), tr("定時用「${k.attackName}」反擊全隊", "Strikes the team with ${k.attackName} now and then"))
                RaidFact(
                    tr("怒氣", "Rage"),
                    if (k.hasRage) tr("怒氣滿了會放大招「${k.ultName}」", "Unleashes ${k.ultName} when enraged")
                    else tr("沒有", "None"),
                )
                RaidFact(tr("價格", "Cost"), k.priceText + if (k.member) tr("（會員才能提供，全隊都能打）", " (members provide; the whole team fights)") else "")
                val have = vm.raidStock.collectAsStateWithLifecycle().value[k] ?: 0
                RaidFact(tr("背包", "Bag"), tr("有 $have 個", "$have"))
                RaidFact(tr("打倒獎勵", "Reward"), tr("金幣 ${k.reward.coins}、鑽石 ${k.reward.diamonds}、${k.reward.building.label}", "Coins ${k.reward.coins}, diamonds ${k.reward.diamonds}, ${k.reward.building.label}"))
                RaidFact(tr("防禦", "Defense"), tr("防禦值 ${vm.defense}：完好的土地越多，受的傷越少", "Defense ${vm.defense}: more healthy land, less damage"))
                RaidFact(tr("領獎門檻", "To qualify"), tr("自己打出總血量 ${Teams.FULL_REWARD_PERCENT}%（${Teams.fullRewardNeed(k.hp(members))} 傷害）", "Deal ${Teams.FULL_REWARD_PERCENT}% of its HP yourself (${Teams.fullRewardNeed(k.hp(members))})"))
                HelpText(tr("反擊隔天才扣 HP。沒打倒、或打倒了但自己沒到門檻，都有安慰獎。", "Strikes come off your HP the next day. A raid that gets away, or one you dealt too little in, still pays a little."))
                if (current?.kind == k) {
                    // The story only once the fight has begun (1.0.0): watched again from here while it runs.
                    if (current.running(now)) Button(
                        onClick = { vm.showRaidStory(k) },
                        modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget).testTag("raid-detail-story"),
                    ) { Text(tr("再看一次故事", "Watch the story again")) }
                    OutlinedButton(
                        onClick = { vm.closeRaidDetail(); vm.route = Route.Team },
                        modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget).testTag("raid-detail-team"),
                    ) { Text(tr("到團隊頁", "Go to the team")) }
                } else {
                    if (have > 0 && vm.raidDetailProvide) RaidProvideButton(vm, k, t, current != null, have)
                    RaidBuyButton(vm, k)
                }
                TextButton(
                    onClick = vm::closeRaidDetail,
                    modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget).testTag("raid-detail-close"),
                ) { Text(tr("關閉", "Close")) }
            }
        }
    }
}

@Composable
private fun RaidFact(label: String, value: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
        Text(label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, modifier = Modifier.widthIn(min = 64.dp))
        Text(value, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
    }
}

/** The boss, breathing (and shaking when [angry]). */
@Composable
private fun BossSprite(k: RaidKind, modifier: Modifier, animate: Boolean, angry: Boolean = false) {
    val anim = rememberInfiniteTransition(label = "boss")
    val bob by anim.animateFloat(0f, 1f, infiniteRepeatable(tween(1400, easing = LinearEasing), RepeatMode.Reverse), label = "bob")
    val shake by anim.animateFloat(-1f, 1f, infiniteRepeatable(tween(90, easing = LinearEasing), RepeatMode.Reverse), label = "shake")
    Box(
        modifier.graphicsLayer {
            if (animate) {
                translationY = -bob * size.height * 0.06f
                scaleX = 1f + bob * 0.04f
                scaleY = 1f + bob * 0.04f
                if (angry) translationX = shake * size.width * 0.03f
            }
        },
    ) { SpriteIcon(k.reward.building, Modifier.fillMaxSize()) }
}

private val StoryInk = Color(0xFF140A12)
private val StoryPaper = Color(0xFFF7EBD3)
private val StoryGold = Color(0xFFFFCF4D)

/** 1.0.0: the raid's story, page by page, with its boss animated over a stormy sky. */
@Composable
fun RaidStoryOverlay(vm: GameViewModel, story: GameViewModel.RaidStoryPlay) {
    val k = story.kind
    val pages = story.pages
    var page by remember(story) { mutableIntStateOf(0) }
    val text = pages[page]
    val reduced = LocalReducedMotion.current
    var shown by remember(story, page) { mutableIntStateOf(if (reduced) text.length else 0) }
    LaunchedEffect(story, page) {
        while (shown < text.length) {
            kotlinx.coroutines.delay(40)
            shown++
        }
    }
    val typing = shown < text.length
    val last = page == pages.lastIndex
    fun next() {
        when {
            typing -> shown = text.length
            last -> vm.dismissRaidStory()
            else -> page++
        }
    }
    androidx.activity.compose.BackHandler { vm.dismissRaidStory() }
    // The attack pages (2: strikes, 3: rage) make the boss angry; it's calm in the ending.
    val angry = !story.ending && page in 2..3
    val sky = rememberInfiniteTransition(label = "sky")
    val flash by sky.animateFloat(0f, 1f, infiniteRepeatable(tween(2600, easing = LinearEasing), RepeatMode.Restart), label = "flash")
    Box(
        Modifier
            .fillMaxSize()
            .background(StoryInk)
            .clickable(interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, indication = null) { next() }
            .testTag("raid-story"),
    ) {
        if (!reduced) {
            Canvas(Modifier.fillMaxSize()) {
                // Rain, and a lightning flash now and then (red when the boss is angry).
                val w = size.width
                val h = size.height
                for (i in 0 until 40) {
                    val x = (i * 97 % 100) / 100f * w
                    val y = ((i * 53 % 100) / 100f + flash) % 1f * h
                    drawLine(StoryPaper.copy(alpha = 0.15f), androidx.compose.ui.geometry.Offset(x, y), androidx.compose.ui.geometry.Offset(x - 6f, y + 24f), strokeWidth = 2f)
                }
                val bolt = if (flash > 0.92f) (1f - (flash - 0.92f) / 0.08f) else 0f
                if (bolt > 0f) drawRect((if (angry) Color(0xFFFF4D4D) else StoryPaper).copy(alpha = 0.25f * bolt))
            }
        }
        Column(
            Modifier.fillMaxSize().safeDrawingPadding().padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (story.ending) tr("副本「${k.label}」・結局", "Raid: ${k.label} · ending") else tr("副本「${k.label}」", "Raid: ${k.label}"),
                    color = StoryPaper.copy(alpha = 0.8f),
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = vm::dismissRaidStory, modifier = Modifier.testTag("raid-story-skip")) {
                    Text(tr("略過", "Skip"), color = StoryPaper.copy(alpha = 0.7f))
                }
            }
            Spacer(Modifier.weight(0.5f))
            when {
                // The prize on the last page of a win; the beaten boss fades before that.
                story.ending && story.won && last -> SpriteIcon(k.reward.building, Modifier.size(180.dp).testTag("raid-story-prize"))
                story.ending && story.won -> BossSprite(k, Modifier.size(180.dp).alpha(0.4f).testTag("raid-story-boss"), animate = false)
                else -> BossSprite(k, Modifier.size(180.dp).testTag("raid-story-boss"), animate = !reduced && !story.ending, angry = angry)
            }
            Spacer(Modifier.height(24.dp))
            Text(
                text.take(shown),
                color = StoryPaper,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.widthIn(max = 560.dp).fillMaxWidth().heightIn(min = 120.dp).testTag("raid-story-text"),
            )
            Spacer(Modifier.weight(1f))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                pages.indices.forEach { i ->
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(50))
                            .background(if (i == page) StoryGold else StoryPaper.copy(alpha = 0.3f))
                            .padding(horizontal = if (i == page) 10.dp else 4.dp, vertical = 4.dp),
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = { next() },
                colors = ButtonDefaults.buttonColors(containerColor = StoryGold, contentColor = Color(0xFF3B2A12)),
                modifier = Modifier.widthIn(max = 560.dp).fillMaxWidth().heightIn(min = 56.dp).testTag("raid-story-next"),
            ) { Text(if (last && !typing) (if (story.ending) tr("完成", "Done") else tr("出發！", "Let's go!")) else tr("繼續", "Next"), fontWeight = FontWeight.Bold) }
        }
    }
}
