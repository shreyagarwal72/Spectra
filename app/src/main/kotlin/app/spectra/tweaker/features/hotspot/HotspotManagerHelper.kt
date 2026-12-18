// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.hotspot

import android.content.Context
import android.net.ConnectivityManager
import android.os.Build
import android.os.IBinder
import app.spectra.tweaker.shizuku.ShizukuManager
import app.spectra.tweaker.shizuku.ShizukuProcessHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import rikka.shizuku.ShizukuBinderWrapper
import rikka.shizuku.SystemServiceHelper
import java.io.File
import java.lang.reflect.Proxy

/**
 * Hotspot Manager helper combining Delta-style Shizuku Binder IPC (`ITetheringConnector` +
 * `IWifiManager` + `SoftApConfiguration`) with `cmd wifi` / `cmd connectivity` shell fallbacks.
 */
object HotspotManagerHelper {

    private const val ADB_PKG = "com.android.shell"

    fun isShizukuReady(): Boolean = ShizukuManager.isReady()

    // ---- Binder IPC (Delta approach) ----------------------------------------------------------

    private fun wrappedService(name: String): IBinder? = runCatching {
        SystemServiceHelper.getSystemService(name)?.let { ShizukuBinderWrapper(it) }
    }.getOrNull()

    private fun wifiManagerInterface(): Any? = runCatching {
        val binder = wrappedService("wifi") ?: return null
        val stub = Class.forName("android.net.wifi.IWifiManager\$Stub")
        stub.getMethod("asInterface", IBinder::class.java).invoke(null, binder)
    }.getOrNull()

    private fun tetheringConnectorInterface(): Any? = runCatching {
        val binder = wrappedService("tethering") ?: return null
        val stub = Class.forName("android.net.ITetheringConnector\$Stub")
        stub.getMethod("asInterface", IBinder::class.java).invoke(null, binder)
    }.getOrNull()

    private fun dummyIntResultListener(): Any? = runCatching {
        val iface = Class.forName("android.net.IIntResultListener")
        Proxy.newProxyInstance(iface.classLoader, arrayOf(iface)) { _, method, _ ->
            when (method.name) {
                "asBinder" -> null
                "onResult" -> Unit
                else -> null
            }
        }
    }.getOrNull()

    // ---- Enable / Disable ---------------------------------------------------------------------

    suspend fun startHotspot(): Boolean = withContext(Dispatchers.IO) {
        if (startTetheringBinder()) return@withContext true
        var ok = ShizukuProcessHelper.runCommand("cmd wifi start-softap")
        if (!ok) {
            ok = ShizukuProcessHelper.runCommand(
                "svc wifi enable; settings put global tether_dun_required 0; cmd connectivity start-tethering 0 false",
            )
        }
        if (!ok) {
            ok = ShizukuProcessHelper.runCommand("svc wifi startSoftAp")
        }
        if (!ok) {
            app.spectra.tweaker.utils.SpectraLog.e("HotspotManagerHelper", "Failed to start hotspot across all strategies")
        }
        ok
    }

    suspend fun stopHotspot(): Boolean = withContext(Dispatchers.IO) {
        if (stopTetheringBinder()) return@withContext true
        var ok = ShizukuProcessHelper.runCommand("cmd wifi stop-softap")
        if (!ok) {
            ok = ShizukuProcessHelper.runCommand("cmd connectivity stop-tethering 0")
        }
        if (!ok) {
            ok = ShizukuProcessHelper.runCommand("svc wifi stopSoftAp")
        }
        if (!ok) {
            app.spectra.tweaker.utils.SpectraLog.e("HotspotManagerHelper", "Failed to stop hotspot across all strategies")
        }
        ok
    }

