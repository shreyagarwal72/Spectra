// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.hotspot

import android.content.Context
import android.net.ConnectivityManager
import app.spectra.tweaker.shizuku.ShizukuManager
import app.spectra.tweaker.shizuku.ShizukuProcessHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

object HotspotManagerHelper {

    fun isShizukuReady(): Boolean = ShizukuManager.isReady()

    // ── Enable / Disable ─────────────────────────────────────────────────────

    suspend fun startHotspot(): Boolean = withContext(Dispatchers.IO) {
        // Primary: standard cmd wifi start-softap
        var ok = ShizukuProcessHelper.runCommand("cmd wifi start-softap")
        if (!ok) {
            // OEM / AOSP Fallback 1: cmd connectivity start-tethering
            ok = ShizukuProcessHelper.runCommand(
                "svc wifi enable; settings put global tether_dun_required 0; cmd connectivity start-tethering 0 false"
            )
        }
        if (!ok) {
            // OEM Fallback 2: svc wifi startSoftAp (older Android / OEM devices)
            ok = ShizukuProcessHelper.runCommand("svc wifi startSoftAp")
        }
        if (!ok) {
            app.spectra.tweaker.utils.SpectraLog.e("HotspotManagerHelper", "Failed to start hotspot across all fallback strategies")
        }
        ok
    }

    suspend fun stopHotspot(): Boolean = withContext(Dispatchers.IO) {
        var ok = ShizukuProcessHelper.runCommand("cmd wifi stop-softap")
        if (!ok) {
            ok = ShizukuProcessHelper.runCommand("cmd connectivity stop-tethering 0")
        }
        if (!ok) {
            ok = ShizukuProcessHelper.runCommand("svc wifi stopSoftAp")
        }
        if (!ok) {
            app.spectra.tweaker.utils.SpectraLog.e("HotspotManagerHelper", "Failed to stop hotspot across all fallback strategies")
        }
        ok
    }

    // ── State ─────────────────────────────────────────────────────────────────

    /**
     * Returns the current Wi-Fi AP state integer:
     *  10 = disabled, 11 = disabling, 12 = failed, 13 = enabling, 14 = enabled
     */
    suspend fun getHotspotState(): Int = withContext(Dispatchers.IO) {
        val (_, out) = ShizukuProcessHelper.runCommandWithOutput(
            "cmd wifi get-softap-state"
        )
        // output is like "Soft Ap State: 14"
        out.filter { it.isDigit() }.trimEnd().takeLast(2).toIntOrNull() ?: 10
    }

    fun isHotspotEnabled(context: Context): Boolean {
        // Use Shizuku shell to avoid removed WifiManager.isWifiApEnabled() API
        if (ShizukuManager.isReady()) {
            val (_, out) = ShizukuProcessHelper.runCommandWithOutput("cmd wifi get-softap-state")
            val stateCode = out.filter { it.isDigit() }.trimEnd().takeLast(2).toIntOrNull() ?: 10
            return stateCode == 14 // WIFI_AP_STATE_ENABLED
        }
        // Fallback: reflection on ConnectivityManager.getTetheredIfaces()
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        return runCatching {
            @Suppress("DEPRECATION")
            val method = ConnectivityManager::class.java.getMethod("getTetheredIfaces")
            val ifaces = method.invoke(cm) as? Array<*>
            ifaces?.any { it.toString().startsWith("wlan") } ?: false
        }.getOrDefault(false)
    }

    // ── SSID & Passphrase ────────────────────────────────────────────────────

    data class HotspotConfig(
        val ssid: String,
        val passphrase: String,
        val securityType: Int,   // 0=open,1=wpa2,2=wpa3-transition,3=wpa3
        val band: Int,           // bitmask: 1=2.4GHz,2=5GHz,4=6GHz
        val isHidden: Boolean,
        val macRandomization: Int, // 0=none,1=persistent,2=non-persistent
        val maxClients: Int,
        val autoShutdownMs: Long,  // -1=default
    )

    suspend fun getHotspotConfig(): HotspotConfig = withContext(Dispatchers.IO) {
        // cmd wifi get-softap-config returns a JSON-ish dump on many builds
        val (_, raw) = ShizukuProcessHelper.runCommandWithOutput("cmd wifi get-softap-config")
        parseShellConfig(raw)
    }

