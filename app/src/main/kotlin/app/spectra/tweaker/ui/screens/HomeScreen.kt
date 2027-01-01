// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.screens

import app.spectra.tweaker.ui.m3e.rememberWinterSpectrum
import app.spectra.tweaker.features.systemsettings.SystemSettingsCatalog
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.DataObject
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.ViewInAr
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DeveloperBoard
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.BatteryAlert
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BatteryFull
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material.icons.rounded.BrightnessLow
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ColorLens
import androidx.compose.material.icons.rounded.Colorize
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.DoNotDisturb
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.ScreenLockPortrait
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material.icons.rounded.Screenshot
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SettingsVoice
import androidx.compose.material.icons.rounded.Slideshow
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.SystemUpdateAlt
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.Usb
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Router
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.rounded.Star
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.core.net.toUri
import app.spectra.tweaker.data.FavoriteFeaturesCodec
import app.spectra.tweaker.features.appupdater.SelfUpdater
import app.spectra.tweaker.features.appupdater.UpdateState
import app.spectra.tweaker.ui.m3e.FeaturedCardVariant
import app.spectra.tweaker.ui.m3e.HomeHeaderAction
import app.spectra.tweaker.ui.m3e.PetalMotion
import app.spectra.tweaker.ui.m3e.PetalSnackbarHost
import app.spectra.tweaker.ui.m3e.PetalSwipeActionRow
import app.spectra.tweaker.ui.m3e.SpectraFeaturedCard
import app.spectra.tweaker.ui.m3e.SpectraFeaturedCarousel
import app.spectra.tweaker.ui.m3e.SpectraHomeHeader
import kotlinx.coroutines.launch
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.navigation.NavController
import app.spectra.tweaker.data.AppPreferences
import app.spectra.tweaker.data.rememberCachedPref
import app.spectra.tweaker.ui.m3e.ExpressiveButtonPreset
import app.spectra.tweaker.ui.m3e.HeaderActionIcon
import app.spectra.tweaker.ui.m3e.PetalBadgeVariant
import app.spectra.tweaker.ui.m3e.PetalFilterChip
import app.spectra.tweaker.ui.m3e.PetalSectionLabel
import app.spectra.tweaker.ui.m3e.petalGroupPositionFor
import app.spectra.tweaker.ui.m3e.petalGroupShape
import androidx.compose.ui.draw.clip
import app.spectra.tweaker.ui.m3e.PetalGroup
import app.spectra.tweaker.ui.m3e.PetalGroupNavigationRow
import app.spectra.tweaker.ui.m3e.PetalGroupPosition
import app.spectra.tweaker.ui.m3e.PetalGroupRow
import app.spectra.tweaker.ui.m3e.PetalSpring
import app.spectra.tweaker.ui.m3e.PetalTonalButton
import app.spectra.tweaker.ui.m3e.PetalSettingsSection
import app.spectra.tweaker.ui.m3e.SpectraBentoGrid
import app.spectra.tweaker.ui.m3e.featuresIn
import app.spectra.tweaker.ui.m3e.spectraBentoCategoryById
import app.spectra.tweaker.ui.m3e.PetalText
import app.spectra.tweaker.ui.m3e.SpectraScaffold
import app.spectra.tweaker.ui.m3e.SpectraSearchField
import app.spectra.tweaker.ui.m3e.SpectraSearchState
import androidx.compose.material.icons.rounded.SmartToy
import app.spectra.tweaker.ui.m3e.spectraNavBarContentPadding
import app.spectra.tweaker.ui.navigation.Screen
import app.spectra.tweaker.utils.PermissionManager
import androidx.compose.material.icons.rounded.ClosedCaption

data class FeatureItem(
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val route: String,
    val category: String,
    val emoji: String = "",
    val iconColor: Long = 0xFF2196F3L,
    val badge: String? = null,
)

/** Features whose own screen blocks its main action until Shizuku is ready. */
internal val ShizukuOnlyRoutes by lazy {
    setOf(
        Screen.GpuRenderer.route,
        Screen.SettingsTimeMachine.route,
        Screen.TempPermissions.route,
        Screen.TaskManager.route,
        Screen.MixedAudio.route,
        Screen.UniversalPip.route,
    )
}

