// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.ai

/**
 * Denylist for the raw `run_shell` tool. Pure and unit-tested. It runs BEFORE the confirm card, so a blocked
 * command never reaches the user, and again right before execution.
 *
 * The command is lexed like a POSIX shell (quotes and backslashes removed from words, so `r""m` and `'rm'`
 * both become `rm`), then every command segment is checked. Anything the lexer cannot reason about
 * (variables, command substitution, brace expansion, heredocs) is refused: the model must write the literal command.
 * This is defence in depth, not a sandbox: the user still approves every command, and the card shows it in full.
 */
object AiShellGuard {
    const val MAX_COMMAND = 2000

    private const val REDIR = "\u0001>"

    private class Lexed(val segments: List<List<String>>, val error: String?)

    private fun lex(raw: String): Lexed {
        val segments = mutableListOf<MutableList<String>>()
        var seg = mutableListOf<String>()
        val cur = StringBuilder()
        var hasWord = false
        var inSingle = false
        var inDouble = false

        fun flush() {
            if (hasWord || cur.isNotEmpty()) seg.add(cur.toString())
            cur.setLength(0)
            hasWord = false
        }
        fun endSegment() {
            flush()
            if (seg.isNotEmpty()) segments.add(seg)
            seg = mutableListOf()
        }
        fun fail(msg: String) = Lexed(emptyList(), msg)

        var i = 0
        while (i < raw.length) {
            val c = raw[i]
            when {
                inSingle -> if (c == '\'') inSingle = false else cur.append(c)
                inDouble -> when {
                    c == '"' -> inDouble = false
                    c == '$' || c == '`' -> return fail(VARS)
                    c == '\\' && i + 1 < raw.length -> { cur.append(raw[i + 1]); i++ }
                    else -> cur.append(c)
                }
                else -> when (c) {
                    '\\' -> if (i + 1 < raw.length) { cur.append(raw[i + 1]); hasWord = true; i++ }
                    '\'' -> { inSingle = true; hasWord = true }
                    '"' -> { inDouble = true; hasWord = true }
                    '$', '`' -> return fail(VARS)
                    '{', '}' -> return fail("Brace expansion is not allowed. Write each argument out.")
                    ';', '|', '(', ')', '\n', '&' -> endSegment()
                    ' ', '\t' -> flush()
                    '<' -> {
                        if (i + 1 < raw.length && raw[i + 1] == '<') return fail("Heredocs are not allowed.")
                        flush()
                    }
                    '>' -> {
                        // "2>" style fd prefix: drop a lone digit word that sits right before the operator.
                        if (cur.length == 1 && cur[0].isDigit() && !hasQuoted(raw, i)) { cur.setLength(0); hasWord = false } else flush()
                        if (i + 1 < raw.length && raw[i + 1] == '>') i++
                        if (i + 1 < raw.length && raw[i + 1] == '&') {
                            // fd duplication like 2>&1: no target file.
                            i++
                            while (i + 1 < raw.length && (raw[i + 1].isDigit() || raw[i + 1] == '-')) i++
                        } else {
                            seg.add(REDIR)
                        }
                    }
                    else -> { cur.append(c); hasWord = true }
                }
            }
            i++
        }
        if (inSingle || inDouble) return fail("Unterminated quote.")
        endSegment()
        return Lexed(segments, null)
    }

    private fun hasQuoted(raw: String, at: Int): Boolean = at > 0 && (raw[at - 1] == '\'' || raw[at - 1] == '"')

    private const val VARS = "Variables, command substitution and backticks are not allowed. Write the literal command."

    // ---- verb rules ----

    private val WRAPPERS = setOf(
        "env", "nohup", "timeout", "command", "time", "nice", "setsid", "stdbuf", "ionice", "busybox", "toybox",
        "builtin", "taskset", "chrt",
    )

