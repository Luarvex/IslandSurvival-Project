package com.islandsurvival.app.ui

import com.islandsurvival.app.domain.tr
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
        SectionTitle(tr("帳號與雲端存檔", "Account and cloud save")) {
            if (vm.cloudBusy) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
        }
        when {
            !vm.cloudConfigured -> HelpText(tr("雲端功能尚未設定。不登入也可以照常離線玩。", "Cloud features aren’t set up. You can play offline as usual."))
            !vm.cloudSignedIn -> {
                HelpText(tr("登入後島嶼會備份到雲端，不登入也能玩", "Sign in to back up your island; you can play without it"))
                if (vm.googleReady) {
                    Button(
                        onClick = { vm.signInWithGoogle(context) },
                        enabled = !vm.cloudBusy,
                        shapes = ButtonDefaults.shapes(),
                        modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget).testTag("sign-in-google"),
                    ) { Text(tr("用 Google 登入", "Sign in with Google")) }
                }
            }
            else -> {
                ListRow(
                    title = vm.cloudLabel ?: tr("已登入", "Signed in"),
                    supporting = tr("Google 帳號", "Google account") +
                        if (vm.cloudLastSync > 0) tr("・上次同步 ${syncTime.format(Date(vm.cloudLastSync))}", "・last synced ${syncTime.format(Date(vm.cloudLastSync))}") else tr("・還沒同步", "・not synced yet"),
                    glyph = Glyph.VERIFIED,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), modifier = Modifier.fillMaxWidth()) {
                    FilledTonalButton(
                        onClick = vm::uploadNow,
                        enabled = !vm.cloudBusy,
                        shapes = ButtonDefaults.shapes(),
                        modifier = Modifier.weight(1f).heightIn(min = TouchTarget).testTag("cloud-upload"),
                    ) { Text(tr("上傳到雲端", "Upload to the cloud")) }
                    FilledTonalButton(
                        onClick = vm::downloadNow,
                        enabled = !vm.cloudBusy,
                        shapes = ButtonDefaults.shapes(),
                        modifier = Modifier.weight(1f).heightIn(min = TouchTarget).testTag("cloud-download"),
                    ) { Text(tr("從雲端載入", "Load from the cloud")) }
                }
                HelpText(tr("離開 App 時自動備份", "Backed up automatically when you leave the app"))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                PlayerIdSection(vm)
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                ReferralSection(vm)
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                OutlinedButton(
                    onClick = { resetting = true },
                    enabled = !vm.cloudBusy,
                    modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget).testTag("reset-account-data"),
                ) { Text(tr("重設遊戲資料", "Reset game data"), color = MaterialTheme.colorScheme.error) }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    TextButton(
                        onClick = vm::signOut,
                        enabled = !vm.cloudBusy,
                        modifier = Modifier.heightIn(min = TouchTarget).testTag("sign-out"),
                    ) { Text(tr("登出", "Sign out")) }
                    Spacer(Modifier.weight(1f))
                    TextButton(
                        onClick = { deleting = true },
                        enabled = !vm.cloudBusy,
                        modifier = Modifier.heightIn(min = TouchTarget).testTag("delete-account"),
                    ) { Text(tr("刪除帳號", "Delete account"), color = MaterialTheme.colorScheme.error) }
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
        title = { Text(tr("重設遊戲資料？", "Reset game data?")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                Text(tr("島嶼和雲端存檔全部清空，從新島開始，無法復原。", "The island and the cloud save are cleared and you start a new island. This can’t be undone."))
                HelpText(tr("帳號、好友、推薦碼保留", "Your account, friends and referral code stay"))
                OutlinedTextField(
                    value = typed,
                    onValueChange = { typed = it.take(4) },
                    singleLine = true,
                    label = { Text(tr("輸入「重設」確認", "Type RESET to confirm")) },
                    modifier = Modifier.fillMaxWidth().testTag("reset-data-confirm-text"),
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { vm.resetAccountData(onClose) },
                enabled = typed.trim().equals(tr("重設", "RESET"), ignoreCase = true) && !vm.cloudBusy,
                modifier = Modifier.heightIn(min = TouchTarget).testTag("reset-data-confirm"),
            ) { Text(tr("重設", "Reset"), color = MaterialTheme.colorScheme.error) }
        },
        dismissButton = { TextButton(onClick = onClose, modifier = Modifier.heightIn(min = TouchTarget)) { Text(tr("取消", "Cancel")) } },
    )
}

