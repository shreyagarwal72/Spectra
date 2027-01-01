// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.m3e

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** What the current tool does. [open] shows the sheet from the header's info button. */
class ToolInfo(val open: () -> Unit)

val LocalToolInfo = compositionLocalOf<ToolInfo?> { null }

@Composable
fun ToolInfoSheet(
    title: String,
    description: String,
    needsShizuku: Boolean,
    shizukuReady: Boolean,
    onSetUp: () -> Unit,
    onDismiss: () -> Unit,
) {
    PetalBottomSheet(onDismissRequest = onDismiss, title = tr(title)) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(tr(description), style = MaterialTheme.typography.bodyLarge)
            if (needsShizuku) {
                Text(
                    if (shizukuReady) "Uses Shizuku, which is ready." else "This tool needs Shizuku before it can work.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (needsShizuku && !shizukuReady) {
                PetalButton(onClick = onSetUp, modifier = Modifier.fillMaxWidth()) { Text("Set up Shizuku") }
            }
            PetalTonalButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) { Text("Got it") }
        }
    }
}
