package com.islandsurvival.app

import android.app.Application
import android.content.Context
import android.content.pm.ActivityInfo
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.HorizontalDivider
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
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
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.islandsurvival.app.platform.FocusNotifications
import com.islandsurvival.app.platform.Sounds
import com.islandsurvival.app.ui.BagTab
import com.islandsurvival.app.ui.AppPickerScreen
import com.islandsurvival.app.ui.CheckoutScreen
import com.islandsurvival.app.ui.ShopTab
import com.islandsurvival.app.ui.StoreDialogs
import com.islandsurvival.app.ui.FocusTab
import com.islandsurvival.app.ui.GameViewModel
import com.islandsurvival.app.ui.GlyphIcon
import com.islandsurvival.app.ui.IconSize
import com.islandsurvival.app.ui.IslandTab
import com.islandsurvival.app.ui.IslandTheme
import com.islandsurvival.app.ui.LocalReducedMotion
import com.islandsurvival.app.ui.OnboardingScreen
import com.islandsurvival.app.ui.ResultScreen
import com.islandsurvival.app.ui.Route
import com.islandsurvival.app.ui.RunningScreen
import com.islandsurvival.app.ui.SettingsTab
import com.islandsurvival.app.ui.StatsScreen
import com.islandsurvival.app.ui.AchievementsScreen
import com.islandsurvival.app.ui.Adaptive
import com.islandsurvival.app.ui.ReadableWidth
import com.islandsurvival.app.ui.isWideWindow
import com.islandsurvival.app.ui.LevelUpOverlay
import com.islandsurvival.app.ui.CollectionScreen
import com.islandsurvival.app.ui.Spacing
import com.islandsurvival.app.ui.Tab
import com.islandsurvival.app.ui.TodayTab

