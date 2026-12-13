package com.islandsurvival.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.islandsurvival.app.domain.Survey
import com.islandsurvival.app.domain.SurveyAnswer
import com.islandsurvival.app.domain.SurveyKind
import com.islandsurvival.app.domain.SurveyQuestion
import com.islandsurvival.app.domain.SurveyRules
import com.islandsurvival.app.domain.tr

/** The 今日 card for a questionnaire this player was drawn for. */
@Composable
fun SurveyCard(vm: GameViewModel, s: Survey) {
    AppCard(Modifier.testTag("survey-card-${s.id}"), color = MaterialTheme.colorScheme.tertiaryContainer) {
        SectionTitle(tr("你被抽中填問卷！", "You've been picked for a survey!"))
        Text(s.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        HelpText(
            tr("${s.questions.size} 題・填到 ${formatDate(s.endsMs)}", "${s.questions.size} questions · open until ${formatDate(s.endsMs)}") +
                (s.reward?.let { tr("・謝禮：", " · Gift: ") + it.lines().joinToString(tr("、", ", ")) } ?: ""),
            color = MaterialTheme.colorScheme.onTertiaryContainer,
        )
        Button(onClick = { vm.openSurvey(s) }, modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget).testTag("survey-open-${s.id}")) {
            Text(tr("開始填寫", "Start"))
        }
    }
}

/** The questionnaire, full screen: every question in one list, then 送出. */
@Composable
fun SurveyDialog(vm: GameViewModel, s: Survey) {
    val answers = remember(s.id) { mutableStateMapOf<Int, SurveyAnswer>() }
    Dialog(onDismissRequest = vm::closeSurvey, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize().testTag("survey-dialog"), color = MaterialTheme.colorScheme.surface) {
            Column(Modifier.fillMaxSize()) {
                Row(Modifier.fillMaxWidth().padding(horizontal = Spacing.md, vertical = Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                    Text(s.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    TextButton(onClick = vm::closeSurvey, enabled = !vm.surveySending) { Text(tr("稍後再填", "Later")) }
                }
                LazyColumn(
                    Modifier.weight(1f).fillMaxWidth(),
                    contentPadding = PaddingValues(Spacing.lg),
                    verticalArrangement = Arrangement.spacedBy(Spacing.md),
                ) {
                    if (s.intro.isNotBlank()) item(key = "intro") { HelpText(s.intro) }
                    itemsIndexed(s.questions, key = { i, _ -> "q$i" }) { i, q ->
                        QuestionCard(i, q, answers[i]) { a -> answers[i] = a }
                    }
                    item(key = "send") {
                        val missing = SurveyRules.missing(s, answers)
                        Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                            s.reward?.let { HelpText(tr("送出後，謝禮（", "After you send it, your gift (") + it.lines().joinToString(tr("、", ", ")) + tr("）會寄到信箱。", ") arrives in your inbox.")) }
                            Button(
                                onClick = { vm.submitSurvey(s, answers.toMap()) },
                                enabled = !vm.surveySending,
                                modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget).testTag("survey-send"),
                            ) {
                                Text(if (vm.surveySending) tr("送出中…", "Sending…") else tr("送出", "Send"))
                            }
                            if (missing.isNotEmpty()) HelpText(tr("還有 ${missing.size} 題必填沒有回答", "${missing.size} required question(s) left"))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuestionCard(i: Int, q: SurveyQuestion, a: SurveyAnswer?, set: (SurveyAnswer) -> Unit) {
    AppCard(Modifier.testTag("survey-q-$i")) {
        Text(
            "${i + 1}. ${q.text}" + if (q.required) " *" else "",
            style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold,
        )
        when (q.kind) {
            SurveyKind.STARS -> {
                val n = (a as? SurveyAnswer.Stars)?.n ?: 0
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    (1..5).forEach { k ->
                        Text(
                            if (k <= n) "★" else "☆",
                            fontSize = 34.sp,
                            color = if (k <= n) Color(0xFFFFB300) else MaterialTheme.colorScheme.outline,
                            modifier = Modifier
                                .heightIn(min = TouchTarget)
                                .clickable { set(SurveyAnswer.Stars(k)) }
                                .semantics { contentDescription = tr("$k 星", "$k stars") }
                                .testTag("survey-q-$i-star-$k"),
                        )
                    }
                }
            }
            SurveyKind.SINGLE -> q.options.forEachIndexed { k, o ->
                val on = (a as? SurveyAnswer.One)?.index == k
                Row(
                    Modifier.fillMaxWidth().heightIn(min = TouchTarget)
                        .selectable(on, role = Role.RadioButton) { set(SurveyAnswer.One(k)) }
                        .testTag("survey-q-$i-opt-$k"),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(selected = on, onClick = null)
                    Spacer(Modifier.width(Spacing.sm))
                    Text(o)
                }
            }
            SurveyKind.MULTI -> {
                val picked = (a as? SurveyAnswer.Many)?.indexes ?: emptySet()
                q.options.forEachIndexed { k, o ->
                    val on = k in picked
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = TouchTarget)
                            .toggleable(on, role = Role.Checkbox) { set(SurveyAnswer.Many(if (it) picked + k else picked - k)) }
                            .testTag("survey-q-$i-opt-$k"),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(checked = on, onCheckedChange = null)
                        Spacer(Modifier.width(Spacing.sm))
                        Text(o)
                    }
                }
            }
            SurveyKind.TEXT -> {
                val text = (a as? SurveyAnswer.Words)?.text.orEmpty()
                OutlinedTextField(
                    value = text,
                    onValueChange = { set(SurveyAnswer.Words(it.take(SurveyRules.TEXT_MAX))) },
                    modifier = Modifier.fillMaxWidth().testTag("survey-q-$i-text"),
                    minLines = 3,
                    supportingText = { Text("${text.length} / ${SurveyRules.TEXT_MAX}") },
                )
            }
        }
    }
}
