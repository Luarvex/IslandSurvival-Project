package com.islandsurvival.app.ui

import android.content.Intent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.islandsurvival.app.domain.RoomMember
import com.islandsurvival.app.domain.StudyRoom
import com.islandsurvival.app.domain.StudyRooms
import com.islandsurvival.app.domain.tr

/** 1.0.0: the 讀書室 card on the focus page: where the room is at, one tap to it. */
@Composable
fun StudyRoomCard(vm: GameViewModel) {
    val room = vm.studyRoom
    AppCard(Modifier.testTag("study-room-card")) {
        SectionTitle(tr("讀書室", "Study room"))
        val teamRooms = vm.team?.rooms.orEmpty()
        if ((room == null || !vm.inStudyRoom) && teamRooms.isNotEmpty()) {
            // 1.0.0: the team has a room open: one tap to join it. 1.0.5: several: pick one on the team page.
            val one = teamRooms.singleOrNull()
            if (one != null) {
                Text(tr("團隊的「${one.name}」開著", "Your team's “${one.name}” is open"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                HelpText(tr("${one.members} 人・${one.focusing} 人專注中", "${one.members} in it · ${one.focusing} focusing"))
            } else {
                Text(tr("團隊有 ${teamRooms.size} 間讀書室開著", "Your team has ${teamRooms.size} rooms open"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                HelpText(tr("共 ${teamRooms.sumOf { it.members }} 人・${teamRooms.sumOf { it.focusing }} 人專注中", "${teamRooms.sumOf { it.members }} in them · ${teamRooms.sumOf { it.focusing }} focusing"))
            }
            Button(
                onClick = { if (one != null) vm.joinTeamRoom(one.code) else { vm.teamSection = TeamSection.ROOM; vm.route = Route.Team } },
                enabled = !vm.teamBusy,
                modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget).testTag("study-room-team-join"),
            ) { Text(if (one != null) tr("加入團隊讀書室", "Join the team room") else tr("選一間加入", "Pick one to join")) }
        } else if (room == null || !vm.inStudyRoom) {
            HelpText(tr(
                "和朋友開一間讀書室，看得到彼此在專注，一起專注還有經驗加成。",
                "Open a study room with friends to see each other focus, with bonus XP for focusing together.",
            ))
        } else {
            val now = System.currentTimeMillis()
            Text(room.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            HelpText(tr("${room.members.size} 人・${room.focusingCount(now)} 人專注中", "${room.members.size} in the room · ${room.focusingCount(now)} focusing"))
        }
        OutlinedButton(
            onClick = { vm.route = Route.StudyRoom },
            modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget).testTag("study-room-open"),
        ) { Text(if (room == null || !vm.inStudyRoom) tr("開或加入讀書室", "Open or join a study room") else tr("進入讀書室", "Go to the study room")) }
    }
}

/** 1.0.0: the 讀書室 page: open or join a room, or the room itself. */
@Composable
fun StudyRoomScreen(vm: GameViewModel) {
    DisposableEffect(Unit) {
        vm.studyRoomOpen = true
        onDispose { vm.studyRoomOpen = false }
    }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            kotlinx.coroutines.delay(10_000)
            now = System.currentTimeMillis()
        }
    }
    val room = vm.studyRoom?.takeIf { vm.inStudyRoom }
    LazyColumn(
        Modifier.fillMaxSize().testTag("study-room"),
        contentPadding = PaddingValues(start = Spacing.lg, end = Spacing.lg, bottom = Spacing.xl),
        verticalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        item { ScreenHeader(tr("讀書室", "Study room"), onBack = { vm.route = Route.Tabs }, modifier = Modifier.bleed(Spacing.lg)) }
        when {
            !vm.roomSignedIn -> item {
                AppCard {
                    HelpText(tr("登入 Google 帳號才能用讀書室。", "Sign in with Google to use study rooms."))
                    val context = LocalContext.current
                    Button(
                        onClick = { vm.signInWithGoogle(context) },
                        modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget),
                    ) { Text(tr("用 Google 登入", "Sign in with Google")) }
                }
            }
            room == null -> {
                item(key = "join") { JoinRoomCard(vm) }
                item(key = "create") { CreateRoomCard(vm) }
            }
            else -> {
                item(key = "head") { RoomHeadCard(vm, room, now) }
                items(room.members, key = { it.id }) { m -> MemberRow(vm, room, m, now) }
                item(key = "actions") { RoomActions(vm) }
            }
        }
    }
}

@Composable
private fun JoinRoomCard(vm: GameViewModel) {
    var code by rememberSaveable { mutableStateOf("") }
    AppCard(Modifier.testTag("room-join")) {
        SectionTitle(tr("加入讀書室", "Join a room"))
        OutlinedTextField(
            value = code,
            onValueChange = { code = StudyRooms.normalize(it).take(6) },
            label = { Text(tr("6 碼代碼", "6-letter code")) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
            modifier = Modifier.fillMaxWidth().testTag("room-code"),
        )
        Button(
            onClick = { vm.joinStudyRoom(code) },
            enabled = StudyRooms.isCode(code) && !vm.studyRoomBusy,
            modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget).testTag("room-join-go"),
        ) { Text(tr("加入", "Join")) }
    }
}

