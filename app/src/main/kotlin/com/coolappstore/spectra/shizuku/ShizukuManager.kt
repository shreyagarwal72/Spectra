// SPDX-License-Identifier: GPL-3.0-or-later
package com.coolappstore.spectra.shizuku

import android.content.pm.PackageManager
import android.util.Log
import rikka.shizuku.Shizuku

// Manages Shizuku binder lifecycle and permission state for the whole app.
// Call initialize() in Application.onCreate() before anything else touches Shizuku.
object ShizukuManager {

    private const val TAG = "ShizukuManager"

    const val PERMISSION_REQUEST_CODE = 9_999

    private val binderReceivedListener = Shizuku.OnBinderReceivedListener {
        Log.i(TAG, "shizuku up")
    }

    private val binderDeadListener = Shizuku.OnBinderDeadListener {
        Log.w(TAG, "shizuku down")
    }

    private val requestPermissionResultListener =
        Shizuku.OnRequestPermissionResultListener { requestCode, grantResult ->
            val granted = grantResult == PackageManager.PERMISSION_GRANTED
            Log.i(TAG, "shizuku perm [code=$requestCode] granted=$granted")
        }

    fun initialize() {
        Shizuku.addBinderReceivedListenerSticky(binderReceivedListener)
        Shizuku.addBinderDeadListener(binderDeadListener)
        Shizuku.addRequestPermissionResultListener(requestPermissionResultListener)
    }

    fun destroy() {
        Shizuku.removeBinderReceivedListener(binderReceivedListener)
        Shizuku.removeBinderDeadListener(binderDeadListener)
        Shizuku.removeRequestPermissionResultListener(requestPermissionResultListener)
    }

    fun isRunning(): Boolean = try {
        Shizuku.pingBinder()
    } catch (_: Exception) { false }

    fun hasPermission(): Boolean = try {
        Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
    } catch (_: Exception) { false }

    // true only when both running AND granted
    fun isReady(): Boolean = isRunning() && hasPermission()

    fun requestPermission() {
        try {
            if (!isRunning()) return
            if (hasPermission()) return
            Shizuku.requestPermission(PERMISSION_REQUEST_CODE)
        } catch (e: Exception) {
            Log.e(TAG, "requestPermission: ${e.message}")
        }
    }
}
