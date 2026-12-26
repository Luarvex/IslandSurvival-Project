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
import androidx.compose.ui.unit.sp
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
        if (sections.size > 1) PrimaryTabRow(selectedTabIndex = sections.indexOf(vm.shopSection).coerceAtLeast(0), modifier = Modifier.testTag("shop-sections")) {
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
            ShopSection.RAIDS -> RaidsSection(vm)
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
            Text(tr("商店", "Shop"), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            if (member) {
                Surface(color = MaterialTheme.colorScheme.tertiaryContainer, shape = RoundedCornerShape(50)) {
                    Row(Modifier.padding(horizontal = Spacing.md, vertical = Spacing.xs), verticalAlignment = Alignment.CenterVertically) {
                        BadgeIcon(Badge.CROWN, contentDescription = null, size = IconSize.sm)
                        Spacer(Modifier.width(Spacing.xs))
                        Text(tr("會員", "Member"), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onTertiaryContainer)
                    }
                }
                Spacer(Modifier.width(Spacing.sm))
            }
            Text("Lv $level", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.width(Spacing.sm))
            var giftCode by remember { mutableStateOf(false) }
            if (!com.islandsurvival.app.domain.Exp.on) OutlinedButton(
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
            StatPill(Badge.MONEY, vm.amount(p.coins), tr("金幣", "Coins"))
            if (!com.islandsurvival.app.domain.Exp.on) StatPill(Badge.DIAMOND, vm.amount(p.diamonds), tr("鑽石", "Diamonds"))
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
            // The research build: coins only, and no stalls (they would pay coins of their own).
            .filter { !com.islandsurvival.app.domain.Exp.on || (!it.premium && !it.subscriberOnly && BuildingCategory.of(it) != BuildingCategory.STALL) }
            // A later month's pass building stays hidden until its month (unless it's owned).
            .filter { owned(it) > 0 || com.islandsurvival.app.domain.Reveal.building(it) }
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
                if (!hidden && t.subscriberOnly) {
                    BadgeIcon(Badge.CROWN, contentDescription = null, size = 16.dp, modifier = Modifier.align(Alignment.TopStart).padding(Spacing.xs))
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
    val member = vm.subscribed()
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
                if (t.subscriberOnly) InfoChip(tr("會員限定", "Members only"))
                t.season?.let { InfoChip(tr("${it.label}限定", "${it.label} only")) }
            }
            // 0.84.0: what it adds to the island's 繁榮度 once placed.
            if (t != BuildingType.HUT && !com.islandsurvival.app.domain.Exp.on) Text(
                tr("放到島上可以提高繁榮度", "Raises prosperity once placed"),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.testTag("detail-prosperity"),
            )
            Text(tr("背包 $inBag・島上 $onIsland", "Bag $inBag・island $onIsland"), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (t.collectible) {
                val how = StreakRules.firstDay(t)?.let {
                    tr("連續 $it 天完成每日任務取得", "Earned by finishing daily quests $it days in a row")
                }
                    ?: com.islandsurvival.app.domain.PassThemes.theme(t)?.let { th -> limitedHow(t, th) }
                    ?: com.islandsurvival.app.domain.BondRules.levelOf(t)?.let { tr("和一位好友的友誼到 Lv$it 時，兩人各得一個", "You and a friend each get one when your friendship reaches Lv$it") }
                    ?: tr("達成每日目標後打開今日寶箱，有機會取得", "Sometimes found in today’s chest after reaching your daily goal")
                HelpText(how)
                if (com.islandsurvival.app.domain.PassThemes.price(t) != null) LimitedBuy(vm, t, p, member)
            } else {
                val season = t.season
                val reason = when {
                    season != null && !IslandRules.inSeason(t, java.time.LocalDate.now(), level) ->
                        tr("${season.label}限定：${season.window}才買得到（Lv${IslandRules.SEASON_FREE_LEVEL} 起全年開放）", "${season.label} only: sold ${season.window} (all year from Lv${IslandRules.SEASON_FREE_LEVEL})")
                    t.subscriberOnly && !member -> tr("會員限定：開通月卡才能購買", "Members only: get the Island Owner pass to buy it")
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

private fun limitedHow(t: BuildingType, th: com.islandsurvival.app.domain.PassTheme): String {
    val tier = com.islandsurvival.app.domain.PassThemes.TIERS[th.buildings.indexOf(t)]
    val price = com.islandsurvival.app.domain.PassThemes.price(t) ?: 0
    return tr("「${th.title}」豪華通行證第 $tier 階限定。過季後會員可以用 $price 鑽石購買",
        "Deluxe pass \"${th.title}\", tier $tier. Once its month is over, members can buy it for $price diamonds")
}

/** 過季限定: a pass building members can buy with diamonds once its month is over. */
@Composable
private fun LimitedRow(vm: GameViewModel, t: BuildingType, p: PlayerState, member: Boolean) {
    val inventory by vm.inventory.collectAsStateWithLifecycle()
    val buildings by vm.buildings.collectAsStateWithLifecycle()
    val owned = (inventory[t] ?: 0) + buildings.count { it.type == t }
    val price = com.islandsurvival.app.domain.PassThemes.price(t) ?: return
    var confirm by remember(t) { mutableStateOf(false) }
    Surface(color = MaterialTheme.colorScheme.surfaceContainer, shape = MaterialTheme.shapes.medium, modifier = Modifier.testTag("limited-${t.name}")) {
        Row(Modifier.fillMaxWidth().padding(Spacing.md), verticalAlignment = Alignment.CenterVertically) {
            SpriteIcon(t, Modifier.size(48.dp))
            Spacer(Modifier.width(Spacing.md))
            Column(Modifier.weight(1f)) {
                Text(t.label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(
                    listOfNotNull(com.islandsurvival.app.domain.PassThemes.theme(t)?.title, if (owned > 0) tr("已有 $owned", "Own $owned") else null).joinToString("・"),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Button(
                onClick = { if (member) confirm = true else vm.requestPurchase(Purchase.Membership) },
                enabled = !vm.buyingBuilding,
                modifier = Modifier.heightIn(min = TouchTarget).testTag("limited-buy-${t.name}")
                    .semantics(mergeDescendants = true) {
                        contentDescription = if (member) tr("用 $price 鑽石購買${t.label}", "Buy ${t.label} for $price diamonds") else tr("開通月卡才能購買${t.label}", "Join the membership to buy ${t.label}")
                    },
            ) {
                if (member) {
                    BadgeIcon(Badge.DIAMOND, contentDescription = null, size = IconSize.sm)
                    Spacer(Modifier.width(Spacing.xs))
                    Text("$price")
                } else Text(tr("開通月卡", "Join"))
            }
        }
    }
    if (confirm) LimitedConfirm(vm, t, p, price) { confirm = false }
}

@Composable
private fun LimitedConfirm(vm: GameViewModel, t: BuildingType, p: PlayerState, price: Int, close: () -> Unit) {
    AlertDialog(
        onDismissRequest = close,
        icon = { SpriteIcon(t, Modifier.size(64.dp)) },
        title = { Text(tr("購買 ${t.label}？", "Buy ${t.label}?")) },
        text = {
            Text(
                if (p.diamonds >= price) tr("花 $price 鑽石（目前 ${p.diamonds}），放進背包", "Spend $price diamonds (you have ${p.diamonds}); it goes into your bag")
                else tr("鑽石不足：需要 $price，目前 ${p.diamonds}", "Not enough diamonds: $price needed, you have ${p.diamonds}"),
            )
        },
        confirmButton = {
            Button(
                onClick = { close(); vm.buyLimited(t) },
                enabled = p.diamonds >= price,
                modifier = Modifier.heightIn(min = TouchTarget).testTag("limited-confirm"),
            ) { Text(tr("購買", "Buy")) }
        },
        dismissButton = { TextButton(onClick = close) { Text(tr("取消", "Cancel")) } },
    )
}

/** The buy part of the detail sheet for a pass building. */
@Composable
private fun LimitedBuy(vm: GameViewModel, t: BuildingType, p: PlayerState, member: Boolean) {
    val price = com.islandsurvival.app.domain.PassThemes.price(t) ?: return
    val today = com.islandsurvival.app.domain.PassThemes.today()
    var confirm by remember(t) { mutableStateOf(false) }
    if (!com.islandsurvival.app.domain.PassThemes.buyable(t, today)) {
        val next = com.islandsurvival.app.domain.PassThemes.nextShown(t, java.time.YearMonth.from(today))
        HelpText(
            if (next == java.time.YearMonth.from(today)) tr("這個月的通行證就有：升到那一階就能拿，過季後才開放購買", "It's in this month's pass: reach its tier, or buy it once the month is over")
            else tr("通行證還沒送過，送過之後才開放購買", "Not in a pass yet; it can be bought after its month"),
        )
        return
    }
    Button(
        onClick = { if (member) confirm = true else vm.requestPurchase(Purchase.Membership) },
        enabled = !vm.buyingBuilding,
        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("limited-detail-buy")
            .semantics(mergeDescendants = true) { if (member) contentDescription = tr("會員購買，$price 鑽石", "Members: buy for $price diamonds") },
    ) {
        if (member) {
            Text(tr("會員購買", "Members: buy"))
            Spacer(Modifier.width(Spacing.sm))
            BadgeIcon(Badge.DIAMOND, contentDescription = null, size = IconSize.sm)
            Spacer(Modifier.width(Spacing.xs))
            Text("$price")
        } else Text(tr("會員限定：開通月卡才能買", "Members only: join to buy"))
    }
    if (confirm) LimitedConfirm(vm, t, p, price) { confirm = false }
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
private fun BuyItemDialog(item: ShopItem, p: PlayerState, member: Boolean, onDismiss: () -> Unit, onBuy: (Int) -> Unit) {
    val price = ItemRules.price(item, member, p.saleNow())
    val maxQty = ItemRules.maxQuantity(item, p.coins, p.streak.restTickets, member, p.saleNow())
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
            if (member) HelpText(tr("會員享折扣", "Members get a discount"))
        }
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
                                ItemRules.price(item, member, p.saleNow()), Currency.COINS,
                                original = item.coinCost.takeIf { member || p.saleNow() },
                                dim = locked || p.coins < ItemRules.price(item, member, p.saleNow()),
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
                        (com.islandsurvival.app.domain.FirstPurchase.label(vm.paidBefore)?.let { tr("$it，全部付費商品適用。", "$it on every paid item. ") } ?: "") +
                            (if (member && vm.paidBefore >= 2) tr("島主月卡：鑽石、金幣儲值 8 折。", "Members: 20% off diamond and coin top-ups. ") else "") +
                            tr("每週一專注挖礦也能拿鑽石。", "Focus in the Monday mine to earn diamonds too."),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                    )
                }
            }
        }
        item(span = { GridItemSpan(maxLineSpan) }) { SectionTitle(tr("組合禮包", "Bundles"), Modifier.padding(top = Spacing.sm)) }
        // Laid out like the diamond and coin packs: a grid of cards, cheapest first.
        // The two cards of a row leave room for the longer contents list of the pair, so they
        // are the same height and their price buttons line up.
        val bundles = BundleShop.onSale(com.islandsurvival.app.domain.PassThemes.today())
        itemsIndexed(bundles, key = { _, b -> b.id }) { i, bundle ->
            val pair = bundles.subList(i - i % 2, minOf(i - i % 2 + 2, bundles.size))
            val contentRows = (pair.maxOf { bundleLines(it).size } + 1) / 2
            val soldOut = !BundleShop.canBuy(bundle, vm.bundlesBought[bundle.id] ?: 0)
            BundleCard(bundle, soldOut, vm.charge(bundle.productId, bundle.priceTwd), contentRows) { vm.detailBundle = bundle }
        }
        item(span = { GridItemSpan(maxLineSpan) }) { SectionTitle(tr("鑽石", "Diamonds"), Modifier.padding(top = Spacing.md)) }
        items(DiamondShop.PACKS, key = { it.id }) { pack -> PackCard(pack, vm.charge(pack.id, pack.priceTwd, topUp = true)) { vm.requestPurchase(Purchase.Pack(pack)) } }
        item(span = { GridItemSpan(maxLineSpan) }) {
            Column(Modifier.padding(top = Spacing.md)) {
                SectionTitle(tr("金幣", "Coins"))
            }
        }
        items(CoinShop.PACKS, key = { it.id }) { pack -> CoinPackCard(pack, vm.charge(pack.id, pack.priceTwd, topUp = true)) { vm.requestPurchase(Purchase.Coins(pack)) } }
    }
}

/**
 * A bundle card in the shop grid: tag, gift icon and name, what's inside, price button. The
 * blurb always takes two lines and the contents [contentRows] rows of two, so every card is the
 * same height and the price buttons of a row line up.
 */
@Composable
private fun BundleCard(bundle: Bundle, soldOut: Boolean, now: Int, contentRows: Int, modifier: Modifier = Modifier, onBuy: () -> Unit) {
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
                bundle.tag?.let { InfoChip(it.toString()) }
            }
            BadgeArt(ShopArt.bundle(bundle.id), size = 56.dp, modifier = Modifier.testTag("bundle-art-${bundle.id}"))
            Text(bundle.name.toString(), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1, textAlign = TextAlign.Center)
            Text(
                bundle.blurb.toString(),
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
            ) { if (soldOut) Text(tr("已購買", "Bought")) else PriceText(bundle.priceTwd, now, stacked = true) }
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
                    Text(bundle.name.toString(), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text(bundle.blurb.toString(), style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant, textAlign = TextAlign.Center)
                    bundle.tag?.let { InfoChip(it.toString()) }
                    Spacer(Modifier.size(Spacing.xs))
                    Text(tr("禮包內容", "What's inside"), style = MaterialTheme.typography.titleMedium, modifier = Modifier.fillMaxWidth())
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
                    bundle.season?.let { HelpText(tr("${it.label}：${it.window}才買得到", "${it.label}: on sale ${it.window}")) }
                    bundle.limit?.let {
                        HelpText(if (soldOut) tr("這個禮包限購 $it 次，你已經買過了", "Limit $it per island; you've already bought it") else tr("這個禮包限購 $it 次", "Limit $it per island"))
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(tr("價格", "Price"), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                        PriceText(bundle.priceTwd, vm.charge(bundle.productId, bundle.priceTwd), big = true)
                    }
                    Button(
                        onClick = {
                            vm.detailBundle = null
                            vm.requestPurchase(Purchase.Bundled(bundle))
                        },
                        enabled = !soldOut,
                        shapes = ButtonDefaults.shapes(),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("confirm-bundle"),
                    ) { Text(if (soldOut) tr("已購買", "Bought") else tr("確認付款", "Confirm payment")) }
                    OutlinedButton(
                        onClick = { vm.detailBundle = null },
                        modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget),
                    ) { Text(tr("再看看", "Not now")) }
                }
            }
        }
    }
}

