// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.m3e

import androidx.compose.runtime.CompositionLocalProvider
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.GlassTopAppBar
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.foundation.basicMarquee
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex

object PetalHeaderState {
    var enabled by mutableStateOf(true)
}

private val ExpressiveHeaderShape = SmoothRoundedShape(
    topStart = 0.dp,
    topEnd = 0.dp,
    bottomEnd = 36.dp,
    bottomStart = 36.dp,
)

private val FlatHeaderShape = SmoothRoundedShape(
    topStart = 0.dp,
    topEnd = 0.dp,
    bottomEnd = 28.dp,
    bottomStart = 28.dp,
)

// Material 3 Expressive Header component ported from Petal's ExpressiveHeader.
@Composable
fun ExpressiveHeader(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    backContentDescription: String = "Back",
    maxTitleLines: Int = 2,
    maxSubtitleLines: Int = Int.MAX_VALUE,
    containerAlpha: Float = 1f,
    bottomContent: (@Composable ColumnScope.() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    if (app.spectra.tweaker.ui.kit.isMiuix()) {
        MiuixHeader(title, modifier, subtitle, onBack, backContentDescription, containerAlpha, bottomContent, actions)
        return
    }
    val motion = MaterialTheme.motionScheme
    val scheme = MaterialTheme.colorScheme
    val expressive = PetalHeaderState.enabled
    val winter = rememberWinterSpectrum()
    val isDarkSurface = scheme.background.luminance() < 0.5f
    val headerColor = if (expressive) {
        lerp(
            scheme.surfaceContainer,
            scheme.primaryContainer,
            if (isDarkSurface) 0.30f else 0.42f,
        )
    } else {
        scheme.surfaceContainer
    }

    Box(modifier.fillMaxWidth().zIndex(1f).spectraHeaderShared()) {
        Surface(
            shape = if (expressive) ExpressiveHeaderShape else FlatHeaderShape,
            color = headerColor.copy(alpha = containerAlpha),
            contentColor = scheme.onSurface,
            tonalElevation = 0.dp,
            // A shadow behind a see-through surface would show through it, so it only exists when solid.
            shadowElevation = if (expressive && containerAlpha >= 0.99f) 3.dp else 0.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(Modifier.fillMaxWidth().spectraHeaderContent()) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .then(
                            if (expressive) {
                                Modifier
                                    .expressiveHeaderDecor(scheme.primary, scheme.tertiary)
                                    .then(if (winter) Modifier.winterSnow(scheme.primary, scheme.tertiary) else Modifier)
                            } else {
                                Modifier
                            }
                        )
                        .statusBarsPadding()
                        .padding(horizontal = 20.dp)
                        .padding(top = 8.dp, bottom = if (bottomContent != null) 10.dp else 16.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        AnimatedVisibility(
                            visible = onBack != null,
                            enter = fadeIn(motion.defaultEffectsSpec()) +
                                scaleIn(initialScale = 0.92f, animationSpec = motion.defaultSpatialSpec()) +
                                slideInHorizontally(initialOffsetX = { -it / 2 }, animationSpec = motion.defaultSpatialSpec()),
                            exit = fadeOut(motion.fastEffectsSpec()) +
                                scaleOut(targetScale = 0.92f) +
                                slideOutHorizontally(targetOffsetX = { -it / 2 }, animationSpec = motion.defaultSpatialSpec()),
                        ) {
                            Row {
                                ExpressiveIconButton(
                                    icon = SpectraIcons.AutoMirrored.ArrowBack,
                                    contentDescription = backContentDescription,
                                    onClick = { onBack?.invoke() },
                                    size = 44.dp,
                                    containerColor = scheme.primaryContainer,
                                    contentColor = scheme.onPrimaryContainer,
                                )
                                Spacer(Modifier.width(12.dp))
                            }
                        }

                        AnimatedContent(
                            targetState = title,
                            transitionSpec = {
                                (fadeIn(motion.defaultEffectsSpec()) +
                                    slideInVertically(motion.defaultSpatialSpec()) { it / 3 } +
                                    scaleIn(initialScale = 0.92f, animationSpec = motion.defaultSpatialSpec()))
                                    .togetherWith(
                                        fadeOut(motion.fastEffectsSpec()) +
                                            slideOutVertically(motion.defaultSpatialSpec()) { -it / 3 } +
                                            scaleOut(targetScale = 0.92f)
                                    )
                            },
                            label = "ExpressiveHeaderTransition",
                            modifier = Modifier.weight(1f).padding(end = 8.dp),
                        ) { currentTitle ->
                            // Animate only on title changes; live subtitles (e.g. compass
                            // heading) update in place instead of re-running the transition.
                            HeaderTitleBlock(
                                title = currentTitle,
                                subtitle = subtitle?.takeIf { it.isNotBlank() },
                                hasBack = onBack != null,
                                maxTitleLines = maxTitleLines,
                                maxSubtitleLines = maxSubtitleLines,
                            )
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            actions()
                        }
                    }

                    if (bottomContent != null) {
                        Column(Modifier.fillMaxWidth().padding(top = 12.dp)) {
                            bottomContent()
                        }
                    }
                }
            }
        }
    }
}

