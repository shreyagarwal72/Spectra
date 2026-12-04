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

    @Test
    fun `beta detection follows 2-part stable vs 3-part beta from 2_0 onward`() {
        assertFalse(SelfUpdater.isBetaVersion("1.14.1"))
        assertFalse(SelfUpdater.isBetaVersion("2.0"))
        assertFalse(SelfUpdater.isBetaVersion("2.1"))
        assertFalse(SelfUpdater.isBetaVersion("3.0"))
        assertTrue(SelfUpdater.isBetaVersion("2.0.1"))
        assertTrue(SelfUpdater.isBetaVersion("2.0.8"))
        assertTrue(SelfUpdater.isBetaVersion("2.1.0"))
        assertTrue(SelfUpdater.isBetaVersion("v2.1.3"))
        assertTrue(SelfUpdater.isBetaVersion("2.1-beta1"))
    }

    @Test
    fun `versionCode formula matches major*100 + minor*10 + patch`() {
        fun computeCode(v: String): Int {
            val parts = v.split(".").map { it.toInt() }
            val major = parts[0]
            val minor = parts[1]
            val patch = if (parts.size == 3) parts[2] else 0
            return major * 100 + minor * 10 + patch
        }
        assertEquals(200, computeCode("2.0"))
        assertEquals(201, computeCode("2.0.1"))
        assertEquals(208, computeCode("2.0.8"))
        assertEquals(210, computeCode("2.1"))
        assertEquals(300, computeCode("3.0"))
    }
}
