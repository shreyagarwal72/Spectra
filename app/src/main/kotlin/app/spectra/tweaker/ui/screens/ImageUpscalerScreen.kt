// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.screens

import androidx.compose.material3.LinearWavyProgressIndicator
import app.spectra.tweaker.i18n.trText
import app.spectra.tweaker.utils.SpectraSounds
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Environment
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.EaseInOutSine
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.Error
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import app.spectra.tweaker.ui.m3e.TrText as Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import app.spectra.tweaker.ui.m3e.ExpressiveButtonGroup
import app.spectra.tweaker.ui.m3e.ExpressiveSegmentItem
import app.spectra.tweaker.ui.m3e.PetalButton
import app.spectra.tweaker.ui.m3e.PetalGroupContainerCard
import app.spectra.tweaker.ui.m3e.PetalHeroCard
import app.spectra.tweaker.ui.m3e.PetalInfoCard
import app.spectra.tweaker.ui.m3e.PetalRowGroup
import app.spectra.tweaker.ui.m3e.PetalSelectableOptionCard
import app.spectra.tweaker.ui.m3e.PetalSettingsSection
import app.spectra.tweaker.ui.m3e.PetalText
import app.spectra.tweaker.ui.m3e.SpectraContainedLoadingIndicator
import app.spectra.tweaker.ui.m3e.SpectraScaffold
import app.spectra.tweaker.ui.m3e.spectraNavBarContentPadding
import app.spectra.tweaker.utils.SpectraLog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

private fun stripExifLocally(
    context: Context,
    uri: Uri,
    onProgress: (Float, String) -> Unit,
): String {
    onProgress(0.25f, "Decoding image without metadata…")
    val srcBytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
        ?: error("Unable to read selected image")
    val bmp = BitmapFactory.decodeByteArray(srcBytes, 0, srcBytes.size)
        ?: error("Unsupported or corrupted image")
    onProgress(0.75f, "Saving clean copy to Pictures/Spectra…")
    val dir = File(
        Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES),
        "Spectra"
    ).also { it.mkdirs() }
    val outFile = File(dir, "clean_${System.currentTimeMillis()}.jpg")
    FileOutputStream(outFile).use { fos ->
        bmp.compress(Bitmap.CompressFormat.JPEG, 95, fos)
    }
    MediaScannerConnection.scanFile(context, arrayOf(outFile.absolutePath), arrayOf("image/jpeg"), null)
    val dims = "${bmp.width}×${bmp.height} px · EXIF stripped"
    bmp.recycle()
    onProgress(1f, "Done")
    return dims
}

private fun compressWebpLocally(
    context: Context,
    uri: Uri,
    quality: Int,
    onProgress: (Float, String) -> Unit,
): String {
    onProgress(0.2f, "Reading original image…")
    val srcBytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
        ?: error("Unable to read selected image")
    val bmp = BitmapFactory.decodeByteArray(srcBytes, 0, srcBytes.size)
        ?: error("Unsupported or corrupted image")
    onProgress(0.7f, "Compressing to WebP ($quality%)…")
    val dir = File(
        Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES),
        "Spectra"
    ).also { it.mkdirs() }
    val outFile = File(dir, "compressed_${System.currentTimeMillis()}.webp")
    FileOutputStream(outFile).use { fos ->
        bmp.compress(Bitmap.CompressFormat.WEBP_LOSSY, quality.coerceIn(10, 100), fos)
    }
    MediaScannerConnection.scanFile(context, arrayOf(outFile.absolutePath), arrayOf("image/webp"), null)
    val origKb = (srcBytes.size / 1024).coerceAtLeast(1)
    val newKb = (outFile.length() / 1024).coerceAtLeast(1)
    val savedPct = ((1f - (newKb.toFloat() / origKb.toFloat())) * 100).toInt()
    bmp.recycle()
    onProgress(1f, "Done")
    return "$origKb KB → $newKb KB (${if (savedPct >= 0) "-$savedPct%" else "+${-savedPct}%"})"
}

