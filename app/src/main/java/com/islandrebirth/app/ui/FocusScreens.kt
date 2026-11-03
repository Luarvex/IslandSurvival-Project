package com.islandrebirth.app.ui

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.islandrebirth.app.domain.Confidence
import com.islandrebirth.app.domain.DailyRules
import com.islandrebirth.app.domain.EconomyRules
import com.islandrebirth.app.domain.FocusEngine
import com.islandrebirth.app.domain.FocusRules
import com.islandrebirth.app.domain.FocusSession
import com.islandrebirth.app.domain.FocusStatus
import com.islandrebirth.app.domain.ViolationJudge
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.time.LocalDate
import java.util.Date
import java.util.Locale

// ---------------------------------------------------------------------------------------
// Setup
// ---------------------------------------------------------------------------------------

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SetupScreen(vm: GameViewModel) {
    val context = LocalContext.current
    val blocked by vm.blockedApps.collectAsState()
    var minutes by rememberSaveable { mutableIntStateOf(25) }
    var showBlockerInfo by remember { mutableStateOf(false) }
    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        vm.refreshPermissions()
    }

    Column(Modifier.fillMaxSize()) {
        Header("設定專注") { vm.screen = Screen.Home }
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SectionCard("專注時長") {
                val presets = (if (vm.shortSessions) listOf(1) else emptyList()) + FocusRules.PRESET_MINUTES
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    presets.forEach { m ->
                        FilterChip(
                            selected = minutes == m,
                            onClick = { minutes = m },
                            label = { Text(if (m == 1) "1 分（測試）" else "$m 分") },
                        )
                    }
                }
                Text("自訂：$minutes 分鐘", color = IslandColors.TextDim, fontSize = 13.sp)
                Slider(
                    value = minutes.coerceAtLeast(5).toFloat(),
                    onValueChange = { minutes = (it / 5).toInt() * 5 },
                    valueRange = 5f..FocusRules.MAX_MINUTES.toFloat(),
                    steps = (FocusRules.MAX_MINUTES - 5) / 5 - 1,
                )
                Text("新手建議 15～30 分鐘。自訂時長永遠免費。", color = IslandColors.TextDim, fontSize = 12.sp)
            }

            SectionCard("封印的 App（${blocked.size}）") {
                if (blocked.isEmpty()) {
                    Text("還沒有選擇。可以只計時，但不會偵測違規。", color = IslandColors.TextDim, fontSize = 13.sp)
                } else {
                    Text(blocked.joinToString("、") { it.label }, fontSize = 14.sp)
                }
                OutlinedButton(onClick = { vm.screen = Screen.AppPicker }) { Text("選擇要封印的 App") }
            }

            SectionCard("封鎖模式") {
                if (vm.blockerEnabled) {
                    Text("✅ 已開啟：專注中打開封印的 App 會被封印畫面蓋住", color = IslandColors.HpOk)
                    Text("真的需要用時，可以直接在封印畫面上暫停專注（每場 2 次）。", color = IslandColors.TextDim, fontSize = 12.sp)
                } else {
                    Text("⚠ 未開啟：封印的 App 還是打得開，只會在結束時檢查", color = IslandColors.Warn)
                    Button(onClick = { showBlockerInfo = true }) { Text("開啟封鎖模式") }
                    Text(
                        "如果系統說「受限制的設定」或開關按不下去：到 App 資訊 → 右上角 ⋮ → 「允許受限制的設定」，再回來開啟。",
                        color = IslandColors.TextDim, fontSize = 12.sp,
                    )
                    TextButton(onClick = { context.startActivity(vm.appInfoIntent()) }) { Text("打開孤島重生的 App 資訊") }
                }
            }

            SectionCard("監測狀態") {
                if (vm.hasUsageAccess) {
                    Text("✅ 已授權「使用情況存取」", color = IslandColors.HpOk)
                    Text(
                        "專注結束時，App 會一次查詢這段時間黑名單 App 是否被開啟（只看 App 名稱與時間，不讀任何內容）。",
                        color = IslandColors.TextDim, fontSize = 12.sp,
                    )
                } else {
                    Text("⚠ 尚未授權「使用情況存取」", color = IslandColors.Warn)
                    Text(
                        "沒有授權也能正常計時與領獎，只是不會偵測違規，也不會因此扣 HP。",
                        color = IslandColors.TextDim, fontSize = 12.sp,
                    )
                    OutlinedButton(onClick = { context.startActivity(vm.usageSettingsIntent()) }) {
                        Text("前往授權（找到「孤島重生」並開啟）")
                    }
                }
                if (!vm.canNotify) {
                    Text("🔔 通知未開啟：專注結束時不會提醒你。", color = IslandColors.TextDim, fontSize = 12.sp)
                    OutlinedButton(onClick = {
                        if (Build.VERSION.SDK_INT >= 33) {
                            notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            context.startActivity(
                                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                                    .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName),
                            )
                        }
                    }) { Text("開啟完成提醒") }
                }
            }

            SectionCard("規則") {
                RuleLine("✅ 完成：今日目標內每分鐘 +${DailyRules.COINS_IN_GOAL} 金幣、超過目標 +${DailyRules.COINS_OVER_GOAL}、超過兩倍不再給金幣；15 分以上 HP +${EconomyRules.HP_COMPLETE_SHORT}，45 分以上 HP +${EconomyRules.HP_COMPLETE_LONG}")
                RuleLine("🌅 每天第一次完成：HP +${EconomyRules.HP_DAILY_FIRST_COMPLETION}；達成今日目標可開寶箱、延續連續天數")
                RuleLine("⏸ 暫停：每場最多 ${FocusRules.MAX_PAUSES} 次、合計 ${FocusRules.PAUSE_BUDGET_MS / 60_000} 分鐘，超過自動繼續")
                RuleLine("📵 黑名單 App 連續使用超過 ${ViolationJudge.GRACE_MS / 1000} 秒算違規：HP ${EconomyRules.HP_VIOLATION}（每場最多計 ${EconomyRules.MAX_PENALIZED_VIOLATIONS} 次）")
                RuleLine("🏳 放棄：HP ${EconomyRules.HP_ABANDON}，已專注時間給一半 XP")
                RuleLine("🚨 緊急退出：不扣 HP、不給獎勵，每天 ${EconomyRules.EMERGENCY_PER_DAY} 次")
            }
        }
        if (showBlockerInfo) {
            AlertDialog(
                onDismissRequest = { showBlockerInfo = false },
                title = { Text("開啟封鎖模式") },
                text = {
                    Text(
                        "孤島重生會使用 Android 的「無障礙」權限來封鎖 App：\n\n" +
                            "• 只會知道「現在是哪個 App 跑到前景」\n" +
                            "• 不會讀取螢幕內容、文字、訊息或密碼\n" +
                            "• 只在專注進行中，在你選的 App 上蓋一層封印畫面；平常不做任何事\n" +
                            "• App 沒有網路權限，資料不會離開手機\n\n" +
                            "下一步會打開系統的無障礙設定，請找到「孤島重生：專注封鎖」並開啟。可以隨時關閉。",
                    )
                },
                confirmButton = {
                    TextButton(onClick = {
                        showBlockerInfo = false
                        context.startActivity(vm.blockerSettingsIntent())
                    }) { Text("前往設定") }
                },
                dismissButton = { TextButton(onClick = { showBlockerInfo = false }) { Text("先不要") } },
            )
        }
        Button(
            onClick = { vm.startFocus(minutes) },
            modifier = Modifier.fillMaxWidth().padding(16.dp).height(56.dp),
            shape = RoundedCornerShape(12.dp),
        ) { Text("開始專注 $minutes 分鐘", fontSize = 18.sp, fontWeight = FontWeight.Bold) }
    }
}

