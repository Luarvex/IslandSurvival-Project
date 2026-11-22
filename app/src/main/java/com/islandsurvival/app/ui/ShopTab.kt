package com.islandsurvival.app.ui

import com.islandsurvival.app.domain.tr
import com.islandsurvival.app.domain.isAnimal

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
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.islandsurvival.app.domain.BuildingCategory
import com.islandsurvival.app.domain.BuildingType
import com.islandsurvival.app.domain.IslandRules
import com.islandsurvival.app.domain.DriftLoot
import com.islandsurvival.app.domain.ItemKind
import com.islandsurvival.app.domain.ItemRules
import com.islandsurvival.app.domain.MineRules
import com.islandsurvival.app.domain.PlayerState
import com.islandsurvival.app.domain.Progression
import com.islandsurvival.app.domain.ShopItem
import com.islandsurvival.app.domain.StreakRules
import androidx.compose.material3.Tab as M3Tab

/** The shop tab: buildings by category, and items. */
@Composable
fun ShopTab(vm: GameViewModel, modifier: Modifier = Modifier) {
    val player by vm.player.collectAsStateWithLifecycle()
    val p = player ?: return
    val level = Progression.levelFor(p.xp)
    Column(modifier.fillMaxSize()) {
        ShopHeader(vm, p, level)
        val sections = vm.shopSections
        if (vm.shopSection !in sections) vm.shopSection = ShopSection.BUILDINGS
        PrimaryTabRow(selectedTabIndex = sections.indexOf(vm.shopSection).coerceAtLeast(0), modifier = Modifier.testTag("shop-sections")) {
            sections.forEach { s ->
                M3Tab(
                    selected = vm.shopSection == s,
                    onClick = { vm.shopSection = s },
                    text = { Text(s.label, maxLines = 1) },
                    modifier = Modifier.heightIn(min = TouchTarget).coachMark("shop-tab-${s.name}").testTag("shop-tab-${s.name}"),
                )
            }
        }
        when (vm.shopSection) {
            ShopSection.BUILDINGS -> BuildingsSection(vm, p, level)
            ShopSection.ITEMS -> ItemsSection(vm, p, level)
        }
    }
    vm.detailBuilding?.let { BuildingDetailSheet(vm, it, p, level) }
}

