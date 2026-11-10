package com.islandsurvival.app.ui

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
 * First launch: explains and asks for the three permissions before the island opens.
 * Every permission is optional (the app keeps working without them), so the player can always
 * continue; the button text says what they are skipping.
 */
@Composable
fun OnboardingScreen(vm: GameViewModel) {
    val context = LocalContext.current
    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { vm.refreshPermissions() }
    var showBlockerInfo by remember { mutableStateOf(false) }
    var showUsageInfo by remember { mutableStateOf(false) }
    val granted = listOf(vm.canNotify, vm.hasUsageAccess, vm.blockerEnabled).count { it }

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
                        "歡迎來到孤島求生",
                        style = MaterialTheme.typography.headlineMediumEmphasized,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.semantics { heading() },
                    )
                    Text(
                        "開好三個權限，App 才能提醒你、擋住分心 App。之後也能在設定改。",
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
                    title = "通知",
                    body = "專注時間到時提醒你。",
                    granted = vm.canNotify,
                    action = "允許通知",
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
                    title = "使用情況存取",
                    body = "知道哪個 App 在前景，用來封印和檢查違規。不看內容。",
                    granted = vm.hasUsageAccess,
                    action = "前往設定",
                    tag = "perm-usage",
                ) { showUsageInfo = true }
            }
            item(key = "blocker") {
                PermissionCard(
                    step = 3,
                    glyph = Glyph.SHIELD,
                    title = "封印守護",
                    body = "專注和睡覺時，打開封印的 App 會被封印畫面蓋住。",
                    granted = vm.blockerEnabled,
                    action = "開啟",
                    tag = "perm-blocker",
                ) { showBlockerInfo = true }
            }
            item(key = "privacy") {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = Spacing.sm),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    GlyphIcon(Glyph.LOCK, contentDescription = null, size = IconSize.md, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.width(Spacing.sm))
                    HelpText("資料存在手機上，登入後才備份到雲端")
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
                    "已開啟 $granted / 3",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Button(
                    onClick = vm::finishOnboarding,
                    shapes = ButtonDefaults.shapes(),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).testTag("onboarding-done"),
                ) { Text(if (granted == 3) "開始專注" else "先這樣，進入小島", style = MaterialTheme.typography.titleMedium) }
            }
        }
    }

    if (showBlockerInfo) {
        GuardSetupDialog(vm) { showBlockerInfo = false }
    }
    if (showUsageInfo) {
        UsageDisclosureDialog(
            onAgree = {
                showUsageInfo = false
                context.startActivity(vm.usageSettingsIntent())
            },
            onDismiss = { showUsageInfo = false },
        )
    }
}

/**
 * Shown before the system's usage-access screen: what the app reads, why, and that it stays on
 * the phone. Google Play wants this said in the app itself, and agreed to, before the access is
 * asked for — the privacy-policy link in 設定 → 關於 is not enough on its own.
 */
@Composable
private fun UsageDisclosureDialog(onAgree: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        modifier = Modifier.buttonSounds().testTag("usage-disclosure"),
        onDismissRequest = onDismiss,
        title = { Text("使用情況存取") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                Text(
                    "孤島求生會讀取「哪個 App 在前景、什麼時候打開」，用來在專注和睡眠模式時擋住你封印的 App，並在結束後檢查有沒有違規。",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(
                    "這些資料只在手機上判斷，不會上傳、不會分享給任何人，也不會讀取任何 App 的畫面內容。App 在背景時，專注和睡眠模式進行中仍會讀取。",
                    style = MaterialTheme.typography.bodyMedium,
                )
                HelpText("同意後會打開系統設定，請在清單中允許「孤島求生」。之後可以隨時在系統設定關閉。")
            }
        },
        confirmButton = {
            TextButton(onClick = onAgree, modifier = Modifier.heightIn(min = TouchTarget).testTag("usage-disclosure-agree")) { Text("同意並前往設定") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = TouchTarget).testTag("usage-disclosure-decline")) { Text("先不要") }
        },
    )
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
                Text("步驟 $step", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(title, style = MaterialTheme.typography.titleMedium)
            }
            Surface(
                shape = MaterialTheme.shapes.small,
                color = if (granted) success.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceContainerHighest,
            ) {
                Text(
                    if (granted) "已開啟" else "未開啟",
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
