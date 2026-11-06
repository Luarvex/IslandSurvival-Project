package com.islandsurvival.app.ui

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

/** A password field (hidden text). */
@Composable
fun PasswordField(
    value: String,
    onChange: (String) -> Unit,
    label: String,
    tag: String,
    supporting: String? = null,
    colors: TextFieldColors = OutlinedTextFieldDefaults.colors(),
) {
    OutlinedTextField(
        value = value,
        onValueChange = { onChange(it.take(72)) },
        singleLine = true,
        label = { Text(label) },
        supportingText = supporting?.let { { Text(it) } },
        visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        colors = colors,
        modifier = Modifier.fillMaxWidth().testTag(tag),
    )
}

/** Picks one of [AccountRules.SECURITY_QUESTIONS]. */
@Composable
fun SecurityQuestionPicker(selected: String?, onSelect: (String) -> Unit, contentColor: Color = Color.Unspecified, tag: String = "security-question") {
    var open by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(
            onClick = { open = true },
            modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget).testTag(tag),
        ) { Text(selected ?: "選一個安全提問", color = contentColor) }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            AccountRules.SECURITY_QUESTIONS.forEachIndexed { i, q ->
                DropdownMenuItem(
                    text = { Text(q) },
                    onClick = { onSelect(q); open = false },
                    modifier = Modifier.testTag("$tag-$i"),
                )
            }
        }
    }
}

/** 設定 → 帳號: change the password (current one first, the new one twice). */
@Composable
fun ChangePasswordDialog(vm: GameViewModel, onClose: () -> Unit) {
    var current by remember { mutableStateOf("") }
    var new by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("更改密碼") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                PasswordField(current, { current = it }, "目前的密碼", "change-current")
                PasswordField(new, { new = it }, "新密碼", "change-new", "至少 ${AccountRules.MIN_PASSWORD} 個字，要有英文字母和數字")
                PasswordField(confirm, { confirm = it }, "再輸入一次新密碼", "change-confirm")
            }
        },
        confirmButton = {
            TextButton(
                onClick = { vm.changePassword(current, new, confirm, onClose) },
                enabled = !vm.cloudBusy,
                modifier = Modifier.heightIn(min = TouchTarget).testTag("change-submit"),
            ) { Text("更改") }
        },
        dismissButton = { TextButton(onClick = onClose, modifier = Modifier.heightIn(min = TouchTarget)) { Text("取消") } },
    )
}

/** 設定 → 帳號: set or replace the security question used for 忘記密碼. */
@Composable
fun RecoveryDialog(vm: GameViewModel, onClose: () -> Unit) {
    var question by remember { mutableStateOf<String?>(null) }
    var answer by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("安全提問") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                HelpText("忘記密碼時，答對這一題就能設定新密碼。答案不分大小寫。")
                SecurityQuestionPicker(question, { question = it }, tag = "recovery-question")
                OutlinedTextField(
                    value = answer,
                    onValueChange = { answer = it.take(60) },
                    singleLine = true,
                    label = { Text("答案") },
                    modifier = Modifier.fillMaxWidth().testTag("recovery-answer"),
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { vm.setRecovery(question, answer, onClose) },
                enabled = !vm.cloudBusy,
                modifier = Modifier.heightIn(min = TouchTarget).testTag("recovery-submit"),
            ) { Text("儲存") }
        },
        dismissButton = { TextButton(onClick = onClose, modifier = Modifier.heightIn(min = TouchTarget)) { Text("取消") } },
    )
}

