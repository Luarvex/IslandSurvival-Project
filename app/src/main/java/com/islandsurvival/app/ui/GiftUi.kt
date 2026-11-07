package com.islandsurvival.app.ui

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
    // Free gifts start at Lv5 (and an account 3 days old, which only the server knows).
    val levelOk = com.islandsurvival.app.domain.Progression.levelFor(player?.xp ?: 0) >= GiftRules.FREE_MIN_LEVEL
    Column(Modifier.fillMaxSize().testTag("gift")) {
        ScreenHeader(
            "送禮給 ${f.name}",
            listOfNotNull(f.username?.let { "@$it" }, "Lv ${f.level}").joinToString("・"),
            onBack = vm::closeGift,
        )
        LazyColumn(
            Modifier.weight(1f).testTag("gift-list"),
            contentPadding = PaddingValues(start = Spacing.lg, end = Spacing.lg, bottom = Spacing.xl),
            verticalArrangement = Arrangement.spacedBy(Spacing.lg),
        ) {
            item(key = "free-title") {
                SectionTitle("免費禮物") {
                    StatusPill(
                        when (freeLeft) {
                            null -> "查詢中…"
                            true -> "今天還能送 ${GiftRules.FREE_PER_DAY} 次"
                            false -> "今天送過了"
                        },
                        on = freeLeft == true,
                        tag = "gift-free-left",
                    )
                }
            }
            item(key = "free-kinds") {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    KindTile(GiftKind.COINS, ShopArt.pile(Badge.COIN, 2), "你有 ${vm.amount(haveCoins)}", kind == GiftKind.COINS, Modifier.weight(1f)) { kind = it }
                    KindTile(GiftKind.DIAMONDS, ShopArt.pile(Badge.DIAMOND, 1), "你有 ${vm.amount(haveDiamonds)}", kind == GiftKind.DIAMONDS, Modifier.weight(1f)) { kind = it }
                    KindTile(GiftKind.PACK, PACK_ART, "隨機 ${GiftRules.PACK_SIZE} 樣", kind == GiftKind.PACK, Modifier.weight(1f)) { kind = it }
                }
            }
            item(key = "free-options") {
                AppCard {
                    AnimatedContent(kind, transitionSpec = { fadeIn() togetherWith fadeOut() }, label = "gift-kind") { k ->
                        Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                            when (k) {
                                GiftKind.COINS -> AmountChips("送多少金幣", GiftRules.COIN_STEPS, coinPick, haveCoins, "gift-coins") { coins = it }
                                GiftKind.DIAMONDS -> AmountChips("送多少鑽石", GiftRules.DIAMOND_STEPS, diamondPick, haveDiamonds, "gift-diamonds") { diamonds = it }
                                else -> {
                                    Text("從背包隨機抽 ${GiftRules.PACK_SIZE} 樣道具", style = MaterialTheme.typography.titleSmall)
                                    HelpText("送出時才抽，抽到什麼就送什麼。背包裡的道具越多，越容易抽到。")
                                    val pool = GiftRules.ITEMS.filter { (bag[it] ?: 0) > 0 }
                                    if (pool.isNotEmpty()) {
                                        FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.xs), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                                            pool.take(12).forEach { BadgeIcon(itemBadge(it), contentDescription = it.label, size = 32.dp) }
                                        }
                                    }
                                    HelpText(
                                        if (vm.role.unlimited) "背包可抽：無限" else "背包可抽 $packable 樣",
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
                        enabled = freeLeft == true && enough && levelOk && !vm.friendsLoading,
                        shapes = ButtonDefaults.shapes(),
                        modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget).testTag("gift-send"),
                    ) {
                        Text(
                            when {
                                freeLeft == false -> "明天再送"
                                !levelOk -> "Lv${GiftRules.FREE_MIN_LEVEL} 才能送免費禮物"
                                !enough -> "${kind.label}不夠"
                                kind == GiftKind.PACK -> "抽 ${GiftRules.PACK_SIZE} 樣送出"
                                else -> "送出 ${formatAmount(amount)} ${kind.label}"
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
                                Text("已送給 ${f.name}", style = MaterialTheme.typography.titleMedium)
                                Text(lines.joinToString("、"), style = MaterialTheme.typography.bodyMedium)
                                HelpText("對方下次打開 App 就會收到")
                            }
                        }
                    }
                }
            }
            if (vm.payments) {
                item(key = "paid-title") {
                    SectionTitle("付費禮物") { StatusPill("不限次數", on = true, tag = "gift-paid-unlimited") }
                }
                item(key = "paid-membership") {
                    PaidGiftCard(
                        vm, GiftKind.MEMBERSHIP, listOf(ArtPart(Badge.CROWN, 0.1f, 0.1f, 0.8f)),
                        "30 天會員福利，含豪華通行證", Subscription.PRICE_TWD,
                    ) { vm.buyGift(f, GiftKind.MEMBERSHIP) }
                }
                item(key = "paid-pass") {
                    PaidGiftCard(
                        vm, GiftKind.PASS, listOf(ArtPart(Badge.TICKET, 0.1f, 0.1f, 0.8f)),
                        "${MonthlyPass.TIERS} 階豪華獎勵；對方這個月已經有，就給下個月", MonthlyPass.PREMIUM_PRICE_TWD,
                    ) { vm.buyGift(f, GiftKind.PASS) }
                }
            }
            item(key = "note") {
                HelpText(
                    "免費禮物每天 ${GiftRules.FREE_PER_DAY} 次（所有好友合計），註冊滿 ${GiftRules.FREE_MIN_DAYS} 天、Lv${GiftRules.FREE_MIN_LEVEL} 以上才能送" + if (vm.payments) "，付費禮物不限次數。" else "。",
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
    if (have < steps.first()) HelpText("不夠送最少的 ${steps.first()}", color = MaterialTheme.colorScheme.error)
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
            Text("買來送出")
            androidx.compose.foundation.layout.Spacer(Modifier.padding(horizontal = Spacing.xs))
            PriceText(base, vm.paidBefore)
        }
    }
}
