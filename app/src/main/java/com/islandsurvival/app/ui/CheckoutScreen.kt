package com.islandsurvival.app.ui

import com.islandsurvival.app.domain.tr
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.islandsurvival.app.domain.Subscription
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private data class PayMethod(val label: String, val detail: String, val glyph: Glyph)

private val PAY_METHODS get() = listOf(
    PayMethod(tr("信用卡／簽帳金融卡", "Credit / debit card"), tr("測試卡 •••• 4242", "Test card •••• 4242"), Glyph.CARD),
    PayMethod("Google Pay", tr("模擬錢包", "Simulated wallet"), Glyph.WALLET),
    PayMethod("LINE Pay", tr("模擬錢包", "Simulated wallet"), Glyph.WALLET),
    PayMethod(tr("街口支付", "JKOPAY"), tr("模擬錢包", "Simulated wallet"), Glyph.PHONE),
)

private val PLAY_METHOD get() = PayMethod("Google Play", tr("Google Play 帳戶", "Google Play account"), Glyph.WALLET)

/** What the processing step shows, one line at a time. */
private val PROCESS_STEPS get() = listOf(tr("連線到付款服務", "Connecting to the payment service"), tr("驗證付款方式", "Checking the payment method"), tr("確認訂單", "Confirming the order"))

private data class Product(val name: String, val details: List<String>, val price: Int, val badge: Badge, val kind: String)

/**
 * Simulated checkout: product, payment method, summary → processing → receipt.
 * Nothing is charged; confirming grants the product (see [GameViewModel.confirmPurchase]).
 */
