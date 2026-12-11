// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.screens
import app.spectra.tweaker.ui.m3e.SpectraIcons

import app.spectra.tweaker.utils.SpectraSounds
import app.spectra.tweaker.utils.Sfx
import android.text.format.Formatter
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ClosedCaption
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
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
import app.spectra.tweaker.features.livecaption.AddonInstallState
import app.spectra.tweaker.features.livecaption.AddonReleaseAsset
import app.spectra.tweaker.features.livecaption.AddonStatus
import app.spectra.tweaker.features.livecaption.CaptionAddonClient
import app.spectra.tweaker.features.livecaption.CaptionAddonInstaller
import app.spectra.tweaker.ui.m3e.PetalDialog
import app.spectra.tweaker.ui.m3e.PetalGroupContainerCard
import app.spectra.tweaker.ui.m3e.PetalGroupPosition
import app.spectra.tweaker.ui.m3e.PetalInfoCard
import app.spectra.tweaker.ui.m3e.PetalRowGroup
import app.spectra.tweaker.ui.m3e.PetalSettingsSection
import app.spectra.tweaker.ui.m3e.PetalText
import app.spectra.tweaker.ui.m3e.PetalTonalButton
import app.spectra.tweaker.ui.m3e.PetalStatusHeroCard
import app.spectra.tweaker.ui.m3e.SpectraScaffold
import app.spectra.tweaker.ui.m3e.spectraNavBarContentPadding
import kotlinx.coroutines.launch

