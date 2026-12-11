// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.screens
import app.spectra.tweaker.ui.m3e.SpectraIcons

import app.spectra.tweaker.utils.SpectraSounds
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.spectra.tweaker.BuildConfig
import app.spectra.tweaker.features.welcome.ChangeType
import app.spectra.tweaker.features.welcome.ReleaseChange
import app.spectra.tweaker.features.welcome.ReleaseNote
import app.spectra.tweaker.features.welcome.ReleaseNotes
import app.spectra.tweaker.ui.m3e.PetalButton
import app.spectra.tweaker.ui.m3e.PetalDialog
import app.spectra.tweaker.ui.m3e.PetalGroup
import app.spectra.tweaker.ui.m3e.PetalGroupContainerCard
import app.spectra.tweaker.ui.m3e.PetalGroupIconBadge
import app.spectra.tweaker.ui.m3e.PetalGroupRow
import app.spectra.tweaker.ui.m3e.PetalMaterialShapes
import app.spectra.tweaker.ui.m3e.PetalPageBackground
import app.spectra.tweaker.ui.m3e.PetalText
import app.spectra.tweaker.ui.m3e.PetalTonalButton
import app.spectra.tweaker.ui.m3e.rememberReduceMotion
import app.spectra.tweaker.utils.PermissionManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** First-run introduction, or the changelog shown once after an update. */
@Composable
fun WelcomeScreen(
    isUpdate: Boolean,
    previousVersionName: String?,
    onFinished: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val exit = remember { Animatable(0f) }
    var exiting by remember { mutableStateOf(false) }
    var showAdbDialog by rememberSaveable { mutableStateOf(false) }

    val notes by produceState(emptyList<ReleaseNote>(), isUpdate, previousVersionName) {
        if (isUpdate) {
            value = withContext(Dispatchers.IO) {
                ReleaseNotes.load(context, previousVersionName, BuildConfig.VERSION_NAME)
            }
        }
    }

    fun dismiss() {
        if (exiting) return
        exiting = true
        scope.launch {
            exit.animateTo(1f, tween(320, easing = FastOutSlowInEasing))
            onFinished()
        }
    }

    BackHandler { dismiss() }

    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer {
                alpha = 1f - exit.value
                translationY = -exit.value * size.height * 0.25f
            },
    ) {
        PetalPageBackground(pageKey = "spectra_onboarding", modifier = Modifier.fillMaxSize())
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding(),
        ) {
            LazyColumn(
                modifier = Modifier.weight(1f).widthIn(max = 600.dp).fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 24.dp, vertical = 32.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                item(key = "badge") { HeroBadge() }
                item(key = "title") {
                    StaggeredItem(1) {
                        Text(
                            text = if (isUpdate) {
                                "Welcome to Spectra v${BuildConfig.VERSION_NAME}"
                            } else {
                                "Welcome to Spectra"
                            },
                            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.ExtraBold),
                            color = MaterialTheme.colorScheme.onBackground,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
                if (isUpdate) {
                    notes.firstOrNull()?.name?.let { updateName ->
                        item(key = "chip") { StaggeredItem(2) { UpdateNameChip(updateName) } }
                    }
                    itemsIndexed(notes, key = { _, note -> note.version }) { index, note ->
                        StaggeredItem(index + 3) { VersionCard(note) }
                    }
                } else {
                    item(key = "subtitle") {
                        StaggeredItem(2) {
                            Text(
                                text = "Gestures, audio, haptics, quick tiles & system utilities in Material 3 Expressive.",
                                style = PetalText.rowSubtitle,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                    item(key = "highlights") { Highlights() }
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth().padding(horizontal = 24.dp, vertical = 16.dp),
            ) {
                if (!isUpdate) {
                    PetalTonalButton(onClick = { showAdbDialog = true }, modifier = Modifier.weight(1f)) {
                        Text("ADB Permissions", style = PetalText.button)
                    }
                }
                PetalButton(onClick = ::dismiss, modifier = Modifier.weight(1f)) {
                    Text(if (isUpdate) "Continue" else "Get started", style = PetalText.button)
                }
            }
        }
    }

    if (showAdbDialog) {
        AdbPermissionsDialog(onDismiss = { showAdbDialog = false })
    }
}

/** Fades and slides its content in, once, delayed by its position. */
@Composable
internal fun StaggeredItem(index: Int, content: @Composable () -> Unit) {
    // Saveable so that items scrolled back into view do not replay.
    var shown by rememberSaveable { mutableStateOf(false) }
    val progress = remember { Animatable(if (shown) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (progress.value < 1f) {
            delay(index.coerceAtMost(8) * 60L)
            progress.animateTo(1f, tween(360, easing = FastOutSlowInEasing))
            shown = true
        }
    }
    Box(
        Modifier.graphicsLayer {
            alpha = progress.value
            translationY = (1f - progress.value) * 24.dp.toPx()
        },
    ) {
        content()
    }
}

@Composable
private fun HeroBadge() {
    val entrance = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        entrance.animateTo(1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessLow))
    }
    val reduceMotion = rememberReduceMotion()
    val rotation by rememberInfiniteTransition(label = "welcomeBadge").animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(24_000, easing = LinearEasing)),
        label = "welcomeBadgeRotation",
    )
    Box(
        modifier = Modifier
            .size(104.dp)
            .graphicsLayer {
                scaleX = entrance.value
                scaleY = entrance.value
            },
        contentAlignment = Alignment.Center,
    ) {
        // Only the cookie turns; the icon stays upright.
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer { rotationZ = if (reduceMotion) 0f else rotation }
                .clip(PetalMaterialShapes.Cookie7Sided.toShape())
                .background(MaterialTheme.colorScheme.primaryContainer),
        )
        Icon(
            imageVector = SpectraIcons.AutoAwesome,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.size(48.dp),
        )
    }
}

