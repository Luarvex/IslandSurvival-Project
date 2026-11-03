package com.islandrebirth.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.islandrebirth.app.domain.BuildingType
import com.islandrebirth.app.domain.DailyQuests
import com.islandrebirth.app.domain.DailyRules
import com.islandrebirth.app.domain.DriftLoot
import com.islandrebirth.app.domain.EconomyRules
import com.islandrebirth.app.domain.IslandRules
import com.islandrebirth.app.domain.Progression
import com.islandrebirth.app.domain.StreakRules
import com.islandrebirth.app.domain.Territory

@Composable
fun HomeScreen(vm: GameViewModel) {
    val player by vm.player.collectAsState()
    val buildings by vm.buildings.collectAsState()
    val damaged by vm.damaged.collectAsState()
    val world by vm.world.collectAsState()
    val p = player ?: return
    val owned = remember(world) { world.filter { it.owned }.map { it.tile }.toSet() }
    val frontier = remember(owned) { Territory.frontier(owned) }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("孤島重生", fontSize = 26.sp, fontWeight = FontWeight.Bold, color = IslandColors.Sand)
        StatsBar(p)

        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(0.92f)
                .clip(RoundedCornerShape(16.dp)),
        ) {
            IsoIslandView(
                world = world,
                buildings = buildings,
                hp = p.hp,
                mode = when {
                    vm.expandMode -> IsoMode.EXPAND
                    vm.buildMode -> IsoMode.BUILD
                    else -> IsoMode.VIEW
                },
                frontier = frontier,
                highlightId = vm.movingId,
                onTileTap = if (vm.buildMode || vm.expandMode) vm::onTileTap else null,
                modifier = Modifier.fillMaxSize(),
            )
            Row(
                Modifier.align(Alignment.TopStart).padding(10.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                MapChip("🏝 ${owned.size} 格")
                MapChip("🚩 ${p.flags}")
            }
            Text(
                "雙指縮放・拖曳移動・點兩下回到中心",
                color = Color.White.copy(alpha = 0.6f),
                fontSize = 11.sp,
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 6.dp),
            )
        }

        when {
            damaged.isNotEmpty() -> Hint("🔥 有 ${damaged.size} 塊焦黑土地。完成一次專注可修復 1 塊，或在建造模式花 ${IslandRules.REPAIR_COST} 金幣修復。")
            p.hp < EconomyRules.HP_FIRE_BELOW -> Hint("🔥 島上起火了！HP 歸零會發生災害，完成專注可以回復 HP。")
            p.hp < EconomyRules.HP_SMOKE_BELOW -> Hint("💨 小屋冒煙了，完成一次專注讓島嶼恢復元氣吧。")
        }

        if (vm.expandMode) {
            ExpandPanel(vm, p.flags, frontier.size)
        } else if (vm.buildMode) {
            BuildPanel(vm, p.coins, Progression.levelFor(p.xp))
        } else {
            Button(
                onClick = { vm.screen = Screen.Setup },
                modifier = Modifier.fillMaxWidth().height(56.dp),
                shape = RoundedCornerShape(12.dp),
            ) { Text("開始專注", fontSize = 18.sp, fontWeight = FontWeight.Bold) }
            vm.daily?.let { TodayCard(vm, it) }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = vm::enterBuildMode, modifier = Modifier.weight(1f)) { Text("🔨 建造") }
                OutlinedButton(onClick = vm::enterExpandMode, modifier = Modifier.weight(1f)) { Text("🚩 開拓") }
                OutlinedButton(onClick = { vm.screen = Screen.Settings }, modifier = Modifier.weight(1f)) { Text("⚙ 設定") }
            }
        }
    }

    vm.chestReward?.let { item ->
        AlertDialog(
            onDismissRequest = { vm.chestReward = null },
            title = { Text("今日寶箱", fontWeight = FontWeight.Bold) },
            text = {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                    Box(
                        Modifier.size(104.dp).clip(RoundedCornerShape(20.dp)).background(IslandColors.OceanDeep),
                        contentAlignment = Alignment.Center,
                    ) { SpriteIcon(item, Modifier.size(80.dp)) }
                    Spacer(Modifier.height(12.dp))
                    Text("撿到了「${item.label}」！", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = IslandColors.Sand)
                    Text("+${DailyRules.CHEST_COINS} 金幣", color = IslandColors.Coin)
                    Spacer(Modifier.height(8.dp))
                    Text("已放進收藏，到建造模式擺上島吧。", color = IslandColors.TextDim, fontSize = 13.sp, textAlign = TextAlign.Center)
                    Text(
                        "機率：" + DriftLoot.TABLE.joinToString("、") { "${it.first.label} ${DriftLoot.percent(it.first)}%" },
                        color = IslandColors.TextDim, fontSize = 11.sp, textAlign = TextAlign.Center,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
            },
            confirmButton = { TextButton(onClick = { vm.chestReward = null }) { Text("收下") } },
        )
    }
}

