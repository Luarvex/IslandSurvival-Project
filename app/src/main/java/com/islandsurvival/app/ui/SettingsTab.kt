package com.islandsurvival.app.ui

import com.islandsurvival.app.domain.Txt
import com.islandsurvival.app.domain.tr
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
    // Kept in the view model so the open page survives a trip to the app picker.
    var section by vm::settingsSection
    // Hidden sections (update, test tools) close their page when they go away.
    if (section == SettingsSection.DEV && !vm.devTools) section = null
    if (section == SettingsSection.ADMIN && !vm.role.canAnnounce) section = null
    BackHandler(enabled = section != null) { vm.closeSection() }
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
                ScreenHeader(tr("設定", "Settings"), onBack = { vm.settingsOpen = false }, modifier = Modifier.bleed(Spacing.lg).testTag("settings-close"))
            } else {
                ScreenHeader(open.title, onBack = vm::closeSection, modifier = Modifier.bleed(Spacing.lg).testTag("settings-back"))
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
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) { FriendsCard(vm, onSignIn = { vm.openSection(SettingsSection.ACCOUNT) }) }
        }

        if (section == SettingsSection.ISLAND) item(key = "avatar") { AvatarCard(vm) }
        if (section == SettingsSection.ISLAND) item(key = "island") {
            AppCard(Modifier.testTag("island-settings")) {
                SectionTitle(tr("我的島", "My island"))
                ListRow(
                    title = vm.shownIslandName,
                    supporting = tr("島的名字", "Island name"),
                    glyph = Glyph.ISLAND,
                    trailing = {
                        TextButton(onClick = { renaming = true }, modifier = Modifier.heightIn(min = TouchTarget).testTag("rename-island")) { Text(tr("改名", "Rename")) }
                    },
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Text(tr("故事回顧", "Story so far"), style = MaterialTheme.typography.bodyLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    vm.unlockedStories().forEach { ch ->
                        FilledTonalButton(
                            onClick = { vm.replayStory(ch) },
                            shapes = ButtonDefaults.shapes(),
                            modifier = Modifier.heightIn(min = TouchTarget).testTag("story-${ch.name}"),
                        ) { Text(ch.title) }
                    }
                }
                HelpText(tr("升級時會解鎖新章節", "New chapters unlock as you level up"))
                OutlinedButton(
                    onClick = { vm.startTutorial(force = true) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget).testTag("replay-tutorial"),
                ) { Text(tr("重看新手教學", "Replay the tutorial")) }
            }
        }

        if (section == SettingsSection.FOCUS) item(key = "focus") {
            AppCard(Modifier.testTag("focus-settings")) {
                SectionTitle(tr("專注", "Focus"))
                Text(tr("每日目標", "Daily goal"), style = MaterialTheme.typography.bodyLarge)
                val goal = vm.daily?.goal ?: DailyRules.DEFAULT_GOAL
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    DailyRules.GOAL_OPTIONS.forEach { m ->
                        ToggleButton(
                            checked = goal == m,
                            onCheckedChange = { vm.setDailyGoal(m) },
                            modifier = Modifier.heightIn(min = TouchTarget),
                        ) { Text(tr("$m 分", "$m min")) }
                    }
                }
                HelpText(tr("超過目標後收益遞減", "Rewards shrink once you pass your goal"))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                ListRow(
                    title = tr("封印的 App", "Sealed apps"),
                    supporting = if (blocked.isEmpty()) tr("尚未選擇", "None chosen") else tr("${blocked.size} 個：", "${blocked.size}: ") + blocked.joinToString(tr("、", ", ")) { it.label },
                    glyph = Glyph.LOCK,
                    trailing = {
                        TextButton(onClick = { vm.route = Route.AppPicker(Tab.SETTINGS) }, modifier = Modifier.heightIn(min = TouchTarget)) { Text(tr("選擇", "Choose")) }
                    },
                )
            }
        }

        if (section == SettingsSection.PERMISSIONS) item(key = "permissions") {
            AppCard {
                SectionTitle(tr("權限", "Permissions"))
                BlockerSetupContent(vm)
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                ListRow(
                    title = tr("通知", "Notifications"),
                    supporting = if (vm.canNotify) tr("已開啟：專注完成和提醒會跳通知", "On: focus results and reminders show notifications") else tr("未開啟：專注完成和提醒不會跳通知", "Off: focus results and reminders won’t notify you"),
                    glyph = Glyph.BELL,
                    glyphTint = if (vm.canNotify) success else MaterialTheme.colorScheme.onSurfaceVariant,
                    trailing = {
                        TextButton(onClick = {
                            context.startActivity(
                                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                                    .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                            )
                        }, modifier = Modifier.heightIn(min = TouchTarget)) { Text(tr("管理", "Manage")) }
                    },
                )
            }
        }

        if (section == SettingsSection.SLEEP) item(key = "sleep") {
            AppCard(Modifier.testTag("sleep-settings")) {
                SectionTitle(tr("睡眠模式", "Sleep mode")) {
                    androidx.compose.material3.Switch(
                        checked = vm.sleepEnabled,
                        onCheckedChange = vm::toggleSleep,
                        modifier = Modifier.testTag("sleep-switch"),
                    )
                }
                HelpText(tr("睡覺時擋下 App（電話、鬧鐘除外），整晚沒開隔天領金幣", "Blocks apps while you sleep (calls and alarms still work). Stay off them all night to earn coins the next day."))
                SleepTimeRow(tr("睡覺", "Bedtime"), vm.sleepStart, onMinus = { vm.adjustSleep(true, -30) }, onPlus = { vm.adjustSleep(true, 30) })
                SleepTimeRow(tr("起床", "Wake up"), vm.sleepEnd, onMinus = { vm.adjustSleep(false, -30) }, onPlus = { vm.adjustSleep(false, 30) })
                val hours = com.islandsurvival.app.domain.SleepRules.durationMinutes(vm.sleepStart, vm.sleepEnd) / 60.0
                Text(tr("共 ${"%.1f".format(hours)} 小時", "${"%.1f".format(hours)} hours in all"), style = MaterialTheme.typography.bodyMedium)
                if (vm.sleepEnabled && !vm.blockerEnabled) {
                    HelpText(tr("封印守護還沒設定好，到「設定 → 權限」開啟", "The seal guard isn’t set up yet. Turn it on in Settings → Permissions."), color = error)
                }
                // 0.80.11: with 鬧鐘與提醒 the guard only runs at night; without it (Android 15+) it waits all day.
                if (vm.sleepEnabled && vm.blockerEnabled && vm.sleepNeedsAlarms) {
                    HelpText(tr("允許「鬧鐘與提醒」後，白天就不會一直顯示「睡眠模式待命中」通知，睡覺前 10 分鐘才自動開始守護。", "Allow “Alarms & reminders” and the “Sleep mode on standby” notification won’t sit there all day; guarding starts by itself 10 minutes before bedtime."))
                    OutlinedButton(
                        onClick = { runCatching { context.startActivity(com.islandsurvival.app.platform.BedtimeAlarm.permissionIntent(context)) } },
                        modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget).testTag("sleep-allow-alarms"),
                    ) { Text(tr("允許「鬧鐘與提醒」", "Allow “Alarms & reminders”")) }
                }
            }
        }

        if (section == SettingsSection.REMINDERS) item(key = "reminders") {
            AppCard(Modifier.testTag("reminder-settings")) {
                SectionTitle(tr("提醒", "Reminders"))
                ListRow(
                    title = tr("土地貧瘠提醒", "Barren land reminder"),
                    supporting = if (vm.hungerReminder) tr("土地貧瘠、快撐不住時通知你", "Notifies you when the land is barren and about to give out") else tr("已關閉", "Off"),
                    glyph = Glyph.BELL,
                    modifier = Modifier
                        .toggleable(value = vm.hungerReminder, onValueChange = vm::updateHungerReminder, role = Role.Switch)
                        .testTag("hunger-reminder"),
                    trailing = { Switch(checked = vm.hungerReminder, onCheckedChange = null) },
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                ListRow(
                    title = tr("晚間提醒", "Evening reminder"),
                    supporting = if (vm.eveningReminder) tr("還沒達成今天的目標時，提醒你還差多少", "If you haven’t reached today’s goal, tells you how much is left") else tr("已關閉", "Off"),
                    glyph = Glyph.CALENDAR,
                    modifier = Modifier
                        .toggleable(value = vm.eveningReminder, onValueChange = vm::updateEveningReminder, role = Role.Switch)
                        .testTag("evening-reminder"),
                    trailing = { Switch(checked = vm.eveningReminder, onCheckedChange = null) },
                )
                if (vm.eveningReminder) {
                    SleepTimeRow(tr("提醒時間", "Reminder time"), vm.eveningMinute, onMinus = { vm.adjustEvening(-30) }, onPlus = { vm.adjustEvening(30) })
                }
                if (!vm.canNotify) HelpText(tr("通知還沒開啟，到「設定 → 權限」開啟", "Notifications are off. Turn them on in Settings → Permissions."), color = error)
            }
        }

        if (section == SettingsSection.APPEARANCE) item(key = "language") {
            AppCard(Modifier.testTag("language-card")) {
                SectionTitle(tr(tr("語言", "Language"), "Language"))
                HelpText(
                    tr(
                        tr("跟隨系統：手機是繁體中文就用繁體中文，其他語言都用英文。", "System default: Traditional Chinese if your phone uses it, English for every other language."),
                        "System default: Traditional Chinese when the phone is set to it, English otherwise.",
                    ),
                )
                androidx.compose.foundation.layout.Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    com.islandsurvival.app.domain.LanguageChoice.entries.forEach { c ->
                        androidx.compose.material3.FilterChip(
                            selected = vm.language == c,
                            onClick = { vm.updateLanguage(c) },
                            label = { Text(c.label, maxLines = 1) },
                            modifier = Modifier.heightIn(min = TouchTarget).testTag("language-${c.wire}"),
                        )
                    }
                }
            }
        }
        if (section == SettingsSection.APPEARANCE) item(key = "appearance") {
            AppCard {
                SectionTitle(tr("外觀與音效", "Look & sound"))
                ListRow(
                    title = tr("背景音樂", "Background music"),
                    supporting = if (vm.musicOn) tr("8-bit 背景音樂，島嶼、夜晚、專注、商店各有曲子（跟隨媒體音量；正在播放其他音樂時不會打斷）", "8-bit music with tunes for the island, night, focus and the shop (uses media volume; won’t interrupt other music that’s playing)") else tr("已關閉", "Off"),
                    modifier = Modifier
                        .toggleable(value = vm.musicOn, onValueChange = vm::updateMusic, role = Role.Switch)
                        .testTag("music-toggle"),
                    trailing = { Switch(checked = vm.musicOn, onCheckedChange = null) },
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                ListRow(
                    title = tr("音效", "Sound effects"),
                    supporting = if (vm.soundOn) tr("按鈕、專注、獎勵、建造時的 8-bit 音效（跟隨媒體音量）", "8-bit sounds for buttons, focus, rewards and building (uses media volume)") else tr("已關閉", "Off"),
                    modifier = Modifier
                        .toggleable(value = vm.soundOn, onValueChange = vm::updateSound, role = Role.Switch)
                        .testTag("sound-toggle"),
                    trailing = { Switch(checked = vm.soundOn, onCheckedChange = null) },
                )
                if (dynamicColorAvailable) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    ListRow(
                        title = tr("動態配色（Material You）", "Dynamic colour (Material You)"),
                        supporting = if (vm.dynamicColor) tr("跟隨桌布的顏色", "Follows your wallpaper’s colours") else tr("使用孤島求生的琥珀色系", "Uses Island Survival’s amber colours"),
                        modifier = Modifier
                            .toggleable(value = vm.dynamicColor, onValueChange = vm::updateDynamicColor, role = Role.Switch)
                            .testTag("dynamic-color"),
                        trailing = { Switch(checked = vm.dynamicColor, onCheckedChange = null) },
                    )
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Text(tr("主題配色", "Theme"), style = MaterialTheme.typography.bodyLarge)
                HelpText(
                    if (vm.dynamicColor && dynamicColorAvailable) tr("選一個配色就會關掉動態配色", "Picking a theme turns dynamic colour off") else tr("目前：${vm.palette.label}", "Current: ${vm.palette.label}"),
                )
                PalettePicker(
                    selected = vm.palette.takeUnless { vm.dynamicColor && dynamicColorAvailable },
                    onSelect = vm::selectPalette,
                )
            }
        }

        if (section == SettingsSection.APPEARANCE) item(key = "weather") { WeatherSettingsCard(vm) }

        if (section == SettingsSection.DATA) item(key = "data") {
            AppCard {
                SectionTitle(tr("存檔", "Saves"))
                HelpText(tr("每 5 分鐘和離開 App 時自動存檔；登入後會上傳到雲端（專注結算、購買、升級後也會馬上上傳），換手機時用 Google 登入，島會從雲端回來", "Saves every 5 minutes and when you leave the app. Signed in, it uploads to the cloud (also right after a session, a purchase or a level-up): sign in with Google on a new phone and your island comes back."))
                val savedAt = if (vm.lastAutoSave > 0) {
                    java.text.SimpleDateFormat("M/d HH:mm", java.util.Locale.TAIWAN).format(java.util.Date(vm.lastAutoSave))
                } else {
                    tr("還沒存過", "Never saved")
                }
                Text(tr("上次自動存檔：$savedAt", "Last autosave: $savedAt"), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.testTag("autosave-time"))
                if (vm.cloudSignedIn) {
                    val R = com.islandsurvival.app.platform.AutoSaveRules
                    if (vm.saveTooLarge) {
                        // 0.84.2: said plainly, not retried quietly forever.
                        HelpText(
                            tr(
                                "雲端：存檔太大，暫時無法備份到雲端。島嶼還在這支手機上，請到「設定 → 關於 → 問題回報」告訴我們。",
                                "Cloud: the save is too large to back up for now. Your island is still on this phone; please tell us in Settings → About → Report a problem.",
                            ),
                            color = error,
                            modifier = Modifier.testTag("autosave-too-large"),
                        )
                    } else {
                        HelpText(
                            if (vm.uploadPending) tr("雲端：等待網路，連上後會自動上傳", "Cloud: waiting for a connection, will upload automatically") else tr("雲端：已是最新", "Cloud: up to date"),
                            modifier = Modifier.testTag("autosave-cloud"),
                        )
                    }
                    if (vm.saveBytes > 0) {
                        HelpText(
                            tr("存檔大小：${R.megabytes(vm.saveBytes)}／上限 ${R.megabytes(R.MAX_BYTES.toLong())}", "Save size: ${R.megabytes(vm.saveBytes)} of ${R.megabytes(R.MAX_BYTES.toLong())}"),
                            color = if (vm.saveBytes >= R.WARN_BYTES) error else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.testTag("autosave-size"),
                        )
                    }
                }
                OutlinedButton(
                    onClick = { confirmClear = true },
                    modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget),
                ) {
                    GlyphIcon(Glyph.TRASH, contentDescription = null, size = IconSize.md, tint = error)
                    Spacer(Modifier.width(Spacing.sm))
                    Text(tr("清除所有資料", "Delete all data"), color = error)
                }
            }
        }

        // About: checking for a new version comes first (test builds), then privacy and the version.
        // Google Play installs update through Play (there is no other updater).
        if (section == SettingsSection.ABOUT && vm.fromPlay) item(key = "play-update") { PlayUpdateCard(vm) }
        if (section == SettingsSection.ABOUT) item(key = "about") {
            AppCard {
                SectionTitle(tr("隱私與版本", "Privacy & version"))
                HelpText(
                    tr("不登入時，只有你同意才會傳匿名的閃退紀錄；登入後另外備份存檔。封印守護不讀畫面內容。", "Without signing in, anonymous crash reports are sent only if you agree. Signed in, your save is also backed up. The seal guard never reads what’s on screen."),
                )
                androidx.compose.foundation.layout.Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(tr("自動傳送閃退紀錄", "Send crash reports automatically"), style = MaterialTheme.typography.bodyLarge)
                        HelpText(tr("匿名：只有版本、手機型號和錯誤內容", "Anonymous: only the version, phone model and the error"))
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
                    ) { Text(tr("隱私權政策", "Privacy policy")) }
                }
                androidx.compose.foundation.layout.Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    OutlinedButton(
                        onClick = { vm.openFeedback(com.islandsurvival.app.domain.FeedbackKind.BUG) },
                        modifier = Modifier.weight(1f).heightIn(min = TouchTarget).testTag("report-problem"),
                    ) { Text(tr("問題回報", "Report a problem")) }
                    OutlinedButton(
                        onClick = { vm.openFeedback(com.islandsurvival.app.domain.FeedbackKind.IDEA) },
                        modifier = Modifier.weight(1f).heightIn(min = TouchTarget).testTag("send-idea"),
                    ) { Text(tr("建議回饋", "Send feedback")) }
                }
                Text(
                    tr("版本 ${BuildConfigInfo.versionName(context)}", "Version ${BuildConfigInfo.versionName(context)}"),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .padding(vertical = Spacing.xs)
                        .testTag("version"),
                )
            }
        }

        if (section == SettingsSection.ADMIN) item(key = "admin") { AdminCard(vm) }

        if (section == SettingsSection.DEV) item(key = "dev") {
            AppCard(Modifier.testTag("dev-tools")) {
                SectionTitle(tr("測試工具", "Test tools"))
                HelpText(tr("只有管理員看得到", "Only admins can see this"))
                ListRow(
                    title = tr("允許 1 分鐘專注", "Allow 1-minute focus"),
                    supporting = tr("方便試玩完整流程；結算頁也會顯示偵測診斷", "Handy for trying the whole flow; the results page also shows detection diagnostics"),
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
                Text(tr("跳過專注", "Skip focus"), style = MaterialTheme.typography.bodyLarge)
                HelpText(tr("設定時間，直接當作已經完成一場這麼長的專注來結算", "Pick a length and settle it as if you had just finished a focus session that long"))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    QuantityStepper(skipMinutes, { skipMinutes = it }, 1..com.islandsurvival.app.domain.FocusRules.MAX_MINUTES, tag = "skip-minutes")
                    Spacer(Modifier.weight(1f))
                    FilledTonalButton(
                        onClick = { vm.devSkipFocus(skipMinutes) },
                        shapes = ButtonDefaults.shapes(),
                        modifier = Modifier.heightIn(min = TouchTarget).testTag("skip-focus"),
                    ) { Text(tr("直接完成", "Finish now")) }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                val current = player?.let { com.islandsurvival.app.domain.Progression.levelFor(it.xp) } ?: 1
                var level by remember(current) { mutableIntStateOf(current) }
                Text(tr("自由設定等級", "Set level"), style = MaterialTheme.typography.bodyLarge)
                HelpText(tr("目前 Lv$current", "Currently Lv$current"))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    QuantityStepper(level, { level = it }, 1..com.islandsurvival.app.domain.Progression.MAX_LEVEL, tag = "level")
                    Spacer(Modifier.weight(1f))
                    FilledTonalButton(
                        onClick = { vm.setLevel(level) },
                        enabled = level != current,
                        shapes = ButtonDefaults.shapes(),
                        modifier = Modifier.heightIn(min = TouchTarget).testTag("apply-level"),
                    ) { Text(tr("套用", "Apply")) }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                // Listen to the music and sounds. The preview stops when this page closes.
                androidx.compose.runtime.DisposableEffect(Unit) { onDispose { vm.previewMusic(null) } }
                Text(tr("試聽音樂", "Preview music"), style = MaterialTheme.typography.bodyLarge)
                HelpText(
                    vm.previewTrack?.let { tr("正在播放：${it.label}（背景音樂關閉時也會播）", "Now playing: ${it.label} (plays even with background music off)") }
                        ?: tr("點一首直接播放；離開這一頁就回到原本的音樂", "Tap a tune to play it; leaving this page goes back to the usual music"),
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
                            label = { Text(tr("停止", "Stop")) },
                            modifier = Modifier.heightIn(min = TouchTarget).testTag("music-preview-stop"),
                        )
                    }
                }
                Text(tr("試聽音效", "Preview sounds"), style = MaterialTheme.typography.bodyLarge)
                HelpText(if (vm.soundOn) tr("點一下播放", "Tap to play") else tr("「音效」關閉中，要先打開才聽得到", "Sound effects are off; turn them on to hear these"))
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


    if (renaming) {
        var name by remember { mutableStateOf(vm.islandName) }
        AlertDialog(
            modifier = Modifier.buttonSounds(),
            onDismissRequest = { renaming = false },
            title = { Text(tr("幫島改名", "Rename your island")) },
            text = {
                androidx.compose.material3.OutlinedTextField(
                    value = name,
                    onValueChange = { if (it.length <= com.islandsurvival.app.domain.IslandName.MAX_LENGTH + 4) name = it },
                    singleLine = true,
                    placeholder = { Text(com.islandsurvival.app.domain.IslandName.DEFAULT) },
                    label = { Text(tr("最多 ${com.islandsurvival.app.domain.IslandName.MAX_LENGTH} 個字", "Up to ${com.islandsurvival.app.domain.IslandName.MAX_LENGTH} characters")) },
                    modifier = Modifier.testTag("rename-field"),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = { if (vm.renameIsland(name)) renaming = false },
                    modifier = Modifier.heightIn(min = TouchTarget).testTag("rename-save"),
                ) { Text(tr("儲存", "Save")) }
            },
            dismissButton = {
                TextButton(onClick = { renaming = false }, modifier = Modifier.heightIn(min = TouchTarget)) { Text(tr("取消", "Cancel")) }
            },
        )
    }

    if (confirmClear) {
        AlertDialog(
            modifier = Modifier.buttonSounds(),
            onDismissRequest = { confirmClear = false },
            title = { Text(tr("清除所有資料？", "Delete all data?")) },
            text = { Text(tr("這支手機上的所有遊戲資料都會刪除，無法復原。", "All game data on this phone will be deleted. This can’t be undone.")) },
            confirmButton = {
                TextButton(onClick = { confirmClear = false; vm.clearAllData() }, modifier = Modifier.heightIn(min = TouchTarget)) {
                    Text(tr("清除", "Delete"), color = error)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }, modifier = Modifier.heightIn(min = TouchTarget)) { Text(tr("取消", "Cancel")) }
            },
        )
    }
}


