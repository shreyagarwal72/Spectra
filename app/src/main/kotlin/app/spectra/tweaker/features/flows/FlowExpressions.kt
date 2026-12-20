// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.flows

import java.util.concurrent.ConcurrentHashMap

/** Variable storage scope for Flows Engine v3. */
enum class FlowVarScope {
    /** Visible only to the current flow run (and passed parameters). */
    LOCAL,
    /** Shared in memory across flow runs until app process restarts. */
    GLOBAL,
    /** Persisted to disk via host storage callbacks. */
    PERSISTENT,
}

/**
 * Pure Kotlin variable store with local, global, and persistent scopes.
 * Resolution order: LOCAL → GLOBAL → PERSISTENT.
 */
class FlowVarStore(
    private val globalVars: MutableMap<String, String> = ConcurrentHashMap(),
    private val persistentVars: MutableMap<String, String> = ConcurrentHashMap(),
    private val onPersist: ((Map<String, String>) -> Unit)? = null,
) {
    private val localVars = LinkedHashMap<String, String>()

    fun get(name: String): String? =
        localVars[name] ?: globalVars[name] ?: persistentVars[name]

    fun set(name: String, value: String, scope: FlowVarScope = FlowVarScope.LOCAL) {
        when (scope) {
            FlowVarScope.LOCAL -> localVars[name] = value
            FlowVarScope.GLOBAL -> globalVars[name] = value
            FlowVarScope.PERSISTENT -> {
                persistentVars[name] = value
                onPersist?.invoke(persistentVars.toMap())
            }
        }
    }

    fun remove(name: String, scope: FlowVarScope = FlowVarScope.LOCAL) {
        when (scope) {
            FlowVarScope.LOCAL -> localVars.remove(name)
            FlowVarScope.GLOBAL -> globalVars.remove(name)
            FlowVarScope.PERSISTENT -> {
                persistentVars.remove(name)
                onPersist?.invoke(persistentVars.toMap())
            }
        }
    }

    fun snapshotAll(): Map<String, String> {
        val out = LinkedHashMap<String, String>()
        out.putAll(persistentVars)
        out.putAll(globalVars)
        out.putAll(localVars)
        return out
    }

    fun childLocal(params: Map<String, String>): FlowVarStore {
        val child = FlowVarStore(globalVars, persistentVars, onPersist)
        child.localVars.putAll(localVars)
        child.localVars.putAll(params)
        return child
    }
}

/**
 * Small, safe recursive-descent expression evaluator for Flows Engine v3.
 * Supports numbers, single/double quoted strings, booleans, identifiers (variable lookup),
 * unary `!` and `-`, arithmetic (`+`, `-`, `*`, `/`, `%`), comparisons (`==`, `!=`, `<`, `<=`, `>`, `>=`),
 * logical (`&&`, `||`), and parentheses.
 */
object FlowExprEvaluator {
    fun eval(expression: String, vars: Map<String, String> = emptyMap()): Any? {
        val trimmed = expression.trim()
        if (trimmed.isEmpty()) return null
        val parser = Parser(trimmed, vars)
        return parser.parseOr()
    }

    fun evalBoolean(expression: String, vars: Map<String, String> = emptyMap()): Boolean =
        toBoolean(eval(expression, vars))

    fun evalString(expression: String, vars: Map<String, String> = emptyMap()): String {
        val v = eval(expression, vars) ?: return ""
        return if (v is Double && v % 1.0 == 0.0 && v in -1e15..1e15) v.toLong().toString() else v.toString()
    }

    fun toBoolean(value: Any?): Boolean = when (value) {
        null -> false
        is Boolean -> value
        is Number -> value.toDouble() != 0.0
        is String -> value.equals("true", ignoreCase = true) ||
            (value.isNotBlank() && value != "0" && !value.equals("false", ignoreCase = true))
        else -> true
    }

    private fun toNumber(value: Any?): Double = when (value) {
        is Number -> value.toDouble()
        is Boolean -> if (value) 1.0 else 0.0
        is String -> value.trim().toDoubleOrNull() ?: 0.0
        else -> 0.0
    }

    private class Parser(private val src: String, private val vars: Map<String, String>) {
        private var pos = 0

        private fun skipWs() {
            while (pos < src.length && src[pos].isWhitespace()) pos++
        }

        private fun peek(): Char? = if (pos < src.length) src[pos] else null

