// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.screens

import app.spectra.tweaker.i18n.trText
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeviceHub
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Password
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Router
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiFind
import app.spectra.tweaker.ui.m3e.TrText as Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import app.spectra.tweaker.features.hotspot.HotspotManagerHelper
import app.spectra.tweaker.features.hotspot.HotspotManagerHelper.ConnectedDevice
import app.spectra.tweaker.ui.m3e.HeaderActionIcon
import app.spectra.tweaker.ui.m3e.PetalFilterChip
import app.spectra.tweaker.ui.m3e.PetalInfoCard
import app.spectra.tweaker.ui.m3e.PetalRowGroup
import app.spectra.tweaker.ui.m3e.PetalSettingsSection
import app.spectra.tweaker.ui.m3e.PetalStatusHeroCard
import app.spectra.tweaker.ui.m3e.PetalText
import app.spectra.tweaker.ui.m3e.SpectraScaffold
import app.spectra.tweaker.ui.m3e.spectraNavBarContentPadding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// Static option sets
private val BAND_OPTIONS = listOf(
    "2.4 GHz" to 1,
    "5 GHz" to 2,
    "2.4 + 5" to 3,
    "6 GHz" to 4,
    "Any" to 7,
)

private val SECURITY_OPTIONS = listOf(
    Triple(0, Icons.Rounded.LockOpen, "Open"),
    Triple(1, Icons.Rounded.Lock, "WPA2"),
    Triple(2, Icons.Rounded.Lock, "WPA3 (Compat)"),
    Triple(3, Icons.Rounded.Lock, "WPA3"),
)

private val MAC_RAND_OPTIONS = listOf(
    Triple(0, "None", "Use device's real MAC address"),
    Triple(1, "Persistent", "Same random MAC per network"),
    Triple(2, "Non-persistent", "New random MAC each hotspot session"),
)

private val SHUTDOWN_OPTIONS = listOf(
    "Off" to -1L,
    "5 min" to 300_000L,
    "10 min" to 600_000L,
    "20 min" to 1_200_000L,
    "30 min" to 1_800_000L,
    "1 hour" to 3_600_000L,
)

