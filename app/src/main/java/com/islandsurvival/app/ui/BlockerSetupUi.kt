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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
    // Sensitive access is explained, and agreed to, before its system screen opens (Play policy).
    var disclosing by remember { mutableStateOf<BlockerStep?>(null) }
    disclosing?.let { step ->
        PermissionDisclosureDialog(
            step,
            onAgree = {
                disclosing = null
                vm.openBlockerStep(step)
            },
            onDismiss = { disclosing = null },
        )
    }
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
                        onClick = {
                            if (granted != true && PermissionDisclosure.needed(step)) disclosing = step else vm.openBlockerStep(step)
                        },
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

/** What each sensitive permission is for, said before asking (Play's prominent disclosure). */
object PermissionDisclosure {
    fun needed(step: BlockerStep): Boolean = step == BlockerStep.USAGE_ACCESS || step == BlockerStep.OVERLAY

    /** Test tag prefix: usage-disclosure, overlay-disclosure. */
    fun tag(step: BlockerStep): String = if (step == BlockerStep.OVERLAY) "overlay-disclosure" else "usage-disclosure"

    fun lines(step: BlockerStep): List<String> = when (step) {
        BlockerStep.OVERLAY -> listOf(
            "孤島求生需要「顯示在其他應用程式上層」，在專注和睡眠模式時，你打開自己封印的 App，就用「封印畫面」蓋住它，提醒你回到專注。",
            "封印畫面只是蓋在上面，不會讀取、記錄或上傳任何 App 的畫面內容，也不會擋住來電和通知。",
        )
        else -> listOf(
            "孤島求生會讀取「哪個 App 在前景、什麼時候打開」，用來在專注和睡眠模式時擋住你封印的 App，並在結束後檢查有沒有違規。",
            "這些資料只在手機上判斷，不會上傳、不會分享給任何人，也不會讀取任何 App 的畫面內容。App 在背景時，專注和睡眠模式進行中仍會讀取。",
        )
    }
}

/**
 * Before the system screen for usage access or "display over other apps": what the app does
 * with it, why, and that nothing leaves the phone; the screen opens only on 同意並前往設定.
 * Google Play wants this in the app itself, not only in the privacy policy.
 */
@Composable
fun PermissionDisclosureDialog(step: BlockerStep, onAgree: () -> Unit, onDismiss: () -> Unit) {
    val tag = PermissionDisclosure.tag(step)
    AlertDialog(
        modifier = Modifier.buttonSounds().testTag(tag),
        onDismissRequest = onDismiss,
        title = { Text(step.label) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                PermissionDisclosure.lines(step).forEach { Text(it, style = MaterialTheme.typography.bodyMedium) }
                HelpText("同意後會打開系統設定，請在清單中允許「孤島求生」。之後可以隨時在系統設定關閉。")
            }
        },
        confirmButton = {
            TextButton(onClick = onAgree, modifier = Modifier.heightIn(min = TouchTarget).testTag("$tag-agree")) { Text("同意並前往設定") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = TouchTarget).testTag("$tag-decline")) { Text("先不要") }
        },
    )
}
