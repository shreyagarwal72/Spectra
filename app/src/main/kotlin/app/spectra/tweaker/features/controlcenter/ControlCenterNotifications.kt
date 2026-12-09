// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.controlcenter

import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.graphics.Bitmap
import android.provider.Settings
import android.service.notification.NotificationListenerService
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ClearAll
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import android.text.format.DateFormat
import java.util.Date
import kotlin.math.abs
import kotlin.math.roundToInt

data class CcNotifAction(
    val title: String,
    val intent: PendingIntent,
)

data class CcNotif(
    val key: String,
    val pkg: String,
    val app: String,
    val title: String,
    val text: String,
    val time: Long,
    val icon: Bitmap?,
    val clearable: Boolean,
    val autoCancel: Boolean,
    val intent: PendingIntent?,
    val actions: List<CcNotifAction> = emptyList(),
)

/**
 * Active notifications for the Spectra notification panel. It is fed by [app.spectra.tweaker.services.SpectraNotificationListenerService],
 * so no extra permission is needed.
 */
object CcNotificationStore {
    val items = MutableStateFlow<List<CcNotif>>(emptyList())
    val connected = MutableStateFlow(false)

    @Volatile private var service: NotificationListenerService? = null
    private val icons = HashMap<String, Bitmap?>()

    fun onConnected(s: NotificationListenerService) {
        service = s
        connected.value = true
        refresh(s)
    }

    fun onDisconnected() {
        service = null
        connected.value = false
        items.value = emptyList()
    }

    fun refresh(s: NotificationListenerService) {
        try {
            val pm = s.packageManager
            val list = s.activeNotifications.orEmpty().mapNotNull { sbn ->
                val n = sbn.notification ?: return@mapNotNull null
                if (n.flags and Notification.FLAG_GROUP_SUMMARY != 0) return@mapNotNull null
                val extras = n.extras
                val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
                val text = (extras.getCharSequence(Notification.EXTRA_TEXT)
                    ?: extras.getCharSequence(Notification.EXTRA_BIG_TEXT))?.toString().orEmpty()
                if (title.isBlank() && text.isBlank()) return@mapNotNull null
                val label = runCatching { pm.getApplicationLabel(pm.getApplicationInfo(sbn.packageName, 0)).toString() }
                    .getOrDefault(sbn.packageName)
                val actions = n.actions.orEmpty()
                    .filter { it.title != null && it.actionIntent != null && it.remoteInputs.isNullOrEmpty() }
                    .take(3)
                    .map { CcNotifAction(it.title.toString(), it.actionIntent) }
                CcNotif(
                    key = sbn.key,
                    pkg = sbn.packageName,
                    app = label,
                    title = title,
                    text = text,
                    time = if (n.`when` > 0L) n.`when` else sbn.postTime,
                    icon = icon(s, sbn.packageName),
                    clearable = sbn.isClearable,
                    autoCancel = (n.flags and Notification.FLAG_AUTO_CANCEL) != 0,
                    intent = n.contentIntent,
                    actions = actions,
                )
            }.sortedByDescending { it.time }
            items.value = list
        } catch (_: Exception) {
        }
    }

    private fun icon(context: Context, pkg: String): Bitmap? = icons.getOrPut(pkg) {
        runCatching { context.packageManager.getApplicationIcon(pkg).toBitmap(96, 96) }.getOrNull()
    }

    fun dismiss(key: String) {
        runCatching { service?.cancelNotification(key) }
        items.value = items.value.filterNot { it.key == key }
    }

    fun clearAll() {
        runCatching { service?.cancelAllNotifications() }
        items.value = items.value.filterNot { it.clearable }
    }
}

