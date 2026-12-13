package com.islandsurvival.app.ui

import com.islandsurvival.app.domain.tr
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.islandsurvival.app.BuildConfig
import com.islandsurvival.app.BuildConfigInfo
import com.islandsurvival.app.domain.AppUpdateRules
import com.islandsurvival.app.domain.UpdatePolicy

/**
 * This build is too old ([GameViewModel.requiredUpdate]): nothing else can be used until it is
 * updated. Installed from Google Play, 立即更新 opens Play's update screen; otherwise it opens
 * the app's page in the Play Store.
 */
@Composable
fun ForceUpdateScreen(vm: GameViewModel, policy: UpdatePolicy) {
    // Back leaves the app rather than getting past the screen.
    BackHandler(enabled = false) {}
    Column(
        Modifier.fillMaxSize().padding(Spacing.xl).testTag("force-update"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.lg, Alignment.CenterVertically),
    ) {
        BadgeIcon(Badge.UPDATE, contentDescription = null, size = 72.dp)
        Text(tr("需要更新", "Update required"), style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
        Text(
            policy.message ?: AppUpdateRules.DEFAULT_MESSAGE,
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center,
        )
        HelpText(tr("目前版本 ${BuildConfigInfo.versionName(LocalContext.current)}（${BuildConfig.VERSION_CODE}）", "Current version ${BuildConfigInfo.versionName(LocalContext.current)} (${BuildConfig.VERSION_CODE})"))
        Button(
            onClick = vm::updateNow,
            shapes = ButtonDefaults.shapes(),
            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).testTag("force-update-go"),
        ) {
            Text(if (vm.fromPlay) tr("立即更新", "Update now") else tr("前往 Google Play", "Open Google Play"))
        }
    }
}

/** A background (flexible) update finished downloading: restart to install it. */
@Composable
fun UpdateReadyBar(vm: GameViewModel, modifier: Modifier = Modifier) {
    Surface(
        color = MaterialTheme.colorScheme.inverseSurface,
        contentColor = MaterialTheme.colorScheme.inverseOnSurface,
        shape = MaterialTheme.shapes.large,
        modifier = modifier.navigationBarsPadding().padding(Spacing.lg).testTag("update-ready"),
    ) {
        Row(Modifier.padding(start = Spacing.lg, end = Spacing.sm, top = Spacing.xs, bottom = Spacing.xs), verticalAlignment = Alignment.CenterVertically) {
            Text(tr("新版本已經下載好了", "The new version has downloaded"), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            Spacer(Modifier.width(Spacing.sm))
            FilledTonalButton(onClick = vm::restartForUpdate, modifier = Modifier.heightIn(min = TouchTarget).testTag("update-restart")) {
                Text(tr("重新啟動", "Restart"))
            }
        }
    }
}

/** 設定 → 關於, for Google Play installs: the version and 檢查更新 (updates come from Play). */
@Composable
fun PlayUpdateCard(vm: GameViewModel) {
    AppCard(Modifier.testTag("play-update")) {
        SectionTitle(tr("更新", "Updates"))
        Text(
            tr("目前版本 ${BuildConfigInfo.versionName(LocalContext.current)}（${BuildConfig.VERSION_CODE}）", "Current version ${BuildConfigInfo.versionName(LocalContext.current)} (${BuildConfig.VERSION_CODE})"),
            style = MaterialTheme.typography.bodyLarge,
        )
        HelpText(
            when {
                vm.playUpdateDownloaded -> tr("新版本已經下載好了，重新啟動就會安裝", "The new version has downloaded; restart to install it")
                vm.playAvailable > 0 -> tr("Google Play 上有新版本（${vm.playAvailable}）", "A new version is on Google Play (${vm.playAvailable})")
                else -> tr("更新由 Google Play 提供，有新版本時會自動在背景下載", "Updates come from Google Play and download in the background")
            },
        )
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            if (vm.playUpdateDownloaded) {
                Button(onClick = vm::restartForUpdate, modifier = Modifier.heightIn(min = TouchTarget)) { Text(tr("重新啟動", "Restart")) }
            } else {
                FilledTonalButton(
                    onClick = { vm.checkAppUpdate(manual = true) },
                    enabled = !vm.playChecking,
                    modifier = Modifier.heightIn(min = TouchTarget).testTag("play-check"),
                ) { Text(if (vm.playChecking) tr("檢查中…", "Checking…") else tr("檢查更新", "Check for updates")) }
            }
        }
    }
}