@Composable
private fun RuleLine(text: String) = Text(text, fontSize = 13.sp, color = IslandColors.TextDim)

// ---------------------------------------------------------------------------------------
// App picker
// ---------------------------------------------------------------------------------------

@Composable
fun AppPickerScreen(vm: GameViewModel) {
    LaunchedEffect(Unit) { vm.loadInstalledApps() }
    val blocked by vm.blockedApps.collectAsState()
    val blockedSet = blocked.map { it.packageName }.toSet()
    var query by rememberSaveable { mutableStateOf("") }
    val apps = vm.installedApps

    Column(Modifier.fillMaxSize()) {
        Header("選擇要封印的 App") { vm.screen = Screen.Setup }
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            label = { Text("搜尋") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        )
        Text(
            "只會記錄這些 App 何時在前景，不會讀取內容、訊息或畫面。",
            color = IslandColors.TextDim, fontSize = 12.sp,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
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
                        Modifier.fillMaxWidth().clickable { vm.setBlocked(app, !checked) }.padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (app.icon != null) {
                            Image(app.icon.asImageBitmap(), contentDescription = null, modifier = Modifier.size(36.dp))
                        } else {
                            Box(Modifier.size(36.dp))
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(app.label, fontSize = 15.sp)
                            if (app.suggested) Text("常見分心 App", color = IslandColors.Warn, fontSize = 11.sp)
                        }
                        Checkbox(checked = checked, onCheckedChange = { vm.setBlocked(app, it) })
                    }
                }
            }
        }
        Button(onClick = { vm.screen = Screen.Setup }, modifier = Modifier.fillMaxWidth().padding(16.dp)) {
            Text("完成（已選 ${blocked.size} 個）")
        }
    }
}

