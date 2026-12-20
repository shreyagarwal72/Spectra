// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.flows

import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/** Execution mode for a flow run. */
enum class FlowRunMode {
    NORMAL,
    TEST,
    DRY_RUN;

    companion object {
        fun fromName(name: String?): FlowRunMode =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: NORMAL
    }
}

/** A single branch inside an [FlowBlock.If] block (covers If / Else-if). */
data class IfBranch(
    val condition: ConditionNode,
    val blocks: List<FlowBlock>,
) {
    fun toJson(): JSONObject = JSONObject()
        .put("condition", condition.toJson())
        .put("blocks", JSONArray().apply { blocks.forEach { put(it.toJson()) } })

    companion object {
        fun fromJson(obj: JSONObject?): IfBranch? {
            if (obj == null) return null
            val cond = ConditionNode.fromJson(obj.optJSONObject("condition")) ?: return null
            val arr = obj.optJSONArray("blocks") ?: JSONArray()
            val blocks = (0 until arr.length()).mapNotNull { FlowBlock.fromJson(arr.optJSONObject(it)) }
            return IfBranch(cond, blocks)
        }
    }
}

/**
 * Flows Engine v3 block AST. Pure Kotlin (no Android types) so it runs on the JVM in unit tests.
 */
sealed interface FlowBlock {
    val id: String

    data class Step(
        val step: FlowStep,
        override val id: String = step.id,
    ) : FlowBlock

    data class If(
        val branches: List<IfBranch>,
        val elseBlocks: List<FlowBlock> = emptyList(),
        override val id: String = UUID.randomUUID().toString(),
    ) : FlowBlock

    data class ForEach(
        val itemVar: String,
        val itemsExpr: String,
        val blocks: List<FlowBlock>,
        val maxIterations: Int = 100,
        override val id: String = UUID.randomUUID().toString(),
    ) : FlowBlock

    data class Repeat(
        val countExpr: String,
        val indexVar: String = "i",
        val blocks: List<FlowBlock>,
        val maxIterations: Int = 100,
        override val id: String = UUID.randomUUID().toString(),
    ) : FlowBlock

    data class While(
        val condition: ConditionNode,
        val blocks: List<FlowBlock>,
        val maxIterations: Int = 100,
        override val id: String = UUID.randomUUID().toString(),
    ) : FlowBlock

    data class TryCatch(
        val tryBlocks: List<FlowBlock>,
        val catchBlocks: List<FlowBlock>,
        val errorVar: String = "error",
        override val id: String = UUID.randomUUID().toString(),
    ) : FlowBlock

    data class RunFlow(
        val flowId: String,
        val params: Map<String, String> = emptyMap(),
        override val id: String = UUID.randomUUID().toString(),
    ) : FlowBlock

    data class WaitUntil(
        val condition: ConditionNode,
        val timeoutMs: Long = 30_000L,
        val pollMs: Long = 500L,
        override val id: String = UUID.randomUUID().toString(),
    ) : FlowBlock

    fun toJson(): JSONObject = when (this) {
        is Step -> JSONObject()
            .put("kind", "step")
            .put("id", id)
            .put("action", step.action.name)
            .put("param", step.param)
            .apply {
                if (step.onError != StepErrorMode.CONTINUE) put("onError", step.onError.name)
                if (step.retries > 0) put("retries", step.retries)
            }
        is If -> JSONObject()
            .put("kind", "if")
            .put("id", id)
            .put("branches", JSONArray().apply { branches.forEach { put(it.toJson()) } })
            .put("else", JSONArray().apply { elseBlocks.forEach { put(it.toJson()) } })
        is ForEach -> JSONObject()
            .put("kind", "foreach")
            .put("id", id)
            .put("itemVar", itemVar)
            .put("itemsExpr", itemsExpr)
            .put("maxIterations", maxIterations)
            .put("blocks", JSONArray().apply { blocks.forEach { put(it.toJson()) } })
        is Repeat -> JSONObject()
            .put("kind", "repeat")
            .put("id", id)
            .put("countExpr", countExpr)
            .put("indexVar", indexVar)
            .put("maxIterations", maxIterations)
            .put("blocks", JSONArray().apply { blocks.forEach { put(it.toJson()) } })
        is While -> JSONObject()
            .put("kind", "while")
            .put("id", id)
            .put("condition", condition.toJson())
            .put("maxIterations", maxIterations)
            .put("blocks", JSONArray().apply { blocks.forEach { put(it.toJson()) } })
        is TryCatch -> JSONObject()
            .put("kind", "try")
            .put("id", id)
            .put("errorVar", errorVar)
            .put("tryBlocks", JSONArray().apply { tryBlocks.forEach { put(it.toJson()) } })
            .put("catchBlocks", JSONArray().apply { catchBlocks.forEach { put(it.toJson()) } })
        is RunFlow -> JSONObject()
            .put("kind", "run_flow")
            .put("id", id)
            .put("flowId", flowId)
            .put("params", JSONObject().apply { params.forEach { (k, v) -> put(k, v) } })
        is WaitUntil -> JSONObject()
            .put("kind", "wait_until")
            .put("id", id)
            .put("condition", condition.toJson())
            .put("timeoutMs", timeoutMs)
            .put("pollMs", pollMs)
    }

