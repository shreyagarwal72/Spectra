// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.privilege

import org.junit.Assert.assertEquals
import org.junit.Test

class AdbScriptTest {
    @Test
    fun `wrapWithExitMarker appends exit code marker`() {
        val wrapped = AdbScript.wrapWithExitMarker("id")
        assertEquals("id; printf '\\n__SPECTRA_EXIT__=%d\\n' $?", wrapped)
    }

    @Test
    fun `parseExitMarker extracts nonzero exit code and trims output`() {
        val parsed = AdbScript.parseExitMarker("hello world\n__SPECTRA_EXIT__=42\n")
        assertEquals(42, parsed.exitCode)
        assertEquals("hello world", parsed.output)
    }

    @Test
    fun `parseExitMarker returns 0 when marker missing`() {
        val parsed = AdbScript.parseExitMarker("plain output\n")
        assertEquals(0, parsed.exitCode)
        assertEquals("plain output", parsed.output)
    }
}