/** One thing inside a bundle: its icon, name and amount. */
data class BundleLine(val badge: Badge, val name: String, val amount: String, val detail: String = "")

/** Each thing in a bundle with the icon that matches it. */
fun bundleLines(bundle: Bundle): List<BundleLine> = buildList {
    if (bundle.coins > 0) add(BundleLine(Badge.COIN, tr("金幣", "Coins"), "×${formatAmount(bundle.coins)}", tr("買建築、道具，修復焦土", "Buy buildings and items, repair burnt land")))
    if (bundle.diamonds > 0) add(BundleLine(Badge.DIAMOND, tr("鑽石", "Diamonds"), "×${bundle.diamonds}", tr("買鑽石限定建築，修復貴重建築下的焦土", "Buy diamond buildings, repair burnt land under valuable ones")))
    if (bundle.flags > 0) add(BundleLine(Badge.FLAG, tr("開拓旗", "Flags"), "×${bundle.flags}", ShopItem.FLAG.description))
    if (bundle.restTickets > 0) add(BundleLine(Badge.TICKET, tr("休息券", "Rest tickets"), "×${bundle.restTickets}", ShopItem.REST_TICKET.description))
    bundle.items.forEach { (item, n) -> add(BundleLine(itemBadge(item), item.label, "×$n", item.description)) }
}

