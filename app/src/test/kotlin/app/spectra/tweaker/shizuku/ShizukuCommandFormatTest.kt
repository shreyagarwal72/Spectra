// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.shizuku

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ShizukuCommandFormatTest {

    @Test
    fun testCommandFormatting() {
        val cmd = "cmd wifi get-softap-state"
        assertTrue(cmd.startsWith("cmd"))
        assertEquals("cmd wifi get-softap-state", cmd.trim())
    }

    @Test
    fun testShellInputValidator_package() {
        assertTrue(ShellInputValidator.isValidPackageName("com.android.chrome"))
        assertTrue(ShellInputValidator.isValidPackageName("app.spectra.tweaker"))
        assertFalse(ShellInputValidator.isValidPackageName("com.android; rm -rf /"))
        assertFalse(ShellInputValidator.isValidPackageName("pkg`id`"))
        assertFalse(ShellInputValidator.isValidPackageName("nodots"))
    }

    @Test
    fun testShellInputValidator_hostname() {
        assertTrue(ShellInputValidator.isValidHostname("dns.google"))
        assertTrue(ShellInputValidator.isValidHostname("1dot1dot1dot1.cloudflare-dns.com"))
        assertFalse(ShellInputValidator.isValidHostname("dns.google && reboot"))
        assertFalse(ShellInputValidator.isValidHostname("dns.google|cat"))
    }

    @Test
    fun testShellInputValidator_quote() {
        assertEquals("'abc'", ShellInputValidator.quote("abc"))
        assertEquals("'it'\\''s'", ShellInputValidator.quote("it's"))
        assertEquals("'a; reboot'", ShellInputValidator.quote("a; reboot"))
    }
}
