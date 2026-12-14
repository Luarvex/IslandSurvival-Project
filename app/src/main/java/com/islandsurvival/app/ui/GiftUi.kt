package com.islandsurvival.app.ui

import com.islandsurvival.app.domain.tr
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.islandsurvival.app.domain.GiftKind
import com.islandsurvival.app.domain.GiftRules
import com.islandsurvival.app.domain.MonthlyPass
import com.islandsurvival.app.domain.Subscription

/**
 * Choosing a gift for a friend, full screen: today's free gift (coins, diamonds or a random
 * pack from the bag; one a day in all), and, where buying is open, a membership or pass paid
 * for on the checkout page (any number).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GiftScreen(vm: GameViewModel) {
    val f = vm.giftTo ?: return
    val player by vm.player.collectAsStateWithLifecycle()
    val bag by vm.items.collectAsStateWithLifecycle()
    androidx.activity.compose.BackHandler { vm.closeGift() }
    var kind by rememberSaveable { mutableStateOf(GiftKind.COINS) }
    var coins by rememberSaveable { mutableIntStateOf(GiftRules.COIN_STEPS[1]) }
    var diamonds by rememberSaveable { mutableIntStateOf(GiftRules.DIAMOND_STEPS[0]) }
    val haveCoins = player?.coins ?: 0
    val haveDiamonds = player?.diamonds ?: 0
    // A pick that is more than you have falls back to the biggest you can send.
    val coinPick = coins.takeIf { it <= haveCoins } ?: GiftRules.COIN_STEPS.lastOrNull { it <= haveCoins } ?: coins
    val diamondPick = diamonds.takeIf { it <= haveDiamonds } ?: GiftRules.DIAMOND_STEPS.lastOrNull { it <= haveDiamonds } ?: diamonds
    val packable = GiftRules.packable(bag)
    val freeLeft = vm.freeGiftLeft
    Column(Modifier.fillMaxSize().testTag("gift")) {
        ScreenHeader(
            tr("送禮給 ${f.name}", "Gift to ${f.name}"),
            listOfNotNull(f.username?.let { "@$it" }, "Lv ${f.level}").joinToString(tr("・", " · ")),
            onBack = vm::closeGift,
        )
        LazyColumn(
            Modifier.weight(1f).testTag("gift-list"),
            contentPadding = PaddingValues(start = Spacing.lg, end = Spacing.lg, bottom = Spacing.xl),
            verticalArrangement = Arrangement.spacedBy(Spacing.lg),
        ) {
            item(key = "free-title") {
                SectionTitle(tr("免費禮物", "Free gift")) {
                    StatusPill(
                        when (freeLeft) {
                            null -> tr("查詢中…", "Checking…")
                            true -> tr("今天還能送 ${GiftRules.FREE_PER_DAY} 次", "${GiftRules.FREE_PER_DAY} left today")
                            false -> tr("今天送過了", "Sent today")
                        },
                        on = freeLeft == true,
                        tag = "gift-free-left",
                    )
                }
            }
            item(key = "free-kinds") {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    KindTile(GiftKind.COINS, ShopArt.pile(Badge.COIN, 2), tr("你有 ${vm.amount(haveCoins)}", "You have ${vm.amount(haveCoins)}"), kind == GiftKind.COINS, Modifier.weight(1f)) { kind = it }
                    KindTile(GiftKind.DIAMONDS, ShopArt.pile(Badge.DIAMOND, 1), tr("你有 ${vm.amount(haveDiamonds)}", "You have ${vm.amount(haveDiamonds)}"), kind == GiftKind.DIAMONDS, Modifier.weight(1f)) { kind = it }
                    KindTile(GiftKind.PACK, PACK_ART, tr("隨機 ${GiftRules.PACK_SIZE} 樣", "${GiftRules.PACK_SIZE} random items"), kind == GiftKind.PACK, Modifier.weight(1f)) { kind = it }
                }
            }
            item(key = "free-options") {
                AppCard {
                    AnimatedContent(kind, transitionSpec = { fadeIn() togetherWith fadeOut() }, label = "gift-kind") { k ->
                        Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                            when (k) {
                                GiftKind.COINS -> AmountChips(tr("送多少金幣", "How many coins"), GiftRules.COIN_STEPS, coinPick, haveCoins, "gift-coins") { coins = it }
                                GiftKind.DIAMONDS -> AmountChips(tr("送多少鑽石", "How many diamonds"), GiftRules.DIAMOND_STEPS, diamondPick, haveDiamonds, "gift-diamonds") { diamonds = it }
                                else -> {
                                    Text(tr("從背包隨機抽 ${GiftRules.PACK_SIZE} 樣道具", "${GiftRules.PACK_SIZE} random items from your bag"), style = MaterialTheme.typography.titleSmall)
                                    HelpText(tr("送出時才抽，抽到什麼就送什麼。背包裡的道具越多，越容易抽到。", "Drawn when sent: whatever comes up is what they get. The more items in your bag, the better the odds."))
                                    val pool = GiftRules.ITEMS.filter { (bag[it] ?: 0) > 0 }
                                    if (pool.isNotEmpty()) {
                                        FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.xs), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                                            pool.take(12).forEach { BadgeIcon(itemBadge(it), contentDescription = it.label, size = 32.dp) }
                                        }
                                    }
                                    HelpText(
                                        if (vm.unlimited) tr("背包可抽：無限", "Bag: unlimited") else tr("背包可抽 $packable 樣", "Bag: $packable to draw from"),
                                        color = if (packable < GiftRules.PACK_SIZE) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                    val amount = if (kind == GiftKind.COINS) coinPick else diamondPick
                    val enough = when (kind) {
                        GiftKind.COINS -> haveCoins >= coinPick
                        GiftKind.DIAMONDS -> haveDiamonds >= diamondPick
                        else -> packable >= GiftRules.PACK_SIZE
                    }
                    Button(
                        onClick = { vm.sendFreeGift(f, kind, amount) },
                        enabled = freeLeft == true && enough && !vm.friendsLoading,
                        shapes = ButtonDefaults.shapes(),
                        modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget).testTag("gift-send"),
                    ) {
                        Text(
                            when {
                                freeLeft == false -> tr("明天再送", "Send again tomorrow")
                                !enough -> tr("${kind.label}不夠", "Not enough ${kind.label}")
                                kind == GiftKind.PACK -> tr("抽 ${GiftRules.PACK_SIZE} 樣送出", "Draw ${GiftRules.PACK_SIZE} and send")
                                else -> tr("送出 ${formatAmount(amount)} ${kind.label}", "Send ${formatAmount(amount)} ${kind.label}")
                            },
                        )
                    }
                }
            }
            item(key = "sent") {
                AnimatedVisibility(vm.giftSent != null, enter = fadeIn() + expandVertically(), exit = fadeOut()) {
                    val lines = vm.giftSent.orEmpty()
                    AppCard(Modifier.testTag("gift-sent"), color = MaterialTheme.colorScheme.secondaryContainer) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
                            BadgeIcon(Badge.GIFT, contentDescription = null, size = 40.dp)
                            Column(Modifier.weight(1f)) {
                                Text(tr("已送給 ${f.name}", "Sent to ${f.name}"), style = MaterialTheme.typography.titleMedium)
                                Text(lines.joinToString(tr("、", ", ")), style = MaterialTheme.typography.bodyMedium)
                                HelpText(tr("對方下次打開 App 就會收到", "They’ll get it next time they open the app"))
                            }
                        }
                    }
                }
            }
            // 1.0.0: raids from the bag (up to 5 a day).
            item(key = "raids") { RaidGiftCard(vm, f) }
            if (vm.payments) {
                item(key = "paid-title") {
                    SectionTitle(tr("付費禮物", "Paid gifts")) { StatusPill(tr("不限次數", "No limit"), on = true, tag = "gift-paid-unlimited") }
                }
                // 1.0.0: any diamond or coin top-up, bought for the friend.
                item(key = "paid-topups") { TopUpGiftCard(vm, f) }
                item(key = "paid-membership") {
                    PaidGiftCard(
                        vm, GiftKind.MEMBERSHIP, listOf(ArtPart(Badge.CROWN, 0.1f, 0.1f, 0.8f)),
                        tr("30 天會員福利，含豪華通行證", "30 days of member perks, deluxe pass included"), Subscription.PRICE_TWD,
                    ) { vm.buyGift(f, GiftKind.MEMBERSHIP) }
                }
                item(key = "paid-pass") {
                    PaidGiftCard(
                        vm, GiftKind.PASS, listOf(ArtPart(Badge.PASS, 0.1f, 0.1f, 0.8f)),
                        com.islandsurvival.app.domain.PassSeasons.monthly(java.time.YearMonth.now()).tiers.let { n -> tr("$n 階豪華獎勵；對方這個月已經有，就給下個月", "$n deluxe tiers; next month’s if they already have this one") }, MonthlyPass.PREMIUM_PRICE_TWD,
                    ) { vm.buyGift(f, GiftKind.PASS) }
                }
            }
            item(key = "note") {
                HelpText(
                    tr("免費禮物每天 ${GiftRules.FREE_PER_DAY} 次（所有好友合計）", "Free gifts: ${GiftRules.FREE_PER_DAY} a day across all friends") + if (vm.payments) tr("，付費禮物不限次數。", ". Paid gifts have no limit.") else tr("。", "."),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

/** The random pack's picture: a gift with a few things spilling out. */
private val PACK_ART = listOf(
    ArtPart(Badge.POTION, 0.0f, 0.04f, 0.42f), ArtPart(Badge.CAKE, 0.58f, 0.0f, 0.42f),
    ArtPart(Badge.GIFT, 0.14f, 0.24f, 0.72f),
)

