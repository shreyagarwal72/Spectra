// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.flows

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FlowActionApprovalTest {
    @Test
    fun importedFlowsAlwaysArriveDisabled() {
        val rules = listOf(
            FlowRule(id = "r1", name = "One", trigger = FlowTrigger.SCREEN_ON, enabled = true),
            FlowRule(id = "r2", name = "Two", trigger = FlowTrigger.BATTERY_LOW, enabled = true),
        )
        val sanitized = FlowActionApproval.sanitizeForImport(rules)
        assertTrue(sanitized.all { !it.enabled })
    }

    @Test
    fun dangerousActionsRequirePerFlowApproval() {
        val safe = FlowRule(
            id = "safe",
            name = "Toast",
            trigger = FlowTrigger.MANUAL_ONLY,
            steps = listOf(FlowStep(action = FlowAction.SHOW_TOAST)),
        )
        assertFalse(FlowActionApproval.requiresApproval(safe, emptySet()))

        val riskyAction = FlowAction.entries.firstOrNull { FlowCapabilityRegistry.isDangerousAction(it.name) }
        if (riskyAction != null) {
            val risky = FlowRule(
                id = "risky",
                name = "Risky",
                trigger = FlowTrigger.MANUAL_ONLY,
                steps = listOf(FlowStep(action = riskyAction)),
            )
            assertTrue(FlowActionApproval.requiresApproval(risky, emptySet()))
            assertFalse(FlowActionApproval.requiresApproval(risky, setOf("risky")))
            assertEquals(listOf(riskyAction.name), FlowActionApproval.dangerousActionsIn(risky))
        }
    }
}
