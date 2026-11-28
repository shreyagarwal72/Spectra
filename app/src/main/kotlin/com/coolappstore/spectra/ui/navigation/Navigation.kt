// SPDX-License-Identifier: GPL-3.0-or-later
package com.coolappstore.spectra.ui.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.coolappstore.spectra.ui.m3e.PetalMotion
import com.coolappstore.spectra.ui.m3e.SpectraPredictiveBackContainer
import com.coolappstore.spectra.ui.screens.*

sealed class Screen(val route: String) {
    object Home                : Screen("home")
    object Settings            : Screen("settings")
    object ShakeTorch          : Screen("shake_torch")
    object TwistCamera         : Screen("twist_camera")
    object TaskManager         : Screen("task_manager")
    object Terminal            : Screen("terminal")
    object Equalizer           : Screen("equalizer")
    object Screensaver         : Screen("screensaver")
    object AutoReboot          : Screen("auto_reboot")
    object CacheCleaner        : Screen("cache_cleaner")
    object MusicLight          : Screen("music_light")
    object Haptics             : Screen("haptics")
    object CustomSounds        : Screen("custom_sounds")
    object NavBarOverlay       : Screen("navbar_overlay")
    object ScreenshotBlocker   : Screen("screenshot_blocker")
    object VolumeStyles        : Screen("volume_styles")
    object HiddenFeatures      : Screen("hidden_features")
    object WallpaperEffects    : Screen("wallpaper_effects")
    object KeepScreenOn        : Screen("keep_screen_on")
    object DoubleTapBack       : Screen("double_tap_back")
    object FlipToDnd           : Screen("flip_to_dnd")
    object ChargingSound       : Screen("charging_sound")
    object ChargingAnimation   : Screen("charging_animation")
    object VolumeBooster       : Screen("volume_booster")
    object MusicLeveler        : Screen("music_leveler")
    object SecurityMotion      : Screen("security_motion")
    object WalkieTalkie        : Screen("walkie_talkie")
    object Compass             : Screen("compass")
    object FakeCall            : Screen("fake_call")
    object VibrationPatterns   : Screen("vibration_patterns")
    object CustomQSTiles       : Screen("custom_qs_tiles")
    object ChargeLimit         : Screen("charge_limit")
    object AppFreezer          : Screen("app_freezer")
    object AppUpdater          : Screen("app_updater")
    object EyeDropper          : Screen("eye_dropper")
    object BatteryHealth       : Screen("battery_health")
    object DeviceInfo          : Screen("device_info")
    object FlashIso            : Screen("flash_iso")
    object SecondaryDisplay    : Screen("secondary_display")
    object MagneticField       : Screen("magnetic_field")
    object ImageUpscaler       : Screen("image_upscaler")
    object CustomPowerMenu     : Screen("custom_power_menu")
    object ScreenOffActions    : Screen("screen_off_actions")
    object DoublePowerPress    : Screen("double_power_press")
    object Shizuku             : Screen("shizuku")
    object VisibleFeatures     : Screen("visible_features")
    object RatingReview        : Screen("rating_review")
    object ReviewsWebView      : Screen("reviews_webview")
}

@Composable
private fun PredictiveScreen(
    navController: NavHostController,
    content: @Composable () -> Unit,
) {
    SpectraPredictiveBackContainer(
        enabled = navController.previousBackStackEntry != null,
        onBack = { navController.popBackStack() },
        content = content,
    )
}

