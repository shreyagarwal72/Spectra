// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.activitystudio

import app.spectra.tweaker.utils.SpectraSounds
import android.app.Activity
import android.os.Bundle
import android.widget.Toast
import kotlin.concurrent.thread

/**
 * Invisible trampoline behind pinned shortcuts to private activities. Not exported: only
 * shortcuts that Spectra itself pinned can reach it, so other apps cannot borrow Shizuku through it.
 */
class LaunchProxyActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val i = intent
        if (i?.action != ActivityStudioHelper.ACTION_PROXY_LAUNCH) { finish(); return }
        val flat = i.getStringArrayExtra(ActivityStudioHelper.EXTRA_EXTRAS) ?: emptyArray()
        val spec = LaunchSpec(
            packageName = i.getStringExtra(ActivityStudioHelper.EXTRA_PKG).orEmpty(),
            className = i.getStringExtra(ActivityStudioHelper.EXTRA_CLS).orEmpty(),
            action = i.getStringExtra(ActivityStudioHelper.EXTRA_ACTION).orEmpty(),
            data = i.getStringExtra(ActivityStudioHelper.EXTRA_DATA).orEmpty(),
            mimeType = i.getStringExtra(ActivityStudioHelper.EXTRA_TYPE).orEmpty(),
            category = i.getStringExtra(ActivityStudioHelper.EXTRA_CATEGORY).orEmpty(),
            extras = flat.toList().chunked(2).filter { it.size == 2 }.map { it[0] to it[1] },
        )
        val app = applicationContext
        thread(name = "ActivityStudioProxy") {
            val result = ActivityStudioHelper.launch(app, spec)
            android.os.Handler(android.os.Looper.getMainLooper()).post {
                if (result is LaunchResult.Failed) {
                    SpectraSounds.toastText(app, result.message, Toast.LENGTH_LONG).show()
                }
                finish()
            }
        }
    }
}
