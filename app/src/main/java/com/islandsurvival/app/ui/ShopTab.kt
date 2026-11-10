package com.islandsurvival.app.ui

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ButtonDefaults
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import com.islandsurvival.app.domain.Bundle
import com.islandsurvival.app.domain.BundleShop
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.islandsurvival.app.domain.BuildingCategory
import com.islandsurvival.app.domain.BuildingType
import com.islandsurvival.app.domain.CoinPack
import com.islandsurvival.app.domain.CoinShop
import com.islandsurvival.app.domain.DiamondPack
import com.islandsurvival.app.domain.DiamondShop
import com.islandsurvival.app.domain.IslandRules
import com.islandsurvival.app.domain.DriftLoot
import com.islandsurvival.app.domain.ItemKind
import com.islandsurvival.app.domain.ItemRules
import com.islandsurvival.app.domain.MineRules
import com.islandsurvival.app.domain.PlayerState
import com.islandsurvival.app.domain.Progression
import com.islandsurvival.app.domain.ShopItem
import com.islandsurvival.app.domain.StreakRules
import com.islandsurvival.app.domain.Subscription
import androidx.compose.material3.Tab as M3Tab

/** The shop tab: buildings by category, items, diamond packs and the membership. */
@Composable
fun ShopTab(vm: GameViewModel, modifier: Modifier = Modifier) {
    val player by vm.player.collectAsStateWithLifecycle()
    val p = player ?: return
    val level = Progression.levelFor(p.xp)
    Column(modifier.fillMaxSize()) {
        ShopHeader(vm, p, level, vm.subscribed())
        val sections = vm.shopSections
        if (vm.shopSection !in sections) vm.shopSection = ShopSection.BUILDINGS
        PrimaryTabRow(selectedTabIndex = sections.indexOf(vm.shopSection).coerceAtLeast(0), modifier = Modifier.testTag("shop-sections")) {
            sections.forEach { s ->
                M3Tab(
                    selected = vm.shopSection == s,
                    onClick = { vm.shopSection = s },
                    text = { Text(s.label, maxLines = 1) },
                    modifier = Modifier.heightIn(min = TouchTarget).testTag("shop-tab-${s.name}"),
                )
            }
        }
        when (vm.shopSection) {
            ShopSection.BUILDINGS -> BuildingsSection(vm, p, level)
            ShopSection.ITEMS -> ItemsSection(vm, p, level)
            ShopSection.DIAMONDS -> DiamondsSection(vm)
            ShopSection.MEMBERSHIP -> MembershipSection(vm, p)
        }
    }
    vm.detailBuilding?.let { BuildingDetailSheet(vm, it, p, level) }
}

@Composable
private fun ShopHeader(vm: GameViewModel, p: PlayerState, level: Int, member: Boolean) {
    Column(Modifier.fillMaxWidth().padding(start = Spacing.lg, end = Spacing.lg, top = Spacing.lg, bottom = Spacing.sm)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("商店", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            if (member) {
                Surface(color = MaterialTheme.colorScheme.tertiaryContainer, shape = RoundedCornerShape(50)) {
                    Row(Modifier.padding(horizontal = Spacing.md, vertical = Spacing.xs), verticalAlignment = Alignment.CenterVertically) {
                        BadgeIcon(Badge.CROWN, contentDescription = null, size = IconSize.sm)
                        Spacer(Modifier.width(Spacing.xs))
                        Text("會員", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onTertiaryContainer)
                    }
                }
                Spacer(Modifier.width(Spacing.sm))
            }
            Text("Lv $level", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.size(Spacing.sm))
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            StatPill(Badge.COIN, vm.amount(p.coins), "金幣")
            StatPill(Badge.DIAMOND, vm.amount(p.diamonds), "鑽石")
            StatPill(Badge.FLAG, vm.amount(p.flags), "開拓旗")
        }
    }
}

// ---- Buildings ---------------------------------------------------------------------------

private fun sortKey(t: BuildingType, level: Int): Int = when {
    t.collectible -> 100_000 + t.ordinal
    level >= t.unlockLevel -> t.unlockLevel * 100
    else -> 10_000 + t.unlockLevel * 100
}

private fun canAfford(t: BuildingType, p: PlayerState) = p.coins >= t.cost && p.diamonds >= t.diamondCost

