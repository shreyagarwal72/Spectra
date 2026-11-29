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

    @Test
    fun testShellInputValidator_package() {
        assertTrue(ShellInputValidator.isValidPackageName("com.android.chrome"))
        assertTrue(ShellInputValidator.isValidPackageName("app.spectra.tweaker"))
        org.junit.Assert.assertFalse(ShellInputValidator.isValidPackageName("com.android; rm -rf /"))
        org.junit.Assert.assertFalse(ShellInputValidator.isValidPackageName("pkg`id`"))
    }

    @Test
    fun testShellInputValidator_hostname() {
        assertTrue(ShellInputValidator.isValidHostname("dns.google"))
        assertTrue(ShellInputValidator.isValidHostname("1dot1dot1dot1.cloudflare-dns.com"))
        org.junit.Assert.assertFalse(ShellInputValidator.isValidHostname("dns.google && reboot"))
        org.junit.Assert.assertFalse(ShellInputValidator.isValidHostname("dns.google|cat"))
    }
