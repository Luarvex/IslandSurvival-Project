package com.islandsurvival.app.ui

import com.islandsurvival.app.domain.tr
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.islandsurvival.app.domain.AccountRules

/**
 * Right after signing up: the new account picks its 玩家 ID (friends find each other by it).
 * It can be put off; 設定 → 帳號 has it too.
 */
@Composable
fun PlayerIdSetupScreen(vm: GameViewModel) {
    var text by rememberSaveable { mutableStateOf("") }
    val clean = AccountRules.cleanUsername(text)
    val showError = text.isNotBlank() && clean == null
    Surface(Modifier.fillMaxSize().testTag("player-id-setup"), color = MaterialTheme.colorScheme.surface) {
        Column(
            Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(horizontal = Spacing.xl, vertical = Spacing.xl),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Spacing.lg, Alignment.CenterVertically),
        ) {
            BadgeArt(
                listOf(ArtPart(Badge.FLAG, 0.05f, 0.1f, 0.6f), ArtPart(Badge.STAR, 0.55f, 0.0f, 0.4f), ArtPart(Badge.MEDAL, 0.42f, 0.42f, 0.56f)),
                112.dp,
            )
            Text(tr("取一個玩家 ID", "Pick a player ID"), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text(
                tr("朋友用它找到你、加你好友。設定後不能更改。", "Friends use it to find and add you. It can’t be changed later."),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            OutlinedTextField(
                value = text,
                onValueChange = { text = it.take(20) },
                singleLine = true,
                prefix = { Text("@") },
                label = { Text(tr("玩家 ID", "Player ID")) },
                isError = showError,
                supportingText = { Text(AccountRules.USERNAME_HINT) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { if (clean != null) vm.setUsername(text) {} }),
                modifier = Modifier.fillMaxWidth().testTag("player-id-setup-field"),
            )
            Button(
                onClick = { vm.setUsername(text) {} },
                enabled = clean != null && !vm.cloudBusy,
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget).testTag("player-id-setup-ok"),
            ) { Text(if (clean != null) tr("就用 @$clean", "Use @$clean") else tr("確定", "OK")) }
            TextButton(
                onClick = vm::skipPlayerId,
                modifier = Modifier.heightIn(min = TouchTarget).testTag("player-id-setup-later"),
            ) { Text(tr("稍後再設定（設定 → 帳號）", "Later (Settings → Account)")) }
        }
    }
}