@Composable
private fun StatusPill(text: String, on: Boolean, tag: String) {
    Surface(
        shape = MaterialTheme.shapes.small,
        color = if (on) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.surfaceContainerHighest,
        contentColor = if (on) MaterialTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.testTag(tag),
    ) {
        Text(text, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(horizontal = Spacing.sm, vertical = Spacing.xs))
    }
}

@Composable
private fun KindTile(kind: GiftKind, art: List<ArtPart>, detail: String, selected: Boolean, modifier: Modifier, onPick: (GiftKind) -> Unit) {
    Surface(
        selected = selected,
        onClick = { onPick(kind) },
        shape = MaterialTheme.shapes.large,
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
        contentColor = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
        border = if (selected) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.testTag("gift-kind-${kind.wire}"),
    ) {
        Column(
            Modifier.padding(vertical = Spacing.md, horizontal = Spacing.xs).fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            BadgeArt(art, 56.dp)
            Text(kind.label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1)
            Text(detail, style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AmountChips(title: String, steps: List<Int>, value: Int, have: Int, tag: String, onPick: (Int) -> Unit) {
    Text(title, style = MaterialTheme.typography.titleSmall)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        steps.forEach { n ->
            FilterChip(
                selected = value == n,
                onClick = { onPick(n) },
                enabled = have >= n,
                label = { Text(formatAmount(n)) },
                modifier = Modifier.testTag("$tag-$n"),
            )
        }
    }
    if (have < steps.first()) HelpText(tr("不夠送最少的 ${steps.first()}", "Not enough for the smallest, ${steps.first()}"), color = MaterialTheme.colorScheme.error)
}

@Composable
private fun PaidGiftCard(vm: GameViewModel, kind: GiftKind, art: List<ArtPart>, detail: String, base: Int, onBuy: () -> Unit) {
    AppCard(Modifier.testTag("gift-paid-${kind.wire}")) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
            BadgeArt(art, 56.dp)
            Column(Modifier.weight(1f)) {
                Text(kind.label, style = MaterialTheme.typography.titleMedium)
                HelpText(detail)
            }
        }
        Button(
            onClick = onBuy,
            shapes = ButtonDefaults.shapes(),
            modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget).testTag("gift-buy-${kind.wire}"),
        ) {
            Text(tr("買來送出", "Buy and send"))
            androidx.compose.foundation.layout.Spacer(Modifier.padding(horizontal = Spacing.xs))
            PriceText(base, vm.charge("gift_${kind.wire}", base))
        }
    }
}

