package com.islandrebirth.app.ui

import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.ButtonDefaults
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.Alignment
import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.selection.toggleable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.islandrebirth.app.BuildConfigInfo
import com.islandrebirth.app.domain.DailyRules

/** Settings tab: daily goal, block mode, permissions, privacy, data. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsTab(vm: GameViewModel, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val blocked by vm.blockedApps.collectAsStateWithLifecycle()
    val player by vm.player.collectAsStateWithLifecycle()
    var confirmClear by remember { mutableStateOf(false) }
    val success = LocalGameTokens.current.success
    val error = MaterialTheme.colorScheme.error

    LazyColumn(
        modifier.fillMaxSize().testTag("settings-list"),
        contentPadding = PaddingValues(start = Spacing.lg, end = Spacing.lg, bottom = Spacing.xl),
        verticalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        item { ScreenHeader("設定", modifier = Modifier.bleed(Spacing.lg)) }

        item(key = "appearance") {
            AppCard {
                SectionTitle("外觀與音效")
                ListRow(
                    title = "音效",
                    supporting = if (vm.soundOn) "專注、獎勵、建造時播放音效（跟隨媒體音量）" else "已關閉",
                    modifier = Modifier
                        .toggleable(value = vm.soundOn, onValueChange = vm::updateSound, role = Role.Switch)
                        .testTag("sound-toggle"),
                    trailing = { Switch(checked = vm.soundOn, onCheckedChange = null) },
                )
                if (dynamicColorAvailable) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    ListRow(
                        title = "動態配色（Material You）",
                        supporting = if (vm.dynamicColor) "跟隨桌布的顏色" else "使用孤島重生的琥珀色系",
                        modifier = Modifier
                            .toggleable(value = vm.dynamicColor, onValueChange = vm::updateDynamicColor, role = Role.Switch)
                            .testTag("dynamic-color"),
                        trailing = { Switch(checked = vm.dynamicColor, onCheckedChange = null) },
                    )
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Text("主題配色", style = MaterialTheme.typography.bodyLarge)
                HelpText(
                    if (vm.dynamicColor && dynamicColorAvailable) "選一個配色就會關掉動態配色" else "目前：${vm.palette.label}",
                )
                PalettePicker(
                    selected = vm.palette.takeUnless { vm.dynamicColor && dynamicColorAvailable },
                    onSelect = vm::selectPalette,
                )
            }
        }

        item(key = "sleep") {
            AppCard(Modifier.testTag("sleep-settings")) {
                SectionTitle("睡眠模式") {
                    androidx.compose.material3.Switch(
                        checked = vm.sleepEnabled,
                        onCheckedChange = vm::toggleSleep,
                        modifier = Modifier.testTag("sleep-switch"),
                    )
                }
                HelpText("睡眠時間內打開任何 App 都會被擋下（電話、鬧鐘、桌面和設定可以用）。整晚沒開 App，隔天簽到領金幣；中途開了也不扣分。需要開啟「封鎖模式」的無障礙服務。")
                SleepTimeRow("睡覺", vm.sleepStart, onMinus = { vm.adjustSleep(true, -30) }, onPlus = { vm.adjustSleep(true, 30) })
                SleepTimeRow("起床", vm.sleepEnd, onMinus = { vm.adjustSleep(false, -30) }, onPlus = { vm.adjustSleep(false, 30) })
                val hours = com.islandrebirth.app.domain.SleepRules.durationMinutes(vm.sleepStart, vm.sleepEnd) / 60.0
                Text(
                    "共 ${"%.1f".format(hours)} 小時・整晚不開 App 隔天可以領金幣，睡得越久、連續越多晚，獎勵越多",
                    style = MaterialTheme.typography.bodyMedium,
                )
                if (vm.sleepEnabled && !vm.blockerEnabled) {
                    HelpText("封鎖模式還沒開啟，睡眠模式擋不了 App。請到下方開啟。", color = error)
                }
            }
        }

        item(key = "diamonds") {
            AppCard {
                SectionTitle("商店") { StatPill(Badge.DIAMOND, "${player?.diamonds ?: 0}", "鑽石") }
                HelpText("道具、建築、鑽石建築、鑽石方案和島主月卡。測試版付款用確認視窗代替，不會扣款。")
                Button(
                    onClick = { vm.openShop() },
                    modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget).testTag("open-diamond-shop"),
                ) { Text("前往商店") }
            }
        }

        item(key = "goal") {
            AppCard {
                SectionTitle("每日目標")
                val goal = vm.daily?.goal ?: DailyRules.DEFAULT_GOAL
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    DailyRules.GOAL_OPTIONS.forEach { m ->
                        ToggleButton(
                            checked = goal == m,
                            onCheckedChange = { vm.setDailyGoal(m) },
                            modifier = Modifier.heightIn(min = TouchTarget),
                        ) { Text("$m 分") }
                    }
                }
                HelpText("超過目標後收益會變少，分散到每天比一次刷很久划算。")
            }
        }

        item(key = "blocking") {
            AppCard {
                SectionTitle("封鎖與監測")
                ListRow(
                    title = "封鎖模式（無障礙）",
                    supporting = if (vm.blockerEnabled) "已開啟" else "未開啟：封印的 App 仍打得開",
                    glyph = Glyph.SHIELD,
                    glyphTint = if (vm.blockerEnabled) success else error,
                    trailing = {
                        TextButton(onClick = { context.startActivity(vm.blockerSettingsIntent()) }, modifier = Modifier.heightIn(min = TouchTarget)) {
                            Text(if (vm.blockerEnabled) "管理" else "開啟")
                        }
                    },
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                ListRow(
                    title = "使用情況存取",
                    supporting = if (vm.hasUsageAccess) "已授權：沒開封鎖時用來檢查違規" else "未授權：不偵測、不扣 HP",
                    glyph = Glyph.EYE,
                    glyphTint = if (vm.hasUsageAccess) success else MaterialTheme.colorScheme.onSurfaceVariant,
                    trailing = {
                        TextButton(onClick = { context.startActivity(vm.usageSettingsIntent()) }, modifier = Modifier.heightIn(min = TouchTarget)) {
                            Text(if (vm.hasUsageAccess) "管理" else "開啟")
                        }
                    },
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                ListRow(
                    title = "完成提醒通知",
                    supporting = if (vm.canNotify) "已開啟" else "未開啟",
                    glyph = Glyph.BELL,
                    glyphTint = if (vm.canNotify) success else MaterialTheme.colorScheme.onSurfaceVariant,
                    trailing = {
                        TextButton(onClick = {
                            context.startActivity(
                                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                                    .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                            )
                        }, modifier = Modifier.heightIn(min = TouchTarget)) { Text("管理") }
                    },
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                ListRow(
                    title = "封印的 App",
                    supporting = if (blocked.isEmpty()) "尚未選擇" else "${blocked.size} 個：" + blocked.joinToString("、") { it.label },
                    glyph = Glyph.LOCK,
                    trailing = {
                        TextButton(onClick = { vm.route = Route.AppPicker(Tab.SETTINGS) }, modifier = Modifier.heightIn(min = TouchTarget)) { Text("選擇") }
                    },
                )
                HelpText("Android 13 以上若開關按不下去，到 App 資訊 → 右上角選單 → 允許受限制的設定。")
                TextButton(onClick = { context.startActivity(vm.appInfoIntent()) }, modifier = Modifier.heightIn(min = TouchTarget)) {
                    Text("打開孤島重生的 App 資訊")
                }
            }
        }

        item(key = "privacy") {
            AppCard {
                SectionTitle("隱私")
                HelpText("這個 App 沒有網路權限，所有資料只存在你的手機。")
                HelpText("封鎖模式與使用情況存取只知道「哪個 App 在前景」與時間，不讀取內容、訊息、密碼或畫面。")
                HelpText("解除安裝，或使用下方的「清除所有資料」即可刪除全部資料。")
            }
        }

        item(key = "dev") {
            AppCard {
                SectionTitle("測試工具")
                ListRow(
                    title = "允許 1 分鐘專注",
                    supporting = "方便試玩完整流程；結算頁也會顯示偵測診斷",
                    modifier = Modifier.toggleable(
                        value = vm.shortSessions,
                        onValueChange = vm::updateShortSessions,
                        role = Role.Switch,
                    ),
                    trailing = { Switch(checked = vm.shortSessions, onCheckedChange = null) },
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                val current = player?.let { com.islandrebirth.app.domain.Progression.levelFor(it.xp) } ?: 1
                var level by remember(current) { mutableIntStateOf(current) }
                Text("自由設定等級", style = MaterialTheme.typography.bodyLarge)
                HelpText("直接跳到指定等級（目前 Lv$current），方便試玩高等級的建築和道具。")
                Row(verticalAlignment = Alignment.CenterVertically) {
                    QuantityStepper(level, { level = it }, 1..com.islandrebirth.app.domain.Progression.MAX_LEVEL, tag = "level")
                    Spacer(Modifier.weight(1f))
                    FilledTonalButton(
                        onClick = { vm.setLevel(level) },
                        enabled = level != current,
                        shapes = ButtonDefaults.shapes(),
                        modifier = Modifier.heightIn(min = TouchTarget).testTag("apply-level"),
                    ) { Text("套用") }
                }
            }
        }

        item(key = "data") {
            AppCard {
                SectionTitle("資料")
                OutlinedButton(
                    onClick = { confirmClear = true },
                    modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget),
                ) {
                    GlyphIcon(Glyph.TRASH, contentDescription = null, size = IconSize.md, tint = error)
                    Spacer(Modifier.width(Spacing.sm))
                    Text("清除所有資料", color = error)
                }
                HelpText("版本 ${BuildConfigInfo.versionName(context)}")
            }
        }
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("清除所有資料？") },
            text = { Text("島嶼、領土、等級、金幣、收藏、紀錄與封印清單都會被刪除，無法復原。") },
            confirmButton = {
                TextButton(onClick = { confirmClear = false; vm.clearAllData() }, modifier = Modifier.heightIn(min = TouchTarget)) {
                    Text("清除", color = error)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }, modifier = Modifier.heightIn(min = TouchTarget)) { Text("取消") }
            },
        )
    }
}


@Composable
private fun SleepTimeRow(label: String, minutes: Int, onMinus: () -> Unit, onPlus: () -> Unit) {
    androidx.compose.foundation.layout.Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        androidx.compose.material3.FilledTonalIconButton(onClick = onMinus) { GlyphIcon(Glyph.MINUS, contentDescription = "提早 30 分鐘") }
        Text(
            com.islandrebirth.app.domain.SleepRules.format(minutes),
            style = MaterialTheme.typography.headlineSmall,
            modifier = Modifier.padding(horizontal = Spacing.md),
        )
        androidx.compose.material3.FilledTonalIconButton(onClick = onPlus) { GlyphIcon(Glyph.PLUS, contentDescription = "延後 30 分鐘") }
    }
}

/** Colour theme swatches: each shows the theme's primary, secondary and tertiary colours. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PalettePicker(selected: ThemePalette?, onSelect: (ThemePalette) -> Unit) {
    val dark = isSystemInDarkTheme()
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
        verticalArrangement = Arrangement.spacedBy(Spacing.md),
        modifier = Modifier.fillMaxWidth().selectableGroup(),
    ) {
        ThemePalette.entries.forEach { p ->
            val scheme = p.scheme(dark)
            val isSelected = p == selected
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .width(64.dp)
                    .clip(MaterialTheme.shapes.medium)
                    .selectable(selected = isSelected, onClick = { onSelect(p) }, role = Role.RadioButton)
                    .padding(vertical = Spacing.xs)
                    .testTag("palette-${p.name}"),
            ) {
                Box(
                    Modifier
                        .size(52.dp)
                        .clip(if (isSelected) MaterialTheme.shapes.large else CircleShape)
                        .background(scheme.primaryContainer)
                        .border(
                            width = if (isSelected) 3.dp else 1.dp,
                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                            shape = if (isSelected) MaterialTheme.shapes.large else CircleShape,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(Modifier.size(30.dp).clip(CircleShape)) {
                        Box(Modifier.fillMaxWidth().weight(1f).background(scheme.primary))
                        Row(Modifier.fillMaxWidth().weight(1f)) {
                            Box(Modifier.fillMaxSize().weight(1f).background(scheme.secondary))
                            Box(Modifier.fillMaxSize().weight(1f).background(scheme.tertiary))
                        }
                    }
                    if (isSelected) {
                        Box(
                            Modifier.align(Alignment.BottomEnd).size(20.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary),
                            contentAlignment = Alignment.Center,
                        ) { GlyphIcon(Glyph.CHECK, contentDescription = null, size = 14.dp, tint = MaterialTheme.colorScheme.onPrimary) }
                    }
                }
                Spacer(Modifier.height(Spacing.xs))
                Text(
                    p.label,
                    style = if (isSelected) MaterialTheme.typography.labelLargeEmphasized else MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                )
            }
        }
    }
}