@Composable
private fun BuildingsSection(vm: GameViewModel, p: PlayerState, level: Int) {
    val inventory by vm.inventory.collectAsStateWithLifecycle()
    val buildings by vm.buildings.collectAsStateWithLifecycle()
    val placed = remember(buildings) { buildings.groupingBy { it.type }.eachCount() }
    val filter = vm.buildingFilter
    val owned: (BuildingType) -> Int = { t -> (inventory[t] ?: 0) + (placed[t] ?: 0) }
    val list = remember(filter, vm.onlyAffordable, vm.onlyNotOwned, level, p.coins, p.diamonds, inventory, placed) {
        BuildingType.entries
            .filter { it != BuildingType.HUT && filter.matches(it) }
            .filter { !vm.onlyAffordable || (it.purchasable && level >= it.unlockLevel && canAfford(it, p) && IslandRules.inSeason(it, java.time.LocalDate.now(), level)) }
            .filter { !vm.onlyNotOwned || owned(it) == 0 }
            .sortedBy { sortKey(it, level) }
    }
    // A new category or filter starts from the top of the list.
    val grid = rememberLazyGridState()
    LaunchedEffect(filter, vm.onlyAffordable, vm.onlyNotOwned) { grid.scrollToItem(0) }
    var pickAll by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize()) {
        val chips = rememberLazyListState()
        LaunchedEffect(filter) {
            val i = vm.buildingFilters.indexOf(filter)
            if (i >= 0) chips.animateScrollToItem((i - 1).coerceAtLeast(0))
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            LazyRow(
                state = chips,
                modifier = Modifier.weight(1f).testTag("filter-row"),
                contentPadding = PaddingValues(start = Spacing.lg, end = Spacing.sm, top = Spacing.sm, bottom = Spacing.sm),
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
            ) {
                items(vm.buildingFilters, key = { it.label }) { f ->
                    FilterChip(
                        selected = filter == f,
                        onClick = { vm.buildingFilter = f },
                        leadingIcon = filterIcon(f)?.let { icon -> { SpriteIcon(icon, Modifier.size(22.dp)) } },
                        label = { Text(f.label) },
                        modifier = Modifier.heightIn(min = TouchTarget).testTag("filter-${f.label}"),
                    )
                }
            }
            // Every category at once, as a grid of pictures.
            FilledTonalIconButton(onClick = { pickAll = true }, modifier = Modifier.padding(end = Spacing.md).testTag("filter-all-categories")) {
                GlyphIcon(Glyph.CHEVRON, contentDescription = "全部分類")
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = Spacing.lg),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            Text("共 ${list.size} 款", style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
            FilterChip(
                selected = vm.onlyAffordable,
                onClick = { vm.onlyAffordable = !vm.onlyAffordable },
                label = { Text("買得起") },
                modifier = Modifier.testTag("filter-affordable"),
            )
            FilterChip(
                selected = vm.onlyNotOwned,
                onClick = { vm.onlyNotOwned = !vm.onlyNotOwned },
                label = { Text("尚未擁有") },
                modifier = Modifier.testTag("filter-not-owned"),
            )
        }
        if (pickAll) CategoryPicker(vm, onDismiss = { pickAll = false })
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 104.dp),
            state = grid,
            modifier = Modifier.weight(1f).testTag("shop-grid"),
            contentPadding = PaddingValues(start = Spacing.lg, end = Spacing.lg, top = Spacing.sm, bottom = Spacing.xl),
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            if (list.isEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    HelpText(if (vm.onlyNotOwned && !vm.onlyAffordable) "這一類全部都有了" else "沒有符合的建築")
                }
            }
            items(list, key = { it.name }) { t ->
                BuildingCard(t, level, p, owned = owned(t)) { vm.detailBuilding = t }
            }
        }
    }
}

