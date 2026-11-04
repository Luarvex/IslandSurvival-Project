package com.islandrebirth.app

import android.app.Application
import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.islandrebirth.app.platform.FocusNotifications
import com.islandrebirth.app.ui.AppPickerScreen
import com.islandrebirth.app.ui.CollectionTab
import com.islandrebirth.app.ui.ShopScreen
import com.islandrebirth.app.ui.StoreDialogs
import com.islandrebirth.app.ui.FocusTab
import com.islandrebirth.app.ui.GameViewModel
import com.islandrebirth.app.ui.GlyphIcon
import com.islandrebirth.app.ui.IconSize
import com.islandrebirth.app.ui.IslandTab
import com.islandrebirth.app.ui.IslandTheme
import com.islandrebirth.app.ui.LocalReducedMotion
import com.islandrebirth.app.ui.ResultScreen
import com.islandrebirth.app.ui.Route
import com.islandrebirth.app.ui.RunningScreen
import com.islandrebirth.app.ui.SettingsTab
import com.islandrebirth.app.ui.Spacing
import com.islandrebirth.app.ui.Tab
import com.islandrebirth.app.ui.TodayTab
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
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            IslandTheme {
                Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
                    AppRoot(vm)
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
    // Predictable back: page → tab, mode → map, tab → island, island → leave.
    BackHandler(enabled = active == null && vm.canHandleBack()) { vm.back() }

    Box(Modifier.fillMaxSize()) {
        val route = vm.route
        when {
            // Focus and its result are immersive: no tab bar.
            active != null -> Box(Modifier.safeDrawingPadding()) { RunningScreen(vm, active) }
            route is Route.Result -> Box(Modifier.safeDrawingPadding()) { ResultScreen(vm, route.sessionId) }
            route is Route.AppPicker -> Box(Modifier.safeDrawingPadding()) { AppPickerScreen(vm) }
            route is Route.DiamondShop -> Box(Modifier.safeDrawingPadding()) { ShopScreen(vm) }
            else -> TabsScaffold(vm)
        }
        StoreDialogs(vm)
        Toast(vm)
    }
}

@Composable
private fun TabsScaffold(vm: GameViewModel) {
    val reduced = LocalReducedMotion.current
    Scaffold(
        bottomBar = {
            NavigationBar(modifier = Modifier.testTag("tab-bar")) {
                Tab.entries.forEach { t ->
                    NavigationBarItem(
                        selected = vm.tab == t,
                        onClick = { vm.selectTab(t) },
                        icon = { GlyphIcon(t.glyph, contentDescription = null, size = IconSize.lg) },
                        label = { Text(t.label) },
                        modifier = Modifier.testTag("tab-${t.name.lowercase()}"),
                    )
                }
            }
        },
        contentWindowInsets = WindowInsets.safeDrawing,
    ) { padding ->
        Crossfade(
            targetState = vm.tab,
            animationSpec = tween(if (reduced) 0 else 180),
            label = "tab",
            modifier = Modifier.padding(padding),
        ) { tab ->
            when (tab) {
                Tab.ISLAND -> IslandTab(vm)
                Tab.TODAY -> TodayTab(vm)
                Tab.FOCUS -> FocusTab(vm)
                Tab.COLLECTION -> CollectionTab(vm)
                Tab.SETTINGS -> SettingsTab(vm)
            }
        }
    }
}

@Composable
private fun Toast(vm: GameViewModel) {
    val msg = vm.message
    LaunchedEffect(msg) {
        if (msg != null) {
            delay(2800)
            vm.message = null
        }
    }
    Box(Modifier.fillMaxSize().safeDrawingPadding().padding(bottom = 96.dp), contentAlignment = Alignment.BottomCenter) {
        AnimatedVisibility(visible = msg != null, enter = fadeIn(), exit = fadeOut()) {
            Surface(
                color = MaterialTheme.colorScheme.inverseSurface,
                contentColor = MaterialTheme.colorScheme.inverseOnSurface,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            ) {
                Text(msg ?: "", modifier = Modifier.padding(horizontal = Spacing.lg, vertical = Spacing.md), style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

