package com.islandsurvival.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ToggleButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.islandsurvival.app.domain.Exp
import com.islandsurvival.app.domain.ExpAsk
import com.islandsurvival.app.domain.ExpQuestion
import com.islandsurvival.app.domain.ExpSurvey
import com.islandsurvival.app.domain.ExpSurveyKind
import com.islandsurvival.app.domain.tr
import org.json.JSONArray
import org.json.JSONObject

/**
 * The questionnaire before or after the study, a part at a time. What was answered so far is kept
 * when the app closes. [preview]: the researchers only look at it, nothing is kept.
 */
@Composable
internal fun ExpSurveyScreen(vm: GameViewModel, kind: ExpSurveyKind, preview: Boolean) {
    var json by rememberSaveable(kind) { mutableStateOf(if (preview) "{}" else vm.exp.draft(kind)) }
    val answers = remember(json) { JSONObject(json) }
    val pages = ExpSurvey.pages(kind).filter { it.shown(answers) }
    var at by rememberSaveable(kind) { mutableIntStateOf(0) }
    val page = pages[at.coerceIn(pages.indices)]
    val last = at >= pages.lastIndex
    fun set(q: ExpQuestion, v: Any) {
        json = JSONObject(json).put(q.id, v).toString()
        if (!preview) vm.exp.saveDraft(kind, json)
    }
    BackHandler(enabled = at > 0 || preview) { if (at > 0 && !page.noBack) at-- else if (preview) vm.expPreview = null }
    key(kind, at) {
        Column(
            Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(Spacing.lg).testTag("exp-survey"),
            verticalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            HelpText(
                (if (kind == ExpSurveyKind.PRE) tr("實驗前問卷", "Before the study") else tr("實驗後問卷", "After the study")) + "・${at + 1} / ${pages.size}" +
                    if (preview) tr("（預覽，不會儲存）", " (preview, nothing is kept)") else "",
            )
            Text(page.title.toString(), style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { heading() })
            if (at == 0) Text(tr("大約 5 分鐘。沒有對錯，也不會影響成績。", "About 5 minutes. There are no right answers, and it doesn’t affect your grades."), style = MaterialTheme.typography.bodyLarge)
            if (at == 0 && kind == ExpSurveyKind.PRE) Text(tr("送出後，你的 ${Exp.STUDY_DAYS} 天實驗就開始了。", "Your ${Exp.STUDY_DAYS} days start when you send it."), style = MaterialTheme.typography.bodyLarge)
            page.intro?.let { Text(it.toString(), style = MaterialTheme.typography.bodyLarge) }
            page.questions.forEach { q -> key(q.id) { Question(q, answers, vm.exp.state.no) { set(q, it) } } }
            val ready = page.questions.all { it.answered(answers) }
            Button(
                onClick = {
                    when {
                        !last -> at++
                        preview -> { vm.expPreview = null; vm.expPreviewEnd = kind == ExpSurveyKind.POST }
                        else -> vm.expAnswer(kind, JSONObject(json))
                    }
                },
                enabled = ready,
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).testTag("exp-survey-next"),
            ) {
                Text(
                    when {
                        !ready -> tr("請先回答這一頁的題目", "Answer the questions on this page first")
                        !last -> tr("下一頁", "Next")
                        kind == ExpSurveyKind.PRE && !preview -> tr("送出，開始實驗", "Send and start the study")
                        else -> tr("送出", "Send")
                    },
                    style = MaterialTheme.typography.titleMedium,
                )
            }
            if (!page.noBack && (at > 0 || preview)) TextButton(
                onClick = { if (at > 0) at-- else vm.expPreview = null },
                modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget).testTag("exp-survey-back"),
            ) { Text(if (at > 0) tr("上一頁", "Back") else tr("關閉預覽", "Close the preview")) }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Question(q: ExpQuestion, a: JSONObject, no: Int, set: (Any) -> Unit) {
    AppCard {
        Text(q.text.toString(), style = MaterialTheme.typography.titleMedium)
        when (q.ask) {
            ExpAsk.SINGLE -> q.optionsFor(no).forEachIndexed { i, o ->
                val on = a.optString(q.id) == o.zh
                Row(
                    Modifier.fillMaxWidth().heightIn(min = TouchTarget).selectable(on, role = Role.RadioButton) { set(o.zh) }.testTag("exp-q-${q.id}-$i"),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md),
                ) { RadioButton(on, onClick = null); Text(o.toString(), style = MaterialTheme.typography.bodyLarge) }
            }
            ExpAsk.MULTI -> q.options.forEachIndexed { i, o ->
                val l = a.optJSONArray(q.id) ?: JSONArray()
                val on = (0 until l.length()).any { l.getString(it) == o.zh }
                Row(
                    Modifier.fillMaxWidth().heightIn(min = TouchTarget).toggleable(on, role = Role.Checkbox) { set(q.toggled(a, o)) }.testTag("exp-q-${q.id}-$i"),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md),
                ) { Checkbox(on, onCheckedChange = null); Text(o.toString(), style = MaterialTheme.typography.bodyLarge) }
            }
            ExpAsk.SCALE -> {
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    (1..5).forEach { n ->
                        ToggleButton(
                            checked = a.optInt(q.id) == n, onCheckedChange = { set(n) }, contentPadding = PaddingValues(0.dp),
                            modifier = Modifier.weight(1f).heightIn(min = TouchTarget).testTag("exp-q-${q.id}-$n"),
                        ) { Text("$n") }
                    }
                }
                Row { HelpText(tr("1 非常不同意", "1 strongly disagree"), Modifier.weight(1f)); HelpText(tr("5 非常同意", "5 strongly agree")) }
            }
            ExpAsk.TEXT -> OutlinedTextField(
                value = a.optString(q.id), onValueChange = { set(it.take(ExpSurvey.MAX_TEXT)) }, minLines = 2,
                modifier = Modifier.fillMaxWidth().testTag("exp-q-${q.id}"),
            )
        }
    }
}
