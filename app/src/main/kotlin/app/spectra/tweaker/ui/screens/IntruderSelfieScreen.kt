// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.screens

import app.spectra.tweaker.i18n.trText
import android.Manifest
import android.app.KeyguardManager
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.hardware.biometrics.BiometricManager.Authenticators
import android.hardware.biometrics.BiometricPrompt
import android.os.CancellationSignal
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import app.spectra.tweaker.ui.m3e.TrText as Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.navigation.NavController
import app.spectra.tweaker.features.intruder.*
import app.spectra.tweaker.ui.m3e.*
import app.spectra.tweaker.utils.PermissionManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.DateFormat
import java.util.Date

private fun authenticate(context: Context, onSuccess: () -> Unit) {
    // Without a screen lock there is nothing to verify against.
    if (!context.getSystemService(KeyguardManager::class.java).isDeviceSecure) return onSuccess()
    BiometricPrompt.Builder(context)
        .setTitle(trText("Unlock Intruder Selfie"))
        .setAllowedAuthenticators(Authenticators.BIOMETRIC_WEAK or Authenticators.DEVICE_CREDENTIAL)
        .build()
        .authenticate(CancellationSignal(), context.mainExecutor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) = onSuccess()
            })
}

@Composable
fun IntruderSelfieScreen(navController: NavController) {
    val context = LocalContext.current
    var unlocked by remember { mutableStateOf(false) }
    var enabled by remember { mutableStateOf(IntruderStore.enabled(context)) }
    var onUnlock by remember { mutableStateOf(IntruderStore.onUnlock(context)) }
    var refresh by remember { mutableIntStateOf(0) }
    val events by IntruderStore.events.collectAsState()
    val admin = remember { ComponentName(context, IntruderAdminReceiver::class.java) }
    val dpm = remember { context.getSystemService(DevicePolicyManager::class.java) }
    val hasCamera = remember(refresh) { IntruderService.hasCamera(context) }
    val hasAdmin = remember(refresh) { dpm.isAdminActive(admin) }
    val hasUsage = remember(refresh) { PermissionManager.hasUsageStatsPermission(context) }
    val permissions = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        refresh++
        IntruderService.arm(context)
    }

    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) { IntruderStore.load(context) }
        authenticate(context) { unlocked = true }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        refresh++
        IntruderService.arm(context)
    }

    SpectraScaffold(
        title = "Intruder Selfie",
        subtitle = "See who tried your phone",
        pageKey = "intruder_selfie",
        onBack = { navController.popBackStack() },
        contentBehindNavBar = true,
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = spectraNavBarContentPadding(),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            if (!unlocked) {
                item(key = "locked") {
                    PetalInfoCard(
                        icon = Icons.Rounded.Lock,
                        title = "Locked",
                        subtitle = "Verify it's you to see photos and settings.",
                        actionLabel = "Unlock",
                        onAction = { authenticate(context) { unlocked = true } },
                    )
                }
                return@LazyColumn
            }

            if (!hasCamera) item(key = "camera") {
                PetalInfoCard(
                    icon = Icons.Rounded.Warning, title = "Camera Access Required",
                    subtitle = "Needed to take the front camera photo.", isError = true,
                    actionLabel = "Grant",
                    onAction = {
                        permissions.launch(arrayOf(Manifest.permission.CAMERA, "android.permission.POST_NOTIFICATIONS"))
                    },
                )
            }
            if (!hasAdmin) item(key = "admin") {
                PetalInfoCard(
                    icon = Icons.Rounded.Warning, title = "Wrong-Password Detection",
                    subtitle = "Activate device admin so Spectra can see failed unlock attempts.", isError = true,
                    actionLabel = "Activate",
                    onAction = {
                        context.startActivity(Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN)
                            .putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, admin)
                            .putExtra(DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                                "Lets Spectra notice wrong PIN, pattern or password attempts."))
                    },
                )
            }
            if (!hasUsage) item(key = "usage") {
                PetalInfoCard(
                    icon = Icons.Rounded.Info, title = "App Log (optional)",
                    subtitle = "Grant usage access to list apps opened after an unlock.",
                    actionLabel = "Grant",
                    onAction = { runCatching { context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) } },
                )
            }

            item(key = "controls") {
                PetalSettingsSection(title = "Protection") {
                    PetalRowGroup {
                        toggle(
                            icon = Icons.Rounded.PhotoCamera,
                            title = "Enable Intruder Selfie",
                            subtitle = "Photo on every wrong unlock attempt",
                            checked = enabled,
                            enabled = hasCamera,
                            onCheckedChange = {
                                enabled = it
                                IntruderStore.setEnabled(context, it)
                                if (it) IntruderService.arm(context) else {
                                    IntruderService.disarm(context)
                                    // Release admin so Spectra can be uninstalled normally.
                                    runCatching { dpm.removeActiveAdmin(admin) }
                                    refresh++
                                }
                            },
                        )
                        toggle(
                            icon = Icons.Rounded.LockOpen,
                            title = "Also on successful unlock",
                            subtitle = "Photo and app log each time the phone is unlocked",
                            checked = onUnlock,
                            enabled = enabled,
                            onCheckedChange = {
                                onUnlock = it
                                IntruderStore.setOnUnlock(context, it)
                            },
                        )
                    }
                }
            }

            item(key = "how") {
                PetalInfoCard(
                    icon = Icons.Rounded.Info, title = "Good to Know",
                    subtitle = "Photos stay on this device. Wrong fingerprint or face attempts are not reported by Android; " +
                        "wrong PIN, pattern and password are. Open Spectra once after a reboot to re-arm.",
                )
            }

            if (events.isNotEmpty()) item(key = "clear") {
                TextButton(onClick = { IntruderStore.clear(context) }) { Text("Delete all ${events.size} records") }
            }
            items(events, key = { it.id }) { event -> EventCard(event) }
        }
    }
}

@Composable
private fun EventCard(event: IntruderEvent) {
    val context = LocalContext.current
    val bitmap by produceState<android.graphics.Bitmap?>(null, event.photo) {
        value = withContext(Dispatchers.IO) {
            event.photo?.let {
                BitmapFactory.decodeFile(IntruderStore.photoFile(context, it).path,
                    BitmapFactory.Options().apply { inSampleSize = 2 })
            }
        }
    }
    PetalHeroCard {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(if (event.failed) "Wrong unlock attempt" else "Phone unlocked")
            Text(DateFormat.getDateTimeInstance().format(Date(event.time)))
            val shot = bitmap
            if (shot != null) {
                Image(shot.asImageBitmap(), contentDescription = trText("Front camera photo"),
                    modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp), contentScale = ContentScale.Fit)
            } else if (event.photo == null) {
                Text("No photo captured")
            }
            event.apps?.takeIf { it.isNotEmpty() }?.let { Text("Apps opened: " + it.joinToString()) }
        }
    }
}
