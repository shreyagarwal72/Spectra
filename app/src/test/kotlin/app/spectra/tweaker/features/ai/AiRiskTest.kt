// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AiRiskTest {
    @Test fun tierRules() {
        assertFalse(AiRisk.needsConfirm(AiTier.T0_READ, false))
        assertTrue(AiRisk.needsConfirm(AiTier.T1_REVERSIBLE, false))
        assertFalse(AiRisk.needsConfirm(AiTier.T1_REVERSIBLE, true))
        assertTrue(AiRisk.needsConfirm(AiTier.T2_DESTRUCTIVE, true))
        assertTrue(AiRisk.needsConfirm(AiTier.T2_DESTRUCTIVE, false))
    }

    @Test fun blockedSettings() {
        assertTrue(AiRisk.isBlockedSetting("adb_enabled"))
        assertTrue(AiRisk.isBlockedSetting("ENABLED_ACCESSIBILITY_SERVICES"))
        assertTrue(AiRisk.isBlockedSetting("lockscreen_something"))
        assertFalse(AiRisk.isBlockedSetting("screen_off_timeout"))
    }

    @Test fun storagePaths() {
        assertEquals("/sdcard/Download/a.zip", AiRisk.cleanStoragePath(" /sdcard/Download/a.zip/ "))
        assertNull(AiRisk.cleanStoragePath("/sdcard"))
        assertNull(AiRisk.cleanStoragePath("/sdcard/Download"))
        assertNull(AiRisk.cleanStoragePath("/sdcard/Download/../../data"))
        assertNull(AiRisk.cleanStoragePath("/data/data/app.spectra.tweaker/x/y"))
        assertNull(AiRisk.cleanStoragePath("/sdcard//x/y"))
        assertNull(AiRisk.cleanStoragePath("/sdcard/a/b\nrm"))
    }

    @Test fun settingValues() {
        assertTrue(AiRisk.isValidSettingValue("60000"))
        assertFalse(AiRisk.isValidSettingValue("a\nb"))
        assertFalse(AiRisk.isValidSettingValue("x".repeat(201)))
    }
}
