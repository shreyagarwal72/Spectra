package app.spectra.tweaker.features.controlcenter

import org.junit.Assert.assertEquals
import org.junit.Test

class TileCategoryTest {

    @Test
    fun `categoryOf maps built-in tiles to Pixel TileCategory buckets`() {
        assertEquals("Connectivity", CcTiles.categoryOf(CcTiles.INTERNET))
        assertEquals("Display", CcTiles.categoryOf(CcTiles.DARK))
        assertEquals("Privacy", CcTiles.categoryOf(CcTiles.MIC_ACCESS))
        assertEquals("Accessibility", CcTiles.categoryOf(CcTiles.EXTRA_DIM))
        assertEquals("Utilities", CcTiles.categoryOf(CcTiles.FLASHLIGHT))
    }
}
