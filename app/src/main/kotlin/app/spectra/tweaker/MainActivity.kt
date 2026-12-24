// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker
import android.animation.ValueAnimator
import android.view.Gravity
import android.view.ViewGroup
import android.widget.FrameLayout
import app.spectra.tweaker.ui.m3e.rememberWinterSpectrum
import kotlin.math.cos
import kotlin.math.sin
import app.spectra.tweaker.ui.m3e.SpectraIcons

import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.compose.runtime.SideEffect
import android.view.View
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
import androidx.compose.material3.Text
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
private const val SPLASH_EXIT_MS = 300L
private const val SPLASH_MAX_HOLD_MS = 1500L

class MainActivity : ComponentActivity() {
    override fun onResume() {
        super.onResume()
        app.spectra.tweaker.features.intruder.IntruderService.arm(this)
        app.spectra.tweaker.features.ai.AiTrustSession.onForeground()
    }

    override fun onStop() {
        super.onStop()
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
    private var launchAnimationOn = true
    private var winterSpectrumOn = false

    /** Prism Burst: the splash logo grows and fades while the app rises into place behind it. */
    private fun playPrismBurstExit(provider: SplashScreenViewProvider) {
        try {
            provider.view.isClickable = false
            provider.view.isFocusable = false
            // Let the icon finish drawing before it leaves.
            val remaining = if (launchAnimationOn) {
                (provider.iconAnimationStartMillis + provider.iconAnimationDurationMillis -
                    System.currentTimeMillis()).coerceIn(0L, SPLASH_ICON_MS)
            } else {
                0L
            }
            provider.view.postDelayed({
                try {
                    if (launchAnimationOn) {
                        // Some devices show no splash icon, and reading it then throws.
                        runCatching {
                            provider.iconView.animate()
                                .scaleX(1.9f).scaleY(1.9f).alpha(0f)
                                .setDuration(SPLASH_EXIT_MS)
                                .start()
                        }
                        val content = findViewById<View>(android.R.id.content)
                        content.translationY = 24f * resources.displayMetrics.density
                        content.animate().translationY(0f).setDuration(SPLASH_EXIT_MS).start()
                        if (winterSpectrumOn && ValueAnimator.areAnimatorsEnabled()) {
                            (provider.view as? ViewGroup)?.let { scatterSnowflakes(it) }
                        }
                    }
                    provider.view.animate().alpha(0f).setDuration(SPLASH_EXIT_MS)
                        .withEndAction { runCatching { provider.remove() } }
                        .start()
                } catch (_: Throwable) {
                    runCatching { provider.remove() }
                }
            }, remaining)
        } catch (_: Throwable) {
            runCatching { provider.remove() }
        }
    }

    /** Winter Spectrum: snowflakes fly out once, spinning and falling, in the splash icon's own colors. */
    private fun scatterSnowflakes(root: ViewGroup) {
        val colors = intArrayOf(
            getColor(R.color.spectra_splash_ray_top),
            getColor(R.color.spectra_splash_ray_mid),
            getColor(R.color.spectra_splash_ray_bot),
        )
        val density = resources.displayMetrics.density
        val box = (18 * density).toInt()
        repeat(12) { i ->
            val flake = SnowflakeView(this, colors[i % colors.size])
            root.addView(flake, FrameLayout.LayoutParams(box, box, Gravity.CENTER))
            val angle = Math.PI * 2 * i / 12
            val distance = (if (i % 2 == 0) 150f else 110f) * density
            flake.animate()
                .translationX((cos(angle) * distance).toFloat())
                .translationY((sin(angle) * distance).toFloat() + 36f * density)
                .rotation(if (i % 2 == 0) 90f else -90f)
                .setDuration(SPLASH_EXIT_MS)
                .start()
        }
    }

    private class SnowflakeView(context: android.content.Context, color: Int) : View(context) {
        private val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            strokeCap = android.graphics.Paint.Cap.ROUND
        }

        override fun onDraw(canvas: android.graphics.Canvas) {
            val cx = width / 2f
            val cy = height / 2f
            val radius = width * 0.4f
            paint.strokeWidth = radius * 0.18f
            repeat(3) { i ->
                val angle = Math.PI * i / 3
                val dx = (cos(angle) * radius).toFloat()
                val dy = (sin(angle) * radius).toFloat()
                canvas.drawLine(cx - dx, cy - dy, cx + dx, cy + dy, paint)
            }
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
        splashScreen.setOnExitAnimationListener { playPrismBurstExit(it) }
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
            val launchAnimationState by AppPreferences.get(AppPreferences.LAUNCH_ANIMATION_ENABLED, true).collectAsState(null)
            val ratingPromptDone by remember { AppPreferences.get(AppPreferences.RATING_PROMPT_DONE, false) }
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
                var showRatingPrompt by rememberSaveable { mutableStateOf(false) }
                var ratingPromptChecked by rememberSaveable { mutableStateOf(false) }

                SideEffect {
                    launchAnimationOn = launchAnimationState ?: true
                    winterSpectrumOn = winterSpectrum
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
                        // Saved when shown, so a kill mid-screen does not show it again.
                        scope.launch {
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

                Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).spectraTapSounds()) {
                    AnimatedVisibility(
                        visible = welcomeDecided && !showWelcome,
                        enter = fadeIn(tween(300)),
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

                    if (showWelcome) {
                        WelcomeScreen(
                            isUpdate = welcomeIsUpdate,
                            previousVersionName = welcomePreviousVersion.ifEmpty { null },
                            onFinished = { showWelcome = false },
                        )
                    }

                    if (showRatingPrompt) {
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
