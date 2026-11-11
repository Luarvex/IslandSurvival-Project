package com.islandsurvival.app.ui

import com.islandsurvival.app.domain.tr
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.islandsurvival.app.domain.AdminFeedbackTab
import com.islandsurvival.app.domain.CrashGroup
import com.islandsurvival.app.domain.FeedbackItem
import com.islandsurvival.app.domain.FeedbackKind
import com.islandsurvival.app.domain.FeedbackRules

/**
 * 設定 → 關於 → 問題回報／建議回饋: written on its own page (room for the keyboard) and sent to
 * the server, where admins read it in the app. When the server can't take it, another app (mail,
 * LINE, …) can send it instead.
 */
@Composable
fun FeedbackScreen(vm: GameViewModel, kind: FeedbackKind) {
    val context = LocalContext.current
    var body by rememberSaveable(kind) { mutableStateOf("") }
    val hasCrash = remember(kind) { kind == FeedbackKind.BUG && vm.lastCrash() != null }
    var attachCrash by rememberSaveable { mutableStateOf(true) }
    var failed by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().testTag("feedback-page")) {
        ScreenHeader(kind.label, onBack = { vm.back() })
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = Spacing.lg),
            verticalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            OutlinedTextField(
                value = body,
                onValueChange = { body = it.take(FeedbackRules.MAX) },
                label = { Text(kind.hint) },
                minLines = 6,
                supportingText = { Text(tr("${body.length}／${FeedbackRules.MAX}", "${body.length}/${FeedbackRules.MAX}")) },
                modifier = Modifier.fillMaxWidth().testTag("feedback-body"),
            )
            if (hasCrash) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = attachCrash, onCheckedChange = { attachCrash = it }, modifier = Modifier.testTag("feedback-attach-crash"))
                    Text(tr("附上最近一次閃退紀錄", "Attach the latest crash log"), style = MaterialTheme.typography.bodyMedium)
                }
            }
            HelpText(tr("會附上 App 版本和手機型號", "Your app version and phone model are attached") + if (vm.cloudSignedIn) tr("，以及你的玩家 ID，方便我們回覆。", ", and your player ID so we can reply.") else tr("。", "."))
            Button(
                onClick = { vm.sendFeedback(kind, body, attachCrash) { ok -> if (ok) vm.back() else failed = true } },
                enabled = body.isNotBlank() && !vm.feedbackSending,
                modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget).testTag("feedback-send"),
            ) { Text(if (vm.feedbackSending) tr("傳送中…", "Sending…") else tr("送出", "Send")) }
            if (failed) {
                OutlinedButton(
                    onClick = {
                        runCatching { com.islandsurvival.app.platform.CrashLog.share(context, body, kind.label, withCrash = hasCrash && attachCrash) }
                    },
                    modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget).testTag("feedback-share"),
                ) { Text(tr("改用其他 App 傳送", "Send with another app")) }
            }
        }
    }
}

/** 設定 → 管理員: the way into 回報與閃退紀錄. */
@Composable
fun AdminFeedbackCard(vm: GameViewModel) {
    AppCard(Modifier.testTag("admin-feedback-card")) {
        SectionTitle(tr("回報與閃退紀錄", "Reports and crash logs"))
        HelpText(tr("玩家送出的問題回報、建議回饋，和自動傳來的閃退紀錄，不用再去 Supabase 翻。", "Problem reports, suggestions and crash logs sent from players, right here instead of in Supabase."))
        FilledTonalButton(
            onClick = vm::openAdminFeedback,
            modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget).testTag("open-admin-feedback"),
        ) { Text(tr("查看", "View")) }
    }
}

