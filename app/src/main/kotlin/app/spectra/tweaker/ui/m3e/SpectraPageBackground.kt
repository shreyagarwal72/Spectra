// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.m3e

import android.content.Context
import android.graphics.Matrix
import android.os.Build
import android.os.PowerManager
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.graphics.shapes.Morph
import androidx.graphics.shapes.RoundedPolygon
import androidx.graphics.shapes.toPath
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

data class BloomShapeDef(
    val morph: Morph,
    val centerRelX: Float,
    val centerRelY: Float,
    val radiusDp: Float,
    val baseRotation: Float,
    val roleIndex: Int,
    val driftSign: Float,
)

private object BloomShapeCatalog {
    private val morphPairs: List<Pair<RoundedPolygon, RoundedPolygon>> by lazy {
        listOf(
            PetalMaterialShapes.Clover4Leaf.polygon to PetalMaterialShapes.Flower.polygon,
            PetalMaterialShapes.Sunny.polygon to PetalMaterialShapes.Cookie9Sided.polygon,
            PetalMaterialShapes.SoftBurst.polygon to PetalMaterialShapes.Gem.polygon,
            PetalMaterialShapes.Pill.polygon to PetalMaterialShapes.Cookie4Sided.polygon,
            PetalMaterialShapes.Clover8Leaf.polygon to PetalMaterialShapes.Burst.polygon,
        )
    }

    fun createShapesForSeed(pageKey: String): List<BloomShapeDef> {
        val r = java.util.Random(pageKey.hashCode().toLong())
        val p0 = morphPairs[abs(r.nextInt()) % morphPairs.size]
        val p1 = morphPairs[abs(r.nextInt()) % morphPairs.size]
        val p2 = morphPairs[abs(r.nextInt()) % morphPairs.size]
        val p3 = morphPairs[abs(r.nextInt()) % morphPairs.size]

        return listOf(
            BloomShapeDef(
                morph = Morph(p0.first, p0.second),
                centerRelX = 0.08f + r.nextFloat() * 0.06f,
                centerRelY = 0.06f + r.nextFloat() * 0.06f,
                radiusDp = 260f + r.nextFloat() * 40f,
                baseRotation = r.nextFloat() * 360f,
                roleIndex = 1,
                driftSign = 1f,
            ),
            BloomShapeDef(
                morph = Morph(p1.first, p1.second),
                centerRelX = 0.92f - r.nextFloat() * 0.06f,
                centerRelY = 0.90f - r.nextFloat() * 0.06f,
                radiusDp = 290f + r.nextFloat() * 50f,
                baseRotation = r.nextFloat() * 360f,
                roleIndex = 0,
                driftSign = -1f,
            ),
            BloomShapeDef(
                morph = Morph(p2.first, p2.second),
                centerRelX = 0.90f - r.nextFloat() * 0.06f,
                centerRelY = 0.14f + r.nextFloat() * 0.06f,
                radiusDp = 185f + r.nextFloat() * 30f,
                baseRotation = r.nextFloat() * 360f,
                roleIndex = 2,
                driftSign = 1f,
            ),
            BloomShapeDef(
                morph = Morph(p3.first, p3.second),
                centerRelX = 0.06f + r.nextFloat() * 0.05f,
                centerRelY = 0.68f + r.nextFloat() * 0.08f,
                radiusDp = 145f + r.nextFloat() * 25f,
                baseRotation = r.nextFloat() * 360f,
                roleIndex = 3,
                driftSign = -1f,
            ),
        )
    }
}

private fun resolveColorRole(
    roleIndex: Int,
    colorScheme: ColorScheme,
    colorStyle: ColorStyle,
    pageKey: String,
    isDark: Boolean,
    isAmoled: Boolean,
): Pair<Color, Float> {
    val effectiveRole = if (colorStyle == ColorStyle.EXPRESSIVE && roleIndex < 3) {
        (roleIndex + abs(pageKey.hashCode()) % 3) % 3
    } else {
        roleIndex
    }
    return when (effectiveRole) {
        0 -> colorScheme.primaryContainer to if (isAmoled) 0.28f else if (isDark) 0.42f else 0.48f
        1 -> colorScheme.secondaryContainer to if (isAmoled) 0.24f else if (isDark) 0.36f else 0.42f
        2 -> colorScheme.tertiaryContainer to if (isAmoled) 0.20f else if (isDark) 0.32f else 0.38f
        else -> colorScheme.tertiary to if (isAmoled) 0.09f else if (isDark) 0.13f else 0.15f
    }
}

/**
 * True while a page is being revealed by a back gesture/pop. The bloom entry animation is skipped
 * then: it used to restart from scale 0.01 whenever the revealed page composed, so the page
 * flashed empty and popped in (the "shutter").
 */
val LocalPageBloomSettled = androidx.compose.runtime.compositionLocalOf { false }

