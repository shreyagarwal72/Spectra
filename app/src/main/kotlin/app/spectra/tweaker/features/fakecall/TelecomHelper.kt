// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.fakecall

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import android.os.Bundle
import android.os.Process
import android.os.UserManager
import android.telecom.PhoneAccount
import android.telecom.PhoneAccountHandle
import android.telecom.TelecomManager

/**
 * Registers Spectra as a self-managed calling app (CAPABILITY_SELF_MANAGED). Unlike the old
 * call-provider account, this needs no manual enabling in system settings: Telecom owns audio
 * focus, routing and Bluetooth, while Spectra draws the call screen itself.
 */
class TelecomHelper(private val context: Context) {

    private val telecomManager: TelecomManager =
        context.getSystemService(TelecomManager::class.java)

    fun accountHandle(): PhoneAccountHandle = handleFor(ACCOUNT_ID)

    private fun handleFor(id: String) =
        PhoneAccountHandle(ComponentName(context, FakeCallConnectionService::class.java), id)

    fun registerOrUpdatePhoneAccount(label: String): Boolean = runCatching {
        // The previous call-provider account used a different id and needed manual enabling.
        runCatching { telecomManager.unregisterPhoneAccount(handleFor(LEGACY_ACCOUNT_ID)) }
        val account = PhoneAccount.Builder(accountHandle(), label)
            .setCapabilities(PhoneAccount.CAPABILITY_SELF_MANAGED)
            .addSupportedUriScheme(PhoneAccount.SCHEME_TEL)
            .build()
        telecomManager.registerPhoneAccount(account)
        true
    }.getOrDefault(false)

    private fun dialerHandle() = handleFor(DIALER_ACCOUNT_ID)

    fun registerDialerAccount(): Boolean = runCatching {
        telecomManager.registerPhoneAccount(
            PhoneAccount.Builder(dialerHandle(), ACCOUNT_LABEL)
                .setCapabilities(PhoneAccount.CAPABILITY_CALL_PROVIDER)
                .addSupportedUriScheme(PhoneAccount.SCHEME_TEL)
                .build(),
        )
        true
    }.getOrDefault(false)

    fun isDialerAccountEnabled(): Boolean = runCatching {
        telecomManager.getPhoneAccount(dialerHandle())?.isEnabled == true
    }.getOrDefault(false)

    /** Shell command (needs Shizuku/ADB) that flips the "Calling accounts" switch for the user. */
    fun enableDialerCommand(): String {
        val user = context.getSystemService(UserManager::class.java).getSerialNumberForUser(Process.myUserHandle())
        val component = dialerHandle().componentName.flattenToString()
        return "telecom set-phone-account-enabled '$component' $DIALER_ACCOUNT_ID $user"
    }

    /** Throws inside when the account is not enabled, so the caller can fall back. */
    fun triggerDialerCall(config: FakeCallConfig): Boolean = trigger(dialerHandle(), config)

    fun isAccountEnabled(): Boolean = runCatching {
        telecomManager.getPhoneAccount(accountHandle()) != null
    }.getOrDefault(false)

    fun triggerIncomingCall(config: FakeCallConfig): Boolean = trigger(accountHandle(), config)

    private fun trigger(handle: PhoneAccountHandle, config: FakeCallConfig): Boolean = runCatching {
        val number = config.number.trim().ifBlank { "Unknown" }
        val extras = Bundle().apply {
            putParcelable(
                TelecomManager.EXTRA_INCOMING_CALL_ADDRESS,
                Uri.fromParts(PhoneAccount.SCHEME_TEL, number, null),
            )
            putBundle(TelecomManager.EXTRA_INCOMING_CALL_EXTRAS, config.toBundle())
        }
        telecomManager.addNewIncomingCall(handle, extras)
        true
    }.getOrDefault(false)

    companion object {
        const val ACCOUNT_ID = "fake_call_self_managed"
        const val DIALER_ACCOUNT_ID = "fake_call_dialer"
        const val LEGACY_ACCOUNT_ID = "fake_call_provider_account"
        const val ACCOUNT_LABEL = "Spectra Fake Call"
    }
}
