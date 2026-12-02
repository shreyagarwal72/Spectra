// SPDX-License-Identifier: GPL-3.0-or-later
// Theming approach adapted from ColorBlendr (c) Mahmud0808 / DrDisagree, GPL-3.0,
// https://github.com/Mahmud0808/ColorBlendr
package app.spectra.tweaker.features.chromatica

import android.app.WallpaperManager
import android.content.Context
import android.graphics.Color
import android.os.Build
import app.spectra.tweaker.data.AppPreferences
import app.spectra.tweaker.shizuku.ShizukuManager
import app.spectra.tweaker.shizuku.ShizukuProcessHelper
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import org.json.JSONObject
import rikka.shizuku.Shizuku

sealed interface ChromaResult {
    data object Success : ChromaResult
    data class Failure(val reason: String) : ChromaResult
}

object ChromaticaHelper {
    private const val SETTING = "theme_customization_overlay_packages"
    private const val K_STYLE = "android.theme.customization.theme_style"
    private const val K_SOURCE = "android.theme.customization.color_source"
    private const val K_PALETTE = "android.theme.customization.system_palette"
    private const val K_ACCENT = "android.theme.customization.accent_color"
    private const val K_BOTH = "android.theme.customization.color_both"
    private const val K_TS = "_applied_timestamp"
    private const val OVERLAY_PREFIX = "spectra_chromatica_"
    private const val BOOT_WAIT_MS = 90_000L

    /** Shizuku is running as uid 0 (root shell or Sui). */
    fun isRootBackend(): Boolean = try {
        ShizukuManager.isReady() && Shizuku.getUid() == 0
    } catch (_: Exception) { false }

    fun wallpaperSeed(context: Context, index: Int): Int? = try {
        val c = WallpaperManager.getInstance(context).getWallpaperColors(WallpaperManager.FLAG_SYSTEM)
        val list = listOfNotNull(c?.primaryColor, c?.secondaryColor, c?.tertiaryColor)
        list.getOrNull(index)?.toArgb() ?: list.firstOrNull()?.toArgb()
    } catch (_: Exception) { null }

    private fun hex(c: Int) = "%06X".format(c and 0xFFFFFF)
    private fun q(s: String) = "'" + s.replace("'", "'\\''") + "'"

    private fun readSetting(): JSONObject {
        val (ok, out) = ShizukuProcessHelper.runCommandWithOutput("settings get secure $SETTING")
        val t = out.trim()
        if (!ok || t.isEmpty() || t == "null") return JSONObject()
        return runCatching { JSONObject(t) }.getOrDefault(JSONObject())
    }

    private fun writeSetting(o: JSONObject): ChromaResult {
        val (ok, out) = ShizukuProcessHelper.runCommandWithOutput("settings put secure $SETTING ${q(o.toString())}")
        return if (ok) ChromaResult.Success else ChromaResult.Failure(out.ifBlank { "settings put failed" })
    }

    fun apply(context: Context, cfg: ChromaConfig): ChromaResult {
        if (!ShizukuManager.isReady()) return ChromaResult.Failure("Shizuku is not running or permission is not granted")
        var c = cfg
        val root = isRootBackend()
        if (c.mode == ChromaMode.ROOT && !root) {
            return ChromaResult.Failure("Root mode needs Shizuku running as root (or Sui)")
        }
        val seed = if (c.source == ChromaSource.WALLPAPER) wallpaperSeed(context, c.wallpaperIndex) ?: c.seedColor else c.seedColor
        c = c.copy(seedColor = seed)
        val style = if (c.style.supported) c.style else ChromaStyle.TONAL_SPOT

        val json = readSetting().apply {
            put(K_SOURCE, "preset")
            put(K_STYLE, style.id)
            put(K_PALETTE, hex(seed))
            if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.S_V2) put(K_ACCENT, hex(seed))
            put(K_BOTH, "0")
            put(K_TS, System.currentTimeMillis())
        }
        val r = writeSetting(json)
        if (r is ChromaResult.Failure) return r

