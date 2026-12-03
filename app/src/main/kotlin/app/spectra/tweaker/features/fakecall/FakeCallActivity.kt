// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.fakecall

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import app.spectra.tweaker.data.AppPreferences
import app.spectra.tweaker.ui.m3e.SpectraExpressiveTheme

/**
 * Full-screen call UI for both engines. It shows over the lock screen and turns the screen on,
 * which a WindowManager overlay cannot do on modern Android. Back / minimize sends it to the
 * background; the ongoing-call notification (the status bar call chip) brings it back.
 */
class FakeCallActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setShowWhenLocked(true)
        setTurnScreenOn(true)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        enableEdgeToEdge()

        if (FakeCallController.state.value == null) {
            finish()
            return
        }

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                moveTaskToBack(true)
            }
        })

        val actions = ControllerActions(onMinimize = { moveTaskToBack(true) })
        setContent {
            val dynamic by AppPreferences.get(AppPreferences.DYNAMIC_COLOR, true).collectAsState(initial = true)
            val state by FakeCallController.state.collectAsState()
            val current = state
            LaunchedEffect(current == null) {
                if (current == null) finish()
            }
            SpectraExpressiveTheme(dynamicColor = dynamic) {
                if (current != null) FakeCallRoot(current, actions)
            }
        }
    }
}
