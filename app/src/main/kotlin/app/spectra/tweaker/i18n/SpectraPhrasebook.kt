// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.i18n

/**
 * English text to one language, from a two-column TSV (English, translation).
 *
 * `{0}`, `{1}`... stand for values filled in at run time, so `{0} of {1} active` also covers
 * "3 of 8 active". `\n` is a line break. An entry that starts or ends with a space (or starts with
 * punctuation) is a piece the code joins to other text. Text without an entry comes back unchanged.
 */
internal class SpectraPhrasebook(lines: Sequence<String>) {

    private class Template(val parts: List<String>, val target: String) {
        val weight = parts.sumOf { it.length }

        /** The values between the fixed parts, or null when [text] does not fit. */
        fun match(text: String): List<String>? {
            if (parts.size == 1) return if (text == parts.first()) emptyList() else null
            if (!text.startsWith(parts.first()) || !text.endsWith(parts.last())) return null
            var at = parts.first().length
            val end = text.length - parts.last().length
            if (at > end) return null
            val values = ArrayList<String>(parts.size - 1)
            for (i in 1 until parts.lastIndex) {
                val next = text.indexOf(parts[i], at)
                if (next < 0 || next + parts[i].length > end) return null
                values += text.substring(at, next)
                at = next + parts[i].length
            }
            values += text.substring(at, end)
            // A value never spans two phrases; those are split and translated one by one.
            return values.takeIf { all -> all.none { v -> SEPARATORS.any { it in v } } }
        }
    }

    private val exact = HashMap<String, String>()
    private val templates: List<Template>
    private val endings: List<Template>
    private val beginnings: List<Template>

    init {
        val found = ArrayList<Template>()
        val first = ArrayList<Template>()
        val last = ArrayList<Template>()
        for (line in lines) {
            val columns = line.split('\t')
            if (columns.size != 2) continue
            val source = columns[0].replace("\\n", "\n")
            val target = columns[1].replace("\\n", "\n")
            val template = Template(source.split(PLACEHOLDER), target)
            if (template.parts.size > 1) found += template else exact[source] = target
            if (source.first() in PIECE_STARTS) last += template
            if (source.last() == ' ') first += template
        }
        templates = found.sortedByDescending { it.weight }
        endings = last.sortedByDescending { it.weight }
        beginnings = first.sortedByDescending { it.weight }
    }

    fun translate(text: String): String = find(text, MAX_DEPTH) ?: text

    private fun find(text: String, depth: Int): String? {
        exact[text]?.let { return it }
        if (depth == 0 || text.length > MAX_LENGTH || text.none { it.isLetter() }) return null
        joined(text, depth)?.let { return it }
        for (template in templates) {
            val values = template.match(text) ?: continue
            return fill(template, values, depth)
        }
        for (separator in SEPARATORS) {
            if (separator !in text) continue
            return text.split(separator).joinToString(separator) { find(it, depth - 1) ?: it }
        }
        return labelled(text, depth)
    }

    /** "1. Step", "Name (detail)" and "Name: detail", when the name has an entry. */
    private fun labelled(text: String, depth: Int): String? {
        NUMBERED.matchEntire(text)?.let { found ->
            val (number, rest) = found.destructured
            return find(rest, depth - 1)?.let { number + it }
        }
        IN_BRACKETS.matchEntire(text)?.let { found ->
            val (name, detail) = found.destructured
            return exact[name]?.let { "$it (${find(detail, depth - 1) ?: detail})" }
        }
        LABELLED.matchEntire(text)?.let { found ->
            val (name, detail) = found.destructured
            return exact[name]?.let { "$it: ${find(detail, depth - 1) ?: detail}" }
        }
        return null
    }

    /** Text built as "sentence" + " extra", where the extra part has its own entry. */
    private fun joined(text: String, depth: Int): String? {
        for (piece in endings) {
            val at = text.lastIndexOf(piece.parts.first())
            if (at <= 0) continue
            val values = piece.match(text.substring(at)) ?: continue
            val start = text.substring(0, at)
            return (find(start, depth - 1) ?: start) + fill(piece, values, depth)
        }
        for (piece in beginnings) {
            if (piece.parts.size > 1 || !text.startsWith(piece.parts.first())) continue
            val rest = text.substring(piece.parts.first().length)
            return piece.target + (find(rest, depth - 1) ?: rest)
        }
        return null
    }

    private fun fill(template: Template, values: List<String>, depth: Int): String =
        PLACEHOLDER.replace(template.target) { found ->
            val value = values.getOrElse(found.groupValues[1].toInt()) { "" }
            find(value, depth - 1) ?: value
        }

    private companion object {
        val PLACEHOLDER = Regex("\\{(\\d)\\}")
        const val PIECE_STARTS = " ,.\n"
        val SEPARATORS = listOf("\n", " · ", " • ", " → ", " — ")
        val NUMBERED = Regex("(\\d+\\. )(.+)")
        val IN_BRACKETS = Regex("(.+) \\((.+)\\)")
        val LABELLED = Regex("([^:]+): (.+)")
        const val MAX_DEPTH = 3
        const val MAX_LENGTH = 600
    }
}
