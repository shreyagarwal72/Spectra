// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.flows

import java.util.concurrent.atomic.AtomicBoolean

/** Safety limits and timeouts enforced by [FlowBlockRunner]. */
data class FlowExecutionPolicy(
    val maxLoopIterations: Int = 100,
    val maxRecursionDepth: Int = 8,
    val stepTimeoutMs: Long = 30_000L,
    val flowTimeoutMs: Long = 120_000L,
)

/** Cooperative kill switch checked before every block, step, and loop iteration. */
class FlowKillSwitch {
    private val cancelled = AtomicBoolean(false)
    fun cancel() { cancelled.set(true) }
    fun reset() { cancelled.set(false) }
    fun isCancelled(): Boolean = cancelled.get()
}

/** Result of running a block tree via [FlowBlockRunner]. */
data class FlowBlockRunOutcome(
    val results: List<StepResult>,
    val aborted: Boolean = false,
    val abortReason: String? = null,
)

/**
 * Pure Kotlin block-tree interpreter for Flows Engine v3.
 * Uses explicit non-default function parameters to avoid the Kotlin 2.4.21 suspend default-lambda compiler bug.
 */
object FlowBlockRunner {
    fun run(
        blocks: List<FlowBlock>,
        vars: FlowVarStore,
        mode: FlowRunMode,
        policy: FlowExecutionPolicy,
        killSwitch: FlowKillSwitch,
        evalLeaf: (ConditionNode.Leaf) -> Boolean,
        execStep: (FlowStep, FlowVarStore) -> StepResult,
        resolveSubFlow: (String) -> List<FlowBlock>?,
        sleepMs: (Long) -> Unit,
        clockMs: () -> Long,
    ): FlowBlockRunOutcome {
        val results = ArrayList<StepResult>()
        val deadline = clockMs() + policy.flowTimeoutMs
        val abortReason = execList(
            blocks = blocks,
            vars = vars,
            mode = mode,
            policy = policy,
            killSwitch = killSwitch,
            depth = 0,
            deadlineMs = deadline,
            evalLeaf = evalLeaf,
            execStep = execStep,
            resolveSubFlow = resolveSubFlow,
            sleepMs = sleepMs,
            clockMs = clockMs,
            results = results,
        )
        return FlowBlockRunOutcome(results, aborted = abortReason != null, abortReason = abortReason)
    }

    private fun execList(
        blocks: List<FlowBlock>,
        vars: FlowVarStore,
        mode: FlowRunMode,
        policy: FlowExecutionPolicy,
        killSwitch: FlowKillSwitch,
        depth: Int,
        deadlineMs: Long,
        evalLeaf: (ConditionNode.Leaf) -> Boolean,
        execStep: (FlowStep, FlowVarStore) -> StepResult,
        resolveSubFlow: (String) -> List<FlowBlock>?,
        sleepMs: (Long) -> Unit,
        clockMs: () -> Long,
        results: MutableList<StepResult>,
    ): String? {
        for (block in blocks) {
            if (killSwitch.isCancelled()) return "cancelled"
            if (clockMs() > deadlineMs) return "flow_timeout"
            val abort = execBlock(
                block, vars, mode, policy, killSwitch, depth, deadlineMs,
                evalLeaf, execStep, resolveSubFlow, sleepMs, clockMs, results,
            )
            if (abort != null) return abort
        }
        return null
    }

