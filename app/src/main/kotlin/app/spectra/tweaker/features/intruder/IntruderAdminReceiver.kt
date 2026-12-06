// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.intruder

import android.app.admin.DeviceAdminReceiver
import android.content.Context
import android.content.Intent
import android.os.UserHandle

/** Only watches unlock attempts (see res/xml/intruder_admin.xml). */
class IntruderAdminReceiver : DeviceAdminReceiver() {
    override fun onPasswordFailed(context: Context, intent: Intent, user: UserHandle) {
        val appCtx = context.applicationContext
        IntruderService.onFailedUnlock(appCtx)
        FailedUnlockTracker.recordFailure(appCtx)
        ScreenWakeLogger.logEvent(appCtx, "FAILED_UNLOCK")
    }

    override fun onPasswordSucceeded(context: Context, intent: Intent, user: UserHandle) {
        FailedUnlockTracker.reset(context.applicationContext)
    }
}
