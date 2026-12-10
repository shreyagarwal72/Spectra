package app.spectra.tweaker.features.controlcenter

import org.junit.Assert.assertEquals
import org.junit.Test

class ShadeSettleTest {

    @Test
    fun `quick upward flick closes shade even near full progress`() {
        val target = computeSettleTarget(
            progress = 0.92f,
            velocityY = -280f,
            distancePx = 60f,
            durationMs = 200L,
            minQuickSwipePx = 48f,
            flingThresholdPxPerS = 1200f,
            closeFlingThresholdPxPerS = 320f,
            quickSwipeMaxMs = 420L,
        )
        assertEquals(0f, target, 0.001f)
    }

    @Test
    fun `slow drag near full progress with zero velocity stays open`() {
        val target = computeSettleTarget(
            progress = 0.88f,
            velocityY = 0f,
            distancePx = 20f,
            durationMs = 500L,
            minQuickSwipePx = 48f,
            flingThresholdPxPerS = 1200f,
            closeFlingThresholdPxPerS = 320f,
            quickSwipeMaxMs = 420L,
        )
        assertEquals(1f, target, 0.001f)
    }

    @Test
    fun `gentle upward drag below 85 percent closes shade`() {
        val target = computeSettleTarget(
            progress = 0.80f,
            velocityY = -150f,
            distancePx = 140f,
            durationMs = 550L,
            minQuickSwipePx = 48f,
            flingThresholdPxPerS = 380f,
            closeFlingThresholdPxPerS = 320f,
            quickSwipeMaxMs = 420L,
        )
        assertEquals(0f, target, 0.001f)
    }

    @Test
    fun `easy downward swipe opens shade without hard fling`() {
        val target = computeSettleTarget(
            progress = 0.18f,
            velocityY = 240f,
            distancePx = 56f,
            durationMs = 260L,
            minQuickSwipePx = 48f,
            flingThresholdPxPerS = 380f,
            closeFlingThresholdPxPerS = 320f,
            quickSwipeMaxMs = 420L,
        )
        assertEquals(1f, target, 0.001f)
    }
}
