// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.flows

import org.json.JSONArray
import org.json.JSONObject

/**
 * Boolean condition tree supporting arbitrary AND / OR / NOT nesting plus expression leaves.
 * Pure Kotlin (no Android types) so it runs on the JVM in unit tests.
 */
sealed interface ConditionNode {
    data class Leaf(val type: String, val param: String = "") : ConditionNode {
        fun toFlowCondition(): FlowCondition? {
            val t = FlowConditionType.fromName(type) ?: return null
            return FlowCondition(t, param)
        }
    }

    data class And(val children: List<ConditionNode>) : ConditionNode
    data class Or(val children: List<ConditionNode>) : ConditionNode
    data class Not(val child: ConditionNode) : ConditionNode
    data class Expr(val expression: String) : ConditionNode

    fun evaluate(
        evalLeaf: (Leaf) -> Boolean,
        evalExpr: (String) -> Boolean,
    ): Boolean = when (this) {
        is Leaf -> evalLeaf(this)
        is And -> children.all { it.evaluate(evalLeaf, evalExpr) }
        is Or -> children.any { it.evaluate(evalLeaf, evalExpr) }
        is Not -> !child.evaluate(evalLeaf, evalExpr)
        is Expr -> evalExpr(expression)
    }

    fun toJson(): JSONObject = when (this) {
        is Leaf -> JSONObject()
            .put("op", "leaf")
            .put("type", type)
            .put("param", param)
        is And -> JSONObject()
            .put("op", "and")
            .put("children", JSONArray().apply { children.forEach { put(it.toJson()) } })
        is Or -> JSONObject()
            .put("op", "or")
            .put("children", JSONArray().apply { children.forEach { put(it.toJson()) } })
        is Not -> JSONObject()
            .put("op", "not")
            .put("child", child.toJson())
        is Expr -> JSONObject()
            .put("op", "expr")
            .put("expression", expression)
    }

    companion object {
        fun fromJson(obj: JSONObject?): ConditionNode? {
            if (obj == null) return null
            return when (obj.optString("op").lowercase()) {
                "leaf" -> {
                    val t = obj.optString("type").trim()
                    if (t.isEmpty()) null else Leaf(t, obj.optString("param"))
                }
                "and" -> {
                    val arr = obj.optJSONArray("children") ?: return null
                    val kids = (0 until arr.length()).mapNotNull { fromJson(arr.optJSONObject(it)) }
                    And(kids)
                }
                "or" -> {
                    val arr = obj.optJSONArray("children") ?: return null
                    val kids = (0 until arr.length()).mapNotNull { fromJson(arr.optJSONObject(it)) }
                    Or(kids)
                }
                "not" -> fromJson(obj.optJSONObject("child"))?.let { Not(it) }
                "expr" -> {
                    val e = obj.optString("expression").trim()
                    if (e.isEmpty()) null else Expr(e)
                }
                else -> null
            }
        }

        /** Wraps legacy flat AND-gated conditions into a single ConditionNode. */
        fun fromLegacy(conditions: List<FlowCondition>): ConditionNode? = when {
            conditions.isEmpty() -> null
            conditions.size == 1 -> Leaf(conditions[0].type.name, conditions[0].param)
            else -> And(conditions.map { Leaf(it.type.name, it.param) })
        }
    }
}
