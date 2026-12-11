// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.fps

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.PixelFormat
import android.os.Build
import android.view.Gravity
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import app.spectra.tweaker.shizuku.ShizukuManager
import app.spectra.tweaker.shizuku.ShizukuProcessHelper
import app.spectra.tweaker.ui.m3e.SpectraExpressiveTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/**
 * Captures live FPS and frame time via `dumpsys SurfaceFlinger --latency` (Shizuku / ADB)
 * and displays a draggable M3E floating overlay pill.
 */
object LiveFpsOverlay {

    private var containerView: FrameLayout? = null
    private var owner: OverlayOwner? = null
    private var pollJob: Job? = null
    private var stopReceiver: BroadcastReceiver? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private const val CHANNEL_ID = "spectra_live_fps"
    private const val NOTIF_ID = 4102
    private const val ACTION_STOP = "app.spectra.tweaker.ACTION_STOP_LIVE_FPS"

    var currentFps by mutableIntStateOf(0)
        private set
    var frameTimeMs by mutableFloatStateOf(0f)
        private set
    val history = mutableStateListOf<Float>()

    fun isShowing(): Boolean = containerView != null

    fun start(context: Context) {
        if (containerView != null) return
        val app = context.applicationContext
        val wm = app.getSystemService(WindowManager::class.java) ?: return

        val lifecycleOwner = OverlayOwner().also { it.start() }
        owner = lifecycleOwner

        val density = app.resources.displayMetrics.density
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = (16 * density).toInt()
            y = (72 * density).toInt()
        }

        val container = FrameLayout(app).apply {
            setViewTreeLifecycleOwner(lifecycleOwner)
            setViewTreeSavedStateRegistryOwner(lifecycleOwner)
        }
        val compose = ComposeView(app).apply {
            setContent {
                SpectraExpressiveTheme(darkTheme = true) {
                    FpsPill(
                        fps = currentFps,
                        frameTimeMs = frameTimeMs,
                        history = history,
                        onDrag = { dx, dy ->
                            params.x += dx.roundToInt()
                            params.y += dy.roundToInt()
                            runCatching { wm.updateViewLayout(container, params) }
                        },
                    )
                }
            }
        }
        container.addView(compose)
        runCatching {
            wm.addView(container, params)
            containerView = container
        }

        showStopNotification(app)

