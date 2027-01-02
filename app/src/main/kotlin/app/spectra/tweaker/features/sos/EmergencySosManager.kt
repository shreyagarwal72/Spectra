// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.sos

import app.spectra.tweaker.i18n.trText
import android.Manifest
import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.telephony.SmsManager
import android.widget.Toast
import androidx.core.content.ContextCompat

/**
 * Manages Emergency SOS contact configuration and panic-alert dispatch.
 *
 * Delivery order:
 *  1. Real SMS to every contact, when SEND_SMS is granted (GitHub build only; Play policy forbids it).
 *  2. Otherwise a high-priority notification whose tap opens the SMS app pre-filled. A plain
 *     startActivity() from a receiver/service is silently blocked on Android 10+, so automatic
 *     triggers (SIM removed, failed unlocks, low battery) can never rely on it.
 *  3. With no contact saved, the message is copied to the clipboard.
 */
object EmergencySosManager {

    private const val PREFS_NAME = "spectra_sos"
    private const val KEY_CONTACT = "emergency_contact"
    private const val KEY_CONTACTS = "emergency_contacts"
    private const val KEY_LOW_BATTERY_PING = "low_battery_ping"
    private const val KEY_LOW_BATTERY_SENT = "low_battery_sent"
    private const val KEY_LAST_LAT = "last_lat"
    private const val KEY_LAST_LON = "last_lon"
    private const val KEY_LAST_SOS = "last_sos_ms"

    /** Automatic triggers are rate limited so a flapping SIM or repeated failures cannot spam SMS. */
    private const val AUTO_COOLDOWN_MS = 60_000L
    private const val NOTIF_SOS = 7101

    // ---- contacts -----------------------------------------------------------------------------

    fun getContact(context: Context): String =
        prefs(context).getString(KEY_CONTACT, "").orEmpty()

    fun setContact(context: Context, phone: String) {
        prefs(context).edit().putString(KEY_CONTACT, phone.trim()).apply()
    }

    fun getContacts(context: Context): Set<String> =
        prefs(context).getStringSet(KEY_CONTACTS, emptySet())?.toSet() ?: emptySet()

    /** Every configured number (new multi-contact list plus the legacy single contact), de-duplicated. */
    fun allContacts(context: Context): List<String> =
        (getContacts(context) + getContact(context)).map { it.trim() }.filter { it.isNotEmpty() }.distinct()

    fun addContact(context: Context, phone: String) {
        val clean = phone.trim()
        if (clean.isEmpty()) return
        val updated = getContacts(context).toMutableSet().apply { add(clean) }
        prefs(context).edit().putStringSet(KEY_CONTACTS, updated).apply()
    }

    fun removeContact(context: Context, phone: String) {
        val clean = phone.trim()
        val updated = getContacts(context).toMutableSet().apply { remove(clean) }
        val edit = prefs(context).edit().putStringSet(KEY_CONTACTS, updated)
        // The legacy single contact is part of allContacts(); removing it must really remove it.
        if (getContact(context) == clean) edit.putString(KEY_CONTACT, "")
        edit.apply()
    }

    // ---- low battery --------------------------------------------------------------------------

