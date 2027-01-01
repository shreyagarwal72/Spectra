// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.screens

import app.spectra.tweaker.i18n.trText
import android.app.KeyguardManager
import android.content.Context
import android.hardware.biometrics.BiometricManager.Authenticators
import android.hardware.biometrics.BiometricPrompt
import android.os.CancellationSignal
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.NavController

private fun verify(context: Context, onSuccess: () -> Unit, onFail: () -> Unit) {
    // Without a screen lock there is nothing to verify against.
    if (!context.getSystemService(KeyguardManager::class.java).isDeviceSecure) return onSuccess()
    BiometricPrompt.Builder(context)
        .setTitle(trText("Unlock security settings"))
        .setAllowedAuthenticators(Authenticators.BIOMETRIC_WEAK or Authenticators.DEVICE_CREDENTIAL)
        .build()
        .authenticate(
            CancellationSignal(), context.mainExecutor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) = onSuccess()
                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) = onFail()
            },
        )
}

/** Shows [content] only after the screen lock is verified; cancelling goes back. */
@Composable
fun SecurityGate(navController: NavController, content: @Composable () -> Unit) {
    val context = LocalContext.current
    var unlocked by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        verify(context, onSuccess = { unlocked = true }, onFail = { navController.popBackStack() })
    }
    if (unlocked) content()
}
