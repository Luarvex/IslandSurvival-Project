package com.islandsurvival.app.ui

import com.islandsurvival.app.domain.tr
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
            item { ScreenHeader(tr("專注", "Focus"), if (d != null) tr("今天已專注 ${d.minutes} / ${d.goal} 分鐘", "${d.minutes} / ${d.goal} minutes today") else null, modifier = Modifier.bleed(Spacing.lg)) }

            item(key = "duration") {
                AppCard {
                    SectionTitle(tr("專注時長", "Length")) {
                        Text(tr("$minutes 分鐘", "$minutes minutes"), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                    }
                    val presets = (if (vm.shortSessions) listOf(1) else emptyList()) + FocusRules.PRESET_MINUTES
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                        presets.forEach { m ->
                            ToggleButton(
                                checked = minutes == m,
                                onCheckedChange = { minutes = m },
                                modifier = Modifier.heightIn(min = TouchTarget),
                            ) { Text(if (m == 1) tr("1 分（測試）", "1 min (test)") else tr("$m 分", "$m min")) }
                        }
                    }
                    Slider(
                        value = minutes.coerceAtLeast(5).toFloat(),
                        onValueChange = { minutes = (it / 5).toInt() * 5 },
                        valueRange = 5f..FocusRules.MAX_MINUTES.toFloat(),
                        steps = (FocusRules.MAX_MINUTES - 5) / 5 - 1,
                        modifier = Modifier.semantics { stateDescription = tr("$minutes 分鐘", "$minutes minutes") },
                    )
                    HelpText(tr("新手建議 15～30 分鐘", "New here? Try 15–30 minutes"))
                }
            }

            item(key = "tag") {
                AppCard(Modifier.testTag("focus-tags")) {
                    SectionTitle(tr("這次專注在做什麼", "What is this session for"))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                        ToggleButton(
                            checked = vm.focusTag == null,
                            onCheckedChange = { vm.selectFocusTag(null) },
                            modifier = Modifier.heightIn(min = TouchTarget).testTag("tag-none"),
                        ) { Text(tr("不分類", "No tag")) }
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
                    SectionTitle(tr("封印的 App（${blocked.size}）", "Sealed apps (${blocked.size})"))
                    HelpText(
                        if (blocked.isEmpty()) tr("還沒有選擇", "None picked yet")
                        else blocked.joinToString(tr("、", ", ")) { it.label },
                        color = if (blocked.isEmpty()) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                    )
                    OutlinedButton(
                        onClick = { vm.route = Route.AppPicker(Tab.FOCUS) },
                        modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget),
                    ) { Text(tr("選擇要封印的 App", "Pick apps to seal")) }
                }
            }

            item(key = "block") {
                AppCard {
                    ListRow(
                        title = if (vm.blockerEnabled) tr("封印守護：已開啟", "Seal guard: on") else tr("封印守護：未開啟", "Seal guard: off"),
                        supporting = if (vm.blockerEnabled) null else tr("沒開啟時封印的 App 仍打得開", "Without it, sealed apps still open"),
                        glyph = Glyph.SHIELD,
                        glyphTint = if (vm.blockerEnabled) LocalGameTokens.current.success else MaterialTheme.colorScheme.error,
                    )
                    if (!vm.blockerEnabled) {
                        Button(
                            onClick = { showBlockerInfo = true },
                            modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget).testTag("btn-blocker-setup"),
                        ) { Text(tr("開啟封印守護", "Turn on the seal guard")) }
                    }
                    if (!vm.canNotify) {
                        ListRow(
                            title = tr("完成提醒未開啟", "Completion alerts are off"),
                            supporting = tr("專注結束時不會通知你", "You won’t be notified when a session ends"),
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
                                }, modifier = Modifier.heightIn(min = TouchTarget)) { Text(tr("開啟", "Turn on")) }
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
                            .semantics { stateDescription = if (showRules) tr("已展開", "Expanded") else tr("已收合", "Collapsed") },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(tr("規則說明", "How it works"), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                        GlyphIcon(Glyph.CHEVRON, contentDescription = null, size = IconSize.md)
                    }
                    AnimatedVisibility(showRules) {
                        Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                            HelpText(tr("完成：XP、金幣、回 HP，越久越多", "Finishing gives XP, coins and HP; longer gives more"))
                            HelpText(tr("每日任務：做完一個，連續天數 +1", "Daily quests: finish one, streak +1"))
                            HelpText(tr("飢餓：不專注會變餓，太餓扣 HP", "Hunger: not focusing makes the island hungry; too hungry costs HP"))
                            HelpText(tr("放棄會扣分；緊急退出不扣分也沒獎勵", "Giving up costs HP; an emergency exit costs nothing and gives nothing"))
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
                Text(
                    tr("開始專注 $minutes 分鐘", "Start a $minutes-minute focus"),
                    style = MaterialTheme.typography.titleMedium,
                )
            }
        }
    }

    if (showBlockerInfo) {
        GuardSetupDialog(vm) { showBlockerInfo = false }
    }
}

