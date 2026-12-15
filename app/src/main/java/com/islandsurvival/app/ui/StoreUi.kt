package com.islandsurvival.app.ui

import com.islandsurvival.app.domain.tr
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.semantics.contentDescription

import androidx.compose.ui.semantics.semantics

import com.islandsurvival.app.domain.isAnimal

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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.clickable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.material3.OutlinedTextField
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.islandsurvival.app.domain.BuildingCategory
import com.islandsurvival.app.domain.BuildingType
import com.islandsurvival.app.domain.DiamondPack
import com.islandsurvival.app.domain.DiamondShop
import com.islandsurvival.app.domain.ItemKind
import com.islandsurvival.app.domain.ItemRules
import com.islandsurvival.app.domain.MineRules
import com.islandsurvival.app.domain.NewbieRewards
import com.islandsurvival.app.domain.NewbieTask
import com.islandsurvival.app.domain.StarterPass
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
    ShopItem.RICEBALL -> Badge.COMPOST
    ShopItem.BENTO -> Badge.FERTILIZER_SACK
    ShopItem.CAKE -> Badge.GOLDEN_SOIL
    ShopItem.FLAG_BOX -> Badge.GIFT
    else -> kindBadge(item)
}

private fun kindBadge(item: ShopItem): Badge = when (item.kind) {
    ItemKind.FLAG -> Badge.FLAG
    ItemKind.REST -> Badge.TICKET
    ItemKind.HEAL -> Badge.POTION
    ItemKind.FERTILIZE -> Badge.SPROUT
    ItemKind.FOOD -> Badge.COMPOST
    ItemKind.CHARM -> Badge.CHARM
    ItemKind.BOOST -> Badge.COIN
    ItemKind.BUFF -> Badge.STAR
    ItemKind.FULL -> Badge.SPROUT
    ItemKind.ELIXIR -> Badge.POTION
    ItemKind.VACATION -> Badge.VACATION
}

private val dateFormat = DateTimeFormatter.ofPattern("yyyy/M/d")

internal fun formatTime(ms: Long): String =
    Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).toLocalDateTime().format(DateTimeFormatter.ofPattern("M/d HH:mm"))

internal fun formatDate(ms: Long): String = Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).toLocalDate().format(dateFormat)

@Composable
internal fun ShopRow(
    icon: @Composable () -> Unit,
    title: String,
    lines: List<String>,
    action: String?,
    enabled: Boolean,
    tag: String,
    onRowClick: (() -> Unit)? = null,
    onClick: () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer, shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth().let { m -> if (onRowClick != null) m.clip(MaterialTheme.shapes.medium).clickable(onClick = onRowClick) else m },
    ) {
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
            modifier = Modifier.buttonSounds(),
            onDismissRequest = vm::cancelAd,
            title = { Text(tr("廣告", "Ad")) },
            text = { Text(tr("（測試版：代替廣告影片）\n看完就能從 3 個寶箱選一個打開。", "(Test build: stands in for the ad video)\nWhen it ends, pick one of 3 chests to open.")) },
            confirmButton = {
                TextButton(onClick = { vm.finishAd() }, modifier = Modifier.testTag("finish-ad")) { Text(tr("看完了，選寶箱", "Done, pick a chest")) }
            },
            dismissButton = { TextButton(onClick = vm::cancelAd) { Text(tr("關閉", "Close")) } },
        )
    }
    vm.adChest?.let { AdChestDialog(vm, it) }
}

