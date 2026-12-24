// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.taskmanager

data class BackgroundService(val name: String, val isForeground: Boolean)

/** Parses `dumpsys activity services`. Pure Kotlin so it can be unit tested. */
object BackgroundServicesParser {
    // Newer Android versions add extra text (for example " c:com.caller") before the closing brace.
    private val HEADER = Regex("""^\* ServiceRecord\{\S+ u\d+ ([^/\s]+)/([^\s}]+)""")

    /** Returns package name to its services that currently have a live process. */
    fun parse(dump: String): Map<String, List<BackgroundService>> {
        val out = LinkedHashMap<String, MutableList<BackgroundService>>()
        var pkg: String? = null
        var name = ""
        var running: Boolean? = null
        var foreground = false

        fun flush() {
            val p = pkg ?: return
            if (running == true) {
                val list = out.getOrPut(p) { mutableListOf() }
                val i = list.indexOfFirst { it.name == name }
                if (i < 0) list.add(BackgroundService(name, foreground))
                else if (foreground) list[i] = BackgroundService(name, true)
            }
            pkg = null
        }

        for (raw in dump.lineSequence()) {
            val line = raw.trim()
            if (line.startsWith("* ServiceRecord{")) {
                flush()
                val m = HEADER.find(line) ?: continue
                pkg = m.groupValues[1]
                name = m.groupValues[2].substringAfterLast('.')
                running = null
                foreground = false
            } else if (pkg != null) {
                // Only the first "app=" belongs to the service. Later ones are bound clients.
                if (running == null && line.startsWith("app=")) running = line.startsWith("app=ProcessRecord{")
                if (line.startsWith("isForeground=true")) foreground = true
            }
        }
        flush()
        return out
    }
}
