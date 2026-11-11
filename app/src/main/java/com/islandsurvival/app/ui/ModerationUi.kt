package com.islandsurvival.app.ui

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
                Text("檢舉原因", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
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
                HelpText("管理員會檢查並移除不當的名稱。")
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                OutlinedButton(
                    onClick = {
                        vm.blockPlayer(username, name)
                        onDismiss()
                    },
                    modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget).testTag("player-block"),
                ) { Text("封鎖", color = MaterialTheme.colorScheme.error) }
                HelpText("封鎖後會解除好友，對方不能再加你好友，也不會出現在你的排行榜。可以在「好友」頁解除封鎖。")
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
            ) { Text("檢舉") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = TouchTarget)) { Text("取消") }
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
        SectionTitle("封鎖名單（${list.size}）") {
            TextButton(onClick = { open = !open }, modifier = Modifier.testTag("blocked-toggle")) { Text(if (open) "收起" else "查看") }
        }
        if (open) {
            list.forEachIndexed { i, p: BlockedPlayer ->
                if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                ListRow(
                    title = p.name,
                    supporting = "@${p.username}",
                    glyph = Glyph.LOCK,
                    trailing = {
                        TextButton(onClick = { vm.unblockPlayer(p) }, modifier = Modifier.testTag("unblock-${p.username}")) { Text("解除封鎖") }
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
        SectionTitle("玩家檢舉") {
            TextButton(onClick = vm::loadReports, modifier = Modifier.testTag("reports-load")) { Text(if (reports == null) "載入" else "重新整理") }
        }
        HelpText("清除後，那個名字對該玩家永久不能再用；別人會改看到玩家 ID。")
        when {
            reports == null -> Unit
            reports.isEmpty() -> HelpText("目前沒有待處理的檢舉")
            else -> reports.forEachIndexed { i, p: ReportedPlayer ->
                if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Column(Modifier.testTag("report-${p.username}"), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    Text(p.name, style = MaterialTheme.typography.titleMedium)
                    HelpText(
                        listOfNotNull("@${p.username}", p.islandName?.let { "「$it」" }, "${p.reports} 次檢舉").joinToString("・"),
                    )
                    HelpText(p.reasons.joinToString("、") { it.label })
                    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                        FilledTonalButton(onClick = { vm.resolveReport(p, clearName = true, clearIsland = false) }, modifier = Modifier.weight(1f)) {
                            Text("清除暱稱", maxLines = 1)
                        }
                        FilledTonalButton(onClick = { vm.resolveReport(p, clearName = false, clearIsland = true) }, modifier = Modifier.weight(1f)) {
                            Text("清除島名", maxLines = 1)
                        }
                        TextButton(onClick = { vm.resolveReport(p, clearName = false, clearIsland = false) }) { Text("略過") }
                    }
                }
            }
        }
    }
}