/** 廣告禮包 (1.0.0): three closed chests; pick one, then all three are shown. */
@Composable
private fun AdChestDialog(vm: GameViewModel, ui: AdChestUi) {
    val picked = ui.picked
    AlertDialog(
        modifier = Modifier.buttonSounds().testTag("ad-chests"),
        // Not dismissed by tapping outside before a pick: the ad was watched for this one.
        onDismissRequest = { vm.closeAdChest() },
        title = { Text(if (picked == null) tr("選一個寶箱", "Pick a chest") else tr("打開了！", "Opened!")) },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), modifier = Modifier.fillMaxWidth()) {
                    ui.chests.forEachIndexed { i, prize ->
                        val mine = picked == i
                        Surface(
                            onClick = { vm.pickAdChest(i) },
                            enabled = picked == null,
                            shape = MaterialTheme.shapes.large,
                            color = when {
                                mine -> MaterialTheme.colorScheme.tertiaryContainer
                                picked != null -> MaterialTheme.colorScheme.surfaceContainer
                                else -> MaterialTheme.colorScheme.surfaceContainerHigh
                            },
                            modifier = Modifier.weight(1f).heightIn(min = 120.dp).testTag("ad-chest-$i"),
                        ) {
                            Column(
                                Modifier.padding(Spacing.sm),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                            ) {
                                SpriteIcon(
                                    com.islandsurvival.app.domain.BuildingType.TREASURE_CHEST,
                                    Modifier.size(56.dp).then(if (picked != null && !mine) Modifier.alpha(0.4f) else Modifier),
                                )
                                Spacer(Modifier.size(Spacing.xs))
                                Text(
                                    when {
                                        picked == null -> tr("寶箱 ${i + 1}", "Chest ${i + 1}")
                                        mine -> (ui.won ?: prize).label
                                        else -> prize.label
                                    },
                                    style = if (mine) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodySmall,
                                    color = if (picked != null && !mine) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                                    textAlign = TextAlign.Center,
                                    maxLines = 2,
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.size(Spacing.md))
                if (picked == null) {
                    HelpText(
                        if (vm.subscribed()) tr("月卡會員：獎勵加倍", "Island Owner pass: double rewards") else tr("點一個寶箱打開", "Tap a chest to open it"),
                    )
                } else {
                    Text(tr("得到 ${ui.won?.label}", "You got ${ui.won?.label}"), style = MaterialTheme.typography.titleMedium, modifier = Modifier.testTag("ad-chest-won"))
                    HelpText(tr("沒選的兩箱裡原本是這些", "The other two held these"))
                }
            }
        },
        confirmButton = {
            if (picked != null) TextButton(onClick = { vm.closeAdChest() }, modifier = Modifier.testTag("ad-chest-close")) { Text(tr("收下", "Collect")) }
        },
    )
}

// ---- Bag and fertilizer (island tab) -------------------------------------------------------

/** 1.0.0: what the 背包 shows (with a search across all of them). */
private enum class BagFilter(private val labelText: com.islandsurvival.app.domain.Txt) {
    ALL(com.islandsurvival.app.domain.Txt("全部", "All")),
    ITEMS(com.islandsurvival.app.domain.Txt("道具", "Items")),
    BUILDINGS(com.islandsurvival.app.domain.Txt("建築", "Buildings")),
    ANIMALS(com.islandsurvival.app.domain.Txt("動物", "Animals")),
    RAIDS(com.islandsurvival.app.domain.Txt("副本", "Raids")),
    ;
    val label: String get() = labelText.toString()
    fun shows(f: BagFilter): Boolean = this == ALL || this == f
}

/** The bag's item groups, in this order. */
private fun itemGroup(kind: ItemKind): String = when (kind) {
    ItemKind.HEAL, ItemKind.ELIXIR -> tr("回復 HP", "Healing")
    ItemKind.FOOD, ItemKind.FULL, ItemKind.FERTILIZE, ItemKind.REST, ItemKind.VACATION -> tr("土地與休息", "Land and rest")
    ItemKind.BOOST, ItemKind.BUFF -> tr("加成", "Boosts")
    ItemKind.CHARM -> tr("護符（自動生效）", "Charms (work by themselves)")
    ItemKind.FLAG -> tr("其他", "Other")
}

private fun itemGroupOrder(kind: ItemKind): Int = when (kind) {
    ItemKind.HEAL, ItemKind.ELIXIR -> 0
    ItemKind.FOOD, ItemKind.FULL, ItemKind.FERTILIZE, ItemKind.REST, ItemKind.VACATION -> 1
    ItemKind.BOOST, ItemKind.BUFF -> 2
    ItemKind.CHARM -> 3
    ItemKind.FLAG -> 4
}

