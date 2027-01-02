// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.screens
import app.spectra.tweaker.utils.Sfx
import app.spectra.tweaker.ui.m3e.PetalSlider
import app.spectra.tweaker.ui.m3e.SpectraIcons

import app.spectra.tweaker.utils.SpectraSounds
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BrightnessLow
import app.spectra.tweaker.ui.m3e.TrText as Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import app.spectra.tweaker.features.extradim.ExtraDimHelper
import app.spectra.tweaker.ui.m3e.PetalGroupContainerCard
import app.spectra.tweaker.ui.m3e.PetalStatusHeroCard
import app.spectra.tweaker.ui.m3e.PetalText
import app.spectra.tweaker.ui.m3e.SpectraScaffold
import app.spectra.tweaker.ui.m3e.spectraNavBarContentPadding

@Composable
fun ExtraDimScreen(navController: NavController) {
    val context = LocalContext.current
    var active by remember { mutableStateOf(ExtraDimHelper.isActivated(context)) }
    var strength by remember { mutableFloatStateOf(ExtraDimHelper.getStrength(context).toFloat()) }

    SpectraScaffold(
        title = "Extra Dim",
        subtitle = "Reduce bright colors beyond minimum brightness",
        pageKey = "extra_dim",
        onBack = { navController.popBackStack() },
        contentBehindNavBar = true,
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
            contentPadding = spectraNavBarContentPadding(),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item(key = "hero") {
                PetalStatusHeroCard(
                    title = "Extra Dim",
                    subtitle = "Dim the display below hardware minimum for comfortable night viewing.",
                    statusText = if (active) "Active" else "Off",
                    icon = SpectraIcons.BrightnessLow,
                    statusActive = active,
                    actionLabel = if (active) "Turn Off" else "Turn On",
                    onActionClick = {
                        val next = !active
                        if (ExtraDimHelper.setActivated(context, next)) {
                            active = next
                        } else {
                            SpectraSounds.toastText(context, "Grant WRITE_SECURE_SETTINGS or Shizuku", Toast.LENGTH_SHORT).show()
                        }
                    },
                )
            }

            item(key = "intensity") {
                PetalGroupContainerCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Dimming Intensity: ${strength.toInt()}%", style = PetalText.cardTitle)
                        Spacer(Modifier.height(8.dp))
                        PetalSlider(
                            value = strength,
                            onValueChange = { v ->
                                // Same soft tick as before: 24 buckets across the track.
                                if ((v / 100f * 24f).toInt() != (strength / 100f * 24f).toInt()) {
                                    SpectraSounds.play(Sfx.SLIDER_TICK)
                                }
                                strength = v
                                ExtraDimHelper.setStrength(context, v.toInt())
                            },
                            valueRange = 0f..100f,
                        )
                    }
                }
            }
        }
    }
}
