// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.flagship

import app.spectra.tweaker.shizuku.ShizukuProcessHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class OneUiState(
    val gosDisabled: Boolean = false,
    val dozeDisabled: Boolean = false,
    val shutterMuted: Boolean = false,
    val forceDark: Boolean = false,
)

/**
 * Samsung One UI hidden-feature helper modeled on lab-ok/galaxy-goat (GPL-3.0).
 */
object OneUiHelper {

    const val GOS_PKG = "com.samsung.android.game.gos"
    private const val SHUTTER_KEY = "csc_pref_camera_forced_shuttersound_key"
    private const val FORCE_DARK_PROP = "debug.hwui.force_dark"

    suspend fun readState(): OneUiState = withContext(Dispatchers.IO) {
        val disabledPkgs = ShizukuProcessHelper.runCommandWithOutput("pm list packages -d").second
        val gosDisabled = disabledPkgs.contains("package:$GOS_PKG")
        val dozeOut = ShizukuProcessHelper.runCommandWithOutput("dumpsys deviceidle enabled").second.trim()
        val dozeDisabled = dozeOut == "0"
        val shutterOut = ShizukuProcessHelper.runCommandWithOutput("settings get system $SHUTTER_KEY").second.trim()
        val shutterMuted = shutterOut == "0"
        val darkOut = ShizukuProcessHelper.runCommandWithOutput("getprop $FORCE_DARK_PROP").second.trim()
        val forceDark = darkOut.equals("true", ignoreCase = true) || darkOut == "1"
        OneUiState(gosDisabled, dozeDisabled, shutterMuted, forceDark)
    }

    suspend fun setGosDisabled(disable: Boolean): Boolean = withContext(Dispatchers.IO) {
        val cmd = if (disable) "pm disable-user --user 0 $GOS_PKG" else "pm enable --user 0 $GOS_PKG"
        ShizukuProcessHelper.runCommand(cmd)
    }

    suspend fun setDozeDisabled(disable: Boolean): Boolean = withContext(Dispatchers.IO) {
        val cmd = if (disable) "dumpsys deviceidle disable" else "dumpsys deviceidle enable"
        ShizukuProcessHelper.runCommand(cmd)
    }

    suspend fun setShutterMuted(mute: Boolean): Boolean = withContext(Dispatchers.IO) {
        val value = if (mute) "0" else "1"
        ShizukuProcessHelper.runCommand("settings put system $SHUTTER_KEY $value")
    }

    suspend fun setForceDark(enable: Boolean): Boolean = withContext(Dispatchers.IO) {
        val value = if (enable) "true" else "false"
        ShizukuProcessHelper.runCommand("setprop $FORCE_DARK_PROP $value")
    }
}
