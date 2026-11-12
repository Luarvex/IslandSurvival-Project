package com.islandsurvival.app.ui

import com.islandsurvival.app.domain.tr
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.islandsurvival.app.domain.Affection
import com.islandsurvival.app.domain.CatchResult
import com.islandsurvival.app.domain.Fish
import com.islandsurvival.app.domain.FishingRules
import com.islandsurvival.app.domain.Guide
import com.islandsurvival.app.domain.IslandEvent
import com.islandsurvival.app.domain.Islander
import java.time.LocalDate

/**
 * 釣魚: 拋竿, wait for the float to dip, 收竿 while it's under. Casts come from focus (a couple free
 * a day); what bites is luck, holding on is timing. Catches pay coins and fill the fish log.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FishingSheet(vm: GameViewModel, f: GameViewModel.FishingUi) {
    androidx.compose.material3.ModalBottomSheet(
        modifier = Modifier.buttonSounds(),
        onDismissRequest = vm::closeFishing,
        sheetState = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            Modifier.fillMaxWidth().padding(start = Spacing.lg, end = Spacing.lg, bottom = Spacing.xl).testTag("fishing-sheet"),
            verticalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                PixelArt(Islander.FISHER.art, Modifier.size(40.dp))
                Spacer(Modifier.width(Spacing.sm))
                Column(Modifier.weight(1f)) {
                    Text(tr("海邊釣魚", "Fishing by the sea"), style = MaterialTheme.typography.titleLarge)
                    HelpText(
                        tr("今天還能拋 ${f.left} 次", "${f.left} casts left today") +
                            (f.minutesToNext?.let { tr("・再專注 $it 分鐘多一次", "・focus $it more min for another") } ?: ""),
                        modifier = Modifier.testTag("fishing-left"),
                    )
                }
            }
            // The water, the float and what happened.
            var elapsed by remember(f.cast) { mutableLongStateOf(0L) }
            if (f.inWater) {
                LaunchedEffect(f.cast) {
                    val start = androidx.compose.runtime.withFrameNanos { it }
                    while (true) {
                        androidx.compose.runtime.withFrameNanos { now -> elapsed = (now - start) / 1_000_000 }
                        // Nobody pulled: the fish got away.
                        if (elapsed > f.biteMs + (f.fish?.windowMs ?: 0) + 1_500) {
                            vm.pullLine(elapsed)
                            break
                        }
                    }
                }
            }
            val biting = f.inWater && elapsed >= f.biteMs && elapsed <= f.biteMs + (f.fish?.windowMs ?: 0)
            val water = IslandColors.OceanDeep
            val sky = MaterialTheme.colorScheme.surfaceContainerHigh
            val ink = MaterialTheme.colorScheme.onSurface
            val red = MaterialTheme.colorScheme.error
            Canvas(Modifier.fillMaxWidth().height(96.dp).testTag("fishing-water")) {
                drawRect(sky)
                drawRect(water, topLeft = Offset(0f, size.height * 0.45f), size = androidx.compose.ui.geometry.Size(size.width, size.height * 0.55f))
                if (f.inWater) {
                    val cx = size.width / 2
                    val bob = if (biting) size.height * 0.62f else size.height * 0.45f + kotlin.math.sin(elapsed / 200f) * 3f
                    drawLine(ink, Offset(cx, 0f), Offset(cx, bob), strokeWidth = 2f)
                    drawCircle(red, radius = 10f, center = Offset(cx, bob))
                }
            }
            Text(
                when {
                    biting -> tr("咬餌了！快收竿！", "A bite! Reel it in!")
                    f.inWater -> tr("等魚上鉤……浮標沉下去就收竿", "Waiting… reel in when the float goes under")
                    f.result == CatchResult.CAUGHT && f.caught != null ->
                        tr("釣到${f.caught.label}！", "Caught a ${f.caught.label}!") + tr("金幣 +${f.coins}", " Coins +${f.coins}") +
                            if (f.caught.diamonds > 0) tr("、鑽石 +${f.caught.diamonds}", ", diamonds +${f.caught.diamonds}") else ""
                    f.result == CatchResult.TOO_EARLY -> tr("太早收竿，魚嚇跑了", "Too early. The fish got scared off")
                    f.result == CatchResult.TOO_LATE -> tr("太慢了，魚把餌吃掉溜走了", "Too slow. It took the bait and swam off")
                    else -> tr("浮標沉下去的那一下收竿。越稀有的魚咬得越快。", "Reel in the moment the float goes under. Rarer fish bite quicker.")
                },
                style = if (biting) MaterialTheme.typography.titleLarge else MaterialTheme.typography.bodyLarge,
                color = if (biting) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.testTag("fishing-status"),
            )
            if (f.inWater) {
                Button(
                    onClick = { vm.pullLine(elapsed) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).testTag("fishing-pull"),
                ) { Text(tr("收竿", "Reel in"), style = MaterialTheme.typography.titleMedium) }
            } else {
                Button(
                    onClick = vm::castLine,
                    enabled = f.left > 0,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).testTag("fishing-cast"),
                ) { Text(tr("拋竿", "Cast"), style = MaterialTheme.typography.titleMedium) }
            }
            SectionTitle(tr("釣魚圖鑑 ${f.log.size} / ${Fish.entries.size}", "Fish log ${f.log.size} / ${Fish.entries.size}"))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.xs), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                Fish.entries.forEach { fish ->
                    val n = f.log[fish]
                    AssistChip(onClick = {}, label = { Text(if (n != null) "${fish.label} ×$n" else "？？？") })
                }
            }
            OutlinedButton(onClick = vm::closeFishing, modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget).testTag("fishing-close")) { Text(tr("收工", "Done")) }
        }
    }
}

/** Today's island event: what happened, and 收下. */
@Composable
fun IslandEventDialog(vm: GameViewModel) {
    val today = LocalDate.now()
    val e = IslandEvent.on(today)
    AlertDialog(
        modifier = Modifier.buttonSounds().testTag("island-event"),
        onDismissRequest = { vm.islandEventOpen = false },
        title = { Text(e.title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                Text(e.text)
                if (e == IslandEvent.BOTTLE) Text(IslandEvent.note(today), style = MaterialTheme.typography.titleMedium)
                HelpText(tr("每天島上都會發生一件新鮮事，明天再來看看。", "Something new happens on the island every day. Come back tomorrow."))
            }
        },
        confirmButton = {
            Button(onClick = { vm.claimIslandEvent() }, enabled = !vm.islandEventClaimed, modifier = Modifier.testTag("claim-event")) {
                Text(if (vm.islandEventClaimed) tr("今天收過了", "Collected today") else tr("收下", "Take it"))
            }
        },
        dismissButton = { TextButton(onClick = { vm.islandEventOpen = false }) { Text(tr("關閉", "Close")) } },
    )
}