val SpectraAllFeatures: List<FeatureItem> = listOf(
    // Flagship Unlocks
    FeatureItem("Live FPS Monitor", "Floating real-time FPS & frame time overlay", Icons.Rounded.Speed, Screen.LiveFps.route, "Developer", iconColor = 0xFF00BCD4L),
    FeatureItem("Flagship Unlocks", "Z Tweaks blur, glow, 120Hz & OEM overrides", Icons.Rounded.AutoAwesome, Screen.FlagshipUnlocks.route, "Customization", iconColor = 0xFF7C4DFFL),
    // Gestures
    FeatureItem("Shake for Torch", "Shake phone to toggle flashlight", Icons.Rounded.FlashOn, Screen.ShakeTorch.route, "Gestures", iconColor = 0xFFFF9800L),
    FeatureItem("Twist for Camera", "Twist wrist to open camera", Icons.Rounded.CameraAlt, Screen.TwistCamera.route, "Gestures", iconColor = 0xFF009688L),
    FeatureItem("Back Tap", "Double & triple-tap back for actions", Icons.Rounded.TouchApp, Screen.DoubleTapBack.route, "Gestures", iconColor = 0xFF673AB7L),
    FeatureItem("Flip to DND", "Flip face-down to enable Do Not Disturb", Icons.Rounded.DoNotDisturb, Screen.FlipToDnd.route, "Gestures", iconColor = 0xFF3F51B5L),
    FeatureItem("Charging Animation", "Expressive M3E animation when charger connects", Icons.Rounded.BatteryFull, Screen.ChargingAnimation.route, "Gestures", iconColor = 0xFFFFB300L),
    // Power & Buttons
    // Audio & Haptics
    FeatureItem("Audio Hub", "Equalizer, volume boost, leveler & per-app sound", Icons.Rounded.Equalizer, Screen.AudioHub.route, "Audio & Haptics", iconColor = 0xFF7C4DFFL),
    FeatureItem("Volume Styles", "Custom volume panel styles", Icons.Rounded.Tune, Screen.VolumeStyles.route, "Audio & Haptics", iconColor = 0xFF00BCD4L),
    FeatureItem("Control Center", "M3E replacement for the quick settings shade", Icons.Rounded.GridView, Screen.ControlCenter.route, "Customization", iconColor = 0xFF7C4DFFL),
    FeatureItem("Custom Power Menu", "Pixel-style blurred power dialog, triggers & shortcuts", Icons.Rounded.PowerSettingsNew, Screen.PowerMenu.route, "Customization", iconColor = 0xFFE53935L),
    FeatureItem("Lock Screen Widgets", "Glanceable Pixel lockscreen carousel, quick toggles & Hub", Icons.Rounded.ScreenLockPortrait, Screen.LockscreenWidgets.route, "Customization", iconColor = 0xFF00B8D4L),
    FeatureItem("Live Caption", "Offline, private captions for phone audio", Icons.Rounded.ClosedCaption, Screen.LiveCaption.route, "Audio & Haptics", iconColor = 0xFF3F51B5L),
    FeatureItem("Custom Haptics", "Customize tap & scroll vibration", Icons.Rounded.Vibration, Screen.Haptics.route, "Audio & Haptics", iconColor = 0xFF9C27B0L),
    FeatureItem("Custom Sounds", "Lock, unlock, tap & charging sounds", Icons.AutoMirrored.Rounded.VolumeUp, Screen.CustomSounds.route, "Audio & Haptics", iconColor = 0xFFFFC107L),
    FeatureItem("Focus Soundscapes", "Offline noise & binaural beats", Icons.Rounded.GraphicEq, Screen.FocusSoundscapes.route, "Audio & Haptics", iconColor = 0xFF00897BL),
    FeatureItem("Mixed Audio", "Simultaneous media & per-app mute", Icons.Rounded.LibraryMusic, Screen.MixedAudio.route, "Audio & Haptics", iconColor = 0xFF00BCD4L),
    // Customization
    FeatureItem("Custom QS Tiles", "Add Spectra Quick Settings tiles", Icons.Rounded.GridView, Screen.CustomQSTiles.route, "Customization", iconColor = 0xFF00897BL),
    FeatureItem("ARCore Checker", "Check ARCore hardware support & manage the package", Icons.Rounded.ViewInAr, Screen.ArEnabler.route, "Customization", iconColor = 0xFF00BCD4L),
    FeatureItem("OS Level Blur", "Turn built-in blur on or off, where supported", Icons.Rounded.BlurOn, Screen.OsBlur.route, "Customization", iconColor = 0xFF7E57C2L),
    FeatureItem("Sensor Lab", "Compass, magnetometer, level & lux meter", Icons.Rounded.Explore, Screen.Compass.route, "Sensors", iconColor = 0xFFF44336L),
    // Visuals
    FeatureItem("Screensaver", "Beautiful screensaver themes", Icons.Rounded.Slideshow, Screen.Screensaver.route, "Visuals", iconColor = 0xFF1565C0L),
    FeatureItem("Image Resizer", "Resize, strip EXIF & compress to WebP", Icons.Rounded.AutoFixHigh, Screen.ImageUpscaler.route, "Visuals", iconColor = 0xFF7C4DFFL),
    FeatureItem("Universal PiP", "Force Picture-in-Picture for any app", Icons.Rounded.PictureInPictureAlt, Screen.UniversalPip.route, "Visuals", iconColor = 0xFF009688L),
    FeatureItem("Extra Dim", "Dim screen beyond minimum brightness", Icons.Rounded.BrightnessLow, Screen.ExtraDim.route, "Visuals", iconColor = 0xFF5C6BC0L),
    // Productivity
    FeatureItem("Activity Studio", "Launch any activity, pin shortcuts & run with extras", Icons.Rounded.RocketLaunch, Screen.ActivityStudio.route, "Developer & Power", iconColor = 0xFF5E35B1L),
    FeatureItem("Notification Hub", "History log, auto-dismiss & snooze rules", Icons.Rounded.Notifications, Screen.NotificationHub.route, "Productivity", iconColor = 0xFFFF6D00L),
    FeatureItem("Spectra Studio", "Customization for your phone's OS", Icons.Rounded.Tune, Screen.AppProfiles.route, "Productivity", iconColor = 0xFF00B8D4L),
    FeatureItem("Spectra Flows", "Automate any trigger → action rule", Icons.Rounded.AutoAwesome, Screen.Flows.route, "Productivity", iconColor = 0xFF6200EAL),
    FeatureItem("Charge Alarm", "Alert at your set level (does not stop charging)", Icons.Rounded.BatteryAlert, Screen.ChargeLimit.route, "Productivity", iconColor = 0xFFFF9800L),
    // Device & System
    FeatureItem("Task Manager", "View & kill running processes", Icons.Rounded.Memory, Screen.TaskManager.route, "Developer & Power", iconColor = 0xFF2196F3L),
    FeatureItem("Terminal", "Run local or Shizuku shell commands", Icons.Rounded.Terminal, Screen.Terminal.route, "Developer & Power", iconColor = 0xFF1B5E20L),
    FeatureItem("App Manager", "Freeze, disable or remove apps", Icons.Rounded.DeleteSweep, Screen.AppManager.route, "Developer & Power", iconColor = 0xFFF44336L),
    FeatureItem("Cache Cleaner", "App cache, junk files & scheduled cleaning", Icons.Rounded.CleaningServices, Screen.CacheCleaner.route, "System controls", iconColor = 0xFFFF9800L),
    FeatureItem("Display Scaling (DPI)", "Safe DPI presets with 15s auto-revert", Icons.Rounded.AspectRatio, Screen.DisplayScaling.route, "System controls", iconColor = 0xFF7C4DFFL),
    FeatureItem("GPU Renderer", "Switch the system graphics API between Vulkan and OpenGL", Icons.Rounded.DeveloperBoard, Screen.GpuRenderer.route, "System controls", iconColor = 0xFF6A1B9AL),
    FeatureItem("Hotspot Manager", "Advanced Wi-Fi tethering — SSID, security, MAC randomization, client list", Icons.Rounded.Router, Screen.HotspotManager.route, "Network", iconColor = 0xFF00897BL),
    FeatureItem("Signal Lock", "Lock Wi-Fi band and mobile network mode", Icons.Rounded.SignalCellularAlt, Screen.SignalLock.route, "Network", iconColor = 0xFF00BCD4L),
    FeatureItem("OLED Pixel Saver", "Hardware-level subpixel black grid saving 11% to 50% battery", Icons.Rounded.GridView, Screen.PixelGridSaver.route, "System controls", iconColor = 0xFF2E7D32L),
    FeatureItem("Shizuku Bridge", "Manage privileged shell access", Icons.Rounded.Terminal, Screen.Shizuku.route, "Developer & Power", iconColor = 0xFF00897BL),
    FeatureItem("Accessibility Manager", "Toggle & keep-alive accessibility services", Icons.Rounded.AccessibilityNew, Screen.AccessibilityManager.route, "System controls", iconColor = 0xFF3949ABL),
    // Security
    FeatureItem("Security Motion Alert", "Alert when device is moved", Icons.Rounded.Security, Screen.SecurityMotion.route, "Security", iconColor = 0xFFF44336L),
    FeatureItem("Intruder Selfie", "Photo of whoever tries to unlock your phone", Icons.Rounded.Security, Screen.IntruderSelfie.route, "Security", iconColor = 0xFFC62828L),
    FeatureItem("Fake Shutdown", "Simulate power-off while keeping anti-theft active", Icons.Rounded.PowerSettingsNew, Screen.FakeShutdown.route, "Security", iconColor = 0xFF37474FL),
    FeatureItem("APK & Permission Auditor", "Audit sensitive permissions & export APKs", Icons.Rounded.Security, Screen.ApkAuditor.route, "Security", iconColor = 0xFF00897BL),
    FeatureItem("Temporary Permissions", "Grant a permission for minutes, auto-revoked after", Icons.Rounded.Security, Screen.TempPermissions.route, "Security", iconColor = 0xFF00838FL),
    FeatureItem("Privacy & Standby Guard", "Clipboard wipe, cam/mic log & standby buckets", Icons.Rounded.Security, Screen.PrivacyGuard.route, "Security", iconColor = 0xFF673AB7L),
    // Communication
    FeatureItem("Fake Call", "Simulate an incoming call", Icons.Rounded.Call, Screen.FakeCall.route, "Communication", iconColor = 0xFF4CAF50L),
    // Sensors & Info
    FeatureItem("Battery Health", "Battery stats & OEM data", Icons.Rounded.BatteryFull, Screen.BatteryHealth.route, "Sensors", iconColor = 0xFF2E7D32L),
    // Music & Light
    FeatureItem("Music Reactive Light", "Flash & vibrate to music beats", Icons.Rounded.MusicNote, Screen.MusicLight.route, "Music & Light", iconColor = 0xFFFF5722L),
    FeatureItem("System Tuner", "Hidden status bar, QS, display & radio settings with undo", Icons.Rounded.Tune, Screen.SystemTuner.route, "System controls", iconColor = 0xFF00897BL, badge = "New"),
    FeatureItem("Settings Time Machine", "Snapshot, diff & revert every system setting", Icons.Rounded.History, Screen.SettingsTimeMachine.route, "System controls", iconColor = 0xFF5E35B1L),
)