    private val BLOCKED_VERBS = mapOf(
        "su" to "Privilege escalation", "sudo" to "Privilege escalation", "doas" to "Privilege escalation",
        "run-as" to "run-as", "runcon" to "runcon", "magisk" to "Root tooling", "resetprop" to "Root tooling",
        "supolicy" to "Root tooling", "setenforce" to "Changing SELinux",
        "sh" to "Nested shells", "bash" to "Nested shells", "ash" to "Nested shells", "dash" to "Nested shells",
        "ksh" to "Nested shells", "zsh" to "Nested shells", "eval" to "eval", "exec" to "exec", "source" to "source",
        "." to "source", "xargs" to "xargs",
        "awk" to "Interpreters", "gawk" to "Interpreters", "perl" to "Interpreters", "python" to "Interpreters",
        "python3" to "Interpreters", "lua" to "Interpreters", "ruby" to "Interpreters", "php" to "Interpreters",
        "node" to "Interpreters", "app_process" to "app_process", "dalvikvm" to "dalvikvm", "sqlite3" to "sqlite3",
        "tar" to "Archive extraction (can overwrite files)", "unzip" to "Archive extraction (can overwrite files)",
        "mke2fs" to "Formatting", "make_ext4fs" to "Formatting", "newfs_msdos" to "Formatting", "fdisk" to "Partitioning",
        "sgdisk" to "Partitioning", "parted" to "Partitioning", "blkdiscard" to "Wiping storage", "wipe" to "Wiping storage",
        "cryptsetup" to "Disk encryption", "vdc" to "Volume daemon", "bootctl" to "Boot control", "avbctl" to "Verified boot",
        "fastboot" to "Bootloader", "flash_image" to "Flashing", "mount" to "Mounting", "umount" to "Mounting",
        "insmod" to "Kernel modules", "rmmod" to "Kernel modules", "modprobe" to "Kernel modules",
        "kill" to "Use force_stop instead", "killall" to "Use force_stop instead", "pkill" to "Use force_stop instead",
        "stop" to "Stopping system services", "start" to "Starting system services", "service" to "Raw binder calls",
        "dpm" to "Device policy", "locksettings" to "Lock settings",
        "curl" to "Network tools", "wget" to "Network tools", "nc" to "Network tools", "netcat" to "Network tools",
        "ncat" to "Network tools", "telnet" to "Network tools", "ssh" to "Network tools", "scp" to "Network tools",
        "sftp" to "Network tools", "ftp" to "Network tools", "tftp" to "Network tools", "socat" to "Network tools",
        "input" to "Use the input tool", "monkey" to "Random UI events", "sendevent" to "Raw input events",
        "uiautomator" to "Use the screen_dump tool", "screencap" to "Use the screenshot tool", "screenrecord" to "Screen recording",
    )

    private fun isBlockedMkfs(v: String) = v.startsWith("mkfs") || v.startsWith("mke2fs")

    private val MUTATORS = setOf(
        "rm", "rmdir", "unlink", "mv", "truncate", "shred", "chmod", "chown", "chgrp", "chcon", "restorecon",
        "ln", "tee", "touch", "mkdir", "install", "cp", "gzip", "gunzip", "bzip2", "bunzip2", "xz", "unxz",
    )

    private val PM_BLOCKED_SUBS = setOf(
        "uninstall", "uninstall-system-updates", "disable", "disable-user", "disable-until-used", "clear",
        "suspend", "hide", "set-home-activity", "set-installer",
    )

    private val REBOOT_REASONS = setOf(
        "bootloader", "recovery", "fastboot", "fastbootd", "sideload", "sideload-auto-reboot", "edl", "download", "rescue",
    )

    private val SENSITIVE_SUBSTRINGS = listOf(
        "spectra.tweaker", "shizuku", "rikka", "keystore", "keychain", "locksettings", "lock_settings", "gatekeeper",
        "factory_reset", "factoryreset", "master_clear", "masterclear", "wipe_data", "wipe-data", "--wipe", "cryptfs",
        "/data/data", "/data/user", "/data/misc", "/data/system", "/data/vendor", "/data/adb", "/metadata", "/dev/input",
        "/dev/block", "/dev/mem", "/dev/kmem", "/proc/kcore",
    )

    private val SENSITIVE_URIS = listOf("sms", "mms", "call_log", "contacts", "telephony", "calendar", "gmail")

    private val PROTECTED_PROP_PREFIXES = listOf(
        "ro.", "persist.sys.usb", "sys.usb", "service.adb", "persist.adb", "ctl.", "persist.vendor.usb",
    )

    // ---- public API ----

    /** Returns a short reason when the command must be refused, or null when it may be proposed to the user. */
    fun check(command: String, protectedPackages: Set<String>): String? {
        val raw = command.trim()
        if (raw.isEmpty()) return "Empty command."
        if (raw.length > MAX_COMMAND) return "Command is longer than $MAX_COMMAND characters."
        if (raw.any { it == '\u0000' || (it.isISOControl() && it != '\n' && it != '\t') }) return "Control characters are not allowed."
        val lexed = lex(raw)
        lexed.error?.let { return it }
        for (segment in lexed.segments) checkSegment(segment, protectedPackages)?.let { return it }
        return null
    }

    // ---- segment analysis ----

    private fun isAssignment(w: String) = Regex("^[A-Za-z_][A-Za-z0-9_]*=.*").matches(w)

    private fun baseName(w: String) = w.substringAfterLast('/').lowercase()