/** How the settings home page groups its categories. */
enum class SettingsGroup(private val titleText: Txt) {
    YOU(Txt("你和你的島", "You and your island")),
    FOCUS(Txt("專注與封印", "Focus & seals")),
    APP(Txt("App", "App")),
    MORE(Txt("進階", "Advanced")),
    ;

    val title: String get() = titleText.toString()

}

/** The categories on the settings page; each opens its own page. */
enum class SettingsSection(private val titleText: Txt, val glyph: Glyph, val group: SettingsGroup) {
    INBOX(Txt("信箱", "Inbox"), Glyph.MAIL, SettingsGroup.YOU),
    ACCOUNT(Txt("帳號與雲端存檔", "Account & cloud save"), Glyph.VERIFIED, SettingsGroup.YOU),
    ISLAND(Txt("我的島", "My island"), Glyph.ISLAND, SettingsGroup.YOU),
    FRIENDS(Txt("好友", "Friends"), Glyph.PEOPLE, SettingsGroup.YOU),
    FOCUS(Txt("專注", "Focus"), Glyph.HOURGLASS, SettingsGroup.FOCUS),
    PERMISSIONS(Txt("權限", "Permissions"), Glyph.SHIELD, SettingsGroup.FOCUS),
    SLEEP(Txt("睡眠模式", "Sleep mode"), Glyph.CALENDAR, SettingsGroup.FOCUS),
    REMINDERS(Txt("提醒", "Reminders"), Glyph.BELL, SettingsGroup.FOCUS),
    APPEARANCE(Txt("外觀與音效", "Look & sound"), Glyph.EYE, SettingsGroup.APP),
    DATA(Txt("存檔", "Saves"), Glyph.CHEST, SettingsGroup.APP),
    ABOUT(Txt("關於", "About"), Glyph.GEAR, SettingsGroup.APP),
    ADMIN(Txt("管理員", "Admin"), Glyph.SHIELD, SettingsGroup.MORE),
    DEV(Txt("測試工具", "Test tools"), Glyph.HAMMER, SettingsGroup.MORE),
    ;

