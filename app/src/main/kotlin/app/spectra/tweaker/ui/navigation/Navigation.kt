// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.navigation

import app.spectra.tweaker.ui.m3e.SpectraHapticEngine
import app.spectra.tweaker.ui.screens.SecurityGate
import app.spectra.tweaker.ui.m3e.spectraContainer
import app.spectra.tweaker.ui.m3e.LocalHeaderCollapsed
import app.spectra.tweaker.ui.m3e.SpectraDepth
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.geometry.Offset
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.composed
import androidx.compose.animation.core.Animatable
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.runtime.Composable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.platform.LocalView
import kotlinx.coroutines.delay
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Alignment
import app.spectra.tweaker.data.AppPreferences
import app.spectra.tweaker.ui.screens.WidgetSettingsContent
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.ui.unit.dp
import app.spectra.tweaker.ui.m3e.SpectraFloatingNavBar
import app.spectra.tweaker.ui.m3e.SpectraNavBarInset
import app.spectra.tweaker.ui.m3e.SpectraSearchState
import app.spectra.tweaker.features.ai.SpectraAiState
import app.spectra.tweaker.ui.screens.AiAssistantSheet
import app.spectra.tweaker.ui.m3e.spectraBottomBlur
import app.spectra.tweaker.ui.m3e.LocalAmoledEnabled
import app.spectra.tweaker.ui.m3e.PetalMotion
import app.spectra.tweaker.ui.m3e.PredictiveSnapshotStore
import app.spectra.tweaker.ui.m3e.PetalSpring
import app.spectra.tweaker.ui.m3e.SpectraPredictiveBackContainer
import app.spectra.tweaker.ui.m3e.SpectraPredictiveJunction
import app.spectra.tweaker.ui.screens.*
import app.spectra.tweaker.ui.screens.AppUpdatesScreen
import app.spectra.tweaker.ui.screens.ReviewsScreen

sealed class Screen(val route: String) {
    object Home                : Screen("home")
    object Notifications       : Screen("notifications")
    object Settings            : Screen("settings")
    object ShakeTorch          : Screen("shake_torch")
    object TwistCamera         : Screen("twist_camera")
    object TaskManager         : Screen("task_manager")
    object Terminal            : Screen("terminal")
    object Equalizer           : Screen("equalizer")
    object Screensaver         : Screen("screensaver")
    object CacheCleaner        : Screen("cache_cleaner")
    object MusicLight          : Screen("music_light")
    object Haptics             : Screen("haptics")
    object CustomSounds        : Screen("custom_sounds")
    object VolumeStyles        : Screen("volume_styles")
    object PowerMenu           : Screen("power_menu")
    object ControlCenter       : Screen("control_center")
    object LockscreenWidgets   : Screen("lockscreen_widgets")
    object LiveCaption         : Screen("live_caption")
    object DoubleTapBack       : Screen("double_tap_back")
    object LiveFps             : Screen("live_fps")
    object FlipToDnd           : Screen("flip_to_dnd")
    object ChargingAnimation   : Screen("charging_animation")
    object VolumeBooster       : Screen("volume_booster")
    object MusicLeveler        : Screen("music_leveler")
    object SecurityMotion      : Screen("security_motion")
    object IntruderSelfie      : Screen("intruder_selfie")
    object WalkieTalkie        : Screen("walkie_talkie")
    object Compass             : Screen("compass")
    object FakeCall            : Screen("fake_call")
    object FakeShutdown        : Screen("fake_shutdown")
    object CustomQSTiles       : Screen("custom_qs_tiles")
    object ChargeLimit         : Screen("charge_limit")
    object BatteryHealth       : Screen("battery_health")
    object ImageUpscaler       : Screen("image_upscaler")
    object Shizuku             : Screen("shizuku")
    object AccessibilityManager : Screen("accessibility_manager")
    object VisibleFeatures     : Screen("visible_features")
    object FocusSoundscapes    : Screen("focus_soundscapes")
    object FlagshipUnlocks     : Screen("flagship_unlocks")
    object ArEnabler           : Screen("ar_enabler")
    object OsBlur              : Screen("os_blur")
    object ApkAuditor          : Screen("apk_auditor")
    object DisplayScaling      : Screen("display_scaling")
    object LanInspector        : Screen("lan_inspector")
    object PrivacyGuard        : Screen("privacy_guard")
    object Debloater           : Screen("debloater")
    object Freezer             : Screen("freezer")
    object ThemePatcher        : Screen("theme_patcher")
    object MixedAudio          : Screen("mixed_audio")
    object SoundMaster         : Screen("soundmaster")
    object UniversalPip        : Screen("universal_pip")
    object GpuRenderer         : Screen("gpu_renderer")
    object HotspotManager      : Screen("hotspot_manager")
    object ExtraDim            : Screen("extra_dim")
    object SignalLock          : Screen("signal_lock")
    object PixelGridSaver      : Screen("pixel_grid_saver")
    object AppUpdates          : Screen("app_updates")
    object Reviews             : Screen("reviews")
    object Flows               : Screen("flows")
    object AppProfiles         : Screen("app_profiles")
    object NotificationHub     : Screen("notification_hub")
    object ActivityStudio      : Screen("activity_studio")
    object SettingsTimeMachine : Screen("settings_time_machine")
    object SystemTuner : Screen("system_tuner")
    object TempPermissions : Screen("temp_permissions")
    object Widgets : Screen("widgets")
    /** Beta bento home: one full page per category tile. */
    object Category : Screen("category/{id}") {
        fun routeFor(id: String) = "category/$id"
    }
}

