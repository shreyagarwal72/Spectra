// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.controlcenter

import kotlin.math.abs

/** Geometry and side configuration for Control Center top-edge pull detection. */
data class CcTriggerConfig(
    val side: String,
    val widthFraction: Float,
    val edgeHeightPx: Int,
    val screenWidthPx: Int,
    val touchSlopPx: Float,
)

/**
 * Pure Kotlin gesture recognizer for Control Center top-edge pulls.
 *
 * Shared between the in-app [ControlCenterEdgeZone] overlay and the shell-uid
 * [CcInputMonitorService] so both paths enforce identical edge bounds, split-zone
 * mapping, and tightened downward-slope criteria.
 */
class CcPullRecognizer(private val listener: Listener) {

    interface Listener {
        fun onTouchDown(panel: Int)
        fun onPullStart(panel: Int): Boolean
        fun onPullProgress(dyPx: Float)
        fun onPullEnd(velocityY: Float, distancePx: Float, durationMs: Long)
        fun onTouchAbandoned(rejected: Boolean)
    }

    private var active = false
    private var pulling = false
    private var rejected = false
    private var panel = ControlCenterController.PANEL_CONTROLS
    private var downX = 0f
    private var downY = 0f
    private var downTimeMs = 0L
    private var prevY = 0f
    private var prevTimeMs = 0L
    private var lastVy = 0f
    private var pullStartDy = 0f

    val isPulling: Boolean get() = pulling
    val isActive: Boolean get() = active

    fun onDown(
        x: Float,
        y: Float,
        eventTimeMs: Long,
        cfg: CcTriggerConfig,
        requireEdgeBounds: Boolean,
    ): Boolean {
        if (requireEdgeBounds && !isInZone(x, y, cfg)) {
            active = false
            return false
        }
        active = true
        pulling = false
        rejected = false
        panel = panelForX(x, cfg)
        downX = x
        downY = y
        downTimeMs = eventTimeMs
        prevY = y
        prevTimeMs = eventTimeMs
        lastVy = 0f
        pullStartDy = 0f
        listener.onTouchDown(panel)
        return true
    }

    fun onPointerDown(pointerCount: Int) {
        if (active && !pulling && pointerCount >= 2) {
            panel = ControlCenterController.PANEL_CONTROLS
        }
    }

    fun onMove(x: Float, y: Float, eventTimeMs: Long, touchSlopPx: Float): Boolean {
        if (!active) return false
        val slop = touchSlopPx.coerceAtLeast(1f)
        if (eventTimeMs > prevTimeMs) {
            val dtSec = (eventTimeMs - prevTimeMs) / 1000f
            val instVy = (y - prevY) / dtSec
            lastVy = if (lastVy == 0f) instVy else (lastVy * 0.4f + instVy * 0.6f)
            prevY = y
            prevTimeMs = eventTimeMs
        }

        val dy = y - downY
        val dx = x - downX
        if (!pulling && !rejected) {
            if (abs(dx) > slop * 1.2f && abs(dx) > abs(dy) * 1.25f) {
                rejected = true
                return false
            }
            if (dy < -slop) {
                rejected = true
                return false
            }
            // Allow natural one-handed thumb pulls from top corners while avoiding horizontal swipes.
            if (dy > slop * 0.35f && dy >= abs(dx) * 0.75f) {
                pulling = listener.onPullStart(panel)
                rejected = !pulling
                if (pulling) pullStartDy = dy
            }
        }
        if (pulling) {
            val ramp = ((dy - pullStartDy) / slop).coerceIn(0f, 1f)
            listener.onPullProgress((dy * ramp).coerceAtLeast(0f))
        }
        return pulling
    }

    fun onUpOrCancel(
        x: Float,
        y: Float,
        eventTimeMs: Long,
        isCancel: Boolean,
        touchSlopPx: Float,
        velocityOverrideY: Float? = null,
    ) {
        if (!active) return
        active = false
        val slop = touchSlopPx.coerceAtLeast(1f)
        val distancePx = y - downY
        val dx = x - downX
        val durationMs = (eventTimeMs - downTimeMs).coerceAtLeast(1L)

        if (!pulling && !rejected && !isCancel &&
            distancePx > slop * 0.35f && distancePx >= abs(dx) * 0.75f
        ) {
            pulling = listener.onPullStart(panel)
            if (pulling) listener.onPullProgress(distancePx.coerceAtLeast(0f))
        }

        if (pulling) {
            val fallbackVy = distancePx * 1000f / durationMs
            val rawVy = velocityOverrideY ?: lastVy
            val vy = if (abs(rawVy) < 100f && abs(fallbackVy) > abs(rawVy)) fallbackVy else rawVy
            listener.onPullEnd(
                velocityY = if (isCancel && distancePx <= slop) 0f else vy,
                distancePx = distancePx,
                durationMs = durationMs,
            )
        } else {
            listener.onTouchAbandoned(rejected = rejected || distancePx > slop * 0.5f || abs(dx) > slop * 0.5f)
        }
        pulling = false
    }

    companion object {
        fun isInZone(x: Float, y: Float, cfg: CcTriggerConfig): Boolean {
            if (y < 0f || y > cfg.edgeHeightPx.toFloat()) return false
            val w = cfg.screenWidthPx.toFloat()
            if (w <= 0f) return false
            val frac = cfg.widthFraction.coerceIn(0.2f, 1f)
            return when (cfg.side) {
                CcPrefs.ZONE_LEFT -> x in 0f..(w * frac)
                CcPrefs.ZONE_RIGHT -> x in (w * (1f - frac))..w
                else -> x in 0f..w
            }
        }

        fun panelForX(x: Float, cfg: CcTriggerConfig): Int {
            val splitX = cfg.screenWidthPx / 2f
            return when {
                cfg.side == CcPrefs.ZONE_FULL -> ControlCenterController.PANEL_NOTIFICATIONS
                cfg.side == CcPrefs.ZONE_LEFT -> ControlCenterController.PANEL_NOTIFICATIONS
                cfg.side == CcPrefs.ZONE_SPLIT && x < splitX -> ControlCenterController.PANEL_NOTIFICATIONS
                else -> ControlCenterController.PANEL_CONTROLS
            }
        }
    }
}
