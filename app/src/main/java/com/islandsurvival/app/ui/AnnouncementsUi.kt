package com.islandsurvival.app.ui

import com.islandsurvival.app.domain.tr
import androidx.compose.material3.OutlinedButton

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Surface
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.islandsurvival.app.domain.Announcement
import com.islandsurvival.app.domain.Inbox
import com.islandsurvival.app.domain.InboxKind
import com.islandsurvival.app.domain.InboxMessage
import com.islandsurvival.app.domain.AnnouncementRules

/** 設定 → 信箱: announcements and the game's notes (gifts, reminders), the newest 20. */
@Composable
fun InboxCard(vm: GameViewModel) {
    val list = vm.inbox
    AppCard(Modifier.testTag("inbox")) {
        var askDeleteRead by remember { mutableStateOf(false) }
        SectionTitle(tr("最近 ${list.size} 則", "Latest ${list.size}")) {
            if (Inbox.unread(list) > 0) {
                TextButton(onClick = vm::readAllInbox, modifier = Modifier.heightIn(min = TouchTarget).testTag("inbox-read-all")) { Text(tr("全部已讀", "Mark all read")) }
            }
            if (list.any { it.read }) {
                TextButton(onClick = { askDeleteRead = true }, modifier = Modifier.heightIn(min = TouchTarget).testTag("inbox-delete-read")) {
                    Text(tr("刪除已讀", "Delete read"), color = MaterialTheme.colorScheme.error)
                }
            }
        }
        if (askDeleteRead) {
            val n = list.count { it.read }
            AlertDialog(
                modifier = Modifier.buttonSounds().testTag("inbox-delete-read-ask"),
                onDismissRequest = { askDeleteRead = false },
                title = { Text(tr("刪除 $n 則已讀信件？", "Delete $n read messages?")) },
                text = { Text(tr("刪除後就不會再出現，未讀的信件會保留。", "They won’t come back. Unread messages stay.")) },
                confirmButton = {
                    TextButton(onClick = { askDeleteRead = false; vm.deleteReadInbox() }, modifier = Modifier.testTag("inbox-delete-read-ok")) {
                        Text(tr("刪除", "Delete"), color = MaterialTheme.colorScheme.error)
                    }
                },
                dismissButton = { TextButton(onClick = { askDeleteRead = false }) { Text(tr("取消", "Cancel")) } },
            )
        }
        if (list.isEmpty()) HelpText(tr("信箱是空的。公告和提醒會放在這裡，最多保留 ${Inbox.MAX} 則。", "The mailbox is empty. Announcements and reminders land here; the newest ${Inbox.MAX} are kept."))
        list.forEachIndexed { i, m ->
            if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            InboxRow(m, onOpen = { vm.readInbox(m.id) }, onDelete = { vm.deleteInbox(m.id) })
        }
    }
}

private val INBOX_TIME = java.time.format.DateTimeFormatter.ofPattern("M/d HH:mm")

