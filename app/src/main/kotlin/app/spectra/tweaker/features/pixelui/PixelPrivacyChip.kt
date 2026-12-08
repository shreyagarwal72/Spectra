// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.pixelui

import android.content.Context
import android.graphics.PixelFormat
import android.view.Gravity
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.unit.dp
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import app.spectra.tweaker.ui.m3e.SpectraExpressiveTheme
import kotlinx.coroutines.delay

/**
 * Pixel-style top-right Ongoing Privacy Pill (OngoingPrivacyChip):
 * expands with Camera/Mic icons for 2.5s, then shrinks to a compact dot.
 */
object PixelPrivacyChip {
    private var rootView: FrameLayout? = null
    private var owner: OverlayLifecycleOwner? = null

    fun show(
        context: Context,
        cameraActive: Boolean,
        micActive: Boolean,
        windowType: Int = WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
    ) {
        val app = context.applicationContext
        if (!cameraActive && !micActive) {
            dismiss(app)
            return
        }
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
                    var expanded by remember { mutableStateOf(true) }
                    LaunchedEffect(cameraActive, micActive) {
                        expanded = true
                        delay(2500L)
                        expanded = false
                    }
                    val scheme = MaterialTheme.colorScheme
                    Box(
                        modifier = Modifier
                            .padding(top = 10.dp, end = 14.dp)
                            .clip(CircleShape)
                            .background(scheme.tertiary)
                            .animateContentSize(spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow)),
                    ) {
                        AnimatedContent(
                            targetState = expanded,
                            transitionSpec = { fadeIn().togetherWith(fadeOut()) },
                            label = "pixel_privacy_chip",
                        ) { isWide ->
                            if (isWide) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    if (cameraActive) {
                                        Icon(Icons.Rounded.Videocam, null, tint = scheme.onTertiary, modifier = Modifier.size(14.dp))
                                    }
                                    if (micActive) {
                                        Icon(Icons.Rounded.Mic, null, tint = scheme.onTertiary, modifier = Modifier.size(14.dp))
                                    }
                                }
                            } else {
                                Box(Modifier.padding(4.dp).size(8.dp))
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
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.END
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
