package com.islandsurvival.app.ui

import com.islandsurvival.app.domain.tr
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.clip
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.islandsurvival.app.domain.FocusStats
import com.islandsurvival.app.domain.LeaderBy
import com.islandsurvival.app.domain.LeaderRow
import com.islandsurvival.app.domain.Leaderboard

/** 排行榜: the top island owners by level, focus time, 繁榮度 or this month's growth, and your own place (admins aren't ranked). */
@Composable
fun LeaderboardScreen(vm: GameViewModel) {
    val rows = vm.leaderRows?.let { com.islandsurvival.app.domain.NameFilter.visible(it, vm.blockedNames) }
    val mine = rows?.firstOrNull { it.me }
    // Tapping another player opens 檢舉／封鎖.
    var acting by remember { mutableStateOf<LeaderRow?>(null) }
    acting?.let { r ->
        PlayerActionsDialog(vm, r.username ?: return@let, r.name) { acting = null }
    }
    Column(Modifier.fillMaxSize().testTag("leaderboard")) {
        ScreenHeader(tr("排行榜", "Leaderboard"), tr("前 ${Leaderboard.TOP} 名島主", "Top ${Leaderboard.TOP} island owners"), onBack = { vm.back() })
        PrimaryTabRow(selectedTabIndex = vm.leaderBy.ordinal) {
            LeaderBy.entries.forEach { by ->
                Tab(
                    selected = vm.leaderBy == by,
                    onClick = { vm.loadLeaderboard(by) },
                    text = { Text(by.label) },
                    modifier = Modifier.heightIn(min = TouchTarget).testTag("leader-by-${by.wire}"),
                )
            }
        }
        when (vm.leaderBy) {
            LeaderBy.PROSPERITY -> HelpText(
                tr("繁榮度＝島上建築的價值＋土地，越稀有、越大的建築越多分", "Prosperity = the worth of your buildings + your land; rarer, bigger buildings count more"),
                modifier = Modifier.padding(horizontal = Spacing.lg, vertical = Spacing.xs).testTag("leader-hint"),
            )
            LeaderBy.MONTH -> HelpText(
                tr("${java.time.LocalDate.now(java.time.ZoneId.of("Asia/Taipei")).monthValue} 月繁榮度漲了多少，每月 1 日重新計算", "Prosperity gained in ${java.time.LocalDate.now(java.time.ZoneId.of("Asia/Taipei")).month.getDisplayName(java.time.format.TextStyle.FULL, java.util.Locale.ENGLISH)}; starts again on the 1st"),
                modifier = Modifier.padding(horizontal = Spacing.lg, vertical = Spacing.xs).testTag("leader-hint"),
            )
            else -> Unit
        }
        // The month board lists only those who grew; your own +0 stays in the bar below.
        val top = rows?.filter { it.place <= Leaderboard.TOP && (vm.leaderBy != LeaderBy.MONTH || it.monthGain > 0) }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when {
                top == null -> LoadingIndicator(Modifier.align(Alignment.Center).size(56.dp))
                vm.leaderError != null -> HelpText(vm.leaderError!!, color = MaterialTheme.colorScheme.error, modifier = Modifier.align(Alignment.Center).padding(Spacing.lg))
                top.isEmpty() -> HelpText(
                    if (vm.leaderBy == LeaderBy.MONTH) tr("這個月還沒有人成長", "Nobody has grown this month yet") else tr("還沒有人上榜", "Nobody on the board yet"),
                    modifier = Modifier.align(Alignment.Center).testTag("leader-empty"),
                )
                else -> LazyColumn(
                    Modifier.fillMaxSize().testTag("leader-list"),
                    contentPadding = PaddingValues(horizontal = Spacing.lg, vertical = Spacing.sm),
                ) {
                    items(top, key = { "${it.place}-${it.name}-${it.me}" }) { r -> LeaderRowView(r, vm.leaderBy, badge = vm.badgeOf(r.username), onClick = { acting = r }) }
                }
            }
        }
        // Your own place, always in view.
        if (rows != null && vm.leaderError == null) {
            Surface(color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.fillMaxWidth().testTag("leader-me")) {
                Box(Modifier.padding(horizontal = Spacing.lg, vertical = Spacing.sm)) {
                    if (mine != null && vm.leaderBy == LeaderBy.MONTH && mine.monthGain <= 0) {
                        HelpText(
                            tr("這個月還沒有成長：蓋建築、開拓土地，備份到雲端後就會上榜", "No growth this month yet: build or claim land, and you’re on once your island is backed up"),
                            modifier = Modifier.padding(vertical = Spacing.sm).testTag("leader-month-none"),
                        )
                    } else if (mine != null) {
                        LeaderRowView(mine, vm.leaderBy, highlight = false, badge = vm.badgeOf(mine.username))
                    } else {
                        HelpText(
                            if (vm.role.unranked) tr("管理員不列入排名", "Admins aren’t ranked") else tr("還沒有你的名次：把島備份到雲端後就會更新", "You’re not ranked yet: it updates after your island is backed up"),
                            modifier = Modifier.padding(vertical = Spacing.sm),
                        )
                    }
                }
            }
        }
    }
}

