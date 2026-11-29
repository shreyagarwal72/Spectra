// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.shizuku

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ShizukuCommandFormatTest {

    @Test
    fun testCommandFormatting() {
        val cmd = "cmd wifi get-softap-state"
        assertTrue(cmd.startsWith("cmd"))
        assertEquals("cmd wifi get-softap-state", cmd.trim())
    }
}
