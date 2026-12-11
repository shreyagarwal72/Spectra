// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.screens
import app.spectra.tweaker.ui.m3e.SpectraIcons

import app.spectra.tweaker.utils.SpectraSounds
import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.net.wifi.WifiManager
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CellTower
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.SettingsInputAntenna
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.navigation.NavController
import app.spectra.tweaker.features.signallock.*
import app.spectra.tweaker.features.signallock.Lock as BandLockActions
import app.spectra.tweaker.shizuku.ShizukuManager
import app.spectra.tweaker.ui.m3e.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private fun granted(ctx: Context, p: String) = ContextCompat.checkSelfPermission(ctx, p) == PackageManager.PERMISSION_GRANTED

@Composable
fun SignalLockScreen(navController: NavController) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val store = remember { Store.get(context) }
    val snap by store.snapshot.collectAsState()
    val shizukuReady by ShizukuManager.readyFlow.collectAsState()
    var tick by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        ShizukuManager.refreshState()
        WifiReader.requestScan(context)
        while (true) { delay(3000); tick++ }
    }
    val fine = remember(tick) { granted(context, Manifest.permission.ACCESS_FINE_LOCATION) }
    val background = remember(tick) { granted(context, Manifest.permission.ACCESS_BACKGROUND_LOCATION) }
    val conn = remember(tick, fine) { WifiReader.connection(context) }
    val aps = remember(tick, fine, conn?.ssid) { WifiReader.accessPoints(context).filter { it.ssid == conn?.ssid } }
    var target by rememberSaveable { mutableStateOf(TargetBand.FAST.name) }
    var password by remember { mutableStateOf("") }
    var mode by remember { mutableStateOf("") }
    var confirmSa by remember { mutableStateOf(false) }
    var failure by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(shizukuReady) {
        mode = withContext(Dispatchers.IO) { CellularController.current() }?.name.orEmpty()
    }

    fun toast(text: String) = SpectraSounds.toastText(context, text, Toast.LENGTH_SHORT).show()

    val permissions = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { tick++ }
    fun askForeground() {
        val list = mutableListOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
        if (Build.VERSION.SDK_INT >= 33) list += Manifest.permission.POST_NOTIFICATIONS
        permissions.launch(list.toTypedArray())
    }
    fun openAppSettings() {
        context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}")))
    }
    fun openRadioInfo() {
        val ok = listOf("com.android.phone" to "com.android.phone.settings.RadioInfo", "com.android.settings" to "com.android.settings.RadioInfo")
            .any { (pkg, cls) -> runCatching { context.startActivity(Intent(Intent.ACTION_MAIN).setComponent(ComponentName(pkg, cls))) }.isSuccess }
        if (!ok) toast("Radio Info is not available on this phone")
    }

    fun applyMode(picked: CellularMode) {
        scope.launch {
            val (result, actual) = withContext(Dispatchers.IO) {
                CellularController.apply(picked) to CellularController.current()
            }
            mode = actual?.name.orEmpty()
            if (result.ok) {
                failure = null
                toast("${picked.label} set on data SIM")
            } else {
                failure = result.output.ifBlank { "No output" }
            }
        }
    }

    if (confirmSa) {
        PetalDialog(
            onDismissRequest = { confirmSa = false },
            title = "Use 5G SA only?",
            confirmText = "Apply",
            onConfirm = {
                confirmSa = false
                applyMode(CellularMode.NR_ONLY)
            },
        ) {
            Text("Without 5G SA coverage you will have no mobile network. Calls, including emergency calls, may not work if your phone or carrier lacks VoNR. Tap Auto to switch back.")
        }
    }

    SpectraScaffold(
        title = "Signal Lock",
        subtitle = "Lock your Wi-Fi band and mobile network",
        pageKey = "signal_lock",
        onBack = { navController.popBackStack() },
        contentBehindNavBar = true,
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = spectraNavBarContentPadding(),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            item(key = "hero") {
                PetalStatusHeroCard(
                    title = conn?.ssid ?: "No Wi-Fi",
                    subtitle = conn?.let { "${bandOf(it.freqMhz).label} · ${it.rssi} dBm" } ?: "Connect to Wi-Fi and turn on location",
                    statusText = if (snap.lockOn) "Lock on" else "Lock off",
                    icon = SpectraIcons.Wifi,
                    statusActive = snap.lockOn,
                )
            }
            if (!fine) item(key = "perm") {
                PetalInfoCard(
                    icon = SpectraIcons.LocationOn, title = "Location needed",
                    subtitle = "Android only shows Wi-Fi networks to apps with precise location.",
                    isError = true, actionLabel = "Allow", onAction = { askForeground() },
                )
            } else if (!background) item(key = "perm_bg") {
                PetalInfoCard(
                    icon = SpectraIcons.LocationOn, title = "Allow location all the time",
                    subtitle = "Needed so the lock keeps working in the background.",
                    isError = true, actionLabel = "Open settings", onAction = { openAppSettings() },
                )
            }
            if (snap.networks.isNotEmpty()) item(key = "saved") {
                PetalSettingsSection(title = "Locked networks") {
                    PetalRowGroup {
                        toggle(
                            icon = SpectraIcons.Lock, title = "Band lock",
                            subtitle = "Falls back to normal Wi-Fi if your band drops",
                            checked = snap.lockOn,
                            onCheckedChange = { on -> scope.launch(Dispatchers.IO) { BandLockActions.setEnabled(context, on) } },
                        )
                    }
                    snap.networks.forEach { net ->
                        PetalInfoCard(
                            icon = SpectraIcons.Wifi, title = "${net.ssid} · ${net.target.label}",
                            subtitle = if (net.authFailed) "Wrong password. Remove and add again." else statusLabel(snap.lockOn, net.state, conn),
                            isError = net.authFailed, actionLabel = "Remove",
                            onAction = { scope.launch(Dispatchers.IO) { BandLockActions.remove(context, net.ssid) } },
                        )
                    }
                }
            }
            val ssid = conn?.ssid
            if (fine && background && ssid != null) item(key = "add") {
                val security = aps.firstOrNull()?.security
                PetalSettingsSection(title = "Lock current network") {
                    PetalGroupContainerCard(position = PetalGroupPosition.TOP) {
                        Column(Modifier.padding(16.dp)) {
                            ExpressiveButtonGroup(
                                items = TargetBand.entries.map { ExpressiveSegmentItem(it.name, it.label) },
                                selectedId = target, onItemSelected = { target = it },
                            )
                        }
                    }
                    if (security?.needsPassword == true) PetalGroupTextFieldRow(
                        icon = SpectraIcons.Lock, label = "Wi-Fi password", value = password,
                        onValueChange = { password = it }, position = PetalGroupPosition.MIDDLE,
                        supportingText = "At least 8 characters. Stored encrypted on this phone.",
                    )
                    PetalGroupContainerCard(position = PetalGroupPosition.BOTTOM) {
                        Column(Modifier.padding(16.dp)) {
                            val band = TargetBand.valueOf(target)
                            val available = aps.any { band.matches(it) }
                            PetalButton(
                                enabled = available && security != null && security != Security.UNSUPPORTED &&
                                    (!security.needsPassword || password.length in 8..63),
                                onClick = {
                                    val pw = password.takeIf { security?.needsPassword == true }
                                    scope.launch {
                                        val status = withContext(Dispatchers.IO) {
                                            runCatching { BandLockActions.addNetwork(context, ssid, security!!, pw, band) }.getOrNull()
                                        }
                                        password = ""
                                        toast(
                                            if (status == WifiManager.STATUS_NETWORK_SUGGESTIONS_SUCCESS) "Lock added. Approve Android's prompt if shown."
                                            else "Android refused the lock (code $status)",
                                        )
                                    }
                                },
                            ) {
                                Text(if (available) "Lock to ${band.label}" else "${band.label} not found in scan")
                            }
                        }
                    }
                }
            }
            item(key = "cell") {
                PetalSettingsSection(title = "Mobile network (Shizuku)") {
                    if (!shizukuReady) PetalInfoCard(
                        icon = SpectraIcons.Warning, title = "Shizuku required",
                        subtitle = "Grant Shizuku to change the mobile network mode.",
                        isError = true, actionLabel = "Grant", onAction = { ShizukuManager.requestPermission() },
                    )
                    PetalGroupContainerCard {
                        Column(Modifier.padding(16.dp)) {
                            ExpressiveButtonGroup(
                                items = CellularMode.entries.map { ExpressiveSegmentItem(it.name, it.label) },
                                selectedId = mode,
                                onItemSelected = { id ->
                                    val picked = CellularMode.valueOf(id)
                                    if (picked == CellularMode.NR_ONLY) confirmSa = true else applyMode(picked)
                                },
                            )
                        }
                    }
                    failure?.let {
                        PetalInfoCard(
                            icon = SpectraIcons.Warning, title = "Mode not confirmed",
                            subtitle = "$it\nCheck Phone Radio Info below.",
                            isError = true, actionLabel = "Return to Auto", onAction = { applyMode(CellularMode.AUTO) },
                        )
                    }
                    PetalRowGroup {
                        nav(icon = SpectraIcons.SettingsInputAntenna, title = "Phone Radio Info", subtitle = "Android's hidden network test menu", onClick = { openRadioInfo() })
                    }
                }
            }
        }
    }
}
