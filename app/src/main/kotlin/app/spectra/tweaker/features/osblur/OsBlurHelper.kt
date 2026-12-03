// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.osblur

import android.content.Context
import android.os.Build
import android.provider.Settings
import android.view.WindowManager
import app.spectra.tweaker.utils.ShellExecutor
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
            val res = ShellExecutor.exec("getprop ro.surface_flinger.supports_background_blur")
            res.output.trim().takeIf { it.isNotEmpty() }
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

        val canToggle = apiSupported && (ShellExecutor.hasPrivilegedShell() || hasWriteSecureSettings(context))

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

        val res = ShellExecutor.exec("settings put global disable_window_blurs $value")
        if (res.success) {
            Result.success(Unit)
        } else {
            Result.failure(IllegalStateException(res.error.ifBlank { "Failed to update disable_window_blurs" }))
        }
    }

    private fun hasWriteSecureSettings(context: Context): Boolean {
        return context.checkSelfPermission(android.Manifest.permission.WRITE_SECURE_SETTINGS) ==
            android.content.pm.PackageManager.PERMISSION_GRANTED
    }
}
