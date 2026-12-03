// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.fakecall

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class FakeCallAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val config = FakeCallConfig.fromBundle(intent?.getBundleExtra(EXTRA_CONFIG))
        if (config.number.isBlank() && config.name.isBlank()) return
        FakeCallLauncher.launchNow(context, config)
    }

    companion object {
        const val EXTRA_CONFIG = "extra_fake_call_config"
    }
}
