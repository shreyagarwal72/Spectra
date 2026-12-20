// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.adb

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.provider.Settings
import android.util.Log
import app.spectra.tweaker.data.AppPreferences
import app.spectra.tweaker.shizuku.ShizukuManager
import java.io.File
import java.io.IOException
import java.util.concurrent.Semaphore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

/**
 * Spectra's own ADB client. While connected, every shell command that would go through Shizuku goes
 * through ADB instead (see ShizukuProcessHelper), so Spectra works with no Shizuku app at all.
 *
 * Limits that come from Android, not from this code:
 *  - Wireless debugging only works while the phone is connected to some Wi-Fi network (internet not needed).
 *  - The shell-level ADB session never survives a reboot; reconnecting needs Wi-Fi again.
 *  - `adb tcpip 5555` (done once from a PC) lets Spectra connect to 127.0.0.1:5555 with no Wi-Fi until reboot.
 */
object SpectraAdb {
    private const val TAG = "SpectraAdb"
    const val SHIZUKU_PACKAGE = "moe.shizuku.privileged.api"
    const val DEFAULT_TCP_PORT = 5555

    enum class State { DISCONNECTED, CONNECTING, CONNECTED }

    private val _state = MutableStateFlow(State.DISCONNECTED)
    val state: StateFlow<State> = _state.asStateFlow()

    private val _lastFailure = MutableStateFlow<String?>(null)

    /** Plain-language reason the last connect attempt failed, or null after a success. */
    val lastFailure: StateFlow<String?> = _lastFailure.asStateFlow()

    private val gate = Semaphore(4)
    private lateinit var app: Context
    @Volatile private var manager: SpectraAdbManager? = null

    fun init(context: Context) {
        app = context.applicationContext
    }

    private fun manager(): SpectraAdbManager = manager ?: synchronized(this) {
        manager ?: SpectraAdbManager(File(app.filesDir, "adb").apply { mkdirs() }).also { manager = it }
    }

    private fun setState(s: State) {
        _state.value = s
        ShizukuManager.refreshState()
    }

    fun isConnected(): Boolean {
        if (_state.value != State.CONNECTED) return false
        return runCatching { manager?.isConnected == true }.getOrDefault(false)
    }

    /** Pairs with Wireless debugging's pairing dialog (6-digit code, pairing port, not the connect port). */
    suspend fun pair(host: String, port: Int, code: String): Boolean = withContext(Dispatchers.IO) {
        runCatching { manager().pair(host, port, code.trim()) }
            .onFailure { Log.w(TAG, "pair failed: ${it.javaClass.simpleName}: ${it.message}") }
            .getOrDefault(false)
    }

    /** Finds the Wireless debugging port by mDNS and connects. Needs Wi-Fi. */
    suspend fun connectWireless(timeoutMs: Long = 10_000L): Boolean {
        if (isConnected()) return true
        if (!wifiConnected()) return fail("No Wi-Fi connection. Wireless debugging needs a Wi-Fi network.")
        if (!wirelessDebuggingEnabled()) return fail("Wireless debugging is switched off in Developer options.")
        val ok = connectWith("wireless") { it.autoConnect(app, timeoutMs) }
        if (!ok) _lastFailure.value = "Could not connect. Pair Spectra first, or the saved key was rejected (forget it and pair again)."
        return ok
    }

    private fun fail(reason: String): Boolean {
        _lastFailure.value = reason
        return false
    }

    fun wirelessDebuggingEnabled(): Boolean =
        runCatching { Settings.Global.getInt(app.contentResolver, "adb_wifi_enabled", 0) == 1 }.getOrDefault(false)

    private fun wifiConnected(): Boolean = runCatching {
        val cm = app.getSystemService(ConnectivityManager::class.java)
        val caps = cm.getNetworkCapabilities(cm.activeNetwork)
        caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
    }.getOrDefault(false)

    /** Deletes the saved key so the next pairing creates a fresh one. Disconnects first. */
    fun forgetKey(): Boolean {
        disconnect()
        val dir = File(app.filesDir, "adb")
        return listOf("key.pk8", "cert.der").map { File(dir, it) }.all { !it.exists() || it.delete() }
    }

    private val supervisorScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    @Volatile private var supervisorStarted = false
    @Volatile private var reconnecting = false

