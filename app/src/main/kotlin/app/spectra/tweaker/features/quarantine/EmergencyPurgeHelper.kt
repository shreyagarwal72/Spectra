// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.quarantine

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build

/**
 * Clears sensitive clipboard contents and temporary cache files during an emergency purge.
 */
object EmergencyPurgeHelper {

    fun purge(context: Context) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        if (cm != null) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                runCatching { cm.clearPrimaryClip() }
            } else {
                runCatching { cm.setPrimaryClip(ClipData.newPlainText("", "")) }
            }
        }
        runCatching { context.cacheDir.deleteRecursively() }
    }
}
