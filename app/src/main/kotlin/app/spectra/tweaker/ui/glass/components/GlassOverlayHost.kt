// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.glass.components

import androidx.activity.compose.BackHandler
import androidx.annotation.RequiresApi
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import app.spectra.tweaker.ui.m3e.TrText as Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.dismiss
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.spectra.tweaker.ui.glass.engine.GlassAppearance
import app.spectra.tweaker.ui.glass.engine.GlassScope
import app.spectra.tweaker.ui.glass.engine.sizedFor

/** Request for an in-window modal dialog or sheet hosted inside the root [GlassScope]. */
@Stable
class GlassOverlayRequest(
    val title: String,
    val isSheet: Boolean = false,
    val onDismiss: () -> Unit = {},
    val content: @Composable (dismiss: () -> Unit) -> Unit,
)

/** Request for an in-window snackbar/banner hosted above the dock inside the root [GlassScope]. */
@Stable
class GlassSnackbarRequest(
    val message: String,
    val actionLabel: String? = null,
    val onAction: (() -> Unit)? = null,
    val onDismiss: () -> Unit = {},
)

/** Request for an in-window tooltip. */
@Stable
class GlassTooltipRequest(
    val text: String,
    val onDismiss: () -> Unit = {},
)

/**
 * State holder for Phase 4 in-window overlays (dialogs, sheets, snackbars, tooltips).
 * Hosting these inside the root [GlassScope] avoids separate window surfaces so glass
 * continues to refract the real app backdrop while preserving back handling and TalkBack.
 */
@Stable
class GlassOverlayState {
    var modal by mutableStateOf<GlassOverlayRequest?>(null)
        private set
    var snackbar by mutableStateOf<GlassSnackbarRequest?>(null)
        private set
    var tooltip by mutableStateOf<GlassTooltipRequest?>(null)
        private set

    fun showDialog(
        title: String,
        onDismiss: () -> Unit = {},
        content: @Composable (dismiss: () -> Unit) -> Unit,
    ) {
        modal = GlassOverlayRequest(title = title, isSheet = false, onDismiss = onDismiss, content = content)
    }

    fun showSheet(
        title: String,
        onDismiss: () -> Unit = {},
        content: @Composable (dismiss: () -> Unit) -> Unit,
    ) {
        modal = GlassOverlayRequest(title = title, isSheet = true, onDismiss = onDismiss, content = content)
    }

    fun dismissModal() {
        val current = modal
        modal = null
        current?.onDismiss?.invoke()
    }

    fun showSnackbar(
        message: String,
        actionLabel: String? = null,
        onAction: (() -> Unit)? = null,
        onDismiss: () -> Unit = {},
    ) {
        snackbar = GlassSnackbarRequest(message, actionLabel, onAction, onDismiss)
    }

    fun dismissSnackbar() {
        val current = snackbar
        snackbar = null
        current?.onDismiss?.invoke()
    }

    fun showTooltip(text: String, onDismiss: () -> Unit = {}) {
        tooltip = GlassTooltipRequest(text, onDismiss)
    }

    fun dismissTooltip() {
        val current = tooltip
        tooltip = null
        current?.onDismiss?.invoke()
    }
}

val LocalGlassOverlayState = staticCompositionLocalOf<GlassOverlayState?> { null }

/**
 * Renders active in-window overlays inside the root [GlassScope].
 * Respects [reducedTransparency] and [reducedMotion]; text stays on solid surfaces for legibility.
 */
@RequiresApi(34)
@Composable
fun GlassScope.GlassOverlayHost(
    state: GlassOverlayState,
    reducedTransparency: Boolean,
    reducedMotion: Boolean,
    modifier: Modifier = Modifier,
) {
    val activeModal = state.modal
    val activeSnackbar = state.snackbar
    val activeTooltip = state.tooltip

    BackHandler(enabled = activeModal != null || activeTooltip != null) {
        if (activeModal != null) {
            state.dismissModal()
        } else {
            state.dismissTooltip()
        }
    }

    val scrimInteraction = remember { MutableInteractionSource() }
    val enter = if (reducedMotion) fadeIn(initialAlpha = 1f) else fadeIn()
    val exit = if (reducedMotion) fadeOut(targetAlpha = 0f) else fadeOut()
    val scheme = MaterialTheme.colorScheme
    val surfaceAlpha = if (reducedTransparency) 1f else 0.92f
    val cornerRadius = if (activeModal?.isSheet == true) 28.dp else 24.dp

    Box(modifier.fillMaxSize()) {
        // Modal dialog / sheet overlay inside the root GlassScope.
        AnimatedVisibility(
            visible = activeModal != null,
            enter = enter,
            exit = exit,
        ) {
            activeModal?.let { req ->
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.42f))
                        .clickable(
                            interactionSource = scrimInteraction,
                            indication = null,
                            onClick = { state.dismissModal() },
                        ),
                    contentAlignment = if (req.isSheet) Alignment.BottomCenter else Alignment.Center,
                ) {
                    val containerModifier = if (req.isSheet) {
                        Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 12.dp, vertical = 12.dp)
                    } else {
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp)
                    }
                    Surface(
                        shape = RoundedCornerShape(cornerRadius),
                        color = scheme.surfaceContainerHigh.copy(alpha = surfaceAlpha),
                        tonalElevation = 6.dp,
                        modifier = containerModifier
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = {},
                            )
                            .semantics {
                                paneTitle = req.title
                                dismiss {
                                    state.dismissModal()
                                    true
                                }
                            },
                    ) {
                        Column(Modifier.padding(20.dp)) {
                            Text(
                                text = req.title,
                                style = MaterialTheme.typography.titleLarge,
                                color = scheme.onSurface,
                                modifier = Modifier.padding(bottom = 12.dp),
                            )
                            req.content { state.dismissModal() }
                        }
                    }
                }
            }
        }

        // Snackbar / undo pill anchored above the Prism Dock.
        AnimatedVisibility(
            visible = activeSnackbar != null,
            enter = enter,
            exit = exit,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 84.dp),
        ) {
            activeSnackbar?.let { req ->
                val pillTint = scheme.inverseSurface.copy(alpha = if (reducedTransparency) 1f else 0.9f)
                val pillAppearance = remember { GlassAppearance().sizedFor(48.dp) }
                Box(
                    Modifier
                        .glass(
                            cornerRadius = 24.dp,
                            tint = pillTint,
                            appearance = pillAppearance,
                        )
                        .semantics { liveRegion = LiveRegionMode.Polite },
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = req.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = scheme.inverseOnSurface,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (req.actionLabel != null && req.onAction != null) {
                            Spacer(Modifier.width(8.dp))
                            TextButton(
                                onClick = {
                                    req.onAction.invoke()
                                    state.dismissSnackbar()
                                },
                            ) {
                                Text(
                                    text = req.actionLabel,
                                    color = scheme.inversePrimary,
                                )
                            }
                        }
                    }
                }
            }
        }

        // Tooltip overlay.
        AnimatedVisibility(
            visible = activeTooltip != null,
            enter = enter,
            exit = exit,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(horizontal = 24.dp, vertical = 80.dp),
        ) {
            activeTooltip?.let { req ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = scheme.inverseSurface,
                    modifier = Modifier
                        .clickable { state.dismissTooltip() }
                        .semantics {
                            liveRegion = LiveRegionMode.Polite
                            dismiss {
                                state.dismissTooltip()
                                true
                            }
                        },
                ) {
                    Text(
                        text = req.text,
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.inverseOnSurface,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    )
                }
            }
        }
    }
}
