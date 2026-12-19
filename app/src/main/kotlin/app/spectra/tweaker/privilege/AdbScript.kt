// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.privilege

/**
 * Pure helper for wrapping shell commands with an exit-code marker so one-shot ADB
 * connections can recover the real exit status even without `shell,v2`.
 */
object AdbScript {
    private const val MARKER = "__SPECTRA_EXIT__="

    fun wrapWithExitMarker(command: String): String =
        "$command; printf '\\n$MARKER%d\\n' $?"

    data class ParsedResult(val exitCode: Int, val output: String)

    fun parseExitMarker(raw: String): ParsedResult {
        val idx = raw.lastIndexOf(MARKER)
        if (idx < 0) return ParsedResult(0, raw.trimEnd())
        val after = raw.substring(idx + MARKER.length).trim()
        val code = after.lineSequence().firstOrNull()?.trim()?.toIntOrNull() ?: 0
        val clean = raw.substring(0, idx).trimEnd()
        return ParsedResult(code, clean)
    }
}