        private fun match(token: String): Boolean {
            skipWs()
            if (src.startsWith(token, pos)) {
                pos += token.length
                return true
            }
            return false
        }

        fun parseOr(): Any? {
            var left = parseAnd()
            while (match("||")) {
                val right = parseAnd()
                left = toBoolean(left) || toBoolean(right)
            }
            return left
        }

        private fun parseAnd(): Any? {
            var left = parseEquality()
            while (match("&&")) {
                val right = parseEquality()
                left = toBoolean(left) && toBoolean(right)
            }
            return left
        }

        private fun parseEquality(): Any? {
            var left = parseComparison()
            while (true) {
                when {
                    match("==") -> left = equalsLoose(left, parseComparison())
                    match("!=") -> left = !equalsLoose(left, parseComparison())
                    else -> return left
                }
            }
        }

        private fun parseComparison(): Any? {
            var left = parseAdd()
            while (true) {
                when {
                    match("<=") -> left = toNumber(left) <= toNumber(parseAdd())
                    match(">=") -> left = toNumber(left) >= toNumber(parseAdd())
                    match("<") -> left = toNumber(left) < toNumber(parseAdd())
                    match(">") -> left = toNumber(left) > toNumber(parseAdd())
                    else -> return left
                }
            }
        }

        private fun parseAdd(): Any? {
            var left = parseMul()
            while (true) {
                when {
                    match("+") -> {
                        val right = parseMul()
                        left = if (left is String || right is String) {
                            "${left ?: ""}${right ?: ""}"
                        } else {
                            toNumber(left) + toNumber(right)
                        }
                    }
                    match("-") -> left = toNumber(left) - toNumber(parseMul())
                    else -> return left
                }
            }
        }

        private fun parseMul(): Any? {
            var left = parseUnary()
            while (true) {
                when {
                    match("*") -> left = toNumber(left) * toNumber(parseUnary())
                    match("/") -> {
                        val d = toNumber(parseUnary())
                        left = if (d == 0.0) 0.0 else toNumber(left) / d
                    }
                    match("%") -> {
                        val d = toNumber(parseUnary())
                        left = if (d == 0.0) 0.0 else toNumber(left) % d
                    }
                    else -> return left
                }
            }
        }

        private fun parseUnary(): Any? {
            if (match("!")) return !toBoolean(parseUnary())
            if (match("-")) return -toNumber(parseUnary())
            return parsePrimary()
        }

        private fun parsePrimary(): Any? {
            skipWs()
            if (match("(")) {
                val inner = parseOr()
                match(")")
                return inner
            }
            val ch = peek() ?: return null
            if (ch == '"' || ch == '\'') return parseString(ch)
            if (ch.isDigit() || (ch == '.' && pos + 1 < src.length && src[pos + 1].isDigit())) {
                return parseNumber()
            }
            val ident = parseIdent()
            if (ident.isEmpty()) return null
            return when (ident.lowercase()) {
                "true" -> true
                "false" -> false
                "null" -> null
                else -> {
                    val raw = vars[ident] ?: return ""
                    raw.toDoubleOrNull() ?: when {
                        raw.equals("true", ignoreCase = true) -> true
                        raw.equals("false", ignoreCase = true) -> false
                        else -> raw
                    }
                }
            }
        }

        private fun parseString(quote: Char): String {
            pos++ // skip opening quote
            val sb = StringBuilder()
            while (pos < src.length) {
                val c = src[pos++]
                if (c == '\\' && pos < src.length) {
                    sb.append(src[pos++])
                } else if (c == quote) {
                    break
                } else {
                    sb.append(c)
                }
            }
            return sb.toString()
        }

        private fun parseNumber(): Double {
            val start = pos
            while (pos < src.length && (src[pos].isDigit() || src[pos] == '.')) pos++
            return src.substring(start, pos).toDoubleOrNull() ?: 0.0
        }

        private fun parseIdent(): String {
            val start = pos
            while (pos < src.length && (src[pos].isLetterOrDigit() || src[pos] == '_' || src[pos] == '.')) pos++
            return src.substring(start, pos)
        }

        private fun equalsLoose(a: Any?, b: Any?): Boolean {
            if (a == null && b == null) return true
            if (a is Number && b is Number) return a.toDouble() == b.toDouble()
            if (a is Boolean && b is Boolean) return a == b
            return a?.toString() == b?.toString()
        }
    }
}
