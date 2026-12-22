// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.fakecall

import android.telecom.Connection
import android.telecom.ConnectionRequest
import android.telecom.ConnectionService
import android.telecom.PhoneAccountHandle
import android.telecom.TelecomManager

class FakeCallConnectionService : ConnectionService() {

    override fun onCreateIncomingConnection(
        connectionManagerPhoneAccount: PhoneAccountHandle?,
        request: ConnectionRequest?,
    ): Connection {
        val extras = request?.extras?.getBundle(TelecomManager.EXTRA_INCOMING_CALL_EXTRAS)
        val base = FakeCallConfig.fromBundle(extras)
        val engine = if (request?.accountHandle?.id == TelecomHelper.DIALER_ACCOUNT_ID) CallEngine.DIALER
            else CallEngine.TELECOM
        val number = request?.address?.schemeSpecificPart ?: base.number
        val config = base.copy(number = number, engine = engine)

        val connection = FakeConnection(this, config)
        FakeCallController.begin(this, config, connection)
        return connection
    }

    override fun onCreateIncomingConnectionFailed(
        connectionManagerPhoneAccount: PhoneAccountHandle?,
        request: ConnectionRequest?,
    ) {
        // Telecom rejected the call (e.g. a real call is in progress): ring with the standalone engine.
        val extras = request?.extras?.getBundle(TelecomManager.EXTRA_INCOMING_CALL_EXTRAS)
        FakeCallService.startStandalone(this, FakeCallConfig.fromBundle(extras).copy(engine = CallEngine.STANDALONE))
    }
}
