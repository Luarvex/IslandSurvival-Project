package com.islandsurvival.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.islandsurvival.app.domain.tr

/**
 * 度假模式 (domain/Vacation.kt): while it is on, this is the whole app. The island's hunger is
 * paused, and the only thing to do is end the vacation.
 */
@Composable
fun VacationScreen(vm: GameViewModel) {
    val since = vm.vacationSinceMs
    Box(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF7EC8F0), Color(0xFFFFE3A3), Color(0xFFFFC37A))))
            .testTag("vacation"),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier
                .safeDrawingPadding()
                .verticalScroll(rememberScrollState())
                .padding(24.dp)
                .widthIn(max = 420.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            BeachPicture(Modifier.size(176.dp))
            Text(
                tr("度假中", "On vacation"),
                fontSize = 40.sp,
                fontWeight = FontWeight.Black,
                color = Color(0xFF3B2A12),
                modifier = Modifier.semantics { heading() },
            )
            Text(
                tr("土地養分暫停流失了。\n好好休息，回來再一起專注吧！", "Your soil won’t lose nutrients.\nRest well, and come back to focus together!"),
                style = MaterialTheme.typography.bodyLarge,
                color = Color(0xFF3B2A12),
                textAlign = TextAlign.Center,
            )
            Surface(color = Color.White.copy(alpha = 0.7f), shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(Spacing.lg), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    if (since > 0L) {
                        val days = ((System.currentTimeMillis() - since) / 86_400_000L).toInt()
                        Text(
                            tr("從 ${formatTime(since)} 開始", "Since ${formatTime(since)}") +
                                if (days >= 1) tr("（第 ${days + 1} 天）", " (day ${days + 1})") else "",
                            style = MaterialTheme.typography.titleSmall,
                            color = Color(0xFF3B2A12),
                        )
                    }
                    listOf(
                        tr("・土地養分不會流失，也不會扣 HP", "• The soil keeps its nutrients, and no HP is lost"),
                        tr("・不會收到土地貧瘠和晚間提醒", "• No barren-land or evening reminders"),
                        tr("・不能專注、建造或領取獎勵", "• No focus, building or rewards"),
                    ).forEach { Text(it, style = MaterialTheme.typography.bodyMedium, color = Color(0xFF5A4630)) }
                }
            }
            Spacer(Modifier.height(Spacing.sm))
            Button(
                onClick = vm::endVacation,
                shapes = ButtonDefaults.shapes(),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2F9445), contentColor = Color.White),
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).testTag("vacation-end"),
            ) { Text(tr("結束度假，回到島上", "End the vacation"), fontWeight = FontWeight.Bold) }
        }
    }
}

/** 我的 → 度假模式: what it means, then 開始度假. */
@Composable
fun VacationConfirmDialog(vm: GameViewModel) {
    AlertDialog(
        modifier = Modifier.buttonSounds().testTag("vacation-ask"),
        onDismissRequest = { vm.vacationAsk = false },
        icon = { BadgeIcon(Badge.VACATION, contentDescription = null, size = 48.dp) },
        title = { Text(tr("開始度假？", "Go on vacation?")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                Text(tr("要離開幾天的話，島嶼可以一起放假：", "Away for a few days? Your island can take a break too:"))
                Text(tr("・度假期間土地養分不會流失", "• The soil keeps its nutrients while you’re away"))
                Text(tr("・打開 App 只能結束度假，不能專注、建造或領取獎勵", "• Opening the app only lets you end the vacation: no focus, building or rewards"))
                Text(tr("・隨時都可以結束，土地養分從結束時繼續流失", "• End it any time; the soil starts losing nutrients again from then"))
            }
        },
        confirmButton = {
            TextButton(onClick = vm::startVacation, modifier = Modifier.heightIn(min = TouchTarget).testTag("vacation-start")) {
                Text(tr("開始度假", "Start vacation"))
            }
        },
        dismissButton = {
            TextButton(onClick = { vm.vacationAsk = false }, modifier = Modifier.heightIn(min = TouchTarget)) { Text(tr("取消", "Cancel")) }
        },
    )
}

/** A little pixel beach for the vacation page: sun, umbrella, sea, sand and a deck chair. */
@Composable
private fun BeachPicture(modifier: Modifier = Modifier) {
    val rows = listOf(
        "kkkkkkkkkkkkYYkk",
        "kkkkkkkkkkkYYYYk",
        "kkkkkkRRRRkkYYkk",
        "kkkkRRWWRRWWkkkk",
        "kkkRWWRRWWRRWkkk",
        "kkRRRRRRRRRRRRkk",
        "kkkkkkkPkkkkkkkk",
        "kkkkkkkPkkkkkkkk",
        "kkkkkkkPkkkkkkkk",
        "bbbbbbbPbbbbbbbb",
        "BBBBBBBPBBBBBBBB",
        "SSSSSSSPSSSSSCSS",
        "SSSSSSSPSSSSCCSS",
        "SSSSSSPPPSSCCCCS",
        "SsSSSSSSSSSCSSCS",
        "SSSSsSSSSSSSSSSS",
    )
    val colours = mapOf(
        'k' to Color(0xFFBFE6FA), 'Y' to Color(0xFFFFD45C), 'R' to Color(0xFFE53935), 'W' to Color(0xFFFFFFFF),
        'P' to Color(0xFF8D5A2B), 'b' to Color(0xFF7EC8F0), 'B' to Color(0xFF3A8FD0), 'S' to Color(0xFFF2D27A),
        's' to Color(0xFFD9B45E), 'C' to Color(0xFF1E88E5),
    )
    androidx.compose.foundation.Canvas(modifier.clip(androidx.compose.foundation.shape.CircleShape)) {
        val px = size.width / 16f
        rows.forEachIndexed { y, row ->
            row.forEachIndexed { x, c ->
                drawRect(colours[c] ?: return@forEachIndexed, androidx.compose.ui.geometry.Offset(x * px, y * px), androidx.compose.ui.geometry.Size(px + 0.5f, px + 0.5f))
            }
        }
    }
}