@Composable
private fun PriceTag(t: BuildingType, dim: Boolean = false) {
    when {
        t.collectible -> Text(
            if (t in StreakRules.MILESTONES.values) "連續里程碑" else "每日寶箱",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        t.premium -> PriceChip(t.diamondCost, Currency.DIAMONDS, dim = dim)
        else -> PriceChip(t.cost, Currency.COINS, dim = dim)
    }
}

@Composable
private fun BuildingCard(t: BuildingType, level: Int, p: PlayerState, owned: Int, onClick: () -> Unit) {
    val locked = t.purchasable && level < t.unlockLevel
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = MaterialTheme.shapes.large,
        color = colors.surfaceContainerLow,
        border = if (owned > 0) BorderStroke(1.5.dp, colors.primary.copy(alpha = 0.55f)) else BorderStroke(1.dp, colors.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("card-${t.name}")
            .semantics(mergeDescendants = true) {
                contentDescription = "${t.label}，" + when {
                    t.collectible -> "收藏品"
                    locked -> "Lv${t.unlockLevel} 解鎖"
                    t.premium -> "${t.diamondCost} 鑽石"
                    else -> "${t.cost} 金幣"
                }
            },
    ) {
        Column(Modifier.padding(Spacing.sm), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                Modifier.fillMaxWidth().aspectRatio(1.2f).clip(MaterialTheme.shapes.medium)
                    .background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(colors.surfaceContainerHigh, colors.surfaceContainerHighest))),
                contentAlignment = Alignment.Center,
            ) {
                SpriteIcon(t, Modifier.size(60.dp).alpha(if (locked) 0.45f else 1f))
                if (locked) {
                    Surface(
                        color = colors.inverseSurface.copy(alpha = 0.85f),
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.align(Alignment.TopEnd).padding(Spacing.xs),
                    ) {
                        Row(Modifier.padding(horizontal = 6.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                            GlyphIcon(Glyph.LOCK, contentDescription = null, size = 12.dp, tint = colors.inverseOnSurface)
                            Spacer(Modifier.width(2.dp))
                            Text("Lv${t.unlockLevel}", style = MaterialTheme.typography.labelSmall, color = colors.inverseOnSurface)
                        }
                    }
                }
                if (owned > 0) {
                    Surface(color = colors.primary, shape = RoundedCornerShape(50), modifier = Modifier.align(Alignment.BottomStart).padding(Spacing.xs)) {
                        Text("×$owned", style = MaterialTheme.typography.labelSmall, color = colors.onPrimary, modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp))
                    }
                }
                if (t.subscriberOnly) {
                    BadgeIcon(Badge.CROWN, contentDescription = null, size = 16.dp, modifier = Modifier.align(Alignment.TopStart).padding(Spacing.xs))
                }
                t.season?.let { season ->
                    Surface(
                        color = colors.tertiary.copy(alpha = if (season.isOpen(java.time.LocalDate.now())) 0.95f else 0.5f),
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.align(Alignment.BottomEnd).padding(Spacing.xs),
                    ) {
                        Text("${season.label}限定", style = MaterialTheme.typography.labelSmall, color = colors.onTertiary, modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp))
                    }
                }
            }
            Spacer(Modifier.size(Spacing.xs))
            Text(t.label, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
            Spacer(Modifier.size(2.dp))
            PriceTag(t, dim = locked || (!t.collectible && !canAfford(t, p)))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BuildingDetailSheet(vm: GameViewModel, t: BuildingType, p: PlayerState, level: Int) {
    val inventory by vm.inventory.collectAsStateWithLifecycle()
    val buildings by vm.buildings.collectAsStateWithLifecycle()
    val inBag = inventory[t] ?: 0
    val onIsland = buildings.count { it.type == t }
    val member = vm.subscribed()
    ModalBottomSheet(
        onDismissRequest = { vm.detailBuilding = null },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            Modifier.fillMaxWidth().padding(start = Spacing.lg, end = Spacing.lg, bottom = Spacing.xl).testTag("building-detail"),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            Box(
                Modifier.size(140.dp).clip(RoundedCornerShape(24.dp)).background(MaterialTheme.colorScheme.surfaceContainerHighest),
                contentAlignment = Alignment.Center,
            ) { SpriteIcon(t, Modifier.size(112.dp)) }
            Text(t.label, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                InfoChip(BuildingCategory.of(t).label)
                if (t.purchasable) InfoChip("Lv${t.unlockLevel} 解鎖")
                if (t.premium) InfoChip("鑽石限定")
                if (t.subscriberOnly) InfoChip("會員限定")
                t.season?.let { InfoChip("${it.label}限定") }
            }
            Text("背包 $inBag・島上 $onIsland", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (t.collectible) {
                val how = StreakRules.MILESTONES.entries.firstOrNull { it.value == t }?.let { "連續 ${it.key} 天完成每日任務取得" }
                    ?: "達成每日目標後打開今日寶箱，有 ${DriftLoot.percent(t)}% 機率取得"
                HelpText(how)
            } else {
                val season = t.season
                val reason = when {
                    season != null && !IslandRules.inSeason(t, java.time.LocalDate.now(), level) ->
                        "${season.label}限定：${season.window}才買得到（Lv${IslandRules.SEASON_FREE_LEVEL} 起全年開放）"
                    t.subscriberOnly && !member -> "會員限定：開通月卡才能購買"
                    level < t.unlockLevel -> "升到 Lv${t.unlockLevel} 才能購買（目前 Lv$level）"
                    !canAfford(t, p) -> if (t.premium) "鑽石不足（還差 ${t.diamondCost - p.diamonds}）" else "金幣不足（還差 ${t.cost - p.coins}）"
                    else -> null
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("價格", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.width(Spacing.sm))
                    PriceTag(t)
                }
                reason?.let { HelpText(it, color = MaterialTheme.colorScheme.error) }
                val maxQty = when {
                    reason != null -> 1
                    t.premium -> p.diamonds / t.diamondCost.coerceAtLeast(1)
                    else -> p.coins / t.cost.coerceAtLeast(1)
                }.coerceIn(1, ItemRules.MAX_PER_PURCHASE)
                var qty by remember(t) { mutableIntStateOf(1) }
                if (reason == null) {
                    QuantityStepper(qty, { qty = it }, 1..maxQty, tag = "building-qty")
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("合計", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.width(Spacing.sm))
                        PriceChip(
                            if (t.premium) t.diamondCost * qty else t.cost * qty,
                            if (t.premium) Currency.DIAMONDS else Currency.COINS,
                        )
                    }
                }
                Button(
                    onClick = { vm.buyBuilding(t, qty) },
                    enabled = reason == null && !vm.buyingBuilding,
                    shapes = ButtonDefaults.shapes(),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("buy-building"),
                ) { Text(if (qty > 1) "購買 ×$qty（放進背包）" else "購買（放進背包）") }
            }
            if (inBag > 0) {
                OutlinedButton(
                    onClick = { vm.placeFromBag(t) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget).testTag("place-from-bag"),
                ) { Text("去島上放置（背包 $inBag）") }
            }
        }
    }
}

