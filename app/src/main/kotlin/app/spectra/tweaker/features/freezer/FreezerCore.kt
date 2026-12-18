// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.freezer

import app.spectra.tweaker.shizuku.ShellInputValidator

enum class FreezeMode { DISABLE, SUSPEND }

/** Pure helpers: command construction, output parsing and safety rules. No Android dependencies. */
object FreezerCommands {
    fun freeze(pkg: String, mode: FreezeMode, forceStop: Boolean = true): List<String>? {
        if (!ShellInputValidator.isValidPackageName(pkg)) return null
        val q = ShellInputValidator.quote(pkg.trim())
        val stop = if (forceStop) listOf("am force-stop $q") else emptyList()
        return when (mode) {
            FreezeMode.DISABLE -> stop + "pm disable-user --user 0 $q"
            FreezeMode.SUSPEND -> stop + "pm suspend --user 0 $q"
        }
    }

    /** [mode] null means unknown (frozen by another tool): fall back to `pm enable`. */
    fun unfreeze(pkg: String, mode: FreezeMode?): String? {
        if (!ShellInputValidator.isValidPackageName(pkg)) return null
        val q = ShellInputValidator.quote(pkg.trim())
        return when (mode) {
            FreezeMode.SUSPEND -> "pm unsuspend --user 0 $q"
            FreezeMode.DISABLE, null -> "pm enable --user 0 $q"
        }
    }

    fun isSuccess(output: String, mode: FreezeMode?, freezing: Boolean): Boolean {
        val o = output.lowercase()
        if (o.contains("exception") || o.contains("error") || o.contains("unknown package")) return false
        return if (mode == FreezeMode.SUSPEND) {
            // `pm suspend` prints "Package X new suspended state: true"
            o.contains("suspended state: ${freezing}") || o.contains("success")
        } else {
            o.contains("new state") || o.contains("success")
        }
    }

    /** Parses `pm list packages -d` output. */
    fun parseDisabledList(out: String): Set<String> =
        out.lines().mapNotNull { it.removePrefix("package:").trim().takeIf(String::isNotBlank) }.toSet()
}

object FreezerSafety {
    /** Extra packages Spectra never freezes, on top of Debloater's protected set. */
    val EXTRA_PROTECTED = setOf("app.spectra.tweaker.captions")

    /** Returns a human-readable refusal reason, or null if allowed. */
    fun refusalReason(pkg: String, protectedSet: Set<String>, defaults: Set<String>): String? = when {
        !ShellInputValidator.isValidPackageName(pkg) -> "Invalid package name"
        pkg in EXTRA_PROTECTED -> "Protected: Spectra add-on"
        pkg in protectedSet -> "Protected: core system, launcher, keyboard, Shizuku or Spectra"
        pkg in defaults -> "Protected: current default app (dialer, SMS or assistant)"
        else -> null
    }
}