@Composable
private fun MapChip(text: String) {
    Box(
        Modifier.clip(RoundedCornerShape(50)).background(Color(0xAA071B2D)).padding(horizontal = 10.dp, vertical = 4.dp),
    ) { Text(text, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold) }
}

@Composable
private fun ExpandPanel(vm: GameViewModel, flags: Int, frontier: Int) {
    SectionCard("開拓領土") {
        Text(
            if (flags > 0) "點地圖上閃爍的土地開拓，每塊用 1 面旗（剩 $flags 面）"
            else "開拓旗用完了。完成每日任務可以獲得：每個任務 ${Territory.FLAGS_PER_QUEST} 面，全清再 ${Territory.FLAGS_ALL_QUESTS} 面。",
            color = if (flags > 0) Color.White else IslandColors.Warn,
            fontSize = 14.sp,
        )
        Text(
            "只能開拓和領土相鄰的土地；開拓後就能在上面建造。可開拓的邊界：$frontier 格",
            color = IslandColors.TextDim, fontSize = 12.sp,
        )
        Button(onClick = vm::exitExpandMode, modifier = Modifier.fillMaxWidth()) { Text("完成") }
    }
}

@Composable
private fun Hint(text: String) {
    Text(text, color = IslandColors.Warn, fontSize = 14.sp)
}

/** Today's goal ring, streak, chest and quests. */
@Composable
private fun TodayCard(vm: GameViewModel, d: DailyUi) {
    SectionCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            GoalRing(d.minutes, d.goal, Modifier.size(84.dp))
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("今日目標", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Text(
                    if (d.goalReached) "已達成！今天的島已經收成了" else "還差 ${d.goal - d.minutes} 分鐘",
                    color = if (d.goalReached) IslandColors.HpOk else IslandColors.TextDim,
                    fontSize = 13.sp,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("🔥 連續 ${d.streak.count} 天", fontWeight = FontWeight.Bold, color = IslandColors.Warn, fontSize = 14.sp)
                    Text(
                        "  ·  休息券 ${d.streak.restTickets}  ·  最佳 ${d.streak.best}",
                        color = IslandColors.TextDim, fontSize = 12.sp,
                    )
                }
                val next = StreakRules.nextMilestone(d.streak.count)
                if (next != null) {
                    val needed = next.first - d.streak.count
                    Text(
                        if (needed == 1 && !d.reachedToday) "今天達成目標就能得到「${next.second.label}」！"
                        else "再連續 $needed 天達成目標，得到「${next.second.label}」",
                        color = IslandColors.Sand, fontSize = 12.sp,
                    )
                }
            }
        }

        when {
            d.goalReached && !d.chestOpened -> Button(
                onClick = vm::openChest,
                modifier = Modifier.fillMaxWidth().height(48.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = IslandColors.Coin, contentColor = Color(0xFF3B2A12)),
            ) { Text("🎁 打開今日寶箱", fontWeight = FontWeight.Bold) }
            d.chestOpened -> Text("✓ 今日寶箱已開啟，明天再來", color = IslandColors.TextDim, fontSize = 13.sp)
            else -> Text("達成目標可以打開今日寶箱（金幣＋隨機漂流物）", color = IslandColors.TextDim, fontSize = 12.sp)
        }

        HorizontalDivider(color = Color.White.copy(alpha = 0.1f))
        Text("今日任務", fontWeight = FontWeight.Bold, fontSize = 15.sp)
        d.quests.forEach { q ->
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.weight(1f)) {
                    Text(
                        q.progress.type.title,
                        fontSize = 14.sp,
                        color = if (q.claimed) IslandColors.TextDim else Color.White,
                    )
                    Text(
                        "${q.progress.shown} / ${q.progress.type.target}  ·  💰${q.progress.type.reward}  🚩${Territory.FLAGS_PER_QUEST}",
                        fontSize = 12.sp, color = IslandColors.TextDim,
                    )
                }
                when {
                    q.claimed -> Text("✓", color = IslandColors.HpOk, fontSize = 18.sp, modifier = Modifier.padding(end = 8.dp))
                    q.progress.done -> Button(
                        onClick = { vm.claimQuest(q.progress.type) },
                        shape = RoundedCornerShape(10.dp),
                    ) { Text("領取") }
                    else -> Spacer(Modifier.width(1.dp))
                }
            }
        }
        if (d.allQuestsClaimed && !d.bonusClaimed) {
            Button(
                onClick = vm::claimQuestBonus,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = IslandColors.Leaf),
            ) { Text("全部完成！領取 +${DailyQuests.ALL_DONE_BONUS} 金幣、🚩${Territory.FLAGS_ALL_QUESTS}", fontWeight = FontWeight.Bold) }
        } else if (d.bonusClaimed) {
            Text("✓ 今日任務全清", color = IslandColors.HpOk, fontSize = 13.sp)
        }
    }
}

