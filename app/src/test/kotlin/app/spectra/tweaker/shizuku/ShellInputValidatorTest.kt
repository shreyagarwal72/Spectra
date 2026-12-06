// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.shizuku

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ShellInputValidatorTest {
    @Test
    fun validPackageNamesAccepted() {
        assertTrue(ShellInputValidator.isValidPackageName("com.spectra.tweaker"))
        assertTrue(ShellInputValidator.isValidPackageName("app.spectra.tweaker.debug"))
    }

    @Test
    fun invalidPackageNamesRejected() {
        assertFalse(ShellInputValidator.isValidPackageName(""))
        assertFalse(ShellInputValidator.isValidPackageName("com.bad;rm -rf /"))
        assertFalse(ShellInputValidator.isValidPackageName("no_dots"))
    }

    @Test
    fun quoteEscapesSingleQuotes() {
        assertEquals("'hello'", ShellInputValidator.quote("hello"))
        assertEquals("'it'\\''s'", ShellInputValidator.quote("it's"))
    }
}
