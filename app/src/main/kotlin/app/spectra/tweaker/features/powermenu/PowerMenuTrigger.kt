// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.powermenu

import android.app.role.RoleManager
import android.content.Context
import android.util.Log
import app.spectra.tweaker.data.AppPreferences
import app.spectra.tweaker.shizuku.ShizukuManager
import app.spectra.tweaker.shizuku.ShizukuProcessHelper
import app.spectra.tweaker.utils.PermissionManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

/**
 * The "Power menu trigger" choice. Exactly one of [OFF], [ASSISTANT] or [COVER] is active.
 *
 * Assistant: Spectra is the default digital assistant and the global setting
 * `power_button_long_press` is switched to the assistant action (5), so a long press opens the
 * assistant, which only shows the Spectra power menu. The original value is saved first and put
 * back when another choice is selected.
 *
 * Cover: the accessibility service notices the system power dialog and replaces it.
 */
object PowerMenuTrigger {
    const val OFF = "off"
    const val ASSISTANT = "assistant"
    const val COVER = "cover"

    private const val TAG = "SpectraPowerMenu"
    private const val SETTING = "power_button_long_press"
    private const val ASSISTANT_VALUE = "5"
    private const val UNSET = "__unset__"
    private const val ROLE_ASSISTANT = "android.app.role.ASSISTANT"

    class Outcome(val ok: Boolean, val message: String)

    private val mutex = Mutex()

    // ---- privileged shell (Shizuku first, root second) -------------------------------------

    enum class Backend { SHIZUKU, ROOT }

    @Volatile private var rootChecked = false
    @Volatile private var rootOk = false

    /** Blocking; call off the main thread. Cached after the first answer unless [force]. */
    fun hasRoot(force: Boolean = false): Boolean {
        if (rootChecked && !force) return rootOk
        rootOk = try {
            val p = Runtime.getRuntime().exec(arrayOf("su", "-c", "id"))
            val done = p.waitFor(2, TimeUnit.SECONDS)
            if (!done) { p.destroy(); false } else p.exitValue() == 0
        } catch (_: Exception) { false }
        rootChecked = true
        return rootOk
    }

    /** Blocking; call off the main thread. */
    fun backend(): Backend? = when {
        ShizukuManager.isReady() -> Backend.SHIZUKU
        hasRoot() -> Backend.ROOT
        else -> null
    }

    private class ShellResult(val ok: Boolean, val out: String, val err: String)

    private fun run(backend: Backend, command: String): ShellResult = try {
        when (backend) {
            Backend.SHIZUKU -> {
                val (code, out, err) = ShizukuProcessHelper.runCommandDetailed(command)
                ShellResult(code == 0, out, err)
            }
            Backend.ROOT -> {
                val p = Runtime.getRuntime().exec(arrayOf("su", "-c", command))
                val out = p.inputStream.bufferedReader().readText().trim()
                val err = p.errorStream.bufferedReader().readText().trim()
                ShellResult(p.waitFor() == 0, out, err)
            }
        }
    } catch (e: Exception) {
        ShellResult(false, "", e.message ?: "command failed")
    }

    /** Current value of the global setting: digits, [UNSET] when absent, or null when unreadable. */
    private fun readSetting(backend: Backend): String? {
        val r = run(backend, "settings get global $SETTING")
        if (!r.ok) return null
        val v = r.out.trim()
        return when {
            v.isEmpty() || v == "null" -> UNSET
            v.matches(Regex("-?\\d{1,4}")) -> v
            else -> null
        }
    }

    private fun writeSetting(backend: Backend, value: String): Boolean {
        val cmd = if (value == UNSET) "settings delete global $SETTING"
        else if (value.matches(Regex("-?\\d{1,4}"))) "settings put global $SETTING $value"
        else return false
        return run(backend, cmd).ok
    }

    // ---- status for the setup card -----------------------------------------------------------

    /** What the phone currently reports for the power-button setting, or null if unreadable. */
    suspend fun currentSettingValue(): String? = withContext(Dispatchers.IO) {
        val b = backend() ?: return@withContext null
        readSetting(b)?.let { if (it == UNSET) "not set" else it }
    }

    fun isDefaultAssistant(context: Context): Boolean = try {
        val rm = context.getSystemService(RoleManager::class.java)
        rm != null && rm.isRoleAvailable(ROLE_ASSISTANT) && rm.isRoleHeld(ROLE_ASSISTANT)
    } catch (_: Exception) { false }

    // ---- selection -----------------------------------------------------------------------

