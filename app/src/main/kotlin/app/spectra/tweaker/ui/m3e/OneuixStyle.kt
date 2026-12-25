// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.m3e

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Shapes
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * Oneuix surfaces based on Oneuix's Apache-2.0 color tokens (https://github.com/Koch2333/Oneuix).
 * No proprietary fonts, icons, or resources are bundled.
 */
internal fun ColorScheme.asOneuix(dark: Boolean, amoled: Boolean, keepAccent: Boolean): ColorScheme {
    val page = if (!dark) Color(0xFFF1F1F3) else if (amoled) Color.Black else Color(0xFF010102)
    val card = if (!dark) Color(0xFFFCFCFF) else Color(0xFF17171A)
    val raised = if (!dark) Color(0xFFE4E4E7) else Color(0xFF2D2D30)
    val outlineSubtle = if (!dark) Color(0xFFE4E4E7) else Color(0xFF3A3A3D)
    val accent = if (keepAccent) primary else if (dark) Color(0xFF81B9FF) else Color(0xFF0065CB)
    return copy(
        primary = accent,
        onPrimary = if (keepAccent) onPrimary else if (dark) Color(0xFF002F60) else Color.White,
        background = page,
        surface = page,
        surfaceContainerLowest = page,
        surfaceContainerLow = card,
        surfaceContainer = card,
        surfaceContainerHigh = card,
        surfaceContainerHighest = raised,
        outlineVariant = outlineSubtle,
    )
}

internal val OneuixShapes = Shapes(
    extraSmall = RoundedCornerShape(12.dp),
    small = RoundedCornerShape(18.dp),
    medium = RoundedCornerShape(26.dp),
    large = RoundedCornerShape(26.dp),
    extraLarge = RoundedCornerShape(30.dp),
)