/**
 * The 背包 tab (0.22.0, in the bottom bar where 專注 used to be): items to use, buildings waiting
 * to be placed, animals and raids. 1.0.0: a search box and 全部／道具／建築／動物／副本 chips so a full bag stays easy to look through; items are grouped by what they do
 * and buildings by category.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BagTab(vm: GameViewModel) {
    val items by vm.items.collectAsStateWithLifecycle()
    val inventory by vm.inventory.collectAsStateWithLifecycle()
    val player by vm.player.collectAsStateWithLifecycle()
    val p = player ?: return
    var filter by rememberSaveable { mutableStateOf(BagFilter.ALL) }
    var query by rememberSaveable { mutableStateOf("") }
    // From the team page's 提供副本: open on the raids.
    LaunchedEffect(vm.bagRaidsRequest) {
        if (vm.bagRaidsRequest) {
            filter = BagFilter.RAIDS
            query = ""
            vm.bagRaidsRequest = false
        }
    }
    val q = query.trim()
    fun hit(vararg text: String): Boolean = q.isEmpty() || text.any { it.contains(q, ignoreCase = true) }

    val placed by vm.buildings.collectAsStateWithLifecycle()
    // Animals live on the island; the bag shows how many are out there and lets them come and go.
    val onIsland = placed.filter { it.type.isAnimal }.groupingBy { it.type }.eachCount()
    val allAnimals = BuildingType.entries.filter { it.isAnimal && ((onIsland[it] ?: 0) > 0 || (inventory[it] ?: 0) > 0) }
    val allBuildings = BuildingType.entries.filter { it.removable && !it.isAnimal && (inventory[it] ?: 0) > 0 }
    val allOwned = ShopItem.entries.filter { it.stored && (items[it] ?: 0) > 0 }
    val raidStock by vm.raidStock.collectAsStateWithLifecycle()
    val allRaids = com.islandsurvival.app.domain.RaidItems.sorted(raidStock)
    val raidTickets by vm.raidTickets.collectAsStateWithLifecycle()
    val showTickets = raidTickets > 0 && filter.shows(BagFilter.RAIDS) && hit(tr("副本券", "Raid ticket"))

    val showRest = filter.shows(BagFilter.ITEMS) && hit(ShopItem.REST_TICKET.label, ShopItem.REST_TICKET.description)
    val owned = if (filter.shows(BagFilter.ITEMS)) allOwned.filter { hit(it.label, it.description) }.sortedBy { itemGroupOrder(it.kind) } else emptyList()
    val animals = if (filter.shows(BagFilter.ANIMALS)) allAnimals.filter { hit(it.label) } else emptyList()
    val buildings = if (filter.shows(BagFilter.BUILDINGS)) allBuildings.filter { hit(it.label, BuildingCategory.of(it).label) } else emptyList()
    val byCategory = buildings.groupBy { BuildingCategory.of(it) }.toSortedMap(compareBy { it.ordinal })
    val raids = if (filter.shows(BagFilter.RAIDS)) allRaids.filter { (k, _) -> hit(k.label) } else emptyList()
    val nowMs = System.currentTimeMillis()
    val active = p.buffs.filterValues { it.active(nowMs) }
    val nothing = !showRest && owned.isEmpty() && animals.isEmpty() && buildings.isEmpty() && raids.isEmpty() && !showTickets

    LazyColumn(
        Modifier.fillMaxSize().testTag("bag-tab"),
        contentPadding = PaddingValues(Spacing.lg),
        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        item(key = "title") {
            SectionTitle(tr("背包", "Bag")) { StatPill(Badge.TICKET, vm.amount(p.streak.restTickets), tr("休息券", "Rest tickets")) }
        }
        if (p.restUntilMs > nowMs) {
            item(key = "rest-on") { HelpText(tr("土地不會貧瘠：到 ${formatTime(p.restUntilMs)}", "No barren land until ${formatTime(p.restUntilMs)}"), color = MaterialTheme.colorScheme.primary) }
        }
        if (active.isNotEmpty() && filter.shows(BagFilter.ITEMS) && q.isEmpty()) {
            item(key = "buffs") {
                Surface(color = MaterialTheme.colorScheme.tertiaryContainer, shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth().testTag("active-buffs")) {
                    Column(Modifier.padding(Spacing.md), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(tr("生效中", "Active"), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onTertiaryContainer)
                        active.forEach { (type, st) ->
                            val left = if (st.charges > 0) tr("剩 ${st.charges} 次", "${st.charges} left") else tr("到 ${formatTime(st.untilMs)}", "until ${formatTime(st.untilMs)}")
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                ShopItem.entries.firstOrNull { it.buff == type }?.let {
                                    BadgeIcon(itemBadge(it), contentDescription = null, size = IconSize.md)
                                    Spacer(Modifier.width(Spacing.sm))
                                }
                                Text(tr("${type.label}（$left）", "${type.label} ($left)"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onTertiaryContainer)
                            }
                        }
                    }
                }
            }
        }
        item(key = "search") {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it.take(20) },
                label = { Text(tr("找背包裡的東西", "Search the bag")) },
                singleLine = true,
                leadingIcon = { GlyphIcon(Glyph.SEARCH, contentDescription = null, size = IconSize.md) },
                trailingIcon = if (query.isNotEmpty()) ({
                    androidx.compose.material3.IconButton(onClick = { query = "" }, modifier = Modifier.testTag("bag-search-clear")) {
                        GlyphIcon(Glyph.CLOSE, contentDescription = tr("清除", "Clear"), size = IconSize.md)
                    }
                }) else null,
                modifier = Modifier.fillMaxWidth().testTag("bag-search"),
            )
        }
        item(key = "filters") {
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                BagFilter.entries.forEach { f ->
                    FilterChip(
                        selected = filter == f,
                        onClick = { filter = f },
                        label = { Text(f.label) },
                        modifier = Modifier.heightIn(min = TouchTarget).testTag("bag-filter-${f.name.lowercase()}"),
                    )
                }
            }
        }
        if (showRest || owned.isNotEmpty()) {
            item(key = "items-title") { BagHeader(tr("道具", "Items")) }
        }
        if (showRest) item(key = "rest") {
            ShopRow(
                icon = { BadgeIcon(Badge.TICKET, contentDescription = null, size = 36.dp) },
                title = if (vm.unlimited) tr("休息券：無限", "Rest tickets: unlimited") else tr("休息券 ×${p.streak.restTickets}", "Rest tickets ×${p.streak.restTickets}"),
                lines = listOf(ShopItem.REST_TICKET.description),
                action = tr("使用", "Use"),
                enabled = p.streak.restTickets > 0,
                tag = "use-REST_TICKET",
            ) { vm.useItem(ShopItem.REST_TICKET) }
        }
        owned.groupBy { itemGroup(it.kind) }.forEach { (group, list) ->
            item(key = "ig-$group") { HelpText(group, Modifier.padding(top = Spacing.xs)) }
            items(list, key = { it.name }) { item ->
                ShopRow(
                    icon = { BadgeIcon(itemBadge(item), contentDescription = null, size = 36.dp) },
                    title = if (vm.unlimited) tr("${item.label}：無限", "${item.label}: unlimited") else "${item.label} ×${items[item] ?: 0}",
                    lines = listOf(item.description),
                    action = if (item.kind == ItemKind.CHARM) null else tr("使用", "Use"),
                    enabled = true,
                    tag = "use-${item.name}",
                ) { vm.useItem(item) }
            }
        }
        if (byCategory.isNotEmpty()) {
            item(key = "buildings-title") { BagHeader(tr("建築", "Buildings"), tr("點「放到島上」就能擺出去", "Tap “Place on the island” to put one out")) }
            byCategory.forEach { (cat, list) ->
                item(key = "bc-${cat.name}") { HelpText("${cat.label}（${list.sumOf { inventory[it] ?: 0 }}）", Modifier.padding(top = Spacing.xs)) }
                items(list, key = { "b-${it.name}" }) { type ->
                    ShopRow(
                        icon = { SpriteIcon(type, Modifier.size(40.dp)) },
                        title = "${type.label} ×${inventory[type] ?: 0}",
                        lines = emptyList(),
                        action = tr("放到島上", "Place on the island"),
                        enabled = true,
                        tag = "bag-place-${type.name}",
                    ) { vm.placeFromBag(type) }
                }
            }
        }
        if (animals.isNotEmpty()) {
            item(key = "animals-title") { BagHeader(tr("動物", "Animals"), tr("− 叫回背包，＋ 放回島上", "− calls one back to the bag, + lets one out")) }
            items(animals, key = { "a-${it.name}" }) { type -> AnimalRow(vm, type, onIsland[type] ?: 0, inventory[type] ?: 0) }
        }
        if (showTickets) {
            item(key = "tickets-title") { BagHeader(tr("副本券", "Raid tickets"), tr("到商店的限定副本按「用副本券兌換」，一張換一個", "Redeem one on any limited raid in the shop")) }
            item(key = "tickets") {
                ShopRow(
                    icon = { BadgeIcon(Badge.RAID_TICKET, null, size = 40.dp) },
                    title = tr("副本券 ×$raidTickets", "Raid ticket ×$raidTickets"),
                    lines = listOf(tr("可兌換任何一個限定副本", "Redeems for any limited raid")),
                    action = tr("兌換", "Redeem"),
                    enabled = true,
                    tag = "bag-raid-ticket",
                ) { vm.openShop(ShopSection.RAIDS) }
            }
        }
        if (raids.isNotEmpty()) {
            item(key = "raids-title") { BagHeader(tr("副本", "Raids"), tr("按「提供」給團隊一起打；點副本看細節或送給好友", "Tap Provide to play it with your team; tap a raid for details or to give it")) }
            items(raids, key = { "r-${it.first.wire}" }) { (k, n) ->
                ShopRow(
                    icon = { SpriteIcon(k.reward.building, Modifier.size(40.dp)) },
                    title = "${k.label} ×$n",
                    lines = listOf("★".repeat(k.tier) + tr("・HP 每人 ${k.perMember}・${k.timeText}", " · HP ${k.perMember} each · ${k.timeText}")),
                    action = tr("提供", "Provide"),
                    enabled = !vm.teamBusy,
                    tag = "bag-raid-${k.wire}",
                    onRowClick = { vm.openRaidDetail(k) },
                ) { vm.askStartRaid(k) }
            }
        }
        if (nothing) item(key = "empty") {
            HelpText(
                when {
                    q.isNotEmpty() -> tr("找不到「$q」", "Nothing matches “$q”")
                    filter == BagFilter.ITEMS -> tr("還沒有道具", "No items yet")
                    filter == BagFilter.BUILDINGS -> tr("還沒有建築", "No buildings yet")
                    filter == BagFilter.ANIMALS -> tr("還沒有動物", "No animals yet")
                    filter == BagFilter.RAIDS -> tr("還沒有副本：在商店的「副本」買，或從豪華通行證、好友那裡拿到", "No raids yet: buy them under Raids in the shop, or get them from the deluxe pass or friends")
                    else -> tr("背包是空的", "The bag is empty")
                },
                Modifier.padding(vertical = Spacing.md).testTag("bag-empty"),
            )
        }
        item(key = "shop") {
            OutlinedButton(
                onClick = { vm.openShop(if (filter == BagFilter.RAIDS) ShopSection.RAIDS else ShopSection.ITEMS) },
                modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget).padding(top = Spacing.sm),
            ) { Text(tr("去商店", "To the shop")) }
        }
    }
}

/** A section title in the bag, with a line of help. */
@Composable
private fun BagHeader(title: String, help: String? = null) {
    Column(Modifier.padding(top = Spacing.sm)) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        if (help != null) HelpText(help)
    }
}

