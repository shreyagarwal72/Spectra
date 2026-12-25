// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.m3e

import androidx.compose.animation.core.animateFloat

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.ui.focus.focusRequester
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Colorize
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.BottomSheetDefaults
import app.spectra.tweaker.ui.kit.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import app.spectra.tweaker.ui.kit.IconButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import app.spectra.tweaker.ui.kit.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SheetState
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import app.spectra.tweaker.ui.kit.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.RowScope
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import app.spectra.tweaker.data.AppPreferences
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.github.skydoves.colorpicker.compose.AlphaSlider
import com.github.skydoves.colorpicker.compose.BrightnessSlider
import com.github.skydoves.colorpicker.compose.HsvColorPicker
import com.github.skydoves.colorpicker.compose.rememberColorPickerController

/**
 * Standard Material 3 Expressive screen scaffold for Spectra:
 * Renders [PetalPageBackground] behind the entire screen + [ExpressiveHeader] at top,
 * keeping Scaffold containerColor transparent so Bloom morphing shapes shine cleanly.
 */
@Composable
fun SpectraScaffold(
    title: String,
    pageKey: String = title,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    headerActions: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit = {},
    headerBottomContent: (@Composable ColumnScope.() -> Unit)? = null,
    floatingActionButton: @Composable () -> Unit = {},
    snackbarHost: @Composable () -> Unit = {},
    bottomBar: (@Composable () -> Unit)? = null,
    // Home and Settings set this to true: their lists scroll UNDER the floating nav bar (blurred) and add
    // [SpectraNavBarInset] to their own contentPadding. Every other page keeps its content above the bar.
    contentBehindNavBar: Boolean = false,
    content: @Composable (PaddingValues) -> Unit,
) {
    if (contentBehindNavBar) {
        SpectraOverlayScaffold(
            title = title,
            pageKey = pageKey,
            subtitle = subtitle,
            onBack = onBack,
            headerActions = headerActions,
            headerBottomContent = headerBottomContent,
            floatingActionButton = floatingActionButton,
            snackbarHost = snackbarHost,
            bottomBar = bottomBar,
            content = content,
        )
        return
    }
    val headerBlurOn by AppPreferences.get(AppPreferences.HEADER_BLUR_ENABLED, true).collectAsState(true)
    val headerBackdrop = rememberSpectraGlassBackdrop(useGlass(headerBlurOn), MaterialTheme.colorScheme.background)
    Box(Modifier.fillMaxSize()) {
        PetalPageBackground(pageKey = pageKey, modifier = Modifier.fillMaxSize().spectraGlassSource(headerBackdrop))
        Scaffold(
            containerColor = Color.Transparent,
            contentColor = MaterialTheme.colorScheme.onBackground,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            topBar = {
                CompositionLocalProvider(LocalSpectraHeaderBackdrop provides headerBackdrop) {
                    ExpressiveHeader(
                        title = title,
                        subtitle = subtitle,
                        onBack = onBack,
                        actions = headerActions,
                        bottomContent = headerBottomContent,
                    )
                }
            },
            floatingActionButton = floatingActionButton,
            snackbarHost = snackbarHost,
            bottomBar = {
                // Only pages with their own bottom bar (Terminal input, permission setup) reserve room
                // under it. Every other page lets its content scroll under the floating nav bar, so no
                // empty strip is left behind the bar.
                if (bottomBar != null) {
                    Column {
                        bottomBar()
                        if (!contentBehindNavBar) {
                            Spacer(Modifier.navigationBarsPadding().height(SpectraNavBarInset))
                        }
                    }
                }
            },
            content = { inner ->
                if (bottomBar != null || contentBehindNavBar) {
                    content(inner)
                } else {
                    val dir = androidx.compose.ui.platform.LocalLayoutDirection.current
                    val navInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
                    content(
                        PaddingValues(
                            start = inner.calculateStartPadding(dir),
                            top = inner.calculateTopPadding(),
                            end = inner.calculateEndPadding(dir),
                            bottom = inner.calculateBottomPadding() + SpectraNavBarInset + navInset,
                        ),
                    )
                }
            },
        )
    }
}

