// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.glass.shell

import app.spectra.tweaker.i18n.trText
import android.animation.ValueAnimator
import android.content.Context
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.Handler
import android.os.Looper
import androidx.annotation.RequiresApi
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import app.spectra.tweaker.ui.m3e.TrText as Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import app.spectra.tweaker.data.AppPreferences
import app.spectra.tweaker.data.FavoriteFeaturesCodec
import app.spectra.tweaker.features.ai.SpectraAiState
import app.spectra.tweaker.ui.glass.components.GlassOverlayHost
import app.spectra.tweaker.ui.glass.components.GlassOverlayState
import app.spectra.tweaker.ui.glass.components.GlassRadialMenu
import app.spectra.tweaker.ui.glass.components.GlassRadialMenuItem
import app.spectra.tweaker.ui.glass.components.GlassRadialMenuState
import app.spectra.tweaker.ui.glass.components.LocalGlassOverlayState
import app.spectra.tweaker.ui.glass.engine.GlassScope
import app.spectra.tweaker.ui.glass.rememberGlassQualityPolicy
import app.spectra.tweaker.ui.m3e.PetalSpring
import app.spectra.tweaker.ui.m3e.SpectraSearchState
import app.spectra.tweaker.ui.navigation.Screen
import app.spectra.tweaker.ui.screens.SpectraAllFeatures
import kotlinx.coroutines.launch

private fun NavHostController.openTab(route: String) {
    if (currentDestination?.route == route) return
    if (route == Screen.Home.route) {
        popBackStack(Screen.Home.route, inclusive = false)
    } else {
        navigate(route) {
            popUpTo(Screen.Home.route) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }
}

private fun tabRoute(tab: PrismTab) = when (tab) {
    PrismTab.Home -> Screen.Home.route
    PrismTab.Flows -> Screen.Flows.route
    PrismTab.Profiles -> Screen.AppProfiles.route
    PrismTab.Alerts -> Screen.Notifications.route
}

/** Returns a torch toggle that follows changes made outside this app. */
@Composable
private fun rememberTorchToggle(): () -> Unit {
    val context = LocalContext.current
    val camera = remember(context) { context.getSystemService(Context.CAMERA_SERVICE) as CameraManager }
    val id = remember(camera) {
        runCatching {
            camera.cameraIdList.firstOrNull {
                camera.getCameraCharacteristics(it).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
        }.getOrNull()
    }
    var on by remember { mutableStateOf(false) }
    DisposableEffect(camera, id) {
        val callback = object : CameraManager.TorchCallback() {
            override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
                if (cameraId == id) on = enabled
            }
        }
        camera.registerTorchCallback(callback, Handler(Looper.getMainLooper()))
        onDispose { camera.unregisterTorchCallback(callback) }
    }
    return { id?.let { runCatching { camera.setTorchMode(it, !on) } } }
}

/** The app's pages as glass backdrop, with the Prism Dock and its actions above them. */
@RequiresApi(34)
@Composable
fun GlassShell(
    navController: NavHostController,
    currentRoute: String?,
    title: String,
    showDock: Boolean,
    content: @Composable () -> Unit,
) {
    val quality = rememberGlassQualityPolicy()
    val powerSave = quality.reducedTransparency
    val reducedMotion = quality.reducedMotion

    var scrolledDown by remember(currentRoute) { mutableStateOf(false) }
    val scrollWatch = remember(currentRoute) {
        object : NestedScrollConnection {
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (consumed.y < -2f) scrolledDown = true else if (consumed.y > 2f || available.y > 0f) scrolledDown = false
                return Offset.Zero
            }
        }
    }

    val favoritesRaw by remember { AppPreferences.get(AppPreferences.FAVORITE_FEATURE_ROUTES, "") }.collectAsState("")
    val scope = rememberCoroutineScope()
    val toggleTorch = rememberTorchToggle()
    fun open(route: String) = navController.navigate(route) { launchSingleTop = true }

    val actions = listOf(
        GlassRadialMenuItem(rememberVectorPainter(Icons.Rounded.AutoAwesome), "Ask AI") { SpectraAiState.open() },
        GlassRadialMenuItem(rememberVectorPainter(Icons.Rounded.FlashlightOn), "Torch", toggleTorch),
        GlassRadialMenuItem(rememberVectorPainter(Icons.Rounded.AcUnit), "Freeze") { open(Screen.Freezer.route) },
        GlassRadialMenuItem(rememberVectorPainter(Icons.Rounded.CleaningServices), "Clean cache") { open(Screen.CacheCleaner.route) },
    )
    val radial = remember { GlassRadialMenuState() }
    LaunchedEffect(currentRoute, showDock) { radial.dismiss() }

    val tab = PrismTab.entries.firstOrNull { tabRoute(it) == currentRoute }
    val mode = when {
        tab == null -> PrismDockMode.Detail(
            title = title,
            pinned = currentRoute in FavoriteFeaturesCodec.decode(favoritesRaw),
            canPin = SpectraAllFeatures.any { it.route == currentRoute },
        )
        scrolledDown -> PrismDockMode.Compact
        else -> PrismDockMode.Tabs
    }

    val overlayState = remember { GlassOverlayState() }

    CompositionLocalProvider(LocalGlassOverlayState provides overlayState) {
        GlassScope(Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxSize().nestedScroll(scrollWatch)) { content() }
            if (showDock) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
                    Column(
                        Modifier.navigationBarsPadding().padding(bottom = 8.dp),
                        horizontalAlignment = Alignment.End,
                    ) {
                        // The plain menu: the same actions without a long press.
                        if (tab != null) {
                            var menuOpen by remember { mutableStateOf(false) }
                            Box {
                                FilledTonalIconButton(onClick = { menuOpen = true }) {
                                    Icon(Icons.Rounded.MoreVert, contentDescription = trText("Quick actions"))
                                }
                                DropdownMenu(menuOpen, onDismissRequest = { menuOpen = false }) {
                                    actions.forEach { item ->
                                        DropdownMenuItem(
                                            text = { Text(item.label) },
                                            onClick = { menuOpen = false; item.onClick() },
                                        )
                                    }
                                }
                            }
                        }
                        PrismDock(
                            mode = mode,
                            selected = tab ?: PrismTab.Home,
                            onSelect = { scrolledDown = false; navController.openTab(tabRoute(it)) },
                            onSearch = {
                                navController.openTab(Screen.Home.route)
                                SpectraSearchState.open()
                            },
                            onBack = { navController.popBackStack() },
                            onPin = { currentRoute?.let { scope.launch { AppPreferences.toggleFavoriteRoute(it) } } },
                            radialState = radial,
                            actions = actions,
                            reducedMotion = reducedMotion,
                            reducedTransparency = powerSave,
                        )
                    }
                }
            }
            GlassRadialMenu(
                state = radial,
                items = actions,
                tintAlpha = if (powerSave) 1f else 0.75f,
                reducedMotion = reducedMotion,
            ) {}
            GlassOverlayHost(
                state = overlayState,
                reducedTransparency = powerSave,
                reducedMotion = reducedMotion,
            )
        }
    }
}