    private fun parseShellConfig(raw: String): HotspotConfig {
        fun field(key: String): String =
            Regex("$key\\s*[:=]\\s*([^\\n,}]+)", RegexOption.IGNORE_CASE)
                .find(raw)?.groupValues?.getOrNull(1)?.trim() ?: ""

        val ssid = field("ssid").removePrefix("\"").removeSuffix("\"").ifBlank { "Spectra" }
        val pass = field("passphrase").removePrefix("\"").removeSuffix("\"")
        val sec = field("security[Tt]ype").toIntOrNull()
            ?: field("securityType").toIntOrNull() ?: 1
        val band = field("band").toIntOrNull() ?: 1
        val hidden = field("hiddenSsid").equals("true", ignoreCase = true)
        val macRand = field("macRandomizationSetting").toIntOrNull() ?: 1
        val maxCli = field("maxClientCount").toIntOrNull()
            ?: field("maxNumberOfClients").toIntOrNull() ?: 10
        val autoShut = field("autoShutdownTimeout").toLongOrNull()
            ?: field("shutdownTimeoutMillis").toLongOrNull() ?: -1L
        return HotspotConfig(ssid, pass, sec, band, hidden, macRand, maxCli, autoShut)
    }

    // ── Apply config fields individually ─────────────────────────────────────

    suspend fun setHotspotSsid(ssid: String): Boolean = withContext(Dispatchers.IO) {
        ShizukuProcessHelper.runCommand("cmd wifi set-softap-ssid \"$ssid\"")
    }

    suspend fun setHotspotPassphrase(pass: String): Boolean = withContext(Dispatchers.IO) {
        ShizukuProcessHelper.runCommand("cmd wifi set-softap-passphrase \"$pass\"")
    }

    suspend fun setHotspotSecurityType(type: Int): Boolean = withContext(Dispatchers.IO) {
        ShizukuProcessHelper.runCommand("cmd wifi set-softap-security $type")
    }

    /** band: 1=2.4GHz, 2=5GHz, 3=2.4+5GHz, 5=2.4+6GHz, 7=any */
    suspend fun setHotspotBand(band: Int): Boolean = withContext(Dispatchers.IO) {
        ShizukuProcessHelper.runCommand("cmd wifi set-softap-band $band")
    }

    suspend fun setHiddenSsid(hidden: Boolean): Boolean = withContext(Dispatchers.IO) {
        ShizukuProcessHelper.runCommand("cmd wifi set-softap-hidden ${if (hidden) 1 else 0}")
    }

    suspend fun setMacRandomization(mode: Int): Boolean = withContext(Dispatchers.IO) {
        ShizukuProcessHelper.runCommand("cmd wifi set-softap-mac-randomization $mode")
    }

    suspend fun setMaxClients(limit: Int): Boolean = withContext(Dispatchers.IO) {
        ShizukuProcessHelper.runCommand("cmd wifi set-softap-max-client-count $limit")
    }

    /** timeout in milliseconds: -1=default, 300000=5 min, 600000=10 min, etc. */
    suspend fun setAutoShutdownTimeout(ms: Long): Boolean = withContext(Dispatchers.IO) {
        if (ms < 0L) {
            ShizukuProcessHelper.runCommand(
                "settings put global wifi_hotspot_auto_disable_enabled 0"
            )
        } else {
            ShizukuProcessHelper.runCommand(
                "settings put global wifi_hotspot_auto_disable_enabled 1 && " +
                    "settings put global wifi_hotspot_auto_disable_timeout $ms"
            )
        }
    }

    // ── Connected clients (ARP table — no Shizuku needed) ───────────────────

    data class ConnectedDevice(val ip: String, val mac: String, val hostname: String?)

    fun getConnectedDevices(): List<ConnectedDevice> = runCatching {
        File("/proc/net/arp").readLines().drop(1).mapNotNull { line ->
            val cols = line.trim().split(Regex("\\s+"))
            if (cols.size >= 4 && cols[3] != "00:00:00:00:00:00") {
                ConnectedDevice(ip = cols[0], mac = cols[3], hostname = resolveHostname(cols[0]))
            } else null
        }
    }.getOrDefault(emptyList())

    private fun resolveHostname(ip: String): String? = runCatching {
        java.net.InetAddress.getByName(ip).canonicalHostName.takeUnless { it == ip }
    }.getOrNull()
}
