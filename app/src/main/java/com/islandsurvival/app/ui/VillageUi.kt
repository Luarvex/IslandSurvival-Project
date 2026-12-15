package com.islandsurvival.app.ui

import com.islandsurvival.app.domain.tr
import androidx.compose.runtime.setValue

import androidx.compose.runtime.getValue

import androidx.compose.foundation.layout.height

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable

import androidx.compose.material3.OutlinedButton

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.islandsurvival.app.domain.Achievement
import com.islandsurvival.app.domain.AchievementMetric
import com.islandsurvival.app.domain.AchievementRules
import com.islandsurvival.app.domain.BuildingType
import com.islandsurvival.app.domain.Islander

/** A 12×12 pixel portrait drawn with the island's sprite palette. */
@Composable
fun PixelArt(rows: List<String>, modifier: Modifier = Modifier) {
    Canvas(modifier.aspectRatio(1f)) {
        val px = size.width / 12f
        rows.forEachIndexed { y, row ->
            row.forEachIndexed { x, ch ->
                val c = Sprites.palette[ch] ?: return@forEachIndexed
                drawRect(c, topLeft = Offset(x * px, y * px), size = Size(px + 0.5f, px + 0.5f))
            }
        }
    }
}

/** 今日 → 島上生活: each stall's progress bar (a full one opens the 出餐 game) and the islanders' requests. */
@Composable
fun VillageCard(vm: GameViewModel) {
    val v = vm.village
    AppCard(Modifier.testTag("village")) {
        SectionTitle(tr("島上生活", "Island life"))
        // Stalls
        Row(verticalAlignment = Alignment.CenterVertically) {
            BadgeIcon(Badge.COINS, contentDescription = null)
            Spacer(Modifier.width(Spacing.sm))
            Column(Modifier.weight(1f)) {
                Text(tr("攤位", "Stalls"), style = MaterialTheme.typography.titleSmall)
                HelpText(
                    if (v.stalls.isEmpty()) {
                        tr("到商店買攤位放到島上，專注的時間會累積營業進度", "Buy stalls in the shop and place them; your focus time builds up their business")
                    } else {
                        tr("最多同時營業 ${v.stallSlots} 個", "Up to ${v.stallSlots} open at once") +
                            (v.landForNextStall?.let { tr("・再開拓 $it 格能多開一個", "・claim $it more tiles to open another") } ?: "") +
                            tr("。同款攤位每多一個，該款營業收入 +${com.islandsurvival.app.domain.StallRules.SAME_KIND_PERCENT}%（最多 +${com.islandsurvival.app.domain.StallRules.SAME_KIND_MAX_PERCENT}%）",
                                ". Each more stall of a kind: that kind's takings +${com.islandsurvival.app.domain.StallRules.SAME_KIND_PERCENT}% (up to +${com.islandsurvival.app.domain.StallRules.SAME_KIND_MAX_PERCENT}%)")
                    },
                    modifier = Modifier.testTag("stall-slots"),
                )
            }
        }
        v.stalls.forEach { st -> StallRow(vm, st) }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        // Islanders
        if (v.islanders.isEmpty()) {
            HelpText(tr("蓋房屋，島民就會搬來", "Build houses and islanders will move in"))
        }
        v.islanders.forEach { i ->
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { vm.islanderOpen = i.who }.testTag("islander-${i.who.name}")) {
                PixelArt(i.who.art, Modifier.size(40.dp).semantics { contentDescription = i.who.label })
                Spacer(Modifier.width(Spacing.md))
                Column(Modifier.weight(1f)) {
                    Text("${i.who.role}・${i.who.label}" + if (i.hearts > 0) " " + "♥".repeat(i.hearts) else "", style = MaterialTheme.typography.titleSmall)
                    Text(
                        tr("「${i.request.type.title}」", "“${i.request.type.title}”") + if (!i.request.done) tr("（${i.request.shown}/${i.request.type.target}）", " (${i.request.shown}/${i.request.type.target})") else "",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                when {
                    i.claimed -> Text(tr("已道謝", "Thanked"), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    i.request.done -> Button(
                        onClick = { vm.claimIslander(i.who) },
                        modifier = Modifier.heightIn(min = TouchTarget).testTag("claim-islander-${i.who.name}"),
                    ) { Text(tr("收下謝禮", "Accept the thanks")) }
                }
            }
        }
        v.next?.let { n ->
            HelpText(tr("再多 ${n.houses - v.houses} 間房屋，${n.role}${n.label}就會搬來", "${n.houses - v.houses} more houses and ${n.role} ${n.label} moves in"))
        }
    }
}

/** 今日: achievements and the collection book, with how far along they are. */
@Composable
fun ProgressCard(vm: GameViewModel) {
    val v = vm.village
    val claimable = v.claimableAchievements.size
    val done = v.claimedAchievements.count { k -> Achievement.entries.any { it.key == k } }
    val total = BuildingType.entries.count { AchievementRules.collectible(it) && (it in v.collected || com.islandsurvival.app.domain.Reveal.building(it)) }
    val have = v.collected.count { AchievementRules.collectible(it) }
    AppCard(Modifier.testTag("progress-card")) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            BadgeIcon(Badge.MEDAL, contentDescription = null)
            Spacer(Modifier.width(Spacing.sm))
            Column(Modifier.weight(1f)) {
                Text(tr("成就 $done / ${Achievement.entries.size}", "Achievements $done / ${Achievement.entries.size}"), style = MaterialTheme.typography.titleSmall)
                if (claimable > 0) HelpText(tr("有 $claimable 個可以領獎", "$claimable ready to claim"), color = MaterialTheme.colorScheme.primary)
            }
            TextButton(onClick = vm::openAchievements, modifier = Modifier.heightIn(min = TouchTarget).testTag("open-achievements")) { Text(tr("查看", "View")) }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            BadgeIcon(Badge.BOOK, contentDescription = null)
            Spacer(Modifier.width(Spacing.sm))
            Text(tr("建築圖鑑 $have / $total", "Building collection $have / $total"), style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
            TextButton(onClick = vm::openCollection, modifier = Modifier.heightIn(min = TouchTarget).testTag("open-collection")) { Text(tr("查看", "View")) }
        }
    }
}

@Composable
fun AchievementsScreen(vm: GameViewModel) {
    val v = vm.village
    LazyColumn(
        Modifier.fillMaxSize().testTag("achievements-list"),
        contentPadding = PaddingValues(start = Spacing.lg, end = Spacing.lg, bottom = Spacing.xl),
        verticalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        item { ScreenHeader(tr("成就", "Achievements"), onBack = { vm.route = Route.Tabs }, modifier = Modifier.bleed(Spacing.lg)) }
        // 1.0.0: what to chase next, and claiming everything reached in one go.
        item(key = "next") {
            val next = AchievementRules.next(v.stats)
            AppCard(Modifier.testTag("ach-next"), color = MaterialTheme.colorScheme.secondaryContainer) {
                SectionTitle(tr("下一個目標", "Next goals"))
                if (next.isEmpty()) HelpText(tr("所有成就都達成了，太厲害了！", "Every achievement reached. Amazing!"))
                next.forEach { a ->
                    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs), modifier = Modifier.testTag("next-${a.name}")) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(a.title, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                            Text("${v.stats.value(a.metric)} / ${a.target} ${a.metric.unit}", style = MaterialTheme.typography.labelLarge)
                        }
                        HelpText(a.metric.label)
                        LinearMeter(AchievementRules.progress(a, v.stats), MaterialTheme.colorScheme.primary)
                    }
                }
                if (v.claimableAchievements.size > 1) {
                    Button(
                        onClick = vm::claimAllAchievements,
                        modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget).testTag("claim-all-achievements"),
                    ) { Text(tr("全部領取（${v.claimableAchievements.size}）", "Claim all (${v.claimableAchievements.size})")) }
                }
            }
        }
        AchievementMetric.entries.forEach { m ->
            item(key = m.name) {
                AppCard {
                    SectionTitle(m.label) {
                        Text("${v.stats.value(m)} ${m.unit}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Achievement.entries.filter { it.metric == m }.forEach { a ->
                        val reached = AchievementRules.reached(a, v.stats)
                        val claimed = a.key in v.claimedAchievements
                        Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs), modifier = Modifier.testTag("ach-${a.name}")) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(a.title, style = MaterialTheme.typography.bodyLarge)
                                    HelpText(
                                        tr("${a.target} ${m.unit}・金幣 ${a.coins}", "${a.target} ${m.unit}・coins ${a.coins}") + if (a.diamonds > 0) tr("、鑽石 ${a.diamonds}", ", diamonds ${a.diamonds}") else "",
                                    )
                                }
                                when {
                                    claimed -> Text(tr("已領取", "Claimed"), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    reached -> Button(
                                        onClick = { vm.claimAchievement(a) },
                                        modifier = Modifier.heightIn(min = TouchTarget).testTag("claim-${a.name}"),
                                    ) { Text(tr("領取", "Claim")) }
                                }
                            }
                            if (!reached) LinearMeter(AchievementRules.progress(a, v.stats), MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
        }
    }
}

