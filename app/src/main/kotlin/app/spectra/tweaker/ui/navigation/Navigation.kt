// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.navigation

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExitTransition
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.navigation.NavController
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import app.spectra.tweaker.ui.m3e.PetalMotion
import app.spectra.tweaker.ui.m3e.PredictiveSnapshotStore
import app.spectra.tweaker.ui.m3e.SpectraPredictiveBackContainer
import app.spectra.tweaker.ui.m3e.SpectraPredictiveJunction
import app.spectra.tweaker.ui.screens.*

sealed class Screen(val route: String) {
    object Home                : Screen("home")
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
    object DoubleTapBack       : Screen("double_tap_back")
    object FlipToDnd           : Screen("flip_to_dnd")
    object ChargingAnimation   : Screen("charging_animation")
    object VolumeBooster       : Screen("volume_booster")
    object MusicLeveler        : Screen("music_leveler")
    object SecurityMotion      : Screen("security_motion")
    object WalkieTalkie        : Screen("walkie_talkie")
    object Compass             : Screen("compass")
    object FakeCall            : Screen("fake_call")
    object CustomQSTiles       : Screen("custom_qs_tiles")
    object ChargeLimit         : Screen("charge_limit")
    object AppFreezer          : Screen("app_freezer")
    object EyeDropper          : Screen("eye_dropper")
    object BatteryHealth       : Screen("battery_health")
    object DeviceInfo          : Screen("device_info")
    object SecondaryDisplay    : Screen("secondary_display")
    object ImageUpscaler       : Screen("image_upscaler")
    object ScreenOffActions    : Screen("screen_off_actions")
    object Shizuku             : Screen("shizuku")
    object VisibleFeatures     : Screen("visible_features")
    object FocusSoundscapes    : Screen("focus_soundscapes")
    object FlagshipUnlocks     : Screen("flagship_unlocks")
    object ApkAuditor          : Screen("apk_auditor")
    object DisplayScaling      : Screen("display_scaling")
    object LanInspector        : Screen("lan_inspector")
    object PrivacyGuard        : Screen("privacy_guard")
    object Benchmark           : Screen("benchmark")
    object Debloater           : Screen("debloater")
    object ThemePatcher        : Screen("theme_patcher")
    object MixedAudio          : Screen("mixed_audio")
    object SoundMaster         : Screen("soundmaster")
    object Lookback            : Screen("lookback")
    object UniversalPip        : Screen("universal_pip")
    object IntentShell         : Screen("intent_shell")
    object PrivateDns          : Screen("private_dns")
    object HotspotManager      : Screen("hotspot_manager")
}

@Composable
private fun AnimatedVisibilityScope.PredictiveScreen(
    navController: NavHostController,
    isHome: Boolean = false,
    content: @Composable () -> Unit,
) {
    val previousRoute = navController.previousBackStackEntry?.destination?.route
    SpectraPredictiveBackContainer(
        enabled = !isHome && navController.previousBackStackEntry != null,
        onBack = { navController.popBackStack() },
        behindRoute = previousRoute,
        animatedVisibilityScope = this,
        content = content,
    )
}

