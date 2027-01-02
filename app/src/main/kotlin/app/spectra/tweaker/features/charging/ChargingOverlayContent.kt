// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.charging
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.Animatable
import app.spectra.tweaker.ui.m3e.SpectraIcons

import android.graphics.Matrix
import android.graphics.RectF
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import app.spectra.tweaker.ui.m3e.TrText as Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.graphics.shapes.Morph
import androidx.graphics.shapes.toPath
import app.spectra.tweaker.ui.m3e.PetalMaterialShapes
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

private const val TWO_PI = (2.0 * Math.PI).toFloat()
private const val HALF_PI = (Math.PI / 2.0).toFloat()

/**
 * The one renderer for every charging style. The in-app preview and the real overlay both call this,
 * so what you see in Spectra is what appears when the charger connects.
 *
 * Full-screen styles fill the space they are given and size everything from the smaller side, so they
 * also work inside the small preview box. The compact [ChargingStyle.PILL] wraps its content.
 */
@Composable
fun ChargingOverlayContent(
    style: ChargingStyle,
    accent: Color,
    state: ChargingUiState,
    showPercent: Boolean,
    showInfo: Boolean,
    modifier: Modifier = Modifier,
) {
    when (style) {
        ChargingStyle.PIXEL_RIPPLE -> PixelRippleStyle(accent, state, showPercent, showInfo, modifier)
        ChargingStyle.LOADER_RING -> LoaderRingStyle(accent, state, showPercent, showInfo, modifier)
        ChargingStyle.MORPH_ORBIT -> MorphOrbitStyle(accent, state, showPercent, showInfo, modifier)
        ChargingStyle.LIQUID -> LiquidStyle(accent, state, showPercent, showInfo, modifier)
        ChargingStyle.BLOOM -> BloomStyle(accent, state, showPercent, showInfo, modifier)
        ChargingStyle.PILL -> PillStyle(accent, state, showPercent, modifier)
        ChargingStyle.MINIMAL -> MinimalStyle(accent, state, showPercent, showInfo, modifier)
    }
}

/**
 * Android 17 Pixel WiredChargingRipple: luminous sparkle ripple expanding upward from the USB-C
 * port at (0.5f, 1.0f), paired with a centered M3E percentage + speed pill.
 */
@Composable
private fun PixelRippleStyle(
    accent: Color,
    state: ChargingUiState,
    showPercent: Boolean,
    showInfo: Boolean,
    modifier: Modifier,
) {
    val level by rememberAnimatedLevel(state.level)
    val rippleProgress = remember { androidx.compose.animation.core.Animatable(0f) }
    LaunchedEffect(Unit) {
        rippleProgress.snapTo(0f)
        rippleProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 1500, easing = FastOutSlowInEasing),
        )
    }
    val pulse by rememberLoop(2400)

    BoxWithConstraints(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val unit = minOf(maxWidth, maxHeight)
        Canvas(modifier = Modifier.fillMaxSize()) {
            val origin = Offset(size.width * 0.5f, size.height)
            val maxR = kotlin.math.hypot(size.width * 0.5f, size.height) * 1.15f
            val p = rippleProgress.value
            // Primary Pixel ripple wavefront
            if (p < 0.99f) {
                val r = maxR * p
                val alpha = (1f - p).coerceIn(0f, 1f) * 0.65f
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.Transparent,
                            accent.copy(alpha = alpha * 0.35f),
                            accent.copy(alpha = alpha),
                            Color.Transparent,
                        ),
                        center = origin,
                        radius = r.coerceAtLeast(1f),
                    ),
                    radius = r,
                    center = origin,
                )
                // Sparkle particles riding the expanding wavefront
                val count = 28
                for (i in 0 until count) {
                    val angle = Math.PI + (Math.PI * i / (count - 1))
                    val jitter = 1f - 0.12f * ((i * 7) % 5) / 4f
                    val sr = r * jitter
                    val sx = origin.x + (sr * cos(angle)).toFloat()
                    val sy = origin.y + (sr * sin(angle)).toFloat()
                    val sparkSize = (2.5f + (i % 3) * 1.5f) * (1f - p * 0.6f)
                    drawCircle(
                        color = Color.White.copy(alpha = alpha * 0.9f),
                        radius = sparkSize.coerceAtLeast(0.5f),
                        center = Offset(sx, sy),
                    )
                }
            }
            // Soft ambient port glow while charging
            val glowAlpha = 0.14f + 0.08f * sin(pulse * TWO_PI)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(accent.copy(alpha = glowAlpha), Color.Transparent),
                    center = origin,
                    radius = size.minDimension * 0.55f,
                ),
                radius = size.minDimension * 0.55f,
                center = origin,
            )
        }
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(unit * 0.24f)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = SpectraIcons.Bolt,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(unit * 0.13f),
                )
            }
            if (showPercent) {
                Pct(level.roundToInt(), unit, Color.White, FontWeight.Bold, scale = 0.28f)
            }
            if (showInfo) {
                val wattsText = if (state.watts > 0f) String.format(java.util.Locale.US, "%.1fW", state.watts) else null
                val info = listOfNotNull(
                    state.speedLabel.takeIf { it.isNotBlank() },
                    wattsText,
                ).joinToString(" · ")
                if (info.isNotBlank()) {
                    Text(
                        text = info,
                        color = Color.White.copy(alpha = 0.85f),
                        fontSize = (unit.value * 0.048f).sp,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
        }
    }
}