/** "Unlocks at Lv N", on one line, in place of a buy button. */
@Composable
private fun LockedPill(level: Int, modifier: Modifier = Modifier) {
    Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        modifier = modifier.semantics(mergeDescendants = true) { contentDescription = "Lv$level 解鎖" },
    ) {
        Row(
            Modifier.heightIn(min = 40.dp).padding(horizontal = Spacing.md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            GlyphIcon(Glyph.LOCK, contentDescription = null, size = IconSize.sm, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.width(Spacing.xs))
            Text(
                "Lv$level",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

/** Buy several of an item: quantity picker, total price, confirm. */
@Composable
private fun BuyItemDialog(item: ShopItem, p: PlayerState, member: Boolean, onDismiss: () -> Unit, onBuy: (Int) -> Unit) {
    val price = ItemRules.price(item, member)
    val maxQty = ItemRules.maxQuantity(item, p.coins, p.streak.restTickets, member)
    var qty by remember(item) { mutableIntStateOf(1) }
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { BadgeIcon(itemBadge(item), contentDescription = null, size = 48.dp) },
        title = { Text("購買${item.label}") },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
                Text(item.description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (maxQty < 1) {
                    HelpText(
                        if (item.kind == ItemKind.REST && p.streak.restTickets >= StreakRules.MAX_TICKETS) "休息券已經存滿了" else "金幣不足",
                        color = MaterialTheme.colorScheme.error,
                    )
                } else {
                    QuantityStepper(qty, { qty = it }, 1..maxQty, tag = "item-qty")
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("合計", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.width(Spacing.sm))
                        PriceChip(price * qty, Currency.COINS)
                    }
                    HelpText("最多可買 $maxQty 個")
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onBuy(qty) },
                enabled = maxQty >= 1,
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier.heightIn(min = TouchTarget).testTag("confirm-buy"),
            ) { Text(if (qty > 1) "購買 ×$qty" else "購買") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = TouchTarget)) { Text("取消") }
        },
    )
}

@Composable
private fun InfoChip(text: String) {
    Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = RoundedCornerShape(50)) {
        Text(
            text,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier.padding(horizontal = Spacing.md, vertical = Spacing.xs),
        )
    }
}

// ---- Items -------------------------------------------------------------------------------

