// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker

import android.os.Build
import android.os.Bundle
import android.view.Display
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.Surface
import androidx.compose.ui.platform.LocalContext
import app.spectra.tweaker.ui.m3e.PetalDialog
import app.spectra.tweaker.ui.m3e.PetalGroup
import app.spectra.tweaker.ui.m3e.PetalGroupRow
import app.spectra.tweaker.ui.m3e.PetalTonalButton
import app.spectra.tweaker.utils.PermissionManager
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.spectra.tweaker.data.AppPreferences
import app.spectra.tweaker.services.SpectraForegroundService
import app.spectra.tweaker.ui.m3e.AppFont
import app.spectra.tweaker.ui.m3e.ColorStyle
import app.spectra.tweaker.ui.m3e.GSFlexPreset
import app.spectra.tweaker.ui.m3e.PetalButton
import app.spectra.tweaker.ui.m3e.PetalMaterialShapes
import app.spectra.tweaker.ui.m3e.PetalPageBackground
import app.spectra.tweaker.ui.m3e.PetalText
import app.spectra.tweaker.ui.m3e.SpectraExpressiveTheme
import app.spectra.tweaker.ui.m3e.SpectraQuantumSplashScreen
import app.spectra.tweaker.ui.m3e.SpectraSplashState
import app.spectra.tweaker.ui.navigation.Screen
import app.spectra.tweaker.ui.navigation.SpectraNavHost
import app.spectra.tweaker.features.widgets.EXTRA_WIDGET_ROUTE
import app.spectra.tweaker.features.widgets.LauncherTools
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
private fun SpectraOnboardingScreen(isUpdate: Boolean = false, onUnlocked: () -> Unit) {
    val scope = rememberCoroutineScope()
    val screenHeightDp = LocalConfiguration.current.screenHeightDp.toFloat()
    val contentOffset = remember { Animatable(0f) }
    val arrowOffset by rememberInfiniteTransition(label = "onboard").animateFloat(
        initialValue = 0f,
        targetValue = -16f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "arrowY",
    )

    fun triggerExit() {
        scope.launch {
            contentOffset.animateTo(-screenHeightDp, tween(320, easing = FastOutSlowInEasing))
            onUnlocked()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectVerticalDragGestures(
                    onDragEnd = {
                        if (contentOffset.value < -180f) {
                            triggerExit()
                        } else {
                            scope.launch {
                                contentOffset.animateTo(
                                    0f,
                                    spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium),
                                )
                            }
                        }
                    },
                    onVerticalDrag = { _, delta ->
                        if (delta < 0) {
                            val next = (contentOffset.value + delta).coerceAtLeast(-screenHeightDp)
                            scope.launch { contentOffset.snapTo(next) }
                        }
                    },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        PetalPageBackground(pageKey = "spectra_onboarding", modifier = Modifier.fillMaxSize())
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .offset(y = contentOffset.value.dp)
                .padding(horizontal = 32.dp),
        ) {
            Box(
                Modifier
                    .size(104.dp)
                    .clip(PetalMaterialShapes.Cookie7Sided.toShape())
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(48.dp),
                )
            }
            Spacer(Modifier.height(28.dp))
            Text(
                text = if (isUpdate) "What's New in v${BuildConfig.VERSION_NAME}" else "Welcome to Spectra",
                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.ExtraBold),
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = if (isUpdate) {
                    "Local ADB, Accessibility Manager, M3E Expressive Header, Loading Skeletons & Device Info."
                } else {
                    "Gestures, audio, haptics, quick tiles & system utilities in Material 3 Expressive."
                },
                style = PetalText.rowSubtitle,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(20.dp))
            PetalGroup(rowCount = 3) { index, pos ->
                val (icon, title, subtitle) = when (index) {
                    0 -> Triple(Icons.Rounded.TouchApp, "Gestures & Haptics", "Shake torch, twist camera & custom haptics")
                    1 -> Triple(Icons.Rounded.GraphicEq, "Audio & Equalizer", "System-wide EQ, leveler & mixed audio")
                    else -> Triple(Icons.Rounded.Terminal, "System & Shizuku", "Private DNS, Debloater, Chromatica & QS tiles")
                }
                PetalGroupRow(
                    icon = icon,
                    title = title,
                    subtitle = subtitle,
                    position = pos,
                    onClick = {},
                )
            }
            Spacer(Modifier.height(20.dp))
            var showAdbDialog by remember { mutableStateOf(false) }
            val context = LocalContext.current
            val adbCmd = remember(context.packageName) {
                PermissionManager.buildGrantAllAdbCommand(context.packageName)
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PetalTonalButton(
                    onClick = { showAdbDialog = true },
                ) {
                    Text("ADB Permissions", style = PetalText.button)
                }
                PetalButton(
                    onClick = ::triggerExit,
                ) {
                    Text("Get Started", style = PetalText.button, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp))
                }
            }
            if (showAdbDialog) {
                PetalDialog(
                    onDismissRequest = { showAdbDialog = false },
                    title = "Grant All via ADB",
                    confirmText = "Copy Command",
                    onConfirm = {
                        val cm = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                        cm.setPrimaryClip(android.content.ClipData.newPlainText("Spectra ADB Permissions", adbCmd))
                        android.widget.Toast.makeText(context, "ADB command copied", android.widget.Toast.LENGTH_SHORT).show()
                        showAdbDialog = false
                    },
                    dismissText = "Close",
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            "Run this command from your computer with USB Debugging enabled to grant all Spectra permissions at once:",
                            style = PetalText.rowSubtitle,
                        )
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHighest,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = adbCmd,
                                style = PetalText.monoText,
                                modifier = Modifier.padding(12.dp),
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(32.dp))
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.offset(y = arrowOffset.dp),
            ) {
                Icon(Icons.Rounded.KeyboardArrowUp, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(32.dp))
                Text("Or swipe up", style = PetalText.caption, fontSize = 12.sp)
            }
        }
    }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        val splashScreen = installSplashScreen()
        splashScreen.setOnExitAnimationListener { provider ->
            try {
                provider.view.isClickable = false
                provider.view.isFocusable = false
                val remaining = (provider.iconAnimationStartMillis + provider.iconAnimationDurationMillis -
                    System.currentTimeMillis()).coerceIn(0L, 900L)
                provider.view.postDelayed({
                    try {
                        provider.view.animate().alpha(0f).setDuration(200L)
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
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        enableHighestRefreshRate()
        SpectraForegroundService.start(this)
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
                "app.spectra.tweaker.features.tiles.PrivateDnsTileService" -> Screen.PrivateDns.route
                "app.spectra.tweaker.features.tiles.RendererTileService" -> Screen.GpuRenderer.route
                "app.spectra.tweaker.features.volume.VolumePanelTileService" -> Screen.VolumeStyles.route
                "app.spectra.tweaker.features.keepon.KeepScreenOnTileService" -> Screen.CustomQSTiles.route
                "com.aistra.hail.services.QSTileService" -> Screen.AppFreezer.route
                else -> Screen.CustomQSTiles.route
            }
        } else if (intent?.getStringExtra("route") == "notifications") {
            Screen.Notifications.route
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
            val iconStyleSolid by AppPreferences.get(AppPreferences.ICON_STYLE_SOLID, true).collectAsState(true)
            val appFontName by AppPreferences.get(AppPreferences.APP_FONT, AppFont.SPECTRA.name).collectAsState(AppFont.SPECTRA.name)
            val fontPresetName by AppPreferences.get(AppPreferences.FONT_PRESET, GSFlexPreset.SIGNATURE.name).collectAsState(GSFlexPreset.SIGNATURE.name)
            val colorStyleName by AppPreferences.get(AppPreferences.COLOR_STYLE, ColorStyle.EXPRESSIVE.name).collectAsState(ColorStyle.EXPRESSIVE.name)
            val shapesEnabled by AppPreferences.get(AppPreferences.EXPRESSIVE_SHAPES_ENABLED, true).collectAsState(true)
            val expressiveHeaderEnabled by AppPreferences.get(AppPreferences.EXPRESSIVE_HEADER_ENABLED, true).collectAsState(true)
            val customPrimary by AppPreferences.get(AppPreferences.CUSTOM_PRIMARY_COLOR, "").collectAsState("")
            val firstLaunchDone by AppPreferences.get(AppPreferences.FIRST_LAUNCH_DONE, false).collectAsState(false)
            val lastSeenVersion by AppPreferences.get(AppPreferences.LAST_SEEN_VERSION_CODE, 0).collectAsState(BuildConfig.VERSION_CODE)
            val launchAnimationState by AppPreferences.get(AppPreferences.LAUNCH_ANIMATION_ENABLED, true).collectAsState(null)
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
                customPrimaryHex = customPrimary,
                appFont = AppFont.fromName(appFontName),
                fontPreset = GSFlexPreset.fromName(fontPresetName),
                colorStyle = ColorStyle.fromName(colorStyleName),
                expressiveShapesEnabled = shapesEnabled,
                expressiveHeaderEnabled = expressiveHeaderEnabled,
                iconStyleSolid = iconStyleSolid,
            ) {
                var showSplash by remember {
                    mutableStateOf(false)
                }
                var showOnboarding by remember { mutableStateOf(false) }

                LaunchedEffect(launchAnimationState, firstLaunchDone, lastSeenVersion) {
                    val enabled = launchAnimationState ?: return@LaunchedEffect
                    val needsOnboarding = !firstLaunchDone || lastSeenVersion < BuildConfig.VERSION_CODE
                    if (enabled && !SpectraSplashState.hasShownThisSession) {
                        showSplash = true
                    } else {
                        showSplash = false
                        if (needsOnboarding) showOnboarding = true
                    }
                }

                Box(Modifier.fillMaxSize()) {
                    AnimatedVisibility(
                        visible = !showSplash && !showOnboarding,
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

                    if (showOnboarding) {
                        SpectraOnboardingScreen(isUpdate = firstLaunchDone) {
                            scope.launch {
                                AppPreferences.set(AppPreferences.FIRST_LAUNCH_DONE, true)
                                AppPreferences.set(AppPreferences.LAST_SEEN_VERSION_CODE, BuildConfig.VERSION_CODE)
                                showOnboarding = false
                            }
                        }
                    }

                    if (showSplash) {
                        SpectraQuantumSplashScreen(
                            onFinished = {
                                showSplash = false
                                if (!firstLaunchDone || lastSeenVersion < BuildConfig.VERSION_CODE) showOnboarding = true
                            },
                        )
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