    private fun startTetheringBinder(): Boolean {
        if (!ShizukuManager.isReady()) return false
        return runCatching {
            val tc = tetheringConnectorInterface() ?: return false
            val builderCls = Class.forName("android.net.TetheringManager\$TetheringRequest\$Builder")
            val builder = builderCls.getConstructor(Int::class.javaPrimitiveType).newInstance(0) // TETHERING_WIFI = 0
            val req = builderCls.getMethod("build").invoke(builder)
            val parcel = req.javaClass.getMethod("getParcel").invoke(req)
            val listener = dummyIntResultListener()
            val cls = tc.javaClass
            val m4 = cls.methods.firstOrNull { it.name == "startTethering" && it.parameterCount == 4 }
            if (m4 != null) {
                m4.invoke(tc, parcel, ADB_PKG, null, listener)
                true
            } else {
                val m3 = cls.methods.firstOrNull { it.name == "startTethering" && it.parameterCount == 3 }
                if (m3 != null) {
                    m3.invoke(tc, parcel, ADB_PKG, listener)
                    true
                } else false
            }
        }.getOrDefault(false)
    }

    private fun stopTetheringBinder(): Boolean {
        if (!ShizukuManager.isReady()) return false
        return runCatching {
            val tc = tetheringConnectorInterface() ?: return false
            val listener = dummyIntResultListener()
            val cls = tc.javaClass
            val m4 = cls.methods.firstOrNull { it.name == "stopTethering" && it.parameterCount == 4 }
            if (m4 != null) {
                m4.invoke(tc, 0, ADB_PKG, null, listener)
                true
            } else {
                val m3 = cls.methods.firstOrNull { it.name == "stopTethering" && it.parameterCount == 3 }
                if (m3 != null) {
                    m3.invoke(tc, 0, ADB_PKG, listener)
                    true
                } else false
            }
        }.getOrDefault(false)
    }

    // ---- State --------------------------------------------------------------------------------

    /**
     * Returns the current Wi-Fi AP state integer:
     * 10 = disabled, 11 = disabling, 12 = failed, 13 = enabling, 14 = enabled
     */
    suspend fun getHotspotState(): Int = withContext(Dispatchers.IO) {
        if (ShizukuManager.isReady()) {
            val binderState = runCatching {
                val wm = wifiManagerInterface() ?: return@runCatching null
                wm.javaClass.getMethod("getWifiApEnabledState").invoke(wm) as? Int
            }.getOrNull()
            if (binderState != null) return@withContext binderState
        }
        val (_, out) = ShizukuProcessHelper.runCommandWithOutput("cmd wifi get-softap-state")
        out.filter { it.isDigit() }.trimEnd().takeLast(2).toIntOrNull() ?: 10
    }

    suspend fun isHotspotEnabledAsync(context: Context): Boolean = withContext(Dispatchers.IO) {
        if (ShizukuManager.isReady()) {
            return@withContext getHotspotState() == 14
        }
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        runCatching {
            @Suppress("DEPRECATION")
            val method = ConnectivityManager::class.java.getMethod("getTetheredIfaces")
            val ifaces = method.invoke(cm) as? Array<*>
            ifaces?.any { it.toString().startsWith("wlan") } ?: false
        }.getOrDefault(false)
    }

    // ---- Configuration ------------------------------------------------------------------------

    data class HotspotConfig(
        val ssid: String,
        val passphrase: String,
        val securityType: Int,     // 0=open, 1=wpa2, 2=wpa3-transition, 3=wpa3
        val band: Int,             // bitmask: 1=2.4GHz, 2=5GHz, 4=6GHz
        val isHidden: Boolean,
        val macRandomization: Int, // 0=none, 1=persistent, 2=non-persistent
        val maxClients: Int,
        val autoShutdownMs: Long,  // -1=default
    )

    suspend fun getHotspotConfig(): HotspotConfig = withContext(Dispatchers.IO) {
        readConfigBinder()?.let { return@withContext it }
        val (_, raw) = ShizukuProcessHelper.runCommandWithOutput("cmd wifi get-softap-config")
        parseShellConfig(raw)
    }

