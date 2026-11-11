package com.islandsurvival.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.runtime.saveable.rememberSaveable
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
    var deleting by remember { mutableStateOf(false) }
    var resetting by remember { mutableStateOf(false) }
    AppCard(Modifier.testTag("account-settings")) {
        SectionTitle("帳號與雲端存檔") {
            if (vm.cloudBusy) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
        }
        when {
            !vm.cloudConfigured -> HelpText("雲端功能尚未設定。不登入也可以照常離線玩。")
            !vm.cloudSignedIn -> {
                HelpText("登入後島嶼會備份到雲端，不登入也能玩")
                if (vm.googleReady) {
                    Button(
                        onClick = { vm.signInWithGoogle(context) },
                        enabled = !vm.cloudBusy,
                        shapes = ButtonDefaults.shapes(),
                        modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget).testTag("sign-in-google"),
                    ) { Text("用 Google 登入") }
                    TextButton(
                        onClick = { vm.signInWithBrowser(context) },
                        enabled = !vm.cloudBusy,
                        modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget).testTag("sign-in-browser"),
                    ) { Text("沒有 Google 服務？用瀏覽器登入") }
                }
            }
            else -> {
                ListRow(
                    title = vm.cloudLabel ?: "已登入",
                    supporting = "Google 帳號" +
                        if (vm.cloudLastSync > 0) "・上次同步 ${syncTime.format(Date(vm.cloudLastSync))}" else "・還沒同步",
                    glyph = Glyph.VERIFIED,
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
                HelpText("離開 App 時自動備份")
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                PlayerIdSection(vm)
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                ReferralSection(vm)
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                OutlinedButton(
                    onClick = { resetting = true },
                    enabled = !vm.cloudBusy,
                    modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget).testTag("reset-account-data"),
                ) { Text("重設遊戲資料", color = MaterialTheme.colorScheme.error) }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    TextButton(
                        onClick = vm::signOut,
                        enabled = !vm.cloudBusy,
                        modifier = Modifier.heightIn(min = TouchTarget).testTag("sign-out"),
                    ) { Text("登出") }
                    Spacer(Modifier.weight(1f))
                    TextButton(
                        onClick = { deleting = true },
                        enabled = !vm.cloudBusy,
                        modifier = Modifier.heightIn(min = TouchTarget).testTag("delete-account"),
                    ) { Text("刪除帳號", color = MaterialTheme.colorScheme.error) }
                }
            }
        }
    }
    if (deleting) DeleteAccountDialog(vm) { deleting = false }
    if (resetting) ResetDataDialog(vm) { resetting = false }
}

/** 重設遊戲資料: the island starts over (here and in the cloud); the account stays. */
@Composable
private fun ResetDataDialog(vm: GameViewModel, onClose: () -> Unit) {
    var typed by remember { mutableStateOf("") }
    AlertDialog(
        modifier = Modifier.buttonSounds(),
        onDismissRequest = onClose,
        title = { Text("重設遊戲資料？") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                Text("島嶼和雲端存檔全部清空，從新島開始，無法復原。")
                HelpText("帳號、好友、推薦碼保留")
                OutlinedTextField(
                    value = typed,
                    onValueChange = { typed = it.take(4) },
                    singleLine = true,
                    label = { Text("輸入「重設」確認") },
                    modifier = Modifier.fillMaxWidth().testTag("reset-data-confirm-text"),
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { vm.resetAccountData(onClose) },
                enabled = typed.trim() == "重設" && !vm.cloudBusy,
                modifier = Modifier.heightIn(min = TouchTarget).testTag("reset-data-confirm"),
            ) { Text("重設", color = MaterialTheme.colorScheme.error) }
        },
        dismissButton = { TextButton(onClick = onClose, modifier = Modifier.heightIn(min = TouchTarget)) { Text("取消") } },
    )
}

/** 刪除帳號: explains what goes, then asks to type 刪除 before the button works. */
@Composable
private fun DeleteAccountDialog(vm: GameViewModel, onClose: () -> Unit) {
    var typed by remember { mutableStateOf("") }
    AlertDialog(
        modifier = Modifier.buttonSounds(),
        onDismissRequest = onClose,
        title = { Text("刪除帳號？") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                Text("帳號和所有雲端資料永久刪除，無法復原。")
                HelpText("手機上的島嶼會保留")
                OutlinedTextField(
                    value = typed,
                    onValueChange = { typed = it.take(4) },
                    singleLine = true,
                    label = { Text("輸入「刪除」確認") },
                    modifier = Modifier.fillMaxWidth().testTag("delete-account-confirm-text"),
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { vm.deleteAccount(onClose) },
                enabled = typed.trim() == "刪除" && !vm.cloudBusy,
                modifier = Modifier.heightIn(min = TouchTarget).testTag("delete-account-confirm"),
            ) { Text("永久刪除", color = MaterialTheme.colorScheme.error) }
        },
        dismissButton = { TextButton(onClick = onClose, modifier = Modifier.heightIn(min = TouchTarget)) { Text("取消") } },
    )
}

private val syncTime = SimpleDateFormat("M/d HH:mm", Locale.TAIWAN)

/** The island on this phone and the one in the cloud differ: keep one of them. */
@Composable
fun CloudChoiceDialog(vm: GameViewModel) {
    val c = vm.cloudConflict ?: return
    AlertDialog(
        modifier = Modifier.buttonSounds(),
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
                HelpText("另一份會被覆蓋")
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

/** 商店 → 禮包碼 (the button at the top right): type a code and get its reward. */
@Composable
fun GiftCodeDialog(vm: GameViewModel, onDismiss: () -> Unit) {
    var code by rememberSaveable { mutableStateOf("") }
    androidx.compose.material3.AlertDialog(
        modifier = Modifier.buttonSounds(),
        onDismissRequest = onDismiss,
        icon = { BadgeIcon(Badge.GIFT, contentDescription = null, size = 40.dp) },
        title = { Text("兌換禮包碼") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm), modifier = Modifier.testTag("gift-code")) {
                if (!vm.cloudSignedIn) {
                    HelpText("登入 Google 帳號後才能兌換禮包碼")
                } else {
                    OutlinedTextField(
                        value = code,
                        onValueChange = { code = it.take(32) },
                        singleLine = true,
                        placeholder = { Text("輸入禮包碼") },
                        modifier = Modifier.fillMaxWidth().testTag("gift-code-field"),
                    )
                    HelpText("每個帳號每個禮包碼只能用一次，大小寫都可以")
                }
            }
        },
        confirmButton = {
            if (vm.cloudSignedIn) {
                androidx.compose.material3.TextButton(
                    onClick = { vm.redeemGiftCode(code) { code = ""; onDismiss() } },
                    enabled = code.isNotBlank() && !vm.cloudBusy,
                    modifier = Modifier.heightIn(min = TouchTarget).testTag("gift-code-redeem"),
                ) { Text("兌換") }
            } else {
                androidx.compose.material3.TextButton(
                    onClick = {
                        onDismiss()
                        vm.selectTab(Tab.SETTINGS)
                        vm.settingsSection = SettingsSection.ACCOUNT
                    },
                    modifier = Modifier.heightIn(min = TouchTarget).testTag("gift-code-sign-in"),
                ) { Text("去登入") }
            }
        },
        dismissButton = {
            androidx.compose.material3.TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = TouchTarget)) { Text("取消") }
        },
    )
}

