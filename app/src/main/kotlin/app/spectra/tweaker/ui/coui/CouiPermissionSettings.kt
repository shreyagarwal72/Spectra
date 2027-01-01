// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.coui

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import app.spectra.tweaker.ui.shared.rememberPermissionStatus
import app.spectra.tweaker.utils.PermissionManager

@Composable
fun CouiPermissionSettings() {
    val context = LocalContext.current
    val status = rememberPermissionStatus()
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        status.refresh()
    }

    @Composable
    fun row(title: String, granted: Boolean, request: () -> Unit) {
        CouiNavRow(title, CouiIcons.Lock, if (granted) "Granted" else "Not granted. Tap to set up", request)
    }

    CouiSection("Permissions") {
        row("Post notifications", status.postNotifications) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !status.postNotifications) {
                launcher.launch(arrayOf(Manifest.permission.POST_NOTIFICATIONS))
            } else {
                context.startActivity(
                    Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                        .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            }
        }
        row("Camera", status.camera) { launcher.launch(arrayOf(Manifest.permission.CAMERA)) }
        row("Microphone", status.recordAudio) { launcher.launch(arrayOf(Manifest.permission.RECORD_AUDIO)) }
        row("Accessibility service", status.a11y) { PermissionManager.openAccessibilitySettings(context) }
        row("Display over other apps", status.overlay) { PermissionManager.openOverlaySettings(context) }
        row("Notification listener", status.notificationListener) {
            PermissionManager.openNotificationListenerSettings(context)
        }
        row("Usage access", status.usage) { PermissionManager.openUsageAccessSettings(context) }
        row("Exact alarms", status.exactAlarm) { PermissionManager.openExactAlarmSettings(context) }
        row("Shizuku", status.shizuku) { PermissionManager.requestShizukuPermission(context) }
    }
}