/** Section order on the home screen. Categories not listed here are appended after these. */
val SpectraCategoryOrder: List<String> = listOf(
    "Gestures", "Audio & Haptics", "Customization", "Visuals", "Productivity",
    "System controls", "Network", "Developer & Power", "Security",
    "Communication", "Sensors", "Music & Light",
)

private fun List<String>.inSpectraOrder(): List<String> =
    sortedBy { SpectraCategoryOrder.indexOf(it).let { i -> if (i < 0) Int.MAX_VALUE else i } }

@Composable
fun HomeScreen(navController: NavController) {
    val homeWatermarkGlyphs by rememberCachedPref(AppPreferences.HOME_WATERMARK_GLYPHS_ENABLED, false)
    val bentoHome by rememberCachedPref(AppPreferences.HOME_BENTO_BETA, false)
    val context = LocalContext.current
    val hiddenRoutesStr by rememberCachedPref(AppPreferences.HIDDEN_FEATURE_ROUTES, "")
    val hiddenRoutes = remember(hiddenRoutesStr) {
        if (hiddenRoutesStr.isBlank()) emptySet()
        else hiddenRoutesStr.split(",").filter { it.isNotBlank() }.toSet()
    }
    val favRoutesStr by rememberCachedPref(AppPreferences.FAVORITE_FEATURE_ROUTES, "")
    val favRoutes = remember(favRoutesStr) { FavoriteFeaturesCodec.decode(favRoutesStr) }
    val favSet = remember(favRoutes) { favRoutes.toSet() }
    val snackbarHostState = remember { SnackbarHostState() }

    val scope = rememberCoroutineScope()
    val winter = rememberWinterSpectrum()
    val collapsedStr by rememberCachedPref(AppPreferences.HOME_COLLAPSED_SECTIONS, "")
    val collapsedSections = remember(collapsedStr) { collapsedStr.split("|").filter { it.isNotBlank() }.toSet() }
    val updateState by SelfUpdater.state.collectAsState()
    val availableUpdate = (updateState as? UpdateState.Available)?.info

    // Search lives in the floating nav bar now; its state is shared through SpectraSearchState.
    val searchQuery = SpectraSearchState.query
    val searchActive = SpectraSearchState.active
    androidx.activity.compose.BackHandler(enabled = searchActive) { SpectraSearchState.close() }
    var selectedCategory by rememberSaveable { mutableStateOf("All") }

    var a11yOk by remember { mutableStateOf(PermissionManager.isAccessibilityEnabled(context)) }
    var overlayOk by remember { mutableStateOf(PermissionManager.hasOverlayPermission(context)) }
    var shizukuOk by remember { mutableStateOf(PermissionManager.isShizukuGranted()) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val obs = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                a11yOk = PermissionManager.isAccessibilityEnabled(context)
                overlayOk = PermissionManager.hasOverlayPermission(context)
                shizukuOk = PermissionManager.isShizukuGranted()
            }
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }

    val visibleFeatures = remember(hiddenRoutes) {
        SpectraAllFeatures.filter { it.route !in hiddenRoutes }
    }
    val favoriteFeatures = remember(favRoutes, visibleFeatures) {
        favRoutes.mapNotNull { r -> visibleFeatures.firstOrNull { it.route == r } }
    }
    val categories = remember(visibleFeatures, favoriteFeatures) {
        buildList {
            add("All")
            if (favoriteFeatures.isNotEmpty()) add("Favorites")
            addAll(visibleFeatures.map { it.category }.distinct().inSpectraOrder())
        }
    }
    val filteredFeatures = remember(visibleFeatures, selectedCategory, searchQuery, favSet) {
        visibleFeatures.filter { item ->
            val matchesCat = when (selectedCategory) {
                "All" -> true
                "Favorites" -> item.route in favSet
                else -> item.category == selectedCategory
            }
            val matchesQuery = searchQuery.isBlank() ||
                item.title.contains(searchQuery, ignoreCase = true) ||
                item.subtitle.contains(searchQuery, ignoreCase = true) ||
                item.category.contains(searchQuery, ignoreCase = true)
            matchesCat && matchesQuery
        }
    }
    val filtering = searchQuery.isNotBlank() || selectedCategory != "All"
    // Beta tile grid replaces the chips, favorites and grouped lists until the user searches.
    val useBento = bentoHome && searchQuery.isBlank()
    val groupedFeatures = remember(filteredFeatures) {
        val grouped = filteredFeatures.groupBy { it.category }
        grouped.keys.toList().inSpectraOrder().associateWith { grouped.getValue(it) }
    }

    val homeHeaderActions = buildList {
        add(
            HomeHeaderAction(
                icon = if (bentoHome) Icons.Rounded.ViewAgenda else Icons.Rounded.GridView,
                contentDescription = if (bentoHome) "Switch to list view" else "Switch to grid view",
                onClick = {
                    selectedCategory = "All"
                    scope.launch { AppPreferences.set(AppPreferences.HOME_BENTO_BETA, !bentoHome) }
                },
            )
        )
        add(
            HomeHeaderAction(
                icon = Icons.Rounded.Visibility,
                contentDescription = "Visible Features",
                onClick = { navController.navigate(Screen.VisibleFeatures.route) },
            )
        )
    }

    // Starts as "seen" so nothing flashes while the stored value loads.
    val tourSeen by remember { AppPreferences.get(AppPreferences.FIRST_RUN_TOUR_SEEN, false) }.collectAsState(initial = true)
    if (!tourSeen) {
        FirstRunTour(onDone = { scope.launch { AppPreferences.set(AppPreferences.FIRST_RUN_TOUR_SEEN, true) } })
    }

    val guideSeen by remember { AppPreferences.get(AppPreferences.GUIDE_SEEN, false) }.collectAsState(initial = true)
    if (!guideSeen) {
        val done: () -> Unit = { scope.launch { AppPreferences.set(AppPreferences.GUIDE_SEEN, true) } }
        app.spectra.tweaker.ui.m3e.PetalBottomSheet(onDismissRequest = done, title = "Welcome to Spectra") {
            PetalGroupRow(Icons.Rounded.Star, "Home", PetalGroupPosition.TOP, onClick = {}, subtitle = "Swipe a tool right to favorite it")
            PetalGroupRow(Icons.Rounded.Visibility, "Search", PetalGroupPosition.MIDDLE, onClick = {}, subtitle = "Use the search button in the bottom bar")
            PetalGroupRow(Icons.Rounded.GridView, "Quick panel", PetalGroupPosition.BOTTOM, onClick = {}, subtitle = "Pull the Home header down")
            PetalTonalButton(onClick = done, modifier = Modifier.fillMaxWidth().padding(top = 12.dp)) { Text("Got it") }
        }
    }
    var quickPanel by remember { mutableStateOf(false) }
    val haptics = androidx.compose.ui.platform.LocalHapticFeedback.current
    if (quickPanel) {
        HomeQuickPanel(
            features = favoriteFeatures.ifEmpty {
                visibleFeatures.filter { it.route in setOf(Screen.ShakeTorch.route, Screen.Haptics.route, Screen.Flows.route) }
            }.take(5),
            shizukuReady = shizukuOk,
            accessibilityOn = a11yOk,
            onOpen = { quickPanel = false; navController.navigate(it) },
            onSearch = { quickPanel = false; SpectraSearchState.open() },
            onDismiss = { quickPanel = false },
        )
    }

    SpectraScaffold(
        title = "Spectra",
        pageKey = "spectra_home",
        customHeader = { alpha ->
            SpectraHomeHeader(
                title = "Spectra",
                actions = homeHeaderActions,
                containerAlpha = alpha,
                onPull = {
                    haptics.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                    quickPanel = true
                },
                bottomContent = if (searchActive) {
                    {
                        SpectraSearchField(
                            query = searchQuery,
                            onQueryChange = { SpectraSearchState.query = it },
                            placeholder = "Search gestures, audio, system…",
                            autoFocus = true,
                        )
                    }
                } else null,
            )
        },
        snackbarHost = { PetalSnackbarHost(snackbarHostState, contentBehindNavBar = true) },
        contentBehindNavBar = true,
    ) { padding ->
        val readyCount = listOf(a11yOk, overlayOk, shizukuOk).count { it }

        if (searchActive) {
            SpectraSearchResults(
                features = visibleFeatures,
                onOpen = { navController.navigate(it) },
                modifier = Modifier.fillMaxSize().padding(padding),
            )
            return@SpectraScaffold
        }

        if (searchActive) {
            SpectraSearchResults(
                query = searchQuery,
                features = visibleFeatures,
                modifier = Modifier.fillMaxSize().padding(padding),
                onQuery = { SpectraSearchState.query = it },
                onOpen = { navController.navigate(it) },
            )
            return@SpectraScaffold
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).graphicsLayer {
                val shown = app.spectra.tweaker.ui.launch.LaunchTarget.content
                alpha = shown
                translationY = (1f - shown) * 72.dp.toPx()
            },
            contentPadding = spectraNavBarContentPadding(),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            if (!filtering) {
                item(key = "featured_carousel") {
                    val featured = remember(visibleFeatures, availableUpdate) {
                        buildList {
                            if (availableUpdate != null) {
                                add(
                                    SpectraFeaturedCard(
                                        key = "update",
                                        title = "Update available",
                                        subtitle = "Version ${availableUpdate.version} is ready",
                                        icon = Icons.Rounded.SystemUpdateAlt,
                                        variant = FeaturedCardVariant.TERTIARY,
                                        onClick = { navController.navigate(Screen.AppUpdates.route) },
                                    ),
                                )
                            }
                            listOf(
                                Screen.FlagshipUnlocks.route to FeaturedCardVariant.PRIMARY,
                                Screen.SettingsTimeMachine.route to FeaturedCardVariant.SECONDARY,
                                Screen.Debloater.route to FeaturedCardVariant.PRIMARY,
                            ).forEach { (route, variant) ->
                                visibleFeatures.firstOrNull { it.route == route }?.let { f ->
                                    add(
                                        SpectraFeaturedCard(
                                            key = route,
                                            title = f.title,
                                            subtitle = f.subtitle,
                                            icon = f.icon,
                                            variant = variant,
                                            onClick = { navController.navigate(route) },
                                        ),
                                    )
                                }
                            }
                            add(
                                SpectraFeaturedCard(
                                    key = "github",
                                    title = "Star on GitHub",
                                    subtitle = "Follow Spectra's development",
                                    icon = Icons.Rounded.Star,
                                    variant = FeaturedCardVariant.SECONDARY,
                                    onClick = {
                                        runCatching {
                                            context.startActivity(
                                                Intent(Intent.ACTION_VIEW, "https://github.com/shreyagarwal72/Spectra".toUri()),
                                            )
                                        }
                                    },
                                ),
                            )
                        }
                    }
                    SpectraFeaturedCarousel(items = featured, modifier = Modifier.padding(bottom = 12.dp))
                }
            }

            item(key = "permissions_status") {
                var expanded by rememberSaveable { mutableStateOf(false) }
                val allOk = readyCount == 3
                Surface(
                    shape = CircleShape,
                    color = if (allOk) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.errorContainer,
                    contentColor = if (allOk) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable {
                            if (allOk) navController.navigate(Screen.Settings.route) else expanded = !expanded
                        },
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = if (allOk) Icons.Rounded.VerifiedUser else Icons.Rounded.Warning,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = if (allOk) "All permissions on" else "$readyCount of 3 permissions",
                            style = PetalText.chip,
                        )
                    }
                }
                AnimatedVisibility(
                    visible = expanded && !allOk,
                    enter = PetalMotion.expandEnter(),
                    exit = PetalMotion.collapseExit(),
                ) {
                    val pending = listOf(
                        Triple("Accessibility", a11yOk, "Optional: haptics, key controls and lock-screen overlays"),
                        Triple("Display over apps", overlayOk, "Needed for overlays and floating tools"),
                        Triple("Shizuku bridge", shizukuOk, "Needed for privileged shell tweaks"),
                    )
                    val fixActions = listOf<() -> Unit>(
                        { PermissionManager.openAccessibilitySettings(context) },
                        { PermissionManager.openOverlaySettings(context) },
                        { navController.navigate(Screen.Shizuku.route) },
                    )
                    Column(Modifier.padding(top = 8.dp)) {
                        PetalGroup(rowCount = pending.size) { index, pos ->
                            val (name, granted, hint) = pending[index]
                            PetalGroupRow(
                                icon = if (granted) Icons.Rounded.Check else Icons.Rounded.Warning,
                                title = name,
                                subtitle = if (granted) "Granted" else hint,
                                position = pos,
                                iconContainer = if (granted) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.errorContainer,
                                iconTint = if (granted) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onErrorContainer,
                                onClick = { if (!granted) fixActions[index]() },
                                trailing = {
                                    if (!granted) {
                                        PetalTonalButton(
                                            onClick = { fixActions[index]() },
                                            contentPadding = PaddingValues(horizontal = 16.dp),
                                        ) { Text("Fix", style = PetalText.button) }
                                    }
                                },
                            )
                        }
                    }
                }
                Spacer(Modifier.height(11.dp))
            }

            // The grid has no Favorites section, so favorites sit above it as shortcuts.
            if (useBento && favoriteFeatures.isNotEmpty()) item(key = "bento_favorites") {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    items(favoriteFeatures, key = { it.route }) { feature ->
                        PetalFilterChip(
                            selected = false,
                            onClick = { navController.navigate(feature.route) },
                            label = { Text(feature.title, style = PetalText.chip) },
                            leadingIcon = {
                                Icon(feature.icon, contentDescription = null, modifier = Modifier.size(FilterChipDefaults.IconSize))
                            },
                        )
                    }
                }
            }

            if (!useBento) item(key = "category_chips") {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                ) {
                    items(categories, key = { it }) { cat ->
                        PetalFilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = cat },
                            label = { Text(cat, style = PetalText.chip) },
                            leadingIcon = if (selectedCategory == cat) {
                                { Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(FilterChipDefaults.IconSize)) }
                            } else null,
                        )
                    }
                }
            }

            // Global search: hidden Android settings from System Tuner match too.
            val settingHits = if (searchQuery.isBlank()) emptyList()
            else SystemSettingsCatalog.search(searchQuery)
                .filter { it.unsupportedReason() == null }.take(6)
            if (settingHits.isNotEmpty()) item(key = "settings_search_hits") {
                PetalSettingsSection(title = "System settings") {
                    settingHits.forEachIndexed { i, spec ->
                        PetalGroupNavigationRow(
                            title = spec.title,
                            subtitle = spec.group.title + " · " + spec.keyId,
                            position = app.spectra.tweaker.ui.m3e.petalGroupPositionFor(i, settingHits.size),
                            icon = Icons.Rounded.Tune,
                            onClick = {
                                SystemTunerSearch.pendingQuery = spec.title
                                navController.navigate(Screen.SystemTuner.route)
                            },
                        )
                    }
                }
            }

            if (filteredFeatures.isEmpty() && settingHits.isEmpty()) {
                item(key = "empty_search") {
                    Box(
                        Modifier.fillMaxWidth().padding(vertical = 48.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("No matching features", style = PetalText.cardTitle)
                            Spacer(Modifier.height(4.dp))
                            Text("Try another search term or category.", style = PetalText.rowSubtitle)
                            if (searchQuery.isNotBlank()) {
                                Spacer(Modifier.height(12.dp))
                                PetalFilterChip(
                                    selected = false,
                                    onClick = { app.spectra.tweaker.features.ai.SpectraAiState.open(prefill = searchQuery) },
                                    label = { Text("Ask AI") },
                                    leadingIcon = {
                                        Icon(Icons.Rounded.SmartToy, contentDescription = null, modifier = Modifier.size(FilterChipDefaults.IconSize))
                                    },
                                )
                            }
                        }
                    }
                }
            }

            val hubAccents = listOf(
                PetalBadgeVariant.PRIMARY,
                PetalBadgeVariant.SECONDARY,
                PetalBadgeVariant.TERTIARY,
                PetalBadgeVariant.SURFACE_TONAL,
            )

            val onToggleFav: (FeatureItem) -> Unit = { feature ->
                scope.launch { AppPreferences.toggleFavoriteRoute(feature.route) }
            }
            val onHideFeature: (FeatureItem) -> Unit = { feature ->
                scope.launch {
                    AppPreferences.setFeatureHidden(feature.route, true)
                    snackbarHostState.currentSnackbarData?.dismiss()
                    val res = snackbarHostState.showSnackbar(
                        message = "Hid ${feature.title}",
                        actionLabel = "Undo",
                        duration = SnackbarDuration.Short,
                    )
                    if (res == SnackbarResult.ActionPerformed) {
                        AppPreferences.setFeatureHidden(feature.route, false)
                    }
                }
            }

            if (useBento) {
                // Same divider headers as the classic list, one bento grid per group.
                val bentoGroups = listOf(
                    "Everyday" to listOf("gestures", "audio", "customization", "visuals", "productivity", "communication", "music"),
                    "System & security" to listOf("system", "network", "security"),
                    "Power & info" to listOf("devtools", "appcontrol", "sensors"),
                )
                bentoGroups.forEach { (title, ids) ->
                    val tiles = ids.mapNotNull { id ->
                        spectraBentoCategoryById(id)?.let { c ->
                            val n = c.featuresIn(visibleFeatures).size
                            if (n > 0) c to n else null
                        }
                    }
                    if (tiles.isNotEmpty()) {
                        item(key = "bento_$title") {
                            PetalSettingsSection(title = title, modifier = Modifier.padding(top = 12.dp)) {
                                SpectraBentoGrid(
                                    tiles = tiles,
                                    onOpen = { navController.navigate(Screen.Category.routeFor(it.id)) },
                                )
                            }
                        }
                    }
                }
            }

            if (!useBento && !filtering && favoriteFeatures.isNotEmpty()) {
                item(key = "section_Favorites") {
                    PetalSettingsSection(
                        title = "Favorites",
                        modifier = Modifier
                            .animateItem(
                                fadeInSpec = PetalSpring.defaultEffects(),
                                placementSpec = PetalSpring.defaultSpatial(),
                                fadeOutSpec = PetalSpring.fastEffects(),
                            )
                            .padding(top = 12.dp),
                        collapsible = true,
                        expanded = "Favorites" !in collapsedSections,
                        onToggleExpand = {
                            val next = if ("Favorites" in collapsedSections) collapsedSections - "Favorites" else collapsedSections + "Favorites"
                            scope.launch { AppPreferences.set(AppPreferences.HOME_COLLAPSED_SECTIONS, next.joinToString("|")) }
                        },
                    ) {
                        favoriteFeatures.forEachIndexed { idx, feature ->
                            val pos = petalGroupPositionFor(idx, favoriteFeatures.size)
                            val variant = hubAccents[idx % hubAccents.size]
                            androidx.compose.runtime.key("fav_${feature.route}") {
                                HomeFeatureRow(
                                    feature = feature,
                                    position = pos,
                                    variant = variant,
                                    isFavorite = true,
                                    homeWatermarkGlyphs = homeWatermarkGlyphs,
                                    onClick = { navController.navigate(feature.route) },
                                    onToggleFavorite = { onToggleFav(feature) },
                                    onHide = { onHideFeature(feature) },
                                )
                            }
                        }
                    }
                }
            }

            if (!useBento) groupedFeatures.forEach { (category, features) ->
                item(key = "section_$category") {
                    PetalSettingsSection(
                        title = category,
                        modifier = Modifier
                            .animateItem(
                                fadeInSpec = PetalSpring.defaultEffects(),
                                placementSpec = PetalSpring.defaultSpatial(),
                                fadeOutSpec = PetalSpring.fastEffects(),
                            )
                            .padding(top = 12.dp),
                        collapsible = !filtering,
                        expanded = filtering || category !in collapsedSections,
                        onToggleExpand = {
                            val next = if (category in collapsedSections) collapsedSections - category else collapsedSections + category
                            scope.launch { AppPreferences.set(AppPreferences.HOME_COLLAPSED_SECTIONS, next.joinToString("|")) }
                        },
                    ) {
                        features.forEachIndexed { idx, feature ->
                            val pos = petalGroupPositionFor(idx, features.size)
                            val variant = hubAccents[idx % hubAccents.size]
                            androidx.compose.runtime.key("${category}_${feature.route}") {
                                HomeFeatureRow(
                                    feature = feature,
                                    position = pos,
                                    variant = variant,
                                    isFavorite = feature.route in favSet,
                                    homeWatermarkGlyphs = homeWatermarkGlyphs,
                                    onClick = { navController.navigate(feature.route) },
                                    onToggleFavorite = { onToggleFav(feature) },
                                    onHide = { onHideFeature(feature) },
                                )
                            }
                        }
                    }
                }
            }

        }
    }
}

