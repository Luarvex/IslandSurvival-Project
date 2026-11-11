package com.islandsurvival.app.ui

import androidx.compose.material3.FilledTonalButton
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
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
import androidx.activity.compose.BackHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.selection.toggleable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.islandsurvival.app.BuildConfigInfo
import com.islandsurvival.app.domain.DailyRules

/**
 * The 設定 page, opened from the 設定 button on 我的: focus and sealing, sleep, reminders,
 * appearance, saves, about. The player's own pages (信箱, 帳號, 我的島, 好友) are listed on 我的
 * and open here too, one page each.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsTab(vm: GameViewModel, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val blocked by vm.blockedApps.collectAsStateWithLifecycle()
    val player by vm.player.collectAsStateWithLifecycle()
    var confirmClear by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf(false) }
    var reporting by remember { mutableStateOf(false) }
    // Kept in the view model so the open page survives a trip to the app picker.
    var section by vm::settingsSection
    // Hidden sections (update, test tools) close their page when they go away.
    if (section == SettingsSection.DEV && !vm.devTools) section = null
    if (section == SettingsSection.ADMIN && !vm.role.canAnnounce) section = null
    BackHandler(enabled = section != null) { section = null }
    BackHandler(enabled = section == null && vm.settingsOpen) { vm.settingsOpen = false }
    val success = LocalGameTokens.current.success
    val error = MaterialTheme.colorScheme.error

    LazyColumn(
        modifier.fillMaxSize().testTag("settings-list"),
        contentPadding = PaddingValues(start = Spacing.lg, end = Spacing.lg, bottom = Spacing.xl),
        verticalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        item(key = "header-${section?.name}") {
            val open = section
            if (open == null) {
                ScreenHeader("設定", onBack = { vm.settingsOpen = false }, modifier = Modifier.bleed(Spacing.lg).testTag("settings-close"))
            } else {
                ScreenHeader(open.title, onBack = { section = null }, modifier = Modifier.bleed(Spacing.lg).testTag("settings-back"))
            }
        }

        if (section == null) item(key = "categories") {
            // Grouped tiles with consistent circular icons in the theme's primary tone.
            Column(Modifier.testTag("settings-categories"), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
                // The player's own pages are on 我的.
                val visible = SettingsSection.entries.filter {
                    it.group != SettingsGroup.YOU &&
                        (it != SettingsSection.DEV || vm.devTools) && (it != SettingsSection.ADMIN || vm.role.canAnnounce)
                }
                SettingsGroup.entries.forEach { group ->
                    val cats = visible.filter { it.group == group }
                    if (cats.isEmpty()) return@forEach
                    ExpressiveListGroup(group.title) {
                        cats.forEachIndexed { i, cat ->
                            val (summary, warn) = categorySummary(cat, vm, blocked.size, context)
                            Item(
                                title = cat.title,
                                supporting = summary,
                                glyph = cat.glyph,
                                first = i == 0,
                                last = i == cats.lastIndex,
                                attention = warn,
                                modifier = Modifier.testTag("settings-cat-${cat.name}"),
                                onClick = { section = cat },
                            )
                        }
                    }
                }
            }
        }

        if (section == SettingsSection.INBOX) item(key = "inbox") { InboxCard(vm) }
        if (section == SettingsSection.ACCOUNT) item(key = "account") { AccountCard(vm) }

        if (section == SettingsSection.FRIENDS) item(key = "friends") {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) { FriendsCard(vm, onSignIn = { section = SettingsSection.ACCOUNT }) }
        }

        if (section == SettingsSection.ISLAND) item(key = "avatar") { AvatarCard(vm) }
        if (section == SettingsSection.ISLAND) item(key = "island") {
            AppCard(Modifier.testTag("island-settings")) {
                SectionTitle("我的島")
                ListRow(
                    title = vm.shownIslandName,
                    supporting = "島的名字",
                    glyph = Glyph.ISLAND,
                    trailing = {
                        TextButton(onClick = { renaming = true }, modifier = Modifier.heightIn(min = TouchTarget).testTag("rename-island")) { Text("改名") }
                    },
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Text("故事回顧", style = MaterialTheme.typography.bodyLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    vm.unlockedStories().forEach { ch ->
                        FilledTonalButton(
                            onClick = { vm.replayStory(ch) },
                            shapes = ButtonDefaults.shapes(),
                            modifier = Modifier.heightIn(min = TouchTarget).testTag("story-${ch.name}"),
                        ) { Text(ch.title) }
                    }
                }
                HelpText("升級時會解鎖新章節")
                OutlinedButton(
                    onClick = { vm.startTutorial(force = true) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget).testTag("replay-tutorial"),
                ) { Text("重看新手教學") }
            }
        }

        if (section == SettingsSection.FOCUS) item(key = "focus") {
            AppCard(Modifier.testTag("focus-settings")) {
                SectionTitle("專注")
                Text("每日目標", style = MaterialTheme.typography.bodyLarge)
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
                HelpText("超過目標後收益遞減")
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                ListRow(
                    title = "封印的 App",
                    supporting = if (blocked.isEmpty()) "尚未選擇" else "${blocked.size} 個：" + blocked.joinToString("、") { it.label },
                    glyph = Glyph.LOCK,
                    trailing = {
                        TextButton(onClick = { vm.route = Route.AppPicker(Tab.SETTINGS) }, modifier = Modifier.heightIn(min = TouchTarget)) { Text("選擇") }
                    },
                )
            }
        }

        if (section == SettingsSection.PERMISSIONS) item(key = "permissions") {
            AppCard {
                SectionTitle("權限")
                BlockerSetupContent(vm)
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                ListRow(
                    title = "通知",
                    supporting = if (vm.canNotify) "已開啟：專注完成和提醒會跳通知" else "未開啟：專注完成和提醒不會跳通知",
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
            }
        }

        if (section == SettingsSection.SLEEP) item(key = "sleep") {
            AppCard(Modifier.testTag("sleep-settings")) {
                SectionTitle("睡眠模式") {
                    androidx.compose.material3.Switch(
                        checked = vm.sleepEnabled,
                        onCheckedChange = vm::toggleSleep,
                        modifier = Modifier.testTag("sleep-switch"),
                    )
                }
                HelpText("睡覺時擋下 App（電話、鬧鐘除外），整晚沒開隔天領金幣")
                SleepTimeRow("睡覺", vm.sleepStart, onMinus = { vm.adjustSleep(true, -30) }, onPlus = { vm.adjustSleep(true, 30) })
                SleepTimeRow("起床", vm.sleepEnd, onMinus = { vm.adjustSleep(false, -30) }, onPlus = { vm.adjustSleep(false, 30) })
                val hours = com.islandsurvival.app.domain.SleepRules.durationMinutes(vm.sleepStart, vm.sleepEnd) / 60.0
                Text("共 ${"%.1f".format(hours)} 小時", style = MaterialTheme.typography.bodyMedium)
                if (vm.sleepEnabled && !vm.blockerEnabled) {
                    HelpText("封印守護還沒設定好，到「設定 → 權限」開啟", color = error)
                }
            }
        }

        if (section == SettingsSection.REMINDERS) item(key = "reminders") {
            AppCard(Modifier.testTag("reminder-settings")) {
                SectionTitle("提醒")
                ListRow(
                    title = "飢餓提醒",
                    supporting = if (vm.hungerReminder) "島嶼挨餓、快撐不住時通知你" else "已關閉",
                    glyph = Glyph.BELL,
                    modifier = Modifier
                        .toggleable(value = vm.hungerReminder, onValueChange = vm::updateHungerReminder, role = Role.Switch)
                        .testTag("hunger-reminder"),
                    trailing = { Switch(checked = vm.hungerReminder, onCheckedChange = null) },
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                ListRow(
                    title = "晚間提醒",
                    supporting = if (vm.eveningReminder) "還沒達成今天的目標時，提醒你還差多少" else "已關閉",
                    glyph = Glyph.CALENDAR,
                    modifier = Modifier
                        .toggleable(value = vm.eveningReminder, onValueChange = vm::updateEveningReminder, role = Role.Switch)
                        .testTag("evening-reminder"),
                    trailing = { Switch(checked = vm.eveningReminder, onCheckedChange = null) },
                )
                if (vm.eveningReminder) {
                    SleepTimeRow("提醒時間", vm.eveningMinute, onMinus = { vm.adjustEvening(-30) }, onPlus = { vm.adjustEvening(30) })
                }
                if (!vm.canNotify) HelpText("通知還沒開啟，到「設定 → 權限」開啟", color = error)
            }
        }

        if (section == SettingsSection.APPEARANCE) item(key = "appearance") {
            AppCard {
                SectionTitle("外觀與音效")
                ListRow(
                    title = "背景音樂",
                    supporting = if (vm.musicOn) "8-bit 背景音樂，島嶼、夜晚、專注、商店各有曲子（跟隨媒體音量；正在播放其他音樂時不會打斷）" else "已關閉",
                    modifier = Modifier
                        .toggleable(value = vm.musicOn, onValueChange = vm::updateMusic, role = Role.Switch)
                        .testTag("music-toggle"),
                    trailing = { Switch(checked = vm.musicOn, onCheckedChange = null) },
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                ListRow(
                    title = "音效",
                    supporting = if (vm.soundOn) "按鈕、專注、獎勵、建造時的 8-bit 音效（跟隨媒體音量）" else "已關閉",
                    modifier = Modifier
                        .toggleable(value = vm.soundOn, onValueChange = vm::updateSound, role = Role.Switch)
                        .testTag("sound-toggle"),
                    trailing = { Switch(checked = vm.soundOn, onCheckedChange = null) },
                )
                if (dynamicColorAvailable) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    ListRow(
                        title = "動態配色（Material You）",
                        supporting = if (vm.dynamicColor) "跟隨桌布的顏色" else "使用孤島求生的琥珀色系",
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

        if (section == SettingsSection.DATA) item(key = "data") {
            AppCard {
                SectionTitle("存檔")
                HelpText("每 5 分鐘和離開 App 時自動存檔；登入後會上傳到雲端，換手機時用 Google 登入，島會從雲端回來")
                val savedAt = if (vm.lastAutoSave > 0) {
                    java.text.SimpleDateFormat("M/d HH:mm", java.util.Locale.TAIWAN).format(java.util.Date(vm.lastAutoSave))
                } else {
                    "還沒存過"
                }
                Text("上次自動存檔：$savedAt", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.testTag("autosave-time"))
                if (vm.cloudSignedIn) {
                    HelpText(
                        if (vm.uploadPending) "雲端：等待網路，連上後會自動上傳" else "雲端：已是最新",
                        modifier = Modifier.testTag("autosave-cloud"),
                    )
                }
                OutlinedButton(
                    onClick = { confirmClear = true },
                    modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget),
                ) {
                    GlyphIcon(Glyph.TRASH, contentDescription = null, size = IconSize.md, tint = error)
                    Spacer(Modifier.width(Spacing.sm))
                    Text("清除所有資料", color = error)
                }
            }
        }

        // About: checking for a new version comes first (test builds), then privacy and the version.
        // Google Play installs update through Play (there is no other updater).
        if (section == SettingsSection.ABOUT && vm.fromPlay) item(key = "play-update") { PlayUpdateCard(vm) }
        if (section == SettingsSection.ABOUT) item(key = "about") {
            AppCard {
                SectionTitle("隱私與版本")
                HelpText(
                    "不登入就只會傳匿名的閃退紀錄（可關閉）；登入後另外備份存檔。封印守護不讀畫面內容。",
                )
                androidx.compose.foundation.layout.Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("自動傳送閃退紀錄", style = MaterialTheme.typography.bodyLarge)
                        HelpText("匿名：只有版本、手機型號和錯誤內容")
                    }
                    Switch(checked = vm.crashUpload, onCheckedChange = vm::updateCrashUpload, modifier = Modifier.testTag("crash-upload"))
                }
                val privacy = com.islandsurvival.app.BuildConfig.PRIVACY_URL
                if (privacy.isNotBlank()) {
                    OutlinedButton(
                        onClick = {
                            runCatching {
                                context.startActivity(
                                    android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(privacy))
                                        .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK),
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget).testTag("privacy-policy"),
                    ) { Text("隱私權政策") }
                }
                OutlinedButton(
                    onClick = { reporting = true },
                    modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget).testTag("report-problem"),
                ) { Text("回報問題") }
                Text(
                    "版本 ${BuildConfigInfo.versionName(context)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .padding(vertical = Spacing.xs)
                        .testTag("version"),
                )
                // The signing certificate of this copy: Google sign-in needs it registered in
                // Google Cloud (a Google Play copy is signed with Play's key). Long-press to copy.
                val sha1 = remember { com.islandsurvival.app.platform.AppSignature.sha1(context) }
                if (sha1 != null) {
                    androidx.compose.foundation.text.selection.SelectionContainer {
                        Text(
                            "App 簽章 SHA-1：$sha1",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.testTag("app-sha1"),
                        )
                    }
                }
            }
        }

        if (section == SettingsSection.ADMIN) item(key = "admin") { AdminCard(vm) }

        if (section == SettingsSection.DEV) item(key = "dev") {
            AppCard(Modifier.testTag("dev-tools")) {
                SectionTitle("測試工具")
                HelpText("只有管理員看得到")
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
                // Skip a session: settled as if it had just been completed.
                var skipMinutes by remember { mutableIntStateOf(25) }
                Text("跳過專注", style = MaterialTheme.typography.bodyLarge)
                HelpText("設定時間，直接當作已經完成一場這麼長的專注來結算")
                Row(verticalAlignment = Alignment.CenterVertically) {
                    QuantityStepper(skipMinutes, { skipMinutes = it }, 1..com.islandsurvival.app.domain.FocusRules.MAX_MINUTES, tag = "skip-minutes")
                    Spacer(Modifier.weight(1f))
                    FilledTonalButton(
                        onClick = { vm.devSkipFocus(skipMinutes) },
                        shapes = ButtonDefaults.shapes(),
                        modifier = Modifier.heightIn(min = TouchTarget).testTag("skip-focus"),
                    ) { Text("直接完成") }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                val current = player?.let { com.islandsurvival.app.domain.Progression.levelFor(it.xp) } ?: 1
                var level by remember(current) { mutableIntStateOf(current) }
                Text("自由設定等級", style = MaterialTheme.typography.bodyLarge)
                HelpText("目前 Lv$current")
                Row(verticalAlignment = Alignment.CenterVertically) {
                    QuantityStepper(level, { level = it }, 1..com.islandsurvival.app.domain.Progression.MAX_LEVEL, tag = "level")
                    Spacer(Modifier.weight(1f))
                    FilledTonalButton(
                        onClick = { vm.setLevel(level) },
                        enabled = level != current,
                        shapes = ButtonDefaults.shapes(),
                        modifier = Modifier.heightIn(min = TouchTarget).testTag("apply-level"),
                    ) { Text("套用") }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                // Listen to the music and sounds. The preview stops when this page closes.
                androidx.compose.runtime.DisposableEffect(Unit) { onDispose { vm.previewMusic(null) } }
                Text("試聽音樂", style = MaterialTheme.typography.bodyLarge)
                HelpText(
                    vm.previewTrack?.let { "正在播放：${it.label}（背景音樂關閉時也會播）" }
                        ?: "點一首直接播放；離開這一頁就回到原本的音樂",
                )
                @OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
                androidx.compose.foundation.layout.FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                    verticalArrangement = Arrangement.spacedBy(Spacing.xs),
                ) {
                    com.islandsurvival.app.platform.Bgm.entries.forEach { t ->
                        androidx.compose.material3.FilterChip(
                            selected = vm.previewTrack == t,
                            onClick = { vm.previewMusic(if (vm.previewTrack == t) null else t) },
                            label = { Text(t.label) },
                            modifier = Modifier.heightIn(min = TouchTarget).testTag("music-preview-${t.name}"),
                        )
                    }
                    if (vm.previewTrack != null) {
                        androidx.compose.material3.AssistChip(
                            onClick = { vm.previewMusic(null) },
                            label = { Text("停止") },
                            modifier = Modifier.heightIn(min = TouchTarget).testTag("music-preview-stop"),
                        )
                    }
                }
                Text("試聽音效", style = MaterialTheme.typography.bodyLarge)
                HelpText(if (vm.soundOn) "點一下播放" else "「音效」關閉中，要先打開才聽得到")
                @OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
                androidx.compose.foundation.layout.FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                    verticalArrangement = Arrangement.spacedBy(Spacing.xs),
                ) {
                    com.islandsurvival.app.platform.Sfx.entries.forEach { fx ->
                        androidx.compose.material3.AssistChip(
                            onClick = { vm.previewSound(fx) },
                            label = { Text(fx.label) },
                            modifier = Modifier.heightIn(min = TouchTarget).testTag("sfx-preview-${fx.name}"),
                        )
                    }
                }
            }
        }
    }

    if (reporting) ReportProblemDialog { reporting = false }

    if (renaming) {
        var name by remember { mutableStateOf(vm.islandName) }
        AlertDialog(
            modifier = Modifier.buttonSounds(),
            onDismissRequest = { renaming = false },
            title = { Text("幫島改名") },
            text = {
                androidx.compose.material3.OutlinedTextField(
                    value = name,
                    onValueChange = { if (it.length <= com.islandsurvival.app.domain.IslandName.MAX_LENGTH + 4) name = it },
                    singleLine = true,
                    placeholder = { Text(com.islandsurvival.app.domain.IslandName.DEFAULT) },
                    label = { Text("最多 ${com.islandsurvival.app.domain.IslandName.MAX_LENGTH} 個字") },
                    modifier = Modifier.testTag("rename-field"),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = { if (vm.renameIsland(name)) renaming = false },
                    modifier = Modifier.heightIn(min = TouchTarget).testTag("rename-save"),
                ) { Text("儲存") }
            },
            dismissButton = {
                TextButton(onClick = { renaming = false }, modifier = Modifier.heightIn(min = TouchTarget)) { Text("取消") }
            },
        )
    }

    if (confirmClear) {
        AlertDialog(
            modifier = Modifier.buttonSounds(),
            onDismissRequest = { confirmClear = false },
            title = { Text("清除所有資料？") },
            text = { Text("這支手機上的所有遊戲資料都會刪除，無法復原。") },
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


/** How the settings home page groups its categories. */
enum class SettingsGroup(val title: String) {
    YOU("你和你的島"),
    FOCUS("專注與封印"),
    APP("App"),
    MORE("進階"),
}

