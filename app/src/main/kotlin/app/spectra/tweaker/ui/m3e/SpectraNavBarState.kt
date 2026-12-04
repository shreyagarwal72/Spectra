// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.m3e

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.runtime.Composable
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

/** Content padding for lists that scroll under the floating nav bar (Home, Settings). */
@Composable
fun spectraNavBarContentPadding(horizontal: Dp = 16.dp, top: Dp = 14.dp, bottom: Dp = 14.dp): PaddingValues {
    val navInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    return PaddingValues(start = horizontal, top = top, end = horizontal, bottom = bottom + SpectraNavBarInset + navInset)
}
