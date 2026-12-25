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
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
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
import com.islandsurvival.app.ui.coachMark
import com.islandsurvival.app.ui.OnboardingScreen
import com.islandsurvival.app.ui.ResultScreen
import com.islandsurvival.app.ui.Route
import com.islandsurvival.app.ui.RunningScreen
import com.islandsurvival.app.ui.StatsScreen
import com.islandsurvival.app.ui.AchievementsScreen
import com.islandsurvival.app.ui.Adaptive
import com.islandsurvival.app.ui.ReadableWidth
import com.islandsurvival.app.ui.isWideWindow
import com.islandsurvival.app.ui.LevelUpOverlay
import com.islandsurvival.app.ui.CollectionScreen
import com.islandsurvival.app.ui.Spacing
import com.islandsurvival.app.ui.Tab
import com.islandsurvival.app.ui.RedDot
import com.islandsurvival.app.domain.tr
import com.islandsurvival.app.ui.TodayTab
import com.islandsurvival.app.ui.buttonSounds

class IslandApp : Application() {
    /** The research build keeps its own settings and sign-in, apart from the normal app's on the same phone. */
    override fun getSharedPreferences(name: String?, mode: Int): android.content.SharedPreferences =
        super.getSharedPreferences(if (com.islandsurvival.app.domain.Exp.on && name != null) "exp_$name" else name, mode)

    override fun onCreate() {
        super.onCreate()
        // The language first: everything after shows text.
        applyLanguage(this)
        com.islandsurvival.app.platform.CrashLog.install(this)
        FocusNotifications.createChannel(this)
        com.islandsurvival.app.platform.Reminders.createChannel(this)
        Sounds.init(this)
        com.islandsurvival.app.platform.Music.init(this)
        forgetGitHubUpdater()
    }

    companion object {
        /** Picks Chinese or English from the setting and the phone's language. */
        fun applyLanguage(context: Context) {
            val choice = com.islandsurvival.app.domain.LanguageChoice.from(com.islandsurvival.app.platform.UiPrefs(context).language)
            com.islandsurvival.app.domain.I18n.lang = com.islandsurvival.app.domain.I18n.resolve(choice, context.resources.configuration.locales[0])
        }
    }