private fun extractDominantHex(context: Context, uri: Uri): String {
    val srcBytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
        ?: error("Unable to read selected image")
    val opts = BitmapFactory.Options().apply { inSampleSize = 8 }
    val bmp = BitmapFactory.decodeByteArray(srcBytes, 0, srcBytes.size, opts)
        ?: error("Unsupported image")
    var bestColor = android.graphics.Color.parseColor("#6750A4")
    var bestScore = -1f
    val hsv = FloatArray(3)
    for (y in 0 until bmp.height step 2) {
        for (x in 0 until bmp.width step 2) {
            val px = bmp.getPixel(x, y)
            android.graphics.Color.colorToHSV(px, hsv)
            val score = hsv[1] * (1f - kotlin.math.abs(hsv[2] - 0.55f))
            if (score > bestScore) {
                bestScore = score
                bestColor = px
            }
        }
    }
    bmp.recycle()
    return "#%06X".format(bestColor and 0xFFFFFF)
}

private enum class UpscalerState { IDLE, IMAGE_SELECTED, UPSCALING, DONE, ERROR }

private const val MAX_OUTPUT_DIMENSION = 8192

private fun upscaleBitmapLocally(
    context: Context,
    uri: Uri,
    factor: Int,
    onProgress: (Float, String) -> Unit,
): Pair<Int, Int> {
    val srcBytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
        ?: error("Unable to read selected image")
    var current = BitmapFactory.decodeByteArray(srcBytes, 0, srcBytes.size)
        ?: error("Unsupported or corrupted image")

    val passes = when (factor) {
        2 -> 1
        4 -> 2
        8 -> 3
        else -> 1
    }

    for (pass in 1..passes) {
        onProgress((pass - 1).toFloat() / (passes + 1), "Pass $pass of $passes — scaling 2×…")
        val targetW = (current.width * 2).coerceAtMost(MAX_OUTPUT_DIMENSION)
        val targetH = (current.height * 2).coerceAtMost(MAX_OUTPUT_DIMENSION)
        if (targetW == current.width && targetH == current.height) break
        val scaled = Bitmap.createScaledBitmap(current, targetW, targetH, true)
        if (scaled !== current) current.recycle()
        current = scaled
    }

    onProgress(passes.toFloat() / (passes + 1), "Applying edge sharpening…")
    val sharpened = applyUnsharpMask(current, amount = 0.30f)
    if (sharpened !== current) current.recycle()
    current = sharpened

    onProgress(0.95f, "Saving to Pictures/Spectra…")
    val dir = File(
        Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES),
        "Spectra"
    ).also { it.mkdirs() }
    val outFile = File(dir, "upscaled_${factor}x_${System.currentTimeMillis()}.jpg")
    FileOutputStream(outFile).use { fos ->
        current.compress(Bitmap.CompressFormat.JPEG, 95, fos)
    }
    MediaScannerConnection.scanFile(context, arrayOf(outFile.absolutePath), arrayOf("image/jpeg"), null)
    val dimensions = current.width to current.height
    current.recycle()
    onProgress(1f, "Done")
    return dimensions
}

// Lightweight 3×3 unsharp-mask sharpening pass to restore crispness after progressive bilinear/bicubic upscaling.
private fun applyUnsharpMask(src: Bitmap, amount: Float): Bitmap {
    val w = src.width
    val h = src.height
    if (w < 3 || h < 3) return src
    val pixels = IntArray(w * h)
    src.getPixels(pixels, 0, w, 0, 0, w, h)
    val out = pixels.copyOf()
    val scale = amount.coerceIn(0f, 1f)

    for (y in 1 until h - 1) {
        val rowOffset = y * w
        for (x in 1 until w - 1) {
            val idx = rowOffset + x
            val c = pixels[idx]
            val n = pixels[idx - w]
            val s = pixels[idx + w]
            val l = pixels[idx - 1]
            val r = pixels[idx + 1]

            val cr = (c shr 16) and 0xFF
            val cg = (c shr 8) and 0xFF
            val cb = c and 0xFF

            val avgR = (((n shr 16) and 0xFF) + ((s shr 16) and 0xFF) + ((l shr 16) and 0xFF) + ((r shr 16) and 0xFF)) shr 2
            val avgG = (((n shr 8) and 0xFF) + ((s shr 8) and 0xFF) + ((l shr 8) and 0xFF) + ((r shr 8) and 0xFF)) shr 2
            val avgB = ((n and 0xFF) + (s and 0xFF) + (l and 0xFF) + (r and 0xFF)) shr 2

            val nr = (cr + ((cr - avgR) * scale).toInt()).coerceIn(0, 255)
            val ng = (cg + ((cg - avgG) * scale).toInt()).coerceIn(0, 255)
            val nb = (cb + ((cb - avgB) * scale).toInt()).coerceIn(0, 255)

            out[idx] = (c and 0xFF000000.toInt()) or (nr shl 16) or (ng shl 8) or nb
        }
    }

    return Bitmap.createBitmap(out, w, h, Bitmap.Config.ARGB_8888)
}

