// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.pixelui

import android.content.Context
import android.graphics.PixelFormat
import android.view.Gravity
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.setViewTreeLifecycleOwner
import android.widget.Toast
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
import kotlin.math.roundToInt

/**
 * Pixel Screen-Record Countdown (3..2..1) & Floating Stop Pill (screenrecord):
 * counts down with M3E scale transitions, then becomes a draggable recording timer pill.
 */
object PixelScreenRecordOverlay {
    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private var rootView: FrameLayout? = null
    private var owner: OverlayLifecycleOwner? = null
    private var recJob: Job? = null
    private var lastOutPath: String? = null

    fun show(
        context: Context,
        onStop: () -> Unit = {},
        windowType: Int = WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
    ) {
        val app = context.applicationContext
        val wm = app.getSystemService(WindowManager::class.java) ?: return
        dismiss(app)

        val lifecycleOwner = OverlayLifecycleOwner().also { it.start() }
        owner = lifecycleOwner

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            windowType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.END
            x = 24
            y = 48
        }

        val container = FrameLayout(app).apply {
            setViewTreeLifecycleOwner(lifecycleOwner)
            setViewTreeSavedStateRegistryOwner(lifecycleOwner)
        }
        val compose = ComposeView(app).apply {
            setContent {
                SpectraExpressiveTheme {
                    var countdown by remember { mutableIntStateOf(3) }
                    var elapsedSec by remember { mutableIntStateOf(0) }
                    LaunchedEffect(Unit) {
                        for (c in 3 downTo 1) {
                            countdown = c
                            delay(900L)
                        }
                        countdown = 0
                        if (ShizukuManager.isShizukuReady()) {
                            val outPath = "/sdcard/Movies/Spectra_${System.currentTimeMillis() / 1000L}.mp4"
                            lastOutPath = outPath
                            recJob?.cancel()
                            recJob = scope.launch(Dispatchers.IO) {
                                ShizukuProcessHelper.runCommand("mkdir -p /sdcard/Movies && screenrecord --time-limit 180 $outPath")
                            }
                        }
                        while (true) {
                            delay(1000L)
                            elapsedSec++
                        }
                    }

                    val scheme = MaterialTheme.colorScheme
                    Surface(
                        shape = CircleShape,
                        color = scheme.errorContainer,
                        contentColor = scheme.onErrorContainer,
                        tonalElevation = 6.dp,
                        shadowElevation = 8.dp,
                        modifier = Modifier
                            .pointerInput(Unit) {
                                detectDragGestures { change, drag ->
                                    change.consume()
                                    params.x = (params.x - drag.x.roundToInt()).coerceAtLeast(0)
                                    params.y = (params.y + drag.y.roundToInt()).coerceAtLeast(0)
                                    runCatching { wm.updateViewLayout(container, params) }
                                }
                            },
                    ) {
                        AnimatedContent(
                            targetState = countdown > 0,
                            transitionSpec = { (fadeIn() + scaleIn(initialScale = 0.85f)).togetherWith(fadeOut() + scaleOut()) },
                            label = "pixel_rec_state",
                        ) { counting ->
                            if (counting) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Icon(Icons.Rounded.FiberManualRecord, null, tint = scheme.error, modifier = Modifier.size(16.dp))
                                    Text(
                                        "Starting in $countdown",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                            } else {
                                val min = elapsedSec / 60
                                val sec = elapsedSec % 60
                                val timeText = String.format(java.util.Locale.US, "%02d:%02d", min, sec)
                                Row(
                                    modifier = Modifier
                                        .clickable {
                                            if (ShizukuManager.isShizukuReady()) {
                                                scope.launch(Dispatchers.IO) {
                                                    ShizukuProcessHelper.runCommand("pkill -INT screenrecord")
                                                }
                                                lastOutPath?.let { p ->
                                                    Toast.makeText(app, "Saved: $p", Toast.LENGTH_SHORT).show()
                                                }
                                            }
                                            recJob?.cancel()
                                            recJob = null
                                            onStop()
                                            dismiss(app)
                                        }
                                        .padding(start = 12.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(Icons.Rounded.FiberManualRecord, null, tint = scheme.error, modifier = Modifier.size(14.dp))
                                    Text(timeText, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                    Box(
                                        Modifier.size(26.dp).clip(CircleShape).background(scheme.error),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(Icons.Rounded.Stop, contentDescription = "Stop", tint = scheme.onError, modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        container.addView(compose)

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