@Composable
private fun ItemsSection(vm: GameViewModel, p: PlayerState, level: Int) {
    val items by vm.items.collectAsStateWithLifecycle()
    val member = vm.subscribed()
    var buying by remember { mutableStateOf<ShopItem?>(null) }
    buying?.let { item ->
        BuyItemDialog(item, p, member, onDismiss = { buying = null }) { n ->
            buying = null
            vm.buyItem(item, n)
        }
    }
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 160.dp),
        modifier = Modifier.fillMaxSize().testTag("shop-items"),
        contentPadding = PaddingValues(Spacing.lg),
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            if (member) HelpText("會員享折扣")
        }
        items(ShopItem.entries, key = { it.name }) { item ->
            val locked = level < item.unlockLevel
            val owned = when (item.kind) {
                ItemKind.FLAG -> "目前 ${vm.amount(p.flags)}" + if (vm.role.unlimited) "" else " 面"
                ItemKind.REST -> "目前 ${vm.amount(p.streak.restTickets)}" + if (vm.role.unlimited) "" else " 張"
                else -> if (vm.role.unlimited) "背包：無限" else "背包 ×${"%,d".format(items[item] ?: 0)}"
            }
            Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerLow, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                Column(Modifier.padding(Spacing.md).alpha(if (locked) 0.6f else 1f), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier.size(48.dp).clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surfaceContainerHighest),
                            contentAlignment = Alignment.Center,
                        ) { BadgeIcon(itemBadge(item), contentDescription = null, size = 32.dp) }
                        Spacer(Modifier.width(Spacing.sm))
                        Column(Modifier.weight(1f)) {
                            Text(item.label, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(owned, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    // Always two lines (the whole text is in the buy dialog), so every card in a row
                    // is the same height and the prices and buttons line up.
                    Text(item.description, style = MaterialTheme.typography.bodySmall, minLines = 2, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        PriceChip(
                            ItemRules.price(item, member), Currency.COINS,
                            original = if (member) item.coinCost else null,
                            dim = locked || p.coins < ItemRules.price(item, member),
                        )
                        Spacer(Modifier.weight(1f))
                        if (locked) {
                            LockedPill(item.unlockLevel, Modifier.testTag("buy-${item.name}"))
                        } else {
                            FilledTonalButton(
                                onClick = { buying = item },
                                shapes = ButtonDefaults.shapes(),
                                contentPadding = PaddingValues(horizontal = Spacing.lg),
                                modifier = Modifier.heightIn(min = TouchTarget).testTag("buy-${item.name}"),
                            ) { Text("購買", maxLines = 1, softWrap = false) }
                        }
                    }
                }
            }
        }
    }
}

// ---- Diamonds ----------------------------------------------------------------------------

@Composable
private fun DiamondsSection(vm: GameViewModel) {
    vm.detailBundle?.let { BundleDetailSheet(vm, it) }
    // 島主月卡 members top up at 8 折.
    val member = vm.subscribed()
    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        modifier = Modifier.fillMaxSize().testTag("shop-diamonds"),
        contentPadding = PaddingValues(Spacing.lg),
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Surface(color = MaterialTheme.colorScheme.tertiaryContainer, shape = MaterialTheme.shapes.large) {
                Row(Modifier.padding(Spacing.md), verticalAlignment = Alignment.CenterVertically) {
                    BadgeIcon(Badge.DIAMOND, contentDescription = null, size = 32.dp)
                    Spacer(Modifier.width(Spacing.md))
                    Text(
                        (com.islandsurvival.app.domain.FirstPurchase.label(vm.paidBefore)?.let { "$it，全部付費商品適用。" } ?: "") +
                            (if (member && vm.paidBefore >= 2) "島主月卡：鑽石、金幣儲值 8 折。" else "") +
                            "每週一專注挖礦也能拿鑽石。",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                    )
                }
            }
        }
        item(span = { GridItemSpan(maxLineSpan) }) { SectionTitle("組合禮包", Modifier.padding(top = Spacing.sm)) }
        // Laid out like the diamond and coin packs: a grid of cards, cheapest first.
        // The two cards of a row leave room for the longer contents list of the pair, so they
        // are the same height and their price buttons line up.
        val bundles = BundleShop.BUNDLES
        itemsIndexed(bundles, key = { _, b -> b.id }) { i, bundle ->
            val pair = bundles.subList(i - i % 2, minOf(i - i % 2 + 2, bundles.size))
            val contentRows = (pair.maxOf { bundleLines(it).size } + 1) / 2
            val soldOut = !BundleShop.canBuy(bundle, vm.bundlesBought[bundle.id] ?: 0)
            BundleCard(bundle, soldOut, vm.paidBefore, contentRows) { vm.detailBundle = bundle }
        }
        item(span = { GridItemSpan(maxLineSpan) }) { SectionTitle("鑽石", Modifier.padding(top = Spacing.md)) }
        items(DiamondShop.PACKS, key = { it.id }) { pack -> PackCard(pack, vm.paidBefore, member) { vm.requestPurchase(Purchase.Pack(pack)) } }
        item(span = { GridItemSpan(maxLineSpan) }) {
            Column(Modifier.padding(top = Spacing.md)) {
                SectionTitle("金幣")
            }
        }
        items(CoinShop.PACKS, key = { it.id }) { pack -> CoinPackCard(pack, vm.paidBefore, member) { vm.requestPurchase(Purchase.Coins(pack)) } }
    }
}

/**
 * A bundle card in the shop grid: tag, gift icon and name, what's inside, price button. The
 * blurb always takes two lines and the contents [contentRows] rows of two, so every card is the
 * same height and the price buttons of a row line up.
 */