/** The categories on the settings page; each opens its own page. */
enum class SettingsSection(val title: String, val glyph: Glyph, val group: SettingsGroup) {
    INBOX("信箱", Glyph.MAIL, SettingsGroup.YOU),
    ACCOUNT("帳號與雲端存檔", Glyph.VERIFIED, SettingsGroup.YOU),
    ISLAND("我的島", Glyph.ISLAND, SettingsGroup.YOU),
    FRIENDS("好友", Glyph.PEOPLE, SettingsGroup.YOU),
    FOCUS("專注", Glyph.HOURGLASS, SettingsGroup.FOCUS),
    PERMISSIONS("權限", Glyph.SHIELD, SettingsGroup.FOCUS),
    SLEEP("睡眠模式", Glyph.CALENDAR, SettingsGroup.FOCUS),
    REMINDERS("提醒", Glyph.BELL, SettingsGroup.FOCUS),
    APPEARANCE("外觀與音效", Glyph.EYE, SettingsGroup.APP),
    DATA("存檔", Glyph.CHEST, SettingsGroup.APP),
    ABOUT("關於", Glyph.GEAR, SettingsGroup.APP),
    ADMIN("管理員", Glyph.SHIELD, SettingsGroup.MORE),
    DEV("測試工具", Glyph.HAMMER, SettingsGroup.MORE),
    ;

}