/**
 * Scaffold used by pages that scroll under BOTH floating bars. The header is drawn over the content
 * (not in the Scaffold's top slot), so lists run full-bleed and add the header height through
 * [spectraNavBarContentPadding]. At the top of a page the header is solid; once the content scrolls it
 * turns see-through and the content behind it is blurred. With blur off (setting or battery saver) the
 * header just stays solid.
 */
@Composable
private fun SpectraOverlayScaffold(
    title: String,
    pageKey: String,
    subtitle: String?,
    onBack: (() -> Unit)?,
    headerActions: @Composable RowScope.() -> Unit,
    headerBottomContent: (@Composable ColumnScope.() -> Unit)?,
    floatingActionButton: @Composable () -> Unit,
    snackbarHost: @Composable () -> Unit,
    bottomBar: (@Composable () -> Unit)?,
    content: @Composable (PaddingValues) -> Unit,
) {
    val density = LocalDensity.current
    val headerBlurPref by AppPreferences.get(AppPreferences.HEADER_BLUR_ENABLED, true).collectAsState(true)
    val glassAllowed = headerBlurPref && !rememberSpectraPowerSave()

    val headerBackdrop = rememberSpectraGlassBackdrop(useGlass(headerBlurPref), MaterialTheme.colorScheme.background)

    var headerHeight by remember { mutableStateOf(SpectraHeaderMetrics.lastHeight) }

    // Counts how far the content has scrolled, from what the page's own scrollable consumed.
    var scrolled by remember { mutableFloatStateOf(0f) }
    val connection = remember {
        object : NestedScrollConnection {
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                scrolled = (scrolled - consumed.y).coerceAtLeast(0f)
                return Offset.Zero
            }
        }
    }
    val glass by remember(glassAllowed) { derivedStateOf { glassAllowed && scrolled > 24f } }
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val headerAlpha by animateFloatAsState(
        targetValue = if (glass) (if (dark) 0.74f else 0.82f) else 1f,
        animationSpec = tween(220),
        label = "header_glass",
    )

    Box(Modifier.fillMaxSize()) {
        // Recorded for the header glass; the header itself stays outside this Box.
        Box(Modifier.fillMaxSize().spectraGlassSource(headerBackdrop)) {
        PetalPageBackground(pageKey = pageKey, modifier = Modifier.fillMaxSize())
        Scaffold(
            containerColor = Color.Transparent,
            contentColor = MaterialTheme.colorScheme.onBackground,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            floatingActionButton = floatingActionButton,
            snackbarHost = snackbarHost,
            bottomBar = { if (bottomBar != null) bottomBar() },
            content = { inner ->
                val dir = androidx.compose.ui.platform.LocalLayoutDirection.current
                Box(
                    Modifier
                        .fillMaxSize()
                        .nestedScroll(connection)
                        .spectraTopBlur(enabled = glassAllowed && headerBackdrop == null, height = headerHeight + 16.dp),
                ) {
                    CompositionLocalProvider(LocalSpectraHeaderHeight provides headerHeight) {
                        content(
                            PaddingValues(
                                start = inner.calculateStartPadding(dir),
                                top = 0.dp,
                                end = inner.calculateEndPadding(dir),
                                bottom = inner.calculateBottomPadding(),
                            ),
                        )
                    }
                }
            },
        )
        }
        Box(
            Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .onSizeChanged { size ->
                    val h = with(density) { size.height.toDp() }
                    if (h != headerHeight) {
                        headerHeight = h
                        SpectraHeaderMetrics.lastHeight = h
                    }
                },
        ) {
            CompositionLocalProvider(LocalSpectraHeaderBackdrop provides headerBackdrop) {
                ExpressiveHeader(
                    title = title,
                    subtitle = subtitle,
                    onBack = onBack,
                    actions = headerActions,
                    bottomContent = headerBottomContent,
                    containerAlpha = headerAlpha,
                )
            }
        }
    }
}

