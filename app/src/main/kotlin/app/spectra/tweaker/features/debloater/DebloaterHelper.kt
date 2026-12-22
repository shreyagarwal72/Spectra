// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.debloater

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings

/**
 * Safety rules shared by the Debloater, the Freezer and the AI tools. The package operations
 * themselves live in [PackageEngine]; the screen's state in [DebloaterViewModel].
 */
object DebloaterHelper {
    private val ALWAYS_PROTECTED = setOf(
        "android",
        "com.android.systemui",
        "com.android.settings",
        "com.android.phone",
        "com.android.shell",
        "com.android.providers.settings",
        "com.android.providers.contacts",
        "com.android.providers.telephony",
        "com.android.packageinstaller",
        "com.google.android.packageinstaller",
        "com.android.permissioncontroller",
        "com.google.android.permissioncontroller",
        "com.android.inputmethod.latin",
        "moe.shizuku.privileged.api",
    )

    /** Packages the Debloater refuses to touch: core system, Spectra, Shizuku, the active launcher and keyboard. */
    fun protectedPackages(context: Context): Set<String> {
        val out = HashSet(ALWAYS_PROTECTED)
        out += context.packageName
        runCatching {
            val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
            context.packageManager.resolveActivity(home, PackageManager.MATCH_DEFAULT_ONLY)
                ?.activityInfo?.packageName?.let { out += it }
        }
        runCatching {
            Settings.Secure.getString(context.contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD)
                ?.substringBefore('/')?.takeIf { it.isNotBlank() }?.let { out += it }
        }
        // Removing the current dialer or SMS app can cut off calls and messages.
        runCatching { android.provider.Telephony.Sms.getDefaultSmsPackage(context)?.let { out += it } }
        runCatching {
            context.getSystemService(android.telecom.TelecomManager::class.java)
                ?.defaultDialerPackage?.let { out += it }
        }
        return out
    }
}
