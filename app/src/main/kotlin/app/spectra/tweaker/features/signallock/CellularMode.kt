// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.signallock

import android.telephony.SubscriptionManager
import app.spectra.tweaker.shizuku.ShizukuManager
import rikka.shizuku.Shizuku

/** Allowed network types as the binary mask `cmd phone` expects (bit = network type - 1; LTE 13, LTE_CA 19, NR 20). */
enum class CellularMode(val label: String, val mask: String) {
    NR_ONLY("5G SA only", "10000000000000000000"),
    LTE_ONLY("4G only", "01000001000000000000"),
    AUTO("Auto", "11111111111111111111"),
}

data class CellularResult(val ok: Boolean, val output: String)

object CellularController {
    /** Applies to the default data SIM, then reads it back. Blocking; call off the main thread. */
    fun apply(mode: CellularMode): CellularResult {
        val set = run("set-allowed-network-types-for-users", mode.mask)
            ?: return CellularResult(false, "Shizuku command could not run")
        if (set.first != 0) return CellularResult(false, set.second)
        val get = run("get-allowed-network-types-for-users")
            ?: return CellularResult(false, "Could not read the mode back")
        return CellularResult(get.first == 0 && parse(get.second) == mode.mask.toLong(2), get.second)
    }

    /** The mode the modem currently allows, or null if unknown or not one of ours. */
    fun current(): CellularMode? {
        val (code, out) = run("get-allowed-network-types-for-users") ?: return null
        if (code != 0) return null
        val value = parse(out) ?: return null
        return CellularMode.entries.find { it.mask.toLong(2) == value }
    }

    private fun parse(output: String): Long? =
        Regex("^[01]{1,40}$").find(output.trim())?.value?.toLong(2)

    private fun run(action: String, vararg extra: String): Pair<Int, String>? {
        if (!ShizukuManager.isReady()) return null
        val sub = SubscriptionManager.getDefaultDataSubscriptionId()
        val slot = SubscriptionManager.getSlotIndex(sub).coerceAtLeast(0)
        return runCatching {
            val m = Shizuku::class.java.getDeclaredMethod(
                "newProcess", Array<String>::class.java, Array<String>::class.java, String::class.java,
            ).apply { isAccessible = true }
            val cmd = arrayOf("cmd", "phone", action, "-s", slot.toString(), *extra)
            val p = m.invoke(null, cmd, null, null) as Process
            val out = p.inputStream.bufferedReader().readText() + p.errorStream.bufferedReader().readText()
            p.waitFor() to out.trim()
        }.getOrNull()
    }
}