/**
 * M3E / Petal floating snackbar host. Positions itself cleanly above [SpectraFloatingNavBar]
 * when [contentBehindNavBar] is true, using a tonal pill surface with zero borders.
 */
@Composable
fun PetalSnackbarHost(
    hostState: SnackbarHostState,
    contentBehindNavBar: Boolean = false,
    modifier: Modifier = Modifier,
) {
    SnackbarHost(
        hostState = hostState,
        modifier = modifier
            .navigationBarsPadding()
            .padding(
                start = 16.dp,
                end = 16.dp,
                bottom = if (contentBehindNavBar) SpectraNavBarInset + 12.dp else 12.dp,
            ),
    ) { data ->
        Surface(
            shape = RoundedCornerShape(if (app.spectra.tweaker.ui.kit.isMiuix()) 16.dp else 28.dp),
            color = MaterialTheme.colorScheme.inverseSurface,
            contentColor = MaterialTheme.colorScheme.inverseOnSurface,
            tonalElevation = 8.dp,
            shadowElevation = 10.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                PetalGroupIconBadge(
                    icon = SpectraIcons.VisibilityOff,
                    container = MaterialTheme.colorScheme.inversePrimary.copy(alpha = 0.22f),
                    tint = MaterialTheme.colorScheme.inverseOnSurface,
                )
                Text(
                    text = data.visuals.message,
                    style = PetalText.rowTitle,
                    color = MaterialTheme.colorScheme.inverseOnSurface,
                    maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                data.visuals.actionLabel?.let { label ->
                    PetalTonalButton(
                        onClick = { data.performAction() },
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    ) {
                        Text(label, style = PetalText.button)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PetalBottomSheet(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    sheetState: SheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    title: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val blurState = rememberPetalBlurState(PetalBlurSurface.SHEETS)
    androidx.compose.runtime.DisposableEffect(Unit) {
        SpectraDepth.openSheets++
        onDispose { SpectraDepth.openSheets-- }
    }
    LaunchedEffect(Unit) { app.spectra.tweaker.utils.SpectraSounds.play(app.spectra.tweaker.utils.Sfx.OPEN) }
    if (app.spectra.tweaker.ui.kit.isMiuix()) {
        top.yukonga.miuix.kmp.window.WindowBottomSheet(
            show = true,
            onDismissRequest = onDismissRequest,
            title = title?.takeIf { it.isNotBlank() },
            backgroundColor = MaterialTheme.colorScheme.surfaceContainerLow,
            cornerRadius = 28.dp,
            modifier = modifier,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .spectraTapSounds()
                    .padding(bottom = 16.dp),
                content = content,
            )
        }
        return
    }
    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = sheetState,
        shape = when {
            app.spectra.tweaker.ui.kit.isMiuix() -> RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
            app.spectra.tweaker.ui.kit.isOneuix() -> RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp)
            else -> RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp)
        },
        // See-through only when the OS blur is really running; otherwise the page text ghosts through.
        containerColor = if (blurState.active && blurState.mode == PetalBlurMode.SYSTEM) {
            MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.92f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        scrimColor = rememberPetalSheetScrim(PetalBlurSurface.SHEETS),
        contentWindowInsets = { WindowInsets(0, 0, 0, 0) },
        dragHandle = { BottomSheetDefaults.DragHandle() },
        modifier = modifier,
    ) {
        PetalSheetBlur(PetalBlurSurface.SHEETS)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .spectraTapSounds()
                .padding(horizontal = 20.dp)
                // The sheet window is edge-to-edge with zero insets, so keep buttons above the gesture /
                // 3-button bar and the keyboard.
                .navigationBarsPadding()
                .imePadding()
                .padding(bottom = 16.dp),
        ) {
            if (!title.isNullOrBlank()) {
                Text(
                    text = title,
                    style = PetalText.sheetTitle,
                    modifier = Modifier.fillMaxWidth().padding(bottom = 14.dp),
                    textAlign = if (app.spectra.tweaker.ui.kit.isMiuix()) androidx.compose.ui.text.style.TextAlign.Center else null,
                )
            }
            content()
        }
    }
}

@Composable
fun PetalDialog(
    onDismissRequest: () -> Unit,
    title: String,
    modifier: Modifier = Modifier,
    confirmText: String = "OK",
    onConfirm: (() -> Unit)? = null,
    dismissText: String? = "Cancel",
    content: @Composable ColumnScope.() -> Unit,
) {
    if (app.spectra.tweaker.ui.kit.isMiuix()) {
        top.yukonga.miuix.kmp.window.WindowDialog(
            show = true,
            modifier = modifier,
            title = title,
            onDismissRequest = onDismissRequest,
        ) {
            Column {
                Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) { content() }
                Spacer(Modifier.height(20.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (dismissText != null) {
                        top.yukonga.miuix.kmp.basic.TextButton(
                            text = dismissText,
                            onClick = onDismissRequest,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    if (onConfirm != null) {
                        top.yukonga.miuix.kmp.basic.TextButton(
                            text = confirmText,
                            onClick = onConfirm,
                            modifier = Modifier.weight(1f),
                            colors = top.yukonga.miuix.kmp.basic.ButtonDefaults.textButtonColorsPrimary(),
                        )
                    }
                }
            }
        }
        return
    }
    val blurState = rememberPetalBlurState(PetalBlurSurface.DIALOGS)
    androidx.compose.runtime.DisposableEffect(Unit) {
        SpectraDepth.openSheets++
        onDispose { SpectraDepth.openSheets-- }
    }
    // The card is only see-through when the OS blur is really running. With blur off, in battery saver or
    // on the in-app fallback, a see-through card lets the page text ghost through it.
    val glass = blurState.active && blurState.mode == PetalBlurMode.SYSTEM
    val miuix = app.spectra.tweaker.ui.kit.isMiuix()
    // Full-window dialog: the blur and dim cover the whole page behind it (not just the card's rectangle),
    // and the card is centred with a height limit so long content scrolls instead of pushing the buttons off.
    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        LaunchedEffect(Unit) { app.spectra.tweaker.utils.SpectraSounds.play(app.spectra.tweaker.utils.Sfx.OPEN) }
        PetalWindowBlurEffect(
            state = blurState,
            fallbackDim = 0.32f,
            visible = true,
            manageDim = true,
        )
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) { detectTapGestures(onTap = { onDismissRequest() }) }
                .imePadding()
                .padding(horizontal = 24.dp, vertical = 24.dp),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                modifier = modifier
                    .widthIn(max = 560.dp)
                    .fillMaxWidth()
                    .heightIn(max = maxHeight)
                    .spectraTapSounds()
                    // Taps on the card must not reach the outside-tap dismiss above.
                    .pointerInput(Unit) { detectTapGestures(onTap = { }) },
                shape = RoundedCornerShape(if (miuix) 28.dp else 30.dp),
                color = if (glass) {
                    MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.92f)
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHigh
                },
                contentColor = MaterialTheme.colorScheme.onSurface,
                tonalElevation = if (miuix) 0.dp else 6.dp,
            ) {
                Column(Modifier.padding(24.dp)) {
                    Text(
                        title,
                        style = PetalText.dialogTitle,
                        modifier = Modifier.fillMaxWidth(),
                        textAlign = if (miuix) androidx.compose.ui.text.style.TextAlign.Center else null,
                    )
                    Spacer(Modifier.height(14.dp))
                    // Only this part scrolls; the title above and the buttons below stay in view.
                    Column(
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .verticalScroll(rememberScrollState()),
                    ) {
                        content()
                    }
                    Spacer(Modifier.height(20.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (dismissText != null) {
                            FilledTonalOrTextButton(
                                miuix = miuix,
                                onClick = onDismissRequest,
                                modifier = if (miuix) Modifier.weight(1f) else Modifier,
                            ) {
                                Text(dismissText, style = PetalText.button)
                            }
                        }
                        if (miuix && dismissText != null && onConfirm != null) Spacer(Modifier.width(12.dp))
                        if (onConfirm != null) {
                            Button(
                                modifier = if (miuix) Modifier.weight(1f) else Modifier,
                                onClick = {
                                    app.spectra.tweaker.utils.SpectraSounds.play(app.spectra.tweaker.utils.Sfx.CONFIRM)
                                    onConfirm()
                                },
                                shape = ExpressiveButtonShape,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary,
                                ),
                            ) {
                                Text(confirmText, style = PetalText.button)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FilledTonalOrTextButton(
    miuix: Boolean,
    onClick: () -> Unit,
    modifier: Modifier,
    content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit,
) {
    if (miuix) {
        app.spectra.tweaker.ui.kit.FilledTonalButton(onClick = onClick, modifier = modifier, content = content)
    } else {
        app.spectra.tweaker.ui.kit.TextButton(onClick = onClick, modifier = modifier, content = content)
    }
}

@Composable
fun SpectraSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String = "Search…",
    modifier: Modifier = Modifier,
    autoFocus: Boolean = false,
) {
    val focusRequester = androidx.compose.runtime.remember { androidx.compose.ui.focus.FocusRequester() }
    if (autoFocus) {
        androidx.compose.runtime.LaunchedEffect(Unit) {
            runCatching { focusRequester.requestFocus() }
        }
    }
    if (app.spectra.tweaker.ui.kit.isMiuix()) {
        top.yukonga.miuix.kmp.basic.InputField(
            query = query,
            onQueryChange = onQueryChange,
            onSearch = {},
            expanded = false,
            onExpandedChange = {},
            modifier = modifier.fillMaxWidth().focusRequester(focusRequester),
            label = placeholder,
        )
        return
    }
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = modifier.fillMaxWidth().focusRequester(focusRequester),
        placeholder = {
            Text(placeholder, style = PetalText.rowSubtitle, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
        },
        leadingIcon = {
            Icon(SpectraIcons.Search, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        },
        trailingIcon = {
            if (query.isNotEmpty()) {
                IconButton(onClick = { onQueryChange("") }) {
                    Icon(SpectraIcons.Close, contentDescription = "Clear")
                }
            }
        },
        singleLine = true,
        shape = RoundedCornerShape(50),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.72f),
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.72f),
            focusedBorderColor = Color.Transparent,
            unfocusedBorderColor = Color.Transparent,
        ),
    )
}

@Composable
fun SpectraContainedLoadingIndicator(modifier: Modifier = Modifier) {
    if (app.spectra.tweaker.ui.kit.isMiuix()) {
        top.yukonga.miuix.kmp.basic.InfiniteProgressIndicator(modifier = modifier, color = MaterialTheme.colorScheme.primary)
    } else {
        ContainedLoadingIndicator(modifier = modifier)
    }
}

@Composable
fun PetalLoadingIndicator(modifier: Modifier = Modifier) {
    if (app.spectra.tweaker.ui.kit.isMiuix()) {
        top.yukonga.miuix.kmp.basic.InfiniteProgressIndicator(modifier = modifier, color = MaterialTheme.colorScheme.primary)
    } else {
        LoadingIndicator(modifier = modifier)
    }
}

@Composable
fun PetalSkeletonGroup(
    rowCount: Int = 5,
    modifier: Modifier = Modifier,
) {
    val transition = androidx.compose.animation.core.rememberInfiniteTransition(label = "PetalSkeleton")
    val alpha by transition.animateFloat(
        initialValue = 0.45f,
        targetValue = 0.9f,
        animationSpec = androidx.compose.animation.core.infiniteRepeatable(
            animation = androidx.compose.animation.core.tween(850),
            repeatMode = androidx.compose.animation.core.RepeatMode.Reverse,
        ),
        label = "PetalSkeletonAlpha",
    )
    val baseColor = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = alpha)
    PetalGroup(rowCount = rowCount, modifier = modifier) { _, pos ->
        PetalGroupContainerCard(position = pos) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Box(
                    Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(baseColor),
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        Modifier
                            .fillMaxWidth(0.55f)
                            .height(14.dp)
                            .clip(RoundedCornerShape(7.dp))
                            .background(baseColor),
                    )
                    Box(
                        Modifier
                            .fillMaxWidth(0.82f)
                            .height(10.dp)
                            .clip(RoundedCornerShape(5.dp))
                            .background(baseColor),
                    )
                }
            }
        }
    }
}