    /**
     * 0.60.8 removed the GitHub updater (updates come only from Google Play): drop what it left
     * on the phone, the tester's GitHub token and any downloaded APK.
     */
    private fun forgetGitHubUpdater() {
        Thread {
            runCatching {
                getSharedPreferences("updater", MODE_PRIVATE).edit().clear().commit()
                java.io.File(cacheDir, "updates").deleteRecursively()
            }
        }.start()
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
                Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize().buttonSounds()) {
                    AppRoot(vm)
                }
            }
        }
    }

    override fun onDestroy() {
        vm.attachActivity(null)
        super.onDestroy()
    }

    override fun onStart() {
        super.onStart()
        com.islandsurvival.app.platform.Music.onStart()
    }

    override fun onStop() {
        com.islandsurvival.app.platform.Music.onStop()
        super.onStop()
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    /** The home-screen widget's 開始專注 opens the focus page; the browser sign-in comes back here. */
    private fun handleIntent(intent: android.content.Intent?) {
        val data = intent?.data
        if (data != null && data.scheme == com.islandsurvival.app.domain.BrowserAuth.SCHEME && data.host == com.islandsurvival.app.domain.BrowserAuth.HOST) {
            intent.data = null // not again when the activity is recreated
            vm.finishBrowserSignIn(data.toString())
        }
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
    // The background music follows the screen (and, on the island, the time of day).
    val phase by androidx.compose.runtime.produceState(vm.dayPhase()) {
        while (true) {
            kotlinx.coroutines.delay(60_000)
            value = vm.dayPhase()
            vm.checkNewYear() // 1.0.15: midnight on 2027-01-01 with the game open
        }
    }
    val me by vm.player.collectAsStateWithLifecycle()
    val onVacation = me?.let { com.islandsurvival.app.domain.VacationRules.on(it.restUntilMs) } == true
    val track = com.islandsurvival.app.ui.MusicChoice.track(
        signIn = vm.ready && (vm.showLogin || !vm.onboarded || vm.story != null),
        gameOver = vm.gameOver != null,
        focusing = vm.active != null,
        tab = vm.tab,
        phase = phase,
        vacation = onVacation,
    )
    // The plain timer has no music (the game's groups do).
    val wanted = if (com.islandsurvival.app.domain.Exp.on && !vm.exp.ui.game) null else track
    androidx.compose.runtime.LaunchedEffect(wanted) { com.islandsurvival.app.platform.Music.want(wanted) }

    if (!vm.ready) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { LoadingIndicator(Modifier.size(64.dp)) }
        return
    }

    if (com.islandsurvival.app.domain.Exp.on) {
        com.islandsurvival.app.ui.ExpRoot(vm) { Toast(vm) }
        return
    }

    // Google Play's update screens open from here; a required update blocks everything else.
    val updateLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.StartIntentSenderForResult(),
    ) { r -> vm.onPlayFlowResult(r.resultCode == android.app.Activity.RESULT_OK) }
    androidx.compose.runtime.LaunchedEffect(vm.playFlow) { if (vm.playFlow != null) vm.launchPlayFlow(updateLauncher) }
    // 1.0.0: after a good focus session, Google Play's rating card (at most once a week), only
    // once the player is back on the tabs with no result, level-up or story over them.
    androidx.compose.runtime.LaunchedEffect(vm.route, vm.levelUp, vm.gameOver, vm.story, vm.newYearOpen) {
        if (vm.route == Route.Tabs && vm.levelUp == null && vm.gameOver == null && vm.story == null && !vm.newYearOpen) vm.maybeAskReview()
    }
    vm.requiredUpdate?.let { policy ->
        Box(Modifier.fillMaxSize().safeDrawingPadding()) {
            ReadableWidth { com.islandsurvival.app.ui.ForceUpdateScreen(vm, policy) }
            Toast(vm)
        }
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

    // 度假模式: the vacation page is the whole app until the vacation ends.
    // 停權 (0.85.2): a full ban is the whole app until it ends.
    val ban = vm.activeBan
    if (ban != null && ban.kind == com.islandsurvival.app.domain.BanKind.FULL && vm.active == null) {
        com.islandsurvival.app.ui.BanScreen(ban)
        return
    }

    if (onVacation && vm.active == null) {
        Box(Modifier.fillMaxSize()) {
            com.islandsurvival.app.ui.VacationScreen(vm)
            vm.gameOver?.let { com.islandsurvival.app.ui.GameOverOverlay(it, onDismiss = vm::dismissGameOver) }
            if (vm.gameOver == null) vm.comeback?.let { com.islandsurvival.app.ui.WelcomeBackOverlay(it, onDismiss = vm::dismissComeback) }
            Toast(vm)
        }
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
            route is Route.MineSetup -> Box(Modifier.safeDrawingPadding()) { ReadableWidth { com.islandsurvival.app.ui.MineSetupScreen(vm) } }
            route is Route.Checkout -> Box(Modifier.safeDrawingPadding()) { ReadableWidth { CheckoutScreen(vm) } }
            route is Route.Stats -> Box(Modifier.safeDrawingPadding()) { ReadableWidth { StatsScreen(vm) } }
            route is Route.Achievements -> Box(Modifier.safeDrawingPadding()) { ReadableWidth { AchievementsScreen(vm) } }
            route is Route.StudyRoom -> Box(Modifier.safeDrawingPadding()) { ReadableWidth { com.islandsurvival.app.ui.StudyRoomScreen(vm) } }
            route is Route.Team -> Box(Modifier.safeDrawingPadding()) { ReadableWidth { com.islandsurvival.app.ui.TeamScreen(vm) } }
            route is Route.Collection -> Box(Modifier.safeDrawingPadding()) { CollectionScreen(vm) }
            route is Route.Visit -> Box(Modifier.safeDrawingPadding()) { com.islandsurvival.app.ui.VisitScreen(vm) }
            route is Route.Leaderboard -> Box(Modifier.safeDrawingPadding()) { ReadableWidth { com.islandsurvival.app.ui.LeaderboardScreen(vm) } }
            route is Route.FriendFocus -> Box(Modifier.safeDrawingPadding()) { ReadableWidth { com.islandsurvival.app.ui.FriendFocusScreen(vm) } }
            route is Route.Feedback -> Box(Modifier.safeDrawingPadding()) { ReadableWidth { com.islandsurvival.app.ui.FeedbackScreen(vm, route.kind) } }
            route is Route.Gift -> Box(Modifier.safeDrawingPadding()) { ReadableWidth { com.islandsurvival.app.ui.GiftScreen(vm) } }
            else -> TabsScaffold(vm)
        }
        StoreDialogs(vm)
        com.islandsurvival.app.ui.CloudChoiceDialog(vm)
        if (vm.vacationAsk) com.islandsurvival.app.ui.VacationConfirmDialog(vm)
        vm.stallGame?.let { com.islandsurvival.app.ui.StallGameSheet(vm, it) }
        vm.board?.let { com.islandsurvival.app.ui.BoardSheet(vm, it) }
        if (vm.neighborPickerOpen) com.islandsurvival.app.ui.NeighborPicker(vm)
        vm.islanderOpen?.let { com.islandsurvival.app.ui.IslanderSheet(vm, it) }
        if (vm.guideOpen) com.islandsurvival.app.ui.GuideSheet(vm)
        if (vm.islandEventOpen) com.islandsurvival.app.ui.IslandEventDialog(vm)
        if (vm.playUpdateDownloaded) com.islandsurvival.app.ui.UpdateReadyBar(vm, Modifier.align(Alignment.BottomCenter))
        vm.levelUp?.let { LevelUpOverlay(it, onDismiss = vm::dismissLevelUp) }
        vm.gameOver?.let { com.islandsurvival.app.ui.GameOverOverlay(it, onDismiss = vm::dismissGameOver) }
        if (vm.gameOver == null) vm.comeback?.let { com.islandsurvival.app.ui.WelcomeBackOverlay(it, onDismiss = vm::dismissComeback) }
        // A story chapter waits until the level-up celebration is closed.
        if (vm.levelUp == null && vm.gameOver == null) vm.story?.let { com.islandsurvival.app.ui.StoryOverlay(vm, it) }
        // 1.0.15: the 2027 animation, once on the island tabs with nothing else celebrating;
        // the raid stories, announcements, the wheel, the other asks and the tour wait for it.
        val newYear = vm.newYearOpen && active == null && route == Route.Tabs && vm.levelUp == null && vm.gameOver == null &&
            vm.story == null && vm.comeback == null
        // 副本: its story (when it begins, or from its details), and its details from anywhere a raid shows.
        if (active == null && vm.levelUp == null && vm.gameOver == null && vm.story == null && !newYear) {
            val raidStory = vm.raidStory
            if (raidStory != null) com.islandsurvival.app.ui.RaidStoryOverlay(vm, raidStory) else com.islandsurvival.app.ui.RaidDetailDialog(vm)
            com.islandsurvival.app.ui.RaidStartDialog(vm)
            com.islandsurvival.app.ui.RaidBuyDialog(vm)
        }
        // New announcements pop up once nothing else is celebrating; confirmed ones stay in the 信箱.
        if (active == null && vm.levelUp == null && vm.gameOver == null && vm.story == null && !newYear && vm.raidStory == null) vm.popupAnnouncement?.let { com.islandsurvival.app.ui.AnnouncementPopup(vm, it) }
        // The daily wheel waits for the announcements and the tour.
        if (active == null && route == Route.Tabs && vm.levelUp == null && vm.gameOver == null && vm.story == null && !newYear &&
            vm.popupAnnouncement == null && (vm.tutorialStep == null || vm.tutorialStep == com.islandsurvival.app.ui.TutorialStep.WHEEL) &&
            vm.tutorialChapterDone == null
        ) vm.wheel?.let { com.islandsurvival.app.ui.DailyWheelDialog(vm, it) }
        // 「鬧鐘與提醒」 for sleep mode (0.80.11): after the celebrations, the news, the tour and the wheel.
        if (vm.sleepAlarmAsk && vm.onboarded && route == Route.Tabs && active == null && vm.levelUp == null && vm.gameOver == null && vm.story == null && !newYear &&
            vm.popupAnnouncement == null && vm.tutorialStep == null && vm.wheel == null
        ) com.islandsurvival.app.ui.SleepAlarmDialog(vm)
        // 一起專注 (0.81.7): after the celebrations, the news, the tour and the wheel.
        if (active == null && route == Route.Tabs && vm.levelUp == null && vm.gameOver == null && vm.story == null && !newYear &&
            vm.popupAnnouncement == null && vm.tutorialStep == null && vm.wheel == null
        ) vm.cofocusNews.firstOrNull()?.let { com.islandsurvival.app.ui.CoFocusDialog(vm, it) }
        // 天氣 (0.82.4): asked once, after everything else that pops up.
        if (vm.weatherAsk && route == Route.Tabs && active == null && vm.levelUp == null && vm.gameOver == null && vm.story == null && !newYear &&
            vm.popupAnnouncement == null && vm.tutorialStep == null && vm.wheel == null && !vm.sleepAlarmAsk && vm.cofocusNews.isEmpty()
        ) com.islandsurvival.app.ui.WeatherAskDialog(vm)
        if (active == null && route == Route.Tabs && !newYear) com.islandsurvival.app.ui.TutorialOverlay(vm)
        if (newYear) com.islandsurvival.app.ui.NewYearOverlay(onSeen = vm::newYearSeen, onDismiss = vm::dismissNewYear)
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
                Box(Modifier.weight(1f)) { TabPages(vm, wide = true, padding = padding.withoutStart()) }
            }
        } else {
            TabPages(vm, wide = false, padding = padding)
        }
    }
}

