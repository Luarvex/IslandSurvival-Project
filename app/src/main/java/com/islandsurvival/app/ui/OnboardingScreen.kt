package com.islandsurvival.app.ui

import com.islandsurvival.app.domain.tr
import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

/**
 * First launch: explains and asks for the three permissions before the island opens; the
 * button at the bottom then asks whether crash reports may be sent.
 * Every permission is optional (the app keeps working without them), so the player can always
 * continue; the button text says what they are skipping.
 */
@Composable
fun OnboardingScreen(vm: GameViewModel) {
    val context = LocalContext.current
    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { vm.refreshPermissions() }
    var showOverlayInfo by remember { mutableStateOf(false) }
    var showUsageInfo by remember { mutableStateOf(false) }
    var askCrash by remember { mutableStateOf(false) }
    val overlayOn = vm.blockerPlan.grants.overlay
    val granted = listOf(vm.canNotify, vm.hasUsageAccess, overlayOn).count { it }

    Column(Modifier.fillMaxSize().testTag("onboarding")) {
        LazyColumn(
            Modifier.weight(1f),
            contentPadding = PaddingValues(Spacing.lg),
            verticalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            item(key = "hero") {
                Column(
                    Modifier.fillMaxWidth().padding(top = Spacing.xl, bottom = Spacing.sm),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(Spacing.sm),
                ) {
                    Box(
                        Modifier.size(88.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center,
                    ) { GlyphIcon(Glyph.ISLAND, contentDescription = null, size = 48.dp, tint = MaterialTheme.colorScheme.onPrimaryContainer) }
                    Text(
                        tr("歡迎來到孤島求生", "Welcome to Island Survival"),
                        style = MaterialTheme.typography.headlineMediumEmphasized,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.semantics { heading() },
                    )
                    Text(
                        tr("開好三個權限，App 才能提醒你、擋住分心 App。之後也能在設定改。", "Turn on three permissions so the app can remind you and block distracting apps. You can change them later in Settings."),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            }
            item(key = "notify") {
                PermissionCard(
                    step = 1,
                    glyph = Glyph.BELL,
                    title = tr("通知", "Notifications"),
                    body = tr("專注時間到時提醒你。", "Tells you when a focus session ends."),
                    granted = vm.canNotify,
                    action = tr("允許通知", "Allow notifications"),
                    tag = "perm-notify",
                ) {
                    if (Build.VERSION.SDK_INT >= 33) {
                        notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        context.startActivity(
                            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                                .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                        )
                    }
                }
            }
            item(key = "usage") {
                PermissionCard(
                    step = 2,
                    glyph = Glyph.EYE,
                    title = tr("使用情況存取", "Usage access"),
                    body = tr("知道哪個 App 在前景，用來封印和檢查違規。不看內容。", "Knows which app is in the foreground, to seal apps and check for slips. Never reads content."),
                    granted = vm.hasUsageAccess,
                    action = tr("前往設定", "Open settings"),
                    tag = "perm-usage",
                ) { showUsageInfo = true }
            }
            item(key = "blocker") {
                PermissionCard(
                    step = 3,
                    glyph = Glyph.SHIELD,
                    title = tr("封印守護", "Seal guard"),
                    body = tr("專注和睡覺時，打開封印的 App 會被封印畫面蓋住。需要「顯示在其他應用程式上層」。", "During focus and bedtime, a sealed app you open is covered by the seal screen. Needs “Display over other apps”."),
                    granted = overlayOn,
                    action = tr("開啟", "Turn on"),
                    tag = "perm-blocker",
                ) { showOverlayInfo = true }
            }
            item(key = "privacy") {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = Spacing.sm),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    GlyphIcon(Glyph.LOCK, contentDescription = null, size = IconSize.md, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.width(Spacing.sm))
                    HelpText(tr("資料存在手機上，登入後才備份到雲端", "Your data stays on the phone; it’s backed up only after you sign in"))
                }
            }
        }
        Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
            Column(
                Modifier.fillMaxWidth().padding(Spacing.lg),
                verticalArrangement = Arrangement.spacedBy(Spacing.sm),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    tr("已開啟 $granted / 3", "$granted / 3 on"),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Button(
                    onClick = { askCrash = true },
                    shapes = ButtonDefaults.shapes(),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).testTag("onboarding-done"),
                ) { Text(if (granted == 3) tr("開始專注", "Start focus") else tr("先這樣，進入小島", "That’s enough, to the island"), style = MaterialTheme.typography.titleMedium) }
            }
        }
    }

    // The last question before the island: may crash reports be sent? Nothing is sent before
    // the player agrees here (the same switch is in 設定 → 關於).
    if (askCrash) {
        fun answer(agree: Boolean) {
            askCrash = false
            vm.updateCrashUpload(agree)
            vm.finishOnboarding()
        }
        CrashConsentDialog(onAnswer = ::answer, onDismiss = { askCrash = false })
    }
    // Step 2 already asked for usage access, so step 3 asks only for the overlay.
    if (showOverlayInfo) {
        PermissionDisclosureDialog(
            com.islandsurvival.app.domain.BlockerStep.OVERLAY,
            onAgree = {
                showOverlayInfo = false
                vm.openBlockerStep(com.islandsurvival.app.domain.BlockerStep.OVERLAY)
            },
            onDismiss = { showOverlayInfo = false },
        )
    }
    if (showUsageInfo) {
        PermissionDisclosureDialog(
            com.islandsurvival.app.domain.BlockerStep.USAGE_ACCESS,
            onAgree = {
                showUsageInfo = false
                context.startActivity(vm.usageSettingsIntent())
            },
            onDismiss = { showUsageInfo = false },
        )
    }
}

