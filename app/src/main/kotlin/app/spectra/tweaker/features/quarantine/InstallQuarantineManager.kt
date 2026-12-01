// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.quarantine

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.content.pm.PermissionInfo
import app.spectra.tweaker.data.AppPreferences
import app.spectra.tweaker.features.appfreezer.AppFreezerHelper
import app.spectra.tweaker.shizuku.ShellInputValidator
import app.spectra.tweaker.shizuku.ShizukuManager
import app.spectra.tweaker.shizuku.ShizukuProcessHelper
import app.spectra.tweaker.utils.SpectraLog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

/** One app that was put in quarantine right after it was installed. */
data class QuarantineEntry(
    val packageName: String,
    val label: String,
    val time: Long,
    val summary: String,
)

object QuarantineLog {
    private const val MAX = 40

    fun decode(json: String?): List<QuarantineEntry> {
        if (json.isNullOrBlank()) return emptyList()
        return try {
            val arr = JSONArray(json)
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                val pkg = o.optString("pkg").ifBlank { return@mapNotNull null }
                QuarantineEntry(pkg, o.optString("label").ifBlank { pkg }, o.optLong("t"), o.optString("sum"))
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun encode(list: List<QuarantineEntry>): String {
        val arr = JSONArray()
        list.take(MAX).forEach {
            arr.put(JSONObject().put("pkg", it.packageName).put("label", it.label).put("t", it.time).put("sum", it.summary))
        }
        return arr.toString()
    }

    /** Newest first, one entry per package. */
    fun add(existing: List<QuarantineEntry>, entry: QuarantineEntry): List<QuarantineEntry> =
        (listOf(entry) + existing.filterNot { it.packageName == entry.packageName }).take(MAX)
}

/**
 * Watches for freshly installed apps (runtime ACTION_PACKAGE_ADDED receiver, hosted by
 * SpectraForegroundService) and locks them down through Shizuku before they get a chance to
 * run in the background: dangerous permissions revoked, background execution denied,
 * standby bucket set to restricted and, optionally, force-stopped.
 */
class InstallQuarantineManager(private val context: Context) {
    private val appContext = context.applicationContext
    private var scope: CoroutineScope? = null
    private var registered = false

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context, intent: Intent) {
            if (intent.action != Intent.ACTION_PACKAGE_ADDED) return
            // Updates also send PACKAGE_ADDED; only brand-new installs are quarantined.
            if (intent.getBooleanExtra(Intent.EXTRA_REPLACING, false)) return
            val pkg = intent.data?.schemeSpecificPart ?: return
            scope?.launch { quarantine(pkg) }
        }
    }

    @Synchronized
    fun start() {
        if (registered) return
        scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
        val filter = IntentFilter(Intent.ACTION_PACKAGE_ADDED).apply { addDataScheme("package") }
        appContext.registerReceiver(receiver, filter)
        registered = true
    }

    @Synchronized
    fun stop() {
        if (!registered) return
        try { appContext.unregisterReceiver(receiver) } catch (e: Exception) { SpectraLog.w(TAG, "unregister failed", e) }
        scope?.cancel()
        scope = null
        registered = false
    }

    private suspend fun quarantine(pkg: String) {
        if (pkg == appContext.packageName || !ShellInputValidator.isValidPackageName(pkg)) return
        delay(1500) // let the installer finish committing the package
        val pm = appContext.packageManager
        val info: PackageInfo = try {
            @Suppress("DEPRECATION")
            pm.getPackageInfo(pkg, PackageManager.GET_PERMISSIONS)
        } catch (_: Exception) {
            return
        }
        val appInfo = info.applicationInfo ?: return
        if (appInfo.flags and ApplicationInfo.FLAG_SYSTEM != 0) return

        val doRevoke = AppPreferences.get(AppPreferences.QUARANTINE_REVOKE, true).first()
        val doBackground = AppPreferences.get(AppPreferences.QUARANTINE_BACKGROUND, true).first()
        val doBucket = AppPreferences.get(AppPreferences.QUARANTINE_BUCKET, true).first()
        val doFreeze = AppPreferences.get(AppPreferences.QUARANTINE_FREEZE, false).first()
        val label = runCatching { pm.getApplicationLabel(appInfo).toString() }.getOrDefault(pkg)

        if (!ShizukuManager.isReady()) {
            SpectraLog.w(TAG, "Shizuku not ready, skipped quarantine for $pkg")
            return
        }

        val parts = mutableListOf<String>()
        val q = ShellInputValidator.quote(pkg)

        if (doRevoke) {
            val revoked = revokeDangerous(pm, info)
            if (revoked > 0) parts.add("$revoked permissions revoked")
        }
        if (doBackground) {
            val ok1 = ShizukuProcessHelper.runCommand("cmd appops set $q RUN_ANY_IN_BACKGROUND ignore")
            val ok2 = ShizukuProcessHelper.runCommand("cmd appops set $q RUN_IN_BACKGROUND ignore")
            if (ok1 || ok2) parts.add("background blocked")
        }
        if (doBucket && ShizukuProcessHelper.runCommand("am set-standby-bucket $q restricted")) {
            parts.add("restricted bucket")
        }
        if (doFreeze && AppFreezerHelper.freezeApp(pkg)) parts.add("stopped")

        if (parts.isEmpty()) parts.add("nothing to change")
        val entry = QuarantineEntry(pkg, label, System.currentTimeMillis(), parts.joinToString(", "))
        val current = QuarantineLog.decode(AppPreferences.get(AppPreferences.QUARANTINE_LOG_JSON, "").first())
        AppPreferences.set(AppPreferences.QUARANTINE_LOG_JSON, QuarantineLog.encode(QuarantineLog.add(current, entry)))
    }

    @Suppress("DEPRECATION")
    private fun revokeDangerous(pm: PackageManager, info: PackageInfo): Int {
        val perms = info.requestedPermissions ?: return 0
        val flags = info.requestedPermissionsFlags
        val q = ShellInputValidator.quote(info.packageName)
        var count = 0
        perms.forEachIndexed { i, perm ->
            val granted = flags != null && i < flags.size &&
                (flags[i] and PackageInfo.REQUESTED_PERMISSION_GRANTED) != 0
            if (!granted) return@forEachIndexed
            val dangerous = try {
                pm.getPermissionInfo(perm, 0).protectionLevel and PermissionInfo.PROTECTION_MASK_BASE ==
                    PermissionInfo.PROTECTION_DANGEROUS
            } catch (_: Exception) {
                false
            }
            if (dangerous && ShizukuProcessHelper.runCommand("pm revoke $q ${ShellInputValidator.quote(perm)}")) count++
        }
        return count
    }

    companion object {
        private const val TAG = "InstallQuarantine"

        /** Undo the background/standby restrictions on an app the user trusts. */
        fun release(packageName: String): Boolean {
            if (!ShellInputValidator.isValidPackageName(packageName) || !ShizukuManager.isReady()) return false
            val q = ShellInputValidator.quote(packageName)
            val a = ShizukuProcessHelper.runCommand("cmd appops set $q RUN_ANY_IN_BACKGROUND allow")
            val b = ShizukuProcessHelper.runCommand("cmd appops set $q RUN_IN_BACKGROUND allow")
            val c = ShizukuProcessHelper.runCommand("am set-standby-bucket $q active")
            return a || b || c
        }
    }
}
