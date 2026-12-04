// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.welcome

import android.content.Context

enum class ChangeType { NEW, FIXED, IMPROVED, OTHER }

data class ReleaseChange(val text: String, val type: ChangeType)

data class ReleaseNote(
    val version: String,
    /** Update name; null when no notes file exists for this version. */
    val name: String?,
    val summary: String,
    val changes: List<ReleaseChange>,
)

/** Reads the release-notes/v<version>.md files that ship as assets. */
object ReleaseNotes {
    private val FILE_NAME = Regex("""v(\d+(?:\.\d+)*)\.md""")
    private val LINK = Regex("""!?\[([^\]]*)]\([^)]*\)""")
    private val EMPHASIS = Regex("""\*+|__|~~|`""")
    private val SPACES = Regex("""\s+""")

    /**
     * The current version plus every version newer than [lastSeenName], newest first.
     * A null [lastSeenName] gives the current version only. Does file IO.
     */
    fun load(context: Context, lastSeenName: String?, currentName: String, max: Int = 4): List<ReleaseNote> {
        val available = runCatching { context.assets.list("") }.getOrNull().orEmpty()
            .mapNotNull { FILE_NAME.matchEntire(it)?.groupValues?.get(1) }
        return selectVersions(available, lastSeenName, currentName, max).map { read(context, it) }
    }

    /** Every version that has notes, up to [currentName], newest first. Does file IO. */
    fun loadAll(context: Context, currentName: String): List<ReleaseNote> =
        runCatching { context.assets.list("") }.getOrNull().orEmpty()
            .mapNotNull { FILE_NAME.matchEntire(it)?.groupValues?.get(1) }
            .filter { compareVersions(it, currentName) <= 0 }
            .sortedWith { a, b -> compareVersions(b, a) }
            .map { read(context, it) }

    private fun read(context: Context, version: String): ReleaseNote =
        runCatching {
            context.assets.open("v$version.md").bufferedReader().use { parse(version, it.readText()) }
        }.getOrElse { fallback(version) }

    internal fun selectVersions(
        available: List<String>,
        lastSeenName: String?,
        currentName: String,
        max: Int,
    ): List<String> {
        val newer = if (lastSeenName == null) {
            emptyList()
        } else {
            available.filter {
                compareVersions(it, lastSeenName) > 0 && compareVersions(it, currentName) < 0
            }
        }
        return (listOf(currentName) + newer.sortedWith { a, b -> compareVersions(b, a) })
            .take(max.coerceAtLeast(1))
    }

    /** Numeric, part by part: 1.10.0 is newer than 1.9.0. */
    internal fun compareVersions(a: String, b: String): Int {
        fun parts(v: String) = v.removePrefix("v").substringBefore('-').split('.').map { it.toIntOrNull() ?: 0 }
        val left = parts(a)
        val right = parts(b)
        for (i in 0 until maxOf(left.size, right.size)) {
            val result = left.getOrElse(i) { 0 }.compareTo(right.getOrElse(i) { 0 })
            if (result != 0) return result
        }
        return 0
    }

    internal fun parse(version: String, raw: String): ReleaseNote {
        var name: String? = null
        val summary = mutableListOf<String>()
        val bullets = mutableListOf<String>()
        var inBullet = false
        raw.lineSequence().forEach { line ->
            val trimmed = line.trim()
            when {
                trimmed.isEmpty() -> inBullet = false
                trimmed.startsWith("#") -> {
                    if (name == null) name = clean(trimmed.trimStart('#')).ifEmpty { null }
                    inBullet = false
                }
                trimmed.startsWith("- ") || trimmed.startsWith("* ") -> {
                    bullets += trimmed.drop(2)
                    inBullet = true
                }
                // Wrapped continuation of the previous bullet.
                inBullet && line.first().isWhitespace() -> bullets[bullets.lastIndex] = "${bullets.last()} $trimmed"
                else -> {
                    summary += trimmed
                    inBullet = false
                }
            }
        }
        val changes = bullets.map(::clean).filter { it.isNotEmpty() }.map { ReleaseChange(it, classify(it)) }
        val text = clean(summary.joinToString(" "))
        if (name == null && text.isEmpty() && changes.isEmpty()) return fallback(version)
        return ReleaseNote(version, name, text, changes)
    }

    private fun fallback(version: String) =
        ReleaseNote(version, name = null, summary = "Spectra was updated to v$version", changes = emptyList())

    private fun classify(text: String): ChangeType =
        when (text.takeWhile { it.isLetter() }.lowercase()) {
            "new", "added", "add", "adds", "introducing" -> ChangeType.NEW
            "fixed", "fix", "fixes" -> ChangeType.FIXED
            "improved", "improves", "better", "redesigned", "updated", "smoother",
            "cleaner", "clearer", "faster" -> ChangeType.IMPROVED
            else -> ChangeType.OTHER
        }

    /** Strips markdown markers and emoji. */
    private fun clean(text: String): String {
        val plain = text.replace(LINK, "$1").replace(EMPHASIS, "")
        val out = StringBuilder()
        var i = 0
        while (i < plain.length) {
            val codePoint = plain.codePointAt(i)
            if (!isEmoji(codePoint)) out.appendCodePoint(codePoint)
            i += Character.charCount(codePoint)
        }
        return out.toString().replace(SPACES, " ").trim()
    }

    private fun isEmoji(codePoint: Int): Boolean =
        codePoint in 0x1F000..0x1FAFF ||
            codePoint in 0x2300..0x23FF ||
            codePoint in 0x2600..0x27BF ||
            codePoint in 0x2B00..0x2BFF ||
            codePoint in 0xFE00..0xFE0F ||
            codePoint in 0xE0000..0xE007F ||
            codePoint == 0x200D ||
            codePoint == 0x20E3
}