@Composable
private fun ShopHeader(vm: GameViewModel, p: PlayerState, level: Int) {
    Column(Modifier.fillMaxWidth().padding(start = Spacing.lg, end = Spacing.lg, top = Spacing.lg, bottom = Spacing.sm)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(tr("商店", "Shop"), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Text("Lv $level", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.width(Spacing.sm))
            var giftCode by remember { mutableStateOf(false) }
            OutlinedButton(
                onClick = { giftCode = true },
                modifier = Modifier.heightIn(min = TouchTarget).testTag("open-gift-code"),
            ) {
                BadgeIcon(Badge.GIFT, contentDescription = null, size = IconSize.sm)
                Spacer(Modifier.width(Spacing.xs))
                Text(tr("禮包碼", "Gift code"))
            }
            if (giftCode) GiftCodeDialog(vm) { giftCode = false }
        }
        Spacer(Modifier.size(Spacing.sm))
        val saleUntil = p.buffs[com.islandsurvival.app.domain.BuffType.SHOP_SALE]?.untilMs ?: 0L
        if (p.saleNow()) {
            Surface(
                color = MaterialTheme.colorScheme.tertiaryContainer,
                shape = RoundedCornerShape(50),
                modifier = Modifier.padding(bottom = Spacing.sm).testTag("shop-sale"),
            ) {
                Text(
                    tr("商店半價中・到 ${formatDate(saleUntil)} ${formatTime(saleUntil)}", "Half-price sale・until ${formatDate(saleUntil)} ${formatTime(saleUntil)}"),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                    modifier = Modifier.padding(horizontal = Spacing.md, vertical = Spacing.xs),
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            StatPill(Badge.COIN, vm.amount(p.coins), tr("金幣", "Coins"))
            StatPill(Badge.DIAMOND, vm.amount(p.diamonds), tr("鑽石", "Diamonds"))
            StatPill(Badge.FLAG, vm.amount(p.flags), tr("開拓旗", "Flags"))
        }
    }
}

// ---- Buildings ---------------------------------------------------------------------------

private fun sortKey(t: BuildingType, level: Int): Int = when {
    t.collectible -> 100_000 + t.ordinal
    level >= t.unlockLevel -> t.unlockLevel * 100
    else -> 10_000 + t.unlockLevel * 100
}

/** The shop is half price right now (a 禮包碼's [com.islandsurvival.app.domain.BuffType.SHOP_SALE]). */
private fun PlayerState.saleNow(): Boolean = onSale(System.currentTimeMillis())

private fun costOf(t: BuildingType, p: PlayerState) = com.islandsurvival.app.domain.ShopSale.price(t.cost, p.saleNow())
private fun diamondsOf(t: BuildingType, p: PlayerState) = com.islandsurvival.app.domain.ShopSale.price(t.diamondCost, p.saleNow())

private fun canAfford(t: BuildingType, p: PlayerState) = p.coins >= costOf(t, p) && p.diamonds >= diamondsOf(t, p)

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
    // The tour's buy step: bring the palm into view for the arrow (0.80.9).
    val buyStep = vm.tutorialStep == TutorialStep.BUY
    LaunchedEffect(buyStep, list) {
        if (!buyStep) return@LaunchedEffect
        val i = list.indexOf(BuildingType.PALM)
        if (i >= 0) grid.scrollToItem(i)
    }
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
                GlyphIcon(Glyph.CHEVRON, contentDescription = tr("全部分類", "All categories"))
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = Spacing.lg),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            Text(tr("共 ${list.size} 款", "${list.size} items"), style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
            FilterChip(
                selected = vm.onlyAffordable,
                onClick = { vm.onlyAffordable = !vm.onlyAffordable },
                label = { Text(tr("買得起", "Affordable")) },
                modifier = Modifier.testTag("filter-affordable"),
            )
            FilterChip(
                selected = vm.onlyNotOwned,
                onClick = { vm.onlyNotOwned = !vm.onlyNotOwned },
                label = { Text(tr("尚未擁有", "Not owned yet")) },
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
                    HelpText(if (vm.onlyNotOwned && !vm.onlyAffordable) tr("這一類全部都有了", "You own everything in this category") else tr("沒有符合的建築", "No matching buildings"))
                }
            }
            items(list, key = { it.name }) { t ->
                val n = owned(t)
                val reveal = if (t.purchasable) com.islandsurvival.app.domain.ShopReveal.of(t.unlockLevel, level, owned = n > 0) else com.islandsurvival.app.domain.ShopReveal.OPEN
                Box(Modifier.coachMark("shop-${t.name}")) {
                    BuildingCard(t, level, p, owned = n, reveal = reveal) {
                        if (reveal == com.islandsurvival.app.domain.ShopReveal.HIDDEN) vm.message = tr("升到 Lv${t.unlockLevel} 就會揭曉", "Revealed at Lv${t.unlockLevel}")
                        else vm.detailBuilding = t
                    }
                }
            }
        }
    }
}

