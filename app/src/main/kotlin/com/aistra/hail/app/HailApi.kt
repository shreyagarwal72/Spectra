// SPDX-License-Identifier: GPL-3.0-or-later
package com.aistra.hail.app

import android.content.ComponentName
import android.content.Intent
import com.aistra.hail.HailApp.Companion.app
import com.aistra.hail.ui.api.ApiActivity

object HailApi {
    const val ACTION_LAUNCH              = "com.coolappstore.spectra.action.LAUNCH"
    const val ACTION_FREEZE              = "com.coolappstore.spectra.action.FREEZE"
    const val ACTION_UNFREEZE            = "com.coolappstore.spectra.action.UNFREEZE"
    const val ACTION_FREEZE_TAG          = "com.coolappstore.spectra.action.FREEZE_TAG"
    const val ACTION_UNFREEZE_TAG        = "com.coolappstore.spectra.action.UNFREEZE_TAG"
    const val ACTION_FREEZE_ALL          = "com.coolappstore.spectra.action.FREEZE_ALL"
    const val ACTION_UNFREEZE_ALL        = "com.coolappstore.spectra.action.UNFREEZE_ALL"
    const val ACTION_FREEZE_NON_WHITELISTED = "com.coolappstore.spectra.action.FREEZE_NON_WHITELISTED"
    const val ACTION_FREEZE_AUTO         = "com.coolappstore.spectra.action.FREEZE_AUTO"
    const val ACTION_LOCK                = "com.coolappstore.spectra.action.LOCK"
    const val ACTION_LOCK_FREEZE         = "com.coolappstore.spectra.action.LOCK_FREEZE"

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
