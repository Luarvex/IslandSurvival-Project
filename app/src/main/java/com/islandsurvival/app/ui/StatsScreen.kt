package com.islandsurvival.app.ui

import com.islandsurvival.app.domain.tr
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ToggleButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.islandsurvival.app.domain.DailyRules
import com.islandsurvival.app.domain.DayTotal
import com.islandsurvival.app.domain.FocusStats
import com.islandsurvival.app.domain.StatsRange
import com.islandsurvival.app.domain.StatsSummary
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val dayLabel: DateTimeFormatter get() = DateTimeFormatter.ofPattern(tr("M/d（E）", "EEE M/d"), com.islandsurvival.app.domain.I18n.locale)
private val shortDay: DateTimeFormatter get() = DateTimeFormatter.ofPattern("M/d", com.islandsurvival.app.domain.I18n.locale)

/** Full-screen focus statistics: totals, a per-day chart or a 12-week calendar, and tags. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StatsScreen(vm: GameViewModel) {
    val records by vm.sessionRecords.collectAsStateWithLifecycle()
    val today = vm.daily?.today ?: LocalDate.now()
    val goal = vm.daily?.goal ?: DailyRules.DEFAULT_GOAL
    val zone = ZoneId.systemDefault()
    val range = vm.statsRange
    val summary = remember(records, range, today) {
        FocusStats.summarize(records, FocusStats.rangeStart(range, today), today, zone)
    }

    LazyColumn(
        Modifier.fillMaxSize().testTag("stats-list"),
        contentPadding = PaddingValues(start = Spacing.lg, end = Spacing.lg, bottom = Spacing.xl),
        verticalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        item { ScreenHeader(tr("專注統計", "Focus stats"), onBack = { vm.route = Route.Tabs }, modifier = Modifier.bleed(Spacing.lg)) }

        item(key = "range") {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                StatsRange.entries.forEach { r ->
                    ToggleButton(
                        checked = range == r,
                        onCheckedChange = { vm.statsRange = r },
                        modifier = Modifier.heightIn(min = TouchTarget).testTag("range-${r.name}"),
                    ) { Text(r.label) }
                }
            }
        }

        item(key = "totals") { TotalsCard(summary) }

        item(key = "chart") {
            AppCard {
                if (range == StatsRange.QUARTER) {
                    SectionTitle(tr("每天專注", "Focus per day"))
                    HeatCalendar(summary.days, goal)
                } else {
                    SectionTitle(tr("每天專注", "Focus per day"))
                    DayBars(summary.days, goal)
                }
            }
        }

        item(key = "tags") { TagsCard(summary) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TotalsCard(s: StatsSummary) {
    AppCard(Modifier.testTag("stats-totals")) {
        Text(FocusStats.formatMinutes(s.totalMinutes), style = MaterialTheme.typography.displaySmall, color = MaterialTheme.colorScheme.primary)
        HelpText(tr("完成的專注合計", "Completed sessions in total"))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
            maxItemsInEachRow = 2,
            modifier = Modifier.fillMaxWidth(),
        ) {
            StatTile(tr("完成場數", "Sessions"), tr("${s.completed} 場", "${s.completed}"), Modifier.weight(1f))
            StatTile(tr("完成率", "Completion rate"), if (s.sessions == 0) "—" else "${s.completionPercent}%", Modifier.weight(1f))
            StatTile(tr("平均每天", "Daily average"), FocusStats.formatMinutes(s.averagePerDay), Modifier.weight(1f))
            StatTile(tr("有專注的天數", "Days with focus"), tr("${s.activeDays} 天", "${s.activeDays} days"), Modifier.weight(1f))
            StatTile(tr("最長一場", "Longest session"), if (s.longestSession == 0) "—" else FocusStats.formatMinutes(s.longestSession), Modifier.weight(1f))
            StatTile(tr("最多的一天", "Best day"), s.bestDay?.let { it.day.format(shortDay) } ?: "—", Modifier.weight(1f))
        }
    }
}

@Composable
fun StatTile(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier
            .clip(MaterialTheme.shapes.medium)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .padding(horizontal = Spacing.md, vertical = Spacing.sm),
    ) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleMedium, maxLines = 1)
    }
}

/** One bar per day; tap a bar for its numbers. The dashed line is the daily goal. */
@Composable
fun DayBars(days: List<DayTotal>, goal: Int, height: androidx.compose.ui.unit.Dp = 140.dp, interactive: Boolean = true) {
    if (days.isEmpty()) return
    var selected by remember(days) { mutableStateOf<Int?>(null) }
    val top = maxOf(goal, days.maxOf { it.minutes }, 1)
    val bar = MaterialTheme.colorScheme.primary
    val muted = MaterialTheme.colorScheme.surfaceContainerHighest
    val sel = selected?.let { days.getOrNull(it) }
    if (interactive) {
        Text(
            if (sel != null) tr("${sel.day.format(dayLabel)}：${FocusStats.formatMinutes(sel.minutes)}，${sel.sessions} 場", "${sel.day.format(dayLabel)}: ${FocusStats.formatMinutes(sel.minutes)}, ${sel.sessions} sessions")
            else tr("點長條看當天的專注", "Tap a bar to see that day"),
            style = MaterialTheme.typography.bodyMedium,
            color = if (sel != null) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.testTag("bar-detail"),
        )
    }
    Box(Modifier.fillMaxWidth().height(height)) {
        // Goal line
        val goalFrac = goal.toFloat() / top
        Column(Modifier.fillMaxSize()) {
            Spacer(Modifier.weight((1f - goalFrac).coerceAtLeast(0.0001f)))
            Box(Modifier.fillMaxWidth().height(1.dp).background(MaterialTheme.colorScheme.outlineVariant))
            Spacer(Modifier.weight(goalFrac.coerceAtLeast(0.0001f)))
        }
        Row(
            Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(if (days.size > 10) 2.dp else 6.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            days.forEachIndexed { i, d ->
                val frac = d.minutes.toFloat() / top
                Column(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .then(
                            if (interactive) Modifier.clickable(role = Role.Button) { selected = if (selected == i) null else i }
                            else Modifier,
                        )
                        .semantics { contentDescription = "${d.day.format(dayLabel)} ${FocusStats.formatMinutes(d.minutes)}" },
                    verticalArrangement = Arrangement.Bottom,
                ) {
                    val shape = RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp)
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .fillMaxHeight(if (d.minutes > 0) frac.coerceAtLeast(0.03f) else 0.015f)
                            .clip(shape)
                            .background(
                                when {
                                    d.minutes == 0 -> muted
                                    selected == null || selected == i -> bar
                                    else -> bar.copy(alpha = 0.45f)
                                },
                            ),
                    )
                }
            }
        }
    }
    // Axis labels: first, middle and last day.
    Row(Modifier.fillMaxWidth()) {
        val labels = if (days.size <= 7) days.map { it.day.format(DateTimeFormatter.ofPattern("E", com.islandsurvival.app.domain.I18n.locale)).let { w -> if (com.islandsurvival.app.domain.I18n.isEnglish) w.take(1) else w.takeLast(1) } }
        else null
        if (labels != null) {
            labels.forEach { l ->
                Text(l, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            }
        } else {
            Text(days.first().day.format(shortDay), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.weight(1f))
            Text(days.last().day.format(shortDay), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** 12 weeks × 7 days, Monday on top; darker = more focus against the daily goal. */
@Composable
private fun HeatCalendar(days: List<DayTotal>, goal: Int) {
    var selected by remember(days) { mutableStateOf<DayTotal?>(null) }
    val primary = MaterialTheme.colorScheme.primary
    val empty = MaterialTheme.colorScheme.surfaceContainerHighest
    fun color(level: Int): Color = when (level) {
        0 -> empty
        1 -> primary.copy(alpha = 0.25f)
        2 -> primary.copy(alpha = 0.5f)
        3 -> primary.copy(alpha = 0.75f)
        else -> primary
    }
    val sel = selected
    Text(
        if (sel != null) tr("${sel.day.format(dayLabel)}：${FocusStats.formatMinutes(sel.minutes)}，${sel.sessions} 場", "${sel.day.format(dayLabel)}: ${FocusStats.formatMinutes(sel.minutes)}, ${sel.sessions} sessions") else tr("點格子看當天的專注", "Tap a square to see that day"),
        style = MaterialTheme.typography.bodyMedium,
        color = if (sel != null) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
    )
    val weeks = days.chunked(7)
    Row(horizontalArrangement = Arrangement.spacedBy(3.dp), modifier = Modifier.fillMaxWidth().testTag("heat-calendar")) {
        weeks.forEach { week ->
            Column(verticalArrangement = Arrangement.spacedBy(3.dp), modifier = Modifier.weight(1f)) {
                week.forEach { d ->
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(3.dp))
                            .background(color(FocusStats.heat(d.minutes, goal)))
                            .clickable(role = Role.Button) { selected = if (selected == d) null else d }
                            .semantics { contentDescription = "${d.day.format(dayLabel)} ${FocusStats.formatMinutes(d.minutes)}" },
                    )
                }
            }
        }
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        Text(tr("少", "Less"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        (0..4).forEach { Box(Modifier.size(12.dp).clip(RoundedCornerShape(3.dp)).background(color(it))) }
        Text(tr("多", "More"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(Spacing.sm))
        Text(tr("滿色＝達成每日目標兩倍", "Full colour = twice the daily goal"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Where the time went, by tag (one hue; the label carries the identity). */
@Composable
private fun TagsCard(s: StatsSummary) {
    AppCard(Modifier.testTag("stats-tags")) {
        SectionTitle(tr("專注在做什麼", "What you focused on"))
        val withTime = s.byTag.filter { it.minutes > 0 }
        if (withTime.isEmpty()) {
            HelpText(tr("專注時選標籤，這裡會分類統計", "Pick a tag when focusing to see a breakdown here"))
            return@AppCard
        }
        val top = withTime.maxOf { it.minutes }
        withTime.forEach { t ->
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(t.tag?.label ?: tr("未分類", "Untagged"), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                    Text(
                        "${FocusStats.formatMinutes(t.minutes)}・${t.minutes * 100 / s.totalMinutes.coerceAtLeast(1)}%",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Box(Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)).background(MaterialTheme.colorScheme.surfaceContainerHighest)) {
                    Box(
                        Modifier
                            .fillMaxWidth(t.minutes.toFloat() / top)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(4.dp))
                            .background(MaterialTheme.colorScheme.primary),
                    )
                }
                // Its subcategories (0.80.3), indented under it.
                t.subs.filter { it.minutes > 0 }.forEach { sub ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(start = Spacing.md).testTag("stats-sub-${t.tag?.name}-${sub.name}"),
                    ) {
                        Text("・${sub.name}", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                        Text(
                            "${FocusStats.formatMinutes(sub.minutes)}・${sub.minutes * 100 / t.minutes.coerceAtLeast(1)}%",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

/** The small card on 今日: this week's bars and a way into the full statistics. */
@Composable
fun WeekStatsCard(vm: GameViewModel) {
    val records by vm.sessionRecords.collectAsStateWithLifecycle()
    val today = vm.daily?.today ?: LocalDate.now()
    val goal = vm.daily?.goal ?: DailyRules.DEFAULT_GOAL
    val s = remember(records, today) {
        FocusStats.summarize(records, FocusStats.rangeStart(StatsRange.WEEK, today), today, ZoneId.systemDefault())
    }
    AppCard(Modifier.testTag("week-stats")) {
        SectionTitle(tr("近 7 天", "Last 7 days")) {
            TextButton(onClick = vm::openStats, modifier = Modifier.heightIn(min = TouchTarget).testTag("open-stats")) { Text(tr("專注統計", "Focus stats")) }
        }
        Text(
            tr("共 ${FocusStats.formatMinutes(s.totalMinutes)}・${s.completed} 場", "${FocusStats.formatMinutes(s.totalMinutes)} total・${s.completed} sessions"),
            style = MaterialTheme.typography.bodyLarge,
        )
        DayBars(s.days, goal, height = 72.dp, interactive = false)
    }
}
