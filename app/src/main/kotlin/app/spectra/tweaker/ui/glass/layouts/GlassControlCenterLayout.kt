// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.glass.layouts

import app.spectra.tweaker.i18n.trText
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import app.spectra.tweaker.ui.m3e.TrText as Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

/** A single quick toggle tile inside [GlassControlCenterLayout]. */
data class GlassControlTile(
    val id: String,
    val label: String,
    val subtitle: String,
    val icon: ImageVector,
    val active: Boolean,
    val onClick: () -> Unit,
)

/**
 * Glass layout wrapper for Control Center quick toggles.
 * Every tile is a plain single-tap Surface with explicit TalkBack role and state label.
 */
@Composable
fun GlassControlCenterLayout(
    tiles: List<GlassControlTile>,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        tiles.chunked(2).forEach { pair ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                pair.forEach { tile ->
                    Surface(
                        onClick = tile.onClick,
                        shape = RoundedCornerShape(20.dp),
                        color = if (tile.active) scheme.primaryContainer else scheme.surfaceContainerHigh,
                        tonalElevation = if (tile.active) 3.dp else 1.dp,
                        modifier = Modifier
                            .weight(1f)
                            .semantics {
                                role = Role.Button
                                contentDescription = trText("${tile.label}, ${if (tile.active) "on" else "off"}")
                            },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = tile.icon,
                                contentDescription = null,
                                tint = if (tile.active) scheme.onPrimaryContainer else scheme.onSurfaceVariant,
                            )
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = tile.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (tile.active) scheme.onPrimaryContainer else scheme.onSurface,
                                    maxLines = 1,
                                )
                                Text(
                                    text = tile.subtitle,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (tile.active) scheme.onPrimaryContainer else scheme.onSurfaceVariant,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
                if (pair.size == 1) {
                    androidx.compose.foundation.layout.Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}
