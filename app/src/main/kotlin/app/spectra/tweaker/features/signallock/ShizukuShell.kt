// SPDX-License-Identifier: MIT
// Adapted from BandLock 1.x (c) BandLock contributors, https://github.com/nourddinak/BandLock
package app.spectra.tweaker.features.signallock

import android.content.Context
import android.content.pm.PackageManager
import android.util.Log
import rikka.shizuku.Shizuku
import java.util.concurrent.TimeUnit

/**
 * Optional accelerator (approach C): runs `cmd wifi connect-network ... -b <bssid>` with shell
 * rights, which switches access point immediately instead of waiting for Android to re-select.
 * Non-root Shizuku stops on reboot, so nothing here may be required for the lock to work.
 */
object ShizukuShell {
    const val PACKAGE = "moe.shizuku.privileged.api"
    private const val TAG = "SignalLock"

    enum class State(val label: String) {
        NOT_INSTALLED("Not installed"),
        NOT_RUNNING("Not running"),
        NO_PERMISSION("Needs permission"),
        READY("Ready"),
    }

    fun state(ctx: Context): State {
        val s = state0()
        val installed = runCatching { ctx.packageManager.getPackageInfo(PACKAGE, 0) }.isSuccess
        return if (s == State.NOT_RUNNING && !installed) State.NOT_INSTALLED else s
    }

    fun requestPermission() = runCatching { Shizuku.requestPermission(1) }

    /**
     * Connects to [bssid] now. Returns true if the command reported success.
     *
     * With [deviceMac] the saved entry uses the phone's real MAC (`-r none`) and keeps auto-join on,
     * so Android keeps rejoining through it instead of through the suggestion, which always uses a
     * randomized MAC. If Shizuku is gone at fallback time, the unpinned suggestion still covers
     * every other access point, so the user is never stranded.
     */
    fun connect(ssid: String, security: Security, password: String?, bssid: String, deviceMac: Boolean = false): Boolean {
        val sec = security.shell ?: return false
        val args = buildList {
            add("cmd"); add("wifi"); add("connect-network"); add(ssid); add(sec)
            if (security.needsPassword) add(password ?: return false)
            add("-b"); add(bssid)
            if (deviceMac) { add("-r"); add("none") }
            // Auto-join off: this saved entry is only used for the instant switch; the persistent
            // pin is the app's suggestion, which BandLock can still release without Shizuku.
            else add("-d")
        }
        val (code, out) = run(args) ?: return false
        Log.i(TAG, "shizuku connect-network exit=$code: ${out.take(200)}") // never log args: password
        return code == 0 && !out.contains("error", ignoreCase = true)
    }

    /**
     * Writes the saved entry pinned to [bssid] with the real MAC and auto-join on, without
     * connecting. Only for when the phone isn't on [ssid] (it replaces the entry).
     */
    fun save(ssid: String, security: Security, password: String?, bssid: String): Boolean {
        val sec = security.shell ?: return false
        savedNetworkIds(ssid).forEach { run(listOf("cmd", "wifi", "forget-network", it)) }
        val args = buildList {
            add("cmd"); add("wifi"); add("add-network"); add(ssid); add(sec)
            if (security.needsPassword) add(password ?: return false)
            add("-b"); add(bssid); add("-r"); add("none")
        }
        return run(args)?.first == 0
    }

    /** Removes Android's saved entries for [ssid]. */
    fun forget(ssid: String) = savedNetworkIds(ssid).forEach { run(listOf("cmd", "wifi", "forget-network", it)) }

    /** Lists `cmd wifi list-networks` ids for [ssid]. */
    fun savedNetworkIds(ssid: String): List<String> {
        val (_, out) = run(listOf("cmd", "wifi", "list-networks")) ?: return emptyList()
        return out.lines().drop(1).mapNotNull { line ->
            val parts = line.trim().split(Regex("\\s{2,}"))
            parts.getOrNull(0)?.takeIf { parts.getOrNull(1) == ssid }
        }.distinct()
    }

    /**
     * Puts Android's saved entry for [ssid] back to normal: no BSSID pin, auto-join on. With
     * [deviceMac] it keeps the phone's real MAC. Also used for fallback in device-MAC mode.
     */
    fun restore(ssid: String, security: Security, password: String?, deviceMac: Boolean = false): Boolean {
        val sec = security.shell ?: return false
        savedNetworkIds(ssid).forEach { run(listOf("cmd", "wifi", "forget-network", it)) }
        val args = buildList {
            add("cmd"); add("wifi"); add("add-network"); add(ssid); add(sec)
            if (security.needsPassword) add(password ?: return false)
            if (deviceMac) { add("-r"); add("none") }
        }
        return run(args)?.first == 0
    }

    // shortcut: Shizuku.newProcess is hidden in API 13 and reached via reflection; switch to a
    // Shizuku UserService if a future Shizuku release removes it.
    private fun run(args: List<String>): Pair<Int, String>? = runCatching {
        if (state0() != State.READY) return null
        val m = Shizuku::class.java.getDeclaredMethod(
            "newProcess", Array<String>::class.java, Array<String>::class.java, String::class.java,
        ).apply { isAccessible = true }
        val p = m.invoke(null, args.toTypedArray(), null, null) as Process
        val out = p.inputStream.bufferedReader().readText() + p.errorStream.bufferedReader().readText()
        if (!p.waitFor(15, TimeUnit.SECONDS)) { p.destroy(); return null }
        p.exitValue() to out
    }.onFailure { Log.w(TAG, "shizuku command failed: ${it.javaClass.simpleName}") }.getOrNull()

    private fun state0() = when {
        !runCatching { Shizuku.pingBinder() }.getOrDefault(false) -> State.NOT_RUNNING
        Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED -> State.NO_PERMISSION
        else -> State.READY
    }
}
