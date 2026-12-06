// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.sos

import android.content.Context
import android.location.Location

/**
 * Manages a local safe-zone geofence for exit detection.
 */
object GeofenceManager {

    private const val PREFS = "spectra_geofence"
    private const val KEY_ENABLED = "enabled"
    private const val KEY_LAT = "lat"
    private const val KEY_LON = "lon"
    private const val KEY_RADIUS_M = "radius_m"

    fun isEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_ENABLED, false)

    fun setSafeZone(context: Context, lat: Double, lon: Double, radiusMeters: Float = 200f) {
        prefs(context).edit()
            .putBoolean(KEY_ENABLED, true)
            .putString(KEY_LAT, lat.toString())
            .putString(KEY_LON, lon.toString())
            .putFloat(KEY_RADIUS_M, radiusMeters)
            .apply()
    }

    fun clearSafeZone(context: Context) {
        prefs(context).edit().putBoolean(KEY_ENABLED, false).apply()
    }

    fun isOutsideSafeZone(context: Context, currentLat: Double, currentLon: Double): Boolean {
        if (!isEnabled(context)) return false
        val safeLat = prefs(context).getString(KEY_LAT, null)?.toDoubleOrNull() ?: return false
        val safeLon = prefs(context).getString(KEY_LON, null)?.toDoubleOrNull() ?: return false
        val radius = prefs(context).getFloat(KEY_RADIUS_M, 200f)

        val results = FloatArray(1)
        Location.distanceBetween(safeLat, safeLon, currentLat, currentLon, results)
        return results[0] > radius
    }

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
