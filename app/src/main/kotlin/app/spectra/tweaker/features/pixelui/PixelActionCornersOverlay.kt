// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.pixelui

import android.content.Context
import android.graphics.PixelFormat
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Screenshot
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import app.spectra.tweaker.features.controlcenter.CcActions
import app.spectra.tweaker.features.controlcenter.CcTiles
import app.spectra.tweaker.services.SpectraAccessibilityService
import app.spectra.tweaker.ui.m3e.SpectraExpressiveTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Pixel Action Corners (actioncorner): floating M3E quick-action corner bar
 * with tactile spring press feedback for Screenshot, Flashlight, Quick Note & Control Center.
 */
object PixelActionCornersOverlay {
    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private var rootView: FrameLayout? = null
    private var owner: OverlayLifecycleOwner? = null

    val isShowing: Boolean get() = rootView != null

    fun toggle(context: Context) {
        if (isShowing) dismiss(context) else show(context)
    }

    fun show(
        context: Context,
        windowType: Int = WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
    ) {
        val app = context.applicationContext
        val wm = app.getSystemService(WindowManager::class.java) ?: return
        dismiss(app)

        val lifecycleOwner = OverlayLifecycleOwner().also { it.start() }
        owner = lifecycleOwner

        val container = FrameLayout(app).apply {
            setViewTreeLifecycleOwner(lifecycleOwner)
            setViewTreeSavedStateRegistryOwner(lifecycleOwner)
        }
        val compose = ComposeView(app).apply {
            setContent {
                SpectraExpressiveTheme {
                    val view = LocalView.current
                    val scheme = MaterialTheme.colorScheme
                    var torchOn by remember { mutableStateOf(false) }

                    val actions: List<Triple<ImageVector, String, () -> Unit>> = listOf(
                        Triple(Icons.Rounded.Screenshot, "Screenshot") {
                            val a11y = SpectraAccessibilityService.instance
                            if (a11y != null) PixelScreenshotOverlay.captureAndShow(a11y)
                            else PixelScreenshotOverlay.showPreview(app, null, null)
                        },
                        Triple(Icons.Rounded.FlashlightOn, "Flashlight") {
                            torchOn = !torchOn
                            scope.launch { CcActions.setToggle(app, CcTiles.FLASHLIGHT, torchOn) }
                        },
                        Triple(Icons.Rounded.EditNote, "Quick Note") {
                            PixelQuickNoteOverlay.show(app)
                        },
                        Triple(Icons.Rounded.GridView, "Control Center") {
                            SpectraAccessibilityService.instance?.openControlCenter()
                        },
                    )

                    Row(
                        modifier = Modifier
                            .padding(end = 14.dp, bottom = 92.dp)
                            .clip(RoundedCornerShape(24.dp))
                            .background(scheme.surfaceContainerHigh.copy(alpha = 0.92f))
                            .padding(6.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        actions.forEach { (icon, desc, onClick) ->
                            val interaction = remember { MutableInteractionSource() }
                            val pressed by interaction.collectIsPressedAsState()
                            val scale by animateFloatAsState(
                                targetValue = if (pressed) 0.88f else 1f,
                                animationSpec = spring(stiffness = Spring.StiffnessMedium),
                                label = "corner_scale",
                            )
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .graphicsLayer { scaleX = scale; scaleY = scale }
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(scheme.secondaryContainer)
                                    .clickable(interactionSource = interaction, indication = null) {
                                        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                        onClick()
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(icon, contentDescription = desc, tint = scheme.onSecondaryContainer, modifier = Modifier.size(20.dp))
                            }
                        }
                    }
                }
            }
        }
        container.addView(compose)

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            windowType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.BOTTOM or Gravity.END
        }

        runCatching {
            wm.addView(container, params)
            rootView = container
        }.onFailure {
            lifecycleOwner.stop()
            owner = null
        }
    }

    fun dismiss(context: Context) {
        val v = rootView ?: return
        rootView = null
        runCatching { context.getSystemService(WindowManager::class.java)?.removeView(v) }
        owner?.stop()
        owner = null
    }
}
