// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.appupdater

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdaterHelperTest {

    @Test
    fun testCompareVersions() {
        // Standard numerical bumps
        assertTrue(AppUpdaterHelper.compareVersions("1.0.1", "1.0.0") > 0)
        assertTrue(AppUpdaterHelper.compareVersions("1.1.0", "1.0.9") > 0)
        assertTrue(AppUpdaterHelper.compareVersions("2.0.0", "1.99.99") > 0)
        assertEquals(0, AppUpdaterHelper.compareVersions("1.0.0", "1.0.0"))
        assertTrue(AppUpdaterHelper.compareVersions("1.0.0", "1.0.1") < 0)

        // Pre-release vs stable: stable is strictly higher
        assertTrue(AppUpdaterHelper.compareVersions("1.0.0", "1.0.0-beta") > 0)
        assertTrue(AppUpdaterHelper.compareVersions("1.0.0-beta2", "1.0.0-beta1") > 0)

        // With 'v' prefixes
        assertTrue(AppUpdaterHelper.compareVersions("v1.0.2", "1.0.1") > 0)
        assertTrue(AppUpdaterHelper.compareVersions("v1.0.0", "v1.0.0") == 0)
    }

    @Test
    fun testIsNewerVersion() {
        assertTrue(AppUpdaterHelper.isNewerVersion("1.0.1", "1.0.0"))
        assertFalse(AppUpdaterHelper.isNewerVersion("1.0.0", "1.0.0"))
        assertFalse(AppUpdaterHelper.isNewerVersion("0.9.9", "1.0.0"))
    }
}
