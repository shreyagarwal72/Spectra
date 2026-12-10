package app.spectra.tweaker.features.controlcenter

import org.junit.Assert.assertEquals
import org.junit.Test

class TorchHelperTest {

    @Test
    fun `torchPercentage maps levels cleanly and clamps bounds`() {
        assertEquals(0, CcActions.torchPercentage(0, 4))
        assertEquals(25, CcActions.torchPercentage(1, 4))
        assertEquals(50, CcActions.torchPercentage(2, 4))
        assertEquals(75, CcActions.torchPercentage(3, 4))
        assertEquals(100, CcActions.torchPercentage(4, 4))
        assertEquals(100, CcActions.torchPercentage(10, 4))
        assertEquals(0, CcActions.torchPercentage(1, 0))
    }
}