        if (c.mode == ChromaMode.ROOT) {
            if (c.hasRootTuning) applyOverlays(c) else clearOverlays()
        } else {
            clearOverlays()
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE && c.contrast > 0f) {
            ShizukuProcessHelper.runCommand("cmd uimode set-contrast ${"%.2f".format(java.util.Locale.US, c.contrast)}")
        }
        return ChromaResult.Success
    }

    // ---- root-only palette tuning through fabricated overlays (`cmd overlay fabricate`) ----

    private fun tone(seed: Int, sat: Int, toneShift: Int, t: Int): Int {
        val hsv = FloatArray(3)
        Color.colorToHSV(seed, hsv)
        hsv[1] = (hsv[1] * sat / 100f).coerceIn(0f, 1f)
        hsv[2] = ((t + toneShift) / 100f).coerceIn(0f, 1f)
        return Color.HSVToColor(hsv)
    }

    private fun applyOverlays(c: ChromaConfig) {
        val stops = mapOf(10 to 99, 50 to 95, 100 to 90, 200 to 80, 300 to 70, 400 to 60, 500 to 50,
            600 to 40, 700 to 30, 800 to 20, 900 to 10, 1000 to 0)
        val name = OVERLAY_PREFIX + "palette"
        // `fabricate` replaces the overlay each call, so register once with all entries via a single shell line
        val joined = buildFabricate(name, c, stops)
        ShizukuProcessHelper.runCommand(joined)
        ShizukuProcessHelper.runCommand("cmd overlay enable --user current com.android.shell:$name")
    }

    private fun buildFabricate(name: String, c: ChromaConfig, stops: Map<Int, Int>): String {
        val sb = StringBuilder("cmd overlay fabricate --target android --name $name")
        for ((shade, t) in stops) {
            for (a in 1..3) sb.append(" android:color/system_accent${a}_$shade 0x1c ").append("0xFF" + hex(tone(c.seedColor, c.accentSaturation, 0, t)))
            for (n in 1..2) {
                val sat = ((c.backgroundSaturation * if (n == 1) 8 else 16) / 100).coerceAtMost(100)
                val shift = if (c.pitchBlack && shade >= 900) -100 else if (shade >= 800) c.backgroundLightness else 0
                sb.append(" android:color/system_neutral${n}_$shade 0x1c ").append("0xFF" + hex(tone(c.seedColor, sat, shift, t)))
            }
        }
        return sb.toString()
    }

    private fun clearOverlays() {
        ShizukuProcessHelper.runCommand("cmd overlay disable --user current com.android.shell:${OVERLAY_PREFIX}palette")
    }

    /** Remove Chromatica's changes and hand colours back to the wallpaper. */
    fun reset(): ChromaResult {
        if (!ShizukuManager.isReady()) return ChromaResult.Failure("Shizuku is not running or permission is not granted")
        clearOverlays()
        val o = readSetting().apply {
            remove(K_STYLE); remove(K_PALETTE); remove(K_ACCENT)
            put(K_BOTH, "0"); put(K_SOURCE, "home_wallpaper"); put(K_TS, System.currentTimeMillis())
        }
        return writeSetting(o)
    }

    suspend fun load(): ChromaConfig = ChromaConfig.fromJson(AppPreferences.get(AppPreferences.CHROMA_CONFIG_JSON, "").first())
    suspend fun save(c: ChromaConfig, enabled: Boolean) {
        AppPreferences.set(AppPreferences.CHROMA_CONFIG_JSON, c.toJson())
        AppPreferences.set(AppPreferences.CHROMA_ENABLED, enabled)
    }

    /** After boot: wait (bounded) for Shizuku, then re-apply the saved theme. */
    suspend fun restoreOnBoot(context: Context): Boolean {
        if (!AppPreferences.get(AppPreferences.CHROMA_ENABLED, false).first()) return true
        if (!AppPreferences.get(AppPreferences.CHROMA_RESTORE_ON_BOOT, true).first()) return true
        var waited = 0L
        while (!ShizukuManager.isReady() && waited < BOOT_WAIT_MS) { delay(2_000); waited += 2_000 }
        if (!ShizukuManager.isReady()) return false
        return apply(context, load()) is ChromaResult.Success
    }
}
