package com.islandsurvival.app.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.islandsurvival.app.domain.EventPlay
import com.islandsurvival.app.domain.EventReward
import com.islandsurvival.app.domain.HoldGauge
import com.islandsurvival.app.domain.IslandEvent
import com.islandsurvival.app.domain.LevelScale
import com.islandsurvival.app.domain.Progression
import com.islandsurvival.app.domain.tr
import com.islandsurvival.app.platform.Sfx
import com.islandsurvival.app.platform.Sounds
import java.time.LocalDate
import kotlin.random.Random

/**
 * 今日事件 (0.80.5): a card with the day's scene and something to do — tap, pick one of
 * three, or catch what pops up — then what it gave. Played once a day.
 */
@Composable
fun IslandEventDialog(vm: GameViewModel) {
    val today = LocalDate.now()
    val e = vm.todayEvent()
    val level = vm.player.value?.let { Progression.levelFor(it.xp) } ?: 1
    val reward = vm.islandEventReward
    val done = reward != null
    Dialog(onDismissRequest = vm::closeIslandEvent, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.padding(Spacing.lg).widthIn(max = 440.dp).testTag("island-event").buttonSounds(),
        ) {
            Column(Modifier.padding(Spacing.lg), verticalArrangement = Arrangement.spacedBy(Spacing.md), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(tr("今日事件", "Today on the island"), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                Text(e.title, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
                Text(e.text, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
                if (e == IslandEvent.BOTTLE && done) {
                    Text(IslandEvent.note(today), style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center, modifier = Modifier.testTag("event-note"))
                }
                // TAP stays up once paid, so it shows whether the taps were made in time.
                if (!done || e.play == EventPlay.TAP) {
                    if (!done) HelpText(e.action)
                    when (e.play) {
                        EventPlay.TAP -> TapPlay(vm, e)
                        EventPlay.PICK -> PickPlay(vm, e, today, level)
                        EventPlay.COLLECT -> CollectPlay(vm, e)
                        EventPlay.HOLD -> HoldPlay(vm, e)
                        EventPlay.MEMORY -> MemoryPlay(vm, e)
                        EventPlay.SEQUENCE -> SequencePlay(vm, e)
                    }
                }
                if (e.play == EventPlay.PICK && vm.islandEventPick != null) PickReveal(e, today, level, vm.islandEventPick)
                if (reward != null) {
                    Text(
                        tr("獲得 ${reward.label()}！", "You got ${reward.label()}!"),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.primary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.testTag("event-reward"),
                    )
                    if (reward.item != null) HelpText(tr("道具已經放進背包。", "The item is in your bag."))
                }
                if (done) {
                    vm.nextEventMinute?.let { m ->
                        HelpText(tr("下一個事件約 ${com.islandsurvival.app.domain.EventSchedule.clock(m)} 出現", "The next one turns up around ${com.islandsurvival.app.domain.EventSchedule.clock(m)}"))
                    }
                    Button(onClick = vm::closeIslandEvent, modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget).testTag("event-ok")) {
                        Text(tr("收下", "Collect"))
                    }
                } else {
                    TextButton(onClick = vm::closeIslandEvent, modifier = Modifier.testTag("event-later")) { Text(tr("等一下再來", "Later")) }
                }
            }
        }
    }
}

/** The day's picture, round. */
@Composable
private fun EventArt(e: IslandEvent, size: androidx.compose.ui.unit.Dp, modifier: Modifier = Modifier) {
    Box(
        modifier.size(size).clip(CircleShape).background(MaterialTheme.colorScheme.tertiaryContainer),
        contentAlignment = Alignment.Center,
    ) { SpriteIcon(e.art, Modifier.size(size * 0.78f)) }
}

/** TAP: the picture is a big button; it bounces with each tap and the dots fill. */
@Composable
private fun TapPlay(vm: GameViewModel, e: IslandEvent) {
    var taps by remember { mutableIntStateOf(0) }
    // 0.81.2: the clock starts on the first tap; [IslandEvent.TAP_MS] to make them all.
    var started by remember { mutableStateOf(false) }
    var elapsed by remember { mutableLongStateOf(0L) }
    var timeUp by remember { mutableStateOf(false) }
    val over = taps >= e.taps || timeUp
    val bounce by animateFloatAsState(if (taps % 2 == 1) 1.12f else 1f, spring(dampingRatio = 0.35f), label = "tap")
    LaunchedEffect(started) {
        if (!started) return@LaunchedEffect
        val start = withFrameNanos { it }
        while (taps < e.taps && elapsed < IslandEvent.TAP_MS) {
            withFrameNanos { now -> elapsed = (now - start) / 1_000_000 }
        }
        if (taps < e.taps) {
            timeUp = true
            Sounds.play(Sfx.ERROR)
            vm.claimIslandEvent(taps)
        }
    }
    EventArt(
        e, 128.dp,
        Modifier
            .scale(bounce)
            .clickable(enabled = !over) {
                if (taps >= e.taps || timeUp) return@clickable
                taps++
                Sounds.play(Sfx.TAP)
                if (!started) started = true
                vm.eventProgress(taps)
                if (taps >= e.taps) vm.claimIslandEvent(taps)
            }
            .testTag("event-tap"),
    )
    // How far along, and the time left.
    LinearProgressIndicator(
        progress = { taps.toFloat() / e.taps },
        modifier = Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(5.dp)),
    )
    val left = (IslandEvent.TAP_MS - elapsed).coerceAtLeast(0L)
    LinearProgressIndicator(
        progress = { left.toFloat() / IslandEvent.TAP_MS },
        color = if (left < 2_000L) MaterialTheme.colorScheme.error else androidx.compose.ui.graphics.Color(0xFF4CAF50),
        trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
        modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)).testTag("event-tap-clock"),
    )
    Text(
        when {
            taps >= e.taps -> tr("成功了！", "Done!")
            timeUp -> tr("時間到！點了 $taps / ${e.taps} 下", "Time’s up! $taps / ${e.taps} taps")
            !started -> tr("點一下就開始計時（${IslandEvent.TAP_MS / 1000} 秒）", "The clock starts on your first tap (${IslandEvent.TAP_MS / 1000} s)")
            else -> tr("再 ${e.taps - taps} 下！剩 ${"%.1f".format(left / 1000f)} 秒", "${e.taps - taps} more! ${"%.1f".format(left / 1000f)} s left")
        },
        style = MaterialTheme.typography.titleMedium,
        textAlign = TextAlign.Center,
    )
}

