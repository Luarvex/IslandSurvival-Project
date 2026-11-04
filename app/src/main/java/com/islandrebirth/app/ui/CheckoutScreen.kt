package com.islandrebirth.app.ui

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.islandrebirth.app.domain.Subscription
import kotlinx.coroutines.delay

private data class PayMethod(val label: String, val detail: String)

private val PAY_METHODS = listOf(
    PayMethod("信用卡／簽帳金融卡", "測試卡 •••• 4242"),
    PayMethod("Google Pay", "模擬錢包"),
    PayMethod("LINE Pay", "模擬錢包"),
    PayMethod("街口支付", "模擬錢包"),
)

/**
 * Simulated checkout: order summary, payment method, confirm → processing → success.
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
    val result = vm.checkoutResult
    LaunchedEffect(processing) {
        if (processing) {
            delay(1_200) // a moment of "processing" so it feels like a payment
            vm.confirmPurchase()
        }
    }
    val (name, details, price, badge) = when (purchase) {
        is Purchase.Pack -> Quad(
            "${purchase.pack.total} 鑽石",
            listOfNotNull("鑽石 ×${purchase.pack.diamonds}", purchase.pack.bonus.takeIf { it > 0 }?.let { "加贈 ×$it" }),
            purchase.pack.priceTwd,
            Badge.DIAMOND,
        )
        is Purchase.Coins -> Quad(
            "${formatAmount(purchase.pack.total)} 金幣",
            listOfNotNull("金幣 ×${formatAmount(purchase.pack.coins)}", purchase.pack.bonus.takeIf { it > 0 }?.let { "加贈 ×${formatAmount(it)}" }),
            purchase.pack.priceTwd,
            Badge.COIN,
        )
        Purchase.Membership -> Quad(
            "島主月卡（30 天）",
            listOf("${Subscription.PERKS.size} 項會員福利", "開通禮：休息券、開拓旗、大傷藥、防火護符"),
            Subscription.PRICE_TWD,
            Badge.CROWN,
        )
    }

    Column(Modifier.fillMaxSize().testTag("checkout")) {
        ScreenHeader("結帳", "模擬付款", onBack = if (processing && result == null) null else ({ vm.finishCheckout() }))
        when {
            result != null -> CheckoutSuccess(name, price, PAY_METHODS[method].label, result) { vm.finishCheckout() }
            processing -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
                    CircularProgressIndicator(Modifier.size(56.dp))
                    Text("付款處理中…", style = MaterialTheme.typography.titleMedium)
                    HelpText("（模擬付款，不會扣款）")
                }
            }
            else -> Column(Modifier.fillMaxSize()) {
                LazyColumn(
                    Modifier.weight(1f),
                    contentPadding = PaddingValues(Spacing.lg),
                    verticalArrangement = Arrangement.spacedBy(Spacing.md),
                ) {
                    item(key = "note") {
                        Surface(color = MaterialTheme.colorScheme.tertiaryContainer, shape = MaterialTheme.shapes.medium) {
                            Text(
                                "這是模擬付款頁面：測試版不會真的扣款，按「確認付款」後直接取得商品。",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.fillMaxWidth().padding(Spacing.md),
                            )
                        }
                    }
                    item(key = "order") {
                        AppCard {
                            SectionTitle("訂單內容")
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    Modifier.size(56.dp).clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surfaceContainerHighest),
                                    contentAlignment = Alignment.Center,
                                ) { BadgeIcon(badge, contentDescription = null, size = 40.dp) }
                                Spacer(Modifier.width(Spacing.md))
                                Column(Modifier.weight(1f)) {
                                    Text(name, style = MaterialTheme.typography.titleMedium)
                                    details.forEach { HelpText(it) }
                                }
                            }
                            HorizontalDivider()
                            PriceLine("小計", "NT\$$price")
                            PriceLine("稅金與手續費", "NT\$0")
                            PriceLine("總計", "NT\$$price", bold = true)
                        }
                    }
                    item(key = "methods") {
                        AppCard {
                            SectionTitle("付款方式")
                            PAY_METHODS.forEachIndexed { i, m ->
                                Surface(
                                    shape = MaterialTheme.shapes.medium,
                                    color = if (method == i) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, if (method == i) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier.fillMaxWidth().selectable(selected = method == i, onClick = { method = i }, role = Role.RadioButton),
                                ) {
                                    Row(Modifier.padding(horizontal = Spacing.sm, vertical = Spacing.xs), verticalAlignment = Alignment.CenterVertically) {
                                        RadioButton(selected = method == i, onClick = null)
                                        Spacer(Modifier.width(Spacing.sm))
                                        Column {
                                            Text(m.label, style = MaterialTheme.typography.bodyLarge)
                                            Text(m.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                Surface(tonalElevation = 3.dp) {
                    Column(Modifier.fillMaxWidth().padding(Spacing.lg), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                        PriceLine("應付金額", "NT\$$price", bold = true)
                        Button(
                            onClick = { processing = true },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).testTag("confirm-purchase"),
                        ) { Text("確認付款 NT\$$price", style = MaterialTheme.typography.titleMedium) }
                    }
                }
            }
        }
    }
}

private data class Quad(val name: String, val details: List<String>, val price: Int, val badge: Badge)

@Composable
private fun PriceLine(label: String, value: String, bold: Boolean = false) {
    Row(Modifier.fillMaxWidth()) {
        Text(label, style = if (bold) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Text(value, style = if (bold) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium, fontWeight = if (bold) FontWeight.Bold else null)
    }
}

@Composable
private fun CheckoutSuccess(name: String, price: Int, method: String, granted: List<String>, onDone: () -> Unit) {
    LazyColumn(
        Modifier.fillMaxSize().testTag("checkout-success"),
        contentPadding = PaddingValues(Spacing.lg),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        item(key = "check") {
            Box(Modifier.size(88.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer), contentAlignment = Alignment.Center) {
                GlyphIcon(Glyph.CHECK, contentDescription = null, size = 48.dp, tint = MaterialTheme.colorScheme.primary)
            }
        }
        item(key = "title") {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("付款成功", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                HelpText("模擬付款，沒有扣款・$method・NT\$$price")
            }
        }
        item(key = "granted") {
            AppCard {
                SectionTitle("已取得：$name")
                granted.forEach { g ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        GlyphIcon(Glyph.CHECK, contentDescription = null, size = IconSize.sm, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(Spacing.sm))
                        Text(g, style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        }
        item(key = "done") {
            Button(onClick = onDone, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("checkout-done")) { Text("完成") }
        }
    }
}
