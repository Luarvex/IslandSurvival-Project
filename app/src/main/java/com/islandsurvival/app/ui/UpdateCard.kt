package com.islandsurvival.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import com.islandsurvival.app.BuildConfigInfo

/**
 * Settings → App 更新 (test builds only). The repo is private, so the tester pastes a read-only
 * GitHub token once; it stays on this phone.
 */
@Composable
fun UpdateCard(vm: GameViewModel) {
    val context = LocalContext.current
    AppCard(Modifier.testTag("update-settings")) {
        SectionTitle("App 更新") {
            Text("目前 ${BuildConfigInfo.versionName(context)}", style = MaterialTheme.typography.labelLarge)
        }
        if (!vm.updateTokenSet) {
            TokenForm(vm)
            return@AppCard
        }
        when (val u = vm.update) {
            UpdateState.Idle -> HelpText("每次打開 App 都會自動檢查。")
            UpdateState.Checking -> HelpText("檢查中…")
            UpdateState.UpToDate -> HelpText("已經是最新版本。")
            is UpdateState.Failed -> HelpText(u.reason, color = MaterialTheme.colorScheme.error)
            is UpdateState.Available -> {
                Text("有新版本 ${u.release.version}", style = MaterialTheme.typography.titleMedium)
                ReleaseNotes(u.release.notes)
                Button(
                    onClick = vm::downloadUpdate,
                    shapes = ButtonDefaults.shapes(),
                    modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget).testTag("update-download"),
                ) { Text("下載並安裝（${formatSize(u.release.apkSize)}）") }
            }
            is UpdateState.Downloading -> {
                Text("下載 ${u.release.version}… ${(u.progress * 100).toInt()}%", style = MaterialTheme.typography.bodyLarge)
                LinearMeter(u.progress, MaterialTheme.colorScheme.primary)
            }
            is UpdateState.Ready -> {
                Text("${u.release.version} 已下載", style = MaterialTheme.typography.titleMedium)
                HelpText("安裝後進度會保留。第一次安裝時，系統會要你允許「孤島求生」安裝應用程式。")
                Button(
                    onClick = vm::installUpdate,
                    shapes = ButtonDefaults.shapes(),
                    modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget).testTag("update-install"),
                ) { Text("安裝") }
            }
        }
        val busy = vm.update is UpdateState.Checking || vm.update is UpdateState.Downloading
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), modifier = Modifier.fillMaxWidth()) {
            FilledTonalButton(
                onClick = { vm.checkForUpdate(manual = true) },
                enabled = !busy,
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier.weight(1f).heightIn(min = TouchTarget).testTag("update-check"),
            ) { Text("檢查更新") }
            TextButton(
                onClick = vm::clearUpdateToken,
                modifier = Modifier.heightIn(min = TouchTarget).testTag("update-forget-token"),
            ) { Text("移除 Token") }
        }
    }
}

@Composable
private fun TokenForm(vm: GameViewModel) {
    var token by rememberSaveable { mutableStateOf("") }
    HelpText(
        "測試版會從 GitHub 的私有 repo 下載新版。請到 GitHub → Settings → Developer settings → " +
            "Fine-grained tokens 產生一個只對這個 repo 有「Contents: Read」權限的 token，貼在下面。" +
            "Token 只存在這支手機，不會備份，也不會傳給 GitHub 以外的地方。",
    )
    OutlinedTextField(
        value = token,
        onValueChange = { token = it.trim() },
        label = { Text("GitHub token") },
        singleLine = true,
        visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
        modifier = Modifier.fillMaxWidth().testTag("update-token"),
    )
    Button(
        onClick = { vm.saveUpdateToken(token); token = "" },
        enabled = token.length >= 20,
        shapes = ButtonDefaults.shapes(),
        modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget).testTag("update-save-token"),
    ) { Text("儲存並檢查更新") }
}

@Composable
private fun ReleaseNotes(notes: String) {
    // The release notes are Markdown; headings and bullets read fine as plain lines.
    val text = notes.lineSequence()
        .map { it.trim().removePrefix("#").removePrefix("#").removePrefix("#").trim().removePrefix("- ").trim() }
        .filter { it.isNotEmpty() && !it.startsWith("孤島求生") && !it.startsWith("孤島生存") }
        .take(8)
        .joinToString("\n")
    if (text.isNotEmpty()) {
        Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 8, overflow = TextOverflow.Ellipsis)
    }
}

private fun formatSize(bytes: Long): String =
    if (bytes <= 0) "大小未知" else "%.1f MB".format(bytes / 1_048_576.0)
