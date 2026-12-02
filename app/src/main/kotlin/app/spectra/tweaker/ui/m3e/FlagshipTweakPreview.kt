// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.m3e

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.spectra.tweaker.features.flagship.FlagshipPreviewKind
import app.spectra.tweaker.features.flagship.OplusPreviewStyle
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

// Illustration colours (fixed artwork, not theme colours).
private val FpTop = Color(0xFF1F2A4A)
private val FpBottom = Color(0xFF3B2A6B)
private val FpInk = Color(0xFFE6E0F0)
private val FpDim = Color(0xFF8E88A6)
private val FpAccent = Color(0xFF5AA0FF)
private val FpWarm = Color(0xFFFFB04A)
private val FpCard = Color(0xFF14102A)
private val FpBadge = Color(0xB3140A1F)

private fun labelFor(kind: FlagshipPreviewKind, on: Boolean): String = when (kind) {
    FlagshipPreviewKind.STACK -> if (on) "Stacked" else "Side by side"
    FlagshipPreviewKind.REFRESH -> if (on) "120 Hz" else "60 Hz"
    FlagshipPreviewKind.BRIGHTNESS -> if (on) "Peak" else "Normal"
    FlagshipPreviewKind.CPU -> if (on) "High" else "Normal"
    FlagshipPreviewKind.WINDOWS -> if (on) "Freeform" else "Full screen"
    FlagshipPreviewKind.VULKAN -> if (on) "Vulkan" else "OpenGL"
    FlagshipPreviewKind.SPEED -> if (on) "0.5×" else "1×"
    FlagshipPreviewKind.MATTE -> if (on) "Matte" else "Stock"
    FlagshipPreviewKind.HORIZON -> if (on) "Edge glow" else "No glow"
    FlagshipPreviewKind.CAPSULE -> if (on) "Glow" else "Plain"
    FlagshipPreviewKind.BLUR -> ""
}

