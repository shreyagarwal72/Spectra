// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.controlcenter
import androidx.compose.material3.Text as RawText
import app.spectra.tweaker.i18n.trText
import app.spectra.tweaker.ui.m3e.SpectraIcons

import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.drawable.Icon
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.text.format.DateFormat
import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ClearAll
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import app.spectra.tweaker.ui.m3e.TrText as Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import java.util.Date
import kotlin.math.abs

data class CcNotifAction(
    val title: String,
    val intent: PendingIntent,
    /** The action's own glyph (media controls etc.); used when titles are too long for a segment. */
    val icon: Bitmap? = null,
)

data class CcNotif(
    val key: String,
    val pkg: String,
    val groupKey: String = pkg,
    val app: String,
    val title: String,
    val text: String,
    val bigText: String = "",
    val time: Long,
    val icon: Bitmap?,
    val largeIcon: Bitmap? = null,
    val picture: Bitmap? = null,
    val clearable: Boolean,
    val autoCancel: Boolean,
    val isMedia: Boolean = false,
    val intent: PendingIntent?,
    val actions: List<CcNotifAction> = emptyList(),
)

/** Pixel M3 Expressive connected corner radii (topDp, bottomDp) for a stacked notification item. */
internal fun notifCornerRadii(index: Int, total: Int): Pair<Float, Float> = when {
    total <= 1 -> 28f to 28f
    index <= 0 -> 28f to 6f
    index >= total - 1 -> 6f to 28f
    else -> 6f to 6f
}

/** Preserves first-seen order while grouping consecutive or matching keys together. */
internal fun <T> groupNotifsByKey(items: List<T>, keySelector: (T) -> String): List<List<T>> {
    val map = LinkedHashMap<String, MutableList<T>>()
    for (item in items) {
        map.getOrPut(keySelector(item)) { mutableListOf() }.add(item)
    }
    return map.values.toList()
}

/**
 * Active notifications for the Spectra notification panel. It is fed by [app.spectra.tweaker.services.SpectraNotificationListenerService],
 * so no extra permission is needed.
 */
object CcNotificationStore {
    val items = MutableStateFlow<List<CcNotif>>(emptyList())
    val connected = MutableStateFlow(false)