/** The page's padding without the top (the island draws under the status bar). */
@Composable
private fun PaddingValues.withoutTop(): PaddingValues {
    val dir = LocalLayoutDirection.current
    return PaddingValues(start = calculateStartPadding(dir), end = calculateEndPadding(dir), bottom = calculateBottomPadding())
}

/**
 * Dark status-bar icons on light pages ([light] and the light theme), white ones over the
 * island's sea, which is dark at every time of day.
 */
@Composable
private fun StatusBarIcons(light: Boolean) {
    val view = androidx.compose.ui.platform.LocalView.current
    if (view.isInEditMode) return
    val lightTheme = MaterialTheme.colorScheme.background.luminance() > 0.5f
    val dark = light && lightTheme
    androidx.compose.runtime.DisposableEffect(dark, lightTheme) {
        val window = (view.context as? android.app.Activity)?.window
        fun set(darkIcons: Boolean) {
            if (window != null) androidx.core.view.WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = darkIcons
        }
        set(dark)
        // Leaving the tabs (a full page opens): back to the theme's own icons.
        onDispose { set(lightTheme) }
    }
}

/** The page content's padding with the start side dropped (the rail already takes care of it). */
@Composable
private fun PaddingValues.withoutStart(): PaddingValues {
    val dir = LocalLayoutDirection.current
    return PaddingValues(top = calculateTopPadding(), end = calculateEndPadding(dir), bottom = calculateBottomPadding())
}