/** One kind of animal: how many walk the island, how many wait in the bag, and −／+ to move one. */
@Composable
private fun AnimalRow(vm: GameViewModel, type: BuildingType, onIsland: Int, inBag: Int) {
    Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth().testTag("animal-${type.name}")) {
        Row(Modifier.padding(Spacing.md), verticalAlignment = Alignment.CenterVertically) {
            SpriteIcon(type, Modifier.size(40.dp))
            Spacer(Modifier.width(Spacing.md))
            Column(Modifier.weight(1f)) {
                Text(type.label, style = MaterialTheme.typography.titleSmall)
                HelpText(if (inBag > 0) tr("背包 $inBag", "Bag $inBag") else tr("背包沒有", "None in the bag"))
            }
            androidx.compose.material3.OutlinedIconButton(
                onClick = { vm.recallAnimal(type) },
                enabled = onIsland > 0,
                modifier = Modifier.testTag("animal-minus-${type.name}"),
            ) { GlyphIcon(Glyph.MINUS, contentDescription = tr("叫回一隻${type.label}", "Call a ${type.label} back"), size = IconSize.md) }
            Text(
                "$onIsland",
                style = MaterialTheme.typography.titleLarge,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                modifier = Modifier.width(48.dp).semantics { contentDescription = tr("島上 $onIsland 隻", "$onIsland on the island") }.testTag("animal-count-${type.name}"),
            )
            androidx.compose.material3.OutlinedIconButton(
                onClick = { vm.releaseAnimal(type) },
                enabled = inBag > 0,
                modifier = Modifier.testTag("animal-plus-${type.name}"),
            ) { GlyphIcon(Glyph.PLUS, contentDescription = tr("放一隻${type.label}到島上", "Let a ${type.label} out on the island"), size = IconSize.md) }
        }
    }
}

