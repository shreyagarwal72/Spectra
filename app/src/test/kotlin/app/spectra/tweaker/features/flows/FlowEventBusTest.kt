// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.flows

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FlowEventBusTest {
    @Test
    fun activeTriggersIncludesOnlyEnabledFlows() {
        val rules = listOf(
            FlowRule(id = "1", name = "A", trigger = FlowTrigger.SCREEN_ON, enabled = true),
            FlowRule(id = "2", name = "B", trigger = FlowTrigger.BATTERY_LOW, enabled = false),
        )
        val active = FlowEventBus().activeTriggers(rules)
        assertEquals(setOf(FlowTrigger.SCREEN_ON), active)
    }

    @Test
    fun routeFiltersByTriggerParamAndCooldown() {
        val bus = FlowEventBus()
        val rule = FlowRule(
            id = "wifi-home",
            name = "Home Wi-Fi",
            trigger = FlowTrigger.WIFI_CONNECTED,
            triggerParam = "HomeNet",
            cooldownSec = 10,
            enabled = true,
        )
        assertTrue(bus.route(FlowEvent(FlowTrigger.WIFI_CONNECTED, "CafeWifi", timestampMs = 1_000L), listOf(rule)).isEmpty())
        assertEquals(1, bus.route(FlowEvent(FlowTrigger.WIFI_CONNECTED, "HomeNet-5G", timestampMs = 2_000L), listOf(rule)).size)
        assertTrue(bus.route(FlowEvent(FlowTrigger.WIFI_CONNECTED, "HomeNet-5G", timestampMs = 5_000L), listOf(rule)).isEmpty())
        assertEquals(1, bus.route(FlowEvent(FlowTrigger.WIFI_CONNECTED, "HomeNet-5G", timestampMs = 15_000L), listOf(rule)).size)
    }
}
