// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.data

/**
 * Pure-Kotlin codec for ordered favorite feature routes on HomeScreen.
 */
object FavoriteFeaturesCodec {

    private const val SEP = "|"

    fun decode(raw: String): List<String> {
        if (raw.isBlank()) return emptyList()
        return raw.split(SEP)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
    }

    fun encode(routes: List<String>): String =
        routes.asSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .joinToString(SEP)

    fun toggle(current: List<String>, route: String): List<String> {
        val clean = route.trim()
        if (clean.isEmpty()) return current
        return if (clean in current) current.filterNot { it == clean } else current + clean
    }

    fun move(current: List<String>, route: String, delta: Int): List<String> {
        val idx = current.indexOf(route)
        if (idx < 0) return current
        val target = (idx + delta).coerceIn(0, current.lastIndex)
        if (target == idx) return current
        val next = current.toMutableList()
        val item = next.removeAt(idx)
        next.add(target, item)
        return next
    }
}
