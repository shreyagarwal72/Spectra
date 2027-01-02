// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.volume

import app.spectra.tweaker.i18n.trText
import android.content.Context
import android.content.Intent
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BluetoothAudio
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.Speaker
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import app.spectra.tweaker.ui.m3e.TrText as Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

private data class OutputDeviceUi(
    val id: Int,
    val name: String,
    val subtitle: String,
    val icon: ImageVector,
    val active: Boolean,
)

private fun queryOutputDevices(context: Context): List<OutputDeviceUi> {
    val am = context.getSystemService(AudioManager::class.java) ?: return emptyList()
    val devices = am.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
    val seen = HashSet<String>()
    val result = ArrayList<OutputDeviceUi>()
    var hasExternal = false
    for (d in devices) {
        val (icon, sub) = when (d.type) {
            AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
            AudioDeviceInfo.TYPE_BLUETOOTH_SCO,
            AudioDeviceInfo.TYPE_BLE_HEADSET,
            AudioDeviceInfo.TYPE_BLE_SPEAKER,
            -> Icons.Rounded.BluetoothAudio to "Bluetooth"
            AudioDeviceInfo.TYPE_WIRED_HEADSET,
            AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
            AudioDeviceInfo.TYPE_USB_HEADSET,
            -> Icons.Rounded.Headphones to "Wired"
            AudioDeviceInfo.TYPE_BUILTIN_SPEAKER -> Icons.Rounded.Smartphone to "This phone"
            else -> continue
        }
        val name = d.productName?.toString()?.takeIf { it.isNotBlank() } ?: sub
        if (!seen.add("$name:$sub")) continue
        if (d.type != AudioDeviceInfo.TYPE_BUILTIN_SPEAKER) hasExternal = true
        result += OutputDeviceUi(
            id = d.id,
            name = name,
            subtitle = sub,
            icon = icon,
            active = false,
        )
    }
    return result.map { item ->
        val isActive = if (hasExternal) item.subtitle != "This phone" else item.subtitle == "This phone"
        item.copy(active = isActive)
    }.sortedByDescending { it.active }
}

/**
 * Pixel-style Media Output Switcher bottom sheet showing active and connected audio outputs.
 */
@Composable
fun PixelMediaOutputSheet(
    visible: Boolean,
    onDismiss: () -> Unit,
    onOpenBluetoothSettings: () -> Unit,
) {
    val context = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    val devices = remember(visible) { if (visible) queryOutputDevices(context) else emptyList() }

    AnimatedVisibility(visible = visible, enter = fadeIn(), exit = fadeOut()) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.4f))
                .pointerInput(Unit) { detectTapGestures { onDismiss() } },
        )
    }

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
        AnimatedVisibility(
            visible = visible,
            enter = slideInVertically(initialOffsetY = { it }),
            exit = slideOutVertically(targetOffsetY = { it }),
        ) {
            Surface(
                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                color = scheme.surfaceContainerLow,
                tonalElevation = 6.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 560.dp)
                    .pointerInput(Unit) { detectTapGestures { } },
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column {
                            Text("Media output", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                            Text("Choose where audio plays", style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Rounded.Close, contentDescription = trText("Close"))
                        }
                    }

                    devices.forEach { dev ->
                        val bg = if (dev.active) scheme.primaryContainer else scheme.surfaceContainerHigh
                        val fg = if (dev.active) scheme.onPrimaryContainer else scheme.onSurface
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(if (dev.active) 24.dp else 18.dp))
                                .background(bg)
                                .clickable {
                                    if (!dev.active) {
                                        runCatching {
                                            context.startActivity(
                                                Intent("com.android.settings.panel.action.MEDIA_OUTPUT")
                                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                                            )
                                        }.onFailure { onOpenBluetoothSettings() }
                                    }
                                    onDismiss()
                                }
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Icon(dev.icon, contentDescription = null, tint = fg, modifier = Modifier.size(24.dp))
                            Column(Modifier.weight(1f)) {
                                Text(dev.name, style = MaterialTheme.typography.titleSmall, color = fg, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(dev.subtitle, style = MaterialTheme.typography.labelMedium, color = fg.copy(alpha = 0.75f))
                            }
                            if (dev.active) {
                                Box(
                                    Modifier.size(24.dp).clip(CircleShape).background(scheme.primary),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(Icons.Rounded.Check, contentDescription = trText("Active"), tint = scheme.onPrimary, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }

                    FilledTonalButton(
                        onClick = {
                            onDismiss()
                            onOpenBluetoothSettings()
                        },
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                    ) {
                        Icon(Icons.Rounded.Settings, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Pair new device")
                    }
                }
            }
        }
    }
}
