// SPDX-License-Identifier: GPL-3.0-or-later
package com.aistra.hail.app

import android.content.ComponentName
import android.content.Intent
import com.aistra.hail.HailApp.Companion.app
import com.aistra.hail.ui.api.ApiActivity

object HailApi {
    const val ACTION_LAUNCH              = "app.spectra.tweaker.action.LAUNCH"
    const val ACTION_FREEZE              = "app.spectra.tweaker.action.FREEZE"
    const val ACTION_UNFREEZE            = "app.spectra.tweaker.action.UNFREEZE"
    const val ACTION_FREEZE_TAG          = "app.spectra.tweaker.action.FREEZE_TAG"
    const val ACTION_UNFREEZE_TAG        = "app.spectra.tweaker.action.UNFREEZE_TAG"
    const val ACTION_FREEZE_ALL          = "app.spectra.tweaker.action.FREEZE_ALL"
    const val ACTION_UNFREEZE_ALL        = "app.spectra.tweaker.action.UNFREEZE_ALL"
    const val ACTION_FREEZE_NON_WHITELISTED = "app.spectra.tweaker.action.FREEZE_NON_WHITELISTED"
    const val ACTION_FREEZE_AUTO         = "app.spectra.tweaker.action.FREEZE_AUTO"
    const val ACTION_LOCK                = "app.spectra.tweaker.action.LOCK"
    const val ACTION_LOCK_FREEZE         = "app.spectra.tweaker.action.LOCK_FREEZE"

    fun getIntentForPackage(action: String, packageName: String) =
        Intent(action)
            .setComponent(ComponentName(app, ApiActivity::class.java))
            .putExtra(HailData.KEY_PACKAGE, packageName)

    fun Intent.addTag(tag: String) = putExtra(HailData.KEY_TAG, tag)

    fun getIntentForTag(action: String, tag: String) =
        Intent(action)
            .setComponent(ComponentName(app, ApiActivity::class.java))
            .addTag(tag)
}
