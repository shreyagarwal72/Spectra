// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.flows

import java.util.concurrent.ConcurrentHashMap

/** Normalized event published into [FlowEventBus] by any system or Spectra event source. */
data class FlowEvent(
    val trigger: FlowTrigger,
    val payload: String = "",
    val extras: Map<String, String> = emptyMap(),
    val timestampMs: Long = System.currentTimeMillis(),
)

/**
 * Pure Kotlin single event bus and router for Flows.
 * Computes the minimal set of event sources required by enabled flows and routes events
 * with per-rule cooldown filtering.
 */
class FlowEventBus {
    private val lastFiredMs = ConcurrentHashMap<String, Long>()

    /** Returns only triggers actively used by at least one enabled flow. */
    fun activeTriggers(rules: List<FlowRule>): Set<FlowTrigger> =
        rules.asSequence().filter { it.enabled }.map { it.trigger }.toSet()

    /** Returns enabled rules matching [event] whose cooldown has elapsed. */
    fun route(event: FlowEvent, rules: List<FlowRule>): List<FlowRule> {
        val matched = ArrayList<FlowRule>()
        for (rule in rules) {
            if (!rule.enabled || rule.trigger != event.trigger) continue
            if (rule.triggerParam.isNotBlank() &&
                !event.payload.contains(rule.triggerParam, ignoreCase = true)
            ) {
                continue
            }
            val prev = lastFiredMs[rule.id] ?: Long.MIN_VALUE
            val cooldownMs = rule.cooldownSec.toLong() * 1000L
            if (prev != Long.MIN_VALUE && event.timestampMs - prev < cooldownMs) continue
            lastFiredMs[rule.id] = event.timestampMs
            matched.add(rule)
        }
        return matched
    }

    fun resetCooldowns() = lastFiredMs.clear()
}
