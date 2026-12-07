// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.powermenu

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class PowerDialogDetectorTest {

    @Before
    fun reset() {
        PowerDialogDetector.signature = PowerDialogDetector.Signature("", "", "")
    }

    @Test
    fun heuristicMatchesSystemGlobalActions() {
        assertTrue(
            PowerDialogDetector.matchesHeuristic(
                "com.android.systemui",
                "com.android.systemui.globalactions.GlobalActionsDialogLite",
            ),
        )
        assertTrue(
            PowerDialogDetector.matchesHeuristic(
                "android",
                "com.android.server.policy.GlobalActions",
            ),
        )
        assertTrue(
            PowerDialogDetector.matchesHeuristic(
                "com.android.systemui",
                "com.oem.power_shutdown_panel",
            ),
        )
    }

    @Test
    fun heuristicIgnoresNonSystemAppsAndNormalDialogs() {
        assertFalse(
            PowerDialogDetector.matchesHeuristic(
                "com.example.app",
                "com.android.systemui.globalactions.GlobalActionsDialogLite",
            ),
        )
        assertFalse(
            PowerDialogDetector.matchesHeuristic(
                "com.android.systemui",
                "com.android.systemui.statusbar.NotificationShadeWindowView",
            ),
        )
    }

    @Test
    fun matchesOrHeuristicRespectsOwnPackageAndLearnedSignature() {
        assertFalse(
            PowerDialogDetector.matchesOrHeuristic(
                pkg = "com.spectra.tweaker",
                cls = "GlobalActionsDialog",
                allowHeuristic = true,
                ownPackage = "com.spectra.tweaker",
            ),
        )

        PowerDialogDetector.signature = PowerDialogDetector.Signature(
            pkg = "com.miui.powerkeeper",
            cls = "com.miui.powerkeeper.PowerMenuActivity",
            text = "",
        )
        assertTrue(
            PowerDialogDetector.matchesOrHeuristic(
                pkg = "com.miui.powerkeeper",
                cls = "com.miui.powerkeeper.PowerMenuActivity",
                allowHeuristic = false,
                ownPackage = "com.spectra.tweaker",
            ),
        )
    }
}
