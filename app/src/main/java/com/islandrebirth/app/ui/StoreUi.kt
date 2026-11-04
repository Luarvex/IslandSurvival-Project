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
import com.islandrebirth.app.domain.Subscription
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** A building that is not revealed yet (more than one level away). */
@Composable
fun MysteryIcon(modifier: Modifier = Modifier) {
    Box(
        modifier.clip(RoundedCornerShape(8.dp)).background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center,
    ) {
        Text("？", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

fun itemBadge(item: ShopItem): Badge = when (item.kind) {
    ItemKind.FLAG -> Badge.FLAG
    ItemKind.REST -> Badge.TICKET
    ItemKind.HEAL -> Badge.POTION
    ItemKind.FERTILIZE -> Badge.SPROUT
    ItemKind.FOOD -> Badge.FOOD
    ItemKind.CHARM -> Badge.CHARM
    ItemKind.BOOST -> Badge.COIN
}

private val dateFormat = DateTimeFormatter.ofPattern("yyyy/M/d")

private fun formatDate(ms: Long): String = Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).toLocalDate().format(dateFormat)

// ---- Shop screen -------------------------------------------------------------------------

@Composable
fun ShopScreen(vm: GameViewModel) {
    val player by vm.player.collectAsStateWithLifecycle()
    val items by vm.items.collectAsStateWithLifecycle()
    val p = player ?: return
    val level = Progression.levelFor(p.xp)
    val subscribed = vm.subscribed()
    Column(Modifier.fillMaxSize()) {
        ScreenHeader("商店", "金幣 ${p.coins}・鑽石 ${p.diamonds}", onBack = { vm.back() })
        LazyRow(
            contentPadding = PaddingValues(horizontal = Spacing.lg),
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            items(ShopTab.entries, key = { it.name }) { t ->
                FilterChip(
                    selected = vm.shopTab == t,
                    onClick = { vm.shopTab = t },
                    label = { Text(t.label) },
                    modifier = Modifier.heightIn(min = TouchTarget).testTag("shop-tab-${t.name}"),
                )
            }
        }
        LazyColumn(
            Modifier.weight(1f).testTag("shop-list"),
            contentPadding = PaddingValues(start = Spacing.lg, end = Spacing.lg, top = Spacing.sm, bottom = Spacing.xl),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            when (vm.shopTab) {
                ShopTab.ITEMS -> {
                    item(key = "items-help") { HelpText("道具用金幣購買，買了放進背包（島嶼畫面的「背包」）。" + if (subscribed) "會員 8 折。" else "") }
                    items(ShopItem.entries, key = { it.name }) { item ->
                        val owned = when (item.kind) {
                            ItemKind.FLAG -> "目前 ${p.flags} 面"
                            ItemKind.REST -> "目前 ${p.streak.restTickets}/${StreakRules.MAX_TICKETS} 張"
                            else -> "背包 ×${items[item] ?: 0}"
                        }
                        ShopRow(
                            icon = { BadgeIcon(itemBadge(item), contentDescription = null, size = 36.dp) },
                            title = item.label,
                            lines = listOf(item.description, owned),
                            action = if (level < item.unlockLevel) "Lv${item.unlockLevel} 解鎖" else "${ItemRules.price(item, subscribed)} 金幣",
                            enabled = level >= item.unlockLevel,
                            tag = "buy-${item.name}",
                        ) { vm.buyItem(item) }
                    }
                }
                ShopTab.BUILDINGS -> {
                    item(key = "b-help") { HelpText("買下的建築放進背包，到建造模式免費放到島上。只公開到下一級，更高等級的是「？」。") }
                    val list = BuildingType.entries.filter { it.purchasable && !it.premium }
                    items(list, key = { "b-${it.name}" }) { type -> BuildingShopRow(vm, type, level, subscribed) }
                }
                ShopTab.DIAMOND_BUILDINGS -> {
                    item(key = "d-help") { HelpText("鑽石只能在星期一礦坑挖到（每次最多 ${MineRules.MAX_DIAMONDS} 顆），或購買鑽石方案。") }
                    val list = BuildingType.entries.filter { it.premium }
                    items(list, key = { "d-${it.name}" }) { type -> BuildingShopRow(vm, type, level, subscribed) }
                }
                ShopTab.DIAMONDS -> {
                    item(key = "test-note") { TestBuildNote() }
                    item(key = "mine-note") {
                        HelpText("免費取得：每週一完成專注就會挖礦坑，每 ${MineRules.LAYER_MINUTES} 分鐘一層，最多 ${MineRules.MAX_DIAMONDS} 顆（會員 ${MineRules.MAX_DIAMONDS * 2} 顆）。升級不會得到鑽石。")
                    }
                    items(DiamondShop.PACKS, key = { it.id }) { pack -> PackRow(pack) { vm.requestPurchase(Purchase.Pack(pack)) } }
                }
                ShopTab.MEMBERSHIP -> {
                    item(key = "member") { MembershipCard(vm, p) }
                }
            }
        }
    }
}

@Composable
private fun BuildingShopRow(vm: GameViewModel, type: BuildingType, level: Int, subscribed: Boolean) {
    if (!type.revealedAt(level)) {
        ShopRow(
            icon = { MysteryIcon(Modifier.size(40.dp)) },
            title = "？？？",
            lines = listOf("繼續升級就會公開"),
            action = null,
            enabled = false,
            tag = "buy-${type.name}",
        ) {}
        return
    }
    val price = if (type.premium) "${type.diamondCost} 鑽石" else "${type.cost} 金幣"
    val (action, enabled) = when {
        type.subscriberOnly && !subscribed -> "會員限定" to false
        level < type.unlockLevel -> "Lv${type.unlockLevel} 解鎖" to false
        else -> price to true
    }
    ShopRow(
        icon = { SpriteIcon(type, Modifier.size(40.dp)) },
        title = type.label,
        lines = listOf(if (type.subscriberOnly) "會員限定・$price" else "Lv${type.unlockLevel}・$price"),
        action = action,
        enabled = enabled,
        tag = "buy-${type.name}",
    ) { vm.buyBuilding(type) }
}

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

@Composable
private fun TestBuildNote() {
    Surface(color = MaterialTheme.colorScheme.tertiaryContainer, shape = MaterialTheme.shapes.medium) {
        Text(
            "測試版：付款用確認視窗代替，確認後直接取得，不會扣款。",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onTertiaryContainer,
            modifier = Modifier.fillMaxWidth().padding(Spacing.md),
        )
    }
}

@Composable
private fun PackRow(pack: DiamondPack, onBuy: () -> Unit) {
    ShopRow(
        icon = { BadgeIcon(Badge.DIAMOND, contentDescription = null, size = 36.dp) },
        title = "${pack.total} 鑽石" + (pack.tag?.let { "（$it）" } ?: ""),
        lines = if (pack.bonus > 0) listOf("${pack.diamonds} + 加贈 ${pack.bonus}") else emptyList(),
        action = "NT\$${pack.priceTwd}",
        enabled = true,
        tag = "buy-${pack.id}",
        onClick = onBuy,
    )
}

@Composable
private fun MembershipCard(vm: GameViewModel, p: PlayerState) {
    val now = System.currentTimeMillis()
    val active = p.subscribed(now)
    AppCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            BadgeIcon(Badge.CROWN, contentDescription = null, size = 40.dp)
            Spacer(Modifier.width(Spacing.md))
            Column(Modifier.weight(1f)) {
                Text("島主月卡", style = MaterialTheme.typography.headlineSmall)
                Text("NT\$${Subscription.PRICE_TWD} / 月", style = MaterialTheme.typography.titleMedium)
            }
        }
        if (active) HelpText("會員有效至 ${formatDate(p.subscriptionUntilMs)}", color = MaterialTheme.colorScheme.primary)
        SectionTitle("會員福利")
        Subscription.PERKS.forEachIndexed { i, perk -> Text("${i + 1}. $perk", style = MaterialTheme.typography.bodyMedium) }
        TestBuildNote()
        Button(
            onClick = { vm.requestPurchase(Purchase.Membership) },
            modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget).testTag("buy-membership"),
        ) { Text(if (active) "續訂一個月（NT\$${Subscription.PRICE_TWD}）" else "開通月卡（NT\$${Subscription.PRICE_TWD}）") }
        if (active) {
            OutlinedButton(
                onClick = vm::claimMemberDaily,
                enabled = !vm.memberDailyClaimed,
                modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget).testTag("member-daily"),
            ) { Text(if (vm.memberDailyClaimed) "今日會員禮包已領取" else "領取今日會員禮包") }
        }
    }
}

