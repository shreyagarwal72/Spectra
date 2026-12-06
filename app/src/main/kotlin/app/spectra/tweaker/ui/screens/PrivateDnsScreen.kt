// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.screens

import app.spectra.tweaker.utils.SpectraSounds
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import app.spectra.tweaker.data.AppPreferences
import app.spectra.tweaker.features.privatedns.PrivateDnsHelper
import app.spectra.tweaker.features.privatedns.PrivateDnsMode
import app.spectra.tweaker.features.privatedns.PrivateDnsPresetStore
import app.spectra.tweaker.features.privatedns.WifiDnsRule
import app.spectra.tweaker.shizuku.ShellInputValidator
import app.spectra.tweaker.shizuku.ShizukuManager
import app.spectra.tweaker.ui.m3e.ExpressiveButtonGroup
import app.spectra.tweaker.ui.m3e.ExpressiveSegmentItem
import app.spectra.tweaker.ui.m3e.PetalButton
import app.spectra.tweaker.ui.m3e.PetalGroupContainerCard
import app.spectra.tweaker.ui.m3e.PetalGroupPosition
import app.spectra.tweaker.ui.m3e.PetalGroupTextFieldRow
import app.spectra.tweaker.ui.m3e.PetalDialog
import app.spectra.tweaker.ui.m3e.PetalInfoCard
import app.spectra.tweaker.ui.m3e.PetalRowGroup
import app.spectra.tweaker.ui.m3e.PetalSettingsSection
import app.spectra.tweaker.ui.m3e.PetalStatusHeroCard
import app.spectra.tweaker.ui.m3e.PetalText
import app.spectra.tweaker.ui.m3e.SpectraScaffold
import app.spectra.tweaker.ui.m3e.spectraNavBarContentPadding
import app.spectra.tweaker.ui.m3e.petalGroupPositionFor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun PrivateDnsScreen(navController: NavController) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val shizukuReady by ShizukuManager.readyFlow.collectAsState()
    LaunchedEffect(Unit) { ShizukuManager.refreshState() }

    var currentState by remember { mutableStateOf(PrivateDnsHelper.readState(context)) }
    val savedHostname by AppPreferences.get(AppPreferences.PRIVATE_DNS_HOSTNAME, "dns.adguard-dns.com").collectAsState("dns.adguard-dns.com")
    val wifiRulesJson by AppPreferences.get(AppPreferences.PRIVATE_DNS_WIFI_RULES_JSON, "").collectAsState("")
    val wifiRules = remember(wifiRulesJson) { PrivateDnsHelper.parseWifiRules(wifiRulesJson) }
    var newSsid by remember { mutableStateOf(PrivateDnsHelper.currentWifiSsid(context)) }
    var newRuleMode by remember { mutableStateOf(PrivateDnsMode.AUTOMATIC) }
    var nextDnsId by remember { mutableStateOf("") }
    val presets by PrivateDnsPresetStore.flow().collectAsState(PrivateDnsHelper.presets)
    val cycleMode by AppPreferences.get(AppPreferences.PRIVATE_DNS_CYCLE_MODE, false).collectAsState(false)
    val toggleOff by AppPreferences.get(AppPreferences.PRIVATE_DNS_TOGGLE_OFF, false).collectAsState(false)
    var showAddDialog by remember { mutableStateOf(false) }
    var newPresetName by remember { mutableStateOf("") }
    var newPresetHost by remember { mutableStateOf("") }
    var hostnameInput by remember(currentState.hostname, savedHostname) {
        mutableStateOf(currentState.hostname.ifBlank { savedHostname })
    }

    fun refreshState() {
        currentState = PrivateDnsHelper.readState(context)
    }

    SpectraScaffold(
        title = "Private DNS",
        subtitle = "System DNS-over-TLS controller (ADNS)",
        pageKey = "private_dns",
        onBack = { navController.popBackStack() },
        contentBehindNavBar = true,
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = spectraNavBarContentPadding(),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            item(key = "hero") {
                val heroTitle = when (currentState.mode) {
                    PrivateDnsMode.HOSTNAME -> currentState.hostname.ifBlank { "Custom Hostname" }
                    PrivateDnsMode.AUTOMATIC -> "Automatic (Opportunistic)"
                    PrivateDnsMode.OFF -> "Private DNS Off"
                }
                PetalStatusHeroCard(
                    title = heroTitle,
                    subtitle = "No-VPN system DNS-over-TLS via Shizuku / WRITE_SECURE_SETTINGS",
                    statusText = currentState.mode.label,
                    icon = Icons.Rounded.Dns,
                    statusActive = currentState.mode == PrivateDnsMode.HOSTNAME,
                )
            }

            item(key = "warn") {
                AnimatedVisibility(visible = !shizukuReady) {
                    PetalInfoCard(
                        icon = Icons.Rounded.Warning,
                        title = "Shizuku Required",
                        subtitle = "Grant Shizuku permission to update Android's global Private DNS settings.",
                        isError = true,
                        actionLabel = "Grant",
                        onAction = { ShizukuManager.requestPermission() },
                    )
                }
            }

            item(key = "mode") {
                PetalSettingsSection(title = "DNS Mode") {
                    PetalGroupContainerCard(position = PetalGroupPosition.TOP) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text("System Private DNS Mode", style = PetalText.rowTitle)
                            ExpressiveButtonGroup(
                                items = PrivateDnsMode.entries.map {
                                    ExpressiveSegmentItem(it.raw, it.label)
                                },
                                selectedId = currentState.mode.raw,
                                onItemSelected = { raw ->
                                    val target = PrivateDnsMode.fromRaw(raw)
                                    scope.launch {
                                        val ok = withContext(Dispatchers.IO) {
                                            if (target == PrivateDnsMode.HOSTNAME) {
                                                AppPreferences.set(AppPreferences.PRIVATE_DNS_HOSTNAME, hostnameInput.trim())
                                                PrivateDnsHelper.applyHostname(context, hostnameInput)
                                            } else {
                                                PrivateDnsHelper.applyMode(context, target)
                                            }
                                        }
                                        refreshState()
                                        if (!ok) {
                                            SpectraSounds.toastText(context, "Grant Shizuku or WRITE_SECURE_SETTINGS", Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                },
                            )
                        }
                    }
                    PetalGroupTextFieldRow(
                        icon = Icons.Rounded.Public,
                        label = "DoT Hostname (or NextDNS ID.dns.nextdns.io)",
                        value = hostnameInput,
                        onValueChange = { hostnameInput = it },
                        position = PetalGroupPosition.MIDDLE,
                    )
                    PetalGroupContainerCard(position = PetalGroupPosition.BOTTOM) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            PetalButton(
                                enabled = hostnameInput.isNotBlank(),
                                onClick = {
                                    scope.launch {
                                        val clean = hostnameInput.trim()
                                        AppPreferences.set(AppPreferences.PRIVATE_DNS_HOSTNAME, clean)
                                        val ok = withContext(Dispatchers.IO) {
                                            PrivateDnsHelper.applyHostname(context, clean)
                                        }
                                        refreshState()
                                        SpectraSounds.toastText(
                                            context,
                                            if (ok) "Applied $clean" else "Failed to apply Private DNS",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                },
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Icon(Icons.Rounded.Dns, null)
                                Spacer(Modifier.width(8.dp))
                                Text("Apply Hostname")
                            }
                        }
                    }
                }
            }

            item(key = "quick_switch") {
                PetalSettingsSection(title = "Tile and widget tap") {
                    PetalGroupContainerCard(position = PetalGroupPosition.TOP) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text("When tapped", style = PetalText.rowTitle)
                            ExpressiveButtonGroup(
                                items = listOf(
                                    ExpressiveSegmentItem("toggle", "Toggle"),
                                    ExpressiveSegmentItem("cycle", "Cycle providers"),
                                ),
                                selectedId = if (cycleMode) "cycle" else "toggle",
                                onItemSelected = { id ->
                                    scope.launch {
                                        AppPreferences.set(AppPreferences.PRIVATE_DNS_CYCLE_MODE, id == "cycle")
                                    }
                                },
                            )
                            Text(
                                if (cycleMode) {
                                    "Automatic, then each provider below in order, then back to " +
                                        if (toggleOff) "Off." else "Automatic."
                                } else {
                                    "Switches between Automatic and your saved hostname" +
                                        if (toggleOff) ", with Off in between." else "."
                                },
                                style = PetalText.rowSubtitle,
                            )
                        }
                    }
                    PetalRowGroup {
                        toggle(
                            icon = Icons.Rounded.PowerSettingsNew,
                            title = "Include Off",
                            subtitle = "Let the tile and widget turn Private DNS fully off",
                            checked = toggleOff,
                            onCheckedChange = { on ->
                                scope.launch { AppPreferences.set(AppPreferences.PRIVATE_DNS_TOGGLE_OFF, on) }
                            },
                        )
                    }
                }
            }

            item(key = "presets_header") {
                PetalSettingsSection(title = "Provider Presets") {}
            }

            itemsIndexed(presets, key = { _, it -> it.id }) { index, preset ->
                val active = currentState.mode == PrivateDnsMode.HOSTNAME &&
                    currentState.hostname.equals(preset.hostname, ignoreCase = true)
                PetalGroupContainerCard(
                    position = petalGroupPositionFor(index, presets.size)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                hostnameInput = preset.hostname
                                scope.launch {
                                    AppPreferences.set(AppPreferences.PRIVATE_DNS_HOSTNAME, preset.hostname)
                                    val ok = withContext(Dispatchers.IO) {
                                        PrivateDnsHelper.applyHostname(context, preset.hostname)
                                    }
                                    refreshState()
                                    if (ok) {
                                        SpectraSounds.toastText(context, "Switched to ${preset.name}", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            }
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                            Text(preset.name, style = PetalText.rowTitle)
                            Text(
                                preset.hostname,
                                style = PetalText.rowSubtitle.copy(fontFamily = FontFamily.Monospace),
                            )
                            Text(preset.description, style = PetalText.rowSubtitle)
                        }
                        if (active) {
                            Icon(
                                Icons.Rounded.CheckCircle,
                                contentDescription = "Active",
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                        IconButton(onClick = {
                            scope.launch { PrivateDnsPresetStore.remove(preset.id) }
                        }) {
                            Icon(Icons.Rounded.Delete, "Remove ${preset.name}")
                        }
                    }
                }
            }

            item(key = "presets_manage") {
                PetalRowGroup {
                    action(
                        icon = Icons.Rounded.Add,
                        title = "Add provider",
                        subtitle = "Save your own DNS-over-TLS hostname",
                        actionLabel = "Add",
                        onClick = {
                            newPresetName = ""
                            newPresetHost = ""
                            showAddDialog = true
                        },
                    )
                    action(
                        icon = Icons.Rounded.RestartAlt,
                        title = "Reset providers",
                        subtitle = "Restore the built-in list",
                        actionLabel = "Reset",
                        onClick = { scope.launch { PrivateDnsPresetStore.reset() } },
                    )
                }
            }

            item(key = "nextdns_helper") {
                PetalSettingsSection(title = "NextDNS Quick Link") {
                    PetalGroupTextFieldRow(
                        icon = Icons.Rounded.Dns,
                        label = "NextDNS Profile ID (e.g. abc123)",
                        value = nextDnsId,
                        onValueChange = { nextDnsId = it },
                        position = PetalGroupPosition.TOP,
                    )
                    PetalGroupContainerCard(position = PetalGroupPosition.BOTTOM) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            PetalButton(
                                enabled = nextDnsId.isNotBlank(),
                                onClick = {
                                    val formatted = "${nextDnsId.trim()}.dns.nextdns.io"
                                    hostnameInput = formatted
                                    scope.launch {
                                        AppPreferences.set(AppPreferences.PRIVATE_DNS_HOSTNAME, formatted)
                                        val ok = withContext(Dispatchers.IO) {
                                            PrivateDnsHelper.applyHostname(context, formatted)
                                        }
                                        refreshState()
                                        SpectraSounds.toastText(
                                            context,
                                            if (ok) "Linked $formatted" else "Failed to apply",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                },
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Icon(Icons.Rounded.Dns, null)
                                Spacer(Modifier.width(8.dp))
                                Text("Apply NextDNS Profile")
                            }
                        }
                    }
                }
            }

            item(key = "wifi_rules") {
                PetalSettingsSection(title = "Per-Wi-Fi Rules") {
                    PetalGroupTextFieldRow(
                        icon = Icons.Rounded.Wifi,
                        label = "Wi-Fi SSID",
                        value = newSsid,
                        onValueChange = { newSsid = it },
                        position = PetalGroupPosition.TOP,
                    )
                    PetalGroupContainerCard(position = if (wifiRules.isEmpty()) PetalGroupPosition.BOTTOM else PetalGroupPosition.MIDDLE) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            ExpressiveButtonGroup(
                                items = PrivateDnsMode.entries.map {
                                    ExpressiveSegmentItem(it.raw, it.label)
                                },
                                selectedId = newRuleMode.raw,
                                onItemSelected = { newRuleMode = PrivateDnsMode.fromRaw(it) },
                            )
                            PetalButton(
                                enabled = newSsid.isNotBlank(),
                                onClick = {
                                    val updated = (wifiRules.filterNot { it.ssid.equals(newSsid.trim(), true) } +
                                        WifiDnsRule(newSsid.trim(), newRuleMode.raw, hostnameInput.trim()))
                                    scope.launch {
                                        AppPreferences.set(
                                            AppPreferences.PRIVATE_DNS_WIFI_RULES_JSON,
                                            PrivateDnsHelper.serializeWifiRules(updated)
                                        )
                                        withContext(Dispatchers.IO) {
                                            PrivateDnsHelper.applyMatchingWifiRule(context, updated)
                                        }
                                        refreshState()
                                    }
                                },
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Icon(Icons.Rounded.Add, null)
                                Spacer(Modifier.width(8.dp))
                                Text("Save Wi-Fi Rule")
                            }
                        }
                    }
                    wifiRules.forEachIndexed { idx, rule ->
                        PetalGroupContainerCard(
                            position = if (idx == wifiRules.lastIndex) PetalGroupPosition.BOTTOM else PetalGroupPosition.MIDDLE
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(rule.ssid, style = PetalText.rowTitle)
                                    Text(
                                        if (rule.mode == PrivateDnsMode.HOSTNAME.raw) rule.hostname else PrivateDnsMode.fromRaw(rule.mode).label,
                                        style = PetalText.rowSubtitle,
                                    )
                                }
                                IconButton(onClick = {
                                    val updated = wifiRules.filterNot { it.ssid == rule.ssid }
                                    scope.launch {
                                        AppPreferences.set(
                                            AppPreferences.PRIVATE_DNS_WIFI_RULES_JSON,
                                            PrivateDnsHelper.serializeWifiRules(updated)
                                        )
                                    }
                                }) {
                                    Icon(Icons.Rounded.Delete, "Remove Rule")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        val cleanHost = newPresetHost.trim()
        val hostValid = ShellInputValidator.isValidHostname(cleanHost)
        val duplicate = presets.any { it.hostname.equals(cleanHost, ignoreCase = true) }
        PetalDialog(
            onDismissRequest = { showAddDialog = false },
            title = "Add provider",
            confirmText = "Add",
            onConfirm = {
                if (newPresetName.isNotBlank() && hostValid && !duplicate) {
                    scope.launch { PrivateDnsPresetStore.add(newPresetName, cleanHost) }
                    showAddDialog = false
                } else {
                    SpectraSounds.toastText(
                        context,
                        when {
                            newPresetName.isBlank() -> "Enter a name"
                            !hostValid -> "Enter a valid hostname"
                            else -> "That hostname is already in the list"
                        },
                        Toast.LENGTH_SHORT,
                    ).show()
                }
            },
        ) {
            Column {
                PetalGroupTextFieldRow(
                    icon = Icons.Rounded.Dns,
                    label = "Name",
                    value = newPresetName,
                    onValueChange = { newPresetName = it },
                    position = PetalGroupPosition.TOP,
                )
                PetalGroupTextFieldRow(
                    icon = Icons.Rounded.Public,
                    label = "DoT hostname",
                    placeholder = "dns.example.com",
                    value = newPresetHost,
                    onValueChange = { newPresetHost = it },
                    supportingText = when {
                        cleanHost.isEmpty() -> null
                        !hostValid -> "Not a valid hostname"
                        duplicate -> "Already in the list"
                        else -> null
                    },
                    position = PetalGroupPosition.BOTTOM,
                )
            }
        }
    }
}