@Composable
fun FertilizeSheetContent(vm: GameViewModel, item: ShopItem) {
    SectionTitle(item.label)
    HelpText(tr("點地圖上的焦土", "Tap burnt land on the map"))
    OutlinedButton(onClick = vm::cancelFertilize, modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget)) { Text(tr("取消", "Cancel")) }
}

// ---- Today tab cards --------------------------------------------------------------------

/**
 * 新手 14 天通行證 (1.0.0): a 7×2 grid of days. A day opens with each day that has a finished focus;
 * opened cells can be claimed. Days 3, 7 and 14 hold buildings (14: the exclusive boat).
 */
@Composable
fun StarterPassCard(vm: GameViewModel) {
    val s = vm.starter ?: return
    if (!s.visible(System.currentTimeMillis())) return
    AppCard(Modifier.testTag("starter-card")) {
        SectionTitle(tr("新手 14 天通行證", "14-day starter pass")) {
            Text("${s.claimed.size}/${StarterPass.DAYS}", style = MaterialTheme.typography.labelLarge)
        }
        HelpText(tr("每天完成一次專注就開一格，第 14 天送限定「啟航小船」", "Each day with a finished focus opens a cell — day 14 gives the exclusive Starter boat"))
        StarterPass.CELLS.chunked(7).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                row.forEach { c ->
                    val claimed = c.day in s.claimed
                    val open = c.day <= s.opened && !claimed
                    val color = when {
                        claimed -> MaterialTheme.colorScheme.surfaceVariant
                        open -> MaterialTheme.colorScheme.primaryContainer
                        else -> MaterialTheme.colorScheme.surface
                    }
                    Surface(
                        onClick = { if (open) vm.claimStarter(c.day) },
                        enabled = open,
                        color = color,
                        shape = MaterialTheme.shapes.small,
                        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.weight(1f).heightIn(min = TouchTarget).testTag("starter-${c.day}"),
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center, modifier = Modifier.padding(vertical = Spacing.xs)) {
                            Text("${c.day}", style = MaterialTheme.typography.labelMedium)
                            if (claimed) {
                                GlyphIcon(Glyph.CHECK, contentDescription = tr("已領", "Claimed"), size = IconSize.sm, tint = MaterialTheme.colorScheme.primary)
                            } else if (c.buildings.isNotEmpty()) {
                                Text("🎁", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(Spacing.xs))
        }
        val next = StarterPass.cell((s.opened + 1).coerceAtMost(StarterPass.DAYS))
        if (s.claimable.isNotEmpty()) {
            HelpText(tr("點亮的格子可以領取", "Tap a lit cell to claim it"))
        } else if (next != null && s.opened < StarterPass.DAYS) {
            HelpText(tr("下一格：", "Next: ") + next.lines().joinToString("、"))
        }
    }
}

@Composable
fun NewbieCard(vm: GameViewModel) {
    val n = vm.newbie ?: return
    if (n.claimed) return
    AppCard(Modifier.testTag("newbie-card")) {
        SectionTitle(tr("新手任務", "Starter quests")) { Text("${n.done.size}/${NewbieTask.entries.size}", style = MaterialTheme.typography.labelLarge) }
        NewbieTask.entries.forEach { t ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (t in n.done) {
                    GlyphIcon(Glyph.CHECK, contentDescription = tr("完成", "Done"), size = IconSize.md, tint = MaterialTheme.colorScheme.primary)
                } else {
                    Box(Modifier.size(IconSize.md))
                }
                Spacer(Modifier.width(Spacing.sm))
                Text(t.label, style = MaterialTheme.typography.bodyMedium)
            }
        }
        HelpText(
            tr("全部完成領新手禮", "Finish them all for the starter gift"),
        )
        Button(
            onClick = vm::claimNewbie,
            enabled = n.allDone,
            modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget).testTag("claim-newbie"),
        ) { Text(if (n.allDone) tr("領取新手獎勵", "Claim the starter reward") else tr("完成全部任務後領取", "Claim after finishing them all")) }
    }
}