private val Gold = Color(0xFFE8B230)
private val Silver = Color(0xFFA8B2BD)
private val Bronze = Color(0xFFC07A45)

/** 1.0.0: the marks after a name: the 榮譽 badge (when shown) and the 會員勳章. */
@Composable
internal fun GloryMark(vm: GameViewModel, username: String?) {
    if (username != null) NameMarks(vm.badgeOf(username), username)
}

internal fun medalBadge(tier: Int): Badge? = when (tier) {
    1 -> Badge.MEMBER_MEDAL_1
    2 -> Badge.MEMBER_MEDAL_2
    3 -> Badge.MEMBER_MEDAL_3
    4 -> Badge.MEMBER_MEDAL_4
    5 -> Badge.MEMBER_MEDAL_5
    else -> null
}

@Composable
internal fun NameMarks(badge: com.islandsurvival.app.domain.NameBadge?, username: String) {
    if (badge == null) return
    if (badge.glory) {
        BadgeIcon(
            Badge.GLORY,
            contentDescription = tr("榮譽成員", "Glory member"),
            size = IconSize.sm,
            modifier = Modifier.padding(start = Spacing.xs).testTag("glory-$username"),
        )
    }
    medalBadge(badge.medal)?.let { b ->
        BadgeIcon(
            b,
            contentDescription = com.islandsurvival.app.domain.MemberMedal.label(badge.medal),
            size = IconSize.sm,
            modifier = Modifier.padding(start = Spacing.xs).testTag("medal-$username"),
        )
    }
}

