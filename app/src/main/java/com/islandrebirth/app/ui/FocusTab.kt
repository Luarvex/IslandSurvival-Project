package com.islandrebirth.app.ui

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.islandrebirth.app.domain.DailyRules
import com.islandrebirth.app.domain.EconomyRules
import com.islandrebirth.app.domain.FocusRules
import com.islandrebirth.app.domain.HpRules
import com.islandrebirth.app.domain.HungerRules
import com.islandrebirth.app.domain.ViolationJudge

/** Focus tab: choose a duration and the sealed apps, check block mode, start. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FocusTab(vm: GameViewModel, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val blocked by vm.blockedApps.collectAsStateWithLifecycle()
    var minutes by rememberSaveable { mutableIntStateOf(25) }
    var showBlockerInfo by remember { mutableStateOf(false) }
    var showRules by rememberSaveable { mutableStateOf(false) }
    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { vm.refreshPermissions() }
    val d = vm.daily

    Column(modifier.fillMaxSize()) {
        LazyColumn(
            Modifier.weight(1f).testTag("focus-list"),
            contentPadding = PaddingValues(start = Spacing.lg, end = Spacing.lg, bottom = Spacing.lg),
            verticalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            item { ScreenHeader("專注", if (d != null) "今天已專注 ${d.minutes} / ${d.goal} 分鐘" else null, modifier = Modifier.bleed(Spacing.lg)) }

            item(key = "duration") {
                AppCard {
                    SectionTitle("專注時長") {
                        Text("$minutes 分鐘", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                    }
                    val presets = (if (vm.shortSessions) listOf(1) else emptyList()) + FocusRules.PRESET_MINUTES
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                        presets.forEach { m ->
                            ToggleButton(
                                checked = minutes == m,
                                onCheckedChange = { minutes = m },
                                modifier = Modifier.heightIn(min = TouchTarget),
                            ) { Text(if (m == 1) "1 分（測試）" else "$m 分") }
                        }
                    }
                    Slider(
                        value = minutes.coerceAtLeast(5).toFloat(),
                        onValueChange = { minutes = (it / 5).toInt() * 5 },
                        valueRange = 5f..FocusRules.MAX_MINUTES.toFloat(),
                        steps = (FocusRules.MAX_MINUTES - 5) / 5 - 1,
                        modifier = Modifier.semantics { stateDescription = "$minutes 分鐘" },
                    )
                    HelpText("新手建議 15～30 分鐘；自訂時長永遠免費。")
                }
            }

            item(key = "apps") {
                AppCard {
                    SectionTitle("封印的 App（${blocked.size}）")
                    HelpText(
                        if (blocked.isEmpty()) "還沒有選擇。可以只計時，但不會封鎖或偵測。"
                        else blocked.joinToString("、") { it.label },
                        color = if (blocked.isEmpty()) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                    )
                    OutlinedButton(
                        onClick = { vm.route = Route.AppPicker(Tab.FOCUS) },
                        modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget),
                    ) { Text("選擇要封印的 App") }
                }
            }

            item(key = "block") {
                AppCard {
                    ListRow(
                        title = if (vm.blockerEnabled) "封鎖模式：已開啟" else "封鎖模式：未開啟",
                        supporting = if (vm.blockerEnabled) "${vm.blockerPlan.summary}：專注中打開封印的 App 會看到封印畫面"
                        else if (!vm.blockerPlan.rom.accessibilityReliable) "${vm.blockerPlan.rom.label} 可能會攔截無障礙服務，請設定懸浮窗守護"
                        else "沒開啟時封印的 App 仍打得開，只會在結束時檢查",
                        glyph = Glyph.SHIELD,
                        glyphTint = if (vm.blockerEnabled) LocalGameTokens.current.success else MaterialTheme.colorScheme.error,
                    )
                    if (!vm.blockerEnabled) {
                        // Skins that stop accessibility services need the overlay guard: set it up in settings.
                        val guardFirst = !vm.blockerPlan.rom.accessibilityReliable || vm.blockerPlan.mode == com.islandrebirth.app.domain.BlockerMode.OVERLAY
                        Button(
                            onClick = { if (guardFirst) vm.selectTab(Tab.SETTINGS) else showBlockerInfo = true },
                            modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget).testTag("btn-blocker-setup"),
                        ) { Text(if (guardFirst) "設定封鎖方式" else "開啟封鎖模式") }
                    }
                    if (!vm.canNotify) {
                        ListRow(
                            title = "完成提醒未開啟",
                            supporting = "專注結束時不會通知你",
                            glyph = Glyph.BELL,
                            glyphTint = MaterialTheme.colorScheme.onSurfaceVariant,
                            trailing = {
                                TextButton(onClick = {
                                    if (Build.VERSION.SDK_INT >= 33) {
                                        notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    } else {
                                        context.startActivity(
                                            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName),
                                        )
                                    }
                                }, modifier = Modifier.heightIn(min = TouchTarget)) { Text("開啟") }
                            },
                        )
                    }
                }
            }

            item(key = "rules") {
                AppCard {
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = TouchTarget)
                            .clickable(role = Role.Button) { showRules = !showRules }
                            .semantics { stateDescription = if (showRules) "已展開" else "已收合" },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("規則說明", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                        GlyphIcon(Glyph.CHEVRON, contentDescription = null, size = IconSize.md)
                    }
                    AnimatedVisibility(showRules) {
                        Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                            HelpText("完成專注可以得到 XP 和金幣，也會回復 HP。專注越久獎勵越多，HP 越低回復越多。")
                            HelpText("每天第一次完成會額外回復 HP；達成今日目標可以開寶箱。完成任一每日任務就能延續連續天數。")
                            HelpText("飢餓：沒在專注時會慢慢變餓，專注可以餵飽島嶼。太餓會開始扣 HP，等級越高越耐餓。")
                            HelpText("暫停：每場可以暫停幾次，時間用完會自動繼續。")
                            HelpText("沒開封鎖模式時，使用封印的 App 太久算違規，會扣 HP，同一場違規越多扣越重。")
                            HelpText("放棄：剩下的時間越多，扣的 HP 和金幣越多，已專注的時間只給部分 XP。緊急退出不扣分也不給獎勵，每天有次數限制。")
                        }
                    }
                }
            }
        }

        // Sticky primary action
        Surface(color = MaterialTheme.colorScheme.surface) {
            Button(
                onClick = { vm.startFocus(minutes) },
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.lg, vertical = Spacing.md).heightIn(min = 56.dp).testTag("btn-start"),
            ) {
                GlyphIcon(Glyph.PLAY, contentDescription = null, size = IconSize.md)
                Spacer(Modifier.width(Spacing.sm))
                Text("開始專注 $minutes 分鐘", style = MaterialTheme.typography.titleMedium)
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