    val title: String get() = titleText.toString()


}

/** One line under each category, and whether it needs attention. */
internal fun categorySummary(cat: SettingsSection, vm: GameViewModel, sealed: Int, context: android.content.Context): Pair<String, Boolean> =
    when (cat) {
        SettingsSection.INBOX -> com.islandsurvival.app.domain.Inbox.unread(vm.inbox).let { n ->
            (if (n > 0) tr("$n 則未讀", "$n unread") else tr("公告和提醒，最多保留 ${com.islandsurvival.app.domain.Inbox.MAX} 則", "Announcements and reminders, up to ${com.islandsurvival.app.domain.Inbox.MAX} kept")) to (n > 0)
        }
        SettingsSection.ACCOUNT -> when {
            !vm.cloudConfigured -> tr("雲端功能尚未設定", "Cloud features aren’t set up") to false
            vm.cloudSignedIn -> tr("已登入，島嶼會備份到雲端", "Signed in; your island is backed up to the cloud") to false
            else -> tr("還沒登入", "Not signed in") to false
        }
        SettingsSection.ISLAND -> tr("${vm.shownIslandName}・改名、故事回顧、新手教學", "${vm.shownIslandName} · rename, story, tutorial") to false
        SettingsSection.FRIENDS -> when {
            !vm.cloudSignedIn -> tr("登入後就能加好友", "Sign in to add friends") to false
            vm.friends.any { it.incoming } -> tr("有 ${vm.friends.count { it.incoming }} 個好友邀請", "${vm.friends.count { it.incoming }} friend requests") to true
            else -> tr("參觀、送禮", "Visit, send gifts") + (vm.friends.count { it.accepted }.takeIf { it > 0 }?.let { tr("・$it 位好友", " · $it friends") } ?: "") to false
        }
        SettingsSection.FOCUS -> tr("每日目標 ${vm.daily?.goal ?: DailyRules.DEFAULT_GOAL} 分・", "Daily goal ${vm.daily?.goal ?: DailyRules.DEFAULT_GOAL} min · ") +
            (if (sealed == 0) tr("還沒選封印的 App", "No sealed apps yet") else tr("封印 $sealed 個 App", "$sealed apps sealed")) to false
        SettingsSection.PERMISSIONS ->
            if (vm.blockerEnabled && vm.canNotify) tr("封印守護與通知都已開啟", "Seal guard and notifications are on") to false
            else tr("還有權限沒開，封印或通知可能無法運作", "Some permissions are off; seals or notifications may not work") to true
        SettingsSection.SLEEP -> (if (vm.sleepEnabled) tr("已開啟", "On") else tr("已關閉", "Off")) to (vm.sleepEnabled && !vm.blockerEnabled)
        SettingsSection.REMINDERS -> listOfNotNull(
            tr("土地貧瘠提醒", "Barren land").takeIf { vm.hungerReminder },
            tr("晚間提醒", "Evening").takeIf { vm.eveningReminder },
        ).let { if (it.isEmpty()) tr("都已關閉", "All off") else it.joinToString(tr("、", ", ")) + tr("開啟中", " on") } to false
        SettingsSection.APPEARANCE -> (if (vm.musicOn) tr("音樂開", "Music on") else tr("音樂關", "Music off")) + tr("・", " · ") + (if (vm.soundOn) tr("音效開", "Sounds on") else tr("音效關", "Sounds off")) + tr("・配色", " · Theme") + (vm.weatherCity?.let { tr("・天氣：${it.label}", " · Weather: ${it.label}") } ?: "") to false
        SettingsSection.DATA -> when {
            vm.saveTooLarge && vm.cloudSignedIn -> tr("存檔太大，無法備份到雲端", "Save too large to back up") to true
            vm.uploadPending && vm.cloudSignedIn -> tr("有存檔等待上傳", "A save is waiting to upload") to false
            else -> tr("自動存檔、清除資料", "Autosave, delete data") to false
        }
        SettingsSection.ABOUT -> when {
            vm.playUpdateDownloaded -> tr("新版本已下載，點這裡重新啟動", "Update downloaded, tap to restart") to true
            vm.playAvailable > 0 -> tr("Google Play 上有新版本", "A new version is on Google Play") to true
            else -> (if (vm.fromPlay) tr("檢查更新・", "Check for updates · ") else "") + tr("隱私・版本 ${BuildConfigInfo.versionName(context)}", "Privacy · version ${BuildConfigInfo.versionName(context)}") to false
        }
        SettingsSection.DEV -> tr("1 分鐘專注、跳過專注、自由設定等級、試聽音樂", "1-minute focus, skip focus, set level, preview music") to false
        SettingsSection.ADMIN -> tr("發布公告", "Post announcements") to false
    }

