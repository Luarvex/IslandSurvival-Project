package com.islandrebirth.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.islandrebirth.app.domain.BuildingType
import com.islandrebirth.app.domain.DriftLoot
import com.islandrebirth.app.domain.Progression
import com.islandrebirth.app.domain.StreakRules
import com.islandrebirth.app.domain.Terrain

private data class Entry(val type: BuildingType, val owned: Boolean, val caption: String, val count: Int, val hidden: Boolean = false)

/** Collection tab: territory progress and the catalogue of everything that can be built or found. */
@Composable
fun CollectionTab(vm: GameViewModel, modifier: Modifier = Modifier) {
    val world by vm.world.collectAsStateWithLifecycle()
    val inventory by vm.inventory.collectAsStateWithLifecycle()
    val buildings by vm.buildings.collectAsStateWithLifecycle()
    val player by vm.player.collectAsStateWithLifecycle()
    val level = Progression.levelFor(player?.xp ?: 0)
    val placed = remember(buildings) { buildings.groupingBy { it.type }.eachCount() }
    val ownedTiles = remember(world) { world.filter { it.owned } }

    fun have(t: BuildingType) = (inventory[t] ?: 0) + (placed[t] ?: 0)

    val drift = DriftLoot.TABLE.map { (t, _) -> Entry(t, have(t) > 0, "掉落 ${DriftLoot.percent(t)}%", have(t)) }
    val milestones = StreakRules.MILESTONES.map { (days, t) -> Entry(t, have(t) > 0, "連續 $days 天", have(t)) }
    val shop = BuildingType.entries.filter { it.purchasable && !it.premium }.map { t ->
        val caption = when {
            !t.revealedAt(level) -> "尚未公開"
            t.subscriberOnly -> "會員限定"
            level >= t.unlockLevel -> "${t.cost} 金幣"
            else -> "Lv${t.unlockLevel} 解鎖"
        }
        Entry(t, level >= t.unlockLevel, caption, have(t), hidden = !t.revealedAt(level))
    }
    val premium = BuildingType.entries.filter { it.premium }.map { t ->
        val caption = when {
            !t.revealedAt(level) -> "尚未公開"
            level >= t.unlockLevel -> "${t.diamondCost} 鑽石"
            else -> "Lv${t.unlockLevel} 解鎖"
        }
        Entry(t, level >= t.unlockLevel, caption, have(t), hidden = !t.revealedAt(level))
    }

    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 96.dp),
        modifier = modifier.fillMaxSize().testTag("collection-grid"),
        contentPadding = PaddingValues(start = Spacing.lg, end = Spacing.lg, bottom = Spacing.xl),
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) { ScreenHeader("收藏", "領土、漂流物與建築圖鑑") }
        item(span = { GridItemSpan(maxLineSpan) }) {
            AppCard {
                SectionTitle("領土") {
                    Text("${ownedTiles.size} 格", style = MaterialTheme.typography.labelLarge)
                }
                HelpText("土地沒有上限：用開拓旗往任何方向擴張")
                val byTerrain = ownedTiles.groupingBy { it.terrain }.eachCount()
                HelpText(Terrain.entries.filter { (byTerrain[it] ?: 0) > 0 }.joinToString("　") { "${it.label} ${byTerrain[it]}" })
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    StatPill(Badge.FLAG, "${player?.flags ?: 0} 面可用", "開拓旗")
                }
            }
        }
        section("漂流物", "每日寶箱隨機掉落", drift)
        section("連續里程碑", "只能靠連續達成每日目標取得", milestones)
        section("商店建築", "目前 Lv$level・共 ${shop.size} 款，一路解鎖到 Lv${Progression.MAX_LEVEL}；只公開到下一級", shop)
        section("鑽石建築", "共 ${premium.size} 款，用星期一礦坑挖到的鑽石購買；移除後放回收藏", premium)
    }
}

private fun androidx.compose.foundation.lazy.grid.LazyGridScope.section(title: String, subtitle: String, entries: List<Entry>) {
    item(span = { GridItemSpan(maxLineSpan) }) {
        Column(Modifier.padding(top = Spacing.md)) {
            SectionTitle(title)
            HelpText(subtitle)
        }
    }
    items(entries, key = { "$title-${it.type.name}" }) { e -> CatalogTile(e) }
}

@Composable
private fun CatalogTile(e: Entry) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) {
            contentDescription = if (e.hidden) "尚未公開的建築" else "${e.type.label}，${if (e.owned) "已擁有" else "未取得"}，${e.caption}"
        },
    ) {
        Column(
            Modifier.padding(Spacing.sm),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            Box(Modifier.size(56.dp), contentAlignment = Alignment.Center) {
                if (e.hidden) {
                    MysteryIcon(Modifier.size(52.dp))
                } else {
                    SpriteIcon(e.type, Modifier.size(52.dp).alpha(if (e.owned) 1f else 0.3f))
                    if (!e.owned) GlyphIcon(Glyph.LOCK, contentDescription = null, size = IconSize.md, tint = MaterialTheme.colorScheme.onSurface)
                }
            }
            Text(if (e.hidden) "？？？" else e.type.label, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center, maxLines = 1)
            Text(
                if (e.count > 0) "${e.caption}・×${e.count}" else e.caption,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                maxLines = 2,
            )
        }
    }
}
