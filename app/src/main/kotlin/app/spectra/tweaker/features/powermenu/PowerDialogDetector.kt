// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.powermenu

import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Recognises the system power dialog without guessing its names.
 *
 * Every window-state change is logged (in memory for the settings screen and to logcat with tag
 * `SpectraPowerMenu`). "Learn power dialog" then stores the package, class and title of the first
 * foreign window that appears after the user long-presses the power button. Cover mode only fires
 * on an exact match with what was learned, so no other system window can trigger it.
 */
object PowerDialogDetector {
    private const val TAG = "SpectraPowerMenu"
    private const val MAX_LOG = 40
    const val LEARN_WINDOW_MS = 15_000L
    private const val DEBOUNCE_MS = 2_000L
    private const val BYPASS_MS = 4_000L

    class Entry(val time: Long, val pkg: String, val cls: String, val text: String)

    class Signature(val pkg: String, val cls: String, val text: String) {
        val isEmpty get() = pkg.isEmpty() || cls.isEmpty()
    }

    private val _log = MutableStateFlow<List<Entry>>(emptyList())
    val log: StateFlow<List<Entry>> = _log.asStateFlow()

    private val _learning = MutableStateFlow(false)
    val learning: StateFlow<Boolean> = _learning.asStateFlow()

    /** Set by the accessibility service from preferences. */
    @Volatile var signature: Signature = Signature("", "", "")

    private var learnStart = 0L
    private var powerDownAt = 0L
    private var lastFire = 0L
    private var bypassUntil = 0L

    private val genericClasses = setOf(
        "android.app.Dialog", "android.widget.FrameLayout", "android.view.View",
        "android.widget.LinearLayout", "android.app.AlertDialog", "android.view.ViewGroup",
    )

    fun startLearning() {
        learnStart = SystemClock.elapsedRealtime()
        powerDownAt = 0L
        _learning.value = true
        Log.i(TAG, "learning started")
        val started = learnStart
        Handler(Looper.getMainLooper()).postDelayed({
            if (_learning.value && learnStart == started) {
                _learning.value = false
                Log.i(TAG, "learning timed out: no foreign window appeared")
            }
        }, LEARN_WINDOW_MS + 200)
    }

    fun cancelLearning() {
        _learning.value = false
    }

    fun onPowerKeyDown() {
        if (_learning.value) powerDownAt = SystemClock.elapsedRealtime()
    }

    /** Lets the next system power dialog through untouched (used by "Open system power menu"). */
    fun allowSystemDialogOnce() {
        bypassUntil = SystemClock.elapsedRealtime() + BYPASS_MS
    }

    fun record(pkg: String?, cls: String?, text: String) {
        val e = Entry(System.currentTimeMillis(), pkg.orEmpty(), cls.orEmpty(), text)
        _log.value = (listOf(e) + _log.value).take(MAX_LOG)
        Log.i(TAG, "window pkg=${e.pkg} class=${e.cls} text=\"${e.text}\"")
    }

    /**
     * Learning step. Returns the signature to store, or null if this event is not a candidate
     * (not learning, our own window, keyboard, or it appeared before the power key was pressed).
     */
    fun learnCandidate(ownPackage: String, pkg: String?, cls: String?, text: String): Signature? {
        if (!_learning.value) return null
        val now = SystemClock.elapsedRealtime()
        if (now - learnStart > LEARN_WINDOW_MS) { _learning.value = false; return null }
        if (pkg.isNullOrEmpty() || cls.isNullOrEmpty() || pkg == ownPackage) return null
        if (pkg.contains("inputmethod", true) || cls.contains("InputMethod", true)) return null
        // When the key events reach us, only accept windows that appeared after the power key.
        if (powerDownAt != 0L && now < powerDownAt) return null
        // Without key events (some ROMs) the user is told to wait on the Spectra screen, so the
        // first foreign window in the learn period is the dialog.
        _learning.value = false
        Log.i(TAG, "learned pkg=$pkg class=$cls text=\"$text\"")
        return Signature(pkg, cls, text)
    }

    /** True when this window is the learned system power dialog and it is OK to cover it now. */
    fun shouldCover(pkg: String?, cls: String?, text: String, menuShowing: Boolean): Boolean {
        val sig = signature
        if (sig.isEmpty || pkg != sig.pkg || cls != sig.cls) return false
        if (sig.cls in genericClasses && sig.text.isNotEmpty() && !text.contains(sig.text, ignoreCase = true)) return false
        val now = SystemClock.elapsedRealtime()
        if (now < bypassUntil) { Log.i(TAG, "power dialog allowed through (system menu requested)"); return false }
        if (menuShowing) return false
        if (now - lastFire < DEBOUNCE_MS) return false
        lastFire = now
        return true
    }

    /** True if the window matches the learned dialog, whether or not it will be covered. */
    fun matches(pkg: String?, cls: String?): Boolean {
        val sig = signature
        return !sig.isEmpty && pkg == sig.pkg && cls == sig.cls
    }

    /**
     * Built-in heuristic for system power dialogs before the user has run "Learn power dialog".
     * Restricted to system packages (`android` / `com.android.systemui`) and `GlobalActions` /
     * `power_shutdown` class names so normal app windows never false-trigger.
     */
    fun matchesHeuristic(pkg: String?, cls: String?): Boolean {
        val isSysPkg = pkg.isNullOrEmpty() || pkg == "android" || pkg == "com.android.systemui"
        if (!isSysPkg || cls.isNullOrEmpty()) return false
        return cls.contains("globalaction", ignoreCase = true) ||
            cls.contains("global_action", ignoreCase = true) ||
            cls.contains("power_shutdown", ignoreCase = true)
    }

    fun matchesOrHeuristic(pkg: String?, cls: String?, allowHeuristic: Boolean, ownPackage: String): Boolean {
        if (pkg == ownPackage) return false
        if (matches(pkg, cls)) return true
        return allowHeuristic && matchesHeuristic(pkg, cls)
    }

    /**
     * True when this window matches the learned signature (or the built-in heuristic when no
     * signature is learned yet and [allowHeuristic] is true) and it is OK to intercept now.
     */
    fun shouldIntercept(
        pkg: String?,
        cls: String?,
        text: String,
        busy: Boolean,
        allowHeuristic: Boolean,
        ownPackage: String,
    ): Boolean {
        if (pkg == ownPackage) return false
        val sig = signature
        val matched = if (!sig.isEmpty) {
            if (pkg != sig.pkg || cls != sig.cls) false
            else !(sig.cls in genericClasses && sig.text.isNotEmpty() && !text.contains(sig.text, ignoreCase = true))
        } else {
            allowHeuristic && matchesHeuristic(pkg, cls)
        }
        if (!matched) return false
        val now = SystemClock.elapsedRealtime()
        if (now < bypassUntil) { Log.i(TAG, "power dialog allowed through (system menu requested)"); return false }
        if (busy) return false
        if (now - lastFire < DEBOUNCE_MS) return false
        lastFire = now
        return true
    }
}
