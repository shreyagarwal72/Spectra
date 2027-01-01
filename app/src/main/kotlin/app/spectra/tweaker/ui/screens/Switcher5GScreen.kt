// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.screens
import app.spectra.tweaker.ui.m3e.PetalButton
import app.spectra.tweaker.ui.m3e.SpectraIcons

import app.spectra.tweaker.utils.SpectraSounds
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.MacAddress
import android.net.Uri
import android.net.wifi.WifiManager
import android.net.wifi.WifiNetworkSuggestion
import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.CellTower
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.SettingsInputAntenna
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import app.spectra.tweaker.ui.m3e.TrText as Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import app.spectra.tweaker.shizuku.ShizukuManager
import app.spectra.tweaker.ui.m3e.PetalGroupContainerCard
import rikka.shizuku.Shizuku
import app.spectra.tweaker.ui.m3e.PetalGroupPosition
import app.spectra.tweaker.ui.m3e.PetalGroupRow
import app.spectra.tweaker.ui.m3e.PetalSectionLabel
import app.spectra.tweaker.ui.m3e.SpectraScaffold
import app.spectra.tweaker.ui.m3e.spectraNavBarContentPadding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val SWITCHER_5G_URL = "https://switcher5g.pages.dev/"

@Composable
fun Switcher5GScreen(navController: NavController) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    fun openUrl(url: String) {
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }.onFailure {
            SpectraSounds.toastText(context, "Unable to open link", Toast.LENGTH_SHORT).show()
        }
    }

    fun runShizukuCommand(cmd: String): Boolean {
        if (!ShizukuManager.isReady()) return false
        return runCatching {
            val method = Shizuku::class.java.getDeclaredMethod(
                "newProcess",
                Array<String>::class.java,
                Array<String>::class.java,
                String::class.java,
            ).apply { isAccessible = true }
            val process = method.invoke(null, arrayOf("sh", "-c", cmd), null, null) as Process
            process.waitFor() == 0
        }.getOrDefault(false)
    }

    fun applyNetworkMode(mode: Int, label: String) {
        scope.launch {
            val ok = withContext(Dispatchers.IO) {
                runShizukuCommand("settings put global preferred_network_mode $mode") ||
                    runShizukuCommand("settings put global preferred_network_mode1 $mode")
            }
            SpectraSounds.toastText(
                context,
                if (ok) "Applied $label" else "Requires Shizuku permission or use Radio Info",
                Toast.LENGTH_SHORT,
            ).show()
        }
    }

    fun openRadioInfo() {
        val candidates = listOf(
            ComponentName("com.android.phone", "com.android.phone.settings.RadioInfo"),
            ComponentName("com.android.settings", "com.android.settings.RadioInfo"),
        )
        for (component in candidates) {
            val intent = Intent(Intent.ACTION_MAIN).setComponent(component).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (runCatching { context.startActivity(intent) }.isSuccess) return
        }
        SpectraSounds.toastText(context, "Radio Info activity not available on this ROM", Toast.LENGTH_SHORT).show()
    }

    fun lockWifiBand(minFreqMhz: Int?, maxFreqMhz: Int?, label: String) {
        scope.launch {
            val wifiManager = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
            if (wifiManager == null) {
                SpectraSounds.toastText(context, "Wi-Fi service unavailable", Toast.LENGTH_SHORT).show()
                return@launch
            }
            if (minFreqMhz == null || maxFreqMhz == null) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    runCatching { wifiManager.removeNetworkSuggestions(emptyList()) }
                }
                SpectraSounds.toastText(context, "Wi-Fi band lock cleared (Auto)", Toast.LENGTH_SHORT).show()
                return@launch
            }
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
                SpectraSounds.toastText(context, "Requires Android 10+", Toast.LENGTH_SHORT).show()
                return@launch
            }
            @Suppress("DEPRECATION")
            val info = wifiManager.connectionInfo
            val rawSsid = info?.ssid?.trim('"')
            if (rawSsid.isNullOrBlank() || rawSsid == "<unknown ssid>") {
                SpectraSounds.toastText(context, "Connect to a Wi-Fi network first", Toast.LENGTH_SHORT).show()
                return@launch
            }
            @Suppress("DEPRECATION")
            val matchingBssid = runCatching {
                wifiManager.scanResults
                    .filter { it.SSID == rawSsid && it.frequency in minFreqMhz..maxFreqMhz }
                    .maxByOrNull { it.level }
                    ?.BSSID
            }.getOrNull()
            if (matchingBssid == null) {
                SpectraSounds.toastText(context, "No $label AP found for $rawSsid", Toast.LENGTH_SHORT).show()
                return@launch
            }
            val suggestion = WifiNetworkSuggestion.Builder()
                .setSsid(rawSsid)
                .setBssid(MacAddress.fromString(matchingBssid))
                .setPriority(100)
                .build()
            val status = wifiManager.addNetworkSuggestions(listOf(suggestion))
            SpectraSounds.toastText(
                context,
                if (status == WifiManager.STATUS_NETWORK_SUGGESTIONS_SUCCESS) "Pinned $rawSsid to $label"
                else "Band suggestion status: $status",
                Toast.LENGTH_SHORT,
            ).show()
        }
    }

    SpectraScaffold(
        title = "Switcher 5G",
        onBack = { navController.popBackStack() },
        contentBehindNavBar = true,
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp),
            contentPadding = spectraNavBarContentPadding(top = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            item(key = "dedicated_app_card") {
                PetalGroupContainerCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp),
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                            ) {
                                Text(
                                    text = "Dedicated App",
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                                )
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "Install Switcher 5G",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Get the standalone Switcher 5G app for quick 5G/LTE band locking, tile shortcuts, and carrier-specific radio controls.",
                            style = MaterialTheme.typography.bodySmall,
                        )
                        Spacer(Modifier.height(12.dp))
                        PetalButton(onClick = { openUrl(SWITCHER_5G_URL) }) {
                            Icon(SpectraIcons.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Install Dedicated App")
                        }
                    }
                }
            }

            item(key = "section_modes") {
                PetalSectionLabel(
                    text = "Quick Network Modes (Shizuku)",
                    modifier = Modifier.padding(top = 4.dp, bottom = 6.dp),
                )
            }

            item(key = "mode_nr_only") {
                PetalGroupRow(
                    icon = SpectraIcons.SignalCellularAlt,
                    title = "5G Only (NR Only)",
                    subtitle = "Lock cellular radio strictly to 5G NR",
                    position = PetalGroupPosition.TOP,
                    onClick = { applyNetworkMode(23, "5G Only (NR Only)") },
                )
            }

            item(key = "mode_nr_lte") {
                PetalGroupRow(
                    icon = SpectraIcons.CellTower,
                    title = "5G / LTE Auto",
                    subtitle = "Prefer 5G NR with LTE fallback",
                    position = PetalGroupPosition.MIDDLE,
                    onClick = { applyNetworkMode(26, "5G / LTE Auto") },
                )
            }

            item(key = "mode_lte_only") {
                PetalGroupRow(
                    icon = SpectraIcons.SettingsInputAntenna,
                    title = "4G LTE Only",
                    subtitle = "Lock cellular radio to 4G LTE",
                    position = PetalGroupPosition.BOTTOM,
                    onClick = { applyNetworkMode(11, "4G LTE Only") },
                )
            }

            item(key = "section_tools") {
                PetalSectionLabel(
                    text = "System Radio Tools",
                    modifier = Modifier.padding(top = 14.dp, bottom = 6.dp),
                )
            }

            item(key = "radio_info") {
                PetalGroupRow(
                    icon = SpectraIcons.AutoMirrored.OpenInNew,
                    title = "Open Phone Radio Info",
                    subtitle = "Launch hidden *#*#4636#*#* network testing menu",
                    position = PetalGroupPosition.SINGLE,
                    onClick = { openRadioInfo() },
                )
            }

            item(key = "section_wifi_band") {
                PetalSectionLabel(
                    text = "Wi-Fi Band Lock (BandLock)",
                    modifier = Modifier.padding(top = 14.dp, bottom = 6.dp),
                )
            }

            item(key = "wifi_5ghz") {
                PetalGroupRow(
                    icon = SpectraIcons.Wifi,
                    title = "5 GHz Only",
                    subtitle = "Pin current Wi-Fi SSID to 5 GHz BSSID",
                    position = PetalGroupPosition.TOP,
                    onClick = { lockWifiBand(5000, 5900, "5 GHz") },
                )
            }

            item(key = "wifi_24ghz") {
                PetalGroupRow(
                    icon = SpectraIcons.Wifi,
                    title = "2.4 GHz Only",
                    subtitle = "Pin current Wi-Fi SSID to 2.4 GHz BSSID",
                    position = PetalGroupPosition.MIDDLE,
                    onClick = { lockWifiBand(2400, 2500, "2.4 GHz") },
                )
            }

            item(key = "wifi_6ghz") {
                PetalGroupRow(
                    icon = SpectraIcons.Wifi,
                    title = "6 GHz Only (Wi-Fi 6E/7)",
                    subtitle = "Pin current Wi-Fi SSID to 6 GHz BSSID",
                    position = PetalGroupPosition.MIDDLE,
                    onClick = { lockWifiBand(5925, 7125, "6 GHz") },
                )
            }

            item(key = "wifi_auto") {
                PetalGroupRow(
                    icon = SpectraIcons.Wifi,
                    title = "Auto (Unlock Band)",
                    subtitle = "Clear Wi-Fi band suggestion pin",
                    position = PetalGroupPosition.BOTTOM,
                    onClick = { lockWifiBand(null, null, "Auto") },
                )
            }
        }
    }
}
