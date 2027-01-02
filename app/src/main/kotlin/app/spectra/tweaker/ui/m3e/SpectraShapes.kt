// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.m3e

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.Spring
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.FilledTonalIconButton
import android.graphics.Matrix
import android.graphics.RectF
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.remember
import androidx.compose.ui.draw.scale
import androidx.compose.animation.core.animateFloatAsState
import androidx.graphics.shapes.RoundedPolygon
import androidx.graphics.shapes.toPath

// Standard M3E full-pill shape for badges and status chips.
val ExpressivePillShape: Shape = androidx.compose.foundation.shape.CircleShape

enum class ExpressiveButtonPreset(val id: String, val label: String) {
    PILL("pill", "Pill"),
    CIRCLE("circle", "Circle"),
    COOKIE("cookie", "Cookie"),
    FLOWER("flower", "Flower"),
    CLOVER("clover", "Clover"),
    SUNNY("sunny", "Sunny"),
    GEM("gem", "Gem"),
    // Fixed shape for the floating search button only (not in [variety], so it is never a user preset).
    GHOSTISH("ghostish", "Ghostish");

    companion object {
        val variety = listOf(COOKIE, FLOWER, CLOVER, GEM, SUNNY)
        fun fromId(id: String?): ExpressiveButtonPreset = entries.firstOrNull { it.id == id } ?: COOKIE
    }
}

object PetalShapeState {
    var preset by mutableStateOf(ExpressiveButtonPreset.COOKIE)
    var enabled by mutableStateOf(true)
}

fun RoundedPolygon.toShape(): Shape {
    val normalized = this.normalized()
    val unit = android.graphics.Path().also { normalized.toPath(it) }
    return GenericShape { size, _ ->
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@GenericShape
        val bounds = RectF()
        unit.computeBounds(bounds, true)
        val bw = bounds.width().coerceAtLeast(1e-4f)
        val bh = bounds.height().coerceAtLeast(1e-4f)
        val scale = minOf(w / bw, h / bh)
        val matrix = Matrix()
        matrix.postTranslate(-bounds.centerX(), -bounds.centerY())
        matrix.postScale(scale, scale)
        matrix.postTranslate(w / 2f, h / 2f)
        val out = android.graphics.Path()
        unit.transform(matrix, out)
        addPath(out.asComposePath())
    }
}

fun buildExpressivePath(
    preset: ExpressiveButtonPreset,
    cx: Float,
    cy: Float,
    radius: Float,
): Path {
    val poly = when (preset) {
        ExpressiveButtonPreset.CIRCLE -> MaterialShapes.Circle
        ExpressiveButtonPreset.PILL -> MaterialShapes.Pill
        ExpressiveButtonPreset.COOKIE -> MaterialShapes.Cookie7Sided
        ExpressiveButtonPreset.FLOWER -> MaterialShapes.Flower
        ExpressiveButtonPreset.CLOVER -> MaterialShapes.Clover4Leaf
        ExpressiveButtonPreset.SUNNY -> MaterialShapes.Sunny
        ExpressiveButtonPreset.GEM -> MaterialShapes.Gem
        ExpressiveButtonPreset.GHOSTISH -> MaterialShapes.Ghostish
    }
    val unit = android.graphics.Path().also { poly.normalized().toPath(it) }
    val bounds = RectF()
    unit.computeBounds(bounds, true)
    val maxDim = maxOf(bounds.width(), bounds.height()).coerceAtLeast(1e-4f)
    val scale = (radius * 2f) / maxDim
    val matrix = Matrix()
    matrix.postTranslate(-bounds.centerX(), -bounds.centerY())
    matrix.postScale(scale, scale)
    matrix.postTranslate(cx, cy)
    val out = android.graphics.Path()
    unit.transform(matrix, out)
    return out.asComposePath()
}

data class ExpressiveShapeHolder(
    val name: String,
    val polygon: RoundedPolygon,
) {
    val cachedShape: Shape by lazy { polygon.toShape() }
    fun toShape(): Shape = cachedShape
}

