// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.flows

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FlowCapabilitiesTest {
    @Test
    fun registryCoversAllTriggersConditionsAndActions() {
        assertEquals(FlowTrigger.entries.size, FlowCapabilityRegistry.allTriggers().size)
        assertEquals(FlowConditionType.entries.size, FlowCapabilityRegistry.allConditions().size)
        assertEquals(FlowAction.entries.size, FlowCapabilityRegistry.allActions().size)
    }

    @Test
    fun dangerousAndPlayFlavorGatingWork() {
        val shellSpec = FlowCapabilityRegistry.forAction("RUN_SHELL")
        assertTrue(shellSpec.dangerous)
        assertTrue(shellSpec.needsShizuku)

        val smsSpec = FlowCapabilityRegistry.forAction("SEND_SMS")
        assertTrue(smsSpec.dangerous)
        assertFalse(FlowCapabilityRegistry.isAllowedInFlavor(smsSpec, isPlayStore = true))
        assertTrue(FlowCapabilityRegistry.isAllowedInFlavor(smsSpec, isPlayStore = false))
    }

    @Test
    fun spectraFeatureRegistryIncludesCoreFeatures() {
        listOf(
            "back_tap", "flip_to_dnd", "motion_alert", "intruder_selfie",
            "sos", "notification_hub", "freezer", "temp_permissions", "charge_limit",
        ).forEach { id ->
            assertNotNull("Missing feature $id", SpectraFeatureRegistry.byId(id))
        }
    }
}