@Composable
private fun BundleCard(bundle: Bundle, soldOut: Boolean, paidBefore: Int, contentRows: Int, modifier: Modifier = Modifier, onBuy: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val lines = bundleLines(bundle)
    Surface(
        shape = MaterialTheme.shapes.large,
        color = c.surfaceContainer,
        modifier = modifier.fillMaxWidth().testTag("bundle-${bundle.id}"),
    ) {
        Column(
            Modifier.padding(Spacing.md),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            Box(Modifier.fillMaxWidth().height(24.dp), contentAlignment = Alignment.TopEnd) {
                bundle.tag?.let { InfoChip(it) }
            }
            BadgeArt(ShopArt.bundle(bundle.id), size = 56.dp, modifier = Modifier.testTag("bundle-art-${bundle.id}"))
            Text(bundle.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1, textAlign = TextAlign.Center)
            Text(
                bundle.blurb,
                style = MaterialTheme.typography.labelSmall,
                color = c.onSurfaceVariant,
                minLines = 2,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
            // What's inside, two to a row in a fixed grid; empty slots keep the height.
            Column(Modifier.fillMaxWidth().padding(vertical = Spacing.xs), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                for (r in 0 until contentRows) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                        for (k in 0..1) {
                            val line = lines.getOrNull(r * 2 + k)
                            if (line == null) {
                                Spacer(Modifier.weight(1f).height(24.dp))
                            } else {
                                Row(
                                    Modifier
                                        .weight(1f)
                                        .height(24.dp)
                                        .clip(RoundedCornerShape(50))
                                        .background(c.surfaceContainerHighest)
                                        .padding(horizontal = Spacing.sm)
                                        .semantics(mergeDescendants = true) { contentDescription = "${line.name} ${line.amount}" },
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center,
                                ) {
                                    BadgeIcon(line.badge, contentDescription = null, size = 16.dp)
                                    Spacer(Modifier.width(4.dp))
                                    Text(line.amount, style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false)
                                }
                            }
                        }
                    }
                }
            }
            // Opens the contents sheet; paying happens from there.
            FilledTonalButton(
                onClick = onBuy,
                enabled = !soldOut,
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget).testTag("buy-${bundle.id}"),
            ) { if (soldOut) Text("已購買") else PriceText(bundle.priceTwd, paidBefore) }
        }
    }
}

/** A bundle's contents, one row each with what it does, then 確認付款 to go on to checkout. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BundleDetailSheet(vm: GameViewModel, bundle: Bundle) {
    val c = MaterialTheme.colorScheme
    val soldOut = !BundleShop.canBuy(bundle, vm.bundlesBought[bundle.id] ?: 0)
    ModalBottomSheet(
        onDismissRequest = { vm.detailBundle = null },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        LazyColumn(
            Modifier.fillMaxWidth().testTag("bundle-detail"),
            contentPadding = PaddingValues(start = Spacing.lg, end = Spacing.lg, bottom = Spacing.xl),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            item(key = "head") {
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    Box(
                        Modifier.size(96.dp).clip(RoundedCornerShape(24.dp)).background(c.primaryContainer),
                        contentAlignment = Alignment.Center,
                    ) { BadgeArt(ShopArt.bundle(bundle.id), size = 64.dp) }
                    Text(bundle.name, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text(bundle.blurb, style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant, textAlign = TextAlign.Center)
                    bundle.tag?.let { InfoChip(it) }
                    Spacer(Modifier.size(Spacing.xs))
                    Text("禮包內容", style = MaterialTheme.typography.titleMedium, modifier = Modifier.fillMaxWidth())
                }
            }
            items(bundleLines(bundle), key = { it.name }) { line ->
                Surface(color = c.surfaceContainerHigh, shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        Modifier.padding(Spacing.md).semantics(mergeDescendants = true) {},
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Spacing.md),
                    ) {
                        BadgeIcon(line.badge, contentDescription = null, size = 36.dp)
                        Column(Modifier.weight(1f)) {
                            Text(line.name, style = MaterialTheme.typography.titleSmall)
                            if (line.detail.isNotEmpty()) {
                                Text(line.detail, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
                            }
                        }
                        Text(line.amount, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                }
            }
            item(key = "pay") {
                Column(Modifier.fillMaxWidth().padding(top = Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    bundle.limit?.let {
                        HelpText(if (soldOut) "這個禮包限購 $it 次，你已經買過了" else "這個禮包限購 $it 次")
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("價格", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                        PriceText(bundle.priceTwd, vm.paidBefore, big = true)
                    }
                    Button(
                        onClick = {
                            vm.detailBundle = null
                            vm.requestPurchase(Purchase.Bundled(bundle))
                        },
                        enabled = !soldOut,
                        shapes = ButtonDefaults.shapes(),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("confirm-bundle"),
                    ) { Text(if (soldOut) "已購買" else "確認付款") }
                    OutlinedButton(
                        onClick = { vm.detailBundle = null },
                        modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget),
                    ) { Text("再看看") }
                }
            }
        }
    }
}

/** One thing inside a bundle: its icon, name and amount. */
data class BundleLine(val badge: Badge, val name: String, val amount: String, val detail: String = "")