@Composable
fun SpectraColorPickerDialog(
    initialHex: String,
    onDismiss: () -> Unit,
    onColorSelected: (String) -> Unit,
) {
    val controller = rememberColorPickerController()
    var pickedHex by remember { mutableStateOf(initialHex.ifBlank { "#6750A4" }) }
    val parsedInitial = remember(initialHex) {
        try {
            Color(android.graphics.Color.parseColor(if (initialHex.startsWith("#")) initialHex else "#$initialHex"))
        } catch (_: Throwable) {
            Color(0xFF6750A4)
        }
    }

    PetalDialog(
        onDismissRequest = onDismiss,
        title = "Pick Accent Color",
        confirmText = "Apply",
        onConfirm = {
            onColorSelected(pickedHex)
            onDismiss()
        },
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (app.spectra.tweaker.ui.kit.isMiuix()) {
                val miuixColor = remember(pickedHex) {
                    try {
                        Color(android.graphics.Color.parseColor(pickedHex))
                    } catch (_: Throwable) {
                        parsedInitial
                    }
                }
                top.yukonga.miuix.kmp.basic.ColorPicker(
                    color = miuixColor,
                    onColorChanged = { c ->
                        pickedHex = String.format("#%06X", 0xFFFFFF and c.toArgb())
                    },
                    modifier = Modifier.fillMaxWidth(),
                    showPreview = true,
                )
            } else {
                HsvColorPicker(
                    modifier = Modifier.fillMaxWidth().height(210.dp),
                    controller = controller,
                    initialColor = parsedInitial,
                    onColorChanged = { env ->
                        pickedHex = String.format("#%06X", 0xFFFFFF and env.color.toArgb())
                    },
                )
                BrightnessSlider(
                    modifier = Modifier.fillMaxWidth().height(28.dp),
                    controller = controller,
                )
                AlphaSlider(
                    modifier = Modifier.fillMaxWidth().height(28.dp),
                    controller = controller,
                )
            }
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                val preview = try {
                    Color(android.graphics.Color.parseColor(pickedHex))
                } catch (_: Throwable) {
                    parsedInitial
                }
                Box(Modifier.size(34.dp).clip(CircleShape).background(preview))
                Text(pickedHex.uppercase(), style = PetalText.monoText)
            }
        }
    }
}

