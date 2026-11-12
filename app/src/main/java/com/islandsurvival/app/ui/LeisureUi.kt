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
        // Holding to reel mustn't drag the sheet away.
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

            // ---- The clock of this cast: charging, waiting for a bite, reeling.
            var charging by remember { mutableStateOf(false) }
            var heldMs by remember { mutableLongStateOf(0L) }
            var elapsed by remember(f.cast) { mutableLongStateOf(0L) }
            var holding by remember { mutableStateOf(false) }
            var frame by remember { mutableLongStateOf(0L) }
            val fight = remember(f.cast, f.fighting) {
                if (f.fighting && f.fish != null) com.islandsurvival.app.domain.FishFight(f.fish, kotlin.random.Random(f.seed)) else null
            }
            if (charging) {
                LaunchedEffect(Unit) {
                    val start = withFrameNanos { it }
                    while (true) withFrameNanos { now -> heldMs = (now - start) / 1_000_000 }
                }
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
                    while (fight.result == null) {
                        withFrameNanos { now ->
                            fight.step((now - last) / 1_000_000, holding)
                            last = now
                            frame = now
                        }
                    }
                    vm.endFight(fight.result == CatchResult.CAUGHT)
                }
            }
            val biting = f.inWater && elapsed >= f.biteMs && elapsed <= f.biteMs + (f.fish?.windowMs ?: 0)
            val power = if (charging) FishingRules.power(heldMs) else f.power

            // ---- The scene.
            val sky = MaterialTheme.colorScheme.surfaceContainerHigh
            val ink = MaterialTheme.colorScheme.onSurface
            val red = MaterialTheme.colorScheme.error
            val zoneColor = androidx.compose.ui.graphics.Color(0xFF5BD16B)
            val gold = androidx.compose.ui.graphics.Color(0xFFFFC928)
            Box(Modifier.fillMaxWidth().height(200.dp)) {
                Canvas(Modifier.fillMaxSize().testTag("fishing-water")) {
                    @Suppress("UNUSED_EXPRESSION") frame // redraw every fight frame
                    val w = size.width
                    val h = size.height
                    val u = 1.dp.toPx()
                    val sea = h * 0.42f
                    drawRect(sky)
                    drawRect(IslandColors.OceanDeep, topLeft = Offset(0f, sea), size = androidx.compose.ui.geometry.Size(w, h - sea))
                    // Waves.
                    val t = (elapsed + heldMs) / 600f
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
                    for (px in 0..2) drawRect(androidx.compose.ui.graphics.Color(0xFF5E3A17), topLeft = Offset(dockW * (0.15f + px * 0.32f), sea), size = androidx.compose.ui.geometry.Size(6f, h * 0.2f))
                    val tip = Offset(dockW * 1.05f, h * 0.1f)
                    drawLine(androidx.compose.ui.graphics.Color(0xFF5E3A17), Offset(dockW * 0.6f, sea - h * 0.12f), tip, strokeWidth = 5f)
                    val farX = dockW + 30f + power * (w * 0.62f - dockW - 30f) + w * 0.12f
                    when {
                        charging -> {
                            // Where it would land: a dotted arc and a marker on the water.
                            for (i in 1..12) {
                                val k = i / 12f
                                val x = tip.x + (farX - tip.x) * k
                                val y = tip.y + (sea - tip.y) * k - kotlin.math.sin(k * Math.PI).toFloat() * h * 0.12f
                                drawCircle(ink.copy(alpha = 0.5f), radius = 2 * u, center = Offset(x, y))
                            }
                            drawCircle(red.copy(alpha = 0.6f), radius = 7 * u, center = Offset(farX, sea + 2 * u), style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2 * u))
                        }
                        f.inWater -> {
                            val bob = if (biting) sea + h * 0.14f else sea + kotlin.math.sin(elapsed / 220f) * 3f
                            drawLine(ink, tip, Offset(farX, bob), strokeWidth = 2f)
                            // Ripples while waiting, a splash when it bites.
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
                            // The fish comes in toward the dock as the catch bar fills; it dives and
                            // rises with the fight.
                            val fx = farX - (farX - dockW * 1.2f) * fight.progress
                            val fy = sea + (h - sea) * (0.85f - 0.7f * fight.fishAt)
                            val shake = if (fight.inZone) 0f else kotlin.math.sin(frame / 20_000_000f) * 4f
                            drawLine(ink, tip, Offset(fx, fy), strokeWidth = if (fight.inZone) 3f else 2f)
                            drawFish(Offset(fx + shake * u, fy), 30 * u, fishColor(f.fish))
                            if (!fight.inZone) drawCircle(androidx.compose.ui.graphics.Color.White.copy(alpha = 0.6f), radius = 12 * u, center = Offset(fx, sea + 2 * u),
                                style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2f))
                            // The reel meter on the right: the fish, the green zone, the catch bar.
                            val top = h * 0.06f
                            val bar = h * 0.88f
                            val mw = 28 * u
                            val pw = 10 * u
                            val mx = w - mw - pw - 14 * u
                            val frame = androidx.compose.ui.graphics.Color(0xFF0A2236)
                            drawRoundRect(frame, topLeft = Offset(mx - 3 * u, top - 3 * u), size = androidx.compose.ui.geometry.Size(mw + pw + 12 * u, bar + 6 * u),
                                cornerRadius = androidx.compose.ui.geometry.CornerRadius(8 * u))
                            drawRoundRect(androidx.compose.ui.graphics.Color(0xFF1D4A6E), topLeft = Offset(mx, top), size = androidx.compose.ui.geometry.Size(mw, bar),
                                cornerRadius = androidx.compose.ui.geometry.CornerRadius(6 * u))
                            val zTop = top + bar * (1 - fight.zone - fight.zoneSize)
                            drawRoundRect(zoneColor.copy(alpha = if (fight.inZone) 0.95f else 0.6f), topLeft = Offset(mx + 2 * u, zTop),
                                size = androidx.compose.ui.geometry.Size(mw - 4 * u, bar * fight.zoneSize), cornerRadius = androidx.compose.ui.geometry.CornerRadius(5 * u))
                            drawFish(Offset(mx + mw / 2, top + bar * (1 - fight.fishAt)), 22 * u, fishColor(f.fish))
                            val px = mx + mw + 5 * u
                            drawRoundRect(androidx.compose.ui.graphics.Color(0xFF1D4A6E), topLeft = Offset(px, top), size = androidx.compose.ui.geometry.Size(pw, bar),
                                cornerRadius = androidx.compose.ui.geometry.CornerRadius(5 * u))
                            drawRoundRect(if (fight.progress > 0.75f) gold else zoneColor, topLeft = Offset(px, top + bar * (1 - fight.progress)),
                                size = androidx.compose.ui.geometry.Size(pw, bar * fight.progress), cornerRadius = androidx.compose.ui.geometry.CornerRadius(5 * u))
                        }
                        f.caught != null -> drawFish(Offset(w * 0.55f, h * 0.25f), 44 * u, fishColor(f.caught))
                    }
                }
                if (biting) {
                    Text(
                        "!",
                        style = MaterialTheme.typography.displaySmall,
                        color = red,
                        modifier = Modifier.align(Alignment.TopCenter).padding(top = Spacing.sm),
                    )
                }
            }
            if (charging) {
                // The power meter while holding.
                androidx.compose.material3.LinearProgressIndicator(
                    progress = { power },
                    modifier = Modifier.fillMaxWidth().height(10.dp).testTag("fishing-power"),
                )
            }
            Text(
                when {
                    charging -> tr("放開就拋竿！拋得越遠，越容易遇到稀有的魚", "Let go to cast! Further out, rarer fish")
                    biting -> tr("咬餌了！快收竿！", "A bite! Reel it in!")
                    f.inWater -> tr("等魚上鉤……浮標沉下去就收竿", "Waiting… pull when the float goes under")
                    f.fighting && fight != null -> if (fight.inZone) tr("上鉤了！穩住，讓魚待在綠色框裡", "Hooked! Keep the fish in the green zone")
                    else tr("魚跑出綠框了！按住往上、放開往下", "It’s slipping! Hold to go up, let go to drop")
                    f.result == CatchResult.CAUGHT && f.caught != null ->
                        tr("釣到${f.caught.label}！", "Caught a ${f.caught.label}!") + tr("金幣 +${f.coins}", " Coins +${f.coins}") +
                            if (f.caught.diamonds > 0) tr("、鑽石 +${f.caught.diamonds}", ", diamonds +${f.caught.diamonds}") else ""
                    f.result == CatchResult.TOO_EARLY -> tr("太早收竿，魚嚇跑了", "Too early. The fish got scared off")
                    f.result == CatchResult.TOO_LATE -> tr("太慢了，魚把餌吃掉溜走了", "Too slow. It took the bait and swam off")
                    f.result == CatchResult.ESCAPED -> tr("線一鬆，魚逃走了……再試一次！", "The line went slack and it got away… try again!")
                    else -> tr("按住下面的按鈕蓄力，放開就拋竿。", "Hold the button below to charge, let go to cast.")
                },
                style = if (biting || f.fighting) MaterialTheme.typography.titleLarge else MaterialTheme.typography.bodyLarge,
                color = if (biting || f.fighting) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.testTag("fishing-status"),
            )

            // ---- The one big button: hold to cast, tap to hook, hold to reel.
            val castEnabled = f.left > 0
            val pressColor = MaterialTheme.colorScheme.primary
            when {
                f.fighting -> HoldButton(
                    label = if (holding) tr("收線中……", "Reeling…") else tr("按住收線", "Hold to reel"),
                    color = pressColor,
                    pressed = holding,
                    tag = "fishing-reel",
                    onPress = { holding = true },
                    onRelease = { holding = false },
                )
                f.inWater -> Button(
                    onClick = { vm.hookFish(elapsed) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp).testTag("fishing-pull"),
                ) { Text(tr("收竿！", "Strike!"), style = MaterialTheme.typography.titleLarge) }
                else -> HoldButton(
                    label = when {
                        !castEnabled -> tr("今天的魚餌用完了", "Out of bait today")
                        charging -> tr("放開拋竿", "Let go to cast")
                        else -> tr("按住蓄力・放開拋竿", "Hold to charge · let go to cast")
                    },
                    color = if (castEnabled) pressColor else MaterialTheme.colorScheme.outline,
                    pressed = charging,
                    tag = "fishing-cast",
                    onPress = {
                        if (castEnabled) { heldMs = 0; charging = true } else vm.castLine(0f)
                    },
                    onRelease = {
                        if (charging) {
                            charging = false
                            vm.castLine(FishingRules.power(heldMs))
                        }
                    },
                )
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

/** A big button that does something while held: [onPress] on touch, [onRelease] on letting go. */
@Composable
private fun HoldButton(label: String, color: androidx.compose.ui.graphics.Color, pressed: Boolean, tag: String, onPress: () -> Unit, onRelease: () -> Unit) {
    val press by androidx.compose.runtime.rememberUpdatedState(onPress)
    val release by androidx.compose.runtime.rememberUpdatedState(onRelease)
    androidx.compose.material3.Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = if (pressed) color.copy(alpha = 0.75f) else color,
        contentColor = MaterialTheme.colorScheme.onPrimary,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .testTag(tag)
            .buttonRole(label)
            .pointerInput(Unit) {
                detectTapGestures(onPress = {
                    press()
                    tryAwaitRelease()
                    release()
                })
            },
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(Spacing.md)) {
            Text(label, style = MaterialTheme.typography.titleLarge)
        }
    }
}

/** Reads as a button to TalkBack; a plain tap presses and lets go at once. */
private fun Modifier.buttonRole(label: String): Modifier =
    this.then(Modifier.semantics { role = Role.Button; contentDescription = label })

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
