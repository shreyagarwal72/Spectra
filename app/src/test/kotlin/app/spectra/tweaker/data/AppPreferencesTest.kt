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
            AppPreferences.SECURITY_MOTION_ENABLED.name,
            AppPreferences.FAKE_SHUTDOWN_ENABLED.name,
            AppPreferences.FAKE_SHUTDOWN_AUTO_TRIGGER.name,
            AppPreferences.FAKE_SHUTDOWN_ALWAYS_ACTIVE.name,
            AppPreferences.FAKE_SHUTDOWN_ROUTE_POWER_MENU.name,
            AppPreferences.FAKE_SHUTDOWN_STYLE.name,
            AppPreferences.FAKE_SHUTDOWN_ALLOW_ALARMS.name,
            AppPreferences.FAKE_SHUTDOWN_HIDE_CALLS.name,
            AppPreferences.FAKE_SHUTDOWN_CHARGING_UI.name,
            AppPreferences.FAKE_SHUTDOWN_MAX_DURATION_MIN.name,
            AppPreferences.FAKE_SHUTDOWN_PIN.name,
            AppPreferences.FAKE_SHUTDOWN_DURESS_PIN.name,
            AppPreferences.FAKE_SHUTDOWN_BIOMETRIC_EXIT.name,
            AppPreferences.FAKE_SHUTDOWN_INTRUDER_ON_FAIL.name,
            AppPreferences.FAVORITE_FEATURE_ROUTES.name
        )

        for (k in keys) {
            assertNotNull(k)
            assertTrue(k.isNotEmpty())
        }

        val uniqueKeys = keys.toSet()
        assertTrue(uniqueKeys.size == keys.size)
    }
}
