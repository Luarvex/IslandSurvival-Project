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
