// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.navigation

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.animation.core.CubicBezierEasing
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
import androidx.compose.runtime.mutableStateMapOf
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
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavHostController
import androidx.activity.BackEventCompat
import androidx.compose.animation.core.animateDp
import androidx.compose.animation.core.animateFloat
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.snapshotFlow
import android.os.Build
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.TileMode
import app.spectra.tweaker.ui.m3e.rememberSpectraPowerSave
import app.spectra.tweaker.ui.m3e.SpectraNavBarBack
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
import app.spectra.tweaker.ui.m3e.PetalSpring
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

/**
 * Back-stack level of every page currently on screen. A page is "underneath" when a higher one is showing.
 * Read from the back stack, not from the NavHost transition lambdas: those also run outside the change
 * they describe, which blurred and shrank the page being swiped away.
 */
private class PageLevels {
    val byId = mutableStateMapOf<String, Int>()
    // Petal "Scale" back gesture: on while a swipe is in flight, with the dim/blur strength under it.
    var scaleBack by mutableStateOf(false)
    var scrim by mutableFloatStateOf(1f)
    var edgeRight by mutableStateOf(false)
}

/** Geometry of Petal's "Scale" predictive back style (PetalBackStyle.kt). */
private class ScaleBackGesture {
    var active by mutableStateOf(false)
    var releaseProgress by mutableFloatStateOf(-1f)
}

private const val SCALE_BACK_MIN = 0.85f
private const val SCALE_BACK_DIM = 0.40f
private val ScaleBackEasing = CubicBezierEasing(0.1f, 0.1f, 0f, 1f)

private val UnderBlur = 24.dp
private const val UNDER_SCALE = 0.92f