/** PICK: three cards face down. */
@Composable
private fun PickPlay(vm: GameViewModel, e: IslandEvent, today: LocalDate, level: Int) {
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), modifier = Modifier.fillMaxWidth()) {
        repeat(3) { i ->
            Surface(
                onClick = { vm.claimIslandEvent(i) },
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.tertiaryContainer,
                modifier = Modifier.weight(1f).height(120.dp).testTag("event-pick-$i"),
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    SpriteIcon(e.art, Modifier.size(48.dp))
                    Text("？", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onTertiaryContainer)
                }
            }
        }
    }
}

/** PICK, after: every card turned over, the chosen one marked. */
@Composable
private fun PickReveal(e: IslandEvent, today: LocalDate, level: Int, picked: Int?) {
    val prizes = e.prizesOn(today)
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), modifier = Modifier.fillMaxWidth()) {
        prizes.forEachIndexed { i, r ->
            val mine = i == picked
            Surface(
                shape = MaterialTheme.shapes.large,
                color = if (mine) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHighest,
                modifier = Modifier
                    .weight(1f)
                    .height(120.dp)
                    .then(if (mine) Modifier.border(3.dp, MaterialTheme.colorScheme.primary, MaterialTheme.shapes.large) else Modifier)
                    .testTag("event-revealed-$i"),
            ) {
                Column(Modifier.padding(Spacing.xs), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    BadgeIcon(rewardBadge(r), contentDescription = null, size = 36.dp)
                    Text(r.scaled(level).label(), style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center, maxLines = 2)
                    if (mine) Text(tr("你選的", "Yours"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }
}

private fun rewardBadge(r: EventReward): Badge = when {
    r.diamonds > 0 -> Badge.DIAMOND
    r.flags > 0 -> Badge.FLAG
    r.item != null -> itemBadge(r.item)
    else -> Badge.COIN
}

/** COLLECT: things pop up around a patch of beach or sky for a few seconds; tap to catch them. */
@Composable
private fun CollectPlay(vm: GameViewModel, e: IslandEvent) {
    data class Pop(val id: Int, val x: Float, val y: Float, val born: Long)
    var started by remember { mutableStateOf(false) }
    var elapsed by remember { mutableLongStateOf(0L) }
    var caught by remember { mutableIntStateOf(0) }
    val pops = remember { mutableStateListOf<Pop>() }
    var finished by remember { mutableStateOf(false) }
    // Closed mid-round: it counts as it stands (the view model claims it).
    LaunchedEffect(started, caught) { if (started && !finished) vm.eventProgress(caught) }
    if (started) {
        LaunchedEffect(Unit) {
            val rnd = Random(System.nanoTime())
            val start = withFrameNanos { it }
            var nextSpawn = 0L
            var id = 0
            while (elapsed < IslandEvent.COLLECT_MS) {
                withFrameNanos { now -> elapsed = (now - start) / 1_000_000 }
                pops.removeAll { elapsed - it.born > LIFE_MS }
                if (elapsed >= nextSpawn) {
                    pops += Pop(id++, 0.08f + rnd.nextFloat() * 0.84f, 0.1f + rnd.nextFloat() * 0.8f, elapsed)
                    nextSpawn = elapsed + 380 + rnd.nextLong(300)
                }
            }
            pops.clear()
            finished = true
            vm.claimIslandEvent(caught)
        }
    }
    val sky = e == IslandEvent.METEOR || e == IslandEvent.FESTIVAL
    BoxWithConstraints(
        Modifier
            .fillMaxWidth()
            .height(220.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(if (sky) androidx.compose.ui.graphics.Color(0xFF14284B) else androidx.compose.ui.graphics.Color(0xFFF1D9A0))
            .testTag("event-field"),
    ) {
        val w = maxWidth
        val h = maxHeight
        pops.forEach { p ->
            val age = (elapsed - p.born).coerceAtLeast(0)
            // Grows in, then shrinks away near the end of its life.
            val s = when {
                age < 150 -> age / 150f
                age > LIFE_MS - 200 -> ((LIFE_MS - age) / 200f).coerceAtLeast(0f)
                else -> 1f
            }
            Box(
                Modifier
                    .offset(x = w * p.x - 28.dp, y = h * p.y - 28.dp)
                    .size(56.dp)
                    .scale(s)
                    .clip(CircleShape)
                    .clickable {
                        if (pops.remove(p)) {
                            caught++
                            Sounds.play(Sfx.COIN)
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                // A bright star reads better than the sprite on the night sky.
                if (e == IslandEvent.METEOR) BadgeIcon(Badge.STAR, contentDescription = null, size = 44.dp) else SpriteIcon(e.art, Modifier.size(48.dp))
            }
        }
        if (!started) {
            Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                EventArt(e, 72.dp)
                Button(onClick = { started = true }, modifier = Modifier.heightIn(min = TouchTarget).testTag("event-start")) {
                    Text(tr("開始！（${IslandEvent.COLLECT_MS / 1000} 秒）", "Start! (${IslandEvent.COLLECT_MS / 1000}s)"))
                }
            }
        }
        Surface(
            shape = RoundedCornerShape(50),
            color = androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.45f),
            modifier = Modifier.align(Alignment.TopEnd).padding(Spacing.sm),
        ) {
            Text(
                tr("已接住 $caught", "Caught $caught"),
                style = MaterialTheme.typography.labelLarge,
                color = androidx.compose.ui.graphics.Color.White,
                modifier = Modifier.padding(horizontal = Spacing.sm, vertical = 2.dp).testTag("event-caught"),
            )
        }
    }
    LinearProgressIndicator(
        progress = { 1f - (elapsed.toFloat() / IslandEvent.COLLECT_MS).coerceIn(0f, 1f) },
        modifier = Modifier.fillMaxWidth(),
    )
    HelpText(
        tr("每接住一個 +${LevelScale.coins(e.perCatch, vm.player.value?.let { Progression.levelFor(it.xp) } ?: 1)} 金幣，接到 ${e.bonusAt} 個再加 ${e.bonus.label()}",
            "+${LevelScale.coins(e.perCatch, vm.player.value?.let { Progression.levelFor(it.xp) } ?: 1)} coins each; ${e.bonusAt}+ also gives ${e.bonus.label()}"),
    )
}

/**
 * HOLD (0.81.1): press and hold the big button to charge the power gauge, let go inside the
 * green band. Too early is too weak; holding until it's full overshoots. Three throws, each
 * faster, with a narrower band somewhere new. Frames only run while the button is held.
 */
@Composable
private fun HoldPlay(vm: GameViewModel, e: IslandEvent) {
    val rounds = IslandEvent.ROUNDS
    val bands = remember { val rnd = Random.Default; List(rounds) { HoldGauge.bandStart(it, rnd) } }
    var round by remember { mutableIntStateOf(0) }
    var hits by remember { mutableIntStateOf(0) }
    var fill by remember { mutableStateOf(0f) }
    var holding by remember { mutableStateOf(false) }
    // 0: not yet, 1: hit, 2: too weak, 3: overshot.
    var last by remember { mutableIntStateOf(0) }
    val shown = minOf(round, rounds - 1)
    val level = fill
    fun judge(over: Boolean) {
        if (round >= rounds) return
        holding = false
        val hit = !over && HoldGauge.hit(fill, bands[round], round)
        last = when { hit -> 1; over -> 3; else -> 2 }
        if (hit) { hits++; Sounds.play(Sfx.COIN) } else Sounds.play(Sfx.ERROR)
        round++
        vm.eventProgress(hits)
        if (round >= rounds) vm.claimIslandEvent(hits)
    }
    LaunchedEffect(holding) {
        if (!holding) return@LaunchedEffect
        val start = withFrameNanos { it }
        while (holding) {
            withFrameNanos { now -> fill = HoldGauge.level((now - start) / 1_000_000, round) }
            if (holding && fill >= 1f) judge(over = true)
        }
    }
    val green = androidx.compose.ui.graphics.Color(0xFF5BD16B)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.lg)) {
        EventArt(e, 88.dp)
        // The power gauge: fills from the bottom; the band is the sweet spot.
        BoxWithConstraints(
            Modifier.size(width = 44.dp, height = 168.dp).clip(RoundedCornerShape(22.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHighest).testTag("event-hold-gauge"),
        ) {
            val w = HoldGauge.width(shown)
            Box(
                Modifier.offset(y = maxHeight * (1f - bands[shown] - w)).size(44.dp, maxHeight * w)
                    .background(green.copy(alpha = 0.85f)),
            )
            Box(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(maxHeight * level)
                    .background(
                        if (level >= 1f) MaterialTheme.colorScheme.error.copy(alpha = 0.75f)
                        else MaterialTheme.colorScheme.primary.copy(alpha = 0.55f),
                    ),
            )
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        repeat(rounds) { i ->
            Box(
                Modifier.size(14.dp).clip(CircleShape).background(
                    if (i >= round) MaterialTheme.colorScheme.outlineVariant else MaterialTheme.colorScheme.primary,
                ),
            )
        }
    }
    Text(
        when (last) {
            1 -> tr("漂亮！", "Nice!")
            2 -> tr("太輕了……", "Too soft…")
            3 -> tr("太用力，衝過頭了！", "Too hard, overshot!")
            else -> tr("準備好就按住！", "Hold when ready!")
        } + tr("（命中 $hits / $rounds）", " ($hits / $rounds hits)"),
        style = MaterialTheme.typography.titleMedium,
        textAlign = TextAlign.Center,
    )
    Box(
        Modifier.fillMaxWidth().heightIn(min = 64.dp).clip(RoundedCornerShape(32.dp))
            .background(if (holding) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.primary)
            .pointerInput(round) {
                detectTapGestures(onPress = {
                    if (round >= rounds) return@detectTapGestures
                    fill = 0f
                    holding = true
                    tryAwaitRelease()
                    if (holding) judge(over = false)
                })
            }
            .testTag("event-hold"),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            if (holding) tr("蓄力中……放開！", "Charging… let go!") else tr("按住", "Hold"),
            style = MaterialTheme.typography.titleMedium,
            color = if (holding) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onPrimary,
        )
    }
}

/** MEMORY: six cards, three pairs; two at a time, [IslandEvent.MEMORY_TURNS] turns. */
@Composable
private fun MemoryPlay(vm: GameViewModel, e: IslandEvent) {
    val deck = remember { (e.cards.take(IslandEvent.ROUNDS) + e.cards.take(IslandEvent.ROUNDS)).shuffled() }
    val found = remember { mutableStateListOf<Int>() }
    val open = remember { mutableStateListOf<Int>() }
    var turns by remember { mutableIntStateOf(0) }
    var over by remember { mutableStateOf(false) }
    // A wrong pair stays face up for a moment, then turns back.
    LaunchedEffect(open.size, turns) {
        if (open.size == 2) {
            val (a, b) = open[0] to open[1]
            if (deck[a] == deck[b]) {
                found += listOf(a, b)
                Sounds.play(Sfx.COIN)
                open.clear()
            } else {
                kotlinx.coroutines.delay(650)
                open.clear()
            }
            val pairs = found.size / 2
            if (!over && (pairs >= IslandEvent.ROUNDS || turns >= IslandEvent.MEMORY_TURNS)) {
                over = true
                vm.claimIslandEvent(pairs)
            }
        }
    }
    Text(
        tr("已找到 ${found.size / 2} 對・還剩 ${(IslandEvent.MEMORY_TURNS - turns).coerceAtLeast(0)} 次", "${found.size / 2} pairs found · ${(IslandEvent.MEMORY_TURNS - turns).coerceAtLeast(0)} turns left"),
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier.testTag("event-memory-status"),
    )
    androidx.compose.foundation.layout.FlowRow(
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        maxItemsInEachRow = 3,
        modifier = Modifier.fillMaxWidth(),
    ) {
        deck.forEachIndexed { i, type ->
            val faceUp = i in found || i in open
            Surface(
                onClick = {
                    if (over || faceUp || open.size >= 2) return@Surface
                    open += i
                    if (open.size == 2) turns++
                    vm.eventProgress(found.size / 2)
                },
                shape = MaterialTheme.shapes.medium,
                color = when {
                    i in found -> MaterialTheme.colorScheme.primaryContainer
                    faceUp -> MaterialTheme.colorScheme.surfaceContainerHighest
                    else -> MaterialTheme.colorScheme.tertiaryContainer
                },
                modifier = Modifier.size(84.dp).testTag("event-card-$i"),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    if (faceUp) SpriteIcon(type, Modifier.size(56.dp))
                    else Text("？", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onTertiaryContainer)
                }
            }
        }
    }
}

/** SEQUENCE: four lamps flash a pattern; tap it back. Rounds of 3, 4 and 5 flashes. */
@Composable
private fun SequencePlay(vm: GameViewModel, e: IslandEvent) {
    val colours = listOf(
        androidx.compose.ui.graphics.Color(0xFFE85D5D), androidx.compose.ui.graphics.Color(0xFF5BB0F0),
        androidx.compose.ui.graphics.Color(0xFF6CCB6C), androidx.compose.ui.graphics.Color(0xFFF2C94C),
    )
    val pattern = remember { List(3 + IslandEvent.ROUNDS - 1) { Random(System.nanoTime() + it * 31L).nextInt(4) } }
    var round by remember { mutableIntStateOf(0) }
    var lit by remember { mutableStateOf<Int?>(null) }
    var showing by remember { mutableStateOf(false) }
    var entered by remember { mutableIntStateOf(0) }
    var started by remember { mutableStateOf(false) }
    var over by remember { mutableStateOf(false) }
    val length = 3 + round
    LaunchedEffect(round, started) {
        if (!started || over) return@LaunchedEffect
        showing = true
        entered = 0
        kotlinx.coroutines.delay(500)
        repeat(length) { i ->
            lit = pattern[i]
            Sounds.play(Sfx.TAP)
            kotlinx.coroutines.delay(480)
            lit = null
            kotlinx.coroutines.delay(180)
        }
        showing = false
    }
    EventArt(e, 72.dp)
    Text(
        when {
            !started -> tr("準備好就開始，記住燈亮的順序", "Start when ready and remember the order")
            showing -> tr("看清楚……（${length} 個）", "Watch… ($length)")
            else -> tr("照順序點：$entered / $length", "Tap it back: $entered / $length")
        },
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier.testTag("event-sequence-status"),
    )
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        colours.forEachIndexed { i, c ->
            Surface(
                onClick = {
                    if (!started || showing || over) return@Surface
                    lit = i
                    if (pattern[entered] == i) {
                        entered++
                        if (entered >= length) {
                            Sounds.play(Sfx.COIN)
                            round++
                            if (round >= IslandEvent.ROUNDS) { over = true; vm.claimIslandEvent(round) }
                        }
                    } else {
                        Sounds.play(Sfx.ERROR)
                        over = true
                        vm.claimIslandEvent(round)
                    }
                },
                shape = CircleShape,
                color = if (lit == i) c else c.copy(alpha = 0.3f),
                border = if (lit == i) androidx.compose.foundation.BorderStroke(4.dp, androidx.compose.ui.graphics.Color.White) else null,
                modifier = Modifier.size(64.dp).testTag("event-lamp-$i"),
            ) {}
        }
    }
    // A lamp tapped by the player blinks briefly.
    LaunchedEffect(lit, showing) {
        if (!showing && lit != null) { kotlinx.coroutines.delay(200); lit = null }
    }
    if (!started) {
        Button(onClick = { started = true; vm.eventProgress(0) }, modifier = Modifier.heightIn(min = TouchTarget).testTag("event-start")) { Text(tr("開始！", "Start!")) }
    }
    LaunchedEffect(round) { if (started) vm.eventProgress(round) }
}

/** How long something stays up in a COLLECT round. */
private const val LIFE_MS = 1_150L
