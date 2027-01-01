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
import androidx.compose.material3.Switch
import app.spectra.tweaker.ui.m3e.TrText as Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

/**
 * Glass layout wrapper for Volume Booster controls.
 * Reuses caller-provided state and callbacks; text stays on solid high-contrast surfaces.
 */
@Composable
fun GlassVolumeLayout(
    boostPercent: Int,
    enabled: Boolean,
    onToggle: (Boolean) -> Unit,
    onBoostChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val selectedPreset = GlassPresets.volumeBoost.minByOrNull { kotlin.math.abs(it.value - boostPercent) }?.id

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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = "Volume Booster",
                        style = MaterialTheme.typography.titleMedium,
                        color = scheme.onSurface,
                    )
                    Text(
                        text = if (enabled) "$boostPercent% boost active" else "Off",
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = enabled,
                    onCheckedChange = onToggle,
                    modifier = Modifier.semantics {
                        contentDescription = trText("Enable Volume Booster")
                    },
                )
            }

            Slider(
                value = boostPercent.toFloat(),
                onValueChange = { onBoostChange(it.toInt().coerceIn(0, 100)) },
                valueRange = 0f..100f,
                enabled = enabled,
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics { contentDescription = trText("Volume boost level $boostPercent percent") },
            )

            GlassPresetStrip(
                presets = GlassPresets.volumeBoost,
                selectedId = if (enabled) selectedPreset else "off",
                onSelect = { preset ->
                    onToggle(preset.value > 0)
                    onBoostChange(preset.value)
                },
                stripLabel = "Volume boost presets",
            )
        }
    }
}
