// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.screens
import app.spectra.tweaker.i18n.trText
import app.spectra.tweaker.ui.m3e.SpectraIcons

import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import app.spectra.tweaker.ui.m3e.TrText as Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import app.spectra.tweaker.features.systemsettings.QsTileEntry
import app.spectra.tweaker.features.systemsettings.QsTileSpecs
import app.spectra.tweaker.ui.m3e.PetalDialog
import app.spectra.tweaker.ui.m3e.PetalFilterChip
import app.spectra.tweaker.ui.m3e.PetalText
import kotlin.math.roundToInt

/**
 * Drag-and-drop editor for Settings.Secure sysui_qs_tiles. Long-press-free: drag the handle.
 * Stock tiles and every installed app tile (custom(pkg/cls)) can be added.
 */
@Composable
fun QsTileEditorDialog(current: String?, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    val context = LocalContext.current
    val pm = context.packageManager
    val tiles = remember(current) { mutableStateListOf<QsTileEntry>().apply { addAll(QsTileSpecs.parse(current, pm)) } }
    val installed = remember { QsTileSpecs.installedCustomTiles(context) }
    var showAdd by remember { mutableStateOf(false) }
    var dragIndex by remember { mutableIntStateOf(-1) }
    var dragOffset by remember { mutableFloatStateOf(0f) }
    val rowPx = with(LocalDensity.current) { 52.dp.toPx() }

    PetalDialog(
        onDismissRequest = onDismiss,
        title = "Quick Settings tiles",
        confirmText = "Apply",
        onConfirm = { if (tiles.isNotEmpty()) onSave(QsTileSpecs.serialize(tiles)) },
    ) {
        Text(
            if (current.isNullOrBlank()) "Your phone does not expose its tile list here; the list starts empty. Applying writes a new list."
            else "Drag the handle to reorder. Your original list is backed up.",
            style = PetalText.caption,
        )
        Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState(), enabled = dragIndex < 0)) {
            tiles.forEachIndexed { index, tile ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .zIndex(if (index == dragIndex) 1f else 0f)
                        .graphicsLayer {
                            translationY = if (index == dragIndex) dragOffset else 0f
                            shadowElevation = if (index == dragIndex) 8f else 0f
                        },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        SpectraIcons.DragHandle,
                        contentDescription = trText("Drag ${tile.label}"),
                        modifier = Modifier
                            .size(40.dp)
                            .padding(8.dp)
                            .pointerInput(tile.spec) {
                                detectDragGestures(
                                    onDragStart = { dragIndex = tiles.indexOfFirst { it.spec == tile.spec }; dragOffset = 0f },
                                    onDragEnd = { dragIndex = -1; dragOffset = 0f },
                                    onDragCancel = { dragIndex = -1; dragOffset = 0f },
                                    onDrag = { change, amount ->
                                        change.consume()
                                        if (dragIndex < 0) return@detectDragGestures
                                        dragOffset += amount.y
                                        val target = (dragIndex + (dragOffset / rowPx).roundToInt()).coerceIn(0, tiles.lastIndex)
                                        if (target != dragIndex) {
                                            val item = tiles.removeAt(dragIndex)
                                            tiles.add(target, item)
                                            dragOffset -= (target - dragIndex) * rowPx
                                            dragIndex = target
                                        }
                                    },
                                )
                            },
                    )
                    Column(Modifier.weight(1f)) {
                        Text(tile.label, style = PetalText.rowTitle, maxLines = 1)
                        Text(tile.spec, style = PetalText.caption, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                    }
                    IconButton(onClick = { tiles.remove(tile) }) { Icon(SpectraIcons.Close, trText("Remove ${tile.label}")) }
                }
            }
        }
        PetalFilterChip(
            selected = showAdd,
            onClick = { showAdd = !showAdd },
            label = { Text(if (showAdd) "Hide tile list" else "Add tiles", style = PetalText.chip) },
            leadingIcon = { Icon(SpectraIcons.Add, null, Modifier.size(18.dp)) },
        )
        if (showAdd) {
            val present = tiles.map { it.spec }.toSet()
            val candidates = QsTileSpecs.STOCK.map { QsTileEntry(it.key, it.value) } + installed
            Column(
                Modifier.heightIn(max = 260.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                candidates.filter { it.spec !in present }.forEach { c ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(c.label, style = PetalText.rowSubtitle, maxLines = 1)
                            if (c.isCustom) Text("App tile", style = PetalText.caption)
                        }
                        IconButton(onClick = { tiles.add(c) }) { Icon(SpectraIcons.Add, trText("Add ${c.label}")) }
                    }
                }
            }
        }
    }
}