    fun isLowBatteryPingEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_LOW_BATTERY_PING, false)

    fun setLowBatteryPingEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_LOW_BATTERY_PING, enabled).apply()
    }

    /** Called on BATTERY_LOW: remember the location and tell the contacts once per low-battery episode. */
    fun onBatteryLow(context: Context) {
        val app = context.applicationContext
        if (!isLowBatteryPingEnabled(app)) return
        val loc = resolveLastLocation(app)
        if (loc != null) saveLastKnownLocation(app, loc.latitude, loc.longitude)
        if (prefs(app).getBoolean(KEY_LOW_BATTERY_SENT, false)) return
        prefs(app).edit().putBoolean(KEY_LOW_BATTERY_SENT, true).apply()
        val pct = batteryPercent(app)?.let { " ($it%)" }.orEmpty()
        dispatch(app, buildMessage(app, "Battery is critically low$pct."), manual = false)
    }

    /** Called on BATTERY_OKAY: arm the next low-battery ping. */
    fun onBatteryOkay(context: Context) {
        prefs(context).edit().putBoolean(KEY_LOW_BATTERY_SENT, false).apply()
    }

    fun saveLastKnownLocation(context: Context, lat: Double, lon: Double) {
        prefs(context).edit()
            .putString(KEY_LAST_LAT, lat.toString())
            .putString(KEY_LAST_LON, lon.toString())
            .apply()
    }

    // ---- SOS ----------------------------------------------------------------------------------

    /**
     * @param auto true for triggers nobody tapped (SIM removed, failed unlocks); these are rate limited.
     * @return false when an automatic trigger was skipped by the cooldown.
     */
    fun triggerSos(context: Context, auto: Boolean = false, reason: String? = null): Boolean {
        val app = context.applicationContext
        if (auto) {
            val now = System.currentTimeMillis()
            val last = prefs(app).getLong(KEY_LAST_SOS, 0L)
            if (now - last < AUTO_COOLDOWN_MS) return false
            prefs(app).edit().putLong(KEY_LAST_SOS, now).apply()
        }
        dispatch(app, buildMessage(app, reason), manual = !auto)
        return true
    }

    fun canSendSms(context: Context): Boolean =
        context.packageManager.hasSystemFeature(PackageManager.FEATURE_TELEPHONY) &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.SEND_SMS) == PackageManager.PERMISSION_GRANTED

    private fun buildMessage(context: Context, reason: String?): String {
        val loc = resolveLastLocation(context)
        val locationText = when {
            loc != null -> "Location: https://maps.google.com/?q=${loc.latitude},${loc.longitude}"
            else -> savedLocation(context)?.let { (lat, lon) ->
                "Last known location: https://maps.google.com/?q=$lat,$lon"
            } ?: "Location: unavailable"
        }
        val head = if (reason.isNullOrBlank()) "EMERGENCY SOS from Spectra." else "EMERGENCY SOS from Spectra: $reason"
        return "${trText(head)}\n${trText(locationText)}"
    }

    private fun dispatch(context: Context, message: String, manual: Boolean) {
        val contacts = allContacts(context)
        if (contacts.isEmpty()) {
            copyFallback(context, message)
            SecurityAlerts.post(context, NOTIF_SOS, "SOS not sent", "Add an SOS contact in Privacy & Standby Guard.")
            return
        }

        if (canSendSms(context)) {
            val sent = contacts.count { sendSms(context, it, message) }
            if (sent > 0) {
                toast(context, "SOS sent to $sent contact(s)")
                return
            }
        }

        // Manual taps happen in the foreground, where opening the SMS app directly is allowed.
        if (manual && openSmsApp(context, contacts.first(), message)) return

        // Background triggers: only a notification tap is allowed to start the SMS app.
        val tap = PendingIntent.getActivity(
            context,
            NOTIF_SOS,
            smsIntent(contacts.first(), message),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        SecurityAlerts.post(context, NOTIF_SOS, "Send SOS now", "Tap to send your emergency message.", tap)
    }

    private fun smsIntent(phone: String, message: String) =
        Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:$phone")).apply {
            putExtra("sms_body", message)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

    private fun openSmsApp(context: Context, phone: String, message: String): Boolean =
        runCatching { context.startActivity(smsIntent(phone, message)) }.isSuccess

    @Suppress("DEPRECATION")
    private fun smsManager(context: Context): SmsManager? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            context.getSystemService(SmsManager::class.java)
        } else {
            SmsManager.getDefault()
        }

    private fun sendSms(context: Context, phone: String, message: String): Boolean = runCatching {
        val sm = smsManager(context) ?: return false
        val parts = sm.divideMessage(message)
        if (parts.size > 1) {
            sm.sendMultipartTextMessage(phone, null, parts, null, null)
        } else {
            sm.sendTextMessage(phone, null, message, null, null)
        }
        true
    }.getOrDefault(false)

    private fun copyFallback(context: Context, message: String) {
        runCatching {
            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cm.setPrimaryClip(ClipData.newPlainText("Spectra SOS", message))
        }
        toast(context, "SOS alert copied to clipboard")
    }

    private fun toast(context: Context, text: String) {
        Handler(Looper.getMainLooper()).post { Toast.makeText(context, trText(text), Toast.LENGTH_SHORT).show() }
    }

    private fun batteryPercent(context: Context): Int? {
        val i = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED)) ?: return null
        val level = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = i.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
        return if (level >= 0 && scale > 0) level * 100 / scale else null
    }

    private fun savedLocation(context: Context): Pair<String, String>? {
        val lat = prefs(context).getString(KEY_LAST_LAT, null) ?: return null
        val lon = prefs(context).getString(KEY_LAST_LON, null) ?: return null
        return lat to lon
    }

    @SuppressLint("MissingPermission")
    private fun resolveLastLocation(context: Context): Location? {
        val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION)
        val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION)
        if (fine != PackageManager.PERMISSION_GRANTED && coarse != PackageManager.PERMISSION_GRANTED) {
            return null
        }
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
        return lm.getProviders(true)
            .mapNotNull { provider -> runCatching { lm.getLastKnownLocation(provider) }.getOrNull() }
            .maxByOrNull { it.time }
            ?.also { saveLastKnownLocation(context, it.latitude, it.longitude) }
    }

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
}
