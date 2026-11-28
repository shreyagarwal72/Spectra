// SPDX-License-Identifier: GPL-3.0-or-later
package com.coolappstore.spectra.ui.m3e

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.DashboardCustomize
import androidx.compose.material.icons.rounded.DisplaySettings
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import com.coolappstore.spectra.R
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.random.Random

/**
 * Process-level state ensuring the unified Quantum + App Launch splash animation
 * plays once per cold-start without any ripple effect.
 */
object SpectraSplashState {
    @Volatile
    var hasShownThisSession: Boolean = false
}

private data class SpectraQuantumGlyph(
    val iconIndex: Int,
    val toneIndex: Int,
    val xFraction: Float,
    val startFraction: Float,
    val speed: Float,
    val sizeDp: Int,
    val alpha: Float,
)

// Curated system-toolkit, hardware, audio, sensor & M3E icon set for Spectra
private val spectraGlyphIcons = listOf(
    Icons.Rounded.AutoAwesome,
    Icons.Rounded.Bolt,
    Icons.Rounded.Memory,
    Icons.Rounded.BatteryChargingFull,
    Icons.Rounded.Tune,
    Icons.Rounded.Speed,
    Icons.Rounded.TouchApp,
    Icons.Rounded.Vibration,
    Icons.Rounded.GraphicEq,
    Icons.Rounded.Sensors,
    Icons.Rounded.Terminal,
    Icons.Rounded.DashboardCustomize,
    Icons.Rounded.Security,
    Icons.Rounded.DisplaySettings,
    Icons.Rounded.AcUnit,
    Icons.Rounded.Palette,
)

@Composable
fun SpectraQuantumGlyphField(
    modifier: Modifier = Modifier,
    primaryAccent: Color = MaterialTheme.colorScheme.primary,
    secondaryAccent: Color = MaterialTheme.colorScheme.secondary,
    tertiaryAccent: Color = MaterialTheme.colorScheme.tertiary,
    glyphCount: Int = 110,
    columns: Int = 14,
) {
    val painters = spectraGlyphIcons.map { rememberVectorPainter(it) }
    val tones = remember(primaryAccent, secondaryAccent, tertiaryAccent) {
        listOf(primaryAccent, secondaryAccent, tertiaryAccent)
    }

    val infiniteTransition = rememberInfiniteTransition(label = "spectra_quantum_glyphs")
    val progressState = infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 6800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "spectra_glyphs_progress",
    )

    val glyphs = remember(glyphCount, columns) {
        val random = Random(2026)
        List(glyphCount) { index ->
            val column = index % columns
            SpectraQuantumGlyph(
                iconIndex = random.nextInt(spectraGlyphIcons.size),
                toneIndex = random.nextInt(3),
                xFraction = ((column + 0.5f) / columns.toFloat()) + random.nextFloat() * 0.04f - 0.02f,
                startFraction = random.nextFloat() * 1.35f,
                speed = 0.28f + random.nextFloat() * 0.55f,
                sizeDp = 12 + random.nextInt(12),
                alpha = 0.10f + random.nextFloat() * 0.34f,
            )
        }
    }

    val density = LocalDensity.current
    Canvas(modifier = modifier) {
        val progress = progressState.value
        val widthPx = size.width
        val heightPx = size.height
        if (widthPx <= 0f || heightPx <= 0f) return@Canvas

        for (i in glyphs.indices) {
            val glyph = glyphs[i]
            val x = widthPx * glyph.xFraction
            val yProgress = (glyph.startFraction + progress * glyph.speed) % 1.35f
            val y = heightPx * yProgress - heightPx * 0.15f
            val sizePx = with(density) { glyph.sizeDp.dp.toPx() }
            val painter = painters[glyph.iconIndex]
            val tint = tones[glyph.toneIndex]

            translate(left = x, top = y) {
                with(painter) {
                    draw(
                        size = Size(sizePx, sizePx),
                        alpha = glyph.alpha,
                        colorFilter = ColorFilter.tint(tint),
                    )
                }
            }
        }
    }
}

/**
 * Combined Quantum Glyph Stream + Spectra App Launch Animation.
 * Integrates the Material 3 Expressive Flower emblem, spring wordmark reveal,
 * radial ambient glow, and procedural Spectra icon stream into one unified splash.
 */
