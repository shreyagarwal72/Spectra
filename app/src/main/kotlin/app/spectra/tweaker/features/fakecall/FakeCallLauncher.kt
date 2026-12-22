// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.fakecall

import android.content.Context

/** Entry point for starting, scheduling and cancelling fake calls with either engine. */
object FakeCallLauncher {

    fun launchNow(ctx: Context, config: FakeCallConfig) {
        when (config.engine) {
            CallEngine.TELECOM -> {
                val helper = TelecomHelper(ctx)
                val ok = helper.registerOrUpdatePhoneAccount(TelecomHelper.ACCOUNT_LABEL) &&
                    helper.triggerIncomingCall(config)
                // Telecom refused (e.g. another call is active): fall back to the standalone engine.
                if (!ok) FakeCallService.startStandalone(ctx, config)
            }
            CallEngine.DIALER -> {
                val helper = TelecomHelper(ctx)
                val ok = helper.registerDialerAccount() && helper.triggerDialerCall(config)
                if (!ok) FakeCallService.startStandalone(ctx, config.copy(engine = CallEngine.STANDALONE))
            }
            CallEngine.STANDALONE -> FakeCallService.startStandalone(ctx, config)
        }
    }

    /** @return true if scheduled with an exact alarm (or fired immediately). */
    fun schedule(ctx: Context, config: FakeCallConfig, delayMs: Long): Boolean {
        if (delayMs <= 0L) {
            launchNow(ctx, config)
            return true
        }
        return FakeCallAlarmScheduler.schedule(ctx, System.currentTimeMillis() + delayMs, config)
    }

    fun cancel(ctx: Context) = FakeCallAlarmScheduler.cancel(ctx)
}
