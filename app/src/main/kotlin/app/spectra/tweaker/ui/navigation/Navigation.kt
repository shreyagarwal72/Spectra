// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.navigation

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.navigation.NavController
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import app.spectra.tweaker.ui.m3e.PetalMotion
import app.spectra.tweaker.ui.m3e.SpectraPredictiveBackContainer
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
}

@Composable
private fun AnimatedVisibilityScope.PredictiveScreen(
    route: String,
    currentRoute: String?,
    lastTransitionWasPop: Boolean,
    content: @Composable () -> Unit,
) {
    SpectraPredictiveBackContainer(
        route = route,
        currentRoute = currentRoute,
        lastTransitionWasPop = lastTransitionWasPop,
        animatedVisibilityScope = this,
        content = content,
    )
}

@Composable
fun SpectraNavHost(
    navController: NavHostController = rememberNavController(),
    startDestination: String = Screen.Home.route,
) {
    var currentRoute by remember { mutableStateOf<String?>(startDestination) }
    var lastTransitionWasPop by remember { mutableStateOf(false) }

    DisposableEffect(navController) {
        var lastDepth = navController.currentBackStack.value.size
        val listener = NavController.OnDestinationChangedListener { controller, dest, _ ->
            val newDepth = controller.currentBackStack.value.size
            lastTransitionWasPop = newDepth < lastDepth
            lastDepth = newDepth
            currentRoute = dest.route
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
        popExitTransition = { PetalMotion.backExit() },
    ) {
        composable(Screen.Home.route)               { PredictiveScreen(Screen.Home.route, currentRoute, lastTransitionWasPop) { HomeScreen(navController) } }
        composable(Screen.Settings.route)           { PredictiveScreen(Screen.Settings.route, currentRoute, lastTransitionWasPop) { SettingsScreen(navController) } }
        composable(Screen.ShakeTorch.route)         { PredictiveScreen(Screen.ShakeTorch.route, currentRoute, lastTransitionWasPop) { ShakeTorchScreen(navController) } }
        composable(Screen.TwistCamera.route)        { PredictiveScreen(Screen.TwistCamera.route, currentRoute, lastTransitionWasPop) { TwistCameraScreen(navController) } }
        composable(Screen.TaskManager.route)        { PredictiveScreen(Screen.TaskManager.route, currentRoute, lastTransitionWasPop) { TaskManagerScreen(navController) } }
        composable(Screen.Terminal.route)           { PredictiveScreen(Screen.Terminal.route, currentRoute, lastTransitionWasPop) { TerminalScreen(navController) } }
        composable(Screen.Equalizer.route)          { PredictiveScreen(Screen.Equalizer.route, currentRoute, lastTransitionWasPop) { EqualizerScreen(navController) } }
        composable(Screen.Screensaver.route)        { PredictiveScreen(Screen.Screensaver.route, currentRoute, lastTransitionWasPop) { ScreensaverScreen(navController) } }
        composable(Screen.CacheCleaner.route)       { PredictiveScreen(Screen.CacheCleaner.route, currentRoute, lastTransitionWasPop) { CacheCleanerScreen(navController) } }
        composable(Screen.MusicLight.route)         { PredictiveScreen(Screen.MusicLight.route, currentRoute, lastTransitionWasPop) { MusicLightScreen(navController) } }
        composable(Screen.Haptics.route)            { PredictiveScreen(Screen.Haptics.route, currentRoute, lastTransitionWasPop) { HapticsScreen(navController) } }
        composable(Screen.CustomSounds.route)       { PredictiveScreen(Screen.CustomSounds.route, currentRoute, lastTransitionWasPop) { CustomSoundsScreen(navController) } }
        composable(Screen.VolumeStyles.route)       { PredictiveScreen(Screen.VolumeStyles.route, currentRoute, lastTransitionWasPop) { VolumeStylesScreen(navController) } }
        composable(Screen.DoubleTapBack.route)      { PredictiveScreen(Screen.DoubleTapBack.route, currentRoute, lastTransitionWasPop) { DoubleTapBackScreen(navController) } }
        composable(Screen.FlipToDnd.route)          { PredictiveScreen(Screen.FlipToDnd.route, currentRoute, lastTransitionWasPop) { FlipToDndScreen(navController) } }
        composable(Screen.ChargingAnimation.route)  { PredictiveScreen(Screen.ChargingAnimation.route, currentRoute, lastTransitionWasPop) { ChargingAnimationScreen(navController) } }
        composable(Screen.VolumeBooster.route)      { PredictiveScreen(Screen.VolumeBooster.route, currentRoute, lastTransitionWasPop) { VolumeBoosterScreen(navController) } }
        composable(Screen.MusicLeveler.route)       { PredictiveScreen(Screen.MusicLeveler.route, currentRoute, lastTransitionWasPop) { MusicLevelerScreen(navController) } }
        composable(Screen.SecurityMotion.route)     { PredictiveScreen(Screen.SecurityMotion.route, currentRoute, lastTransitionWasPop) { SecurityMotionScreen(navController) } }
        composable(Screen.WalkieTalkie.route)       { PredictiveScreen(Screen.WalkieTalkie.route, currentRoute, lastTransitionWasPop) { WalkieTalkieScreen(navController) } }
        composable(Screen.Compass.route)            { PredictiveScreen(Screen.Compass.route, currentRoute, lastTransitionWasPop) { CompassScreen(navController) } }
        composable(Screen.FakeCall.route)           { PredictiveScreen(Screen.FakeCall.route, currentRoute, lastTransitionWasPop) { FakeCallScreen(navController) } }
        composable(Screen.CustomQSTiles.route)      { PredictiveScreen(Screen.CustomQSTiles.route, currentRoute, lastTransitionWasPop) { CustomQSTilesScreen(navController) } }
        composable(Screen.ChargeLimit.route)        { PredictiveScreen(Screen.ChargeLimit.route, currentRoute, lastTransitionWasPop) { ChargeLimitScreen(navController) } }
        composable(Screen.AppFreezer.route)         { /* Hail launches as standalone Activity */ }
        composable(Screen.EyeDropper.route)         { PredictiveScreen(Screen.EyeDropper.route, currentRoute, lastTransitionWasPop) { EyeDropperScreen(navController) } }
        composable(Screen.BatteryHealth.route)      { PredictiveScreen(Screen.BatteryHealth.route, currentRoute, lastTransitionWasPop) { BatteryHealthScreen(navController) } }
        composable(Screen.DeviceInfo.route)         { PredictiveScreen(Screen.DeviceInfo.route, currentRoute, lastTransitionWasPop) { DeviceInfoScreen(navController) } }
        composable(Screen.SecondaryDisplay.route)   { PredictiveScreen(Screen.SecondaryDisplay.route, currentRoute, lastTransitionWasPop) { SecondaryDisplayScreen(navController) } }
        composable(Screen.ScreenOffActions.route)   { PredictiveScreen(Screen.ScreenOffActions.route, currentRoute, lastTransitionWasPop) { ScreenOffActionsScreen(navController) } }
        composable(Screen.Shizuku.route)            { PredictiveScreen(Screen.Shizuku.route, currentRoute, lastTransitionWasPop) { ShizukuScreen(navController) } }
        composable(Screen.ImageUpscaler.route)      { PredictiveScreen(Screen.ImageUpscaler.route, currentRoute, lastTransitionWasPop) { ImageUpscalerScreen(navController) } }
        composable(Screen.VisibleFeatures.route)    { PredictiveScreen(Screen.VisibleFeatures.route, currentRoute, lastTransitionWasPop) { VisibleFeaturesScreen(navController) } }
        composable(Screen.FocusSoundscapes.route)   { PredictiveScreen(Screen.FocusSoundscapes.route, currentRoute, lastTransitionWasPop) { FocusSoundscapesScreen(navController) } }
        composable(Screen.FlagshipUnlocks.route)    { PredictiveScreen(Screen.FlagshipUnlocks.route, currentRoute, lastTransitionWasPop) { FlagshipUnlocksScreen(navController) } }
        composable(Screen.ApkAuditor.route)         { PredictiveScreen(Screen.ApkAuditor.route, currentRoute, lastTransitionWasPop) { ApkAuditorScreen(navController) } }
        composable(Screen.DisplayScaling.route)     { PredictiveScreen(Screen.DisplayScaling.route, currentRoute, lastTransitionWasPop) { DisplayScalingScreen(navController) } }
        composable(Screen.LanInspector.route)       { PredictiveScreen(Screen.LanInspector.route, currentRoute, lastTransitionWasPop) { LanInspectorScreen(navController) } }
        composable(Screen.PrivacyGuard.route)       { PredictiveScreen(Screen.PrivacyGuard.route, currentRoute, lastTransitionWasPop) { PrivacyGuardScreen(navController) } }
        composable(Screen.Benchmark.route)          { PredictiveScreen(Screen.Benchmark.route, currentRoute, lastTransitionWasPop) { BenchmarkScreen(navController) } }
        composable(Screen.Debloater.route)          { PredictiveScreen(Screen.Debloater.route, currentRoute, lastTransitionWasPop) { DebloaterScreen(navController) } }
        composable(Screen.ThemePatcher.route)       { PredictiveScreen(Screen.ThemePatcher.route, currentRoute, lastTransitionWasPop) { ThemePatcherScreen(navController) } }
        composable(Screen.MixedAudio.route)         { PredictiveScreen(Screen.MixedAudio.route, currentRoute, lastTransitionWasPop) { MixedAudioScreen(navController) } }
        composable(Screen.SoundMaster.route)        { PredictiveScreen(Screen.SoundMaster.route, currentRoute, lastTransitionWasPop) { SoundMasterScreen(navController) } }
        composable(Screen.Lookback.route)           { PredictiveScreen(Screen.Lookback.route, currentRoute, lastTransitionWasPop) { LookbackScreen(navController) } }
        composable(Screen.UniversalPip.route)       { PredictiveScreen(Screen.UniversalPip.route, currentRoute, lastTransitionWasPop) { UniversalPipScreen(navController) } }
        composable(Screen.IntentShell.route)        { PredictiveScreen(Screen.IntentShell.route, currentRoute, lastTransitionWasPop) { IntentShellScreen(navController) } }
        composable(Screen.PrivateDns.route)         { PredictiveScreen(Screen.PrivateDns.route, currentRoute, lastTransitionWasPop) { PrivateDnsScreen(navController) } }
    }
}
