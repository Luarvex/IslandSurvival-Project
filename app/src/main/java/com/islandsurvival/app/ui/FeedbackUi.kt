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
import com.islandsurvival.app.domain.FeedbackReplies
import com.islandsurvival.app.domain.FeedbackReply
import com.islandsurvival.app.domain.FeedbackMessageKind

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
            HelpText(
                tr(
                    "我們會回覆到 我的 → 信箱。對遊戲很有幫助的回報或建議，還可能收到謝禮！",
                    "We reply in Me → Mailbox. Reports and ideas that really help may also get a thank-you gift!",
                ),
                modifier = Modifier.testTag("feedback-thanks-hint"),
            )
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
        // What we've sent about it: replies (each can be taken back) and the thank-you gift.
        val replies = vm.adminReplies?.get(f.id).orEmpty()
        replies.forEach { r -> SentReply(vm, r) }
        var replying by rememberSaveable(f.id) { mutableStateOf(false) }
        var reply by rememberSaveable(f.id) { mutableStateOf("") }
        var askDelete by remember { mutableStateOf(false) }
        var askThanks by remember { mutableStateOf(false) }
        if (replying) {
            OutlinedTextField(
                value = reply,
                onValueChange = { if (it.length <= FeedbackReplies.MAX + 20) reply = it },
                label = { Text(tr("回覆內容（會送到玩家的信箱）", "Reply (goes to the player’s mailbox)")) },
                minLines = 2,
                maxLines = 8,
                modifier = Modifier.fillMaxWidth().testTag("feedback-reply-field"),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(onClick = { replying = false }, modifier = Modifier.weight(1f).heightIn(min = TouchTarget)) { Text(tr("取消", "Cancel")) }
                Button(
                    onClick = { vm.replyFeedback(f, reply) { reply = ""; replying = false } },
                    enabled = !vm.cloudBusy && reply.isNotBlank(),
                    modifier = Modifier.weight(1f).heightIn(min = TouchTarget).testTag("feedback-reply-send"),
                ) { Text(tr("送出回覆", "Send reply")) }
            }
        }
        androidx.compose.foundation.layout.FlowRow(
            horizontalArrangement = Arrangement.spacedBy(Spacing.xs, Alignment.End),
            verticalArrangement = Arrangement.spacedBy(Spacing.xs),
            modifier = Modifier.fillMaxWidth(),
        ) {
            TextButton(onClick = { askDelete = true }, modifier = Modifier.heightIn(min = TouchTarget).testTag("feedback-delete")) {
                Text(tr("撤回", "Remove"), color = MaterialTheme.colorScheme.error)
            }
            if (!replying) {
                TextButton(onClick = { replying = true }, modifier = Modifier.heightIn(min = TouchTarget).testTag("feedback-reply")) { Text(tr("回覆", "Reply")) }
            }
            // 送謝禮 is its own choice (once per feedback), apart from 已處理.
            if (vm.adminReplies != null && !vm.feedbackRewarded(f)) {
                TextButton(onClick = { askThanks = true }, enabled = !vm.cloudBusy, modifier = Modifier.heightIn(min = TouchTarget).testTag("feedback-thanks")) {
                    Text(tr("送謝禮", "Send thanks"))
                }
            }
            if (f.done) {
                TextButton(onClick = { vm.setFeedbackDone(f, false) }, modifier = Modifier.heightIn(min = TouchTarget).testTag("feedback-reopen")) { Text(tr("改回未處理", "Mark as open")) }
            } else {
                FilledTonalButton(onClick = { vm.setFeedbackDone(f, true) }, modifier = Modifier.heightIn(min = TouchTarget).testTag("feedback-done")) {
                    Text(tr("標記已處理", "Mark handled"))
                }
            }
        }
        if (askThanks) {
            AlertDialog(
                onDismissRequest = { askThanks = false },
                title = { Text(tr("送謝禮給這位玩家？", "Send this player a thank-you?")) },
                text = {
                    Text(
                        tr(
                            "送 ${FeedbackReplies.THANKS_COINS} 金幣＋${FeedbackReplies.THANKS_DIAMONDS} 鑽石，玩家下次打開 App 時入帳。每則只能送一次。信箱不會自動寄感謝信，要說明的話請另外回覆。",
                            "${FeedbackReplies.THANKS_COINS} coins + ${FeedbackReplies.THANKS_DIAMONDS} diamonds, paid the next time they open the app. Once per item. No thank-you letter is sent; reply if you want to explain.",
                        ),
                    )
                },
                confirmButton = {
                    TextButton(onClick = { askThanks = false; vm.sendFeedbackThanks(f) }, modifier = Modifier.testTag("feedback-thanks-ok")) { Text(tr("送出", "Send")) }
                },
                dismissButton = { TextButton(onClick = { askThanks = false }, modifier = Modifier.testTag("feedback-thanks-cancel")) { Text(tr("取消", "Cancel")) } },
            )
        }
        if (askDelete) {
            AlertDialog(
                onDismissRequest = { askDelete = false },
                title = { Text(tr("撤回這則${f.kind.label}？", "Remove this ${f.kind.label}?")) },
                text = { Text(tr("會從列表刪除，無法復原。已經送出的回覆和謝禮不受影響（要收回回覆，請在回覆旁按「撤回回覆」）。", "It’s deleted for good. Replies and gifts already sent stay (take a reply back with “Take back” next to it).")) },
                confirmButton = {
                    TextButton(onClick = { askDelete = false; vm.deleteFeedback(f) }, modifier = Modifier.testTag("feedback-delete-ok")) {
                        Text(tr("撤回", "Remove"), color = MaterialTheme.colorScheme.error)
                    }
                },
                dismissButton = { TextButton(onClick = { askDelete = false }, modifier = Modifier.testTag("feedback-delete-cancel")) { Text(tr("取消", "Cancel")) } },
            )
        }
    }
}

/** A reply or thank-you already sent, under the feedback card. */
@Composable
private fun SentReply(vm: GameViewModel, r: FeedbackReply) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = if (r.kind == FeedbackMessageKind.THANKS) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.secondaryContainer,
        modifier = Modifier.fillMaxWidth().testTag("feedback-sent-${r.id}"),
    ) {
        Column(Modifier.padding(Spacing.sm), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                when {
                    r.kind == FeedbackMessageKind.THANKS ->
                        tr("已送謝禮：", "Thank-you sent: ") + FeedbackReplies.rewardText(r.coins, r.diamonds) +
                            if (r.claimed) tr("（玩家已領取）", " (collected)") else tr("（玩家還沒打開 App 領取）", " (not collected yet)")
                    r.retracted -> tr("你的回覆（已撤回）", "Your reply (taken back)")
                    else -> tr("你的回覆", "Your reply")
                } + "・" + FeedbackRules.time(r.createdAt),
                style = MaterialTheme.typography.labelMedium,
            )
            if (r.kind == FeedbackMessageKind.REPLY) {
                Text(
                    r.body,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (r.retracted) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                    textDecoration = if (r.retracted) androidx.compose.ui.text.style.TextDecoration.LineThrough else null,
                )
                if (!r.retracted) {
                    TextButton(
                        onClick = { vm.retractFeedbackReply(r) },
                        enabled = !vm.cloudBusy,
                        modifier = Modifier.align(Alignment.End).heightIn(min = TouchTarget).testTag("feedback-retract-${r.id}"),
                    ) { Text(tr("撤回回覆", "Take back"), color = MaterialTheme.colorScheme.error) }
                }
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
