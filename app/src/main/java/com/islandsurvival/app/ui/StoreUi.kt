package com.islandsurvival.app.ui

import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.islandsurvival.app.domain.AdReward
import com.islandsurvival.app.domain.BuildingCategory
import com.islandsurvival.app.domain.BuildingType
import com.islandsurvival.app.domain.DiamondPack
import com.islandsurvival.app.domain.DiamondShop
import com.islandsurvival.app.domain.ItemKind
import com.islandsurvival.app.domain.ItemRules
import com.islandsurvival.app.domain.MineRules
import com.islandsurvival.app.domain.NewbieRewards
import com.islandsurvival.app.domain.NewbieTask
import com.islandsurvival.app.domain.PlayerState
import com.islandsurvival.app.domain.Progression
import com.islandsurvival.app.domain.ShopItem
import com.islandsurvival.app.domain.StreakRules
import com.islandsurvival.app.domain.SleepRules
import com.islandsurvival.app.domain.Subscription
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** Each item's own pixel icon; items without one fall back to their kind's icon. */
fun itemBadge(item: ShopItem): Badge = when (item) {
    ShopItem.FOCUS_TEA -> Badge.TEA
    ShopItem.COIN_MAGNET -> Badge.MAGNET
    ShopItem.XP_BOOK -> Badge.BOOK
    ShopItem.GUARD_SHIELD -> Badge.SHIELD
    ShopItem.LUCKY_CLOVER -> Badge.CLOVER
    ShopItem.VITALITY_DEW -> Badge.DROP
    ShopItem.MINER_LAMP -> Badge.LAMP
    ShopItem.GRIT_BADGE -> Badge.MEDAL
    ShopItem.FLAG_COUPON -> Badge.COUPON
    ShopItem.FULLNESS_PILL -> Badge.PILL
    ShopItem.ELIXIR -> Badge.ELIXIR
    ShopItem.COIN_BOOST -> Badge.COINS
    ShopItem.RICEBALL -> Badge.ONIGIRI
    ShopItem.BENTO -> Badge.BENTO
    ShopItem.CAKE -> Badge.CAKE
    ShopItem.FLAG_BOX -> Badge.GIFT
    else -> kindBadge(item)
}

private fun kindBadge(item: ShopItem): Badge = when (item.kind) {
    ItemKind.FLAG -> Badge.FLAG
    ItemKind.REST -> Badge.TICKET
    ItemKind.HEAL -> Badge.POTION
    ItemKind.FERTILIZE -> Badge.SPROUT
    ItemKind.FOOD -> Badge.FOOD
    ItemKind.CHARM -> Badge.CHARM
    ItemKind.BOOST -> Badge.COIN
    ItemKind.BUFF -> Badge.STAR
    ItemKind.FULL -> Badge.FOOD
    ItemKind.ELIXIR -> Badge.POTION
    ItemKind.VACATION -> Badge.VACATION
}

private val dateFormat = DateTimeFormatter.ofPattern("yyyy/M/d")

internal fun formatTime(ms: Long): String =
    Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).toLocalDateTime().format(DateTimeFormatter.ofPattern("M/d HH:mm"))

internal fun formatDate(ms: Long): String = Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).toLocalDate().format(dateFormat)

@Composable
private fun ShopRow(
    icon: @Composable () -> Unit,
    title: String,
    lines: List<String>,
    action: String?,
    enabled: Boolean,
    tag: String,
    onClick: () -> Unit,
) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainer, shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(Spacing.md), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) { icon() }
            Spacer(Modifier.width(Spacing.md))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                lines.forEach { HelpText(it) }
            }
            if (action != null) {
                Spacer(Modifier.width(Spacing.sm))
                FilledTonalButton(onClick = onClick, enabled = enabled, modifier = Modifier.heightIn(min = TouchTarget).testTag(tag)) {
                    Text(action, maxLines = 1)
                }
            }
        }
    }
}

// ---- Dialogs shown above everything --------------------------------------------------------

@Composable
fun StoreDialogs(vm: GameViewModel) {
    if (vm.showAd) {
        AlertDialog(
            onDismissRequest = vm::cancelAd,
            title = { Text("廣告") },
            text = { Text("（測試版：代替廣告影片）\n金幣 +${AdReward.COINS}、開拓旗 +${AdReward.FLAGS}，每天一次。") },
            confirmButton = {
                TextButton(onClick = { vm.finishAd() }, modifier = Modifier.testTag("finish-ad")) { Text("看完了，領取獎勵") }
            },
            dismissButton = { TextButton(onClick = vm::cancelAd) { Text("關閉") } },
        )
    }
}

