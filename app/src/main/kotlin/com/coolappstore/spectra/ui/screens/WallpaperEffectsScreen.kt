// SPDX-License-Identifier: GPL-3.0-or-later
package com.coolappstore.spectra.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.BrightnessMedium
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Vignette
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.coolappstore.spectra.ui.m3e.PetalInfoCard
import com.coolappstore.spectra.ui.m3e.PetalRowGroup
import com.coolappstore.spectra.ui.m3e.PetalSettingsSection
import com.coolappstore.spectra.ui.m3e.SpectraScaffold

@Composable
fun WallpaperEffectsScreen(navController: NavController) {
    data class WallpaperEffect(val icon: ImageVector, val name: String, val desc: String)
    val effects = listOf(
        WallpaperEffect(Icons.Rounded.Layers, "Pixel Depth Effect", "3D parallax depth effect"),
        WallpaperEffect(Icons.Rounded.BlurOn, "Dock Blur Wall", "Blur wallpaper behind dock area"),
        WallpaperEffect(Icons.Rounded.Wallpaper, "Tint on Lock", "Tint wallpaper when screen locks"),
        WallpaperEffect(Icons.Rounded.BrightnessMedium, "Dim on Notification", "Dim wallpaper when notifications arrive"),
        WallpaperEffect(Icons.Rounded.Palette, "Color Shift", "Shift wallpaper colors with time of day"),
        WallpaperEffect(Icons.Rounded.Vignette, "Vignette Edge", "Dark vignette around screen edges"),
        WallpaperEffect(Icons.Rounded.BlurOn, "Blur Widgets Area", "Blur behind widget zones"),
    )
    val states = remember { mutableStateListOf(*Array(effects.size) { false }) }
    var intensity by remember { mutableFloatStateOf(0.5f) }

    SpectraScaffold(
        title = "Wallpaper Effects",
        subtitle = "Parallax, blur & tint",
        pageKey = "wallpaper_effects",
        onBack = { navController.popBackStack() },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).navigationBarsPadding(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            item(key = "intensity") {
                PetalSettingsSection(title = "Effect Intensity") {
                    PetalRowGroup {
                        slider(
                            icon = Icons.Rounded.Tune,
                            title = "Intensity",
                            valueLabel = "${(intensity * 100).toInt()}%",
                            value = intensity,
                            onValueChange = { intensity = it },
                        )
                    }
                }
            }

            item(key = "effects") {
                PetalSettingsSection(title = "Effects") {
                    PetalRowGroup {
                        effects.forEachIndexed { i, effect ->
                            toggle(
                                icon = effect.icon,
                                title = effect.name,
                                subtitle = effect.desc,
                                checked = states[i],
                                onCheckedChange = { states[i] = it },
                            )
                        }
                    }
                }
            }

            item(key = "note") {
                PetalInfoCard(
                    icon = Icons.Rounded.Info,
                    title = "Note",
                    subtitle = "Deeper effects like parallax and blur require a Live Wallpaper.",
                    isError = false,
                )
            }
        }
    }
}
