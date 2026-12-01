// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.temppermissions

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** Fired by the alarm that [TempPermissions] sets; takes the temporary permission back. */
class TempPermissionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val pkg = intent?.getStringExtra(EXTRA_PACKAGE) ?: return
        val perm = intent.getStringExtra(EXTRA_PERMISSION) ?: return
        val appContext = context.applicationContext
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                TempPermissions.expire(appContext, pkg, perm)
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        const val EXTRA_PACKAGE = "pkg"
        const val EXTRA_PERMISSION = "perm"
    }
}
