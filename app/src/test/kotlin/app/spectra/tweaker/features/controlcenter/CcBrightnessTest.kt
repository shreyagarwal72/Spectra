// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.controlcenter

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CcBrightnessTest {

    @Test
    fun aospNormalizedBoundsRoundTrip() {
        val bounds = CcBrightness.Bounds(min = 0.02f, max = 1.0f, currentBrightness = null)
        assertTrue(bounds.isNormalized)

        val linear = CcBrightness.gammaToLinear(0.5f, bounds.min, bounds.max)
        assertEquals(0.5f, CcBrightness.linearToGamma(linear, bounds.min, bounds.max), 0.001f)
        assertTrue(CcBrightness.intSettingFor(linear, bounds) in 1..255)
    }

    @Test
    fun oplusNonNormalizedBoundsRoundTrip() {
        val bounds = CcBrightness.Bounds(min = 6.0f, max = 9114.0f, currentBrightness = 569.0f)
        assertFalse(bounds.isNormalized)

        val slider = CcBrightness.sliderFromSystemValues(
            bounds = bounds,
            sysFloat = Float.NaN,
            intVal = 569,
            auto = false,
            adj = Float.NaN,
        )
        assertTrue("Expected slider in (0.3, 0.7), got $slider", slider in 0.3f..0.7f)

        val backToLinear = CcBrightness.gammaToLinear(slider, bounds.min, bounds.max)
        assertEquals(569.0f, backToLinear, 2.0f)
        assertEquals(569, CcBrightness.intSettingFor(backToLinear, bounds))
    }

    @Test
    fun oplusFallbackWithoutCurrentBrightnessUsesIntSetting() {
        val bounds = CcBrightness.Bounds(min = 6.0f, max = 9114.0f, currentBrightness = null)
        val slider = CcBrightness.sliderFromSystemValues(
            bounds = bounds,
            sysFloat = Float.NaN,
            intVal = 569,
            auto = false,
            adj = 569.0f,
        )
        val backToLinear = CcBrightness.gammaToLinear(slider, bounds.min, bounds.max)
        assertEquals(569.0f, backToLinear, 2.0f)
    }

    @Test
    fun oplusAutoModeUsesDisplayRangeNotMinusOneToOne() {
        val bounds = CcBrightness.Bounds(min = 6.0f, max = 9114.0f, currentBrightness = null)
        val slider = CcBrightness.sliderFromSystemValues(
            bounds = bounds,
            sysFloat = Float.NaN,
            intVal = 569,
            auto = true,
            adj = 569.0f,
        )
        val backToLinear = CcBrightness.gammaToLinear(slider, bounds.min, bounds.max)
        assertEquals(569.0f, backToLinear, 2.0f)
    }

    @Test
    fun manualModeFollowsTargetSettingNotRampingValue() {
        val bounds = CcBrightness.Bounds(min = 0.0f, max = 1.0f, currentBrightness = 0.2f)
        val slider = CcBrightness.sliderFromSystemValues(
            bounds = bounds,
            sysFloat = 0.6f,
            intVal = 150,
            auto = false,
            adj = Float.NaN,
        )
        assertEquals(0.6f, CcBrightness.gammaToLinear(slider, bounds.min, bounds.max), 0.01f)
    }
}
