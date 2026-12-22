// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.fakecall

import android.content.Context
import android.net.Uri
import android.telecom.CallAudioState
import android.telecom.Connection
import android.telecom.DisconnectCause
import android.telecom.PhoneAccount
import android.telecom.TelecomManager

/**
 * Self-managed Telecom connection for a fake call. It holds no UI or audio of its own: every
 * callback is forwarded to [FakeCallController], which is what the call screen also drives.
 */
class FakeConnection(
    private val context: Context,
    val config: FakeCallConfig,
) : Connection() {

    init {
        val selfManaged = config.engine != CallEngine.DIALER
        if (selfManaged) setConnectionProperties(PROPERTY_SELF_MANAGED)
        setAddress(
            Uri.fromParts(PhoneAccount.SCHEME_TEL, config.number, null),
            TelecomManager.PRESENTATION_ALLOWED,
        )
        setCallerDisplayName(config.displayName, TelecomManager.PRESENTATION_ALLOWED)
        setConnectionCapabilities(CAPABILITY_MUTE or CAPABILITY_HOLD or CAPABILITY_SUPPORT_HOLD)
        setAudioModeIsVoip(selfManaged)
        setRinging()
    }

    /** Telecom asks a self-managed app to show its own incoming-call UI. */
    override fun onShowIncomingCallUi() {
        FakeCallService.show(context)
    }

    override fun onAnswer() = FakeCallController.answerFrom(this)
    override fun onReject() = FakeCallController.declineFrom(this)
    override fun onReject(replyMessage: String?) = FakeCallController.declineFrom(this)
    override fun onDisconnect() = FakeCallController.disconnectFrom(this)
    override fun onAbort() = FakeCallController.disconnectFrom(this)
    override fun onSilence() = FakeCallController.silenceFrom(this)

    override fun onHold() {
        setOnHold()
        FakeCallController.onSystemHold(this, true)
    }

    override fun onUnhold() {
        setActive()
        FakeCallController.onSystemHold(this, false)
    }

    @Suppress("DEPRECATION", "OVERRIDE_DEPRECATION")
    override fun onCallAudioStateChanged(state: CallAudioState) {
        super.onCallAudioStateChanged(state)
        FakeCallController.onRouteChanged(
            conn = this,
            speaker = state.route and CallAudioState.ROUTE_SPEAKER != 0,
            bluetooth = state.route and CallAudioState.ROUTE_BLUETOOTH != 0,
            bluetoothAvailable = state.supportedRouteMask and CallAudioState.ROUTE_BLUETOOTH != 0,
        )
    }

    /** Cycles earpiece -> Bluetooth -> speaker -> wired headset, skipping unavailable routes. */
    @Suppress("DEPRECATION")
    fun cycleAudioRoute() {
        val st = callAudioState ?: return
        val order = intArrayOf(
            CallAudioState.ROUTE_EARPIECE,
            CallAudioState.ROUTE_WIRED_HEADSET,
            CallAudioState.ROUTE_BLUETOOTH,
            CallAudioState.ROUTE_SPEAKER,
        ).filter { st.supportedRouteMask and it != 0 }
        if (order.size < 2) return
        val current = order.indexOfFirst { st.route and it != 0 }
        setAudioRoute(order[(current + 1).mod(order.size)])
    }

    fun finish(reason: EndReason) {
        val code = when (reason) {
            EndReason.DECLINED -> DisconnectCause.REJECTED
            EndReason.MISSED -> DisconnectCause.MISSED
            else -> DisconnectCause.LOCAL
        }
        setDisconnected(DisconnectCause(code))
        destroy()
    }
}
