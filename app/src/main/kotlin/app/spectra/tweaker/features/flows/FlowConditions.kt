// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.flows

/** Pure helpers for condition checks. The condition tree (AND, OR, NOT) lands here in engine v3. */
internal fun isTimeInFlowWindow(nowMinutes: Int, window: String): Boolean {
    val parts = window.trim().split('-')
    if (parts.size != 2) return false
    fun parseMin(s: String): Int? {
        val hm = s.trim().split(':')
        if (hm.size != 2) return null
        val h = hm[0].toIntOrNull() ?: return null
        val m = hm[1].toIntOrNull() ?: return null
        if (h !in 0..23 || m !in 0..59) return null
        return h * 60 + m
    }
    val start = parseMin(parts[0]) ?: return false
    val end = parseMin(parts[1]) ?: return false
    return if (start <= end) {
        nowMinutes in start..end
    } else {
        nowMinutes >= start || nowMinutes <= end
    }
}
