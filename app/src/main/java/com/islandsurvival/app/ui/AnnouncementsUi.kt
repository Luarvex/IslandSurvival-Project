package com.islandsurvival.app.ui

import com.islandsurvival.app.domain.tr
import androidx.compose.material3.OutlinedButton

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.testTag
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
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
            InboxRow(
                m,
                onOpen = { vm.readInbox(m.id) },
                onDelete = { vm.deleteInbox(m.id) },
                // Friends' news (requests, new friends, help building…) leads to the Friends page.
                onGo = if (m.kind == InboxKind.FRIENDS) ({ vm.readInbox(m.id); vm.openFriends() }) else null,
            )
        }
    }
}

private val INBOX_TIME = java.time.format.DateTimeFormatter.ofPattern("M/d HH:mm")

@Composable
private fun InboxRow(m: InboxMessage, onOpen: () -> Unit, onDelete: () -> Unit, onGo: (() -> Unit)? = null) {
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
        if (onGo != null) {
            TextButton(
                onClick = onGo,
                contentPadding = PaddingValues(horizontal = 0.dp),
                modifier = Modifier.heightIn(min = TouchTarget).testTag("inbox-go-${m.id}"),
            ) { Text(tr("前往朋友頁 ›", "Go to Friends ›")) }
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
    // 下架時間 (0.83.5): null = stays up.
    var expireAt by rememberSaveable { mutableStateOf<Long?>(null) }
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
        ExpiryChooser(expireAt, publishAt) { expireAt = it }
        Button(
            onClick = { vm.postAnnouncement(title, body, publishAt, expireAt) { title = ""; body = ""; publishAt = null; expireAt = null } },
            enabled = !vm.cloudBusy,
            shapes = ButtonDefaults.shapes(),
            modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget).testTag("announce-post"),
        ) { Text(publishAt?.let { tr("排程發布（${formatScheduleTime(it)}）", "Schedule (${formatScheduleTime(it)})") } ?: tr("立即發布", "Post now")) }
    }
    if (vm.announcements.isNotEmpty()) AdminAnnouncementList(vm)
    }
}

/** A small label on an announcement row (排程中, 已收回, 已編輯). */
@Composable
private fun AnnouncementTag(text: String, tag: String, color: androidx.compose.ui.graphics.Color) {
    Surface(shape = MaterialTheme.shapes.small, color = color, modifier = Modifier.testTag(tag)) {
        Text(text, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(horizontal = Spacing.sm, vertical = 2.dp))
    }
}

/** "已確認 12 人（登入帳號 10）・確認率 62.50%". */
internal fun announcementStatsText(s: com.islandsurvival.app.domain.AnnouncementStats): String {
    val who = if (s.confirmed > s.confirmedSignedIn) {
        tr("已確認 ${s.confirmed} 人（登入帳號 ${s.confirmedSignedIn}）", "${s.confirmed} confirmed (${s.confirmedSignedIn} signed in)")
    } else {
        tr("已確認 ${s.confirmed} 人", "${s.confirmed} confirmed")
    }
    val rate = s.ratePercent?.let { tr("確認率 $it", "rate $it") }
        ?: tr("發布後還沒有登入的玩家上線", "no signed-in player on since")
    return "$who・$rate"
}

