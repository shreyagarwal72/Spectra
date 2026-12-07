// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.captions.m3e

/**
 * The captions add-on ships without Spectra's tap-sound engine (keeps the APK small), so the ported
 * M3E components call this silent stand-in. Same names as app.spectra.tweaker.utils so the kit
 * files stay identical to the main app apart from their package.
 */
enum class Sfx { CLICK, TOGGLE_ON, TOGGLE_OFF, SELECT, SLIDER_TICK, NAV, BACK, OPEN, REFRESH, CONFIRM, SUCCESS, ERROR }

object SpectraSounds {
    @Suppress("UNUSED_PARAMETER")
    fun play(sfx: Sfx) = Unit
}

object SpectraLog {
    fun w(tag: String, msg: String, t: Throwable? = null) {
        android.util.Log.w(tag, msg, t)
    }
}
