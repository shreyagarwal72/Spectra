// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.osblur

import android.content.Context
import android.os.Build
import android.provider.Settings
import android.view.WindowManager
import app.spectra.tweaker.shizuku.ShizukuManager
import app.spectra.tweaker.shizuku.ShizukuProcessHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object OsBlurHelper {

    data class Status(
        val apiSupported: Boolean,
        val surfaceFlingerSupported: Boolean?,
        val crossWindowBlurEnabled: Boolean?,
        val settingEnabled: Boolean,
        val canToggle: Boolean,
    ) {
        val isSupported: Boolean
            get() = apiSupported && (surfaceFlingerSupported != false)

        val isEffectivelyEnabled: Boolean
            get() = isSupported && settingEnabled && (crossWindowBlurEnabled != false)
    }

    suspend fun getStatus(context: Context): Status = withContext(Dispatchers.IO) {
        val apiSupported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

        val sfProp = runCatching {
            val proc = Runtime.getRuntime().exec(arrayOf("getprop", "ro.surface_flinger.supports_background_blur"))
            proc.inputStream.bufferedReader().readText().trim().takeIf { it.isNotEmpty() }
        }.getOrNull() ?: runCatching {
            val (ok, out) = ShizukuProcessHelper.runCommandWithOutput("getprop ro.surface_flinger.supports_background_blur")
            if (ok) out.trim().takeIf { it.isNotEmpty() } else null
        }.getOrNull()
        val sfSupported = when (sfProp) {
            "1", "true" -> true
            "0", "false" -> false
            else -> null
        }

        val crossWindowEnabled = if (apiSupported) {
            runCatching {
                context.getSystemService(WindowManager::class.java)?.isCrossWindowBlurEnabled
            }.getOrNull()
        } else {
            false
        }

        val disableVal = runCatching {
            Settings.Global.getInt(context.contentResolver, "disable_window_blurs", 0)
        }.getOrDefault(0)

        val canToggle = apiSupported && (ShizukuManager.isReady() || hasWriteSecureSettings(context))

        Status(
            apiSupported = apiSupported,
            surfaceFlingerSupported = sfSupported,
            crossWindowBlurEnabled = crossWindowEnabled,
            settingEnabled = disableVal == 0,
            canToggle = canToggle,
        )
    }

    suspend fun setBlurEnabled(context: Context, enable: Boolean): Result<Unit> = withContext(Dispatchers.IO) {
        val value = if (enable) 0 else 1
        // Try direct Settings.Global first if WRITE_SECURE_SETTINGS is granted.
        if (hasWriteSecureSettings(context)) {
            val ok = runCatching {
                Settings.Global.putInt(context.contentResolver, "disable_window_blurs", value)
            }.getOrDefault(false)
            if (ok) return@withContext Result.success(Unit)
        }

        val (code, _, err) = ShizukuProcessHelper.runCommandDetailed("settings put global disable_window_blurs $value")
        if (code == 0) {
            Result.success(Unit)
        } else {
            Result.failure(IllegalStateException(err.ifBlank { "Failed to update disable_window_blurs" }))
        }
    }

    private fun hasWriteSecureSettings(context: Context): Boolean {
        return context.checkSelfPermission(android.Manifest.permission.WRITE_SECURE_SETTINGS) ==
            android.content.pm.PackageManager.PERMISSION_GRANTED
    }
}
