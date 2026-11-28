// SPDX-License-Identifier: GPL-3.0-or-later
package com.coolappstore.spectra.ui.screens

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
import androidx.compose.foundation.layout.navigationBarsPadding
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
import com.coolappstore.spectra.ui.m3e.ExpressiveButtonGroup
import com.coolappstore.spectra.ui.m3e.ExpressiveSegmentItem
import com.coolappstore.spectra.ui.m3e.HeaderActionIcon
import com.coolappstore.spectra.ui.m3e.PetalButton
import com.coolappstore.spectra.ui.m3e.PetalGroupContainerCard
import com.coolappstore.spectra.ui.m3e.PetalGroupPosition
import com.coolappstore.spectra.ui.m3e.PetalInfoCard
import com.coolappstore.spectra.ui.m3e.PetalOutlinedButton
import com.coolappstore.spectra.ui.m3e.PetalRowGroup
import com.coolappstore.spectra.ui.m3e.PetalSettingsSection
import com.coolappstore.spectra.ui.m3e.PetalStatusHeroCard
import com.coolappstore.spectra.ui.m3e.PetalText
import com.coolappstore.spectra.ui.m3e.SpectraColorPickerDialog
import com.coolappstore.spectra.ui.m3e.SpectraScaffold
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Composable
fun SecondaryDisplayScreen(navController: NavController) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val displayManager = remember {
        context.getSystemService(Context.DISPLAY_SERVICE) as DisplayManager
    }
    var displays by remember { mutableStateOf(displayManager.displays.toList()) }
    var activePresentation by remember { mutableStateOf<Presentation?>(null) }
    var presentationContent by remember { mutableStateOf("Spectra") }
    var displayMode by remember { mutableStateOf("text") }
    var selectedDisplayIndex by remember { mutableIntStateOf(-1) }
    var bgColorHex by remember { mutableStateOf("#1A1A2E") }
    var showColorPicker by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        val listener = object : DisplayManager.DisplayListener {
            override fun onDisplayAdded(displayId: Int) {
                displays = displayManager.displays.toList()
            }

            override fun onDisplayRemoved(displayId: Int) {
                displays = displayManager.displays.toList()
                if (activePresentation?.display?.displayId == displayId) {
                    activePresentation?.dismiss()
                    activePresentation = null
                    selectedDisplayIndex = -1
                }
            }

            override fun onDisplayChanged(displayId: Int) {
                displays = displayManager.displays.toList()
            }
        }
        displayManager.registerDisplayListener(listener, null)
        onDispose {
            displayManager.unregisterDisplayListener(listener)
            activePresentation?.dismiss()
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
                onClick = { displays = displayManager.displays.toList() },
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
                    title = "Secondary Display",
                    subtitle = "Project content to HDMI/MHL, Miracast, or external screen",
                    statusText = if (activePresentation != null) {
                        "Presenting on ${displays.getOrNull(selectedDisplayIndex)?.name ?: "display"}"
                    } else {
                        "${displays.size} connected"
                    },
                    icon = Icons.Rounded.Cast,
                    statusActive = activePresentation != null,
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
                            displays.forEachIndexed { idx, display ->
                                val isPrimary = display.displayId == Display.DEFAULT_DISPLAY
                                val isSelected = selectedDisplayIndex == idx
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
                                        if (!isPrimary) selectedDisplayIndex = if (isSelected) -1 else idx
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
                            val selIdx = selectedDisplayIndex
                            if (selIdx < 0 || selIdx >= displays.size) {
                                Toast.makeText(context, "Select a secondary display first", Toast.LENGTH_SHORT).show()
                                return@PetalButton
                            }
                            scope.launch(Dispatchers.Main) {
                                try {
                                    activePresentation?.dismiss()
                                    val targetDisplay = displays[selIdx]
                                    val bgArgb = runCatching {
                                        android.graphics.Color.parseColor(bgColorHex)
                                    }.getOrDefault(android.graphics.Color.parseColor("#1A1A2E"))
                                    val textToDraw = presentationContent.ifEmpty { "Spectra" }

                                    val mode = displayMode
                                    val presentation = object : Presentation(context, targetDisplay) {
                                        private val scrollHandler = Handler(Looper.getMainLooper())
                                        private var scrollRunnable: Runnable? = null

                                        override fun onCreate(savedInstanceState: Bundle?) {
                                            super.onCreate(savedInstanceState)
                                            when (mode) {
                                                "clock" -> {
                                                    val col = LinearLayout(context).apply {
                                                        orientation = LinearLayout.VERTICAL
                                                        gravity = Gravity.CENTER
                                                        setBackgroundColor(bgArgb)
                                                        setPadding(48, 48, 48, 48)
                                                    }
                                                    val clock = TextClock(context).apply {
                                                        format12Hour = "hh:mm"
                                                        format24Hour = "HH:mm"
                                                        textSize = 84f
                                                        setTextColor(android.graphics.Color.WHITE)
                                                        gravity = Gravity.CENTER
                                                        typeface = Typeface.DEFAULT_BOLD
                                                    }
                                                    val date = TextClock(context).apply {
                                                        format12Hour = "EEEE, MMM d"
                                                        format24Hour = "EEEE, MMM d"
                                                        textSize = 28f
                                                        setTextColor(android.graphics.Color.LTGRAY)
                                                        gravity = Gravity.CENTER
                                                    }
                                                    col.addView(clock)
                                                    col.addView(date)
                                                    if (textToDraw.isNotBlank()) {
                                                        val sub = TextView(context).apply {
                                                            text = textToDraw
                                                            textSize = 22f
                                                            setTextColor(android.graphics.Color.GRAY)
                                                            gravity = Gravity.CENTER
                                                            setPadding(0, 24, 0, 0)
                                                        }
                                                        col.addView(sub)
                                                    }
                                                    setContentView(col)
                                                }
                                                "teleprompter" -> {
                                                    val scroll = ScrollView(context).apply { setBackgroundColor(bgArgb) }
                                                    val tv = TextView(context).apply {
                                                        text = "$textToDraw\n\n\n"
                                                        textSize = 44f
                                                        setTextColor(android.graphics.Color.WHITE)
                                                        setPadding(64, 120, 64, 240)
                                                    }
                                                    scroll.addView(tv)
                                                    setContentView(scroll)
                                                    val r = object : Runnable {
                                                        override fun run() {
                                                            scroll.smoothScrollBy(0, 2)
                                                            scrollHandler.postDelayed(this, 30L)
                                                        }
                                                    }
                                                    scrollRunnable = r
                                                    scrollHandler.postDelayed(r, 800L)
                                                }
                                                else -> {
                                                    val root = FrameLayout(context).apply { setBackgroundColor(bgArgb) }
                                                    val tv = TextView(context).apply {
                                                        text = textToDraw
                                                        textSize = 48f
                                                        setTextColor(android.graphics.Color.WHITE)
                                                        gravity = Gravity.CENTER
                                                        typeface = Typeface.DEFAULT_BOLD
                                                    }
                                                    root.addView(
                                                        tv,
                                                        FrameLayout.LayoutParams(
                                                            FrameLayout.LayoutParams.MATCH_PARENT,
                                                            FrameLayout.LayoutParams.MATCH_PARENT,
                                                        ),
                                                    )
                                                    setContentView(root)
                                                }
                                            }
                                        }

                                        override fun dismiss() {
                                            scrollRunnable?.let { scrollHandler.removeCallbacks(it) }
                                            scrollRunnable = null
                                            super.dismiss()
                                        }
                                    }
                                    presentation.show()
                                    activePresentation = presentation
                                    Toast.makeText(context, "Presenting on ${displays[selIdx].name}", Toast.LENGTH_SHORT).show()
                                } catch (e: Exception) {
                                    Toast.makeText(context, "Error: ${e.message}", Toast.LENGTH_LONG).show()
                                }
                            }
                        },
                        modifier = Modifier.weight(1f),
                        enabled = selectedDisplayIndex >= 0,
                    ) {
                        Icon(Icons.Rounded.Cast, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Show on Display", style = PetalText.button)
                    }

                    PetalOutlinedButton(
                        onClick = {
                            activePresentation?.dismiss()
                            activePresentation = null
                            Toast.makeText(context, "Presentation stopped", Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.weight(1f),
                        enabled = activePresentation != null,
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