@Composable
fun SpectraColorPickerRow(
    label: String,
    colorHex: String,
    modifier: Modifier = Modifier,
    onColorChange: (String) -> Unit,
) {
    val presets = listOf("#FFFFFF", "#000000", "#FF5722", "#2196F3", "#4CAF50", "#FFC107", "#9C27B0", "#00BCD4")
    var showPicker by remember { mutableStateOf(false) }

    if (showPicker) {
        SpectraColorPickerDialog(
            initialHex = colorHex.ifEmpty { "#2196F3" },
            onDismiss = { showPicker = false },
            onColorSelected = { onColorChange(it) },
        )
    }

    Column(modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(label, style = PetalText.rowTitle)
            PetalTonalButton(
                onClick = { showPicker = true },
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
            ) {
                Icon(SpectraIcons.Colorize, null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.size(6.dp))
                Text("Full Picker", style = PetalText.badge)
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            presets.forEach { hex ->
                val color = try {
                    Color(android.graphics.Color.parseColor(hex))
                } catch (_: Exception) {
                    MaterialTheme.colorScheme.surface
                }
                val isSelected = colorHex.equals(hex, ignoreCase = true)
                Surface(
                    shape = CircleShape,
                    color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .clickable { onColorChange(hex) },
                ) {
                    Box(
                        Modifier
                            .padding(if (isSelected) 4.dp else 2.dp)
                            .clip(CircleShape)
                            .background(color),
                    )
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val current = try {
                Color(android.graphics.Color.parseColor(colorHex.ifEmpty { "#2196F3" }))
            } catch (_: Exception) {
                MaterialTheme.colorScheme.primary
            }
            Box(
                Modifier
                    .size(18.dp)
                    .clip(CircleShape)
                    .background(current),
            )
            Text(colorHex.ifEmpty { "Default" }.uppercase(), style = PetalText.monoText)
        }
    }
}

// Official Material 3 Expressive PullToRefreshBox with morphing LoadingIndicator.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SpectraPullToRefreshBox(
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable androidx.compose.foundation.layout.BoxScope.() -> Unit,
) {
    if (app.spectra.tweaker.ui.kit.isMiuix()) {
        top.yukonga.miuix.kmp.basic.PullToRefresh(
            isRefreshing = isRefreshing,
            onRefresh = {
                app.spectra.tweaker.utils.SpectraSounds.play(app.spectra.tweaker.utils.Sfx.REFRESH)
                onRefresh()
            },
            modifier = modifier,
            color = MaterialTheme.colorScheme.primary,
        ) {
            Box(modifier = Modifier.fillMaxSize(), content = content)
        }
        return
    }
    val state = rememberPullToRefreshState()
    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = {
            app.spectra.tweaker.utils.SpectraSounds.play(app.spectra.tweaker.utils.Sfx.REFRESH)
            onRefresh()
        },
        modifier = modifier,
        state = state,
        indicator = {
            PullToRefreshDefaults.LoadingIndicator(
                state = state,
                isRefreshing = isRefreshing,
                modifier = Modifier.align(Alignment.TopCenter),
            )
        },
        content = content,
    )
}

