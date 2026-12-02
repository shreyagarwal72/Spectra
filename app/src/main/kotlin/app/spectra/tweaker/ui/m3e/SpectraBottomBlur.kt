// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.m3e

import android.content.Context
import android.os.Build
import android.os.PowerManager
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * In-app Gaussian blur + soft [scrim] gradient for the bottom navigation bar, sheets, and
 * floating surfaces. Works independently of OS-level window blur on Android 12+.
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
    if (!enabled || powerSave || height <= 0.dp) {
        return@composed this
    }
    val heightPx = with(density) { height.toPx() }

    val base = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        this.blur(radius = maxRadius, edgeTreatment = BlurredEdgeTreatment.Rectangle)
    } else {
        this
    }

    base.drawWithContent {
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