/** 忘記密碼: username → its security question → answer + new password twice. */
@Composable
fun ForgotPasswordDialog(vm: GameViewModel, initialUsername: String, onClose: () -> Unit) {
    var username by remember { mutableStateOf(initialUsername) }
    var answer by remember { mutableStateOf("") }
    var new by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    val question = vm.recoveryQuestion
    val close = {
        vm.clearRecovery()
        onClose()
    }
    AlertDialog(
        onDismissRequest = close,
        title = { Text("忘記密碼") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it.take(20); vm.clearRecovery() },
                    singleLine = true,
                    label = { Text("帳號") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
                    modifier = Modifier.fillMaxWidth().testTag("forgot-username"),
                )
                if (question == null) {
                    HelpText("用帳號密碼註冊時設定的安全提問來重設。用 Google 登入的帳號請直接用 Google 登入。")
                } else {
                    Text(question)
                    OutlinedTextField(
                        value = answer,
                        onValueChange = { answer = it.take(60) },
                        singleLine = true,
                        label = { Text("答案") },
                        modifier = Modifier.fillMaxWidth().testTag("forgot-answer"),
                    )
                    PasswordField(new, { new = it }, "新密碼", "forgot-new", "至少 ${AccountRules.MIN_PASSWORD} 個字，要有英文字母和數字")
                    PasswordField(confirm, { confirm = it }, "再輸入一次新密碼", "forgot-confirm")
                    HelpText("連續答錯 5 次要等 15 分鐘才能再試。")
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (question == null) vm.loadRecoveryQuestion(username) else vm.resetPassword(username, answer, new, confirm, close)
                },
                enabled = !vm.cloudBusy && username.isNotBlank(),
                modifier = Modifier.heightIn(min = TouchTarget).testTag("forgot-submit"),
            ) { Text(if (question == null) "下一步" else "重設密碼") }
        },
        dismissButton = { TextButton(onClick = close, modifier = Modifier.heightIn(min = TouchTarget)) { Text("取消") } },
    )
}

/** 設定 → 帳號: your 推薦碼, how many signed up with it, and entering the code you were invited with. */
@Composable
fun ReferralSection(vm: GameViewModel) {
    val r = vm.referral
    var editing by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm), modifier = Modifier.testTag("referral")) {
        Text("推薦碼", style = androidx.compose.material3.MaterialTheme.typography.titleSmall)
        if (r == null) {
            HelpText("連上網路後會顯示你的推薦碼。")
            return@Column
        }
        Text(
            if (r.code == null) "還沒設定推薦碼" else "我的推薦碼：${r.code}",
            style = androidx.compose.material3.MaterialTheme.typography.bodyLarge,
            modifier = Modifier.testTag("referral-code"),
        )
        HelpText(
            "已推薦 ${r.count} 人註冊，其中 ${r.qualified} 人升到 Lv ${com.islandsurvival.app.domain.ReferralRules.QUALIFY_LEVEL}・已得 ${r.claimed} 鑽石。" +
                com.islandsurvival.app.domain.ReferralRules.nextStep(r.qualified),
        )
        HelpText("朋友要在註冊時填你的推薦碼；同一支手機只算一次，也不能用你自己的手機註冊。")
        androidx.compose.foundation.layout.Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
                onClick = { editing = true },
                enabled = !vm.cloudBusy,
                modifier = Modifier.weight(1f).heightIn(min = TouchTarget).testTag("referral-set"),
            ) { Text(if (r.code == null) "設定推薦碼" else "更改推薦碼") }
        }
    }
    if (editing) CodeDialog(
        title = "設定推薦碼",
        hint = "${com.islandsurvival.app.domain.ReferralRules.CODE_HINT}；朋友註冊時填這個碼，你就能拿鑽石。",
        initial = r?.code.orEmpty(),
        tag = "referral-code-field",
        onClose = { editing = false },
    ) { code -> vm.setReferralCode(code) { editing = false } }
}

@Composable
private fun CodeDialog(title: String, hint: String, initial: String, tag: String, onClose: () -> Unit, onSubmit: (String) -> Unit) {
    var code by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                HelpText(hint)
                OutlinedTextField(
                    value = code,
                    onValueChange = { code = it.take(16) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
                    modifier = Modifier.fillMaxWidth().testTag(tag),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onSubmit(code) }, modifier = Modifier.heightIn(min = TouchTarget).testTag("$tag-ok")) { Text("確定") }
        },
        dismissButton = { TextButton(onClick = onClose, modifier = Modifier.heightIn(min = TouchTarget)) { Text("取消") } },
    )
}
