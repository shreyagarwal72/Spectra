// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.coui

import app.spectra.tweaker.ui.navigation.Screen

/** Routes that have a COUI screen, and therefore get no M3E chrome in COUI mode. */
val CouiRoutes: Set<String> = setOf(
    Screen.Home.route,
    Screen.Settings.route,
    Screen.ShakeTorch.route,
    Screen.TwistCamera.route,
    Screen.LiveFps.route,
    Screen.DoubleTapBack.route,
    Screen.MixedAudio.route,
    Screen.AccessibilityManager.route,
)
