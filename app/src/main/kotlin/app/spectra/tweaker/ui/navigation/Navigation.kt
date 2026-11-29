// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.navigation

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import app.spectra.tweaker.ui.m3e.PetalMotion
import app.spectra.tweaker.ui.m3e.SpectraBackDirection
import app.spectra.tweaker.ui.m3e.SpectraPredictiveBackContainer
import app.spectra.tweaker.ui.m3e.trackBackEdge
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
    entry: NavBackStackEntry,
    navController: NavController,
    content: @Composable () -> Unit,
) {
    SpectraPredictiveBackContainer(
        entry = entry,
        navController = navController,
        animatedVisibilityScope = this,
        content = content,
    )
}

@Composable
fun SpectraNavHost(
    navController: NavHostController = rememberNavController(),
    startDestination: String = Screen.Home.route,
) {
    // Pop visuals (slide/scale/corners/blur/dim) live in SpectraPredictiveBackContainer, driven by the
    // transition's child animations, so the NavHost pop transitions themselves are None. The lambdas
    // also record the direction before the screens of a transition are composed.
    NavHost(
        navController = navController,
        startDestination = startDestination,
        modifier = Modifier.trackBackEdge(),
        enterTransition = { SpectraBackDirection.isPop = false; PetalMotion.forwardEnter() },
        exitTransition = { SpectraBackDirection.isPop = false; PetalMotion.forwardExit() },
        popEnterTransition = { SpectraBackDirection.isPop = true; EnterTransition.None },
        popExitTransition = { SpectraBackDirection.isPop = true; ExitTransition.None },
    ) {
        composable(Screen.Home.route)               { entry -> PredictiveScreen(entry, navController) { HomeScreen(navController) } }
        composable(Screen.Settings.route)           { entry -> PredictiveScreen(entry, navController) { SettingsScreen(navController) } }
        composable(Screen.ShakeTorch.route)         { entry -> PredictiveScreen(entry, navController) { ShakeTorchScreen(navController) } }
        composable(Screen.TwistCamera.route)        { entry -> PredictiveScreen(entry, navController) { TwistCameraScreen(navController) } }
        composable(Screen.TaskManager.route)        { entry -> PredictiveScreen(entry, navController) { TaskManagerScreen(navController) } }
        composable(Screen.Terminal.route)           { entry -> PredictiveScreen(entry, navController) { TerminalScreen(navController) } }
        composable(Screen.Equalizer.route)          { entry -> PredictiveScreen(entry, navController) { EqualizerScreen(navController) } }
        composable(Screen.Screensaver.route)        { entry -> PredictiveScreen(entry, navController) { ScreensaverScreen(navController) } }
        composable(Screen.CacheCleaner.route)       { entry -> PredictiveScreen(entry, navController) { CacheCleanerScreen(navController) } }
        composable(Screen.MusicLight.route)         { entry -> PredictiveScreen(entry, navController) { MusicLightScreen(navController) } }
        composable(Screen.Haptics.route)            { entry -> PredictiveScreen(entry, navController) { HapticsScreen(navController) } }
        composable(Screen.CustomSounds.route)       { entry -> PredictiveScreen(entry, navController) { CustomSoundsScreen(navController) } }
        composable(Screen.VolumeStyles.route)       { entry -> PredictiveScreen(entry, navController) { VolumeStylesScreen(navController) } }
        composable(Screen.DoubleTapBack.route)      { entry -> PredictiveScreen(entry, navController) { DoubleTapBackScreen(navController) } }
        composable(Screen.FlipToDnd.route)          { entry -> PredictiveScreen(entry, navController) { FlipToDndScreen(navController) } }
        composable(Screen.ChargingAnimation.route)  { entry -> PredictiveScreen(entry, navController) { ChargingAnimationScreen(navController) } }
        composable(Screen.VolumeBooster.route)      { entry -> PredictiveScreen(entry, navController) { VolumeBoosterScreen(navController) } }
        composable(Screen.MusicLeveler.route)       { entry -> PredictiveScreen(entry, navController) { MusicLevelerScreen(navController) } }
        composable(Screen.SecurityMotion.route)     { entry -> PredictiveScreen(entry, navController) { SecurityMotionScreen(navController) } }
        composable(Screen.WalkieTalkie.route)       { entry -> PredictiveScreen(entry, navController) { WalkieTalkieScreen(navController) } }
        composable(Screen.Compass.route)            { entry -> PredictiveScreen(entry, navController) { CompassScreen(navController) } }
        composable(Screen.FakeCall.route)           { entry -> PredictiveScreen(entry, navController) { FakeCallScreen(navController) } }
        composable(Screen.CustomQSTiles.route)      { entry -> PredictiveScreen(entry, navController) { CustomQSTilesScreen(navController) } }
        composable(Screen.ChargeLimit.route)        { entry -> PredictiveScreen(entry, navController) { ChargeLimitScreen(navController) } }
        composable(Screen.AppFreezer.route)         { /* Hail launches as standalone Activity */ }
        composable(Screen.EyeDropper.route)         { entry -> PredictiveScreen(entry, navController) { EyeDropperScreen(navController) } }
        composable(Screen.BatteryHealth.route)      { entry -> PredictiveScreen(entry, navController) { BatteryHealthScreen(navController) } }
        composable(Screen.DeviceInfo.route)         { entry -> PredictiveScreen(entry, navController) { DeviceInfoScreen(navController) } }
        composable(Screen.SecondaryDisplay.route)   { entry -> PredictiveScreen(entry, navController) { SecondaryDisplayScreen(navController) } }
        composable(Screen.ScreenOffActions.route)   { entry -> PredictiveScreen(entry, navController) { ScreenOffActionsScreen(navController) } }
        composable(Screen.Shizuku.route)            { entry -> PredictiveScreen(entry, navController) { ShizukuScreen(navController) } }
        composable(Screen.ImageUpscaler.route)      { entry -> PredictiveScreen(entry, navController) { ImageUpscalerScreen(navController) } }
        composable(Screen.VisibleFeatures.route)    { entry -> PredictiveScreen(entry, navController) { VisibleFeaturesScreen(navController) } }
        composable(Screen.FocusSoundscapes.route)   { entry -> PredictiveScreen(entry, navController) { FocusSoundscapesScreen(navController) } }
        composable(Screen.FlagshipUnlocks.route)    { entry -> PredictiveScreen(entry, navController) { FlagshipUnlocksScreen(navController) } }
        composable(Screen.ApkAuditor.route)         { entry -> PredictiveScreen(entry, navController) { ApkAuditorScreen(navController) } }
        composable(Screen.DisplayScaling.route)     { entry -> PredictiveScreen(entry, navController) { DisplayScalingScreen(navController) } }
        composable(Screen.LanInspector.route)       { entry -> PredictiveScreen(entry, navController) { LanInspectorScreen(navController) } }
        composable(Screen.PrivacyGuard.route)       { entry -> PredictiveScreen(entry, navController) { PrivacyGuardScreen(navController) } }
        composable(Screen.Benchmark.route)          { entry -> PredictiveScreen(entry, navController) { BenchmarkScreen(navController) } }
        composable(Screen.Debloater.route)          { entry -> PredictiveScreen(entry, navController) { DebloaterScreen(navController) } }
        composable(Screen.ThemePatcher.route)       { entry -> PredictiveScreen(entry, navController) { ThemePatcherScreen(navController) } }
        composable(Screen.MixedAudio.route)         { entry -> PredictiveScreen(entry, navController) { MixedAudioScreen(navController) } }
        composable(Screen.SoundMaster.route)        { entry -> PredictiveScreen(entry, navController) { SoundMasterScreen(navController) } }
        composable(Screen.Lookback.route)           { entry -> PredictiveScreen(entry, navController) { LookbackScreen(navController) } }
        composable(Screen.UniversalPip.route)       { entry -> PredictiveScreen(entry, navController) { UniversalPipScreen(navController) } }
        composable(Screen.IntentShell.route)        { entry -> PredictiveScreen(entry, navController) { IntentShellScreen(navController) } }
        composable(Screen.PrivateDns.route)         { entry -> PredictiveScreen(entry, navController) { PrivateDnsScreen(navController) } }
    }
}
