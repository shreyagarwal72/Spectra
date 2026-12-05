// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.studio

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
    fun flagshipTweaksAreMergedWithAllTheirKeys() {
        val aod = OsTweakCatalog.byId("oplus_full_screen_aod")!!
        assertEquals(DeviceOs.COLOR_OS, aod.os)
        assertEquals(3, aod.writesFor("1").size)
        // Uses setprop, so it stays in Flagship Unlocks only.
        assertEquals(null, OsTweakCatalog.byId("xiaomi_blur"))
    }

    @Test
    fun oneUiOptionsAreHiddenElsewhere() {
        assertFalse(OsTweakCatalog.forOs(DeviceOs.ANY).any { it.os == DeviceOs.ONE_UI })
        assertEquals(DeviceOs.ONE_UI, DeviceOs.detect("Samsung"))
    }
}