    private fun checkSegment(segment: List<String>, protectedPackages: Set<String>): String? {
        // Split redirect targets from ordinary words.
        val words = mutableListOf<String>()
        val redirectTargets = mutableListOf<String>()
        var k = 0
        while (k < segment.size) {
            if (segment[k] == REDIR) {
                val target = segment.getOrNull(k + 1) ?: return "A redirect has no target."
                redirectTargets += target
                k += 2
            } else {
                words += segment[k]
                k++
            }
        }

        // Every word, wherever it appears.
        for (w in words + redirectTargets) generalWordCheck(w)?.let { return it }

        for (t in redirectTargets) {
            if (t == "/dev/null") continue
            if (mutationTarget(t) == null) return "Redirects may only write to /dev/null, /sdcard/<folder>/<item> or /data/local/tmp/<item>."
        }

        var i = 0
        while (i < words.size && isAssignment(words[i])) i++
        while (i < words.size && baseName(words[i]) in WRAPPERS) {
            i++
            while (i < words.size && (words[i].startsWith("-") || words[i].all { it.isDigit() || it == '.' } || isAssignment(words[i]))) i++
        }
        if (i >= words.size) return null
        val verb = baseName(words[i])
        val args = words.drop(i + 1)

        BLOCKED_VERBS[verb]?.let { return "Blocked command '$verb': $it." }
        if (isBlockedMkfs(verb)) return "Blocked command '$verb': formatting."

        val lowerWords = words.flatMap { it.lowercase().split(',', ':', '=') }
        val hasReason = lowerWords.any { it in REBOOT_REASONS }
        if (verb == "reboot" && args.isNotEmpty()) return "reboot with an argument (bootloader, recovery, ...) is blocked. Plain 'reboot' is allowed."
        if (hasReason && lowerWords.any { it == "reboot" || it.contains("powerctl") }) return "Rebooting into bootloader, recovery or fastboot is blocked."

        return when (verb) {
            "pm" -> checkPm(args, protectedPackages)
            "cmd" -> checkCmd(args, protectedPackages)
            "am" -> checkAm(args, protectedPackages)
            "settings" -> checkSettings(args)
            "content" -> checkContent(args)
            "svc" -> if (args.firstOrNull()?.lowercase() == "usb") "svc usb is blocked." else null
            "setprop" -> checkSetprop(args)
            "ime" -> if (args.firstOrNull()?.lowercase() == "list") null else "Changing input methods is blocked. Only 'ime list' is allowed."
            "dumpsys" -> if (args.any { it.lowercase().contains("notification") }) "dumpsys notification is blocked (the Share toggle governs notifications)." else null
            "find" -> if (args.any { a -> a.lowercase().let { it == "-delete" || it.startsWith("-exec") || it.startsWith("-ok") || it.startsWith("-fprint") || it == "-fls" } }) "find -delete, -exec and -ok are blocked." else null
            "sed" -> if (args.any { it == "--in-place" || (it.startsWith("-") && !it.startsWith("--") && it.contains('i')) }) "sed -i is blocked." else null
            "dd" -> checkDd(args)
            else -> if (verb in MUTATORS) checkMutator(verb, args) else null
        }
    }

    private fun generalWordCheck(word: String): String? {
        if (word.startsWith("~")) return "'~' is not allowed. Use absolute paths."
        val w = word.lowercase().replace(Regex("/+"), "/")
        for (s in SENSITIVE_SUBSTRINGS) if (w.contains(s)) return "Touches protected data ('$s')."
        val rawLower = word.lowercase()
        if (rawLower.contains("content://")) for (u in SENSITIVE_URIS) if (rawLower.contains(u)) return "Reading private data providers ('$u') is blocked."
        if (w.startsWith("/")) {
            val comps = w.split('/').filter { it.isNotEmpty() }
            if (comps.any { it == ".." }) return "'..' in paths is not allowed."
            if (comps.firstOrNull()?.any { it == '*' || it == '?' || it == '[' } == true) return "Wildcards in the first path component are not allowed."
            if (comps.firstOrNull() == "data" && comps.getOrNull(1)?.any { it == '*' || it == '?' || it == '[' } == true) {
                return "Wildcards directly under /data are not allowed."
            }
        } else if (w == ".." || w.startsWith("../") || w.contains("/../") || w.endsWith("/..")) {
            return "'..' in paths is not allowed."
        }
        return null
    }

    private fun nonFlags(args: List<String>): List<String> {
        val out = mutableListOf<String>()
        var afterDashes = false
        for (a in args) {
            if (!afterDashes && a == "--") { afterDashes = true; continue }
            if (!afterDashes && a.startsWith("-") && a.length > 1) continue
            out += a
        }
        return out
    }

    private const val MUTATION_RULE =
        "Changing files is only allowed on /sdcard/<folder>/<item> or /data/local/tmp/<item> with absolute paths and no wildcard in the first folder."

