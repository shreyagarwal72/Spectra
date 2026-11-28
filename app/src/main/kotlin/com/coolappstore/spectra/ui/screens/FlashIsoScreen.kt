// SPDX-License-Identifier: GPL-3.0-or-later
package com.coolappstore.spectra.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.hardware.usb.UsbManager
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Usb
import androidx.compose.material.icons.rounded.Warning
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
import com.coolappstore.spectra.ui.m3e.HeaderActionIcon
import com.coolappstore.spectra.ui.m3e.PetalInfoCard
import com.coolappstore.spectra.ui.m3e.PetalRowGroup
import com.coolappstore.spectra.ui.m3e.PetalSettingsSection
import com.coolappstore.spectra.ui.m3e.PetalStatusHeroCard
import com.coolappstore.spectra.ui.m3e.SpectraScaffold
import kotlinx.coroutines.launch

@Composable
fun FlashIsoScreen(navController: NavController) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var usbDevices by remember { mutableStateOf<List<String>>(emptyList()) }
    var statusMsg by remember { mutableStateOf("") }
    var selectedFile by remember { mutableStateOf("") }
    var isFlashing by remember { mutableStateOf(false) }

    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { selectedFile = it.toString() }
    }

    fun scanUsb() {
        try {
            val usbManager = context.getSystemService(UsbManager::class.java)
            val devices = usbManager?.deviceList?.values?.map {
                "${it.manufacturerName ?: "Unknown"} — ${it.productName ?: "Device ${it.deviceId}"}"
            } ?: emptyList()
            usbDevices = devices.ifEmpty { listOf("No USB devices detected") }
        } catch (_: Exception) {
            usbDevices = listOf("No USB devices detected")
        }
    }

    LaunchedEffect(Unit) { scanUsb() }

    val hasUsb = usbDevices.any { !it.contains("No USB") }

    SpectraScaffold(
        title = "Flash ISO / USB",
        subtitle = "OTG bootable image writer",
        pageKey = "flash_iso",
        onBack = { navController.popBackStack() },
        headerActions = {
            HeaderActionIcon(
                icon = Icons.Rounded.Refresh,
                contentDescription = "Refresh USB devices",
                onClick = { scope.launch { scanUsb() } },
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).navigationBarsPadding(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            item(key = "hero") {
                PetalStatusHeroCard(
                    title = "Flash ISO to USB",
                    subtitle = "Flash bootable images (ISO/IMG) to USB drives via OTG",
                    statusText = if (hasUsb) "USB Connected" else "No USB OTG",
                    icon = Icons.Rounded.Usb,
                    statusActive = hasUsb,
                )
            }

            item(key = "devices") {
                PetalSettingsSection(title = "Connected USB Devices") {
                    PetalRowGroup {
                        usbDevices.forEach { dev ->
                            stat(
                                icon = Icons.Rounded.Usb,
                                label = dev,
                                value = if (dev.contains("No USB")) "None" else "OTG",
                            )
                        }
                    }
                }
            }

            item(key = "file") {
                PetalSettingsSection(title = "ISO / IMG Image") {
                    PetalRowGroup {
                        action(
                            icon = Icons.Rounded.FolderOpen,
                            title = "Select ISO / IMG File",
                            subtitle = if (selectedFile.isEmpty()) "No image selected" else Uri.parse(selectedFile).lastPathSegment ?: "Selected",
                            actionLabel = "Browse",
                            onClick = { filePicker.launch(arrayOf("application/octet-stream", "application/x-iso9660-image", "*/*")) },
                        )
                        if (selectedFile.isNotEmpty() && hasUsb) {
                            action(
                                icon = Icons.Rounded.FlashOn,
                                title = "Flash to USB",
                                subtitle = "Write selected image to OTG drive",
                                actionLabel = "Flash",
                                enabled = !isFlashing,
                                onClick = {
                                    isFlashing = true
                                    statusMsg = "Flashing requires root or ADB. Use with Shizuku: dd if=<iso> of=/dev/block/sdX"
                                    isFlashing = false
                                },
                            )
                        }
                        if (selectedFile.isNotEmpty()) {
                            val ddCmd = "dd if=/sdcard/your.iso of=/dev/block/sda bs=4M status=progress"
                            action(
                                icon = Icons.Rounded.ContentCopy,
                                title = "ADB/Root dd Command",
                                subtitle = ddCmd,
                                actionLabel = "Copy",
                                onClick = {
                                    val clipSvc = context.getSystemService(ClipboardManager::class.java)
                                    clipSvc?.setPrimaryClip(ClipData.newPlainText("dd", ddCmd))
                                    Toast.makeText(context, "Copied!", Toast.LENGTH_SHORT).show()
                                },
                            )
                        }
                    }
                }
            }

            if (statusMsg.isNotEmpty()) {
                item(key = "status") {
                    PetalInfoCard(icon = Icons.Rounded.Info, title = "Status", subtitle = statusMsg, isError = false)
                }
            }

            item(key = "req") {
                PetalInfoCard(
                    icon = Icons.Rounded.Warning,
                    title = "Requirements",
                    subtitle = "Flashing ISO files requires either root access or ADB. Connect a USB OTG drive, select your ISO file, then flash. This writes directly to the USB block device.",
                    isError = true,
                )
            }
        }
    }
}