/** One line under each category, and whether it needs attention. */
internal fun categorySummary(cat: SettingsSection, vm: GameViewModel, sealed: Int, context: android.content.Context): Pair<String, Boolean> =
    when (cat) {
        SettingsSection.INBOX -> com.islandsurvival.app.domain.Inbox.unread(vm.inbox).let { n ->
            (if (n > 0) "$n 則未讀" else "公告和提醒，最多保留 ${com.islandsurvival.app.domain.Inbox.MAX} 則") to (n > 0)
        }
        SettingsSection.ACCOUNT -> when {
            !vm.cloudConfigured -> "雲端功能尚未設定" to false
            vm.cloudSignedIn -> "已登入，島嶼會備份到雲端" to false
            else -> "還沒登入" to false
        }
        SettingsSection.ISLAND -> "${vm.shownIslandName}・改名、故事回顧、新手教學" to false
        SettingsSection.FRIENDS -> when {
            !vm.cloudSignedIn -> "登入後就能加好友" to false
            vm.friends.any { it.incoming } -> "有 ${vm.friends.count { it.incoming }} 個好友邀請" to true
            else -> "參觀、送禮" + (vm.friends.count { it.accepted }.takeIf { it > 0 }?.let { "・$it 位好友" } ?: "") to false
        }
        SettingsSection.FOCUS -> "每日目標 ${vm.daily?.goal ?: DailyRules.DEFAULT_GOAL} 分・" +
            (if (sealed == 0) "還沒選封印的 App" else "封印 $sealed 個 App") to false
        SettingsSection.PERMISSIONS ->
            if (vm.blockerEnabled && vm.canNotify) "封印守護與通知都已開啟" to false
            else "還有權限沒開，封印或通知可能無法運作" to true
        SettingsSection.SLEEP -> (if (vm.sleepEnabled) "已開啟" else "已關閉") to (vm.sleepEnabled && !vm.blockerEnabled)
        SettingsSection.REMINDERS -> listOfNotNull(
            "飢餓提醒".takeIf { vm.hungerReminder },
            "晚間提醒".takeIf { vm.eveningReminder },
        ).let { if (it.isEmpty()) "都已關閉" else it.joinToString("、") + "開啟中" } to false
        SettingsSection.APPEARANCE -> (if (vm.musicOn) "音樂開" else "音樂關") + "・" + (if (vm.soundOn) "音效開" else "音效關") + "・配色" to false
        SettingsSection.DATA -> (if (vm.uploadPending && vm.cloudSignedIn) "有存檔等待上傳" else "自動存檔、清除資料") to false
        SettingsSection.ABOUT -> when {
            vm.playUpdateDownloaded -> "新版本已下載，點這裡重新啟動" to true
            vm.playAvailable > 0 -> "Google Play 上有新版本" to true
            else -> (if (vm.fromPlay) "檢查更新・" else "") + "隱私・版本 ${BuildConfigInfo.versionName(context)}" to false
        }
        SettingsSection.DEV -> "1 分鐘專注、跳過專注、自由設定等級、試聽音樂" to false
        SettingsSection.ADMIN -> "發布公告" to false
    }

