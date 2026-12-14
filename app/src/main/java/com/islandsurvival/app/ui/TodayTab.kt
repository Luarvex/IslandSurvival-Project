package com.islandsurvival.app.ui

import com.islandsurvival.app.domain.tr
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab as M3Tab
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.islandsurvival.app.domain.DailyQuests
import com.islandsurvival.app.domain.DailyRules
import com.islandsurvival.app.domain.DriftLoot
import com.islandsurvival.app.domain.FocusStatus
import com.islandsurvival.app.domain.StreakRules
import com.islandsurvival.app.domain.Territory
import java.text.SimpleDateFormat
import java.time.format.DateTimeFormatter
import java.util.Date
import java.util.Locale

private val dayTitle: DateTimeFormatter get() = DateTimeFormatter.ofPattern(tr("M 月 d 日 EEEE", "EEEE, MMMM d"), com.islandsurvival.app.domain.I18n.locale)
private val recordTime = SimpleDateFormat("MM/dd HH:mm", Locale.ROOT) // digits only

/** Today tab: bookmarks for the day (goal, streak, island life), quests and the monthly pass. */
@Composable
fun TodayTab(vm: GameViewModel, modifier: Modifier = Modifier) {
    val d = vm.daily

    Column(modifier.fillMaxSize()) {
    ScreenHeader(tr("任務", "Quests"), d?.today?.format(dayTitle))
    // Bookmark-like tabs, the same as the shop's.
    PrimaryTabRow(selectedTabIndex = vm.todaySection.ordinal, modifier = Modifier.testTag("today-sections")) {
        TodaySection.entries.forEach { sec ->
            M3Tab(
                selected = vm.todaySection == sec,
                onClick = { vm.todaySection = sec },
                text = {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                        Text(sec.label, maxLines = 1)
                        if (vm.claimableIn(sec) > 0) RedDot(Modifier.testTag("today-dot-${sec.name}"))
                    }
                },
                modifier = Modifier.heightIn(min = TouchTarget).testTag("today-tab-${sec.name}"),
            )
        }
    }
    // Each bookmark has its own scroll, from the top (0.84.0: 總覽 opened scrolled as far as 通行證 was).
    androidx.compose.runtime.key(vm.todaySection) {
    LazyColumn(
        Modifier.fillMaxSize().testTag("today-list"),
        contentPadding = PaddingValues(start = Spacing.lg, end = Spacing.lg, top = Spacing.md, bottom = Spacing.xl),
        verticalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        if (d == null) return@LazyColumn
        when (vm.todaySection) {
            TodaySection.OVERVIEW -> {
                vm.holiday?.let { h -> item(key = "holiday") { HolidayCard(vm, h) } }
                item(key = "next-step") { NextStepCard(vm) }
                item(key = "guest-backup") { GuestBackupCard(vm) }
                vm.weeklyRecap?.let { r -> item(key = "recap") { WeeklyRecapCard(vm, r) } }
                vm.surveys.forEach { sv -> item(key = "survey-${sv.id}") { SurveyCard(vm, sv) } }
                item(key = "sleep") { SleepRewardCard(vm) }
                item(key = "goal") { GoalCard(vm, d) }
                item(key = "streak") { StreakCard(vm, d) }
                item(key = "phase") { DayPhaseCard(vm) }
                // 島上生活: the stalls' takings and the islanders.
                item(key = "village") { VillageCard(vm) }
                item(key = "prosperity") { ProsperityCard(vm) }
            }
            TodaySection.QUESTS -> {
                item(key = "starter") { StarterPassCard(vm) }
                item(key = "newbie") { NewbieCard(vm) }
                item(key = "quests") { QuestsCard(vm, d) }
                item(key = "mine") { MineCard(vm, d.today) }
                item(key = "ad") { AdCard(vm) }
                item(key = "member-daily") { MemberDailyCard(vm) }
            }
            TodaySection.PASS -> passItems(vm)
        }
    }
    }
    }

    vm.chestReward?.let { item -> ChestDialog(item.label, item) { vm.chestReward = null } }
    vm.passReward?.let { lines -> PassRewardDialog(lines) { vm.passReward = null } }
    vm.surveyOpen?.let { SurveyDialog(vm, it) }
}