@Composable
fun SpectraQuantumSplashScreen(
    onFinished: () -> Unit,
    modifier: Modifier = Modifier,
    durationMs: Long = 1550L,
    markSessionShown: Boolean = true,
) {
    val emblemScale = remember { Animatable(0.42f) }
    val emblemSpin = remember { Animatable(-28f) }
    val exitAlpha = remember { Animatable(1f) }
    val exitScale = remember { Animatable(1f) }
    var entered by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        entered = true
        launch {
            emblemScale.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioLowBouncy,
                    stiffness = Spring.StiffnessMediumLow,
                ),
            )
        }
        launch {
            emblemSpin.animateTo(
                targetValue = 0f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessLow,
                ),
            )
        }
        delay(durationMs)
        if (markSessionShown) {
            SpectraSplashState.hasShownThisSession = true
        }
        launch {
            exitScale.animateTo(1.04f, animationSpec = tween(280, easing = FastOutSlowInEasing))
        }
        exitAlpha.animateTo(0f, animationSpec = tween(280, easing = FastOutSlowInEasing))
        onFinished()
    }

    val colorScheme = MaterialTheme.colorScheme
    val accentColor = colorScheme.primary
    val backgroundColor = colorScheme.background
    val isDark = isSystemInDarkTheme() ||
        backgroundColor == Color.Black ||
        (colorScheme.surface.red + colorScheme.surface.green + colorScheme.surface.blue) < 1.5f

    val contentScale by animateFloatAsState(
        targetValue = if (entered) 1f else 0.78f,
        animationSpec = PetalSpring.calm(),
        label = "spectra_splash_scale",
    )
    val titleAlpha by animateFloatAsState(
        targetValue = if (entered) 1f else 0f,
        animationSpec = PetalSpring.calm(),
        label = "spectra_splash_title_alpha",
    )
    val ambientAlpha by animateFloatAsState(
        targetValue = if (entered) 1f else 0f,
        animationSpec = PetalSpring.calm(),
        label = "spectra_splash_ambient_alpha",
    )

    val infiniteTransition = rememberInfiniteTransition(label = "spectra_ambient_pulse")
    val pulseGlow by infiniteTransition.animateFloat(
        initialValue = 0.45f,
        targetValue = 0.85f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "spectra_emblem_glow",
    )

    val backgroundTop = if (isDark && backgroundColor == Color.Black) Color.Black else colorScheme.surface
    val backgroundMid = if (isDark && backgroundColor == Color.Black) colorScheme.surfaceContainerLowest else colorScheme.surfaceContainer
    val backgroundBottom = if (isDark) {
        if (backgroundColor == Color.Black) Color.Black else colorScheme.surfaceContainerLowest
    } else {
        colorScheme.surfaceContainerLow
    }

    val textColor = if (isDark) Color.White else colorScheme.onBackground
    val subtitleColor = if (isDark) Color.White.copy(alpha = 0.72f) else colorScheme.onSurfaceVariant

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer {
                alpha = exitAlpha.value
                scaleX = exitScale.value
                scaleY = exitScale.value
            }
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(backgroundTop, backgroundMid, backgroundBottom),
                ),
            ),
    ) {
        // Procedural Spectra Toolkit Glyph Stream (Quantum backdrop)
        SpectraQuantumGlyphField(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = ambientAlpha },
            primaryAccent = colorScheme.primary,
            secondaryAccent = colorScheme.secondary,
            tertiaryAccent = colorScheme.tertiary,
        )

        // Radial ambient backdrop glow using Material You primary color
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = ambientAlpha }
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            accentColor.copy(alpha = if (isDark) 0.20f * pulseGlow else 0.11f * pulseGlow),
                            Color.Transparent,
                        ),
                        radius = 820f,
                    ),
                ),
        )

        // Combined Spectra Emblem + Glowing Brand Typography
        Column(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = contentScale
                    scaleY = contentScale
                    alpha = titleAlpha
                },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Box(
                Modifier
                    .size(104.dp)
                    .scale(emblemScale.value)
                    .rotate(emblemSpin.value)
                    .clip(PetalMaterialShapes.Flower.toShape())
                    .background(colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_launcher_foreground),
                    contentDescription = null,
                    modifier = Modifier.size(84.dp),
                )
            }

            Spacer(Modifier.height(20.dp))

            Text(
                text = "Spectra",
                color = textColor,
                fontSize = 44.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 1.5.sp,
                textAlign = TextAlign.Center,
                style = TextStyle(
                    shadow = Shadow(
                        color = accentColor.copy(alpha = if (isDark) 0.85f * pulseGlow else 0.40f * pulseGlow),
                        offset = Offset(0f, 4f),
                        blurRadius = 32f,
                    ),
                ),
                modifier = Modifier.alpha(emblemScale.value),
            )

            Spacer(Modifier.height(6.dp))

            Text(
                text = "Expressive Android Toolkit",
                style = PetalText.rowSubtitle.copy(letterSpacing = 0.5.sp),
                color = subtitleColor,
                textAlign = TextAlign.Center,
                modifier = Modifier.alpha(emblemScale.value),
            )
        }
    }
}
