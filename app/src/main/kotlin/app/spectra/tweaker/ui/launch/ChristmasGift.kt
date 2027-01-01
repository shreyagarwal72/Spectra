// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.launch

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import app.spectra.tweaker.ui.m3e.TrText as Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import app.spectra.tweaker.data.AppPreferences
import app.spectra.tweaker.ui.m3e.ColorStyle
import app.spectra.tweaker.ui.m3e.PetalDialog
import app.spectra.tweaker.ui.m3e.PetalText
import app.spectra.tweaker.ui.m3e.drawSnowflake
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val AuroraFlakes = listOf(Color(0xFF1FAE8B), Color(0xFF3DB8FF), Color(0xFFB36BFF))

/** Aurora is a colour preset, so it can be changed back from Settings at any time. */
suspend fun applyAuroraColours() {
    AppPreferences.set(AppPreferences.DYNAMIC_COLOR, false)
    AppPreferences.set(AppPreferences.CUSTOM_PRIMARY_COLOR, "#1FAE8B")
    AppPreferences.set(AppPreferences.COLOR_STYLE, ColorStyle.VIBRANT.name)
}

@Composable
fun ChristmasGiftDialog(onUseAurora: () -> Unit, onDismiss: () -> Unit) {
    val burst = remember { Animatable(0f) }
    LaunchedEffect(Unit) { burst.animateTo(1f, tween(900, delayMillis = 200)) }
    PetalDialog(
        onDismissRequest = onDismiss,
        title = "Christmas Gift",
        confirmText = "Use Aurora",
        dismissText = "Keep my colours",
        onConfirm = onUseAurora,
    ) {
        Canvas(Modifier.fillMaxWidth().height(96.dp)) {
            val t = burst.value
            repeat(18) { i ->
                val angle = i * 2f * PI.toFloat() / 18f
                val reach = t * (22f + (i % 3) * 14f).dp.toPx()
                drawSnowflake(
                    center + Offset(cos(angle) * reach * 2.2f, sin(angle) * reach),
                    (4f + i % 3 * 2f).dp.toPx(),
                    AuroraFlakes[i % 3],
                )
            }
        }
        Text(
            "From Spectra to you: the new Aurora colours. They are yours to keep, and you can apply them " +
                "any time from Settings.",
            style = PetalText.dialogBody,
        )
    }
}
