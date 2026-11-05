package com.islandsurvival.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.islandsurvival.app.domain.AccountRules
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Settings: sign in (Google or username + password) and the cloud save. */
@Composable
fun AccountCard(vm: GameViewModel) {
    val context = LocalContext.current
    var passwordDialog by remember { mutableStateOf(false) }
    AppCard(Modifier.testTag("account-settings")) {
        SectionTitle("帳號與雲端存檔") {
            if (vm.cloudBusy) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
        }
        when {
            !vm.cloudConfigured -> HelpText("雲端功能尚未設定。不登入也可以照常離線玩。")
            !vm.cloudSignedIn -> {
                HelpText("登入後，島嶼會備份到雲端；換手機時登入同一個帳號就能拿回來。不登入也可以照常玩。")
                if (vm.googleReady) {
                    Button(
                        onClick = { vm.signInWithGoogle(context) },
                        enabled = !vm.cloudBusy,
                        shapes = ButtonDefaults.shapes(),
                        modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget).testTag("sign-in-google"),
                    ) { Text("用 Google 登入") }
                }
                OutlinedButton(
                    onClick = { passwordDialog = true },
                    enabled = !vm.cloudBusy,
                    modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget).testTag("sign-in-password"),
                ) { Text("帳號密碼登入／註冊") }
            }
            else -> {
                ListRow(
                    title = vm.cloudLabel ?: "已登入",
                    supporting = (if (vm.cloudProvider == "google") "Google 帳號" else "帳號密碼") +
                        if (vm.cloudLastSync > 0) "・上次同步 ${syncTime.format(Date(vm.cloudLastSync))}" else "・還沒同步",
                    glyph = Glyph.VERIFIED,
                )
                Text(
                    "身份組：${vm.role.label}",
                    style = MaterialTheme.typography.labelLarge,
                    color = if (vm.role == com.islandsurvival.app.domain.Role.DEFAULT) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.testTag("account-role"),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), modifier = Modifier.fillMaxWidth()) {
                    FilledTonalButton(
                        onClick = vm::uploadNow,
                        enabled = !vm.cloudBusy,
                        shapes = ButtonDefaults.shapes(),
                        modifier = Modifier.weight(1f).heightIn(min = TouchTarget).testTag("cloud-upload"),
                    ) { Text("上傳到雲端") }
                    FilledTonalButton(
                        onClick = vm::downloadNow,
                        enabled = !vm.cloudBusy,
                        shapes = ButtonDefaults.shapes(),
                        modifier = Modifier.weight(1f).heightIn(min = TouchTarget).testTag("cloud-download"),
                    ) { Text("從雲端載入") }
                }
                HelpText("離開 App 時也會自動備份。")
                if (vm.cloudProvider != "google") {
                    HelpText("帳號密碼沒有綁信箱，忘記密碼就找不回來，請記好。")
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                TextButton(
                    onClick = vm::signOut,
                    enabled = !vm.cloudBusy,
                    modifier = Modifier.heightIn(min = TouchTarget).testTag("sign-out"),
                ) { Text("登出") }
            }
        }
    }
    if (passwordDialog) PasswordDialog(vm) { passwordDialog = false }
}

private val syncTime = SimpleDateFormat("M/d HH:mm", Locale.TAIWAN)

@Composable
private fun PasswordDialog(vm: GameViewModel, onClose: () -> Unit) {
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("帳號密碼") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it.take(20) },
                    singleLine = true,
                    label = { Text("帳號（3～20 個英文小寫、數字、底線）") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
                    modifier = Modifier.fillMaxWidth().testTag("account-username"),
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it.take(72) },
                    singleLine = true,
                    label = { Text("密碼（至少 ${AccountRules.MIN_PASSWORD} 個字）") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    modifier = Modifier.fillMaxWidth().testTag("account-password"),
                )
                HelpText("第一次用請按「註冊」，之後用同一組帳密「登入」。")
            }
        },
        confirmButton = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(
                    onClick = { vm.signUpWithPassword(username, password); onClose() },
                    modifier = Modifier.heightIn(min = TouchTarget).testTag("account-sign-up"),
                ) { Text("註冊") }
                TextButton(
                    onClick = { vm.signInWithPassword(username, password); onClose() },
                    modifier = Modifier.heightIn(min = TouchTarget).testTag("account-sign-in"),
                ) { Text("登入") }
            }
        },
        dismissButton = {
            TextButton(onClick = onClose, modifier = Modifier.heightIn(min = TouchTarget)) { Text("取消") }
        },
    )
}

/** The island on this phone and the one in the cloud differ: keep one of them. */
@Composable
fun CloudChoiceDialog(vm: GameViewModel) {
    val c = vm.cloudConflict ?: return
    AlertDialog(
        onDismissRequest = vm::dismissCloudChoice,
        title = { Text("要使用哪一份資料？") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                HelpText("這個帳號裡已經有一座島。")
                Text("帳號的資料", style = MaterialTheme.typography.titleSmall)
                Text(
                    "「${c.islandName ?: "無名島"}」Lv ${c.level}" +
                        (c.updatedAt.take(16).replace('T', ' ').takeIf { it.isNotBlank() }?.let { "・$it UTC" } ?: ""),
                    style = MaterialTheme.typography.bodyLarge,
                )
                Text("這支手機目前的資料", style = MaterialTheme.typography.titleSmall)
                Text(vm.localSummary(), style = MaterialTheme.typography.bodyLarge)
                HelpText("沒選的那一份會被覆蓋（帳號會保留最近 10 個舊版本）。")
            }
        },
        confirmButton = {
            Column(horizontalAlignment = Alignment.End) {
                TextButton(onClick = vm::keepCloud, modifier = Modifier.heightIn(min = TouchTarget).testTag("keep-cloud")) { Text("使用帳號的資料") }
                TextButton(onClick = vm::keepThisPhone, modifier = Modifier.heightIn(min = TouchTarget).testTag("keep-phone")) { Text("使用這支手機的資料") }
            }
        },
        dismissButton = {
            TextButton(onClick = vm::dismissCloudChoice, modifier = Modifier.heightIn(min = TouchTarget)) { Text("之後再說") }
        },
    )
}
