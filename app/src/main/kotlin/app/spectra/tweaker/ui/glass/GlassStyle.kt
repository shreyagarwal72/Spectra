// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.glass

import android.os.Build
import androidx.compose.runtime.staticCompositionLocalOf

enum class UiStyle {
    M3E,
    MIUIX,
    ONEUIX;

    companion object {
        /** Unknown values (including removed GLASS and SATIN) resolve to M3E. */
        fun resolve(name: String): UiStyle =
            when (name) {
                MIUIX.name -> MIUIX
                ONEUIX.name -> ONEUIX
                else -> M3E
            }
    }
}

val LocalUiStyle = staticCompositionLocalOf { UiStyle.M3E }