/**
 * 星期一礦坑 (0.80.21): on Mondays, one stopwatch run — the longer the focus, the more diamonds
 * (faster at higher levels; 1.0.0 doesn't say how many minutes make one). Opens the setup page
 * ([MineSetupScreen]). Other days: when it opens, and last time.
 */
@Composable
fun MineCard(vm: GameViewModel, today: LocalDate) {
    val player by vm.player.collectAsStateWithLifecycle()
    val p = player ?: return
    val open = MineRules.isOpen(today)
    val tried = p.mineTried(today)
    val running = vm.active != null && vm.active?.id == vm.mineSessionId
    AppCard(Modifier.testTag("mine-card")) {
        SectionTitle(tr("星期一礦坑", "Monday mine")) { BadgeIcon(Badge.DIAMOND, contentDescription = null, size = IconSize.md) }
        HelpText(
            tr("每星期一挑戰一次：連續專注越久，挖到的鑽石越多。", "One try every Monday: the longer you focus in one go, the more diamonds you dig."),
        )
        when {
            open && running -> Text(tr("挖礦中……回到計時畫面看看挖了幾顆", "Digging… see the timer for how many so far"), style = MaterialTheme.typography.bodyLarge)
            open && !tried -> Button(
                onClick = { vm.route = Route.MineSetup },
                enabled = vm.active == null,
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).testTag("mine-open"),
            ) { Text(tr("進入礦坑", "Enter the mine"), style = MaterialTheme.typography.titleMedium) }
            open -> Text(
                tr("今天挖了 ${p.mineMinutes} 分鐘，得到 ${MineRules.diamonds(p.mineMinutes)} 顆鑽石。下星期一再來！", "Today: ${p.mineMinutes} minutes, ${MineRules.diamonds(p.mineMinutes)} diamonds. See you next Monday!"),
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.testTag("mine-done"),
            )
            else -> {
                Text(tr("下次開放：${MineRules.nextMonday(today).format(dateFormat)}（星期一）", "Next opening: ${MineRules.nextMonday(today).format(dateFormat)} (Monday)"), style = MaterialTheme.typography.bodyLarge)
                p.mineDate?.let { d ->
                    HelpText(tr("上次（${d.format(dateFormat)}）挖了 ${p.mineMinutes} 分鐘、${MineRules.diamonds(p.mineMinutes)} 顆鑽石", "Last time (${d.format(dateFormat)}): ${p.mineMinutes} minutes, ${MineRules.diamonds(p.mineMinutes)} diamonds"))
                }
            }
        }
    }
}