@Composable
fun ImageUpscalerScreen(navController: NavController) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var state by remember { mutableStateOf(UpscalerState.IDLE) }
    var mediaToolMode by remember { mutableStateOf("upscale") }
    var webpQuality by remember { mutableFloatStateOf(75f) }
    var selectedUri by remember { mutableStateOf<Uri?>(null) }
    var previewBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var scaleChoice by remember { mutableStateOf("2x") }
    var errorMessage by remember { mutableStateOf("") }
    var statusText by remember { mutableStateOf("") }
    var progress by remember { mutableFloatStateOf(0f) }
    var outputSizeText by remember { mutableStateOf("") }

    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        selectedUri = uri
        state = UpscalerState.IMAGE_SELECTED
        outputSizeText = ""
        scope.launch(Dispatchers.IO) {
            try {
                val opts = BitmapFactory.Options().apply { inSampleSize = 2 }
                val bmp = context.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, opts)
                }
                withContext(Dispatchers.Main) { previewBitmap = bmp }
            } catch (e: Exception) {
                SpectraLog.w("ImageUpscalerScreen", "Preview decode failed", e)
            }
        }
    }

    LaunchedEffect(state) {
        if (state == UpscalerState.UPSCALING) {
            val uri = selectedUri
            if (uri == null) {
                errorMessage = "No image selected."
                state = UpscalerState.ERROR
                return@LaunchedEffect
            }
            val factor = scaleChoice.removeSuffix("x").toIntOrNull() ?: 2
            progress = 0f
            statusText = "Preparing image…"
            withContext(Dispatchers.IO) {
                try {
                    val resultSummary = when (mediaToolMode) {
                        "strip_exif" -> stripExifLocally(context, uri) { p, msg ->
                            scope.launch(Dispatchers.Main) { progress = p; statusText = msg }
                        }
                        "webp_compress" -> compressWebpLocally(context, uri, webpQuality.toInt()) { p, msg ->
                            scope.launch(Dispatchers.Main) { progress = p; statusText = msg }
                        }
                        "palette" -> {
                            val hex = extractDominantHex(context, uri)
                            app.spectra.tweaker.data.AppPreferences.set(app.spectra.tweaker.data.AppPreferences.DYNAMIC_COLOR, false)
                            app.spectra.tweaker.data.AppPreferences.set(app.spectra.tweaker.data.AppPreferences.CUSTOM_PRIMARY_COLOR, hex)
                            "Applied theme seed $hex"
                        }
                        else -> {
                            val (w, h) = upscaleBitmapLocally(context, uri, factor) { p, msg ->
                                scope.launch(Dispatchers.Main) { progress = p; statusText = msg }
                            }
                            "${w}×${h} px"
                        }
                    }
                    withContext(Dispatchers.Main) {
                        outputSizeText = resultSummary
                        state = UpscalerState.DONE
                        SpectraSounds.toastText(context, "Saved to Pictures/Spectra", Toast.LENGTH_LONG).show()
                    }
                } catch (e: OutOfMemoryError) {
                    SpectraLog.w("ImageUpscalerScreen", "Upscale OOM", e)
                    withContext(Dispatchers.Main) {
                        errorMessage = "Image is too large for ${scaleChoice} on this device."
                        state = UpscalerState.ERROR
                    }
                } catch (e: Exception) {
                    SpectraLog.w("ImageUpscalerScreen", "Upscale failed", e)
                    withContext(Dispatchers.Main) {
                        errorMessage = e.message ?: "Upscaling failed."
                        state = UpscalerState.ERROR
                    }
                }
            }
        }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "anim")
    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 0.3f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1000, easing = EaseInOutSine), RepeatMode.Reverse),
        label = "border"
    )
    val borderAlpha = if (app.spectra.tweaker.ui.m3e.PetalSpring.reduceMotion) 1f else pulseAlpha

    SpectraScaffold(
        title = "Image Resizer",
        subtitle = "Resizer, EXIF stripper & WebP compressor",
        pageKey = "image_upscaler",
        onBack = { navController.popBackStack() },
        contentBehindNavBar = true,
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(spectraNavBarContentPadding(horizontal = 0.dp, top = 0.dp, bottom = 32.dp))
        ) {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                ExpressiveButtonGroup(
                    items = listOf(
                        ExpressiveSegmentItem("upscale", "Upscale"),
                        ExpressiveSegmentItem("strip_exif", "EXIF"),
                        ExpressiveSegmentItem("webp_compress", "WebP"),
                        ExpressiveSegmentItem("palette", "Theme"),
                    ),
                    selectedId = mediaToolMode,
                    onItemSelected = { mediaToolMode = it },
                )
            }
            PetalHeroCard(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                containerColor = MaterialTheme.colorScheme.primaryContainer,
            ) {
                Row(
                    Modifier.padding(20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Box(
                        Modifier
                            .size(52.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            Icons.Rounded.AutoFixHigh,
                            null,
                            Modifier.size(28.dp),
                            tint = MaterialTheme.colorScheme.onPrimary
                        )
                    }
                    Column(Modifier.weight(1f)) {
                        Text(
                            "Image Upscaler",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            "Enhance photos 2×, 4×, or 8× locally with multi-pass scaling & sharpening.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.75f)
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = state == UpscalerState.UPSCALING,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                PetalGroupContainerCard(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                ) {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .padding(36.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(20.dp)
                    ) {
                        SpectraContainedLoadingIndicator(Modifier.size(72.dp))
                        Text(
                            "Upscaling On-Device…",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        Text(
                            statusText,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.75f),
                            textAlign = TextAlign.Center
                        )
                        LinearWavyProgressIndicator(
                            progress = { progress },
                            modifier = Modifier
                                .fillMaxWidth(),
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = state == UpscalerState.DONE,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                PetalGroupContainerCard(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                    containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                ) {
                    Row(
                        Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            Icons.Rounded.CheckCircle,
                            null,
                            Modifier.size(36.dp),
                            tint = MaterialTheme.colorScheme.tertiary
                        )
                        Column(Modifier.weight(1f)) {
                            Text(
                                "Image Saved!",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                            Text(
                                "Upscaled $scaleChoice ($outputSizeText) · Saved to Pictures/Spectra",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.8f)
                            )
                        }
                    }
                }
            }

            AnimatedVisibility(visible = state == UpscalerState.ERROR) {
                PetalInfoCard(
                    icon = Icons.Rounded.Error,
                    title = "Something Went Wrong",
                    subtitle = errorMessage.ifEmpty { "Could not upscale the selected image. Try a smaller scale." },
                    isError = true,
                    actionLabel = "Retry",
                    onAction = {
                        state = if (selectedUri != null) UpscalerState.IMAGE_SELECTED else UpscalerState.IDLE
                        errorMessage = ""
                    }
                )
            }

            AnimatedVisibility(
                visible = state != UpscalerState.UPSCALING,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                val preview = previewBitmap
                val hasImage = preview != null && state != UpscalerState.IDLE
                PetalGroupContainerCard(
                    modifier = Modifier
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                        .clickable { imagePicker.launch("image/*") },
                    containerColor = if (hasImage) MaterialTheme.colorScheme.surfaceContainerHigh
                    else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f + borderAlpha * 0.15f),
                ) {
                    if (hasImage && preview != null) {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .heightIn(min = 200.dp, max = 300.dp)
                        ) {
                            Image(
                                bitmap = preview.asImageBitmap(),
                                contentDescription = trText("Selected image"),
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 200.dp, max = 300.dp)
                                    .clip(MaterialTheme.shapes.extraLarge)
                            )
                            Surface(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(12.dp),
                                shape = MaterialTheme.shapes.extraLarge,
                                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                                shadowElevation = 4.dp
                            ) {
                                Row(
                                    Modifier
                                        .padding(horizontal = 14.dp, vertical = 8.dp)
                                        .clickable { imagePicker.launch("image/*") },
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.SwapHoriz,
                                        null,
                                        Modifier.size(16.dp),
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        "Change",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    } else {
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .padding(vertical = 40.dp, horizontal = 24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Box(
                                Modifier
                                    .size(80.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Rounded.AddPhotoAlternate,
                                    null,
                                    Modifier.size(40.dp),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                            Text(
                                "Tap to Choose an Image",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                "JPG, PNG or WebP — processed locally",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }

            AnimatedVisibility(
                visible = (state == UpscalerState.IMAGE_SELECTED || state == UpscalerState.DONE) && mediaToolMode == "upscale",
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                    Text(
                        "Upscale Factor",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(bottom = 10.dp, start = 2.dp)
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            Triple("2x", "2×", "1 pass"),
                            Triple("4x", "4×", "2 passes"),
                            Triple("8x", "8×", "3 passes")
                        ).forEach { (key, label, sub) ->
                            val selected = scaleChoice == key
                            PetalSelectableOptionCard(
                                selected = selected,
                                onClick = { scaleChoice = key },
                                title = label,
                                subtitle = sub,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }

            AnimatedVisibility(
                visible = (state == UpscalerState.IMAGE_SELECTED || state == UpscalerState.DONE) && mediaToolMode == "webp_compress",
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                PetalSettingsSection(
                    title = "WebP Quality",
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                ) {
                    PetalRowGroup {
                        slider(
                            icon = Icons.Rounded.Tune,
                            title = "Compression Quality",
                            valueLabel = "${webpQuality.toInt()}%",
                            value = webpQuality,
                            onValueChange = { webpQuality = it },
                            valueRange = 30f..95f,
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = state == UpscalerState.IMAGE_SELECTED || state == UpscalerState.DONE,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                val btnLabel = when (mediaToolMode) {
                    "strip_exif" -> if (state == UpscalerState.DONE) "Strip EXIF Again" else "Strip EXIF & GPS Metadata"
                    "webp_compress" -> if (state == UpscalerState.DONE) "Compress Again" else "Compress to WebP (${webpQuality.toInt()}%)"
                    "palette" -> "Extract Palette & Apply M3E Theme"
                    else -> if (state == UpscalerState.DONE) "Upscale Another Image" else "Upscale Locally ($scaleChoice)"
                }
                PetalButton(
                    onClick = { state = UpscalerState.UPSCALING },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                        .height(56.dp),
                ) {
                    Icon(Icons.Rounded.AutoFixHigh, null, Modifier.size(22.dp))
                    Spacer(Modifier.width(10.dp))
                    Text(
                        btnLabel,
                        style = PetalText.button,
                    )
                }
            }

            AnimatedVisibility(
                visible = state == UpscalerState.IDLE || state == UpscalerState.IMAGE_SELECTED,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                PetalSettingsSection(
                    title = "How It Works",
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                ) {
                    PetalRowGroup {
                        stat(
                            icon = Icons.Rounded.AddPhotoAlternate,
                            label = "Pick Your Image",
                            subtitle = "Select any JPEG, PNG, or WebP photo from your gallery.",
                            value = "Step 1",
                        )
                        stat(
                            icon = Icons.Rounded.Tune,
                            label = "Choose Scale",
                            subtitle = "2×, 4×, or 8× progressive resizing (adds no new detail) (capped at 8192 px).",
                            value = "Step 2",
                        )
                        stat(
                            icon = Icons.Rounded.AutoFixHigh,
                            label = "On-Device Sharpening",
                            subtitle = "Multi-pass bilinear scaling with 3×3 unsharp-mask detail enhancement.",
                            value = "Step 3",
                        )
                        stat(
                            icon = Icons.Rounded.DownloadDone,
                            label = "Auto-Saved",
                            subtitle = "Result saved directly to Pictures/Spectra and shown in your gallery.",
                            value = "Step 4",
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = state == UpscalerState.IDLE || state == UpscalerState.IMAGE_SELECTED,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                PetalInfoCard(
                    icon = Icons.Rounded.Security,
                    title = "100% On-Device Processing",
                    subtitle = "All upscaling and sharpening runs locally on your device. No images are ever uploaded.",
                    isError = false
                )
            }
        }
    }
}
