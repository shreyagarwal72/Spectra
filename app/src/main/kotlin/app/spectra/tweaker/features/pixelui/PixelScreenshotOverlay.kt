// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.pixelui
import app.spectra.tweaker.i18n.trText
import app.spectra.tweaker.ui.m3e.SpectraIcons

import android.accessibilityservice.AccessibilityService
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.view.Display
import android.view.Gravity
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Screenshot
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import app.spectra.tweaker.ui.m3e.TrText as Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import app.spectra.tweaker.ui.m3e.SpectraExpressiveTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Pixel-style floating bottom-left Screenshot Preview & Action Pill (ScreenshotController).
 */
object PixelScreenshotOverlay {
    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private var rootView: FrameLayout? = null
    private var hideJob: Job? = null
    private var owner: OverlayLifecycleOwner? = null

    fun captureAndShow(service: AccessibilityService) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_TAKE_SCREENSHOT)
            return
        }
        service.takeScreenshot(
            Display.DEFAULT_DISPLAY,
            service.mainExecutor,
            object : AccessibilityService.TakeScreenshotCallback {
                override fun onSuccess(screenshot: AccessibilityService.ScreenshotResult) {
                    val hw = screenshot.hardwareBuffer
                    val wrapped = Bitmap.wrapHardwareBuffer(hw, screenshot.colorSpace)
                    val copy = wrapped?.copy(Bitmap.Config.ARGB_8888, false)
                    hw.close()
                    if (copy != null) {
                        val uri = saveToMediaStore(service, copy)
                        showPreview(service, copy, uri, WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY)
                    }
                }

                override fun onFailure(errorCode: Int) {
                    service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_TAKE_SCREENSHOT)
                }
            },
        )
    }

    fun showPreview(
        context: Context,
        bitmap: Bitmap?,
        savedUri: Uri?,
        windowType: Int = WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
    ) {
        val app = context.applicationContext
        val wm = app.getSystemService(WindowManager::class.java) ?: return
        dismiss(app)

        val lifecycleOwner = OverlayLifecycleOwner().also { it.start() }
        owner = lifecycleOwner

        val container = FrameLayout(app).apply {
            setViewTreeLifecycleOwner(lifecycleOwner)
            setViewTreeSavedStateRegistryOwner(lifecycleOwner)
        }
        val compose = ComposeView(app).apply {
            setContent {
                SpectraExpressiveTheme {
                    var visible by remember { mutableStateOf(false) }
                    LaunchedEffect(Unit) { visible = true }
                    AnimatedVisibility(
                        visible = visible,
                        enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
                        exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(),
                    ) {
                        val scheme = MaterialTheme.colorScheme
                        Surface(
                            shape = RoundedCornerShape(28.dp),
                            color = scheme.surfaceContainerHigh,
                            tonalElevation = 6.dp,
                            shadowElevation = 10.dp,
                            modifier = Modifier
                                .padding(start = 16.dp, bottom = 24.dp)
                                .pointerInput(Unit) {
                                    var total = 0f
                                    detectHorizontalDragGestures(
                                        onDragStart = { total = 0f },
                                        onDragEnd = { if (kotlin.math.abs(total) > 80f) dismiss(app) },
                                        onHorizontalDrag = { c, dx -> c.consume(); total += dx },
                                    )
                                },
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                if (bitmap != null) {
                                    val img = remember(bitmap) { bitmap.asImageBitmap() }
                                    Image(
                                        bitmap = img,
                                        contentDescription = trText("Screenshot"),
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .width(64.dp)
                                            .height(104.dp)
                                            .clip(RoundedCornerShape(18.dp)),
                                    )
                                } else {
                                    Icon(
                                        SpectraIcons.Screenshot,
                                        contentDescription = null,
                                        tint = scheme.primary,
                                        modifier = Modifier.size(48.dp),
                                    )
                                }
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text("Screenshot", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        FilledTonalIconButton(
                                            onClick = {
                                                if (savedUri != null) {
                                                    val share = Intent(Intent.ACTION_SEND).apply {
                                                        type = "image/png"
                                                        putExtra(Intent.EXTRA_STREAM, savedUri)
                                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                                                    }
                                                    runCatching { app.startActivity(Intent.createChooser(share, trText("Share screenshot")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                                                }
                                                dismiss(app)
                                            },
                                            modifier = Modifier.size(38.dp),
                                        ) {
                                            Icon(SpectraIcons.Share, contentDescription = trText("Share"), modifier = Modifier.size(18.dp))
                                        }
                                        if (savedUri != null) {
                                            FilledTonalIconButton(
                                                onClick = {
                                                    runCatching { app.contentResolver.delete(savedUri, null, null) }
                                                    dismiss(app)
                                                },
                                                modifier = Modifier.size(38.dp),
                                            ) {
                                                Icon(SpectraIcons.Delete, contentDescription = trText("Delete"), modifier = Modifier.size(18.dp))
                                            }
                                        }
                                        IconButton(onClick = { dismiss(app) }, modifier = Modifier.size(38.dp)) {
                                            Icon(SpectraIcons.Close, contentDescription = trText("Close"), modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        container.addView(compose)

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            windowType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.BOTTOM or Gravity.START
        }

        runCatching {
            wm.addView(container, params)
            rootView = container
            hideJob = scope.launch {
                delay(5500L)
                dismiss(app)
            }
        }.onFailure {
            lifecycleOwner.stop()
            owner = null
        }
    }

    private fun saveToMediaStore(context: Context, bitmap: Bitmap): Uri? = runCatching {
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, "Spectra_${System.currentTimeMillis()}.png")
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Screenshots")
        }
        val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return null
        context.contentResolver.openOutputStream(uri)?.use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        uri
    }.getOrNull()

    fun dismiss(context: Context) {
        hideJob?.cancel()
        hideJob = null
        val v = rootView ?: return
        rootView = null
        runCatching { context.getSystemService(WindowManager::class.java)?.removeView(v) }
        owner?.stop()
        owner = null
    }
}