object PetalMaterialShapes {
    val Circle by lazy { ExpressiveShapeHolder("Circle", MaterialShapes.Circle) }
    val Square by lazy { ExpressiveShapeHolder("Square", MaterialShapes.Square) }
    val Pill by lazy { ExpressiveShapeHolder("Pill", MaterialShapes.Pill) }
    val Sunny by lazy { ExpressiveShapeHolder("Sunny", MaterialShapes.Sunny) }
    val Cookie4Sided by lazy { ExpressiveShapeHolder("Cookie 4-Sided", MaterialShapes.Cookie4Sided) }
    val Cookie7Sided by lazy { ExpressiveShapeHolder("Cookie 7-Sided", MaterialShapes.Cookie7Sided) }
    val Cookie9Sided by lazy { ExpressiveShapeHolder("Cookie 9-Sided", MaterialShapes.Cookie9Sided) }
    val Cookie12Sided by lazy { ExpressiveShapeHolder("Cookie 12-Sided", MaterialShapes.Cookie12Sided) }
    val Flower by lazy { ExpressiveShapeHolder("Flower", MaterialShapes.Flower) }
    val Clover4Leaf by lazy { ExpressiveShapeHolder("Clover 4-Leaf", MaterialShapes.Clover4Leaf) }
    val Clover8Leaf by lazy { ExpressiveShapeHolder("Clover 8-Leaf", MaterialShapes.Clover8Leaf) }
    val SoftBurst by lazy { ExpressiveShapeHolder("Soft Burst", MaterialShapes.SoftBurst) }
    val Puffy by lazy { ExpressiveShapeHolder("Puffy", MaterialShapes.Puffy) }
    val PuffyDiamond by lazy { ExpressiveShapeHolder("Puffy Diamond", MaterialShapes.PuffyDiamond) }
    val Burst by lazy { ExpressiveShapeHolder("Burst", MaterialShapes.Burst) }
    val Gem by lazy { ExpressiveShapeHolder("Gem", MaterialShapes.Gem) }
    val Slanted by lazy { ExpressiveShapeHolder("Slanted", MaterialShapes.Slanted) }
    val Arch by lazy { ExpressiveShapeHolder("Arch", MaterialShapes.Arch) }
    val VerySunny by lazy { ExpressiveShapeHolder("Very Sunny", MaterialShapes.VerySunny) }
    val Pentagon by lazy { ExpressiveShapeHolder("Pentagon", MaterialShapes.Pentagon) }
    val Diamond by lazy { ExpressiveShapeHolder("Diamond", MaterialShapes.Diamond) }
}

private val PetalBadgeMixedPool by lazy {
    listOf(
        PetalMaterialShapes.Cookie12Sided,
        PetalMaterialShapes.Sunny,
        PetalMaterialShapes.Flower,
        PetalMaterialShapes.Clover4Leaf,
        PetalMaterialShapes.Cookie9Sided,
        PetalMaterialShapes.SoftBurst,
        PetalMaterialShapes.Puffy,
        PetalMaterialShapes.Cookie7Sided,
    )
}

val ExpressiveButtonShape: Shape = RoundedCornerShape(50)

fun expressiveIconShape(preset: ExpressiveButtonPreset = PetalShapeState.preset): Shape = when (preset) {
    ExpressiveButtonPreset.PILL, ExpressiveButtonPreset.CIRCLE -> RoundedCornerShape(50)
    ExpressiveButtonPreset.COOKIE -> PetalMaterialShapes.Cookie12Sided.toShape()
    ExpressiveButtonPreset.FLOWER -> PetalMaterialShapes.Flower.toShape()
    ExpressiveButtonPreset.CLOVER -> PetalMaterialShapes.Clover4Leaf.toShape()
    ExpressiveButtonPreset.SUNNY -> PetalMaterialShapes.Sunny.toShape()
    ExpressiveButtonPreset.GEM -> PetalMaterialShapes.Gem.toShape()
    ExpressiveButtonPreset.GHOSTISH -> GhostishSearchShape
}