    @Volatile private var service: NotificationListenerService? = null
    private val icons = android.util.LruCache<String, Bitmap>(64)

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
                val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
                val lines = extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)
                    ?.joinToString("\n") { it.toString() }.orEmpty()
                val big = (extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString() ?: "")
                    .ifBlank { lines }
                val primaryText = text.ifBlank { big }
                if (title.isBlank() && primaryText.isBlank()) return@mapNotNull null
                val label = runCatching { pm.getApplicationLabel(pm.getApplicationInfo(sbn.packageName, 0)).toString() }
                    .getOrDefault(sbn.packageName)
                val actions = n.actions.orEmpty()
                    .filter { it.title != null && it.actionIntent != null && it.remoteInputs.isNullOrEmpty() }
                    .take(3)
                    .map { a ->
                        val glyph = runCatching { a.getIcon()?.loadDrawable(s)?.toBitmap(48, 48) }.getOrNull()
                        CcNotifAction(a.title.toString(), a.actionIntent, glyph)
                    }
                val largeBmp = runCatching {
                    n.getLargeIcon()?.loadDrawable(s)?.toBitmap(96, 96)
                        ?: extractExtraBitmap(s, extras, Notification.EXTRA_LARGE_ICON_BIG, 96)
                }.getOrNull()
                val pictureBmp = runCatching {
                    extractExtraBitmap(s, extras, Notification.EXTRA_PICTURE_ICON, 720)
                        ?: extractExtraBitmap(s, extras, Notification.EXTRA_PICTURE, 720)
                }.getOrNull()
                val isMedia = extras.containsKey(Notification.EXTRA_MEDIA_SESSION) ||
                    extras.getString(Notification.EXTRA_TEMPLATE) == Notification.MediaStyle::class.java.name
                val groupKey = if (sbn.isGroup && !sbn.groupKey.isNullOrBlank()) sbn.groupKey else sbn.packageName
                CcNotif(
                    key = sbn.key,
                    pkg = sbn.packageName,
                    groupKey = groupKey,
                    app = label,
                    title = title,
                    text = primaryText,
                    bigText = big,
                    time = if (n.`when` > 0L) n.`when` else sbn.postTime,
                    icon = icon(s, sbn.packageName),
                    largeIcon = largeBmp,
                    picture = pictureBmp,
                    clearable = sbn.isClearable,
                    autoCancel = (n.flags and Notification.FLAG_AUTO_CANCEL) != 0,
                    isMedia = isMedia,
                    intent = n.contentIntent,
                    actions = actions,
                )
            }.sortedByDescending { it.time }
            items.value = list
        } catch (_: Exception) {
        }
    }

    private fun icon(context: Context, pkg: String): Bitmap? {
        icons.get(pkg)?.let { return it }
        val bmp = runCatching { context.packageManager.getApplicationIcon(pkg).toBitmap(96, 96) }.getOrNull()
        if (bmp != null) icons.put(pkg, bmp)
        return bmp
    }

    @Suppress("DEPRECATION")
    private fun extractExtraBitmap(context: Context, extras: Bundle, key: String, maxDim: Int): Bitmap? {
        val raw = if (Build.VERSION.SDK_INT >= 33) {
            runCatching { extras.getParcelable(key, Bitmap::class.java) }.getOrNull()
                ?: runCatching { extras.getParcelable(key, Icon::class.java) }.getOrNull()
        } else {
            extras.get(key)
        } ?: return null
        val bmp: Bitmap = when (raw) {
            is Bitmap -> raw
            is Icon -> runCatching { raw.loadDrawable(context)?.toBitmap() }.getOrNull() ?: return null
            else -> return null
        }
        val w = bmp.width
        val h = bmp.height
        if (w <= 0 || h <= 0) return null
        if (w <= maxDim && h <= maxDim) return bmp
        val scale = maxDim.toFloat() / maxOf(w, h).toFloat()
        return runCatching {
            Bitmap.createScaledBitmap(bmp, (w * scale).toInt().coerceAtLeast(1), (h * scale).toInt().coerceAtLeast(1), true)
        }.getOrNull()
    }

    fun dismiss(key: String) {
        runCatching { service?.cancelNotification(key) }
        items.value = items.value.filterNot { it.key == key }
    }

    fun clearGroup(keys: List<String>) {
        keys.forEach { key -> runCatching { service?.cancelNotification(key) } }
        val keySet = keys.toSet()
        items.value = items.value.filterNot { it.key in keySet }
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
    val visibleItems = remember(items, cfg.showMedia) {
        if (cfg.showMedia) items.filterNot { it.isMedia } else items
    }
    var showAllGroups by remember { mutableStateOf(false) }
    val containerShape = RoundedCornerShape(28.dp)

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // Pixel Flush Contained Notification Stack (no double outer padding)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(containerShape)
                .animateContentSize(spring(dampingRatio = 0.84f, stiffness = Spring.StiffnessMediumLow)),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            if (!connected) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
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
            } else if (visibleItems.isEmpty()) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .background(scheme.surfaceContainerHigh.copy(alpha = 0.75f))
                        .padding(vertical = 26.dp, horizontal = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(SpectraIcons.Notifications, null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(28.dp))
                    Text("No notifications", style = MaterialTheme.typography.titleSmall, color = scheme.onSurfaceVariant)
                }
            } else {
                val allGroups = remember(visibleItems) { groupNotifsByKey(visibleItems.take(60)) { it.groupKey } }
                val maxCollapsedGroups = 5
                val shownGroups = if (showAllGroups || allGroups.size <= maxCollapsedGroups) {
                    allGroups
                } else {
                    allGroups.take(maxCollapsedGroups)
                }
                shownGroups.forEachIndexed { idx, group ->
                    val (topDp, bottomDp) = notifCornerRadii(idx, shownGroups.size)
                    val cardShape = RoundedCornerShape(
                        topStart = topDp.dp,
                        topEnd = topDp.dp,
                        bottomStart = bottomDp.dp,
                        bottomEnd = bottomDp.dp,
                    )
                    androidx.compose.runtime.key(group.first().groupKey) {
                        CcNotifGroupCard(
                            controller = controller,
                            group = group,
                            shape = cardShape,
                        )
                    }
                }
                if (allGroups.size > maxCollapsedGroups) {
                    val hiddenCount = allGroups.size - maxCollapsedGroups
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(scheme.surfaceContainerHigh.copy(alpha = 0.85f))
                            .pointerInput(showAllGroups) { detectTapGestures { showAllGroups = !showAllGroups } }
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            if (showAllGroups) "Show fewer groups" else "+$hiddenCount more notification groups",
                            style = MaterialTheme.typography.labelLarge,
                            color = scheme.primary,
                        )
                    }
                }
            }
        }

        // Pixel FooterView: Manage on left, Clear all on right
        if (connected) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    Modifier
                        .height(40.dp)
                        .clip(CircleShape)
                        .background(scheme.surfaceContainerHigh.copy(alpha = 0.78f))
                        .pointerInput(Unit) {
                            detectTapGestures {
                                controller.launch(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                            }
                        }
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(SpectraIcons.Tune, null, tint = scheme.onSurface, modifier = Modifier.size(16.dp))
                    Text("Manage", style = MaterialTheme.typography.labelLarge, color = scheme.onSurface)
                }
                if (visibleItems.any { it.clearable }) {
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
                        Icon(SpectraIcons.ClearAll, null, tint = scheme.onSecondaryContainer, modifier = Modifier.size(18.dp))
                        Text("Clear all", style = MaterialTheme.typography.labelLarge, color = scheme.onSecondaryContainer)
                    }
                }
            }
        }
    }
}

