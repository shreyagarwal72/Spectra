// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.flows

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FlowBlockEngineTest {

    @Test
    fun exprEvaluatorHandlesArithmeticComparisonsAndLogic() {
        val vars = mapOf("battery" to "18", "mode" to "night", "flag" to "true")
        assertEquals(true, FlowExprEvaluator.evalBoolean("battery < 20 && mode == 'night'", vars))
        assertEquals(false, FlowExprEvaluator.evalBoolean("battery >= 20 || !flag", vars))
        assertEquals("25", FlowExprEvaluator.evalString("(battery + 7)", vars))
        assertEquals("mode:night", FlowExprEvaluator.evalString("'mode:' + mode", vars))
        assertEquals(true, FlowExprEvaluator.evalBoolean("10 % 3 == 1", emptyMap()))
    }

    @Test
    fun varStoreResolvesScopesInOrder() {
        val persisted = mutableMapOf("a" to "persist_a", "b" to "persist_b")
        var persistCalls = 0
        val store = FlowVarStore(
            persistentVars = persisted,
            onPersist = { persistCalls++ },
        )
        assertEquals("persist_a", store.get("a"))
        store.set("a", "global_a", FlowVarScope.GLOBAL)
        assertEquals("global_a", store.get("a"))
        store.set("a", "local_a", FlowVarScope.LOCAL)
        assertEquals("local_a", store.get("a"))
        store.set("c", "saved", FlowVarScope.PERSISTENT)
        assertEquals("saved", store.get("c"))
        assertEquals(1, persistCalls)
    }

    @Test
    fun conditionTreeSupportsAndOrNot() {
        val tree = ConditionNode.And(
            listOf(
                ConditionNode.Or(
                    listOf(
                        ConditionNode.Leaf("A"),
                        ConditionNode.Leaf("B"),
                    ),
                ),
                ConditionNode.Not(ConditionNode.Leaf("C")),
            ),
        )
        val leaf: (ConditionNode.Leaf) -> Boolean = { it.type == "B" }
        assertTrue(tree.evaluate(leaf) { false })
        val leafWithC: (ConditionNode.Leaf) -> Boolean = { it.type == "B" || it.type == "C" }
        assertFalse(tree.evaluate(leafWithC) { false })
    }

    @Test
    fun nestedIfAndLoopExecuteCorrectly() {
        val stepLog = mutableListOf<String>()
        val vars = FlowVarStore()
        vars.set("x", "2", FlowVarScope.LOCAL)

        val blocks = listOf(
            FlowBlock.If(
                branches = listOf(
                    IfBranch(
                        condition = ConditionNode.Expr("x == 1"),
                        blocks = listOf(FlowBlock.Step(FlowStep(id = "s1", action = FlowAction.SHOW_TOAST, param = "one"))),
                    ),
                    IfBranch(
                        condition = ConditionNode.Expr("x == 2"),
                        blocks = listOf(
                            FlowBlock.Repeat(
                                countExpr = "3",
                                indexVar = "i",
                                blocks = listOf(
                                    FlowBlock.Step(FlowStep(id = "loop", action = FlowAction.SHOW_TOAST, param = "tick")),
                                ),
                            ),
                        ),
                    ),
                ),
                elseBlocks = listOf(FlowBlock.Step(FlowStep(id = "se", action = FlowAction.SHOW_TOAST, param = "else"))),
            ),
        )

        val outcome = FlowBlockRunner.run(
            blocks = blocks,
            vars = vars,
            mode = FlowRunMode.NORMAL,
            policy = FlowExecutionPolicy(),
            killSwitch = FlowKillSwitch(),
            evalLeaf = { false },
            execStep = { step, v ->
                stepLog.add("${step.id}:${v.get("i") ?: "-"}")
                StepResult.ok(step.id, step.action.name)
            },
            resolveSubFlow = { null },
            sleepMs = {},
            clockMs = { 0L },
        )

        assertFalse(outcome.aborted)
        assertEquals(listOf("loop:0", "loop:1", "loop:2"), stepLog)
    }

    @Test
    fun forEachAndWhileRespectLoopGuard() {
        val seen = mutableListOf<String>()
        val vars = FlowVarStore()
        val forEach = FlowBlock.ForEach(
            itemVar = "item",
            itemsExpr = "'a,b,c,d'",
            blocks = listOf(FlowBlock.Step(FlowStep(id = "fe", action = FlowAction.SHOW_TOAST))),
            maxIterations = 2,
        )
        val infiniteWhile = FlowBlock.While(
            condition = ConditionNode.Expr("true"),
            blocks = listOf(FlowBlock.Step(FlowStep(id = "wh", action = FlowAction.SHOW_TOAST))),
            maxIterations = 3,
        )
        FlowBlockRunner.run(
            blocks = listOf(forEach, infiniteWhile),
            vars = vars,
            mode = FlowRunMode.NORMAL,
            policy = FlowExecutionPolicy(maxLoopIterations = 5),
            killSwitch = FlowKillSwitch(),
            evalLeaf = { true },
            execStep = { step, v ->
                seen.add(if (step.id == "fe") v.get("item").orEmpty() else "w")
                StepResult.ok(step.id, step.action.name)
            },
            resolveSubFlow = { null },
            sleepMs = {},
            clockMs = { 0L },
        )
        assertEquals(listOf("a", "b", "w", "w", "w"), seen)
    }

    @Test
    fun tryCatchCapturesStopError() {
        val caught = mutableListOf<String>()
        val vars = FlowVarStore()
        val block = FlowBlock.TryCatch(
            tryBlocks = listOf(
                FlowBlock.Step(FlowStep(id = "boom", action = FlowAction.SHOW_TOAST, onError = StepErrorMode.STOP)),
            ),
            catchBlocks = listOf(
                FlowBlock.Step(FlowStep(id = "recover", action = FlowAction.SHOW_TOAST)),
            ),
            errorVar = "err",
        )
        val outcome = FlowBlockRunner.run(
            blocks = listOf(block),
            vars = vars,
            mode = FlowRunMode.NORMAL,
            policy = FlowExecutionPolicy(),
            killSwitch = FlowKillSwitch(),
            evalLeaf = { false },
            execStep = { step, v ->
                if (step.id == "boom") {
                    StepResult.failed(step.id, step.action.name, "fail")
                } else {
                    caught.add(v.get("err").orEmpty())
                    StepResult.ok(step.id, step.action.name)
                }
            },
            resolveSubFlow = { null },
            sleepMs = {},
            clockMs = { 0L },
        )
        assertFalse(outcome.aborted)
        assertEquals(listOf("step_failed:boom"), caught)
    }

    @Test
    fun runFlowPassesParamsAndGuardsRecursion() {
        val vars = FlowVarStore()
        val recursive = listOf(FlowBlock.RunFlow(flowId = "self", params = mapOf("k" to "v")))
        val outcome = FlowBlockRunner.run(
            blocks = recursive,
            vars = vars,
            mode = FlowRunMode.NORMAL,
            policy = FlowExecutionPolicy(maxRecursionDepth = 3),
            killSwitch = FlowKillSwitch(),
            evalLeaf = { false },
            execStep = { step, _ -> StepResult.ok(step.id, step.action.name) },
            resolveSubFlow = { id -> if (id == "self") recursive else null },
            sleepMs = {},
            clockMs = { 0L },
        )
        assertTrue(outcome.aborted)
        assertEquals("max_recursion_depth", outcome.abortReason)
    }

    @Test
    fun dryRunAndKillSwitchWork() {
        var executed = 0
        val kill = FlowKillSwitch()
        val blocks = listOf(FlowBlock.Step(FlowStep(id = "s1", action = FlowAction.SHOW_TOAST)))
        val dry = FlowBlockRunner.run(
            blocks = blocks,
            vars = FlowVarStore(),
            mode = FlowRunMode.DRY_RUN,
            policy = FlowExecutionPolicy(),
            killSwitch = kill,
            evalLeaf = { false },
            execStep = { step, _ -> executed++; StepResult.ok(step.id, step.action.name) },
            resolveSubFlow = { null },
            sleepMs = {},
            clockMs = { 0L },
        )
        assertEquals(0, executed)
        assertEquals(StepStatus.SKIPPED, dry.results.first().status)
        assertEquals("dry_run", dry.results.first().reason)

        kill.cancel()
        val cancelled = FlowBlockRunner.run(
            blocks = blocks,
            vars = FlowVarStore(),
            mode = FlowRunMode.NORMAL,
            policy = FlowExecutionPolicy(),
            killSwitch = kill,
            evalLeaf = { false },
            execStep = { step, _ -> executed++; StepResult.ok(step.id, step.action.name) },
            resolveSubFlow = { null },
            sleepMs = {},
            clockMs = { 0L },
        )
        assertTrue(cancelled.aborted)
        assertEquals("cancelled", cancelled.abortReason)
        assertEquals(0, executed)
    }

    @Test
    fun schema3RoundTripPreservesBlocksAndConditionTree() {
        val rule = FlowRule(
            id = "r3",
            name = "Nested Flow",
            trigger = FlowTrigger.MANUAL_ONLY,
            blocks = listOf(
                FlowBlock.If(
                    branches = listOf(
                        IfBranch(
                            condition = ConditionNode.And(listOf(ConditionNode.Expr("1 == 1"))),
                            blocks = listOf(FlowBlock.Step(FlowStep(id = "a", action = FlowAction.SHOW_TOAST, param = "hi"))),
                        ),
                    ),
                ),
            ),
            conditionTree = ConditionNode.Not(ConditionNode.Leaf(FlowConditionType.IS_CHARGING.name)),
        )
        val encoded = FlowCodec.encode(listOf(rule))
        val decoded = FlowCodec.decodeResult(encoded)
        assertEquals(3, decoded.schema)
        assertEquals(1, decoded.rules.size)
        assertEquals(1, decoded.rules[0].blocks.size)
        assertTrue(decoded.rules[0].blocks[0] is FlowBlock.If)
        assertTrue(decoded.rules[0].conditionTree is ConditionNode.Not)
    }
}
