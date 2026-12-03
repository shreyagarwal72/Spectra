// SPDX-License-Identifier: MIT
// Adapted from BandLock 1.x (c) BandLock contributors, https://github.com/nourddinak/BandLock
package app.spectra.tweaker.features.signallock

/**
 * Per-network lock state. `pinned == null` means not pinned: either fresh (fallbackSince == null)
 * or in fallback, where Android picks any access point of the SSID.
 */
data class LockState(
    val pinned: String? = null,
    val fallbackSince: Long? = null,
    val troubleSince: Long? = null,
    /** Pinned AP is fine, but the phone sits on another AP of the same SSID (a saved network wins). */
    val stuck: Boolean = false,
)

sealed interface Action {
    data object None : Action
    data class Pin(val bssid: String) : Action
    data object Release : Action
}

data class Decision(val action: Action, val state: LockState)

/** The band(s) the lock pins to. Everything else is only used in fallback. */
enum class TargetBand(val label: String) {
    FAST("5 GHz"),
    SLOW("2.4 GHz");

    fun matches(ap: AccessPoint) = if (this == FAST) ap.fast else !ap.fast
}

data class PolicyConfig(
    /** Which band to lock to. */
    val target: TargetBand = TargetBand.FAST,
    /** Below this a target-band AP counts as unusable. */
    val minRssi: Int = -80,
    /** Extra dB needed to re-lock after a fallback, so it doesn't bounce at the edge. */
    val relockMargin: Int = 5,
    /** Roam to another target-band AP only if it is this much stronger. */
    val hysteresisDb: Int = 8,
    /** How long a problem must last before falling back. */
    val graceMs: Long = 30_000,
    /** Minimum time spent in fallback before re-locking. */
    val relockCooldownMs: Long = 60_000,
)

object LockPolicy {

    /** Strongest usable AP on [target]. Never returns an AP on another band. */
    fun best(aps: List<AccessPoint>, minRssi: Int, target: TargetBand = TargetBand.FAST): AccessPoint? =
        aps.filter { target.matches(it) && it.rssi >= minRssi }.maxByOrNull { it.rssi }

    /**
     * @param aps recent scan results for this network's SSID only.
     * @param conn the current Wi-Fi connection (any SSID), or null.
     */
    fun decide(
        ssid: String,
        s: LockState,
        aps: List<AccessPoint>,
        conn: Connection?,
        now: Long,
        c: PolicyConfig = PolicyConfig(),
    ): Decision {
        val best = best(aps, c.minRssi, c.target)

        if (s.pinned == null) {
            val inFallback = s.fallbackSince != null
            val cooling = inFallback && now - s.fallbackSince!! < c.relockCooldownMs
            val margin = if (inFallback) c.relockMargin else 0
            val good = best?.takeIf { it.rssi >= c.minRssi + margin }
            return when {
                good != null && !cooling -> Decision(Action.Pin(good.bssid), LockState(pinned = good.bssid))
                !inFallback -> Decision(Action.Release, LockState(fallbackSince = now))
                else -> Decision(Action.None, s)
            }
        }

        val onPin = conn != null && conn.bssid.equals(s.pinned, ignoreCase = true)
        val pinnedAp = aps.find { it.bssid.equals(s.pinned, ignoreCase = true) }
        val pinnedRssi = if (onPin) conn!!.rssi else pinnedAp?.rssi

        if (best != null && !best.bssid.equals(s.pinned, ignoreCase = true) &&
            (pinnedRssi == null || best.rssi >= pinnedRssi + c.hysteresisDb)
        ) return Decision(Action.Pin(best.bssid), LockState(pinned = best.bssid))

        if (onPin && conn!!.rssi >= c.minRssi && conn.validated)
            return Decision(Action.None, s.copy(troubleSince = null, stuck = false))

        // Phone is on another network entirely: the user is elsewhere, nothing to fix.
        if (conn != null && conn.ssid != ssid)
            return Decision(Action.None, s.copy(troubleSince = null, stuck = false))

        // Same SSID, other AP, while the pinned one is fine: Android (or a saved network) hasn't
        // switched. Falling back would not help, so report it instead.
        if (conn != null && !onPin && pinnedAp != null && pinnedAp.rssi >= c.minRssi)
            return Decision(Action.None, s.copy(troubleSince = null, stuck = true))

        // Weak, no internet, not connected, or pinned AP gone: fall back after the grace period.
        val since = s.troubleSince ?: now
        return if (now - since >= c.graceMs) Decision(Action.Release, LockState(fallbackSince = now))
        else Decision(Action.None, s.copy(troubleSince = since, stuck = false))
    }
}

/** Short human status for a locked network; shared by the UI and the notification. */
fun statusLabel(lockOn: Boolean, s: LockState, conn: Connection?): String = when {
    !lockOn -> "Off"
    s.pinned != null && conn?.bssid.equals(s.pinned, ignoreCase = true) -> "Locked · ${bandOf(conn!!.freqMhz).label}"
    s.pinned != null && s.stuck -> "Locked · waiting for Android to switch"
    s.pinned != null -> "Locked · not connected"
    s.fallbackSince != null -> "Fallback · normal Wi-Fi"
    else -> "Starting"
}
