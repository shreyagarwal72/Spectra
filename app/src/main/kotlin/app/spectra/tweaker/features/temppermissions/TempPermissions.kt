// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.temppermissions

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.PermissionInfo
import android.os.Build
import app.spectra.tweaker.data.AppPreferences
import app.spectra.tweaker.shizuku.ShellInputValidator
import app.spectra.tweaker.shizuku.ShizukuManager
import app.spectra.tweaker.shizuku.ShizukuProcessHelper
import app.spectra.tweaker.utils.SpectraLog
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONArray
import org.json.JSONObject

/** A runtime permission that Spectra granted to [packageName] and will take back at [expiresAt]. */
data class TempGrant(
    val packageName: String,
    val label: String,
    val permission: String,
    val expiresAt: Long,
) {
    val key: String get() = "$packageName|$permission"
}

object TempGrantCodec {
    fun encode(list: List<TempGrant>): String {
        val arr = JSONArray()
        list.forEach {
            arr.put(JSONObject().put("pkg", it.packageName).put("label", it.label).put("perm", it.permission).put("exp", it.expiresAt))
        }
        return arr.toString()
    }

    fun decode(json: String?): List<TempGrant> {
        if (json.isNullOrBlank()) return emptyList()
        return try {
            val arr = JSONArray(json)
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                val pkg = o.optString("pkg").ifBlank { return@mapNotNull null }
                val perm = o.optString("perm").ifBlank { return@mapNotNull null }
                TempGrant(pkg, o.optString("label").ifBlank { pkg }, perm, o.optLong("exp"))
            }
        } catch (_: Exception) {
            emptyList()
        }
    }
}

/**
 * Grants a runtime permission through Shizuku for a limited time. An exact alarm fires
 * [TempPermissionReceiver] when the time is up and the permission is revoked again. Grants are
 * stored in preferences so they survive reboots and can be retried if Shizuku was not running.
 */
object TempPermissions {
    private const val TAG = "TempPermissions"
    private val PERMISSION_REGEX = Regex("^[A-Za-z0-9_.]+$")
    private val mutex = Mutex()

    /** Dangerous permissions the app declares and does not hold right now. */
    @Suppress("DEPRECATION")
    fun grantablePermissions(context: Context, packageName: String): List<String> {
        val pm = context.packageManager
        val info = try {
            pm.getPackageInfo(packageName, PackageManager.GET_PERMISSIONS)
        } catch (_: Exception) {
            return emptyList()
        }
        val perms = info.requestedPermissions ?: return emptyList()
        val flags = info.requestedPermissionsFlags
        return perms.filterIndexed { i, perm ->
            val granted = flags != null && i < flags.size &&
                (flags[i] and android.content.pm.PackageInfo.REQUESTED_PERMISSION_GRANTED) != 0
            !granted && try {
                pm.getPermissionInfo(perm, 0).protectionLevel and PermissionInfo.PROTECTION_MASK_BASE ==
                    PermissionInfo.PROTECTION_DANGEROUS
            } catch (_: Exception) {
                false
            }
        }
    }

    suspend fun grant(context: Context, packageName: String, label: String, permission: String, minutes: Int): Boolean =
        mutex.withLock {
            if (!ShizukuManager.isReady()) return false
            if (!ShellInputValidator.isValidPackageName(packageName) || !PERMISSION_REGEX.matches(permission)) return false
            if (minutes <= 0) return false
            val ok = ShizukuProcessHelper.runCommand(
                "pm grant ${ShellInputValidator.quote(packageName)} ${ShellInputValidator.quote(permission)}"
            )
            if (!ok) return false
            val grant = TempGrant(packageName, label, permission, System.currentTimeMillis() + minutes * 60_000L)
            val list = load().filterNot { it.key == grant.key } + grant
            save(list)
            schedule(context, grant)
            true
        }

    /** Takes the permission back now and forgets the grant. */
    suspend fun revokeNow(context: Context, grant: TempGrant): Boolean = mutex.withLock { revokeLocked(context, grant) }

    /** Called by the alarm receiver. A grant whose time has not come yet is left alone. */
    suspend fun expire(context: Context, packageName: String, permission: String) = mutex.withLock {
        val grant = load().firstOrNull { it.packageName == packageName && it.permission == permission } ?: return@withLock
        if (grant.expiresAt > System.currentTimeMillis() + 2_000L) schedule(context, grant) else revokeLocked(context, grant)
    }

    /** Revokes everything that is due and re-arms the alarms for the rest (after a reboot, say). */
    suspend fun sweep(context: Context) = mutex.withLock {
        val now = System.currentTimeMillis()
        load().forEach { if (it.expiresAt <= now) revokeLocked(context, it) else schedule(context, it) }
    }

    private suspend fun load(): List<TempGrant> =
        TempGrantCodec.decode(AppPreferences.get(AppPreferences.TEMP_PERMS_JSON, "").first())

    private suspend fun save(list: List<TempGrant>) =
        AppPreferences.set(AppPreferences.TEMP_PERMS_JSON, TempGrantCodec.encode(list))

    private suspend fun revokeLocked(context: Context, grant: TempGrant): Boolean {
        val installed = try {
            context.packageManager.getPackageInfo(grant.packageName, 0)
            true
        } catch (_: Exception) {
            false
        }
        val done = if (!installed) {
            true
        } else {
            ShizukuManager.isReady() && ShizukuProcessHelper.runCommand(
                "pm revoke ${ShellInputValidator.quote(grant.packageName)} ${ShellInputValidator.quote(grant.permission)}"
            )
        }
        if (!done) {
            SpectraLog.w(TAG, "Could not revoke ${grant.permission} from ${grant.packageName} yet")
            return false
        }
        cancelAlarm(context, grant)
        save(load().filterNot { it.key == grant.key })
        return true
    }

    private fun pendingIntent(context: Context, grant: TempGrant): PendingIntent {
        val intent = Intent(context, TempPermissionReceiver::class.java)
            .putExtra(TempPermissionReceiver.EXTRA_PACKAGE, grant.packageName)
            .putExtra(TempPermissionReceiver.EXTRA_PERMISSION, grant.permission)
        return PendingIntent.getBroadcast(
            context, grant.key.hashCode(), intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun schedule(context: Context, grant: TempGrant) {
        val am = context.getSystemService(AlarmManager::class.java) ?: return
        val pi = pendingIntent(context, grant)
        try {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || am.canScheduleExactAlarms()) {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, grant.expiresAt, pi)
            } else {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, grant.expiresAt, pi)
            }
        } catch (e: SecurityException) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, grant.expiresAt, pi)
        }
    }

    private fun cancelAlarm(context: Context, grant: TempGrant) {
        val am = context.getSystemService(AlarmManager::class.java) ?: return
        am.cancel(pendingIntent(context, grant))
    }
}