// ---- Bag and fertilizer (island tab) -------------------------------------------------------

/**
 * The 背包 tab (0.22.0, in the bottom bar where 專注 used to be): items to use, and buildings
 * waiting to be placed on the island.
 */
@Composable
fun BagTab(vm: GameViewModel) {
    val items by vm.items.collectAsStateWithLifecycle()
    val inventory by vm.inventory.collectAsStateWithLifecycle()
    val player by vm.player.collectAsStateWithLifecycle()
    val p = player ?: return
    val owned = ShopItem.entries.filter { it.stored && (items[it] ?: 0) > 0 }
    val buildings = BuildingType.entries.filter { it.removable && (inventory[it] ?: 0) > 0 }
    val nowMs = System.currentTimeMillis()
    val active = p.buffs.filterValues { it.active(nowMs) }
    LazyColumn(
        Modifier.fillMaxSize().testTag("bag-tab"),
        contentPadding = PaddingValues(Spacing.lg),
        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        item(key = "title") {
            SectionTitle("背包") { StatPill(Badge.TICKET, vm.amount(p.streak.restTickets), "休息券") }
        }
        if (p.restUntilMs > nowMs) {
            item(key = "rest-on") { HelpText("不會飢餓：到 ${formatTime(p.restUntilMs)}", color = MaterialTheme.colorScheme.primary) }
        }
        if (active.isNotEmpty()) {
            item(key = "buffs") {
                Surface(color = MaterialTheme.colorScheme.tertiaryContainer, shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth().testTag("active-buffs")) {
                    Column(Modifier.padding(Spacing.md), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("生效中", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onTertiaryContainer)
                        active.forEach { (type, st) ->
                            val left = if (st.charges > 0) "剩 ${st.charges} 次" else "到 ${formatTime(st.untilMs)}"
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                ShopItem.entries.firstOrNull { it.buff == type }?.let {
                                    BadgeIcon(itemBadge(it), contentDescription = null, size = IconSize.md)
                                    Spacer(Modifier.width(Spacing.sm))
                                }
                                Text("${type.label}（$left）", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onTertiaryContainer)
                            }
                        }
                    }
                }
            }
        }
        item(key = "items-title") { Text("道具", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = Spacing.sm)) }
        item(key = "rest") {
            ShopRow(
                icon = { BadgeIcon(Badge.TICKET, contentDescription = null, size = 36.dp) },
                title = if (vm.role.unlimited) "休息券：無限" else "休息券 ×${p.streak.restTickets}",
                lines = listOf(ShopItem.REST_TICKET.description),
                action = "使用",
                enabled = p.streak.restTickets > 0,
                tag = "use-REST_TICKET",
            ) { vm.useItem(ShopItem.REST_TICKET) }
        }
        items(owned, key = { it.name }) { item ->
            ShopRow(
                icon = { BadgeIcon(itemBadge(item), contentDescription = null, size = 36.dp) },
                title = if (vm.role.unlimited) "${item.label}：無限" else "${item.label} ×${items[item] ?: 0}",
                lines = listOf(item.description),
                action = if (item.kind == ItemKind.CHARM) null else "使用",
                enabled = true,
                tag = "use-${item.name}",
            ) { vm.useItem(item) }
        }
        if (owned.isEmpty()) item(key = "items-empty") { HelpText("還沒有道具") }
        item(key = "buildings-title") { Text("建築", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = Spacing.sm)) }
        items(buildings, key = { "b-${it.name}" }) { type ->
            ShopRow(
                icon = { SpriteIcon(type, Modifier.size(40.dp)) },
                title = "${type.label} ×${inventory[type] ?: 0}",
                lines = listOf(BuildingCategory.of(type).label),
                action = "放到島上",
                enabled = true,
                tag = "bag-place-${type.name}",
            ) { vm.placeFromBag(type) }
        }
        if (buildings.isEmpty()) item(key = "buildings-empty") { HelpText("還沒有建築") }
        item(key = "shop") {
            OutlinedButton(
                onClick = { vm.openShop(ShopSection.ITEMS) },
                modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget).padding(top = Spacing.sm),
            ) { Text("去商店") }
        }
    }
}

@Composable
fun FertilizeSheetContent(vm: GameViewModel, item: ShopItem) {
    SectionTitle(item.label)
    HelpText("點地圖上的焦土")
    OutlinedButton(onClick = vm::cancelFertilize, modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget)) { Text("取消") }
}

// ---- Today tab cards --------------------------------------------------------------------

