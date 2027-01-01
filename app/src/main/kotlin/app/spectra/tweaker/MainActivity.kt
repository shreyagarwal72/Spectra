// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker
import android.animation.ValueAnimator
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.graphics.graphicsLayer
import app.spectra.tweaker.ui.launch.LaunchAnimationOverlay
import app.spectra.tweaker.ui.launch.LaunchStyle
import app.spectra.tweaker.ui.m3e.SnowWind
import androidx.compose.ui.input.nestedscroll.nestedScroll
import app.spectra.tweaker.ui.launch.ChristmasGiftDialog
import app.spectra.tweaker.ui.launch.applyAuroraColours
import app.spectra.tweaker.ui.m3e.rememberWinterSpectrum
import app.spectra.tweaker.ui.m3e.SpectraIcons

import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.compose.runtime.SideEffect
import android.os.SystemClock
import android.view.Display
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.splashscreen.SplashScreenViewProvider
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import app.spectra.tweaker.ui.m3e.TrText as Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import app.spectra.tweaker.data.AppPreferences
import app.spectra.tweaker.services.SpectraForegroundService
import app.spectra.tweaker.ui.m3e.AppFont
import app.spectra.tweaker.ui.m3e.ColorStyle
import app.spectra.tweaker.ui.m3e.GSFlexPreset
import app.spectra.tweaker.ui.m3e.PetalDialog
import app.spectra.tweaker.ui.m3e.PetalText
import app.spectra.tweaker.ui.m3e.SpectraExpressiveTheme
import app.spectra.tweaker.ui.m3e.spectraTapSounds
import app.spectra.tweaker.ui.navigation.Screen
import app.spectra.tweaker.ui.navigation.SpectraNavHost
import app.spectra.tweaker.features.widgets.EXTRA_WIDGET_ROUTE
import app.spectra.tweaker.features.widgets.LauncherTools
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import app.spectra.tweaker.ui.screens.WelcomeScreen
import androidx.compose.runtime.saveable.rememberSaveable

const val EXTRA_OPEN_AI = "open_ai"
private const val SPECTRA_REVIEWS_URL = "https://spectra-tweaker.pages.dev/reviews"
private const val RATING_INSTALL_DELAY_MS = 3L * 24 * 60 * 60 * 1000

private const val SPLASH_ICON_MS = 600L
private const val SPLASH_MAX_HOLD_MS = 1500L

