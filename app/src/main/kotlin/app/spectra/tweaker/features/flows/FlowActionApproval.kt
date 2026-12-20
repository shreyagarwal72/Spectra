// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.flows

/**
 * Pure Kotlin safety guard for dangerous flow actions and imported flows.
 * Ensures shell/uninstall/clear-data/delete-file/SMS/call actions require explicit per-flow
 * approval, and imported flows always arrive disabled.
 */
object FlowActionApproval {
    fun dangerousActionsIn(rule: FlowRule): List<String> {
        val found = LinkedHashSet<String>()
        for (s in rule.steps) {
            if (FlowCapabilityRegistry.isDangerousAction(s.action.name)) found.add(s.action.name)
        }
        collectDangerousFromBlocks(rule.blocks, found)
        return found.toList()
    }

    private fun collectDangerousFromBlocks(blocks: List<FlowBlock>, out: MutableSet<String>) {
        for (b in blocks) {
            when (b) {
                is FlowBlock.Step -> if (FlowCapabilityRegistry.isDangerousAction(b.step.action.name)) out.add(b.step.action.name)
                is FlowBlock.If -> {
                    b.branches.forEach { collectDangerousFromBlocks(it.blocks, out) }
                    collectDangerousFromBlocks(b.elseBlocks, out)
                }
                is FlowBlock.ForEach -> collectDangerousFromBlocks(b.blocks, out)
                is FlowBlock.Repeat -> collectDangerousFromBlocks(b.blocks, out)
                is FlowBlock.While -> collectDangerousFromBlocks(b.blocks, out)
                is FlowBlock.TryCatch -> {
                    collectDangerousFromBlocks(b.tryBlocks, out)
                    collectDangerousFromBlocks(b.catchBlocks, out)
                }
                is FlowBlock.RunFlow, is FlowBlock.WaitUntil -> Unit
            }
        }
    }

    fun requiresApproval(rule: FlowRule, approvedFlowIds: Set<String>): Boolean =
        dangerousActionsIn(rule).isNotEmpty() && rule.id !in approvedFlowIds

    /** Sanitizes imported flows so they always arrive disabled until the user reviews them. */
    fun sanitizeForImport(rules: List<FlowRule>): List<FlowRule> =
        rules.map { it.copy(enabled = false) }

    /** Evaluates whether an action can execute on [sdkInt] and returns a skip result when unsupported. */
    fun checkSdkGuard(step: FlowStep, sdkInt: Int): StepResult? {
        val spec = FlowCapabilityRegistry.forAction(step.action.name)
        return if (sdkInt < spec.minSdk) {
            StepResult.skipped(step.id, step.action.name, "requires_sdk_${spec.minSdk}")
        } else {
            null
        }
    }
}
