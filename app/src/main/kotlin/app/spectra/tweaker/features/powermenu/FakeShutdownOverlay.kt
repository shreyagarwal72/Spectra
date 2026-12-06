// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.powermenu

import android.content.Context
import android.graphics.PixelFormat
import android.media.AudioManager
import android.os.Build
import android.provider.Settings
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import app.spectra.tweaker.features.intruder.IntruderService
import app.spectra.tweaker.ui.m3e.SpectraExpressiveTheme
import kotlinx.coroutines.delay

/**
 * Native Fake Shutdown overlay:
 * - True immersive fullscreen (hides status & navigation bars)
 * - Mutes ring/notification/media audio while active and restores on exit
 * - Triggers IntruderService capture on activation
 * - Requires 5 taps to exit
 */
object FakeShutdownOverlay {

    private var overlayView: FrameLayout? = null
    private var lifecycleOwner: OverlayLifecycleOwner? = null
    private var savedVolumes: Map<Int, Int> = emptyMap()

    fun isShowing(): Boolean = overlayView != null

    fun show(context: Context): Boolean {
        if (overlayView != null) return true
        val appCtx = context.applicationContext
        if (!Settings.canDrawOverlays(appCtx)) {
            Toast.makeText(appCtx, "Overlay permission required for Fake Shutdown", Toast.LENGTH_SHORT).show()
            return false
        }

        muteAudio(appCtx)
        runCatching { IntruderService.onFailedUnlock(appCtx) }

        val wm = appCtx.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        val owner = OverlayLifecycleOwner().also {
            it.performRestore()
            it.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
            it.handleLifecycleEvent(Lifecycle.Event.ON_START)
            it.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
        }
        lifecycleOwner = owner

        val container = FrameLayout(appCtx).apply {
            setViewTreeLifecycleOwner(owner)
            setViewTreeSavedStateRegistryOwner(owner)
            @Suppress("DEPRECATION")
            systemUiVisibility = (
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or
                    View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
                    View.SYSTEM_UI_FLAG_FULLSCREEN or
                    View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION or
                    View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                )
        }

        val composeView = ComposeView(appCtx).apply {
            setContent {
                SpectraExpressiveTheme {
                    var poweredOff by remember { mutableStateOf(false) }
                    var tapCount by remember { mutableIntStateOf(0) }

                    LaunchedEffect(Unit) {
                        delay(2500L)
                        poweredOff = true
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black)
                            .pointerInput(Unit) {
                                detectTapGestures(
                                    onTap = {
                                        tapCount += 1
                                        if (tapCount >= 5) {
                                            dismiss(appCtx)
                                        }
                                    },
                                )
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (!poweredOff) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(40.dp),
                                    color = Color.White,
                                    strokeWidth = 3.dp,
                                )
                                Spacer(modifier = Modifier.height(16.dp))
                                Text(
                                    text = "Powering off\u2026",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Color.White,
                                )
                            }
                        }
                    }
                }
            }
        }
        container.addView(composeView)

        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            type,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                WindowManager.LayoutParams.FLAG_FULLSCREEN or
                WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON,
            PixelFormat.OPAQUE,
        )

        wm.addView(container, params)
        overlayView = container
        return true
    }

    fun dismiss(context: Context) {
        val view = overlayView ?: return
        val appCtx = context.applicationContext
        restoreAudio(appCtx)
        val wm = appCtx.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        runCatching { wm.removeViewImmediate(view) }
        lifecycleOwner?.apply {
            handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
            handleLifecycleEvent(Lifecycle.Event.ON_STOP)
            handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        }
        overlayView = null
        lifecycleOwner = null
    }

    private fun muteAudio(context: Context) {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        val streams = listOf(
            AudioManager.STREAM_RING,
            AudioManager.STREAM_NOTIFICATION,
            AudioManager.STREAM_MUSIC,
        )
        savedVolumes = streams.associateWith { am.getStreamVolume(it) }
        streams.forEach { stream ->
            runCatching { am.setStreamVolume(stream, 0, 0) }
        }
    }

    private fun restoreAudio(context: Context) {
        if (savedVolumes.isEmpty()) return
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        savedVolumes.forEach { (stream, vol) ->
            runCatching { am.setStreamVolume(stream, vol, 0) }
        }
        savedVolumes = emptyMap()
    }

    private class OverlayLifecycleOwner : LifecycleOwner, SavedStateRegistryOwner {
        private val registry = LifecycleRegistry(this)
        private val savedStateController = SavedStateRegistryController.create(this)
        override val lifecycle: Lifecycle get() = registry
        override val savedStateRegistry: SavedStateRegistry get() = savedStateController.savedStateRegistry
        fun performRestore() = savedStateController.performRestore(null)
        fun handleLifecycleEvent(event: Lifecycle.Event) = registry.handleLifecycleEvent(event)
    }
}
