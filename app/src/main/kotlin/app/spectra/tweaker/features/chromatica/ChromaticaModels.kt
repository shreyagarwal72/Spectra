// SPDX-License-Identifier: GPL-3.0-or-later
// Chromatica: system Monet theming for Spectra.
// Theming approach (secure-setting Monet JSON + fabricated overlays) adapted from ColorBlendr,
// Copyright (C) Mahmud0808 (DrDisagree), GPL-3.0, https://github.com/Mahmud0808/ColorBlendr
package app.spectra.tweaker.features.chromatica

import android.os.Build
import org.json.JSONObject

/**
 * Monet styles understood by SystemUI's ThemeOverlayController (`android.theme.customization.theme_style`).
 * [minSdk] is the first Android release whose SystemUI accepts the style through the secure setting.
 */
enum class ChromaStyle(val id: String, val label: String, val description: String, val minSdk: Int) {
    TONAL_SPOT("TONAL_SPOT", "Tonal Spot", "Default Android look, calm and balanced", Build.VERSION_CODES.S),
    VIBRANT("VIBRANT", "Vibrant", "Punchier, more saturated accents", Build.VERSION_CODES.TIRAMISU),
    EXPRESSIVE("EXPRESSIVE", "Expressive", "Playful, hue-shifted secondary colours", Build.VERSION_CODES.TIRAMISU),
    SPRITZ("SPRITZ", "Spritz", "Soft, almost greyscale with a hint of colour", Build.VERSION_CODES.TIRAMISU),
    RAINBOW("RAINBOW", "Rainbow", "Colourful accents on neutral backgrounds", Build.VERSION_CODES.TIRAMISU),
    FRUIT_SALAD("FRUIT_SALAD", "Fruit Salad", "Bold, hue-rotated mix of colours", Build.VERSION_CODES.TIRAMISU),
    CONTENT("CONTENT", "Content", "Stays faithful to the source colour", Build.VERSION_CODES.TIRAMISU),
    FIDELITY("FIDELITY", "Fidelity", "Exact source colour as primary", Build.VERSION_CODES.UPSIDE_DOWN_CAKE),
    MONOCHROMATIC("MONOCHROMATIC", "Monochrome", "Pure greyscale system", Build.VERSION_CODES.UPSIDE_DOWN_CAKE),
    ;

    val supported: Boolean get() = Build.VERSION.SDK_INT >= minSdk

    companion object {
        fun fromId(id: String?): ChromaStyle = entries.firstOrNull { it.id == id } ?: TONAL_SPOT
        fun available(): List<ChromaStyle> = entries.filter { it.supported }
    }
}

/** Where the seed colour comes from. */
enum class ChromaSource(val id: String, val label: String) {
    WALLPAPER("wallpaper", "Wallpaper"),
    CUSTOM("custom", "Custom"),
    ;

    companion object {
        fun fromId(id: String?): ChromaSource = entries.firstOrNull { it.id == id } ?: WALLPAPER
    }
}

/** How colours get applied. ROOT needs Shizuku running as root (or Sui). */
enum class ChromaMode(val id: String, val label: String) {
    NON_ROOT("non_root", "Non-root"),
    ROOT("root", "Root"),
    ;

    companion object {
        fun fromId(id: String?): ChromaMode = entries.firstOrNull { it.id == id } ?: NON_ROOT
    }
}

/**
 * Everything the user configured. Persisted as one JSON blob so boot restore can rebuild the exact theme.
 * Percentages are 0..200 (100 = unchanged); lightness is a tone offset in -20..20.
 */
data class ChromaConfig(
    val mode: ChromaMode = ChromaMode.NON_ROOT,
    val source: ChromaSource = ChromaSource.WALLPAPER,
    val wallpaperIndex: Int = 0,
    val seedColor: Int = 0xFF1E88E5.toInt(),
    val style: ChromaStyle = ChromaStyle.TONAL_SPOT,
    val contrast: Float = 0f,
    // Root-only palette tuning
    val accentSaturation: Int = 100,
    val backgroundSaturation: Int = 100,
    val backgroundLightness: Int = 0,
    val pitchBlack: Boolean = false,
    val tintlessText: Boolean = false,
    val accurateShades: Boolean = true,
) {
    val hasRootTuning: Boolean
        get() = accentSaturation != 100 || backgroundSaturation != 100 || backgroundLightness != 0 ||
            pitchBlack || tintlessText

    fun toJson(): String = JSONObject().apply {
        put("mode", mode.id)
        put("source", source.id)
        put("wallpaperIndex", wallpaperIndex)
        put("seedColor", seedColor)
        put("style", style.id)
        put("contrast", contrast.toDouble())
        put("accentSaturation", accentSaturation)
        put("backgroundSaturation", backgroundSaturation)
        put("backgroundLightness", backgroundLightness)
        put("pitchBlack", pitchBlack)
        put("tintlessText", tintlessText)
        put("accurateShades", accurateShades)
    }.toString()

    companion object {
        fun fromJson(raw: String?): ChromaConfig {
            if (raw.isNullOrBlank()) return ChromaConfig()
            return runCatching {
                val o = JSONObject(raw)
                val d = ChromaConfig()
                ChromaConfig(
                    mode = ChromaMode.fromId(o.optString("mode")),
                    source = ChromaSource.fromId(o.optString("source")),
                    wallpaperIndex = o.optInt("wallpaperIndex", 0).coerceIn(0, 3),
                    seedColor = o.optInt("seedColor", d.seedColor),
                    style = ChromaStyle.fromId(o.optString("style")),
                    contrast = o.optDouble("contrast", 0.0).toFloat().coerceIn(0f, 1f),
                    accentSaturation = o.optInt("accentSaturation", 100).coerceIn(0, 200),
                    backgroundSaturation = o.optInt("backgroundSaturation", 100).coerceIn(0, 200),
                    backgroundLightness = o.optInt("backgroundLightness", 0).coerceIn(-20, 20),
                    pitchBlack = o.optBoolean("pitchBlack", false),
                    tintlessText = o.optBoolean("tintlessText", false),
                    accurateShades = o.optBoolean("accurateShades", true),
                )
            }.getOrDefault(ChromaConfig())
        }
    }
}

/** Curated seed presets shown as swatches. */
val CHROMA_PRESETS: List<Pair<String, Int>> = listOf(
    "Ocean" to 0xFF1E88E5.toInt(),
    "Teal" to 0xFF00897B.toInt(),
    "Forest" to 0xFF2E7D32.toInt(),
    "Lime" to 0xFF9E9D24.toInt(),
    "Amber" to 0xFFFFB300.toInt(),
    "Sunset" to 0xFFF4511E.toInt(),
    "Crimson" to 0xFFD32F2F.toInt(),
    "Rose" to 0xFFD81B60.toInt(),
    "Grape" to 0xFF8E24AA.toInt(),
    "Indigo" to 0xFF3949AB.toInt(),
    "Slate" to 0xFF546E7A.toInt(),
    "Mocha" to 0xFF6D4C41.toInt(),
)
