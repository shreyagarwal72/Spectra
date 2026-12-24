// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.screens
import app.spectra.tweaker.ui.m3e.SpectraIcons

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shop
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material.icons.rounded.ViewInAr
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import app.spectra.tweaker.features.appupdater.domain.InstallResult
import app.spectra.tweaker.features.arcore.ArCoreHelper
import app.spectra.tweaker.features.arcore.ArCoreHelper.Level
import app.spectra.tweaker.ui.m3e.PetalGroupRow
import app.spectra.tweaker.ui.m3e.PetalInfoCard
import app.spectra.tweaker.ui.m3e.PetalSettingsSection
import app.spectra.tweaker.ui.m3e.PetalStatusHeroCard
import app.spectra.tweaker.ui.m3e.SpectraScaffold
import app.spectra.tweaker.ui.m3e.spectraNavBarContentPadding
import app.spectra.tweaker.ui.m3e.petalGroupPositionFor
import kotlinx.coroutines.launch

private class ArAction(
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val run: () -> Unit,
)

@Composable
fun ArEnablerScreen(navController: NavController) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var report by remember { mutableStateOf<ArCoreHelper.Report?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var refreshKey by remember { mutableStateOf(0) }

    LaunchedEffect(refreshKey) { report = ArCoreHelper.check(context) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            busy = true
            val result = ArCoreHelper.installPicked(context, uri) { message = it }
            message = when (result) {
                is InstallResult.Success -> "ARCore installed"
                is InstallResult.PendingUserConfirmation -> "Confirm the install in the system prompt"
                is InstallResult.Failed -> "Install failed: ${result.reason.take(160)}"
            }
            busy = false
            refreshKey++
        }
    }

    SpectraScaffold(
        title = "ARCore Checker",
        subtitle = "ARCore checks & install",
        pageKey = "ar_enabler",
        onBack = { navController.popBackStack() },
        contentBehindNavBar = true,
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = spectraNavBarContentPadding(),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                val r = report
                PetalStatusHeroCard(
                    title = "ARCore on this phone",
                    subtitle = when {
                        r == null -> "Checking your hardware..."
                        r.hardwareReady && r.arCoreVersion != null -> "Hardware is capable and ARCore is installed"
                        r.hardwareReady -> "Hardware looks capable. ARCore is not installed"
                        else -> "Required hardware is missing. ARCore cannot work here"
                    },
                    statusText = when {
                        r == null -> "Checking"
                        r.hardwareReady -> "Capable"
                        else -> "Not capable"
                    },
                    icon = SpectraIcons.ViewInAr,
                    statusActive = r?.hardwareReady == true,
                )
            }

            report?.let { r ->
                item {
                    PetalSettingsSection(title = "Device checks") {
                        r.checks.forEachIndexed { i, c ->
                            val tint = when (c.level) {
                                Level.OK -> MaterialTheme.colorScheme.primary
                                Level.WARN -> MaterialTheme.colorScheme.tertiary
                                Level.FAIL -> MaterialTheme.colorScheme.error
                            }
                            PetalGroupRow(
                                icon = SpectraIcons.Sensors,
                                title = c.title,
                                subtitle = c.detail,
                                position = petalGroupPositionFor(i, r.checks.size),
                                onClick = {},
                                trailing = {
                                    Icon(
                                        imageVector = when (c.level) {
                                            Level.OK -> SpectraIcons.CheckCircle
                                            Level.WARN -> SpectraIcons.Warning
                                            Level.FAIL -> SpectraIcons.Cancel
                                        },
                                        contentDescription = null,
                                        tint = tint,
                                    )
                                },
                            )
                        }
                    }
                }
            }

            item {
                val actions = listOf(
                    ArAction("Install ARCore APK", "Pick an ARCore APK from your storage", SpectraIcons.FileOpen) {
                        if (!busy) picker.launch(arrayOf("*/*"))
                    },
                    ArAction("Remove current ARCore", "Needed first if the new APK is signed differently", SpectraIcons.DeleteOutline) {
                        if (!busy) {
                            scope.launch {
                                busy = true
                                message = ArCoreHelper.uninstall(context)
                                busy = false
                                refreshKey++
                            }
                        }
                    },
                    ArAction("Open Play Store page", "Official Google Play Services for AR", SpectraIcons.Shop) {
                        ArCoreHelper.openPlayStore(context)
                    },
                    ArAction("Re-check", "Run the checks again", SpectraIcons.Refresh) {
                        refreshKey += 1
                    },
                )
                PetalSettingsSection(title = "Actions") {
                    actions.forEachIndexed { i, action ->
                        PetalGroupRow(
                            icon = action.icon,
                            title = action.title,
                            subtitle = action.subtitle,
                            position = petalGroupPositionFor(i, actions.size),
                            enabled = !busy,
                            onClick = action.run,
                        )
                    }
                }
            }

            message?.let {
                item { PetalInfoCard(icon = SpectraIcons.Info, title = "Status", subtitle = it) }
            }

            item {
                PetalInfoCard(
                    icon = SpectraIcons.Info,
                    title = "How this works",
                    subtitle = "Google decides which phones are supported with a list on its servers, and ADB or Shizuku cannot change it. " +
                        "If your hardware checks pass, an ARCore build that you choose and trust may run AR apps on a phone Google did not list. " +
                        "Spectra does not include or download ARCore. Results vary by phone and Google can block them. " +
                        "Silent removal needs Shizuku; otherwise Android asks you to confirm.",
                )
            }
        }
    }
}