@Composable
private fun LeaderRowView(r: LeaderRow, by: LeaderBy, highlight: Boolean = true, badge: com.islandsurvival.app.domain.NameBadge? = null, onClick: (() -> Unit)? = null) {
    val bg = if (r.me && highlight) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent
    val tappable = onClick != null && !r.me && r.username != null
    Row(
        Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .then(if (tappable) Modifier.clickable(onClickLabel = tr("檢舉或封鎖", "Report or block")) { onClick?.invoke() } else Modifier)
            .background(bg, MaterialTheme.shapes.medium)
            .padding(horizontal = Spacing.sm, vertical = Spacing.sm)
            .testTag(if (r.me) "leader-row-me" else "leader-row-${r.place}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        val medal = when (r.place) {
            1 -> Gold
            2 -> Silver
            3 -> Bronze
            else -> null
        }
        Box(
            Modifier.size(36.dp).background(medal ?: MaterialTheme.colorScheme.surfaceContainerHigh, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                "${r.place}",
                style = if (r.place < 100) MaterialTheme.typography.titleSmall else MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = if (medal != null) Color.White else MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )
        }
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    r.name + if (r.me) tr("（你）", " (you)") else "",
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (r.username != null) NameMarks(badge, r.username)
            }
            Text(
                listOfNotNull(r.islandName?.let { tr("「$it」", "“$it”") }, r.username?.let { "@$it" }).joinToString(" ").ifBlank { tr("　", " ") },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Column(horizontalAlignment = Alignment.End) {
            val (main, side) = Leaderboard.figures(r, by)
            Text(
                main,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
            )
            Text(
                side,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** 今日 → 成長: the way into the leaderboard. */
@Composable
fun LeaderboardCard(vm: GameViewModel) {
    AppCard(Modifier.testTag("leaderboard-card")) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
            BadgeArt(listOf(ArtPart(Badge.CROWN, 0.12f, 0.0f, 0.76f), ArtPart(Badge.MEDAL, 0.3f, 0.36f, 0.6f)), 48.dp)
            Column(Modifier.weight(1f)) {
                Text(tr("排行榜", "Leaderboard"), style = MaterialTheme.typography.titleMedium)
                HelpText(tr("前 ${Leaderboard.TOP} 名島主：等級、專注時間", "Top ${Leaderboard.TOP} island owners: level, focus time"))
            }
            FilledTonalButton(onClick = vm::openLeaderboard, modifier = Modifier.heightIn(min = TouchTarget).testTag("open-leaderboard")) { Text(tr("查看", "View")) }
        }
    }
}

/** A friend's focus record: the last 30 days and totals, as they last shared it. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FriendFocusScreen(vm: GameViewModel) {
    val f = vm.focusFriend ?: return
    val s = vm.friendFocus
    Column(Modifier.fillMaxSize().testTag("friend-focus")) {
        ScreenHeader(tr("${f.name} 的專注紀錄", "${f.name}’s focus"), f.username?.let { "@$it" }, onBack = vm::closeFriendFocus)
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when {
                vm.friendFocusLoading -> LoadingIndicator(Modifier.align(Alignment.Center).size(56.dp))
                vm.friendFocusError != null -> HelpText(vm.friendFocusError!!, color = MaterialTheme.colorScheme.error, modifier = Modifier.align(Alignment.Center).padding(Spacing.lg))
                s == null -> HelpText(tr("${f.name} 還沒有分享專注紀錄（更新 App 並備份到雲端後就會出現）", "${f.name} hasn’t shared their focus yet (it appears once they update the app and back up)"), modifier = Modifier.align(Alignment.Center).padding(Spacing.lg))
                else -> LazyColumn(
                    Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = Spacing.lg, end = Spacing.lg, bottom = Spacing.xl),
                    verticalArrangement = Arrangement.spacedBy(Spacing.md),
                ) {
                    item(key = "totals") {
                        AppCard(Modifier.testTag("friend-focus-totals")) {
                            Text(FocusStats.formatMinutes(s.totalMinutes), style = MaterialTheme.typography.displaySmall, color = MaterialTheme.colorScheme.primary)
                            HelpText(tr("完成的專注合計", "Completed sessions in total"))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                                verticalArrangement = Arrangement.spacedBy(Spacing.sm),
                                maxItemsInEachRow = 2,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                StatTile(tr("最近 7 天", "Last 7 days"), FocusStats.formatMinutes(s.weekMinutes), Modifier.weight(1f))
                                StatTile(tr("最近 30 天", "Last 30 days"), FocusStats.formatMinutes(s.recentMinutes), Modifier.weight(1f))
                                StatTile(tr("連續專注", "Streak"), tr("${s.streak} 天", "${s.streak} days"), Modifier.weight(1f))
                                StatTile(tr("完成場數", "Sessions"), tr("${s.sessions} 場", "${s.sessions}"), Modifier.weight(1f))
                            }
                        }
                    }
                    item(key = "bars") {
                        AppCard(Modifier.testTag("friend-focus-bars")) {
                            SectionTitle(tr("最近 30 天", "Last 30 days"))
                            DayBars(s.days, s.goal)
                            HelpText(tr("橫線是 ${f.name} 的每日目標 ${s.goal} 分・有專注的天數 ${s.activeDays} 天", "The line is ${f.name}’s daily goal, ${s.goal} min・${s.activeDays} days with focus"))
                        }
                    }
                    item(key = "days") {
                        AppCard {
                            SectionTitle(tr("每天", "Each day"))
                            val shown = s.days.filter { it.minutes > 0 }.asReversed()
                            if (shown.isEmpty()) HelpText(tr("最近 30 天沒有專注", "No focus in the last 30 days"))
                            shown.forEachIndexed { i, d ->
                                if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(d.day.format(java.time.format.DateTimeFormatter.ofPattern(tr("M/d（E）", "EEE M/d"), com.islandsurvival.app.domain.I18n.locale)), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                                    Text(tr("${d.sessions} 場", "${d.sessions} sessions"), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    androidx.compose.foundation.layout.Spacer(Modifier.width(Spacing.md))
                                    Text(FocusStats.formatMinutes(d.minutes), style = MaterialTheme.typography.titleSmall)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
