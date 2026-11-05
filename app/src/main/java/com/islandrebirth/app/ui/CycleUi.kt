package com.islandrebirth.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import com.islandrebirth.app.domain.CycleRules
import kotlinx.coroutines.delay

/** The break between two rounds of a focus cycle: a countdown, start now, or stop the cycle. */
@Composable
fun CycleBreakCard(vm: GameViewModel, modifier: Modifier = Modifier) {
    val c = vm.cycle ?: return
    if (!c.onBreak) return
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(c.breakUntilMs) {
        while (true) {
            now = System.currentTimeMillis()
            if (now >= c.breakUntilMs) break
            delay(1_000)
        }
    }
    val left = c.breakLeftMs(now)
    AppCard(modifier.testTag("cycle-break"), color = MaterialTheme.colorScheme.secondaryContainer) {
        SectionTitle("番茄鐘・第 ${c.done} / ${c.rounds} 輪完成")
        Text(
            if (left > 0) "休息 ${CycleRules.formatLeft(left)}" else "休息結束",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )
        HelpText(
            if (left > 0) "起來走走、喝口水；休息結束會自動開始下一輪" else "準備好就開始下一輪",
            color = MaterialTheme.colorScheme.onSecondaryContainer,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
                onClick = vm::endCycle,
                modifier = Modifier.weight(1f).heightIn(min = TouchTarget).testTag("end-cycle"),
            ) { Text("結束循環") }
            Button(
                onClick = vm::startNextRound,
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier.weight(1f).heightIn(min = TouchTarget).testTag("next-round"),
            ) { Text("開始第 ${c.nextRound} 輪") }
        }
    }
}

/** Focus page: how many rounds, and how long the breaks are. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CycleSettingsCard(vm: GameViewModel) {
    AppCard(Modifier.testTag("cycle-settings")) {
        SectionTitle("番茄鐘循環")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            CycleRules.ROUND_OPTIONS.forEach { n ->
                ToggleButton(
                    checked = vm.cycleRounds == n,
                    onCheckedChange = { vm.chooseCycleRounds(n) },
                    modifier = Modifier.heightIn(min = TouchTarget).testTag("rounds-$n"),
                ) { Text(if (n == 1) "不循環" else "$n 輪") }
            }
        }
        if (vm.cycleRounds > 1) {
            Text("每輪之間休息", style = MaterialTheme.typography.bodyLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                CycleRules.BREAK_OPTIONS.forEach { m ->
                    ToggleButton(
                        checked = vm.cycleBreak == m,
                        onCheckedChange = { vm.chooseCycleBreak(m) },
                        modifier = Modifier.heightIn(min = TouchTarget).testTag("break-$m"),
                    ) { Text("$m 分") }
                }
            }
            HelpText("專注、休息、再專注；中途放棄就會結束循環。")
        }
    }
}