@Composable
fun NewbieCard(vm: GameViewModel) {
    val n = vm.newbie ?: return
    if (n.claimed) return
    AppCard(Modifier.testTag("newbie-card")) {
        SectionTitle("新手任務") { Text("${n.done.size}/${NewbieTask.entries.size}", style = MaterialTheme.typography.labelLarge) }
        NewbieTask.entries.forEach { t ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (t in n.done) {
                    GlyphIcon(Glyph.CHECK, contentDescription = "完成", size = IconSize.md, tint = MaterialTheme.colorScheme.primary)
                } else {
                    Box(Modifier.size(IconSize.md))
                }
                Spacer(Modifier.width(Spacing.sm))
                Text(t.label, style = MaterialTheme.typography.bodyMedium)
            }
        }
        HelpText(
            "全部完成領新手禮",
        )
        Button(
            onClick = vm::claimNewbie,
            enabled = n.allDone,
            modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget).testTag("claim-newbie"),
        ) { Text(if (n.allDone) "領取新手獎勵" else "完成全部任務後領取") }
    }
}

@Composable
fun MineCard(vm: GameViewModel, today: LocalDate) {
    val player by vm.player.collectAsStateWithLifecycle()
    val p = player ?: return
    val open = MineRules.isOpen(today)
    val minutes = p.mineMinutesOn(today)
    val layers = MineRules.layers(minutes)
    AppCard {
        SectionTitle("星期一礦坑") { BadgeIcon(Badge.DIAMOND, contentDescription = null, size = IconSize.md) }
        if (open) {
            Text("今天開放！已經挖了 $layers 層", style = MaterialTheme.typography.bodyLarge)
            LinearProgressIndicator(progress = { layers / MineRules.MAX_LAYERS.toFloat() }, modifier = Modifier.fillMaxWidth())
            HelpText("專注越久挖越深，有金幣和鑽石")
        } else {
            Text("下次開放：${MineRules.nextMonday(today).format(dateFormat)}（星期一）", style = MaterialTheme.typography.bodyLarge)
        }
    }
}

@Composable
fun AdCard(vm: GameViewModel) {
    if (!vm.ads) return
    val member = vm.subscribed()
    AppCard {
        SectionTitle("看廣告領獎勵")
        HelpText(
            if (member) "會員免看廣告，獎勵加倍"
            else "每天一次",
        )
        FilledTonalButton(
            onClick = vm::watchAd,
            enabled = !vm.adClaimed,
            modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget).testTag("watch-ad"),
        ) { Text(if (vm.adClaimed) "今天已領取" else if (member) "直接領取" else "看廣告") }
    }
}

@Composable
fun MemberDailyCard(vm: GameViewModel) {
    if (!vm.subscribed()) return
    AppCard {
        SectionTitle("會員禮包") { BadgeIcon(Badge.CROWN, contentDescription = null, size = IconSize.md) }
        HelpText("每天一份")
        Button(
            onClick = vm::claimMemberDaily,
            enabled = !vm.memberDailyClaimed,
            modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget),
        ) { Text(if (vm.memberDailyClaimed) "今日已領取" else "領取") }
    }
}


@Composable
fun SleepRewardCard(vm: GameViewModel) {
    val n = vm.sleepNight ?: return
    if (!vm.sleepEnabled) return
    AppCard(Modifier.testTag("sleep-card")) {
        SectionTitle("睡眠簽到") { Text("☾", style = MaterialTheme.typography.titleLarge) }
        when {
            vm.sleepClaimed -> HelpText("已領取")
            n.broken -> HelpText("昨晚開了 App，沒有獎勵")
            n.eligible -> {
                Text("昨晚整晚沒有開 App，太棒了！", style = MaterialTheme.typography.bodyLarge)
                if (n.streakBefore > 0) HelpText("已經連續 ${n.streakBefore} 晚，獎勵有加成")
                Button(
                    onClick = { vm.claimSleep() },
                    modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget).testTag("claim-sleep"),
                ) { Text("簽到領取睡眠獎勵") }
            }
            else -> HelpText("明天起床後回來簽到")
        }
    }
}

@Composable
fun DayPhaseCard(vm: GameViewModel) {
    var phase by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(vm.dayPhase()) }
    androidx.compose.runtime.LaunchedEffect(Unit) {
        while (true) {
            phase = vm.dayPhase()
            kotlinx.coroutines.delay(60_000)
        }
    }
    AppCard {
        SectionTitle("現在是${phase.label}（${phase.hours}）")
        Text(phase.effect, style = MaterialTheme.typography.bodyMedium)
    }
}
