// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.ai

import app.spectra.tweaker.shizuku.ShellInputValidator

/** Pure helpers for the screen tools: UI-dump parsing, foreground detection, image sizing, input commands, redaction. */
object AiScreenFormat {
    class UiDump(val foreground: String?, val lines: List<String>, val total: Int, val truncated: Boolean)

    private val NODE = Regex("<node\\b([^>]*)>")
    private val ATTR = Regex("([A-Za-z][A-Za-z0-9_-]*)=\"([^\"]*)\"")
    private val BOUNDS = Regex("\\[(-?\\d+),(-?\\d+)]\\[(-?\\d+),(-?\\d+)]")

    private fun unescape(s: String): String {
        var out = s.replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"").replace("&apos;", "'")
        out = Regex("&#(x?[0-9A-Fa-f]+);").replace(out) { m ->
            val v = m.groupValues[1]
            val cp = if (v.startsWith("x")) v.drop(1).toIntOrNull(16) else v.toIntOrNull()
            if (cp == null || cp < 0 || cp > 0x10FFFF) "" else String(Character.toChars(cp))
        }
        return out.replace("&amp;", "&")
    }

    private fun clean(s: String, max: Int): String =
        s.map { if (it.isISOControl()) ' ' else it }.joinToString("").replace(Regex("\\s+"), " ").trim().take(max)

    /**
     * Parses a `uiautomator dump` XML into compact lines like `Button "Sign in" @(540,1200) id=login click`.
     * Keeps nodes with text, a description or an interactive flag. Password text is never included.
     * Returns null when the input holds no nodes.
     */
    fun parseUiXml(xml: String, max: Int = 120): UiDump? {
        val nodes = NODE.findAll(xml).toList()
        if (nodes.isEmpty()) return null
        var foreground: String? = null
        val lines = mutableListOf<String>()
        var kept = 0
        for (m in nodes) {
            val attrs = ATTR.findAll(m.groupValues[1]).associate { it.groupValues[1] to unescape(it.groupValues[2]) }
            if (foreground == null) foreground = attrs["package"]?.takeIf { it.isNotBlank() }
            val password = attrs["password"] == "true"
            val text = if (password) "" else clean(attrs["text"].orEmpty(), 80)
            val desc = clean(attrs["content-desc"].orEmpty(), 60)
            val clickable = attrs["clickable"] == "true" || attrs["checkable"] == "true" || attrs["long-clickable"] == "true"
            if (text.isEmpty() && desc.isEmpty() && !clickable && !password) continue
            kept++
            if (lines.size >= max) continue
            val cls = clean(attrs["class"].orEmpty().substringAfterLast('.'), 30).ifEmpty { "View" }
            val b = BOUNDS.find(attrs["bounds"].orEmpty())
            val center = b?.let {
                val (l, t, r, bt) = it.destructured
                "@(${(l.toInt() + r.toInt()) / 2},${(t.toInt() + bt.toInt()) / 2})"
            }.orEmpty()
            val id = clean(attrs["resource-id"].orEmpty().substringAfter('/'), 40)
            val line = buildString {
                append(cls)
                if (password) append(" [password field]")
                if (text.isNotEmpty()) append(" \"").append(text).append('"')
                if (desc.isNotEmpty()) append(" desc=\"").append(desc).append('"')
                if (center.isNotEmpty()) append(' ').append(center)
                if (id.isNotEmpty()) append(" id=").append(id)
                if (clickable) append(" click")
                if (attrs["checked"] == "true") append(" checked")
                if (attrs["enabled"] == "false") append(" disabled")
            }
            lines += line
        }
        return UiDump(foreground, lines, kept, kept > lines.size)
    }

    private val PKG_IN_COMPONENT = Regex("([A-Za-z][A-Za-z0-9_]*(?:\\.[A-Za-z0-9_]+)+)/")

    /** Foreground package from `dumpsys activity activities` / `dumpsys window` lines, or null. */
    fun foregroundPackage(dumpsys: String): String? {
        for (line in dumpsys.lineSequence()) {
            if (!(line.contains("ResumedActivity") || line.contains("mCurrentFocus") || line.contains("mFocusedApp"))) continue
            if (line.contains("=null") || line.contains("null}")) continue
            PKG_IN_COMPONENT.find(line)?.let { return it.groupValues[1] }
        }
        return null
    }

    /** Packages the assistant may never tap or type into: Spectra itself (its own Allow button), Shizuku, permission/installer dialogs, system UI. */
    val INPUT_BLOCKED_PACKAGES = setOf(
        "moe.shizuku.privileged.api", "com.android.permissioncontroller", "com.google.android.permissioncontroller",
        "com.android.packageinstaller", "com.google.android.packageinstaller", "com.android.systemui",
    )

    fun isInputBlocked(foreground: String?, ownPackage: String): Boolean =
        foreground == null || foreground == ownPackage || foreground in INPUT_BLOCKED_PACKAGES

    // ---- image sizing ----

    /** Largest power-of-two sample size that keeps the long side at or above [maxSide]. */
    fun sampleSize(w: Int, h: Int, maxSide: Int): Int {
        var s = 1
        val longSide = maxOf(w, h)
        while (longSide / (s * 2) >= maxSide) s *= 2
        return s
    }

    /** Scales so the long side is at most [maxSide], keeping the aspect ratio. Never upscales. */
    fun scaledSize(w: Int, h: Int, maxSide: Int): Pair<Int, Int> {
        val longSide = maxOf(w, h)
        if (longSide <= maxSide || longSide <= 0) return w to h
        val f = maxSide.toDouble() / longSide
        return maxOf(1, Math.round(w * f).toInt()) to maxOf(1, Math.round(h * f).toInt())
    }

    private val PNG_SIGNATURE = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)

    fun isPng(bytes: ByteArray): Boolean =
        bytes.size > PNG_SIGNATURE.size && PNG_SIGNATURE.indices.all { bytes[it] == PNG_SIGNATURE[it] }

    // ---- input commands ----

    private val KEYS = setOf(
        "BACK", "HOME", "APP_SWITCH", "ENTER", "DEL", "TAB", "ESCAPE", "DPAD_UP", "DPAD_DOWN", "DPAD_LEFT",
        "DPAD_RIGHT", "DPAD_CENTER", "PAGE_UP", "PAGE_DOWN", "MOVE_HOME", "MOVE_END", "VOLUME_UP", "VOLUME_DOWN", "WAKEUP",
    )

    val KEY_NAMES: List<String> = KEYS.sorted()

    private const val MAX_COORD = 5000

    private fun coord(name: String, v: Int?): Int {
        if (v == null || v < 0 || v > MAX_COORD) throw IllegalArgumentException("$name must be 0 to $MAX_COORD.")
        return v
    }

    /** Builds the exact `input` shell command, or throws IllegalArgumentException with a model-readable message. */
    fun inputCommand(action: String, x: Int?, y: Int?, x2: Int?, y2: Int?, durationMs: Int?, text: String?, key: String?): String =
        when (action) {
            "tap" -> "input tap ${coord("x", x)} ${coord("y", y)}"
            "swipe" -> {
                val d = (durationMs ?: 300).coerceIn(50, 3000)
                "input swipe ${coord("x", x)} ${coord("y", y)} ${coord("x2", x2)} ${coord("y2", y2)} $d"
            }
            "text" -> {
                val t = text.orEmpty()
                require(t.isNotEmpty() && t.length <= 200) { "text must be 1 to 200 characters." }
                require(t.all { it.code in 32..126 }) { "text must be plain ASCII (no newlines or emoji)." }
                require(!t.contains('%')) { "text must not contain '%'." }
                "input text ${ShellInputValidator.quote(t.replace(" ", "%s"))}"
            }
            "keyevent" -> {
                val k = key.orEmpty().trim().uppercase().removePrefix("KEYCODE_")
                require(k in KEYS) { "key must be one of: ${KEY_NAMES.joinToString(", ")}." }
                "input keyevent KEYCODE_$k"
            }
            else -> throw IllegalArgumentException("action must be tap, swipe, text or keyevent.")
        }

    // ---- redaction ----

    private val SECRET = Regex("(?i)\\b(password|passwd|psk|secret|token|api[_-]?key|authorization)(\\s*[=:]\\s*)([^\\s,;\"']+)")
    private val BEARER = Regex("(?i)\\bbearer\\s+[A-Za-z0-9._~+/=-]{8,}")

    /** Masks obvious secrets before shell output goes to the model. Best effort, not a guarantee. */
    fun redact(text: String): String =
        BEARER.replace(SECRET.replace(text) { m -> "${m.groupValues[1]}${m.groupValues[2]}<redacted>" }, "Bearer <redacted>")
}
