// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.m3e

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import app.spectra.tweaker.data.AppPreferences
import app.spectra.tweaker.data.rememberCachedPref
import java.util.Calendar
import kotlin.math.cos
import kotlin.math.sin

/** Winter Spectrum: decorations only, always drawn in colors the caller already uses. */
fun isWinterSpectrumActive(mode: String, today: Calendar = Calendar.getInstance()): Boolean = when (mode) {
    "on" -> true
    "off" -> false
    else -> {
        val month = today.get(Calendar.MONTH)
        val day = today.get(Calendar.DAY_OF_MONTH)
        (month == Calendar.DECEMBER && day >= 20) || (month == Calendar.JANUARY && day <= 2)
    }
}

@Composable
fun rememberWinterSpectrum(): Boolean {
    val mode by rememberCachedPref(AppPreferences.HOLIDAY_THEME, "auto")
    return isWinterSpectrumActive(mode)
}

/** A still six-arm snowflake. */
fun DrawScope.drawSnowflake(center: Offset, radius: Float, color: Color) {
    repeat(3) { i ->
        val angle = Math.PI * i / 3
        val arm = Offset((cos(angle) * radius).toFloat(), (sin(angle) * radius).toFloat())
        drawLine(color, center - arm, center + arm, radius * 0.18f, StrokeCap.Round)
    }
}
