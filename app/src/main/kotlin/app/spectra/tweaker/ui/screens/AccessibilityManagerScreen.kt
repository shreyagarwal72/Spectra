// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.screens
import app.spectra.tweaker.i18n.trText
import app.spectra.tweaker.ui.m3e.SpectraIcons

import app.spectra.tweaker.utils.SpectraSounds
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import app.spectra.tweaker.ui.m3e.TrText as Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import app.spectra.tweaker.features.a11ymanager.A11yServiceEntry
import app.spectra.tweaker.features.a11ymanager.SpectraA11yManager
import app.spectra.tweaker.ui.m3e.HeaderActionIcon
import app.spectra.tweaker.ui.m3e.PetalFilterChip
import app.spectra.tweaker.ui.m3e.PetalGroup
import app.spectra.tweaker.ui.m3e.PetalGroupPosition
import app.spectra.tweaker.ui.m3e.PetalInfoCard
import app.spectra.tweaker.ui.m3e.PetalSettingsSection
import app.spectra.tweaker.ui.m3e.PetalSettingsToggleRow
import app.spectra.tweaker.ui.m3e.PetalText
import app.spectra.tweaker.ui.m3e.PetalTonalButton
import app.spectra.tweaker.ui.m3e.SpectraScaffold
import app.spectra.tweaker.ui.m3e.spectraNavBarContentPadding
import kotlinx.coroutines.launch

@Composable
fun AccessibilityManagerScreen(navController: NavController) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var services by remember { mutableStateOf<List<A11yServiceEntry>>(emptyList()) }

    fun reload() {
        services = SpectraA11yManager.listInstalledServices(context)
    }

    LaunchedEffect(Unit) { reload() }

    SpectraScaffold(
        title = "Accessibility Manager",
        pageKey = "a11y_manager",
        subtitle = "${services.count { it.isEnabled }} of ${services.size} services active",
        onBack = { navController.popBackStack() },
        headerActions = {
            HeaderActionIcon(
                icon = SpectraIcons.Refresh,
                contentDescription = trText("Refresh"),
                onClick = { reload() },
            )
        },
        contentBehindNavBar = true,
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = spectraNavBarContentPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "info") {
                PetalInfoCard(
                    icon = SpectraIcons.Shield,
                    title = "Toggle & Keep-Alive",
                    subtitle = "Enable or disable any Accessibility Service via WRITE_SECURE_SETTINGS or Shizuku, and pin services to Keep-Alive.",
                )
            }

            item(key = "enforce") {
                val keepAliveCount = services.count { it.isKeepAlive }
                if (keepAliveCount > 0) {
                    PetalTonalButton(
                        onClick = {
                            scope.launch {
                                val restored = SpectraA11yManager.enforceKeepAlive(context)
                                reload()
                                SpectraSounds.toastText(
                                    context,
                                    if (restored > 0) "Restored $restored service(s)" else "All keep-alive services active",
                                    Toast.LENGTH_SHORT,
                                ).show()
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(SpectraIcons.Lock, contentDescription = null)
                        Text(" Enforce Keep-Alive ($keepAliveCount)", style = PetalText.button)
                    }
                }
            }

            item(key = "services") {
                PetalSettingsSection(title = "Installed Services") {
                    if (services.isEmpty()) {
                        Text(
                            "No accessibility services found.",
                            style = PetalText.rowSubtitle,
                            modifier = Modifier.padding(12.dp),
                        )
                    } else {
                        PetalGroup(rowCount = services.size) { index, pos ->
                            val svc = services[index]
                            Column {
                                PetalSettingsToggleRow(
                                    title = svc.label,
                                    subtitle = svc.id,
                                    icon = SpectraIcons.AccessibilityNew,
                                    checked = svc.isEnabled,
                                    position = if (pos == PetalGroupPosition.SINGLE) PetalGroupPosition.SINGLE else pos,
                                    onCheckedChange = { enable ->
                                        scope.launch {
                                            val ok = SpectraA11yManager.setServiceEnabled(context, svc.id, enable)
                                            if (!ok) {
                                                SpectraSounds.toastText(
                                                    context,
                                                    "Grant WRITE_SECURE_SETTINGS or Shizuku first",
                                                    Toast.LENGTH_SHORT,
                                                ).show()
                                            }
                                            reload()
                                        }
                                    },
                                )
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 4.dp),
                                    horizontalArrangement = Arrangement.End,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    PetalFilterChip(
                                        selected = svc.isKeepAlive,
                                        onClick = {
                                            SpectraA11yManager.setKeepAlive(context, svc.id, !svc.isKeepAlive)
                                            reload()
                                        },
                                        label = {
                                            Text(
                                                if (svc.isKeepAlive) "Keep-Alive On" else "Pin Keep-Alive",
                                                style = PetalText.caption,
                                            )
                                        },
                                    )
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                }
            }
        }
    }
}