@Composable
internal fun CcNotificationPanel(controller: ControlCenterController, cfg: CcConfig) {
    val scheme = MaterialTheme.colorScheme
    val context = LocalContext.current
    val connected by CcNotificationStore.connected.collectAsState()
    val items by CcNotificationStore.items.collectAsState()
    val is15 = cfg.style == CC_STYLE_15
    val cardShape = RoundedCornerShape(if (is15) 24.dp else 28.dp)

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "Notifications",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                color = scheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            if (items.any { it.clearable }) {
                Row(
                    Modifier
                        .height(40.dp)
                        .clip(CircleShape)
                        .background(scheme.secondaryContainer)
                        .pointerInput(Unit) { detectTapGestures { CcNotificationStore.clearAll() } }
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(Icons.Rounded.ClearAll, null, tint = scheme.onSecondaryContainer, modifier = Modifier.size(18.dp))
                    Text("Clear all", style = MaterialTheme.typography.labelLarge, color = scheme.onSecondaryContainer)
                }
            }
        }

        if (!connected) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(cardShape)
                    .background(scheme.surfaceContainerHigh.copy(alpha = 0.9f))
                    .pointerInput(Unit) {
                        detectTapGestures {
                            controller.closeThen {
                                app.spectra.tweaker.utils.PermissionManager.openNotificationListenerSettings(context)
                            }
                        }
                    }
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text("Allow notification access", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = scheme.onSurface)
                Text("Tap to turn it on for Spectra so notifications can show here.", style = MaterialTheme.typography.bodyMedium, color = scheme.onSurface.copy(alpha = 0.75f))
            }
        } else if (items.isEmpty()) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(cardShape)
                    .background(scheme.surfaceContainerHigh.copy(alpha = 0.9f))
                    .padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(Icons.Rounded.Notifications, null, tint = scheme.onSurface.copy(alpha = 0.6f), modifier = Modifier.size(32.dp))
                Text("No notifications", style = MaterialTheme.typography.titleSmall, color = scheme.onSurface.copy(alpha = 0.8f))
            }
        } else {
            items.take(60).forEach { n ->
                androidx.compose.runtime.key(n.key) { CcNotifCard(controller, n, cardShape) }
            }
        }
    }
}

@Composable
private fun CcNotifCard(controller: ControlCenterController, n: CcNotif, shape: RoundedCornerShape) {
    val scheme = MaterialTheme.colorScheme
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val offset = remember { Animatable(0f) }
    var widthPx = 1f
    val time = remember(n.time) { DateFormat.getTimeFormat(context).format(Date(n.time)) }

    Row(
        Modifier
            .fillMaxWidth()
            .graphicsLayer {
                widthPx = size.width.coerceAtLeast(1f)
                translationX = offset.value
                alpha = (1f - abs(offset.value) / widthPx).coerceIn(0f, 1f)
            }
            .clip(shape)
            .background(scheme.surfaceContainerHigh.copy(alpha = 0.92f))
            .pointerInput(n.key, n.intent, n.autoCancel) {
                detectTapGestures {
                    controller.launchPendingIntent(n.intent, n.pkg)
                    if (n.autoCancel) CcNotificationStore.dismiss(n.key)
                }
            }
            .pointerInput(n.key, n.clearable) {
                if (!n.clearable) return@pointerInput
                detectHorizontalDragGestures(
                    onDragEnd = {
                        scope.launch {
                            if (abs(offset.value) > widthPx * 0.35f) {
                                offset.animateTo(if (offset.value > 0) widthPx else -widthPx)
                                CcNotificationStore.dismiss(n.key)
                            } else {
                                offset.animateTo(0f)
                            }
                        }
                    },
                    onDragCancel = { scope.launch { offset.animateTo(0f) } },
                    onHorizontalDrag = { change, dx ->
                        change.consume()
                        scope.launch { offset.snapTo(offset.value + dx) }
                    },
                )
            }
            .padding(14.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            Modifier.size(40.dp).clip(CircleShape).background(scheme.secondaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            val icon = n.icon
            if (icon != null) {
                Image(icon.asImageBitmap(), null, modifier = Modifier.size(26.dp))
            } else {
                Icon(Icons.Rounded.Notifications, null, tint = scheme.onSecondaryContainer, modifier = Modifier.size(22.dp))
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    n.app,
                    style = MaterialTheme.typography.labelMedium,
                    color = scheme.onSurface.copy(alpha = 0.7f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Text(time, style = MaterialTheme.typography.labelSmall, color = scheme.onSurface.copy(alpha = 0.6f))
            }
            if (n.title.isNotBlank()) {
                Text(
                    n.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (n.text.isNotBlank()) {
                Text(
                    n.text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = scheme.onSurface.copy(alpha = 0.85f),
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (n.actions.isNotEmpty()) {
                Row(
                    Modifier.padding(top = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    n.actions.forEach { action ->
                        Box(
                            Modifier
                                .clip(CircleShape)
                                .background(scheme.secondaryContainer.copy(alpha = 0.85f))
                                .pointerInput(n.key, action.title) {
                                    detectTapGestures {
                                        controller.launchPendingIntent(action.intent, null)
                                    }
                                }
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                        ) {
                            Text(
                                action.title,
                                style = MaterialTheme.typography.labelMedium,
                                color = scheme.onSecondaryContainer,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}
