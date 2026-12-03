// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.screens

import android.content.ComponentName
import android.content.Intent
import android.net.Uri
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
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
            Toast.makeText(context, "Unable to open link", Toast.LENGTH_SHORT).show()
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
            Toast.makeText(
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
        Toast.makeText(context, "Radio Info activity not available on this ROM", Toast.LENGTH_SHORT).show()
    }

    SpectraScaffold(
        title = "Switcher 5G",
        onBack = { navController.popBackStack() },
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
                        Button(onClick = { openUrl(SWITCHER_5G_URL) }) {
                            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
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
                    icon = Icons.Rounded.SignalCellularAlt,
                    title = "5G Only (NR Only)",
                    subtitle = "Lock cellular radio strictly to 5G NR",
                    position = PetalGroupPosition.TOP,
                    onClick = { applyNetworkMode(23, "5G Only (NR Only)") },
                )
            }

            item(key = "mode_nr_lte") {
                PetalGroupRow(
                    icon = Icons.Rounded.CellTower,
                    title = "5G / LTE Auto",
                    subtitle = "Prefer 5G NR with LTE fallback",
                    position = PetalGroupPosition.MIDDLE,
                    onClick = { applyNetworkMode(26, "5G / LTE Auto") },
                )
            }

            item(key = "mode_lte_only") {
                PetalGroupRow(
                    icon = Icons.Rounded.SettingsInputAntenna,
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
                    icon = Icons.AutoMirrored.Rounded.OpenInNew,
                    title = "Open Phone Radio Info",
                    subtitle = "Launch hidden *#*#4636#*#* network testing menu",
                    position = PetalGroupPosition.SINGLE,
                    onClick = { openRadioInfo() },
                )
            }
        }
    }
}
