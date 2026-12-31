// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.glass.engine

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.spectra.tweaker.ui.glass.LocalUiStyle
import app.spectra.tweaker.ui.glass.UiStyle
import app.spectra.tweaker.ui.glass.rememberGlassQualityPolicy

/**
 * Applies real AGSL liquid glass refraction when [UiStyle.GLASS] is active,
 * Android 14+ is running, a root [GlassScope] is provided, and transparency is
 * not reduced (e.g. power saver). Otherwise returns [this] unchanged so M3E
 * stays completely untouched.
 */
fun Modifier.maybeGlass(
    cornerRadius: Dp = 24.dp,
    tint: Color? = null,
    heightHint: Dp? = null,
    group: GlassGroup? = null,
    scale: Float = 1f,
    mergeRadius: Dp = 0.dp,
): Modifier = composed {
    if (Build.VERSION.SDK_INT < 34) return@composed this
    if (LocalUiStyle.current != UiStyle.GLASS) return@composed this
    val scope = LocalGlassScope.current ?: return@composed this
    val quality = rememberGlassQualityPolicy()
    val scheme = MaterialTheme.colorScheme
    val resolvedTint = tint ?: scheme.surfaceContainerHigh.copy(
        alpha = quality.tintAlpha(0.62f),
    )

    if (quality.reducedTransparency) {
        return@composed this.background(
            color = resolvedTint.copy(alpha = 1f),
            shape = RoundedCornerShape(cornerRadius),
        )
    }

    val appearance = remember(heightHint) {
        if (heightHint != null) GlassAppearance().sizedFor(heightHint) else null
    }
    with(scope) {
        this@composed.glass(
            cornerRadius = cornerRadius,
            tint = resolvedTint,
            group = group,
            scale = scale,
            appearance = appearance,
            mergeRadius = mergeRadius,
        )
    }
}
