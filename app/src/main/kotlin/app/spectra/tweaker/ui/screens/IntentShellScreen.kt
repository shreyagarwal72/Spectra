// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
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
import app.spectra.tweaker.features.intentshell.IntentShellReceiver
import app.spectra.tweaker.shizuku.ShizukuManager
import app.spectra.tweaker.shizuku.ShizukuProcessHelper
import app.spectra.tweaker.ui.m3e.PetalButton
import app.spectra.tweaker.ui.m3e.PetalGroupContainerCard
import app.spectra.tweaker.ui.m3e.PetalGroupPosition
import app.spectra.tweaker.ui.m3e.PetalInfoCard
import app.spectra.tweaker.ui.m3e.PetalSettingsSection
import app.spectra.tweaker.ui.m3e.PetalStatusHeroCard
import app.spectra.tweaker.ui.m3e.PetalSwitch
import app.spectra.tweaker.ui.m3e.PetalText
import app.spectra.tweaker.ui.m3e.PetalTonalButton
import app.spectra.tweaker.ui.m3e.SpectraScaffold
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

@Composable
fun IntentShellScreen(navController: NavController) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val shizukuReady = ShizukuManager.isReady()

    val enabled by AppPreferences.get(AppPreferences.INTENT_SHELL_ENABLED, false).collectAsState(false)
    val storedKey by AppPreferences.get(AppPreferences.INTENT_SHELL_KEY, "").collectAsState("")
    val lockUntil by AppPreferences.get(AppPreferences.INTENT_SHELL_LOCK_UNTIL, 0L).collectAsState(0L)

    var testCommand by remember { mutableStateOf("id") }
    var testOutput by remember { mutableStateOf("") }

    LaunchedEffect(storedKey) {
        if (storedKey.isBlank()) {
            AppPreferences.set(AppPreferences.INTENT_SHELL_KEY, UUID.randomUUID().toString())
        }
    }

    fun copyText(label: String, value: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText(label, value))
        Toast.makeText(context, "$label copied", Toast.LENGTH_SHORT).show()
    }

    val isLocked = lockUntil > System.currentTimeMillis()

    SpectraScaffold(
        title = "Intent Shell",
        subtitle = "Automation broadcast receiver",
        pageKey = "intent_shell",
        onBack = { navController.popBackStack() },
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .navigationBarsPadding(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            item(key = "hero") {
                PetalStatusHeroCard(
                    title = if (enabled) "Listener Active" else "Listener Disabled",
                    subtitle = "Run Shizuku commands from Tasker, MacroDroid, or Automate",
                    statusText = if (enabled && shizukuReady) "Ready" else if (!shizukuReady) "Shizuku Needed" else "Off",
                    icon = Icons.Rounded.Terminal,
                    statusActive = enabled && shizukuReady && !isLocked,
                )
            }

            if (!shizukuReady) {
                item(key = "warn") {
                    PetalInfoCard(
                        icon = Icons.Rounded.Warning,
                        title = "Shizuku Required",
                        subtitle = "Grant Shizuku permission so incoming intent commands can execute.",
                        isError = true,
                        actionLabel = "Grant",
                        onAction = { ShizukuManager.requestPermission() },
                    )
                }
            }

            if (isLocked) {
                item(key = "locked") {
                    PetalInfoCard(
                        icon = Icons.Rounded.Warning,
                        title = "Temporarily Locked",
                        subtitle = "A mismatched key triggered a 5-minute security lockout.",
                        isError = true,
                        actionLabel = "Reset Lock",
                        onAction = {
                            scope.launch { AppPreferences.set(AppPreferences.INTENT_SHELL_LOCK_UNTIL, 0L) }
                        },
                    )
                }
            }

            item(key = "controls") {
                PetalSettingsSection(title = "Receiver Configuration") {
                    PetalGroupContainerCard(position = PetalGroupPosition.SINGLE) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                                Text("Enable Intent Shell", style = PetalText.rowTitle)
                                Text(
                                    "Accept external broadcast commands with valid API key",
                                    style = PetalText.rowSubtitle,
                                )
                            }
                            PetalSwitch(
                                checked = enabled,
                                onCheckedChange = {
                                    scope.launch { AppPreferences.set(AppPreferences.INTENT_SHELL_ENABLED, it) }
                                },
                            )
                        }
                    }
                }
            }

            item(key = "key") {
                PetalSettingsSection(title = "API Key & Intent Spec") {
                    PetalGroupContainerCard(position = PetalGroupPosition.SINGLE) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text("Secret Key", style = PetalText.rowTitle)
                            Text(
                                text = storedKey.ifBlank { "Generating..." },
                                style = PetalText.rowSubtitle.copy(fontFamily = FontFamily.Monospace),
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                PetalButton(
                                    onClick = { copyText("Intent Shell Key", storedKey) },
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Icon(Icons.Rounded.ContentCopy, null)
                                    Spacer(Modifier.width(8.dp))
                                    Text("Copy Key")
                                }
                                PetalTonalButton(
                                    onClick = {
                                        scope.launch {
                                            AppPreferences.set(
                                                AppPreferences.INTENT_SHELL_KEY,
                                                UUID.randomUUID().toString()
                                            )
                                        }
                                    },
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Icon(Icons.Rounded.Refresh, null)
                                    Spacer(Modifier.width(8.dp))
                                    Text("Regenerate")
                                }
                            }
                            Text("Broadcast Spec", style = PetalText.rowTitle)
                            Text(
                                text = "Action: ${IntentShellReceiver.ACTION_EXECUTE}\n" +
                                    "Target: Broadcast Receiver\n" +
                                    "Package: ${context.packageName}\n" +
                                    "Extras:\n" +
                                    "  key = <Secret Key>\n" +
                                    "  command = <shell command>\n" +
                                    "  response = <optional reply action>",
                                style = PetalText.rowSubtitle.copy(fontFamily = FontFamily.Monospace),
                            )
                            PetalTonalButton(
                                onClick = { copyText("Intent Action", IntentShellReceiver.ACTION_EXECUTE) },
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Icon(Icons.Rounded.Code, null)
                                Spacer(Modifier.width(8.dp))
                                Text("Copy Action Name")
                            }
                        }
                    }
                }
            }

            item(key = "test") {
                PetalSettingsSection(title = "Test Execution") {
                    PetalGroupContainerCard(position = PetalGroupPosition.SINGLE) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            OutlinedTextField(
                                value = testCommand,
                                onValueChange = { testCommand = it },
                                label = { Text("Command") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            PetalButton(
                                enabled = shizukuReady && testCommand.isNotBlank(),
                                onClick = {
                                    scope.launch {
                                        val (_, out, err) = withContext(Dispatchers.IO) {
                                            ShizukuProcessHelper.runCommandDetailed(testCommand)
                                        }
                                        testOutput = out.ifBlank { err }.ifBlank { "(no output)" }
                                        if (enabled) {
                                            context.sendBroadcast(Intent(IntentShellReceiver.ACTION_EXECUTE).apply {
                                                setPackage(context.packageName)
                                                putExtra("key", storedKey)
                                                putExtra("command", testCommand)
                                            })
                                        }
                                    }
                                },
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Icon(Icons.Rounded.PlayArrow, null)
                                Spacer(Modifier.width(8.dp))
                                Text("Send Test Command")
                            }
                            if (testOutput.isNotBlank()) {
                                Text(
                                    text = testOutput,
                                    style = PetalText.rowSubtitle.copy(fontFamily = FontFamily.Monospace),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
