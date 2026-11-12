package com.islandsurvival.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import com.islandsurvival.app.domain.FocusLabel
import com.islandsurvival.app.domain.FocusSubs
import com.islandsurvival.app.domain.FocusTag
import com.islandsurvival.app.domain.tr

/**
 * 這次專注在做什麼 (0.80.3): folded to one line showing the pick; opened, the categories are a
 * list, and each opens (one at a time) to its own subcategories (科目、專案…), which the player
 * adds and removes. Picking a subcategory, or 不分類, folds it again.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FocusLabelPicker(vm: GameViewModel) {
    var open by rememberSaveable { mutableStateOf(false) }
    // The category opened to its subcategories (by name, for rememberSaveable).
    var openTag by rememberSaveable { mutableStateOf<String?>(null) }
    var editing by rememberSaveable { mutableStateOf(false) }
    var adding by rememberSaveable { mutableStateOf<String?>(null) }
    val current = vm.focusLabel
    AppCard(Modifier.testTag("focus-tags")) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = TouchTarget)
                .clickable(role = Role.Button, onClickLabel = if (open) tr("收起", "Collapse") else tr("展開", "Expand")) {
                    open = !open
                    if (open) openTag = current?.tag?.name
                    editing = false
                }
                .semantics { stateDescription = if (open) tr("已展開", "Expanded") else tr("已收合", "Collapsed") }
                .testTag("tag-picker"),
        ) {
            Column(Modifier.weight(1f)) {
                SectionTitle(tr("這次專注在做什麼", "What is this session for"))
                Text(
                    current?.label ?: tr("不分類", "No tag"),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.testTag("tag-current"),
                )
            }
            GlyphIcon(Glyph.CHEVRON, contentDescription = null, modifier = Modifier.rotate(if (open) 270f else 90f))
        }
        AnimatedVisibility(open) {
            Column {
                HelpText(tr("點類別展開它的子分類（例如 讀書 → 數學、英文），可以自己新增。", "Open a category for its own subcategories (e.g. Study → Maths, English); add your own."))
                CategoryRow(
                    label = tr("不分類", "No tag"),
                    selected = current == null,
                    count = null,
                    expanded = false,
                    tag = "tag-none",
                    onSelect = { vm.selectFocusLabel(null); open = false },
                    onExpand = null,
                )
                FocusTag.entries.forEach { t ->
                    val subs = vm.focusSubs[t].orEmpty()
                    val expanded = openTag == t.name
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    CategoryRow(
                        label = t.label,
                        selected = current?.tag == t && current.sub == null,
                        count = subs.size,
                        expanded = expanded,
                        tag = "tag-${t.name}",
                        onSelect = {
                            vm.selectFocusLabel(FocusLabel(t))
                            openTag = t.name
                            editing = false
                        },
                        onExpand = {
                            openTag = if (expanded) null else t.name
                            editing = false
                        },
                    )
                    AnimatedVisibility(expanded) {
                        Column(Modifier.padding(start = Spacing.lg, bottom = Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.xs), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                                subs.forEach { name ->
                                    val picked = current == FocusLabel(t, name)
                                    FilterChip(
                                        selected = picked && !editing,
                                        onClick = {
                                            if (editing) {
                                                vm.removeFocusSub(t, name)
                                            } else {
                                                vm.selectFocusLabel(FocusLabel(t, name))
                                                open = false
                                            }
                                        },
                                        label = { Text(if (editing) "✕ $name" else name) },
                                        modifier = Modifier.heightIn(min = TouchTarget).testTag("sub-${t.name}-$name"),
                                    )
                                }
                                if (!editing && subs.size < FocusSubs.MAX_PER_TAG) {
                                    AssistChip(
                                        onClick = { adding = t.name },
                                        label = { Text(tr("＋ 新增", "+ Add")) },
                                        modifier = Modifier.heightIn(min = TouchTarget).testTag("sub-add-${t.name}"),
                                    )
                                }
                            }
                            if (subs.isEmpty()) {
                                HelpText(tr("還沒有子分類，按「＋ 新增」加一個。", "No subcategories yet. Tap “+ Add”."))
                            } else {
                                TextButton(
                                    onClick = { editing = !editing },
                                    modifier = Modifier.heightIn(min = TouchTarget).testTag("sub-edit-${t.name}"),
                                ) { Text(if (editing) tr("完成", "Done") else tr("刪除子分類", "Remove some")) }
                                if (editing) HelpText(tr("點一下就刪除。以前的專注紀錄會保留在統計裡。", "Tap one to remove it. Past sessions stay in the statistics."))
                            }
                        }
                    }
                }
            }
        }
    }
    adding?.let { name ->
        val t = FocusTag.from(name) ?: return@let
        AddSubDialog(t, onDismiss = { adding = null }) { sub ->
            if (vm.addFocusSub(t, sub)) {
                adding = null
                open = false
            }
        }
    }
}

@Composable
private fun CategoryRow(
    label: String,
    selected: Boolean,
    count: Int?,
    expanded: Boolean,
    tag: String,
    onSelect: () -> Unit,
    onExpand: (() -> Unit)?,
) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget)) {
        androidx.compose.material3.RadioButton(selected = selected, onClick = onSelect, modifier = Modifier.testTag("$tag-radio"))
        Text(
            label,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier
                .weight(1f)
                .clickable(role = Role.RadioButton, onClick = onSelect)
                .padding(vertical = Spacing.sm)
                .testTag(tag),
        )
        if (onExpand != null) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .heightIn(min = TouchTarget)
                    .clickable(role = Role.Button, onClickLabel = if (expanded) tr("收起子分類", "Hide subcategories") else tr("展開子分類", "Show subcategories"), onClick = onExpand)
                    .padding(horizontal = Spacing.sm)
                    .testTag("$tag-expand"),
            ) {
                if (count != null && count > 0) {
                    Text(tr("$count 個", "$count"), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.width(Spacing.xs))
                }
                GlyphIcon(Glyph.CHEVRON, contentDescription = null, modifier = Modifier.rotate(if (expanded) 270f else 90f))
            }
        }
    }
}

@Composable
private fun AddSubDialog(t: FocusTag, onDismiss: () -> Unit, onAdd: (String) -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("在「${t.label}」底下新增", "Add under “${t.label}”")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { if (it.length <= FocusSubs.MAX_LENGTH) name = it },
                    label = { Text(tr("名稱（例如：數學、英文、期末報告）", "Name (e.g. Maths, English, Final report)")) },
                    singleLine = true,
                    supportingText = { Text("${name.length}/${FocusSubs.MAX_LENGTH}") },
                    modifier = Modifier.fillMaxWidth().testTag("sub-name"),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onAdd(name) }, enabled = name.isNotBlank(), modifier = Modifier.testTag("sub-add-ok")) { Text(tr("新增", "Add")) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("取消", "Cancel")) } },
        modifier = Modifier.buttonSounds(),
    )
}
