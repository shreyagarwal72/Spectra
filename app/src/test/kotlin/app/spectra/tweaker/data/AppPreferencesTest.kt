// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.data

import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppPreferencesTest {

    @Test
    fun preferenceKeys_areNotNullAndUnique() {
        val keys = listOf(
            AppPreferences.SHAKE_TORCH_ENABLED.name,
            AppPreferences.TWIST_CAMERA_ENABLED.name,
            AppPreferences.MUSIC_LEVELER_ENABLED.name,
            AppPreferences.MUSIC_LIGHT_ENABLED.name,
            AppPreferences.INTENT_SHELL_ENABLED.name,
            AppPreferences.INTENT_SHELL_KEY.name,
            AppPreferences.CHARGE_LIMIT_ENABLED.name,
            AppPreferences.SECURITY_MOTION_ENABLED.name
        )

        for (k in keys) {
            assertNotNull(k)
            assertTrue(k.isNotEmpty())
        }

        val uniqueKeys = keys.toSet()
        assertTrue(uniqueKeys.size == keys.size)
    }
}
