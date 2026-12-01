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
    OPENGL("opengl", "OpenGL", "opengl"),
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
        val (ok, out) = ShizukuProcessHelper.runCommandWithOutput("getprop $PROP")
        val raw = if (ok) out.trim() else ""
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
        var restarted = false
        if (restartSystemUi) {
            val now = SystemClock.elapsedRealtime()
            if (lastSystemUiRestart == 0L || now - lastSystemUiRestart >= SYSTEM_UI_RESTART_COOLDOWN_MS) {
                lastSystemUiRestart = now
                // SystemUI is restarted by the system immediately after being stopped.
                restarted = ShizukuProcessHelper.runCommand("am force-stop $SYSTEM_UI")
            }
        }
        return RendererApplyResult.Success(renderer, restarted)
    }

    /** Clears the override so Android falls back to its built-in default renderer. */
    fun resetToDefault(): Boolean {
        if (!ShizukuManager.isReady()) return false
        return ShizukuProcessHelper.runCommand("setprop $PROP ''")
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