@Composable
private fun CcNotifGroupCard(
    controller: ControlCenterController,
    group: List<CcNotif>,
    shape: RoundedCornerShape,
) {
    val scheme = MaterialTheme.colorScheme
    val context = LocalContext.current
    var groupExpanded by remember(group.first().groupKey) { mutableStateOf(false) }
    if (group.size == 1) {
        CcNotifCard(
            controller = controller,
            n = group.first(),
            shape = shape,
        )
        return
    }
    AnimatedContent(
        targetState = groupExpanded,
        transitionSpec = {
            (fadeIn(tween(200, delayMillis = 40)) + expandVertically(spring(dampingRatio = 0.84f, stiffness = Spring.StiffnessMediumLow)))
                .togetherWith(fadeOut(tween(130)) + shrinkVertically(spring(dampingRatio = 0.9f, stiffness = Spring.StiffnessMedium)))
                .using(SizeTransform(clip = true, sizeAnimationSpec = { _, _ -> spring(dampingRatio = 0.84f, stiffness = Spring.StiffnessMediumLow) }))
        },
        label = "notifGroupExpand",
    ) { isExpanded ->
        if (!isExpanded) {
            val first = group.first()
            val time = remember(first.time) { DateFormat.getTimeFormat(context).format(Date(first.time)) }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(shape)
                    .background(scheme.surfaceContainerHigh.copy(alpha = 0.94f))
                    .pointerInput(first.groupKey) { detectTapGestures { groupExpanded = true } }
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(
                        Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(scheme.secondaryContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        val icon = first.icon
                        if (icon != null) Image(icon.asImageBitmap(), null, modifier = Modifier.size(20.dp))
                        else Icon(SpectraIcons.Notifications, null, tint = scheme.onSecondaryContainer, modifier = Modifier.size(18.dp))
                    }
                    Text(
                        "${first.app} · $time",
                        style = MaterialTheme.typography.labelMedium,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Box(
                        Modifier
                            .clip(CircleShape)
                            .background(scheme.secondaryContainer)
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                    ) {
                        Text(
                            "${group.size}",
                            style = MaterialTheme.typography.labelSmall,
                            color = scheme.onSecondaryContainer,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    Box(
                        Modifier
                            .size(24.dp)
                            .clip(CircleShape)
                            .background(scheme.surfaceContainerHighest.copy(alpha = 0.7f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(SpectraIcons.ExpandMore, contentDescription = trText("Expand group"), tint = scheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    group.take(3).forEach { item ->
                        val summaryLine = buildString {
                            if (item.title.isNotBlank()) append(item.title)
                            if (item.text.isNotBlank()) {
                                if (isNotEmpty()) append(" — ")
                                append(item.text)
                            }
                        }
                        if (summaryLine.isNotBlank()) {
                            RawText(
                                summaryLine,
                                style = MaterialTheme.typography.bodySmall,
                                color = scheme.onSurface.copy(alpha = 0.88f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    if (group.size > 3) {
                        Text(
                            "+${group.size - 3} more",
                            style = MaterialTheme.typography.labelSmall,
                            color = scheme.primary,
                        )
                    }
                }
            }
        } else {
            Column(
                modifier = Modifier.animateContentSize(spring(dampingRatio = 0.84f, stiffness = Spring.StiffnessMediumLow)),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 6.dp, bottomEnd = 6.dp))
                        .background(scheme.surfaceContainerHighest.copy(alpha = 0.9f))
                        .pointerInput(Unit) { detectTapGestures { groupExpanded = false } }
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        "${group.first().app} (${group.size})",
                        style = MaterialTheme.typography.labelLarge,
                        color = scheme.onSurface,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f),
                    )
                    val clearableKeys = group.filter { it.clearable }.map { it.key }
                    if (clearableKeys.isNotEmpty()) {
                        Text(
                            "Clear",
                            style = MaterialTheme.typography.labelMedium,
                            color = scheme.primary,
                            modifier = Modifier
                                .clip(CircleShape)
                                .pointerInput(clearableKeys) { detectTapGestures { CcNotificationStore.clearGroup(clearableKeys) } }
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                    Box(
                        Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .pointerInput(Unit) { detectTapGestures { groupExpanded = false } },
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(scheme.surfaceContainerHigh),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                SpectraIcons.ExpandMore,
                                contentDescription = trText("Collapse group"),
                                tint = scheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp).graphicsLayer { rotationZ = 180f },
                            )
                        }
                    }
                }
                group.forEachIndexed { idx, item ->
                    val (tDp, bDp) = notifCornerRadii(idx + 1, group.size + 1)
                    CcNotifCard(
                        controller = controller,
                        n = item,
                        shape = RoundedCornerShape(
                            topStart = tDp.dp,
                            topEnd = tDp.dp,
                            bottomStart = bDp.dp,
                            bottomEnd = bDp.dp,
                        ),
                    )
                }
            }
        }
    }
}

@Composable
private fun CcNotifCard(
    controller: ControlCenterController,
    n: CcNotif,
    shape: RoundedCornerShape,
    extraCount: Int = 0,
    onExpandGroup: (() -> Unit)? = null,
) {
    val scheme = MaterialTheme.colorScheme
    val context = LocalContext.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val offset = remember { Animatable(0f) }
    var widthPx by remember { mutableStateOf(1f) }
    var hapticFired by remember(n.key) { mutableStateOf(false) }
    var expanded by remember(n.key) { mutableStateOf(false) }
    val chevronRot by animateFloatAsState(
        targetValue = if (expanded || extraCount < 0) 180f else 0f,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMedium),
        label = "notifChevron",
    )
    val time = remember(n.time) { DateFormat.getTimeFormat(context).format(Date(n.time)) }
    val displayBody = if (expanded && n.bigText.isNotBlank()) n.bigText else n.text
    val hasExpandable = n.picture != null || n.bigText.length > n.text.length + 12 || n.text.length > 90 || (n.actions.isNotEmpty() && displayBody.length > 60) || onExpandGroup != null

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(
                if (abs(offset.value) > 4f) scheme.errorContainer.copy(alpha = 0.28f)
                else androidx.compose.ui.graphics.Color.Transparent,
            ),
    ) {
        if (abs(offset.value) > 12f) {
            Icon(
                SpectraIcons.DeleteOutline,
                contentDescription = null,
                tint = scheme.onSurfaceVariant,
                modifier = Modifier
                    .align(if (offset.value > 0f) Alignment.CenterStart else Alignment.CenterEnd)
                    .padding(horizontal = 20.dp)
                    .size(20.dp),
            )
        }
        Row(
            Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    widthPx = size.width.coerceAtLeast(1f)
                    translationX = offset.value
                    alpha = (1f - abs(offset.value) / widthPx).coerceIn(0f, 1f)
                }
                .clip(shape)
                .background(scheme.surfaceContainerHigh.copy(alpha = 0.94f))
                .animateContentSize(spring(dampingRatio = 0.84f, stiffness = Spring.StiffnessMediumLow))
                .pointerInput(n.key, n.intent, n.autoCancel) {
                    detectTapGestures(
                        onTap = {
                            controller.launchPendingIntent(n.intent, n.pkg)
                            if (n.autoCancel) CcNotificationStore.dismiss(n.key)
                        },
                        onLongPress = {
                            view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                            controller.selectedNotif.value = n
                        },
                    )
                }
                .pointerInput(n.key, n.clearable) {
                    if (!n.clearable) return@pointerInput
                    detectHorizontalDragGestures(
                        onDragStart = { hapticFired = false },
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
                            val next = offset.value + dx
                            if (!hapticFired && abs(next) > widthPx * 0.35f) {
                                hapticFired = true
                                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                            }
                            scope.launch { offset.snapTo(next) }
                        },
                    )
                }
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Box(
                Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(scheme.secondaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                val icon = n.icon
                if (icon != null) {
                    Image(icon.asImageBitmap(), null, modifier = Modifier.size(22.dp))
                } else {
                    Icon(SpectraIcons.Notifications, null, tint = scheme.onSecondaryContainer, modifier = Modifier.size(20.dp))
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        "${n.app} · $time",
                        style = MaterialTheme.typography.labelSmall,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (extraCount > 0) {
                        Box(
                            Modifier
                                .clip(CircleShape)
                                .background(scheme.secondaryContainer)
                                .padding(horizontal = 7.dp, vertical = 2.dp),
                        ) {
                            Text(
                                "+$extraCount",
                                style = MaterialTheme.typography.labelSmall,
                                color = scheme.onSecondaryContainer,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                    if (hasExpandable) {
                        Box(
                            Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .pointerInput(onExpandGroup, expanded) {
                                    detectTapGestures {
                                        if (onExpandGroup != null) onExpandGroup()
                                        else expanded = !expanded
                                    }
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(
                                Modifier
                                    .size(24.dp)
                                    .clip(CircleShape)
                                    .background(scheme.surfaceContainerHighest.copy(alpha = 0.7f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    SpectraIcons.ExpandMore,
                                    contentDescription = trText(if (expanded) "Collapse" else "Expand"),
                                    tint = scheme.onSurfaceVariant,
                                    modifier = Modifier
                                        .size(16.dp)
                                        .graphicsLayer { rotationZ = chevronRot },
                                )
                            }
                        }
                    }
                }
                if (n.title.isNotBlank()) {
                    RawText(
                        n.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = scheme.onSurface,
                        maxLines = if (expanded) 3 else 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (displayBody.isNotBlank()) {
                    RawText(
                        displayBody,
                        style = MaterialTheme.typography.bodyMedium,
                        color = scheme.onSurface.copy(alpha = 0.85f),
                        maxLines = if (expanded) 12 else 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                AnimatedVisibility(
                    visible = expanded && n.picture != null,
                    enter = expandVertically(spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow)) + fadeIn(tween(180)),
                    exit = shrinkVertically(spring(dampingRatio = 0.88f, stiffness = Spring.StiffnessMedium)) + fadeOut(tween(120)),
                ) {
                    val pic = n.picture
                    if (pic != null) {
                        Image(
                            pic.asImageBitmap(),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 8.dp)
                                .heightIn(max = 200.dp)
                                .clip(RoundedCornerShape(16.dp)),
                        )
                    }
                }
                AnimatedVisibility(
                    visible = n.actions.isNotEmpty() && (expanded || displayBody.length <= 60),
                    enter = expandVertically(spring(dampingRatio = 0.84f, stiffness = Spring.StiffnessMediumLow)) + fadeIn(tween(180)),
                    exit = shrinkVertically(spring(dampingRatio = 0.9f, stiffness = Spring.StiffnessMedium)) + fadeOut(tween(120)),
                ) {
                    CcNotifActionRow(controller, n, Modifier.padding(top = 8.dp))
                }
            }
            val thumb = n.largeIcon ?: n.picture
            AnimatedVisibility(
                visible = thumb != null && !(expanded && n.picture != null),
                enter = fadeIn(tween(150)),
                exit = fadeOut(tween(120)),
            ) {
                if (thumb != null) {
                    Image(
                        thumb.asImageBitmap(),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(12.dp)),
                    )
                }
            }
        }
    }
}

/**
 * Notification actions as an M3 Expressive connected (segmented) button group: one pill split into
 * segments with 2dp gaps, full-round outer corners and small inner corners. Segments always share the
 * row, so a long action never squeezes the next one into a sliver. When titles are too long for a
 * segment (media controls such as "Rewind to previous item") and every action has its own glyph, the
 * segments show the glyph with the title as its content description instead.
 */
@Composable
private fun CcNotifActionRow(controller: ControlCenterController, n: CcNotif, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val actions = n.actions
    val iconOnly = actions.all { it.icon != null } &&
        (actions.size >= 3 || actions.any { it.title.length > 14 })
    val inner = 6.dp
    Row(
        modifier.fillMaxWidth().height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        actions.forEachIndexed { i, action ->
            val first = i == 0
            val last = i == actions.lastIndex
            val outer = CornerSize(50)
            val mid = CornerSize(inner)
            val shape = RoundedCornerShape(
                topStart = if (first) outer else mid, bottomStart = if (first) outer else mid,
                topEnd = if (last) outer else mid, bottomEnd = if (last) outer else mid,
            )
            Box(
                Modifier
                    .weight(if (iconOnly) 1f else (action.title.length + 6).toFloat())
                    .fillMaxHeight()
                    .heightIn(min = 36.dp)
                    .clip(shape)
                    .background(scheme.secondaryContainer.copy(alpha = 0.88f))
                    .pointerInput(n.key, action.title) {
                        detectTapGestures { controller.launchPendingIntent(action.intent, null) }
                    }
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                val glyph = action.icon
                if (iconOnly && glyph != null) {
                    Icon(
                        glyph.asImageBitmap(),
                        contentDescription = action.title,
                        tint = scheme.onSecondaryContainer,
                        modifier = Modifier.size(20.dp),
                    )
                } else {
                    RawText(
                        action.title,
                        style = MaterialTheme.typography.labelLarge,
                        color = scheme.onSecondaryContainer,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                    )
                }
            }
        }
    }
}

/**
 * Pixel M3 Expressive short dialog shown on long-press of a notification card.
 */
@Composable
internal fun CcNotifShortDialog(
    controller: ControlCenterController,
    notif: CcNotif?,
    onDismiss: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val context = LocalContext.current
    AnimatedVisibility(
        visible = notif != null,
        enter = fadeIn(tween(180)),
        exit = fadeOut(tween(140)),
    ) {
        val n = notif ?: return@AnimatedVisibility
        val time = remember(n.time) { DateFormat.getTimeFormat(context).format(Date(n.time)) }
        val fullBody = n.bigText.ifBlank { n.text }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.45f))
                .pointerInput(Unit) { detectTapGestures { onDismiss() } }
                .padding(horizontal = 24.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 420.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(28.dp))
                    .background(scheme.surfaceContainerHigh)
                    .pointerInput(Unit) { detectTapGestures { } }
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(
                        Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(scheme.secondaryContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        val icon = n.icon
                        if (icon != null) Image(icon.asImageBitmap(), null, modifier = Modifier.size(22.dp))
                        else Icon(SpectraIcons.Notifications, null, tint = scheme.onSecondaryContainer, modifier = Modifier.size(20.dp))
                    }
                    Column(Modifier.weight(1f)) {
                        RawText(n.app, style = MaterialTheme.typography.labelLarge, color = scheme.onSurface, fontWeight = FontWeight.SemiBold)
                        Text(time, style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
                    }
                    Box(
                        Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(scheme.surfaceContainerHighest)
                            .pointerInput(Unit) { detectTapGestures { onDismiss() } },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(SpectraIcons.Close, contentDescription = trText("Close"), tint = scheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                    }
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 260.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (n.title.isNotBlank()) {
                        RawText(n.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = scheme.onSurface)
                    }
                    if (fullBody.isNotBlank()) {
                        RawText(fullBody, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurface.copy(alpha = 0.88f))
                    }
                    val pic = n.picture
                    if (pic != null) {
                        Image(
                            pic.asImageBitmap(),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 180.dp)
                                .clip(RoundedCornerShape(16.dp)),
                        )
                    }
                }
                if (n.actions.isNotEmpty()) {
                    CcNotifActionRow(controller, n)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                ) {
                    if (n.clearable) {
                        Row(
                            Modifier
                                .height(40.dp)
                                .clip(CircleShape)
                                .background(scheme.secondaryContainer)
                                .pointerInput(n.key) {
                                    detectTapGestures {
                                        CcNotificationStore.dismiss(n.key)
                                        onDismiss()
                                    }
                                }
                                .padding(horizontal = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("Dismiss", style = MaterialTheme.typography.labelLarge, color = scheme.onSecondaryContainer)
                        }
                    }
                    if (n.intent != null) {
                        Row(
                            Modifier
                                .height(40.dp)
                                .clip(CircleShape)
                                .background(scheme.primary)
                                .pointerInput(n.key) {
                                    detectTapGestures {
                                        onDismiss()
                                        controller.launchPendingIntent(n.intent, n.pkg)
                                        if (n.autoCancel) CcNotificationStore.dismiss(n.key)
                                    }
                                }
                                .padding(horizontal = 18.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text("Open", style = MaterialTheme.typography.labelLarge, color = scheme.onPrimary)
                            Icon(SpectraIcons.OpenInNew, null, tint = scheme.onPrimary, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }
    }
}
