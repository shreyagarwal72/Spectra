// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.screens
import app.spectra.tweaker.ui.m3e.SpectraIcons

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material3.Icon
import app.spectra.tweaker.ui.m3e.TrText as Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.navigation.NavController
import app.spectra.tweaker.features.powermenu.PowerMenuLauncher
import app.spectra.tweaker.ui.m3e.PetalGroupContainerCard
import app.spectra.tweaker.ui.m3e.PetalGroupPosition
import app.spectra.tweaker.ui.m3e.PetalStatusHeroCard
import app.spectra.tweaker.ui.m3e.PetalTonalButton
import app.spectra.tweaker.ui.m3e.SpectraScaffold
import app.spectra.tweaker.ui.m3e.spectraNavBarContentPadding
import app.spectra.tweaker.utils.PermissionManager

@Composable
fun PowerMenuScreen(navController: NavController) {
    val context = LocalContext.current
    var refresh by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { refresh++ }

    val hasOverlay = remember(refresh) { PermissionManager.hasOverlayPermission(context) }
    val accessibilityEnabled = remember(refresh) { PermissionManager.isAccessibilityEnabled(context) }
    val ready = hasOverlay || accessibilityEnabled

    SpectraScaffold(
        title = "Custom Power Menu",
        subtitle = "Pixel-style blurred power dialog, triggers & shortcuts",
        pageKey = "power_menu",
        onBack = { navController.popBackStack() },
        contentBehindNavBar = true,
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = spectraNavBarContentPadding(),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            item(key = "hero") {
                PetalStatusHeroCard(
                    title = "Custom Power Menu",
                    subtitle = "Replace or augment the system power dialog with live blur, lock, emergency & restart actions.",
                    statusText = if (ready) "Ready" else "Needs Permission",
                    icon = SpectraIcons.PowerSettingsNew,
                    statusActive = ready,
                )
            }

            item(key = "test") {
                PetalGroupContainerCard(position = PetalGroupPosition.SINGLE) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        PetalTonalButton(
                            onClick = { PowerMenuLauncher.showOrToast(context, "test") },
                            modifier = Modifier.fillMaxWidth(),
                            enabled = ready,
                        ) {
                            Icon(SpectraIcons.PowerSettingsNew, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Test Power Menu")
                        }
                    }
                }
            }

            item(key = "power_trigger") {
                PowerMenuTriggerSection()
            }
        }
    }
}