/** Miuix page header: flat, small action row and a large left-aligned title. */
@Composable
private fun MiuixHeader(
    title: String,
    modifier: Modifier,
    subtitle: String?,
    onBack: (() -> Unit)?,
    backContentDescription: String,
    containerAlpha: Float,
    bottomContent: (@Composable ColumnScope.() -> Unit)?,
    actions: @Composable RowScope.() -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val backdrop = LocalSpectraHeaderBackdrop.current
    if (backdrop != null) {
        Box(modifier.fillMaxWidth().zIndex(1f).spectraHeaderShared()) {
            CompositionLocalProvider(LocalInGlassHeader provides true) {
                GlassTopAppBar(
                    title = title,
                    // The overlay scaffold lowers containerAlpha once content is under the header.
                    isContentScrolled = containerAlpha < 0.99f,
                    modifier = Modifier.spectraHeaderContent(),
                    expandable = false,
                    progressiveBlur = true,
                    backdrop = backdrop,
                    subtitle = subtitle.orEmpty(),
                    navigationIcon = {
                        if (onBack != null) {
                            GlassIconButton(onClick = onBack) {
                                androidx.compose.material3.Icon(SpectraIcons.AutoMirrored.ArrowBack, backContentDescription)
                            }
                        }
                    },
                    actions = actions,
                    bottomContent = {
                        if (bottomContent != null) {
                            Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 12.dp)) { bottomContent() }
                        }
                    },
                )
            }
        }
        return
    }
    Box(modifier.fillMaxWidth().zIndex(1f).spectraHeaderShared()) {
        top.yukonga.miuix.kmp.basic.TopAppBar(
            title = title,
            modifier = Modifier.spectraHeaderContent(),
            color = scheme.background.copy(alpha = containerAlpha),
            subtitle = subtitle.orEmpty(),
            navigationIcon = {
                if (onBack != null) {
                    top.yukonga.miuix.kmp.basic.IconButton(onClick = onBack) {
                        androidx.compose.material3.Icon(SpectraIcons.AutoMirrored.ArrowBack, backContentDescription)
                    }
                }
            },
            actions = actions,
            bottomContent = {
                if (bottomContent != null) {
                    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 12.dp)) { bottomContent() }
                }
            },
        )
    }
}

