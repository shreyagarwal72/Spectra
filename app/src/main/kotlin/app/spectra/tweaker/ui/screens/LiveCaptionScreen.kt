// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ClosedCaption
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import app.spectra.tweaker.features.livecaption.CaptionModelStore
import app.spectra.tweaker.features.livecaption.LiveCaptionService
import app.spectra.tweaker.ui.m3e.PetalInfoCard
import app.spectra.tweaker.ui.m3e.PetalStatusHeroCard
import app.spectra.tweaker.ui.m3e.SpectraScaffold
import app.spectra.tweaker.ui.m3e.spectraNavBarContentPadding
import app.spectra.tweaker.utils.PermissionManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
fun LiveCaptionScreen(navController: NavController) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val running by LiveCaptionService.isRunning.collectAsState()
    var ready by remember { mutableStateOf(CaptionModelStore.isReady(context)) }
    var hasOverlay by remember { mutableStateOf(PermissionManager.hasOverlayPermission(context)) }
    var progress by remember { mutableStateOf<Float?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) hasOverlay = PermissionManager.hasOverlayPermission(context)
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    SpectraScaffold(
        title = "Live Caption",
        subtitle = "Offline captions for phone audio",
        pageKey = "live_caption",
        onBack = { navController.popBackStack() },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = spectraNavBarContentPadding(),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            item(key = "hero") {
                PetalStatusHeroCard(
                    title = "Live Caption",
                    subtitle = if (ready) "English captions for media and games" else "Download the speech model below first",
                    statusText = if (running) "Active" else "Off",
                    icon = Icons.Rounded.ClosedCaption,
                    statusActive = running,
                    actionLabel = if (running) "Stop" else if (ready && hasOverlay) "Start" else null,
                    onActionClick = { LiveCaptionService.toggle(context) },
                )
            }
            if (!hasOverlay) {
                item(key = "overlay") {
                    PetalInfoCard(
                        icon = Icons.Rounded.Layers,
                        title = "Display Over Other Apps Required",
                        subtitle = "Needed to show the caption box.",
                        isError = true,
                        actionLabel = "Grant",
                        onAction = { PermissionManager.openOverlaySettings(context) },
                    )
                }
            }
            item(key = "model") {
                val current = progress
                PetalInfoCard(
                    icon = Icons.Rounded.Download,
                    title = "English speech model",
                    subtitle = when {
                        current != null -> "Downloading ${(current * 100).toInt()}%. Stay on this screen."
                        error != null -> "Download failed: $error"
                        ready -> "Installed. Works without internet."
                        else -> "About 40 MB, one-time download from alphacephei.com."
                    },
                    isError = error != null,
                    actionLabel = when {
                        current != null || running -> null
                        ready -> "Delete"
                        else -> "Download"
                    },
                    onAction = {
                        if (ready) {
                            CaptionModelStore.delete(context)
                            ready = false
                        } else {
                            error = null
                            progress = 0f
                            scope.launch {
                                try {
                                    CaptionModelStore.download(context.applicationContext) { progress = it }
                                    ready = true
                                } catch (e: CancellationException) {
                                    throw e
                                } catch (e: Exception) {
                                    error = e.message ?: "unknown error"
                                } finally {
                                    progress = null
                                }
                            }
                        }
                    },
                )
            }
            item(key = "privacy") {
                PetalInfoCard(
                    icon = Icons.Rounded.Lock,
                    title = "Private by design",
                    subtitle = "Audio is processed on this phone and never saved or uploaded. Calls and apps that block capture are not captioned.",
                )
            }
        }
    }
}
