// SPDX-License-Identifier: MIT
// Adapted from BandLock 1.x (c) BandLock contributors, https://github.com/nourddinak/BandLock
package app.spectra.tweaker.features.signallock

import android.content.Context
import android.net.MacAddress
import android.net.wifi.WifiManager
import android.net.wifi.WifiNetworkSuggestion
import android.os.Build

/**
 * Pins via WifiNetworkSuggestion.setBssid (approach A). Each locked SSID has exactly one
 * suggestion: pinned to a 5/6 GHz BSSID while locked, or unpinned in fallback so Android can use
 * any access point (including 2.4 GHz) and the user is never left without Wi-Fi.
 */
class SuggestionPinner(context: Context) {
    private val ctx = context.applicationContext
    private val wm get() = WifiReader.wifi(ctx)

    fun build(ssid: String, security: Security, password: String?, bssid: String?): WifiNetworkSuggestion =
        WifiNetworkSuggestion.Builder().setSsid(ssid).apply {
            when (security) {
                Security.WPA2, Security.WPA2_WPA3 -> setWpa2Passphrase(password!!)
                Security.WPA3 -> setWpa3Passphrase(password!!)
                Security.OWE -> setIsEnhancedOpen(true)
                Security.OPEN -> Unit
                Security.UNSUPPORTED -> error("unsupported security")
            }
            if (bssid != null) setBssid(MacAddress.fromString(bssid))
        }.build()

    /** Replaces this SSID's suggestion. Returns a WifiManager.STATUS_NETWORK_SUGGESTIONS_* code. */
    fun set(ssid: String, security: Security, password: String?, bssid: String?): Int {
        val new = build(ssid, security, password, bssid)
        val old = ours(ssid).filter { it != new }
        val status = wm.addNetworkSuggestions(listOf(new))
        if (old.isNotEmpty()) wm.removeNetworkSuggestions(old)
        return if (status == WifiManager.STATUS_NETWORK_SUGGESTIONS_ERROR_ADD_DUPLICATE)
            WifiManager.STATUS_NETWORK_SUGGESTIONS_SUCCESS else status
    }

    fun has(ssid: String) = ours(ssid).isNotEmpty()

    fun remove(ssid: String) {
        ours(ssid).takeIf { it.isNotEmpty() }?.let { wm.removeNetworkSuggestions(it) }
    }

    fun removeAll() {
        wm.removeNetworkSuggestions(emptyList()) // empty list = remove all of this app's suggestions
    }

    private fun ours(ssid: String) = wm.networkSuggestions.filter { it.ssid?.removeSurrounding("\"") == ssid }

    /** null when the platform can't tell (Android 11). Updated by a system listener. */
    fun approval(): Approval? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return null
        if (!listening) synchronized(Companion) {
            if (!listening) {
                wm.addSuggestionUserApprovalStatusListener(ctx.mainExecutor) { approval = map(it) }
                listening = true
            }
        }
        return approval
    }

    private fun map(status: Int) = when (status) {
        WifiManager.STATUS_SUGGESTION_APPROVAL_PENDING -> Approval.PENDING
        WifiManager.STATUS_SUGGESTION_APPROVAL_REJECTED_BY_USER -> Approval.REJECTED
        WifiManager.STATUS_SUGGESTION_APPROVAL_APPROVED_BY_USER,
        WifiManager.STATUS_SUGGESTION_APPROVAL_APPROVED_BY_CARRIER_PRIVILEGE -> Approval.APPROVED
        else -> Approval.UNKNOWN
    }

    companion object {
        @Volatile private var listening = false
        @Volatile private var approval: Approval = Approval.UNKNOWN
    }

    enum class Approval { UNKNOWN, PENDING, APPROVED, REJECTED }
}