@Composable
fun SpectraNavHost(
    navController: NavHostController = rememberNavController(),
    startDestination: String = Screen.Home.route,
) {
    NavHost(
        navController = navController,
        startDestination = startDestination,
        enterTransition = { PetalMotion.forwardEnter() },
        exitTransition = { PetalMotion.forwardExit() },
        popEnterTransition = { PetalMotion.backEnter() },
        popExitTransition = { PetalMotion.backExit() },
    ) {
        composable(Screen.Home.route)               { HomeScreen(navController) }
        composable(Screen.Settings.route)           { PredictiveScreen(navController) { SettingsScreen(navController) } }
        composable(Screen.ShakeTorch.route)         { PredictiveScreen(navController) { ShakeTorchScreen(navController) } }
        composable(Screen.TwistCamera.route)        { PredictiveScreen(navController) { TwistCameraScreen(navController) } }
        composable(Screen.TaskManager.route)        { PredictiveScreen(navController) { TaskManagerScreen(navController) } }
        composable(Screen.Terminal.route)           { PredictiveScreen(navController) { TerminalScreen(navController) } }
        composable(Screen.Equalizer.route)          { PredictiveScreen(navController) { EqualizerScreen(navController) } }
        composable(Screen.Screensaver.route)        { PredictiveScreen(navController) { ScreensaverScreen(navController) } }
        composable(Screen.AutoReboot.route)         { PredictiveScreen(navController) { AutoRebootScreen(navController) } }
        composable(Screen.CacheCleaner.route)       { PredictiveScreen(navController) { CacheCleanerScreen(navController) } }
        composable(Screen.MusicLight.route)         { PredictiveScreen(navController) { MusicLightScreen(navController) } }
        composable(Screen.Haptics.route)            { PredictiveScreen(navController) { HapticsScreen(navController) } }
        composable(Screen.CustomSounds.route)       { PredictiveScreen(navController) { CustomSoundsScreen(navController) } }
        composable(Screen.NavBarOverlay.route)      { PredictiveScreen(navController) { NavBarOverlayScreen(navController) } }
        composable(Screen.ScreenshotBlocker.route)  { PredictiveScreen(navController) { ScreenshotBlockerScreen(navController) } }
        composable(Screen.VolumeStyles.route)       { PredictiveScreen(navController) { VolumeStylesScreen(navController) } }
        composable(Screen.HiddenFeatures.route)     { PredictiveScreen(navController) { HiddenFeaturesScreen(navController) } }
        composable(Screen.WallpaperEffects.route)   { PredictiveScreen(navController) { WallpaperEffectsScreen(navController) } }
        composable(Screen.KeepScreenOn.route)       { PredictiveScreen(navController) { KeepScreenOnScreen(navController) } }
        composable(Screen.DoubleTapBack.route)      { PredictiveScreen(navController) { DoubleTapBackScreen(navController) } }
        composable(Screen.FlipToDnd.route)          { PredictiveScreen(navController) { FlipToDndScreen(navController) } }
        composable(Screen.ChargingSound.route)      { PredictiveScreen(navController) { ChargingSoundScreen(navController) } }
        composable(Screen.ChargingAnimation.route)  { PredictiveScreen(navController) { ChargingAnimationScreen(navController) } }
        composable(Screen.VolumeBooster.route)      { PredictiveScreen(navController) { VolumeBoosterScreen(navController) } }
        composable(Screen.MusicLeveler.route)       { PredictiveScreen(navController) { MusicLevelerScreen(navController) } }
        composable(Screen.SecurityMotion.route)     { PredictiveScreen(navController) { SecurityMotionScreen(navController) } }
        composable(Screen.WalkieTalkie.route)       { PredictiveScreen(navController) { WalkieTalkieScreen(navController) } }
        composable(Screen.Compass.route)            { PredictiveScreen(navController) { CompassScreen(navController) } }
        composable(Screen.FakeCall.route)           { PredictiveScreen(navController) { FakeCallScreen(navController) } }
        composable(Screen.VibrationPatterns.route)  { PredictiveScreen(navController) { VibrationPatternsScreen(navController) } }
        composable(Screen.CustomQSTiles.route)      { PredictiveScreen(navController) { CustomQSTilesScreen(navController) } }
        composable(Screen.ChargeLimit.route)        { PredictiveScreen(navController) { ChargeLimitScreen(navController) } }
        composable(Screen.AppFreezer.route)         { /* Hail launches as standalone Activity */ }
        composable(Screen.AppUpdater.route)         { PredictiveScreen(navController) { AppUpdaterScreen(navController) } }
        composable(Screen.EyeDropper.route)         { PredictiveScreen(navController) { EyeDropperScreen(navController) } }
        composable(Screen.BatteryHealth.route)      { PredictiveScreen(navController) { BatteryHealthScreen(navController) } }
        composable(Screen.DeviceInfo.route)         { PredictiveScreen(navController) { DeviceInfoScreen(navController) } }
        composable(Screen.FlashIso.route)           { PredictiveScreen(navController) { FlashIsoScreen(navController) } }
        composable(Screen.SecondaryDisplay.route)   { PredictiveScreen(navController) { SecondaryDisplayScreen(navController) } }
        composable(Screen.MagneticField.route)      { PredictiveScreen(navController) { MagneticFieldScreen(navController) } }
        composable(Screen.CustomPowerMenu.route)    { PredictiveScreen(navController) { CustomPowerMenuScreen(navController) } }
        composable(Screen.ScreenOffActions.route)   { PredictiveScreen(navController) { ScreenOffActionsScreen(navController) } }
        composable(Screen.DoublePowerPress.route)   { PredictiveScreen(navController) { DoublePowerPressScreen(navController) } }
        composable(Screen.Shizuku.route)            { PredictiveScreen(navController) { ShizukuScreen(navController) } }
        composable(Screen.ImageUpscaler.route)      { PredictiveScreen(navController) { ImageUpscalerScreen(navController) } }
        composable(Screen.VisibleFeatures.route)    { PredictiveScreen(navController) { VisibleFeaturesScreen(navController) } }
        composable(Screen.RatingReview.route)       { PredictiveScreen(navController) { RatingScreen(navController) } }
        composable(Screen.ReviewsWebView.route)     { PredictiveScreen(navController) { ReviewsWebViewScreen(navController) } }
    }
}
