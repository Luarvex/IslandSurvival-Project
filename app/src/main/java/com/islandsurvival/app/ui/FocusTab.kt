package com.islandsurvival.app.ui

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
import androidx.compose.material3.SliderDefaults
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.islandsurvival.app.domain.DailyRules
import com.islandsurvival.app.domain.EconomyRules
import com.islandsurvival.app.domain.FocusRules
import com.islandsurvival.app.domain.FocusTag
import com.islandsurvival.app.domain.HpRules
import com.islandsurvival.app.domain.HungerRules
import com.islandsurvival.app.domain.ViolationJudge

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
                        colors = SliderDefaults.colors(
                            activeTrackColor = MaterialTheme.colorScheme.primary,
                            inactiveTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                            activeTickColor = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.7f),
                            inactiveTickColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f),
                        ),
                        modifier = Modifier.semantics { stateDescription = "$minutes 分鐘" },
                    )
                    HelpText("新手建議 15～30 分鐘")
                }
            }

            item(key = "tag") {
                AppCard(Modifier.testTag("focus-tags")) {
                    SectionTitle("這次專注在做什麼")
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                        ToggleButton(
                            checked = vm.focusTag == null,
                            onCheckedChange = { vm.selectFocusTag(null) },
                            modifier = Modifier.heightIn(min = TouchTarget).testTag("tag-none"),
                        ) { Text("不分類") }
                        FocusTag.entries.forEach { t ->
                            ToggleButton(
                                checked = vm.focusTag == t,
                                onCheckedChange = { vm.selectFocusTag(t) },
                                modifier = Modifier.heightIn(min = TouchTarget).testTag("tag-${t.name}"),
                            ) { Text(t.label) }
                        }
                    }
                }
            }

            item(key = "apps") {
                AppCard {
                    SectionTitle("封印的 App（${blocked.size}）")
                    HelpText(
                        if (blocked.isEmpty()) "還沒有選擇"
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
                        title = if (vm.blockerEnabled) "封印守護：已開啟" else "封印守護：未開啟",
                        supporting = if (vm.blockerEnabled) null else "沒開啟時封印的 App 仍打得開",
                        glyph = Glyph.SHIELD,
                        glyphTint = if (vm.blockerEnabled) LocalGameTokens.current.success else MaterialTheme.colorScheme.error,
                    )
                    if (!vm.blockerEnabled) {
                        Button(
                            onClick = { showBlockerInfo = true },
                            modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget).testTag("btn-blocker-setup"),
                        ) { Text("開啟封印守護") }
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
                            HelpText("完成：XP、金幣、回 HP，越久越多")
                            HelpText("每日任務：做完一個，連續天數 +1")
                            HelpText("飢餓：不專注會變餓，太餓扣 HP")
                            HelpText("放棄會扣分；緊急退出不扣分也沒獎勵")
                        }
                    }
                }
            }
        }

        // Sticky primary action
        val line = MaterialTheme.colorScheme.outlineVariant
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.drawBehind { drawLine(line, Offset(0f, 0f), Offset(size.width, 0f), 1.dp.toPx()) },
        ) {
            Button(
                onClick = { vm.startFocus(minutes) },
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.lg, vertical = Spacing.md).heightIn(min = 56.dp).testTag("btn-start"),
            ) {
                GlyphIcon(Glyph.PLAY, contentDescription = null, size = IconSize.md)
                Spacer(Modifier.width(Spacing.sm))
                Text(
                    "開始專注 $minutes 分鐘",
                    style = MaterialTheme.typography.titleMedium,
                )
            }
        }
    }

    if (showBlockerInfo) {
        GuardSetupDialog(vm) { showBlockerInfo = false }
    }
}

