// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.charging

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import androidx.core.content.ContextCompat
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlin.math.abs

enum class PlugType { AC, USB, WIRELESS, UNKNOWN }

/** What the overlay draws. Built from the sticky battery broadcast, so it updates live. */
data class ChargingUiState(
    val level: Int = 0,
    val charging: Boolean = true,
    val plug: PlugType = PlugType.UNKNOWN,
    /** Estimated input power in watts, 0 when the device does not report it. */
    val watts: Float = 0f,
    /** Minutes until full, -1 when unknown. */
    val minutesToFull: Int = -1,
    val temperatureC: Float = Float.NaN,
) {
    /** 0..1, drives wave speed and glow. Falls back to a calm medium value when watts are unknown. */
    val speed: Float
        get() = if (watts > 0f) (watts / 30f).coerceIn(0.2f, 1f) else 0.45f

    val speedLabel: String
        get() = when {
            plug == PlugType.WIRELESS -> "Wireless"
            watts >= 18f -> "Fast charging"
            watts > 0f -> "Charging"
            else -> "Charging"
        }

    val timeLabel: String?
        get() = if (minutesToFull > 0) {
            val h = minutesToFull / 60
            val m = minutesToFull % 60
            if (h > 0) "${h}h ${m}m to full" else "${m}m to full"
        } else null

    val timeShort: String?
        get() = if (minutesToFull > 0) {
            val h = minutesToFull / 60
            val m = minutesToFull % 60
            if (h > 0) "${h}h ${m}m" else "${m} min"
        } else null

    val wattsLabel: String?
        get() = if (watts >= 1f) "%.1f W".format(watts) else null

    val tempLabel: String?
        get() = if (!temperatureC.isNaN()) "%.1f°C".format(temperatureC) else null

    companion object {
        /** Used by the in-app preview so every info chip is visible. */
        fun demo(level: Int) = ChargingUiState(
            level = level.coerceIn(1, 100),
            charging = true,
            plug = PlugType.AC,
            watts = 18f,
            minutesToFull = 42,
            temperatureC = 31.5f,
        )
    }
}

object ChargingBatteryReader {

    private val filter get() = IntentFilter(Intent.ACTION_BATTERY_CHANGED)

    /** Reads the sticky broadcast once. */
    fun snapshot(context: Context): ChargingUiState {
        val intent = context.registerReceiver(null, filter)
        return fromIntent(context, intent)
    }

    /** Emits the current state immediately, then on every battery change. */
    fun flow(context: Context): Flow<ChargingUiState> = callbackFlow {
        val app = context.applicationContext
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context, intent: Intent) {
                trySend(fromIntent(app, intent))
            }
        }
        // Sticky broadcast: registerReceiver returns the last intent and also delivers it to the receiver.
        ContextCompat.registerReceiver(app, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        trySend(snapshot(app))
        awaitClose { try { app.unregisterReceiver(receiver) } catch (_: Exception) {} }
    }.conflate()

    private fun fromIntent(context: Context, intent: Intent?): ChargingUiState {
        if (intent == null) return ChargingUiState()
        val rawLevel = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
        val level = if (rawLevel >= 0) (rawLevel * 100 / scale).coerceIn(0, 100) else 0

        val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        val plugged = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0)
        val charging = plugged != 0 ||
            status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL
        val plug = when {
            plugged and BatteryManager.BATTERY_PLUGGED_WIRELESS != 0 -> PlugType.WIRELESS
            plugged and BatteryManager.BATTERY_PLUGGED_AC != 0 -> PlugType.AC
            plugged and BatteryManager.BATTERY_PLUGGED_USB != 0 -> PlugType.USB
            else -> PlugType.UNKNOWN
        }

        val tempTenths = intent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE)
        val temp = if (tempTenths == Int.MIN_VALUE) Float.NaN else tempTenths / 10f

        val voltageMv = intent.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0)
        val bm = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
        // CURRENT_NOW is in microamps; its sign differs between OEMs, so only the magnitude is used.
        val currentUa = try {
            bm?.getLongProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW) ?: 0L
        } catch (_: Exception) { 0L }
        val watts = if (charging && voltageMv > 0 && currentUa != 0L && currentUa != Long.MIN_VALUE) {
            (abs(currentUa) / 1_000_000f) * (voltageMv / 1000f)
        } else 0f

        val remainingMs = try { bm?.computeChargeTimeRemaining() ?: -1L } catch (_: Exception) { -1L }
        val minutes = if (remainingMs > 0) (remainingMs / 60_000L).toInt() else -1

        return ChargingUiState(
            level = level,
            charging = charging,
            plug = plug,
            watts = if (watts in 0.5f..250f) watts else 0f,
            minutesToFull = minutes,
            temperatureC = temp,
        )
    }
}