@Composable
fun AdCard(vm: GameViewModel) {
    if (!vm.ads) return
    val member = vm.subscribed()
    val left = vm.adChestsLeft
    AppCard(Modifier.testTag("ad-card")) {
        SectionTitle(tr("廣告禮包", "Ad chests")) {
            Text(tr("今天還有 $left / ${vm.adChestsPerDay} 次", "$left of ${vm.adChestsPerDay} left today"), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        HelpText(
            if (member) tr("月卡會員免看廣告，獎勵加倍。從 3 個寶箱選一個打開。", "Island Owner pass: no ad and double rewards. Pick one of 3 chests.")
            else tr("看一段廣告，從 3 個寶箱選一個打開：金幣、開拓旗、道具，運氣好有鑽石。", "Watch an ad, then pick one of 3 chests: coins, flags, items, and diamonds if you’re lucky."),
        )
        FilledTonalButton(
            onClick = vm::watchAd,
            enabled = left > 0,
            modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget).testTag("watch-ad"),
        ) { Text(if (left <= 0) tr("今天的都開完了", "All opened today") else if (member) tr("直接開寶箱", "Open the chests") else tr("看廣告開寶箱", "Watch an ad")) }
    }
}

@Composable
fun MemberDailyCard(vm: GameViewModel) {
    if (!vm.subscribed()) return
    AppCard {
        SectionTitle(tr("會員禮包", "Member gift")) { BadgeIcon(Badge.CROWN, contentDescription = null, size = IconSize.md) }
        HelpText(tr("每天一份", "One a day"))
        Button(
            onClick = vm::claimMemberDaily,
            enabled = !vm.memberDailyClaimed,
            modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget),
        ) { Text(if (vm.memberDailyClaimed) tr("今日已領取", "Claimed today") else tr("領取", "Claim")) }
    }
}