/** Every building that can be bought or earned; the ones not collected yet are faded. */
@Composable
fun CollectionScreen(vm: GameViewModel) {
    val collected = vm.village.collected
    // A later month's pass buildings stay out until their month (1.0.0).
    val all = BuildingType.entries.filter { AchievementRules.collectible(it) && (it in collected || com.islandsurvival.app.domain.Reveal.building(it)) }
    val have = all.count { it in collected }
    LazyVerticalGrid(
        columns = GridCells.Adaptive(76.dp),
        modifier = Modifier.fillMaxSize().testTag("collection-grid"),
        contentPadding = PaddingValues(start = Spacing.lg, end = Spacing.lg, bottom = Spacing.xl),
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            ScreenHeader(tr("建築圖鑑", "Building collection"), tr("已收集 $have / ${all.size}", "$have / ${all.size} collected"), onBack = { vm.route = Route.Tabs }, modifier = Modifier.bleed(Spacing.lg))
        }
        items(all, key = { it.name }) { t ->
            val owned = t in collected
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.semantics { contentDescription = t.label + if (owned) tr("，已收集", ", collected") else tr("，還沒收集", ", not collected yet") },
            ) {
                SpriteIcon(t, Modifier.fillMaxWidth().padding(Spacing.xs).alpha(if (owned) 1f else 0.25f))
                Text(
                    t.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (owned) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

/** One stall: its bar of focused minutes, and 營業 once it is full. */
@Composable
private fun StallRow(vm: GameViewModel, st: com.islandsurvival.app.data.GameRepository.StallState) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.testTag("stall-${st.id}")) {
        SpriteIcon(st.type, Modifier.size(40.dp))
        Spacer(Modifier.width(Spacing.md))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(st.type.label, style = MaterialTheme.typography.titleSmall)
            if (st.bonusPercent > 0) {
                Text(
                    tr("同款 ×${st.sameKind}：收入 +${st.bonusPercent}%", "${st.sameKind} of a kind: takings +${st.bonusPercent}%"),
                    style = MaterialTheme.typography.labelMedium,
                    color = LocalGameTokens.current.success,
                    modifier = Modifier.testTag("stall-bonus-${st.id}"),
                )
            }
            if (st.open) {
                LinearMeter(st.progress, if (st.ready) LocalGameTokens.current.success else MaterialTheme.colorScheme.primary, height = 8.dp)
                HelpText(
                    if (st.ready) tr("可以營業了！約 ${st.reward} 金幣起", "Ready to open! From about ${st.reward} coins") else tr("專注 ${st.minutes} / ${st.fill} 分・滿了約 ${st.reward} 金幣", "Focus ${st.minutes} / ${st.fill} min・about ${st.reward} coins when full"),
                )
            } else {
                HelpText(tr("休息中：領土越大能同時營業越多攤位", "Closed: a bigger island lets more stalls open at once"))
            }
        }
        if (st.open) {
            Spacer(Modifier.width(Spacing.sm))
            FilledTonalButton(
                onClick = { vm.openStall(st.id) },
                enabled = st.ready,
                modifier = Modifier.heightIn(min = TouchTarget).testTag("open-stall-${st.id}"),
            ) { Text(tr("營業", "Open")) }
        }
    }
}