/** 儲值禮物 (1.0.0): the diamond and coin top-ups, each bought for the friend at the shop's price. */
@Composable
private fun TopUpGiftCard(vm: GameViewModel, f: com.islandsurvival.app.domain.Friend) {
    AppCard(Modifier.testTag("gift-paid-topups")) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
            BadgeArt(listOf(ArtPart(Badge.DIAMOND, 0.05f, 0.25f, 0.55f), ArtPart(Badge.COIN, 0.4f, 0.1f, 0.55f)), 56.dp)
            Column(Modifier.weight(1f)) {
                Text(GiftKind.PAID_PACK.label, style = MaterialTheme.typography.titleMedium)
                HelpText(tr("幫 ${f.name} 儲值鑽石或金幣，加贈也一起送", "Top up diamonds or coins for ${f.name}, bonus included"))
            }
        }
        val packs = com.islandsurvival.app.domain.DiamondShop.PACKS.map { Triple(it.id, it.priceTwd, Badge.DIAMOND) } +
            com.islandsurvival.app.domain.CoinShop.PACKS.map { Triple(it.id, it.priceTwd, Badge.COIN) }
        packs.forEach { (id, list, badge) ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget),
            ) {
                BadgeIcon(badge, contentDescription = null, size = IconSize.sm)
                androidx.compose.foundation.layout.Spacer(Modifier.padding(horizontal = Spacing.xs))
                Text(com.islandsurvival.app.domain.TopUpGift.label(id).orEmpty(), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                androidx.compose.material3.FilledTonalButton(
                    onClick = { vm.buyGiftPack(f, id) },
                    modifier = Modifier.heightIn(min = TouchTarget).testTag("gift-buy-pack-$id"),
                ) { PriceText(list, vm.charge(id, list, topUp = true)) }
            }
        }
    }
}