@Composable
private fun AnimatedVisibilityScope.PredictiveScreen(
    navController: NavHostController,
    entry: NavBackStackEntry,
    isHome: Boolean = false,
    content: @Composable () -> Unit,
) {
    // Resolved ONCE per entry, when it is first composed (it is the top entry then). Reading
    // navController.previousBackStackEntry on every recomposition returned the screen's own route
    // while it was exiting, which broke the underlay snapshot lookup.
    val previousRoute = remember(entry.id) {
        navController.previousBackStackEntry?.destination?.route
    }
    // An exiting card (pop already started, e.g. committed gesture still sliding out) must never
    // take a second back gesture; only pages that are staying or entering may.
    val notExiting = transition.targetState == EnterExitState.Visible
    // Back gestures are left to NavHost, which scrubs the pop transitions (shared elements included)
    // with the finger. Nothing else moves the screen.
    val route = entry.destination.route
            var scrolled by remember { mutableFloatStateOf(0f) }
            val scrollWatch = remember {
                object : NestedScrollConnection {
                    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                        scrolled = if (available.y > 0f) 0f else (scrolled - consumed.y).coerceIn(0f, 240f)
                        return Offset.Zero
                    }
                }
            }
            androidx.compose.runtime.CompositionLocalProvider(
                app.spectra.tweaker.ui.m3e.LocalSpectraAnimatedScope provides this@PredictiveScreen,
                LocalHeaderCollapsed provides (scrolled / 240f),
                app.spectra.tweaker.ui.m3e.LocalPageBloomSettled provides true,
            ) {
                val pageColor = if (LocalAmoledEnabled.current) Color.Black else MaterialTheme.colorScheme.background
                // Read inside the provider: the container transform needs this page's animation scope.
                val morph = if (route == Screen.Category.route) {
                    Modifier.spectraContainer("cat_${entry.arguments?.getString("id")}", isPage = true)
                } else if (isMorph(route)) {
                    Modifier.spectraContainer("feat_${SpectraDepth.morphTitle}", isPage = true)
                } else {
                    Modifier
                }
                Box(morph.nestedScroll(scrollWatch).fillMaxSize().background(pageColor).tabSwipe(navController, entry.destination.route)) {
                    content()
                }
            }
}

/** Position of a root tab page in the bottom bar, or -1 for any other page. */
private fun tabIndex(route: String?): Int = when (route) {
    Screen.Home.route -> 0
    Screen.Flows.route -> 1
    Screen.AppProfiles.route -> 2
    Screen.Notifications.route -> 3
    Screen.Settings.route -> 4
    else -> -1
}

