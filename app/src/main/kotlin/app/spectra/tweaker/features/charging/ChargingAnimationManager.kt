// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.charging

import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.PowerManager
import android.os.SystemClock
import android.provider.Settings
import androidx.core.content.ContextCompat
import app.spectra.tweaker.data.AppPreferences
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
import kotlinx.coroutines.withContext

/**
 * ChargingAnimationManager
 *
 * Listens for the charger being plugged in or removed and shows the charging overlay.
 * Rendering lives in [ChargingOverlayContent] and window handling in [ChargingOverlayHost],
 * so this class only decides *when* to show.
 *
 * Behaviour:
 *  - Plug in with the screen on: show right away.
 *  - Plug in with the screen off (and "only when screen is on" enabled): wait up to 15 s for the screen to turn on.
 *  - Phone locked (and "show on lock screen" enabled): open [ChargingLockScreenActivity], since overlays cannot draw above the keyguard.
 *  - Charger removed or screen turned off: hide immediately (nothing keeps animating in the dark).
 *
 * Everything defaults to off so no battery is used until the user turns it on.
 */
class ChargingAnimationManager(private val context: Context) {

    private var scope: CoroutineScope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private var registered = false
    private var host: ChargingOverlayHost? = null
    private var pendingScreenOnUntil = 0L

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context, intent: Intent) {
            when (intent.action) {
                Intent.ACTION_POWER_CONNECTED -> scope.launch { onConnected() }
                Intent.ACTION_POWER_DISCONNECTED -> {
                    pendingScreenOnUntil = 0L
                    host?.dismiss()
                }
                Intent.ACTION_SCREEN_ON -> {
                    if (SystemClock.elapsedRealtime() < pendingScreenOnUntil) {
                        pendingScreenOnUntil = 0L
                        scope.launch { showNow() }
                    }
                }
                Intent.ACTION_SCREEN_OFF -> host?.dismiss(animated = false)
            }
        }
    }

    fun start() {
        if (registered) return
        scope = CoroutineScope(Dispatchers.Main + SupervisorJob())
        host = ChargingOverlayHost(context)
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_POWER_CONNECTED)
            addAction(Intent.ACTION_POWER_DISCONNECTED)
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_SCREEN_OFF)
        }
        ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        registered = true
    }

    fun stop() {
        if (!registered) return
        try {
            context.unregisterReceiver(receiver)
        } catch (e: Exception) {
            SpectraLog.w("ChargingAnimationManager", "Handled Exception", e)
        }
        registered = false
        pendingScreenOnUntil = 0L
        host?.release()
        host = null
        scope.cancel()
    }

    private suspend fun onConnected() {
        if (!AppPreferences.get(AppPreferences.CHARGING_ANIMATION_ENABLED, false).first()) return
        if (!Settings.canDrawOverlays(context)) return

        val onlyScreenOn = AppPreferences.get(AppPreferences.CHARGING_ANIMATION_ONLY_SCREEN_ON, true).first()
        val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        if (onlyScreenOn && !pm.isInteractive) {
            pendingScreenOnUntil = SystemClock.elapsedRealtime() + PENDING_WINDOW_MS
            return
        }
        showNow()
    }

    private suspend fun showNow() {
        val h = host ?: return
        val config = loadChargingOverlayConfig()
        val km = context.getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
        if (km.isKeyguardLocked && config.overLockscreen) {
            launchLockScreen()
        } else {
            h.show(config)
        }
    }

    /**
     * An overlay window cannot sit above the keyguard, so the locked case opens an activity instead.
     * Starting an activity from the background can be blocked; if it did not appear, try once more
     * through Shizuku / ADB, whose shell is allowed to.
     */
    private suspend fun launchLockScreen() {
        try {
            context.startActivity(ChargingLockScreenActivity.intent(context))
        } catch (e: Exception) {
            SpectraLog.w("ChargingAnimationManager", "Lock screen launch failed", e)
        }
        delay(1500L)
        if (ChargingLockScreenActivity.isShowing || !ShizukuManager.isReady()) return
        val component = "${context.packageName}/${ChargingLockScreenActivity::class.java.name}"
        withContext(Dispatchers.IO) {
            ShizukuProcessHelper.runCommand("am start --activity-no-animation -n $component")
        }
    }

    companion object {
        private const val PENDING_WINDOW_MS = 15_000L
        private var testHost: ChargingOverlayHost? = null

        /** Shows the overlay with the current settings, for the Test button. Main thread only. */
        suspend fun showTest(context: Context): Boolean {
            val app = context.applicationContext
            if (!Settings.canDrawOverlays(app)) return false
            val config = loadChargingOverlayConfig()
            val h = testHost ?: ChargingOverlayHost(app).also { testHost = it }
            return h.show(config.copy(durationSec = if (config.durationSec > 0) config.durationSec else 5))
        }
    }
}