@Composable
private fun HeaderTitleBlock(
    title: String,
    subtitle: String?,
    hasBack: Boolean,
    maxTitleLines: Int = 2,
    maxSubtitleLines: Int = Int.MAX_VALUE,
) {
    @Suppress("NAME_SHADOWING")
    val title = tr(title)
    @Suppress("NAME_SHADOWING")
    val subtitle = subtitle?.let { tr(it) }
    val collapsed = LocalHeaderCollapsed.current
    val titleScale = 1f - 0.18f * collapsed
    Column(modifier = Modifier.fillMaxWidth().clipToBounds()) {
        val baseTitleStyle = PetalText.pageTitle
        Text(
            text = title,
            style = baseTitleStyle.copy(fontWeight = FontWeight.ExtraBold),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.fillMaxWidth().graphicsLayer {
                scaleX = titleScale
                scaleY = titleScale
                transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 0.5f)
            }.floatingText(),
        )
        if (!subtitle.isNullOrBlank()) {
            AnimatedVisibility(visible = collapsed < 0.5f) {
            Text(
                text = subtitle,
                style = PetalText.pageSubtitle,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.fillMaxWidth().floatingText(),
            )
            }
        }
    }
}

@Composable
fun HeaderActionIcon(
    icon: ImageVector,
    contentDescription: String?,
    onClick: () -> Unit,
    preset: ExpressiveButtonPreset? = null,
    emphasized: Boolean = false,
) {
    if (LocalInGlassHeader.current) {
        GlassIconButton(onClick = onClick) {
            androidx.compose.material3.Icon(icon, contentDescription)
        }
        return
    }
    ExpressiveIconButton(
        icon = icon,
        contentDescription = contentDescription,
        onClick = onClick,
        size = 44.dp,
        containerColor = when {
            app.spectra.tweaker.ui.kit.isMiuix() -> MaterialTheme.colorScheme.background
            emphasized -> MaterialTheme.colorScheme.tertiaryContainer
            else -> MaterialTheme.colorScheme.primaryContainer
        },
        contentColor = when {
            app.spectra.tweaker.ui.kit.isMiuix() -> MaterialTheme.colorScheme.onBackground
            emphasized -> MaterialTheme.colorScheme.onTertiaryContainer
            else -> MaterialTheme.colorScheme.onPrimaryContainer
        },
        preset = preset,
    )
}

private fun Modifier.expressiveHeaderDecor(color: Color, accent: Color): Modifier = this.drawWithCache {
    val preset = PetalShapeState.preset
    val show = preset != ExpressiveButtonPreset.CIRCLE && preset != ExpressiveButtonPreset.PILL
    val path = if (show) {
        buildExpressivePath(
            ExpressiveButtonPreset.SUNNY,
            cx = size.width * 0.98f,
            cy = size.height * 0.02f,
            radius = size.height * 0.62f,
        )
    } else null
    val path2 = if (show) {
        buildExpressivePath(
            ExpressiveButtonPreset.SUNNY,
            cx = size.width * 0.04f,
            cy = size.height * 1.02f,
            radius = size.height * 0.42f,
        )
    } else null
    onDrawBehind {
        if (path != null) drawPath(path, color.copy(alpha = 0.16f))
        if (path2 != null) drawPath(path2, accent.copy(alpha = 0.14f))
    }
}

/** One line at full size: text that does not fit drifts past in a loop, fading at both edges. */
private fun Modifier.floatingText(): Modifier = this
    .graphicsLayer { compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        val edge = (12.dp.toPx() / size.width).coerceIn(0f, 0.5f)
        drawRect(
            brush = androidx.compose.ui.graphics.Brush.horizontalGradient(
                0f to androidx.compose.ui.graphics.Color.Transparent,
                edge to androidx.compose.ui.graphics.Color.Black,
                1f - edge to androidx.compose.ui.graphics.Color.Black,
                1f to androidx.compose.ui.graphics.Color.Transparent,
            ),
            blendMode = androidx.compose.ui.graphics.BlendMode.DstIn,
        )
    }
    .basicMarquee(
        iterations = Int.MAX_VALUE,
        initialDelayMillis = 600,
        repeatDelayMillis = 600,
        velocity = 36.dp,
    )
    // Inset inside the moving content so the fade never dims the first or last letter at rest.
    .padding(horizontal = 12.dp)
