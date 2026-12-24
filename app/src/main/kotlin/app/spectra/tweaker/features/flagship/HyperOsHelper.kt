// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.flagship

import app.spectra.tweaker.shizuku.ShizukuProcessHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

enum class HyperOsPhantomLimit(val value: String?, val label: String) {
    DEFAULT(null, "Default"),
    L128("128", "128"),
    L512("512", "512"),
    L1024("1024", "1024"),
    ;

    companion object {
        fun fromValue(raw: String?): HyperOsPhantomLimit {
            val v = raw?.trim().orEmpty()
            return entries.firstOrNull { it.value == v } ?: DEFAULT
        }
    }
}

enum class HyperOsVisualRelease(val value: String, val label: String) {
    OFF("0", "Off"),
    HYPEROS_2("3", "HyperOS 2"),
    HYPEROS_3("4", "HyperOS 3"),
    ;

    companion object {
        fun fromValue(raw: String?): HyperOsVisualRelease =
            entries.firstOrNull { it.value == raw?.trim() } ?: OFF
    }
}

enum class HyperOsPreset(
    val label: String,
    val cpuLevel: Int,
    val gpuLevel: Int,
    val phantomLimit: HyperOsPhantomLimit,
    val force120Hz: Boolean,
    val restrictPowerKeeper: Boolean,
    val optimizeDoze: Boolean?,
    val restrictGms: Boolean?,
    val freezeTelemetry: Boolean,
) {
    MAX_PERF("Max Perf", 6, 6, HyperOsPhantomLimit.L512, true, true, null, null, true),
    BALANCED("Balanced", 3, 3, HyperOsPhantomLimit.L128, false, false, null, null, true),
    GAMING("Gaming", 6, 6, HyperOsPhantomLimit.L1024, true, true, null, null, true),
    BATTERY("Battery", 0, 0, HyperOsPhantomLimit.DEFAULT, false, false, true, true, true),
    STOCK("Stock", 0, 0, HyperOsPhantomLimit.DEFAULT, false, false, false, false, false),
}

data class HyperOsState(
    val cpuLevel: Int = 0,
    val gpuLevel: Int = 0,
    val phantomLimit: HyperOsPhantomLimit = HyperOsPhantomLimit.DEFAULT,
    val visualRelease: HyperOsVisualRelease = HyperOsVisualRelease.OFF,
    val powerKeeperRestricted: Boolean = false,
    val dozeOptimized: Boolean = false,
    val gmsRestricted: Boolean = false,
    val telemetryFrozen: Boolean = false,
)

/**
 * HyperOS tuning backend modeled on Enki013/hyperosunfcker.
 * Runs Shizuku shell commands with read-back verification where possible.
 */
object HyperOsHelper {

    const val CPU_LEVEL_PROP = "persist.sys.computility.cpulevel"
    const val GPU_LEVEL_PROP = "persist.sys.computility.gpulevel"
    const val VISUAL_RELEASE_PROP = "persist.sys.advanced_visual_release"
    private const val POWERKEEPER_PKG = "com.miui.powerkeeper"
    private val DOZE_PACKAGES = listOf("com.facebook.services", "com.facebook.appmanager")
    private val GMS_PACKAGES = listOf("com.google.android.gms", "com.google.android.gsf")
    private val TELEMETRY_PACKAGES = listOf("com.miui.msa.global", "com.miui.daemon")
    private val POWERKEEPER_OPS = listOf("WRITE_SETTINGS", "GET_USAGE_STATS", "RUN_IN_BACKGROUND")

    @Volatile var lastError: String? = null

    suspend fun readState(): HyperOsState = withContext(Dispatchers.IO) {
        val cpu = readProp(CPU_LEVEL_PROP).toIntOrNull()?.coerceIn(0, 6) ?: 0
        val gpu = readProp(GPU_LEVEL_PROP).toIntOrNull()?.coerceIn(0, 6) ?: 0
        val phantom = HyperOsPhantomLimit.fromValue(
            ShizukuProcessHelper.runCommandWithOutput("device_config get activity_manager max_phantom_processes").second,
        )
        val visual = HyperOsVisualRelease.fromValue(readProp(VISUAL_RELEASE_PROP))
        val pkOut = ShizukuProcessHelper.runCommandWithOutput("appops get $POWERKEEPER_PKG RUN_IN_BACKGROUND").second
        val pkRestricted = pkOut.contains("ignore", ignoreCase = true) || pkOut.contains("deny", ignoreCase = true)
        val wlOut = ShizukuProcessHelper.runCommandWithOutput("cmd deviceidle whitelist").second
        val dozeOpt = DOZE_PACKAGES.none { wlOut.contains(",$it,") }
        val gmsBucket = ShizukuProcessHelper.runCommandWithOutput("am get-standby-bucket com.google.android.gms").second.trim()
        val gmsRestr = gmsBucket == "40" && !wlOut.contains(",com.google.android.gms,")
        val disabledOut = ShizukuProcessHelper.runCommandWithOutput("pm list packages -d").second
        val installedOut = ShizukuProcessHelper.runCommandWithOutput("pm list packages --user 0").second
        val frozen = TELEMETRY_PACKAGES.all { pkg ->
            disabledOut.contains("package:$pkg") || !installedOut.contains("package:$pkg")
        }
        HyperOsState(cpu, gpu, phantom, visual, pkRestricted, dozeOpt, gmsRestr, frozen)
    }

    private fun readProp(prop: String): String =
        ShizukuProcessHelper.runCommandWithOutput("getprop $prop").second.trim()

