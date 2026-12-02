// SPDX-License-Identifier: GPL-3.0-or-later
// Progressive blur idea ported from Essentials (ProgressiveBlurModifier.kt, MIT, sameerasw.com).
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
import androidx.compose.ui.graphics.blur.BlurRadiusSpec
import androidx.compose.ui.graphics.blur.BlurStop
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Real gaussian blur on the bottom [height] of this element. Blur is 0 above that area and grows to
 * [maxRadius] at the bottom edge. A soft [scrim] gradient is drawn on top so the floating bar stays readable.
 * Does nothing when [enabled] is false, below Android 12, or in battery saver.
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

    val blurModifier = Modifier.blur {
        edgeTreatment = BlurredEdgeTreatment.Rectangle
        val sizeHeightPx = size.height.toPx()
        radius = if (sizeHeightPx > 0f) {
            val fraction = (heightPx / sizeHeightPx).coerceIn(0f, 1f)
            BlurRadiusSpec.verticalGradient(
                listOf(
                    BlurStop(0.0f, 0.dp),
                    BlurStop(1.0f - fraction, 0.dp),
                    BlurStop(1.0f, maxRadius),
                ),
            )
        } else {
            BlurRadiusSpec.verticalGradient(startRadius = 0.dp, endRadius = maxRadius)
        }
    }

    val scrimModifier = Modifier.drawWithContent {
        drawContent()
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(Color.Transparent, scrim),
                startY = size.height - heightPx,
                endY = size.height,
            ),
        )
    }

    this.then(blurModifier).then(scrimModifier)
}
