// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.fakecall

import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.provider.Settings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

/**
 * Foreground service for a fake call. It keeps the call alive, owns the CallStyle notification
 * (which is also what shows the call chip in the status bar) and opens [FakeCallActivity].
 * Used by both engines: the standalone engine starts it directly, the Telecom engine starts it
 * from [FakeConnection.onShowIncomingCallUi].
 */
class FakeCallService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var observer: Job? = null

    companion object {
        const val ACTION_START = "app.spectra.tweaker.fakecall.START"
        const val ACTION_SHOW = "app.spectra.tweaker.fakecall.SHOW"
        const val ACTION_ANSWER = "app.spectra.tweaker.fakecall.ANSWER"
        const val ACTION_DECLINE = "app.spectra.tweaker.fakecall.DECLINE"
        const val ACTION_END = "app.spectra.tweaker.fakecall.END"
        private const val EXTRA_CONFIG = "config"

        fun startStandalone(ctx: Context, config: FakeCallConfig) {
            val intent = Intent(ctx, FakeCallService::class.java).setAction(ACTION_START)
                .putExtra(EXTRA_CONFIG, config.toBundle())
            ctx.startForegroundService(intent)
        }

        /** Telecom engine: the connection already registered the call with the controller. */
        fun show(ctx: Context) {
            ctx.startForegroundService(Intent(ctx, FakeCallService::class.java).setAction(ACTION_SHOW))
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        FakeCallNotifications.ensureChannels(this)
        val action = intent?.action
        when (action) {
            ACTION_START -> FakeCallController.begin(
                this,
                FakeCallConfig.fromBundle(intent.getBundleExtra(EXTRA_CONFIG)),
                null,
            )
            ACTION_ANSWER -> FakeCallController.answer()
            ACTION_DECLINE -> FakeCallController.decline()
            ACTION_END -> FakeCallController.end(EndReason.LOCAL)
        }

        val st = FakeCallController.state.value
        val notification = if (st != null && st.phase != CallPhase.ENDED) {
            FakeCallNotifications.build(this, st)
        } else {
            FakeCallNotifications.placeholder(this)
        }
        startForeground(FakeCallNotifications.ID_CALL, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_PHONE_CALL)

        if (st == null) {
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }
        if (action == ACTION_START || action == ACTION_SHOW) launchUi()
        observe()
        return START_NOT_STICKY
    }

    private fun observe() {
        if (observer?.isActive == true) return
        observer = scope.launch {
            FakeCallController.state
                .distinctUntilChanged { old, new ->
                    (old == null) == (new == null) && old?.phase == new?.phase && old?.onHold == new?.onHold
                }
                .collect { s ->
                    if (s == null) {
                        stopForeground(STOP_FOREGROUND_REMOVE)
                        stopSelf()
                    } else if (s.phase != CallPhase.ENDED) {
                        getSystemService(NotificationManager::class.java)
                            .notify(FakeCallNotifications.ID_CALL, FakeCallNotifications.build(this@FakeCallService, s))
                    }
                }
        }
    }

    /** Wakes the screen and opens the call screen; the full-screen intent is the fallback. */
    @Suppress("DEPRECATION")
    private fun launchUi() {
        runCatching {
            val pm = getSystemService(PowerManager::class.java)
            pm.newWakeLock(
                PowerManager.FULL_WAKE_LOCK or PowerManager.ACQUIRE_CAUSES_WAKEUP or PowerManager.ON_AFTER_RELEASE,
                "spectra:fakecall",
            ).acquire(10_000L)
        }
        runCatching {
            startActivity(
                Intent(this, FakeCallActivity::class.java).addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP or
                        Intent.FLAG_ACTIVITY_REORDER_TO_FRONT,
                ),
            )
        }
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}