@Composable
private fun TabPages(vm: GameViewModel, wide: Boolean, padding: PaddingValues) {
    // The island's sea runs up under the status bar (white icons over it); its HUD and buttons
    // keep clear of the bar. Every other page stays below it.
    StatusBarIcons(light = vm.tab != Tab.ISLAND)
    val reduced = LocalReducedMotion.current
    Crossfade(
        targetState = vm.tab,
        animationSpec = tween(if (reduced) 0 else 180),
        label = "tab",
    ) { tab ->
        if (tab == Tab.ISLAND) {
            IslandTab(vm, Modifier.padding(padding.withoutTop()), statusBar = padding.calculateTopPadding())
        } else {
            Box(Modifier.padding(padding)) {
                when (tab) {
                    // The shop's grid uses all the room it gets.
                    Tab.SHOP -> ShopTab(vm)
                    Tab.TODAY -> ReadableWidth { TodayTab(vm) }
                    Tab.FOCUS -> ReadableWidth { FocusTab(vm) }
                    Tab.BAG -> ReadableWidth { BagTab(vm) }
                    Tab.SETTINGS -> ReadableWidth { com.islandsurvival.app.ui.MeTab(vm) }
                    Tab.ISLAND -> Unit
                }
            }
        }
    }
}

// The theme's main colour marks the current tab (amber in the amber theme).
@Composable
private fun TabBar(vm: GameViewModel) {
    ShortNavigationBar(modifier = Modifier.testTag("tab-bar")) {
        Tab.entries.filter { it.inBar }.forEach { t ->
            ShortNavigationBarItem(
                selected = vm.tab == t,
                onClick = { vm.selectTab(t) },
                icon = { TabIcon(vm, t) },
                label = { Text(t.label) },
                colors = ShortNavigationBarItemDefaults.colors(
                    selectedIndicatorColor = MaterialTheme.colorScheme.primaryContainer,
                    selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    selectedTextColor = MaterialTheme.colorScheme.primary,
                ),
                modifier = Modifier.coachMark("tab-${t.name}").testTag("tab-${t.name.lowercase()}"),
            )
        }
    }
}

