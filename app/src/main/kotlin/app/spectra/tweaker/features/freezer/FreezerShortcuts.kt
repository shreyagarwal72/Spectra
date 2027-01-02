// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.freezer

import app.spectra.tweaker.i18n.trText
import android.content.Context
import android.content.Intent
import android.content.pm.ShortcutInfo
import android.content.pm.ShortcutManager
import android.graphics.drawable.Icon
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import app.spectra.tweaker.R
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

object FreezerShortcuts {
    const val EXTRA_PKG = "freezer_pkg"
    const val EXTRA_GROUP_ID = "freezer_group_id"

    fun pinUnfreezeShortcut(context: Context, pkg: String, label: String): Boolean {
        val sm = context.getSystemService(ShortcutManager::class.java) ?: return false
        if (!sm.isRequestPinShortcutSupported) return false
        val intent = Intent(context, FreezerShortcutActivity::class.java).apply {
            action = Intent.ACTION_VIEW
            putExtra(EXTRA_PKG, pkg)
        }
        val info = ShortcutInfo.Builder(context, "unfreeze_$pkg")
            .setShortLabel(label)
            .setLongLabel("Unfreeze & open $label")
            .setIcon(Icon.createWithResource(context, R.mipmap.ic_launcher))
            .setIntent(intent)
            .build()
        return sm.requestPinShortcut(info, null)
    }

    fun pinFreezeGroupShortcut(context: Context, groupId: String, groupName: String): Boolean {
        val sm = context.getSystemService(ShortcutManager::class.java) ?: return false
        if (!sm.isRequestPinShortcutSupported) return false
        val intent = Intent(context, FreezerShortcutActivity::class.java).apply {
            action = Intent.ACTION_VIEW
            putExtra(EXTRA_GROUP_ID, groupId)
        }
        val info = ShortcutInfo.Builder(context, "freeze_group_$groupId")
            .setShortLabel("Freeze $groupName")
            .setIcon(Icon.createWithResource(context, R.mipmap.ic_launcher))
            .setIntent(intent)
            .build()
        return sm.requestPinShortcut(info, null)
    }
}

class FreezerShortcutActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val pkg = intent.getStringExtra(FreezerShortcuts.EXTRA_PKG)
        val groupId = intent.getStringExtra(FreezerShortcuts.EXTRA_GROUP_ID)

        lifecycleScope.launch {
            if (!pkg.isNullOrBlank()) {
                if (FreezerManager.isFrozen(this@FreezerShortcutActivity, pkg)) {
                    val res = FreezerManager.unfreeze(this@FreezerShortcutActivity, pkg)
                    if (!res.ok) {
                        Toast.makeText(this@FreezerShortcutActivity, trText(res.message), Toast.LENGTH_SHORT).show()
                        finish()
                        return@launch
                    }
                    repeat(10) {
                        if (!FreezerManager.isFrozen(this@FreezerShortcutActivity, pkg)) return@repeat
                        delay(100)
                    }
                }
                val launch = packageManager.getLaunchIntentForPackage(pkg)
                if (launch != null) {
                    launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    startActivity(launch)
                } else {
                    Toast.makeText(this@FreezerShortcutActivity, trText("No launcher activity for $pkg"), Toast.LENGTH_SHORT).show()
                }
            } else if (!groupId.isNullOrBlank()) {
                val state = FreezerStore.load()
                val group = state.groups.firstOrNull { it.id == groupId }
                if (group != null && group.packages.isNotEmpty()) {
                    FreezerManager.freezeBatch(
                        this@FreezerShortcutActivity,
                        group.packages,
                        state.settings.mode,
                        state.settings.forceStop,
                    )
                    Toast.makeText(this@FreezerShortcutActivity, trText("Froze ${group.name}"), Toast.LENGTH_SHORT).show()
                }
            }
            finish()
        }
    }
}
