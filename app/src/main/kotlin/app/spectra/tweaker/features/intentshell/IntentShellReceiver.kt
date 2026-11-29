// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.intentshell

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import app.spectra.tweaker.data.AppPreferences
import app.spectra.tweaker.shizuku.ShizukuManager
import app.spectra.tweaker.shizuku.ShizukuProcessHelper
import app.spectra.tweaker.utils.SpectraLog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * IntentShellReceiver — executes ADB-level Shizuku commands triggered by automation apps
 * (Tasker, MacroDroid, Automate, etc.) via broadcast action `app.spectra.tweaker.EXECUTE_SHELL`.
 *
 * Extras:
 *  - `key`: UUID key matching the key configured in IntentShellScreen
 *  - `command`: shell command string (or Intent.data URI string)
 *  - `response` (optional): broadcast action to receive `response` (stdout/stderr) and `command`
 */
class IntentShellReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                AppPreferences.init(context)
                val enabled = AppPreferences.get(AppPreferences.INTENT_SHELL_ENABLED, false).first()
                val lockUntil = AppPreferences.get(AppPreferences.INTENT_SHELL_LOCK_UNTIL, 0L).first()
                if (!enabled || lockUntil > System.currentTimeMillis()) return@launch

                val providedKey = intent.getStringExtra("key")?.replace("-", "") ?: return@launch
                val storedKey = AppPreferences.get(AppPreferences.INTENT_SHELL_KEY, "").first().replace("-", "")
                if (storedKey.isBlank() || storedKey != providedKey) {
                    AppPreferences.set(
                        AppPreferences.INTENT_SHELL_LOCK_UNTIL,
                        System.currentTimeMillis() + LOCKOUT_DURATION_MS
                    )
                    SpectraLog.w(TAG, "Invalid IntentShell key; locked for 5 minutes")
                    return@launch
                }

                val command = intent.getStringExtra("command") ?: intent.data?.toString() ?: return@launch
                if (!ShizukuManager.isReady()) {
                    SpectraLog.w(TAG, "Shizuku not ready for IntentShell command")
                    return@launch
                }

                val (code, out, err) = ShizukuProcessHelper.runCommandDetailed(command)
                val responseAction = intent.getStringExtra("response")
                val resultText = when {
                    err.isNotBlank() && out.isNotBlank() -> "$out\n$err"
                    err.isNotBlank() -> err
                    else -> out
                }
                if (!responseAction.isNullOrBlank()) {
                    context.sendBroadcast(Intent(responseAction).apply {
                        putExtra("response", resultText)
                        putExtra("command", command)
                        putExtra("exit_code", code)
                    })
                }
            } catch (e: Exception) {
                SpectraLog.e(TAG, "IntentShell error: ${e.message}")
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        private const val TAG = "IntentShellReceiver"
        const val ACTION_EXECUTE = "app.spectra.tweaker.EXECUTE_SHELL"
        const val LOCKOUT_DURATION_MS = 5 * 60 * 1000L
    }
}