/** A tab's icon; 任務 gets a red dot while a finished quest or reward waits to be collected (0.83.5). */
@Composable
private fun TabIcon(vm: GameViewModel, t: Tab) {
    val waiting = if (t == Tab.TODAY) vm.claimableToday else 0
    if (waiting > 0) {
        BadgedBox(badge = { RedDot(Modifier.testTag("tab-dot-${t.name.lowercase()}")) }) {
            GlyphIcon(t.glyph, contentDescription = tr("有 $waiting 個獎勵可以領", "$waiting rewards to collect"), size = IconSize.lg)
        }
    } else {
        GlyphIcon(t.glyph, contentDescription = null, size = IconSize.lg)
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
                icon = { TabIcon(vm, t) },
                label = { Text(t.label) },
                colors = NavigationRailItemDefaults.colors(
                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                    selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    selectedTextColor = MaterialTheme.colorScheme.primary,
                ),
                modifier = Modifier.padding(vertical = Spacing.xs).coachMark("tab-${t.name}").testTag("tab-${t.name.lowercase()}"),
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
    val reduced = com.islandsurvival.app.ui.LocalReducedMotion.current
    // Just below the screen titles, so the title of the page stays readable.
    Box(Modifier.fillMaxSize().safeDrawingPadding().padding(top = 64.dp), contentAlignment = Alignment.TopCenter) {
        SnackbarHost(host, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }.testTag("toast")) { data ->
            // Drops in from above the screen's top edge.
            val drop = remember(data) { androidx.compose.animation.core.Animatable(if (reduced) 0f else 1f) }
            LaunchedEffect(data) {
                drop.animateTo(0f, androidx.compose.animation.core.spring(dampingRatio = 0.8f, stiffness = 400f))
            }
            androidx.compose.material3.Snackbar(
                data,
                modifier = Modifier.graphicsLayer {
                    translationY = -drop.value * (size.height + 48.dp.toPx())
                },
            )
        }
    }
}

