// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.keepon

import app.spectra.tweaker.i18n.trText
import android.app.AlertDialog
import android.content.Context
import android.graphics.drawable.Icon
import android.os.Build
import android.os.PowerManager
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import androidx.annotation.RequiresApi
import app.spectra.tweaker.R
import app.spectra.tweaker.data.AppPreferences
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first

@RequiresApi(Build.VERSION_CODES.N)
class KeepScreenOnTileService : TileService() {

    companion object {
        private const val MAX_MINUTES = 120
        val TIMEOUT_OPTIONS = listOf(-1, 5, 15, 30, 60, 120)
        val TIMEOUT_LABELS  = listOf("Until I turn it off (max 2 h)", "5 min", "15 min", "30 min", "1 hour", "2 hours")

        private var wakeLock: PowerManager.WakeLock? = null
        private var autoDisableJob: Job? = null
        private val globalScope = CoroutineScope(Dispatchers.Main + SupervisorJob())

        fun acquireWakeLock(context: Context) {
            releaseWakeLock()
            val pm = context.applicationContext.getSystemService(Context.POWER_SERVICE) as PowerManager
            // SCREEN_BRIGHT_WAKE_LOCK is deprecated and battery-draining.
            // Use SCREEN_DIM_WAKE_LOCK with a safe 2-hour max acquisition clamp.
            @Suppress("DEPRECATION")
            wakeLock = pm.newWakeLock(
                PowerManager.SCREEN_DIM_WAKE_LOCK or PowerManager.ACQUIRE_CAUSES_WAKEUP,
                "Spectra:KeepScreenOn"
            ).apply { acquire(2 * 60 * 60 * 1000L) }
        }

        fun releaseWakeLock() {
            autoDisableJob?.cancel()
            autoDisableJob = null
            try { if (wakeLock?.isHeld == true) wakeLock?.release() } catch (e: Exception) { app.spectra.tweaker.utils.SpectraLog.w("KeepScreenOnTileService", "Handled Exception", e) }
            wakeLock = null
        }

        // Persist enabled state without needing a live tile instance
        fun disableGlobally(context: Context) {
            releaseWakeLock()
            globalScope.launch {
                AppPreferences.set(AppPreferences.KEEP_SCREEN_ON_ENABLED, false)
            }
        }
    }

    override fun onStartListening() {
        super.onStartListening()
        globalScope.launch {
            val enabled = AppPreferences.get(AppPreferences.KEEP_SCREEN_ON_ENABLED, false).first()
            val timeout = AppPreferences.get(AppPreferences.KEEP_SCREEN_ON_TIMEOUT, -1).first()
            updateTile(enabled, timeout)
        }
    }

    override fun onClick() {
        super.onClick()
        globalScope.launch {
            val current = AppPreferences.get(AppPreferences.KEEP_SCREEN_ON_ENABLED, false).first()
            if (!current) {
                showTimeoutDialog()
            } else {
                doDisable()
            }
        }
    }

    private fun showTimeoutDialog() {
        val dialog = AlertDialog.Builder(this)
            .setTitle(trText("Keep Screen On — Duration"))
            .setItems(TIMEOUT_LABELS.map { trText(it) }.toTypedArray()) { _, which ->
                val minutes = TIMEOUT_OPTIONS[which]
                globalScope.launch { doEnable(minutes) }
            }
            .create()

        showDialog(dialog)
    }

    private suspend fun doEnable(timeoutMinutes: Int) {
        AppPreferences.set(AppPreferences.KEEP_SCREEN_ON_ENABLED, true)
        AppPreferences.set(AppPreferences.KEEP_SCREEN_ON_TIMEOUT, timeoutMinutes)
        acquireWakeLock(applicationContext)
        updateTile(enabled = true, timeout = timeoutMinutes)

        // Schedule auto-disable
        autoDisableJob?.cancel()
        run {
            val minutes = if (timeoutMinutes > 0) minOf(timeoutMinutes, MAX_MINUTES) else MAX_MINUTES
            autoDisableJob = globalScope.launch {
                delay(minutes * 60 * 1000L)
                doDisable()
            }
        }
    }

    private suspend fun doDisable() {
        AppPreferences.set(AppPreferences.KEEP_SCREEN_ON_ENABLED, false)
        releaseWakeLock()
        updateTile(enabled = false, timeout = -1)
    }

    private fun updateTile(enabled: Boolean, timeout: Int) {
        qsTile?.apply {
            state = if (enabled) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
            label = trText("Keep Screen On")
            subtitle = trText(when {
                !enabled     -> "Tap to enable"
                timeout <= 0 -> "Active — up to 2h"
                timeout < 60 -> "Active — ${timeout}m"
                else         -> "Active — ${timeout / 60}h"
            })
            icon = Icon.createWithResource(this@KeepScreenOnTileService, R.drawable.ic_tile_bulb)
            updateTile()
        }
    }

    override fun onStopListening() {
        super.onStopListening()
        // Do NOT cancel globalScope here — it's shared and needed for auto-disable timer
    }
}