@Composable
private fun GoalRing(minutes: Int, goal: Int, modifier: Modifier) {
    val frac = (minutes.toFloat() / goal).coerceIn(0f, 1f)
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = 9.dp.toPx()
            val inset = stroke / 2
            val arc = Size(size.width - stroke, size.height - stroke)
            drawArc(Color.White.copy(alpha = 0.12f), 0f, 360f, false, Offset(inset, inset), arc, style = Stroke(stroke))
            drawArc(
                if (frac >= 1f) IslandColors.HpOk else IslandColors.Sand,
                -90f, 360f * frac, false, Offset(inset, inset), arc,
                style = Stroke(stroke, cap = StrokeCap.Round),
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("$minutes", fontWeight = FontWeight.Bold, fontSize = 20.sp)
            Text("/ $goal 分", color = IslandColors.TextDim, fontSize = 11.sp)
        }
    }
}

@Composable
private fun BuildPanel(vm: GameViewModel, coins: Int, level: Int) {
    val inventory by vm.inventory.collectAsState()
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
            BuildTool.REMOVE -> "點建築移除：商店建築退回一半金幣，收藏品放回收藏"
            BuildTool.REPAIR -> "點焦黑土地修復（${IslandRules.REPAIR_COST} 金幣）"
        }
        Text(help, color = IslandColors.TextDim, fontSize = 13.sp)

        if (vm.buildTool == BuildTool.PLACE) {
            Text("商店", fontSize = 13.sp, fontWeight = FontWeight.Bold)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(BuildingType.entries.filter { it.purchasable }) { type ->
                    val locked = level < type.unlockLevel
                    PaletteItem(
                        type = type,
                        selected = vm.selectedType == type,
                        dimmed = locked,
                        caption = if (locked) "Lv${type.unlockLevel} 解鎖" else "💰${type.cost}",
                        captionColor = when {
                            locked -> IslandColors.TextDim
                            coins >= type.cost -> IslandColors.Coin
                            else -> IslandColors.Hp
                        },
                    ) { vm.selectedType = type }
                }
            }
            val collected = BuildingType.entries.filter { it.collectible && (inventory[it] ?: 0) > 0 }
            Text("收藏", fontSize = 13.sp, fontWeight = FontWeight.Bold)
            if (collected.isEmpty()) {
                Text("達成每日目標開寶箱、維持連續天數，就能收集特別的裝飾。", color = IslandColors.TextDim, fontSize = 12.sp)
            } else {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(collected) { type ->
                        PaletteItem(
                            type = type,
                            selected = vm.selectedType == type,
                            dimmed = false,
                            caption = "× ${inventory[type] ?: 0}",
                            captionColor = IslandColors.Sand,
                        ) { vm.selectedType = type }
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

@Composable
private fun PaletteItem(
    type: BuildingType,
    selected: Boolean,
    dimmed: Boolean,
    caption: String,
    captionColor: Color,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (selected) Color(0xFF1C5A85) else IslandColors.OceanDeep,
        border = if (selected) BorderStroke(2.dp, IslandColors.Sand) else null,
        modifier = Modifier.width(76.dp).clickable(onClick = onClick),
    ) {
        Column(Modifier.padding(6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            SpriteIcon(type, Modifier.size(44.dp).alpha(if (dimmed) 0.35f else 1f))
            Text(type.label, fontSize = 12.sp, textAlign = TextAlign.Center, maxLines = 1)
            Text(caption, fontSize = 12.sp, color = captionColor, maxLines = 1)
        }
    }
}