@Composable
private fun CoinPackCard(pack: CoinPack, now: Int, onBuy: () -> Unit) {
    Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(Modifier.padding(Spacing.md), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopEnd) {
                pack.tag?.let { InfoChip(it.toString()) } ?: Spacer(Modifier.size(24.dp))
            }
            val level = ShopArt.levelFor(CoinShop.PACKS.indexOf(pack), CoinShop.PACKS.size)
            BadgeArt(ShopArt.pile(Badge.COIN, level), size = 64.dp, modifier = Modifier.testTag("pack-art-${pack.id}"))
            Text(formatAmount(pack.total), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text(
                if (pack.bonus > 0) tr("${formatAmount(pack.coins)} + 加贈 ${formatAmount(pack.bonus)}", "${formatAmount(pack.coins)} + ${formatAmount(pack.bonus)} bonus") else tr("金幣", "Coins"),
                style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Button(onClick = onBuy, modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget).testTag("buy-${pack.id}")) {
                PriceText(pack.priceTwd, now, stacked = true)
            }
        }
    }
}

@Composable
private fun PackCard(pack: DiamondPack, now: Int, onBuy: () -> Unit) {
    Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(Modifier.padding(Spacing.md), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopEnd) {
                pack.tag?.let { InfoChip(it.toString()) } ?: Spacer(Modifier.size(24.dp))
            }
            val level = ShopArt.levelFor(DiamondShop.PACKS.indexOf(pack), DiamondShop.PACKS.size)
            BadgeArt(ShopArt.pile(Badge.DIAMOND, level), size = 64.dp, modifier = Modifier.testTag("pack-art-${pack.id}"))
            Text(formatAmount(pack.total), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text(if (pack.bonus > 0) tr("${pack.diamonds} + 加贈 ${pack.bonus}", "${pack.diamonds} + ${pack.bonus} bonus") else tr("鑽石", "Diamonds"), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Button(onClick = onBuy, modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget).testTag("buy-${pack.id}")) {
                PriceText(pack.priceTwd, now, stacked = true)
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
                    Text(tr("島主月卡", "Island membership"), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer)
                    androidx.compose.runtime.CompositionLocalProvider(androidx.compose.material3.LocalContentColor provides MaterialTheme.colorScheme.onPrimaryContainer) {
                        val first = vm.membershipPrice()
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            PriceText(Subscription.PRICE_TWD, first, big = true)
                            Text(tr(" / 月", " / month"), style = MaterialTheme.typography.titleMedium)
                        }
                        // 1.0.0: an auto-renewing subscription; Play's rules ask for the terms up front.
                        Text(
                            if (first < Subscription.PRICE_TWD) tr("首月 NT$$first，之後每月 NT$${Subscription.PRICE_TWD} 自動續訂", "First month NT$$first, then NT$${Subscription.PRICE_TWD} a month")
                            else tr("每月 NT$${Subscription.PRICE_TWD} 自動續訂", "NT$${Subscription.PRICE_TWD} a month, renews automatically"),
                            style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier.testTag("membership-terms"),
                        )
                    }
                    if (active) {
                        Text(
                            if (vm.memberAutoRenew) tr("下次續訂：${formatDate(p.subscriptionUntilMs)}", "Renews on ${formatDate(p.subscriptionUntilMs)}")
                            else tr("會員有效至 ${formatDate(p.subscriptionUntilMs)}", "Member until ${formatDate(p.subscriptionUntilMs)}"),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.testTag("membership-until"),
                        )
                    }
                    val context = androidx.compose.ui.platform.LocalContext.current
                    vm.memberTrial?.let { trial ->
                        Button(
                            onClick = vm::claimMemberTrial,
                            enabled = !vm.trialClaiming,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("member-trial"),
                        ) { Text(tr("免費試用 ${trial.days} 天", "Try it free for ${trial.days} days")) }
                        Text(
                            tr("不用付款、不會自動續訂；每個帳號一次。試用不含開通禮包。", "No payment and no renewal; once per account. The welcome gift isn't included."),
                            style = MaterialTheme.typography.labelMedium,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        )
                    }
                    if (active && vm.memberAutoRenew) {
                        OutlinedButton(
                            onClick = { vm.manageSubscription(context) },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("manage-membership"),
                        ) { Text(tr("管理訂閱（Google Play）", "Manage subscription (Google Play)")) }
                    } else {
                        Button(
                            onClick = { vm.requestPurchase(Purchase.Membership) },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("buy-membership"),
                        ) { Text(if (active) tr("開始訂閱（到期後自動續訂）", "Subscribe (renews when this ends)") else tr("立即訂閱", "Subscribe now")) }
                    }
                    Text(
                        tr("隨時可以在 Google Play 取消，取消後會員維持到這期結束，不會再扣款。", "Cancel any time in Google Play; you stay a member until the paid month ends and aren't charged again."),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    )
                    if (active) {
                        OutlinedButton(
                            onClick = vm::claimMemberDaily,
                            enabled = !vm.memberDailyClaimed,
                            modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget).testTag("member-daily"),
                        ) { Text(if (vm.memberDailyClaimed) tr("今日會員禮包已領取", "Today's member gift claimed") else tr("領取今日會員禮包", "Claim today's member gift")) }
                    }
                }
            }
        }
        item(key = "pass-premium") {
            val pass = vm.passes.firstOrNull()
            AppCard(Modifier.testTag("shop-pass")) {
                SectionTitle(tr("豪華通行證", "Deluxe pass")) { BadgeIcon(Badge.PASS, contentDescription = null, size = IconSize.md) }
                HelpText(tr("本月通行證的豪華獎勵，月卡已包含", "This month's deluxe pass rewards; included with membership"))
                if (pass?.premium == true) {
                    Text(tr("本月已開通", "Unlocked this month"), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    OutlinedButton(
                        onClick = vm::buyMonthlyPass,
                        modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget).testTag("shop-buy-pass"),
                    ) {
                        Text(tr("單買本月豪華通行證", "Buy this month's deluxe pass"))
                        Spacer(Modifier.width(Spacing.sm))
                        PriceText(com.islandsurvival.app.domain.MonthlyPass.PREMIUM_PRICE_TWD, vm.charge(com.islandsurvival.app.domain.MonthlyPass.PREMIUM_PRODUCT, com.islandsurvival.app.domain.MonthlyPass.PREMIUM_PRICE_TWD))
                    }
                }
            }
        }
        item(key = "limited-title") {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                SectionTitle(tr("過季限定建築", "Past pass buildings")) { BadgeIcon(Badge.CROWN, contentDescription = null, size = IconSize.md) }
                HelpText(tr("錯過的通行證限定建築，過季後會員可以用鑽石購買。當月通行證送的那 3 棟要等下個月", "Missed a pass building? Once its month is over, members can buy it with diamonds. This month's 3 open next month"))
            }
        }
        val today = com.islandsurvival.app.domain.PassThemes.today()
        val limited = com.islandsurvival.app.domain.PassThemes.ALL.filter { com.islandsurvival.app.domain.PassThemes.buyable(it, today) }
        if (limited.isEmpty()) item(key = "limited-none") {
            HelpText(tr("還沒有過季的建築：每個月通行證結束後就會出現在這裡", "Nothing yet: each month's buildings show up here once its pass is over"))
        }
        items(limited, key = { "limited-${it.name}" }) { t -> LimitedRow(vm, t, p, active) }
        // 1.0.0: past months' 豪華通行證 raids, for members, with diamonds.
        val pastRaids = com.islandsurvival.app.domain.RaidItems.PASS_KINDS.filter { com.islandsurvival.app.domain.RaidItems.buyable(it, today) }
        item(key = "past-raids-title") {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                SectionTitle(tr("過季通行證副本", "Past pass raids"))
                HelpText(tr("每月豪華通行證第 ${com.islandsurvival.app.domain.RaidItems.PASS_TIER} 階送的副本，那個月過了以後會員可以用鑽石買，買了放進背包", "Each month's deluxe pass gives a raid at tier ${com.islandsurvival.app.domain.RaidItems.PASS_TIER}; after that month, members buy it with diamonds into the bag"))
            }
        }
        if (pastRaids.isEmpty()) item(key = "past-raids-none") {
            HelpText(tr("還沒有過季的副本：每個月通行證結束後就會出現在這裡", "Nothing yet: each month's raid shows up here once its pass is over"))
        }
        items(pastRaids, key = { "past-raid-${it.wire}" }) { k ->
            ShopRow(
                icon = { SpriteIcon(k.reward.building, Modifier.size(40.dp)) },
                title = k.label,
                lines = listOf(tr("過季通行證副本・${k.price} 鑽石", "Past pass raid · ${k.price} diamonds")),
                action = if (active) tr("${k.price} 鑽石", "${k.price} diamonds") else tr("會員限定", "Members"),
                enabled = active && !vm.buyingBuilding,
                tag = "past-raid-${k.wire}",
            ) { vm.buyRaid(k) }
        }
        item(key = "perks-title") { SectionTitle(tr("${Subscription.PERKS.size} 項會員福利", "${Subscription.PERKS.size} member perks")) }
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