/** An islander up close: what they say today, their request, and their hearts. */
@Composable
fun IslanderSheet(vm: GameViewModel, who: Islander) {
    val i = vm.village.islanders.firstOrNull { it.who == who } ?: run {
        vm.islanderOpen = null
        return
    }
    androidx.compose.material3.ModalBottomSheet(
        modifier = Modifier.buttonSounds(),
        onDismissRequest = { vm.islanderOpen = null },
        sheetState = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            Modifier.fillMaxWidth().padding(start = Spacing.lg, end = Spacing.lg, bottom = Spacing.xl).testTag("islander-sheet"),
            verticalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                PixelArt(who.art, Modifier.size(56.dp))
                Spacer(Modifier.width(Spacing.md))
                Column(Modifier.weight(1f)) {
                    Text("${who.role}・${who.label}", style = MaterialTheme.typography.titleLarge)
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.testTag("islander-hearts")) {
                        repeat(Affection.MAX_HEARTS) { h ->
                            GlyphIcon(
                                Glyph.HEART, contentDescription = null, size = IconSize.sm,
                                tint = if (h < i.hearts) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.outlineVariant,
                            )
                        }
                    }
                }
            }
            AppCard {
                Text(tr("「${Affection.line(who, i.hearts, LocalDate.now())}」", "“${Affection.line(who, i.hearts, LocalDate.now())}”"), style = MaterialTheme.typography.bodyLarge)
            }
            Text(tr("今天的請求", "Today’s request"), style = MaterialTheme.typography.titleSmall)
            Text(
                i.request.type.title + if (!i.request.done) tr("（${i.request.shown}/${i.request.type.target}）", " (${i.request.shown}/${i.request.type.target})") else "",
                style = MaterialTheme.typography.bodyMedium,
            )
            when {
                i.claimed -> HelpText(tr("今天已經道謝過了", "Already thanked you today"))
                i.request.done -> Button(
                    onClick = { vm.claimIslander(who) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget).testTag("islander-claim"),
                ) { Text(tr("收下謝禮", "Accept the thanks")) }
                else -> HelpText(tr("完成後回來找我，會給你謝禮，也會更熟一點。", "Come back when it’s done for a thank-you, and we’ll get to know each other better."))
            }
            HelpText(
                Affection.toNext(i.requestsDone)?.let { tr("再完成 $it 個請求多一顆心", "$it more requests for another heart") }
                    ?: tr("已經是最好的朋友了", "Best of friends already"),
            )
            i.heartToClaim?.let { h ->
                Button(
                    onClick = { vm.claimAffection(who, h) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget).testTag("affection-claim"),
                ) { Text(tr("領取 $h 顆心的禮物", "Collect the $h-heart gift")) }
            }
            OutlinedButton(onClick = { vm.islanderOpen = null }, modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget)) { Text(tr("再見", "Bye")) }
        }
    }
}

/** 小燈 at the lighthouse: today's greeting and what to do next. */
@Composable
fun GuideSheet(vm: GameViewModel) {
    androidx.compose.material3.ModalBottomSheet(
        modifier = Modifier.buttonSounds(),
        onDismissRequest = { vm.guideOpen = false },
        sheetState = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            Modifier.fillMaxWidth().padding(start = Spacing.lg, end = Spacing.lg, bottom = Spacing.xl).testTag("guide-sheet"),
            verticalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                PixelArt(Guide.art, Modifier.size(56.dp))
                Spacer(Modifier.width(Spacing.md))
                Column(Modifier.weight(1f)) {
                    Text("${Guide.role}・${Guide.name}", style = MaterialTheme.typography.titleLarge)
                    HelpText(Guide.greeting(LocalDate.now()))
                }
            }
            Text(tr("接下來可以做的事", "Things to do next"), style = MaterialTheme.typography.titleSmall)
            vm.guideTips().forEachIndexed { n, (label, go) ->
                OutlinedButton(onClick = go, modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget).testTag("guide-tip-$n")) {
                    Text(label, modifier = Modifier.weight(1f))
                    Text("›")
                }
            }
            TextButton(
                onClick = { vm.guideOpen = false; vm.startTutorial(force = true) },
                modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget).testTag("guide-tutorial"),
            ) { Text(tr("重新走一遍新手教學", "Go through the tutorial again")) }
        }
    }
}
