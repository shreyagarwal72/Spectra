// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.controlcenter

import org.junit.Assert.assertEquals
import org.junit.Test

class CcMediaPositionTest {

    @Test
    fun playingProjectsWithSpeedAndClampsToDuration() {
        val pos = computeMediaPosition(
            playing = true,
            positionMs = 10_000L,
            durationMs = 60_000L,
            updatedAtElapsedMs = 1_000L,
            nowElapsedMs = 5_000L,
            speed = 1.5f,
        )
        assertEquals(16_000L, pos)

        val clamped = computeMediaPosition(
            playing = true,
            positionMs = 55_000L,
            durationMs = 60_000L,
            updatedAtElapsedMs = 1_000L,
            nowElapsedMs = 20_000L,
            speed = 1f,
        )
        assertEquals(60_000L, clamped)
    }

    @Test
    fun zeroUpdatedAtDoesNotJumpToDuration() {
        val pos = computeMediaPosition(
            playing = true,
            positionMs = 12_345L,
            durationMs = 180_000L,
            updatedAtElapsedMs = 0L,
            nowElapsedMs = 5_000_000L,
            speed = 1f,
        )
        assertEquals(12_345L, pos)
    }

    @Test
    fun pausedReturnsBasePosition() {
        val pos = computeMediaPosition(
            playing = false,
            positionMs = 42_000L,
            durationMs = 180_000L,
            updatedAtElapsedMs = 1_000L,
            nowElapsedMs = 90_000L,
            speed = 1f,
        )
        assertEquals(42_000L, pos)
    }
}
