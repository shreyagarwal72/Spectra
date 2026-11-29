// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.universalpip

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class PipReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        Thread {
            try {
                PipHelper.toggleOrShowControls(context)
            } finally {
                pending.finish()
            }
        }.start()
    }
}
