package com.islandsurvival.app.ui

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material3.AlertDialog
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

private val emergencyReasons = listOf("家人或他人需要我", "工作／學校緊急事務", "安全或健康問題", "其他緊急狀況")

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
        val left = if (paused || reduced) remaining else (remaining - (frameElapsed - now.elapsedMs)).coerceIn(0L, remaining)
        1f - left.toFloat() / session.targetMs
    }
    val emergencyLeft = player?.emergencyLeft(LocalDate.now()) ?: 0

    Column(
        Modifier.fillMaxSize().padding(Spacing.xl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.lg),
    ) {
        Spacer(Modifier.size(Spacing.lg))
        Text(
            if (paused) "已暫停" else "專注中",
            style = MaterialTheme.typography.headlineSmall,
            color = if (paused) game.hpWarn else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.semantics { heading() },
        )
        ProgressRing(
            fraction = ringFraction,
            color = if (paused) game.hpWarn else MaterialTheme.colorScheme.primary,
            stroke = 5.dp,
            track = MaterialTheme.colorScheme.outlineVariant,
            amplitude = 0f,
            modifier = Modifier.size(264.dp).semantics { stateDescription = "剩餘 ${formatMs(remaining)}" },
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(formatMs(remaining), style = MaterialTheme.typography.displayLarge, fontFamily = FontFamily.Monospace, maxLines = 1, softWrap = false)
                Text("目標 ${session.targetMinutes} 分鐘", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Text(
            if (paused) "暫停額度還剩 ${formatMs(FocusEngine.pauseBudgetLeftMs(session) - FocusEngine.openPauseMs(session, now))}，用完會自動繼續"
            else "放下手機吧，島民正在等你回來",
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center,
        )
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainer,
            shape = MaterialTheme.shapes.medium,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Row(Modifier.padding(horizontal = Spacing.md, vertical = Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                GlyphIcon(
                    Glyph.SHIELD, contentDescription = null, size = IconSize.md,
                    tint = if (vm.blockerEnabled && blocked.isNotEmpty()) game.success else MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    "  " + when {
                        blocked.isEmpty() -> "沒有封印 App（只計時，不會扣 HP）"
                        vm.blockerEnabled && !paused -> "已封印 ${blocked.size} 個 App，打開會看到封印畫面"
                        vm.blockerEnabled && paused -> "暫停中：封印的 App 暫時可以使用"
                        vm.hasUsageAccess -> "已封印 ${blocked.size} 個 App，結束時會檢查"
                        else -> "未監測封印 App（只計時，不會扣 HP）"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (session.crossedReboot) HelpText("偵測到裝置重開機，本場將以保守方式結算", color = game.hpWarn)
        if (session.clockChanged) HelpText("偵測到系統時間被更改，計時以開機時鐘為準", color = game.hpWarn)

        Spacer(Modifier.weight(1f))

        if (paused) {
            Button(
                onClick = vm::resume,
                shape = MaterialTheme.shapes.large,
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
            ) {
                GlyphIcon(Glyph.PLAY, contentDescription = null, size = IconSize.md)
                Spacer(Modifier.width(Spacing.sm))
                Text("繼續專注", style = MaterialTheme.typography.titleMedium)
            }
        } else {
            FilledTonalButton(
                onClick = vm::pause,
                enabled = FocusEngine.canPause(session),
                shape = MaterialTheme.shapes.large,
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
            ) {
                GlyphIcon(Glyph.PAUSE, contentDescription = null, size = IconSize.md)
                Spacer(Modifier.width(Spacing.sm))
                Text("暫停（剩 ${FocusRules.MAX_PAUSES - session.pauseCount} 次）", style = MaterialTheme.typography.titleMedium)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
            OutlinedButton(
                onClick = { confirmAbandon = true },
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.weight(1f).heightIn(min = TouchTarget).testTag("btn-abandon"),
            ) {
                Text("放棄")
            }
            OutlinedButton(
                onClick = { showEmergency = true },
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.weight(1f).heightIn(min = TouchTarget),
            ) {
                Text("緊急退出（$emergencyLeft）")
            }
        }
    }

    if (confirmAbandon) {
        AlertDialog(
            onDismissRequest = { confirmAbandon = false },
            title = { Text("確定要放棄嗎？") },
            text = {
                val remaining = FocusRewards.remainingMinutes(FocusEngine.activeMs(session, vm.now()), session.targetMs)
                Text(
                    "還剩 $remaining 分鐘，放棄會扣 HP 和金幣。\n真的有急事請用「緊急退出」。",
                )
            },
            confirmButton = {
                TextButton(onClick = { confirmAbandon = false; vm.abandon() }, modifier = Modifier.heightIn(min = TouchTarget).testTag("confirm-abandon")) {
                    Text("放棄", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmAbandon = false }, modifier = Modifier.heightIn(min = TouchTarget)) { Text("繼續專注") }
            },
        )
    }

    if (showEmergency) {
        var reason by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { showEmergency = false },
            title = { Text("緊急退出") },
            text = {
                Column {
                    if (emergencyLeft <= 0) {
                        Text("今天的緊急退出用完了，只能「放棄」。")
                    } else {
                        Text("不扣分也沒獎勵，今天剩 $emergencyLeft 次。原因：")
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
                ) { Text("確認退出") }
            },
            dismissButton = {
                TextButton(onClick = { showEmergency = false }, modifier = Modifier.heightIn(min = TouchTarget)) { Text("取消") }
            },
        )
    }
}

// ---------------------------------------------------------------------------------------
// Result (full screen)
// ---------------------------------------------------------------------------------------

private val timeFormat = SimpleDateFormat("HH:mm:ss", Locale.getDefault())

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
                            FocusStatus.COMPLETED -> "專注完成！"
                            FocusStatus.UNVERIFIED -> "專注完成（未完整驗證）"
                            FocusStatus.ABANDONED ->
                                if (s.emergencyReason?.startsWith(com.islandsurvival.app.domain.FocusRules.SEALED_PREFIX) == true) "專注失敗" else "已放棄"
                            FocusStatus.EMERGENCY -> "緊急退出"
                            else -> "結算中…"
                        },
                        style = MaterialTheme.typography.headlineMedium,
                        modifier = Modifier.semantics { heading(); liveRegion = LiveRegionMode.Polite },
                    )
                    HelpText("${s.effectiveMinutes ?: 0} / ${s.targetMinutes} 分鐘有效專注")
                }
            }
            if (!s.settled) {
                item { CircularProgressIndicator() }
                return@LazyColumn
            }
            item(key = "rewards") {
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    RewardTile(Badge.STAR, "經驗", signed(s.xpGained ?: 0), Modifier.weight(1f))
                    RewardTile(Badge.COIN, "金幣", signed(s.coinsGained ?: 0), Modifier.weight(1f))
                    RewardTile(Badge.HEART, "HP", signed(s.hpDelta ?: 0), Modifier.weight(1f))
                }
            }
            vm.daily?.let { d ->
                item(key = "today") {
                    AppCard {
                        SectionTitle("今日進度") { Text("${d.minutes} / ${d.goal} 分", style = MaterialTheme.typography.labelLarge) }
                        LinearMeter(d.minutes / d.goal.toFloat(), if (d.goalReached) game.success else MaterialTheme.colorScheme.primary)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            BadgeIcon(Badge.FLAME, contentDescription = null, size = IconSize.sm)
                            Spacer(Modifier.width(Spacing.xs))
                            Text("連續 ${d.streak.count} 天", style = MaterialTheme.typography.bodyMedium)
                        }
                        if (d.goalReached && !d.chestOpened) HelpText("今日目標達成！到「今日」打開寶箱", color = MaterialTheme.colorScheme.onSurface)
                    }
                }
            }
            if (s.disaster) {
                item(key = "disaster") {
                    AppCard(color = MaterialTheme.colorScheme.errorContainer) {
                        Text("大火燒過了整座島", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onErrorContainer)
                        Text(
                            "HP 歸零，整座島燒焦了。建築都還在，專注或花金幣就能修復。",
                            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onErrorContainer,
                        )
                    }
                }
            }
            val attempts = events.filter { it.type == "BLOCKED" }
            if (attempts.isNotEmpty()) {
                item(key = "blocks") {
                    AppCard {
                        SectionTitle("封鎖紀錄")
                        Text("幫你擋下了 ${attempts.size} 次，不扣 HP", style = MaterialTheme.typography.bodyLarge)
                        attempts.groupBy { it.packageName }.forEach { (p, list) -> HelpText("${vm.labelFor(p)}：${list.size} 次") }
                    }
                }
            }
            val violations = events.filter { it.type == "VIOLATION" }
            item(key = "violations") {
                AppCard {
                    SectionTitle("封印 App 紀錄")
                    when {
                        s.monitoringAvailable != true -> HelpText("本場未監測")
                        violations.isEmpty() -> Text("沒有使用封印的 App，太棒了！", style = MaterialTheme.typography.bodyLarge)
                        else -> violations.forEach { e ->
                            // Penalties escalate: the k-th penalised violation costs 10·k.
                            val k = violations.takeWhile { it !== e }.count { it.penalized } + 1
                            val appealed = com.islandsurvival.app.domain.AppealRules.reasonOf(e.details)
                            ListRow(
                                title = "${vm.labelFor(e.packageName)}　${formatMs(e.endMs - e.startMs)}",
                                supporting = timeFormat.format(Date(e.startMs)) + "・" +
                                    (if (e.confidence == Confidence.HIGH.name) "已確認" else "不確定（不扣血）") +
                                    (if (e.penalized) "・HP −${HpRules.violationCost(k)}" else "") +
                                    (if (appealed != null) "・已申訴，HP 已退回" else ""),
                                glyph = Glyph.EYE,
                                glyphTint = if (e.penalized && appealed == null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                                trailing = if (e.penalized && appealed == null) {
                                    {
                                        TextButton(
                                            onClick = { vm.openAppeal(e.id) },
                                            modifier = Modifier.heightIn(min = TouchTarget).testTag("appeal-${e.id}"),
                                        ) { Text("申訴") }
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
                        SectionTitle("說明")
                        notes.forEach { HelpText("・$it") }
                        if (status == FocusStatus.EMERGENCY) s.emergencyReason?.let { HelpText("緊急退出原因：$it") }
                    }
                }
            }
            if (vm.shortSessions) {
                item(key = "diag") {
                    var diag by remember(sessionId) { mutableStateOf<List<String>?>(null) }
                    LaunchedEffect(sessionId) { diag = vm.diagnose(sessionId) }
                    AppCard {
                        SectionTitle("偵測診斷（測試工具）")
                        HelpText("如果偵測結果不對，請截圖這一塊。")
                        (diag ?: listOf("查詢中…")).forEach {
                            Text(it, style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
        Surface(color = MaterialTheme.colorScheme.surface) {
            Button(
                onClick = { vm.route = Route.Tabs; vm.selectTab(Tab.ISLAND) },
                shape = MaterialTheme.shapes.large,
                modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.lg, vertical = Spacing.md).heightIn(min = 56.dp).testTag("btn-back-island"),
            ) { Text("回到島嶼", style = MaterialTheme.typography.titleMedium) }
        }
    }
    if (vm.appealEvent != null) AppealDialog(vm)
}

@Composable
private fun RewardTile(badge: Badge, label: String, value: String, modifier: Modifier) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = MaterialTheme.shapes.large,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier,
    ) {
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
        ScreenHeader("選擇封印的 App", "已選 ${blocked.size} 個", onBack = { vm.route = Route.Tabs })
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            label = { Text("搜尋 App") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.lg),
        )
        HelpText(
            "只看哪個 App 在前景，不讀內容",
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
                                Text("常見分心 App", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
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
            ) { Text("完成（已選 ${blocked.size} 個）") }
        }
    }
}

/** Appeal a penalised violation: pick a reason; it returns that violation's HP. */
@Composable
private fun AppealDialog(vm: GameViewModel) {
    var reason by remember { mutableStateOf<com.islandsurvival.app.domain.AppealRules.Reason?>(null) }
    val left = vm.appealsLeft
    androidx.compose.material3.AlertDialog(
        onDismissRequest = vm::closeAppeal,
        title = { Text("申訴這筆紀錄") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs), modifier = Modifier.selectableGroup()) {
                HelpText(
                    if (left > 0) "成立後會退回這次扣的 HP。7 天內還能申訴 $left 次。"
                    else "7 天內的申訴次數用完了，過幾天再試。",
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
            ) { Text("送出申訴") }
        },
        dismissButton = {
            TextButton(onClick = vm::closeAppeal, modifier = Modifier.heightIn(min = TouchTarget)) { Text("取消") }
        },
    )
}
