// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.captions.m3e

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Space a page must leave at the bottom so nothing hides behind the floating nav bar. */
val SpectraNavBarInset = 90.dp

/** Back-swipe progress (0..1) published by the page that is being swiped, read by the floating nav bar. */
object SpectraNavBarBack {
    var progress by mutableFloatStateOf(0f)

    /** True when the page being swiped back reveals Home. */
    var toHome by mutableStateOf(false)
}

/** Search mode shared between the floating search button and the Home screen. */
object SpectraSearchState {
    var active by mutableStateOf(false)
    var query by mutableStateOf("")

    fun open() {
        active = true
    }

    fun close() {
        active = false
        query = ""
    }
}

/**
 * Height of the floating header on pages whose content scrolls under it. Published by SpectraScaffold,
 * read by [spectraNavBarContentPadding]. It is 0 on pages that keep their content below the header.
 */
val LocalSpectraHeaderHeight = compositionLocalOf { 0.dp }

/** Last measured header height, used as the first-frame guess so the list does not jump on open. */
object SpectraHeaderMetrics {
    var lastHeight by mutableStateOf(110.dp)
}

/**
 * Content padding for lists that scroll under the floating bars (header on top, nav bar at the bottom).
 * Pass [includeHeader] = false for pages that already start their scroll area below the header.
 */
@Composable
fun spectraNavBarContentPadding(
    horizontal: Dp = 16.dp,
    top: Dp = 14.dp,
    bottom: Dp = 14.dp,
    includeHeader: Boolean = true,
): PaddingValues {
    val navInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val header = if (includeHeader) LocalSpectraHeaderHeight.current else 0.dp
    return PaddingValues(start = horizontal, top = top + header, end = horizontal, bottom = bottom + SpectraNavBarInset + navInset)
}
