// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.applock
import app.spectra.tweaker.i18n.trText
import app.spectra.tweaker.ui.m3e.SpectraIcons

import android.content.Intent
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import app.spectra.tweaker.ui.m3e.TrText as Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import app.spectra.tweaker.ui.m3e.PetalTonalButton
import app.spectra.tweaker.ui.m3e.SpectraExpressiveTheme

/**
 * Biometric/device-credential gate displayed when a locked app is launched.
 *
 * Declared with an empty taskAffinity (see manifest) so it lives in its own task: when it finishes
 * after a successful unlock the user lands back on the locked app, not on Spectra.
 */
class AppLockGateActivity : FragmentActivity() {

    companion object {
        const val EXTRA_TARGET_PACKAGE = "target_package"
        private const val AUTHENTICATORS =
            BiometricManager.Authenticators.BIOMETRIC_WEAK or BiometricManager.Authenticators.DEVICE_CREDENTIAL
    }

    private var targetPackage by mutableStateOf("")
    private var statusText by mutableStateOf<String?>(null)
    private var authInFlight = false
    private var failedAttempts = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Keep the locked app's name and this screen out of screenshots and the recents thumbnail.
        window.setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE)
        applyTarget(intent)

        // Back used to just close the gate, which exposed the locked app underneath (a full bypass).
        // Treat it as "leave": go Home instead.
        onBackPressedDispatcher.addCallback(
            this,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() = leaveToHome()
            },
        )

        setContent {
            SpectraExpressiveTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.surface,
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            imageVector = SpectraIcons.Lock,
                            contentDescription = null,
                            modifier = Modifier.size(56.dp),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = "App Locked",
                            style = MaterialTheme.typography.headlineSmall,
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Authenticate to open ${appLabel(targetPackage)}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        statusText?.let {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = it,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                        Spacer(modifier = Modifier.height(24.dp))
                        PetalTonalButton(onClick = { promptAuth() }) {
                            Text("Unlock")
                        }
                    }
                }
            }
        }

        promptAuth()
    }

    /** singleTop: a second locked app opening while the gate is up used to keep the first app's name. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        applyTarget(intent)
        promptAuth()
    }

    override fun onStart() {
        super.onStart()
        AppLockManager.gatePackage = targetPackage.ifEmpty { null }
    }

    /** A stopped gate (Home, recents) must not keep suppressing the prompt for its package. */
    override fun onStop() {
        if (AppLockManager.gatePackage == targetPackage) AppLockManager.gatePackage = null
        super.onStop()
    }

    override fun onDestroy() {
        if (AppLockManager.gatePackage == targetPackage) AppLockManager.gatePackage = null
        super.onDestroy()
    }

    private fun applyTarget(intent: Intent?) {
        targetPackage = intent?.getStringExtra(EXTRA_TARGET_PACKAGE).orEmpty()
        AppLockManager.gatePackage = targetPackage.ifEmpty { null }
        statusText = null
    }

    private fun appLabel(pkg: String): String = runCatching {
        packageManager.getApplicationLabel(packageManager.getApplicationInfo(pkg, 0)).toString()
    }.getOrDefault(pkg)

    private fun leaveToHome() {
        startActivity(
            Intent(Intent.ACTION_MAIN)
                .addCategory(Intent.CATEGORY_HOME)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
        finish()
    }

    private fun promptAuth() {
        if (authInFlight) return
        // Fail closed with a clear message when nothing can authenticate (no screen lock set).
        val can = BiometricManager.from(this).canAuthenticate(AUTHENTICATORS)
        if (can != BiometricManager.BIOMETRIC_SUCCESS) {
            statusText = "Set a screen lock or fingerprint in system settings to unlock apps."
            return
        }

        val executor = ContextCompat.getMainExecutor(this)
        val prompt = BiometricPrompt(
            this,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    authInFlight = false
                    AppLockManager.markUnlocked(targetPackage)
                    finish()
                }

                override fun onAuthenticationFailed() {
                    // Wrong finger/face: after a few misses take an intruder photo like Hammer does.
                    if (++failedAttempts == 3) {
                        runCatching { app.spectra.tweaker.features.intruder.IntruderService.onFailedUnlock(this@AppLockGateActivity) }
                    }
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    // Cancelled or locked out: stay on the gate (the Unlock button retries).
                    authInFlight = false
                    statusText = errString.toString()
                }
            },
        )

        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle(trText("Unlock ${appLabel(targetPackage)}"))
            .setAllowedAuthenticators(AUTHENTICATORS)
            .build()

        authInFlight = true
        runCatching { prompt.authenticate(info) }.onFailure { authInFlight = false }
    }
}
