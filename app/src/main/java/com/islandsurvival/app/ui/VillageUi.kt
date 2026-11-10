package com.islandsurvival.app.ui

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

/** 今日 → 島上生活: the stalls' till (served customer by customer) and the islanders' requests. */
@Composable
fun VillageCard(vm: GameViewModel) {
    val v = vm.village
    AppCard(Modifier.testTag("village")) {
        SectionTitle("島上生活")
        // Stalls
        Row(verticalAlignment = Alignment.CenterVertically) {
            BadgeIcon(Badge.COINS, contentDescription = null)
            Spacer(Modifier.width(Spacing.sm))
            Column(Modifier.weight(1f)) {
                Text("攤位收成", style = MaterialTheme.typography.titleSmall)
                HelpText(
                    when {
                        v.stalls == 0 -> "蓋攤位後，專注時就會幫你賺金幣"
                        v.harvest >= v.capacity -> "收銀台滿了：客人在排隊，快開店"
                        v.harvest > 0 -> "收銀台有 ${v.harvest} 金幣，開店招呼客人收下（也可以點島上的攤位）"
                        else -> "${v.stalls} 個攤位，專注時會累積金幣"
                    },
                )
            }
            if (v.stalls > 0) {
                FilledTonalButton(
                    onClick = { vm.openStall() },
                    enabled = v.harvest > 0,
                    modifier = Modifier.heightIn(min = TouchTarget).testTag("collect-harvest"),
                ) { Text(if (v.harvest > 0) "開店" else "還沒有") }
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        // Islanders
        if (v.islanders.isEmpty()) {
            HelpText("蓋房屋，島民就會搬來")
        }
        v.islanders.forEach { i ->
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.testTag("islander-${i.who.name}")) {
                PixelArt(i.who.art, Modifier.size(40.dp).semantics { contentDescription = i.who.label })
                Spacer(Modifier.width(Spacing.md))
                Column(Modifier.weight(1f)) {
                    Text("${i.who.role}・${i.who.label}", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "「${i.request.type.title}」" + if (!i.request.done) "（${i.request.shown}/${i.request.type.target}）" else "",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                when {
                    i.claimed -> Text("已道謝", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    i.request.done -> Button(
                        onClick = { vm.claimIslander(i.who) },
                        modifier = Modifier.heightIn(min = TouchTarget).testTag("claim-islander-${i.who.name}"),
                    ) { Text("收下謝禮") }
                }
            }
        }
        v.next?.let { n ->
            HelpText("再多 ${n.houses - v.houses} 間房屋，${n.role}${n.label}就會搬來")
        }
    }
}

/** 今日: achievements and the collection book, with how far along they are. */
@Composable
fun ProgressCard(vm: GameViewModel) {
    val v = vm.village
    val claimable = v.claimableAchievements.size
    val done = v.claimedAchievements.count { k -> Achievement.entries.any { it.key == k } }
    val total = BuildingType.entries.count { AchievementRules.collectible(it) }
    val have = v.collected.count { AchievementRules.collectible(it) }
    AppCard(Modifier.testTag("progress-card")) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            BadgeIcon(Badge.MEDAL, contentDescription = null)
            Spacer(Modifier.width(Spacing.sm))
            Column(Modifier.weight(1f)) {
                Text("成就 $done / ${Achievement.entries.size}", style = MaterialTheme.typography.titleSmall)
                if (claimable > 0) HelpText("有 $claimable 個可以領獎", color = MaterialTheme.colorScheme.primary)
            }
            TextButton(onClick = vm::openAchievements, modifier = Modifier.heightIn(min = TouchTarget).testTag("open-achievements")) { Text("查看") }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            BadgeIcon(Badge.BOOK, contentDescription = null)
            Spacer(Modifier.width(Spacing.sm))
            Text("建築圖鑑 $have / $total", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
            TextButton(onClick = vm::openCollection, modifier = Modifier.heightIn(min = TouchTarget).testTag("open-collection")) { Text("查看") }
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
        item { ScreenHeader("成就", onBack = { vm.route = Route.Tabs }, modifier = Modifier.bleed(Spacing.lg)) }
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
                                        "${a.target} ${m.unit}・金幣 ${a.coins}" + if (a.diamonds > 0) "、鑽石 ${a.diamonds}" else "",
                                    )
                                }
                                when {
                                    claimed -> Text("已領取", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    reached -> Button(
                                        onClick = { vm.claimAchievement(a) },
                                        modifier = Modifier.heightIn(min = TouchTarget).testTag("claim-${a.name}"),
                                    ) { Text("領取") }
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
    val all = BuildingType.entries.filter { AchievementRules.collectible(it) }
    val have = all.count { it in collected }
    LazyVerticalGrid(
        columns = GridCells.Adaptive(76.dp),
        modifier = Modifier.fillMaxSize().testTag("collection-grid"),
        contentPadding = PaddingValues(start = Spacing.lg, end = Spacing.lg, bottom = Spacing.xl),
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            ScreenHeader("建築圖鑑", "已收集 $have / ${all.size}", onBack = { vm.route = Route.Tabs }, modifier = Modifier.bleed(Spacing.lg))
        }
        items(all, key = { it.name }) { t ->
            val owned = t in collected
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.semantics { contentDescription = t.label + if (owned) "，已收集" else "，還沒收集" },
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

/**
 * The stalls open for business: customers come one at a time and ask for something; the player
 * hands over one of three things. The right one may earn a tip; either way the customer pays.
 */
@Composable
fun StallSheet(vm: GameViewModel, st: GameViewModel.StallUi) {
    androidx.compose.material3.ModalBottomSheet(
        onDismissRequest = vm::closeStall,
        sheetState = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            Modifier.fillMaxWidth().padding(start = Spacing.lg, end = Spacing.lg, bottom = Spacing.xl).testTag("stall-sheet"),
            verticalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                BadgeIcon(Badge.COINS, contentDescription = null)
                Spacer(Modifier.width(Spacing.sm))
                Text("攤位營業中", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                Text(
                    "客人 ${minOf(st.index + 1, st.orders.size)} / ${st.orders.size}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            st.reply?.let { HelpText(it, color = MaterialTheme.colorScheme.primary, modifier = Modifier.testTag("stall-reply")) }
            val order = st.current
            if (order == null) {
                Text(
                    "今天的客人都招呼完了！收入 ${st.earned}" + if (st.tips > 0) "，小費 ${st.tips}" else "",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.testTag("stall-done"),
                )
                Button(onClick = vm::closeStall, modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget).testTag("stall-close")) { Text("打烊") }
            } else {
                AppCard(Modifier.testTag("stall-customer")) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
                        SpriteIcon(order.stall, Modifier.size(48.dp))
                        Column(Modifier.weight(1f)) {
                            Text("${order.customer}來到${order.stall.label}", style = MaterialTheme.typography.titleSmall)
                            Text("「請給我一份${order.wants}！」", style = MaterialTheme.typography.bodyLarge)
                            HelpText("這單 ${order.coins} 金幣，給對了可能有小費")
                        }
                    }
                }
                Text("要拿哪一樣給客人？", style = MaterialTheme.typography.titleSmall)
                order.choices.forEachIndexed { i, item ->
                    OutlinedButton(
                        onClick = { vm.serveCustomer(item) },
                        enabled = !vm.serving,
                        modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget).testTag("stall-choice-$i"),
                    ) { Text(item) }
                }
                androidx.compose.material3.TextButton(
                    onClick = vm::closeStall,
                    modifier = Modifier.align(Alignment.End).heightIn(min = TouchTarget).testTag("stall-later"),
                ) { Text("先打烊（剩下的留在收銀台）") }
            }
        }
    }
}