// ---------------------------------------------------------------------------------------
// Running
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
    val player by vm.player.collectAsState()
    val blocked by vm.blockedApps.collectAsState()
    var confirmAbandon by remember { mutableStateOf(false) }
    var showEmergency by remember { mutableStateOf(false) }

    val remaining = FocusEngine.remainingMs(session, now)
    val progress = 1f - remaining.toFloat() / session.targetMs
    val paused = session.status == FocusStatus.PAUSED
    val emergencyLeft = player?.emergencyLeft(LocalDate.now()) ?: 0

    Column(
        Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Spacer(Modifier.height(12.dp))
        Text(
            if (paused) "已暫停" else "專注中",
            fontSize = 22.sp, fontWeight = FontWeight.Bold,
            color = if (paused) IslandColors.Warn else IslandColors.Sand,
        )
        Box(Modifier.size(260.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                val stroke = 18.dp.toPx()
                val inset = stroke / 2
                val arcSize = Size(size.width - stroke, size.height - stroke)
                drawArc(Color(0x33FFFFFF), 0f, 360f, false, Offset(inset, inset), arcSize, style = Stroke(stroke))
                drawArc(
                    if (paused) IslandColors.Warn else IslandColors.Leaf,
                    -90f, 360f * progress, false, Offset(inset, inset), arcSize,
                    style = Stroke(stroke, cap = StrokeCap.Round),
                )
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(formatMs(remaining), fontSize = 56.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                Text("目標 ${session.targetMinutes} 分鐘", color = IslandColors.TextDim)
            }
        }

        val statusText = when {
            paused -> "暫停額度還剩 ${formatMs(FocusEngine.pauseBudgetLeftMs(session) - FocusEngine.openPauseMs(session, now))}，用完會自動繼續"
            else -> "放下手機吧，島民正在等你回來 🌴"
        }
        Text(statusText, color = IslandColors.TextDim, textAlign = TextAlign.Center)
        Text(
            when {
                blocked.isEmpty() -> "沒有封印 App（只計時，不會扣 HP）"
                vm.blockerEnabled && !paused -> "🔒 已封印 ${blocked.size} 個 App，打開會看到封印畫面"
                vm.blockerEnabled && paused -> "暫停中：封印的 App 暫時可以使用"
                vm.hasUsageAccess -> "📵 已封印 ${blocked.size} 個 App，結束時會檢查（未開封鎖模式）"
                else -> "未監測黑名單 App（只計時，不會扣 HP）"
            },
            color = IslandColors.TextDim, fontSize = 13.sp, textAlign = TextAlign.Center,
        )
        if (session.crossedReboot) {
            Text("⚠ 偵測到裝置重開機，本場將以保守方式結算", color = IslandColors.Warn, fontSize = 13.sp)
        }
        if (session.clockChanged) {
            Text("⚠ 偵測到系統時間被更改，計時以開機時鐘為準", color = IslandColors.Warn, fontSize = 13.sp)
        }

        Spacer(Modifier.weight(1f))

        if (paused) {
            Button(onClick = vm::resume, modifier = Modifier.fillMaxWidth().height(52.dp)) { Text("繼續專注", fontSize = 17.sp) }
        } else {
            val left = FocusRules.MAX_PAUSES - session.pauseCount
            OutlinedButton(
                onClick = vm::pause,
                enabled = FocusEngine.canPause(session),
                modifier = Modifier.fillMaxWidth().height(52.dp),
            ) { Text("暫停（剩 $left 次）") }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedButton(onClick = { confirmAbandon = true }, modifier = Modifier.weight(1f)) { Text("放棄") }
            OutlinedButton(onClick = { showEmergency = true }, modifier = Modifier.weight(1f)) { Text("緊急退出（$emergencyLeft）") }
        }
    }

    if (confirmAbandon) {
        AlertDialog(
            onDismissRequest = { confirmAbandon = false },
            title = { Text("確定要放棄嗎？") },
            text = { Text("放棄會 HP ${EconomyRules.HP_ABANDON}，已專注的時間只給一半 XP、不給金幣。\n\n如果是真的有急事，請改用「緊急退出」，不會扣 HP。") },
            confirmButton = {
                TextButton(onClick = { confirmAbandon = false; vm.abandon() }) { Text("放棄", color = IslandColors.Hp) }
            },
            dismissButton = { TextButton(onClick = { confirmAbandon = false }) { Text("繼續專注") } },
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
                        Text("今天的緊急退出次數已用完（每天 ${EconomyRules.EMERGENCY_PER_DAY} 次）。如需離開，請使用「放棄」。")
                    } else {
                        Text("不扣 HP，但本場不發獎勵。今天還剩 $emergencyLeft 次。請選擇原因：")
                        Spacer(Modifier.height(8.dp))
                        emergencyReasons.forEach { r ->
                            Row(
                                Modifier.fillMaxWidth().selectable(selected = reason == r, onClick = { reason = r }),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                RadioButton(selected = reason == r, onClick = { reason = r })
                                Text(r)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = emergencyLeft > 0 && reason != null,
                    onClick = { showEmergency = false; vm.emergencyExit(reason!!) },
                ) { Text("確認退出") }
            },
            dismissButton = { TextButton(onClick = { showEmergency = false }) { Text("取消") } },
        )
    }
}

