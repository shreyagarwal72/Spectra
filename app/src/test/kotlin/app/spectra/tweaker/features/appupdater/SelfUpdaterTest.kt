// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.appupdater

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SelfUpdaterTest {

    @Test
    fun testCompareVersions() {
        // Standard numerical bumps
        assertTrue(SelfUpdater.compareVersions("1.0.1", "1.0.0") > 0)
        assertTrue(SelfUpdater.compareVersions("1.1.0", "1.0.9") > 0)
        assertTrue(SelfUpdater.compareVersions("2.0.0", "1.99.99") > 0)
        assertEquals(0, SelfUpdater.compareVersions("1.0.0", "1.0.0"))
        assertTrue(SelfUpdater.compareVersions("1.0.0", "1.0.1") < 0)

        // Pre-release vs stable: stable is strictly higher
        assertTrue(SelfUpdater.compareVersions("1.0.0", "1.0.0-beta") > 0)
        assertTrue(SelfUpdater.compareVersions("1.0.0-beta2", "1.0.0-beta1") > 0)

        // With 'v' prefixes
        assertTrue(SelfUpdater.compareVersions("v1.0.2", "1.0.1") > 0)
        assertTrue(SelfUpdater.compareVersions("v1.0.0", "v1.0.0") == 0)
    }

    @Test
    fun testIsNewerVersion() {
        assertTrue(SelfUpdater.compareVersions("1.0.1", "1.0.0") > 0)
        assertFalse(SelfUpdater.compareVersions("1.0.0", "1.0.0") > 0)
        assertFalse(SelfUpdater.compareVersions("0.9.9", "1.0.0") > 0)
    }

    @Test
    fun `multi digit components compare numerically`() {
        assertTrue(SelfUpdater.compareVersions("1.10.0", "1.9.1") > 0)
        assertTrue(SelfUpdater.compareVersions("v1.9.1", "1.10.0") < 0)
    }
}