    suspend fun select(context: Context, target: String): Outcome = mutex.withLock {
        val app = context.applicationContext
        val current = AppPreferences.get(AppPreferences.POWER_MENU_TRIGGER, OFF).first()
        when (target) {
            ASSISTANT -> enableAssistant(app, current)
            COVER -> {
                if (!PermissionManager.isAccessibilityEnabled(app)) {
                    return@withLock Outcome(false, "Turn on the Spectra accessibility service first. Cover system menu cannot work without it.")
                }
                leaveAssistantIfNeeded(app, current)?.let { return@withLock it }
                AppPreferences.set(AppPreferences.POWER_MENU_TRIGGER, COVER)
                val learned = AppPreferences.get(AppPreferences.POWER_MENU_SIG_CLASS, "").first().isNotEmpty()
                Outcome(true, if (learned) "Cover system menu is on." else "Cover system menu is on, but Spectra has not learned your phone's power dialog yet. Use \"Learn power dialog\" below.")
            }
            else -> {
                leaveAssistantIfNeeded(app, current)?.let { return@withLock it }
                AppPreferences.set(AppPreferences.POWER_MENU_TRIGGER, OFF)
                Outcome(true, "Power menu trigger is off. The system power menu is unchanged.")
            }
        }
    }

    private suspend fun enableAssistant(app: Context, current: String): Outcome = withContext(Dispatchers.IO) {
        val backend = backend()
            ?: return@withContext Outcome(false, "Assistant mode needs Shizuku (running, with access granted) or root to change the power button setting. Nothing was changed.")
        val now = readSetting(backend)
            ?: return@withContext Outcome(false, "Could not read the current power button setting, so it was left alone.")

        val savedPref = AppPreferences.get(AppPreferences.POWER_MENU_SAVED_LONG_PRESS, "").first()
        // Save the original only once; re-applying must never overwrite it with our own value.
        if (current != ASSISTANT || savedPref.isEmpty()) {
            if (savedPref.isEmpty() || now != ASSISTANT_VALUE) {
                AppPreferences.set(AppPreferences.POWER_MENU_SAVED_LONG_PRESS, now)
            }
        }

        if (!writeSetting(backend, ASSISTANT_VALUE)) {
            return@withContext Outcome(false, "The phone refused to change the power button setting. Nothing was changed.")
        }
        val after = readSetting(backend)
        if (after != ASSISTANT_VALUE) {
            // The ROM ignored or reverted the write: put things back and say so.
            writeSetting(backend, now)
            if (now != ASSISTANT_VALUE) AppPreferences.set(AppPreferences.POWER_MENU_SAVED_LONG_PRESS, "")
            return@withContext Outcome(false, "This phone ignored the power button setting (it still reads ${if (after == UNSET) "not set" else after ?: "unknown"}). Assistant mode cannot work here. Try Cover system menu instead.")
        }
        AppPreferences.set(AppPreferences.POWER_MENU_TRIGGER, ASSISTANT)
        Log.i(TAG, "assistant mode on; original $SETTING=$now")
        if (isDefaultAssistant(app)) Outcome(true, "Assistant mode is on. Long-press the power button to test it.")
        else Outcome(true, "Power button is set to the assistant action. Now pick Spectra as your default digital assistant (setup card below), otherwise a long press opens your current assistant instead.")
    }

    /** Puts the saved value back if Assistant mode is active. Returns a failure outcome, or null when fine. */
    private suspend fun leaveAssistantIfNeeded(app: Context, current: String): Outcome? {
        if (current != ASSISTANT) return null
        return restoreSavedValue()
    }

    /** Restores the saved power_button_long_press value. Null on success (or nothing to restore). */
    suspend fun restoreSavedValue(): Outcome? = withContext(Dispatchers.IO) {
        val saved = AppPreferences.get(AppPreferences.POWER_MENU_SAVED_LONG_PRESS, "").first()
        if (saved.isEmpty()) return@withContext null
        val shownSaved = if (saved == UNSET) "(remove the key)" else saved
        val manual = if (saved == UNSET) "adb shell settings delete global $SETTING"
        else "adb shell settings put global $SETTING $saved"
        val backend = backend()
            ?: return@withContext Outcome(false, "Could not restore your original power button setting because Shizuku or root is not available. Start Shizuku and try again, or run: $manual")
        if (!writeSetting(backend, saved)) {
            return@withContext Outcome(false, "Could not restore the original power button setting $shownSaved. Try again, or run: $manual")
        }
        val after = readSetting(backend)
        if (after != saved) {
            return@withContext Outcome(false, "The phone did not keep the restored power button setting (reads ${after ?: "unknown"}). Run: $manual")
        }
        AppPreferences.set(AppPreferences.POWER_MENU_SAVED_LONG_PRESS, "")
        Log.i(TAG, "restored $SETTING=$saved")
        null
    }
}