class IslandApp : Application() {
    override fun onCreate() {
        super.onCreate()
        com.islandsurvival.app.platform.CrashLog.install(this)
        FocusNotifications.createChannel(this)
        com.islandsurvival.app.platform.Reminders.createChannel(this)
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
        // Phones stay upright; tablets and unfolded foldables may turn.
        requestedOrientation = if (Adaptive.isTablet(resources.configuration.smallestScreenWidthDp)) {
            ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        } else {
            ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        }
        handleIntent(intent)
        // Google Play's payment sheet opens over this activity.
        vm.attachActivity(this)
        setContent {
            IslandTheme(dynamicColor = vm.dynamicColor, palette = vm.palette) {
                Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
                    AppRoot(vm)
                }
            }
        }
    }

    override fun onDestroy() {
        vm.attachActivity(null)
        super.onDestroy()
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    /** The home-screen widget's 開始專注 opens the focus page. */
    private fun handleIntent(intent: android.content.Intent?) {
        if (intent?.getStringExtra(com.islandsurvival.app.platform.IslandWidget.EXTRA_OPEN) == com.islandsurvival.app.platform.IslandWidget.OPEN_FOCUS) {
            intent.removeExtra(com.islandsurvival.app.platform.IslandWidget.EXTRA_OPEN)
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

    // Just signed up: pick a 玩家 ID first (it can be put off).
    if (vm.askPlayerId) {
        Box(Modifier.fillMaxSize()) {
            Box(Modifier.safeDrawingPadding()) { ReadableWidth { com.islandsurvival.app.ui.PlayerIdSetupScreen(vm) } }
            Toast(vm)
        }
        return
    }

    // First the sign-in page (nobody signed in), then for a new island the opening story, then
    // the three permissions, then the tour.
    if (vm.showLogin) {
        Box(Modifier.fillMaxSize()) {
            com.islandsurvival.app.ui.LoginScreen(vm)
            com.islandsurvival.app.ui.CloudChoiceDialog(vm)
            Toast(vm)
        }
        return
    }

    if (!vm.onboarded) {
        val story = vm.story
        if (story != null) {
            com.islandsurvival.app.ui.StoryOverlay(vm, story)
        } else {
            Box(Modifier.fillMaxSize().safeDrawingPadding()) { ReadableWidth { OnboardingScreen(vm) } }
        }
        com.islandsurvival.app.ui.CloudChoiceDialog(vm)
        return
    }

    val active = vm.active
    // Predictable back: page → tab, mode → map, tab → island, island → leave.
    BackHandler(enabled = active == null && vm.canHandleBack()) { vm.back() }

    Box(Modifier.fillMaxSize()) {
        val route = vm.route
        when {
            // Focus and its result are immersive: no tab bar.
            // On a tablet these keep a readable width, centred.
            active != null -> Box(Modifier.safeDrawingPadding()) { ReadableWidth { RunningScreen(vm, active) } }
            route is Route.Result -> Box(Modifier.safeDrawingPadding()) { ReadableWidth { ResultScreen(vm, route.sessionId) } }
            route is Route.AppPicker -> Box(Modifier.safeDrawingPadding()) { ReadableWidth { AppPickerScreen(vm) } }
            route is Route.Checkout -> Box(Modifier.safeDrawingPadding()) { ReadableWidth { CheckoutScreen(vm) } }
            route is Route.Stats -> Box(Modifier.safeDrawingPadding()) { ReadableWidth { StatsScreen(vm) } }
            route is Route.Achievements -> Box(Modifier.safeDrawingPadding()) { ReadableWidth { AchievementsScreen(vm) } }
            route is Route.Collection -> Box(Modifier.safeDrawingPadding()) { CollectionScreen(vm) }
            route is Route.Visit -> Box(Modifier.safeDrawingPadding()) { com.islandsurvival.app.ui.VisitScreen(vm) }
            route is Route.Leaderboard -> Box(Modifier.safeDrawingPadding()) { ReadableWidth { com.islandsurvival.app.ui.LeaderboardScreen(vm) } }
            route is Route.FriendFocus -> Box(Modifier.safeDrawingPadding()) { ReadableWidth { com.islandsurvival.app.ui.FriendFocusScreen(vm) } }
            route is Route.Gift -> Box(Modifier.safeDrawingPadding()) { ReadableWidth { com.islandsurvival.app.ui.GiftScreen(vm) } }
            else -> TabsScaffold(vm)
        }
        StoreDialogs(vm)
        com.islandsurvival.app.ui.CloudChoiceDialog(vm)
        vm.levelUp?.let { LevelUpOverlay(it, onDismiss = vm::dismissLevelUp) }
        // A story chapter waits until the level-up celebration is closed.
        if (vm.levelUp == null) vm.story?.let { com.islandsurvival.app.ui.StoryOverlay(vm, it) }
        // New announcements pop up once nothing else is celebrating; confirmed ones stay in the 信箱.
        if (active == null && vm.levelUp == null && vm.story == null) vm.popupAnnouncement?.let { com.islandsurvival.app.ui.AnnouncementPopup(vm, it) }
        if (active == null && route == Route.Tabs) com.islandsurvival.app.ui.TutorialOverlay(vm)
        Toast(vm)
    }
}

@Composable
private fun TabsScaffold(vm: GameViewModel) {
    val wide = isWideWindow()
    Scaffold(
        bottomBar = { if (!wide) TabBar(vm) },
        contentWindowInsets = WindowInsets.safeDrawing,
    ) { padding ->
        if (wide) {
            // Tablet: the tabs move to a rail on the start side; the page gets the full height.
            Row(Modifier.fillMaxSize()) {
                TabRail(vm)
                Box(Modifier.weight(1f).padding(padding.withoutStart())) { TabPages(vm, wide = true) }
            }
        } else {
            Box(Modifier.padding(padding)) { TabPages(vm, wide = false) }
        }
    }
}

/** The page content's padding with the start side dropped (the rail already takes care of it). */
@Composable
private fun PaddingValues.withoutStart(): PaddingValues {
    val dir = LocalLayoutDirection.current
    return PaddingValues(top = calculateTopPadding(), end = calculateEndPadding(dir), bottom = calculateBottomPadding())
}

@Composable
private fun TabPages(vm: GameViewModel, wide: Boolean) {
    // Classic shell: tabs switch instantly, no crossfade.
    when (vm.tab) {
        // The map and the shop's grid use all the room they get.
        Tab.ISLAND -> IslandTab(vm)
        Tab.SHOP -> ShopTab(vm)
        Tab.TODAY -> ReadableWidth { TodayTab(vm) }
        Tab.FOCUS -> ReadableWidth { FocusTab(vm) }
        Tab.BAG -> ReadableWidth { BagTab(vm) }
        Tab.SETTINGS -> ReadableWidth { SettingsTab(vm) }
    }
}

/**
 * Classic flat tab bar (old messenger style): a thin top line, icon over label, the current tab
 * just tinted with the theme's main colour. No pill indicator, no animation.
 */
@Composable
private fun TabBar(vm: GameViewModel) {
    val cs = MaterialTheme.colorScheme
    // Same colour as the page so the bar doesn't read as a stark white slab; a hairline separates them.
    Surface(color = cs.surface, modifier = Modifier.testTag("tab-bar")) {
        Column(Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal))) {
            HorizontalDivider(thickness = 0.5.dp, color = cs.outlineVariant.copy(alpha = 0.6f))
            Row(Modifier.fillMaxWidth().height(52.dp)) {
                Tab.entries.filter { it.inBar }.forEach { t ->
                    val selected = vm.tab == t
                    val tint = if (selected) cs.primary else cs.onSurfaceVariant.copy(alpha = 0.55f)
                    Box(
                        Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .selectable(
                                selected = selected,
                                onClick = { vm.selectTab(t) },
                                role = Role.Tab,
                                interactionSource = null,
                                indication = null,
                            )
                            .testTag("tab-${t.name.lowercase()}"),
                    ) {
                        // A short line on top marks the current tab.
                        if (selected) {
                            Box(
                                Modifier.align(Alignment.TopCenter).size(width = 24.dp, height = 2.dp)
                                    .background(cs.primary, RoundedCornerShape(bottomStart = 2.dp, bottomEnd = 2.dp)),
                            )
                        }
                        Column(
                            Modifier.align(Alignment.Center),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            GlyphIcon(t.glyph, contentDescription = null, size = 22.dp, tint = tint)
                            Spacer(Modifier.height(2.dp))
                            Text(
                                t.label,
                                color = tint,
                                fontSize = 10.sp,
                                lineHeight = 12.sp,
                                fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Tablet navigation: the same tabs as a rail, centred vertically. */
@Composable
private fun TabRail(vm: GameViewModel) {
    NavigationRail(
        modifier = Modifier.testTag("tab-bar"),
        windowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Vertical + WindowInsetsSides.Start),
    ) {
        Spacer(Modifier.weight(1f))
        Tab.entries.filter { it.inBar }.forEach { t ->
            NavigationRailItem(
                selected = vm.tab == t,
                onClick = { vm.selectTab(t) },
                icon = { GlyphIcon(t.glyph, contentDescription = null, size = IconSize.lg) },
                label = { Text(t.label) },
                colors = NavigationRailItemDefaults.colors(
                    indicatorColor = androidx.compose.ui.graphics.Color.Transparent,
                    selectedIconColor = MaterialTheme.colorScheme.primary,
                    selectedTextColor = MaterialTheme.colorScheme.primary,
                ),
                modifier = Modifier.padding(vertical = Spacing.xs).testTag("tab-${t.name.lowercase()}"),
            )
        }
        Spacer(Modifier.weight(1f))
    }
}

/**
 * Short messages as a Material 3 snackbar at the top of the screen, sliding down, so it never
 * covers the build sheet or the tab bar at the bottom.
 */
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
    // Just below the screen titles, so the title of the page stays readable.
    Box(Modifier.fillMaxSize().safeDrawingPadding().padding(top = 64.dp), contentAlignment = Alignment.TopCenter) {
        SnackbarHost(host, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }.testTag("toast")) { data ->
            // Classic shell: it just appears, no slide.
            androidx.compose.material3.Snackbar(data)
        }
    }
}