@Composable
private fun AnimatedVisibilityScope.PredictiveScreen(
    navController: NavHostController,
    entry: NavBackStackEntry,
    pages: PageLevels,
    scaleStyle: Boolean,
    content: @Composable () -> Unit,
) {
    val route = entry.destination.route
    // Saveable, so a page you come back to keeps its collapsed header.
    var scrolled by rememberSaveable { mutableFloatStateOf(0f) }
    val scrollWatch = remember {
        object : NestedScrollConnection {
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                scrolled = if (available.y > 0f) 0f else (scrolled - consumed.y).coerceIn(0f, 240f)
                return Offset.Zero
            }
        }
    }

    // The floating bar follows the back gesture: NavHost seeks this page's transition with the finger.
    val exit = transition.animateFloat(
        transitionSpec = { tween(PetalSpring.scaledMillis(PetalMotion.BACK_MILLIS), easing = LinearEasing) },
        label = "backProgress",
    ) { if (it == EnterExitState.PostExit) 1f else 0f }
    val current = navController.currentBackStackEntryAsState()
    val gesture = remember { ScaleBackGesture() }
    LaunchedEffect(entry.id, scaleStyle) {
        if (!scaleStyle || PetalSpring.reduceMotion) return@LaunchedEffect
        snapshotFlow { exit.value to (current.value?.id == entry.id) }.collect { (p, onTop) ->
            when {
                onTop && p > 0f -> {
                    gesture.active = true
                    gesture.releaseProgress = -1f
                    pages.scaleBack = true
                    pages.scrim = 1f
                }
                onTop -> if (gesture.active) {
                    gesture.active = false
                    pages.scaleBack = false
                }
                // Popped mid-swipe: the finger lifted and the gesture was committed.
                gesture.active -> {
                    if (gesture.releaseProgress < 0f) gesture.releaseProgress = p
                    val r = gesture.releaseProgress
                    pages.scrim = 1f - ((p - r) / (1f - r).coerceAtLeast(0.01f)).coerceIn(0f, 1f)
                }
            }
        }
    }
    DisposableEffect(entry.id) { onDispose { if (gesture.active) pages.scaleBack = false } }
    DisposableEffect(entry.id) { onDispose { SpectraNavBarBack.progress = 0f } }
    LaunchedEffect(entry.id) {
        // Only the entry still on top of the back stack publishes, which is true while a gesture is in
        // flight and false for button pops and forward navigation.
        snapshotFlow { if (current.value?.id == entry.id) exit.value else null }.collect { progress ->
            if (progress != null) {
                SpectraNavBarBack.toHome =
                    navController.previousBackStackEntry?.destination?.route == Screen.Home.route
                SpectraNavBarBack.progress = progress
            }
        }
    }

    val level = rememberSaveable { navController.currentBackStack.value.indexOfFirst { it.id == entry.id } }
    DisposableEffect(entry.id) {
        pages.byId[entry.id] = level
        onDispose { pages.byId.remove(entry.id) }
    }
    val isUnder = pages.byId.values.any { it > level }

    // The moving top page becomes a rounded card with a shadow.
    val corner by transition.animateDp(label = "pageCorner") {
        if (it != EnterExitState.Visible && !isUnder) 32.dp else 0.dp
    }

    // Depth: the page underneath sits further back and out of focus, and comes forward as the top one leaves.
    val depth by transition.animateFloat(
        transitionSpec = { tween(PetalSpring.scaledMillis(PetalMotion.BACK_MILLIS), easing = LinearEasing) },
        label = "pageDepth",
    ) { if (it != EnterExitState.Visible && isUnder && !PetalSpring.reduceMotion) 1f else 0f }
    val blurAllowed = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !rememberSpectraPowerSave()

    androidx.compose.runtime.CompositionLocalProvider(
        app.spectra.tweaker.ui.m3e.LocalSpectraAnimatedScope provides this@PredictiveScreen,
        LocalHeaderCollapsed provides (scrolled / 240f),
        app.spectra.tweaker.ui.m3e.LocalPageBloomSettled provides true,
    ) {
        val pageColor = if (LocalAmoledEnabled.current) Color.Black else MaterialTheme.colorScheme.background
        // Read inside the provider: the container transform needs this page's animation scope.
        val morph = if (route == Screen.Category.route) {
            Modifier.spectraContainer("cat_${entry.arguments?.getString("id")}", isPage = true)
        } else {
            Modifier
        }
        val card = Modifier.graphicsLayer {
            if (gesture.active) {
                val p = exit.value.coerceIn(0f, 1f)
                val release = gesture.releaseProgress
                val dragged = if (release < 0f) p else release
                var scale = 1f - (1f - SCALE_BACK_MIN) * ScaleBackEasing.transform(dragged)
                var post = 0f
                if (release >= 0f) {
                    // Committed: keep shrinking and leave to the right, as Petal does by default.
                    post = ((p - release) / (1f - release).coerceAtLeast(0.01f)).coerceIn(0f, 1f)
                    scale += (SCALE_BACK_MIN - scale) * post
                }
                val shrink = ((1f - scale) / (1f - SCALE_BACK_MIN)).coerceIn(0f, 1f)
                scaleX = scale
                scaleY = scale
                translationX = post * size.width
                transformOrigin = TransformOrigin(if (pages.edgeRight) 0.2f else 0.8f, 0.5f)
                if (shrink > 0.01f) {
                    shape = RoundedCornerShape(28.dp * shrink)
                    clip = true
                    shadowElevation = 8.dp.toPx() * shrink
                }
                return@graphicsLayer
            }
            if (isUnder && pages.scaleBack) {
                // The page underneath stays still, blurred and dimmed, until the swipe commits.
                val radius = UnderBlur.toPx() * pages.scrim
                if (blurAllowed && radius > 0.5f) renderEffect = BlurEffect(radius, radius, TileMode.Clamp)
                return@graphicsLayer
            }
            if (depth > 0.001f) {
                val scale = 1f - (1f - UNDER_SCALE) * depth
                scaleX = scale
                scaleY = scale
                val radius = UnderBlur.toPx() * depth
                if (blurAllowed && radius > 0.5f) renderEffect = BlurEffect(radius, radius, TileMode.Clamp)
            }
            if (corner > 0.5.dp) {
                shape = RoundedCornerShape(corner)
                clip = true
                if (!isUnder) shadowElevation = 24.dp.toPx()
            }
        }
        val dim = Modifier.drawWithContent {
            drawContent()
            if (isUnder && pages.scaleBack) drawRect(Color.Black, alpha = SCALE_BACK_DIM * pages.scrim)
        }
        Box(morph.then(card).then(dim).nestedScroll(scrollWatch).fillMaxSize().background(pageColor).tabSwipe(navController, route)) {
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

private fun isMorph(route: String?): Boolean = route == Screen.Category.route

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
    // Search is part of the page, not a sheet over it, so the app stays full size.
    val receded = SpectraDepth.openSheets > 0
    val recede by animateFloatAsState(
        targetValue = if (receded) 1f - 0.06f * SpectraDepth.strength else 1f,
        animationSpec = PetalSpring.defaultSpatial(),
        label = "depthRecede",
    )
    androidx.compose.animation.SharedTransitionLayout(Modifier.graphicsLayer { scaleX = recede; scaleY = recede }) {
    androidx.compose.runtime.CompositionLocalProvider(app.spectra.tweaker.ui.m3e.LocalSpectraSharedScope provides this) {
    val pages = remember { PageLevels() }
    // Petal's scale back gesture applies to the list Home; Bento keeps its own motion.
    val bento by AppPreferences.get(AppPreferences.HOME_BENTO_BETA, false).collectAsState(false)
    val scaleStyle = !bento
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
            val from = tabIndex(initialState.destination.route)
            val to = tabIndex(targetState.destination.route)
            if (isMorph(initialState.destination.route)) PetalMotion.morphUnderEnter()
            else if (from >= 0 && to >= 0) PetalMotion.tabPopEnter() else PetalMotion.backEnter()
        },
        popExitTransition = {
            val from = tabIndex(initialState.destination.route)
            val to = tabIndex(targetState.destination.route)
            if (isMorph(initialState.destination.route)) PetalMotion.morphUnderExit()
            else if (from >= 0 && to >= 0) PetalMotion.tabPopExit() else PetalMotion.backExit()
        },
        // The back gesture has its own transitions; without these NavHost falls back to its defaults.
        predictivePopEnterTransition = { edge ->
            if (isMorph(initialState.destination.route)) PetalMotion.morphUnderEnter()
            else if (scaleStyle && !PetalSpring.reduceMotion) PetalMotion.scaleGestureEnter()
            else PetalMotion.gestureEnter(fromRight = edge == BackEventCompat.EDGE_RIGHT)
        },
        predictivePopExitTransition = { edge ->
            pages.edgeRight = edge == BackEventCompat.EDGE_RIGHT
            if (isMorph(initialState.destination.route)) PetalMotion.morphUnderExit()
            else if (scaleStyle && !PetalSpring.reduceMotion) PetalMotion.scaleGestureExit()
            else PetalMotion.gestureExit(fromRight = edge == BackEventCompat.EDGE_RIGHT)
        },
    ) {
        composable(Screen.Home.route)               { entry -> PredictiveScreen(navController, entry, pages, scaleStyle) { HomeScreen(navController) } }
        composable(Screen.Notifications.route)      { entry -> PredictiveScreen(navController, entry, pages, scaleStyle) { NotificationsScreen(navController) } }
        composable(Screen.Settings.route)           { entry -> PredictiveScreen(navController, entry, pages, scaleStyle) { SettingsScreen(navController) } }
        composable(
            Screen.Category.route,
            arguments = listOf(androidx.navigation.navArgument("id") { type = androidx.navigation.NavType.StringType }),
        ) { entry ->
            PredictiveScreen(navController, entry, pages, scaleStyle) {
                app.spectra.tweaker.ui.screens.CategoryScreen(navController, entry.arguments?.getString("id"))
            }
        }
        composable(Screen.ShakeTorch.route)         { entry -> PredictiveScreen(navController, entry, pages, scaleStyle) { ShakeTorchScreen(navController) } }
        composable(Screen.TwistCamera.route)        { entry -> PredictiveScreen(navController, entry, pages, scaleStyle) { TwistCameraScreen(navController) } }
        composable(Screen.TaskManager.route)        { entry -> PredictiveScreen(navController, entry, pages, scaleStyle) { TaskManagerScreen(navController) } }
        composable(Screen.Terminal.route)           { entry -> PredictiveScreen(navController, entry, pages, scaleStyle) { TerminalScreen(navController) } }
        composable(Screen.Equalizer.route)          { entry -> PredictiveScreen(navController, entry, pages, scaleStyle) { EqualizerScreen(navController) } }
        composable(Screen.Screensaver.route)        { entry -> PredictiveScreen(navController, entry, pages, scaleStyle) { ScreensaverScreen(navController) } }
        composable(Screen.CacheCleaner.route)       { entry -> PredictiveScreen(navController, entry, pages, scaleStyle) { CacheCleanerScreen(navController) } }
        composable(Screen.MusicLight.route)         { entry -> PredictiveScreen(navController, entry, pages, scaleStyle) { MusicLightScreen(navController) } }
        composable(Screen.Haptics.route)            { entry -> PredictiveScreen(navController, entry, pages, scaleStyle) { HapticsScreen(navController) } }
        composable(Screen.CustomSounds.route)       { entry -> PredictiveScreen(navController, entry, pages, scaleStyle) { CustomSoundsScreen(navController) } }
        composable(Screen.LiveCaption.route)        { entry -> PredictiveScreen(navController, entry, pages, scaleStyle) { LiveCaptionScreen(navController) } }
        composable(Screen.VolumeStyles.route)       { entry -> PredictiveScreen(navController, entry, pages, scaleStyle) { VolumeStylesScreen(navController) } }
        composable(Screen.PowerMenu.route)          { entry -> PredictiveScreen(navController, entry, pages, scaleStyle) { PowerMenuScreen(navController) } }
        composable(Screen.ControlCenter.route)      { entry -> PredictiveScreen(navController, entry, pages, scaleStyle) { ControlCenterScreen(navController) } }
        composable(Screen.LockscreenWidgets.route)  { entry -> PredictiveScreen(navController, entry, pages, scaleStyle) { LockscreenWidgetsScreen(navController) } }
        composable(Screen.DoubleTapBack.route)      { entry -> PredictiveScreen(navController, entry, pages, scaleStyle) { DoubleTapBackScreen(navController) } }
        composable(Screen.LiveFps.route)            { entry -> PredictiveScreen(navController, entry, pages, scaleStyle) { LiveFpsScreen(navController) } }
        composable(Screen.FlipToDnd.route)          { entry -> PredictiveScreen(navController, entry, pages, scaleStyle) { FlipToDndScreen(navController) } }
        composable(Screen.ChargingAnimation.route)  { entry -> PredictiveScreen(navController, entry, pages, scaleStyle) { ChargingAnimationScreen(navController) } }
        composable(Screen.VolumeBooster.route)      { entry -> PredictiveScreen(navController, entry, pages, scaleStyle) { VolumeBoosterScreen(navController) } }
        composable(Screen.MusicLeveler.route)       { entry -> PredictiveScreen(navController, entry, pages, scaleStyle) { MusicLevelerScreen(navController) } }
        composable(Screen.SecurityMotion.route)     { entry -> PredictiveScreen(navController, entry, pages, scaleStyle) { SecurityGate(navController) { SecurityMotionScreen(navController) } } }
        composable(Screen.IntruderSelfie.route)     { entry -> PredictiveScreen(navController, entry, pages, scaleStyle) { IntruderSelfieScreen(navController) } }
        composable(Screen.WalkieTalkie.route)       { entry -> PredictiveScreen(navController, entry, pages, scaleStyle) { WalkieTalkieScreen(navController) } }
        composable(Screen.Compass.route)            { entry -> PredictiveScreen(navController, entry, pages, scaleStyle) { CompassScreen(navController) } }
        composable(Screen.FakeCall.route)           { entry -> PredictiveScreen(navController, entry, pages, scaleStyle) { FakeCallScreen(navController) } }
        composable(Screen.FakeShutdown.route)       { entry -> PredictiveScreen(navController, entry, pages, scaleStyle) { SecurityGate(navController) { FakeShutdownScreen(navController) } } }
        composable(Screen.CustomQSTiles.route)      { entry -> PredictiveScreen(navController, entry, pages, scaleStyle) { CustomQSTilesScreen(navController) } }
        composable(Screen.Widgets.route)                 { entry -> PredictiveScreen(navController, entry, pages, scaleStyle) { WidgetSettingsContent(onBack = { navController.popBackStack() }) } }
        composable(Screen.ChargeLimit.route)        { entry -> PredictiveScreen(navController, entry, pages, scaleStyle) { ChargeLimitScreen(navController) } }
        composable(Screen.BatteryHealth.route)      { entry -> PredictiveScreen(navController, entry, pages, scaleStyle) { BatteryHealthScreen(navController) } }
        composable(Screen.Shizuku.route)            { entry -> PredictiveScreen(navController, entry, pages, scaleStyle) { ShizukuScreen(navController) } }
        composable(Screen.AccessibilityManager.route) { entry -> PredictiveScreen(navController, entry, pages, scaleStyle) { AccessibilityManagerScreen(navController) } }
        composable(Screen.ImageUpscaler.route)      { entry -> PredictiveScreen(navController, entry, pages, scaleStyle) { ImageUpscalerScreen(navController) } }
        composable(Screen.VisibleFeatures.route)    { entry -> PredictiveScreen(navController, entry, pages, scaleStyle) { VisibleFeaturesScreen(navController) } }
        composable(Screen.FocusSoundscapes.route)   { entry -> PredictiveScreen(navController, entry, pages, scaleStyle) { FocusSoundscapesScreen(navController) } }
        composable(Screen.FlagshipUnlocks.route)    { entry -> PredictiveScreen(navController, entry, pages, scaleStyle) { FlagshipUnlocksScreen(navController) } }
        composable(Screen.ArEnabler.route)          { entry -> PredictiveScreen(navController, entry, pages, scaleStyle) { ArEnablerScreen(navController) } }
        composable(Screen.OsBlur.route)             { entry -> PredictiveScreen(navController, entry, pages, scaleStyle) { OsBlurScreen(navController) } }
        composable(Screen.ApkAuditor.route)         { entry -> PredictiveScreen(navController, entry, pages, scaleStyle) { ApkAuditorScreen(navController) } }
        composable(Screen.DisplayScaling.route)     { entry -> PredictiveScreen(navController, entry, pages, scaleStyle) { DisplayScalingScreen(navController) } }
        composable(Screen.LanInspector.route)       { entry -> PredictiveScreen(navController, entry, pages, scaleStyle) { LanInspectorScreen(navController) } }
        composable(Screen.PrivacyGuard.route)       { entry -> PredictiveScreen(navController, entry, pages, scaleStyle) { SecurityGate(navController) { PrivacyGuardScreen(navController) } } }
        composable(Screen.Debloater.route)          { entry -> PredictiveScreen(navController, entry, pages, scaleStyle) { DebloaterScreen(navController) } }
        composable(Screen.Freezer.route)            { entry -> PredictiveScreen(navController, entry, pages, scaleStyle) { FreezerScreen(navController) } }
        composable(Screen.ThemePatcher.route)       { entry -> PredictiveScreen(navController, entry, pages, scaleStyle) { ThemePatcherScreen(navController) } }
        composable(Screen.MixedAudio.route)         { entry -> PredictiveScreen(navController, entry, pages, scaleStyle) { MixedAudioScreen(navController) } }
        composable(Screen.SoundMaster.route)        { entry -> PredictiveScreen(navController, entry, pages, scaleStyle) { SoundMasterScreen(navController) } }
        composable(Screen.UniversalPip.route)       { entry -> PredictiveScreen(navController, entry, pages, scaleStyle) { UniversalPipScreen(navController) } }
        composable(Screen.Flows.route)              { entry -> PredictiveScreen(navController, entry, pages, scaleStyle) { FlowsScreen(navController) } }
        composable(Screen.AppProfiles.route)        { entry -> PredictiveScreen(navController, entry, pages, scaleStyle) { SpectraStudioScreen(navController) } }
        composable(Screen.NotificationHub.route)    { entry -> PredictiveScreen(navController, entry, pages, scaleStyle) { NotificationHubScreen(navController) } }
        composable(Screen.ActivityStudio.route)     { entry -> PredictiveScreen(navController, entry, pages, scaleStyle) { ActivityStudioScreen(navController) } }
        composable(Screen.GpuRenderer.route)        { entry -> PredictiveScreen(navController, entry, pages, scaleStyle) { GpuRendererScreen(navController) } }
        composable(Screen.HotspotManager.route)     { entry -> PredictiveScreen(navController, entry, pages, scaleStyle) { HotspotManagerScreen(navController) } }
        composable(Screen.ExtraDim.route)           { entry -> PredictiveScreen(navController, entry, pages, scaleStyle) { ExtraDimScreen(navController) } }
        composable(Screen.SignalLock.route)         { entry -> PredictiveScreen(navController, entry, pages, scaleStyle) { SignalLockScreen(navController) } }
        composable(Screen.PixelGridSaver.route)     { entry -> PredictiveScreen(navController, entry, pages, scaleStyle) { PixelGridSaverScreen(navController) } }
        composable(Screen.AppUpdates.route)         { entry -> PredictiveScreen(navController, entry, pages, scaleStyle) { AppUpdatesScreen(navController) } }
        composable(Screen.Reviews.route)            { entry -> PredictiveScreen(navController, entry, pages, scaleStyle) { ReviewsScreen(navController) } }
        composable(Screen.SettingsTimeMachine.route) { entry -> PredictiveScreen(navController, entry, pages, scaleStyle) { SettingsTimeMachineScreen(navController) } }
        composable(Screen.SystemTuner.route)       { entry -> PredictiveScreen(navController, entry, pages, scaleStyle) { SystemTunerScreen(navController) } }
        composable(Screen.TempPermissions.route) { entry -> PredictiveScreen(navController, entry, pages, scaleStyle) { TempPermissionsScreen(navController) } }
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
            modifier = Modifier.align(Alignment.BottomCenter),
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