private val TabRoutes by lazy {
    listOf(Screen.Home, Screen.Flows, Screen.AppProfiles, Screen.Notifications, Screen.Settings).map { it.route }
}

/** Swipe left/right on a root tab to move to its neighbour. Horizontal scrollers inside consume first. */
private fun Modifier.tabSwipe(nav: NavHostController, route: String?): Modifier = composed {
    val index = tabIndex(route)
    if (index < 0) return@composed Modifier
    val drag = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val context = androidx.compose.ui.platform.LocalContext.current
    val settle: () -> Unit = { scope.launch { drag.animateTo(0f, PetalMotion.spatialDefault()) } }
    Modifier.graphicsLayer {
        // The page follows the finger at reduced speed and recedes as it goes.
        val depth = (kotlin.math.abs(drag.value) / size.width).coerceIn(0f, 1f)
        translationX = drag.value * 0.35f * SpectraDepth.strength
        scaleX = 1f - depth * 0.12f * SpectraDepth.strength
        scaleY = scaleX
        shape = RoundedCornerShape(28.dp)
        clip = depth > 0.001f
    }.pointerInput(route) {
        var total = 0f
        detectHorizontalDragGestures(
            onDragStart = { total = 0f },
            onDragEnd = {
                val next = when {
                    total < -64.dp.toPx() -> index + 1
                    total > 64.dp.toPx() -> index - 1
                    else -> index
                }
                val target = TabRoutes.getOrNull(next)
                if (target != null && next != index && nav.currentDestination?.route == route) {
                    SpectraHapticEngine.selectionChanged(context, sound = null)
                    if (next == 0) nav.popBackStack(Screen.Home.route, inclusive = false)
                    else nav.navigate(target) {
                        popUpTo(Screen.Home.route) { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                    }
                }
                settle()
            },
            onDragCancel = { settle() },
        ) { _, amount ->
            total += amount
            // Resist at the first and last tab, where there is nowhere to go.
            val atEdge = (index == 0 && total > 0) || (index == TabRoutes.lastIndex && total < 0)
            scope.launch { drag.snapTo(if (atEdge) total * 0.25f else total) }
        }
    }
}

private fun isMorph(route: String?): Boolean = route == Screen.Category.route ||
    (route != null && tabIndex(route) < 0 && spectraRouteTitle(route) == SpectraDepth.morphTitle)

/** Page title shown in the floating bar: the feature name when we know it, otherwise a tidy version of the route. */
private fun spectraRouteTitle(route: String): String {
    SpectraAllFeatures.firstOrNull { it.route == route }?.let { return it.title }
    if (route.startsWith("category/")) {
        return app.spectra.tweaker.ui.m3e.spectraBentoCategoryById(route.removePrefix("category/"))?.title ?: "Category"
    }
    return route.substringBefore('/').replace('_', ' ').replaceFirstChar { it.uppercase() }
}

@Composable
fun SpectraNavHost(
    navController: NavHostController = rememberNavController(),
    startDestination: String = Screen.Home.route,
) {
    val rootView = LocalView.current.rootView
    DisposableEffect(navController, rootView) {
        var lastRoute: String? = navController.currentDestination?.route
        val listener = NavController.OnDestinationChangedListener { controller, dest, _ ->
            val prev = lastRoute
            // Only snapshot on FORWARD navigation. On a pop (esp. a gesture pop) the window currently
            // shows the underlay with the card hidden, so capturing then stores a picture of the
            // wrong screen under the popped route's key.
            val isForward = controller.previousBackStackEntry?.destination?.route == prev
            if (prev != null && prev != dest.route && isForward && !SpectraPredictiveJunction.gestureDismissed) {
                PredictiveSnapshotStore.capture(prev, rootView)
            }
            lastRoute = dest.route
        }
        navController.addOnDestinationChangedListener(listener)
        onDispose { navController.removeOnDestinationChangedListener(listener) }
    }

    // Clear the "gesture already animated this pop" flag only AFTER NavHost has read it for this
    // transition. Clearing it inside the destination listener (as before) ran before NavHost read it,
    // so the pop animated a second time over the finished gesture (ghost of the old page over Home).
    val currentEntry by navController.currentBackStackEntryAsState()
    LaunchedEffect(currentEntry) {
        if (SpectraPredictiveJunction.gestureDismissed) {
            // The exiting card is held for holdMillis; clear the flag only after that has elapsed.
            delay(SpectraPredictiveJunction.holdMillis + 200L)
            SpectraPredictiveJunction.clearGestureDismissed()
        }
    }

    // Opaque base so no cross-fade / scale gap ever shows the transparent window (black flash).
    val baseColor = if (LocalAmoledEnabled.current) Color.Black else MaterialTheme.colorScheme.background
    Box(Modifier.fillMaxSize().background(baseColor)) {
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val navbarBlur by AppPreferences.get(AppPreferences.NAVBAR_BLUR_ENABLED, true).collectAsState(true)
    val animationSpeed by AppPreferences.get(AppPreferences.ANIMATION_SPEED_SCALE, 1f).collectAsState(1f)
    androidx.compose.runtime.SideEffect { PetalSpring.durationScale = animationSpeed }
    val navbarLabels by AppPreferences.get(AppPreferences.NAVBAR_LABELS_ENABLED, false).collectAsState(false)

    // Real gaussian blur on the strip of page content that sits behind the floating bar.
    val navBottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    Box(
        modifier = Modifier
            .fillMaxSize()
            .spectraBottomBlur(
                enabled = navbarBlur,
                height = SpectraNavBarInset + navBottomInset + 40.dp,
                scrim = Color.Transparent,
            ),
    ) {
    val receded = SpectraDepth.openSheets > 0 || SpectraSearchState.active
    val recede by animateFloatAsState(
        targetValue = if (receded) 1f - 0.06f * SpectraDepth.strength else 1f,
        animationSpec = PetalSpring.defaultSpatial(),
        label = "depthRecede",
    )
    androidx.compose.animation.SharedTransitionLayout(Modifier.graphicsLayer { scaleX = recede; scaleY = recede }) {
    androidx.compose.runtime.CompositionLocalProvider(app.spectra.tweaker.ui.m3e.LocalSpectraSharedScope provides this) {
    NavHost(
        navController = navController,
        startDestination = startDestination,
        // One depth-parallax motion for every page: tabs by position, everything else push/pop.
        enterTransition = {
            if (isMorph(targetState.destination.route)) PetalMotion.morphUnderEnter() else {
            val from = tabIndex(initialState.destination.route)
            val to = tabIndex(targetState.destination.route)
            if (from >= 0 && to >= 0) PetalMotion.tabEnter(to > from) else PetalMotion.forwardEnter()
            }
        },
        exitTransition = {
            if (isMorph(targetState.destination.route)) PetalMotion.morphUnderExit() else {
            val from = tabIndex(initialState.destination.route)
            val to = tabIndex(targetState.destination.route)
            if (from >= 0 && to >= 0) PetalMotion.tabExit(to > from) else PetalMotion.forwardExit()
            }
        },
        popEnterTransition = {
            if (isMorph(initialState.destination.route)) PetalMotion.morphUnderEnter() else {
            val from = tabIndex(initialState.destination.route)
            val to = tabIndex(targetState.destination.route)
            if (SpectraPredictiveJunction.gestureDismissed) EnterTransition.None
            else if (from >= 0 && to >= 0) PetalMotion.tabPopEnter() else PetalMotion.backEnter()
            }
        },
        popExitTransition = {
            if (isMorph(initialState.destination.route)) PetalMotion.morphUnderExit() else {
            if (SpectraPredictiveJunction.gestureDismissed) {
                // The gesture already animated the card; hold it composed while its release tail plays.
                slideOutHorizontally(tween(SpectraPredictiveJunction.holdMillis, easing = LinearEasing)) { 1 }
            } else {
                val from = tabIndex(initialState.destination.route)
                val to = tabIndex(targetState.destination.route)
                if (from >= 0 && to >= 0) PetalMotion.tabPopExit() else PetalMotion.backExit()
            }
            }
        },
    ) {
        composable(Screen.Home.route)               { entry -> PredictiveScreen(navController, entry, isHome = true) { HomeScreen(navController) } }
        composable(Screen.Notifications.route)      { entry -> PredictiveScreen(navController, entry) { NotificationsScreen(navController) } }
        composable(Screen.Settings.route)           { entry -> PredictiveScreen(navController, entry) { SettingsScreen(navController) } }
        composable(
            Screen.Category.route,
            arguments = listOf(androidx.navigation.navArgument("id") { type = androidx.navigation.NavType.StringType }),
        ) { entry ->
            PredictiveScreen(navController, entry) {
                app.spectra.tweaker.ui.screens.CategoryScreen(navController, entry.arguments?.getString("id"))
            }
        }
        composable(Screen.ShakeTorch.route)         { entry -> PredictiveScreen(navController, entry) { ShakeTorchScreen(navController) } }
        composable(Screen.TwistCamera.route)        { entry -> PredictiveScreen(navController, entry) { TwistCameraScreen(navController) } }
        composable(Screen.TaskManager.route)        { entry -> PredictiveScreen(navController, entry) { TaskManagerScreen(navController) } }
        composable(Screen.Terminal.route)           { entry -> PredictiveScreen(navController, entry) { TerminalScreen(navController) } }
        composable(Screen.Equalizer.route)          { entry -> PredictiveScreen(navController, entry) { EqualizerScreen(navController) } }
        composable(Screen.Screensaver.route)        { entry -> PredictiveScreen(navController, entry) { ScreensaverScreen(navController) } }
        composable(Screen.CacheCleaner.route)       { entry -> PredictiveScreen(navController, entry) { CacheCleanerScreen(navController) } }
        composable(Screen.MusicLight.route)         { entry -> PredictiveScreen(navController, entry) { MusicLightScreen(navController) } }
        composable(Screen.Haptics.route)            { entry -> PredictiveScreen(navController, entry) { HapticsScreen(navController) } }
        composable(Screen.CustomSounds.route)       { entry -> PredictiveScreen(navController, entry) { CustomSoundsScreen(navController) } }
        composable(Screen.LiveCaption.route)        { entry -> PredictiveScreen(navController, entry) { LiveCaptionScreen(navController) } }
        composable(Screen.VolumeStyles.route)       { entry -> PredictiveScreen(navController, entry) { VolumeStylesScreen(navController) } }
        composable(Screen.PowerMenu.route)          { entry -> PredictiveScreen(navController, entry) { PowerMenuScreen(navController) } }
        composable(Screen.ControlCenter.route)      { entry -> PredictiveScreen(navController, entry) { ControlCenterScreen(navController) } }
        composable(Screen.LockscreenWidgets.route)  { entry -> PredictiveScreen(navController, entry) { LockscreenWidgetsScreen(navController) } }
        composable(Screen.DoubleTapBack.route)      { entry -> PredictiveScreen(navController, entry) { DoubleTapBackScreen(navController) } }
        composable(Screen.LiveFps.route)            { entry -> PredictiveScreen(navController, entry) { LiveFpsScreen(navController) } }
        composable(Screen.FlipToDnd.route)          { entry -> PredictiveScreen(navController, entry) { FlipToDndScreen(navController) } }
        composable(Screen.ChargingAnimation.route)  { entry -> PredictiveScreen(navController, entry) { ChargingAnimationScreen(navController) } }
        composable(Screen.VolumeBooster.route)      { entry -> PredictiveScreen(navController, entry) { VolumeBoosterScreen(navController) } }
        composable(Screen.MusicLeveler.route)       { entry -> PredictiveScreen(navController, entry) { MusicLevelerScreen(navController) } }
        composable(Screen.SecurityMotion.route)     { entry -> PredictiveScreen(navController, entry) { SecurityGate(navController) { SecurityMotionScreen(navController) } } }
        composable(Screen.IntruderSelfie.route)     { entry -> PredictiveScreen(navController, entry) { IntruderSelfieScreen(navController) } }
        composable(Screen.WalkieTalkie.route)       { entry -> PredictiveScreen(navController, entry) { WalkieTalkieScreen(navController) } }
        composable(Screen.Compass.route)            { entry -> PredictiveScreen(navController, entry) { CompassScreen(navController) } }
        composable(Screen.FakeCall.route)           { entry -> PredictiveScreen(navController, entry) { FakeCallScreen(navController) } }
        composable(Screen.FakeShutdown.route)       { entry -> PredictiveScreen(navController, entry) { SecurityGate(navController) { FakeShutdownScreen(navController) } } }
        composable(Screen.CustomQSTiles.route)      { entry -> PredictiveScreen(navController, entry) { CustomQSTilesScreen(navController) } }
        composable(Screen.Widgets.route)                 { entry -> PredictiveScreen(navController, entry) { WidgetSettingsContent(onBack = { navController.popBackStack() }) } }
        composable(Screen.ChargeLimit.route)        { entry -> PredictiveScreen(navController, entry) { ChargeLimitScreen(navController) } }
        composable(Screen.BatteryHealth.route)      { entry -> PredictiveScreen(navController, entry) { BatteryHealthScreen(navController) } }
        composable(Screen.Shizuku.route)            { entry -> PredictiveScreen(navController, entry) { ShizukuScreen(navController) } }
        composable(Screen.AccessibilityManager.route) { entry -> PredictiveScreen(navController, entry) { AccessibilityManagerScreen(navController) } }
        composable(Screen.ImageUpscaler.route)      { entry -> PredictiveScreen(navController, entry) { ImageUpscalerScreen(navController) } }
        composable(Screen.VisibleFeatures.route)    { entry -> PredictiveScreen(navController, entry) { VisibleFeaturesScreen(navController) } }
        composable(Screen.FocusSoundscapes.route)   { entry -> PredictiveScreen(navController, entry) { FocusSoundscapesScreen(navController) } }
        composable(Screen.FlagshipUnlocks.route)    { entry -> PredictiveScreen(navController, entry) { FlagshipUnlocksScreen(navController) } }
        composable(Screen.ArEnabler.route)          { entry -> PredictiveScreen(navController, entry) { ArEnablerScreen(navController) } }
        composable(Screen.OsBlur.route)             { entry -> PredictiveScreen(navController, entry) { OsBlurScreen(navController) } }
        composable(Screen.ApkAuditor.route)         { entry -> PredictiveScreen(navController, entry) { ApkAuditorScreen(navController) } }
        composable(Screen.DisplayScaling.route)     { entry -> PredictiveScreen(navController, entry) { DisplayScalingScreen(navController) } }
        composable(Screen.LanInspector.route)       { entry -> PredictiveScreen(navController, entry) { LanInspectorScreen(navController) } }
        composable(Screen.PrivacyGuard.route)       { entry -> PredictiveScreen(navController, entry) { SecurityGate(navController) { PrivacyGuardScreen(navController) } } }
        composable(Screen.Debloater.route)          { entry -> PredictiveScreen(navController, entry) { DebloaterScreen(navController) } }
        composable(Screen.Freezer.route)            { entry -> PredictiveScreen(navController, entry) { FreezerScreen(navController) } }
        composable(Screen.ThemePatcher.route)       { entry -> PredictiveScreen(navController, entry) { ThemePatcherScreen(navController) } }
        composable(Screen.MixedAudio.route)         { entry -> PredictiveScreen(navController, entry) { MixedAudioScreen(navController) } }
        composable(Screen.SoundMaster.route)        { entry -> PredictiveScreen(navController, entry) { SoundMasterScreen(navController) } }
        composable(Screen.UniversalPip.route)       { entry -> PredictiveScreen(navController, entry) { UniversalPipScreen(navController) } }
        composable(Screen.Flows.route)              { entry -> PredictiveScreen(navController, entry) { FlowsScreen(navController) } }
        composable(Screen.AppProfiles.route)        { entry -> PredictiveScreen(navController, entry) { SpectraStudioScreen(navController) } }
        composable(Screen.NotificationHub.route)    { entry -> PredictiveScreen(navController, entry) { NotificationHubScreen(navController) } }
        composable(Screen.ActivityStudio.route)     { entry -> PredictiveScreen(navController, entry) { ActivityStudioScreen(navController) } }
        composable(Screen.GpuRenderer.route)        { entry -> PredictiveScreen(navController, entry) { GpuRendererScreen(navController) } }
        composable(Screen.HotspotManager.route)     { entry -> PredictiveScreen(navController, entry) { HotspotManagerScreen(navController) } }
        composable(Screen.ExtraDim.route)           { entry -> PredictiveScreen(navController, entry) { ExtraDimScreen(navController) } }
        composable(Screen.SignalLock.route)         { entry -> PredictiveScreen(navController, entry) { SignalLockScreen(navController) } }
        composable(Screen.PixelGridSaver.route)     { entry -> PredictiveScreen(navController, entry) { PixelGridSaverScreen(navController) } }
        composable(Screen.AppUpdates.route)         { entry -> PredictiveScreen(navController, entry) { AppUpdatesScreen(navController) } }
        composable(Screen.Reviews.route)            { entry -> PredictiveScreen(navController, entry) { ReviewsScreen(navController) } }
        composable(Screen.SettingsTimeMachine.route) { entry -> PredictiveScreen(navController, entry) { SettingsTimeMachineScreen(navController) } }
        composable(Screen.SystemTuner.route)       { entry -> PredictiveScreen(navController, entry) { SystemTunerScreen(navController) } }
        composable(Screen.TempPermissions.route) { entry -> PredictiveScreen(navController, entry) { TempPermissionsScreen(navController) } }
    }
    } }
    }

    // The bar is shown on every page. Tab pages get tabs, every other page gets back + title.
    if (currentRoute != null) {
        val isTabPage = currentRoute == Screen.Home.route ||
            currentRoute == Screen.Flows.route ||
            currentRoute == Screen.AppProfiles.route ||
            currentRoute == Screen.Notifications.route ||
            currentRoute == Screen.Settings.route
        val isDetail = !isTabPage
        val detailTitle = if (isTabPage) null else spectraRouteTitle(currentRoute)
        SpectraFloatingNavBar(
            currentRoute = currentRoute,
            detailTitle = detailTitle,
            searchActive = SpectraSearchState.active,
            showLabels = navbarLabels,
            onNavigateHome = {
                if (currentRoute != Screen.Home.route) {
                    navController.popBackStack(Screen.Home.route, inclusive = false)
                }
            },
            onNavigateFlows = {
                if (currentRoute != Screen.Flows.route) {
                    navController.navigate(Screen.Flows.route) {
                        popUpTo(Screen.Home.route) { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                    }
                }
            },
            onNavigateProfiles = {
                if (currentRoute != Screen.AppProfiles.route) {
                    navController.navigate(Screen.AppProfiles.route) {
                        popUpTo(Screen.Home.route) { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                    }
                }
            },
            onNavigateNotifications = {
                if (currentRoute != Screen.Notifications.route) {
                    navController.navigate(Screen.Notifications.route) {
                        popUpTo(Screen.Home.route) { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                    }
                }
            },
            onNavigateSettings = {
                if (currentRoute != Screen.Settings.route) {
                    navController.navigate(Screen.Settings.route) {
                        popUpTo(Screen.Home.route) { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                    }
                }
            },
            onBack = { navController.popBackStack() },
            onSearch = {
                if (SpectraSearchState.active) {
                    SpectraSearchState.close()
                } else {
                    if (currentRoute != Screen.Home.route) {
                        navController.popBackStack(Screen.Home.route, inclusive = false)
                    }
                    SpectraSearchState.open()
                }
            },
            onAi = { SpectraAiState.open() },
            // Kept out of page snapshots, otherwise the back underlay shows a second, ghost bar.
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .drawWithContent { if (!PredictiveSnapshotStore.capturing) drawContent() },
        )
    }
    // Spectra AI sheet: one host, opens over any page.
    if (SpectraAiState.visible) {
        AiAssistantSheet(
            onDismiss = { SpectraAiState.close() },
            onOpenShizuku = {
                SpectraAiState.close()
                navController.navigate(Screen.Shizuku.route) { launchSingleTop = true }
            },
        )
    }
    }
}
