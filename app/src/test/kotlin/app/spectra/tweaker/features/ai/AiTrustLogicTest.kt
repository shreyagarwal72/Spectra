// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AiTrustLogicTest {
    private var t = 1_000_000L
    private val s = AiTrustLogic { t }

    @Test fun inactiveUntilStarted() {
        assertFalse(s.isActive())
    }

    @Test fun expiresOnTimer() {
        s.start(15)
        assertTrue(s.isActive())
        t += 14 * 60_000L
        assertTrue(s.isActive())
        t += 2 * 60_000L
        assertFalse(s.isActive())
        assertEquals(0L, s.remainingMs())
    }

    @Test fun threeFailuresEndSession() {
        s.start(15)
        assertFalse(s.recordResult(false))
        assertFalse(s.recordResult(false))
        assertFalse(s.recordResult(true))
        assertFalse(s.recordResult(false))
        assertFalse(s.recordResult(false))
        assertTrue(s.recordResult(false))
        assertFalse(s.isActive())
    }

    @Test fun awayLongerThanTwoMinutesEnds() {
        s.start(30)
        s.onBackground()
        t += 60_000L
        assertFalse(s.onForeground())
        assertTrue(s.isActive())
        s.onBackground()
        t += 3 * 60_000L
        assertTrue(s.onForeground())
        assertFalse(s.isActive())
    }

    @Test fun durationIsClamped() {
        s.start(500)
        assertEquals(60 * 60_000L, s.remainingMs())
    }
}