/** Admins: every announcement, with 編輯, 收回／恢復, 刪除 and how many confirmed it. */
@Composable
private fun AdminAnnouncementList(vm: GameViewModel) {
    var editing by rememberSaveable { mutableStateOf<Long?>(null) }
    // 收回 or 刪除 waiting for 確定: (what, the announcement).
    var ask by remember { mutableStateOf<Pair<String, Announcement>?>(null) }
    AppCard(Modifier.testTag("announce-list")) {
        SectionTitle(tr("已發布與排程中的公告", "Posted and scheduled"))
        HelpText(tr(
            "確認率＝確認的登入帳號 ÷ 發布後有上線的登入玩家。沒登入的手機只算進確認人數。",
            "Rate = signed-in accounts that confirmed ÷ signed-in players on since it went out. Phones not signed in only count as confirmed.",
        ))
        val now = System.currentTimeMillis()
        vm.announcements.forEachIndexed { i, a ->
            if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            if (editing == a.id) {
                AnnouncementEditor(vm, a, onClose = { editing = null })
            } else Column(
                Modifier.fillMaxWidth().testTag("announce-row-${a.id}").then(if (a.retracted || a.isExpired(now)) Modifier.alpha(0.6f) else Modifier),
                verticalArrangement = Arrangement.spacedBy(Spacing.xs),
            ) {
                androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.xs), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    if (a.retracted) {
                        AnnouncementTag(tr("已收回", "Retracted"), "announce-retracted-${a.id}", MaterialTheme.colorScheme.errorContainer)
                    }
                    if (!a.isOut(now)) {
                        AnnouncementTag(
                            tr("排程中・${formatScheduleTime(Inbox.timeOf(a.shownAt, now))} 發布", "Scheduled: ${formatScheduleTime(Inbox.timeOf(a.shownAt, now))}"),
                            "announce-scheduled-${a.id}", MaterialTheme.colorScheme.primaryContainer,
                        )
                    }
                    a.expireAtMs?.let { end ->
                        if (a.isExpired(now)) {
                            AnnouncementTag(tr("已下架・${formatScheduleTime(end)}", "Taken down ${formatScheduleTime(end)}"), "announce-expired-${a.id}", MaterialTheme.colorScheme.errorContainer)
                        } else {
                            AnnouncementTag(tr("張貼到 ${formatScheduleTime(end)}", "Up until ${formatScheduleTime(end)}"), "announce-until-${a.id}", MaterialTheme.colorScheme.tertiaryContainer)
                        }
                    }
                    if (a.updatedAt != null) {
                        AnnouncementTag(
                            tr("已編輯・${formatScheduleTime(Inbox.timeOf(a.updatedAt, now))}", "Edited ${formatScheduleTime(Inbox.timeOf(a.updatedAt, now))}"),
                            "announce-edited-${a.id}", MaterialTheme.colorScheme.secondaryContainer,
                        )
                    }
                }
                AnnouncementText(a)
                if (a.isOut(now)) {
                    vm.announcementStats?.get(a.id)?.let {
                        Text(
                            announcementStatsText(it),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.testTag("announce-stats-${a.id}"),
                        )
                    }
                }
                androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    TextButton(
                        onClick = { editing = a.id },
                        enabled = !vm.cloudBusy,
                        modifier = Modifier.heightIn(min = TouchTarget).testTag("announce-edit-${a.id}"),
                    ) { Text(tr("編輯", "Edit")) }
                    if (a.retracted) {
                        TextButton(
                            onClick = { vm.retractAnnouncement(a.id, retract = false) },
                            enabled = !vm.cloudBusy,
                            modifier = Modifier.heightIn(min = TouchTarget).testTag("announce-restore-${a.id}"),
                        ) { Text(tr("恢復", "Restore")) }
                    } else {
                        TextButton(
                            onClick = { ask = "retract" to a },
                            enabled = !vm.cloudBusy,
                            modifier = Modifier.heightIn(min = TouchTarget).testTag("announce-retract-${a.id}"),
                        ) { Text(tr("收回", "Retract")) }
                    }
                    TextButton(
                        onClick = { ask = "delete" to a },
                        enabled = !vm.cloudBusy,
                        modifier = Modifier.heightIn(min = TouchTarget).testTag("announce-delete-${a.id}"),
                    ) { Text(tr("刪除", "Delete"), color = MaterialTheme.colorScheme.error) }
                }
            }
        }
    }
    ask?.let { (what, a) ->
        val retract = what == "retract"
        AlertDialog(
            onDismissRequest = { ask = null },
            title = { Text(if (retract) tr("收回「${a.title}」？", "Retract “${a.title}”?") else tr("刪除「${a.title}」？", "Delete “${a.title}”?")) },
            text = {
                Text(
                    if (retract) tr("玩家下次打開 App 時，信箱裡的這則公告會被移除，也不會再跳出。之後可以按「恢復」放回去。", "Players lose it from their mailbox next time they open the app, and it won’t pop up. You can restore it later.")
                    else tr("刪除後無法復原，確認紀錄也會一起刪除。只想讓玩家看不到的話，請用「收回」。", "This can’t be undone and its confirmations go too. To only hide it from players, retract it."),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (retract) vm.retractAnnouncement(a.id, retract = true) else vm.deleteAnnouncement(a.id)
                        ask = null
                    },
                    modifier = Modifier.testTag("announce-confirm-ok"),
                ) { Text(if (retract) tr("收回", "Retract") else tr("刪除", "Delete"), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { ask = null }) { Text(tr("取消", "Cancel")) } },
        )
    }
}