@Composable
fun CheckoutScreen(vm: GameViewModel) {
    val purchase = vm.pendingPurchase
    if (purchase == null) {
        LaunchedEffect(Unit) { vm.finishCheckout() }
        return
    }
    var method by rememberSaveable { mutableIntStateOf(0) }
    var processing by remember { mutableStateOf(false) }
    var step by remember { mutableIntStateOf(0) }
    val result = vm.checkoutResult
    val play = vm.playBilling
    LaunchedEffect(processing) {
        if (processing) {
            if (!play) {
                // Simulated: a short, visible sequence so it reads like a payment.
                for (i in PROCESS_STEPS.indices) {
                    step = i
                    delay(400)
                }
                step = PROCESS_STEPS.size
            }
            // Google Play shows its own payment sheet; cancelled or failed goes back to the form.
            if (!vm.confirmPurchaseNow()) processing = false
        }
    }
    val product = when (purchase) {
        is Purchase.Pack -> Product(
            tr("${purchase.pack.total} 鑽石", "${purchase.pack.total} diamonds"),
            listOfNotNull(tr("鑽石 ×${purchase.pack.diamonds}", "Diamonds ×${purchase.pack.diamonds}"), purchase.pack.bonus.takeIf { it > 0 }?.let { tr("加贈 ×$it", "Bonus ×$it") }),
            vm.priceNow(purchase),
            Badge.DIAMOND,
            tr("鑽石方案", "Diamond pack"),
        )
        is Purchase.Coins -> Product(
            tr("${formatAmount(purchase.pack.total)} 金幣", "${formatAmount(purchase.pack.total)} coins"),
            listOfNotNull(tr("金幣 ×${formatAmount(purchase.pack.coins)}", "Coins ×${formatAmount(purchase.pack.coins)}"), purchase.pack.bonus.takeIf { it > 0 }?.let { tr("加贈 ×${formatAmount(it)}", "Bonus ×${formatAmount(it)}") }),
            vm.priceNow(purchase),
            Badge.COIN,
            tr("金幣方案", "Coin pack"),
        )
        is Purchase.Bundled -> Product(
            purchase.bundle.name.toString(),
            purchase.bundle.contents.let { all -> if (all.size > 2) all.take(2) + tr("等 ${all.size} 項", "${all.size} items in all") else all },
            vm.priceNow(purchase),
            Badge.GIFT,
            tr("組合禮包", "Bundle"),
        )
        Purchase.Membership -> Product(
            tr("島主月卡", "Island membership"),
            listOf(
                if (vm.priceNow(purchase) < Subscription.PRICE_TWD) tr("首月優惠，之後每月 NT$${Subscription.PRICE_TWD} 自動續訂", "First-month offer, then NT$${Subscription.PRICE_TWD} a month")
                else tr("每月 NT$${Subscription.PRICE_TWD} 自動續訂", "NT$${Subscription.PRICE_TWD} a month, renews automatically"),
                tr("隨時可在 Google Play 取消", "Cancel any time in Google Play"),
                tr("${Subscription.PERKS.size} 項會員福利，含豪華通行證", "${Subscription.PERKS.size} member perks, deluxe pass included"),
            ),
            vm.priceNow(purchase),
            Badge.CROWN,
            tr("訂閱", "Membership"),
        )
        is Purchase.Gift -> Product(
            tr("送給 ${purchase.friend.name}：${purchase.kind.label}", "For ${purchase.friend.name}: ${purchase.kind.label}"),
            if (purchase.kind == com.islandsurvival.app.domain.GiftKind.MEMBERSHIP) listOf(tr("30 天會員福利", "30 days of member perks"), tr("含豪華通行證", "Deluxe pass included"))
            else com.islandsurvival.app.domain.PassSeasons.monthly(java.time.YearMonth.now()).tiers.let { n -> listOf(tr("$n 階豪華獎勵", "$n deluxe tiers")) },
            vm.priceNow(purchase),
            Badge.GIFT,
            tr("好友禮物", "Gift"),
        )
        is Purchase.GiftPack -> Product(
            tr("送給 ${purchase.friend.name}：${com.islandsurvival.app.domain.TopUpGift.label(purchase.packId)}", "For ${purchase.friend.name}: ${com.islandsurvival.app.domain.TopUpGift.label(purchase.packId)}"),
            listOf(tr("儲值禮物，含加贈", "Top-up gift, bonus included")),
            vm.priceNow(purchase),
            if (com.islandsurvival.app.domain.TopUpGift.diamonds(purchase.packId) != null) Badge.DIAMOND else Badge.COIN,
            tr("好友禮物", "Gift"),
        )
        Purchase.PassPremium -> Product(
            tr("豪華通行證", "Deluxe pass"),
            com.islandsurvival.app.domain.PassSeasons.monthly(java.time.YearMonth.now()).tiers.let { n ->
                listOf(tr("本月 $n 階豪華獎勵", "This month's $n deluxe tiers"), tr("已達到的階級馬上可領", "Tiers already reached can be claimed now"))
            },
            vm.priceNow(purchase),
            Badge.PASS,
            tr("通行證", "Pass"),
        )
        Purchase.RaidTicket -> Product(
            tr("副本券", "Raid ticket"),
            listOf(
                vm.raidIntent?.let { k -> tr("提供限定副本「${k.label}」給團隊，由你決定什麼時候開始", "Provides the limited raid “${k.label}” for your team; you start it") }
                    ?: tr("提供一場限定副本給團隊，由你決定什麼時候開始", "Provides a limited raid for your team; you start it"),
                vm.raidIntent?.let { k -> tr("打倒牠：全隊幫忙的人都拿到${k.reward.building.label}", "Beat it: everyone who helped gets the ${k.reward.building.label}") }
                    ?: tr("打倒牠：全隊幫忙的人都拿到專屬建築", "Beat it: everyone who helped gets its building"),
                tr("開始前取消會退回副本券", "Cancel before it starts and the ticket comes back"),
            ),
            vm.priceNow(purchase),
            Badge.TICKET,
            tr("副本", "Raid"),
        )
        Purchase.TeamCard -> Product(
            tr("群島月卡（${com.islandsurvival.app.domain.Teams.CARD_DAYS} 天）", "Archipelago card (${com.islandsurvival.app.domain.Teams.CARD_DAYS} days)"),
            listOf(tr("給「${vm.team?.name ?: "團隊"}」整個團隊", "For the whole team “${vm.team?.name ?: "team"}”")) + com.islandsurvival.app.domain.Teams.cardPerks() +
                tr("還有月卡時再買，會接在後面", "Bought while one is on, it starts when that ends"),
            vm.priceNow(purchase),
            Badge.PASS,
            tr("團隊", "Team"),
        )
        is Purchase.SpecialPass -> Product(
            tr("${purchase.title}豪華版", "${purchase.title}: deluxe"),
            listOf(
                com.islandsurvival.app.domain.PassSeasons.find(purchase.key)?.tiers?.let { tr("$it 階豪華獎勵", "$it deluxe tiers") } ?: tr("豪華獎勵", "Deluxe rewards"),
                tr("已達到的階級馬上可領", "Tiers already reached can be claimed now"),
            ),
            vm.priceNow(purchase),
            Badge.PASS,
            tr("通行證", "Pass"),
        )
    }

    Column(Modifier.fillMaxSize().testTag("checkout")) {
        ScreenHeader(
            if (result != null) tr("付款完成", "Payment complete") else tr("結帳", "Checkout"),
            if (play) tr("Google Play 付款", "Google Play payment") else tr("模擬付款・不會扣款", "Simulated payment · no charge"),
            onBack = if (processing && result == null) null else ({ vm.finishCheckout() }),
        )
        when {
            result != null -> CheckoutReceipt(product, if (play) PLAY_METHOD else PAY_METHODS[method], result) { vm.finishCheckout() }
            processing -> CheckoutProcessing(product.price, if (play) 0 else step)
            else -> CheckoutForm(
                product, method, onMethod = { method = it }, onPay = { processing = true },
                list = vm.priceList(purchase),
                discount = com.islandsurvival.app.domain.FirstPurchase.label(vm.paidBefore, (purchase is Purchase.Pack || purchase is Purchase.Coins || purchase is Purchase.GiftPack) && vm.subscribed()),
                play = play,
            )
        }
    }
}

