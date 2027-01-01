// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.shared

import android.content.Context
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import app.spectra.tweaker.features.mixedaudio.AudioFocusMode
import app.spectra.tweaker.features.mixedaudio.MixedAudioAppState
import app.spectra.tweaker.features.mixedaudio.MixedAudioHelper
import app.spectra.tweaker.shizuku.ShizukuManager
import app.spectra.tweaker.utils.SpectraSounds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Mixed Audio state and actions. No UI here. */
class MixedAudioController(private val context: Context, private val scope: CoroutineScope) {
    var loading by mutableStateOf(true)
    var states by mutableStateOf<List<MixedAudioAppState>>(emptyList())
        private set
    var query by mutableStateOf("")

    val filtered: List<MixedAudioAppState>
        get() = if (query.isBlank()) states else states.filter {
            it.appName.contains(query, ignoreCase = true) || it.packageName.contains(query, ignoreCase = true)
        }

    fun reload() {
        scope.launch {
            loading = true
            states = withContext(Dispatchers.IO) { MixedAudioHelper.loadAppStates(context) }
            loading = false
        }
    }

    fun restoreAll() {
        scope.launch {
            withContext(Dispatchers.IO) { MixedAudioHelper.restoreAll(states) }
            SpectraSounds.toastText(context, "Restored all audio appops", Toast.LENGTH_SHORT).show()
            reload()
        }
    }

    fun setMuted(packageName: String, muted: Boolean) {
        scope.launch {
            withContext(Dispatchers.IO) { MixedAudioHelper.setMuted(packageName, muted) }
            states = states.map { if (it.packageName == packageName) it.copy(isMuted = muted) else it }
        }
    }

    fun setFocusMode(packageName: String, mode: AudioFocusMode) {
        scope.launch {
            withContext(Dispatchers.IO) { MixedAudioHelper.setFocusMode(packageName, mode) }
            states = states.map { if (it.packageName == packageName) it.copy(focusMode = mode) else it }
        }
    }
}

@Composable
fun rememberMixedAudioController(): MixedAudioController {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val controller = remember { MixedAudioController(context, scope) }
    val ready by ShizukuManager.readyFlow.collectAsState()
    LaunchedEffect(Unit) { ShizukuManager.refreshState() }
    LaunchedEffect(ready) { if (ready) controller.reload() else controller.loading = false }
    return controller
}
