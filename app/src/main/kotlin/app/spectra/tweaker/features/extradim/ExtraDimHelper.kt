// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.extradim

import android.content.Context
import android.provider.Settings
import app.spectra.tweaker.shizuku.ShizukuManager
import app.spectra.tweaker.shizuku.ShizukuProcessHelper

/**
 * Extra Dim (Reduce Bright Colors) controller, ported from Bhanu7773-dev/extradim.
 * Uses ColorDisplayManager reflection (Android 12+) with Settings.Secure & Shizuku fallbacks.
 */
object ExtraDimHelper {
    private const val KEY_ACTIVATED = "reduce_bright_colors_activated"
    private const val KEY_LEVEL = "reduce_bright_colors_level"

    fun isActivated(context: Context): Boolean {
        runCatching {
            val cdm = context.getSystemService("color_display")
            if (cdm != null) {
                val m = cdm.javaClass.getMethod("isReduceBrightColorsActivated")
                return m.invoke(cdm) as Boolean
            }
        }
        return runCatching { Settings.Secure.getInt(context.contentResolver, KEY_ACTIVATED, 0) == 1 }.getOrDefault(false)
    }

    fun getStrength(context: Context): Int {
        runCatching {
            val cdm = context.getSystemService("color_display")
            if (cdm != null) {
                val m = cdm.javaClass.getMethod("getReduceBrightColorsStrength")
                return (m.invoke(cdm) as Int).coerceIn(0, 100)
            }
        }
        return runCatching { Settings.Secure.getInt(context.contentResolver, KEY_LEVEL, 50).coerceIn(0, 100) }.getOrDefault(50)
    }

    fun setActivated(context: Context, enabled: Boolean): Boolean {
        val cdmOk = runCatching {
            val cdm = context.getSystemService("color_display") ?: return@runCatching false
            val m = cdm.javaClass.getMethod("setReduceBrightColorsActivated", Boolean::class.javaPrimitiveType)
            m.invoke(cdm, enabled)
            true
        }.getOrDefault(false)
        if (cdmOk) return true

        val value = if (enabled) 1 else 0
        if (runCatching { Settings.Secure.putInt(context.contentResolver, KEY_ACTIVATED, value) }.getOrDefault(false)) {
            return true
        }
        return runShizuku("settings put secure $KEY_ACTIVATED $value")
    }

    fun setStrength(context: Context, level: Int): Boolean {
        val clamped = level.coerceIn(0, 100)
        val cdmOk = runCatching {
            val cdm = context.getSystemService("color_display") ?: return@runCatching false
            val m = cdm.javaClass.getMethod("setReduceBrightColorsStrength", Int::class.javaPrimitiveType)
            m.invoke(cdm, clamped)
            true
        }.getOrDefault(false)
        if (cdmOk) return true

        if (runCatching { Settings.Secure.putInt(context.contentResolver, KEY_LEVEL, clamped) }.getOrDefault(false)) {
            return true
        }
        return runShizuku("settings put secure $KEY_LEVEL $clamped")
    }

    private fun runShizuku(cmd: String): Boolean {
        if (!ShizukuManager.isReady()) return false
        return runCatching {
            val proc = ShizukuProcessHelper.newProcess(arrayOf("sh", "-c", cmd)) ?: return false
            proc.waitFor() == 0
        }.getOrDefault(false)
    }
}
