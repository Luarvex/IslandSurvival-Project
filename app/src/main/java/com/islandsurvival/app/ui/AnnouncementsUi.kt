package com.islandsurvival.app.ui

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
import com.islandsurvival.app.domain.Announcement
import com.islandsurvival.app.domain.AnnouncementRules

/** 今日: the latest announcements from the admins (hidden when there are none). */
@Composable
fun AnnouncementsCard(vm: GameViewModel) {
    val list = vm.announcements
    if (list.isEmpty()) return
    var all by remember { mutableStateOf(false) }
    AppCard(Modifier.testTag("announcements"), color = MaterialTheme.colorScheme.secondaryContainer) {
        SectionTitle("公告") { GlyphIcon(Glyph.BELL, contentDescription = null, size = IconSize.md) }
        val shown = if (all) list else list.take(2)
        shown.forEachIndexed { i, a ->
            if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            AnnouncementText(a)
        }
        if (list.size > 2) {
            TextButton(onClick = { all = !all }, modifier = Modifier.heightIn(min = TouchTarget)) {
                Text(if (all) "收起" else "看全部 ${list.size} 則")
            }
        }
    }
}

@Composable
private fun AnnouncementText(a: Announcement) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(a.title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
            Text(a.date, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(a.body, style = MaterialTheme.typography.bodyMedium)
    }
}

/** Settings → 管理員 (admins only): post and remove announcements. */
@Composable
fun AdminCard(vm: GameViewModel) {
    var title by rememberSaveable { mutableStateOf("") }
    var body by rememberSaveable { mutableStateOf("") }
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
    AppCard(Modifier.testTag("admin-settings")) {
        SectionTitle("發布公告")
        HelpText("所有玩家都會在「今日」頁看到。")
        OutlinedTextField(
            value = title,
            onValueChange = { if (it.length <= AnnouncementRules.TITLE_MAX + 5) title = it },
            label = { Text("標題（最多 ${AnnouncementRules.TITLE_MAX} 字）") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("announce-title"),
        )
        OutlinedTextField(
            value = body,
            onValueChange = { if (it.length <= AnnouncementRules.BODY_MAX + 20) body = it },
            label = { Text("內容") },
            minLines = 3,
            modifier = Modifier.fillMaxWidth().testTag("announce-body"),
        )
        Button(
            onClick = { vm.postAnnouncement(title, body) { title = ""; body = "" } },
            enabled = !vm.cloudBusy,
            shapes = ButtonDefaults.shapes(),
            modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget).testTag("announce-post"),
        ) { Text("發布") }
        HelpText("身份為 Admin：金幣、鑽石、開拓旗和道具會自動補滿，每個月都有豪華通行證。")
    }
    if (vm.announcements.isNotEmpty()) {
        AppCard {
            SectionTitle("已發布的公告")
            vm.announcements.forEachIndexed { i, a ->
                if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(verticalAlignment = Alignment.Top) {
                    Column(Modifier.weight(1f)) { AnnouncementText(a) }
                    Spacer(Modifier.width(Spacing.sm))
                    TextButton(
                        onClick = { vm.deleteAnnouncement(a.id) },
                        enabled = !vm.cloudBusy,
                        modifier = Modifier.heightIn(min = TouchTarget).testTag("announce-delete-${a.id}"),
                    ) { Text("刪除", color = MaterialTheme.colorScheme.error) }
                }
            }
        }
    }
    }
}
