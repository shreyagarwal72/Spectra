// SPDX-License-Identifier: MIT
// Adapted from BandLock 1.x (c) BandLock contributors, https://github.com/nourddinak/BandLock
package app.spectra.tweaker.features.signallock

import android.content.Context
import android.content.Intent
import android.net.wifi.WifiManager
import android.net.wifi.WifiNetworkSuggestion
import android.util.Log
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import java.util.concurrent.TimeUnit

/** The user-facing actions. UI, tile and receivers all go through here. */
object Lock {
    private const val WORK = "signallock-safety"

    /** Adds (or updates) a network and turns the lock on. Returns the suggestion status code. */
    fun addNetwork(ctx: Context, ssid: String, security: Security, password: String?, target: TargetBand): Int {
        val store = Store.get(ctx)
        store.setPassword(ssid, password)
        // Unpinned first: it also triggers Android's one-time "allow suggestions" prompt.
        val status = SuggestionPinner(ctx).set(ssid, security, password, null)
        store.update { s ->
            val others = s.networks.filter { it.ssid != ssid }
            s.copy(networks = others + LockedNetwork(ssid, security, target = target), lockOn = true, target = target)
        }
        Notices.cancelProblem(ctx)
        setEnabled(ctx, true)
        return status
    }

    fun setEnabled(ctx: Context, on: Boolean) {
        val store = Store.get(ctx)
        // Fresh state on every toggle so the lock is re-evaluated from scratch.
        store.update { s -> s.copy(lockOn = on, networks = s.networks.map { it.copy(state = LockState()) }) }
        if (on) {
            LockService.start(ctx)
            WorkManager.getInstance(ctx).enqueueUniquePeriodicWork(
                WORK, ExistingPeriodicWorkPolicy.KEEP,
                PeriodicWorkRequestBuilder<SafetyWorker>(15, TimeUnit.MINUTES).build(),
            )
        } else {
            ctx.stopService(Intent(ctx, LockService::class.java))
            WorkManager.getInstance(ctx).cancelUniqueWork(WORK)
            releaseAll(ctx)
            Notices.cancelFallback(ctx)
        }
    }

    /**
     * Replaces a network's password after Android reported it wrong, then re-evaluates the lock
     * from scratch. Returns the suggestion status code.
     */
    fun retypePassword(ctx: Context, ssid: String, password: String): Int {
        val store = Store.get(ctx)
        val net = store.now.networks.find { it.ssid == ssid } ?: return WifiManager.STATUS_NETWORK_SUGGESTIONS_ERROR_INTERNAL
        store.setPassword(ssid, password)
        val status = SuggestionPinner(ctx).set(ssid, net.security, password, null)
        store.updateNetwork(ssid) { it.copy(authFailed = false, state = LockState()) }
        Notices.cancelProblem(ctx)
        if (store.now.lockOn) LockService.start(ctx)
        return status
    }

    /**
     * Edits a saved network: its band, and its password when [password] is given. The lock is
     * re-evaluated from scratch so the change applies right away.
     */
    fun editNetwork(ctx: Context, ssid: String, target: TargetBand, password: String?) {
        val store = Store.get(ctx)
        val net = store.now.networks.find { it.ssid == ssid } ?: return
        if (password != null) store.setPassword(ssid, password)
        SuggestionPinner(ctx).set(ssid, net.security, store.password(ssid), null)
        store.update { s ->
            s.copy(target = target, networks = s.networks.map {
                if (it.ssid != ssid) it
                else it.copy(target = target, state = LockState(), authFailed = it.authFailed && password == null)
            })
        }
        Notices.cancelFallback(ctx)
        if (password != null) Notices.cancelProblem(ctx)
        if (store.now.lockOn) LockService.start(ctx)
    }

    /**
     * Turns device-MAC mode on or off. Turning it off puts each Shizuku-written saved entry back
     * to an ordinary one (random MAC, unpinned) so it no longer competes with the suggestion.
     */
    fun setDeviceMac(ctx: Context, on: Boolean) {
        val store = Store.get(ctx)
        if (store.now.deviceMac == on) return
        store.update { it.copy(deviceMac = on) }
        // Off: drop the real-MAC saved entries BandLock wrote; its suggestion takes over again
        // (re-added by the engine). Unlock still restores a normal saved copy for the user.
        if (!on) store.now.networks.filter { it.shizukuTouched }.forEach { ShizukuShell.forget(it.ssid) }
        if (store.now.lockOn) setEnabled(ctx, true)
    }

    /** Unpins every network so Android behaves normally, keeping them in the list. */
    fun releaseAll(ctx: Context) {
        val store = Store.get(ctx)
        val pinner = SuggestionPinner(ctx)
        val saved = store.now.deviceMac && ShizukuShell.state(ctx) == ShizukuShell.State.READY
        store.now.networks.forEach {
            val pw = store.password(it.ssid)
            // Device MAC: the saved entry is the network; just unpin it (keeps the real MAC).
            if (saved && it.shizukuTouched) ShizukuShell.restore(it.ssid, it.security, pw, deviceMac = true)
            else pinner.set(it.ssid, it.security, pw, null)
        }
    }

    /**
     * Removes one network: its suggestion, password and state. Returns an unpinned suggestion the
     * UI can offer to save back into Android's own Wi-Fi list (the user may have forgotten theirs).
     */
    fun remove(ctx: Context, ssid: String): WifiNetworkSuggestion? {
        val store = Store.get(ctx)
        val net = store.now.networks.find { it.ssid == ssid } ?: return null
        val pw = store.password(ssid)
        // Shizuku edited Android's saved entry: put it back. If Shizuku isn't running, the
        // hand-back dialog below lets the user re-save it instead.
        val restored = net.shizukuTouched && ShizukuShell.restore(ssid, net.security, pw, store.now.deviceMac)
        if (net.shizukuTouched && !restored) Log.w("SignalLock", "saved network not restored: Shizuku unavailable")
        SuggestionPinner(ctx).remove(ssid)
        val handBack = runCatching { SuggestionPinner(ctx).build(ssid, net.security, pw, null) }.getOrNull()
        store.setPassword(ssid, null)
        store.update { s ->
            val rest = s.networks.filter { it.ssid != ssid }
            s.copy(networks = rest, lockOn = s.lockOn && rest.isNotEmpty())
        }
        if (!store.now.lockOn) setEnabled(ctx, false)
        return if (restored) null else handBack
    }

    /** Removes every network, suggestion and password the app added. */
    fun removeAll(ctx: Context): List<WifiNetworkSuggestion> {
        val handBack = Store.get(ctx).now.networks.mapNotNull { remove(ctx, it.ssid) }
        SuggestionPinner(ctx).removeAll()
        setEnabled(ctx, false)
        Store.get(ctx).update { it.copy(networks = emptyList(), autoMode = false) }
        return handBack
    }
}
