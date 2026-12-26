package com.islandsurvival.app.ui

import com.islandsurvival.app.domain.tr
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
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
            title = if (plan.ready) tr("封印守護：已可使用", "Seal guard: ready") else tr("封印守護：兩項都要開", "Seal guard: both are needed"),
            supporting = plan.rom.label,
            glyph = Glyph.SHIELD,
            glyphTint = if (plan.ready) game.success else error,
            modifier = Modifier.testTag("blocker-summary"),
        )
        plan.steps.forEach { step ->
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            val granted = plan.granted(step)
            ListRow(
                title = step.label,
                supporting = if (granted) tr("已開啟", "On") else step.why,
                glyph = glyphFor(step),
                glyphTint = if (granted) game.success else error,
                trailing = {
                    TextButton(
                        onClick = {
                            if (!granted) disclosing = step else vm.openBlockerStep(step)
                        },
                        modifier = Modifier.heightIn(min = TouchTarget).testTag("blocker-step-${step.name}"),
                    ) { Text(if (granted) tr("管理", "Manage") else tr("開啟", "Turn on")) }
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
        title = { Text(tr("開啟封印守護", "Turn on the seal guard")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                HelpText(
                    if (com.islandsurvival.app.domain.Exp.on) tr("專注時擋住封印的 App，不讀畫面內容", "Blocks sealed apps during focus; never reads the screen")
                    else tr("專注和睡覺時擋住封印的 App，不讀畫面內容", "Blocks sealed apps during focus and bedtime; never reads the screen"),
                )
                BlockerSetupContent(vm)
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = TouchTarget).testTag("guard-dialog-done")) { Text(tr("完成", "Done")) }
        },
    )
}

/** What each sensitive permission is for, said before asking (Play's prominent disclosure). */
object PermissionDisclosure {
    /** Test tag prefix: usage-disclosure, overlay-disclosure. */
    fun tag(step: BlockerStep): String = if (step == BlockerStep.OVERLAY) "overlay-disclosure" else "usage-disclosure"

    // The research build has no sleep mode.
    private val whenOn: String get() = if (com.islandsurvival.app.domain.Exp.on) tr("專注", "focus") else tr("專注和睡眠模式", "focus and sleep mode")
    private val whileOn: String get() = if (com.islandsurvival.app.domain.Exp.on) tr("專注", "a focus session") else tr("專注和睡眠模式", "a focus session or sleep mode")

    fun lines(step: BlockerStep): List<String> = when (step) {
        BlockerStep.OVERLAY -> listOf(
            tr("孤島求生需要「顯示在其他應用程式上層」，在${whenOn}時，你打開自己封印的 App，就用「封印畫面」蓋住它，提醒你回到專注。", "Island Survival needs “Display over other apps” so that, during $whenOn, an app you sealed is covered by the seal screen to bring you back to focus."),
            tr("封印畫面只是蓋在上面，不會讀取、記錄或上傳任何 App 的畫面內容，也不會擋住來電和通知。", "The seal screen only sits on top. It never reads, records or uploads what any app shows, and doesn’t block calls or notifications."),
        )
        BlockerStep.USAGE_ACCESS -> listOf(
            tr("孤島求生會讀取「哪個 App 在前景、什麼時候打開」，用來在${whenOn}時擋住你封印的 App，並在結束後檢查有沒有違規。", "Island Survival reads which app is in the foreground and when it opened, to block the apps you sealed during $whenOn and to check afterwards whether any were used."),
            tr("這些資料只在手機上判斷，不會上傳、不會分享給任何人，也不會讀取任何 App 的畫面內容。App 在背景時，${whileOn}進行中仍會讀取。", "This is checked on the phone only: nothing is uploaded or shared, and no app’s screen is read. It is read in the background while $whileOn is running."),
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
                HelpText(tr("同意後會打開系統設定，請在清單中允許「孤島求生」。之後可以隨時在系統設定關閉。", "Agreeing opens the system settings: allow “Island Survival” in the list. You can turn it off there at any time."))
            }
        },
        confirmButton = {
            TextButton(onClick = onAgree, modifier = Modifier.heightIn(min = TouchTarget).testTag("$tag-agree")) { Text(tr("同意並前往設定", "Agree and open settings")) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = TouchTarget).testTag("$tag-decline")) { Text(tr("先不要", "Not now")) }
        },
    )
}
