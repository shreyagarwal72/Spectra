// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.flows

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FlowNfcLibraryTest {
    @Test
    fun enforcesSpectraMimeAndRejectsWebLinks() {
        assertTrue(FlowNfcLibrary.isValidSpectraMime("application/vnd.spectra.tag"))
        assertFalse(FlowNfcLibrary.isValidSpectraMime("text/plain"))
        assertFalse(FlowNfcLibrary.isAllowedPayload("https://example.com"))
        assertFalse(FlowNfcLibrary.isAllowedPayload("http://example.com"))
        assertTrue(FlowNfcLibrary.isAllowedPayload("spectra:tag:desk"))
    }

    @Test
    fun tagLibraryRoundTripsAndIncludesSixTemplates() {
        val tags = listOf(NfcTagRecord(id = "t1", uid = "AA:BB:CC", label = "Desk", payload = "desk", linkedFlowId = "f1"))
        val decoded = FlowNfcLibrary.decodeTags(FlowNfcLibrary.encodeTags(tags))
        assertEquals(tags, decoded)
        assertEquals(6, FlowNfcLibrary.starterTemplates().size)
        assertTrue(FlowNfcLibrary.starterTemplates().all { !it.enabled })
    }
}
