// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.activitystudio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ActivityStudioHelperTest {

    @Test
    fun parseComponent_normalizesShortAndRelativeClasses() {
        val rel = ActivityStudioHelper.parseComponent("com.example/.MainActivity")
        assertNotNull(rel)
        assertEquals("com.example", rel?.packageName)
        assertEquals("com.example.MainActivity", rel?.className)

        val short = ActivityStudioHelper.parseComponent("com.example/SettingsActivity")
        assertEquals("com.example.SettingsActivity", short?.className)

        assertNull(ActivityStudioHelper.parseComponent("invalid"))
    }

    @Test
    fun buildShellCommand_supportsTypedExtras() {
        val spec = LaunchSpec(
            packageName = "com.example",
            className = "com.example.Target",
            extras = listOf(
                "int:tab" to "2",
                "bool:debug" to "true",
                "long:id" to "99",
                "label" to "hello",
            ),
        )
        val cmd = ActivityStudioHelper.buildShellCommand(spec)
        assertTrue(cmd.contains("--ei 'tab' 2"))
        assertTrue(cmd.contains("--ez 'debug' true"))
        assertTrue(cmd.contains("--el 'id' 99"))
        assertTrue(cmd.contains("--es 'label' 'hello'"))
    }
}
