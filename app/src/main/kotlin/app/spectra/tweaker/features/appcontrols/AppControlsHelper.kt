// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.appcontrols

import android.os.Build
import app.spectra.tweaker.shizuku.ShellInputValidator
import app.spectra.tweaker.shizuku.ShizukuProcessHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Per-app controls that use only official Android shell commands (no hooks, no patched APKs):
 *  - background activity: `cmd appops set <pkg> RUN_ANY_IN_BACKGROUND allow|ignore`
 *  - battery optimisation exemption: `dumpsys deviceidle whitelist +pkg|-pkg`
 *  - per-app language (Android 13+): `cmd locale set-app-locales <pkg> [--locales <tags>]`
 * The locale syntax follows AOSP LocaleManagerShellCommand: leaving out --locales clears the override.
 */
object AppControlsHelper {

    data class AppState(
        val backgroundAllowed: Boolean?,
        val dozeExempt: Boolean?,
        val locales: String?,
    )

    data class Outcome(val ok: Boolean, val message: String)

    private val LOCALE_TAG = Regex("""^[A-Za-z]{2,3}(-[A-Za-z0-9]{2,8})*$""")

    val localeSupported: Boolean get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

    fun isValidLocaleTag(tag: String): Boolean = LOCALE_TAG.matches(tag.trim())

    private fun run(cmd: String): Triple<Int, String, String> = ShizukuProcessHelper.runCommandDetailed(cmd)

    suspend fun read(pkg: String): AppState = withContext(Dispatchers.IO) {
        if (!ShellInputValidator.isValidPackageName(pkg)) return@withContext AppState(null, null, null)
        val q = ShellInputValidator.quote(pkg)

        val bgText = run("cmd appops get $q RUN_ANY_IN_BACKGROUND").let { (code, out, _) -> if (code == 0) out else "" }
        val background = when {
            bgText.isBlank() || bgText.contains("Unknown", ignoreCase = true) -> null
            bgText.contains("ignore", ignoreCase = true) || bgText.contains("deny", ignoreCase = true) -> false
            else -> true
        }

        val dozeText = run("dumpsys deviceidle whitelist").let { (code, out, _) -> if (code == 0) out else "" }
        val doze = if (dozeText.isBlank()) null else dozeText.lineSequence().any { it.contains(",$pkg,") }

        val locales = if (localeSupported) {
            run("cmd locale get-app-locales $q").let { (code, out, _) -> if (code == 0) out.trim().ifBlank { null } else null }
        } else null

        AppState(background, doze, locales)
    }

    suspend fun setBackgroundAllowed(pkg: String, allowed: Boolean): Outcome = withContext(Dispatchers.IO) {
        if (!ShellInputValidator.isValidPackageName(pkg)) return@withContext Outcome(false, "Invalid package name")
        val mode = if (allowed) "allow" else "ignore"
        val (code, out, err) = run("cmd appops set ${ShellInputValidator.quote(pkg)} RUN_ANY_IN_BACKGROUND $mode")
        if (code == 0) {
            Outcome(true, if (allowed) "Background activity allowed" else "Background activity restricted")
        } else {
            Outcome(false, firstLine(err.ifBlank { out }, "Could not change background activity"))
        }
    }

    suspend fun setDozeExempt(pkg: String, exempt: Boolean): Outcome = withContext(Dispatchers.IO) {
        if (!ShellInputValidator.isValidPackageName(pkg)) return@withContext Outcome(false, "Invalid package name")
        val sign = if (exempt) "+" else "-"
        val (code, out, err) = run("dumpsys deviceidle whitelist $sign${ShellInputValidator.quote(pkg)}")
        val text = "$out\n$err"
        val worked = code == 0 && (text.contains("Added", ignoreCase = true) || text.contains("Removed", ignoreCase = true))
        if (worked) {
            Outcome(true, if (exempt) "Battery optimisation turned off for this app" else "Battery optimisation turned back on")
        } else {
            Outcome(false, firstLine(text, "The system did not change the battery whitelist"))
        }
    }

    /** [tag] null or blank clears the per-app language override. */
    suspend fun setLocale(pkg: String, tag: String?): Outcome = withContext(Dispatchers.IO) {
        if (!localeSupported) return@withContext Outcome(false, "Per-app language needs Android 13 or newer")
        if (!ShellInputValidator.isValidPackageName(pkg)) return@withContext Outcome(false, "Invalid package name")
        val clean = tag?.trim().orEmpty()
        if (clean.isNotEmpty() && !isValidLocaleTag(clean)) {
            return@withContext Outcome(false, "Use a language tag such as en-US, hi-IN or fr")
        }
        val q = ShellInputValidator.quote(pkg)
        val cmd = if (clean.isEmpty()) "cmd locale set-app-locales $q" else "cmd locale set-app-locales $q --locales $clean"
        val (code, out, err) = run(cmd)
        if (code == 0) {
            Outcome(true, if (clean.isEmpty()) "Language override cleared" else "Language set to $clean. The app must support per-app language for this to show.")
        } else {
            Outcome(false, firstLine(err.ifBlank { out }, "Could not change the language"))
        }
    }

    private fun firstLine(text: String, fallback: String): String =
        text.lineSequence().map { it.trim() }.firstOrNull { it.isNotEmpty() }?.take(140) ?: fallback
}
