// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.a11ymanager

import android.accessibilityservice.AccessibilityServiceInfo
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.provider.Settings
import android.view.accessibility.AccessibilityManager as AndroidAccessibilityManager
import app.spectra.tweaker.shizuku.ShizukuManager
import app.spectra.tweaker.shizuku.ShizukuProcessHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class A11yServiceEntry(
    val id: String,
    val label: String,
    val packageName: String,
    val isEnabled: Boolean,
    val isKeepAlive: Boolean,
)

object SpectraA11yManager {
    private const val PREFS = "spectra_a11y_manager"
    private const val KEY_KEEP_ALIVE = "keep_alive_services"

    fun getKeepAliveSet(context: Context): Set<String> =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getStringSet(KEY_KEEP_ALIVE, emptySet())
            ?.toSet()
            ?: emptySet()

    fun setKeepAlive(context: Context, serviceId: String, enabled: Boolean) {
        val sp = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val next = getKeepAliveSet(context).toMutableSet()
        if (enabled) next.add(serviceId) else next.remove(serviceId)
        sp.edit().putStringSet(KEY_KEEP_ALIVE, next).apply()
    }

    fun getEnabledServices(context: Context): Set<String> {
        val raw = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
        ).orEmpty()
        return raw.split(':')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .toSet()
    }

    fun listInstalledServices(context: Context): List<A11yServiceEntry> {
        val am = context.getSystemService(Context.ACCESSIBILITY_SERVICE) as AndroidAccessibilityManager
        val pm = context.packageManager
        val enabled = getEnabledServices(context)
        val keepAlive = getKeepAliveSet(context)
        return am.installedAccessibilityServiceList
            .map { info: AccessibilityServiceInfo ->
                val si = info.resolveInfo.serviceInfo
                val cn = ComponentName(si.packageName, si.name)
                val id = cn.flattenToShortString()
                val fullId = cn.flattenToString()
                val isOn = enabled.any { it.equals(id, ignoreCase = true) || it.equals(fullId, ignoreCase = true) }
                val label = runCatching { info.resolveInfo.loadLabel(pm).toString() }
                    .getOrDefault(si.name.substringAfterLast('.'))
                A11yServiceEntry(
                    id = id,
                    label = label,
                    packageName = si.packageName,
                    isEnabled = isOn,
                    isKeepAlive = keepAlive.contains(id),
                )
            }
            .sortedWith(compareByDescending<A11yServiceEntry> { it.isEnabled }.thenBy { it.label.lowercase() })
    }

    suspend fun setServiceEnabled(context: Context, serviceId: String, enable: Boolean): Boolean =
        withContext(Dispatchers.IO) {
            val current = getEnabledServices(context).toMutableSet()
            if (enable) {
                current.add(serviceId)
            } else {
                current.removeAll { it.equals(serviceId, ignoreCase = true) }
            }
            val joined = current.joinToString(":")
            val hasWriteSecure = context.checkSelfPermission(android.Manifest.permission.WRITE_SECURE_SETTINGS) ==
                PackageManager.PERMISSION_GRANTED
            if (hasWriteSecure) {
                val ok1 = runCatching {
                    Settings.Secure.putString(
                        context.contentResolver,
                        Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
                        joined,
                    )
                }.getOrDefault(false)
                val ok2 = runCatching {
                    Settings.Secure.putInt(
                        context.contentResolver,
                        Settings.Secure.ACCESSIBILITY_ENABLED,
                        if (current.isNotEmpty()) 1 else 0,
                    )
                }.getOrDefault(false)
                if (ok1 && ok2) return@withContext true
            }
            if (ShizukuManager.isRunning() && ShizukuManager.hasPermission()) {
                val quoted = "'${joined.replace("'", "'\\''")}'"
                val enabledInt = if (current.isNotEmpty()) 1 else 0
                return@withContext ShizukuProcessHelper.runCommand(
                    "settings put secure enabled_accessibility_services $quoted; settings put secure accessibility_enabled $enabledInt"
                )
            }
            false
        }

    suspend fun enforceKeepAlive(context: Context): Int = withContext(Dispatchers.IO) {
        val keepAlive = getKeepAliveSet(context)
        if (keepAlive.isEmpty()) return@withContext 0
        val current = getEnabledServices(context)
        var restored = 0
        for (id in keepAlive) {
            if (current.none { it.equals(id, ignoreCase = true) }) {
                if (setServiceEnabled(context, id, true)) restored++
            }
        }
        restored
    }
}