/** Editing one announcement in its row: title, text (with a preview) and, still scheduled, the time. */
@Composable
private fun AnnouncementEditor(vm: GameViewModel, a: Announcement, onClose: () -> Unit) {
    var title by rememberSaveable(a.id) { mutableStateOf(a.title) }
    var body by rememberSaveable(a.id) { mutableStateOf(a.body) }
    val scheduled = !a.isOut(System.currentTimeMillis())
    var publishAt by rememberSaveable(a.id) { mutableStateOf(if (scheduled) Inbox.timeOf(a.shownAt, 0L) else null) }
    var expireAt by rememberSaveable(a.id) { mutableStateOf(a.expireAtMs) }
    Column(Modifier.fillMaxWidth().testTag("announce-editor-${a.id}"), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        Text(tr("編輯公告", "Edit announcement"), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
        OutlinedTextField(
            value = title,
            onValueChange = { if (it.length <= AnnouncementRules.TITLE_MAX + 5) title = it },
            label = { Text(tr("標題", "Title")) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("announce-edit-title"),
        )
        OutlinedTextField(
            value = body,
            onValueChange = { if (it.length <= AnnouncementRules.BODY_MAX + 20) body = it },
            label = { Text(tr("內容（Markdown）", "Text (Markdown)")) },
            minLines = 3,
            maxLines = 12,
            modifier = Modifier.fillMaxWidth().testTag("announce-edit-body"),
        )
        if (body.isNotBlank()) {
            Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainerHigh, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    if (title.isNotBlank()) Text(title, style = MaterialTheme.typography.titleMedium)
                    MarkdownText(body, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
        if (scheduled) {
            ScheduleChooser(publishAt) { publishAt = it }
        } else {
            HelpText(tr("已發布的公告改完後，玩家下次打開 App 時信箱裡會換成新內容，不會再跳出一次。", "Players see the new text in their mailbox next time they open the app; it doesn’t pop up again."))
        }
        ExpiryChooser(expireAt, if (scheduled) publishAt else null) { expireAt = it }
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            OutlinedButton(
                onClick = onClose,
                modifier = Modifier.weight(1f).heightIn(min = TouchTarget).testTag("announce-edit-cancel"),
            ) { Text(tr("取消編輯", "Cancel")) }
            Button(
                onClick = { vm.editAnnouncement(a, title, body, publishAt, expireAt) { onClose() } },
                enabled = !vm.cloudBusy,
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier.weight(1f).heightIn(min = TouchTarget).testTag("announce-edit-save"),
            ) { Text(tr("儲存修改", "Save")) }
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
private fun ScheduleChooser(publishAt: Long?, onChange: (Long?) -> Unit) = TimeChooser(
    title = tr("發布時間", "When"),
    offLabel = tr("立即發布", "Now"),
    onLabel = tr("指定時間", "Schedule"),
    help = tr("時間到了，玩家下次打開 App 時就會跳出這則公告。", "Players get it the next time they open the app after this time."),
    tags = TimeTags("announce-now", "announce-schedule", "announce-date", "announce-time"),
    value = publishAt,
    firstOn = { java.time.ZonedDateTime.now(it).plusHours(1).withMinute(0).withSecond(0).withNano(0) },
    onChange = onChange,
)

/**
 * 下架時間 (0.83.5): 不下架, or a time after which players no longer get it and it leaves their
 * 信箱. Starts a week after it goes out ([publishAt], null = now).
 */
@Composable
private fun ExpiryChooser(expireAt: Long?, publishAt: Long?, onChange: (Long?) -> Unit) = TimeChooser(
    title = tr("下架時間", "Take down"),
    offLabel = tr("不下架", "Keep it up"),
    onLabel = tr("指定時間", "At a time"),
    help = tr("時間到了就不會再跳出，也會從玩家的信箱移除。", "From then on it won’t pop up and leaves players’ mailboxes."),
    tags = TimeTags("announce-expire-none", "announce-expire-at", "announce-expire-date", "announce-expire-time"),
    value = expireAt,
    firstOn = { zone ->
        val from = publishAt?.let { java.time.Instant.ofEpochMilli(it).atZone(zone) } ?: java.time.ZonedDateTime.now(zone)
        from.plusDays(7).withMinute(0).withSecond(0).withNano(0)
    },
    onChange = onChange,
)

private data class TimeTags(val off: String, val on: String, val date: String, val time: String)

/** Off, or a time picked with a date picker and then a 24-hour time picker. */
@Composable
private fun TimeChooser(
    title: String,
    offLabel: String,
    onLabel: String,
    help: String,
    tags: TimeTags,
    value: Long?,
    firstOn: (java.time.ZoneId) -> java.time.ZonedDateTime,
    onChange: (Long?) -> Unit,
) {
    var pickDate by remember { mutableStateOf(false) }
    var pickTime by remember { mutableStateOf(false) }
    val zone = java.time.ZoneId.systemDefault()
    Text(title, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        androidx.compose.material3.FilterChip(
            selected = value == null,
            onClick = { onChange(null) },
            label = { Text(offLabel) },
            modifier = Modifier.heightIn(min = TouchTarget).testTag(tags.off),
        )
        androidx.compose.material3.FilterChip(
            selected = value != null,
            onClick = { if (value == null) onChange(firstOn(zone).toInstant().toEpochMilli()) },
            label = { Text(onLabel) },
            modifier = Modifier.heightIn(min = TouchTarget).testTag(tags.on),
        )
    }
    if (value != null) {
        val at = java.time.Instant.ofEpochMilli(value).atZone(zone)
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            OutlinedButton(onClick = { pickDate = true }, modifier = Modifier.weight(1f).heightIn(min = TouchTarget).testTag(tags.date)) {
                Text("%d/%d/%d".format(at.year, at.monthValue, at.dayOfMonth))
            }
            OutlinedButton(onClick = { pickTime = true }, modifier = Modifier.weight(1f).heightIn(min = TouchTarget).testTag(tags.time)) {
                Text("%02d:%02d".format(at.hour, at.minute))
            }
        }
        HelpText(help)
    }
    if (pickDate && value != null) {
        val at = java.time.Instant.ofEpochMilli(value).atZone(zone)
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
    if (pickTime && value != null) {
        val at = java.time.Instant.ofEpochMilli(value).atZone(zone)
        val state = androidx.compose.material3.rememberTimePickerState(initialHour = at.hour, initialMinute = at.minute, is24Hour = true)
        AlertDialog(
            onDismissRequest = { pickTime = false },
            title = { Text(title) },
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
