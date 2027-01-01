// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.m3e

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import app.spectra.tweaker.ui.m3e.TrText as Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// Illustration colours (fixed artwork, not theme colours).
private val SkyTop = Color(0xFF2B2F45)
private val SkyMid = Color(0xFF8A5A3C)
private val Ground = Color(0xFF2A1D16)
private val Mountain = Color(0xFF3A2C2A)
private val Rock = Color(0xFF6B4A32)
private val Peach = Color(0xFFFFC9B0)
private val AodBlack = Color(0xFF000000)
private val AodWhite = Color(0xFFFFFFFF)

/** Phone preview for the AOD style picker: full-screen wallpaper AOD vs partial (black) AOD. */
@Composable
fun OplusAodPreview(
    fullScreen: Boolean,
    selected: Boolean,
    selectedColor: Color,
    modifier: Modifier = Modifier,
) {
    val ink = if (fullScreen) Peach else AodWhite
    Box(modifier.fillMaxWidth().aspectRatio(0.46f).clip(RoundedCornerShape(26.dp))) {
        Canvas(Modifier.matchParentSize()) {
            val w = size.width
            val h = size.height
            if (fullScreen) {
                drawRect(Brush.verticalGradient(listOf(SkyTop, SkyMid, Ground), startY = 0f, endY = h))
                val mt = Path().apply {
                    moveTo(0f, h * 0.50f); lineTo(w * 0.30f, h * 0.42f); lineTo(w * 0.62f, h * 0.52f)
                    lineTo(w, h * 0.40f); lineTo(w, h * 0.62f); lineTo(0f, h * 0.62f); close()
                }
                drawPath(mt, Mountain)
                val rock = Path().apply {
                    moveTo(w * 0.30f, h * 0.76f); lineTo(w * 0.55f, h * 0.70f); lineTo(w, h * 0.74f)
                    lineTo(w, h); lineTo(0f, h); lineTo(0f, h * 0.88f); close()
                }
                drawPath(rock, Rock)
            } else {
                drawRect(AodBlack)
            }
            // Quote artwork stand-in: three stacked bars
            val topY = h * 0.18f
            val bar = Size(w * 0.46f, h * 0.035f)
            val x = if (fullScreen) w * 0.22f else w * 0.27f
            drawRoundRect(ink, Offset(x + w * 0.05f, topY), Size(bar.width * 0.5f, bar.height), CornerRadius(8f))
            drawRoundRect(ink, Offset(x + w * 0.02f, topY + h * 0.05f), Size(bar.width * 0.85f, bar.height), CornerRadius(8f))
            drawRoundRect(ink, Offset(x, topY + h * 0.10f), Size(bar.width, bar.height * 1.2f), CornerRadius(8f))
            if (selected) {
                drawRoundRect(
                    selectedColor, Offset.Zero, size, CornerRadius(26.dp.toPx()),
                    style = Stroke(width = 3.dp.toPx()),
                )
            }
        }
        val clockModifier = if (fullScreen) {
            Modifier.align(Alignment.CenterStart).padding(start = 14.dp, top = 40.dp)
        } else {
            Modifier.align(Alignment.TopCenter).padding(top = 98.dp)
        }
        androidx.compose.foundation.layout.Column(
            clockModifier,
            horizontalAlignment = if (fullScreen) Alignment.Start else Alignment.CenterHorizontally,
        ) {
            Text("Tue, 1 Dec · 22°", color = ink, fontSize = 8.sp)
            Text("12:23", color = ink, fontSize = 26.sp, fontWeight = FontWeight.Bold)
        }
    }
}
