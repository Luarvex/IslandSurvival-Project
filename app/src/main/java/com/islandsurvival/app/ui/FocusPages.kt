package com.islandsurvival.app.ui

import com.islandsurvival.app.domain.tr
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.islandsurvival.app.domain.Confidence
import com.islandsurvival.app.domain.EconomyRules
import com.islandsurvival.app.domain.FocusEngine
import com.islandsurvival.app.domain.FocusRewards
import com.islandsurvival.app.domain.FocusRules
import com.islandsurvival.app.domain.FocusSession
import com.islandsurvival.app.domain.FocusStatus
import com.islandsurvival.app.domain.HpRules
import androidx.compose.animation.core.withInfiniteAnimationFrameMillis
import androidx.compose.runtime.mutableLongStateOf
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.time.LocalDate
import java.util.Date
import java.util.Locale

// ---------------------------------------------------------------------------------------
// Running (full screen, no tabs)
// ---------------------------------------------------------------------------------------

private val emergencyReasons: List<String> get() = listOf(tr("家人或他人需要我", "Family or someone else needs me"), tr("工作／學校緊急事務", "Urgent work or school matter"), tr("安全或健康問題", "A safety or health problem"), tr("其他緊急狀況", "Another emergency"))

@Composable
fun RunningScreen(vm: GameViewModel, session: FocusSession) {
    var now by remember { mutableStateOf(vm.now()) }
    LaunchedEffect(session.id) {
        while (true) {
            now = vm.now()
            vm.tick()
            delay(500)
        }
    }
    val player by vm.player.collectAsStateWithLifecycle()
    val blocked by vm.blockedApps.collectAsStateWithLifecycle()
    var confirmAbandon by remember { mutableStateOf(false) }
    var showEmergency by remember { mutableStateOf(false) }
    val game = LocalGameTokens.current

    val remaining = FocusEngine.remainingMs(session, now)
    val paused = session.status == FocusStatus.PAUSED
    // 星期一礦坑 (0.80.21): a stopwatch; the ring fills toward the next diamond.
    val mine = session.id != 0L && session.id == vm.mineSessionId
    val minedMs = FocusEngine.activeMs(session, now)
    val mineLevel = player?.let { com.islandsurvival.app.domain.Progression.levelFor(it.xp) } ?: 1
    val dug = com.islandsurvival.app.domain.MineRules.dugAt(minedMs, mineLevel)
    var confirmFinish by remember { mutableStateOf(false) }

    // The logic above ticks twice a second; the ring follows the display's frames instead, so it
    // sweeps smoothly. It interpolates from the last tick and never runs ahead of the next one.
    val reduced = LocalReducedMotion.current
    var frameElapsed by remember { mutableLongStateOf(now.elapsedMs) }
    LaunchedEffect(session.id, paused, reduced) {
        if (paused || reduced) return@LaunchedEffect
        while (true) {
            withInfiniteAnimationFrameMillis { }
            frameElapsed = android.os.SystemClock.elapsedRealtime()
        }
    }
    val ringFraction = {
        if (mine) {
            val step = com.islandsurvival.app.domain.MineRules.msPerDiamond(mineLevel)
            val ms = if (paused || reduced) minedMs else minedMs + (frameElapsed - now.elapsedMs).coerceIn(0L, 1_000L)
            (ms % step).toFloat() / step
        } else {
            val left = if (paused || reduced) remaining else (remaining - (frameElapsed - now.elapsedMs)).coerceIn(0L, remaining)
            1f - left.toFloat() / session.targetMs
        }
    }
    val emergencyLeft = player?.emergencyLeft(LocalDate.now()) ?: 0

    Column(
        Modifier.fillMaxSize().padding(Spacing.xl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.lg),
    ) {
        Spacer(Modifier.size(Spacing.lg))
        Text(
            when {
                mine -> tr("礦坑挑戰中", "Digging in the mine")
                paused -> tr("已暫停", "Paused")
                else -> tr("專注中", "Focusing")
            },
            style = MaterialTheme.typography.headlineSmall,
            color = if (paused) game.hpWarn else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.semantics { heading() },
        )
        ProgressRing(
            fraction = ringFraction,
            // The theme's main colour while running (not the success green), amber-orange when paused.
            color = if (paused) game.hpWarn else MaterialTheme.colorScheme.primary,
            stroke = 10.dp,
            modifier = Modifier.size(264.dp).semantics { stateDescription = tr("剩餘 ${formatMs(remaining)}", "${formatMs(remaining)} left") },
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                if (mine) {
                    // Counting up: how long so far, and the diamonds dug.
                    Text(formatMs(minedMs), style = MaterialTheme.typography.displayLarge, fontFamily = FontFamily.Monospace, maxLines = 1, softWrap = false, modifier = Modifier.testTag("mine-clock"))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        BadgeIcon(Badge.DIAMOND, contentDescription = null, size = IconSize.md)
                        Text(tr(" 已挖到 $dug 顆", " $dug dug"), style = MaterialTheme.typography.titleMedium, modifier = Modifier.testTag("mine-dug"))
                    }
                } else {
                    Text(formatMs(remaining), style = MaterialTheme.typography.displayLarge, fontFamily = FontFamily.Monospace, maxLines = 1, softWrap = false)
                    Text(tr("目標 ${session.targetMinutes} 分鐘", "Goal: ${session.targetMinutes} minutes"), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        if (mine) {
            Text(
                if (dug >= com.islandsurvival.app.domain.MineRules.maxDiamonds(mineLevel)) tr("挖到底了！", "You’ve reached the bottom!")
                else tr("外圈滿了就挖到下一顆鑽石，專注越久挖越多", "When the ring fills, another diamond is dug; the longer, the more"),
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center,
            )
        } else Text(
            if (paused) tr("暫停額度還剩 ${formatMs(FocusEngine.pauseBudgetLeftMs(session) - FocusEngine.openPauseMs(session, now))}，用完會自動繼續", "Pause time left: ${formatMs(FocusEngine.pauseBudgetLeftMs(session) - FocusEngine.openPauseMs(session, now))}; it resumes by itself when used up")
            else if (com.islandsurvival.app.domain.Exp.on) tr("放下手機吧", "Put the phone down")
            else tr("放下手機吧，島民正在等你回來", "Put the phone down; the islanders are waiting for you"),
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center,
        )
        Surface(color = MaterialTheme.colorScheme.surfaceContainer, shape = MaterialTheme.shapes.medium) {
            Row(Modifier.padding(horizontal = Spacing.md, vertical = Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                GlyphIcon(
                    Glyph.SHIELD, contentDescription = null, size = IconSize.md,
                    tint = if (vm.blockerEnabled && blocked.isNotEmpty()) game.success else MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    "  " + when {
                        blocked.isEmpty() -> if (com.islandsurvival.app.domain.Exp.on) tr("沒有封印 App（只計時）", "No sealed apps (timer only)") else tr("沒有封印 App（只計時，不會扣 HP）", "No sealed apps (timer only, no HP lost)")
                        vm.blockerEnabled && !paused -> tr("已封印 ${blocked.size} 個 App，打開會看到封印畫面", "${blocked.size} apps sealed: opening one shows the seal screen")
                        vm.blockerEnabled && paused -> tr("暫停中：封印的 App 暫時可以使用", "Paused: sealed apps can be used for now")
                        vm.hasUsageAccess -> tr("已封印 ${blocked.size} 個 App，結束時會檢查", "${blocked.size} apps sealed: checked at the end")
                        else -> if (com.islandsurvival.app.domain.Exp.on) tr("未監測封印 App（只計時）", "Sealed apps aren’t watched (timer only)") else tr("未監測封印 App（只計時，不會扣 HP）", "Sealed apps aren’t watched (timer only, no HP lost)")
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (session.crossedReboot) HelpText(tr("偵測到裝置重開機，本場將以保守方式結算", "The phone restarted: this session settles conservatively"), color = game.hpWarn)
        if (session.clockChanged) HelpText(tr("偵測到系統時間被更改，計時以開機時鐘為準", "The system clock changed: time is taken from the boot clock"), color = game.hpWarn)

        if (com.islandsurvival.app.domain.Exp.on) ExpFrame(com.islandsurvival.app.domain.ExpText.running(vm.exp.uiOf(session.id), vm.exp.gain(session.wallStartMs, session.targetMinutes)), "exp-frame-running")
        Spacer(Modifier.weight(1f))

        if (mine) {
            HelpText(tr("暫停就會直接結算目前挖到的鑽石。", "Pausing ends the run and pays the diamonds dug so far."), modifier = Modifier.fillMaxWidth())
            Button(onClick = { confirmFinish = true }, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).testTag("mine-finish")) {
                Text(tr("暫停並結算（帶走 $dug 顆鑽石）", "Stop and collect ($dug diamonds)"), style = MaterialTheme.typography.titleMedium)
            }
        } else if (paused) {
            Button(onClick = vm::resume, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
                GlyphIcon(Glyph.PLAY, contentDescription = null, size = IconSize.md)
                Spacer(Modifier.width(Spacing.sm))
                Text(tr("繼續專注", "Keep focusing"), style = MaterialTheme.typography.titleMedium)
            }
        } else {
            FilledTonalButton(
                onClick = vm::pause,
                enabled = FocusEngine.canPause(session),
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
            ) {
                GlyphIcon(Glyph.PAUSE, contentDescription = null, size = IconSize.md)
                Spacer(Modifier.width(Spacing.sm))
                Text(pauseLabel(session), style = MaterialTheme.typography.titleMedium, modifier = Modifier.testTag("pause-label"))
            }
        }
        // A mine run has only 暫停並結算: giving up and the emergency exit would do the same (0.80.24).
        if (!mine) Row(horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
            OutlinedButton(onClick = { confirmAbandon = true }, modifier = Modifier.weight(1f).heightIn(min = TouchTarget).testTag("btn-abandon")) {
                Text(tr("放棄", "Give up"))
            }
            OutlinedButton(onClick = { showEmergency = true }, modifier = Modifier.weight(1f).heightIn(min = TouchTarget).testTag("btn-emergency")) {
                Text(tr("緊急退出（$emergencyLeft）", "Emergency exit ($emergencyLeft)"))
            }
        }
    }

    if (confirmFinish) {
        AlertDialog(
            modifier = Modifier.buttonSounds(),
            onDismissRequest = { confirmFinish = false },
            title = { Text(tr("結束這次挖礦？", "Stop digging?")) },
            text = {
                Text(
                    tr("目前專注 ${minedMs / 60_000} 分鐘，帶走 $dug 顆鑽石。這星期一只有這一次，結束後就不能再挖了。", "${minedMs / 60_000} minutes so far: you take $dug diamonds. It’s this Monday’s only run; once stopped, that’s it."),
                )
            },
            confirmButton = {
                TextButton(onClick = { confirmFinish = false; vm.finishMine() }, modifier = Modifier.heightIn(min = TouchTarget).testTag("mine-finish-ok")) {
                    Text(tr("結束挖礦", "Stop digging"))
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmFinish = false }, modifier = Modifier.heightIn(min = TouchTarget)) { Text(tr("繼續挖", "Keep digging")) }
            },
        )
    }

    if (confirmAbandon) {
        AlertDialog(
            modifier = Modifier.buttonSounds(),
            onDismissRequest = { confirmAbandon = false },
            title = { Text(tr("確定要放棄嗎？", "Give up?")) },
            text = {
                val remaining = FocusRewards.remainingMinutes(FocusEngine.activeMs(session, vm.now()), session.targetMs)
                Text(
                    if (com.islandsurvival.app.domain.Exp.on) tr("還剩 $remaining 分鐘。", "$remaining minutes to go.") +
                        (com.islandsurvival.app.domain.ExpText.giveUp(vm.exp.uiOf(session.id), vm.exp.gain(session.wallStartMs, session.targetMinutes))?.let { "\n$it" } ?: "")
                    else tr("還剩 $remaining 分鐘，放棄會扣 HP 和金幣。\n真的有急事請用「緊急退出」。", "$remaining minutes to go: giving up costs HP and coins.\nFor a real emergency, use “Emergency exit”."),
                )
            },
            confirmButton = {
                TextButton(onClick = { confirmAbandon = false; vm.abandon() }, modifier = Modifier.heightIn(min = TouchTarget).testTag("confirm-abandon")) {
                    Text(tr("放棄", "Give up"), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmAbandon = false }, modifier = Modifier.heightIn(min = TouchTarget)) { Text(tr("繼續專注", "Keep focusing")) }
            },
        )
    }

    if (showEmergency) {
        var reason by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            modifier = Modifier.buttonSounds(),
            onDismissRequest = { showEmergency = false },
            title = { Text(tr("緊急退出", "Emergency exit")) },
            text = {
                Column {
                    if (emergencyLeft <= 0) {
                        Text(tr("今天的緊急退出用完了，只能「放棄」。", "Today’s emergency exits are used up; you can only give up."))
                    } else {
                        Text(
                            if (mine) tr("結束挖礦，結算目前挖到的 $dug 顆鑽石（不扣分，沒有其他獎勵），今天剩 $emergencyLeft 次。原因：", "Ends the run and pays the $dug diamonds dug (no cost, no other reward); $emergencyLeft left today. Reason:")
                            else if (com.islandsurvival.app.domain.Exp.on) tr("真的有急事才用，今天剩 $emergencyLeft 次。原因：", "For real emergencies; $emergencyLeft left today. Reason:")
                            else tr("不扣分也沒獎勵，今天剩 $emergencyLeft 次。原因：", "No cost and no reward; $emergencyLeft left today. Reason:"),
                        )
                        Spacer(Modifier.size(Spacing.sm))
                        emergencyReasons.forEach { r ->
                            Row(
                                Modifier.fillMaxWidth().heightIn(min = TouchTarget)
                                    .selectable(selected = reason == r, onClick = { reason = r }, role = Role.RadioButton),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                RadioButton(selected = reason == r, onClick = null)
                                Spacer(Modifier.width(Spacing.sm))
                                Text("$r")
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = emergencyLeft > 0 && reason != null,
                    onClick = { showEmergency = false; vm.emergencyExit(reason!!) },
                    modifier = Modifier.heightIn(min = TouchTarget),
                ) { Text(tr("確認退出", "Exit")) }
            },
            dismissButton = {
                TextButton(onClick = { showEmergency = false }, modifier = Modifier.heightIn(min = TouchTarget)) { Text(tr("取消", "Cancel")) }
            },
        )
    }
}

// ---------------------------------------------------------------------------------------
// Result (full screen)
// ---------------------------------------------------------------------------------------

private val timeFormat = SimpleDateFormat("HH:mm:ss", Locale.ROOT) // digits only

@Composable
fun ResultScreen(vm: GameViewModel, sessionId: Long) {
    val session by vm.observeSession(sessionId).collectAsStateWithLifecycle(initialValue = null)
    val events by vm.observeEvents(sessionId).collectAsStateWithLifecycle(initialValue = emptyList())
    val s = session ?: return
    val status = FocusStatus.valueOf(s.status)
    val game = LocalGameTokens.current

    Column(Modifier.fillMaxSize()) {
        LazyColumn(
            Modifier.weight(1f),
            contentPadding = PaddingValues(Spacing.lg),
            verticalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            item {
                Column(Modifier.padding(top = Spacing.lg, bottom = Spacing.sm)) {
                    Text(
                        when (status) {
                            FocusStatus.COMPLETED -> tr("專注完成！", "Focus complete!")
                            FocusStatus.UNVERIFIED -> tr("專注完成（未完整驗證）", "Focus complete (not fully verified)")
                            FocusStatus.ABANDONED ->
                                if (s.emergencyReason?.startsWith(com.islandsurvival.app.domain.FocusRules.SEALED_PREFIX) == true) tr("專注失敗", "Focus failed") else tr("已放棄", "Gave up")
                            FocusStatus.EMERGENCY -> tr("緊急退出", "Emergency exit")
                            else -> tr("結算中…", "Settling…")
                        },
                        style = MaterialTheme.typography.headlineMedium,
                        modifier = Modifier.semantics { heading(); liveRegion = LiveRegionMode.Polite },
                    )
                    HelpText(tr("${s.effectiveMinutes ?: 0} / ${s.targetMinutes} 分鐘有效專注", "${s.effectiveMinutes ?: 0} / ${s.targetMinutes} minutes of real focus"))
                }
            }
            if (!s.settled) {
                item { CircularProgressIndicator() }
                return@LazyColumn
            }
            item(key = "rewards") {
                // A 星期一礦坑 run pays diamonds instead of coins (0.80.23).
                val mine = com.islandsurvival.app.domain.MineRules.isMine(s.tag)
                val diamonds by androidx.compose.runtime.produceState(0, s.id, s.settled) { value = vm.sessionDiamonds(s.id) }
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    RewardTile(Badge.STAR, tr("經驗", "XP"), signed(s.xpGained ?: 0), Modifier.weight(1f))
                    if (mine) RewardTile(Badge.DIAMOND, tr("鑽石", "Diamonds"), signed(diamonds), Modifier.weight(1f).testTag("result-diamonds"))
                    else RewardTile(Badge.COIN, tr("金幣", "Coins"), signed(s.coinsGained ?: 0), Modifier.weight(1f))
                    RewardTile(Badge.HEART, "HP", signed(s.hpDelta ?: 0), Modifier.weight(1f))
                }
            }
            vm.daily?.let { d ->
                item(key = "today") {
                    AppCard {
                        SectionTitle(tr("今日進度", "Today’s progress")) { Text(tr("${d.minutes} / ${d.goal} 分", "${d.minutes} / ${d.goal} min"), style = MaterialTheme.typography.labelLarge) }
                        LinearMeter(d.minutes / d.goal.toFloat(), if (d.goalReached) game.success else MaterialTheme.colorScheme.primary)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            BadgeIcon(Badge.FLAME, contentDescription = null, size = IconSize.sm)
                            Spacer(Modifier.width(Spacing.xs))
                            Text(tr("連續 ${d.streak.count} 天", "${d.streak.count}-day streak"), style = MaterialTheme.typography.bodyMedium)
                        }
                        if (d.goalReached && !d.chestOpened) HelpText(tr("今日目標達成！到「任務」打開寶箱", "Daily goal reached! Open the chest in “Quests”"), color = MaterialTheme.colorScheme.onSurface)
                    }
                }
            }
            if (s.disaster) {
                item(key = "disaster") {
                    AppCard(color = MaterialTheme.colorScheme.errorContainer) {
                        Text(tr("大火燒過了整座島", "A fire swept the whole island"), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onErrorContainer)
                        Text(
                            tr("HP 歸零，整座島燒焦了。建築都還在，專注或花金幣就能修復。", "HP hit 0 and the island is burnt. The buildings are all still there; focus or coins repair it."),
                            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onErrorContainer,
                        )
                    }
                }
            }
            val attempts = events.filter { it.type == "BLOCKED" }
            if (attempts.isNotEmpty()) {
                item(key = "blocks") {
                    AppCard {
                        SectionTitle(tr("封鎖紀錄", "Blocked"))
                        Text(tr("幫你擋下了 ${attempts.size} 次，不扣 HP", "Blocked ${attempts.size} times for you, no HP lost"), style = MaterialTheme.typography.bodyLarge)
                        attempts.groupBy { it.packageName }.forEach { (p, list) -> HelpText(tr("${vm.labelFor(p)}：${list.size} 次", "${vm.labelFor(p)}: ${list.size} times")) }
                    }
                }
            }
            val violations = events.filter { it.type == "VIOLATION" }
            item(key = "violations") {
                AppCard {
                    SectionTitle(tr("封印 App 紀錄", "Sealed app use"))
                    when {
                        s.monitoringAvailable != true -> HelpText(tr("本場未監測", "Not watched this session"))
                        violations.isEmpty() -> Text(tr("沒有使用封印的 App，太棒了！", "No sealed apps used. Brilliant!"), style = MaterialTheme.typography.bodyLarge)
                        else -> violations.forEach { e ->
                            // Penalties escalate: the k-th penalised violation costs 10·k.
                            val k = violations.takeWhile { it !== e }.count { it.penalized } + 1
                            val appealed = com.islandsurvival.app.domain.AppealRules.reasonOf(e.details)
                            ListRow(
                                title = tr("${vm.labelFor(e.packageName)}　${formatMs(e.endMs - e.startMs)}", "${vm.labelFor(e.packageName)}  ${formatMs(e.endMs - e.startMs)}"),
                                supporting = timeFormat.format(Date(e.startMs)) + tr("・", " · ") +
                                    (if (e.confidence == Confidence.HIGH.name) tr("已確認", "Confirmed") else tr("不確定（不扣血）", "Unsure (no HP lost)")) +
                                    (if (e.penalized) "・HP −${HpRules.violationCost(k)}" else "") +
                                    (if (appealed != null) tr("・已申訴，HP 已退回", "・appealed, HP returned") else ""),
                                glyph = Glyph.EYE,
                                glyphTint = if (e.penalized && appealed == null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                                trailing = if (e.penalized && appealed == null) {
                                    {
                                        TextButton(
                                            onClick = { vm.openAppeal(e.id) },
                                            modifier = Modifier.heightIn(min = TouchTarget).testTag("appeal-${e.id}"),
                                        ) { Text(tr("申訴", "Appeal")) }
                                    }
                                } else {
                                    null
                                },
                            )
                        }
                    }
                }
            }
            val notes = s.notes?.split("\n")?.filter { it.isNotBlank() }.orEmpty()
            if (notes.isNotEmpty()) {
                item(key = "notes") {
                    AppCard {
                        SectionTitle(tr("說明", "Notes"))
                        notes.forEach { HelpText("・$it") }
                        if (status == FocusStatus.EMERGENCY) s.emergencyReason?.let { HelpText(tr("緊急退出原因：$it", "Emergency exit reason: $it")) }
                    }
                }
            }
            if (vm.shortSessions) {
                item(key = "diag") {
                    var diag by remember(sessionId) { mutableStateOf<List<String>?>(null) }
                    LaunchedEffect(sessionId) { diag = vm.diagnose(sessionId) }
                    AppCard {
                        SectionTitle(tr("偵測診斷（測試工具）", "Detection check (test tool)"))
                        HelpText(tr("如果偵測結果不對，請截圖這一塊。", "If the detection looks wrong, screenshot this part."))
                        (diag ?: listOf(tr("查詢中…", "Checking…"))).forEach {
                            Text(it, style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
        Surface(color = MaterialTheme.colorScheme.surface) {
            Button(
                onClick = { vm.route = Route.Tabs; vm.selectTab(Tab.ISLAND) },
                modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.lg, vertical = Spacing.md).heightIn(min = 56.dp).testTag("btn-back-island"),
            ) { Text(tr("回到島嶼", "Back to the island"), style = MaterialTheme.typography.titleMedium) }
        }
    }
    if (vm.appealEvent != null) AppealDialog(vm)
}

@Composable
private fun RewardTile(badge: Badge, label: String, value: String, modifier: Modifier) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainer, shape = MaterialTheme.shapes.large, modifier = modifier) {
        Column(
            Modifier.padding(vertical = Spacing.lg).semantics(mergeDescendants = true) {},
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            BadgeIcon(badge, contentDescription = null, size = IconSize.xl)
            Text(value, style = MaterialTheme.typography.headlineSmall)
            Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

// ---------------------------------------------------------------------------------------
// App picker (full screen)
// ---------------------------------------------------------------------------------------

@Composable
fun AppPickerScreen(vm: GameViewModel) {
    LaunchedEffect(Unit) { vm.loadInstalledApps() }
    val blocked by vm.blockedApps.collectAsStateWithLifecycle()
    val blockedSet = blocked.map { it.packageName }.toSet()
    var query by rememberSaveable { mutableStateOf("") }
    val apps = vm.installedApps

    Column(Modifier.fillMaxSize()) {
        ScreenHeader(tr("選擇封印的 App", "Pick apps to seal"), tr("已選 ${blocked.size} 個", "${blocked.size} picked"), onBack = { vm.route = (vm.route as? Route.AppPicker)?.back ?: Route.Tabs })
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            label = { Text(tr("搜尋 App", "Search apps")) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.lg),
        )
        HelpText(
            tr("只看哪個 App 在前景，不讀內容", "Only sees which app is in front, never what’s in it"),
            Modifier.padding(horizontal = Spacing.lg, vertical = Spacing.sm),
        )
        if (apps == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        } else {
            val filtered = apps.filter {
                query.isBlank() || it.label.contains(query, ignoreCase = true) || it.packageName.contains(query, ignoreCase = true)
            }
            LazyColumn(Modifier.weight(1f)) {
                items(filtered, key = { it.packageName }) { app ->
                    val checked = app.packageName in blockedSet
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 64.dp)
                            .toggleable(value = checked, onValueChange = { vm.setBlocked(app, it) }, role = Role.Checkbox)
                            .padding(horizontal = Spacing.lg),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Spacing.md),
                    ) {
                        if (app.icon != null) {
                            Image(app.icon.asImageBitmap(), contentDescription = null, modifier = Modifier.size(40.dp))
                        } else {
                            Box(Modifier.size(40.dp))
                        }
                        Column(Modifier.weight(1f)) {
                            Text(app.label, style = MaterialTheme.typography.bodyLarge)
                            if (app.suggested) {
                                Text(tr("常見分心 App", "Common distractions"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                        Checkbox(checked = checked, onCheckedChange = null)
                    }
                }
            }
        }
        Surface(color = MaterialTheme.colorScheme.surface) {
            Button(
                onClick = { vm.route = Route.Tabs },
                modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.lg, vertical = Spacing.md).heightIn(min = 56.dp),
            ) { Text(tr("完成（已選 ${blocked.size} 個）", "Done (${blocked.size} picked)")) }
        }
    }
}

/** Appeal a penalised violation: pick a reason; it returns that violation's HP. */
@Composable
private fun AppealDialog(vm: GameViewModel) {
    var reason by remember { mutableStateOf<com.islandsurvival.app.domain.AppealRules.Reason?>(null) }
    val left = vm.appealsLeft
    AlertDialog(
        modifier = Modifier.buttonSounds(),
        onDismissRequest = vm::closeAppeal,
        title = { Text(tr("申訴這筆紀錄", "Appeal this record")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs), modifier = Modifier.selectableGroup()) {
                HelpText(
                    if (left > 0) tr("成立後會退回這次扣的 HP。7 天內還能申訴 $left 次。", "If accepted, the HP taken is returned. $left appeals left in 7 days.")
                    else tr("7 天內的申訴次數用完了，過幾天再試。", "No appeals left for 7 days. Try again in a few days."),
                )
                if (left > 0) com.islandsurvival.app.domain.AppealRules.Reason.entries.forEach { r ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = TouchTarget)
                            .selectable(selected = reason == r, onClick = { reason = r }, role = Role.RadioButton)
                            .testTag("appeal-reason-${r.name}"),
                    ) {
                        androidx.compose.material3.RadioButton(selected = reason == r, onClick = null)
                        Spacer(Modifier.width(Spacing.sm))
                        Text(r.label, style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { reason?.let(vm::appeal) },
                enabled = left > 0 && reason != null,
                modifier = Modifier.heightIn(min = TouchTarget).testTag("confirm-appeal"),
            ) { Text(tr("送出申訴", "Send appeal")) }
        },
        dismissButton = {
            TextButton(onClick = vm::closeAppeal, modifier = Modifier.heightIn(min = TouchTarget)) { Text(tr("取消", "Cancel")) }
        },
    )
}

/**
 * The pause button's text. Pauses share one [FocusRules.PAUSE_BUDGET_MS] budget, so a first pause
 * left to run out uses it all: then 剩 1 次 with a greyed-out button read like a bug (0.83.5).
 */
internal fun pauseLabel(session: com.islandsurvival.app.domain.FocusSession): String {
    val count = FocusRules.MAX_PAUSES - session.pauseCount
    val budget = FocusEngine.pauseBudgetLeftMs(session)
    return when {
        count <= 0 -> tr("暫停次數用完了", "No pauses left")
        budget <= 0 -> tr("暫停時間用完了（共 ${FocusRules.PAUSE_BUDGET_MS / 60_000} 分鐘）", "Pause time used up (${FocusRules.PAUSE_BUDGET_MS / 60_000} min in all)")
        else -> tr("暫停（剩 $count 次・${formatMs(budget)}）", "Pause ($count left, ${formatMs(budget)})")
    }
}