@Composable
private fun SleepTimeRow(label: String, minutes: Int, onMinus: () -> Unit, onPlus: () -> Unit) {
    androidx.compose.foundation.layout.Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        androidx.compose.material3.FilledTonalIconButton(onClick = onMinus) { GlyphIcon(Glyph.MINUS, contentDescription = tr("提早 30 分鐘", "30 minutes earlier")) }
        Text(
            com.islandsurvival.app.domain.SleepRules.format(minutes),
            style = MaterialTheme.typography.headlineSmall,
            modifier = Modifier.padding(horizontal = Spacing.md),
        )
        androidx.compose.material3.FilledTonalIconButton(onClick = onPlus) { GlyphIcon(Glyph.PLUS, contentDescription = tr("延後 30 分鐘", "30 minutes later")) }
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

/**
 * 0.80.11: sleep mode's guard only runs at night now, but on Android 15+ that needs
 * 「鬧鐘與提醒」. Asked once after updating (sleep mode already on) and whenever it is turned on.
 */
@Composable
fun SleepAlarmDialog(vm: GameViewModel) {
    val context = LocalContext.current
    AlertDialog(
        modifier = Modifier.buttonSounds().testTag("sleep-alarm-ask"),
        onDismissRequest = vm::laterSleepAlarms,
        title = { Text(tr("讓睡眠模式白天不打擾你", "Keep sleep mode quiet during the day")) },
        text = {
            // The Chinese breaks by hand at phrase ends (like the crash-report question), so no
            // word is split over two lines; English wraps as usual, balanced.
            val body = MaterialTheme.typography.bodyMedium.copy(lineBreak = androidx.compose.ui.text.style.LineBreak.Paragraph)
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                Text(
                    tr("睡眠模式現在睡前 10 分鐘才開始守護，\n白天不會再一直掛著通知。", "Sleep mode now starts guarding 10 minutes before bedtime, so its notification no longer sits there all day."),
                    style = body,
                )
                Text(
                    tr("這需要先允許「鬧鐘與提醒」。\n按「去允許」，打開開關再回來就好。", "That needs “Alarms & reminders”. Tap “Allow”, switch it on and come back."),
                    style = body,
                )
                Text(
                    tr("不允許也能用，只是白天會一直有通知；\n之後也能在「設定 → 睡眠模式」開啟。", "It works without it too, just with the notification all day; you can allow it later in Settings → Sleep mode."),
                    style = body,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { vm.allowSleepAlarms(context) },
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier.heightIn(min = TouchTarget).testTag("sleep-alarm-allow"),
            ) { Text(tr("去允許", "Allow")) }
        },
        dismissButton = {
            TextButton(onClick = vm::laterSleepAlarms, modifier = Modifier.heightIn(min = TouchTarget).testTag("sleep-alarm-later")) {
                Text(tr("以後再說", "Later"))
            }
        },
    )
}
