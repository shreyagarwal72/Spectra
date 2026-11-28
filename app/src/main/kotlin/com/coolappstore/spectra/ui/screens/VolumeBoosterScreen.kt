// SPDX-License-Identifier: GPL-3.0-or-later
package com.coolappstore.spectra.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.coolappstore.spectra.data.AppPreferences
import com.coolappstore.spectra.ui.m3e.PetalInfoCard
import com.coolappstore.spectra.ui.m3e.PetalRowGroup
import com.coolappstore.spectra.ui.m3e.PetalSettingsSection
import com.coolappstore.spectra.ui.m3e.PetalStatusHeroCard
import com.coolappstore.spectra.ui.m3e.SpectraScaffold
import kotlinx.coroutines.launch

@Composable
fun VolumeBoosterScreen(navController: NavController) {
    val scope = rememberCoroutineScope()
    val enabled by AppPreferences.get(AppPreferences.VOLUME_BOOST_ENABLED, false).collectAsState(false)
    val level by AppPreferences.get(AppPreferences.VOLUME_BOOST_LEVEL, 300).collectAsState(300)
    var sliderVal by remember { mutableFloatStateOf(300f) }
    LaunchedEffect(level) { sliderVal = level.toFloat() }

    val dB = (sliderVal / 100).toInt()
    val label = when {
        dB == 0 -> "No boost (0 dB)"
        dB <= 3 -> "Subtle (+${dB} dB)"
        dB <= 6 -> "Noticeable (+${dB} dB)"
        dB <= 10 -> "Strong (+${dB} dB)"
        else -> "EXTREME (+${dB} dB)"
    }

    SpectraScaffold(
        title = "Volume Booster",
        subtitle = "LoudnessEnhancer audio gain",
        pageKey = "volume_booster",
        onBack = { navController.popBackStack() },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).navigationBarsPadding(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            item(key = "hero") {
                PetalStatusHeroCard(
                    title = "Volume Booster",
                    subtitle = "Amplify media output beyond the system maximum",
                    statusText = if (enabled) label else "Disabled",
                    icon = Icons.AutoMirrored.Rounded.VolumeUp,
                    statusActive = enabled,
                )
            }

            item(key = "controls") {
                PetalSettingsSection(title = "Audio Boost") {
                    PetalRowGroup {
                        toggle(
                            icon = Icons.AutoMirrored.Rounded.VolumeUp,
                            title = "Enable Volume Boost",
                            subtitle = "Pushes volume to max + amplifies further",
                            checked = enabled,
                            onCheckedChange = { scope.launch { AppPreferences.set(AppPreferences.VOLUME_BOOST_ENABLED, it) } },
                        )
                        slider(
                            icon = Icons.Rounded.GraphicEq,
                            title = "Boost Level",
                            subtitle = "0 dB to +150 dB LoudnessEnhancer gain",
                            valueLabel = label,
                            value = sliderVal,
                            onValueChange = {
                                sliderVal = it
                                scope.launch { AppPreferences.set(AppPreferences.VOLUME_BOOST_LEVEL, it.toInt()) }
                            },
                            valueRange = 0f..15000f,
                        )
                    }
                }
            }

            item(key = "warning") {
                PetalInfoCard(
                    icon = Icons.Rounded.Warning,
                    title = "Speaker Safety Warning",
                    subtitle = "Extremely high boost levels can permanently damage speakers and earphones. Increase gradually and test at low volumes first.",
                    isError = true,
                )
            }
        }
    }
}
