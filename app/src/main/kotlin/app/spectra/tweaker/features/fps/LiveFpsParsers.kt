// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.fps

/** Frame statistics for one SurfaceFlinger layer over (at most) the last second. */
data class FrameStats(
    val fps: Int,
    val avgFrameMs: Float,
    val worstFrameMs: Float,
    /** Present time of the newest frame, CLOCK_MONOTONIC ns (same clock as System.nanoTime()). */
    val latestNs: Long,
)

/** Pure parsers for the shell output the FPS monitor reads, kept free of Android types so they can be unit tested. */
object FpsParsers {

    private val focusRegex = Regex("""\bu\d+\s+([A-Za-z0-9_.]+)/""")
    private val parcelRegex = Regex("""Parcel\(\s*[0-9a-fA-F]+\s+([0-9a-fA-F]+)""")
    private const val STALE_AFTER_NS = 1_500_000_000L
    private const val WINDOW_NS = 1_000_000_000L

    /** `mCurrentFocus=Window{1a2b u0 com.pkg/com.pkg.Main}` -> `com.pkg`; `mCurrentFocus=null` -> null. */
    fun focusedPackage(out: String): String? = focusRegex.find(out)?.groupValues?.get(1)

    /**
     * Layers of [pkg] from `dumpsys SurfaceFlinger --list`, best first: SurfaceView layers (games, video)
     * before the activity's own window layer. Helper layers (Background/Bounds/Dim) are skipped.
     */
    fun layerCandidates(list: String, pkg: String): List<String> {
        val layers = list.lineSequence()
            .map { layerName(it) }
            .filter { it.contains(pkg) }
            .filterNot { it.startsWith("Background for") || it.startsWith("Bounds for") || it.contains("Dim layer") }
            .toList()
        return layers.filter { it.startsWith("SurfaceView") } + layers.filter { !it.startsWith("SurfaceView") }
    }

    private val wrappedLayer = Regex("""^RequestedLayerState\{(.+?#\d+)(?:\s.*)?\}$""")

    /** Android 14+ wraps `--list` rows in `RequestedLayerState{name#id parentId=..}`; `--latency` needs the bare name. */
    fun layerName(row: String): String {
        val line = row.trim()
        return wrappedLayer.find(line)?.groupValues?.get(1) ?: line
    }

    /** Total presented frames per layer of [pkg] in `dumpsys SurfaceFlinger --timestats -dump`. */
    fun timeStatsFrames(dump: String, pkg: String): Map<String, Long> {
        val totals = HashMap<String, Long>()
        var layer: String? = null
        for (raw in dump.lineSequence()) {
            val line = raw.trim()
            if (line.startsWith("layerName =")) {
                layer = line.substringAfter('=').trim().takeIf { it.contains("$pkg/") }
            } else if (line.startsWith("totalFrames =")) {
                val name = layer ?: continue
                val frames = line.substringAfter('=').trim().toLongOrNull() ?: continue
                totals[name] = (totals[name] ?: 0L) + frames
            }
        }
        return totals
    }

    /**
     * Parses `dumpsys SurfaceFlinger --latency <layer>`: line 1 is the refresh period, then up to 127 rows of
     * `desiredPresent actualPresent frameReady`. Returns null when there are not enough valid rows (no data).
     * A layer whose newest frame is older than 1.5 s reports 0 FPS instead of replaying old frames.
     */
    fun parseLatency(out: String, nowNs: Long): FrameStats? {
        val present = out.lineSequence()
            .drop(1)
            .mapNotNull { line ->
                val parts = line.trim().split(Regex("\\s+"))
                if (parts.size >= 2) parts[1].toLongOrNull() else null
            }
            .filter { it > 0L && it != Long.MAX_VALUE }
            .toList()
        if (present.size < 2) return null
        val latest = present.max()
        if (nowNs - latest > STALE_AFTER_NS) return FrameStats(0, 0f, 0f, latest)
        val window = present.filter { it >= latest - WINDOW_NS }.sorted()
        if (window.size < 2) return FrameStats(0, 0f, 0f, latest)
        val spanSec = (window.last() - window.first()) / 1_000_000_000.0
        if (spanSec <= 0.0) return null
        val gapsMs = window.zipWithNext { a, b -> (b - a) / 1_000_000f }
        val fps = Math.round((window.size - 1) / spanSec).toInt().coerceIn(0, 240)
        return FrameStats(fps, gapsMs.average().toFloat(), gapsMs.max(), latest)
    }

    /** Page-flip counter from `service call SurfaceFlinger 1013`, as an unsigned 32-bit value. */
    fun parseFlipCount(out: String): Long? =
        parcelRegex.find(out)?.groupValues?.getOrNull(1)?.toLongOrNull(16)?.and(0xFFFFFFFFL)

    /** Flips between two counter reads, tolerating 32-bit wrap-around. */
    fun flipDelta(prev: Long, now: Long): Long = (now - prev) and 0xFFFFFFFFL

    /** Single-quotes [s] for `sh -c`. */
    fun shQuote(s: String): String = "'" + s.replace("'", "'\\''") + "'"
}
