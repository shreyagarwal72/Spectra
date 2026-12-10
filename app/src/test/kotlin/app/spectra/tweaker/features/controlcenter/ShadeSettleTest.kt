package app.spectra.tweaker.features.controlcenter

import org.junit.Assert.assertEquals
import org.junit.Test

class ShadeSettleTest {

    @Test
    fun `quick upward flick closes shade even near full progress`() {
        val target = computeSettleTarget(
            progress = 0.88f,
            velocityY = -420f,
            distancePx = 90f,
            durationMs = 140L,
            minQuickSwipePx = 72f,
            flingThresholdPxPerS = 1200f,
            closeFlingThresholdPxPerS = 680f,
            quickSwipeMaxMs = 280L,
        )
        assertEquals(0f, target, 0.001f)
    }

    @Test
    fun `slow drag past 72 percent with downward or zero velocity stays open`() {
        val target = computeSettleTarget(
            progress = 0.80f,
            velocityY = 0f,
            distancePx = 20f,
            durationMs = 400L,
            minQuickSwipePx = 72f,
            flingThresholdPxPerS = 1200f,
            closeFlingThresholdPxPerS = 680f,
            quickSwipeMaxMs = 280L,
        )
        assertEquals(1f, target, 0.001f)
    }

    @Test
    fun `gentle upward drag below 72 percent closes shade`() {
        val target = computeSettleTarget(
            progress = 0.68f,
            velocityY = -220f,
            distancePx = 180f,
            durationMs = 500L,
            minQuickSwipePx = 72f,
            flingThresholdPxPerS = 1200f,
            closeFlingThresholdPxPerS = 680f,
            quickSwipeMaxMs = 280L,
        )
        assertEquals(0f, target, 0.001f)
    }
}
