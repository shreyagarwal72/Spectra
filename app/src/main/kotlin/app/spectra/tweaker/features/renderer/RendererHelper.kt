// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.renderer

import android.os.SystemClock
import app.spectra.tweaker.data.AppPreferences
import app.spectra.tweaker.shizuku.ShizukuManager
import app.spectra.tweaker.shizuku.ShizukuProcessHelper
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first

/**
 * GPU rendering API switcher (Vulkan / OpenGL), ported from GAMA.
 *
 * The HWUI backend is selected through the `debug.hwui.renderer` system property. Setting it needs
 * shell privileges (Shizuku). The property is runtime-only, so it resets on reboot — the saved
 * choice is re-applied from [BootReceiver][app.spectra.tweaker.services.BootReceiver] when
 * "Restore on boot" is enabled and Shizuku is available.
 */
enum class GpuRenderer(val id: String, val label: String, val propValue: String) {
    VULKAN("vulkan", "Vulkan", "skiavk"),
    OPENGL("opengl", "OpenGL (SkiaGL)", "skiagl"),
    ;

    companion object {
        fun fromId(id: String?): GpuRenderer? = entries.firstOrNull { it.id == id }
    }
}

data class RendererSnapshot(
    /** Renderer reported by the property, or null when the property is unset (system default). */
    val active: GpuRenderer?,
    val rawProp: String,
)

sealed interface RendererApplyResult {
    data class Success(val renderer: GpuRenderer, val systemUiRestarted: Boolean) : RendererApplyResult
    data class Failure(val reason: String) : RendererApplyResult
}

object RendererHelper {
    private const val PROP = "debug.hwui.renderer"
    private const val SYSTEM_UI = "com.android.systemui"
    private const val SYSTEM_UI_RESTART_COOLDOWN_MS = 15_000L
    private const val BOOT_WAIT_MS = 90_000L
    private const val BOOT_POLL_MS = 2_000L

    @Volatile
    private var lastSystemUiRestart = 0L

    fun readSnapshot(): RendererSnapshot {
        val local = runCatching {
            val p = Runtime.getRuntime().exec(arrayOf("getprop", PROP))
            p.inputStream.bufferedReader().readText().trim()
        }.getOrNull().orEmpty()
        val raw = if (local.isNotEmpty()) local else {
            val (ok, out) = ShizukuProcessHelper.runCommandWithOutput("getprop $PROP")
            if (ok) out.trim() else ""
        }
        return RendererSnapshot(active = parse(raw), rawProp = raw)
    }

    internal fun parse(raw: String): GpuRenderer? = when {
        raw.contains("skiavk", ignoreCase = true) || raw.contains("vulkan", ignoreCase = true) -> GpuRenderer.VULKAN
        raw.contains("skiagl", ignoreCase = true) || raw.contains("opengl", ignoreCase = true) -> GpuRenderer.OPENGL
        else -> null
    }

    /**
     * Sets the renderer property, verifies it by reading it back and, when [restartSystemUi] is set,
     * soft-restarts SystemUI so status bar / shade / recents pick up the new backend. Apps already
     * running keep their old renderer until they are relaunched.
     */
    fun apply(renderer: GpuRenderer, restartSystemUi: Boolean): RendererApplyResult {
        if (!ShizukuManager.isReady()) {
            return RendererApplyResult.Failure("Shizuku is not running or permission is not granted")
        }
        // propValue comes from a fixed enum, so it is safe to interpolate into the shell command.
        val (ok, out) = ShizukuProcessHelper.runCommandWithOutput("setprop $PROP ${renderer.propValue}")
        if (!ok) {
            return RendererApplyResult.Failure(out.ifBlank { "setprop failed" })
        }
        val readBack = readSnapshot()
        if (readBack.active != renderer) {
            return RendererApplyResult.Failure(
                "Property reads back as '${readBack.rawProp.ifBlank { "unset" }}' after applying ${renderer.label}"
            )
        }
        val restarted = restartSystemUiIfRequested(restartSystemUi)
        return RendererApplyResult.Success(renderer, restarted)
    }

    private fun restartSystemUiIfRequested(restartSystemUi: Boolean): Boolean {
        if (!restartSystemUi) return false
        val now = SystemClock.elapsedRealtime()
        if (lastSystemUiRestart != 0L && now - lastSystemUiRestart < SYSTEM_UI_RESTART_COOLDOWN_MS) return false
        lastSystemUiRestart = now
        // SystemUI is restarted by the system immediately after being stopped.
        return ShizukuProcessHelper.runCommand("am force-stop $SYSTEM_UI")
    }

    /** Clears the override so Android falls back to its built-in default renderer. */
    fun resetToDefault(restartSystemUi: Boolean = false): Boolean {
        if (!ShizukuManager.isReady()) return false
        val ok = ShizukuProcessHelper.runCommand("setprop $PROP ''")
        if (ok) restartSystemUiIfRequested(restartSystemUi)
        return ok
    }

    /**
     * Gama-style running-app restart: force-stops third-party user apps (excluding Spectra and
     * SystemUI) so they relaunch with the newly selected HWUI renderer without a full reboot.
     */
    fun forceStopUserApps(ownPackage: String): Int {
        if (!ShizukuManager.isReady()) return 0
        val (ok, out) = ShizukuProcessHelper.runCommandWithOutput("pm list packages -3")
        if (!ok) return 0
        var count = 0
        out.lineSequence()
            .mapNotNull { it.removePrefix("package:").trim().takeIf(String::isNotEmpty) }
            .filter { it != ownPackage }
            .forEach { pkg ->
                if (app.spectra.tweaker.shizuku.ShellInputValidator.isValidPackageName(pkg) &&
                    ShizukuProcessHelper.runCommand("am force-stop ${app.spectra.tweaker.shizuku.ShellInputValidator.quote(pkg)}")
                ) count++
            }
        return count
    }

    suspend fun saveChoice(renderer: GpuRenderer) {
        AppPreferences.set(AppPreferences.RENDERER_DESIRED, renderer.id)
    }

    suspend fun clearChoice() {
        AppPreferences.set(AppPreferences.RENDERER_DESIRED, "")
    }

    /**
     * Called after boot. Waits (bounded) for Shizuku to come up, then re-applies the saved renderer.
     * SystemUI is not restarted here: the property is set early enough that freshly started
     * processes already use it.
     */
    suspend fun restoreOnBoot(): Boolean {
        val enabled = AppPreferences.get(AppPreferences.RENDERER_RESTORE_ON_BOOT, true).first()
        if (!enabled) return true
        val desired = GpuRenderer.fromId(AppPreferences.get(AppPreferences.RENDERER_DESIRED, "").first()) ?: return true

        var waited = 0L
        while (!ShizukuManager.isReady() && waited < BOOT_WAIT_MS) {
            delay(BOOT_POLL_MS)
            waited += BOOT_POLL_MS
        }
        if (!ShizukuManager.isReady()) return false
        if (readSnapshot().active == desired) return true
        return apply(desired, restartSystemUi = false) is RendererApplyResult.Success
    }
}
