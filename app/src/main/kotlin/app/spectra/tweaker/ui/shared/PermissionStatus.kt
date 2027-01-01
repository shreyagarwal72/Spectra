// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.shared

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import app.spectra.tweaker.utils.PermissionManager
import kotlinx.coroutines.delay

/** Permission state shared by the M3E and COUI Settings screens. No UI here. */
class PermissionStatus(private val context: Context) {
    var a11y by mutableStateOf(false)
        private set
    var overlay by mutableStateOf(false)
        private set
    var notificationListener by mutableStateOf(false)
        private set
    var usage by mutableStateOf(false)
        private set
    var exactAlarm by mutableStateOf(false)
        private set
    var shizuku by mutableStateOf(false)
        private set
    var postNotifications by mutableStateOf(false)
        private set
    var camera by mutableStateOf(false)
        private set
    var recordAudio by mutableStateOf(false)
        private set

    init {
        refresh()
    }

    fun refresh() {
        a11y = PermissionManager.isAccessibilityEnabled(context)
        overlay = PermissionManager.hasOverlayPermission(context)
        notificationListener = PermissionManager.isNotificationListenerEnabled(context)
        usage = PermissionManager.hasUsageStatsPermission(context)
        exactAlarm = PermissionManager.hasExactAlarmPermission(context)
        shizuku = PermissionManager.isShizukuGranted()
        postNotifications = PermissionManager.hasPostNotifications(context)
        camera = PermissionManager.hasCamera(context)
        recordAudio = PermissionManager.hasRecordAudio(context)
    }
}

@Composable
fun rememberPermissionStatus(): PermissionStatus {
    val context = LocalContext.current
    val status = remember(context) { PermissionStatus(context) }
    LaunchedEffect(status) {
        while (true) {
            delay(2000L)
            status.refresh()
        }
    }
    return status
}
