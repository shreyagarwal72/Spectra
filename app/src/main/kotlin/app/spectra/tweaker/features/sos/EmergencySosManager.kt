// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.sos

import android.Manifest
import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.net.Uri
import android.widget.Toast
import androidx.core.content.ContextCompat

/**
 * Manages Emergency SOS contact configuration and panic-alert dispatch.
 */
object EmergencySosManager {

    private const val PREFS_NAME = "spectra_sos"
    private const val KEY_CONTACT = "emergency_contact"

    fun getContact(context: Context): String =
        prefs(context).getString(KEY_CONTACT, "").orEmpty()

    fun setContact(context: Context, phone: String) {
        prefs(context).edit().putString(KEY_CONTACT, phone.trim()).apply()
    }

    fun triggerSos(context: Context) {
        val locationText = resolveLastLocation(context)?.let { loc ->
            "Location: https://maps.google.com/?q=${loc.latitude},${loc.longitude}"
        } ?: "Location: unavailable"

        val message = "EMERGENCY SOS from Spectra.\n$locationText"
        val contact = getContact(context)

        if (contact.isNotBlank()) {
            val smsIntent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:$contact")).apply {
                putExtra("sms_body", message)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching { context.startActivity(smsIntent) }
                .onFailure { copyFallback(context, message) }
        } else {
            copyFallback(context, message)
        }
    }

    private fun copyFallback(context: Context, message: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("Spectra SOS", message))
        Toast.makeText(context, "SOS alert copied to clipboard", Toast.LENGTH_SHORT).show()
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
    }

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
}
