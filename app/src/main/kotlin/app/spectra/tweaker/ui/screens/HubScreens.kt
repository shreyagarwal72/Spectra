// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.screens

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavController
import app.spectra.tweaker.ui.m3e.PetalGroupRow
import app.spectra.tweaker.ui.m3e.PetalSettingsSection
import app.spectra.tweaker.ui.m3e.SpectraIcons
import app.spectra.tweaker.ui.m3e.SpectraScaffold
import app.spectra.tweaker.ui.m3e.petalGroupPositionFor
import app.spectra.tweaker.ui.m3e.spectraNavBarContentPadding
import app.spectra.tweaker.ui.navigation.Screen

private data class HubEntry(val title: String, val subtitle: String, val icon: ImageVector, val screen: Screen)

@Composable
fun AudioHubScreen(navController: NavController) = HubScreen(
    navController, "Audio Hub", "Sound tools in one place", "audio_hub",
    listOf(
        HubEntry("Equalizer", "Tune frequencies", SpectraIcons.Equalizer, Screen.Equalizer),
        HubEntry("Volume Booster", "Louder than the system maximum", SpectraIcons.Equalizer, Screen.VolumeBooster),
        HubEntry("Music Leveler", "Animated equalizer bar across screen", SpectraIcons.Equalizer, Screen.MusicLeveler),
        HubEntry("SoundMaster", "Per-app volume and multi-output", SpectraIcons.Equalizer, Screen.SoundMaster),
    ),
)

@Composable
fun AppManagerScreen(navController: NavController) = HubScreen(
    navController, "App Manager", "Freeze, disable or remove apps", "app_manager",
    listOf(
        HubEntry("App Freezer", "Freeze apps without uninstalling", SpectraIcons.AutoAwesome, Screen.Freezer),
        HubEntry("Debloater", "Disable or remove with undo", SpectraIcons.AutoAwesome, Screen.Debloater),
    ),
)

@Composable
private fun HubScreen(
    navController: NavController,
    title: String,
    subtitle: String,
    pageKey: String,
    entries: List<HubEntry>,
) {
    SpectraScaffold(
        title = title,
        subtitle = subtitle,
        pageKey = pageKey,
        onBack = { navController.popBackStack() },
        contentBehindNavBar = true,
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = spectraNavBarContentPadding(),
        ) {
            item {
                PetalSettingsSection(title = "Tools") {
                    entries.forEachIndexed { i, entry ->
                        PetalGroupRow(
                            icon = entry.icon,
                            title = entry.title,
                            subtitle = entry.subtitle,
                            position = petalGroupPositionFor(i, entries.size),
                            onClick = { navController.navigate(entry.screen.route) },
                            trailing = {},
                        )
                    }
                }
            }
        }
    }
}
