// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.fps

import android.content.Context
import android.graphics.PixelFormat
import android.os.SystemClock
import android.view.Gravity
import android.view.WindowManager
import android.widget.FrameLayout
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
import app.spectra.tweaker.ui.m3e.TrText as Text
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

/** What the overlay is currently able to show. */
enum class FpsStatus { Starting, NeedsShizuku, NoData, Active }

/**
 * Live FPS / frame-time overlay. Samples the FOREGROUND app's SurfaceFlinger layer through Shizuku
 * (`dumpsys SurfaceFlinger --latency <layer>`), and falls back to the global page-flip counter
 * ("Screen" FPS) when no layer data is available. Shown as a draggable M3E pill; the foreground
 * service [LiveFpsService] owns the notification and keeps the process alive.
 */
object LiveFpsOverlay {

    private var containerView: FrameLayout? = null
    private var owner: OverlayOwner? = null
    private var pollJob: Job? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private const val INTERVAL_MS = 1000L

    var currentFps by mutableIntStateOf(0)
        private set
    var frameTimeMs by mutableFloatStateOf(0f)
        private set
    var worstFrameMs by mutableFloatStateOf(0f)
        private set
    var status by mutableStateOf(FpsStatus.Starting)
        private set
    /** Short label of what is measured: the app package, or "Screen". */
    var sourceLabel by mutableStateOf("")
        private set
    var showing by mutableStateOf(false)
        private set
    val history = mutableStateListOf<Float>()

    fun isShowing(): Boolean = showing