/** Admins: 問題回報, 建議回饋 and 閃退紀錄 in three tabs. */
@Composable
fun AdminFeedbackScreen(vm: GameViewModel) {
    Column(Modifier.fillMaxSize().testTag("admin-feedback")) {
        ScreenHeader(tr("回報與閃退紀錄", "Reports and crash logs"), onBack = { vm.back() })
        PrimaryTabRow(selectedTabIndex = vm.adminFeedbackTab.ordinal) {
            AdminFeedbackTab.entries.forEach { t ->
                Tab(
                    selected = vm.adminFeedbackTab == t,
                    onClick = { vm.selectAdminFeedbackTab(t) },
                    text = { Text(t.label, maxLines = 1) },
                    modifier = Modifier.heightIn(min = TouchTarget).testTag("admin-tab-${t.name}"),
                )
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = Spacing.lg, vertical = Spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            if (vm.adminFeedbackTab != AdminFeedbackTab.CRASH) {
                FilterChip(
                    selected = vm.adminShowDone,
                    onClick = vm::toggleAdminShowDone,
                    label = { Text(tr("顯示已處理", "Show handled")) },
                    modifier = Modifier.testTag("admin-show-done"),
                )
                Box(Modifier.weight(1f))
            } else {
                HelpText(tr("最近 90 天，同一種閃退合併", "Last 90 days, same crashes grouped"), modifier = Modifier.weight(1f))
            }
            TextButton(onClick = vm::loadAdminFeedback, modifier = Modifier.testTag("admin-feedback-refresh")) { Text(tr("重新整理", "Refresh")) }
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            val error = vm.adminFeedbackError
            val crashTab = vm.adminFeedbackTab == AdminFeedbackTab.CRASH
            val loading = if (crashTab) vm.adminCrashes == null else vm.adminFeedback == null
            when {
                error != null -> HelpText(error, color = MaterialTheme.colorScheme.error, modifier = Modifier.align(Alignment.Center).padding(Spacing.lg))
                loading -> LoadingIndicator(Modifier.align(Alignment.Center).size(56.dp))
                crashTab -> {
                    val list = vm.adminCrashes.orEmpty()
                    if (list.isEmpty()) {
                        HelpText(tr("最近 90 天沒有閃退紀錄", "No crashes in the last 90 days"), modifier = Modifier.align(Alignment.Center))
                    } else {
                        LazyColumn(
                            Modifier.fillMaxSize().testTag("admin-crash-list"),
                            contentPadding = PaddingValues(Spacing.lg),
                            verticalArrangement = Arrangement.spacedBy(Spacing.md),
                        ) {
                            items(list, key = { it.signature }) { CrashCard(it) }
                        }
                    }
                }
                else -> {
                    val list = vm.adminFeedback.orEmpty()
                    if (list.isEmpty()) {
                        HelpText(if (vm.adminShowDone) tr("還沒有任何${vm.adminFeedbackTab.label}", "No ${vm.adminFeedbackTab.label} yet") else tr("沒有待處理的${vm.adminFeedbackTab.label}", "No open ${vm.adminFeedbackTab.label}"), modifier = Modifier.align(Alignment.Center))
                    } else {
                        LazyColumn(
                            Modifier.fillMaxSize().testTag("admin-feedback-list"),
                            contentPadding = PaddingValues(Spacing.lg),
                            verticalArrangement = Arrangement.spacedBy(Spacing.md),
                        ) {
                            items(list, key = { it.id }) { FeedbackCard(vm, it) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FeedbackCard(vm: GameViewModel, f: FeedbackItem) {
    var showCrash by remember { mutableStateOf(false) }
    AppCard(
        Modifier.testTag("feedback-${f.id}"),
        color = if (f.done) MaterialTheme.colorScheme.surfaceContainerLowest else MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    f.name?.let { n -> n + (f.username?.let { " @$it" } ?: "") } ?: tr("未登入的玩家", "Player not signed in"),
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                HelpText(FeedbackRules.time(f.createdAt))
            }
            if (f.done) Text(tr("已處理", "Handled"), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        }
        SelectionContainer { Text(f.body, style = MaterialTheme.typography.bodyLarge) }
        HelpText("App ${f.appVersion}・Android API ${f.android}・${f.device}")
        if (f.crash != null) {
            TextButton(onClick = { showCrash = !showCrash }, modifier = Modifier.testTag("feedback-crash-toggle")) {
                Text(if (showCrash) tr("收起閃退紀錄", "Hide crash log") else tr("查看附上的閃退紀錄", "View the attached crash log"))
            }
            if (showCrash) CrashText(f.crash)
        }
        Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
            if (f.done) {
                TextButton(onClick = { vm.setFeedbackDone(f, false) }, modifier = Modifier.testTag("feedback-reopen")) { Text(tr("改回未處理", "Mark as open")) }
            } else {
                FilledTonalButton(onClick = { vm.setFeedbackDone(f, true) }, modifier = Modifier.testTag("feedback-done")) { Text(tr("標記已處理", "Mark handled")) }
            }
        }
    }
}

@Composable
private fun CrashCard(c: CrashGroup) {
    var open by remember { mutableStateOf(false) }
    AppCard(Modifier.testTag("crash-${c.signature.hashCode()}")) {
        Text(c.signature, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = if (open) 6 else 3, overflow = TextOverflow.Ellipsis)
        HelpText(tr("${c.reports} 次・${c.installs} 支手機・最近 ${FeedbackRules.time(c.lastAt)}", "${c.reports} times・${c.installs} phones・last ${FeedbackRules.time(c.lastAt)}"))
        if (c.versions.isNotEmpty()) HelpText(tr("版本：", "Versions: ") + c.versions.joinToString(tr("、", ", ")))
        if (c.devices.isNotEmpty()) HelpText(tr("機型：", "Phones: ") + c.devices.joinToString(tr("、", ", ")))
        TextButton(onClick = { open = !open }, modifier = Modifier.testTag("crash-toggle")) { Text(if (open) tr("收起", "Hide") else tr("查看最新一筆完整紀錄", "View the latest full report")) }
        if (open) CrashText(c.sample)
    }
}

@Composable
private fun CrashText(text: String) {
    Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainerHighest, modifier = Modifier.fillMaxWidth()) {
        SelectionContainer {
            Text(
                text,
                fontFamily = FontFamily.Monospace,
                fontSize = 11.sp,
                lineHeight = 14.sp,
                modifier = Modifier.padding(Spacing.sm),
            )
        }
    }
}