/** Each thing in a bundle with the icon that matches it. */
fun bundleLines(bundle: Bundle): List<BundleLine> = buildList {
    if (bundle.coins > 0) add(BundleLine(Badge.COIN, "金幣", "×${formatAmount(bundle.coins)}", "買建築、道具，修復焦土"))
    if (bundle.diamonds > 0) add(BundleLine(Badge.DIAMOND, "鑽石", "×${bundle.diamonds}", "買鑽石限定建築，修復貴重建築下的焦土"))
    if (bundle.flags > 0) add(BundleLine(Badge.FLAG, "開拓旗", "×${bundle.flags}", ShopItem.FLAG.description))
    if (bundle.restTickets > 0) add(BundleLine(Badge.TICKET, "休息券", "×${bundle.restTickets}", ShopItem.REST_TICKET.description))
    bundle.items.forEach { (item, n) -> add(BundleLine(itemBadge(item), item.label, "×$n", item.description)) }
}

@Composable
private fun CoinPackCard(pack: CoinPack, paidBefore: Int, member: Boolean, onBuy: () -> Unit) {
    Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerLow, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
        Column(Modifier.padding(Spacing.md), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopEnd) {
                pack.tag?.let { InfoChip(it) } ?: Spacer(Modifier.size(24.dp))
            }
            val level = ShopArt.levelFor(CoinShop.PACKS.indexOf(pack), CoinShop.PACKS.size)
            BadgeArt(ShopArt.pile(Badge.COIN, level), size = 64.dp, modifier = Modifier.testTag("pack-art-${pack.id}"))
            Text(formatAmount(pack.total), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text(
                if (pack.bonus > 0) "${formatAmount(pack.coins)} + 加贈 ${formatAmount(pack.bonus)}" else "金幣",
                style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Button(onClick = onBuy, modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget).testTag("buy-${pack.id}")) {
                PriceText(pack.priceTwd, paidBefore, memberTopUp = member)
            }
        }
    }
}

@Composable
private fun PackCard(pack: DiamondPack, paidBefore: Int, member: Boolean, onBuy: () -> Unit) {
    Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerLow, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
        Column(Modifier.padding(Spacing.md), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopEnd) {
                pack.tag?.let { InfoChip(it) } ?: Spacer(Modifier.size(24.dp))
            }
            val level = ShopArt.levelFor(DiamondShop.PACKS.indexOf(pack), DiamondShop.PACKS.size)
            BadgeArt(ShopArt.pile(Badge.DIAMOND, level), size = 64.dp, modifier = Modifier.testTag("pack-art-${pack.id}"))
            Text(formatAmount(pack.total), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text(if (pack.bonus > 0) "${pack.diamonds} + 加贈 ${pack.bonus}" else "鑽石", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Button(onClick = onBuy, modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget).testTag("buy-${pack.id}")) {
                PriceText(pack.priceTwd, paidBefore, memberTopUp = member)
            }
        }
    }
}

// ---- Membership --------------------------------------------------------------------------