@Composable
private fun SleepTimeRow(label: String, minutes: Int, onMinus: () -> Unit, onPlus: () -> Unit) {
    androidx.compose.foundation.layout.Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        androidx.compose.material3.FilledTonalIconButton(onClick = onMinus) { GlyphIcon(Glyph.MINUS, contentDescription = "提早 30 分鐘") }
        Text(
            com.islandsurvival.app.domain.SleepRules.format(minutes),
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

/** 回報問題: what happened, plus the phone and the last crash, shared to an app the player picks. */
@Composable
private fun ReportProblemDialog(onClose: () -> Unit) {
    val context = LocalContext.current
    var note by remember { mutableStateOf("") }
    val crashes = remember { com.islandsurvival.app.platform.CrashLog.recent(context).size }
    AlertDialog(
        modifier = Modifier.buttonSounds(),
        onDismissRequest = onClose,
        title = { Text("回報問題") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                HelpText("會附上版本、機型" + (if (crashes > 0) "和最近一次閃退紀錄" else "") + "。")
                androidx.compose.material3.OutlinedTextField(
                    value = note,
                    onValueChange = { note = it.take(1_000) },
                    label = { Text("發生了什麼") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth().testTag("report-note"),
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    runCatching { com.islandsurvival.app.platform.CrashLog.share(context, note) }
                    onClose()
                },
                modifier = Modifier.heightIn(min = TouchTarget).testTag("report-send"),
            ) { Text("傳送") }
        },
        dismissButton = { TextButton(onClick = onClose, modifier = Modifier.heightIn(min = TouchTarget)) { Text("取消") } },
    )
}
