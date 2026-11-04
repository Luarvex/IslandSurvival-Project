package com.islandrebirth.app.ui

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.islandrebirth.app.domain.BuildingType
import com.islandrebirth.app.domain.DiamondPack
import com.islandrebirth.app.domain.DiamondShop
import com.islandrebirth.app.domain.EconomyRules

/** Diamond shop: balance, how to earn diamonds, and the packs to buy (no payment in the test build). */
@Composable
fun DiamondShopScreen(vm: GameViewModel) {
    val player by vm.player.collectAsStateWithLifecycle()
    val diamonds = player?.diamonds ?: 0
    Column(Modifier.fillMaxSize()) {
        ScreenHeader("鑽石商店", "目前 $diamonds 鑽石", onBack = { vm.back() })
        LazyColumn(
            Modifier.weight(1f).testTag("diamond-shop"),
            contentPadding = PaddingValues(start = Spacing.lg, end = Spacing.lg, bottom = Spacing.xl),
            verticalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            item(key = "balance") {
                AppCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        BadgeIcon(Badge.DIAMOND, contentDescription = null, size = 40.dp)
                        Spacer(Modifier.width(Spacing.md))
                        Column {
                            Text("$diamonds 鑽石", style = MaterialTheme.typography.headlineSmall)
                            HelpText("鑽石可以買稀有的鑽石建築，移除後會放回收藏，不會不見。")
                        }
                    }
                    HelpText(
                        "免費取得：每升 1 級 +${EconomyRules.DIAMONDS_PER_LEVEL}，每 5 級再 +${EconomyRules.DIAMONDS_EVERY_5_LEVELS}。",
                    )
                }
            }
            item(key = "test-note") {
                Surface(color = MaterialTheme.colorScheme.tertiaryContainer, shape = MaterialTheme.shapes.medium) {
                    Text(
                        "測試版：付款功能還沒開放，按下購買不會扣款。",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.fillMaxWidth().padding(Spacing.md),
                    )
                }
            }
            item(key = "packs-title") { SectionTitle("鑽石方案") }
            items(DiamondShop.PACKS, key = { it.id }) { pack -> PackRow(pack) { vm.buyPack(pack) } }
            item(key = "premium-title") {
                Column {
                    SectionTitle("鑽石建築")
                    HelpText("在建造模式的商店裡選擇，達到等級就能用鑽石購買。")
                }
            }
            items(BuildingType.entries.filter { it.premium }, key = { "p-${it.name}" }) { type ->
                AppCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        SpriteIcon(type, Modifier.size(44.dp))
                        Spacer(Modifier.width(Spacing.md))
                        Column(Modifier.weight(1f)) {
                            Text(type.label, style = MaterialTheme.typography.titleMedium)
                            HelpText("Lv${type.unlockLevel} 解鎖")
                        }
                        StatPill(Badge.DIAMOND, "${type.diamondCost}", "鑽石")
                    }
                }
            }
        }
    }
}

@Composable
private fun PackRow(pack: DiamondPack, onBuy: () -> Unit) {
    AppCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            BadgeIcon(Badge.DIAMOND, contentDescription = null, size = 32.dp)
            Spacer(Modifier.width(Spacing.md))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("${pack.total} 鑽石", style = MaterialTheme.typography.titleMedium)
                    pack.tag?.let {
                        Spacer(Modifier.width(Spacing.sm))
                        Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = MaterialTheme.shapes.small) {
                            Text(
                                it,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = Spacing.sm, vertical = 2.dp),
                            )
                        }
                    }
                }
                if (pack.bonus > 0) HelpText("${pack.diamonds} + 加贈 ${pack.bonus}")
            }
            Button(onClick = onBuy, modifier = Modifier.heightIn(min = TouchTarget).testTag("buy-${pack.id}")) {
                Text("NT\$${pack.priceTwd}")
            }
        }
    }
}