@Composable
private fun CreateRoomCard(vm: GameViewModel) {
    var name by rememberSaveable { mutableStateOf("") }
    AppCard(Modifier.testTag("room-create")) {
        SectionTitle(tr("開一間讀書室", "Open a room"))
        HelpText(tr("最多 ${StudyRooms.MAX_MEMBERS} 人，不用是好友。開好後把代碼給大家。", "Up to ${StudyRooms.MAX_MEMBERS} people, no need to be friends. Then share the code."))
        OutlinedTextField(
            value = name,
            onValueChange = { name = it.take(20) },
            label = { Text(tr("名稱（例如：期末衝刺）", "Name (e.g. Exam week)")) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("room-name"),
        )
        Button(
            onClick = { vm.createStudyRoom(name) },
            enabled = !vm.studyRoomBusy,
            modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget).testTag("room-create-go"),
        ) { Text(tr("開讀書室", "Open the room")) }
    }
}

@Composable
private fun RoomHeadCard(vm: GameViewModel, room: StudyRoom, now: Long) {
    val context = LocalContext.current
    AppCard(Modifier.testTag("room-head"), color = MaterialTheme.colorScheme.secondaryContainer) {
        Text(room.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        HelpText(tr("${room.members.size} / ${room.max} 人・${room.focusingCount(now)} 人專注中", "${room.members.size} / ${room.max} · ${room.focusingCount(now)} focusing"))
        // 1.0.1: a team's room has no code to share: teammates come in from the team page.
        if (room.team != null) {
            Text(
                tr("團隊「${room.team}」的讀書室", "Team “${room.team}” study room"),
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.testTag("room-team"),
            )
            HelpText(tr("隊員到團隊頁的「讀書室」按一下就能進來，不用代碼。", "Teammates come in from the team page's Room tab, no code needed."))
            HelpText(tr("大家都看得到誰在專注，一起專注有經驗加成。", "Everyone sees who's focusing; focusing together gives bonus XP."))
            return@AppCard
        }
        Text(
            room.code.chunked(3).joinToString(" "),
            style = MaterialTheme.typography.displaySmall,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.testTag("room-code-shown"),
        )
        ShareCodeButton(
            label = tr("分享代碼", "Share code"),
            text = tr("來「孤島求生」讀書室一起專注！到「我的 → 社交 → 讀書室」輸入代碼 ${room.code}", "Focus with me in an Island Survival study room! Enter code ${room.code} under Me → Social → Study room"),
            chooserTitle = tr("邀請朋友", "Invite friends"),
            tag = "room",
        )
        HelpText(tr(
            "大家都看得到誰在專注，一起專注有經驗加成。",
            "Everyone sees who's focusing; focusing together gives bonus XP.",
        ))
    }
}

@Composable
private fun MemberRow(vm: GameViewModel, room: StudyRoom, m: RoomMember, now: Long) {
    var confirmKick by remember { mutableStateOf(false) }
    val focusing = m.focusing(now)
    AppCard(Modifier.testTag("room-member-${m.username ?: m.id}")) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
            Box(
                Modifier.size(44.dp).clip(CircleShape).background(
                    if (focusing) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHighest,
                ),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    m.name.take(1),
                    style = MaterialTheme.typography.titleMedium,
                    color = if (focusing) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        m.name + (if (m.me) tr("（你）", " (you)") else "") + (if (m.owner) tr("・房主", " · host") else ""),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    GloryMark(vm, m.username)
                }
                Text(
                    m.status(now),
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (focusing) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag("room-status-${m.username ?: m.id}"),
                )
                HelpText(tr("今天專注 ${m.todayMinutes} 分", "${m.todayMinutes} min today"))
            }
            if (room.mine && !m.me) {
                TextButton(onClick = { confirmKick = true }, modifier = Modifier.heightIn(min = TouchTarget)) { Text(tr("請離開", "Remove")) }
            }
        }
    }
    if (confirmKick) {
        AlertDialog(
            onDismissRequest = { confirmKick = false },
            title = { Text(tr("請 ${m.name} 離開？", "Remove ${m.name}?")) },
            text = { Text(tr("對方可以再用代碼加入；想擋住某人的話，到對方的島上封鎖他。", "They can join again with the code; to keep someone out, block them from their island.")) },
            confirmButton = { TextButton(onClick = { confirmKick = false; vm.kickStudyMember(m) }) { Text(tr("請離開", "Remove")) } },
            dismissButton = { TextButton(onClick = { confirmKick = false }) { Text(tr("取消", "Cancel")) } },
        )
    }
}

@Composable
private fun RoomActions(vm: GameViewModel) {
    var confirmLeave by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        Button(
            onClick = { vm.openFocusFromRoom() },
            modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget).testTag("room-focus"),
        ) { Text(if (vm.active != null) tr("回到專注", "Back to my session") else tr("開始專注", "Start focusing")) }
        TextButton(
            onClick = { confirmLeave = true },
            enabled = !vm.studyRoomBusy,
            modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget).testTag("room-leave"),
        ) { Text(tr("離開讀書室", "Leave the room")) }
    }
    if (confirmLeave) {
        AlertDialog(
            onDismissRequest = { confirmLeave = false },
            title = { Text(tr("離開讀書室？", "Leave the room?")) },
            text = { Text(tr("之後可以用代碼再加入。最後一個人離開時，讀書室就關閉了。", "You can join again with the code. The room closes when the last person leaves.")) },
            confirmButton = { TextButton(onClick = { confirmLeave = false; vm.leaveStudyRoom() }, modifier = Modifier.testTag("room-leave-ok")) { Text(tr("離開", "Leave")) } },
            dismissButton = { TextButton(onClick = { confirmLeave = false }) { Text(tr("取消", "Cancel")) } },
        )
    }
}