    companion object {
        fun fromJson(obj: JSONObject?): FlowBlock? {
            if (obj == null) return null
            val id = obj.optString("id").ifBlank { UUID.randomUUID().toString() }
            return when (obj.optString("kind").lowercase()) {
                "step" -> {
                    val action = FlowAction.fromName(obj.optString("action")) ?: return null
                    Step(
                        step = FlowStep(
                            id = id,
                            action = action,
                            param = obj.optString("param"),
                            onError = StepErrorMode.fromName(obj.optString("onError")),
                            retries = obj.optInt("retries", 0).coerceIn(0, MAX_STEP_RETRIES),
                        ),
                        id = id,
                    )
                }
                "if" -> {
                    val bArr = obj.optJSONArray("branches") ?: JSONArray()
                    val branches = (0 until bArr.length()).mapNotNull { IfBranch.fromJson(bArr.optJSONObject(it)) }
                    val eArr = obj.optJSONArray("else") ?: JSONArray()
                    val elseBlocks = (0 until eArr.length()).mapNotNull { fromJson(eArr.optJSONObject(it)) }
                    If(branches, elseBlocks, id)
                }
                "foreach" -> {
                    val arr = obj.optJSONArray("blocks") ?: JSONArray()
                    val blocks = (0 until arr.length()).mapNotNull { fromJson(arr.optJSONObject(it)) }
                    ForEach(
                        itemVar = obj.optString("itemVar").ifBlank { "item" },
                        itemsExpr = obj.optString("itemsExpr"),
                        blocks = blocks,
                        maxIterations = obj.optInt("maxIterations", 100).coerceIn(1, 1000),
                        id = id,
                    )
                }
                "repeat" -> {
                    val arr = obj.optJSONArray("blocks") ?: JSONArray()
                    val blocks = (0 until arr.length()).mapNotNull { fromJson(arr.optJSONObject(it)) }
                    Repeat(
                        countExpr = obj.optString("countExpr").ifBlank { "1" },
                        indexVar = obj.optString("indexVar").ifBlank { "i" },
                        blocks = blocks,
                        maxIterations = obj.optInt("maxIterations", 100).coerceIn(1, 1000),
                        id = id,
                    )
                }
                "while" -> {
                    val cond = ConditionNode.fromJson(obj.optJSONObject("condition")) ?: return null
                    val arr = obj.optJSONArray("blocks") ?: JSONArray()
                    val blocks = (0 until arr.length()).mapNotNull { fromJson(arr.optJSONObject(it)) }
                    While(
                        condition = cond,
                        blocks = blocks,
                        maxIterations = obj.optInt("maxIterations", 100).coerceIn(1, 1000),
                        id = id,
                    )
                }
                "try" -> {
                    val tArr = obj.optJSONArray("tryBlocks") ?: JSONArray()
                    val cArr = obj.optJSONArray("catchBlocks") ?: JSONArray()
                    TryCatch(
                        tryBlocks = (0 until tArr.length()).mapNotNull { fromJson(tArr.optJSONObject(it)) },
                        catchBlocks = (0 until cArr.length()).mapNotNull { fromJson(cArr.optJSONObject(it)) },
                        errorVar = obj.optString("errorVar").ifBlank { "error" },
                        id = id,
                    )
                }
                "run_flow" -> {
                    val flowId = obj.optString("flowId").trim()
                    if (flowId.isEmpty()) return null
                    val params = LinkedHashMap<String, String>()
                    obj.optJSONObject("params")?.let { po ->
                        val keys = po.keys()
                        while (keys.hasNext()) {
                            val k = keys.next()
                            params[k] = po.optString(k)
                        }
                    }
                    RunFlow(flowId, params, id)
                }
                "wait_until" -> {
                    val cond = ConditionNode.fromJson(obj.optJSONObject("condition")) ?: return null
                    WaitUntil(
                        condition = cond,
                        timeoutMs = obj.optLong("timeoutMs", 30_000L).coerceIn(100L, 600_000L),
                        pollMs = obj.optLong("pollMs", 500L).coerceIn(50L, 10_000L),
                        id = id,
                    )
                }
                else -> null
            }
        }

        fun fromSteps(steps: List<FlowStep>): List<FlowBlock> = steps.map { Step(it) }
    }
}
