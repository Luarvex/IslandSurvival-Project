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
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import com.islandsurvival.app.platform.Sfx
import com.islandsurvival.app.platform.Sounds
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.mutableStateOf
import androidx.compose.foundation.layout.Box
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

/** Each fish's colour, for the one on the line and the catch. */
internal fun fishColor(f: Fish): androidx.compose.ui.graphics.Color = when (f) {
    Fish.OLD_BOOT -> androidx.compose.ui.graphics.Color(0xFF7A5A3A)
    Fish.SARDINE -> androidx.compose.ui.graphics.Color(0xFF9DB4C8)
    Fish.MACKEREL -> androidx.compose.ui.graphics.Color(0xFF4F8FA8)
    Fish.CLOWNFISH -> androidx.compose.ui.graphics.Color(0xFFF2832B)
    Fish.SQUID -> androidx.compose.ui.graphics.Color(0xFFE8A6C8)
    Fish.PUFFER -> androidx.compose.ui.graphics.Color(0xFFE7C24A)
    Fish.TUNA -> androidx.compose.ui.graphics.Color(0xFF3A5C9E)
    Fish.GOLDEN_BREAM -> androidx.compose.ui.graphics.Color(0xFFFFC928)
    Fish.DIAMOND_CRAB -> androidx.compose.ui.graphics.Color(0xFF5FE3F0)
}

/** A little fish (body, tail, eye) facing left, centred on [c]. */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawFish(c: Offset, len: Float, color: androidx.compose.ui.graphics.Color) {
    val tail = androidx.compose.ui.graphics.Path().apply {
        moveTo(c.x + len * 0.3f, c.y)
        lineTo(c.x + len * 0.62f, c.y - len * 0.26f)
        lineTo(c.x + len * 0.62f, c.y + len * 0.26f)
        close()
    }
    drawPath(tail, color)
    drawOval(color, topLeft = Offset(c.x - len * 0.45f, c.y - len * 0.22f), size = androidx.compose.ui.geometry.Size(len * 0.8f, len * 0.44f))
    drawCircle(androidx.compose.ui.graphics.Color(0xFF1B1B1B), radius = len * 0.05f, center = Offset(c.x - len * 0.25f, c.y - len * 0.04f))
}

