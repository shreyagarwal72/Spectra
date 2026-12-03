// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.signallock

import android.telephony.SubscriptionManager
import app.spectra.tweaker.shizuku.ShizukuManager
import rikka.shizuku.Shizuku

/** Allowed network types as the binary mask `cmd phone` expects (bit = network type - 1; LTE 13, LTE_CA 19, NR 20). */
enum class CellularMode(val label: String, val mask: String) {
    NR_ONLY("5G only", "10000000000000000000"),
    LTE_ONLY("4G only", "01000001000000000000"),
    AUTO("Auto", "11111111111111111111"),
}

object CellularController {
    /** Applies to the default data SIM. Blocking; call off the main thread. */
    fun apply(mode: CellularMode): Boolean {
        if (!ShizukuManager.isReady()) return false
        val sub = SubscriptionManager.getDefaultDataSubscriptionId()
        val slot = SubscriptionManager.getSlotIndex(sub).coerceAtLeast(0)
        return runCatching {
            val m = Shizuku::class.java.getDeclaredMethod(
                "newProcess", Array<String>::class.java, Array<String>::class.java, String::class.java,
            ).apply { isAccessible = true }
            val cmd = arrayOf("cmd", "phone", "set-allowed-network-types-for-users", "-s", slot.toString(), mode.mask)
            val p = m.invoke(null, cmd, null, null) as Process
            val out = p.inputStream.bufferedReader().readText() + p.errorStream.bufferedReader().readText()
            p.waitFor() == 0 && !out.contains("fail", true) && !out.contains("exception", true) && !out.contains("unknown", true)
        }.getOrDefault(false)
    }
}
