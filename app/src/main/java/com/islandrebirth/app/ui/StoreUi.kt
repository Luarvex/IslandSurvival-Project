package com.islandrebirth.app.ui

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
import com.islandrebirth.app.domain.AdReward
import com.islandrebirth.app.domain.BuildingType
import com.islandrebirth.app.domain.DiamondPack
import com.islandrebirth.app.domain.DiamondShop
import com.islandrebirth.app.domain.ItemKind
import com.islandrebirth.app.domain.ItemRules
import com.islandrebirth.app.domain.MineRules
import com.islandrebirth.app.domain.NewbieRewards
import com.islandrebirth.app.domain.NewbieTask
import com.islandrebirth.app.domain.PlayerState
import com.islandrebirth.app.domain.Progression
import com.islandrebirth.app.domain.ShopItem
import com.islandrebirth.app.domain.StreakRules
import com.islandrebirth.app.domain.SleepRules
import com.islandrebirth.app.domain.Subscription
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
            text = { Text("（測試版用這個視窗代替廣告影片。）\n\n看完可以領取：金幣 +${AdReward.COINS}、開拓旗 +${AdReward.FLAGS}。每天一次。") },
            confirmButton = {
                TextButton(onClick = { vm.finishAd() }, modifier = Modifier.testTag("finish-ad")) { Text("看完了，領取獎勵") }
            },
            dismissButton = { TextButton(onClick = vm::cancelAd) { Text("關閉") } },
        )
    }
}

// ---- Bag and fertilizer (island tab) -------------------------------------------------------

@Composable
fun BagSheetContent(vm: GameViewModel) {
    val items by vm.items.collectAsStateWithLifecycle()
    val player by vm.player.collectAsStateWithLifecycle()
    val p = player ?: return
    val owned = ShopItem.entries.filter { it.stored && (items[it] ?: 0) > 0 }
    SectionTitle("背包") {
        StatPill(Badge.TICKET, "${p.streak.restTickets}", "休息券")
    }
    val nowMs = System.currentTimeMillis()
    if (p.restUntilMs > nowMs) {
        HelpText("不會飢餓：到 ${formatTime(p.restUntilMs)} 為止", color = MaterialTheme.colorScheme.primary)
    }
    val active = p.buffs.filterValues { it.active(nowMs) }
    if (active.isNotEmpty()) {
        Surface(color = MaterialTheme.colorScheme.tertiaryContainer, shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth().testTag("active-buffs")) {
            Column(Modifier.padding(Spacing.md), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("生效中的 Buff", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onTertiaryContainer)
                active.forEach { (type, st) ->
                    val left = if (st.charges > 0) "剩 ${st.charges} 次" else "到 ${formatTime(st.untilMs)}"
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ShopItem.entries.firstOrNull { it.buff == type }?.let {
                            BadgeIcon(itemBadge(it), contentDescription = null, size = IconSize.md)
                            Spacer(Modifier.width(Spacing.sm))
                        }
                        Text(
                            "${type.label}：${type.description}（$left）",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                        )
                    }
                }
            }
        }
    }
    LazyColumn(Modifier.heightIn(max = 320.dp), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        item(key = "rest") {
            ShopRow(
                icon = { BadgeIcon(Badge.TICKET, contentDescription = null, size = 36.dp) },
                title = "休息券",
                lines = listOf(ShopItem.REST_TICKET.description, "目前 ${p.streak.restTickets} 張"),
                action = "使用",
                enabled = p.streak.restTickets > 0,
                tag = "use-REST_TICKET",
            ) { vm.useItem(ShopItem.REST_TICKET) }
        }
        items(owned, key = { it.name }) { item ->
            ShopRow(
                icon = { BadgeIcon(itemBadge(item), contentDescription = null, size = 36.dp) },
                title = "${item.label} ×${items[item] ?: 0}",
                lines = listOf(item.description),
                action = if (item.kind == ItemKind.CHARM) null else "使用",
                enabled = true,
                tag = "use-${item.name}",
            ) { vm.useItem(item) }
        }
        if (owned.isEmpty()) item(key = "empty") { HelpText("背包是空的，到商店買傷藥、營養劑、食物等道具。") }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
        OutlinedButton(onClick = { vm.openShop(ShopSection.ITEMS) }, modifier = Modifier.weight(1f).heightIn(min = TouchTarget)) { Text("去商店") }
        Button(onClick = { vm.bagOpen = false }, modifier = Modifier.weight(1f).heightIn(min = TouchTarget).testTag("bag-done")) { Text("完成") }
    }
}

@Composable
fun FertilizeSheetContent(vm: GameViewModel, item: ShopItem) {
    SectionTitle(item.label)
    HelpText("點地圖上的一塊土地，周圍的焦土會恢復。越大罐的範圍越大。")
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
            "全部完成可以領取休息券、鑽石、金幣和新手道具",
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
            HelpText("完成專注就會往下挖，專注越久挖得越深，能挖到金幣和鑽石。")
        } else {
            Text("下次開放：${MineRules.nextMonday(today).format(dateFormat)}（星期一）", style = MaterialTheme.typography.bodyLarge)
            HelpText("免費的鑽石只能在礦坑挖到。")
        }
    }
}

@Composable
fun AdCard(vm: GameViewModel) {
    val member = vm.subscribed()
    AppCard {
        SectionTitle("看廣告領獎勵")
        HelpText(
            if (member) "會員免看廣告，獎勵也更多"
            else "每天一次，可以領金幣和開拓旗",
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
        HelpText("每天可以領傷藥、土地營養劑、食物和開拓旗")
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
            vm.sleepClaimed -> HelpText("${n.night} 的睡眠獎勵已領取。今晚 ${SleepRules.format(vm.sleepStart)} 開始睡眠模式。")
            n.broken -> HelpText("昨晚中途開了 App，這晚沒有睡眠獎勵（不扣分）。今晚再試一次！")
            n.eligible -> {
                Text("昨晚整晚沒有開 App，太棒了！", style = MaterialTheme.typography.bodyLarge)
                if (n.streakBefore > 0) HelpText("已經連續 ${n.streakBefore} 晚，獎勵有加成")
                Button(
                    onClick = { vm.claimSleep() },
                    modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget).testTag("claim-sleep"),
                ) { Text("簽到領取睡眠獎勵") }
            }
            else -> HelpText("睡眠模式從今晚 ${SleepRules.format(vm.sleepStart)} 開始算，明天起床後回來簽到領金幣。")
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
        HelpText("清晨、白天、下午、夜晚、深夜開始專注，各有不同的好處，島嶼的樣子也會跟著變。")
    }
}