@Composable
private fun PermissionCard(
    step: Int,
    glyph: Glyph,
    title: String,
    body: String,
    granted: Boolean,
    action: String,
    tag: String,
    onAction: () -> Unit,
) {
    val success = LocalGameTokens.current.success
    AppCard(Modifier.testTag(tag)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(48.dp).clip(CircleShape).background(
                    if (granted) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerHighest,
                ),
                contentAlignment = Alignment.Center,
            ) {
                GlyphIcon(
                    if (granted) Glyph.CHECK else glyph,
                    contentDescription = null,
                    tint = if (granted) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.primary,
                )
            }
            Spacer(Modifier.width(Spacing.md))
            Column(Modifier.weight(1f)) {
                Text(tr("步驟 $step", "Step $step"), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(title, style = MaterialTheme.typography.titleMedium)
            }
            Surface(
                shape = MaterialTheme.shapes.small,
                color = if (granted) success.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceContainerHighest,
            ) {
                Text(
                    if (granted) tr("已開啟", "On") else tr("未開啟", "Off"),
                    style = MaterialTheme.typography.labelLarge,
                    color = if (granted) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = Spacing.md, vertical = Spacing.xs + 2.dp),
                )
            }
        }
        Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (!granted) {
            FilledTonalButton(
                onClick = onAction,
                modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget).testTag("$tag-action"),
            ) { Text(action) }
        }
    }
}

/**
 * 要自動傳送閃退紀錄嗎？ A card of its own (not the stock AlertDialog, which ran edge to edge):
 * margins on both sides, what is and isn't sent, and two full-width answers like the setup page.
 */
@Composable
private fun CrashConsentDialog(onAnswer: (Boolean) -> Unit, onDismiss: () -> Unit) {
    androidx.compose.ui.window.Dialog(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(Modifier.fillMaxWidth().padding(horizontal = Spacing.lg), contentAlignment = Alignment.Center) {
            Surface(
                shape = MaterialTheme.shapes.extraLarge,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.widthIn(max = 420.dp).fillMaxWidth().buttonSounds().testTag("crash-consent"),
            ) {
                Column(
                    Modifier.padding(horizontal = Spacing.lg, vertical = Spacing.xl),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(Spacing.md),
                ) {
                    Box(
                        Modifier.size(64.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center,
                    ) { GlyphIcon(Glyph.VERIFIED, contentDescription = null, size = 32.dp, tint = MaterialTheme.colorScheme.onPrimaryContainer) }
                    Text(
                        tr("要自動傳送閃退紀錄嗎？", "Send crash reports automatically?"),
                        style = MaterialTheme.typography.headlineSmall,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.semantics { heading() },
                    )
                    Text(
                        tr("App 閃退時，下次開啟會傳一份匿名紀錄，幫我們找出問題。", "After a crash, the next start sends an anonymous report to help us find the problem."),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                    Surface(
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.surfaceContainerHighest,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(Modifier.padding(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                            ConsentLine(Glyph.CHECK, tr("會傳：App 版本、手機型號、錯誤內容", "Sent: app version, phone model, the error"))
                            ConsentLine(Glyph.LOCK, tr("不會傳：帳號、島嶼資料、任何畫面", "Never sent: your account, your island, anything on screen"))
                        }
                    }
                    Text(
                        tr("不同意也能完整遊玩\n之後可在 設定 → 關於 更改", "Everything works without it.\nChange it later in Settings → About."),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                        Button(
                            onClick = { onAnswer(true) },
                            shapes = ButtonDefaults.shapes(),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).testTag("crash-consent-agree"),
                        ) { Text(tr("同意", "Agree"), style = MaterialTheme.typography.titleMedium) }
                        TextButton(
                            onClick = { onAnswer(false) },
                            modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget).testTag("crash-consent-decline"),
                        ) { Text(tr("不同意", "No thanks")) }
                    }
                }
            }
        }
    }
}

@Composable
private fun ConsentLine(glyph: Glyph, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        GlyphIcon(glyph, contentDescription = null, size = IconSize.md, tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.width(Spacing.sm))
        Text(text, style = MaterialTheme.typography.bodyMedium)
    }
}
