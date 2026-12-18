// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.universalpip

import android.app.ActivityOptions
import android.content.Context
import android.content.Intent
import android.graphics.Rect
import android.hardware.display.DisplayManager
import android.view.Display
import android.view.KeyEvent
import app.spectra.tweaker.shizuku.ShizukuProcessHelper

object PipHelper {

    fun isPipActive(): Boolean {
        val (_, out, _) = ShizukuProcessHelper.runCommandDetailed("settings get global overlay_display_devices")
        val trimmed = out.trim()
        return trimmed.isNotEmpty() && !trimmed.equals("null", ignoreCase = true)
    }

    /**
     * Resolves the virtual overlay display ID cleanly from `DisplayManager` (preferred) or
     * `dumpsys display` (`Display <id>:` header), never grabbing resolution/refresh-rate numbers.
     */
    fun getOverlayDisplayId(context: Context? = null): Int {
        if (context != null) {
            val dm = context.getSystemService(DisplayManager::class.java)
            val overlay = dm?.displays?.lastOrNull { d ->
                d.displayId != Display.DEFAULT_DISPLAY &&
                    d.name.contains("Overlay", ignoreCase = true)
            }
            if (overlay != null) return overlay.displayId
        }
        val (_, out, _) = ShizukuProcessHelper.runCommandDetailed("dumpsys display | grep -E 'Display [0-9]+:'")
        return Regex("""Display\s+(\d+):""")
            .findAll(out)
            .mapNotNull { it.groupValues[1].toIntOrNull() }
            .filter { it != 0 }
            .maxOrNull() ?: 0
    }

    fun getWindowSpec(context: Context): String {
        val m = context.resources.displayMetrics
        val shortEdge = minOf(m.widthPixels, m.heightPixels).coerceAtLeast(360)
        val longEdge = (shortEdge * 9f / 16f).toInt().coerceAtLeast(220)
        val dpi = m.densityDpi.coerceIn(160, 480)
        return "${shortEdge}x${longEdge}/$dpi"
    }

    fun enablePip(context: Context, targetPackage: String? = null): Boolean {
        val pkg = targetPackage?.takeIf { it.isNotBlank() } ?: run {
            val (_, out, _) = ShizukuProcessHelper.runCommandDetailed("dumpsys window displays | grep -E 'mCurrentFocus'")
            val match = Regex("""([A-Za-z0-9_.]+)/([A-Za-z0-9_.$]+)""").find(out) ?: return false
            match.groupValues[1].takeIf { it.isNotBlank() } ?: return false
        }
        val spec = getWindowSpec(context)
        if (!ShizukuProcessHelper.runCommand("settings put global overlay_display_devices $spec")) {
            return false
        }
        Thread.sleep(500)
        val displayId = getOverlayDisplayId(context)
        if (displayId == 0) {
            disablePip()
            return false
        }
        val cmd = "am start -n ${context.packageName}/${PipControlActivity::class.java.name} " +
            "--es package ${app.spectra.tweaker.shizuku.ShellInputValidator.quote(pkg)} --ei ${PipControlActivity.EXTRA_DISPLAY_ID} $displayId --display $displayId"
        val ok = ShizukuProcessHelper.runCommand(cmd)
        if (!ok) disablePip()
        return ok
    }

    /**
     * Mi-Freeform / Taskbar style native freeform window launch (Android 12–16): pops [targetPackage]
     * into a resizable floating window (`WINDOWING_MODE_FREEFORM = 5`) without needing overlay_display_devices.
     */
    fun launchFreeform(context: Context, targetPackage: String): Boolean {
        val launch = context.packageManager.getLaunchIntentForPackage(targetPackage) ?: return false
        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_MULTIPLE_TASK)
        ShizukuProcessHelper.runCommand("settings put global enable_freeform_support 1")
        val m = context.resources.displayMetrics
        val w = (minOf(m.widthPixels, m.heightPixels) * 0.65f).toInt()
        val h = (w * 1.45f).toInt()
        val left = (m.widthPixels - w) / 2
        val top = (m.heightPixels - h) / 3
        val bounds = Rect(left, top, left + w, top + h)
        return runCatching {
            val opts = ActivityOptions.makeBasic()
            opts.setLaunchBounds(bounds)
            val setMode = ActivityOptions::class.java.getMethod("setLaunchWindowingMode", Int::class.javaPrimitiveType)
            setMode.invoke(opts, 5) // WindowConfiguration.WINDOWING_MODE_FREEFORM
            context.startActivity(launch, opts.toBundle())
            true
        }.getOrDefault(false)
    }

    fun disablePip() {
        ShizukuProcessHelper.runCommand("settings put global overlay_display_devices null")
        Thread.sleep(300)
        ShizukuProcessHelper.runCommand("input keyevent ${KeyEvent.KEYCODE_MEDIA_PLAY}")
    }

    fun toggleOrShowControls(context: Context) {
        if (isPipActive()) {
            disablePip()
        } else {
            enablePip(context)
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