// ---- Dialogs shown above everything --------------------------------------------------------

@Composable
fun StoreDialogs(vm: GameViewModel) {
    vm.pendingPurchase?.let { p ->
        val (name, price) = when (p) {
            is Purchase.Pack -> "${p.pack.total} 鑽石" to p.pack.priceTwd
            Purchase.Membership -> "島主月卡（30 天）" to Subscription.PRICE_TWD
        }
        AlertDialog(
            onDismissRequest = { vm.pendingPurchase = null },
            title = { Text("確認購買") },
            text = { Text("$name\nNT\$$price\n\n測試版：這個視窗代替付款流程，按「確認購買」會直接取得商品，不會扣款。") },
            confirmButton = {
                TextButton(onClick = { vm.confirmPurchase() }, modifier = Modifier.testTag("confirm-purchase")) { Text("確認購買") }
            },
            dismissButton = { TextButton(onClick = { vm.pendingPurchase = null }) { Text("取消") } },
        )
    }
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
        StatPill(Badge.TICKET, "${p.streak.restTickets}/${StreakRules.MAX_TICKETS}", "休息券")
    }
    if (p.restUntilMs > System.currentTimeMillis()) {
        HelpText("今天休息中：到午夜前不會飢餓", color = MaterialTheme.colorScheme.primary)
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
        OutlinedButton(onClick = { vm.openShop(ShopTab.ITEMS) }, modifier = Modifier.weight(1f).heightIn(min = TouchTarget)) { Text("去商店") }
        Button(onClick = { vm.bagOpen = false }, modifier = Modifier.weight(1f).heightIn(min = TouchTarget).testTag("bag-done")) { Text("完成") }
    }
}

