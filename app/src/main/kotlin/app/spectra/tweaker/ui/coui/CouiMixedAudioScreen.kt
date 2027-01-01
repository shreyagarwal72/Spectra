// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.coui

import app.spectra.tweaker.i18n.trText
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import app.spectra.tweaker.features.mixedaudio.AudioFocusMode
import app.spectra.tweaker.shizuku.ShizukuManager
import app.spectra.tweaker.ui.shared.rememberMixedAudioController
import app.spectra.tweaker.features.soundmaster.SoundMasterService
import io.github.suqi8.coui.kmp.basic.TabRow
import io.github.suqi8.coui.kmp.basic.TextField

@Composable
fun CouiMixedAudioScreen(navController: NavController) = CouiPageTheme {
    val controller = rememberMixedAudioController()
    val ready by ShizukuManager.readyFlow.collectAsState()
    val search = rememberTextFieldState()
    LaunchedEffect(search.text.toString()) { controller.query = search.text.toString() }
    val modes = AudioFocusMode.entries

    CouiScreen(title = "Mixed Audio", snow = couiSnowEnabled(), onBack = { navController.popBackStack() }) {
        if (!ready) {
            item {
                CouiSection("Shizuku required") {
                    CouiNavRow("Grant Shizuku permission", CouiIcons.Lock, "Needed to change audio focus and mute apps") {
                        ShizukuManager.requestPermission()
                    }
                }
            }
        } else {
            item {
                CouiSection("Actions") {
                    CouiNavRow("Restore all", CouiIcons.Tune, "Undo every mute and focus change") {
                        controller.restoreAll()
                    }
                }
            }
        }
        if (SoundMasterService.running) {
            item {
                CouiSection("SoundMaster is active") {
                    CouiNavRow("Do not unmute captured apps", CouiIcons.Info) {}
                }
            }
        }
        item {
            TextField(state = search, label = trText("Filter apps"), modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp))
        }
        if (controller.loading) {
            item { CouiSection("Loading apps") {} }
        }
        items(controller.filtered, key = { it.packageName }) { app ->
            CouiSection(app.appName) {
                CouiToggleRow("Muted", app.isMuted, { if (ready) controller.setMuted(app.packageName, it) },
                    CouiIcons.Volume, app.packageName)
                TabRow(
                    tabs = modes.map { trText(it.label) },
                    selectedTabIndex = modes.indexOf(app.focusMode),
                    onTabSelected = { if (ready) controller.setFocusMode(app.packageName, modes[it]) },
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                )
            }
        }
    }
}
