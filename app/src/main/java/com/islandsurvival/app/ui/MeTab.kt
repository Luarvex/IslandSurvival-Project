package com.islandsurvival.app.ui

import com.islandsurvival.app.domain.tr
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.islandsurvival.app.domain.Progression
import androidx.compose.material3.Tab as M3Tab

/**
 * 我的 (競賽版, in the bottom bar where 設定 was): the island owner, their own pages (信箱,
 * 帳號, 我的島, 好友), and the 成就 and 紀錄 bookmarks that used to be on 今日. The 設定 button
 * opens the rest of the settings.
 */
@Composable
fun MeTab(vm: GameViewModel, modifier: Modifier = Modifier) {
    // The settings page, or one of the player's own pages, opens on top.
    if (vm.settingsOpen || vm.settingsSection != null) {
        SettingsTab(vm, modifier)
        return
    }
    val player by vm.player.collectAsStateWithLifecycle()
    val blocked by vm.blockedApps.collectAsStateWithLifecycle()
    val recent by vm.recentSessions.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val p = player
    LazyColumn(
        modifier.fillMaxSize().testTag("me-list"),
        contentPadding = PaddingValues(start = Spacing.lg, end = Spacing.lg, bottom = Spacing.xl),
        verticalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        item(key = "header") {
            Row(Modifier.bleed(Spacing.lg).padding(end = Spacing.lg), verticalAlignment = Alignment.CenterVertically) {
                ScreenHeader(tr("我的", "Me"), modifier = Modifier.weight(1f))
                FilledTonalButton(
                    onClick = { vm.settingsOpen = true },
                    shapes = ButtonDefaults.shapes(),
                    modifier = Modifier.heightIn(min = TouchTarget).testTag("open-settings"),
                ) {
                    GlyphIcon(Glyph.GEAR, contentDescription = null, size = IconSize.md)
                    Spacer(Modifier.width(Spacing.sm))
                    Text(tr("設定", "Settings"))
                }
            }
        }
        item(key = "profile") {
            AppCard(Modifier.testTag("me-profile")) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.lg)) {
                    AvatarPreview(vm.avatar, Modifier.size(72.dp))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(vm.shownIslandName, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        if (p != null) {
                            Text("Lv ${Progression.levelFor(p.xp)}", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                        }
                        HelpText(
                            when {
                                vm.myUsername != null -> "@${vm.myUsername}"
                                vm.cloudSignedIn -> tr("已登入", "Signed in")
                                else -> tr("還沒登入", "Not signed in")
                            },
                        )
                    }
                }
            }
        }
        item(key = "mine") {
            val own = SettingsSection.entries.filter { it.group == SettingsGroup.YOU }
            ExpressiveListGroup(null, Modifier.testTag("me-pages")) {
                own.forEachIndexed { i, cat ->
                    val (summary, warn) = categorySummary(cat, vm, blocked.size, context)
                    Item(
                        title = cat.title,
                        supporting = summary,
                        glyph = cat.glyph,
                        first = i == 0,
                        last = i == own.lastIndex,
                        attention = warn,
                        modifier = Modifier.testTag("settings-cat-${cat.name}"),
                        onClick = { vm.settingsSection = cat },
                    )
                }
            }
        }
        item(key = "vacation") {
            ExpressiveListGroup(null, Modifier.testTag("me-vacation")) {
                Item(
                    title = tr("度假模式", "Vacation mode"),
                    supporting = tr("要離開幾天？開啟後島嶼不會飢餓", "Away for a few days? Your island won’t get hungry"),
                    glyph = Glyph.CALENDAR,
                    first = true,
                    last = true,
                    modifier = Modifier.testTag("open-vacation"),
                    onClick = { vm.vacationAsk = true },
                )
            }
        }
        item(key = "me-sections") {
            PrimaryTabRow(selectedTabIndex = vm.meSection.ordinal, modifier = Modifier.bleed(Spacing.lg).testTag("me-sections")) {
                MeSection.entries.forEach { sec ->
                    M3Tab(
                        selected = vm.meSection == sec,
                        onClick = { vm.meSection = sec },
                        text = { Text(sec.label, maxLines = 1) },
                        modifier = Modifier.heightIn(min = TouchTarget).testTag("me-tab-${sec.name}"),
                    )
                }
            }
        }
        when (vm.meSection) {
            MeSection.PROGRESS -> {
                item(key = "progress") { ProgressCard(vm) }
                item(key = "leaderboard") { LeaderboardCard(vm) }
            }
            MeSection.RECORDS -> {
                item(key = "week-stats") { WeekStatsCard(vm) }
                item(key = "records-title") { SectionTitle(tr("最近紀錄", "Recent sessions"), Modifier.padding(top = Spacing.sm)) }
                if (recent.isEmpty()) {
                    item(key = "no-records") { HelpText(tr("還沒有紀錄", "No sessions yet")) }
                }
                recordItems(vm, recent)
            }
        }
    }
}