@Composable
private fun CheckoutForm(product: Product, method: Int, onMethod: (Int) -> Unit, onPay: () -> Unit, list: Int = product.price, discount: String? = null, play: Boolean = false) {
    Column(Modifier.fillMaxSize()) {
        LazyColumn(
            Modifier.weight(1f),
            contentPadding = PaddingValues(start = Spacing.lg, end = Spacing.lg, bottom = Spacing.lg),
            verticalArrangement = Arrangement.spacedBy(Spacing.lg),
        ) {
            item(key = "product") { ProductHero(product) }
            // Google Play: its own sheet picks the payment method.
            if (!play) item(key = "methods-title") { SectionTitle(tr("付款方式", "Payment method")) }
            if (!play) item(key = "card") {
                AnimatedVisibility(
                    visible = PAY_METHODS[method].glyph == Glyph.CARD,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically(),
                ) { TestCardVisual() }
            }
            if (!play) item(key = "methods") {
                AppCard(Modifier.selectableGroup()) {
                    PAY_METHODS.forEachIndexed { i, m ->
                        if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        PayMethodRow(m, selected = method == i) { onMethod(i) }
                    }
                }
            }
            item(key = "summary") {
                AppCard {
                    SectionTitle(tr("訂單摘要", "Order summary"))

                    // 1.0.0: on sale, the list price first and then how much is off.
                    PriceLine(product.name, "NT\$${maxOf(list, product.price)}")
                    if (list > product.price) PriceLine(discount ?: tr("優惠", "Sale"), "−NT\$${list - product.price}")
                    else if (discount != null) PriceLine(discount, tr("已折扣", "Discounted"))
                    PriceLine(tr("稅金與手續費", "Tax and fees"), "NT\$0")
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    PriceLine(tr("總計", "Total"), "NT\$${product.price}", bold = true)
                }
            }
            item(key = "secure") {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                    GlyphIcon(Glyph.VERIFIED, contentDescription = null, size = IconSize.sm, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.width(Spacing.xs))
                    Text(
                        if (play) tr("由 Google Play 安全付款；付款完成後馬上取得商品", "Paid securely through Google Play; you get the item right after paying") else tr("測試版：不會連線、不會扣款，付款後直接取得商品", "Test build: nothing is charged; you get the item right away"),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        Surface(color = MaterialTheme.colorScheme.surfaceContainer, shadowElevation = 8.dp) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = Spacing.lg, vertical = Spacing.md),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(tr("總計", "Total"), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("NT\$${product.price}", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                }
                Button(
                    onClick = onPay,
                    shapes = ButtonDefaults.shapes(),
                    contentPadding = PaddingValues(horizontal = Spacing.xl),
                    modifier = Modifier.heightIn(min = 56.dp).testTag("confirm-purchase"),
                ) {
                    GlyphIcon(Glyph.LOCK, contentDescription = null, size = IconSize.md)
                    Spacer(Modifier.width(Spacing.sm))
                    Text(if (play) tr("用 Google Play 付款", "Pay with Google Play") else tr("確認付款", "Confirm payment"), style = MaterialTheme.typography.titleMedium)
                }
            }
        }
    }
}

/** The product as a tonal hero card: icon, name, what's included, price. */
@Composable
private fun ProductHero(product: Product) {
    val c = MaterialTheme.colorScheme
    Box(
        Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.extraLarge)
            .background(Brush.linearGradient(listOf(c.primaryContainer, c.tertiaryContainer)))
            .padding(Spacing.xl),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(72.dp).clip(CircleShape).background(c.surface.copy(alpha = 0.85f)),
                    contentAlignment = Alignment.Center,
                ) { BadgeIcon(product.badge, contentDescription = null, size = 44.dp) }
                Spacer(Modifier.width(Spacing.lg))
                Column(Modifier.weight(1f)) {
                    Text(product.kind, style = MaterialTheme.typography.labelLarge, color = c.onPrimaryContainer.copy(alpha = 0.8f))
                    Text(product.name, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = c.onPrimaryContainer)
                }
            }
            // Long lines (a subscription's renewal and cancel notes) wrap to the next row, never into a narrow column.
            @OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
            androidx.compose.foundation.layout.FlowRow(
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                verticalArrangement = Arrangement.spacedBy(Spacing.sm),
                modifier = Modifier.testTag("checkout-details"),
            ) {
                product.details.forEach { d ->
                    Surface(shape = MaterialTheme.shapes.small, color = c.surface.copy(alpha = 0.6f)) {
                        Text(
                            d,
                            style = MaterialTheme.typography.labelLarge,
                            color = c.onSurface,
                            modifier = Modifier.padding(horizontal = Spacing.md, vertical = Spacing.xs + 2.dp),
                        )
                    }
                }
            }
            Row(verticalAlignment = Alignment.Bottom) {
                Text("NT$", style = MaterialTheme.typography.titleMedium, color = c.onPrimaryContainer, modifier = Modifier.padding(bottom = 6.dp))
                Spacer(Modifier.width(Spacing.xs))
                Text(
                    "${product.price}",
                    style = MaterialTheme.typography.displaySmall,
                    fontWeight = FontWeight.Bold,
                    color = c.onPrimaryContainer,
                )
            }
        }
    }
}

