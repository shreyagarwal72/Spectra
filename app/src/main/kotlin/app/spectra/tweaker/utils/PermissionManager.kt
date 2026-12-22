// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.utils

import android.app.AlarmManager
import android.app.AppOpsManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Process
import android.provider.Settings
import android.view.accessibility.AccessibilityManager
import androidx.core.content.ContextCompat
import app.spectra.tweaker.shizuku.ShizukuManager

object PermissionManager {

    fun hasOverlayPermission(context: Context): Boolean =
        Settings.canDrawOverlays(context)

    fun isAccessibilityEnabled(context: Context): Boolean {
        val enabledServices = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false
        return enabledServices.contains(context.packageName)
    }

    fun isNotificationListenerEnabled(context: Context): Boolean {
        if (androidx.core.app.NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName)) {
            return true
        }
        val flat = Settings.Secure.getString(
            context.contentResolver, "enabled_notification_listeners"
        ) ?: return false
        return flat.split(':').any {
            android.content.ComponentName.unflattenFromString(it)?.packageName == context.packageName
        }
    }

    fun hasUsageStatsPermission(context: Context): Boolean {
        return try {
            val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
            val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                appOps.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
            } else {
                @Suppress("DEPRECATION")
                appOps.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
            }
            mode == AppOpsManager.MODE_ALLOWED
        } catch (e: Exception) { false }
    }

    fun hasExactAlarmPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            am.canScheduleExactAlarms()
        } else true
    }

    fun hasPermission(context: Context, permission: String): Boolean =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

    fun hasPostNotifications(context: Context): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU)
            hasPermission(context, android.Manifest.permission.POST_NOTIFICATIONS)
        else true

    fun hasRecordAudio(context: Context): Boolean =
        hasPermission(context, android.Manifest.permission.RECORD_AUDIO)

    fun hasCamera(context: Context): Boolean =
        hasPermission(context, android.Manifest.permission.CAMERA)

    fun hasReadMediaImages(context: Context): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU)
            hasPermission(context, android.Manifest.permission.READ_MEDIA_IMAGES)
        else hasPermission(context, android.Manifest.permission.READ_EXTERNAL_STORAGE)

    // Open Settings helpers
    fun openOverlaySettings(context: Context) = context.startActivity(
        Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    )

    fun openAccessibilitySettings(context: Context) = context.startActivity(
        Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    )

    fun ensureNotificationListenerComponentEnabled(context: Context) {
        runCatching {
            val cn = android.content.ComponentName(
                context.packageName,
                "app.spectra.tweaker.services.SpectraNotificationListenerService",
            )
            context.packageManager.setComponentEnabledSetting(
                cn,
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                PackageManager.DONT_KILL_APP,
            )
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                android.service.notification.NotificationListenerService.requestRebind(cn)
            }
        }
    }

    fun grantNotificationListenerViaShizuku(context: Context): Boolean {
        if (!ShizukuManager.isReady()) return false
        ensureNotificationListenerComponentEnabled(context)
        val ok = app.spectra.tweaker.shizuku.ShizukuProcessHelper.runCommand(
            "cmd notification allow_listener ${context.packageName}/app.spectra.tweaker.services.SpectraNotificationListenerService"
        )
        if (ok) ensureNotificationListenerComponentEnabled(context)
        return ok
    }

    fun openNotificationListenerSettings(context: Context) {
        ensureNotificationListenerComponentEnabled(context)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val cn = android.content.ComponentName(
                context.packageName,
                "app.spectra.tweaker.services.SpectraNotificationListenerService",
            )
            val detail = Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS)
                .putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, cn.flattenToString())
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            try {
                context.startActivity(detail)
                return
            } catch (_: Exception) {
            }
        }
        context.startActivity(
            Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }

    fun openAppInfoSettings(context: Context) = context.startActivity(
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    )

    fun openUsageAccessSettings(context: Context) = context.startActivity(
        Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    )

    fun openExactAlarmSettings(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            context.startActivity(
                Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }

    // Shizuku
    // True when the Shizuku service is alive (binder connected).
    fun isShizukuRunning(): Boolean = ShizukuManager.isRunning()

    // True when permission was granted via the Shizuku dialog.
    // Also true when Spectra's built-in ADB connection is active, so features unlock with either backend.
    fun isShizukuGranted(): Boolean = ShizukuManager.isReady()

    @Suppress("UNUSED_PARAMETER")
    fun requestShizukuPermission(context: Context) = ShizukuManager.requestPermission()

    fun buildGrantAllShellScript(packageName: String, includeAccessibility: Boolean = true): String = listOfNotNull(
        "pm grant $packageName android.permission.WRITE_SECURE_SETTINGS",
        "pm grant $packageName android.permission.WRITE_SETTINGS",
        "pm grant $packageName android.permission.POST_NOTIFICATIONS",
        "pm grant $packageName android.permission.CAMERA",
        "pm grant $packageName android.permission.RECORD_AUDIO",
        "appops set $packageName SYSTEM_ALERT_WINDOW allow",
        "appops set $packageName GET_USAGE_STATS allow",
        "appops set $packageName WRITE_SETTINGS allow",
        "appops set $packageName MANAGE_EXTERNAL_STORAGE allow",
        "appops set $packageName SCHEDULE_EXACT_ALARM allow",
        "cmd notification allow_dnd $packageName",
        "dumpsys deviceidle whitelist +$packageName",
        "cmd notification allow_listener $packageName/app.spectra.tweaker.services.SpectraNotificationListenerService",
        "cur=\$(settings get secure enabled_accessibility_services); svc=$packageName/.services.SpectraAccessibilityService; case \"\$cur\" in *\"\$svc\"*) ;; \"\"|null) settings put secure enabled_accessibility_services \"\$svc\" ;; *) settings put secure enabled_accessibility_services \"\$cur:\$svc\" ;; esac".takeIf { includeAccessibility },
        "settings put secure accessibility_enabled 1".takeIf { includeAccessibility },
    ).joinToString("; ")

    fun buildGrantAllAdbCommand(packageName: String): String =
        "adb shell \"${buildGrantAllShellScript(packageName)}\""
}
