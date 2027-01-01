// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.screens

import app.spectra.tweaker.i18n.trText
import app.spectra.tweaker.utils.SpectraSounds
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.ConnectivityManager
import android.net.LinkProperties
import android.net.wifi.WifiManager
import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lan
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Router
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import app.spectra.tweaker.ui.m3e.HeaderActionIcon
import app.spectra.tweaker.ui.m3e.PetalInfoCard
import app.spectra.tweaker.ui.m3e.PetalRowGroup
import app.spectra.tweaker.ui.m3e.PetalSettingsSection
import app.spectra.tweaker.ui.m3e.PetalStatusHeroCard
import app.spectra.tweaker.ui.m3e.SpectraPullToRefreshBox
import app.spectra.tweaker.ui.m3e.SpectraScaffold
import app.spectra.tweaker.ui.m3e.LocalSpectraHeaderHeight
import app.spectra.tweaker.ui.m3e.spectraNavBarContentPadding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket

@Composable
fun LanInspectorScreen(navController: NavController) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var localIp by remember { mutableStateOf("—") }
    var gatewayIp by remember { mutableStateOf("—") }
    var dnsServers by remember { mutableStateOf("—") }
    var linkSpeed by remember { mutableStateOf("—") }
    var wifiBand by remember { mutableStateOf("—") }
    var dnsLatencyMs by remember { mutableStateOf("Tap Ping") }
    var isRefreshing by remember { mutableStateOf(false) }
    var arpDevices by remember { mutableStateOf<List<Pair<String, String>>>(emptyList()) }

    fun refreshNetwork() {
        isRefreshing = true
        scope.launch(Dispatchers.IO) {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
            val wm = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
            val activeNet = cm.activeNetwork
            val lp: LinkProperties? = cm.getLinkProperties(activeNet)

            val ip = lp?.linkAddresses?.firstOrNull { it.address is java.net.Inet4Address }?.address?.hostAddress ?: "—"
            val gw = lp?.routes?.firstOrNull { it.isDefaultRoute }?.gateway?.hostAddress ?: "—"
            val dns = lp?.dnsServers?.joinToString(", ") { it.hostAddress ?: "" }?.ifBlank { "—" } ?: "—"

            @Suppress("DEPRECATION")
            val info = wm.connectionInfo
            val speed = if (info != null && info.linkSpeed > 0) "${info.linkSpeed} Mbps" else "—"
            val freq = info?.frequency ?: 0
            val band = when {
                freq >= 5925 -> "6 GHz (${freq} MHz)"
                freq >= 4900 -> "5 GHz (${freq} MHz)"
                freq >= 2400 -> "2.4 GHz (${freq} MHz)"
                else -> "—"
            }

            val arp = runCatching {
                File("/proc/net/arp").readLines().drop(1).mapNotNull { line ->
                    val cols = line.trim().split(Regex("\\s+"))
                    if (cols.size >= 4 && cols[3] != "00:00:00:00:00:00") cols[0] to cols[3] else null
                }
            }.getOrDefault(emptyList())

            withContext(Dispatchers.Main) {
                localIp = ip
                gatewayIp = gw
                dnsServers = dns
                linkSpeed = speed
                wifiBand = band
                arpDevices = arp
                isRefreshing = false
            }
        }
    }

    LaunchedEffect(Unit) { refreshNetwork() }

    SpectraScaffold(
        title = "LAN & Wi-Fi Inspector",
        subtitle = "Link speed, DNS latency & subnet scan",
        pageKey = "lan_inspector",
        onBack = { navController.popBackStack() },
        headerActions = {
            HeaderActionIcon(
                icon = Icons.Rounded.Refresh,
                contentDescription = trText("Refresh network"),
                onClick = { refreshNetwork() },
            )
        }, contentBehindNavBar = true) { padding ->
        SpectraPullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = { refreshNetwork() },
            modifier = Modifier.fillMaxSize().padding(padding).padding(top = LocalSpectraHeaderHeight.current),
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = spectraNavBarContentPadding(includeHeader = false),
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
            item(key = "hero") {
                PetalStatusHeroCard(
                    title = localIp,
                    subtitle = "$wifiBand · $linkSpeed",
                    statusText = if (localIp != "—") "Connected" else "Offline",
                    icon = Icons.Rounded.Wifi,
                    statusActive = localIp != "—",
                )
            }

            item(key = "details") {
                PetalSettingsSection(title = "Network Interface") {
                    PetalRowGroup {
                        stat(icon = Icons.Rounded.Lan, label = "Local IPv4", value = localIp)
                        stat(icon = Icons.Rounded.Router, label = "Gateway", value = gatewayIp)
                        stat(icon = Icons.Rounded.Dns, label = "DNS Servers", value = dnsServers)
                        stat(icon = Icons.Rounded.Speed, label = "Wi-Fi Link Speed", value = linkSpeed)
                        stat(icon = Icons.Rounded.Wifi, label = "Radio Band", value = wifiBand)
                        action(
                            icon = Icons.Rounded.Dns,
                            title = "Measure DNS / TCP Latency",
                            subtitle = "1.1.1.1:443 · Last: $dnsLatencyMs",
                            actionLabel = "Ping",
                            onClick = {
                                scope.launch(Dispatchers.IO) {
                                    val ms = runCatching {
                                        val start = System.nanoTime()
                                        Socket().use { s ->
                                            s.connect(InetSocketAddress(InetAddress.getByName("1.1.1.1"), 443), 2500)
                                        }
                                        ((System.nanoTime() - start) / 1_000_000L).toString() + " ms"
                                    }.getOrElse { "Timeout" }
                                    withContext(Dispatchers.Main) { dnsLatencyMs = ms }
                                }
                            },
                        )
                        action(
                            icon = Icons.Rounded.ContentCopy,
                            title = "Copy Network Summary",
                            subtitle = "Copy IP, gateway & DNS to clipboard",
                            actionLabel = "Copy",
                            onClick = {
                                val cm = context.getSystemService(ClipboardManager::class.java)
                                val summary = "IP: $localIp\nGateway: $gatewayIp\nDNS: $dnsServers\nSpeed: $linkSpeed ($wifiBand)"
                                cm?.setPrimaryClip(ClipData.newPlainText("Spectra LAN", summary))
                                SpectraSounds.toastText(context, "Copied!", Toast.LENGTH_SHORT).show()
                            },
                        )
                    }
                }
            }

            if (arpDevices.isNotEmpty()) {
                val duplicateMacs = arpDevices
                    .filter { (_, mac) -> mac != "00:00:00:00:00:00" }
                    .groupBy { (_, mac) -> mac }
                    .filter { (_, entries) -> entries.size > 1 }
                    .keys

                item(key = "arp_integrity") {
                    PetalInfoCard(
                        icon = Icons.Rounded.Lan,
                        title = if (duplicateMacs.isEmpty()) "ARP Integrity: Clean" else "ARP Anomaly Detected",
                        subtitle = if (duplicateMacs.isEmpty()) {
                            "No duplicate MAC addresses found across ${arpDevices.size} neighbor entries."
                        } else {
                            "Duplicate MAC(s) detected: ${duplicateMacs.joinToString(", ")}"
                        },
                        isError = duplicateMacs.isNotEmpty(),
                    )
                }

                item(key = "arp") {
                    PetalSettingsSection(title = "Neighbor Cache (${arpDevices.size})") {
                        PetalRowGroup {
                            arpDevices.forEach { (ip, mac) ->
                                stat(icon = Icons.Rounded.Lan, label = ip, value = mac)
                            }
                        }
                    }
                }
            }

            item(key = "info") {
                PetalInfoCard(
                    icon = Icons.Rounded.Info,
                    title = "Zero-Permission Network Diagnostics",
                    subtitle = "Inspects active Wi-Fi link speed, frequency band, gateway, DNS servers, and TCP latency locally.",
                    isError = false,
                )
            }
        }
        }
    }
}
