// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.flagship

import app.spectra.tweaker.shizuku.ShizukuProcessHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.math.BigInteger

data class NothingFeature(
    val id: String,
    val title: String,
    val description: String,
    val flagName: String,
    val bit: Int,
)

/**
 * Nothing OS feature-flag helper modeled on GHOSTxASR/Nothing-tweaks.
 *
 * Reads/tracks override bits in `persist.sys.config.custom` (applied by
 * NothingProxy's `content://com.nothing.proxy.onlineconfig.provider/magic`
 * provider and read by zygote on reboot).
 */
object NothingOsHelper {

    const val OVERRIDE_PROP = "persist.sys.config.custom"
    const val PROXY_PROVIDER = "content://com.nothing.proxy.onlineconfig.provider/magic"

    val features: List<NothingFeature> = listOf(
        NothingFeature(
            id = "essential_voice",
            title = "Essential Voice",
            description = "AI dictation via the Essential Key and keyboard voice button (NTF_ESSENTIAL_VOICE). Reboot required.",
            flagName = "NTF_ESSENTIAL_VOICE",
            bit = 153,
        ),
        NothingFeature(
            id = "blur_lite",
            title = "Blur Lite",
            description = "Lightweight SystemUI blur flag from Phone (4a) (NTF_SUPPORT_BACKGROUND_BLUR_LITE). Reboot required.",
            flagName = "NTF_SUPPORT_BACKGROUND_BLUR_LITE",
            bit = 150,
        ),
    )

    @Volatile var lastError: String? = null

    suspend fun readOverrideMask(): BigInteger = withContext(Dispatchers.IO) {
        val raw = ShizukuProcessHelper.runCommandWithOutput("getprop $OVERRIDE_PROP")
            .second
            .replace("0x", "")
            .replace("L", "")
            .trim()
        if (raw.isEmpty()) BigInteger.ZERO else runCatching { BigInteger(raw, 16) }.getOrDefault(BigInteger.ZERO)
    }

    suspend fun readFeatureStates(): Map<String, Boolean> = withContext(Dispatchers.IO) {
        val mask = readOverrideMask()
        features.associate { it.id to mask.testBit(it.bit) }
    }

    suspend fun isProxyAvailable(): Boolean = withContext(Dispatchers.IO) {
        val (ok, out) = ShizukuProcessHelper.runCommandWithOutput("pm path com.nothing.proxy")
        ok && out.trim().startsWith("package:")
    }

    /**
     * Requests a reboot via Shizuku so zygote picks up updated `persist.sys.config.custom` bits.
     */
    suspend fun rebootDevice(): Boolean = withContext(Dispatchers.IO) {
        ShizukuProcessHelper.runCommand("reboot")
    }
}