@Composable
private fun MembershipSection(vm: GameViewModel, p: PlayerState) {
    val active = p.subscribed(System.currentTimeMillis())
    LazyColumn(
        Modifier.fillMaxSize().testTag("shop-membership"),
        contentPadding = PaddingValues(Spacing.lg),
        verticalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        item(key = "hero") {
            Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = MaterialTheme.shapes.extraLarge) {
                Column(Modifier.fillMaxWidth().padding(Spacing.lg), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    BadgeIcon(Badge.CROWN, contentDescription = null, size = 56.dp)
                    Text("島主月卡", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer)
                    androidx.compose.runtime.CompositionLocalProvider(androidx.compose.material3.LocalContentColor provides MaterialTheme.colorScheme.onPrimaryContainer) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            PriceText(Subscription.PRICE_TWD, vm.paidBefore, big = true)
                            Text(" / 30 天", style = MaterialTheme.typography.titleMedium)
                        }
                        com.islandsurvival.app.domain.FirstPurchase.label(vm.paidBefore)?.let {
                            Text(it, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                    if (active) {
                        Text("會員有效至 ${formatDate(p.subscriptionUntilMs)}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onPrimaryContainer)
                    }
                    Button(
                        onClick = { vm.requestPurchase(Purchase.Membership) },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("buy-membership"),
                    ) { Text(if (active) "續訂一個月" else "立即開通") }
                    if (active) {
                        OutlinedButton(
                            onClick = vm::claimMemberDaily,
                            enabled = !vm.memberDailyClaimed,
                            modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget).testTag("member-daily"),
                        ) { Text(if (vm.memberDailyClaimed) "今日會員禮包已領取" else "領取今日會員禮包") }
                    }
                }
            }
        }
        item(key = "pass-premium") {
            val pass = vm.pass
            AppCard(Modifier.testTag("shop-pass")) {
                SectionTitle("豪華通行證") { BadgeIcon(Badge.TICKET, contentDescription = null, size = IconSize.md) }
                HelpText("本月通行證的豪華獎勵，月卡已包含")
                if (pass?.premium == true) {
                    Text("本月已開通", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    OutlinedButton(
                        onClick = vm::buyPassPremium,
                        modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget).testTag("shop-buy-pass"),
                    ) {
                        Text("單買本月豪華通行證")
                        Spacer(Modifier.width(Spacing.sm))
                        PriceText(com.islandsurvival.app.domain.MonthlyPass.PREMIUM_PRICE_TWD, vm.paidBefore)
                    }
                }
            }
        }
        item(key = "perks-title") { SectionTitle("${Subscription.PERKS.size} 項會員福利") }
        items(Subscription.PERKS, key = { it }) { perk ->
            Surface(color = MaterialTheme.colorScheme.surfaceContainer, shape = MaterialTheme.shapes.medium) {
                Row(Modifier.fillMaxWidth().padding(Spacing.md), verticalAlignment = Alignment.CenterVertically) {
                    GlyphIcon(Glyph.CHECK, contentDescription = null, size = IconSize.md, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(Spacing.md))
                    Text(perk, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}

/** A price after the first-purchase discount, with the full price struck through when discounted. */
@Composable
fun PriceText(base: Int, paidBefore: Int, big: Boolean = false, memberTopUp: Boolean = false) {
    val price = com.islandsurvival.app.domain.FirstPurchase.price(base, paidBefore, memberTopUp)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        if (price != base) {
            Text(
                "NT\$$base",
                style = if (big) MaterialTheme.typography.titleSmall else MaterialTheme.typography.labelSmall,
                textDecoration = androidx.compose.ui.text.style.TextDecoration.LineThrough,
                color = androidx.compose.material3.LocalContentColor.current.copy(alpha = 0.7f),
            )
        }
        Text(
            "NT\$$price",
            style = if (big) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.labelLarge,
            fontWeight = if (big) FontWeight.Bold else null,
        )
    }
}

/** A building that pictures each filter on its chip. */
private fun filterIcon(f: BuildingFilter): BuildingType? = when (f) {
    BuildingFilter.All -> null
    BuildingFilter.Winter -> BuildingType.entries.firstOrNull { it.season == com.islandsurvival.app.domain.Season.WINTER && it.purchasable }
    BuildingFilter.Big -> BuildingType.FERRIS_WHEEL
    BuildingFilter.Diamond -> BuildingType.entries.firstOrNull { it.premium && it.purchasable }
    BuildingFilter.Member -> BuildingType.entries.firstOrNull { it.subscriberOnly && it.purchasable }
    is BuildingFilter.Category -> BuildingType.entries.firstOrNull {
        it.purchasable && com.islandsurvival.app.domain.BuildingCategory.of(it) == f.category
    }
}

/** Every category as a grid of pictures with how many buildings each has. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CategoryPicker(vm: GameViewModel, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, modifier = Modifier.testTag("category-picker")) {
        Column(Modifier.padding(horizontal = Spacing.lg).padding(bottom = Spacing.xl), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            Text("建築分類", style = MaterialTheme.typography.titleLarge)
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 96.dp),
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                verticalArrangement = Arrangement.spacedBy(Spacing.sm),
                modifier = Modifier.heightIn(max = 480.dp),
            ) {
                items(vm.buildingFilters, key = { it.label }) { f ->
                    val count = BuildingType.entries.count { it != BuildingType.HUT && f.matches(it) }
                    val selected = vm.buildingFilter == f
                    Surface(
                        shape = MaterialTheme.shapes.large,
                        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { vm.buildingFilter = f; onDismiss() }
                            .testTag("pick-${f.label}"),
                    ) {
                        Column(Modifier.padding(Spacing.sm), horizontalAlignment = Alignment.CenterHorizontally) {
                            val icon = filterIcon(f)
                            if (icon != null) SpriteIcon(icon, Modifier.size(40.dp)) else BadgeIcon(Badge.STAR, contentDescription = null, size = 40.dp)
                            Text(f.label, style = MaterialTheme.typography.labelLarge, maxLines = 1)
                            Text("$count 款", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}
