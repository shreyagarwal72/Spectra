// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.m3e

import android.os.Build
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInWindow
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.ViewGroup
import android.view.WindowManager
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.UnfoldMore
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import app.spectra.tweaker.ui.kit.isMiuix
import app.spectra.tweaker.ui.kit.isOneuix
import kotlin.math.roundToInt

/**
 * Frosted-glass drop-down menu. Place it in the same Box as its anchor, like the Material 3 DropdownMenu.
 *
 * The menu has its own window so the system can blur what is behind the menu's rounded rectangle.
 * With blur switched off, unsupported or in battery saver, the panel is solid.
 */
@Composable
fun SpectraDropdownMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val hostView = LocalView.current
    var anchor by remember { mutableStateOf<IntRect?>(null) }
    var windowAnchor by remember { mutableStateOf<Rect?>(null) }
    val host = LocalSpectraPopupHost.current
    // Miuix glass popup. Menus opened inside another window (dialog, sheet) keep the Dialog below,
    // because the page-level popup layer would be drawn behind that window.
    val os4 = isMiuix() && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        host != null && host.rootView === hostView.rootView

    // Zero-size probe: its parent is the anchor.
    Box(
        Modifier.onGloballyPositioned { coordinates ->
            val parent = coordinates.parentLayoutCoordinates ?: return@onGloballyPositioned
            val origin = IntArray(2).also { hostView.getLocationOnScreen(it) }
            val position = parent.positionInRoot()
            val left = origin[0] + position.x.roundToInt()
            val top = origin[1] + position.y.roundToInt()
            windowAnchor = parent.boundsInWindow()
            anchor = IntRect(left, top, left + parent.size.width, top + parent.size.height)
        },
    )

    if (os4 && host != null) {
        val entry = remember(host) { SpectraPopupEntry() }
        SideEffect {
            entry.onDismiss = onDismissRequest
            entry.content = content
            windowAnchor?.let { entry.bounds = it }
            entry.show = expanded && windowAnchor != null
            if (entry.show && entry !in host.entries) host.entries.add(entry)
        }
        DisposableEffect(entry) { onDispose { host.entries.remove(entry) } }
        return
    }

    val bounds = anchor
    if (!expanded || bounds == null) return

    val blur = rememberPetalBlurState(PetalBlurSurface.OVERFLOW_MENU)
    val glass = blur.active && blur.mode == PetalBlurMode.SYSTEM
    val density = LocalDensity.current
    val metrics = LocalContext.current.resources.displayMetrics
    val radius = when {
        isMiuix() -> 24.dp
        isOneuix() -> 26.dp
        else -> 20.dp
    }
    val panel = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = if (glass) 0.68f else 1f)

    val edge = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)

    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        val window = (LocalView.current.parent as? DialogWindowProvider)?.window
        var size by remember { mutableStateOf(IntSize.Zero) }

        SideEffect {
            if (window == null) return@SideEffect
            window.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
            window.addFlags(WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN)
            window.setFormat(PixelFormat.TRANSLUCENT)
            window.setLayout(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)

            val margin = with(density) { 8.dp.roundToPx() }
            val maxX = (metrics.widthPixels - size.width - margin).coerceAtLeast(margin)
            val preferredX = if (bounds.left + size.width <= metrics.widthPixels - margin) {
                bounds.left
            } else {
                bounds.right - size.width
            }
            val fitsBelow = bounds.bottom + size.height <= metrics.heightPixels - margin
            val preferredY = if (fitsBelow) bounds.bottom else bounds.top - size.height

            val params = window.attributes
            params.gravity = Gravity.TOP or Gravity.LEFT
            params.fitInsetsTypes = 0
            params.x = preferredX.coerceIn(margin, maxX)
            params.y = preferredY.coerceAtLeast(margin)
            window.attributes = params

            if (size != IntSize.Zero) {
                window.setBackgroundDrawable(
                    GradientDrawable().apply {
                        cornerRadius = with(density) { radius.toPx() }
                        setColor(panel.toArgb())
                        setStroke(with(density) { 1.dp.roundToPx() }, edge.toArgb())
                    },
                )
                window.setBackgroundBlurRadius(
                    if (glass) PetalBlurPrefs.radiusPx(blur.strengthDp, density.density) else 0,
                )
            } else {
                window.setBackgroundDrawableResource(android.R.color.transparent)
            }
        }

        Column(
            modifier = modifier
                .onSizeChanged { size = it }
                .alpha(if (size == IntSize.Zero) 0f else 1f)
                .width(IntrinsicSize.Max)
                .widthIn(min = 196.dp, max = 280.dp)
                .heightIn(max = 360.dp)
                .verticalScroll(rememberScrollState())
                .padding(vertical = 8.dp),
            content = content,
        )
    }
}

/** One row of a [SpectraDropdownMenu]; [selected] shows a tick. */
@Composable
fun SpectraDropdownMenuItem(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    selected: Boolean = false,
    font: FontFamily? = null,
) {
    val color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(role = Role.DropdownList, onClick = onClick)
            .heightIn(min = 56.dp)
            .padding(horizontal = 24.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (leadingIcon != null) {
            Icon(leadingIcon, contentDescription = null, tint = color, modifier = Modifier.size(20.dp))
        }
        Text(text, style = PetalText.rowTitle, color = color, fontFamily = font, modifier = Modifier.weight(1f))
        if (selected) {
            Icon(SpectraIcons.Check, contentDescription = "Selected", tint = color, modifier = Modifier.size(18.dp))
        } else {
            Spacer(Modifier.size(18.dp))
        }
    }
}

class SpectraDropdownOption(
    val id: String,
    val label: String,
    val icon: ImageVector? = null,
    val font: FontFamily? = null,
)

/** A row showing the current choice with up/down chevrons; tapping it opens a [SpectraDropdownMenu]. */
@Composable
fun SpectraDropdownSelector(
    options: List<SpectraDropdownOption>,
    selectedId: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    val selected = options.firstOrNull { it.id == selectedId }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(role = Role.DropdownList) { expanded = true }
            .heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            selected?.label.orEmpty(),
            style = PetalText.rowTitle,
            fontFamily = selected?.font,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        Box {
            Icon(
                Icons.Rounded.UnfoldMore,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            SpectraDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                options.forEach { option ->
                    SpectraDropdownMenuItem(
                        text = option.label,
                        leadingIcon = option.icon,
                        font = option.font,
                        selected = option.id == selectedId,
                        onClick = {
                            expanded = false
                            if (option.id != selectedId) onSelect(option.id)
                        },
                    )
                }
            }
        }
    }
}