    private fun checkMutator(verb: String, args: List<String>): String? {
        var targets = nonFlags(args)
        when (verb) {
            "chmod", "chown", "chgrp", "chcon" -> targets = targets.drop(1)
            "cp" -> targets = targets.lastOrNull()?.let { listOf(it) } ?: emptyList()
            "truncate", "shred" -> targets = targets.filterNot { it.isNotEmpty() && it.all { c -> c.isDigit() } }
        }
        if (verb == "rm" || verb == "rmdir" || verb == "mv" || verb == "truncate" || verb == "shred") {
            if (targets.isEmpty()) return null
        }
        for (t in targets) if (mutationTarget(t) == null) return "$verb refused for '$t'. $MUTATION_RULE"
        return null
    }

    private fun checkDd(args: List<String>): String? {
        for (a in args) {
            if (a.startsWith("of=")) {
                val v = a.removePrefix("of=")
                if (v == "/dev/null") continue
                if (mutationTarget(v) == null) return "dd of='$v' refused. $MUTATION_RULE"
            }
        }
        return null
    }

    /** Normalised absolute path when a mutating command may touch it, else null. */
    internal fun mutationTarget(raw: String): String? {
        if (!raw.startsWith("/")) return null
        val comps = raw.split('/').filter { it.isNotEmpty() }
        if (comps.any { it == ".." || it == "." }) return null
        val glob = { s: String -> s.any { it == '*' || it == '?' || it == '[' } }
        val rel: List<String> = when {
            comps.firstOrNull() == "sdcard" -> comps.drop(1)
            comps.size >= 3 && comps[0] == "storage" && comps[1] == "emulated" && comps[2] == "0" -> comps.drop(3)
            comps.size >= 3 && comps[0] == "data" && comps[1] == "local" && comps[2] == "tmp" -> {
                val r = comps.drop(3)
                return if (r.isNotEmpty() && !glob(r[0])) "/" + comps.joinToString("/") else null
            }
            else -> return null
        }
        if (rel.size < 2 || glob(rel[0])) return null
        if (rel[0].equals("Android", ignoreCase = true)) {
            if (rel.size < 3 || rel[1].lowercase() !in setOf("data", "obb", "media") || glob(rel[1])) return null
        }
        return "/" + comps.joinToString("/")
    }

    private fun checkPm(args: List<String>, protectedPackages: Set<String>): String? {
        val sub = args.firstOrNull { !it.startsWith("-") && !it.all { c -> c.isDigit() } }?.lowercase() ?: return null
        if (sub == "set-home-activity") return "Changing the launcher is blocked."
        if (sub in PM_BLOCKED_SUBS) {
            args.firstOrNull { it in protectedPackages }?.let { return "'$it' is protected (system core, Spectra, Shizuku, launcher or keyboard)." }
        }
        return null
    }

    private fun checkCmd(args: List<String>, protectedPackages: Set<String>): String? {
        val svc = args.firstOrNull()?.lowercase() ?: return null
        return when (svc) {
            "package" -> checkPm(args.drop(1), protectedPackages)
            "settings" -> checkSettings(args.drop(1))
            "notification" -> "cmd notification is blocked (the Share toggle governs notifications)."
            "lock_settings", "device_policy", "input" -> "cmd $svc is blocked."
            "power" -> null
            else -> null
        }
    }

    private fun checkAm(args: List<String>, protectedPackages: Set<String>): String? {
        val sub = args.firstOrNull()?.lowercase() ?: return null
        if (sub == "force-stop" || sub == "kill") {
            args.drop(1).firstOrNull { it in protectedPackages }?.let { return "'$it' is protected (system core, Spectra, Shizuku, launcher or keyboard)." }
        }
        return null
    }

    private fun checkSettings(argsIn: List<String>): String? {
        var args = argsIn
        if (args.firstOrNull() == "--user" && args.size >= 2) args = args.drop(2)
        val sub = args.firstOrNull()?.lowercase() ?: return null
        if (sub == "reset") return "settings reset is blocked."
        if (sub == "put" || sub == "delete") {
            val key = args.getOrNull(2) ?: return "Could not read the setting key."
            if (AiRisk.isBlockedSetting(key)) return "Writing the setting '$key' is blocked."
        }
        return null
    }

    private fun checkContent(args: List<String>): String? {
        val sub = args.firstOrNull()?.lowercase() ?: return null
        if (sub in setOf("insert", "update", "delete", "call") && args.any { it.lowercase().contains("settings") }) {
            return "Writing settings through content providers is blocked."
        }
        return null
    }

    private fun checkSetprop(args: List<String>): String? {
        val key = args.firstOrNull()?.lowercase() ?: return "setprop needs a key."
        if (PROTECTED_PROP_PREFIXES.any { key.startsWith(it) }) return "Setting the property '$key' is blocked."
        return null
    }
}
