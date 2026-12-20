// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.flows

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FlowEntryPointsTest {
    @Test
    fun deepLinkParsesIdTokenAndParams() {
        val req = FlowEntryPoints.parseDeepLink("spectra://flow/run?id=night&token=secret123456&mode=dim")
        assertNotNull(req)
        assertEquals("night", req!!.flowId)
        assertEquals("secret123456", req.token)
        assertEquals(mapOf("mode" to "dim"), req.params)
        assertNull(FlowEntryPoints.parseDeepLink("spectra://flow/run?id=night"))
        assertNull(FlowEntryPoints.parseDeepLink("https://example.com"))
    }

    @Test
    fun tokenAuthAndWebhookDefaultsAreSafe() {
        assertFalse(FlowWebhookConfig().enabled)
        assertFalse(FlowWebhookConfig(enabled = true, token = "short").isReady())
        assertTrue(FlowWebhookConfig(enabled = true, token = "very-long-secret-token").isReady())
        val req = FlowTriggerRequest("f1", "very-long-secret-token", "webhook")
        assertTrue(FlowEntryPoints.authorize(req, "very-long-secret-token"))
        assertFalse(FlowEntryPoints.authorize(req, "wrong-token"))
        assertEquals(8, FlowEntryPoints.QS_POOL_SIZE)
    }
}