@Composable
private fun InboxRow(m: InboxMessage, onOpen: () -> Unit, onDelete: () -> Unit) {
    var open by remember(m.id) { mutableStateOf(!m.read) }
    Column(
        Modifier
            .fillMaxWidth()
            .clickable { open = !open; onOpen() }
            .padding(vertical = Spacing.xs)
            .testTag("inbox-${m.id}"),
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            Surface(
                shape = MaterialTheme.shapes.small,
                color = if (m.kind == InboxKind.ANNOUNCEMENT) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.secondaryContainer,
            ) {
                Text(m.kind.label, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(horizontal = Spacing.sm, vertical = 2.dp))
            }
            Text(
                m.title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = if (m.read) FontWeight.Normal else FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (!m.read) Box(Modifier.size(8.dp).background(MaterialTheme.colorScheme.error, CircleShape).testTag("inbox-unread"))
            Text(
                java.time.Instant.ofEpochMilli(m.atMs).atZone(java.time.ZoneId.systemDefault()).format(INBOX_TIME),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            androidx.compose.material3.IconButton(onClick = onDelete, modifier = Modifier.testTag("inbox-delete-${m.id}")) {
                GlyphIcon(Glyph.TRASH, contentDescription = tr("刪除這封信", "Delete this message"), size = IconSize.sm, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (open && m.kind == InboxKind.ANNOUNCEMENT) {
            MarkdownText(m.body, style = MaterialTheme.typography.bodyMedium)
        } else {
            Text(
                if (m.kind == InboxKind.ANNOUNCEMENT) com.islandsurvival.app.domain.Markdown.plain(m.body) else m.body,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = if (open) Int.MAX_VALUE else 2,
                overflow = TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** An announcement nobody on this phone has confirmed yet, popped up when the app opens. */
@Composable
fun AnnouncementPopup(vm: GameViewModel, a: Announcement) {
    AlertDialog(
        onDismissRequest = {},
        icon = { GlyphIcon(Glyph.MAIL, contentDescription = null, size = IconSize.md) },
        title = { Text(a.title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                Text(a.date, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                MarkdownText(a.body, Modifier.testTag("announcement-body"))
                HelpText(tr("按確認後就不會再跳出，之後可以在 我的 → 信箱 再看", "It won’t pop up again once confirmed; find it later in Me → Mailbox"))
            }
        },
        confirmButton = {
            Button(onClick = vm::confirmAnnouncement, shapes = ButtonDefaults.shapes(), modifier = Modifier.testTag("announcement-ok")) { Text(tr("確認", "OK")) }
        },
        modifier = Modifier.testTag("announcement-popup").buttonSounds(),
    )
}

@Composable
private fun AnnouncementText(a: Announcement) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(a.title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
            Text(a.date, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        MarkdownText(a.body, style = MaterialTheme.typography.bodyMedium)
    }
}

/** Settings → 管理員 (admins only): post and remove announcements. */
@Composable
fun AdminCard(vm: GameViewModel) {
    var title by rememberSaveable { mutableStateOf("") }
    var body by rememberSaveable { mutableStateOf("") }
    // 排程發布: null = post now, otherwise when it goes out (wall time, ms).
    var publishAt by rememberSaveable { mutableStateOf<Long?>(null) }
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
    AdminFeedbackCard(vm)
    ReportsCard(vm)
    AppCard(Modifier.testTag("admin-settings")) {
        SectionTitle(tr("發布公告", "Post an announcement"))
        HelpText(tr("所有玩家登入或打開 App 時會跳出，按確認後放進信箱。內容用 Markdown 寫：上傳 .md 檔，或直接在下面輸入。", "Pops up for every player who signs in or opens the app, then goes to their mailbox. Written in Markdown: upload a .md file or type below."))
        val context = androidx.compose.ui.platform.LocalContext.current
        val pickMd = androidx.activity.compose.rememberLauncherForActivityResult(
            androidx.activity.result.contract.ActivityResultContracts.OpenDocument(),
        ) { uri ->
            if (uri != null) vm.readAnnouncementFile(context, uri) { t, b -> title = t; body = b }
        }
        OutlinedButton(
            onClick = { pickMd.launch(arrayOf("text/markdown", "text/x-markdown", "text/plain", "application/octet-stream")) },
            modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget).testTag("announce-upload-md"),
        ) { Text(tr("上傳 .md 檔", "Upload a .md file")) }
        OutlinedTextField(
            value = title,
            onValueChange = { if (it.length <= AnnouncementRules.TITLE_MAX + 5) title = it },
            label = { Text(tr("標題（最多 ${AnnouncementRules.TITLE_MAX} 字）", "Title (up to ${AnnouncementRules.TITLE_MAX} characters)")) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("announce-title"),
        )
        OutlinedTextField(
            value = body,
            onValueChange = { if (it.length <= AnnouncementRules.BODY_MAX + 20) body = it },
            label = { Text(tr("內容（Markdown，最多 ${AnnouncementRules.BODY_MAX} 字）", "Text (Markdown, up to ${AnnouncementRules.BODY_MAX} characters)")) },
            minLines = 3,
            maxLines = 12,
            modifier = Modifier.fillMaxWidth().testTag("announce-body"),
        )
        if (body.isNotBlank()) {
            Text(tr("預覽", "Preview"), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth().testTag("announce-preview"),
            ) {
                Column(Modifier.padding(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    if (title.isNotBlank()) Text(title, style = MaterialTheme.typography.titleMedium)
                    MarkdownText(body, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
        ScheduleChooser(publishAt) { publishAt = it }
        Button(
            onClick = { vm.postAnnouncement(title, body, publishAt) { title = ""; body = ""; publishAt = null } },
            enabled = !vm.cloudBusy,
            shapes = ButtonDefaults.shapes(),
            modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget).testTag("announce-post"),
        ) { Text(publishAt?.let { tr("排程發布（${formatScheduleTime(it)}）", "Schedule (${formatScheduleTime(it)})") } ?: tr("立即發布", "Post now")) }
    }
    if (vm.announcements.isNotEmpty()) {
        AppCard {
            SectionTitle(tr("已發布與排程中的公告", "Posted and scheduled"))
            val now = System.currentTimeMillis()
            vm.announcements.forEachIndexed { i, a ->
                if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(verticalAlignment = Alignment.Top) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                        if (!a.isOut(now)) {
                            Surface(shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.testTag("announce-scheduled-${a.id}")) {
                                Text(
                                    tr("排程中・${formatScheduleTime(Inbox.timeOf(a.shownAt, now))} 發布", "Scheduled: ${formatScheduleTime(Inbox.timeOf(a.shownAt, now))}"),
                                    style = MaterialTheme.typography.labelMedium,
                                    modifier = Modifier.padding(horizontal = Spacing.sm, vertical = 2.dp),
                                )
                            }
                        }
                        AnnouncementText(a)
                    }
                    Spacer(Modifier.width(Spacing.sm))
                    TextButton(
                        onClick = { vm.deleteAnnouncement(a.id) },
                        enabled = !vm.cloudBusy,
                        modifier = Modifier.heightIn(min = TouchTarget).testTag("announce-delete-${a.id}"),
                    ) { Text(tr("刪除", "Delete"), color = MaterialTheme.colorScheme.error) }
                }
            }
        }
    }
    }
}

private val SCHEDULE_TIME = java.time.format.DateTimeFormatter.ofPattern("yyyy/M/d HH:mm")

/** "2026/11/20 20:00" in the phone's time zone. */
internal fun formatScheduleTime(ms: Long): String =
    java.time.Instant.ofEpochMilli(ms).atZone(java.time.ZoneId.systemDefault()).format(SCHEDULE_TIME)

/**
 * 立即發布 or 指定時間 (排程發布): a date picker, then a 24-hour time picker. Starts on the next
 * whole hour; past times are refused when posting ([com.islandsurvival.app.domain.AnnouncementRules.scheduleProblem]).
 */
@Composable
private fun ScheduleChooser(publishAt: Long?, onChange: (Long?) -> Unit) {
    var pickDate by remember { mutableStateOf(false) }
    var pickTime by remember { mutableStateOf(false) }
    val zone = java.time.ZoneId.systemDefault()
    Text(tr("發布時間", "When"), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        androidx.compose.material3.FilterChip(
            selected = publishAt == null,
            onClick = { onChange(null) },
            label = { Text(tr("立即發布", "Now")) },
            modifier = Modifier.heightIn(min = TouchTarget).testTag("announce-now"),
        )
        androidx.compose.material3.FilterChip(
            selected = publishAt != null,
            onClick = {
                if (publishAt == null) {
                    val next = java.time.ZonedDateTime.now(zone).plusHours(1).withMinute(0).withSecond(0).withNano(0)
                    onChange(next.toInstant().toEpochMilli())
                }
            },
            label = { Text(tr("指定時間", "Schedule")) },
            modifier = Modifier.heightIn(min = TouchTarget).testTag("announce-schedule"),
        )
    }
    if (publishAt != null) {
        val at = java.time.Instant.ofEpochMilli(publishAt).atZone(zone)
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            OutlinedButton(onClick = { pickDate = true }, modifier = Modifier.weight(1f).heightIn(min = TouchTarget).testTag("announce-date")) {
                Text("%d/%d/%d".format(at.year, at.monthValue, at.dayOfMonth))
            }
            OutlinedButton(onClick = { pickTime = true }, modifier = Modifier.weight(1f).heightIn(min = TouchTarget).testTag("announce-time")) {
                Text("%02d:%02d".format(at.hour, at.minute))
            }
        }
        HelpText(tr("時間到了，玩家下次打開 App 時就會跳出這則公告。", "Players get it the next time they open the app after this time."))
    }
    if (pickDate && publishAt != null) {
        val at = java.time.Instant.ofEpochMilli(publishAt).atZone(zone)
        // The date picker works in UTC midnights.
        val state = androidx.compose.material3.rememberDatePickerState(
            initialSelectedDateMillis = at.toLocalDate().atStartOfDay(java.time.ZoneOffset.UTC).toInstant().toEpochMilli(),
        )
        androidx.compose.material3.DatePickerDialog(
            onDismissRequest = { pickDate = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { utc ->
                        val day = java.time.Instant.ofEpochMilli(utc).atZone(java.time.ZoneOffset.UTC).toLocalDate()
                        onChange(at.with(day).toInstant().toEpochMilli())
                    }
                    pickDate = false
                }) { Text(tr("確定", "OK")) }
            },
            dismissButton = { TextButton(onClick = { pickDate = false }) { Text(tr("取消", "Cancel")) } },
        ) { androidx.compose.material3.DatePicker(state = state) }
    }
    if (pickTime && publishAt != null) {
        val at = java.time.Instant.ofEpochMilli(publishAt).atZone(zone)
        val state = androidx.compose.material3.rememberTimePickerState(initialHour = at.hour, initialMinute = at.minute, is24Hour = true)
        AlertDialog(
            onDismissRequest = { pickTime = false },
            title = { Text(tr("發布時間", "Time")) },
            text = { androidx.compose.material3.TimePicker(state = state) },
            confirmButton = {
                TextButton(onClick = {
                    onChange(at.withHour(state.hour).withMinute(state.minute).toInstant().toEpochMilli())
                    pickTime = false
                }) { Text(tr("確定", "OK")) }
            },
            dismissButton = { TextButton(onClick = { pickTime = false }) { Text(tr("取消", "Cancel")) } },
        )
    }
}
