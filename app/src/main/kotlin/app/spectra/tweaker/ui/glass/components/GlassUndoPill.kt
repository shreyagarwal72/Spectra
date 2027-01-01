// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.glass.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import app.spectra.tweaker.ui.m3e.TrText as Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

/**
 * Undo pill shown only for truly reversible actions.
 * Keeps text on a high-contrast solid surface so it remains legible over any backdrop.
 */
@Composable
fun GlassUndoPill(
    message: String,
    undoLabel: String = "Undo",
    onUndo: () -> Unit,
    reversible: Boolean,
    modifier: Modifier = Modifier,
) {
    if (!reversible) return
    val scheme = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = scheme.inverseSurface,
        tonalElevation = 4.dp,
        modifier = modifier.semantics { liveRegion = LiveRegionMode.Polite },
    ) {
        Row(
            modifier = Modifier.padding(start = 16.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = scheme.inverseOnSurface,
            )
            TextButton(onClick = onUndo) {
                Text(
                    text = undoLabel,
                    color = scheme.inversePrimary,
                )
            }
        }
    }
}
