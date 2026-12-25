// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.glass

import android.os.Build
import androidx.compose.runtime.staticCompositionLocalOf

enum class UiStyle {
    M3E,
    GLASS,
    MIUIX,
    SATIN;

    companion object {
        val glassAvailable: Boolean get() = Build.VERSION.SDK_INT >= 34

        /** Unknown values, and GLASS restored onto an older phone, resolve to M3E. */
        fun resolve(name: String): UiStyle =
            when {
                name == MIUIX.name -> MIUIX
                name == SATIN.name -> SATIN
                glassAvailable && name == GLASS.name -> GLASS
                else -> M3E
            }
    }
}

val LocalUiStyle = staticCompositionLocalOf { UiStyle.M3E }