@Composable
fun SleepRewardCard(vm: GameViewModel) {
    val n = vm.sleepNight ?: return
    if (!vm.sleepEnabled) return
    AppCard(Modifier.testTag("sleep-card")) {
        SectionTitle(tr("睡眠簽到", "Sleep check-in")) { Text("☾", style = MaterialTheme.typography.titleLarge) }
        when {
            vm.sleepClaimed -> HelpText(tr("已領取", "Claimed"))
            n.broken -> HelpText(tr("昨晚開了 App，沒有獎勵", "An app was opened last night: no reward"))
            n.eligible -> {
                Text(tr("昨晚整晚沒有開 App，太棒了！", "No apps opened all night. Brilliant!"), style = MaterialTheme.typography.bodyLarge)
                if (n.streakBefore > 0) HelpText(tr("已經連續 ${n.streakBefore} 晚，獎勵有加成", "${n.streakBefore} nights in a row: a bigger reward"))
                Button(
                    onClick = { vm.claimSleep() },
                    modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget).testTag("claim-sleep"),
                ) { Text(tr("簽到領取睡眠獎勵", "Check in for the sleep reward")) }
            }
            else -> HelpText(tr("明天起床後回來簽到", "Come back to check in tomorrow morning"))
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
        SectionTitle(tr("現在是${phase.label}（${phase.hours}）", "It’s ${phase.label} now (${phase.hours})"))
        Text(phase.effect, style = MaterialTheme.typography.bodyMedium)
    }
}

/**
 * 島嶼繁榮度 (0.84.0): the score from buildings and land, its 繁榮等級, what that level gives
 * every session, and how far the next one is.
 */
@Composable
fun ProsperityCard(vm: GameViewModel) {
    val buildings by vm.buildings.collectAsStateWithLifecycle()
    val world by vm.world.collectAsStateWithLifecycle()
    val P = com.islandsurvival.app.domain.Prosperity
    val score = P.score(buildings.map { it.type }, world.count { it.owned })
    val tier = P.tier(score)
    val next = P.nextAt(score)
    AppCard(Modifier.testTag("prosperity-card")) {
        SectionTitle(tr("島嶼繁榮度", "Island prosperity")) {
            Text(tr("Lv$tier ${P.name(tier)}", "Lv$tier ${P.name(tier)}"), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        }
        Text("%,d".format(score), style = MaterialTheme.typography.headlineSmall, modifier = Modifier.testTag("prosperity-score"))
        if (next != null) {
            val from = P.THRESHOLDS[tier]
            LinearMeter((score - from).toFloat() / (next - from), MaterialTheme.colorScheme.primary, Modifier.fillMaxWidth(), height = 8.dp)
            HelpText(tr("再 ${"%,d".format(next - score)} 升到 Lv${tier + 1} ${P.name(tier + 1)}", "${"%,d".format(next - score)} more for Lv${tier + 1} ${P.name(tier + 1)}"))
        } else {
            HelpText(tr("已經是最高等級了！", "That’s the top level!"))
        }
        val bonus = P.bonus(tier)
        Text(
            if (bonus.none) tr("蓋建築、開拓土地就能提升繁榮度，升級後每場專注都有加成", "Build and claim land to raise it; each level adds to every focus session")
            else tr("每場專注：", "Every session: ") + P.describe(bonus),
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.testTag("prosperity-bonus"),
        )
        HelpText(tr("建築越稀有、土地越多，繁榮度越高。排行榜也比這個分數。", "Rarer buildings and more land raise it. The leaderboard ranks by it too."))
    }
}
