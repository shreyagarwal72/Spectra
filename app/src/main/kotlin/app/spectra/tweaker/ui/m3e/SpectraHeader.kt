// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.m3e

import androidx.activity.BackEventCompat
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex

private val HeaderShape = SmoothRoundedShape(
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
    bottomContent: (@Composable ColumnScope.() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val motion = MaterialTheme.motionScheme
    val scheme = MaterialTheme.colorScheme
    val headerColor = scheme.surfaceContainer
    val backStateHolder = LocalPredictiveBackState.current

    Box(modifier.fillMaxWidth().zIndex(1f)) {
        Surface(
            shape = HeaderShape,
            color = headerColor,
            contentColor = scheme.onSurface,
            tonalElevation = 0.dp,
            shadowElevation = 0.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(Modifier.fillMaxWidth()) {
                Column(
                    Modifier
                        .fillMaxWidth()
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
                            Row(
                                modifier = Modifier.graphicsLayer {
                                    val bs = backStateHolder.value
                                    if (bs.isActive && onBack != null) {
                                        val progress = bs.progress.coerceIn(0f, 1f)
                                        val swipeDir = if (bs.swipeEdge == BackEventCompat.EDGE_LEFT) 1f else -1f
                                        alpha = (1f - progress * 2.0f).coerceIn(0f, 1f)
                                        val s = (1f - 0.20f * progress).coerceIn(0.8f, 1f)
                                        scaleX = s
                                        scaleY = s
                                        translationX = -16f * progress * swipeDir
                                    }
                                }
                            ) {
                                FilledTonalIconButton(
                                    onClick = { onBack?.invoke() },
                                    modifier = Modifier.size(44.dp),
                                    shape = CircleShape,
                                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                                        containerColor = scheme.primaryContainer,
                                        contentColor = scheme.onPrimaryContainer,
                                    ),
                                ) {
                                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = backContentDescription)
                                }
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

@Composable
private fun HeaderTitleBlock(
    title: String,
    subtitle: String?,
    hasBack: Boolean,
    maxTitleLines: Int = 2,
    maxSubtitleLines: Int = Int.MAX_VALUE,
) {
    Column(modifier = Modifier.fillMaxWidth().clipToBounds()) {
        val baseTitleStyle = when {
            hasBack && title.length > 22 -> MaterialTheme.typography.titleMedium
            title.length > 22 -> MaterialTheme.typography.titleLarge
            else -> PetalText.pageTitle
        }
        Text(
            text = title,
            style = baseTitleStyle.copy(fontWeight = FontWeight.ExtraBold),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = maxTitleLines,
            softWrap = maxTitleLines > 1,
            modifier = Modifier.fillMaxWidth(),
        )
        if (!subtitle.isNullOrBlank()) {
            Text(
                text = subtitle,
                style = PetalText.pageSubtitle,
                maxLines = maxSubtitleLines,
                softWrap = true,
                modifier = Modifier.fillMaxWidth(),
            )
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
    // `preset` is kept for source compatibility; header buttons are always circular now.
    FilledTonalIconButton(
        onClick = onClick,
        modifier = Modifier.size(44.dp),
        shape = CircleShape,
        colors = IconButtonDefaults.filledTonalIconButtonColors(
            containerColor = if (emphasized) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.primaryContainer,
            contentColor = if (emphasized) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onPrimaryContainer,
        ),
    ) {
        Icon(icon, contentDescription = contentDescription)
    }
}