@Composable
private fun HomeFeatureRow(
    feature: FeatureItem,
    position: PetalGroupPosition,
    variant: PetalBadgeVariant,
    isFavorite: Boolean,
    homeWatermarkGlyphs: Boolean,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    onHide: () -> Unit,
) {
    val (container, tint) = variant.colors()
    PetalSwipeActionRow(
        position = position,
        isFavorite = isFavorite,
        onToggleFavorite = onToggleFavorite,
        onHide = onHide,
    ) {
        Box(Modifier.fillMaxWidth()) {
            PetalGroupRow(
                icon = feature.icon,
                title = feature.title,
                subtitle = feature.subtitle,
                position = position,
                iconContainer = container,
                iconTint = tint,
                onClick = onClick,
                trailing = if (isFavorite) {
                    {
                        Icon(
                            imageVector = Icons.Rounded.Star,
                            contentDescription = "Favorite",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                } else null,
            )
            // Say what a feature needs before the user opens it.
            val badge = if (feature.route in ShizukuOnlyRoutes && !app.spectra.tweaker.shizuku.ShizukuManager.isReady()) {
                "Needs Shizuku"
            } else {
                feature.badge
            }
            if (badge != null) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 10.dp, end = 12.dp),
                ) {
                    Text(
                        text = badge,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                    )
                }
            }
            if (homeWatermarkGlyphs) {
                Box(Modifier.matchParentSize().clip(petalGroupShape(position))) {
                    Icon(
                        imageVector = feature.icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .requiredSize(84.dp)
                            .offset(x = 10.dp, y = 12.dp),
                    )
                }
            }
        }
    }
}