// Shared helpers

/** Counts up from 0 to [level] when the overlay appears, then follows live changes. */
@Composable
private fun rememberAnimatedLevel(level: Int): State<Float> {
    var target by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(level) { target = level.toFloat() }
    return animateFloatAsState(
        targetValue = target,
        animationSpec = tween(durationMillis = 1100, easing = FastOutSlowInEasing),
        label = "chargingLevel",
    )
}

/** Continuous 0..2π phase. Faster chargers get a shorter period, so waves move quicker. */
@Composable
private fun rememberPhase(speed: Float, baseMs: Int = 3600, fastestMs: Int = 1500): State<Float> {
    val ms = (baseMs - (baseMs - fastestMs) * speed.coerceIn(0f, 1f)).toInt().coerceAtLeast(400)
    val transition = rememberInfiniteTransition(label = "chargingPhase")
    return transition.animateFloat(
        initialValue = 0f,
        targetValue = TWO_PI,
        animationSpec = infiniteRepeatable(tween(ms, easing = LinearEasing)),
        label = "phase",
    )
}

/** Linear 0..1 loop. */
@Composable
private fun rememberLoop(ms: Int): State<Float> {
    val transition = rememberInfiniteTransition(label = "chargingLoop")
    return transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(ms, easing = LinearEasing)),
        label = "loop",
    )
}

/** Eased 0..1 back-and-forth. */
@Composable
private fun rememberPulse(ms: Int): State<Float> {
    val transition = rememberInfiniteTransition(label = "chargingPulse")
    return transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(ms, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "pulse",
    )
}

/** 0 and 1 in turn, springing to each and then resting, for M3E shape morphs. */
@Composable
private fun rememberSpringMorph(stepMs: Int): State<Float> {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(stepMs) {
        var target = 1f
        while (true) {
            launch { progress.animateTo(target, spring(dampingRatio = 0.6f, stiffness = 200f)) }
            delay(stepMs.toLong())
            target = 1f - target
        }
    }
    return progress.asState()
}

private fun boltPath(cx: Float, cy: Float, s: Float): Path = Path().apply {
    moveTo(cx + s * 0.35f, cy - s)
    lineTo(cx - s * 0.10f, cy - s * 0.05f)
    lineTo(cx + s * 0.12f, cy - s * 0.05f)
    lineTo(cx - s * 0.35f, cy + s)
    lineTo(cx + s * 0.10f, cy + s * 0.05f)
    lineTo(cx - s * 0.12f, cy + s * 0.05f)
    close()
}

