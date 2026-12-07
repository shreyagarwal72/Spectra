// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.screens

import app.spectra.tweaker.utils.SpectraSounds
import android.app.Presentation
import android.content.Context
import android.graphics.Typeface
import android.hardware.display.DisplayManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Display
import android.view.Gravity
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextClock
import android.widget.TextView
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.Colorize
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import app.spectra.tweaker.ui.m3e.ExpressiveButtonGroup
import app.spectra.tweaker.ui.m3e.ExpressiveSegmentItem
import app.spectra.tweaker.ui.m3e.HeaderActionIcon
import app.spectra.tweaker.ui.m3e.PetalButton
import app.spectra.tweaker.ui.m3e.PetalGroupContainerCard
import app.spectra.tweaker.ui.m3e.PetalGroupPosition
import app.spectra.tweaker.ui.m3e.PetalInfoCard
import app.spectra.tweaker.ui.m3e.PetalRowGroup
import app.spectra.tweaker.ui.m3e.PetalSettingsSection
import app.spectra.tweaker.ui.m3e.PetalStatusHeroCard
import app.spectra.tweaker.ui.m3e.PetalText
import app.spectra.tweaker.ui.m3e.PetalTonalButton
import app.spectra.tweaker.ui.m3e.SpectraColorPickerDialog
import app.spectra.tweaker.ui.m3e.SpectraScaffold
import app.spectra.tweaker.ui.m3e.spectraNavBarContentPadding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Composable
fun SecondaryDisplayScreen(navController: NavController) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val displayManager = remember {
        context.getSystemService(Context.DISPLAY_SERVICE) as DisplayManager
    }
    var displays by remember { mutableStateOf(app.spectra.tweaker.features.secondarydisplay.SecondaryDisplayManager.getPresentationDisplays(displayManager)) }
    val activeDisplayId by app.spectra.tweaker.features.secondarydisplay.SecondaryDisplayManager.activeDisplayId.collectAsState()
    var presentationContent by remember { mutableStateOf("Spectra") }
    var displayMode by remember { mutableStateOf("text") }
    var selectedDisplayId by remember { mutableStateOf<Int?>(activeDisplayId) }
    var bgColorHex by remember { mutableStateOf("#1A1A2E") }
    var showColorPicker by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        val listener = object : DisplayManager.DisplayListener {
            override fun onDisplayAdded(displayId: Int) {
                displays = app.spectra.tweaker.features.secondarydisplay.SecondaryDisplayManager.getPresentationDisplays(displayManager)
            }

            override fun onDisplayRemoved(displayId: Int) {
                displays = app.spectra.tweaker.features.secondarydisplay.SecondaryDisplayManager.getPresentationDisplays(displayManager)
                if (activeDisplayId == displayId) {
                    app.spectra.tweaker.features.secondarydisplay.SecondaryDisplayManager.dismiss()
                }
                if (selectedDisplayId == displayId) {
                    selectedDisplayId = null
                }
            }

            override fun onDisplayChanged(displayId: Int) {
                displays = app.spectra.tweaker.features.secondarydisplay.SecondaryDisplayManager.getPresentationDisplays(displayManager)
            }
        }
        displayManager.registerDisplayListener(listener, null)
        onDispose {
            displayManager.unregisterDisplayListener(listener)
        }
    }

    if (showColorPicker) {
        SpectraColorPickerDialog(
            initialHex = bgColorHex,
            onDismiss = { showColorPicker = false },
            onColorSelected = { bgColorHex = it },
        )
    }

    SpectraScaffold(
        title = "Secondary Display",
        subtitle = "${displays.size} display(s) connected",
        pageKey = "secondary_display",
        onBack = { navController.popBackStack() },
        headerActions = {
            HeaderActionIcon(
                icon = Icons.Rounded.Refresh,
                contentDescription = "Refresh displays",
                onClick = { displays = app.spectra.tweaker.features.secondarydisplay.SecondaryDisplayManager.getPresentationDisplays(displayManager) },
            )
        },
        contentBehindNavBar = true,
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = spectraNavBarContentPadding(),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            item(key = "hero") {
                PetalStatusHeroCard(
                    title = "Secondary Display",
                    subtitle = "Project content to HDMI/MHL, Miracast, or external screen",
                    statusText = if (activeDisplayId != null) {
                        "Presenting on ${displays.firstOrNull { it.displayId == activeDisplayId }?.name ?: "display $activeDisplayId"}"
                    } else {
                        "${displays.size} connected"
                    },
                    icon = Icons.Rounded.Cast,
                    statusActive = activeDisplayId != null,
                )
            }

            item(key = "displays") {
                PetalSettingsSection(title = "Connected Displays (${displays.size})") {
                    if (displays.isEmpty()) {
                        PetalInfoCard(
                            icon = Icons.Rounded.Cast,
                            title = "No external displays found",
                            subtitle = "Connect a display via HDMI adapter or Miracast",
                            isError = false,
                        )
                    } else {
                        PetalRowGroup {
                            displays.forEach { display ->
                                val isPrimary = display.displayId == Display.DEFAULT_DISPLAY
                                val isSelected = selectedDisplayId == display.displayId
                                radio(
                                    icon = Icons.Rounded.Cast,
                                    title = display.name ?: "Display ${display.displayId}",
                                    subtitle = buildString {
                                        append("ID: ${display.displayId}")
                                        if (isPrimary) append(" · Primary")
                                    },
                                    selected = isSelected,
                                    enabled = !isPrimary,
                                    onClick = {
                                        if (!isPrimary) selectedDisplayId = if (isSelected) null else display.displayId
                                    },
                                )
                            }
                        }
                    }
                }
            }

            item(key = "content") {
                PetalSettingsSection(title = "Presentation Mode & Content") {
                    PetalGroupContainerCard(position = PetalGroupPosition.TOP) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Display Mode", style = PetalText.rowTitle)
                            ExpressiveButtonGroup(
                                items = listOf(
                                    ExpressiveSegmentItem("text", "Text"),
                                    ExpressiveSegmentItem("teleprompter", "Teleprompter"),
                                    ExpressiveSegmentItem("clock", "Desk Clock"),
                                ),
                                selectedId = displayMode,
                                onItemSelected = { displayMode = it },
                            )
                        }
                    }
                    PetalRowGroup {
                        textField(
                            icon = Icons.Rounded.TextFields,
                            label = if (displayMode == "teleprompter") "Script to scroll on external display" else "Text / subtitle on secondary display",
                            value = presentationContent,
                            onValueChange = { presentationContent = it },
                        )
                        action(
                            icon = Icons.Rounded.Colorize,
                            title = "Background Color",
                            subtitle = bgColorHex,
                            actionLabel = "Pick",
                            onClick = { showColorPicker = true },
                        )
                    }
                }
            }

            item(key = "actions") {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PetalButton(
                        onClick = {
                            val targetDisplay = displays.firstOrNull { it.displayId == selectedDisplayId }
                            if (targetDisplay == null) {
                                SpectraSounds.toastText(context, "Select a secondary display first", Toast.LENGTH_SHORT).show()
                                return@PetalButton
                            }
                            scope.launch(Dispatchers.Main) {
                                try {
                                    app.spectra.tweaker.features.secondarydisplay.SecondaryDisplayManager.showPresentation(
                                        context = context,
                                        targetDisplay = targetDisplay,
                                        mode = displayMode,
                                        content = presentationContent,
                                        bgColorHex = bgColorHex,
                                    )
                                    SpectraSounds.toastText(context, "Presenting on ${targetDisplay.name}", Toast.LENGTH_SHORT).show()
                                } catch (e: Exception) {
                                    SpectraSounds.toastText(context, "Error: ${e.message}", Toast.LENGTH_LONG).show()
                                }
                            }
                        },
                        modifier = Modifier.weight(1f),
                        enabled = selectedDisplayId != null,
                    ) {
                        Icon(Icons.Rounded.Cast, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Show on Display", style = PetalText.button)
                    }

                    PetalTonalButton(
                        onClick = {
                            app.spectra.tweaker.features.secondarydisplay.SecondaryDisplayManager.dismiss()
                            SpectraSounds.toastText(context, "Presentation stopped", Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.weight(1f),
                        enabled = activeDisplayId != null,
                    ) {
                        Icon(Icons.Rounded.Stop, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Stop", style = PetalText.button)
                    }
                }
            }

            item(key = "info") {
                PetalInfoCard(
                    icon = Icons.Rounded.Info,
                    title = "How to Connect",
                    subtitle = "Use a USB-C to HDMI adapter, or enable screen mirroring / Miracast from your phone's quick settings to cast to a TV.",
                    isError = false,
                )
            }
        }
    }
}
