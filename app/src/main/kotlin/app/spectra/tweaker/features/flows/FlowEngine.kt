// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.flows

import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.os.Build
import androidx.core.app.NotificationCompat
import app.spectra.tweaker.SpectraApp
import app.spectra.tweaker.shizuku.ShizukuManager
import app.spectra.tweaker.shizuku.ShizukuProcessHelper
import app.spectra.tweaker.utils.FlashlightUtil
import app.spectra.tweaker.utils.SpectraLog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Runs user-defined "Flows" (trigger → action). Hosted by SpectraForegroundService, which pushes
 * the current rule list through [update]. One dynamic receiver is registered for the union of
 * the enabled rules' triggers, so nothing is listening when no flow is enabled.
 */
class FlowEngine(private val context: Context) {

    private val appContext = context.applicationContext
    private val scope = CoroutineScope(Dispatchers.Default + SupervisorJob())
    private val lastRun = HashMap<String, Long>()

    @Volatile private var rules: List<FlowRule> = emptyList()
    private var receiver: BroadcastReceiver? = null
    private var registeredActions: Set<String> = emptySet()

    fun update(newRules: List<FlowRule>) {
        rules = newRules.filter { it.enabled }
        val needed = rules.map { it.trigger.intentAction }.toSet()
        if (needed == registeredActions && (receiver != null || needed.isEmpty())) return
        unregister()
        if (needed.isEmpty()) return
        val r = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context, intent: Intent) = handle(intent)
        }
        val filter = IntentFilter().apply { needed.forEach { addAction(it) } }
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                appContext.registerReceiver(r, filter, Context.RECEIVER_NOT_EXPORTED)
            } else {
                @Suppress("UnspecifiedRegisterReceiverFlag")
                appContext.registerReceiver(r, filter)
            }
            receiver = r
            registeredActions = needed
        } catch (e: Exception) {
            SpectraLog.w(TAG, "Could not register flow receiver", e)
        }
    }

    fun stop() {
        unregister()
        rules = emptyList()
        scope.cancel()
    }

    private fun unregister() {
        receiver?.let { try { appContext.unregisterReceiver(it) } catch (_: Exception) {} }
        receiver = null
        registeredActions = emptySet()
    }

    private fun handle(intent: Intent) {
        val action = intent.action ?: return
        val matching = rules.filter { rule ->
            rule.trigger.intentAction == action && when (rule.trigger) {
                FlowTrigger.HEADSET_PLUGGED -> intent.getIntExtra("state", -1) == 1
                FlowTrigger.HEADSET_UNPLUGGED -> intent.getIntExtra("state", -1) == 0
                else -> true
            }
        }
        val now = System.currentTimeMillis()
        for (rule in matching) {
            // Debounce: some broadcasts (headset, ACL) can fire several times in a row.
            val prev = lastRun[rule.id] ?: 0L
            if (now - prev < DEBOUNCE_MS) continue
            lastRun[rule.id] = now
            scope.launch {
                try { execute(rule) } catch (e: Exception) {
                    SpectraLog.w(TAG, "Flow '${rule.name}' failed", e)
                }
            }
        }
    }

    private fun execute(rule: FlowRule) {
        val param = rule.param.trim()
        when (rule.action) {
            FlowAction.TORCH_ON -> setTorch(true)
            FlowAction.TORCH_OFF -> setTorch(false)
            FlowAction.RINGER_NORMAL -> setRinger(AudioManager.RINGER_MODE_NORMAL)
            FlowAction.RINGER_VIBRATE -> setRinger(AudioManager.RINGER_MODE_VIBRATE)
            FlowAction.RINGER_SILENT -> setRinger(AudioManager.RINGER_MODE_SILENT)
            FlowAction.DND_ON -> setDnd(NotificationManager.INTERRUPTION_FILTER_NONE)
            FlowAction.DND_OFF -> setDnd(NotificationManager.INTERRUPTION_FILTER_ALL)
            FlowAction.MEDIA_VOLUME -> setMediaVolume(param.toIntOrNull())
            FlowAction.LAUNCH_APP -> launchApp(param)
            FlowAction.LAUNCH_ACTIVITY -> launchActivity(param)
            FlowAction.NOTIFY -> notify(rule, param)
            FlowAction.SHELL -> runShell(param)
        }
    }

    private fun setTorch(on: Boolean) {
        val cm = appContext.getSystemService(Context.CAMERA_SERVICE) as CameraManager
        val id = FlashlightUtil.getTorchCameraId(appContext) ?: return
        cm.setTorchMode(id, on)
    }

    private fun setRinger(mode: Int) {
        val am = appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        // Silent/vibrate can throw if DND policy access is missing; Normal is always allowed.
        am.ringerMode = mode
    }

    private fun setDnd(filter: Int) {
        val nm = appContext.getSystemService(NotificationManager::class.java) ?: return
        if (!nm.isNotificationPolicyAccessGranted) {
            SpectraLog.w(TAG, "DND flow skipped: notification policy access not granted", null)
            return
        }
        nm.setInterruptionFilter(filter)
    }

    private fun setMediaVolume(percent: Int?) {
        if (percent == null) return
        val am = appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        am.setStreamVolume(AudioManager.STREAM_MUSIC, (max * percent.coerceIn(0, 100)) / 100, 0)
    }

    private fun launchApp(pkg: String) {
        if (pkg.isBlank()) return
        val intent = appContext.packageManager.getLaunchIntentForPackage(pkg) ?: return
        // Background launches need the "Display over other apps" permission Spectra already uses.
        appContext.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    private fun launchActivity(component: String) {
        val spec = app.spectra.tweaker.features.activitystudio.ActivityStudioHelper.parseComponent(component) ?: return
        val result = app.spectra.tweaker.features.activitystudio.ActivityStudioHelper.launch(appContext, spec)
        if (result is app.spectra.tweaker.features.activitystudio.LaunchResult.Failed) {
            SpectraLog.w(TAG, "Launch activity flow failed: ${result.message}", null)
        }
    }

    private fun notify(rule: FlowRule, text: String) {
        val nm = appContext.getSystemService(NotificationManager::class.java) ?: return
        nm.notify(
            NOTIF_BASE + (rule.id.hashCode() and 0xFFFF),
            NotificationCompat.Builder(appContext, SpectraApp.CHANNEL_ALERTS)
                .setContentTitle(rule.name)
                .setContentText(text.ifBlank { rule.trigger.label })
                .setSmallIcon(android.R.drawable.ic_menu_manage)
                .setAutoCancel(true)
                .build()
        )
    }

    private fun runShell(command: String) {
        if (command.isBlank()) return
        if (!ShizukuManager.isReady()) {
            SpectraLog.w(TAG, "Shell flow skipped: Shizuku not ready", null)
            return
        }
        ShizukuProcessHelper.runCommand(command)
    }

    companion object {
        private const val TAG = "FlowEngine"
        private const val DEBOUNCE_MS = 1500L
        private const val NOTIF_BASE = 41000
    }
}
