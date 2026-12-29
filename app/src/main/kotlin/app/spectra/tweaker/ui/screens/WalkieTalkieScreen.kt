// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.screens

import app.spectra.tweaker.utils.SpectraSounds
import android.Manifest
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.rememberCoroutineScope
import app.spectra.tweaker.features.walkietalkie.WalkieTalkieService
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import app.spectra.tweaker.ui.kit.IconButton
import androidx.compose.material3.MaterialTheme
import app.spectra.tweaker.ui.kit.OutlinedTextField
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import app.spectra.tweaker.features.walkietalkie.WalkieTalkieManager
import app.spectra.tweaker.ui.m3e.PetalButton
import app.spectra.tweaker.ui.m3e.PetalGroupContainerCard
import app.spectra.tweaker.ui.m3e.PetalInfoCard
import app.spectra.tweaker.ui.m3e.PetalRowGroup
import app.spectra.tweaker.ui.m3e.PetalSettingsSection
import app.spectra.tweaker.ui.m3e.PetalStatusHeroCard
import app.spectra.tweaker.ui.m3e.PetalText
import app.spectra.tweaker.ui.m3e.SpectraScaffold
import app.spectra.tweaker.utils.PermissionManager

@Composable
fun WalkieTalkieScreen(navController: NavController) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isTalking by WalkieTalkieManager.talking.collectAsState()
    val peers by WalkieTalkieManager.peers.collectAsState()
    val speaker by WalkieTalkieManager.speaker.collectAsState()
    val chatMessages by WalkieTalkieManager.messages.collectAsState()
    val background by WalkieTalkieService.running.collectAsState()
    var chatText by remember { mutableStateOf("") }
    var activeTab by remember { mutableIntStateOf(0) }
    var hasAudio by remember { mutableStateOf(PermissionManager.hasRecordAudio(context)) }
    var channelName by remember { mutableStateOf(WalkieTalkieManager.channel) }
    var password by remember { mutableStateOf("") }
    val audioPerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { hasAudio = it }

    DisposableEffect(Unit) {
        WalkieTalkieManager.start(context)
        onDispose {
            WalkieTalkieManager.stopTalking()
            if (!WalkieTalkieService.running.value) WalkieTalkieManager.stop()
        }
    }

    SpectraScaffold(
        title = "Walkie Talkie",
        subtitle = "Encrypted push-to-talk on your Wi-Fi",
        pageKey = "walkie_talkie",
        onBack = { navController.popBackStack() },
        contentBehindNavBar = true,
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            val tabs = listOf("Talk", "Chat", "Setup")
            if (app.spectra.tweaker.ui.kit.isMiuix()) {
                top.yukonga.miuix.kmp.basic.TabRow(
                    tabs = tabs,
                    selectedTabIndex = activeTab,
                    onTabSelected = { activeTab = it },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                )
            } else {
                TabRow(selectedTabIndex = activeTab, modifier = Modifier.fillMaxWidth()) {
                    tabs.forEachIndexed { i, title ->
                        Tab(
                            selected = activeTab == i,
                            onClick = { activeTab = i },
                            text = { Text(title, style = PetalText.tabLabel) },
                        )
                    }
                }
            }

            when (activeTab) {
                0 -> Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp),
                ) {
                    PetalStatusHeroCard(
                        title = when { isTalking -> "Transmitting…"; speaker.isNotEmpty() -> "$speaker is talking"; else -> "Ready" },
                        subtitle = if (peers.isEmpty()) "No one else on this channel yet" else "Nearby: ${peers.joinToString()}",
                        statusText = if (isTalking) "Live" else "Standby",
                        icon = if (isTalking) Icons.Rounded.GraphicEq else Icons.Rounded.Mic,
                        statusActive = isTalking,
                    )

                    if (!hasAudio) {
                        PetalButton(
                            onClick = { audioPerm.launch(Manifest.permission.RECORD_AUDIO) },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Icon(Icons.Rounded.Mic, null)
                            Spacer(Modifier.width(6.dp))
                            Text("Grant Microphone", style = PetalText.button)
                        }
                    }

                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        PetalButton(
                            onClick = {
                                if (!hasAudio) return@PetalButton
                                if (isTalking) WalkieTalkieManager.stopTalking() else WalkieTalkieManager.startTalking()
                            },
                            modifier = Modifier.size(140.dp).clip(CircleShape),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isTalking) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                            ),
                            enabled = hasAudio,
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(if (isTalking) Icons.Rounded.MicOff else Icons.Rounded.Mic, null, Modifier.size(40.dp))
                                Text(if (isTalking) "Tap to stop" else "Tap to talk", style = PetalText.badge)
                            }
                        }
                    }

                    PetalInfoCard(
                        icon = Icons.Rounded.Info,
                        title = if (!hasAudio) "Microphone Required" else "Same-Network Broadcast",
                        subtitle = if (!hasAudio) "Grant microphone permission to transmit audio." else "Both phones must be on the same Wi-Fi network or hotspot.",
                        isError = !hasAudio,
                    )
                }

                1 -> Column(Modifier.fillMaxSize()) {
                    LazyColumn(
                        Modifier.weight(1f).padding(horizontal = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        contentPadding = PaddingValues(vertical = 8.dp),
                    ) {
                        if (chatMessages.isEmpty()) {
                            item {
                                Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Icon(Icons.Rounded.Forum, null, modifier = Modifier.size(36.dp), tint = MaterialTheme.colorScheme.primary)
                                        Spacer(Modifier.height(6.dp))
                                        Text(
                                            "Messages appear here when received",
                                            style = PetalText.rowSubtitle,
                                            textAlign = TextAlign.Center,
                                        )
                                    }
                                }
                            }
                        } else {
                            items(chatMessages.size) { i ->
                                val msg = chatMessages[i]
                                Row(
                                    Modifier.fillMaxWidth(),
                                    horizontalArrangement = if (msg.isMine) Arrangement.End else Arrangement.Start,
                                ) {
                                    PetalGroupContainerCard(
                                        modifier = Modifier.widthIn(max = 280.dp),
                                        containerColor = if (msg.isMine) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                                    ) {
                                        Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                                            Text(
                                                msg.text,
                                                color = if (msg.isMine) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                            )
                                            Text(
                                                msg.time,
                                                style = PetalText.badge,
                                                color = if (msg.isMine) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.7f) else MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    Row(
                        Modifier.fillMaxWidth().padding(12.dp).imePadding(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedTextField(
                            value = chatText,
                            onValueChange = { chatText = it },
                            placeholder = { Text("Type a message…") },
                            miuixPlaceholder = "Type a message…",
                            modifier = Modifier.weight(1f),
                            maxLines = 3,
                            shape = MaterialTheme.shapes.extraLarge,
                        )
                        val send = {
                            if (chatText.isNotBlank()) {
                                WalkieTalkieManager.sendChatMessage(chatText)
                                chatText = ""
                            }
                        }
                        val sendIcon: @Composable () -> Unit = {
                            Icon(Icons.AutoMirrored.Rounded.Send, null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(20.dp))
                        }
                        if (app.spectra.tweaker.ui.kit.isMiuix()) {
                            top.yukonga.miuix.kmp.basic.FloatingActionButton(
                                onClick = send,
                                modifier = Modifier.size(48.dp),
                                minWidth = 48.dp,
                                minHeight = 48.dp,
                                content = sendIcon,
                            )
                        } else {
                            FloatingActionButton(
                                onClick = send,
                                modifier = Modifier.size(48.dp),
                                containerColor = MaterialTheme.colorScheme.primary,
                                content = sendIcon,
                            )
                        }
                    }
                }

                2 -> LazyColumn(
                    Modifier.fillMaxSize().imePadding(),
                    contentPadding = app.spectra.tweaker.ui.m3e.spectraNavBarContentPadding(),
                    verticalArrangement = Arrangement.spacedBy(18.dp),
                ) {
                    item(key = "background") {
                        PetalSettingsSection(title = "Background") {
                            PetalRowGroup {
                                toggle(
                                    icon = Icons.Rounded.Mic,
                                    title = "Background talk",
                                    subtitle = "Keeps listening and shows a hold-to-talk button",
                                    checked = background,
                                    onCheckedChange = { on ->
                                        if (!on) {
                                            WalkieTalkieService.stop(context)
                                            // The service stops the engine; bring it back for this screen.
                                            scope.launch { delay(500); WalkieTalkieManager.start(context) }
                                        } else if (!hasAudio) {
                                            audioPerm.launch(Manifest.permission.RECORD_AUDIO)
                                        } else {
                                            WalkieTalkieService.start(context)
                                            if (!Settings.canDrawOverlays(context)) {
                                                context.startActivity(
                                                    Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}")),
                                                )
                                            }
                                        }
                                    },
                                )
                            }
                        }
                    }
                    item(key = "channel") {
                        PetalSettingsSection(title = "Channel") {
                            PetalRowGroup {
                                textField(
                                    icon = Icons.Rounded.Wifi,
                                    label = "Channel name",
                                    value = channelName,
                                    onValueChange = { channelName = it },
                                )
                                textField(
                                    icon = Icons.Rounded.Info,
                                    label = "Password",
                                    value = password,
                                    onValueChange = { password = it },
                                    supportingText = "Both phones need the same name and password",
                                )
                            }
                        }
                    }
                    item(key = "join") {
                        PetalButton(
                            onClick = {
                                WalkieTalkieManager.setChannel(channelName, password)
                                SpectraSounds.toastText(context, "Joined channel", Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text("Join channel", style = PetalText.button) }
                    }
                }
            }
        }
    }
}