/**
 * 釣魚 (reworked in 0.80.2): hold to charge the cast and let go — further out, rarer fish; wait
 * for the float to go under and 收竿 in time; then reel it in by holding to lift the green zone
 * over the fish until the catch bar fills. Casts come from focus (a couple free a day); catches
 * pay coins and fill the fish log.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FishingSheet(vm: GameViewModel, f: GameViewModel.FishingUi) {
    androidx.compose.material3.ModalBottomSheet(
        modifier = Modifier.buttonSounds(),
        onDismissRequest = vm::closeFishing,
        sheetState = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true),
        // Tapping fast mustn't drag the sheet away.
        sheetGesturesEnabled = !f.fighting && !f.inWater,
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

            // 0.81.5: the tutorial's practice cast.
            if (f.practice || vm.tutorialFishDone) {
                Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = MaterialTheme.shapes.medium, modifier = Modifier.testTag("fishing-tutorial")) {
                    Row(Modifier.padding(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                        PixelArt(com.islandsurvival.app.domain.Guide.art, Modifier.size(32.dp))
                        Spacer(Modifier.width(Spacing.sm))
                        Text(
                            if (f.practice) tr("練習拋竿：不會用掉今天的次數。按「拋竿」把線拋出去，浮標沉下去就收竿！", "Practice cast: it doesn’t use today’s casts. Tap “Cast”, then strike when the float goes under!")
                            else tr("做得好！按下面的「收工」回到教學。", "Well done! Tap “Done” below to go back to the tour."),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                }
            }

            // ---- The clock of this cast: waiting for a bite, then reeling in.
            var elapsed by remember(f.cast) { mutableLongStateOf(0L) }
            var frame by remember { mutableLongStateOf(0L) }
            val fight = remember(f.cast, f.fighting) {
                if (f.fighting && f.fish != null) com.islandsurvival.app.domain.FishFight(f.fish, kotlin.random.Random(f.seed)) else null
            }
            if (f.inWater) {
                LaunchedEffect(f.cast) {
                    val start = withFrameNanos { it }
                    while (true) {
                        withFrameNanos { now -> elapsed = (now - start) / 1_000_000 }
                        // Nobody pulled: the fish took the bait and left.
                        if (elapsed > f.biteMs + (f.fish?.windowMs ?: 0) + 1_200) {
                            vm.hookFish(elapsed)
                            break
                        }
                    }
                }
            }
            if (fight != null) {
                LaunchedEffect(fight) {
                    var last = withFrameNanos { it }
                    var wasStruggling = false
                    while (fight.result == null) {
                        withFrameNanos { now ->
                            fight.step((now - last) / 1_000_000)
                            last = now
                            frame = now
                        }
                        if (fight.struggling && !wasStruggling) Sounds.play(Sfx.ERROR)
                        wasStruggling = fight.struggling
                    }
                    vm.endFight(fight.result == CatchResult.CAUGHT)
                }
            }
            val biting = f.inWater && elapsed >= f.biteMs && elapsed <= f.biteMs + (f.fish?.windowMs ?: 0)

            // ---- The scene.
            val sky = MaterialTheme.colorScheme.surfaceContainerHigh
            val ink = MaterialTheme.colorScheme.onSurface
            val red = MaterialTheme.colorScheme.error
            Box(Modifier.fillMaxWidth().height(190.dp)) {
                Canvas(Modifier.fillMaxSize().testTag("fishing-water")) {
                    @Suppress("UNUSED_EXPRESSION") frame // redraw every fight frame
                    val w = size.width
                    val h = size.height
                    val u = 1.dp.toPx()
                    val sea = h * 0.42f
                    drawRect(sky)
                    drawRect(IslandColors.OceanDeep, topLeft = Offset(0f, sea), size = androidx.compose.ui.geometry.Size(w, h - sea))
                    // Waves.
                    val t = (elapsed + frame / 1_000_000L) / 600f
                    for (row in 0..3) {
                        val y = sea + (h - sea) * (0.15f + row * 0.22f)
                        var x = (row * 37f + t * 12f) % 60f - 60f
                        while (x < w) {
                            drawLine(androidx.compose.ui.graphics.Color.White.copy(alpha = 0.18f), Offset(x, y), Offset(x + 18f, y), strokeWidth = 3f)
                            x += 60f
                        }
                    }
                    // The dock and the rod.
                    val dockW = w * 0.2f
                    drawRect(androidx.compose.ui.graphics.Color(0xFF8B5A2B), topLeft = Offset(0f, sea - h * 0.06f), size = androidx.compose.ui.geometry.Size(dockW, h * 0.07f))
                    for (px in 0..2) drawRect(androidx.compose.ui.graphics.Color(0xFF5E3A17), topLeft = Offset(dockW * (0.15f + px * 0.32f), sea), size = androidx.compose.ui.geometry.Size(6 * u, h * 0.2f))
                    val tip = Offset(dockW * 1.05f, h * 0.1f)
                    drawLine(androidx.compose.ui.graphics.Color(0xFF5E3A17), Offset(dockW * 0.6f, sea - h * 0.12f), tip, strokeWidth = 5f)
                    val farX = w * 0.68f
                    when {
                        f.inWater -> {
                            val bob = if (biting) sea + h * 0.14f else sea + kotlin.math.sin(elapsed / 220f) * 3f
                            drawLine(ink, tip, Offset(farX, bob), strokeWidth = 2f)
                            val ring = (elapsed % 1_200) / 1_200f
                            drawCircle(androidx.compose.ui.graphics.Color.White.copy(alpha = 0.5f * (1 - ring)), radius = 10f + ring * 26f, center = Offset(farX, sea + 3f),
                                style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2f))
                            if (biting) {
                                for (i in 0..5) {
                                    val a = i * Math.PI / 5
                                    drawCircle(androidx.compose.ui.graphics.Color.White, radius = 4f,
                                        center = Offset(farX + kotlin.math.cos(a).toFloat() * 22f, sea - kotlin.math.sin(a).toFloat() * 16f))
                                }
                            }
                            drawCircle(red, radius = 6 * u, center = Offset(farX, bob))
                            drawCircle(androidx.compose.ui.graphics.Color.White, radius = 6 * u, center = Offset(farX, bob),
                                style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.5f * u))
                        }
                        fight != null && f.fish != null -> {
                            // The fish comes in toward the dock as the catch bar fills; it thrashes
                            // (and splashes) while struggling.
                            val fx = farX - (farX - dockW * 1.2f) * fight.progress
                            val shake = when {
                                fight.struggling -> kotlin.math.sin(frame / 15_000_000f) * 6f * u
                                fight.warning -> kotlin.math.sin(frame / 40_000_000f) * 3f * u // shaking its head first
                                else -> 0f
                            }
                            val fy = sea + (h - sea) * 0.45f + shake
                            drawLine(if (fight.tension > 0.6f) red else ink, tip, Offset(fx, fy), strokeWidth = (2f + 3f * fight.tension) * u / 2f)
                            drawFish(Offset(fx + shake, fy), 30 * u, fishColor(f.fish))
                            if (fight.struggling) {
                                for (i in 0..4) {
                                    val a = i * Math.PI / 4
                                    drawCircle(androidx.compose.ui.graphics.Color.White, radius = 3 * u,
                                        center = Offset(fx + kotlin.math.cos(a).toFloat() * 20 * u, sea - kotlin.math.sin(a).toFloat() * 10 * u))
                                }
                            }
                        }
                        f.caught != null -> drawFish(Offset(w * 0.55f, h * 0.25f), 44 * u, fishColor(f.caught))
                    }
                }
                if (biting || fight?.struggling == true || fight?.warning == true) {
                    Text(
                        "!",
                        style = MaterialTheme.typography.displaySmall,
                        color = if (fight?.warning == true) WARN else red,
                        modifier = Modifier.align(Alignment.TopCenter).padding(top = Spacing.sm),
                    )
                }
            }
            // The two bars while reeling: how close it is, and how tight the line is.
            if (fight != null) {
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs), modifier = Modifier.testTag("fishing-meters")) {
                    @Suppress("UNUSED_EXPRESSION") frame
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(tr("收線", "Reel"), style = MaterialTheme.typography.labelMedium, modifier = Modifier.width(48.dp))
                        androidx.compose.material3.LinearProgressIndicator(progress = { fight.progress }, modifier = Modifier.weight(1f).height(10.dp))
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(tr("拉力", "Strain"), style = MaterialTheme.typography.labelMedium, modifier = Modifier.width(48.dp))
                        androidx.compose.material3.LinearProgressIndicator(
                            progress = { fight.tension },
                            color = red,
                            modifier = Modifier.weight(1f).height(10.dp),
                        )
                    }
                }
            }
            Text(
                when {
                    biting -> tr("咬餌了！快收竿！", "A bite! Strike!")
                    f.inWater -> tr("等魚上鉤……浮標沉下去就收竿", "Waiting… strike when the float goes under")
                    fight != null && fight.struggling -> tr("魚在掙扎！先停手，別把線拉斷", "It’s fighting! Stop, or the line snaps")
                    fight != null && fight.warning -> tr("牠在甩頭，快要掙扎了，準備停手！", "It’s shaking its head: get ready to stop!")
                    fight != null -> tr("上鉤了！連續點「收線」把牠拉上來", "Hooked! Keep tapping “Reel in”")
                    f.result == CatchResult.CAUGHT && f.caught != null ->
                        tr("釣到${f.caught.label}！", "Caught a ${f.caught.label}!") + tr("金幣 +${f.coins}", " Coins +${f.coins}") +
                            if (f.caught.diamonds > 0) tr("、鑽石 +${f.caught.diamonds}", ", diamonds +${f.caught.diamonds}") else ""
                    f.result == CatchResult.TOO_EARLY -> tr("太早收竿，魚嚇跑了", "Too early. The fish got scared off")
                    f.result == CatchResult.TOO_LATE -> tr("太慢了，魚把餌吃掉溜走了", "Too slow. It took the bait and swam off")
                    f.result == CatchResult.ESCAPED -> tr("線斷了，魚逃走了……下次掙扎時先停手！", "The line snapped… next time, stop while it fights!")
                    else -> tr("拋竿後等浮標沉下去收竿，再連續點收線；魚甩頭（按鈕變橘色）就準備停手，掙扎（變紅色）時別點。", "Cast, strike when the float dips, then tap to reel in. When it shakes its head (orange), get ready; while it fights (red), stop.")
                },
                style = if (biting || f.fighting) MaterialTheme.typography.titleLarge else MaterialTheme.typography.bodyLarge,
                color = when {
                    fight?.struggling == true -> red
                    fight?.warning == true -> WARN
                    biting || f.fighting -> MaterialTheme.colorScheme.primary
                    else -> MaterialTheme.colorScheme.onSurface
                },
                modifier = Modifier.testTag("fishing-status"),
            )

            // ---- One big button: 拋竿, then 收竿！, then 收線 (tap, tap, tap).
            when {
                fight != null -> Button(
                    onClick = { fight.tap(); frame++ },
                    colors = when {
                        fight.struggling -> androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = red)
                        fight.warning -> androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = WARN)
                        else -> androidx.compose.material3.ButtonDefaults.buttonColors()
                    },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp).testTag("fishing-reel"),
                ) {
                    Text(
                        when {
                            fight.struggling -> tr("等一下！", "Wait!")
                            fight.warning -> tr("小心……", "Careful…")
                            else -> tr("收線！", "Reel in!")
                        },
                        style = MaterialTheme.typography.titleLarge,
                    )
                }
                f.inWater -> Button(
                    onClick = { vm.hookFish(elapsed) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp).testTag("fishing-pull"),
                ) { Text(tr("收竿！", "Strike!"), style = MaterialTheme.typography.titleLarge) }
                else -> Button(
                    onClick = { vm.castLine() },
                    enabled = f.left > 0 || f.practice,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp).testTag("fishing-cast"),
                ) {
                    Text(
                        when {
                            f.practice -> tr("拋竿（練習）", "Cast (practice)")
                            f.left > 0 -> tr("拋竿", "Cast")
                            else -> tr("今天的魚餌用完了", "Out of bait today")
                        },
                        style = MaterialTheme.typography.titleLarge,
                    )
                }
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

/** 0.81.3: the fish is about to struggle (orange before the red). */
private val WARN = androidx.compose.ui.graphics.Color(0xFFF59E0B)