// Unified expressive page background modeled directly after Petal's PetalPageBackground / Bloom renderer.
@Composable
fun PetalPageBackground(
    pageKey: String = "spectra_page",
    modifier: Modifier = Modifier,
) {
    val bloomEnabled = LocalBloomEnabled.current
    val isAmoled = LocalAmoledEnabled.current
    if (!bloomEnabled) {
        Box(
            modifier
                .fillMaxSize()
                .background(if (isAmoled) Color.Black else MaterialTheme.colorScheme.background)
        )
        return
    }
    PetalBloomBackground(pageSeed = pageKey, modifier = modifier)
}

@Composable
fun PetalBloomBackground(
    pageSeed: String,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val isAmoled = LocalAmoledEnabled.current
    val colorStyle = LocalColorStyle.current
    val colorScheme = MaterialTheme.colorScheme
    val isDark = colorScheme.background.luminance() < 0.5f
    val settledFlag = LocalPageBloomSettled.current

    val shapes = remember(pageSeed) { BloomShapeCatalog.createShapesForSeed(pageSeed) }
    val settledAtEntry = remember { settledFlag }
    val bloomAnim = remember { Animatable(if (settledAtEntry) 1f else 0.85f) }
    val reduceMotion = rememberReduceMotion()
    val batterySaver = remember {
        try {
            (context.getSystemService(Context.POWER_SERVICE) as? PowerManager)?.isPowerSaveMode == true
        } catch (_: Throwable) {
            false
        }
    }
    val allowMotion = !reduceMotion && !batterySaver

    LaunchedEffect(pageSeed, allowMotion) {
        if (!allowMotion || settledAtEntry) {
            bloomAnim.snapTo(1f)
        } else {
            bloomAnim.snapTo(0.85f)
            bloomAnim.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMediumLow,
                ),
            )
        }
    }

    val blurModifier = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && allowMotion) {
        Modifier.graphicsLayer {
            try {
                renderEffect = android.graphics.RenderEffect.createBlurEffect(
                    36f, 36f, android.graphics.Shader.TileMode.CLAMP,
                ).asComposeRenderEffect()
            } catch (e: Throwable) { app.spectra.tweaker.utils.SpectraLog.w("SpectraPageBackground", "Handled Throwable", e) }
        }
    } else Modifier

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .then(blurModifier)
            .drawWithCache {
                val w = size.width
                val h = size.height
                val baseBg = if (isAmoled) Color.Black else colorScheme.background
                val topScrim = Brush.verticalGradient(
                    colors = listOf(baseBg.copy(alpha = if (isDark) 0.45f else 0.30f), Color.Transparent),
                    startY = 0f,
                    endY = with(density) { 130.dp.toPx() },
                )
                val bottomScrim = Brush.verticalGradient(
                    colors = listOf(Color.Transparent, baseBg.copy(alpha = if (isDark) 0.50f else 0.35f)),
                    startY = (h - with(density) { 130.dp.toPx() }).coerceAtLeast(0f),
                    endY = h,
                )

                val cachedMatrix = Matrix()
                val cachedShapes = shapes.map { shapeDef ->
                    val (roleColor, roleAlpha) = resolveColorRole(
                        roleIndex = shapeDef.roleIndex,
                        colorScheme = colorScheme,
                        colorStyle = colorStyle,
                        pageKey = pageSeed,
                        isDark = isDark,
                        isAmoled = isAmoled,
                    )
                    val cx = w * shapeDef.centerRelX
                    val cy = h * shapeDef.centerRelY
                    val radius = shapeDef.radiusDp.dp.toPx()
                    val androidPath = shapeDef.morph.toPath(progress = 0.85f)
                    cachedMatrix.reset()
                    cachedMatrix.postScale(radius, radius)
                    cachedMatrix.postTranslate(cx, cy)
                    androidPath.transform(cachedMatrix)
                    val composePath = androidPath.asComposePath()
                    val fillBrush = Brush.radialGradient(
                        colors = listOf(
                            roleColor.copy(alpha = roleAlpha),
                            roleColor.copy(alpha = roleAlpha * 0.45f),
                            Color.Transparent,
                        ),
                        center = Offset(cx, cy),
                        radius = (radius * 1.15f).coerceAtLeast(1f),
                    )
                    Triple(shapeDef, composePath, fillBrush)
                }

                onDrawBehind {
                    drawRect(baseBg)
                    val scale = bloomAnim.value.coerceIn(0.01f, 1f)
                    cachedShapes.forEach { (shapeDef, composePath, fillBrush) ->
                        val cx = w * shapeDef.centerRelX
                        val cy = h * shapeDef.centerRelY
                        rotate(degrees = shapeDef.baseRotation, pivot = Offset(cx, cy)) {
                            if (scale >= 0.999f) {
                                drawPath(path = composePath, brush = fillBrush)
                            } else {
                                drawContext.transform.scale(scaleX = scale, scaleY = scale, pivot = Offset(cx, cy))
                                drawPath(path = composePath, brush = fillBrush)
                                drawContext.transform.scale(scaleX = 1f / scale, scaleY = 1f / scale, pivot = Offset(cx, cy))
                            }
                        }
                    }
                    drawRect(topScrim)
                    drawRect(bottomScrim)
                }
            },
    ) {}
}