internal fun androidx.compose.foundation.lazy.LazyListScope.recordItems(
    vm: GameViewModel,
    recent: List<com.islandsurvival.app.data.FocusSessionEntity>,
) {
        items(recent, key = { it.id }) { s ->
            val status = FocusStatus.valueOf(s.status)
            AppCard(
                Modifier
                    .clip(MaterialTheme.shapes.extraLarge)
                    .clickable(onClickLabel = tr("看這次的結算", "See this session’s result")) { vm.route = Route.Result(s.id) }
                    .testTag("record-${s.id}"),
            ) {
                ListRow(
                    title = tr("${statusLabel(status)}・${s.effectiveMinutes ?: 0}/${s.targetMinutes} 分", "${statusLabel(status)}・${s.effectiveMinutes ?: 0}/${s.targetMinutes} min") +
                        (com.islandsurvival.app.domain.FocusLabel.parse(s.tag)?.let { "・${it.label}" } ?: ""),
                    supporting = recordTime.format(Date(s.wallStartMs)) +
                        tr("　XP ${signed(s.xpGained ?: 0)}　金幣 ${signed(s.coinsGained ?: 0)}　HP ${signed(s.hpDelta ?: 0)}", "  XP ${signed(s.xpGained ?: 0)}  Coins ${signed(s.coinsGained ?: 0)}  HP ${signed(s.hpDelta ?: 0)}"),
                    glyph = if (status == FocusStatus.COMPLETED || status == FocusStatus.UNVERIFIED) Glyph.CHECK else Glyph.HOURGLASS,
                    glyphTint = if (status == FocusStatus.COMPLETED) LocalGameTokens.current.success else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
}

@Composable
private fun GoalCard(vm: GameViewModel, d: DailyUi) {
    val game = LocalGameTokens.current
    AppCard(Modifier.testTag("goal-card")) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.lg)) {
            ProgressRing(
                fraction = d.minutes / d.goal.toFloat(),
                color = if (d.goalReached) game.success else MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(104.dp).semantics { stateDescription = tr("今日已專注 ${d.minutes} 分鐘，目標 ${d.goal} 分鐘", "${d.minutes} minutes of focus today, goal ${d.goal} minutes") },
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("${d.minutes}", style = MaterialTheme.typography.headlineMedium, maxLines = 1, softWrap = false)
                    Text(tr("/ ${d.goal} 分", "/ ${d.goal} min"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                Text(tr("今日目標", "Today’s goal"), style = MaterialTheme.typography.titleMedium)
                Text(
                    if (d.goalReached) tr("已達成！今天的島已經收成了", "Done! Today’s harvest is in") else tr("還差 ${d.goal - d.minutes} 分鐘", "${d.goal - d.minutes} minutes to go"),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        when {
            d.goalReached && !d.chestOpened -> Button(
                onClick = vm::openChest,
                modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget).testTag("btn-chest"),
            ) {
                BadgeIcon(Badge.CHEST, contentDescription = null)
                Spacer(Modifier.width(Spacing.sm))
                Text(tr("打開今日寶箱", "Open today’s chest"))
            }
            d.chestOpened -> HelpText(tr("今日寶箱已開啟，明天再來", "Today’s chest is open. Come back tomorrow"))
            else -> HelpText(tr("達成目標開寶箱", "Reach the goal to open the chest"))
        }
    }
}

@Composable
private fun StreakCard(vm: GameViewModel, d: DailyUi) {
    val game = LocalGameTokens.current
    AppCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
            Box(
                Modifier.size(56.dp).clip(MaterialTheme.shapes.medium).background(MaterialTheme.colorScheme.surfaceContainerHigh),
                contentAlignment = Alignment.Center,
            ) { BadgeIcon(Badge.FLAME, contentDescription = null, size = IconSize.xl) }
            Column(Modifier.weight(1f)) {
                Text(tr("連續 ${d.streak.count} 天", "${d.streak.count}-day streak"), style = MaterialTheme.typography.titleLarge)
                Text(
                    when {
                        d.vacationToday -> tr("今天休假：不算進連續，也不會中斷", "Day off: it neither counts nor breaks the streak")
                        d.reachedToday -> tr("今天已經算進去了", "Today already counts")
                        else -> tr("今天完成任一每日任務就能延續", "Finish any daily quest today to keep it going")
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            StatPill(Badge.MEDAL, tr("最佳 ${d.streak.best}", "Best ${d.streak.best}"), tr("最佳紀錄", "Best streak"))
            Row(
                Modifier.clip(RoundedCornerShape(50)).background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .heightIn(min = 32.dp).padding(horizontal = Spacing.md, vertical = Spacing.xs)
                    .semantics(mergeDescendants = true) {},
                verticalAlignment = Alignment.CenterVertically,
            ) {
                GlyphIcon(Glyph.TICKET, contentDescription = tr("休息券", "Rest tickets"), size = IconSize.md, tint = MaterialTheme.colorScheme.tertiary)
                Spacer(Modifier.width(Spacing.sm))
                Text(tr("休息券 ${vm.amount(d.streak.restTickets)}", "Rest tickets ${vm.amount(d.streak.restTickets)}"), style = MaterialTheme.typography.labelLarge)
            }
        }
        StreakRules.nextMilestone(d.streak.count)?.let { (days, type) ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
                SpriteIcon(type, Modifier.size(40.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    Text(tr("連續 $days 天得到「${type.label}」", "A $days-day streak gets you “${type.label}”"), style = MaterialTheme.typography.bodyMedium)
                    LinearMeter(d.streak.count / days.toFloat(), game.flame)
                }
            }
        }
        HelpText(tr("每天做完一個任務 +1，沒空用休假券", "Each day with a finished quest is +1; use a rest ticket when you can’t"))
    }
}

@Composable
private fun QuestsCard(vm: GameViewModel, d: DailyUi) {
    AppCard(Modifier.testTag("quests-card")) {
        SectionTitle(tr("今日任務", "Today’s quests")) {
            Text(
                "${d.quests.count { it.claimed }}/${d.quests.size}",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        d.quests.forEachIndexed { i, q ->
            if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Row(
                Modifier.fillMaxWidth().heightIn(min = 56.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.md),
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    Text(
                        q.progress.type.title,
                        style = MaterialTheme.typography.bodyLarge,
                        color = if (q.claimed) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        LinearMeter(q.progress.shown / q.progress.type.target.toFloat(), MaterialTheme.colorScheme.secondary, Modifier.width(72.dp), height = 6.dp)
                        Text(
                            tr("  ${q.progress.shown}/${q.progress.type.target}　", "  ${q.progress.shown}/${q.progress.type.target}  "),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        BadgeIcon(Badge.COIN, contentDescription = tr("金幣", "Coins"), size = IconSize.sm)
                        Spacer(Modifier.width(Spacing.xs))
                        Text("${vm.questCoins(q.progress.type.reward)}", style = MaterialTheme.typography.bodySmall)
                        Spacer(Modifier.width(Spacing.sm))
                        BadgeIcon(Badge.FLAG, contentDescription = tr("開拓旗", "Flags"), size = IconSize.sm)
                        Spacer(Modifier.width(Spacing.xs))
                        Text("${Territory.FLAGS_PER_QUEST}", style = MaterialTheme.typography.bodySmall)
                    }
                }
                when {
                    q.claimed -> GlyphIcon(Glyph.CHECK, contentDescription = tr("已領取", "Claimed"), tint = LocalGameTokens.current.success)
                    q.progress.done -> FilledTonalButton(
                        onClick = { vm.claimQuest(q.progress.type) },
                        modifier = Modifier.heightIn(min = TouchTarget),
                    ) { Text(tr("領取", "Claim")) }
                    else -> Spacer(Modifier.width(1.dp))
                }
            }
        }
        if (d.allQuestsClaimed && !d.bonusClaimed) {
            Button(
                onClick = vm::claimQuestBonus,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget),
            ) { Text(tr("全部完成！領取 ${vm.questCoins(DailyQuests.ALL_DONE_BONUS)} 金幣＋${Territory.FLAGS_ALL_QUESTS} 面開拓旗", "All done! Claim ${vm.questCoins(DailyQuests.ALL_DONE_BONUS)} coins + ${Territory.FLAGS_ALL_QUESTS} flags")) }
        } else if (d.bonusClaimed) {
            HelpText(tr("今日任務全清", "All of today’s quests are done"))
        }
    }
}

@Composable
fun ChestDialog(name: String, item: com.islandsurvival.app.domain.BuildingType, onDismiss: () -> Unit) {
    AlertDialog(
        modifier = Modifier.buttonSounds(),
        onDismissRequest = onDismiss,
        title = { Text(tr("今日寶箱", "Today’s chest")) },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                Box(
                    Modifier.size(112.dp).clip(MaterialTheme.shapes.large).background(MaterialTheme.colorScheme.surfaceContainerHigh),
                    contentAlignment = Alignment.Center,
                ) { SpriteIcon(item, Modifier.size(84.dp)) }
                Spacer(Modifier.size(Spacing.md))
                Text(tr("撿到了「$name」！", "Found “$name”!"), style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    BadgeIcon(Badge.COIN, contentDescription = null, size = IconSize.sm)
                    Spacer(Modifier.width(Spacing.xs))
                    Text(tr("+${DailyRules.CHEST_COINS} 金幣", "+${DailyRules.CHEST_COINS} coins"), style = MaterialTheme.typography.bodyLarge)
                }
                Spacer(Modifier.size(Spacing.sm))
                HelpText(tr("已放進背包", "Added to your bag"), Modifier.padding(bottom = Spacing.xs))
                Text(
                    tr("機率：", "Odds: ") + DriftLoot.TABLE.joinToString(tr("、", ", ")) { "${it.first.label} ${DriftLoot.percent(it.first)}%" },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        },
        confirmButton = { TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = TouchTarget)) { Text(tr("收下", "Take it")) } },
    )
}

/** 1.0.0: playing without an account, the island lives only on this phone; ask to sign in. */
@Composable
fun GuestBackupCard(vm: GameViewModel) {
    val player by vm.player.collectAsStateWithLifecycle()
    val p = player ?: return
    if (!vm.showGuestBackup(com.islandsurvival.app.domain.Progression.levelFor(p.xp))) return
    val context = androidx.compose.ui.platform.LocalContext.current
    AppCard(Modifier.testTag("guest-backup"), color = MaterialTheme.colorScheme.tertiaryContainer) {
        Text(tr("把島備份到雲端", "Back up your island"), style = MaterialTheme.typography.titleMedium, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
        HelpText(tr(
            "現在島只存在這支手機上，換手機或刪掉 App 就不見了。登入 Google 帳號就會自動備份，也能加好友、送禮、上排行榜。",
            "Right now your island lives only on this phone: a new phone or reinstalling loses it. Sign in with Google to back it up, and to add friends, send gifts and join the leaderboards.",
        ))
        Button(
            onClick = { vm.signInWithGoogle(context) },
            enabled = !vm.cloudBusy,
            modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget).testTag("guest-backup-go"),
        ) { Text(tr("用 Google 登入", "Sign in with Google")) }
        TextButton(
            onClick = vm::snoozeGuestBackup,
            modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget).testTag("guest-backup-later"),
        ) { Text(tr("之後再說", "Later")) }
    }
}

/** 1.0.0: a greeting on Taiwan's holidays; the events on now (節日活動 from the admin site) one tap away. */
@Composable
fun HolidayCard(vm: GameViewModel, h: com.islandsurvival.app.domain.Holiday) {
    AppCard(Modifier.testTag("holiday"), color = MaterialTheme.colorScheme.primaryContainer) {
        Text(h.title, style = MaterialTheme.typography.titleLarge, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
        Text(h.greeting, style = MaterialTheme.typography.bodyMedium)
        val events = vm.livePill() != null
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            TextButton(
                onClick = vm::dismissHoliday,
                modifier = Modifier.weight(1f).heightIn(min = TouchTarget).testTag("holiday-dismiss"),
            ) { Text(tr("收起", "Put away")) }
            if (events) {
                Button(
                    onClick = vm::showLiveEvents,
                    modifier = Modifier.weight(1f).heightIn(min = TouchTarget).testTag("holiday-events"),
                ) { Text(tr("看節日活動", "Holiday events")) }
            }
        }
    }
}

/** 1.0.0: last week in numbers (Monday to Wednesday), with a picture to share. */
@Composable
fun WeeklyRecapCard(vm: GameViewModel, r: com.islandsurvival.app.domain.WeeklyRecap) {
    AppCard(Modifier.testTag("recap")) {
        Text(tr("上週專注週報", "Last week's focus"), style = MaterialTheme.typography.labelLarge)
        Text(r.range, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            r.hoursText,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.testTag("recap-hours"),
        )
        Text(r.headline, style = MaterialTheme.typography.titleSmall, modifier = Modifier.testTag("recap-headline"))
        val rows = buildList {
            add(tr("完成專注", "Sessions") to tr("${r.sessions} 次", "${r.sessions}"))
            add(tr("專注天數", "Focus days") to tr("${r.focusDays} / 7 天", "${r.focusDays} / 7"))
            r.bestDay?.let { add(tr("最認真的一天", "Best day") to "${com.islandsurvival.app.domain.WeeklyRecaps.dayName(it)}・${com.islandsurvival.app.domain.WeeklyRecaps.hours(r.bestMinutes)}") }
            if (r.placed > 0) add(tr("島上新蓋", "Built") to tr("${r.placed} 樣", "${r.placed}"))
        }
        rows.forEach { (k, v) ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(k, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(v, style = MaterialTheme.typography.bodyMedium, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            TextButton(
                onClick = vm::dismissRecap,
                modifier = Modifier.weight(1f).heightIn(min = TouchTarget).testTag("recap-dismiss"),
            ) { Text(tr("收起", "Put away")) }
            Button(
                onClick = { vm.shareRecap() },
                modifier = Modifier.weight(1f).heightIn(min = TouchTarget).testTag("recap-share"),
            ) { Text(tr("分享", "Share")) }
        }
    }
}

/** 「下一步」 (1.0.0): one suggestion at the top of 總覽, with a button that goes there. */
@Composable
fun NextStepCard(vm: GameViewModel) {
    val player by vm.player.collectAsStateWithLifecycle()
    val p = player ?: return
    val step = vm.nextStep(p)
    val urgent = step.kind == com.islandsurvival.app.domain.NextStepKind.FOCUS_SAVE || step.kind == com.islandsurvival.app.domain.NextStepKind.REPAIR
    AppCard(
        Modifier.testTag("next-step"),
        color = if (urgent) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.secondaryContainer,
    ) {
        Text(tr("下一步", "Next step"), style = MaterialTheme.typography.labelLarge)
        Text(step.title, style = MaterialTheme.typography.titleMedium, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold, modifier = Modifier.testTag("next-step-title"))
        HelpText(step.detail)
        if (step.kind != com.islandsurvival.app.domain.NextStepKind.CLAIM_OVERVIEW) {
            FilledTonalButton(
                onClick = { vm.doNextStep(step.kind) },
                modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget).testTag("next-step-go"),
            ) { Text(step.action) }
        }
    }
}
