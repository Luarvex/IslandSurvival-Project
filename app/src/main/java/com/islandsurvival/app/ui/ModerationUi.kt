package com.islandsurvival.app.ui

import com.islandsurvival.app.domain.tr
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import com.islandsurvival.app.domain.BlockedPlayer
import com.islandsurvival.app.domain.ReportReason
import com.islandsurvival.app.domain.ReportedPlayer

/**
 * 檢舉／封鎖 one player (from the leaderboard or the friend list). Play's user-generated content
 * policy: players must be able to report names they find offensive and block the player.
 */
@Composable
fun PlayerActionsDialog(vm: GameViewModel, username: String, name: String, onDismiss: () -> Unit) {
    var reason by remember { mutableStateOf<ReportReason?>(null) }
    AlertDialog(
        modifier = Modifier.buttonSounds().testTag("player-actions"),
        onDismissRequest = onDismiss,
        title = { Text(name) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                HelpText("@$username")
                Text(tr("檢舉原因", "Reason"), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                Column(Modifier.selectableGroup()) {
                    ReportReason.entries.forEach { r ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .heightIn(min = TouchTarget)
                                .selectable(selected = reason == r, onClick = { reason = r }, role = Role.RadioButton)
                                .testTag("report-reason-${r.wire}"),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(selected = reason == r, onClick = null)
                            Text(r.label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(start = Spacing.sm))
                        }
                    }
                }
                HelpText(tr("管理員會檢查並移除不當的名稱。", "Admins review reports and remove names that break the rules."))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                OutlinedButton(
                    onClick = {
                        vm.blockPlayer(username, name)
                        onDismiss()
                    },
                    modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget).testTag("player-block"),
                ) { Text(tr("封鎖", "Block"), color = MaterialTheme.colorScheme.error) }
                HelpText(tr("封鎖後會解除好友，對方不能再加你好友，也不會出現在你的排行榜。可以在「好友」頁解除封鎖。", "Blocking removes them as a friend: they can’t add you again and won’t appear on your leaderboard. Unblock them on the Friends page."))
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    reason?.let { vm.reportPlayer(username, it) }
                    onDismiss()
                },
                enabled = reason != null,
                modifier = Modifier.heightIn(min = TouchTarget).testTag("player-report"),
            ) { Text(tr("檢舉", "Report")) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = TouchTarget)) { Text(tr("取消", "Cancel")) }
        },
    )
}

/** 好友 → the players this account blocked, each with 解除封鎖 (hidden when there are none). */
@Composable
fun BlockedCard(vm: GameViewModel) {
    val list = vm.blocked
    if (list.isEmpty()) return
    var open by remember { mutableStateOf(false) }
    AppCard(Modifier.testTag("blocked-list")) {
        SectionTitle(tr("封鎖名單（${list.size}）", "Blocked (${list.size})")) {
            TextButton(onClick = { open = !open }, modifier = Modifier.testTag("blocked-toggle")) { Text(if (open) tr("收起", "Hide") else tr("查看", "View")) }
        }
        if (open) {
            list.forEachIndexed { i, p: BlockedPlayer ->
                if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                ListRow(
                    title = p.name,
                    supporting = "@${p.username}",
                    glyph = Glyph.LOCK,
                    trailing = {
                        TextButton(onClick = { vm.unblockPlayer(p) }, modifier = Modifier.testTag("unblock-${p.username}")) { Text(tr("解除封鎖", "Unblock")) }
                    },
                )
            }
        }
    }
}

/** Admin: reported players, with 清除暱稱／清除島名／略過. */
@Composable
fun ReportsCard(vm: GameViewModel) {
    val reports = vm.reports
    AppCard(Modifier.testTag("admin-reports")) {
        SectionTitle(tr("玩家檢舉", "Player reports")) {
            TextButton(onClick = vm::loadReports, modifier = Modifier.testTag("reports-load")) { Text(if (reports == null) tr("載入", "Load") else tr("重新整理", "Refresh")) }
        }
        HelpText(tr("清除後，那個名字對該玩家永久不能再用；別人會改看到玩家 ID。", "A cleared name can never be used again by that player; others see their player ID instead."))
        when {
            reports == null -> Unit
            reports.isEmpty() -> HelpText(tr("目前沒有待處理的檢舉", "No open reports"))
            else -> reports.forEachIndexed { i, p: ReportedPlayer ->
                if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Column(Modifier.testTag("report-${p.username}"), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    Text(p.name, style = MaterialTheme.typography.titleMedium)
                    HelpText(
                        listOfNotNull("@${p.username}", p.islandName?.let { tr("「$it」", "“$it”") }, tr("${p.reports} 次檢舉", "${p.reports} reports")).joinToString(tr("・", " · ")),
                    )
                    HelpText(p.reasons.joinToString(tr("、", ", ")) { it.label })
                    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                        FilledTonalButton(onClick = { vm.resolveReport(p, clearName = true, clearIsland = false) }, modifier = Modifier.weight(1f)) {
                            Text(tr("清除暱稱", "Clear nickname"), maxLines = 1)
                        }
                        FilledTonalButton(onClick = { vm.resolveReport(p, clearName = false, clearIsland = true) }, modifier = Modifier.weight(1f)) {
                            Text(tr("清除島名", "Clear island name"), maxLines = 1)
                        }
                        TextButton(onClick = { vm.resolveReport(p, clearName = false, clearIsland = false) }) { Text(tr("略過", "Skip")) }
                    }
                }
            }
        }
    }
}
