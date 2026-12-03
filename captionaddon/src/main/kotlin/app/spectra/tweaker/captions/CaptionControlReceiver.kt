// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.captions

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Signature-protected receiver for start, stop, and state queries from the main Spectra app. */
class CaptionControlReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            ACTION_START -> {
                if (!LiveCaptionService.isRunning.value) {
                    context.startActivity(
                        Intent(context, LiveCaptionConsentActivity::class.java)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                    )
                }
            }
            ACTION_STOP -> LiveCaptionService.stop(context)
            ACTION_QUERY_STATE -> LiveCaptionService.broadcastState(context, LiveCaptionService.isRunning.value)
        }
    }

    companion object {
        const val ACTION_START = "app.spectra.tweaker.captions.ACTION_START"
        const val ACTION_STOP = "app.spectra.tweaker.captions.ACTION_STOP"
        const val ACTION_QUERY_STATE = "app.spectra.tweaker.captions.ACTION_QUERY_STATE"
        const val ACTION_STATE_CHANGED = "app.spectra.tweaker.captions.ACTION_STATE_CHANGED"
        const val EXTRA_RUNNING = "running"
        const val MAIN_APP_PACKAGE = "app.spectra.tweaker"
        const val PERMISSION_CAPTION_CONTROL = "app.spectra.tweaker.permission.CAPTION_CONTROL"
    }
}
