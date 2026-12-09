// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.controlcenter

import app.spectra.tweaker.features.controlcenter.CcShadeDetector.ShadeKind
import org.junit.Assert.assertEquals
import org.junit.Test

class CcShadeDetectorTest {

    @Test
    fun nonSystemUiPackageIsIgnored() {
        assertEquals(
            ShadeKind.NONE,
            CcShadeDetector.classify("com.android.settings", "QuickSettingsActivity", "Quick settings", null, ""),
        )
    }

    @Test
    fun detectsPixelAndAospQuickSettings() {
        assertEquals(
            ShadeKind.QUICK_SETTINGS,
            CcShadeDetector.classify("com.android.systemui", "com.android.systemui.qs.QSPanel", "Quick settings.", null, ""),
        )
        assertEquals(
            ShadeKind.QUICK_SETTINGS,
            CcShadeDetector.classify("com.android.systemui", "android.widget.FrameLayout", "", "com.android.systemui:id/quick_settings_panel", ""),
        )
    }

    @Test
    fun detectsOemControlCenter() {
        assertEquals(
            ShadeKind.QUICK_SETTINGS,
            CcShadeDetector.classify("com.android.systemui", "com.oplus.systemui.qs.OplusQsPanel", "Control Center", null, ""),
        )
    }

    @Test
    fun detectsNotificationShade() {
        assertEquals(
            ShadeKind.NOTIFICATION_SHADE,
            CcShadeDetector.classify("com.android.systemui", "com.android.systemui.shade.NotificationPanelView", "Notification shade.", null, ""),
        )
        assertEquals(
            ShadeKind.NOTIFICATION_SHADE,
            CcShadeDetector.classify("com.android.systemui", "android.widget.FrameLayout", "", "com.android.systemui:id/notification_panel", ""),
        )
    }

    @Test
    fun customKeywordOverridesToQuickSettings() {
        assertEquals(
            ShadeKind.QUICK_SETTINGS,
            CcShadeDetector.classify("com.android.systemui", "android.widget.FrameLayout", "Schnelleinstellungen", null, "Schnelleinstellungen"),
        )
    }

    @Test
    fun unrelatedSystemUiWindowReturnsNone() {
        assertEquals(
            ShadeKind.NONE,
            CcShadeDetector.classify("com.android.systemui", "com.android.systemui.volume.VolumeDialogImpl", "Volume", null, ""),
        )
    }
}
