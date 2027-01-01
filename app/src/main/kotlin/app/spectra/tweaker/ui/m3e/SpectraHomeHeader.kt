// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.m3e

import androidx.compose.ui.layout.onGloballyPositioned
import app.spectra.tweaker.ui.launch.LaunchTarget
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import app.spectra.tweaker.ui.m3e.TrText as Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex

data class HomeHeaderAction(
    val icon: ImageVector,
    val contentDescription: String,
    val onClick: () -> Unit,
)

private val HomeHeaderShape = SmoothRoundedShape(
    topStart = 0.dp,
    topEnd = 0.dp,
    bottomEnd = 28.dp,
    bottomStart = 28.dp,
)

/**
 * Material 3 Expressive one-row lockup header used exclusively on Home.
 * Shrinks smoothly with [LocalHeaderCollapsed] while keeping 48dp touch targets.
 */
@Composable
fun SpectraHomeHeader(
    title: String = "Spectra",
    actions: List<HomeHeaderAction>,
    modifier: Modifier = Modifier,
    containerAlpha: Float = 1f,
    bottomContent: (@Composable ColumnScope.() -> Unit)? = null,
) {
    val scheme = MaterialTheme.colorScheme
    val winter = rememberWinterSpectrum()
    val collapsed = LocalHeaderCollapsed.current.coerceIn(0f, 1f)

    val markWidth = lerp(66.dp, 48.dp, collapsed)
    val markHeight = lerp(54.dp, 39.dp, collapsed)
    val titleSize = lerp(36.sp, 25.sp, collapsed)
    val visualButtonHeight = lerp(48.dp, 38.dp, collapsed)
    val topPad = lerp(10.dp, 4.dp, collapsed)
    val bottomPad = lerp(if (bottomContent != null) 10.dp else 14.dp, if (bottomContent != null) 8.dp else 10.dp, collapsed)

    Box(modifier.fillMaxWidth().zIndex(1f).spectraHeaderShared()) {
        Surface(
            shape = HomeHeaderShape,
            color = scheme.surfaceContainer.copy(alpha = containerAlpha),
            contentColor = scheme.onSurface,
            tonalElevation = 0.dp,
            shadowElevation = if (containerAlpha >= 0.99f) 1.dp else 0.dp,
            modifier = Modifier.fillMaxWidth().onGloballyPositioned { LaunchTarget.header = it },
        ) {
            Column(Modifier.fillMaxWidth().spectraHeaderContent()) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .then(if (winter) Modifier.winterSnow(scheme.primary, scheme.tertiary) else Modifier)
                        .statusBarsPadding()
                        .padding(horizontal = 16.dp)
                        .padding(top = topPad, bottom = bottomPad),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        SpectraUnboxedMark(
                            modifier = Modifier
                                .size(width = markWidth, height = markHeight)
                                .onGloballyPositioned { LaunchTarget.mark = it },
                            beamColor = scheme.onSurface,
                            prismColor = scheme.primary,
                            topRayColor = scheme.tertiary,
                            midRayColor = scheme.primary,
                            bottomRayColor = scheme.secondary,
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = tr(title),
                            style = MaterialTheme.typography.headlineLarge.copy(
                                fontSize = titleSize,
                                lineHeight = titleSize * 1.05f,
                                fontWeight = FontWeight.ExtraBold,
                            ),
                            color = scheme.onSurface,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 8.dp)
                                .basicMarquee(
                                    iterations = Int.MAX_VALUE,
                                    initialDelayMillis = 800,
                                    repeatDelayMillis = 800,
                                ),
                        )
                        ConnectedActionGroup(
                            actions = actions,
                            visualHeight = visualButtonHeight,
                        )
                    }

                    if (bottomContent != null) {
                        Column(Modifier.fillMaxWidth().padding(top = 10.dp)) {
                            bottomContent()
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ConnectedActionGroup(
    actions: List<HomeHeaderAction>,
    visualHeight: androidx.compose.ui.unit.Dp,
) {
    val scheme = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val count = actions.size

    Row(
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        actions.forEachIndexed { index, action ->
            val interactionSource = remember { MutableInteractionSource() }
            val pressed by interactionSource.collectIsPressedAsState()

            val outerRadius by animateDpAsState(
                targetValue = if (pressed) 14.dp else visualHeight / 2f,
                animationSpec = motion.fastSpatialSpec(),
                label = "home_btn_outer",
            )
            val innerRadius by animateDpAsState(
                targetValue = if (pressed) 14.dp else 6.dp,
                animationSpec = motion.fastSpatialSpec(),
                label = "home_btn_inner",
            )

            val shape = when {
                count == 1 -> RoundedCornerShape(outerRadius)
                index == 0 -> RoundedCornerShape(
                    topStart = outerRadius,
                    bottomStart = outerRadius,
                    topEnd = innerRadius,
                    bottomEnd = innerRadius,
                )
                index == count - 1 -> RoundedCornerShape(
                    topStart = innerRadius,
                    bottomStart = innerRadius,
                    topEnd = outerRadius,
                    bottomEnd = outerRadius,
                )
                else -> RoundedCornerShape(innerRadius)
            }

            val containerColor = when (index) {
                0 -> scheme.primaryContainer
                1 -> scheme.secondaryContainer
                else -> scheme.tertiaryContainer
            }
            val contentColor = when (index) {
                0 -> scheme.onPrimaryContainer
                1 -> scheme.onSecondaryContainer
                else -> scheme.onTertiaryContainer
            }

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .height(48.dp)
                    .width(44.dp)
                    .clickable(
                        interactionSource = interactionSource,
                        indication = null,
                        role = Role.Button,
                        onClick = action.onClick,
                    ),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(visualHeight)
                        .clip(shape)
                        .background(containerColor),
                ) {
                    Icon(
                        imageVector = action.icon,
                        contentDescription = action.contentDescription,
                        tint = contentColor,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}

/**
 * Unboxed refined Spectra prism mark matching ic_launcher_foreground.xml geometry.
 * Crop viewport maps (18..87, 29..74) so the mark sits tight with no launcher padding.
 */
@Composable
private fun SpectraUnboxedMark(
    modifier: Modifier,
    beamColor: Color,
    prismColor: Color,
    topRayColor: Color,
    midRayColor: Color,
    bottomRayColor: Color,
) {
    Canvas(modifier) {
        val minX = 18f
        val minY = 29f
        val vw = 69f
        val vh = 45f
        val scale = minOf(size.width / vw, size.height / vh)
        val offsetX = (size.width - vw * scale) / 2f - minX * scale
        val offsetY = (size.height - vh * scale) / 2f - minY * scale

        fun pt(x: Float, y: Float) = Offset(x * scale + offsetX, y * scale + offsetY)

        drawLine(beamColor, pt(23.5f, 60.5f), pt(36f, 56.5f), strokeWidth = 6f * scale, cap = StrokeCap.Round)
        drawLine(topRayColor, pt(70f, 46.5f), pt(81f, 40.5f), strokeWidth = 6f * scale, cap = StrokeCap.Round)
        drawLine(midRayColor, pt(69f, 55f), pt(82f, 55f), strokeWidth = 6f * scale, cap = StrokeCap.Round)
        drawLine(bottomRayColor, pt(71f, 63.5f), pt(81f, 69f), strokeWidth = 6f * scale, cap = StrokeCap.Round)

        val prism = Path().apply {
            val a = pt(47f, 36f)
            val b = pt(33f, 65f)
            val c = pt(61f, 65f)
            moveTo(a.x, a.y)
            lineTo(b.x, b.y)
            lineTo(c.x, c.y)
            close()
        }
        drawPath(prism, prismColor, style = Fill)
        drawPath(prism, prismColor, style = Stroke(width = 9f * scale, join = StrokeJoin.Round, cap = StrokeCap.Round))
    }
}