// Always the Ghostish shape, whatever shape preset the user picked (same idea as Petal's GhostishSearchShape).
val GhostishSearchShape: Shape by lazy { MaterialShapes.Ghostish.toShape() }

fun expressiveBadgeShapeForKey(key: Any?): Shape {
    if (!PetalShapeState.enabled) return RoundedCornerShape(14.dp)
    val idx = Math.floorMod(key?.hashCode() ?: 0, PetalBadgeMixedPool.size)
    return PetalBadgeMixedPool[idx].toShape()
}

// Smooth squircle-style rounded corner shape for headers & sheets.
fun SmoothRoundedShape(
    topStart: Dp = 0.dp,
    topEnd: Dp = 0.dp,
    bottomEnd: Dp = 0.dp,
    bottomStart: Dp = 0.dp,
): RoundedCornerShape = RoundedCornerShape(
    topStart = topStart,
    topEnd = topEnd,
    bottomEnd = bottomEnd,
    bottomStart = bottomStart,
)

@Composable
fun ExpressiveIconButton(
    icon: ImageVector,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    iconSize: Dp = 22.dp,
    containerColor: Color = MaterialTheme.colorScheme.primaryContainer,
    contentColor: Color = MaterialTheme.colorScheme.onPrimaryContainer,
    preset: ExpressiveButtonPreset? = null,
) {
    val resolved = preset ?: PetalShapeState.preset
    // Round presets use the official press morph; custom shapes keep their outline.
    val shapes = if (resolved == ExpressiveButtonPreset.PILL || resolved == ExpressiveButtonPreset.CIRCLE) {
        IconButtonDefaults.shapes()
    } else {
        val shape = expressiveIconShape(resolved)
        IconButtonDefaults.shapes(shape = shape, pressedShape = shape)
    }
    FilledTonalIconButton(
        onClick = onClick,
        shapes = shapes,
        modifier = modifier.size(size),
        colors = IconButtonDefaults.filledTonalIconButtonColors(
            containerColor = containerColor,
            contentColor = contentColor,
        ),
    ) {
        Icon(icon, contentDescription = contentDescription, modifier = Modifier.size(iconSize))
    }
}

enum class PetalGroupPosition { TOP, MIDDLE, BOTTOM, SINGLE }

fun petalGroupPositionFor(index: Int, count: Int): PetalGroupPosition = when {
    count <= 1 -> PetalGroupPosition.SINGLE
    index == 0 -> PetalGroupPosition.TOP
    index == count - 1 -> PetalGroupPosition.BOTTOM
    else -> PetalGroupPosition.MIDDLE
}

fun petalGroupShape(position: PetalGroupPosition): CornerBasedShape = when (position) {
    PetalGroupPosition.SINGLE -> RoundedCornerShape(28.dp)
    PetalGroupPosition.TOP -> RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp, bottomStart = 8.dp, bottomEnd = 8.dp)
    PetalGroupPosition.BOTTOM -> RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 28.dp, bottomEnd = 28.dp)
    PetalGroupPosition.MIDDLE -> RoundedCornerShape(8.dp)
}

@Composable
fun rememberPetalGroupShape(position: PetalGroupPosition): CornerBasedShape = petalGroupShape(position)

/** Group shape whose corners spring to a pill while the row is switched on. */
@Composable
fun rememberPetalActiveShape(position: PetalGroupPosition, active: Boolean): CornerBasedShape {
    val top = position == PetalGroupPosition.TOP || position == PetalGroupPosition.SINGLE
    val bottom = position == PetalGroupPosition.BOTTOM || position == PetalGroupPosition.SINGLE
    val spec = spring<Dp>(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow)
    val topCorner by animateDpAsState(if (active) 40.dp else if (top) 28.dp else 8.dp, spec, label = "rowTopCorner")
    val bottomCorner by animateDpAsState(if (active) 40.dp else if (bottom) 28.dp else 8.dp, spec, label = "rowBottomCorner")
    return RoundedCornerShape(topStart = topCorner, topEnd = topCorner, bottomStart = bottomCorner, bottomEnd = bottomCorner)
}
