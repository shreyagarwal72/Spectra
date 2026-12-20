// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.flows

/**
 * Variable expansion for Flows (plan phase 1: "real variable tokenizer").
 *
 * Accepted forms:
 * - `{{name}}` (new rules; spaces inside the braces are ignored, any name without `}}` works)
 * - `%NAME%` and `%NAME` (legacy rules; NAME is letters, digits and `_`, starting with a letter or `_`)
 *
 * Rules:
 * - A `%` form is read as one whole identifier, never as a prefix of a longer one. If only `%APP` exists,
 *   `%APP_NAME` stays literal instead of becoming `<pkg>_NAME`, so new built-ins can be added safely.
 * - Unknown names stay exactly as written (the editor can flag them with [findUnknownFlowVariables]).
 * - Expanded values are never scanned again, so a value that contains `%X%` or `{{X}}` is not re-expanded.
 * - A `%` that is not followed by an identifier start (`50%`, `100% sure`) is plain text.
 * - The closing `%` of `%NAME%` is swallowed only when NAME is known, so `%NOPE%BATTERY%` still expands BATTERY.
 */
internal fun expandFlowVariables(template: String, vars: Map<String, String>): String {
    if (vars.isEmpty() || (!template.contains('%') && !template.contains("{{"))) return template
    val lookup = normalizedVariableMap(vars)
    val out = StringBuilder(template.length + 16)
    scanFlowVariables(template, isKnown = { it in lookup }) { token ->
        when (token) {
            is FlowVarToken.Text -> out.append(token.text)
            is FlowVarToken.Ref -> out.append(lookup[token.name] ?: token.raw)
        }
    }
    return out.toString()
}

/** Same as [expandFlowVariables] but every substituted value is shell-quoted. */
internal fun expandShellVariables(template: String, vars: Map<String, String>): String {
    if (vars.isEmpty() || (!template.contains('%') && !template.contains("{{"))) return template
    val quotedVars = vars.mapValues { (_, v) -> app.spectra.tweaker.shizuku.ShellInputValidator.quote(v) }
    return expandFlowVariables(template, quotedVars)
}

/** Names referenced by [template] that are not in [known], in order of first appearance, without duplicates. */
internal fun findUnknownFlowVariables(template: String, known: Set<String>): List<String> {
    val knownNormalized = known.map { normalizeVariableName(it) }.toSet()
    val seen = LinkedHashSet<String>()
    scanFlowVariables(template, isKnown = { it in knownNormalized }) { token ->
        if (token is FlowVarToken.Ref && token.name !in knownNormalized) seen += token.name
    }
    return seen.toList()
}

internal sealed interface FlowVarToken {
    data class Text(val text: String) : FlowVarToken

    /** [name] is the variable name, [raw] the exact source text to keep when the name is unknown. */
    data class Ref(val name: String, val raw: String) : FlowVarToken
}

internal fun normalizeVariableName(name: String): String = name.trim().removeSurrounding("%").trim()

private fun normalizedVariableMap(vars: Map<String, String>): Map<String, String> {
    val out = HashMap<String, String>(vars.size)
    for ((k, v) in vars) {
        val n = normalizeVariableName(k)
        if (n.isNotEmpty()) out[n] = v
    }
    return out
}

private fun isIdentStart(c: Char) = c == '_' || (c in 'A'..'Z') || (c in 'a'..'z')
private fun isIdentPart(c: Char) = isIdentStart(c) || (c in '0'..'9')

/** Splits [template] into plain text and variable references. [isKnown] decides whether a closing `%` is consumed. */
internal fun scanFlowVariables(
    template: String,
    isKnown: (String) -> Boolean,
    emit: (FlowVarToken) -> Unit,
) {
    var i = 0
    val n = template.length
    val text = StringBuilder()
    fun flushText() {
        if (text.isNotEmpty()) {
            emit(FlowVarToken.Text(text.toString()))
            text.setLength(0)
        }
    }
    while (i < n) {
        val c = template[i]
        if (c == '{' && i + 1 < n && template[i + 1] == '{') {
            val close = template.indexOf("}}", i + 2)
            if (close > 0) {
                val name = template.substring(i + 2, close).trim()
                if (name.isNotEmpty() && '{' !in name && '\n' !in name) {
                    flushText()
                    emit(FlowVarToken.Ref(name, template.substring(i, close + 2)))
                    i = close + 2
                    continue
                }
            }
        } else if (c == '%' && i + 1 < n && isIdentStart(template[i + 1])) {
            var j = i + 1
            while (j < n && isIdentPart(template[j])) j++
            val name = template.substring(i + 1, j)
            flushText()
            emit(FlowVarToken.Ref(name, template.substring(i, j)))
            i = if (j < n && template[j] == '%' && isKnown(name)) j + 1 else j
            continue
        }
        text.append(c)
        i++
    }
    flushText()
}
