// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.controlcenter

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class CcTilesTest {

    @Test
    fun mapsFirstPartyAndOemSystemSpecs() {
        assertEquals(CcTiles.DARK, CcTiles.mapSystemSpec("darkmode"))
        assertEquals(CcTiles.RINGER_MODE, CcTiles.mapSystemSpec("ringermode"))
        assertEquals(CcTiles.NIGHT_LIGHT, CcTiles.mapSystemSpec("autoscreentemperature"))
        assertEquals(CcTiles.AUTO_BRIGHTNESS, CcTiles.mapSystemSpec("auto_brightness"))
        assertEquals(CcTiles.DREAM, CcTiles.mapSystemSpec("dream"))
        assertEquals(CcTiles.NOTES, CcTiles.mapSystemSpec("notes"))
    }

    @Test
    fun mapsAndRoundTripsCustomTileSpecs() {
        val raw = "wifi,darkmode,ringermode,custom(com.google.android.gms/.nearby.sharing.SharingTileService)"
        val layout = CcTiles.fromSystemSpecsOrNull(raw, CC_STYLE_17)
        assertNotNull(layout)
        val ids = layout!!.map { it.id }
        assertEquals(
            listOf(
                CcTiles.INTERNET,
                CcTiles.DARK,
                CcTiles.RINGER_MODE,
                "c!com.google.android.gms!com.google.android.gms.nearby.sharing.SharingTileService",
            ),
            ids,
        )
        assertEquals(
            "internet,dark,ringermode,custom(com.google.android.gms/com.google.android.gms.nearby.sharing.SharingTileService)",
            CcTiles.toSystemSpecs(layout),
        )
    }
}
