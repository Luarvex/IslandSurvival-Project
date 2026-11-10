package com.islandsurvival.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.islandsurvival.app.domain.BlockerStep

private fun glyphFor(step: BlockerStep): Glyph = when (step) {
    BlockerStep.USAGE_ACCESS -> Glyph.EYE
    BlockerStep.OVERLAY -> Glyph.SHIELD
    BlockerStep.BATTERY -> Glyph.HOURGLASS
    BlockerStep.BACKGROUND -> Glyph.GEAR
}

/** What sealing needs on this phone: each permission, its state, and a button to its settings page. */
@Composable
fun BlockerSetupContent(vm: GameViewModel) {
    val plan = vm.blockerPlan
    val game = LocalGameTokens.current
    val error = MaterialTheme.colorScheme.error
    Column(Modifier.fillMaxWidth().testTag("blocker-setup"), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        ListRow(
            title = if (plan.ready) "封印守護：已可使用" else "封印守護：還差前兩項",
            supporting = plan.rom.label,
            glyph = Glyph.SHIELD,
            glyphTint = if (plan.ready) game.success else error,
            modifier = Modifier.testTag("blocker-summary"),
        )
        plan.steps.forEach { (step, required) ->
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            val granted = plan.granted(step)
            ListRow(
                title = step.label + if (required) "" else "（建議）",
                supporting = when {
                    step == BlockerStep.BACKGROUND -> plan.rom.backgroundTip
                    granted == true -> "已開啟"
                    else -> step.why
                },
                glyph = glyphFor(step),
                glyphTint = when (granted) {
                    true -> game.success
                    false -> if (required) error else MaterialTheme.colorScheme.onSurfaceVariant
                    null -> MaterialTheme.colorScheme.onSurfaceVariant
                },
                trailing = {
                    TextButton(
                        onClick = { vm.openBlockerStep(step) },
                        modifier = Modifier.heightIn(min = TouchTarget).testTag("blocker-step-${step.name}"),
                    ) { Text(if (granted == true) "管理" else "開啟") }
                },
            )
        }
    }
}

/** Explains the guard in a few lines and lists its settings; used by the focus tab and onboarding. */
@Composable
fun GuardSetupDialog(vm: GameViewModel, onDismiss: () -> Unit) {
    AlertDialog(
        modifier = Modifier.buttonSounds(),
        onDismissRequest = onDismiss,
        title = { Text("開啟封印守護") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                HelpText("專注和睡覺時擋住封印的 App，不讀畫面內容")
                BlockerSetupContent(vm)
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = TouchTarget).testTag("guard-dialog-done")) { Text("完成") }
        },
    )
}