@Composable
fun SpectraNavHost(
    navController: NavHostController = rememberNavController(),
    startDestination: String = Screen.Home.route,
) {
    val rootView = LocalView.current.rootView
    DisposableEffect(navController, rootView) {
        var lastRoute: String? = navController.currentDestination?.route
        val listener = NavController.OnDestinationChangedListener { _, dest, _ ->
            val prev = lastRoute
            if (prev != null && prev != dest.route) {
                PredictiveSnapshotStore.capture(prev, rootView)
            }
            lastRoute = dest.route
            SpectraPredictiveJunction.clearGestureDismissed()
        }
        navController.addOnDestinationChangedListener(listener)
        onDispose { navController.removeOnDestinationChangedListener(listener) }
    }

    NavHost(
        navController = navController,
        startDestination = startDestination,
        enterTransition = { PetalMotion.forwardEnter() },
        exitTransition = { PetalMotion.forwardExit() },
        popEnterTransition = { PetalMotion.backEnter() },
        popExitTransition = {
            if (SpectraPredictiveJunction.gestureDismissed) {
                ExitTransition.None
            } else {
                PetalMotion.backExit()
            }
        },
    ) {
        composable(Screen.Home.route)               { PredictiveScreen(navController, isHome = true) { HomeScreen(navController) } }
        composable(Screen.Settings.route)           { PredictiveScreen(navController) { SettingsScreen(navController) } }
        composable(Screen.ShakeTorch.route)         { PredictiveScreen(navController) { ShakeTorchScreen(navController) } }
        composable(Screen.TwistCamera.route)        { PredictiveScreen(navController) { TwistCameraScreen(navController) } }
        composable(Screen.TaskManager.route)        { PredictiveScreen(navController) { TaskManagerScreen(navController) } }
        composable(Screen.Terminal.route)           { PredictiveScreen(navController) { TerminalScreen(navController) } }
        composable(Screen.Equalizer.route)          { PredictiveScreen(navController) { EqualizerScreen(navController) } }
        composable(Screen.Screensaver.route)        { PredictiveScreen(navController) { ScreensaverScreen(navController) } }
        composable(Screen.CacheCleaner.route)       { PredictiveScreen(navController) { CacheCleanerScreen(navController) } }
        composable(Screen.MusicLight.route)         { PredictiveScreen(navController) { MusicLightScreen(navController) } }
        composable(Screen.Haptics.route)            { PredictiveScreen(navController) { HapticsScreen(navController) } }
        composable(Screen.CustomSounds.route)       { PredictiveScreen(navController) { CustomSoundsScreen(navController) } }
        composable(Screen.VolumeStyles.route)       { PredictiveScreen(navController) { VolumeStylesScreen(navController) } }
        composable(Screen.DoubleTapBack.route)      { PredictiveScreen(navController) { DoubleTapBackScreen(navController) } }
        composable(Screen.FlipToDnd.route)          { PredictiveScreen(navController) { FlipToDndScreen(navController) } }
        composable(Screen.ChargingAnimation.route)  { PredictiveScreen(navController) { ChargingAnimationScreen(navController) } }
        composable(Screen.VolumeBooster.route)      { PredictiveScreen(navController) { VolumeBoosterScreen(navController) } }
        composable(Screen.MusicLeveler.route)       { PredictiveScreen(navController) { MusicLevelerScreen(navController) } }
        composable(Screen.SecurityMotion.route)     { PredictiveScreen(navController) { SecurityMotionScreen(navController) } }
        composable(Screen.WalkieTalkie.route)       { PredictiveScreen(navController) { WalkieTalkieScreen(navController) } }
        composable(Screen.Compass.route)            { PredictiveScreen(navController) { CompassScreen(navController) } }
        composable(Screen.FakeCall.route)           { PredictiveScreen(navController) { FakeCallScreen(navController) } }
        composable(Screen.CustomQSTiles.route)      { PredictiveScreen(navController) { CustomQSTilesScreen(navController) } }
        composable(Screen.ChargeLimit.route)        { PredictiveScreen(navController) { ChargeLimitScreen(navController) } }
        composable(Screen.AppFreezer.route)         { /* Hail launches as standalone Activity */ }
        composable(Screen.EyeDropper.route)         { PredictiveScreen(navController) { EyeDropperScreen(navController) } }
        composable(Screen.BatteryHealth.route)      { PredictiveScreen(navController) { BatteryHealthScreen(navController) } }
        composable(Screen.DeviceInfo.route)         { PredictiveScreen(navController) { DeviceInfoScreen(navController) } }
        composable(Screen.SecondaryDisplay.route)   { PredictiveScreen(navController) { SecondaryDisplayScreen(navController) } }
        composable(Screen.ScreenOffActions.route)   { PredictiveScreen(navController) { ScreenOffActionsScreen(navController) } }
        composable(Screen.Shizuku.route)            { PredictiveScreen(navController) { ShizukuScreen(navController) } }
        composable(Screen.ImageUpscaler.route)      { PredictiveScreen(navController) { ImageUpscalerScreen(navController) } }
        composable(Screen.VisibleFeatures.route)    { PredictiveScreen(navController) { VisibleFeaturesScreen(navController) } }
        composable(Screen.FocusSoundscapes.route)   { PredictiveScreen(navController) { FocusSoundscapesScreen(navController) } }
        composable(Screen.FlagshipUnlocks.route)    { PredictiveScreen(navController) { FlagshipUnlocksScreen(navController) } }
        composable(Screen.ApkAuditor.route)         { PredictiveScreen(navController) { ApkAuditorScreen(navController) } }
        composable(Screen.DisplayScaling.route)     { PredictiveScreen(navController) { DisplayScalingScreen(navController) } }
        composable(Screen.LanInspector.route)       { PredictiveScreen(navController) { LanInspectorScreen(navController) } }
        composable(Screen.PrivacyGuard.route)       { PredictiveScreen(navController) { PrivacyGuardScreen(navController) } }
        composable(Screen.Benchmark.route)          { PredictiveScreen(navController) { BenchmarkScreen(navController) } }
        composable(Screen.Debloater.route)          { PredictiveScreen(navController) { DebloaterScreen(navController) } }
        composable(Screen.ThemePatcher.route)       { PredictiveScreen(navController) { ThemePatcherScreen(navController) } }
        composable(Screen.MixedAudio.route)         { PredictiveScreen(navController) { MixedAudioScreen(navController) } }
        composable(Screen.SoundMaster.route)        { PredictiveScreen(navController) { SoundMasterScreen(navController) } }
        composable(Screen.Lookback.route)           { PredictiveScreen(navController) { LookbackScreen(navController) } }
        composable(Screen.UniversalPip.route)       { PredictiveScreen(navController) { UniversalPipScreen(navController) } }
        composable(Screen.IntentShell.route)        { PredictiveScreen(navController) { IntentShellScreen(navController) } }
        composable(Screen.PrivateDns.route)         { PredictiveScreen(navController) { PrivateDnsScreen(navController) } }
        composable(Screen.HotspotManager.route)     { PredictiveScreen(navController) { HotspotManagerScreen(navController) } }
    }
}
