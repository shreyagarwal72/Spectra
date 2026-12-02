// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.m3e

import android.os.Build
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException

@Composable
fun SpectraFloatingNavBar(
    currentRoute: String?,
    blurEnabled: Boolean,
    onNavigateHome: () -> Unit,
    onNavigateSettings: () -> Unit,
    onBackCommit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    val isSettings = currentRoute == "settings"
    val solidIcons = LocalIconStyleSolid.current

    var backProgress by remember { mutableFloatStateOf(0f) }
    PredictiveBackHandler(enabled = isSettings) { progress ->
        try {
            progress.collect { event ->
                backProgress = event.progress.coerceIn(0f, 1f)
            }
            backProgress = 0f
            onBackCommit()
        } catch (_: CancellationException) {
            backProgress = 0f
        }
    }

    val pillWidth = 228.dp
    val tabWidth = 108.dp
    val indicatorOffset by animateDpAsState(
        targetValue = if (isSettings) tabWidth + 4.dp else 4.dp,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow),
        label = "nav_indicator",
    )

    val settingsRotation by animateFloatAsState(
        targetValue = if (isSettings) 45f else 0f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow),
        label = "settings_rot",
    )
    val homeScale by animateFloatAsState(
        targetValue = if (!isSettings) 1.12f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow),
        label = "home_scale",
    )

    val activeContainer = if (solidIcons) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primaryContainer
    val activeContent = if (solidIcons) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onPrimaryContainer

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(bottom = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = if (blurEnabled) 0.82f else 0.96f),
            tonalElevation = 8.dp,
            shadowElevation = 10.dp,
            modifier = Modifier
                .width(if (backProgress > 0.05f) (228f - 120f * backProgress).dp else pillWidth)
                .height(62.dp),
        ) {
            Box(modifier = Modifier.fillMaxWidth().fillMaxHeight()) {
                if (blurEnabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .blur(18.dp)
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.25f)),
                    )
                }

                AnimatedContent(
                    targetState = backProgress > 0.08f,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "back_morph",
                ) { showingBack ->
                    if (showingBack) {
                        Box(
                            modifier = Modifier.fillMaxWidth().fillMaxHeight(),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Back",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .size(26.dp)
                                    .scale(0.85f + 0.35f * backProgress)
                                    .graphicsLayer { translationX = -10f * backProgress },
                            )
                        }
                    } else {
                        Box(modifier = Modifier.fillMaxWidth().fillMaxHeight().padding(vertical = 4.dp)) {
                            // Sliding active pill
                            Box(
                                modifier = Modifier
                                    .offset(x = indicatorOffset)
                                    .width(tabWidth)
                                    .fillMaxHeight()
                                    .clip(CircleShape)
                                    .background(activeContainer),
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth().fillMaxHeight().padding(horizontal = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                // Home tab
                                Row(
                                    modifier = Modifier
                                        .width(tabWidth)
                                        .fillMaxHeight()
                                        .clip(CircleShape)
                                        .clickable(
                                            interactionSource = remember { MutableInteractionSource() },
                                            indication = null,
                                        ) {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onNavigateHome()
                                        },
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        imageVector = if (!isSettings) Icons.Rounded.Home else Icons.Outlined.Home,
                                        contentDescription = "Home",
                                        tint = if (!isSettings) activeContent else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(22.dp).scale(homeScale),
                                    )
                                    Text(
                                        text = "Home",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = if (!isSettings) FontWeight.SemiBold else FontWeight.Medium,
                                        color = if (!isSettings) activeContent else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(start = 6.dp),
                                    )
                                }

                                // Settings tab
                                Row(
                                    modifier = Modifier
                                        .width(tabWidth)
                                        .fillMaxHeight()
                                        .clip(CircleShape)
                                        .clickable(
                                            interactionSource = remember { MutableInteractionSource() },
                                            indication = null,
                                        ) {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onNavigateSettings()
                                        },
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        imageVector = if (isSettings) Icons.Rounded.Settings else Icons.Outlined.Settings,
                                        contentDescription = "Settings",
                                        tint = if (isSettings) activeContent else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier
                                            .size(22.dp)
                                            .graphicsLayer { rotationZ = settingsRotation },
                                    )
                                    Text(
                                        text = "Settings",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = if (isSettings) FontWeight.SemiBold else FontWeight.Medium,
                                        color = if (isSettings) activeContent else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(start = 6.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
