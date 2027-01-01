// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.screens.flagship

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.MaterialTheme
import app.spectra.tweaker.ui.m3e.TrText as Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.spectra.tweaker.features.flagship.OriginOsHelper
import app.spectra.tweaker.features.flagship.OriginOsProfile
import app.spectra.tweaker.ui.m3e.ExpressiveButtonGroup
import app.spectra.tweaker.ui.m3e.ExpressiveSegmentItem
import app.spectra.tweaker.ui.m3e.PetalGroupContainerCard
import app.spectra.tweaker.ui.m3e.PetalSettingsSection
import app.spectra.tweaker.utils.SpectraSounds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** OriginOS / FuntouchOS section modeled on cameleonnbss/originos-toolkit. */
fun LazyListScope.originOsSection(
    context: Context,
    scope: CoroutineScope,
    shizukuReady: Boolean,
    isBusy: Boolean,
    onBusyChange: (Boolean) -> Unit,
    onRefresh: () -> Unit,
) {
    item(key = "originos_profiles") {
        PetalSettingsSection(title = "Quick Profiles") {
            PetalGroupContainerCard {
                Column(
                    Modifier.fillMaxWidth().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        "One-tap profiles from originos-toolkit. Every tweak is reversible.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    ExpressiveButtonGroup(
                        items = OriginOsProfile.entries.map { ExpressiveSegmentItem(it.name, it.label) },
                        selectedId = "",
                        onItemSelected = { id ->
                            if (!shizukuReady || isBusy) return@ExpressiveButtonGroup
                            val profile = OriginOsProfile.valueOf(id)
                            scope.launch {
                                onBusyChange(true)
                                val count = OriginOsHelper.applyProfile(profile)
                                onRefresh()
                                onBusyChange(false)
                                SpectraSounds.toastText(
                                    context,
                                    "${profile.label} applied ($count/${profile.tweakIds.size})",
                                    Toast.LENGTH_SHORT,
                                ).show()
                            }
                        },
                    )
                }
            }
        }
    }
}
