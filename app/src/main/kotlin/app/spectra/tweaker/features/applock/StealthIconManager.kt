// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.applock

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager

/**
 * Switches between Spectra's default launcher icon and a disguised utility alias.
 */
object StealthIconManager {

    private const val DEFAULT_ALIAS = "app.spectra.tweaker.MainActivity"
    private const val STEALTH_ALIAS = "app.spectra.tweaker.StealthAlias"

    fun setStealthEnabled(context: Context, stealth: Boolean) {
        val pm = context.packageManager
        val pkg = context.packageName
        pm.setComponentEnabledSetting(
            ComponentName(pkg, DEFAULT_ALIAS),
            if (stealth) PackageManager.COMPONENT_ENABLED_STATE_DISABLED else PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
            PackageManager.DONT_KILL_APP,
        )
        pm.setComponentEnabledSetting(
            ComponentName(pkg, STEALTH_ALIAS),
            if (stealth) PackageManager.COMPONENT_ENABLED_STATE_ENABLED else PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
            PackageManager.DONT_KILL_APP,
        )
    }
}