/** A stylised test card, shown while "credit card" is selected. Clearly marked as a test card. */
@Composable
private fun TestCardVisual() {
    Box(
        Modifier
            .fillMaxWidth()
            .aspectRatio(1.586f) // ISO/IEC 7810 ID-1
            .clip(RoundedCornerShape(20.dp))
            .background(Brush.linearGradient(listOf(Color(0xFF0F2C46), Color(0xFF0E7490), Color(0xFF14B8A6))))
            .padding(Spacing.xl)
            .semantics(mergeDescendants = true) { contentDescription = tr("測試卡，卡號末四碼 4242", "Test card ending in 4242") },
    ) {
        Text(
            tr("孤島求生 測試卡", "Island Survival test card"),
            style = MaterialTheme.typography.titleMedium,
            color = Color.White,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.align(Alignment.TopStart),
        )
        Surface(shape = MaterialTheme.shapes.small, color = Color.White.copy(alpha = 0.2f), modifier = Modifier.align(Alignment.TopEnd)) {
            Text("TEST", style = MaterialTheme.typography.labelMedium, color = Color.White, modifier = Modifier.padding(horizontal = Spacing.sm, vertical = 2.dp))
        }
        Box(
            Modifier
                .align(Alignment.CenterStart)
                .size(width = 44.dp, height = 32.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(Brush.linearGradient(listOf(Color(0xFFFDE68A), Color(0xFFD97706)))),
        )
        Column(Modifier.align(Alignment.BottomStart)) {
            Text(
                "4242  4242  4242  4242",
                color = Color.White,
                fontFamily = FontFamily.Monospace,
                fontSize = 20.sp,
                letterSpacing = 1.sp,
            )
            Spacer(Modifier.height(Spacing.sm))
            Row {
                Text("ISLAND PLAYER", style = MaterialTheme.typography.labelLarge, color = Color.White.copy(alpha = 0.85f), modifier = Modifier.weight(1f))
                Text("12/30", style = MaterialTheme.typography.labelLarge, color = Color.White.copy(alpha = 0.85f))
            }
        }
    }
}

@Composable
private fun PayMethodRow(m: PayMethod, selected: Boolean, onClick: () -> Unit) {
    val tile by animateColorAsState(
        if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHighest,
        label = "pay-tile",
    )
    Row(
        Modifier
            .bleed(Spacing.lg)
            .fillMaxWidth()
            .selectable(selected = selected, onClick = onClick, role = Role.RadioButton)
            .heightIn(min = 64.dp)
            .padding(horizontal = Spacing.lg, vertical = Spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(44.dp).clip(MaterialTheme.shapes.medium).background(tile), contentAlignment = Alignment.Center) {
            GlyphIcon(
                m.glyph,
                contentDescription = null,
                tint = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.width(Spacing.lg))
        Column(Modifier.weight(1f)) {
            Text(m.label, style = MaterialTheme.typography.bodyLarge, fontWeight = if (selected) FontWeight.SemiBold else null)
            Text(m.detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        RadioButton(selected = selected, onClick = null)
    }
}

@Composable
private fun CheckoutProcessing(price: Int, step: Int) {
    Column(
        Modifier.fillMaxSize().padding(Spacing.xl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        ContainedLoadingIndicator(Modifier.size(96.dp))
        Spacer(Modifier.height(Spacing.xl))
        Text(tr("付款處理中", "Processing payment"), style = MaterialTheme.typography.headlineSmall)
        Text("NT\$$price", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(Spacing.xl))
        AppCard {
            PROCESS_STEPS.forEachIndexed { i, label ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(IconSize.lg), contentAlignment = Alignment.Center) {
                        when {
                            i < step -> GlyphIcon(Glyph.CHECK, contentDescription = tr("完成", "Done"), tint = LocalGameTokens.current.success)
                            i == step -> CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                            else -> Box(Modifier.size(10.dp).clip(CircleShape).background(MaterialTheme.colorScheme.outlineVariant))
                        }
                    }
                    Spacer(Modifier.width(Spacing.md))
                    Text(
                        label,
                        style = MaterialTheme.typography.bodyLarge,
                        color = if (i <= step) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun CheckoutReceipt(product: Product, method: PayMethod, granted: List<String>, onDone: () -> Unit) {
    val reduced = LocalReducedMotion.current
    var shown by remember { mutableStateOf(reduced) }
    LaunchedEffect(Unit) { shown = true }
    val scale by animateFloatAsState(
        if (shown) 1f else 0.4f,
        animationSpec = if (reduced) spring(stiffness = Spring.StiffnessHigh) else spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessLow),
        label = "check",
    )
    val paidAt = remember { Date() }
    val orderId = remember { "IR" + SimpleDateFormat("yyMMddHHmmss", Locale.US).format(paidAt) }
    val time = remember { SimpleDateFormat("yyyy/MM/dd HH:mm", Locale.TAIWAN).format(paidAt) }

    Column(Modifier.fillMaxSize()) {
    LazyColumn(
        Modifier.weight(1f).testTag("checkout-success"),
        contentPadding = PaddingValues(start = Spacing.lg, end = Spacing.lg, bottom = Spacing.lg),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.lg),
    ) {
        item(key = "check") {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(top = Spacing.lg)) {
                Box(
                    Modifier.size(96.dp).scale(scale).clip(CircleShape).background(LocalGameTokens.current.success),
                    contentAlignment = Alignment.Center,
                ) { GlyphIcon(Glyph.CHECK, contentDescription = null, size = 56.dp, tint = Color.White) }
                Spacer(Modifier.height(Spacing.lg))
                Text(tr("付款成功", "Payment successful"), style = MaterialTheme.typography.headlineMediumEmphasized)
                Text(
                    tr("商品已經放進你的小島", "Your purchase is on your island"),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        item(key = "granted") {
            AppCard {
                SectionTitle(tr("已取得", "Received"))
                granted.forEach { g ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier.size(36.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHighest),
                            contentAlignment = Alignment.Center,
                        ) { BadgeIcon(product.badge, contentDescription = null, size = 22.dp) }
                        Spacer(Modifier.width(Spacing.md))
                        Text(g, style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        }
        item(key = "receipt") {
            AppCard {
                SectionTitle(tr("收據", "Receipt"))
                PriceLine(tr("訂單編號", "Order number"), orderId)
                PriceLine(tr("時間", "Time"), time)
                PriceLine(tr("付款方式", "Payment method"), method.label)
                PriceLine(tr("商品", "Item"), product.name)
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                PriceLine(tr("已付金額", "Amount paid"), "NT\$${product.price}", bold = true)
                HelpText(tr("模擬付款，實際沒有扣款。", "Simulated payment; nothing was charged."))
            }
        }
    }
    // Always reachable, however long the receipt is.
    Surface(color = MaterialTheme.colorScheme.surfaceContainer, shadowElevation = 8.dp) {
        Button(
            onClick = onDone,
            shapes = ButtonDefaults.shapes(),
            modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.lg, vertical = Spacing.md).heightIn(min = 56.dp).testTag("checkout-done"),
        ) { Text(tr("回到商店", "Back to the shop"), style = MaterialTheme.typography.titleMedium) }
    }
    }
}

@Composable
private fun PriceLine(label: String, value: String, bold: Boolean = false) {
    val style = if (bold) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            label,
            style = style,
            color = if (bold) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        Text(value, style = style, fontWeight = if (bold) FontWeight.Bold else null)
    }
}
