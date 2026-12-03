// SPDX-License-Identifier: MIT
// Adapted from BandLock 1.x (c) BandLock contributors, https://github.com/nourddinak/BandLock
package app.spectra.tweaker.features.signallock

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.WifiInfo
import android.net.wifi.WifiManager
import android.os.SystemClock

/** Read-only view of Wi-Fi state. Needs location permission (and location on) to see SSIDs. */
object WifiReader {
    private const val MAX_SCAN_AGE_MS = 120_000L

    fun wifi(ctx: Context) = ctx.applicationContext.getSystemService(WifiManager::class.java)

    @Suppress("DEPRECATION") // ScanResult.SSID is the only API-30 way; still works on 36.
    fun accessPoints(ctx: Context): List<AccessPoint> {
        val now = SystemClock.elapsedRealtime()
        val results = runCatching { wifi(ctx).scanResults }.getOrNull().orEmpty()
        return results
            .filter { !it.SSID.isNullOrEmpty() && now - it.timestamp / 1000 < MAX_SCAN_AGE_MS }
            .map { AccessPoint(it.SSID, it.BSSID.lowercase(), it.frequency, it.level, securityOf(it.capabilities)) }
            .distinctBy { it.bssid }
    }

    /** Asks for a fresh scan. Android throttles apps to about 4 scans per 2 minutes. */
    @Suppress("DEPRECATION")
    fun requestScan(ctx: Context): Boolean = runCatching { wifi(ctx).startScan() }.getOrDefault(false)

    @Suppress("DEPRECATION")
    fun info(ctx: Context): WifiInfo? = runCatching { wifi(ctx).connectionInfo }.getOrNull()
        ?.takeIf { it.networkId != -1 || it.bssid != null && it.bssid != "02:00:00:00:00:00" }

    fun connection(ctx: Context): Connection? {
        val i = info(ctx) ?: return null
        val ssid = i.ssid?.removeSurrounding("\"")?.takeIf { it != WifiManager.UNKNOWN_SSID } ?: return null
        val bssid = i.bssid?.lowercase() ?: return null
        val caps = wifiCaps(ctx)
        return Connection(
            ssid, bssid, i.frequency, i.rssi,
            validated = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true,
            viaBandLock = ephemeral(i),
        )
    }

    // shortcut: no public getter says which app's network the phone joined (the package name is
    // redacted for apps), but WifiInfo.toString() shows "Ephemeral: true" for app-suggested
    // networks and false for the user's own saved ones. Null if the field is missing.
    private val ephemeralRegex = Regex("""Ephemeral: (true|false)""")

    fun ephemeral(i: WifiInfo): Boolean? = ephemeralRegex.find(i.toString())?.groupValues?.get(1)?.toBooleanStrict()

    @Suppress("DEPRECATION") // allNetworks: activeNetwork may be cellular while Wi-Fi has no internet.
    private fun wifiCaps(ctx: Context): NetworkCapabilities? {
        val cm = ctx.getSystemService(ConnectivityManager::class.java)
        return cm.allNetworks.firstNotNullOfOrNull { n ->
            cm.getNetworkCapabilities(n)?.takeIf { it.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) }
        }
    }

    fun supports5GHz(ctx: Context) = wifi(ctx).is5GHzBandSupported
    fun supports6GHz(ctx: Context) = wifi(ctx).is6GHzBandSupported
}
