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
        SectionTitle(tr("最近 ${list.size} 則", "Latest ${list.size}")) {
            if (Inbox.unread(list) > 0) {
                TextButton(onClick = vm::readAllInbox, modifier = Modifier.heightIn(min = TouchTarget).testTag("inbox-read-all")) { Text(tr("全部已讀", "Mark all read")) }
            }
        }
        if (list.isEmpty()) HelpText(tr("信箱是空的。公告和提醒會放在這裡，最多保留 ${Inbox.MAX} 則。", "The mailbox is empty. Announcements and reminders land here; the newest ${Inbox.MAX} are kept."))
        list.forEachIndexed { i, m ->
            if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            InboxRow(m, onOpen = { vm.readInbox(m.id) })
        }
    }
}

private val INBOX_TIME = java.time.format.DateTimeFormatter.ofPattern("M/d HH:mm")

@Composable
private fun InboxRow(m: InboxMessage, onOpen: () -> Unit) {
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
        Button(
            onClick = { vm.postAnnouncement(title, body) { title = ""; body = "" } },
            enabled = !vm.cloudBusy,
            shapes = ButtonDefaults.shapes(),
            modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget).testTag("announce-post"),
        ) { Text(tr("發布", "Post")) }
    }
    if (vm.announcements.isNotEmpty()) {
        AppCard {
            SectionTitle(tr("已發布的公告", "Posted announcements"))
            vm.announcements.forEachIndexed { i, a ->
                if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(verticalAlignment = Alignment.Top) {
                    Column(Modifier.weight(1f)) { AnnouncementText(a) }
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
