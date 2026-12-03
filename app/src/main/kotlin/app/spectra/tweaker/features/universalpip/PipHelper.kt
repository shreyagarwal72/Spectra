// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.universalpip

import android.content.Context
import android.content.Intent
import android.view.KeyEvent
import app.spectra.tweaker.shizuku.ShizukuProcessHelper

object PipHelper {

    fun isPipActive(): Boolean {
        val (_, out, _) = ShizukuProcessHelper.runCommandDetailed("settings get global overlay_display_devices")
        val trimmed = out.trim()
        return trimmed.isNotEmpty() && !trimmed.equals("null", ignoreCase = true)
    }

    fun getOverlayDisplayId(): Int {
        val (_, out, _) = ShizukuProcessHelper.runCommandDetailed("dumpsys display | grep 'Display [0-9][0-9]*'")
        return Regex("\\d+")
            .findAll(out)
            .map { it.value.toInt() }
            .filter { it != 0 }
            .maxOrNull() ?: 0
    }

    fun getWindowSpec(context: Context): String {
        val m = context.resources.displayMetrics
        val w = m.widthPixels
        val h = ((m.widthPixels / (m.heightPixels.toFloat() / m.widthPixels)) + 100).toInt()
        return "${w}x${h}/240"
    }

    fun enablePip(context: Context, targetPackage: String? = null): Boolean {
        val pkg = targetPackage?.takeIf { it.isNotBlank() } ?: run {
            val (_, out, _) = ShizukuProcessHelper.runCommandDetailed("dumpsys window displays | grep -E 'mCurrentFocus'")
            val token = out.trim().split(Regex("\\s+")).getOrNull(4) ?: return false
            token.substringBefore("/").takeIf { it.isNotBlank() } ?: return false
        }
        val spec = getWindowSpec(context)
        if (!ShizukuProcessHelper.runCommand("settings put global overlay_display_devices $spec")) {
            return false
        }
        Thread.sleep(500)
        val displayId = getOverlayDisplayId()
        if (displayId == 0) {
            disablePip()
            return false
        }
        val cmd = "am start -n ${context.packageName}/${PipControlActivity::class.java.name} --es package $pkg --display $displayId"
        val ok = ShizukuProcessHelper.runCommand(cmd)
        if (!ok) disablePip()
        return ok
    }

    fun disablePip() {
        Thread {
            ShizukuProcessHelper.runCommand("settings put global overlay_display_devices null")
            Thread.sleep(500)
            ShizukuProcessHelper.runCommand("input keyevent ${KeyEvent.KEYCODE_MEDIA_PLAY}")
        }.start()
    }

    fun toggleOrShowControls(context: Context) {
        if (isPipActive()) {
            Thread {
                ShizukuProcessHelper.runCommand(
                    "am start -n ${context.packageName}/${PipControlActivity::class.java.name} --display 0"
                )
            }.start()
        } else {
            Thread {
                Thread.sleep(1500)
                enablePip(context)
            }.start()
        }
    }

    fun sendDisplayKeyEvent(displayId: Int, keyCode: Int) {
        ShizukuProcessHelper.runCommand("input -d $displayId keyevent $keyCode")
    }

    fun sendDisplayTap(displayId: Int, x: Int, y: Int) {
        ShizukuProcessHelper.runCommand("input -d $displayId tap $x $y")
    }

    fun launchControlOverlay(context: Context) {
        val intent = Intent(context, PipControlActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }
}