/** Small illustration of what a flagship tweak does, with an On/Off badge. */
@Composable
fun FlagshipTweakPreview(
    kind: FlagshipPreviewKind,
    enabled: Boolean,
    modifier: Modifier = Modifier,
) {
    if (kind == FlagshipPreviewKind.BLUR) {
        OplusEffectPreview(style = OplusPreviewStyle.GLASS, enabled = enabled, modifier = modifier)
        return
    }
    Box(modifier.fillMaxWidth().aspectRatio(1.9f).clip(RoundedCornerShape(24.dp))) {
        Canvas(Modifier.matchParentSize()) {
            drawRect(Brush.verticalGradient(listOf(FpTop, FpBottom)))
            when (kind) {
                FlagshipPreviewKind.STACK -> drawStack(enabled)
                FlagshipPreviewKind.REFRESH -> drawRefresh(enabled)
                FlagshipPreviewKind.BRIGHTNESS -> drawBrightness(enabled)
                FlagshipPreviewKind.CPU -> drawCpu(enabled)
                FlagshipPreviewKind.WINDOWS -> drawWindows(enabled)
                FlagshipPreviewKind.VULKAN -> drawVulkan(enabled)
                FlagshipPreviewKind.SPEED -> drawSpeed(enabled)
                FlagshipPreviewKind.MATTE -> drawMatte(enabled)
                FlagshipPreviewKind.HORIZON -> drawHorizon(enabled)
                FlagshipPreviewKind.CAPSULE -> drawCapsule(enabled)
                FlagshipPreviewKind.BLUR -> Unit
            }
        }
        Text(
            text = labelFor(kind, enabled),
            color = FpInk,
            fontSize = 13.sp,
            modifier = Modifier.align(Alignment.BottomStart).padding(14.dp),
        )
        Text(
            text = if (enabled) "On" else "Off",
            color = FpInk,
            fontSize = 12.sp,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(10.dp)
                .background(FpBadge, RoundedCornerShape(50))
                .padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}

private fun DrawScope.bar(color: Color, x: Float, y: Float, w: Float, h: Float) =
    drawRoundRect(color, Offset(x, y), Size(w, h), CornerRadius(h / 2f))

private fun DrawScope.card(color: Color, x: Float, y: Float, w: Float, h: Float, r: Float) {
    drawRoundRect(color, Offset(x, y), Size(w, h), CornerRadius(r))
    bar(FpInk.copy(alpha = 0.8f), x + w * 0.12f, y + h * 0.16f, w * 0.5f, h * 0.07f)
    bar(FpDim, x + w * 0.12f, y + h * 0.30f, w * 0.32f, h * 0.05f)
}

private fun DrawScope.drawStack(on: Boolean) {
    val w = size.width; val h = size.height
    if (on) {
        for (i in 0..2) {
            card(FpCard.copy(alpha = 0.55f + i * 0.2f), w * (0.30f + i * 0.08f), h * (0.12f + i * 0.07f), w * 0.34f, h * 0.60f, h * 0.07f)
        }
    } else {
        for (i in 0..2) card(FpCard.copy(alpha = 0.9f), w * (0.07f + i * 0.31f), h * 0.18f, w * 0.27f, h * 0.55f, h * 0.07f)
    }
}

private fun DrawScope.drawRefresh(on: Boolean) {
    val w = size.width; val h = size.height
    val steps = if (on) 90 else 12
    val path = Path()
    for (i in 0..steps) {
        val t = i.toFloat() / steps
        val x = w * 0.08f + w * 0.84f * t
        val y = h * 0.45f - sin(t * 2f * PI.toFloat() * 2f) * h * 0.2f
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    drawPath(path, if (on) FpAccent else FpDim, style = Stroke(width = h * 0.035f, cap = StrokeCap.Round))
}

private fun DrawScope.drawBrightness(on: Boolean) {
    val w = size.width; val h = size.height
    val c = Offset(w * 0.28f, h * 0.45f)
    if (on) drawCircle(Brush.radialGradient(listOf(FpWarm.copy(alpha = 0.55f), Color.Transparent), c, h * 0.7f), h * 0.7f, c)
    drawCircle(if (on) FpWarm else FpDim, h * 0.14f, c)
    val rays = if (on) 12 else 8
    val inner = h * 0.2f
    val outer = if (on) h * 0.34f else h * 0.26f
    for (i in 0 until rays) {
        val a = (i * 2.0 * PI / rays).toFloat()
        drawLine(
            if (on) FpWarm else FpDim,
            Offset(c.x + cos(a) * inner, c.y + sin(a) * inner),
            Offset(c.x + cos(a) * outer, c.y + sin(a) * outer),
            strokeWidth = h * 0.025f, cap = StrokeCap.Round,
        )
    }
    val tx = w * 0.58f; val tw = w * 0.34f
    bar(FpCard, tx, h * 0.43f, tw, h * 0.08f)
    bar(if (on) FpWarm else FpDim, tx, h * 0.43f, tw * (if (on) 1f else 0.6f), h * 0.08f)
}

private fun DrawScope.drawCpu(on: Boolean) {
    val w = size.width; val h = size.height
    val d = h * 0.72f
    val tl = Offset(w * 0.5f - d / 2f, h * 0.14f)
    val st = Stroke(width = h * 0.07f, cap = StrokeCap.Round)
    drawArc(FpCard, 135f, 270f, false, tl, Size(d, d), style = st)
    drawArc(if (on) FpAccent else FpDim, 135f, if (on) 270f else 130f, false, tl, Size(d, d), style = st)
}

private fun DrawScope.window(x: Float, y: Float, w: Float, h: Float, fill: Color) {
    val r = h * 0.08f
    drawRoundRect(fill, Offset(x, y), Size(w, h), CornerRadius(r))
    drawRoundRect(FpAccent.copy(alpha = 0.7f), Offset(x, y), Size(w, h * 0.16f), CornerRadius(r))
    for (i in 0..2) drawCircle(FpInk, h * 0.025f, Offset(x + w * (0.07f + i * 0.05f), y + h * 0.08f))
}

private fun DrawScope.drawWindows(on: Boolean) {
    val w = size.width; val h = size.height
    if (on) {
        window(w * 0.06f, h * 0.12f, w * 0.42f, h * 0.55f, FpCard.copy(alpha = 0.9f))
        window(w * 0.32f, h * 0.30f, w * 0.40f, h * 0.55f, FpCard)
        window(w * 0.55f, h * 0.10f, w * 0.38f, h * 0.50f, FpCard.copy(alpha = 0.95f))
    } else {
        window(w * 0.16f, h * 0.10f, w * 0.68f, h * 0.80f, FpCard)
    }
}

private fun DrawScope.drawVulkan(on: Boolean) {
    val w = size.width; val h = size.height
    bar(FpCard, w * 0.1f, h * 0.30f, w * 0.8f, h * 0.10f)
    bar(if (on) FpAccent else FpDim, w * 0.1f, h * 0.30f, w * 0.8f * (if (on) 0.35f else 0.7f), h * 0.10f)
    bar(FpCard, w * 0.1f, h * 0.52f, w * 0.8f, h * 0.10f)
    bar(if (on) FpAccent else FpDim, w * 0.1f, h * 0.52f, w * 0.8f * (if (on) 0.5f else 0.85f), h * 0.10f)
}

private fun DrawScope.drawSpeed(on: Boolean) {
    val w = size.width; val h = size.height
    val x0 = w * 0.1f; val x1 = w * 0.9f; val yTop = h * 0.12f; val yBot = h * 0.68f
    drawLine(FpDim.copy(alpha = 0.5f), Offset(x0, yBot), Offset(x1, yBot), strokeWidth = 2f)
    val path = Path()
    for (i in 0..60) {
        val t = i / 60f
        val v = if (on) 1f - (1f - t).pow(4) else t * t * (3f - 2f * t)
        val x = x0 + (x1 - x0) * t
        val y = yBot - (yBot - yTop) * v
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    drawPath(path, if (on) FpAccent else FpDim, style = Stroke(width = h * 0.035f, cap = StrokeCap.Round))
}

private fun DrawScope.drawMatte(on: Boolean) {
    val w = size.width; val h = size.height
    for (i in 0..1) {
        val y = h * (0.12f + i * 0.34f)
        val fill = if (on) Color.White.copy(alpha = 0.55f) else FpCard.copy(alpha = 0.92f)
        drawRoundRect(fill, Offset(w * 0.1f, y), Size(w * 0.8f, h * 0.28f), CornerRadius(h * 0.08f))
        drawCircle(if (on) FpCard else FpInk, h * 0.065f, Offset(w * 0.18f, y + h * 0.14f))
        bar(if (on) FpCard else FpInk, w * 0.27f, y + h * 0.07f, w * 0.4f, h * 0.045f)
        bar(if (on) FpDim else FpDim, w * 0.27f, y + h * 0.16f, w * 0.26f, h * 0.035f)
    }
}

private fun DrawScope.drawHorizon(on: Boolean) {
    val w = size.width; val h = size.height
    val x = w * 0.30f; val y = h * 0.06f; val pw = w * 0.40f; val ph = h * 0.88f
    drawRoundRect(Color.Black, Offset(x, y), Size(pw, ph), CornerRadius(h * 0.12f))
    if (on) {
        for (i in 3 downTo 1) {
            drawRoundRect(
                FpWarm.copy(alpha = 0.18f * i), Offset(x, y), Size(pw, ph), CornerRadius(h * 0.12f),
                style = Stroke(width = h * 0.03f * i),
            )
        }
    } else {
        drawRoundRect(FpDim, Offset(x, y), Size(pw, ph), CornerRadius(h * 0.12f), style = Stroke(width = 2f))
    }
    bar(FpInk, x + pw * 0.2f, y + ph * 0.35f, pw * 0.6f, ph * 0.06f)
}

private fun DrawScope.drawCapsule(on: Boolean) {
    val w = size.width; val h = size.height
    val pw = w * 0.46f; val ph = h * 0.2f; val x = (w - pw) / 2f; val y = h * 0.3f
    if (on) {
        for (i in 3 downTo 1) {
            drawRoundRect(
                FpAccent.copy(alpha = 0.16f * i), Offset(x, y), Size(pw, ph), CornerRadius(ph / 2f),
                style = Stroke(width = h * 0.03f * i),
            )
        }
    }
    drawRoundRect(Color.Black, Offset(x, y), Size(pw, ph), CornerRadius(ph / 2f))
    drawCircle(FpAccent, ph * 0.22f, Offset(x + ph * 0.55f, y + ph / 2f))
    bar(FpInk, x + ph * 1.0f, y + ph * 0.42f, pw * 0.45f, ph * 0.16f)
}
