package com.coolappstore.spectra.ui.screens

import android.app.Activity
import android.view.WindowManager
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Screenshot
import androidx.compose.material.icons.rounded.Security
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.navigation.NavController
import com.coolappstore.spectra.data.AppPreferences
import com.coolappstore.spectra.ui.m3e.PetalInfoCard
import com.coolappstore.spectra.ui.m3e.PetalRowGroup
import com.coolappstore.spectra.ui.m3e.PetalSettingsSection
import com.coolappstore.spectra.ui.m3e.PetalStatusHeroCard
import com.coolappstore.spectra.ui.m3e.SpectraScaffold
import com.coolappstore.spectra.utils.PermissionManager
import kotlinx.coroutines.launch

@Composable
fun ScreenshotBlockerScreen(navController: NavController) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val enabled by AppPreferences.get(AppPreferences.SCREENSHOT_BLOCK_ENABLED, false).collectAsState(false)
    var hasOverlay by remember { mutableStateOf(PermissionManager.hasOverlayPermission(context)) }
    DisposableEffect(lifecycleOwner) {
        val obs = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) hasOverlay = PermissionManager.hasOverlayPermission(context)
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }

    LaunchedEffect(enabled) {
        val activity = context as? Activity
        if (activity != null) {
            if (enabled) {
                activity.window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
            } else {
                activity.window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
            }
        }
    }

    SpectraScaffold(
        title = "Screenshot Blocker",
        subtitle = "FLAG_SECURE privacy protection",
        pageKey = "screenshot_blocker",
        onBack = { navController.popBackStack() },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).navigationBarsPadding(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            item(key = "hero") {
                PetalStatusHeroCard(
                    title = "Screenshot Protection",
                    subtitle = "Prevent screenshots and screen recording",
                    statusText = if (enabled) "Protected" else "Disabled",
                    icon = Icons.Rounded.Screenshot,
                    statusActive = enabled,
                )
            }

            item(key = "controls") {
                PetalSettingsSection(title = "Screenshot Protection") {
                    PetalRowGroup {
                        toggle(
                            icon = Icons.Rounded.Security,
                            title = "Block Screenshots in This App",
                            subtitle = "Prevents screenshots & screen recording via FLAG_SECURE",
                            checked = enabled,
                            onCheckedChange = {
                                scope.launch { AppPreferences.set(AppPreferences.SCREENSHOT_BLOCK_ENABLED, it) }
                            },
                        )
                    }
                }
            }

            item(key = "how") {
                PetalInfoCard(
                    icon = Icons.Rounded.Info,
                    title = "How It Works",
                    subtitle = "FLAG_SECURE is applied to the activity window when enabled, blocking screenshots in all visible activities. Overlay permission extends protection to overlay windows.",
                    isError = false,
                )
            }

            if (!hasOverlay) {
                item(key = "overlay") {
                    PetalInfoCard(
                        icon = Icons.Rounded.Info,
                        title = "Optional: Overlay Permission",
                        subtitle = "Grant 'Display over other apps' to extend screenshot blocking to overlay windows too.",
                        isError = false,
                        actionLabel = "Grant",
                        onAction = { PermissionManager.openOverlaySettings(context) },
                    )
                }
            }
        }
    }
}
