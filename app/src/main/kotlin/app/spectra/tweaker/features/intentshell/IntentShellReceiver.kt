// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.intentshell

import app.spectra.tweaker.features.systemsettings.SettingWriteResult
import app.spectra.tweaker.features.systemsettings.SettingsPersistence
import app.spectra.tweaker.features.systemsettings.SystemSettingsRepository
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
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap

/**
 * IntentShellReceiver — executes ADB-level Shizuku commands triggered by automation apps
 * (Tasker, MacroDroid, Automate, etc.) via broadcast action `app.spectra.tweaker.EXECUTE_SHELL`.
 *
 * Extras:
 *  - `key`: UUID key matching the key configured in IntentShellScreen
 *  - `command`: shell command string (or Intent.data URI string)
 *  - `sender` (optional): sender identifier/package for per-sender lockout tracking
 *  - `response` (optional): broadcast action to receive `response` (stdout/stderr) and `command`
 */
class IntentShellReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                AppPreferences.init(context)
                val enabled = AppPreferences.get(AppPreferences.INTENT_SHELL_ENABLED, false).first()
                if (!enabled) return@launch

                val senderId = intent.getStringExtra("sender")
                    ?: intent.`package`
                    ?: "default_sender"

                val now = System.currentTimeMillis()
                // The `sender` extra is caller-supplied, so per-sender lockout alone can be dodged by
                // rotating it. A global limiter caps total bad-key attempts regardless of sender.
                if (now < globalLockedUntil) {
                    SpectraLog.w(TAG, "IntentShell globally locked out after repeated invalid keys")
                    return@launch
                }
                val lockedUntil = senderLockouts[senderId] ?: 0L
                if (now < lockedUntil) {
                    SpectraLog.w(TAG, "Sender $senderId is currently locked out from IntentShell")
                    return@launch
                }

                val providedKey = intent.getStringExtra("key")?.replace("-", "") ?: return@launch
                val storedKey = AppPreferences.get(AppPreferences.INTENT_SHELL_KEY, "").first().replace("-", "")

                // Constant-time key comparison to prevent timing attacks
                val keyMatches = storedKey.isNotBlank() &&
                        MessageDigest.isEqual(providedKey.toByteArray(Charsets.UTF_8), storedKey.toByteArray(Charsets.UTF_8))

                if (!keyMatches) {
                    senderLockouts[senderId] = now + LOCKOUT_DURATION_MS
                    synchronized(failureLock) {
                        recentFailures.removeAll { now - it > LOCKOUT_DURATION_MS }
                        recentFailures.add(now)
                        if (recentFailures.size >= GLOBAL_MAX_FAILURES) {
                            globalLockedUntil = now + LOCKOUT_DURATION_MS
                            recentFailures.clear()
                        }
                    }
                    SpectraLog.w(TAG, "Invalid IntentShell key from $senderId; locked out for 5 minutes")
                    return@launch
                }

                // Reset failed lockout on success
                senderLockouts.remove(senderId)

                val command = intent.getStringExtra("command") ?: intent.data?.toString() ?: return@launch

                // Plain `settings get|put|delete ns key [value]` goes through the shared settings layer:
                // privilege ladder (works with only WRITE_SECURE_SETTINGS or root too), backup + undo in System Tuner.
                val settingsCmd = SystemSettingsRepository.parseCommand(command)
                val (code, out, err) = if (settingsCmd != null) {
                    runSettingsCommand(context, settingsCmd)
                } else {
                    if (!ShizukuManager.isReady()) {
                        SpectraLog.w(TAG, "Shizuku not ready for IntentShell command")
                        return@launch
                    }
                    ShizukuProcessHelper.runCommandDetailed(command)
                }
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

    private suspend fun runSettingsCommand(
        context: Context,
        cmd: SystemSettingsRepository.SettingsCommand,
    ): Triple<Int, String, String> = when (cmd.verb) {
        "get" -> Triple(0, SystemSettingsRepository.read(cmd.namespace, cmd.key, context) ?: "null", "")
        else -> {
            val value = if (cmd.verb == "delete") null else cmd.value
            if (cmd.verb == "put" && value == null) {
                Triple(1, "", "settings put needs a value")
            } else {
                val res = SystemSettingsRepository.write(cmd.namespace, cmd.key, value, context)
                if (res.ok) SettingsPersistence.updateIfPinned(cmd.namespace, cmd.key, value)
                Triple(if (res is SettingWriteResult.Blocked) 1 else 0, res.message, "")
            }
        }
    }

    companion object {
        private const val TAG = "IntentShellReceiver"
        const val ACTION_EXECUTE = "app.spectra.tweaker.EXECUTE_SHELL"
        const val LOCKOUT_DURATION_MS = 5 * 60 * 1000L

        // Per-sender in-memory lockout map to avoid global denial-of-service
        private val senderLockouts = ConcurrentHashMap<String, Long>()
        private const val GLOBAL_MAX_FAILURES = 5
        private val failureLock = Any()
        private val recentFailures = ArrayList<Long>()
        @Volatile private var globalLockedUntil = 0L
    }
}
