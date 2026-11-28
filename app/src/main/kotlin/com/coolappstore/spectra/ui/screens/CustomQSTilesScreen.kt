// SPDX-License-Identifier: GPL-3.0-or-later
package com.coolappstore.spectra.ui.screens

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.DoNotDisturb
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.Security
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.coolappstore.spectra.ui.m3e.PetalInfoCard
import com.coolappstore.spectra.ui.m3e.PetalRowGroup
import com.coolappstore.spectra.ui.m3e.PetalSettingsSection
import com.coolappstore.spectra.ui.m3e.PetalStatusHeroCard
import com.coolappstore.spectra.ui.m3e.SpectraScaffold

@Composable
fun CustomQSTilesScreen(navController: NavController) {
    val context = LocalContext.current

    val tiles = listOf(
        Triple("Keep Screen On", "Prevent screen from sleeping", Icons.Rounded.Lightbulb),
        Triple("Shake Torch", "Toggle shake-to-torch", Icons.Rounded.FlashOn),
        Triple("Flip to DND", "Toggle flip-to-DND mode", Icons.Rounded.DoNotDisturb),
        Triple("Volume Boost", "Toggle volume boost", Icons.AutoMirrored.Rounded.VolumeUp),
        Triple("Music Leveler", "Toggle equalizer overlay", Icons.Rounded.BarChart),
        Triple("Security Motion", "Toggle motion security alarm", Icons.Rounded.Security),
        Triple("Auto Rotate", "Toggle screen rotation", Icons.Rounded.ScreenRotation),
        Triple("Bluetooth", "Quick Bluetooth toggle", Icons.Rounded.Bluetooth),
    )
    val states = remember { mutableStateListOf(*Array(tiles.size) { i -> i < 2 }) }
    val enabledCount = states.count { it }

    SpectraScaffold(
        title = "Custom QS Tiles",
        subtitle = "Quick Settings controls",
        pageKey = "custom_qs_tiles",
        onBack = { navController.popBackStack() },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).navigationBarsPadding(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            item(key = "hero") {
                PetalStatusHeroCard(
                    title = "Quick Settings Tiles",
                    subtitle = "Toggle which tiles appear in the Quick Settings panel",
                    statusText = "$enabledCount of ${tiles.size} enabled",
                    icon = Icons.Rounded.GridView,
                    statusActive = enabledCount > 0,
                    actionLabel = "QS Settings",
                    onActionClick = {
                        try {
                            context.startActivity(
                                Intent("android.settings.ACTION_QS_SETTINGS").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                            )
                        } catch (_: Exception) {
                            try {
                                context.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                            } catch (e: Exception) { com.coolappstore.spectra.utils.SpectraLog.w("CustomQSTilesScreen", "Handled Exception", e) }
                        }
                    },
                )
            }

            item(key = "tiles") {
                PetalSettingsSection(title = "Available Tiles") {
                    PetalRowGroup {
                        tiles.forEachIndexed { i, (name, desc, icon) ->
                            toggle(
                                icon = icon,
                                title = name,
                                subtitle = desc,
                                checked = states[i],
                                onCheckedChange = { states[i] = it },
                            )
                        }
                    }
                }
            }

            item(key = "info") {
                PetalInfoCard(
                    icon = Icons.Rounded.Info,
                    title = "How to Add Tiles",
                    subtitle = "Swipe down twice to open full Quick Settings → tap Edit/Pencil icon → drag Spectra tiles into position.",
                    isError = false,
                )
            }
        }
    }
}