/** 刪除帳號: explains what goes, then asks to type 刪除 before the button works. */
@Composable
private fun DeleteAccountDialog(vm: GameViewModel, onClose: () -> Unit) {
    var typed by remember { mutableStateOf("") }
    AlertDialog(
        modifier = Modifier.buttonSounds(),
        onDismissRequest = onClose,
        title = { Text(tr("刪除帳號？", "Delete your account?")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                Text(tr("帳號和所有雲端資料永久刪除，無法復原。", "The account and all cloud data are deleted for good. This can’t be undone."))
                HelpText(tr("手機上的島嶼會保留", "The island on this phone stays"))
                OutlinedTextField(
                    value = typed,
                    onValueChange = { typed = it.take(4) },
                    singleLine = true,
                    label = { Text(tr("輸入「刪除」確認", "Type DELETE to confirm")) },
                    modifier = Modifier.fillMaxWidth().testTag("delete-account-confirm-text"),
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { vm.deleteAccount(onClose) },
                enabled = typed.trim().equals(tr("刪除", "DELETE"), ignoreCase = true) && !vm.cloudBusy,
                modifier = Modifier.heightIn(min = TouchTarget).testTag("delete-account-confirm"),
            ) { Text(tr("永久刪除", "Delete for good"), color = MaterialTheme.colorScheme.error) }
        },
        dismissButton = { TextButton(onClick = onClose, modifier = Modifier.heightIn(min = TouchTarget)) { Text(tr("取消", "Cancel")) } },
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
        title = { Text(tr("要使用哪一份資料？", "Which island do you want to keep?")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                HelpText(tr("這個帳號裡已經有一座島。", "This account already has an island."))
                Text(tr("帳號的資料", "The account’s island"), style = MaterialTheme.typography.titleSmall)
                Text(
                    tr("「${c.islandName ?: "無名島"}」Lv ${c.level}", "“${c.islandName ?: "Nameless Isle"}” Lv ${c.level}") +
                        (c.updatedAt.take(16).replace('T', ' ').takeIf { it.isNotBlank() }?.let { "・$it UTC" } ?: ""),
                    style = MaterialTheme.typography.bodyLarge,
                )
                Text(tr("這支手機目前的資料", "This phone’s island"), style = MaterialTheme.typography.titleSmall)
                Text(vm.localSummary(), style = MaterialTheme.typography.bodyLarge)
                if (vm.islandIsForeign) {
                    HelpText(tr("這支手機上的島是另一個帳號的。選「使用這支手機的資料」會把它複製進這個帳號。", "The island on this phone belongs to another account. “Use this phone’s island” copies it into this account."))
                }
                HelpText(tr("另一份會被覆蓋", "The other one will be replaced"))
            }
        },
        confirmButton = {
            Column(horizontalAlignment = Alignment.End) {
                TextButton(onClick = vm::keepCloud, modifier = Modifier.heightIn(min = TouchTarget).testTag("keep-cloud")) { Text(tr("使用帳號的資料", "Use the account’s island")) }
                TextButton(onClick = vm::keepThisPhone, modifier = Modifier.heightIn(min = TouchTarget).testTag("keep-phone")) { Text(tr("使用這支手機的資料", "Use this phone’s island")) }
            }
        },
        dismissButton = {
            TextButton(onClick = vm::dismissCloudChoice, modifier = Modifier.heightIn(min = TouchTarget)) { Text(tr("之後再說", "Later")) }
        },
    )
}

/**
 * Signed in to an account that has no island yet, on a phone whose island is another account's:
 * start a new island (recommended) or bring that one in. There is no "later": until the player
 * chooses, the island isn't uploaded to this account (AutoSave refuses), and it asks again.
 */
@Composable
fun ForeignIslandDialog(vm: GameViewModel) {
    if (!vm.foreignIsland) return
    AlertDialog(
        modifier = Modifier.buttonSounds().testTag("foreign-island"),
        onDismissRequest = {},
        title = { Text(tr("要從新的島開始嗎？", "Start a new island?")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                HelpText(tr("這個帳號還沒有島。", "This account doesn’t have an island yet."))
                Text(tr("這支手機上的島", "The island on this phone"), style = MaterialTheme.typography.titleSmall)
                Text(vm.localSummary(), style = MaterialTheme.typography.bodyLarge)
                HelpText(tr("它是另一個帳號的島。從新的島開始，這座島會從這支手機移除；它如果上傳過，還在原本帳號的雲端，登入那個帳號就能拿回來。", "It belongs to another account. Starting a new island removes it from this phone; if it was ever uploaded, it’s still in that account’s cloud, and signing in to that account brings it back."))
            }
        },
        confirmButton = {
            Column(horizontalAlignment = Alignment.End) {
                TextButton(onClick = vm::startFreshIsland, enabled = !vm.cloudBusy, modifier = Modifier.heightIn(min = TouchTarget).testTag("new-island")) { Text(tr("從新的島開始", "Start a new island")) }
                TextButton(onClick = vm::bringIslandIn, enabled = !vm.cloudBusy, modifier = Modifier.heightIn(min = TouchTarget).testTag("bring-island")) { Text(tr("把這座島帶進這個帳號", "Bring this island into this account")) }
            }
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
        title = { Text(tr("兌換禮包碼", "Redeem a gift code")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm), modifier = Modifier.testTag("gift-code")) {
                if (!vm.cloudSignedIn) {
                    HelpText(tr("登入 Google 帳號後才能兌換禮包碼", "Sign in with Google to redeem gift codes"))
                } else {
                    OutlinedTextField(
                        value = code,
                        onValueChange = { code = it.take(32) },
                        singleLine = true,
                        placeholder = { Text(tr("輸入禮包碼", "Enter a gift code")) },
                        modifier = Modifier.fillMaxWidth().testTag("gift-code-field"),
                    )
                    HelpText(tr("每個帳號每個禮包碼只能用一次，大小寫都可以", "Each gift code works once per account; upper or lower case is fine"))
                }
            }
        },
        confirmButton = {
            if (vm.cloudSignedIn) {
                androidx.compose.material3.TextButton(
                    onClick = { vm.redeemGiftCode(code) { code = ""; onDismiss() } },
                    enabled = code.isNotBlank() && !vm.cloudBusy,
                    modifier = Modifier.heightIn(min = TouchTarget).testTag("gift-code-redeem"),
                ) { Text(tr("兌換", "Redeem")) }
            } else {
                androidx.compose.material3.TextButton(
                    onClick = {
                        onDismiss()
                        vm.selectTab(Tab.SETTINGS)
                        vm.settingsSection = SettingsSection.ACCOUNT
                    },
                    modifier = Modifier.heightIn(min = TouchTarget).testTag("gift-code-sign-in"),
                ) { Text(tr("去登入", "Sign in")) }
            }
        },
        dismissButton = {
            androidx.compose.material3.TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = TouchTarget)) { Text(tr("取消", "Cancel")) }
        },
    )
}