// ---------------------------------------------------------------------------------------
// Result
// ---------------------------------------------------------------------------------------

private val timeFormat = SimpleDateFormat("HH:mm:ss", Locale.getDefault())

@Composable
fun ResultScreen(vm: GameViewModel, sessionId: Long) {
    val session by vm.observeSession(sessionId).collectAsState(initial = null)
    val events by vm.observeEvents(sessionId).collectAsState(initial = emptyList())
    val s = session ?: return
    val status = FocusStatus.valueOf(s.status)

    Column(Modifier.fillMaxSize()) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val title = when (status) {
                FocusStatus.COMPLETED -> "🎉 專注完成！"
                FocusStatus.UNVERIFIED -> "✅ 專注完成（未完整驗證）"
                FocusStatus.ABANDONED -> "🏳 已放棄"
                FocusStatus.EMERGENCY -> "🚨 緊急退出"
                else -> "結算中…"
            }
            Spacer(Modifier.height(8.dp))
            Text(title, fontSize = 26.sp, fontWeight = FontWeight.Bold, color = IslandColors.Sand)

            if (!s.settled) {
                CircularProgressIndicator()
                return@Column
            }

            SectionCard("本場結算") {
                ResultRow("有效專注", "${s.effectiveMinutes ?: 0} / ${s.targetMinutes} 分鐘")
                ResultRow("經驗值", "${signed(s.xpGained ?: 0)} XP", IslandColors.Sand)
                ResultRow("金幣", "${signed(s.coinsGained ?: 0)} 💰", IslandColors.Coin)
                val hp = s.hpDelta ?: 0
                ResultRow("HP", signed(hp), if (hp < 0) IslandColors.Hp else IslandColors.HpOk)
            }

            vm.daily?.let { d ->
                SectionCard("今日進度") {
                    Text(
                        "${d.minutes} / ${d.goal} 分鐘" + if (d.goalReached) "  ✓ 已達成" else "（還差 ${d.goal - d.minutes} 分）",
                        fontWeight = FontWeight.Bold,
                        color = if (d.goalReached) IslandColors.HpOk else Color.White,
                    )
                    Text("🔥 連續 ${d.streak.count} 天", color = IslandColors.Warn, fontSize = 13.sp)
                    if (d.goalReached && !d.chestOpened) {
                        Text("回到島上打開今日寶箱吧！", color = IslandColors.Coin, fontSize = 13.sp)
                    }
                }
            }

            if (s.disaster) {
                SectionCard("🔥 島上發生火災") {
                    Text("HP 歸零引發了一場火災，部分土地變得焦黑。建築和你買的東西都還在，完成專注或花金幣就能修復。", fontSize = 14.sp)
                }
            }

            val attempts = events.filter { it.type == "BLOCKED" }
            if (attempts.isNotEmpty()) {
                SectionCard("🛡 封鎖紀錄") {
                    Text("幫你擋下了 ${attempts.size} 次，不扣 HP。", color = IslandColors.HpOk)
                    attempts.groupBy { it.packageName }.forEach { (p, list) ->
                        Text("${vm.labelFor(p)}：${list.size} 次", fontSize = 13.sp, color = IslandColors.TextDim)
                    }
                }
            }

            val violations = events.filter { it.type == "VIOLATION" }
            SectionCard("黑名單 App 紀錄") {
                when {
                    s.monitoringAvailable != true -> Text("本場未監測。", color = IslandColors.TextDim, fontSize = 13.sp)
                    violations.isEmpty() -> Text("沒有使用黑名單 App，太棒了！", color = IslandColors.HpOk)
                    else -> violations.forEach { e ->
                        val conf = if (e.confidence == Confidence.HIGH.name) "已確認" else "不確定（不扣血）"
                        Column {
                            Text("${vm.labelFor(e.packageName)}　${timeFormat.format(Date(e.startMs))}　${formatMs(e.endMs - e.startMs)}", fontSize = 14.sp)
                            Text(
                                conf + if (e.penalized) "・HP ${EconomyRules.HP_VIOLATION}" else "",
                                fontSize = 12.sp,
                                color = if (e.penalized) IslandColors.Hp else IslandColors.TextDim,
                            )
                        }
                    }
                }
            }

            val notes = s.notes?.split("\n")?.filter { it.isNotBlank() }.orEmpty()
            if (notes.isNotEmpty()) {
                SectionCard("說明") {
                    notes.forEach { Text("• $it", fontSize = 13.sp, color = IslandColors.TextDim) }
                }
            }
            if (vm.shortSessions) {
                var diag by remember(sessionId) { mutableStateOf<List<String>?>(null) }
                LaunchedEffect(sessionId) { diag = vm.diagnose(sessionId) }
                SectionCard("偵測診斷（測試工具）") {
                    Text("如果偵測結果不對，請截圖這一塊。", color = IslandColors.TextDim, fontSize = 12.sp)
                    (diag ?: listOf("查詢中…")).forEach {
                        Text(it, fontSize = 12.sp, fontFamily = FontFamily.Monospace, color = IslandColors.TextDim)
                    }
                }
            }
            if (s.emergencyReason != null) {
                Text("緊急退出原因：${s.emergencyReason}", fontSize = 13.sp, color = IslandColors.TextDim)
            }
        }
        Button(
            onClick = { vm.screen = Screen.Home },
            modifier = Modifier.fillMaxWidth().padding(16.dp).height(52.dp),
        ) { Text("回到島嶼", fontSize = 17.sp) }
    }
}

@Composable
private fun ResultRow(label: String, value: String, color: Color = Color.White) {
    Row(Modifier.fillMaxWidth()) {
        Text(label, color = IslandColors.TextDim, modifier = Modifier.weight(1f))
        Text(value, color = color, fontWeight = FontWeight.Bold)
    }
}
