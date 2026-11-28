// SPDX-License-Identifier: GPL-3.0-or-later
package com.coolappstore.spectra.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Colorize
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.coolappstore.spectra.ui.m3e.PetalGroupContainerCard
import com.coolappstore.spectra.ui.m3e.PetalInfoCard
import com.coolappstore.spectra.ui.m3e.PetalOutlinedButton
import com.coolappstore.spectra.ui.m3e.PetalRowGroup
import com.coolappstore.spectra.ui.m3e.PetalSettingsSection
import com.coolappstore.spectra.ui.m3e.PetalStatusHeroCard
import com.coolappstore.spectra.ui.m3e.PetalText
import com.coolappstore.spectra.ui.m3e.PetalTonalButton
import com.coolappstore.spectra.ui.m3e.SpectraColorPickerDialog
import com.coolappstore.spectra.ui.m3e.SpectraScaffold
import com.coolappstore.spectra.ui.m3e.statusColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun EyeDropperScreen(navController: NavController) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var pickedColor by remember { mutableStateOf<Color?>(null) }
    var hexValue by remember { mutableStateOf("") }
    var showFullPicker by remember { mutableStateOf(false) }

    var samplerBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var samplerImageUri by remember { mutableStateOf<Uri?>(null) }
    var sampleX by remember { mutableFloatStateOf(0.5f) }
    var sampleY by remember { mutableFloatStateOf(0.5f) }

    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        uri?.let {
            samplerImageUri = it
            scope.launch(Dispatchers.IO) {
                try {
                    val stream = context.contentResolver.openInputStream(it)
                    val bmp = BitmapFactory.decodeStream(stream)
                    stream?.close()
                    withContext(Dispatchers.Main) {
                        samplerBitmap = bmp
                        if (bmp != null) {
                            val px = bmp.getPixel(bmp.width / 2, bmp.height / 2)
                            pickedColor = Color(px)
                            hexValue = "#%06X".format(px and 0xFFFFFF)
                        }
                    }
                } catch (e: Exception) { com.coolappstore.spectra.utils.SpectraLog.w("EyeDropperScreen", "Handled Exception", e) }
            }
        }
    }

    if (showFullPicker) {
        SpectraColorPickerDialog(
            initialHex = hexValue.ifEmpty { "#2196F3" },
            onDismiss = { showFullPicker = false },
            onColorSelected = { hex ->
                hexValue = hex
                pickedColor = runCatching { Color(android.graphics.Color.parseColor(hex)) }.getOrNull()
            },
        )
    }

    fun samplePixel(nx: Float, ny: Float) {
        val bmp = samplerBitmap ?: return
        val px = (nx * (bmp.width - 1)).toInt().coerceIn(0, bmp.width - 1)
        val py = (ny * (bmp.height - 1)).toInt().coerceIn(0, bmp.height - 1)
        val argb = bmp.getPixel(px, py)
        pickedColor = Color(argb)
        hexValue = "#%06X".format(argb and 0xFFFFFF)
        sampleX = nx
        sampleY = ny
    }

    val statusColors = MaterialTheme.colorScheme.statusColors

    SpectraScaffold(
        title = "Eye Dropper",
        subtitle = if (hexValue.isNotEmpty()) hexValue else "HSV, image pixel & hex picker",
        pageKey = "eye_dropper",
        onBack = { navController.popBackStack() },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).navigationBarsPadding(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            item(key = "hero") {
                PetalStatusHeroCard(
                    title = "Eye Dropper / Color Picker",
                    subtitle = "Pick from HSV wheel, sample any image pixel, or enter hex",
                    statusText = if (pickedColor != null) hexValue else "No color picked",
                    icon = Icons.Rounded.Colorize,
                    statusActive = pickedColor != null,
                )
            }

            val currentColor = pickedColor
            if (currentColor != null) {
                item(key = "preview") {
                    val c = currentColor
                    PetalSettingsSection(title = "Picked Color") {
                        PetalRowGroup {
                            row { pos, _ ->
                                PetalGroupContainerCard(position = pos) {
                                    Row(
                                        Modifier.padding(16.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                                    ) {
                                        Box(
                                            Modifier
                                                .size(56.dp)
                                                .clip(MaterialTheme.shapes.large)
                                                .background(c)
                                                .border(2.dp, MaterialTheme.colorScheme.outline, MaterialTheme.shapes.large),
                                        )
                                        Column(Modifier.weight(1f)) {
                                            Text(hexValue, style = PetalText.cardTitle, color = MaterialTheme.colorScheme.primary)
                                            Text(
                                                "R:${(c.red * 255).toInt()}  G:${(c.green * 255).toInt()}  B:${(c.blue * 255).toInt()}",
                                                style = PetalText.rowSubtitle,
                                            )
                                        }
                                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            PetalTonalButton(
                                                onClick = {
                                                    val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                                    cb.setPrimaryClip(ClipData.newPlainText("Color", hexValue))
                                                    Toast.makeText(context, "Copied $hexValue", Toast.LENGTH_SHORT).show()
                                                },
                                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                            ) {
                                                Icon(Icons.Rounded.ContentCopy, null, Modifier.size(14.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("Copy", style = PetalText.badge)
                                            }
                                            PetalOutlinedButton(
                                                onClick = { pickedColor = null; hexValue = ""; samplerBitmap = null; samplerImageUri = null },
                                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                            ) {
                                                Icon(Icons.Rounded.Clear, null, Modifier.size(14.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("Clear", style = PetalText.badge)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item(key = "methods") {
                PetalSettingsSection(title = "Color Picking Methods") {
                    PetalRowGroup {
                        action(
                            icon = Icons.Rounded.Palette,
                            title = "Method 1: HSV Color Picker",
                            subtitle = "Hue, saturation, brightness sliders & swatches",
                            actionLabel = "Open",
                            onClick = { showFullPicker = true },
                        )
                        action(
                            icon = Icons.Rounded.Image,
                            title = "Method 2: Sample Pixel from Image",
                            subtitle = "Load any photo from your gallery and tap to sample",
                            actionLabel = "Load",
                            onClick = { imagePicker.launch("image/*") },
                        )
                        val bmp = samplerBitmap
                        if (bmp != null) {
                            row { pos, _ ->
                                PetalGroupContainerCard(position = pos) {
                                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text("Tap anywhere on the image to sample:", style = PetalText.rowSubtitle)
                                        var canvasSize by remember { mutableStateOf(Size.Zero) }
                                        Canvas(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(220.dp)
                                                .clip(MaterialTheme.shapes.large)
                                                .border(1.dp, MaterialTheme.colorScheme.outline, MaterialTheme.shapes.large)
                                                .pointerInput(bmp) {
                                                    detectTapGestures { offset ->
                                                        if (canvasSize.width > 0 && canvasSize.height > 0) {
                                                            samplePixel(offset.x / canvasSize.width, offset.y / canvasSize.height)
                                                        }
                                                    }
                                                },
                                        ) {
                                            canvasSize = size
                                            drawImage(
                                                image = bmp.asImageBitmap(),
                                                dstSize = IntSize(size.width.toInt(), size.height.toInt()),
                                            )
                                            val cx = sampleX * size.width
                                            val cy = sampleY * size.height
                                            drawCircle(color = Color.White, radius = 16f, center = Offset(cx, cy), style = Stroke(width = 3f))
                                            drawCircle(color = Color.Black, radius = 16f, center = Offset(cx, cy), style = Stroke(width = 1.5f))
                                            drawCircle(color = pickedColor ?: Color.White, radius = 8f, center = Offset(cx, cy))
                                        }
                                    }
                                }
                            }
                        }
                        textField(
                            icon = Icons.Rounded.Colorize,
                            label = "Method 3: Hex Code (e.g. #FF5722)",
                            value = hexValue,
                            onValueChange = { v ->
                                hexValue = v
                                if (v.matches(Regex("#[0-9A-Fa-f]{6}"))) {
                                    pickedColor = runCatching { Color(android.graphics.Color.parseColor(v)) }.getOrNull()
                                }
                            },
                            trailingIcon = if (hexValue.matches(Regex("#[0-9A-Fa-f]{6}"))) {
                                {
                                    Icon(Icons.Rounded.CheckCircle, null, tint = statusColors.success, modifier = Modifier.size(20.dp))
                                }
                            } else null,
                        )
                    }
                }
            }

            item(key = "info") {
                PetalInfoCard(
                    icon = Icons.Rounded.Info,
                    title = "Works on All Devices",
                    subtitle = "HSV picker, hex input, and gallery pixel sampling require no special permissions.",
                    isError = false,
                )
            }
        }
    }
}
