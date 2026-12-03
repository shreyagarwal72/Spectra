// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.widgets

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import app.spectra.tweaker.data.AppPreferences
import app.spectra.tweaker.features.privatedns.PrivateDnsHelper
import app.spectra.tweaker.features.privatedns.PrivateDnsMode
import app.spectra.tweaker.features.soundscapes.SoundscapeMode
import app.spectra.tweaker.features.soundscapes.SoundscapesManager
import app.spectra.tweaker.shizuku.ShizukuManager
import kotlinx.coroutines.flow.first

data class WidgetState(
    val torch: Boolean,
    val dnd: Boolean,
    val playing: Boolean,
    val mode: SoundscapeMode,
    val dnsOn: Boolean,
    val dnsText: String,
    val battery: Int,
    val charging: Boolean,
    val temperature: Float,
    val chargeLimit: Int,
    val shizuku: Boolean,
)

suspend fun readWidgetState(context: Context): WidgetState {
    val battery = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
    val level = battery?.getIntExtra(BatteryManager.EXTRA_LEVEL, 0) ?: 0
    val scale = battery?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
    val status = battery?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
    val dns = runCatching { PrivateDnsHelper.readState(context) }.getOrNull()
    return WidgetState(
        torch = AppPreferences.get(AppPreferences.SHAKE_TORCH_ENABLED, false).first(),
        dnd = AppPreferences.get(AppPreferences.FLIP_DND_ENABLED, false).first(),
        playing = SoundscapesManager.isPlaying.value,
        mode = SoundscapesManager.currentMode.value,
        dnsOn = dns?.mode == PrivateDnsMode.HOSTNAME,
        dnsText = when {
            dns == null -> "Unavailable"
            dns.mode == PrivateDnsMode.HOSTNAME -> dns.hostname
            else -> dns.mode.label
        },
        battery = if (scale > 0) level * 100 / scale else 0,
        charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL,
        temperature = (battery?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0) / 10f,
        chargeLimit = AppPreferences.get(AppPreferences.CHARGE_LIMIT_PERCENT, 80).first(),
        shizuku = ShizukuManager.isReady(),
    )
}