/**
 * One round of business (出餐): three customers order from the stall; a marker sweeps across a
 * bar and 出餐 stops it. In the green zone is 不錯, in its middle 完美, and both add a tip. The
 * stall's coins are paid either way.
 */
@Composable
fun StallGameSheet(vm: GameViewModel, g: GameViewModel.StallGameUi) {
    androidx.compose.material3.ModalBottomSheet(
        modifier = Modifier.buttonSounds(),
        onDismissRequest = vm::closeStall,
        sheetState = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            Modifier.fillMaxWidth().padding(start = Spacing.lg, end = Spacing.lg, bottom = Spacing.xl).testTag("stall-sheet"),
            verticalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SpriteIcon(g.stall.type, Modifier.size(40.dp))
                Spacer(Modifier.width(Spacing.sm))
                Text(tr("${g.stall.type.label} 營業中", "${g.stall.type.label} is open"), style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                // One dot per customer: filled once served, coloured by how it went.
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    repeat(com.islandsurvival.app.domain.StallGame.ROUNDS) { i ->
                        val grade = g.grades.getOrNull(i)
                        androidx.compose.foundation.layout.Box(
                            Modifier.size(12.dp).background(
                                when (grade) {
                                    com.islandsurvival.app.domain.ServeGrade.PERFECT -> LocalGameTokens.current.success
                                    com.islandsurvival.app.domain.ServeGrade.GOOD -> MaterialTheme.colorScheme.primary
                                    com.islandsurvival.app.domain.ServeGrade.OK -> MaterialTheme.colorScheme.outline
                                    null -> MaterialTheme.colorScheme.surfaceContainerHighest
                                },
                                androidx.compose.foundation.shape.CircleShape,
                            ),
                        )
                    }
                }
            }
            g.reaction?.let { HelpText(it, color = MaterialTheme.colorScheme.primary, modifier = Modifier.testTag("stall-reaction")) }
            if (!g.finished) {
                val (who, dish) = g.orders[g.round]
                AppCard(Modifier.testTag("stall-customer")) {
                    Text(tr("$who：「請給我一份$dish！」", "$who: “One $dish, please!”"), style = MaterialTheme.typography.bodyLarge)
                    HelpText(tr("在綠色區間按「出餐」，正中間是完美", "Tap “Serve” in the green zone; the middle is perfect"))
                }
                ServeBar(g, onServe = vm::serveDish)
            } else {
                val bonus = com.islandsurvival.app.domain.StallGame.bonusPercent(g.grades)
                Text(
                    g.grades.joinToString(tr("・", " · ")) { it.label },
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    when (val paid = g.paid) {
                        null -> tr("結帳中……", "Checking out……")
                        0 -> tr("這次沒有營業成功，稍後再試", "That didn’t work out. Try again later")
                        else -> tr("收入 $paid 金幣", "Earned $paid coins") + if (bonus > 0) tr("（含小費 +$bonus%）", " (incl. a +$bonus% tip)") else ""
                    },
                    style = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier.testTag("stall-done"),
                )
                HelpText(tr("進度條重新開始累積，專注滿 ${g.stall.fill} 分鐘就能再營業", "The bar starts filling again: ${g.stall.fill} minutes of focus to open again"))
                Button(
                    onClick = vm::closeStall,
                    enabled = g.paid != null,
                    modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget).testTag("stall-close"),
                ) { Text(tr("收下", "Take it")) }
            }
        }
    }
}