/** An arc whose radius ripples like a wave: the Material 3 Expressive "wavy" progress look. */
private fun wavyArc(
    cx: Float, cy: Float, r: Float,
    startRad: Float, sweepRad: Float,
    amp: Float, waves: Int, phase: Float,
): Path {
    val path = Path()
    val steps = max(2, (sweepRad / (TWO_PI / 180f)).toInt())
    for (i in 0..steps) {
        val a = startRad + sweepRad * i / steps
        val rr = r + amp * sin(waves * a + phase)
        val x = cx + rr * cos(a)
        val y = cy + rr * sin(a)
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    return path
}

/** A morph scaled to [radius], centred on (cx, cy) and rotated; recentred each frame from its own bounds. */
private fun morphPath(morph: Morph, progress: Float, cx: Float, cy: Float, radius: Float, rotateDeg: Float): Path {
    val ap = morph.toPath(progress)
    val b = RectF()
    ap.computeBounds(b, true)
    val maxDim = max(b.width(), b.height()).coerceAtLeast(1e-4f)
    val scale = (radius * 2f) / maxDim
    val m = Matrix()
    m.postTranslate(-b.centerX(), -b.centerY())
    m.postScale(scale, scale)
    m.postRotate(rotateDeg)
    m.postTranslate(cx, cy)
    ap.transform(m)
    return ap.asComposePath()
}

@Composable
private fun Pct(value: Int, unit: Dp, color: Color, weight: FontWeight, scale: Float = 0.30f) {
    val size = (unit.value * scale).sp
    Row(verticalAlignment = Alignment.Top) {
        Text(
            text = "$value",
            color = color,
            fontSize = size,
            fontWeight = weight,
            lineHeight = size,
        )
        Text(
            text = "%",
            color = color.copy(alpha = 0.75f),
            fontSize = size * 0.38f,
            fontWeight = weight,
            modifier = Modifier.padding(top = (unit.value * scale * 0.14f).dp),
        )
    }
}

/** Percentage when enabled, otherwise a big bolt. */
@Composable
private fun Readout(
    showPercent: Boolean,
    value: Int,
    unit: Dp,
    color: Color,
    accent: Color,
    weight: FontWeight,
    scale: Float = 0.30f,
) {
    if (showPercent) {
        Pct(value, unit, color, weight, scale)
    } else {
        Icon(
            imageVector = SpectraIcons.Bolt,
            contentDescription = null,
            tint = accent,
            modifier = Modifier.size(unit * 0.24f),
        )
    }
}

@Composable
private fun InfoChips(state: ChargingUiState, accent: Color, modifier: Modifier = Modifier) {
    val items = listOfNotNull(state.speedLabel, state.wattsLabel, state.timeLabel, state.tempLabel)
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        items.chunked(2).forEach { rowItems ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                rowItems.forEach { label ->
                    Text(
                        text = label,
                        color = Color.White.copy(alpha = 0.92f),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier
                            .background(accent.copy(alpha = 0.20f), CircleShape)
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
            }
        }
    }
}

// M3E loader ring: official wavy circular progress, scalloped bolt badge, grouped stat tiles

private fun tileShape(index: Int, count: Int): RoundedCornerShape {
    val outer = 28.dp
    val inner = 8.dp
    return when {
        count == 1 -> RoundedCornerShape(outer)
        index == 0 -> RoundedCornerShape(topStart = outer, bottomStart = outer, topEnd = inner, bottomEnd = inner)
        index == count - 1 -> RoundedCornerShape(topStart = inner, bottomStart = inner, topEnd = outer, bottomEnd = outer)
        else -> RoundedCornerShape(inner)
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun LoaderRingStyle(accent: Color, state: ChargingUiState, showPercent: Boolean, showInfo: Boolean, modifier: Modifier) {
    val level = rememberAnimatedLevel(state.level)
    val spin = rememberLoop(14000)
    val density = LocalDensity.current
    // Tonal roles derived from the accent so the preview and the overlay always match.
    val container = lerp(accent, Color.Black, 0.62f)
    val tile = lerp(accent, Color.Black, 0.80f)
    val onTile = lerp(accent, Color.White, 0.85f)

    BoxWithConstraints(modifier.fillMaxSize().background(Color.Black)) {
        val ring = minOf(maxWidth * 0.72f, maxHeight * 0.46f)
        Canvas(Modifier.fillMaxSize()) {
            val c = Offset(size.width / 2f, size.height * 0.46f)
            val rad = min(size.width, size.height) * 0.75f
            drawCircle(
                brush = Brush.radialGradient(listOf(accent.copy(alpha = 0.16f), Color.Transparent), center = c, radius = rad),
                radius = rad,
                center = c,
            )
        }
        Column(
            Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Row(
                Modifier.background(container, CircleShape).padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(SpectraIcons.Bolt, null, tint = accent, modifier = Modifier.size(16.dp))
                Text(state.speedLabel, color = onTile, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            }

            Box(Modifier.padding(vertical = 20.dp).size(ring), contentAlignment = Alignment.Center) {
                val strokePx = with(density) { (ring.value * 0.045f).dp.toPx() }
                CircularWavyProgressIndicator(
                    progress = { (level.value / 100f).coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxSize(),
                    color = accent,
                    trackColor = container,
                    stroke = Stroke(width = strokePx, cap = StrokeCap.Round),
                    trackStroke = Stroke(width = strokePx, cap = StrokeCap.Round),
                    wavelength = (ring.value * 0.16f).dp,
                    waveSpeed = (14f + 40f * state.speed).dp,
                )
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Readout(showPercent, level.value.roundToInt(), ring, Color.White, accent, FontWeight.Medium, 0.28f)
                    val badge = ring * 0.14f
                    Box(Modifier.padding(top = 8.dp).size(badge), contentAlignment = Alignment.Center) {
                        Box(
                            Modifier
                                .fillMaxSize()
                                .graphicsLayer { rotationZ = spin.value * 360f }
                                .clip(PetalMaterialShapes.Cookie9Sided.toShape())
                                .background(container),
                        )
                        Icon(SpectraIcons.Bolt, null, tint = accent, modifier = Modifier.size(badge * 0.55f))
                    }
                }
            }

            val stats = listOfNotNull(
                state.wattsLabel?.let { "Power" to it },
                state.timeShort?.let { "Time left" to it },
                state.tempLabel?.let { "Temperature" to it },
            )
            if (showInfo && stats.isNotEmpty()) {
                Row(
                    Modifier.widthIn(max = 420.dp).fillMaxWidth().padding(horizontal = 24.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    stats.forEachIndexed { i, (label, value) ->
                        Column(
                            Modifier
                                .weight(1f)
                                .background(tile, tileShape(i, stats.size))
                                .padding(vertical = 14.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(value, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                            Text(label, color = onTile.copy(alpha = 0.7f), fontSize = 11.sp)
                        }
                    }
                }
            }
        }
    }
}

// Morph Orbit

@Composable
private fun MorphOrbitStyle(accent: Color, state: ChargingUiState, showPercent: Boolean, showInfo: Boolean, modifier: Modifier) {
    val level = rememberAnimatedLevel(state.level)
    val phase = rememberPhase(state.speed, 4200, 1800)
    val morphT = rememberSpringMorph(1300)
    val spin = rememberLoop(24000)
    val morph = remember {
        Morph(PetalMaterialShapes.Cookie9Sided.polygon, PetalMaterialShapes.Flower.polygon)
    }
    BoxWithConstraints(modifier.fillMaxSize().background(Color.Black)) {
        val unit = minOf(maxWidth, maxHeight)
        Box(Modifier.align(BiasAlignment(0f, -0.12f)).size(unit * 0.86f), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                val c = Offset(size.width / 2f, size.height / 2f)
                val ringStroke = size.minDimension * 0.04f
                val ringR = size.minDimension / 2f - ringStroke * 2f
                val rot = spin.value * 360f

                drawPath(
                    morphPath(morph, morphT.value, c.x, c.y, ringR * 0.86f, rot),
                    color = accent.copy(alpha = 0.18f),
                )
                drawPath(
                    morphPath(morph, 1f - morphT.value, c.x, c.y, ringR * 0.64f, -rot * 1.4f),
                    color = accent.copy(alpha = 0.34f),
                )

                drawCircle(accent.copy(alpha = 0.14f), ringR, c, style = Stroke(ringStroke))
                val sweep = TWO_PI * (level.value / 100f).coerceIn(0.001f, 1f)
                drawPath(
                    wavyArc(c.x, c.y, ringR, -HALF_PI, sweep, ringStroke * (0.25f + 0.3f * state.speed), 12, -phase.value),
                    accent,
                    style = Stroke(ringStroke, cap = StrokeCap.Round, join = StrokeJoin.Round),
                )
                // Bolt marker riding the end of the ring.
                val endA = -HALF_PI + sweep
                val m = Offset(c.x + ringR * cos(endA), c.y + ringR * sin(endA))
                drawCircle(accent, ringStroke * 1.15f, m)
                drawPath(boltPath(m.x, m.y, ringStroke * 0.8f), Color.Black.copy(alpha = 0.85f))
            }
            Readout(showPercent, level.value.roundToInt(), unit, Color.White, accent, FontWeight.Bold, 0.20f)
        }
        if (showInfo) {
            InfoChips(state, accent, Modifier.align(Alignment.BottomCenter).padding(bottom = unit * 0.08f))
        }
    }
}

// Liquid fill

private fun liquidPath(w: Float, h: Float, level: Float, phase: Float, amp: Float, offset: Float): Path {
    val top = h * (1f - (level / 100f).coerceIn(0f, 1f))
    val path = Path()
    path.moveTo(0f, h)
    val step = max(8f, w / 60f)
    var x = 0f
    path.lineTo(0f, top + amp * sin(phase + offset))
    while (x <= w) {
        path.lineTo(x, top + amp * sin(x / w * TWO_PI * 1.6f + phase + offset))
        x += step
    }
    path.lineTo(w, top + amp * sin(TWO_PI * 1.6f + phase + offset))
    path.lineTo(w, h)
    path.close()
    return path
}

@Composable
private fun LiquidStyle(accent: Color, state: ChargingUiState, showPercent: Boolean, showInfo: Boolean, modifier: Modifier) {
    val level = rememberAnimatedLevel(state.level)
    val phase = rememberPhase(state.speed, 3400, 1400)
    val bubbles = rememberLoop(9000)
    val seeds = remember { List(9) { i -> Triple((i * 0.113f + 0.07f) % 1f, 0.55f + (i % 4) * 0.18f, 3f + (i % 3) * 2f) } }
    val onLiquid = if (accent.luminance() > 0.4f) Color.Black else Color.White

    BoxWithConstraints(modifier.fillMaxSize().background(Color.Black)) {
        val unit = minOf(maxWidth, maxHeight)
        Canvas(Modifier.fillMaxSize()) {
            val amp = size.height * 0.012f * (0.6f + 0.8f * state.speed)
            drawPath(liquidPath(size.width, size.height, level.value, phase.value, amp, 1.7f), accent.copy(alpha = 0.35f))
            val front = liquidPath(size.width, size.height, level.value, phase.value, amp, 0f)
            drawPath(front, accent.copy(alpha = 0.88f))
            val top = size.height * (1f - level.value / 100f)
            seeds.forEach { (fx, spd, r) ->
                val t = (bubbles.value * spd + fx) % 1f
                val y = size.height - t * (size.height - top)
                if (y > top + r.dp.toPx()) {
                    drawCircle(
                        color = Color.White.copy(alpha = 0.22f * (1f - t)),
                        radius = r.dp.toPx(),
                        center = Offset(size.width * fx + amp * sin(t * TWO_PI), y),
                    )
                }
            }
        }
        Box(Modifier.align(BiasAlignment(0f, -0.2f))) {
            Readout(showPercent, level.value.roundToInt(), unit, Color.White, accent, FontWeight.Light, 0.30f)
        }
        // The same readout again, in a dark colour and clipped to the liquid, so it inverts at the waterline.
        Box(
            Modifier.fillMaxSize().drawWithContent {
                val amp = size.height * 0.012f * (0.6f + 0.8f * state.speed)
                clipPath(liquidPath(size.width, size.height, level.value, phase.value, amp, 0f)) {
                    this@drawWithContent.drawContent()
                }
            },
        ) {
            Box(Modifier.align(BiasAlignment(0f, -0.2f))) {
                Readout(showPercent, level.value.roundToInt(), unit, onLiquid, onLiquid, FontWeight.Light, 0.30f)
            }
        }
        if (showInfo) {
            InfoChips(state, accent, Modifier.align(Alignment.BottomCenter).padding(bottom = unit * 0.08f))
        }
    }
}

// Bloom

@Composable
private fun BloomStyle(accent: Color, state: ChargingUiState, showPercent: Boolean, showInfo: Boolean, modifier: Modifier) {
    val level = rememberAnimatedLevel(state.level)
    val drift = rememberPhase(state.speed, 9000, 4500)
    val morphT = rememberSpringMorph(1600)
    val morphs = remember {
        listOf(
            Morph(PetalMaterialShapes.Clover4Leaf.polygon, PetalMaterialShapes.Flower.polygon),
            Morph(PetalMaterialShapes.Sunny.polygon, PetalMaterialShapes.Cookie9Sided.polygon),
            Morph(PetalMaterialShapes.SoftBurst.polygon, PetalMaterialShapes.Gem.polygon),
        )
    }
    BoxWithConstraints(modifier.fillMaxSize().background(Color.Black)) {
        val unit = minOf(maxWidth, maxHeight)
        Canvas(Modifier.fillMaxSize()) {
            val spots = listOf(
                Triple(0.15f, 0.12f, 0.55f),
                Triple(0.88f, 0.55f, 0.62f),
                Triple(0.25f, 0.92f, 0.50f),
            )
            spots.forEachIndexed { i, (fx, fy, fr) ->
                val d = spotPhase(drift.value, i)
                val cx = size.width * fx + size.minDimension * 0.04f * sin(d)
                val cy = size.height * fy + size.minDimension * 0.04f * cos(d)
                val radius = size.minDimension * fr
                val t = if (i % 2 == 0) morphT.value else 1f - morphT.value
                drawPath(
                    morphPath(morphs[i], t, cx, cy, radius, d * 20f),
                    brush = Brush.radialGradient(
                        listOf(accent.copy(alpha = 0.42f), accent.copy(alpha = 0.14f), Color.Transparent),
                        center = Offset(cx, cy), radius = radius * 1.1f,
                    ),
                )
            }
        }
        Column(
            Modifier.align(BiasAlignment(0f, -0.1f)),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Readout(showPercent, level.value.roundToInt(), unit, Color.White, accent, FontWeight.ExtraBold, 0.27f)
            Text(
                text = state.speedLabel,
                color = Color.White.copy(alpha = 0.8f),
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium,
            )
        }
        if (showInfo) {
            InfoChips(state, accent, Modifier.align(Alignment.BottomCenter).padding(bottom = unit * 0.10f))
        }
    }
}

private fun spotPhase(base: Float, index: Int): Float = base + index * 2.1f

// Pill

@Composable
private fun PillStyle(accent: Color, state: ChargingUiState, showPercent: Boolean, modifier: Modifier) {
    val level = rememberAnimatedLevel(state.level)
    val onAccent = if (accent.luminance() > 0.45f) Color.Black else Color.White
    Row(
        modifier = modifier
            .background(MaterialTheme.colorScheme.surfaceContainerHighest, CircleShape)
            .padding(start = 8.dp, end = 18.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(Modifier.size(40.dp).background(accent, CircleShape), contentAlignment = Alignment.Center) {
            Icon(SpectraIcons.Bolt, null, tint = onAccent, modifier = Modifier.size(24.dp))
        }
        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (showPercent) {
                    Text(
                        "${level.value.roundToInt()}%",
                        color = MaterialTheme.colorScheme.onSurface,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Text(
                    state.speedLabel,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 13.sp,
                )
            }
            Box(Modifier.width(120.dp).height(5.dp).clip(CircleShape).background(accent.copy(alpha = 0.25f))) {
                Box(
                    Modifier
                        .fillMaxHeight()
                        .fillMaxWidth((level.value / 100f).coerceIn(0.02f, 1f))
                        .background(accent, CircleShape),
                )
            }
        }
    }
}

// Minimal

@Composable
private fun MinimalStyle(accent: Color, state: ChargingUiState, showPercent: Boolean, showInfo: Boolean, modifier: Modifier) {
    val level = rememberAnimatedLevel(state.level)
    BoxWithConstraints(modifier.fillMaxSize().background(Color.Black)) {
        val unit = minOf(maxWidth, maxHeight)
        Column(
            Modifier.align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(SpectraIcons.Bolt, null, tint = accent, modifier = Modifier.size(22.dp))
            if (showPercent) {
                Pct(level.value.roundToInt(), unit, Color.White, FontWeight.Light, 0.16f)
            }
            Text(state.speedLabel, color = Color.White.copy(alpha = 0.6f), fontSize = 13.sp)
            if (showInfo) {
                Text(
                    listOfNotNull(state.wattsLabel, state.timeLabel).joinToString("  •  "),
                    color = Color.White.copy(alpha = 0.5f),
                    fontSize = 12.sp,
                )
            }
        }
        Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(3.dp).background(accent.copy(alpha = 0.18f))) {
            Box(
                Modifier
                    .fillMaxHeight()
                    .fillMaxWidth((level.value / 100f).coerceIn(0.01f, 1f))
                    .background(accent),
            )
        }
    }
}