// ─
@Composable
fun HotspotManagerScreen(navController: NavController) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val shizukuReady by app.spectra.tweaker.shizuku.ShizukuManager.readyFlow.collectAsState()
    LaunchedEffect(Unit) { app.spectra.tweaker.shizuku.ShizukuManager.refreshState() }

    // UI state
    var hotspotEnabled by remember { mutableStateOf(false) }
    var devices by remember { mutableStateOf<List<ConnectedDevice>>(emptyList()) }

    var ssid by remember { mutableStateOf("") }
    var passphrase by remember { mutableStateOf("") }
    var band by remember { mutableIntStateOf(1) }
    var secType by remember { mutableIntStateOf(1) }
    var isHidden by remember { mutableStateOf(false) }
    var macRand by remember { mutableIntStateOf(1) }
    var maxClients by remember { mutableFloatStateOf(10f) }
    var autoShutdown by remember { mutableLongStateOf(-1L) }

    fun refresh() {
        scope.launch(Dispatchers.IO) {
            val enabled = HotspotManagerHelper.isHotspotEnabledAsync(context)
            val devs = HotspotManagerHelper.getConnectedDevicesAsync()
            val c = HotspotManagerHelper.getHotspotConfig()
            withContext(Dispatchers.Main) {
                hotspotEnabled = enabled
                devices = devs
                ssid = c.ssid
                passphrase = c.passphrase
                band = c.band
                secType = c.securityType
                isHidden = c.isHidden
                macRand = c.macRandomization
                maxClients = c.maxClients.toFloat()
                autoShutdown = c.autoShutdownMs
            }
        }
    }

    LaunchedEffect(shizukuReady) { refresh() }

    // UI
    SpectraScaffold(
        title = "Hotspot Manager",
        subtitle = "Advanced Wi-Fi tethering — via Shizuku",
        pageKey = "hotspot_manager",
        onBack = { navController.popBackStack() },
        headerActions = {
            HeaderActionIcon(
                icon = Icons.Rounded.Refresh,
                contentDescription = trText("Refresh"),
                onClick = { refresh() },
            )
        },
        contentBehindNavBar = true,
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = spectraNavBarContentPadding(),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {

            // Status hero
            item(key = "hero") {
                PetalStatusHeroCard(
                    title = if (hotspotEnabled) ssid.ifBlank { "Hotspot Active" } else "Hotspot Off",
                    subtitle = if (hotspotEnabled)
                        "${devices.size} device(s) connected"
                    else
                        "Toggle to start sharing your connection",
                    statusText = if (hotspotEnabled) "Active" else "Inactive",
                    icon = Icons.Rounded.Router,
                    statusActive = hotspotEnabled,
                )
            }

            // Shizuku warning
            if (!shizukuReady) {
                item(key = "warn") {
                    PetalInfoCard(
                        icon = Icons.Rounded.Info,
                        title = "Shizuku Required",
                        subtitle = "Hotspot control requires Shizuku to be running and authorized. Go to Shizuku Bridge to set it up.",
                        isError = true,
                    )
                }
            }

            // Enable/Disable
            item(key = "control") {
                PetalSettingsSection(title = "Hotspot") {
                    PetalRowGroup {
                        toggle(
                            icon = Icons.Rounded.Wifi,
                            title = "Wi-Fi Hotspot",
                            subtitle = if (hotspotEnabled)
                                "Sharing via ${ssid.ifBlank { "hotspot" }}"
                            else
                                "Tap to start tethering",
                            checked = hotspotEnabled,
                            enabled = shizukuReady,
                            onCheckedChange = { enable ->
                                hotspotEnabled = enable
                                scope.launch(Dispatchers.IO) {
                                    if (enable) HotspotManagerHelper.startHotspot()
                                    else HotspotManagerHelper.stopHotspot()
                                    val devs = HotspotManagerHelper.getConnectedDevices()
                                    withContext(Dispatchers.Main) { devices = devs }
                                }
                            },
                        )
                    }
                }
            }

            // SSID & Passphrase
            item(key = "identity") {
                PetalSettingsSection(title = "Network Identity") {
                    PetalRowGroup {
                        textField(
                            icon = Icons.Rounded.Wifi,
                            label = "Network Name (SSID)",
                            value = ssid,
                            onValueChange = { ssid = it },
                            enabled = shizukuReady,
                            keyboardOptions = KeyboardOptions(
                                capitalization = KeyboardCapitalization.None,
                                autoCorrectEnabled = false,
                                keyboardType = KeyboardType.Text,
                                imeAction = ImeAction.Done,
                            ),
                        )
                        textField(
                            icon = Icons.Rounded.Password,
                            label = "Passphrase",
                            value = passphrase,
                            onValueChange = { passphrase = it },
                            enabled = shizukuReady && secType != 0,
                            supportingText = if (secType == 0) "No passphrase needed for open networks" else null,
                            keyboardOptions = KeyboardOptions(
                                capitalization = KeyboardCapitalization.None,
                                autoCorrectEnabled = false,
                                keyboardType = KeyboardType.Password,
                                imeAction = ImeAction.Done,
                            ),
                        )
                        toggle(
                            icon = Icons.Rounded.WifiFind,
                            title = "Hidden Network",
                            subtitle = "SSID not broadcast — devices must connect manually",
                            checked = isHidden,
                            enabled = shizukuReady,
                            onCheckedChange = { v ->
                                isHidden = v
                                scope.launch { HotspotManagerHelper.setHiddenSsid(v) }
                            },
                        )
                        action(
                            icon = Icons.Rounded.Wifi,
                            title = "Apply Network Settings",
                            subtitle = "Save SSID, passphrase & config via SoftApConfiguration",
                            actionLabel = "Apply",
                            onClick = {
                                scope.launch {
                                    val cfg = HotspotManagerHelper.HotspotConfig(
                                        ssid = ssid.ifBlank { "Spectra" },
                                        passphrase = passphrase,
                                        securityType = secType,
                                        band = band,
                                        isHidden = isHidden,
                                        macRandomization = macRand,
                                        maxClients = maxClients.toInt().coerceAtLeast(1),
                                        autoShutdownMs = autoShutdown,
                                    )
                                    val ok = HotspotManagerHelper.applyFullConfig(cfg)
                                    app.spectra.tweaker.utils.SpectraSounds.toastText(
                                        context,
                                        if (ok) "Hotspot configuration applied" else "Failed to apply hotspot config",
                                        android.widget.Toast.LENGTH_SHORT,
                                    ).show()
                                }
                            },
                        )
                    }
                }
            }

            // Frequency band chip row
            item(key = "band") {
                PetalSettingsSection(title = "Frequency Band") {
                    LazyRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(BAND_OPTIONS.size) { i ->
                            val (label, value) = BAND_OPTIONS[i]
                            PetalFilterChip(
                                selected = band == value,
                                onClick = {
                                    if (shizukuReady) {
                                        band = value
                                        scope.launch { HotspotManagerHelper.setHotspotBand(value) }
                                    }
                                },
                                enabled = shizukuReady,
                                label = { Text(label, style = PetalText.chip) },
                            )
                        }
                    }
                }
            }

            // Security type
            item(key = "security") {
                PetalSettingsSection(title = "Security Type") {
                    PetalRowGroup {
                        SECURITY_OPTIONS.forEach { (value, icon, label) ->
                            radio(
                                icon = icon,
                                title = label,
                                selected = secType == value,
                                enabled = shizukuReady,
                                onClick = {
                                    secType = value
                                    scope.launch { HotspotManagerHelper.setHotspotSecurityType(value) }
                                },
                            )
                        }
                    }
                }
            }

            // Auto-shutdown
            item(key = "autoshutdown") {
                PetalSettingsSection(title = "Auto-Shutdown") {
                    LazyRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(SHUTDOWN_OPTIONS.size) { i ->
                            val (label, ms) = SHUTDOWN_OPTIONS[i]
                            PetalFilterChip(
                                selected = autoShutdown == ms,
                                onClick = {
                                    if (shizukuReady) {
                                        autoShutdown = ms
                                        scope.launch { HotspotManagerHelper.setAutoShutdownTimeout(ms) }
                                    }
                                },
                                enabled = shizukuReady,
                                label = { Text(label, style = PetalText.chip) },
                            )
                        }
                    }
                }
            }

            // Advanced: MAC randomization + max clients
            item(key = "advanced") {
                PetalSettingsSection(title = "Advanced") {
                    PetalRowGroup {
                        MAC_RAND_OPTIONS.forEach { (value, label, subtitle) ->
                            radio(
                                icon = Icons.Rounded.Shuffle,
                                title = "MAC: $label",
                                subtitle = subtitle,
                                selected = macRand == value,
                                enabled = shizukuReady,
                                onClick = {
                                    macRand = value
                                    scope.launch { HotspotManagerHelper.setMacRandomization(value) }
                                },
                            )
                        }
                        slider(
                            icon = Icons.Rounded.Person,
                            title = "Max Connected Devices",
                            valueLabel = "${maxClients.toInt()}",
                            value = maxClients,
                            onValueChange = { maxClients = it },
                            valueRange = 1f..20f,
                            steps = 18,
                            enabled = shizukuReady,
                            onValueChangeFinished = {
                                scope.launch { HotspotManagerHelper.setMaxClients(maxClients.toInt()) }
                            },
                        )
                    }
                }
            }

            // Connected devices
            if (hotspotEnabled && devices.isNotEmpty()) {
                item(key = "devices") {
                    PetalSettingsSection(title = "Connected Devices (${devices.size})") {
                        PetalRowGroup {
                            devices.forEach { dev ->
                                stat(
                                    icon = Icons.Rounded.DeviceHub,
                                    label = dev.hostname ?: dev.ip,
                                    value = dev.mac,
                                )
                            }
                        }
                    }
                }
            }

            // Info footer
            item(key = "info") {
                PetalInfoCard(
                    icon = Icons.Rounded.Info,
                    title = "Advanced Hotspot Control",
                    subtitle = "Controls Wi-Fi tethering via Shizuku shell commands. Config changes may briefly restart the hotspot. Connected device list reads the kernel ARP table (no root required).",
                    isError = false,
                )
            }
        }
    }
}
