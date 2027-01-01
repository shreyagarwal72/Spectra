// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.glass.layouts

import app.spectra.tweaker.i18n.trText
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import app.spectra.tweaker.ui.m3e.TrText as Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

/** A single band entry for [GlassEqualizerLayout]. */
data class GlassEqBand(
    val label: String,
    val levelDb: Float,
)

/**
 * Glass layout wrapper for Equalizer controls and preset strip.
 * Keeps band labels and dB values on solid high-contrast surfaces for legibility and large fonts.
 */
@Composable
fun GlassEqualizerLayout(
    bands: List<GlassEqBand>,
    selectedPresetId: String?,
    onSelectPreset: (String) -> Unit,
    onBandChange: (index: Int, levelDb: Float) -> Unit,
    minDb: Float = -15f,
    maxDb: Float = 15f,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = scheme.surfaceContainerHigh,
        tonalElevation = 2.dp,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "Equalizer",
                style = MaterialTheme.typography.titleMedium,
                color = scheme.onSurface,
            )

            GlassPresetStrip(
                presets = GlassPresets.equalizer,
                selectedId = selectedPresetId,
                onSelect = { onSelectPreset(it.value) },
                stripLabel = "Equalizer presets",
            )

            bands.forEachIndexed { index, band ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = band.label,
                        style = MaterialTheme.typography.labelMedium,
                        color = scheme.onSurface,
                        modifier = Modifier.weight(0.24f),
                    )
                    Slider(
                        value = band.levelDb.coerceIn(minDb, maxDb),
                        onValueChange = { onBandChange(index, it) },
                        valueRange = minDb..maxDb,
                        modifier = Modifier
                            .weight(0.58f)
                            .semantics {
                                contentDescription = trText("${band.label} band level")
                            },
                    )
                    Text(
                        text = "${band.levelDb.toInt()} dB",
                        style = MaterialTheme.typography.labelSmall,
                        color = scheme.onSurfaceVariant,
                        modifier = Modifier.weight(0.18f),
                    )
                }
            }
        }
    }
}