/**
 * A price, with the list price struck through when it's on sale. Each price stays on one line:
 * side by side when they fit, otherwise the list price sits small above the sale price.
 * [stacked]: always above (the shop's two-column packs, so every button in the grid matches).
 */
@Composable
fun PriceText(list: Int, now: Int, big: Boolean = false, stacked: Boolean = false) {
    val gap = with(androidx.compose.ui.platform.LocalDensity.current) { Spacing.xs.roundToPx() }
    androidx.compose.ui.layout.Layout(
        modifier = Modifier.testTag("price"),
        content = {
            if (now < list) {
                Text(
                    "NT\$$list",
                    style = if (big) MaterialTheme.typography.titleSmall else MaterialTheme.typography.labelSmall,
                    textDecoration = androidx.compose.ui.text.style.TextDecoration.LineThrough,
                    color = androidx.compose.material3.LocalContentColor.current.copy(alpha = 0.7f),
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.testTag("price-list"),
                )
            }
            Text(
                "NT\$$now",
                style = if (big) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.labelLarge,
                fontWeight = if (big) FontWeight.Bold else null,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.testTag("price-now"),
            )
        },
    ) { measurables, constraints ->
        val loose = constraints.copy(minWidth = 0, minHeight = 0, maxWidth = androidx.compose.ui.unit.Constraints.Infinity)
        val ps = measurables.map { it.measure(loose) }
        if (ps.size == 1) {
            val p = ps[0]
            val w = p.width.coerceIn(constraints.minWidth, constraints.maxWidth)
            layout(w, p.height) { p.place((w - p.width) / 2, 0) }
        } else {
            val (old, cur) = ps
            val rowW = old.width + gap + cur.width
            if (!stacked && rowW <= constraints.maxWidth) {
                val w = rowW.coerceAtLeast(constraints.minWidth)
                val h = maxOf(old.height, cur.height)
                val x0 = (w - rowW) / 2
                layout(w, h) {
                    old.place(x0, (h - old.height) / 2)
                    cur.place(x0 + old.width + gap, (h - cur.height) / 2)
                }
            } else {
                val w = maxOf(old.width, cur.width).coerceIn(constraints.minWidth, constraints.maxWidth)
                layout(w, old.height + cur.height) {
                    old.place((w - old.width) / 2, 0)
                    cur.place((w - cur.width) / 2, old.height)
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
    BuildingFilter.Member -> BuildingType.entries.firstOrNull { it.subscriberOnly && it.purchasable }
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
                    val count = BuildingType.entries.count { it != BuildingType.HUT && f.matches(it) && com.islandsurvival.app.domain.Reveal.building(it) }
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
