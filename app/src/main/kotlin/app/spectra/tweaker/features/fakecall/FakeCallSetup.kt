// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.fakecall

import android.content.Context
import app.spectra.tweaker.shizuku.ShizukuManager
import app.spectra.tweaker.shizuku.ShizukuProcessHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** One-tap setup: with Shizuku/ADB every permission Fake Call uses is granted without visiting Settings. */
object FakeCallSetup {

    /** @return true when the phone-dialer calling account is enabled afterwards. */
    suspend fun run(context: Context): Boolean = withContext(Dispatchers.IO) {
        val helper = TelecomHelper(context)
        helper.registerDialerAccount()
        if (ShizukuManager.isReady()) {
            val pkg = context.packageName
            listOf(
                helper.enableDialerCommand(),
                "pm grant $pkg android.permission.POST_NOTIFICATIONS",
                "appops set $pkg SYSTEM_ALERT_WINDOW allow",
                "appops set $pkg USE_FULL_SCREEN_INTENT allow",
                "appops set $pkg SCHEDULE_EXACT_ALARM allow",
            ).forEach { ShizukuProcessHelper.runCommand(it) }
        }
        helper.isDialerAccountEnabled()
    }
}
