// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.controlcenter

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CcPullRecognizerTest {

    private val defaultCfg = CcTriggerConfig(
        side = CcPrefs.ZONE_SPLIT,
        widthFraction = 0.5f,
        edgeHeightPx = 96,
        screenWidthPx = 1080,
        touchSlopPx = 24f,
    )

    private class RecordingListener(private val acceptPull: Boolean = true) : CcPullRecognizer.Listener {
        var downPanel: Int? = null
        var pullStartPanel: Int? = null
        val progressValues = mutableListOf<Float>()
        var pullEndVelocity: Float? = null
        var pullEndDistance: Float? = null
        var abandonedCount = 0
        var abandonedRejected = false

        override fun onTouchDown(panel: Int) {
            downPanel = panel
        }

        override fun onPullStart(panel: Int): Boolean {
            pullStartPanel = panel
            return acceptPull
        }

        override fun onPullProgress(dyPx: Float) {
            progressValues.add(dyPx)
        }

        override fun onPullEnd(velocityY: Float, distancePx: Float, durationMs: Long) {
            pullEndVelocity = velocityY
            pullEndDistance = distancePx
        }

        override fun onTouchAbandoned(rejected: Boolean) {
            abandonedCount++
            abandonedRejected = rejected
        }
    }

    @Test
    fun splitZoneMapsLeftToNotificationsAndRightToControls() {
        val leftListener = RecordingListener()
        val leftRecognizer = CcPullRecognizer(leftListener)
        assertTrue(leftRecognizer.onDown(200f, 30f, 100L, defaultCfg, requireEdgeBounds = true))
        assertEquals(ControlCenterController.PANEL_NOTIFICATIONS, leftListener.downPanel)

        val rightListener = RecordingListener()
        val rightRecognizer = CcPullRecognizer(rightListener)
        assertTrue(rightRecognizer.onDown(800f, 30f, 100L, defaultCfg, requireEdgeBounds = true))
        assertEquals(ControlCenterController.PANEL_CONTROLS, rightListener.downPanel)
    }

    @Test
    fun edgeBoundsRejectTouchesBelowStatusBar() {
        val listener = RecordingListener()
        val recognizer = CcPullRecognizer(listener)
        assertFalse(recognizer.onDown(800f, 150f, 100L, defaultCfg, requireEdgeBounds = true))
        assertEquals(null, listener.downPanel)
    }

    @Test
    fun verticalPullStartsAndStreamsProgress() {
        val listener = RecordingListener()
        val recognizer = CcPullRecognizer(listener)
        assertTrue(recognizer.onDown(800f, 20f, 100L, defaultCfg, requireEdgeBounds = true))

        assertFalse(recognizer.onMove(800f, 30f, 110L, defaultCfg.touchSlopPx))
        assertTrue(recognizer.onMove(802f, 50f, 120L, defaultCfg.touchSlopPx))
        assertEquals(ControlCenterController.PANEL_CONTROLS, listener.pullStartPanel)

        assertTrue(recognizer.onMove(803f, 100f, 136L, defaultCfg.touchSlopPx))
        assertTrue(listener.progressValues.isNotEmpty())

        recognizer.onUpOrCancel(803f, 160f, 160L, isCancel = false, touchSlopPx = defaultCfg.touchSlopPx)
        assertEquals(140f, listener.pullEndDistance!!, 0.01f)
        assertTrue(listener.pullEndVelocity!! > 0f)
        assertEquals(0, listener.abandonedCount)
    }

    @Test
    fun diagonalAndHorizontalSwipesAreRejected() {
        val listener = RecordingListener()
        val recognizer = CcPullRecognizer(listener)
        assertTrue(recognizer.onDown(800f, 20f, 100L, defaultCfg, requireEdgeBounds = true))

        // 45-degree diagonal (dx=40, dy=40) should not trigger pull because dy < 1.25 * |dx|.
        assertFalse(recognizer.onMove(840f, 60f, 120L, defaultCfg.touchSlopPx))
        assertEquals(null, listener.pullStartPanel)

        // Pure horizontal swipe rejects immediately.
        assertFalse(recognizer.onMove(880f, 65f, 140L, defaultCfg.touchSlopPx))
        recognizer.onUpOrCancel(900f, 65f, 160L, isCancel = false, touchSlopPx = defaultCfg.touchSlopPx)
        assertEquals(null, listener.pullStartPanel)
        assertEquals(1, listener.abandonedCount)
        assertTrue(listener.abandonedRejected)
    }

    @Test
    fun quickTapAbandonsWithoutRejection() {
        val listener = RecordingListener()
        val recognizer = CcPullRecognizer(listener)
        assertTrue(recognizer.onDown(800f, 20f, 100L, defaultCfg, requireEdgeBounds = false))
        recognizer.onUpOrCancel(802f, 23f, 140L, isCancel = false, touchSlopPx = defaultCfg.touchSlopPx)
        assertEquals(null, listener.pullStartPanel)
        assertEquals(1, listener.abandonedCount)
        assertFalse(listener.abandonedRejected)
    }

    @Test
    fun cancelEndsPullWithZeroVelocity() {
        val listener = RecordingListener()
        val recognizer = CcPullRecognizer(listener)
        recognizer.onDown(800f, 20f, 100L, defaultCfg, requireEdgeBounds = true)
        recognizer.onMove(800f, 70f, 120L, defaultCfg.touchSlopPx)
        recognizer.onUpOrCancel(800f, 120f, 140L, isCancel = true, touchSlopPx = defaultCfg.touchSlopPx)
        assertEquals(0f, listener.pullEndVelocity!!, 0.01f)
    }
}
