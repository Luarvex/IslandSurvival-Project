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
import com.islandsurvival.app.domain.JoinLink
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
        if (room == null || !vm.inStudyRoom) {
            HelpText(tr(
                "和同學、朋友開一間讀書室，看得到彼此正在專注。一起專注超過一半的時間，經驗 +${StudyRooms.XP_PERCENT}%。",
                "Open a study room with classmates or friends and see each other focus. Focus together for over half a session: XP +${StudyRooms.XP_PERCENT}%.",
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
    val context = LocalContext.current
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
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            OutlinedButton(
                onClick = { vm.scanJoinCode(context) },
                modifier = Modifier.weight(1f).heightIn(min = TouchTarget).testTag("room-scan"),
            ) { Text(tr("掃 QR code", "Scan QR code")) }
            Button(
                onClick = { vm.joinStudyRoom(code) },
                enabled = StudyRooms.isCode(code) && !vm.studyRoomBusy,
                modifier = Modifier.weight(1f).heightIn(min = TouchTarget).testTag("room-join-go"),
            ) { Text(tr("加入", "Join")) }
        }
    }
}

@Composable
private fun CreateRoomCard(vm: GameViewModel) {
    var name by rememberSaveable { mutableStateOf("") }
    AppCard(Modifier.testTag("room-create")) {
        SectionTitle(tr("開一間讀書室", "Open a room"))
        HelpText(tr("最多 ${StudyRooms.MAX_MEMBERS} 人，不用是好友。開好後把代碼或 QR code 給大家。", "Up to ${StudyRooms.MAX_MEMBERS} people, no need to be friends. Then share the code or QR code."))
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
    var showQr by remember { mutableStateOf(false) }
    AppCard(Modifier.testTag("room-head"), color = MaterialTheme.colorScheme.secondaryContainer) {
        Text(room.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        HelpText(tr("${room.members.size} / ${StudyRooms.MAX_MEMBERS} 人・${room.focusingCount(now)} 人專注中", "${room.members.size} / ${StudyRooms.MAX_MEMBERS} · ${room.focusingCount(now)} focusing"))
        Text(
            room.code.chunked(3).joinToString(" "),
            style = MaterialTheme.typography.displaySmall,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.testTag("room-code-shown"),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            OutlinedButton(
                onClick = { showQr = true },
                modifier = Modifier.weight(1f).heightIn(min = TouchTarget).testTag("room-qr"),
            ) { Text("QR code") }
            OutlinedButton(
                onClick = {
                    val text = tr("來「孤島求生」讀書室一起專注！代碼 ${room.code}\n", "Focus with me in an Island Survival study room! Code ${room.code}\n") + JoinLink.roomUrl(room.code)
                    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
                    runCatching { context.startActivity(Intent.createChooser(send, tr("邀請朋友", "Invite friends"))) }
                },
                modifier = Modifier.weight(1f).heightIn(min = TouchTarget).testTag("room-share"),
            ) { Text(tr("邀請", "Invite")) }
        }
        HelpText(tr(
            "同一時間有人專注，大家都看得到。完成時，其他人一起專注超過一半的時間：經驗 +${StudyRooms.XP_PERCENT}%。",
            "Everyone sees who's focusing. Finish a session with others focusing for over half of it: XP +${StudyRooms.XP_PERCENT}%.",
        ))
    }
    if (showQr) {
        QrDialog(
            title = room.name,
            text = JoinLink.roomUrl(room.code),
            caption = tr("用孤島求生的「掃 QR code」掃這個，就會加入讀書室（代碼 ${room.code}）", "Scan this in Island Survival to join the room (code ${room.code})"),
            onDismiss = { showQr = false },
        )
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
                Text(
                    m.name + (if (m.me) tr("（你）", " (you)") else "") + (if (m.owner) tr("・房主", " · host") else ""),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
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

/** A QR code to scan, big and sharp, with a line under it. */
@Composable
fun QrDialog(title: String, text: String, caption: String, onDismiss: () -> Unit) {
    val bitmap = remember(text) { com.islandsurvival.app.platform.QrCode.bitmap(text).asImageBitmap() }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
                Image(
                    bitmap = bitmap,
                    contentDescription = tr("QR code", "QR code"),
                    filterQuality = FilterQuality.None,
                    modifier = Modifier.size(240.dp).clip(RoundedCornerShape(12.dp)).background(androidx.compose.ui.graphics.Color.White).padding(4.dp).testTag("qr-image"),
                )
                Text(caption, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
            }
        },
        confirmButton = { TextButton(onClick = onDismiss, modifier = Modifier.testTag("qr-close")) { Text(tr("關閉", "Close")) } },
    )
}
