// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.m3e

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.spectra.tweaker.features.flagship.OplusPreviewStyle

// Mockup artwork: fixed illustration colours (not theme colours) so the preview reads the same in light/dark.
private val BgTop = Color(0xFF2A1458)
private val BgBottom = Color(0xFF6A2F7A)
private val Sun = Color(0xFFE0A24A)
private val PanelOff = Color(0xFF1B1030)
private val Line = Color(0xFFE6E0F0)
private val LineDim = Color(0xFF9A93AE)
private val Accent = Color(0xFF2F7BFF)
private val Orange = Color(0xFFE8782A)
private val BadgeBg = Color(0xB3140A1F)

/** Small illustration of what an Oplus effect does, with an On/Off badge like the system-effects mockups. */
@Composable
fun OplusEffectPreview(
    style: OplusPreviewStyle,
    enabled: Boolean,
    modifier: Modifier = Modifier,
) {
    Box(modifier.fillMaxWidth().aspectRatio(1.7f).clip(RoundedCornerShape(24.dp))) {
        Canvas(Modifier.matchParentSize()) {
            drawBackdrop()
            val glass = style == OplusPreviewStyle.GLASS && enabled
            val panel = if (glass) Color.White.copy(alpha = 0.16f) else PanelOff.copy(alpha = 0.92f)
            val glow = style == OplusPreviewStyle.CONTOUR && enabled
            val w = size.width
            val h = size.height
            val r = h * 0.09f

            // Left card: icon tile, two text lines, three dots
            val lx = w * 0.04f; val ly = h * 0.12f; val lw = w * 0.40f; val lh = h * 0.76f
            shape(panel, glow, Offset(lx, ly), Size(lw, lh), r)
            shape(Line.copy(alpha = 0.85f), false, Offset(lx + lw * 0.10f, ly + lh * 0.10f), Size(lw * 0.18f, lw * 0.18f), r * 0.6f)
            shape(Line, false, Offset(lx + lw * 0.10f, ly + lh * 0.42f), Size(lw * 0.62f, lh * 0.06f), r)
            shape(LineDim, false, Offset(lx + lw * 0.10f, ly + lh * 0.54f), Size(lw * 0.40f, lh * 0.045f), r)
            for (i in 0..2) {
                drawCircle(Line.copy(alpha = 0.9f), lh * 0.035f, Offset(lx + lw * (0.16f + i * 0.34f), ly + lh * 0.88f))
            }

            // Right: two notification pills
            val px = w * 0.48f; val pw = w * 0.48f; val ph = h * 0.26f
            for (i in 0..1) {
                val py = h * (0.10f + i * 0.31f)
                shape(panel, glow, Offset(px, py), Size(pw, ph), ph / 2f)
                drawCircle(if (i == 0) Line else LineDim, ph * 0.32f, Offset(px + ph * 0.55f, py + ph / 2f))
                if (i == 0) drawCircle(Accent, ph * 0.13f, Offset(px + ph * 0.55f, py + ph / 2f))
                shape(Line, false, Offset(px + ph * 1.05f, py + ph * 0.30f), Size(pw * 0.50f, ph * 0.13f), r)
                shape(LineDim, false, Offset(px + ph * 1.05f, py + ph * 0.54f), Size(pw * 0.32f, ph * 0.10f), r)
            }

            // Right bottom: quick-toggle circles, centre one active
            val cy = h * 0.80f
            val small = h * 0.07f
            val big = h * 0.15f
            val xs = listOf(px + pw * 0.14f, px + pw * 0.50f, px + pw * 0.86f)
            xs.forEachIndexed { i, cx ->
                val rad = if (i == 1) big else small * 1.6f
                drawCircle(if (i == 1) Line else panel, rad, Offset(cx, cy))
                if (glow && i != 1) drawCircle(Color.White.copy(alpha = 0.75f), rad, Offset(cx, cy), style = Stroke(w * 0.004f))
                if (i == 1) drawCircle(Orange, big * 0.22f, Offset(cx, cy))
                else drawCircle(Line, small * 0.5f, Offset(cx, cy))
            }
        }
        Text(
            text = if (enabled) "On" else "Off",
            color = Line,
            fontSize = 12.sp,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(10.dp)
                .background(BadgeBg, RoundedCornerShape(50))
                .padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}

private fun DrawScope.drawBackdrop() {
    drawRect(Brush.verticalGradient(listOf(BgTop, BgBottom)))
    drawCircle(Sun.copy(alpha = 0.55f), size.height * 0.22f, Offset(size.width * 0.72f, size.height * 0.55f))
}

private fun DrawScope.shape(color: Color, glow: Boolean, topLeft: Offset, size: Size, radius: Float) {
    drawRoundRect(color, topLeft, size, CornerRadius(radius))
    if (glow) {
        drawRoundRect(
            Color.White.copy(alpha = 0.75f), topLeft, size, CornerRadius(radius),
            style = Stroke(width = this.size.width * 0.004f),
        )
    }
}
