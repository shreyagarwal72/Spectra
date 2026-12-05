// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.appprofiles

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class OsTweakCatalogTest {
    @Test
    fun sanitizeDropsUnknownIdsAndValues() {
        val input = mapOf("clock_seconds" to "1", "oneui_motion" to "2; reboot", "unknown" to "1")
        assertEquals(mapOf("clock_seconds" to "1"), OsTweakCatalog.sanitize(input))
    }

    @Test
    fun oneUiOptionsAreHiddenElsewhere() {
        assertFalse(OsTweakCatalog.forOs(ProfileOs.ANY).any { it.os == ProfileOs.ONE_UI })
        assertEquals(ProfileOs.ONE_UI, ProfileOs.detect("Samsung"))
    }
}
