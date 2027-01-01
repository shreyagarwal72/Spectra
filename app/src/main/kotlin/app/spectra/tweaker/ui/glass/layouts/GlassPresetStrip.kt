// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.glass.layouts

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import app.spectra.tweaker.ui.m3e.TrText as Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

/** A single preset option shown in a [GlassPresetStrip]. */
data class GlassPresetOption<T>(
    val id: String,
    val label: String,
    val value: T,
)

/**
 * Horizontal preset strip used by Glass Volume, Display Scale, FPS, and Equalizer layouts.
 * Every option is a plain tappable [FilterChip] so no gesture is required.
 */
@Composable
fun <T> GlassPresetStrip(
    presets: List<GlassPresetOption<T>>,
    selectedId: String?,
    onSelect: (GlassPresetOption<T>) -> Unit,
    stripLabel: String,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = modifier
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 4.dp)
            .semantics { contentDescription = stripLabel },
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        presets.forEach { option ->
            val selected = option.id == selectedId
            FilterChip(
                selected = selected,
                onClick = { onSelect(option) },
                label = {
                    Text(
                        text = option.label,
                        style = MaterialTheme.typography.labelLarge,
                    )
                },
                shape = CircleShape,
                colors = FilterChipDefaults.filterChipColors(
                    containerColor = scheme.surfaceContainerHigh,
                    selectedContainerColor = scheme.primaryContainer,
                    labelColor = scheme.onSurface,
                    selectedLabelColor = scheme.onPrimaryContainer,
                ),
            )
        }
    }
}

/** Built-in preset strips reusing Spectra's standard boost, display scale, FPS, and EQ steps. */
object GlassPresets {
    val volumeBoost = listOf(
        GlassPresetOption("off", "Off (0%)", 0),
        GlassPresetOption("mild", "Mild (25%)", 25),
        GlassPresetOption("medium", "Medium (50%)", 50),
        GlassPresetOption("high", "High (75%)", 75),
        GlassPresetOption("max", "Max (100%)", 100),
    )

    val displayScale = listOf(
        GlassPresetOption("small", "Small", 0.85f),
        GlassPresetOption("default", "Default", 1.0f),
        GlassPresetOption("large", "Large", 1.15f),
        GlassPresetOption("xlarge", "Extra large", 1.3f),
    )

    val fps = listOf(
        GlassPresetOption("60", "60 Hz", 60),
        GlassPresetOption("90", "90 Hz", 90),
        GlassPresetOption("120", "120 Hz", 120),
        GlassPresetOption("auto", "Auto", 0),
    )

    val equalizer = listOf(
        GlassPresetOption("flat", "Flat", "flat"),
        GlassPresetOption("bass", "Bass Boost", "bass"),
        GlassPresetOption("vocal", "Vocal", "vocal"),
        GlassPresetOption("treble", "Treble", "treble"),
        GlassPresetOption("night", "Night", "night"),
    )
}
