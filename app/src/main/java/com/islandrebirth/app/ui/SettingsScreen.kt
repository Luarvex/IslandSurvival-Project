package com.islandrebirth.app.ui

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.islandrebirth.app.BuildConfigInfo
import com.islandrebirth.app.domain.DailyRules
import com.islandrebirth.app.domain.FocusStatus
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val dateFormat = SimpleDateFormat("MM/dd HH:mm", Locale.getDefault())

@Composable
fun SettingsScreen(vm: GameViewModel) {
    val context = LocalContext.current
    val recent by vm.recentSessions.collectAsState()
    val blocked by vm.blockedApps.collectAsState()
    var confirmClear by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize()) {
        Header("設定與紀錄") { vm.screen = Screen.Home }
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SectionCard("每日目標") {
                val goal = vm.daily?.goal ?: DailyRules.DEFAULT_GOAL
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    DailyRules.GOAL_OPTIONS.forEach { m ->
                        FilterChip(selected = goal == m, onClick = { vm.setDailyGoal(m) }, label = { Text("$m") })
                    }
                }
                Text(
                    "每天專注達到目標，就能開寶箱、累積連續天數。目標內每分鐘 ${DailyRules.COINS_IN_GOAL} 金幣，" +
                        "超過目標 ${DailyRules.COINS_OVER_GOAL} 金幣，超過兩倍不再給金幣：分散到每天比一次刷很久划算。",
                    color = IslandColors.TextDim, fontSize = 12.sp,
                )
            }

            SectionCard("權限") {
                PermissionRow("使用情況存取", vm.hasUsageAccess) { context.startActivity(vm.usageSettingsIntent()) }
                PermissionRow("封鎖模式（無障礙）", vm.blockerEnabled) { context.startActivity(vm.blockerSettingsIntent()) }
                PermissionRow("完成提醒通知", vm.canNotify) {
                    context.startActivity(
                        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                    )
                }
                Text("都可以隨時在系統設定中關閉；關閉後 App 仍可正常計時。", color = IslandColors.TextDim, fontSize = 12.sp)
            }

            SectionCard("封印的 App（${blocked.size}）") {
                OutlinedButton(onClick = { vm.screen = Screen.AppPicker }) { Text("管理黑名單") }
            }

            SectionCard("最近紀錄") {
                if (recent.isEmpty()) {
                    Text("還沒有紀錄，開始第一場專注吧！", color = IslandColors.TextDim, fontSize = 13.sp)
                }
                recent.forEach { s ->
                    Row(Modifier.fillMaxWidth()) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                "${dateFormat.format(Date(s.wallStartMs))}　${statusLabel(FocusStatus.valueOf(s.status))}",
                                fontSize = 14.sp,
                            )
                            Text(
                                "${s.effectiveMinutes ?: 0}/${s.targetMinutes} 分",
                                fontSize = 12.sp, color = IslandColors.TextDim,
                            )
                        }
                        Text(
                            "${signed(s.xpGained ?: 0)} XP  ${signed(s.coinsGained ?: 0)}💰  HP ${signed(s.hpDelta ?: 0)}",
                            fontSize = 12.sp, color = IslandColors.TextDim,
                        )
                    }
                }
            }

            SectionCard("隱私") {
                listOf(
                    "這個 App 沒有網路權限，資料不會離開你的手機。",
                    "只會讀取「黑名單 App 何時在前景」的時間，不讀內容、訊息、密碼或畫面。",
                    "封鎖模式只知道「哪個 App 跑到前景」，只在專注進行中，在你選的 App 上蓋一層封印畫面。",
                    "解除安裝或按下方按鈕即可刪除全部資料。",
                ).forEach { Text("• $it", fontSize = 13.sp, color = IslandColors.TextDim) }
            }

            SectionCard("測試工具") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("允許 1 分鐘專注", fontSize = 14.sp)
                        Text("方便試玩完整流程，正式版會移除", fontSize = 12.sp, color = IslandColors.TextDim)
                    }
                    Switch(checked = vm.shortSessions, onCheckedChange = vm::updateShortSessions)
                }
            }

            SectionCard("資料") {
                OutlinedButton(onClick = { confirmClear = true }) { Text("清除所有資料", color = IslandColors.Hp) }
            }

            Text("版本 ${BuildConfigInfo.versionName(context)}", color = IslandColors.TextDim, fontSize = 12.sp)
        }
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("清除所有資料？") },
            text = { Text("島嶼、等級、金幣、紀錄與黑名單都會被刪除，無法復原。") },
            confirmButton = {
                TextButton(onClick = { confirmClear = false; vm.clearAllData() }) { Text("清除", color = IslandColors.Hp) }
            },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("取消") } },
        )
    }
}

@Composable
private fun PermissionRow(name: String, granted: Boolean, onOpen: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            (if (granted) "✅ " else "⚠ ") + name,
            modifier = Modifier.weight(1f),
            color = if (granted) IslandColors.HpOk else IslandColors.Warn,
        )
        TextButton(onClick = onOpen) { Text(if (granted) "管理" else "開啟") }
    }
}