@Composable
fun FertilizeSheetContent(vm: GameViewModel, item: ShopItem) {
    SectionTitle(item.label)
    HelpText("點地圖上的一塊土地：以它為中心 ${item.areaSide}×${item.areaSide} 範圍內的焦土會全部恢復。")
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
            "全部完成可領：休息券 ×${NewbieRewards.REST_TICKETS}、鑽石 ×${NewbieRewards.DIAMONDS}、金幣 ×${NewbieRewards.COINS}、" +
                NewbieRewards.ITEMS.joinToString("、") { (item, count) -> "${item.label} ×$count" },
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
            Text("今天開放！已挖 $layers / ${MineRules.MAX_LAYERS} 層", style = MaterialTheme.typography.bodyLarge)
            LinearProgressIndicator(progress = { layers / MineRules.MAX_LAYERS.toFloat() }, modifier = Modifier.fillMaxWidth())
            HelpText("完成專注就會往下挖，每 ${MineRules.LAYER_MINUTES} 分鐘一層，每層有金幣和鑽石，今天最多 ${MineRules.MAX_DIAMONDS} 顆鑽石。")
        } else {
            Text("下次開放：${MineRules.nextMonday(today).format(dateFormat)}（星期一）", style = MaterialTheme.typography.bodyLarge)
            HelpText("鑽石只能在礦坑挖到，每次最多 ${MineRules.MAX_DIAMONDS} 顆。")
        }
    }
}

@Composable
fun AdCard(vm: GameViewModel) {
    val member = vm.subscribed()
    AppCard {
        SectionTitle("看廣告領獎勵")
        HelpText(
            if (member) "會員免看廣告，獎勵加倍：金幣 +${AdReward.COINS * 2}、開拓旗 +${AdReward.FLAGS * 2}"
            else "每天一次：金幣 +${AdReward.COINS}、開拓旗 +${AdReward.FLAGS}",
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
        HelpText("每天：" + Subscription.DAILY_ITEMS.joinToString("、") { (item, count) -> "${item.label} ×$count" } + "、開拓旗 ×${Subscription.DAILY_FLAGS}")
        Button(
            onClick = vm::claimMemberDaily,
            enabled = !vm.memberDailyClaimed,
            modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget),
        ) { Text(if (vm.memberDailyClaimed) "今日已領取" else "領取") }
    }
}
