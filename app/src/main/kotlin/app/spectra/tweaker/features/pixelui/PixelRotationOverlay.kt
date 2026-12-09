// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.pixelui

import android.content.Context
import android.graphics.PixelFormat
import android.provider.Settings
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.Surface
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface as M3Surface
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import app.spectra.tweaker.shizuku.ShizukuManager
import app.spectra.tweaker.shizuku.ShizukuProcessHelper
import app.spectra.tweaker.ui.m3e.SpectraExpressiveTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Pixel Floating Rotate-Suggestion Button (FloatingRotationButton):
 * pops in the bottom-right corner for 5s; tapping rotates screen orientation without enabling Auto-Rotate.
 */
object PixelRotationOverlay {
    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private var rootView: FrameLayout? = null
    private var hideJob: Job? = null
    private var owner: OverlayLifecycleOwner? = null

    fun show(
        context: Context,
        targetRotation: Int = Surface.ROTATION_90,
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
                    var visible by remember { mutableStateOf(false) }
                    var rotated by remember { mutableStateOf(false) }
                    LaunchedEffect(Unit) { visible = true }
                    val spin by animateFloatAsState(
                        targetValue = if (rotated) 90f else 0f,
                        animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMedium),
                        label = "pixel_rot_spin",
                    )

                    AnimatedVisibility(
                        visible = visible,
                        enter = scaleIn(spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMediumLow)) + fadeIn(),
                        exit = scaleOut() + fadeOut(),
                    ) {
                        val scheme = MaterialTheme.colorScheme
                        M3Surface(
                            onClick = {
                                view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                                rotated = !rotated
                                val cur = runCatching {
                                    Settings.System.getInt(app.contentResolver, Settings.System.USER_ROTATION, Surface.ROTATION_0)
                                }.getOrDefault(Surface.ROTATION_0)
                                val next = if (cur == Surface.ROTATION_0) targetRotation else Surface.ROTATION_0
                                if (Settings.System.canWrite(app)) {
                                    runCatching {
                                        Settings.System.putInt(app.contentResolver, Settings.System.ACCELEROMETER_ROTATION, 0)
                                        Settings.System.putInt(app.contentResolver, Settings.System.USER_ROTATION, next)
                                    }
                                } else if (ShizukuManager.isShizukuReady()) {
                                    scope.launch(Dispatchers.IO) {
                                        ShizukuProcessHelper.runCommand(
                                            "settings put system accelerometer_rotation 0 && settings put system user_rotation $next",
                                        )
                                    }
                                }
                                scope.launch {
                                    delay(250L)
                                    dismiss(app)
                                }
                            },
                            shape = CircleShape,
                            color = scheme.primaryContainer,
                            contentColor = scheme.onPrimaryContainer,
                            tonalElevation = 6.dp,
                            shadowElevation = 8.dp,
                            modifier = Modifier
                                .padding(end = 20.dp, bottom = 28.dp)
                                .size(52.dp),
                        ) {
                            Icon(
                                Icons.Rounded.ScreenRotation,
                                contentDescription = "Rotate screen",
                                modifier = Modifier
                                    .padding(13.dp)
                                    .graphicsLayer { rotationZ = spin },
                            )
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
            hideJob = scope.launch {
                delay(5000L)
                dismiss(app)
            }
        }.onFailure {
            lifecycleOwner.stop()
            owner = null
        }
    }

    fun dismiss(context: Context) {
        hideJob?.cancel()
        hideJob = null
        val v = rootView ?: return
        rootView = null
        runCatching { context.getSystemService(WindowManager::class.java)?.removeView(v) }
        owner?.stop()
        owner = null
    }
}
