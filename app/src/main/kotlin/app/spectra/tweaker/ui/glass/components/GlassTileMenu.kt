// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.glass.components

import androidx.compose.foundation.layout.Box
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddToHomeScreen
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import app.spectra.tweaker.ui.m3e.TrText as Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector

/** Actions available on a Spectra feature tile via long-press or the plain overflow menu. */
data class GlassTileAction(
    val id: String,
    val label: String,
    val icon: ImageVector,
    val onClick: () -> Unit,
)

/** Builds the standard tile actions (Pin, QS tile, Shortcut, Info) for a feature tile. */
fun defaultGlassTileActions(
    pinned: Boolean,
    onPin: () -> Unit,
    onQsTile: (() -> Unit)? = null,
    onShortcut: (() -> Unit)? = null,
    onInfo: (() -> Unit)? = null,
): List<GlassTileAction> = buildList {
    add(
        GlassTileAction(
            id = "pin",
            label = if (pinned) "Unpin" else "Pin",
            icon = Icons.Rounded.PushPin,
            onClick = onPin,
        ),
    )
    if (onQsTile != null) {
        add(
            GlassTileAction(
                id = "qs_tile",
                label = "Add QS tile",
                icon = Icons.Rounded.Widgets,
                onClick = onQsTile,
            ),
        )
    }
    if (onShortcut != null) {
        add(
            GlassTileAction(
                id = "shortcut",
                label = "Add shortcut",
                icon = Icons.Rounded.AddToHomeScreen,
                onClick = onShortcut,
            ),
        )
    }
    if (onInfo != null) {
        add(
            GlassTileAction(
                id = "info",
                label = "Info",
                icon = Icons.Rounded.Info,
                onClick = onInfo,
            ),
        )
    }
}

/**
 * Plain overflow menu button so every long-press tile action is also reachable
 * without a gesture (TalkBack, switch access, or mouse).
 */
@Composable
fun GlassTileMenuButton(
    actions: List<GlassTileAction>,
    contentDescription: String = "Tile actions",
    modifier: Modifier = Modifier,
) {
    if (actions.isEmpty()) return
    var expanded by remember { mutableStateOf(false) }
    Box(modifier) {
        IconButton(onClick = { expanded = true }) {
            Icon(Icons.Rounded.MoreVert, contentDescription = contentDescription)
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
        ) {
            actions.forEach { action ->
                DropdownMenuItem(
                    text = { Text(action.label) },
                    leadingIcon = { Icon(action.icon, contentDescription = null) },
                    onClick = {
                        expanded = false
                        action.onClick()
                    },
                )
            }
        }
    }
}
