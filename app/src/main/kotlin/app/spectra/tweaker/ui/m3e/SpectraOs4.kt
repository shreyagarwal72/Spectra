// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.m3e

import android.view.View
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.offset
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassPopup

/** Backdrop recording the whole page area; null when OS4 glass is off. */
val LocalSpectraGlassBackdrop = compositionLocalOf<LayerBackdrop?> { null }

/** Backdrop recording only what is behind the current page header; null when glass is off. */
val LocalSpectraHeaderBackdrop = compositionLocalOf<LayerBackdrop?> { null }

/** True inside a glass top app bar, so plain icon buttons there become glass buttons. */
val LocalInGlassHeader = compositionLocalOf { false }

internal class SpectraPopupEntry {
    var show by mutableStateOf(false)
    var bounds by mutableStateOf(Rect.Zero)
    var onDismiss: () -> Unit = {}
    var content by mutableStateOf<@Composable ColumnScope.() -> Unit>({})
}

/** Popups are drawn here, outside the recorded pages, so they can sample them. */
internal class SpectraPopupHost(val rootView: View) {
    val entries = mutableStateListOf<SpectraPopupEntry>()
}

internal val LocalSpectraPopupHost = staticCompositionLocalOf<SpectraPopupHost?> { null }

@Composable
internal fun SpectraPopupLayer(host: SpectraPopupHost, backdrop: LayerBackdrop?) {
    Box(Modifier.fillMaxSize()) {
        host.entries.forEach { entry ->
            key(entry) {
                GlassPopup(
                    show = entry.show,
                    onDismissRequest = { entry.onDismiss() },
                    anchorBounds = entry.bounds,
                    backdrop = backdrop,
                    content = entry.content,
                )
            }
        }
    }
}

/** Draws [glass] this far beyond the content on every side without changing the layout size. */
internal fun Modifier.outsetSurface(outset: Dp, glass: Modifier): Modifier = this
    .layout { measurable, constraints ->
        val px = outset.roundToPx()
        val placeable = measurable.measure(constraints.offset(px * 2, px * 2))
        layout(placeable.width - px * 2, placeable.height - px * 2) { placeable.place(-px, -px) }
    }
    .then(glass)
