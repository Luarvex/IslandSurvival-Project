package com.islandsurvival.app.ui

import com.islandsurvival.app.domain.tr
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextFieldColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import com.islandsurvival.app.domain.AccountRules

/** 設定 → 帳號: your 推薦碼, how many signed up with it, and entering the code you were invited with. */
@Composable
fun ReferralSection(vm: GameViewModel) {
    val r = vm.referral
    var editing by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm), modifier = Modifier.testTag("referral")) {
        Text(tr("推薦碼", "Referral code"), style = androidx.compose.material3.MaterialTheme.typography.titleSmall)
        if (r == null) {
            HelpText(tr("連上網路後顯示", "Shown once online"))
            return@Column
        }
        Text(
            if (r.code == null) tr("還沒設定推薦碼", "No referral code yet") else tr("我的推薦碼：${r.code}", "My referral code: ${r.code}"),
            style = androidx.compose.material3.MaterialTheme.typography.bodyLarge,
            modifier = Modifier.testTag("referral-code"),
        )
        HelpText(tr("已推薦 ${r.count} 人・得 ${r.claimed} 鑽石。", "${r.count} invited・${r.claimed} diamonds earned. ") + com.islandsurvival.app.domain.ReferralRules.nextStep(r.count))
        androidx.compose.foundation.layout.Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
                onClick = { editing = true },
                enabled = !vm.cloudBusy,
                modifier = Modifier.weight(1f).heightIn(min = TouchTarget).testTag("referral-set"),
            ) { Text(if (r.code == null) tr("設定推薦碼", "Set a referral code") else tr("更改推薦碼", "Change referral code")) }
        }
    }
    if (editing) CodeDialog(
        title = tr("設定推薦碼", "Set a referral code"),
        hint = tr("${com.islandsurvival.app.domain.ReferralRules.CODE_HINT}；朋友註冊時填這個碼，你就能拿鑽石。", "${com.islandsurvival.app.domain.ReferralRules.CODE_HINT}. Friends enter it when they sign up, and you get diamonds."),
        initial = r?.code.orEmpty(),
        tag = "referral-code-field",
        onClose = { editing = false },
    ) { code -> vm.setReferralCode(code) { editing = false } }
}

@Composable
private fun CodeDialog(title: String, hint: String, initial: String, tag: String, maxLength: Int = 16, onClose: () -> Unit, onSubmit: (String) -> Unit) {
    var code by remember { mutableStateOf(initial) }
    AlertDialog(
        modifier = Modifier.buttonSounds(),
        onDismissRequest = onClose,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                HelpText(hint)
                OutlinedTextField(
                    value = code,
                    onValueChange = { code = it.take(maxLength) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
                    modifier = Modifier.fillMaxWidth().testTag(tag),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onSubmit(code) }, modifier = Modifier.heightIn(min = TouchTarget).testTag("$tag-ok")) { Text(tr("確定", "OK")) }
        },
        dismissButton = { TextButton(onClick = onClose, modifier = Modifier.heightIn(min = TouchTarget)) { Text(tr("取消", "Cancel")) } },
    )
}

/** 設定 → 帳號: your 玩家 ID (set once; friends search for it). */
@Composable
fun PlayerIdSection(vm: GameViewModel) {
    var editing by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm), modifier = Modifier.testTag("player-id")) {
        Text(tr("玩家 ID", "Player ID"), style = androidx.compose.material3.MaterialTheme.typography.titleSmall)
        val name = vm.myUsername
        if (name != null) {
            Text("@$name", style = androidx.compose.material3.MaterialTheme.typography.bodyLarge, modifier = Modifier.testTag("player-id-value"))
            HelpText(tr("朋友用它加你好友", "Friends use it to add you"))
        } else {
            HelpText(tr("朋友用它找你，設定後不能更改", "Friends find you with it; it can’t be changed later"))
            OutlinedButton(
                onClick = { editing = true },
                enabled = !vm.cloudBusy,
                modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget).testTag("player-id-set"),
            ) { Text(tr("設定玩家 ID", "Set player ID")) }
        }
    }
    if (editing) CodeDialog(
        title = tr("設定玩家 ID", "Set player ID"),
        hint = tr("${com.islandsurvival.app.domain.AccountRules.USERNAME_HINT}。設定後不能更改。", "${com.islandsurvival.app.domain.AccountRules.USERNAME_HINT}. It can’t be changed later."),
        initial = "",
        tag = "player-id-field",
        maxLength = 20,
        onClose = { editing = false },
    ) { name -> vm.setUsername(name) { editing = false } }
}