    /**
     * Reconnects when Wi-Fi comes back, if "Reconnect after reboot" is on. Skips when already connected,
     * when Shizuku is already serving commands, or while another attempt is running.
     */
    fun startSupervisor() {
        if (supervisorStarted) return
        supervisorStarted = true
        runCatching {
            val cm = app.getSystemService(ConnectivityManager::class.java)
            val request = NetworkRequest.Builder().addTransportType(NetworkCapabilities.TRANSPORT_WIFI).build()
            cm.registerNetworkCallback(request, object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) {
                    if (reconnecting) return
                    reconnecting = true
                    supervisorScope.launch {
                        try {
                            delay(2_000L) // let Wireless debugging announce itself after the network is up
                            val wanted = AppPreferences.get(AppPreferences.ADB_AUTO_CONNECT, false).first()
                            if (wanted && !isConnected() && !ShizukuManager.isShizukuReady()) connectWireless(8_000L)
                        } finally {
                            reconnecting = false
                        }
                    }
                }
            })
        }.onFailure { supervisorStarted = false }
    }

    /** Connects to adbd's TCP port on this phone (after a one-time `adb tcpip 5555`). Works with no Wi-Fi. */
    suspend fun connectLoopback(port: Int = DEFAULT_TCP_PORT): Boolean =
        connectWith("tcp:$port") { it.connect("127.0.0.1", port) }.also {
            if (!it) _lastFailure.value = "Nothing is listening on 127.0.0.1:$port. Run adb tcpip $port from a PC first."
        }

    private suspend fun connectWith(label: String, block: (SpectraAdbManager) -> Boolean): Boolean =
        withContext(Dispatchers.IO) {
            if (isConnected()) return@withContext true
            setState(State.CONNECTING)
            val ok = try {
                block(manager()) && verify()
            } catch (t: Throwable) {
                Log.w(TAG, "connect($label) failed: ${t.javaClass.simpleName}: ${t.message}")
                false
            }
            setState(if (ok) State.CONNECTED else State.DISCONNECTED)
            if (ok) _lastFailure.value = null
            ok
        }

    private fun verify(): Boolean {
        val p = newProcessUnchecked(arrayOf("echo", "spectra_ok")) ?: return false
        val out = p.inputStream.bufferedReader().readText()
        return p.waitFor() == 0 && out.contains("spectra_ok")
    }

    fun disconnect() {
        runCatching { manager?.close() }
        manager = null
        setState(State.DISCONNECTED)
    }

    /** Process backed by ADB, or null when not connected. Same contract as Shizuku's newProcess. */
    fun newProcess(cmd: Array<String>, env: Array<String>? = null, dir: String? = null): Process? {
        if (!isConnected()) return null
        return newProcessUnchecked(cmd, env, dir)
    }

    private fun newProcessUnchecked(cmd: Array<String>, env: Array<String>? = null, dir: String? = null): Process? {
        gate.acquire()
        return try {
            val stream = manager().openStream("exec:" + AdbScript.build(cmd, env, dir))
            AdbProcess(stream, ::killRemote) { gate.release() }
        } catch (t: Throwable) {
            gate.release()
            Log.w(TAG, "openStream failed: ${t.javaClass.simpleName}: ${t.message}")
            if (t is IOException && _state.value == State.CONNECTED) setState(State.DISCONNECTED)
            null
        }
    }

    /** Best-effort: stops a remote command whose local Process was destroyed. Runs off-thread, outside the gate. */
    private fun killRemote(pid: Int) {
        Thread {
            runCatching {
                manager().openStream("exec:pkill -TERM -P $pid; kill -TERM $pid").use { it.openInputStream().readBytes() }
            }
        }.apply { isDaemon = true; name = "spectra-adb-kill" }.start()
    }

    /**
     * Starts the Shizuku server through ADB using the start.sh that the Shizuku app exports, then waits for
     * its binder. Needs Shizuku installed and opened at least once. Returns a short human message.
     */
    suspend fun startShizuku(): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        if (!isConnected()) return@withContext false to "ADB is not connected"
        val script = "/sdcard/Android/data/$SHIZUKU_PACKAGE/start.sh"
        val p = newProcess(arrayOf("sh", "-c", "[ -f $script ] && echo yes || echo no"))
            ?: return@withContext false to "ADB command failed"
        if (!p.inputStream.bufferedReader().readText().contains("yes")) {
            return@withContext false to "Open the Shizuku app once so it creates start.sh, then try again"
        }
        // Detached so the server outlives this ADB stream.
        newProcess(arrayOf("sh", "-c", "nohup setsid sh $script >/dev/null 2>&1 </dev/null &"))?.waitFor()
        repeat(16) {
            delay(500)
            if (ShizukuManager.isRunning()) {
                ShizukuManager.refreshState()
                return@withContext true to "Shizuku started"
            }
        }
        false to "Shizuku did not start in time"
    }
}
