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
import com.islandsurvival.app.domain.Guide
import com.islandsurvival.app.domain.IslandEvent
import com.islandsurvival.app.domain.Islander
import java.time.LocalDate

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
