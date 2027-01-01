// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.shared

/** Back-tap action ids and labels, shared by both UIs. */
fun backTapActions(appName: String): List<Pair<String, String>> = listOf(
    "torch" to "Toggle Flashlight",
    "screenshot" to "Take Screenshot",
    "notifications" to "Expand Notifications",
    "quick_settings" to "Quick Settings",
    "media_play_pause" to "Play / Pause Media",
    "volume_panel" to "Open Volume Panel",
    "home" to "Go Home",
    "recents" to "Recents",
    "app" to if (appName.isNotEmpty()) "Launch: $appName" else "Launch App",
)