        pollJob?.cancel()
        pollJob = scope.launch {
            while (isActive) {
                val sample = sampleSurfaceFlinger()
                if (sample != null) {
                    currentFps = sample.first
                    frameTimeMs = sample.second
                    history.add(sample.first.toFloat())
                    if (history.size > 30) history.removeAt(0)
                }
                delay(1000L)
            }
        }
    }

    fun stop(context: Context) {
        pollJob?.cancel()
        pollJob = null
        val app = context.applicationContext
        val wm = app.getSystemService(WindowManager::class.java)
        containerView?.let { v ->
            runCatching { wm?.removeViewImmediate(v) }
        }
        containerView = null
        owner?.stop()
        owner = null
        cancelStopNotification(app)
    }

    private fun showStopNotification(app: Context) {
        val nm = app.getSystemService(NotificationManager::class.java) ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val ch = NotificationChannel(CHANNEL_ID, "Live FPS Monitor", NotificationManager.IMPORTANCE_LOW)
            nm.createNotificationChannel(ch)
        }
        if (stopReceiver == null) {
            val rx = object : BroadcastReceiver() {
                override fun onReceive(context: Context, intent: Intent) {
                    stop(context)
                }
            }
            ContextCompat.registerReceiver(app, rx, IntentFilter(ACTION_STOP), ContextCompat.RECEIVER_NOT_EXPORTED)
            stopReceiver = rx
        }
        val stopIntent = PendingIntent.getBroadcast(
            app,
            0,
            Intent(ACTION_STOP).setPackage(app.packageName),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notif = NotificationCompat.Builder(app, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_info_details)
            .setContentTitle("Live FPS Monitor active")
            .setContentText("Tap Turn Off to hide the floating FPS overlay")
            .setOngoing(true)
            .addAction(0, "Turn Off", stopIntent)
            .build()
        runCatching { nm.notify(NOTIF_ID, notif) }
    }

    private fun cancelStopNotification(app: Context) {
        stopReceiver?.let {
            runCatching { app.unregisterReceiver(it) }
        }
        stopReceiver = null
        runCatching { app.getSystemService(NotificationManager::class.java)?.cancel(NOTIF_ID) }
    }

    private var lastSfCount: Long = -1L
    private var lastSfTimeNs: Long = 0L

    private suspend fun sampleSurfaceFlinger(): Pair<Int, Float>? = withContext(Dispatchers.IO) {
        if (!ShizukuManager.isReady()) return@withContext null

        // Primary: `service call SurfaceFlinger 1013` returns total page-flip count in Parcel word 2.
        val (scCode, scOut, _) = ShizukuProcessHelper.runCommandDetailed("service call SurfaceFlinger 1013")
        if (scCode == 0 && scOut.isNotBlank()) {
            val match = Regex("""Parcel\(\s*[0-9a-fA-F]+\s+([0-9a-fA-F]+)""").find(scOut)
            val count = match?.groupValues?.getOrNull(1)?.toLongOrNull(16)
            if (count != null) {
                val nowNs = System.nanoTime()
                val prevCount = lastSfCount
                val prevTime = lastSfTimeNs
                lastSfCount = count
                lastSfTimeNs = nowNs
                if (prevCount >= 0L && nowNs > prevTime) {
                    val dtSec = (nowNs - prevTime) / 1_000_000_000.0
                    val fps = ((count - prevCount) / dtSec).roundToInt().coerceIn(0, 240)
                    val ms = if (fps > 0) 1000f / fps else 0f
                    return@withContext fps to ms
                }
                return@withContext 0 to 0f
            }
        }

        // Fallback: `dumpsys SurfaceFlinger --latency`
        val (code, out, _) = ShizukuProcessHelper.runCommandDetailed("dumpsys SurfaceFlinger --latency")
        if (code != 0 || out.isBlank()) return@withContext null

        val timestampsNs = out.lineSequence()
            .drop(1) // first line is refresh period in ns
            .mapNotNull { line ->
                val parts = line.trim().split('\t', ' ')
                if (parts.size >= 2) parts[1].toLongOrNull() else null
            }
            .filter { it > 0L && it != Long.MAX_VALUE }
            .toList()

        if (timestampsNs.size < 2) return@withContext 0 to 0f
        val latest = timestampsNs.last()
        val oneSecAgo = latest - 1_000_000_000L
        val framesInLastSec = timestampsNs.count { it >= oneSecAgo }
        val avgMs = if (framesInLastSec > 0) 1000f / framesInLastSec else 0f
        framesInLastSec to avgMs
    }

    private class OverlayOwner : LifecycleOwner, SavedStateRegistryOwner {
        private val registry = LifecycleRegistry(this)
        private val savedState = SavedStateRegistryController.create(this)
        override val lifecycle: Lifecycle get() = registry
        override val savedStateRegistry: SavedStateRegistry get() = savedState.savedStateRegistry
        fun start() {
            savedState.performRestore(null)
            registry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
            registry.handleLifecycleEvent(Lifecycle.Event.ON_START)
            registry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
        }
        fun stop() {
            registry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
            registry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
            registry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        }
    }
}

@Composable
private fun FpsPill(
    fps: Int,
    frameTimeMs: Float,
    history: List<Float>,
    onDrag: (Float, Float) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = scheme.surfaceContainerHigh.copy(alpha = 0.90f),
        contentColor = scheme.onSurface,
        tonalElevation = 6.dp,
        shadowElevation = 8.dp,
        modifier = Modifier.pointerInput(Unit) {
            detectDragGestures { change, dragAmount ->
                change.consume()
                onDrag(dragAmount.x, dragAmount.y)
            }
        },
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Column {
                Text(
                    text = "$fps FPS",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = scheme.primary,
                )
                Text(
                    text = String.format("%.1f ms", frameTimeMs),
                    style = MaterialTheme.typography.labelSmall,
                    color = scheme.onSurfaceVariant,
                )
            }
            if (history.size >= 2) {
                val lineColor = scheme.primary
                Canvas(modifier = Modifier.width(48.dp).height(22.dp)) {
                    val maxFps = (history.maxOrNull() ?: 60f).coerceAtLeast(60f)
                    val path = Path()
                    history.forEachIndexed { idx, v ->
                        val x = idx.toFloat() / (history.size - 1).coerceAtLeast(1) * size.width
                        val y = size.height - (v / maxFps).coerceIn(0f, 1f) * size.height
                        if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
                    }
                    drawPath(path, lineColor, style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round))
                }
            }
        }
    }
}
