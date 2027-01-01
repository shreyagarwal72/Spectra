// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.shared

import app.spectra.tweaker.i18n.trText
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import app.spectra.tweaker.features.fps.LiveFpsService
import app.spectra.tweaker.shizuku.ShizukuManager

/** Starts or stops the FPS overlay, asking for whatever is missing first. */
fun setLiveFps(context: Context, enable: Boolean, shizukuReady: Boolean) {
    if (!enable) {
        LiveFpsService.stop(context)
    } else if (!shizukuReady) {
        ShizukuManager.requestPermission()
        Toast.makeText(context, trText("Start Shizuku and allow Spectra first"), Toast.LENGTH_LONG).show()
    } else if (!Settings.canDrawOverlays(context)) {
        Toast.makeText(context, trText("Allow \"Display over other apps\" for Spectra first"), Toast.LENGTH_LONG).show()
        context.startActivity(
            Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    } else {
        LiveFpsService.start(context)
    }
}