@Composable
private fun UpdateNameChip(name: String) {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
    ) {
        Text(
            text = name,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        )
    }
}

@Composable
internal fun VersionCard(
    note: ReleaseNote,
    expanded: Boolean = true,
    onToggle: (() -> Unit)? = null,
) {
    PetalGroupContainerCard {
        val toggle = if (onToggle != null) {
            Modifier.clickable(onClickLabel = if (expanded) "Collapse" else "Expand", onClick = onToggle)
        } else {
            Modifier
        }
        Column(
            toggle.fillMaxWidth().animateContentSize().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column {
                Text("v${note.version}", style = PetalText.sectionHeader)
                note.name?.let { Text(it, style = PetalText.rowTitle) }
                if (note.summary.isNotEmpty()) Text(note.summary, style = PetalText.rowSubtitle)
            }
            if (expanded) {
                note.changes.forEach { ChangeRow(it) }
            }
        }
    }
}

@Composable
private fun ChangeRow(change: ReleaseChange) {
    val colors = MaterialTheme.colorScheme
    val icon = when (change.type) {
        ChangeType.NEW -> SpectraIcons.AutoAwesome
        ChangeType.FIXED -> SpectraIcons.BugReport
        ChangeType.IMPROVED -> SpectraIcons.Tune
        ChangeType.OTHER -> SpectraIcons.Check
    }
    val (container, tint) = when (change.type) {
        ChangeType.NEW -> colors.primaryContainer to colors.onPrimaryContainer
        ChangeType.FIXED -> colors.tertiaryContainer to colors.onTertiaryContainer
        ChangeType.IMPROVED -> colors.secondaryContainer to colors.onSecondaryContainer
        ChangeType.OTHER -> colors.surfaceContainerHighest to colors.onSurfaceVariant
    }
    Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PetalGroupIconBadge(icon = icon, container = container, tint = tint, size = 36.dp, iconSize = 18.dp)
        Text(
            text = change.text,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.onSurface,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun Highlights() {
    PetalGroup(rowCount = 3) { index, position ->
        val (icon, title, subtitle) = when (index) {
            0 -> Triple(SpectraIcons.TouchApp, "Gestures & Haptics", "Shake torch, twist camera & custom haptics")
            1 -> Triple(SpectraIcons.GraphicEq, "Audio & Equalizer", "System-wide EQ, leveler & mixed audio")
            else -> Triple(SpectraIcons.Terminal, "System & Shizuku", "Private DNS, Debloater, Chromatica & QS tiles")
        }
        StaggeredItem(index + 3) {
            PetalGroupRow(
                icon = icon,
                title = title,
                subtitle = subtitle,
                position = position,
                onClick = {},
                trailing = {},
            )
        }
    }
}

@Composable
private fun AdbPermissionsDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val command = remember(context.packageName) {
        PermissionManager.buildGrantAllAdbCommand(context.packageName)
    }
    PetalDialog(
        onDismissRequest = onDismiss,
        title = "Grant All via ADB",
        confirmText = "Copy Command",
        onConfirm = {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            clipboard.setPrimaryClip(ClipData.newPlainText("Spectra ADB Permissions", command))
            SpectraSounds.toastText(context, "ADB command copied", Toast.LENGTH_SHORT).show()
            onDismiss()
        },
        dismissText = "Close",
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                "Run this command from your computer with USB Debugging enabled to grant all Spectra permissions at once:",
                style = PetalText.rowSubtitle,
            )
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(text = command, style = PetalText.monoText, modifier = Modifier.padding(12.dp))
            }
        }
    }
}
