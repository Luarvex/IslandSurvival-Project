package com.islandrebirth.app

import android.app.Application
import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.islandrebirth.app.platform.FocusNotifications
import com.islandrebirth.app.ui.AppPickerScreen
import com.islandrebirth.app.ui.GameViewModel
import com.islandrebirth.app.ui.HomeScreen
import com.islandrebirth.app.ui.IslandColors
import com.islandrebirth.app.ui.IslandTheme
import com.islandrebirth.app.ui.ResultScreen
import com.islandrebirth.app.ui.RunningScreen
import com.islandrebirth.app.ui.Screen
import com.islandrebirth.app.ui.SettingsScreen
import com.islandrebirth.app.ui.SetupScreen
import kotlinx.coroutines.delay

class IslandApp : Application() {
    override fun onCreate() {
        super.onCreate()
        FocusNotifications.createChannel(this)
    }
}

object BuildConfigInfo {
    fun versionName(context: Context): String =
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() ?: "?"
}

class MainActivity : ComponentActivity() {
    private val vm: GameViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            IslandTheme {
                Surface(color = IslandColors.Ocean, contentColor = Color.White, modifier = Modifier.fillMaxSize()) {
                    Box(Modifier.fillMaxSize().safeDrawingPadding()) {
                        AppRoot(vm)
                    }
                }
            }
        }
    }
}

@Composable
private fun AppRoot(vm: GameViewModel) {
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { vm.onResume() }

    if (!vm.ready) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        return
    }

    val active = vm.active
    val screen = vm.screen
    BackHandler(enabled = active == null && screen != Screen.Home) {
        vm.screen = if (screen == Screen.AppPicker) Screen.Setup else Screen.Home
    }
    BackHandler(enabled = active == null && screen == Screen.Home && vm.buildMode) { vm.exitBuildMode() }

    Box(Modifier.fillMaxSize()) {
        when {
            active != null -> RunningScreen(vm, active)
            screen is Screen.Result -> ResultScreen(vm, screen.sessionId)
            screen == Screen.Setup -> SetupScreen(vm)
            screen == Screen.AppPicker -> AppPickerScreen(vm)
            screen == Screen.Settings -> SettingsScreen(vm)
            else -> HomeScreen(vm)
        }

        val msg = vm.message
        LaunchedEffect(msg) {
            if (msg != null) {
                delay(2500)
                vm.message = null
            }
        }
        AnimatedVisibility(
            visible = msg != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter).padding(24.dp),
        ) {
            Surface(color = IslandColors.OceanDeep, shape = RoundedCornerShape(10.dp)) {
                Text(msg ?: "", modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp))
            }
        }
    }
}
