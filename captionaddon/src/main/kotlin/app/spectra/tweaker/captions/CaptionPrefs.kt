// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.captions

import android.content.Context
import android.content.SharedPreferences

/** Where the floating caption box sits. CUSTOM = wherever the user last dragged it. */
enum class CaptionAnchor(val label: String) { TOP("Top"), CENTER("Middle"), BOTTOM("Bottom"), CUSTOM("Custom") }

/**
 * Overlay settings shared by the setup screen and [LiveCaptionService]. The service listens for
 * changes, so edits made while captions are running apply instantly (position remapping included).
 */
object CaptionPrefs {
    const val FILE = "caption_prefs"
    const val KEY_TEXT_SP = "text_sp"
    const val KEY_ANCHOR = "anchor"
    const val KEY_OFFSET_X = "offset_x_dp"
    const val KEY_OFFSET_Y = "offset_y_dp"
    const val KEY_WIDTH = "width_pct"
    const val KEY_OPACITY = "bg_opacity"
    const val KEY_MAX_LINES = "max_lines"
    const val KEY_LOCKED = "locked"
    const val KEY_SHOW_CLOSE = "show_close"
    const val KEY_SNAP = "snap_edges"
    private const val LEGACY_TEXT_SIZE = "text_size"

    const val DEFAULT_OFFSET_Y = 120
    const val SNAP_DP = 48

    fun prefs(context: Context): SharedPreferences =
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    fun textSp(p: SharedPreferences): Float {
        if (p.contains(KEY_TEXT_SP)) return p.getFloat(KEY_TEXT_SP, 16f)
        // Migrate the old Small / Medium / Large choice.
        return when (p.getInt(LEGACY_TEXT_SIZE, 1)) { 0 -> 14f; 2 -> 20f; else -> 16f }
    }

    fun anchor(p: SharedPreferences): CaptionAnchor =
        runCatching { CaptionAnchor.valueOf(p.getString(KEY_ANCHOR, null) ?: "BOTTOM") }.getOrDefault(CaptionAnchor.BOTTOM)

    fun offsetX(p: SharedPreferences) = p.getInt(KEY_OFFSET_X, 0)
    fun offsetY(p: SharedPreferences) = p.getInt(KEY_OFFSET_Y, DEFAULT_OFFSET_Y)
    fun widthPct(p: SharedPreferences) = p.getInt(KEY_WIDTH, 92).coerceIn(40, 100)
    fun opacity(p: SharedPreferences) = p.getFloat(KEY_OPACITY, 0.88f).coerceIn(0.2f, 1f)
    fun maxLines(p: SharedPreferences) = p.getInt(KEY_MAX_LINES, 3).coerceIn(1, 6)
    fun locked(p: SharedPreferences) = p.getBoolean(KEY_LOCKED, false)
    fun showClose(p: SharedPreferences) = p.getBoolean(KEY_SHOW_CLOSE, true)
    fun snap(p: SharedPreferences) = p.getBoolean(KEY_SNAP, true)

    /** Puts a preset back to its default spot and clears any dragged offset. */
    fun applyPreset(p: SharedPreferences, anchor: CaptionAnchor) {
        p.edit()
            .putString(KEY_ANCHOR, anchor.name)
            .putInt(KEY_OFFSET_X, 0)
            .putInt(KEY_OFFSET_Y, if (anchor == CaptionAnchor.CENTER) 0 else DEFAULT_OFFSET_Y)
            .apply()
    }

    fun resetLayout(p: SharedPreferences) {
        p.edit()
            .remove(KEY_WIDTH).remove(KEY_OPACITY).remove(KEY_MAX_LINES)
            .remove(KEY_TEXT_SP).remove(KEY_LOCKED).remove(KEY_SHOW_CLOSE).remove(KEY_SNAP)
            .apply()
        applyPreset(p, CaptionAnchor.BOTTOM)
    }
}