/**
 * Reusable Material 3 1.5.0 tooltip wrapper with a caret.
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@androidx.compose.runtime.Composable
fun PetalTooltipBox(
    tooltipText: String,
    modifier: androidx.compose.ui.Modifier = androidx.compose.ui.Modifier,
    content: @androidx.compose.runtime.Composable () -> Unit,
) {
    if (app.spectra.tweaker.ui.kit.isMiuix()) {
        top.yukonga.miuix.kmp.basic.TooltipBox(
            text = tooltipText,
            modifier = modifier,
            positioning = top.yukonga.miuix.kmp.basic.TooltipAnchorPosition.Above,
            content = content,
        )
        return
    }
    val state = androidx.compose.material3.rememberTooltipState()
    androidx.compose.material3.TooltipBox(
        positionProvider = androidx.compose.material3.TooltipDefaults.rememberTooltipPositionProvider(
            androidx.compose.material3.TooltipAnchorPosition.Above,
        ),
        tooltip = {
            androidx.compose.material3.Surface(
                shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp),
                color = androidx.compose.material3.MaterialTheme.colorScheme.inverseSurface,
            ) {
                androidx.compose.material3.Text(
                    text = tooltipText,
                    color = androidx.compose.material3.MaterialTheme.colorScheme.inverseOnSurface,
                    modifier = androidx.compose.ui.Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }
        },
        state = state,
        modifier = modifier,
        content = content,
    )
}