/** The sweeping marker, the green zone and the 出餐 button. */
@Composable
private fun ServeBar(g: GameViewModel.StallGameUi, onServe: (Float) -> Unit) {
    val center = g.zones[g.round]
    val half = g.zoneHalf
    var marker by androidx.compose.runtime.remember(g.round) { androidx.compose.runtime.mutableFloatStateOf(0f) }
    androidx.compose.runtime.LaunchedEffect(g.round) {
        val start = androidx.compose.runtime.withFrameNanos { it }
        while (true) {
            androidx.compose.animation.core.withInfiniteAnimationFrameMillis { ms ->
                marker = com.islandsurvival.app.domain.StallGame.marker(ms - start / 1_000_000, g.speed)
            }
        }
    }
    val success = LocalGameTokens.current.success
    val track = MaterialTheme.colorScheme.surfaceContainerHighest
    val ink = MaterialTheme.colorScheme.onSurface
    androidx.compose.foundation.Canvas(Modifier.fillMaxWidth().height(40.dp).testTag("serve-bar")) {
        val r = androidx.compose.ui.geometry.CornerRadius(size.height / 2)
        drawRoundRect(track, cornerRadius = r)
        val z0 = (center - half).coerceAtLeast(0f) * size.width
        val z1 = (center + half).coerceAtMost(1f) * size.width
        drawRect(success.copy(alpha = 0.45f), topLeft = androidx.compose.ui.geometry.Offset(z0, 0f), size = androidx.compose.ui.geometry.Size(z1 - z0, size.height))
        val p0 = (center - half * 0.35f) * size.width
        val p1 = (center + half * 0.35f) * size.width
        drawRect(success, topLeft = androidx.compose.ui.geometry.Offset(p0, 0f), size = androidx.compose.ui.geometry.Size(p1 - p0, size.height))
        val x = marker * size.width
        drawRect(ink, topLeft = androidx.compose.ui.geometry.Offset(x - 3f, -4f), size = androidx.compose.ui.geometry.Size(6f, size.height + 8f))
    }
    Button(
        onClick = { onServe(marker) },
        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).testTag("serve-dish"),
    ) { Text(tr("出餐", "Serve"), style = MaterialTheme.typography.titleMedium) }
}