@Composable
fun LiveCaptionScreen(navController: NavController) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    val running by CaptionAddonClient.isRunning.collectAsState()
    val installState by CaptionAddonInstaller.installState.collectAsState()
    var addonStatus by remember { mutableStateOf(CaptionAddonClient.verifyAddon(context)) }
    var pendingAsset by remember { mutableStateOf<AddonReleaseAsset?>(null) }
    var fetchError by remember { mutableStateOf<String?>(null) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                addonStatus = CaptionAddonClient.verifyAddon(context)
                CaptionAddonClient.queryState(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(installState) {
        if (installState is AddonInstallState.Installed) {
            addonStatus = CaptionAddonClient.verifyAddon(context)
            CaptionAddonClient.queryState(context)
        }
    }

    fun promptInstall() {
        fetchError = null
        scope.launch {
            CaptionAddonInstaller.fetchAddonAsset()
                .onSuccess { pendingAsset = it }
                .onFailure { fetchError = it.message ?: "Could not check add-on release" }
        }
    }

    pendingAsset?.let { asset ->
        val sizeText = if (asset.sizeBytes > 0) Formatter.formatFileSize(context, asset.sizeBytes) else "Unknown size"
        PetalDialog(
            onDismissRequest = { pendingAsset = null },
            title = "Install Spectra Captions Add-on",
            confirmText = "Install add-on",
            onConfirm = {
                val chosen = asset
                pendingAsset = null
                scope.launch { CaptionAddonInstaller.downloadVerifyAndInstall(context, chosen) }
            },
            dismissText = "Not now",
        ) {
            Text(
                "Offline Live Caption runs in an optional signed add-on app (${asset.name}, $sizeText) so the main Spectra app stays small. Download and install it from GitHub Releases?",
                style = PetalText.rowSubtitle,
            )
        }
    }

    SpectraScaffold(
        title = "Live Caption",
        subtitle = "Offline captions for phone audio",
        pageKey = "live_caption",
        onBack = { navController.popBackStack() },
        contentBehindNavBar = true,
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = spectraNavBarContentPadding(),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            item(key = "hero") {
                val ready = addonStatus is AddonStatus.Ready
                PetalStatusHeroCard(
                    title = "Live Caption",
                    subtitle = when (addonStatus) {
                        is AddonStatus.Ready -> "Signed add-on installed. English captions for media and games."
                        is AddonStatus.Outdated -> "Add-on update required."
                        AddonStatus.Untrusted -> "Add-on signature does not match Spectra."
                        AddonStatus.NotInstalled -> "Requires the optional Spectra Captions add-on."
                    },
                    statusText = if (running) "Active" else if (ready) "Ready" else "Not installed",
                    icon = SpectraIcons.ClosedCaption,
                    statusActive = running,
                    actionLabel = when {
                        running -> "Stop"
                        ready -> "Start"
                        addonStatus is AddonStatus.Outdated -> "Update"
                        addonStatus is AddonStatus.NotInstalled -> "Install add-on"
                        else -> null
                    },
                    onActionClick = {
                        if (ready) CaptionAddonClient.toggle(context) else promptInstall()
                    },
                )
            }

            item(key = "preview") {
                var expandedPreview by remember { mutableStateOf(false) }
                var musicTagPreview by remember { mutableStateOf(false) }
                PetalSettingsSection(title = "Live Preview") {
                    PetalGroupContainerCard(position = PetalGroupPosition.SINGLE) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(22.dp))
                                    .background(MaterialTheme.colorScheme.inverseSurface)
                                    .clickable { expandedPreview = !expandedPreview }
                                    .animateContentSize()
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Text(
                                    text = if (musicTagPreview) {
                                        "♪ [Music / Audio]"
                                    } else {
                                        "Live Caption runs completely offline on your device. Tap this pill anytime to expand between 2 and 5 lines, or drag it to reposition."
                                    },
                                    color = MaterialTheme.colorScheme.inverseOnSurface,
                                    maxLines = if (expandedPreview) 5 else 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                Icon(
                                    SpectraIcons.Close,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.inverseOnSurface.copy(alpha = 0.8f),
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                PetalTonalButton(
                                    onClick = { expandedPreview = !expandedPreview },
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Text(if (expandedPreview) "Collapse (2 lines)" else "Expand (5 lines)", style = PetalText.button)
                                }
                                PetalTonalButton(
                                    onClick = { musicTagPreview = !musicTagPreview },
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Icon(SpectraIcons.MusicNote, contentDescription = null)
                                    Text(if (musicTagPreview) " Speech" else " Music tag", style = PetalText.button)
                                }
                            }
                        }
                    }
                }
            }

            if (addonStatus is AddonStatus.Untrusted) {
                item(key = "untrusted") {
                    PetalInfoCard(
                        icon = SpectraIcons.Warning,
                        title = "Untrusted Add-on Signature",
                        subtitle = "The installed captions add-on is not signed with the same key as Spectra. Uninstall it before reinstalling.",
                        isError = true,
                        actionLabel = "Uninstall",
                        onAction = { CaptionAddonClient.uninstall(context) },
                    )
                }
            }

            if (installState !is AddonInstallState.Idle || fetchError != null) {
                item(key = "install_status") {
                    val msg = when (val s = installState) {
                        is AddonInstallState.Downloading -> "Downloading add-on ${(s.progress * 100).toInt()}%…"
                        AddonInstallState.Installing -> "Installing add-on…"
                        AddonInstallState.Installed -> "Add-on installed."
                        is AddonInstallState.Failed -> s.message
                        AddonInstallState.Idle -> fetchError ?: ""
                    }
                    PetalInfoCard(
                        icon = SpectraIcons.Download,
                        title = "Add-on Installer",
                        subtitle = msg,
                        isError = installState is AddonInstallState.Failed || fetchError != null,
                        actionLabel = if (installState is AddonInstallState.Failed || fetchError != null) "Retry" else null,
                        onAction = {
                            CaptionAddonInstaller.resetState()
                            promptInstall()
                        },
                    )
                }
            }

            if (addonStatus is AddonStatus.Ready) {
                item(key = "setup") {
                    PetalSettingsSection(title = "Add-on & Speech Model") {
                        PetalRowGroup {
                            action(
                                icon = SpectraIcons.Settings,
                                title = "Add-on Setup & Appearance",
                                subtitle = "Permissions, position, text size & offline Vosk model (~40 MB)",
                                actionLabel = "Open",
                                onClick = { CaptionAddonClient.openSetup(context) },
                            )
                            action(
                                icon = SpectraIcons.Delete,
                                title = "Uninstall Captions Add-on",
                                subtitle = "Remove the optional add-on and its offline speech model",
                                actionLabel = "Uninstall",
                                danger = true,
                                onClick = { CaptionAddonClient.uninstall(context) },
                            )
                        }
                    }
                }
            }
        }
    }
}