    suspend fun setComputilityLevel(prop: String, level: Int): Boolean = withContext(Dispatchers.IO) {
        lastError = null
        val clamped = level.coerceIn(0, 6)
        val value = if (clamped == 0) "" else clamped.toString()
        // Try Xiaomi MQSNative service call first, fall back to setprop
        ShizukuProcessHelper.runCommand("service call miui.mqsas.IMQSNative 21 i32 1 s16 \"$prop\" s16 \"$value\" s16 \"\"")
        if (readProp(prop) == value || (clamped == 0 && readProp(prop).isEmpty())) return@withContext true
        ShizukuProcessHelper.runCommand("setprop $prop '$value'")
        val after = readProp(prop)
        val ok = after == value || (clamped == 0 && after.isEmpty())
        if (!ok) {
            lastError = "$prop ignored by system (HyperOS 3.1+ blocks persist.sys.* without root)."
        }
        ok
    }

    suspend fun setPhantomLimit(limit: HyperOsPhantomLimit): Boolean = withContext(Dispatchers.IO) {
        lastError = null
        val cmd = if (limit.value == null) {
            "device_config delete activity_manager max_phantom_processes"
        } else {
            "device_config put activity_manager max_phantom_processes ${limit.value}"
        }
        ShizukuProcessHelper.runCommand(cmd)
    }

    suspend fun setVisualRelease(release: HyperOsVisualRelease): Boolean = withContext(Dispatchers.IO) {
        lastError = null
        val value = if (release == HyperOsVisualRelease.OFF) "" else release.value
        ShizukuProcessHelper.runCommand("service call miui.mqsas.IMQSNative 21 i32 1 s16 \"$VISUAL_RELEASE_PROP\" s16 \"$value\" s16 \"\"")
        if (readProp(VISUAL_RELEASE_PROP) == value || (release == HyperOsVisualRelease.OFF && readProp(VISUAL_RELEASE_PROP).isEmpty())) {
            return@withContext true
        }
        val ok = ShizukuProcessHelper.runCommand("setprop $VISUAL_RELEASE_PROP '$value'")
        if (!ok) lastError = "Failed to set $VISUAL_RELEASE_PROP (may require root)."
        ok
    }

    suspend fun setPowerKeeperRestricted(restrict: Boolean): Boolean = withContext(Dispatchers.IO) {
        val mode = if (restrict) "ignore" else "allow"
        POWERKEEPER_OPS.all { op ->
            ShizukuProcessHelper.runCommand("appops set $POWERKEEPER_PKG $op $mode")
        }
    }

    suspend fun setDozeOptimized(optimize: Boolean): Boolean = withContext(Dispatchers.IO) {
        val sign = if (optimize) "-" else "+"
        DOZE_PACKAGES.forEach { pkg ->
            ShizukuProcessHelper.runCommand("cmd deviceidle whitelist $sign$pkg")
        }
        val wlOut = ShizukuProcessHelper.runCommandWithOutput("cmd deviceidle whitelist").second
        if (optimize) DOZE_PACKAGES.none { wlOut.contains(",$it,") } else true
    }

    suspend fun setGmsRestricted(restrict: Boolean): Boolean = withContext(Dispatchers.IO) {
        val bucket = if (restrict) "40" else "active"
        val sign = if (restrict) "-" else "+"
        GMS_PACKAGES.forEach { pkg ->
            ShizukuProcessHelper.runCommand("am set-standby-bucket $pkg $bucket")
            ShizukuProcessHelper.runCommand("cmd deviceidle whitelist $sign$pkg")
        }
        true
    }

    suspend fun setTelemetryFrozen(freeze: Boolean): Boolean = withContext(Dispatchers.IO) {
        var ok = true
        for (pkg in TELEMETRY_PACKAGES) {
            if (freeze) {
                val disabled = ShizukuProcessHelper.runCommand("pm disable-user --user 0 $pkg")
                if (!disabled) {
                    ok = ShizukuProcessHelper.runCommand("pm uninstall -k --user 0 $pkg") && ok
                }
            } else {
                ShizukuProcessHelper.runCommand("pm install-existing --user 0 $pkg")
                ok = ShizukuProcessHelper.runCommand("pm enable --user 0 $pkg") && ok
            }
        }
        ok
    }

    suspend fun openHiddenPerformanceMenu(): Boolean = withContext(Dispatchers.IO) {
        ShizukuProcessHelper.runCommand("am start -n com.android.settings/.fuelgauge.PowerModeSettings")
    }

    suspend fun applyPreset(preset: HyperOsPreset): String = withContext(Dispatchers.IO) {
        val cpuOk = setComputilityLevel(CPU_LEVEL_PROP, preset.cpuLevel)
        val gpuOk = setComputilityLevel(GPU_LEVEL_PROP, preset.gpuLevel)
        setPhantomLimit(preset.phantomLimit)
        FlagshipUnlocksHelper.allTweaks.firstOrNull { it.id == "xiaomi_120hz" }?.let {
            FlagshipUnlocksHelper.applyTweak(it, preset.force120Hz)
        }
        setPowerKeeperRestricted(preset.restrictPowerKeeper)
        preset.optimizeDoze?.let { setDozeOptimized(it) }
        preset.restrictGms?.let { setGmsRestricted(it) }
        setTelemetryFrozen(preset.freezeTelemetry)
        if (!cpuOk || !gpuOk) {
            "${preset.label} applied (CPU/GPU levels skipped — blocked on this build)"
        } else {
            "${preset.label} preset applied"
        }
    }
}