class MainActivity : ComponentActivity() {
    override fun onResume() {
        super.onResume()
        app.spectra.tweaker.features.intruder.IntruderService.arm(this)
        app.spectra.tweaker.features.ai.AiTrustSession.onForeground()
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) runCatching { app.spectra.tweaker.utils.AppIconManager.applySeason(this) }
        app.spectra.tweaker.features.ai.AiTrustSession.onBackground()
        // Trust sessions end on background unless the user turned that off (default on).
        kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Default).launch {
            val endNow = AppPreferences.get(AppPreferences.AI_END_SESSION_ON_BACKGROUND, true).first()
            if (endNow) app.spectra.tweaker.features.ai.AiTrustSession.end("Ended when the app went to the background")
        }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleAiIntent(intent)
    }

    private val postNotifLauncher = registerForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestPermission()
    ) { /* Permission result handled by system / PermissionManager checks */ }

    private fun requestPostNotificationsIfNeeded() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        if (app.spectra.tweaker.utils.PermissionManager.hasPostNotifications(this)) return
        val prefs = getSharedPreferences("spectra_perms", MODE_PRIVATE)
        if (!prefs.getBoolean("asked_post_notif", false)) {
            prefs.edit().putBoolean("asked_post_notif", true).apply()
            postNotifLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    /** Quick Settings tile entry point; only opens the sheet, which then needs the user's own actions. */
    private fun handleAiIntent(intent: android.content.Intent?) {
        if (intent?.getBooleanExtra(EXTRA_OPEN_AI, false) == true) {
            intent.removeExtra(EXTRA_OPEN_AI)
            app.spectra.tweaker.features.ai.SpectraAiState.open()
        }
    }

    private var firstScreenReady = false
    private var splashGone by mutableStateOf(false)

    /** Hands the system splash over to [LaunchAnimationOverlay], which starts from the same badge and prism. */
    private fun handOffSplash(provider: SplashScreenViewProvider) {
        try {
            provider.view.isClickable = false
            provider.view.isFocusable = false
            // Let the icon finish drawing before it leaves.
            val remaining = (provider.iconAnimationStartMillis + provider.iconAnimationDurationMillis -
                System.currentTimeMillis()).coerceIn(0L, SPLASH_ICON_MS)
            provider.view.postDelayed({
                runCatching { provider.remove() }
                splashGone = true
            }, remaining)
        } catch (_: Throwable) {
            runCatching { provider.remove() }
            splashGone = true
        }
    }

    override fun attachBaseContext(newBase: android.content.Context) {
        super.attachBaseContext(app.spectra.tweaker.ui.m3e.SpectraLanguage.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        val splashScreen = installSplashScreen()
        // Hold the system splash until the first real screen is chosen, with a cap so it can never get stuck.
        val splashStartedAt = SystemClock.uptimeMillis()
        splashScreen.setKeepOnScreenCondition {
            !firstScreenReady && SystemClock.uptimeMillis() - splashStartedAt < SPLASH_MAX_HOLD_MS
        }
        splashScreen.setOnExitAnimationListener { handOffSplash(it) }
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        enableHighestRefreshRate()
        SpectraForegroundService.start(this)
        requestPostNotificationsIfNeeded()
        if (savedInstanceState == null) handleAiIntent(intent)
        val startRoute = if (intent?.action == "android.service.quicksettings.action.QS_TILE_PREFERENCES") {
            val comp = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                intent.getParcelableExtra(android.content.Intent.EXTRA_COMPONENT_NAME, android.content.ComponentName::class.java)
            } else {
                @Suppress("DEPRECATION")
                intent.getParcelableExtra(android.content.Intent.EXTRA_COMPONENT_NAME)
            }
            when (comp?.className) {
                "app.spectra.tweaker.features.tiles.FlipDndTileService" -> Screen.FlipToDnd.route
                "app.spectra.tweaker.features.tiles.VolumeBoostTileService" -> Screen.VolumeBooster.route
                "app.spectra.tweaker.features.tiles.ShakeTorchTileService" -> Screen.ShakeTorch.route
                "app.spectra.tweaker.features.tiles.TwistCameraTileService" -> Screen.TwistCamera.route
                "app.spectra.tweaker.features.tiles.SoundscapesTileService" -> Screen.FocusSoundscapes.route
                "app.spectra.tweaker.features.tiles.MonoAudioTileService" -> Screen.SoundMaster.route
                "app.spectra.tweaker.features.tiles.ShowTapsTileService" -> Screen.Shizuku.route
                "app.spectra.tweaker.features.tiles.UniversalPipTileService" -> Screen.UniversalPip.route
                "app.spectra.tweaker.features.tiles.CleanCacheTileService" -> Screen.CacheCleaner.route
                "app.spectra.tweaker.features.tiles.RendererTileService" -> Screen.GpuRenderer.route
                "app.spectra.tweaker.features.volume.VolumePanelTileService" -> Screen.VolumeStyles.route
                "app.spectra.tweaker.features.keepon.KeepScreenOnTileService" -> Screen.CustomQSTiles.route
                else -> Screen.CustomQSTiles.route
            }
        } else if (intent?.getStringExtra("route") == "notifications") {
            Screen.Notifications.route
        } else if (intent?.getStringExtra("route") == "control_center") {
            Screen.ControlCenter.route
        } else if (intent?.getStringExtra("route") == "soundmaster") {
            Screen.SoundMaster.route
        } else if (intent?.getStringExtra("route") == "live_caption") {
            Screen.LiveCaption.route
        } else if (intent?.getStringExtra("route") == "app_updates") {
            Screen.AppUpdates.route
        } else {
            // Widget shortcuts: only known launcher routes are honoured, since this activity is exported.
            intent?.getStringExtra(EXTRA_WIDGET_ROUTE)
                ?.takeIf { route -> LauncherTools.any { it.route == route } }
                ?: Screen.Home.route
        }

        setContent {
            val dynamicColor by AppPreferences.get(AppPreferences.DYNAMIC_COLOR, true).collectAsState(true)
            val themeMode by AppPreferences.get(AppPreferences.DARK_THEME, 0).collectAsState(0)
            val amoledEnabled by AppPreferences.get(AppPreferences.AMOLED_ENABLED, false).collectAsState(false)
            val bloomEnabled by AppPreferences.get(AppPreferences.BLOOM_ENABLED, false).collectAsState(false)
            val uiStyleName by AppPreferences.get(AppPreferences.UI_STYLE, "M3E").collectAsState("M3E")
            val iconStyleSolid by AppPreferences.get(AppPreferences.ICON_STYLE_SOLID, true).collectAsState(true)
            val legacySliderUi by AppPreferences.get(AppPreferences.LEGACY_SLIDER_UI, false).collectAsState(false)
            val appFontName by AppPreferences.get(AppPreferences.APP_FONT, AppFont.SPECTRA.name).collectAsState(AppFont.SPECTRA.name)
            val fontPresetName by AppPreferences.get(AppPreferences.FONT_PRESET, GSFlexPreset.SIGNATURE.name).collectAsState(GSFlexPreset.SIGNATURE.name)
            val colorStyleName by AppPreferences.get(AppPreferences.COLOR_STYLE, ColorStyle.EXPRESSIVE.name).collectAsState(ColorStyle.EXPRESSIVE.name)
            val shapesEnabled by AppPreferences.get(AppPreferences.EXPRESSIVE_SHAPES_ENABLED, true).collectAsState(true)
            val expressiveHeaderEnabled by AppPreferences.get(AppPreferences.EXPRESSIVE_HEADER_ENABLED, true).collectAsState(true)
            val customPrimary by AppPreferences.get(AppPreferences.CUSTOM_PRIMARY_COLOR, "").collectAsState("")
            // null means "DataStore not loaded yet": never decide on the Welcome screen before real values arrive.
            val firstLaunchDone by remember { AppPreferences.get(AppPreferences.FIRST_LAUNCH_DONE, false) }
                .collectAsState(null)
            val lastSeenVersionCode by remember { AppPreferences.get(AppPreferences.LAST_SEEN_VERSION_CODE, 0) }
                .collectAsState(null)
            val lastSeenVersionName by remember { AppPreferences.get(AppPreferences.LAST_SEEN_VERSION_NAME, "") }
                .collectAsState(null)
            val launchStyle by remember { AppPreferences.get(AppPreferences.LAUNCH_ANIMATION_STYLE, LaunchStyle.M3E.name) }
                .collectAsState(null)
            val ratingPromptDone by remember { AppPreferences.get(AppPreferences.RATING_PROMPT_DONE, false) }
                .collectAsState(null)
            val giftSeen by remember { AppPreferences.get(AppPreferences.CHRISTMAS_GIFT_2026_SEEN, false) }
                .collectAsState(null)
            val screenshotBlock by AppPreferences.get(AppPreferences.SCREENSHOT_BLOCK_ENABLED, false).collectAsState(false)
            val systemDark = isSystemInDarkTheme()

            LaunchedEffect(screenshotBlock) {
                if (screenshotBlock) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                }
            }

            val isDark = when (themeMode) {
                1 -> false
                2, 3 -> true
                4 -> false
                else -> systemDark
            }
            val useAmoled = amoledEnabled || themeMode == 3
            val scope = rememberCoroutineScope()

            SpectraExpressiveTheme(
                darkTheme = isDark,
                dynamicColor = dynamicColor,
                useAmoled = useAmoled,
                bloomEnabled = bloomEnabled,
                uiStyle = app.spectra.tweaker.ui.glass.UiStyle.resolve(uiStyleName),
                customPrimaryHex = customPrimary,
                appFont = AppFont.fromName(appFontName),
                fontPreset = GSFlexPreset.fromName(fontPresetName),
                colorStyle = ColorStyle.fromName(colorStyleName),
                expressiveShapesEnabled = shapesEnabled,
                expressiveHeaderEnabled = expressiveHeaderEnabled,
                iconStyleSolid = iconStyleSolid,
                legacySliderUi = legacySliderUi,
            ) {
                // Saveable so that rotation or a theme change keeps the screen after its prefs are written.
                val winterSpectrum = rememberWinterSpectrum()
                var welcomeDecided by rememberSaveable { mutableStateOf(false) }
                var showWelcome by rememberSaveable { mutableStateOf(false) }
                var welcomeIsUpdate by rememberSaveable { mutableStateOf(false) }
                var welcomePreviousVersion by rememberSaveable { mutableStateOf("") }
                var welcomeLeaving by remember { mutableStateOf(false) }
                var showRatingPrompt by rememberSaveable { mutableStateOf(false) }
                var ratingPromptChecked by rememberSaveable { mutableStateOf(false) }

                // Cold opens of Home only: tiles, widgets and recreation go straight to their screen.
                var launchPlaying by rememberSaveable {
                    mutableStateOf(
                        savedInstanceState == null && startRoute == Screen.Home.route &&
                            ValueAnimator.areAnimatorsEnabled()
                    )
                }
                val homeReveal = remember { mutableFloatStateOf(if (launchPlaying) 0f else 1f) }

                SideEffect {
                    firstScreenReady = welcomeDecided
                }

                // Decided once, as soon as the saved values load.
                LaunchedEffect(firstLaunchDone, lastSeenVersionCode, lastSeenVersionName) {
                    if (welcomeDecided) return@LaunchedEffect
                    val launchedBefore = firstLaunchDone ?: return@LaunchedEffect
                    val seenCode = lastSeenVersionCode ?: return@LaunchedEffect
                    val seenName = lastSeenVersionName ?: return@LaunchedEffect

                    if (!launchedBefore || seenCode < BuildConfig.VERSION_CODE) {
                        welcomeIsUpdate = launchedBefore
                        welcomePreviousVersion = seenName
                        showWelcome = true
                        // An update notice is saved when shown; first-run setup only once it is finished.
                        if (launchedBefore) scope.launch {
                            AppPreferences.markWelcomeSeen(BuildConfig.VERSION_CODE, BuildConfig.VERSION_NAME)
                        }
                    }
                    welcomeDecided = true
                }

                // Show a one-time rating prompt after the first update or 3+ days after install.
                LaunchedEffect(welcomeDecided, showWelcome, ratingPromptDone, welcomeIsUpdate) {
                    if (ratingPromptChecked || !welcomeDecided || showWelcome) return@LaunchedEffect
                    val done = ratingPromptDone ?: return@LaunchedEffect
                    ratingPromptChecked = true
                    if (done || startRoute != Screen.Home.route) return@LaunchedEffect

                    val firstInstallTime = runCatching {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            packageManager.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(0)).firstInstallTime
                        } else {
                            @Suppress("DEPRECATION")
                            packageManager.getPackageInfo(packageName, 0).firstInstallTime
                        }
                    }.getOrDefault(0L)
                    val installedLongEnough = firstInstallTime > 0L &&
                        (System.currentTimeMillis() - firstInstallTime) >= RATING_INSTALL_DELAY_MS

                    if (welcomeIsUpdate || installedLongEnough) {
                        showRatingPrompt = true
                    }
                }

                Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).nestedScroll(SnowWind.connection).spectraTapSounds()) {
                    AnimatedVisibility(
                        visible = welcomeDecided && (!showWelcome || welcomeLeaving),
                        enter = fadeIn(tween(300)),
                        modifier = Modifier.graphicsLayer {
                            val p = if (launchPlaying) homeReveal.floatValue else 1f
                            rotationX = 14f * (1f - p)
                            scaleX = 0.86f + 0.14f * p
                            scaleY = 0.86f + 0.14f * p
                            cameraDistance = 16f * density
                        },
                    ) {
                        val navController = androidx.navigation.compose.rememberNavController()
                        LaunchedEffect(startRoute) {
                            if (startRoute != Screen.Home.route) {
                                navController.navigate(startRoute) {
                                    launchSingleTop = true
                                }
                            }
                        }
                        SpectraNavHost(
                            navController = navController,
                            startDestination = Screen.Home.route,
                        )
                    }

                    if (launchPlaying && !showWelcome) {
                        LaunchAnimationOverlay(
                            style = launchStyle?.let(LaunchStyle::fromName),
                            start = splashGone && welcomeDecided,
                            snow = winterSpectrum,
                            onReveal = { homeReveal.floatValue = it },
                            onFinished = { launchPlaying = false },
                        )
                    }

                    if (showWelcome) {
                        WelcomeScreen(
                            isUpdate = welcomeIsUpdate,
                            previousVersionName = welcomePreviousVersion.ifEmpty { null },
                            onLeaving = {
                                launchPlaying = false
                                welcomeLeaving = true
                            },
                            onFinished = {
                                showWelcome = false
                                scope.launch { AppPreferences.markWelcomeSeen(BuildConfig.VERSION_CODE, BuildConfig.VERSION_NAME) }
                            },
                        )
                    }

                    // One dialog at a time: the gift comes first, the rating prompt after it.
                    val showGift = giftSeen == false && welcomeDecided && !showWelcome && !launchPlaying &&
                        startRoute == Screen.Home.route
                    if (showGift) {
                        val closeGift: (Boolean) -> Unit = { useAurora ->
                            scope.launch {
                                if (useAurora) applyAuroraColours()
                                AppPreferences.set(AppPreferences.CHRISTMAS_GIFT_2026_SEEN, true)
                            }
                        }
                        ChristmasGiftDialog(onUseAurora = { closeGift(true) }, onDismiss = { closeGift(false) })
                    }

                    if (showRatingPrompt && !showGift) {
                        val dismissRatingPrompt = {
                            showRatingPrompt = false
                            scope.launch { AppPreferences.set(AppPreferences.RATING_PROMPT_DONE, true) }
                        }
                        PetalDialog(
                            onDismissRequest = { dismissRatingPrompt() },
                            title = "Enjoying Spectra?",
                            confirmText = "Rate Spectra",
                            dismissText = "Maybe later",
                            onConfirm = {
                                dismissRatingPrompt()
                                runCatching {
                                    startActivity(
                                        Intent(Intent.ACTION_VIEW, Uri.parse(SPECTRA_REVIEWS_URL))
                                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    )
                                }
                            },
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primaryContainer),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = SpectraIcons.Star,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    )
                                }
                                Text(
                                    text = "If Spectra has been helpful, a quick rating or review helps others discover it.",
                                    style = PetalText.dialogBody,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    private fun enableHighestRefreshRate() {
        runCatching {
            val disp: Display = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                display ?: windowManager.defaultDisplay
            } else {
                @Suppress("DEPRECATION")
                windowManager.defaultDisplay
            }
            val current = disp.mode
            val sameResModes = disp.supportedModes.filter {
                it.physicalWidth == current.physicalWidth && it.physicalHeight == current.physicalHeight
            }.ifEmpty { disp.supportedModes.toList() }
            val bestMode = sameResModes.maxByOrNull { it.refreshRate } ?: return
            window.attributes = window.attributes.apply {
                preferredDisplayModeId = bestMode.modeId
                preferredRefreshRate = bestMode.refreshRate
            }
        }
    }
}
