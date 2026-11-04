package com.islandrebirth.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ToggleButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.islandrebirth.app.domain.BlockerMode
import com.islandrebirth.app.domain.BlockerStep

private fun glyphFor(step: BlockerStep): Glyph = when (step) {
    BlockerStep.ACCESSIBILITY -> Glyph.SHIELD
    BlockerStep.USAGE_ACCESS -> Glyph.EYE
    BlockerStep.OVERLAY -> Glyph.PHONE
    BlockerStep.BATTERY -> Glyph.HOURGLASS
    BlockerStep.BACKGROUND -> Glyph.GEAR
}

/**
 * How sealing works on this phone: the detected system, the method (automatic, accessibility
 * service, or overlay guard), what is in use now, and each permission still to switch on.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BlockerSetupContent(vm: GameViewModel) {
    val plan = vm.blockerPlan
    val game = LocalGameTokens.current
    val error = MaterialTheme.colorScheme.error
    Column(Modifier.fillMaxWidth().testTag("blocker-setup"), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        Text("這支手機：${plan.rom.label}", style = MaterialTheme.typography.titleSmall)
        if (!plan.rom.accessibilityReliable) {
            HelpText("這個系統可能會攔截無障礙服務，讓封印失效。自動模式會同時開啟「懸浮窗守護」當備援，請完成下面的設定。")
        }
        Text("封鎖方式", style = MaterialTheme.typography.labelLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            BlockerMode.entries.forEach { m ->
                ToggleButton(
                    checked = plan.mode == m,
                    onCheckedChange = { vm.setBlockerMode(m) },
                    modifier = Modifier.heightIn(min = TouchTarget).testTag("blocker-mode-${m.name}"),
                ) { Text(m.label) }
            }
        }
        HelpText(plan.mode.description)
        ListRow(
            title = "目前封印方式：${plan.summary}",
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
                    else -> "未開啟：${step.why}"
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
                    ) { Text(if (granted == true) "管理" else "前往設定") }
                },
            )
        }
    }
}
