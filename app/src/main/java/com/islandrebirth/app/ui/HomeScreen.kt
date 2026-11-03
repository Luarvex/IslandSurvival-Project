package com.islandrebirth.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.islandrebirth.app.domain.BuildingType
import com.islandrebirth.app.domain.EconomyRules
import com.islandrebirth.app.domain.IslandRules

@Composable
fun HomeScreen(vm: GameViewModel) {
    val player by vm.player.collectAsState()
    val buildings by vm.buildings.collectAsState()
    val damaged by vm.damaged.collectAsState()
    val p = player ?: return

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("孤島重生", fontSize = 26.sp, fontWeight = FontWeight.Bold, color = IslandColors.Sand)
        StatsBar(p)

        IslandCanvas(
            buildings = buildings,
            damaged = damaged,
            hp = p.hp,
            modifier = Modifier.fillMaxWidth(),
            showGrid = vm.buildMode,
            highlightId = vm.movingId,
            onTileTap = if (vm.buildMode) vm::onTileTap else null,
        )

        when {
            damaged.isNotEmpty() -> Hint("🔥 有 ${damaged.size} 塊焦黑土地。完成一次專注可修復 1 塊，或在建造模式花 ${IslandRules.REPAIR_COST} 金幣修復。")
            p.hp < EconomyRules.HP_FIRE_BELOW -> Hint("🔥 島上起火了！HP 歸零會發生災害，完成專注可以回復 HP。")
            p.hp < EconomyRules.HP_SMOKE_BELOW -> Hint("💨 小屋冒煙了，完成一次專注讓島嶼恢復元氣吧。")
        }

        if (vm.buildMode) {
            BuildPanel(vm, p.coins)
        } else {
            Button(
                onClick = { vm.screen = Screen.Setup },
                modifier = Modifier.fillMaxWidth().height(56.dp),
                shape = RoundedCornerShape(12.dp),
            ) { Text("開始專注", fontSize = 18.sp, fontWeight = FontWeight.Bold) }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(onClick = vm::enterBuildMode, modifier = Modifier.weight(1f)) { Text("🔨 建造") }
                OutlinedButton(onClick = { vm.screen = Screen.Settings }, modifier = Modifier.weight(1f)) { Text("⚙ 設定與紀錄") }
            }
        }
    }
}

@Composable
private fun Hint(text: String) {
    Text(text, color = IslandColors.Warn, fontSize = 14.sp)
}

@Composable
private fun BuildPanel(vm: GameViewModel, coins: Int) {
    SectionCard {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            BuildTool.entries.forEach { tool ->
                FilterChip(
                    selected = vm.buildTool == tool,
                    onClick = { vm.selectTool(tool) },
                    label = { Text(tool.label) },
                )
            }
        }
        val help = when (vm.buildTool) {
            BuildTool.PLACE -> "選一個建築，點空地放置"
            BuildTool.MOVE -> if (vm.movingId == null) "點要移動的建築" else "點目的地（免費）"
            BuildTool.REMOVE -> "點建築移除，退回一半金幣"
            BuildTool.REPAIR -> "點焦黑土地修復（${IslandRules.REPAIR_COST} 金幣）"
        }
        Text(help, color = IslandColors.TextDim, fontSize = 13.sp)

        if (vm.buildTool == BuildTool.PLACE) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(BuildingType.entries.filter { it.purchasable }) { type ->
                    val selected = vm.selectedType == type
                    val affordable = coins >= type.cost
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected) Color(0xFF1C5A85) else IslandColors.OceanDeep,
                        border = if (selected) BorderStroke(2.dp, IslandColors.Sand) else null,
                        modifier = Modifier.width(76.dp).clickable { vm.selectedType = type },
                    ) {
                        Column(Modifier.padding(6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            SpriteIcon(type, Modifier.size(44.dp))
                            Text(type.label, fontSize = 12.sp, textAlign = TextAlign.Center)
                            Text(
                                "💰${type.cost}",
                                fontSize = 12.sp,
                                color = if (affordable) IslandColors.Coin else IslandColors.Hp,
                            )
                        }
                    }
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedButton(onClick = vm::undo, enabled = vm.canUndo, modifier = Modifier.weight(1f)) { Text("↶ 復原") }
            Button(onClick = vm::exitBuildMode, modifier = Modifier.weight(1f)) { Text("完成") }
        }
    }
    Spacer(Modifier.height(4.dp))
    Text(
        "建造只需要 1～3 分鐘，蓋完就放下手機吧 🌴",
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        fontSize = 12.sp,
    )
}