    private fun execBlock(
        block: FlowBlock,
        vars: FlowVarStore,
        mode: FlowRunMode,
        policy: FlowExecutionPolicy,
        killSwitch: FlowKillSwitch,
        depth: Int,
        deadlineMs: Long,
        evalLeaf: (ConditionNode.Leaf) -> Boolean,
        execStep: (FlowStep, FlowVarStore) -> StepResult,
        resolveSubFlow: (String) -> List<FlowBlock>?,
        sleepMs: (Long) -> Unit,
        clockMs: () -> Long,
        results: MutableList<StepResult>,
    ): String? {
        val evalExpr: (String) -> Boolean = { expr -> FlowExprEvaluator.evalBoolean(expr, vars.snapshotAll()) }
        return when (block) {
            is FlowBlock.Step -> {
                val res = if (mode == FlowRunMode.DRY_RUN) {
                    StepResult.skipped(block.step.id, block.step.action.name, "dry_run")
                } else {
                    execStep(block.step, vars)
                }
                results.add(res)
                if (res.status == StepStatus.FAILED && block.step.onError == StepErrorMode.STOP) {
                    "step_failed:${block.step.id}"
                } else {
                    null
                }
            }
            is FlowBlock.If -> {
                val matched = block.branches.firstOrNull { it.condition.evaluate(evalLeaf, evalExpr) }
                val target = matched?.blocks ?: block.elseBlocks
                if (target.isEmpty()) null else execList(
                    target, vars, mode, policy, killSwitch, depth, deadlineMs,
                    evalLeaf, execStep, resolveSubFlow, sleepMs, clockMs, results,
                )
            }
            is FlowBlock.ForEach -> {
                val raw = FlowExprEvaluator.evalString(block.itemsExpr, vars.snapshotAll())
                val items = if (raw.isBlank()) emptyList() else raw.split(',').map { it.trim() }.filter { it.isNotEmpty() }
                val limit = minOf(block.maxIterations, policy.maxLoopIterations)
                for ((idx, item) in items.withIndex()) {
                    if (idx >= limit) break
                    if (killSwitch.isCancelled()) return "cancelled"
                    if (clockMs() > deadlineMs) return "flow_timeout"
                    vars.set(block.itemVar, item, FlowVarScope.LOCAL)
                    val abort = execList(
                        block.blocks, vars, mode, policy, killSwitch, depth, deadlineMs,
                        evalLeaf, execStep, resolveSubFlow, sleepMs, clockMs, results,
                    )
                    if (abort != null) return abort
                }
                null
            }
            is FlowBlock.Repeat -> {
                val rawCount = FlowExprEvaluator.eval(block.countExpr, vars.snapshotAll())
                val count = when (rawCount) {
                    is Number -> rawCount.toInt()
                    is String -> rawCount.trim().toIntOrNull() ?: 0
                    else -> 0
                }.coerceIn(0, minOf(block.maxIterations, policy.maxLoopIterations))
                for (i in 0 until count) {
                    if (killSwitch.isCancelled()) return "cancelled"
                    if (clockMs() > deadlineMs) return "flow_timeout"
                    vars.set(block.indexVar, i.toString(), FlowVarScope.LOCAL)
                    val abort = execList(
                        block.blocks, vars, mode, policy, killSwitch, depth, deadlineMs,
                        evalLeaf, execStep, resolveSubFlow, sleepMs, clockMs, results,
                    )
                    if (abort != null) return abort
                }
                null
            }
            is FlowBlock.While -> {
                val limit = minOf(block.maxIterations, policy.maxLoopIterations)
                var iter = 0
                while (iter < limit && block.condition.evaluate(evalLeaf, evalExpr)) {
                    if (killSwitch.isCancelled()) return "cancelled"
                    if (clockMs() > deadlineMs) return "flow_timeout"
                    val abort = execList(
                        block.blocks, vars, mode, policy, killSwitch, depth, deadlineMs,
                        evalLeaf, execStep, resolveSubFlow, sleepMs, clockMs, results,
                    )
                    if (abort != null) return abort
                    iter++
                }
                null
            }
            is FlowBlock.TryCatch -> {
                val tryResults = ArrayList<StepResult>()
                val abort = try {
                    execList(
                        block.tryBlocks, vars, mode, policy, killSwitch, depth, deadlineMs,
                        evalLeaf, execStep, resolveSubFlow, sleepMs, clockMs, tryResults,
                    )
                } catch (e: Throwable) {
                    "exception:${e.message ?: e::class.simpleName}"
                }
                results.addAll(tryResults)
                val failed = abort != null && abort != "cancelled" && abort != "flow_timeout"
                if (failed) {
                    vars.set(block.errorVar, abort ?: "unknown", FlowVarScope.LOCAL)
                    execList(
                        block.catchBlocks, vars, mode, policy, killSwitch, depth, deadlineMs,
                        evalLeaf, execStep, resolveSubFlow, sleepMs, clockMs, results,
                    )
                } else {
                    abort
                }
            }
            is FlowBlock.RunFlow -> {
                if (depth >= policy.maxRecursionDepth) {
                    results.add(StepResult.failed(block.id, "RUN_FLOW", "max_recursion_depth"))
                    return "max_recursion_depth"
                }
                val sub = resolveSubFlow(block.flowId)
                if (sub == null) {
                    results.add(StepResult.skipped(block.id, "RUN_FLOW", "flow_not_found:${block.flowId}"))
                    return null
                }
                val childVars = vars.childLocal(block.params)
                execList(
                    sub, childVars, mode, policy, killSwitch, depth + 1, deadlineMs,
                    evalLeaf, execStep, resolveSubFlow, sleepMs, clockMs, results,
                )
            }
            is FlowBlock.WaitUntil -> {
                if (mode == FlowRunMode.DRY_RUN) {
                    results.add(StepResult.skipped(block.id, "WAIT_UNTIL", "dry_run"))
                    return null
                }
                val waitEnd = minOf(deadlineMs, clockMs() + block.timeoutMs)
                while (!block.condition.evaluate(evalLeaf, evalExpr)) {
                    if (killSwitch.isCancelled()) return "cancelled"
                    if (clockMs() >= waitEnd) {
                        results.add(StepResult.failed(block.id, "WAIT_UNTIL", "timeout"))
                        return null
                    }
                    sleepMs(block.pollMs)
                }
                results.add(StepResult.ok(block.id, "WAIT_UNTIL"))
                null
            }
        }
    }
}