/** 送副本: the bag's raids, one at a time. */
@Composable
private fun RaidGiftCard(vm: GameViewModel, f: com.islandsurvival.app.domain.Friend) {
    val stock by vm.raidStock.collectAsStateWithLifecycle()
    val bag = com.islandsurvival.app.domain.RaidItems.sorted(stock)
    AppCard(Modifier.testTag("gift-raids")) {
        SectionTitle(tr("送副本", "Give a raid"))
        if (bag.isEmpty()) {
            HelpText(tr("背包裡沒有副本。在商店「副本」買的會放進背包，就能送給好友。", "No raids in your bag. Raids bought in the shop go to your bag and can be given."))
        } else {
            HelpText(tr("從背包送一個給 ${f.name}（每天最多 ${com.islandsurvival.app.domain.RaidItems.GIFTS_PER_DAY} 個）", "Give one from your bag to ${f.name} (up to ${com.islandsurvival.app.domain.RaidItems.GIFTS_PER_DAY} a day)"))
            bag.forEach { (k, n) ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    SpriteIcon(k.reward.building, Modifier.size(36.dp))
                    Text("${k.label} ×$n", modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                    Button(
                        onClick = { vm.sendRaidGift(f, k) },
                        enabled = !vm.friendsLoading,
                        modifier = Modifier.heightIn(min = TouchTarget).testTag("gift-raid-${k.wire}"),
                    ) { Text(tr("送出", "Give")) }
                }
            }
        }
    }
}

/** 送給好友 from a raid's details: pick the friend. */
@Composable
fun RaidGiftPickDialog(vm: GameViewModel) {
    val k = vm.giftRaidPick ?: return
    val friends = vm.friends.filter { it.status == "accepted" }
    AlertDialog(
        onDismissRequest = { vm.giftRaidPick = null },
        title = { Text(tr("把「${k.label}」送給誰？", "Give “${k.label}” to?")) },
        text = {
            Column(Modifier.testTag("raid-gift-pick"), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                if (friends.isEmpty()) HelpText(tr("還沒有好友。到「好友」加好友後就能送。", "No friends yet. Add some under Friends."))
                friends.take(30).forEach { fr ->
                    androidx.compose.material3.TextButton(
                        onClick = { vm.sendRaidGift(fr, k) },
                        enabled = !vm.friendsLoading,
                        modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget).testTag("raid-gift-to-${fr.username ?: fr.userId}"),
                    ) { Text(fr.name, modifier = Modifier.fillMaxWidth()) }
                }
            }
        },
        confirmButton = {},
        dismissButton = { androidx.compose.material3.TextButton(onClick = { vm.giftRaidPick = null }) { Text(tr("取消", "Cancel")) } },
    )
}
