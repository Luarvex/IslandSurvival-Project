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

            item(key = "tag") { FocusLabelPicker(vm) }

            item(key = "study-room") { StudyRoomCard(vm) }

            item(key = "apps") {
                AppCard {
                    SectionTitle(tr("封印的 App（${blocked.size}）", "Sealed apps (${blocked.size})"))
                    HelpText(
                        if (blocked.isEmpty()) tr("還沒有選擇", "None picked yet")
                        else blocked.joinToString(tr("、", ", ")) { it.label },
                        color = if (blocked.isEmpty()) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                    )
                    SealBonusLine(vm, blocked.map { it.packageName }.toSet())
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

            item(key = "team") { TeamCard(vm) }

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
                            HelpText(tr(
                                "封印加成：封印這週真的有在用的 App（用超過 ${com.islandsurvival.app.domain.SealBonus.USED_MIN_MINUTES} 分鐘），每個讓完成時的經驗和金幣 +${com.islandsurvival.app.domain.SealBonus.PER_APP}%（最多 +${com.islandsurvival.app.domain.SealBonus.MAX_SOME}%）；把這週最常用的 App 全部封印，直接 +${com.islandsurvival.app.domain.SealBonus.MAX_ALL_HEAVY}%。偷用封印的 App 就沒有加成",
                                "Seal bonus: each sealed app you really used this week (over ${com.islandsurvival.app.domain.SealBonus.USED_MIN_MINUTES} min) adds ${com.islandsurvival.app.domain.SealBonus.PER_APP}% XP and coins when you finish (at most +${com.islandsurvival.app.domain.SealBonus.MAX_SOME}%); seal all of this week's most-used apps for +${com.islandsurvival.app.domain.SealBonus.MAX_ALL_HEAVY}%. Using a sealed app loses it",
                            ))
                            HelpText(tr("每日任務：做完一個，連續天數 +1", "Daily quests: finish one, streak +1"))
                            HelpText(tr("土地養分：不專注會流失，土地貧瘠時扣 HP", "Soil nutrients: they drain without focus; barren land costs HP"))
                            HelpText(tr("放棄會扣分；緊急退出不扣分也沒獎勵", "Giving up costs HP; an emergency exit costs nothing and gives nothing"))
                            val pct = com.islandsurvival.app.domain.Defense.percent(vm.defense)
                            HelpText(
                                tr(
                                    "防禦值 ${vm.defense}（減傷 $pct%）：沒燒焦的土地越多越強，每 ${com.islandsurvival.app.domain.Defense.PER_PERCENT} 塊減 1%，最多 ${com.islandsurvival.app.domain.Defense.MAX_PERCENT}%。放棄專注和副本 Boss 的扣血會變少，土地貧瘠時扣血也會變慢",
                                    "Defense ${vm.defense} (−$pct%): the more unburnt land, the stronger; 1% per ${com.islandsurvival.app.domain.Defense.PER_PERCENT} tiles, up to ${com.islandsurvival.app.domain.Defense.MAX_PERCENT}%. Giving up and raid bosses take less HP, and barren land drains it more slowly",
                                ),
                                Modifier.testTag("defense-help"),
                            )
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

/** 1.0.0: what sealing these apps adds to the session (SealBonus), and how to get +25%. */
@Composable
private fun SealBonusLine(vm: GameViewModel, sealed: Set<String>) {
    val boost = vm.sealBoost(sealed)
    val missing = vm.sealMissing(sealed)
    val max = com.islandsurvival.app.domain.SealBonus.MAX_ALL_HEAVY
    val text = when {
        sealed.isEmpty() -> tr("封印 App 可以拿封印加成：經驗和金幣最多 +$max%", "Seal apps for a seal bonus: up to +$max% XP and coins")
        boost.none && vm.heavyApps.isNotEmpty() -> tr("封印的 App 這週都沒在用，沒有封印加成。封印 ${missing.joinToString("、")} 就是 +$max%", "You haven’t used these apps this week, so no seal bonus. Seal ${missing.joinToString(", ")} for +$max%")
        boost.allHeavy -> tr("${boost.label}！完成時經驗和金幣都提升", "${boost.label}! More XP and coins when you finish")
        missing.isNotEmpty() -> boost.label + tr("。再封印 ${missing.joinToString("、")} 就是 +$max%", ". Seal ${missing.joinToString(", ")} too for +$max%")
        boost.none -> tr("開啟「使用情況存取」才有封印加成（要確認你沒有偷用）", "Turn on usage access for a seal bonus (to check you kept away)")
        else -> boost.label + tr("（開啟使用情況存取，封印你最常用的 App 可到 +$max%）", " (turn on usage access: sealing your most-used apps gives up to +$max%)")
    }
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        fontWeight = if (boost.none) null else androidx.compose.ui.text.font.FontWeight.Bold,
        color = if (boost.none) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary,
        modifier = Modifier.testTag("seal-bonus"),
    )
}
