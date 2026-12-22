// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.privileged

import android.accessibilityservice.AccessibilityService
import app.spectra.tweaker.services.SpectraAccessibilityService
import app.spectra.tweaker.shizuku.ShizukuManager
import app.spectra.tweaker.shizuku.ShizukuProcessHelper

/** System actions through Shizuku/ADB, with the accessibility service as fallback. Call off the main thread. */
object PrivilegedActions {
    private fun shell(command: String): Boolean =
        ShizukuManager.isReady() && ShizukuProcessHelper.runCommand(command)

    fun global(action: Int): Boolean {
        val service = SpectraAccessibilityService.instance
        // The accessibility lock keeps biometric unlock behaviour, so prefer it when it is on.
        if (action == AccessibilityService.GLOBAL_ACTION_LOCK_SCREEN && service != null) {
            return service.performGlobalAction(action)
        }
        val command = when (action) {
            AccessibilityService.GLOBAL_ACTION_BACK -> "input keyevent 4"
            AccessibilityService.GLOBAL_ACTION_HOME -> "input keyevent 3"
            AccessibilityService.GLOBAL_ACTION_RECENTS -> "input keyevent 187"
            AccessibilityService.GLOBAL_ACTION_LOCK_SCREEN -> "input keyevent 223"
            AccessibilityService.GLOBAL_ACTION_TAKE_SCREENSHOT ->
                "mkdir -p /sdcard/Pictures/Screenshots && screencap -p /sdcard/Pictures/Screenshots/Spectra_$(date +%s).png"
            else -> null
        }
        if (command != null && shell(command)) return true
        return service?.performGlobalAction(action) == true
    }

    fun tap(x: Float, y: Float): Boolean = shell("input tap ${x.toInt()} ${y.toInt()}")

    fun swipe(x1: Float, y1: Float, x2: Float, y2: Float, durationMs: Long): Boolean =
        shell("input swipe ${x1.toInt()} ${y1.toInt()} ${x2.toInt()} ${y2.toInt()} $durationMs")
}
