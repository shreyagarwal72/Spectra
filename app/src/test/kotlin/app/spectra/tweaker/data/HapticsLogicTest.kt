// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.data

import app.spectra.tweaker.data.HapticsLogic.Plan
import app.spectra.tweaker.data.HapticsLogic.Primitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HapticsLogicTest {
    private val all = Primitive.entries.toSet()

    @Test
    fun intensityChangesEveryPatternWithPrimitivesOrAmplitude() {
        (HapticsLogic.TAP_PATTERNS + HapticsLogic.SCROLL_PATTERNS).forEach {
            assertTrue(it, HapticsLogic.intensityMatters(it, all, true))
            assertTrue(it, HapticsLogic.intensityMatters(it, emptySet(), true))
        }
    }

    @Test
    fun intensityHiddenOnBasicMotors() {
        HapticsLogic.TAP_PATTERNS.forEach { assertFalse(it, HapticsLogic.intensityMatters(it, emptySet(), false)) }
    }

    @Test
    fun customUsesChosenAmplitude() {
        assertEquals(Plan.OneShot(20, 200), HapticsLogic.plan("Custom", 200, all, true))
    }

    @Test
    fun throttleDropsBursts() {
        val t = HapticsLogic.Throttle(80)
        assertTrue(t.allow(1_000))
        assertFalse(t.allow(1_079))
        assertTrue(t.allow(1_080))
    }
}