    fun start(context: Context) {
        if (containerView != null) return
        val app = context.applicationContext
        val wm = app.getSystemService(WindowManager::class.java) ?: return

        resetState()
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
                        worstFrameMs = worstFrameMs,
                        status = status,
                        sourceLabel = sourceLabel,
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
        val added = runCatching { wm.addView(container, params) }.isSuccess
        if (!added) {
            // Overlay permission missing or window refused: do not pretend to be running.
            owner?.stop()
            owner = null
            return
        }
        containerView = container
        showing = true

        pollJob?.cancel()
        pollJob = scope.launch {
            while (isActive) {
                val tickStart = SystemClock.elapsedRealtime()
                applySample(sample(app))
                // Fixed cadence: subtract the time the shell commands took so the interval does not drift.
                delay((INTERVAL_MS - (SystemClock.elapsedRealtime() - tickStart)).coerceAtLeast(200L))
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
        showing = false
        owner?.stop()
        owner = null
        resetState()
        scope.launch(Dispatchers.IO) {
            if (ShizukuManager.isReady()) sh("dumpsys SurfaceFlinger --timestats -disable -clear")
        }
    }

    private fun resetState() {
        currentFps = 0
        frameTimeMs = 0f
        worstFrameMs = 0f
        status = FpsStatus.Starting
        sourceLabel = ""
        history.clear()
        lastFlipCount = -1L
        lastFlipTimeMs = 0L
        cachedPkg = null
        cachedLayer = null
        idleTicks = 0
        statsPkg = null
        statsFrames = emptyMap()
        statsTimeMs = 0L
    }

    private class Sample(val status: FpsStatus, val fps: Int = 0, val avgMs: Float = 0f, val worstMs: Float = 0f, val label: String = "")

    private fun applySample(s: Sample) {
        status = s.status
        sourceLabel = s.label
        if (s.status == FpsStatus.Active) {
            currentFps = s.fps
            frameTimeMs = s.avgMs
            worstFrameMs = s.worstMs
            history.add(s.fps.toFloat())
            if (history.size > 30) history.removeAt(0)
        } else {
            currentFps = 0
            frameTimeMs = 0f
            worstFrameMs = 0f
        }
    }

    private var lastFlipCount = -1L
    private var lastFlipTimeMs = 0L
    private var cachedPkg: String? = null
    private var cachedLayer: String? = null
    private var idleTicks = 0

    private fun sh(command: String): String {
        // stderr is merged so a full error pipe cannot block the read; timeout stops a hung dumpsys.
        val process = ShizukuProcessHelper.newProcess(arrayOf("sh", "-c", "timeout 3 $command 2>&1")) ?: return ""
        return try {
            process.inputStream.bufferedReader().use { it.readText() }.trim()
        } catch (_: Exception) {
            ""
        } finally {
            runCatching { process.destroy() }
        }
    }

    private var statsPkg: String? = null
    private var statsFrames = emptyMap<String, Long>()
    private var statsTimeMs = 0L

    /** Second source for devices where `--latency` is empty: frame count growth of the busiest app layer. */
    private fun timeStatsFps(pkg: String): Int? {
        sh("dumpsys SurfaceFlinger --timestats -enable")
        val frames = FpsParsers.timeStatsFrames(sh("dumpsys SurfaceFlinger --timestats -dump"), pkg)
        val now = SystemClock.elapsedRealtime()
        val previous = if (statsPkg == pkg) statsFrames else emptyMap()
        val elapsed = now - statsTimeMs
        statsPkg = pkg
        statsFrames = frames
        statsTimeMs = now
        val delta = frames.mapNotNull { (name, count) -> previous[name]?.let { count - it } }.maxOrNull()
        if (delta == null || delta < 0 || elapsed <= 0) return null
        return (delta * 1000.0 / elapsed).roundToInt().coerceAtMost(240)
    }

    private suspend fun sample(app: Context): Sample = withContext(Dispatchers.IO) {
        if (!ShizukuManager.isReady()) return@withContext Sample(FpsStatus.NeedsShizuku)

        // 1) Foreground app layer.
        val pkg = FpsParsers.focusedPackage(sh("dumpsys window | grep mCurrentFocus"))
        if (pkg != null) {
            val stats = measureApp(pkg)
            if (stats != null && stats.fps > 0) {
                return@withContext Sample(FpsStatus.Active, stats.fps, stats.avgFrameMs, stats.worstFrameMs, pkg)
            }
            val counted = timeStatsFps(pkg)
            if (counted != null) {
                val ms = if (counted > 0) 1000f / counted else 0f
                return@withContext Sample(FpsStatus.Active, counted, ms, ms, pkg)
            }
            if (stats != null) return@withContext Sample(FpsStatus.Active, 0, label = pkg)
        }

        // 2) Fallback: whole-screen page flips ("Screen" FPS).
        val flips = FpsParsers.parseFlipCount(sh("service call SurfaceFlinger 1013"))
        if (flips != null) {
            val nowMs = SystemClock.elapsedRealtime()
            val prev = lastFlipCount
            val prevMs = lastFlipTimeMs
            lastFlipCount = flips
            lastFlipTimeMs = nowMs
            if (prev >= 0L && nowMs > prevMs) {
                val fps = (FpsParsers.flipDelta(prev, flips) * 1000.0 / (nowMs - prevMs)).roundToInt().coerceIn(0, 240)
                val ms = if (fps > 0) 1000f / fps else 0f
                return@withContext Sample(FpsStatus.Active, fps, ms, ms, "Screen")
            }
            return@withContext Sample(FpsStatus.Starting, label = "Screen")
        }
        Sample(FpsStatus.NoData)
    }

    private fun latencyFor(layer: String): FrameStats? =
        FpsParsers.parseLatency(sh("dumpsys SurfaceFlinger --latency ${FpsParsers.shQuote(layer)}"), System.nanoTime())

    /** Frame stats for [pkg]; re-picks the best layer when the app changes or the layer has gone quiet. */
    private fun measureApp(pkg: String): FrameStats? {
        val layer = cachedLayer
        if (pkg == cachedPkg && layer != null && idleTicks < 3) {
            val stats = latencyFor(layer)
            if (stats != null) {
                idleTicks = if (stats.fps == 0) idleTicks + 1 else 0
                return stats
            }
        }
        // (Re)select: the layer with the freshest frame wins (SurfaceView for games/video, window layer for UI).
        var best: Pair<String, FrameStats>? = null
        for (candidate in FpsParsers.layerCandidates(sh("dumpsys SurfaceFlinger --list"), pkg).take(4)) {
            val stats = latencyFor(candidate) ?: continue
            if (best == null || stats.latestNs > best.second.latestNs) best = candidate to stats
        }
        cachedPkg = pkg
        cachedLayer = best?.first
        idleTicks = 0
        return best?.second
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
    worstFrameMs: Float,
    status: FpsStatus,
    sourceLabel: String,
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
                    text = when (status) {
                        FpsStatus.Active -> "$fps FPS"
                        FpsStatus.NeedsShizuku -> "Needs Shizuku"
                        FpsStatus.NoData -> "No data"
                        FpsStatus.Starting -> "Measuring…"
                    },
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = if (status == FpsStatus.Active) scheme.primary else scheme.onSurfaceVariant,
                )
                if (status == FpsStatus.Active) {
                    Text(
                        text = String.format(java.util.Locale.US, "%.1f ms · max %.0f", frameTimeMs, worstFrameMs),
                        style = MaterialTheme.typography.labelSmall,
                        color = scheme.onSurfaceVariant,
                    )
                }
                if (sourceLabel.isNotEmpty()) {
                    Text(
                        text = sourceLabel.substringAfterLast('.'),
                        style = MaterialTheme.typography.labelSmall,
                        color = scheme.onSurfaceVariant.copy(alpha = 0.7f),
                        maxLines = 1,
                    )
                }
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
