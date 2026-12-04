// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.powermenu

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.service.voice.VoiceInteractionService
import android.service.voice.VoiceInteractionSession
import android.service.voice.VoiceInteractionSessionService
import android.speech.RecognitionService
import android.speech.SpeechRecognizer

/**
 * Makes Spectra a selectable digital assistant. Its only job is the power menu: when the system
 * starts an assistant session (for example from a power button long press while the global
 * setting `power_button_long_press` is set to the assistant action), the session shows the
 * Spectra power menu and ends immediately. It has no voice features.
 */
class SpectraVoiceInteractionService : VoiceInteractionService()

class SpectraVoiceSessionService : VoiceInteractionSessionService() {
    override fun onNewSession(args: Bundle?): VoiceInteractionSession = SpectraVoiceSession(this)
}

class SpectraVoiceSession(context: Context) : VoiceInteractionSession(context) {
    override fun onShow(args: Bundle?, showFlags: Int) {
        super.onShow(args, showFlags)
        PowerMenuLauncher.showOrToast(context, "assistant")
        // No assistant UI of our own: hand over to the power menu window and finish.
        hide()
        finish()
    }
}

/**
 * Some Android versions only list a voice interaction service as a default assistant when it
 * names a recognition service too. This one does nothing and reports an error to any caller.
 */
class SpectraRecognitionService : RecognitionService() {
    override fun onStartListening(recognizerIntent: Intent?, listener: Callback?) {
        try { listener?.error(SpeechRecognizer.ERROR_CLIENT) } catch (_: Exception) {}
    }

    override fun onCancel(listener: Callback?) {}

    override fun onStopListening(listener: Callback?) {}
}
