// SPDX-License-Identifier: GPL-3.0-or-later
// Native progressive blur ported from Essentials (ProgressiveBlurModifier.kt, MIT, sameerasw.com).
package app.spectra.tweaker.ui.m3e

import android.content.Context
import android.os.PowerManager
import androidx.compose.runtime.Composable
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
 * Real progressive Gaussian blur on the bottom [height] of the element (0 at the top of the strip,
 * [maxRadius] at the very bottom), plus a soft [scrim] gradient on top of it. This is the same
 * native gradient blur Essentials uses behind its floating toolbar. The old version only drew the
 * scrim and never blurred anything.
 *
 * Apply it to the page content, NOT to the nav bar, so only what scrolls behind the bar is blurred.
 */
fun Modifier.spectraBottomBlur(
    enabled: Boolean,
    height: Dp,
    maxRadius: Dp = 15.dp,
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

    val blurModifier = if (maxRadius > 0.dp) {
        Modifier.blur {
            edgeTreatment = BlurredEdgeTreatment.Rectangle
            val sizeHeightPx = size.height.toPx()
            blurRadiusSpec = if (sizeHeightPx > 0f) {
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
    } else {
        Modifier
    }

    this
        .then(blurModifier)
        .drawWithContent {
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

/** True when the phone is in battery saver, where Spectra skips all real blur. */
@Composable
fun rememberSpectraPowerSave(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        (context.getSystemService(Context.POWER_SERVICE) as? PowerManager)?.isPowerSaveMode == true
    }
}

/**
 * Mirror of [spectraBottomBlur] for the top edge: strongest blur at the very top of the element,
 * fading to none after [height]. Apply it to the page content only (not the header), so the content
 * that scrolls under the translucent header is blurred and the header itself stays sharp.
 */
fun Modifier.spectraTopBlur(
    enabled: Boolean,
    height: Dp,
    maxRadius: Dp = 12.dp,
): Modifier = composed {
    val density = LocalDensity.current
    val powerSave = rememberSpectraPowerSave()
    if (!enabled || powerSave || height <= 0.dp || maxRadius <= 0.dp) {
        return@composed this
    }
    val heightPx = with(density) { height.toPx() }
    this.then(
        Modifier.blur {
            edgeTreatment = BlurredEdgeTreatment.Rectangle
            val sizeHeightPx = size.height.toPx()
            blurRadiusSpec = if (sizeHeightPx > 0f) {
                val fraction = (heightPx / sizeHeightPx).coerceIn(0.01f, 1f)
                BlurRadiusSpec.verticalGradient(
                    listOf(
                        BlurStop(0.0f, maxRadius),
                        BlurStop(fraction, 0.dp),
                        BlurStop(1.0f, 0.dp),
                    ),
                )
            } else {
                BlurRadiusSpec.verticalGradient(startRadius = maxRadius, endRadius = 0.dp)
            }
        },
    )
}
