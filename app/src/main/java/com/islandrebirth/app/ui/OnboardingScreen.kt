package com.islandrebirth.app.ui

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
                        "先開好下面三個權限，App 才能提醒你、幫你擋住分心的 App。每一項都可以之後再到「設定」改。",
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
                    body = "專注時間到的時候提醒你。這是孤島求生唯一會發的通知。",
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
                    body = "專注結束時，檢查封印的 App 有沒有被打開過。只看「哪個 App 在前景」和時間，不看內容。",
                    granted = vm.hasUsageAccess,
                    action = "前往設定",
                    tag = "perm-usage",
                ) { context.startActivity(vm.usageSettingsIntent()) }
            }
            item(key = "blocker") {
                // Skins such as ColorOS stop accessibility services: start with the overlay guard there.
                val plan = vm.blockerPlan
                val guardFirst = !plan.rom.accessibilityReliable
                PermissionCard(
                    step = 3,
                    glyph = Glyph.SHIELD,
                    title = if (guardFirst) "封鎖模式（懸浮窗守護）" else "封鎖模式（無障礙）",
                    body = if (guardFirst) {
                        "${plan.rom.label} 會攔截無障礙服務，所以改用懸浮窗守護：開啟「顯示在其他應用程式上層」，" +
                            "加上上一步的使用情況存取。之後可以在設定頁完成背景執行等其他設定。"
                    } else {
                        "專注中打開封印的 App，會先看到封印畫面，由你決定要關掉還是暫停來用。"
                    },
                    granted = vm.blockerEnabled,
                    action = if (guardFirst) "前往設定" else "了解並開啟",
                    tag = "perm-blocker",
                ) {
                    if (guardFirst) vm.openBlockerStep(com.islandrebirth.app.domain.BlockerStep.OVERLAY) else showBlockerInfo = true
                }
            }
            item(key = "privacy") {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = Spacing.sm),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    GlyphIcon(Glyph.LOCK, contentDescription = null, size = IconSize.md, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.width(Spacing.sm))
                    HelpText("孤島求生沒有網路權限，所有資料只存在你的手機。")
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
        AlertDialog(
            onDismissRequest = { showBlockerInfo = false },
            title = { Text("開啟封鎖模式") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    Text("孤島求生會使用 Android 的「無障礙」權限：")
                    Text("・只知道現在是哪個 App 在前景")
                    Text("・不讀取螢幕內容、文字、訊息或密碼")
                    Text("・只在專注進行中，在你選的 App 上蓋一層封印畫面")
                    Text("・App 沒有網路權限，資料不會離開手機")
                    HelpText("下一步會打開系統的無障礙設定，找到「孤島求生：專注封鎖」並開啟。若顯示「受限制的設定」，請到 App 資訊 → 右上角選單 → 允許受限制的設定。")
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    showBlockerInfo = false
                    context.startActivity(vm.blockerSettingsIntent())
                }, modifier = Modifier.heightIn(min = TouchTarget)) { Text("前往設定") }
            },
            dismissButton = {
                TextButton(onClick = { showBlockerInfo = false }, modifier = Modifier.heightIn(min = TouchTarget)) { Text("先不要") }
            },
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
