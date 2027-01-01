// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.coui

import io.github.suqi8.coui.kmp.icon.COUIIcons
import io.github.suqi8.coui.kmp.icon.extended.Home
import io.github.suqi8.coui.kmp.icon.extended.Info
import io.github.suqi8.coui.kmp.icon.extended.Lock
import io.github.suqi8.coui.kmp.icon.extended.Music
import io.github.suqi8.coui.kmp.icon.extended.Settings
import io.github.suqi8.coui.kmp.icon.extended.Theme
import io.github.suqi8.coui.kmp.icon.extended.Tune
import io.github.suqi8.coui.kmp.icon.extended.VolumeUp

/** The one place COUI screens take icons from. Add entries as screens are ported. */
object CouiIcons {
    val Home get() = COUIIcons.Home
    val Info get() = COUIIcons.Info
    val Lock get() = COUIIcons.Lock
    val Music get() = COUIIcons.Music
    val Settings get() = COUIIcons.Settings
    val Theme get() = COUIIcons.Theme
    val Tune get() = COUIIcons.Tune
    val Volume get() = COUIIcons.VolumeUp
}
