// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.m3e

import android.content.Context
import android.os.Build
import android.os.PowerManager
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Soft bottom gradient scrim so the floating navigation bar stays readable over scrolling content.
 */
fun Modifier.spectraBottomBlur(
    enabled: Boolean,
    height: Dp,
    maxRadius: Dp = 18.dp,
    scrim: Color = Color.Transparent,
): Modifier = composed {
    val context = LocalContext.current
    val density = LocalDensity.current
    val powerSave = remember(context) {
        (context.getSystemService(Context.POWER_SERVICE) as? PowerManager)?.isPowerSaveMode == true
    }
    if (!enabled || powerSave || Build.VERSION.SDK_INT < Build.VERSION_CODES.S || height <= 0.dp) {
        return@composed this
    }
    val heightPx = with(density) { height.toPx() }

    drawWithContent {
        drawContent()
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(Color.Transparent, scrim),
                startY = (size.height - heightPx).coerceAtLeast(0f),
                endY = size.height,
            ),
        )
    }
}
