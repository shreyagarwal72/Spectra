// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.m3e

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Shapes
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * Clean-room Satin surfaces: airy layered containers, crisp hairline contrast, and smooth corners.
 * Zero third-party OEM icons, images, or resources are bundled.
 */
internal fun ColorScheme.asSatin(dark: Boolean, amoled: Boolean, keepAccent: Boolean): ColorScheme {
    val page = if (!dark) Color(0xFFF5F6F8) else if (amoled) Color.Black else Color(0xFF0D0E10)
    val card = if (!dark) Color.White else if (amoled) Color(0xFF141518) else Color(0xFF1B1C20)
    val raised = if (!dark) Color(0xFFECEEF2) else Color(0xFF25272C)
    val outlineSubtle = if (!dark) Color(0xFFE0E3E8) else Color(0xFF2F3138)
    val accent = if (keepAccent) primary else if (dark) Color(0xFF5B8DEF) else Color(0xFF2563EB)
    return copy(
        primary = accent,
        onPrimary = if (keepAccent) onPrimary else Color.White,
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

internal val SatinShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)
