// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.privatedns

import android.content.Context
import android.net.wifi.WifiManager
import android.provider.Settings
import app.spectra.tweaker.features.systemsettings.SettingsNamespace
import app.spectra.tweaker.features.systemsettings.SettingsPersistence
import app.spectra.tweaker.features.systemsettings.SystemSettingsRepository
import app.spectra.tweaker.shizuku.ShellInputValidator
import com.google.gson.Gson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import com.google.gson.reflect.TypeToken

data class WifiDnsRule(
    val ssid: String,
    val mode: String, // "off" | "opportunistic" | "hostname"
    val hostname: String = "",
)

data class DnsProviderPreset(
    val id: String,
    val name: String,
    val hostname: String,
    val description: String,
)

enum class PrivateDnsMode(val raw: String, val label: String) {
    OFF("off", "Off"),
    AUTOMATIC("opportunistic", "Automatic"),
    HOSTNAME("hostname", "Custom"),
    ;

    companion object {
        fun fromRaw(raw: String?): PrivateDnsMode = when (raw) {
            "off" -> OFF
            "hostname" -> HOSTNAME
            else -> AUTOMATIC
        }
    }
}

data class PrivateDnsState(
    val mode: PrivateDnsMode,
    val hostname: String,
)

object PrivateDnsHelper {
    private const val MODE_KEY = "private_dns_mode"
    private const val SPECIFIER_KEY = "private_dns_specifier"

    val presets = listOf(
        DnsProviderPreset("adguard", "AdGuard DNS", "dns.adguard-dns.com", "Blocks ads, trackers & malware"),
        DnsProviderPreset("adguard_family", "AdGuard Family", "family.adguard-dns.com", "Blocks ads, trackers & adult content"),
        DnsProviderPreset("cloudflare", "Cloudflare 1.1.1.1", "1dot1dot1dot1.cloudflare-dns.com", "Fast privacy-first DNS"),
        DnsProviderPreset("cloudflare_sec", "Cloudflare Security", "security.cloudflare-dns.com", "Blocks malware & phishing"),
        DnsProviderPreset("quad9", "Quad9", "dns.quad9.net", "Threat-blocking DNS-over-TLS"),
        DnsProviderPreset("google", "Google Public DNS", "dns.google", "Standard DNS-over-TLS"),
        DnsProviderPreset("opendns", "OpenDNS", "dns.opendns.com", "Cisco OpenDNS resolver"),
    )

    // Reads and writes go through the shared settings layer: privilege ladder, backup of the
    // original value (undo / Restore all in System Tuner) and kept-value persistence.
    private fun read(context: Context, key: String): String? {
        val onMain = android.os.Looper.myLooper() == android.os.Looper.getMainLooper()
        return if (onMain) {
            // Never run a shell on the main thread: the API covers these keys on every supported Android.
            runCatching { Settings.Global.getString(context.contentResolver, key) }.getOrNull()
        } else {
            SystemSettingsRepository.readBlocking(SettingsNamespace.GLOBAL, key, context)
        }
    }

    private fun write(context: Context, key: String, value: String): Boolean = runCatching {
        runBlocking(Dispatchers.IO) {
            val res = SystemSettingsRepository.write(SettingsNamespace.GLOBAL, key, value, context)
            if (res.ok) SettingsPersistence.updateIfPinned(SettingsNamespace.GLOBAL, key, value)
            res.ok
        }
    }.getOrDefault(false)

    fun readState(context: Context): PrivateDnsState {
        val mode = PrivateDnsMode.fromRaw(read(context, MODE_KEY))
        val specifier = read(context, SPECIFIER_KEY).orEmpty()
        return PrivateDnsState(mode = mode, hostname = specifier)
    }

    fun applyHostname(context: Context, hostname: String): Boolean {
        val clean = hostname.trim()
        if (!ShellInputValidator.isValidHostname(clean)) return false
        return write(context, SPECIFIER_KEY, clean) && write(context, MODE_KEY, PrivateDnsMode.HOSTNAME.raw)
    }

    fun applyMode(context: Context, mode: PrivateDnsMode): Boolean = write(context, MODE_KEY, mode.raw)

    fun currentWifiSsid(context: Context): String {
        val wm = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager ?: return ""
        @Suppress("DEPRECATION")
        val raw = wm.connectionInfo?.ssid ?: return ""
        return raw.removePrefix("\"").removeSuffix("\"").takeIf { it != "<unknown ssid>" } ?: ""
    }

    fun parseWifiRules(json: String): List<WifiDnsRule> = runCatching {
        if (json.isBlank()) return emptyList()
        val type = object : TypeToken<List<WifiDnsRule>>() {}.type
        Gson().fromJson<List<WifiDnsRule>>(json, type) ?: emptyList()
    }.getOrDefault(emptyList())

    fun serializeWifiRules(rules: List<WifiDnsRule>): String = Gson().toJson(rules)

    fun applyMatchingWifiRule(context: Context, rules: List<WifiDnsRule>): WifiDnsRule? {
        val ssid = currentWifiSsid(context)
        if (ssid.isBlank()) return null
        val match = rules.firstOrNull { it.ssid.equals(ssid, ignoreCase = true) } ?: return null
        when (PrivateDnsMode.fromRaw(match.mode)) {
            PrivateDnsMode.HOSTNAME -> if (match.hostname.isNotBlank()) applyHostname(context, match.hostname)
            PrivateDnsMode.AUTOMATIC -> applyMode(context, PrivateDnsMode.AUTOMATIC)
            PrivateDnsMode.OFF -> applyMode(context, PrivateDnsMode.OFF)
        }
        return match
    }
}
