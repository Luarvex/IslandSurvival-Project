package com.islandrebirth.app

import android.app.Application
import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ShortNavigationBar
import androidx.compose.material3.ShortNavigationBarItem
import androidx.compose.material3.ShortNavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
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
import com.islandrebirth.app.platform.Sounds
import com.islandrebirth.app.ui.BagTab
import com.islandrebirth.app.ui.AppPickerScreen
import com.islandrebirth.app.ui.CheckoutScreen
import com.islandrebirth.app.ui.ShopTab
import com.islandrebirth.app.ui.StoreDialogs
import com.islandrebirth.app.ui.FocusTab
import com.islandrebirth.app.ui.GameViewModel
import com.islandrebirth.app.ui.GlyphIcon
import com.islandrebirth.app.ui.IconSize
import com.islandrebirth.app.ui.IslandTab
import com.islandrebirth.app.ui.IslandTheme
import com.islandrebirth.app.ui.LocalReducedMotion
import com.islandrebirth.app.ui.OnboardingScreen
import com.islandrebirth.app.ui.ResultScreen
import com.islandrebirth.app.ui.Route
import com.islandrebirth.app.ui.RunningScreen
import com.islandrebirth.app.ui.SettingsTab
import com.islandrebirth.app.ui.StatsScreen
import com.islandrebirth.app.ui.AchievementsScreen
import com.islandrebirth.app.ui.CollectionScreen
import com.islandrebirth.app.ui.Spacing
import com.islandrebirth.app.ui.Tab
import com.islandrebirth.app.ui.TodayTab

class IslandApp : Application() {
    override fun onCreate() {
        super.onCreate()
        FocusNotifications.createChannel(this)
        com.islandrebirth.app.platform.Reminders.createChannel(this)
        Sounds.init(this)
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
        handleIntent(intent)
        setContent {
            IslandTheme(dynamicColor = vm.dynamicColor, palette = vm.palette) {
                Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
                    AppRoot(vm)
                }
            }
        }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    /** The home-screen widget's 開始專注 opens the focus page. */
    private fun handleIntent(intent: android.content.Intent?) {
        if (intent?.getStringExtra(com.islandrebirth.app.platform.IslandWidget.EXTRA_OPEN) == com.islandrebirth.app.platform.IslandWidget.OPEN_FOCUS) {
            intent.removeExtra(com.islandrebirth.app.platform.IslandWidget.EXTRA_OPEN)
            vm.openFocusFromWidget()
        }
    }
}

@Composable
private fun AppRoot(vm: GameViewModel) {
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { vm.onResume() }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { vm.onStop() }

    if (!vm.ready) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { LoadingIndicator(Modifier.size(64.dp)) }
        return
    }

    if (!vm.onboarded) {
        Box(Modifier.fillMaxSize().safeDrawingPadding()) { OnboardingScreen(vm) }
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
            route is Route.Checkout -> Box(Modifier.safeDrawingPadding()) { CheckoutScreen(vm) }
            route is Route.Stats -> Box(Modifier.safeDrawingPadding()) { StatsScreen(vm) }
            route is Route.Achievements -> Box(Modifier.safeDrawingPadding()) { AchievementsScreen(vm) }
            route is Route.Collection -> Box(Modifier.safeDrawingPadding()) { CollectionScreen(vm) }
            else -> TabsScaffold(vm)
        }
        StoreDialogs(vm)
        if (active == null && route == Route.Tabs) com.islandrebirth.app.ui.TutorialOverlay(vm)
        Toast(vm)
    }
}

@Composable
private fun TabsScaffold(vm: GameViewModel) {
    val reduced = LocalReducedMotion.current
    Scaffold(
        bottomBar = {
            ShortNavigationBar(modifier = Modifier.testTag("tab-bar")) {
                Tab.entries.filter { it.inBar }.forEach { t ->
                    ShortNavigationBarItem(
                        selected = vm.tab == t,
                        onClick = { vm.selectTab(t) },
                        icon = { GlyphIcon(t.glyph, contentDescription = null, size = IconSize.lg) },
                        label = { Text(t.label) },
                        // The theme's main colour marks the current tab (amber in the amber theme),
                        // rather than the secondary colour, which is green there.
                        colors = ShortNavigationBarItemDefaults.colors(
                            selectedIndicatorColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            selectedTextColor = MaterialTheme.colorScheme.primary,
                        ),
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
                Tab.BAG -> BagTab(vm)
                Tab.SHOP -> ShopTab(vm)
                Tab.SETTINGS -> SettingsTab(vm)
            }
        }
    }
}

/** Short messages as a Material 3 snackbar above the navigation bar. */
@Composable
private fun Toast(vm: GameViewModel) {
    val host = remember { SnackbarHostState() }
    val msg = vm.message
    LaunchedEffect(msg) {
        if (msg != null) {
            // A newer message replaces the one on screen instead of queueing behind it.
            host.currentSnackbarData?.dismiss()
            host.showSnackbar(msg, duration = SnackbarDuration.Short)
            if (vm.message == msg) vm.message = null
        }
    }
    Box(Modifier.fillMaxSize().safeDrawingPadding().padding(bottom = 80.dp), contentAlignment = Alignment.BottomCenter) {
        SnackbarHost(host, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
    }
}

