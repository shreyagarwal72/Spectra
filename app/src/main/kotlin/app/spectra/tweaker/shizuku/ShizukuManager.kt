// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.shizuku

import android.content.pm.PackageManager
import android.util.Log
import app.spectra.tweaker.adb.SpectraAdb
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import rikka.shizuku.Shizuku

// Manages Shizuku binder lifecycle and permission state for the whole app.
// Call initialize() in Application.onCreate() before anything else touches Shizuku.
object ShizukuManager {

    private const val TAG = "ShizukuManager"

    const val PERMISSION_REQUEST_CODE = 9_999

    private val _readyFlow = MutableStateFlow(false)
    val readyFlow: StateFlow<Boolean> = _readyFlow.asStateFlow()

    fun refreshState() {
        _readyFlow.value = isReady()
    }

    private val binderReceivedListener = Shizuku.OnBinderReceivedListener {
        Log.i(TAG, "shizuku up")
        refreshState()
    }

    private val binderDeadListener = Shizuku.OnBinderDeadListener {
        Log.w(TAG, "shizuku down")
        refreshState()
    }

    private val requestPermissionResultListener =
        Shizuku.OnRequestPermissionResultListener { requestCode, grantResult ->
            val granted = grantResult == PackageManager.PERMISSION_GRANTED
            Log.i(TAG, "shizuku perm [code=$requestCode] granted=$granted")
            refreshState()
        }

    fun initialize() {
        Shizuku.addBinderReceivedListenerSticky(binderReceivedListener)
        Shizuku.addBinderDeadListener(binderDeadListener)
        Shizuku.addRequestPermissionResultListener(requestPermissionResultListener)
        refreshState()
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

    // true only when the Shizuku server is running AND Spectra is granted
    fun isShizukuReady(): Boolean = isRunning() && hasPermission()

    // true when shell access is available from either backend: Shizuku, or Spectra's own ADB connection
    fun isReady(): Boolean = isShizukuReady() || SpectraAdb.isConnected()

    fun backendName(): String = when {
        isShizukuReady() -> "Shizuku"
        SpectraAdb.isConnected() -> "ADB"
        else -> "None"
    }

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