@Composable
private fun PriceTag(t: BuildingType, p: PlayerState, dim: Boolean = false) {
    val sale = p.saleNow()
    when {
        t.collectible -> Text(
            when {
                t in StreakRules.MILESTONE_TYPES -> tr("連續里程碑", "Streak milestone")
                t in com.islandsurvival.app.domain.BondRules.BUILDINGS -> tr("友誼等級", "Friendship level")
                else -> tr("每日寶箱", "Daily chest")
            },
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        t.premium -> PriceChip(diamondsOf(t, p), Currency.DIAMONDS, original = t.diamondCost.takeIf { sale }, dim = dim)
        else -> PriceChip(costOf(t, p), Currency.COINS, original = t.cost.takeIf { sale }, dim = dim)
    }
}

@Composable
private fun BuildingCard(
    t: BuildingType,
    level: Int,
    p: PlayerState,
    owned: Int,
    reveal: com.islandsurvival.app.domain.ShopReveal = com.islandsurvival.app.domain.ShopReveal.OPEN,
    onClick: () -> Unit,
) {
    val locked = t.purchasable && level < t.unlockLevel
    val hidden = reveal == com.islandsurvival.app.domain.ShopReveal.HIDDEN
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = MaterialTheme.shapes.large,
        color = colors.surfaceContainer,
        border = if (owned > 0) BorderStroke(1.5.dp, colors.primary.copy(alpha = 0.5f)) else null,
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (reveal == com.islandsurvival.app.domain.ShopReveal.NEXT) com.islandsurvival.app.domain.ShopReveal.NEXT_ALPHA else 1f)
            .clickable(onClick = onClick)
            .testTag("card-${t.name}")
            .semantics(mergeDescendants = true) {
                contentDescription = if (hidden) {
                    tr("尚未揭曉的建築，Lv${t.unlockLevel} 解鎖", "Not revealed yet, unlocks at Lv${t.unlockLevel}")
                } else {
                    tr("${t.label}，", "${t.label}, ") + when {
                        t.collectible -> tr("收藏品", "Collectible")
                        locked -> tr("Lv${t.unlockLevel} 解鎖", "Unlocks at Lv${t.unlockLevel}")
                        t.premium -> tr("${diamondsOf(t, p)} 鑽石", "${diamondsOf(t, p)} diamonds")
                        else -> tr("${costOf(t, p)} 金幣", "${costOf(t, p)} coins")
                    }
                }
            },
    ) {
        Column(Modifier.padding(Spacing.sm), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                Modifier.fillMaxWidth().aspectRatio(1.2f).clip(RoundedCornerShape(12.dp)).background(colors.surfaceContainerHighest),
                contentAlignment = Alignment.Center,
            ) {
                if (hidden) {
                    Text(tr("？", "?"), fontSize = 40.sp, fontWeight = FontWeight.Black, color = colors.onSurfaceVariant.copy(alpha = 0.6f))
                } else {
                    SpriteIcon(t, Modifier.size(60.dp).alpha(if (locked) 0.45f else 1f))
                }
                if (locked && !hidden) { // a "？" card says its level below instead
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
                if (!hidden) t.season?.let { season ->
                    Surface(
                        color = Color(0xFF1E88E5).copy(alpha = if (season.isOpen(java.time.LocalDate.now())) 0.9f else 0.45f),
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.align(Alignment.BottomEnd).padding(Spacing.xs),
                    ) {
                        Text(tr("${season.label}限定", "${season.label} only"), style = MaterialTheme.typography.labelSmall, color = Color.White, modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp))
                    }
                }
            }
            Spacer(Modifier.size(Spacing.xs))
            Text(
                if (hidden) com.islandsurvival.app.domain.ShopReveal.HIDDEN_NAME else t.label,
                style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
            )
            Spacer(Modifier.size(2.dp))
            if (hidden) {
                Text(tr("Lv${t.unlockLevel} 解鎖", "Unlocks at Lv${t.unlockLevel}"), style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
            } else {
                PriceTag(t, p, dim = locked || (!t.collectible && !canAfford(t, p)))
            }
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
    ModalBottomSheet(
        modifier = Modifier.buttonSounds(),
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
                if (t.purchasable) InfoChip(tr("Lv${t.unlockLevel} 解鎖", "Unlocks at Lv${t.unlockLevel}"))
                if (t.premium) InfoChip(tr("鑽石限定", "Diamonds only"))
                t.season?.let { InfoChip(tr("${it.label}限定", "${it.label} only")) }
            }
            // 0.84.0: what it adds to the island's 繁榮度 once placed.
            if (t != BuildingType.HUT) Text(
                tr("放到島上：繁榮度 +${com.islandsurvival.app.domain.Prosperity.points(t)}", "On the island: prosperity +${com.islandsurvival.app.domain.Prosperity.points(t)}"),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.testTag("detail-prosperity"),
            )
            Text(tr("背包 $inBag・島上 $onIsland", "Bag $inBag・island $onIsland"), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (t.collectible) {
                val how = StreakRules.firstDay(t)?.let {
                    tr("連續 $it 天完成每日任務取得。每 ${StreakRules.MILESTONE_ROUND_DAYS} 天一輪：第 3 天營火、第 7 天燈塔、第 14 天風車，之後繼續（17、21、28 天…）",
                        "Earned by finishing daily quests $it days in a row. Every ${StreakRules.MILESTONE_ROUND_DAYS} days is a round: a campfire on day 3, a lighthouse on day 7, a windmill on day 14, and again (17, 21, 28 days …)")
                }
                    ?: com.islandsurvival.app.domain.BondRules.levelOf(t)?.let { tr("和一位好友的友誼到 Lv$it 時，兩人各得一個", "You and a friend each get one when your friendship reaches Lv$it") }
                    ?: tr("達成每日目標後打開今日寶箱，有 ${DriftLoot.percent(t)}% 機率取得", "Open today’s chest after reaching your daily goal: ${DriftLoot.percent(t)}% chance")
                HelpText(how)
            } else {
                val season = t.season
                val reason = when {
                    season != null && !IslandRules.inSeason(t, java.time.LocalDate.now(), level) ->
                        tr("${season.label}限定：${season.window}才買得到（Lv${IslandRules.SEASON_FREE_LEVEL} 起全年開放）", "${season.label} only: sold ${season.window} (all year from Lv${IslandRules.SEASON_FREE_LEVEL})")
                    level < t.unlockLevel -> tr("升到 Lv${t.unlockLevel} 才能購買（目前 Lv$level）", "Reach Lv${t.unlockLevel} to buy (now Lv$level)")
                    !canAfford(t, p) -> if (t.premium) tr("鑽石不足（還差 ${diamondsOf(t, p) - p.diamonds}）", "Not enough diamonds (${diamondsOf(t, p) - p.diamonds} short)") else tr("金幣不足（還差 ${costOf(t, p) - p.coins}）", "Not enough coins (${costOf(t, p) - p.coins} short)")
                    else -> null
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(tr("價格", "Price"), style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.width(Spacing.sm))
                    PriceTag(t, p)
                }
                reason?.let { HelpText(it, color = MaterialTheme.colorScheme.error) }
                val maxQty = when {
                    reason != null -> 1
                    t.premium -> p.diamonds / diamondsOf(t, p).coerceAtLeast(1)
                    else -> p.coins / costOf(t, p).coerceAtLeast(1)
                }.coerceIn(1, ItemRules.MAX_PER_PURCHASE)
                var qty by remember(t) { mutableIntStateOf(1) }
                if (reason == null) {
                    QuantityStepper(qty, { qty = it }, 1..maxQty, tag = "building-qty")
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(tr("合計", "Total"), style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.width(Spacing.sm))
                        PriceChip(
                            if (t.premium) diamondsOf(t, p) * qty else costOf(t, p) * qty,
                            if (t.premium) Currency.DIAMONDS else Currency.COINS,
                        )
                    }
                }
                CoachSheetHint(vm, "buy-building")
                Button(
                    onClick = { vm.buyBuilding(t, qty) },
                    enabled = reason == null && !vm.buyingBuilding,
                    shapes = ButtonDefaults.shapes(),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).coachMark("buy-building").testTag("buy-building"),
                ) {
                    val where = if (t.isAnimal) tr("直接放到島上", "straight onto the island") else tr("放進背包", "into your bag")
                    Text(if (qty > 1) tr("購買 ×$qty（$where）", "Buy ×$qty ($where)") else tr("購買（$where）", "Buy ($where)"))
                }
            }
            if (inBag > 0) {
                OutlinedButton(
                    onClick = { if (t.isAnimal) vm.releaseAnimal(t) else vm.placeFromBag(t) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget).testTag("place-from-bag"),
                ) { Text(if (t.isAnimal) tr("放一隻回島上（背包 $inBag）", "Let one out on the island (bag $inBag)") else tr("去島上放置（背包 $inBag）", "Place on the island (bag $inBag)")) }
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
        modifier = modifier.semantics(mergeDescendants = true) { contentDescription = tr("Lv$level 解鎖", "Unlocks at Lv$level") },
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
private fun BuyItemDialog(item: ShopItem, p: PlayerState, onDismiss: () -> Unit, onBuy: (Int) -> Unit) {
    val price = ItemRules.price(item, p.saleNow())
    val maxQty = ItemRules.maxQuantity(item, p.coins, p.streak.restTickets, p.saleNow())
    var qty by remember(item) { mutableIntStateOf(1) }
    AlertDialog(
        modifier = Modifier.buttonSounds(),
        onDismissRequest = onDismiss,
        icon = { BadgeIcon(itemBadge(item), contentDescription = null, size = 48.dp) },
        title = { Text(tr("購買${item.label}", "Buy ${item.label}")) },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
                Text(item.description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (maxQty < 1) {
                    HelpText(
                        if (item.kind == ItemKind.REST && p.streak.restTickets >= StreakRules.MAX_TICKETS) tr("休息券已經存滿了", "You can’t hold more rest tickets") else tr("金幣不足", "Not enough coins"),
                        color = MaterialTheme.colorScheme.error,
                    )
                } else {
                    QuantityStepper(qty, { qty = it }, 1..maxQty, tag = "item-qty")
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(tr("合計", "Total"), style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.width(Spacing.sm))
                        PriceChip(price * qty, Currency.COINS)
                    }
                    HelpText(tr("最多可買 $maxQty 個", "Up to $maxQty"))
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onBuy(qty) },
                enabled = maxQty >= 1,
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier.heightIn(min = TouchTarget).testTag("confirm-buy"),
            ) { Text(if (qty > 1) tr("購買 ×$qty", "Buy ×$qty") else tr("購買", "Buy")) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = TouchTarget)) { Text(tr("取消", "Cancel")) }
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
    var buying by remember { mutableStateOf<ShopItem?>(null) }
    buying?.let { item ->
        BuyItemDialog(item, p, onDismiss = { buying = null }) { n ->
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
        items(ShopItem.entries, key = { it.name }) { item ->
            val locked = level < item.unlockLevel
            val reveal = com.islandsurvival.app.domain.ShopReveal.of(item.unlockLevel, level, owned = (items[item] ?: 0) > 0)
            val hidden = reveal == com.islandsurvival.app.domain.ShopReveal.HIDDEN
            val owned = when (item.kind) {
                ItemKind.FLAG -> tr("目前 ${vm.amount(p.flags)}", "You have ${vm.amount(p.flags)}") + if (vm.unlimited) "" else tr(" 面", "")
                ItemKind.REST -> tr("目前 ${vm.amount(p.streak.restTickets)}", "You have ${vm.amount(p.streak.restTickets)}") + if (vm.unlimited) "" else tr(" 張", "")
                else -> if (vm.unlimited) tr("背包：無限", "Bag: unlimited") else tr("背包 ×${"%,d".format(items[item] ?: 0)}", "Bag ×${"%,d".format(items[item] ?: 0)}")
            }
            val alpha = when {
                reveal == com.islandsurvival.app.domain.ShopReveal.NEXT -> com.islandsurvival.app.domain.ShopReveal.NEXT_ALPHA
                locked && !hidden -> 0.6f // owned but above the level (say, after a Game Over)
                else -> 1f
            }
            Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.testTag("item-${item.name}")) {
                Column(Modifier.padding(Spacing.md).alpha(alpha), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier.size(48.dp).clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surfaceContainerHighest),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (hidden) {
                                Text(tr("？", "?"), fontSize = 28.sp, fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f))
                            } else {
                                BadgeIcon(itemBadge(item), contentDescription = null, size = 32.dp)
                            }
                        }
                        Spacer(Modifier.width(Spacing.sm))
                        Column(Modifier.weight(1f)) {
                            Text(
                                if (hidden) com.islandsurvival.app.domain.ShopReveal.HIDDEN_NAME else item.label,
                                style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            )
                            if (!hidden) Text(owned, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    // Always two lines (the whole text is in the buy dialog), so every card in a row
                    // is the same height and the prices and buttons line up.
                    Text(
                        if (hidden) tr("升到 Lv${item.unlockLevel} 就會揭曉", "Revealed at Lv${item.unlockLevel}") else item.description,
                        style = MaterialTheme.typography.bodySmall, minLines = 2, maxLines = 2, overflow = TextOverflow.Ellipsis,
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (!hidden) {
                            PriceChip(
                                ItemRules.price(item, p.saleNow()), Currency.COINS,
                                original = item.coinCost.takeIf { p.saleNow() },
                                dim = locked || p.coins < ItemRules.price(item, p.saleNow()),
                            )
                        }
                        Spacer(Modifier.weight(1f))
                        if (locked) {
                            LockedPill(item.unlockLevel, Modifier.testTag("buy-${item.name}"))
                        } else {
                            FilledTonalButton(
                                onClick = { buying = item },
                                shapes = ButtonDefaults.shapes(),
                                contentPadding = PaddingValues(horizontal = Spacing.lg),
                                modifier = Modifier.heightIn(min = TouchTarget).testTag("buy-${item.name}"),
                            ) { Text(tr("購買", "Buy"), maxLines = 1, softWrap = false) }
                        }
                    }
                }
            }
        }
    }
}

/** A building that pictures each filter on its chip. */
private fun filterIcon(f: BuildingFilter): BuildingType? = when (f) {
    BuildingFilter.All -> null
    BuildingFilter.Winter -> BuildingType.entries.firstOrNull { it.season == com.islandsurvival.app.domain.Season.WINTER && it.purchasable }
    BuildingFilter.Big -> BuildingType.FERRIS_WHEEL
    BuildingFilter.Diamond -> BuildingType.entries.firstOrNull { it.premium && it.purchasable }
    is BuildingFilter.Category -> BuildingType.entries.firstOrNull {
        it.purchasable && com.islandsurvival.app.domain.BuildingCategory.of(it) == f.category
    }
}

/** Every category as a grid of pictures with how many buildings each has. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CategoryPicker(vm: GameViewModel, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, modifier = Modifier.testTag("category-picker").buttonSounds()) {
        Column(Modifier.padding(horizontal = Spacing.lg).padding(bottom = Spacing.xl), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            Text(tr("建築分類", "Building categories"), style = MaterialTheme.typography.titleLarge)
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
                            Text(tr("$count 款", "$count items"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}