    private fun readConfigBinder(): HotspotConfig? {
        if (!ShizukuManager.isReady()) return null
        return runCatching {
            val wm = wifiManagerInterface() ?: return null
            val cfg = wm.javaClass.getMethod("getSoftApConfiguration").invoke(wm) ?: return null
            val c = cfg.javaClass
            @Suppress("DEPRECATION")
            val ssid = runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    val wifiSsid = c.getMethod("getWifiSsid").invoke(cfg)
                    wifiSsid?.javaClass?.getMethod("toString")?.invoke(wifiSsid)?.toString()?.removePrefix("\"")?.removeSuffix("\"")
                } else null
            }.getOrNull() ?: runCatching { c.getMethod("getSsid").invoke(cfg) as? String }.getOrNull() ?: "Spectra"

            val pass = runCatching { c.getMethod("getPassphrase").invoke(cfg) as? String }.getOrNull().orEmpty()
            val sec = runCatching { c.getMethod("getSecurityType").invoke(cfg) as? Int }.getOrNull() ?: 1
            val band = runCatching { c.getMethod("getBand").invoke(cfg) as? Int }.getOrNull() ?: 1
            val hidden = runCatching { c.getMethod("isHiddenSsid").invoke(cfg) as? Boolean }.getOrNull() ?: false
            val macRand = runCatching { c.getMethod("getMacRandomizationSetting").invoke(cfg) as? Int }.getOrNull() ?: 1
            val maxCli = runCatching { c.getMethod("getMaxNumberOfClients").invoke(cfg) as? Int }.getOrNull() ?: 10
            val autoEnabled = runCatching { c.getMethod("isAutoShutdownEnabled").invoke(cfg) as? Boolean }.getOrNull() ?: true
            val timeoutMs = runCatching { c.getMethod("getShutdownTimeoutMillis").invoke(cfg) as? Long }.getOrNull() ?: -1L
            HotspotConfig(
                ssid = ssid.ifBlank { "Spectra" },
                passphrase = pass,
                securityType = sec,
                band = band,
                isHidden = hidden,
                macRandomization = macRand,
                maxClients = maxCli,
                autoShutdownMs = if (!autoEnabled) -1L else timeoutMs,
            )
        }.getOrNull()
    }

    /** Applies the full [HotspotConfig] atomically via `IWifiManager.setSoftApConfiguration`, with shell fallback. */
    suspend fun applyFullConfig(config: HotspotConfig, restartIfActive: Boolean = true): Boolean = withContext(Dispatchers.IO) {
        if (applyConfigBinder(config)) {
            if (restartIfActive && getHotspotState() == 14) {
                stopHotspot()
                startHotspot()
            }
            return@withContext true
        }
        var anyOk = setHotspotSsid(config.ssid)
        if (config.securityType != 0 && config.passphrase.length >= 8) {
            anyOk = setHotspotPassphrase(config.passphrase) || anyOk
        }
        anyOk = setHotspotSecurityType(config.securityType) || anyOk
        anyOk = setHotspotBand(config.band) || anyOk
        anyOk = setHiddenSsid(config.isHidden) || anyOk
        anyOk = setMacRandomization(config.macRandomization) || anyOk
        anyOk = setMaxClients(config.maxClients) || anyOk
        anyOk = setAutoShutdownTimeout(config.autoShutdownMs) || anyOk
        anyOk
    }

    private fun applyConfigBinder(config: HotspotConfig): Boolean {
        if (!ShizukuManager.isReady()) return false
        return runCatching {
            val wm = wifiManagerInterface() ?: return false
            val bCls = Class.forName("android.net.wifi.SoftApConfiguration\$Builder")
            val builder = bCls.getConstructor().newInstance()

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val wifiSsidCls = Class.forName("android.net.wifi.WifiSsid")
                val wifiSsid = wifiSsidCls.getMethod("fromBytes", ByteArray::class.java)
                    .invoke(null, config.ssid.toByteArray(Charsets.UTF_8))
                bCls.getMethod("setWifiSsid", wifiSsidCls).invoke(builder, wifiSsid)
            } else {
                @Suppress("DEPRECATION")
                bCls.getMethod("setSsid", String::class.java).invoke(builder, config.ssid)
            }

            val pass = if (config.securityType == 0) null else config.passphrase.takeIf { it.length >= 8 }
            bCls.getMethod("setPassphrase", String::class.java, Int::class.javaPrimitiveType)
                .invoke(builder, pass, if (pass == null) 0 else config.securityType)

            runCatching { bCls.getMethod("setBand", Int::class.javaPrimitiveType).invoke(builder, config.band) }
            runCatching { bCls.getMethod("setHiddenSsid", Boolean::class.javaPrimitiveType).invoke(builder, config.isHidden) }
            runCatching {
                bCls.getMethod("setMacRandomizationSetting", Int::class.javaPrimitiveType)
                    .invoke(builder, config.macRandomization)
            }
            runCatching {
                bCls.getMethod("setMaxNumberOfClients", Int::class.javaPrimitiveType).invoke(builder, config.maxClients)
            }
            runCatching {
                bCls.getMethod("setAutoShutdownEnabled", Boolean::class.javaPrimitiveType)
                    .invoke(builder, config.autoShutdownMs >= 0L)
                if (config.autoShutdownMs > 0L) {
                    bCls.getMethod("setShutdownTimeoutMillis", Long::class.javaPrimitiveType)
                        .invoke(builder, config.autoShutdownMs)
                }
            }

            val built = bCls.getMethod("build").invoke(builder)
            val setMethod = wm.javaClass.methods.firstOrNull { it.name == "setSoftApConfiguration" && it.parameterCount == 2 }
                ?: return false
            (setMethod.invoke(wm, built, ADB_PKG) as? Boolean) ?: true
        }.getOrDefault(false)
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

    // Individual shell fallbacks (kept for single-toggle controls)
    suspend fun setHotspotSsid(ssid: String): Boolean = withContext(Dispatchers.IO) {
        ShizukuProcessHelper.runCommand("cmd wifi set-softap-ssid \"$ssid\"")
    }

    suspend fun setHotspotPassphrase(pass: String): Boolean = withContext(Dispatchers.IO) {
        ShizukuProcessHelper.runCommand("cmd wifi set-softap-passphrase \"$pass\"")
    }

    suspend fun setHotspotSecurityType(type: Int): Boolean = withContext(Dispatchers.IO) {
        ShizukuProcessHelper.runCommand("cmd wifi set-softap-security ${app.spectra.tweaker.shizuku.ShellInputValidator.quote(type)}")
    }

    suspend fun setHotspotBand(band: Int): Boolean = withContext(Dispatchers.IO) {
        ShizukuProcessHelper.runCommand("cmd wifi set-softap-band ${app.spectra.tweaker.shizuku.ShellInputValidator.quote(band)}")
    }

    suspend fun setHiddenSsid(hidden: Boolean): Boolean = withContext(Dispatchers.IO) {
        ShizukuProcessHelper.runCommand("cmd wifi set-softap-hidden ${if (hidden) 1 else 0}")
    }

    suspend fun setMacRandomization(mode: Int): Boolean = withContext(Dispatchers.IO) {
        ShizukuProcessHelper.runCommand("cmd wifi set-softap-mac-randomization ${app.spectra.tweaker.shizuku.ShellInputValidator.quote(mode)}")
    }

    suspend fun setMaxClients(limit: Int): Boolean = withContext(Dispatchers.IO) {
        ShizukuProcessHelper.runCommand("cmd wifi set-softap-max-client-count ${app.spectra.tweaker.shizuku.ShellInputValidator.quote(limit)}")
    }

    suspend fun setAutoShutdownTimeout(ms: Long): Boolean = withContext(Dispatchers.IO) {
        if (ms < 0L) {
            ShizukuProcessHelper.runCommand("settings put global wifi_hotspot_auto_disable_enabled 0")
        } else {
            ShizukuProcessHelper.runCommand(
                "settings put global wifi_hotspot_auto_disable_enabled 1 && " +
                    "settings put global wifi_hotspot_auto_disable_timeout $ms",
            )
        }
    }

    // Connected clients (ARP table)
    data class ConnectedDevice(val ip: String, val mac: String, val hostname: String?)

    suspend fun getConnectedDevicesAsync(): List<ConnectedDevice> = withContext(Dispatchers.IO) {
        getConnectedDevices()
    }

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
