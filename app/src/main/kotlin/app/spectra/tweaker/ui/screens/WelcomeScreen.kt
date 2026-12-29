// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.screens
import app.spectra.tweaker.R
import androidx.compose.ui.res.stringResource
import app.spectra.tweaker.ui.m3e.rememberWinterSpectrum
import app.spectra.tweaker.ui.m3e.SpectraIcons

import app.spectra.tweaker.utils.SpectraSounds
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import android.os.Build
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import app.spectra.tweaker.ui.kit.TextButton
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import app.spectra.tweaker.data.AppPreferences
import app.spectra.tweaker.ui.m3e.ExpressiveButtonGroup
import app.spectra.tweaker.ui.m3e.ExpressiveSegmentItem
import app.spectra.tweaker.ui.m3e.FontAxes
import app.spectra.tweaker.ui.m3e.PetalSettingsToggleRow
import app.spectra.tweaker.ui.m3e.VariableFontFactory
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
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
import app.spectra.tweaker.ui.m3e.PetalPageBackground
import app.spectra.tweaker.ui.m3e.PetalText
import app.spectra.tweaker.ui.m3e.PetalTonalButton
import app.spectra.tweaker.ui.m3e.rememberReduceMotion
import app.spectra.tweaker.utils.PermissionManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * First-run introduction (Hello, Make it yours, Set up), or the changelog shown once after an update.
 * It always uses Google Sans Flex, wide and heavy for headings like the Spectra website.
 */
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
    val pager = rememberPagerState { PAGE_COUNT }
    val page = pager.currentPage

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

    fun goTo(target: Int) {
        scope.launch { pager.animateScrollToPage(target) }
    }

    BackHandler { if (!isUpdate && page > 0) goTo(page - 1) else dismiss() }

    WelcomeType {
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
                if (isUpdate) {
                    UpdateNotes(notes, Modifier.weight(1f))
                } else {
                    Row(
                        Modifier.widthIn(max = 600.dp).fillMaxWidth().padding(horizontal = 24.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        PageDots(page)
                        Spacer(Modifier.weight(1f))
                        TextButton(onClick = ::dismiss) { Text(stringResource(R.string.welcome_skip), style = PetalText.button) }
                    }
                    HorizontalPager(state = pager, modifier = Modifier.weight(1f).widthIn(max = 600.dp)) { index ->
                        // Every page scrolls, so large text and small screens never cut anything off.
                        Column(
                            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            when (index) {
                                0 -> HelloPage()
                                1 -> ChoicesPage()
                                else -> SetupPage(onAdb = { showAdbDialog = true })
                            }
                        }
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth().padding(horizontal = 24.dp, vertical = 16.dp),
                ) {
                    if (!isUpdate && page > 0) {
                        PetalTonalButton(onClick = { goTo(page - 1) }, modifier = Modifier.heightIn(min = 56.dp)) {
                            Text(stringResource(R.string.welcome_back), style = PetalText.button)
                        }
                    }
                    PetalButton(
                        onClick = { if (isUpdate || page == PAGE_COUNT - 1) dismiss() else goTo(page + 1) },
                        modifier = Modifier.weight(1f).heightIn(min = 56.dp),
                    ) {
                        Text(
                            when {
                                isUpdate -> stringResource(R.string.welcome_continue)
                                page == PAGE_COUNT - 1 -> stringResource(R.string.welcome_get_started)
                                else -> stringResource(R.string.action_next)
                            },
                            style = PetalText.button,
                        )
                    }
                }
            }
        }

        if (showAdbDialog) {
            AdbPermissionsDialog(onDismiss = { showAdbDialog = false })
        }
    }
}

private const val PAGE_COUNT = 3

private val DisplayFamily by lazy {
    VariableFontFactory.flexFamily(FontAxes(weight = 900f, width = 130f, opsz = 72f), 72f)
}
private val BodyFamily by lazy {
    VariableFontFactory.flexFamily(FontAxes(weight = 450f, width = 100f, opsz = 16f), 16f)
}

/** Forces the welcome type on top of the current theme, whatever app font is picked. */
@Composable
private fun WelcomeType(content: @Composable () -> Unit) {
    val base = MaterialTheme.typography
    fun TextStyle.body() = copy(fontFamily = BodyFamily)
    fun TextStyle.display() = copy(fontFamily = DisplayFamily, fontWeight = FontWeight.Black)
    MaterialTheme(
        colorScheme = MaterialTheme.colorScheme,
        shapes = MaterialTheme.shapes,
        typography = base.copy(
            displayLarge = base.displayLarge.display(),
            displayMedium = base.displayMedium.display(),
            displaySmall = base.displaySmall.display(),
            headlineLarge = base.headlineLarge.display(),
            headlineMedium = base.headlineMedium.display(),
            headlineSmall = base.headlineSmall.display(),
            titleLarge = base.titleLarge.body(),
            titleMedium = base.titleMedium.body(),
            titleSmall = base.titleSmall.body(),
            bodyLarge = base.bodyLarge.body(),
            bodyMedium = base.bodyMedium.body(),
            bodySmall = base.bodySmall.body(),
            labelLarge = base.labelLarge.body(),
            labelMedium = base.labelMedium.body(),
            labelSmall = base.labelSmall.body(),
        ),
        content = content,
    )
}

@Composable
private fun PageHeading(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.headlineLarge,
        color = MaterialTheme.colorScheme.onBackground,
        textAlign = TextAlign.Center,
        modifier = Modifier.padding(bottom = 16.dp),
    )
}

@Composable
private fun PageDots(page: Int) {
    val pageLabel = stringResource(R.string.welcome_page, page + 1, PAGE_COUNT)
    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.semantics { contentDescription = pageLabel },
    ) {
        repeat(PAGE_COUNT) { i ->
            val width by animateDpAsState(if (i == page) 28.dp else 8.dp, label = "dotWidth")
            Box(
                Modifier
                    .size(width, 8.dp)
                    .clip(CircleShape)
                    .background(
                        if (i == page) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHighest,
                    ),
            )
        }
    }
}

@Composable
private fun HelloPage() {
    PrismArt(Modifier.fillMaxWidth().widthIn(max = 360.dp).aspectRatio(1f))
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        // Sized from the width, so the name always stays on one line.
        val size = with(LocalDensity.current) { (maxWidth / 5.8f).toSp() }
        Text(
            "Spectra",
            style = MaterialTheme.typography.displayLarge.copy(fontSize = size, lineHeight = size * 1.15f),
            color = MaterialTheme.colorScheme.primary,
            textAlign = TextAlign.Center,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.fillMaxWidth(),
        )
    }
    Text(
        stringResource(R.string.welcome_tagline),
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
    )
}

/** Light enters a prism from above and fans out in the theme's colors. Plays once, centered, inside its box. */
@Composable
private fun PrismArt(modifier: Modifier) {
    val reduceMotion = rememberReduceMotion()
    val progress = remember { Animatable(0f) }
    LaunchedEffect(reduceMotion) {
        if (reduceMotion) progress.snapTo(1f) else progress.animateTo(1f, tween(1100, easing = FastOutSlowInEasing))
    }
    val winter = rememberWinterSpectrum()
    val scheme = MaterialTheme.colorScheme
    val rays = listOf(
        scheme.primary,
        lerp(scheme.primary, scheme.tertiary, 0.5f),
        scheme.tertiary,
        lerp(scheme.tertiary, scheme.secondary, 0.5f),
        scheme.secondary,
    )
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val t = progress.value
        val entry = (t / 0.35f).coerceIn(0f, 1f)
        val fan = ((t - 0.35f) / 0.65f).coerceIn(0f, 1f)
        val stroke = w * 0.065f
        val origin = Offset(w * 0.5f, h * 0.48f)
        drawLine(scheme.onBackground, Offset(w * 0.5f, h * 0.04f), Offset(w * 0.5f, h * 0.04f + h * 0.22f * entry), stroke * 0.6f, StrokeCap.Round)
        if (fan > 0f) {
            rays.forEachIndexed { i, color ->
                val end = Offset(w * (0.12f + 0.19f * i), h * (if (i == 2) 0.93f else if (i % 4 == 0) 0.83f else 0.89f))
                drawLine(color, origin, origin + (end - origin) * fan, stroke, StrokeCap.Round)
            }
        }
        val prism = Path().apply {
            moveTo(w * 0.5f, h * 0.24f)
            lineTo(w * 0.73f, h * 0.62f)
            lineTo(w * 0.27f, h * 0.62f)
            close()
        }
        drawPath(prism, scheme.primaryContainer)
        drawPath(prism, scheme.primaryContainer, style = Stroke(width = stroke, join = StrokeJoin.Round))
        if (winter) {
            // Five-point star where the light enters.
            val star = Path().apply {
                repeat(10) { i ->
                    val r = w * if (i % 2 == 0) 0.055f else 0.024f
                    val a = Math.PI * i / 5 - Math.PI / 2
                    val x = w * 0.5f + (kotlin.math.cos(a) * r).toFloat()
                    val y = h * 0.055f + (kotlin.math.sin(a) * r).toFloat()
                    if (i == 0) moveTo(x, y) else lineTo(x, y)
                }
                close()
            }
            drawPath(star, scheme.primary)
        }
    }
}

@Composable
private fun ChoicesPage() {
    val scope = rememberCoroutineScope()
    val bento by remember { AppPreferences.get(AppPreferences.HOME_BENTO_BETA, false) }.collectAsState(false)
    val bentoColors by remember { AppPreferences.get(AppPreferences.BENTO_COLOR_STYLE, "theme") }.collectAsState("theme")
    val themeMode by remember { AppPreferences.get(AppPreferences.DARK_THEME, 0) }.collectAsState(0)
    val dynamicColor by remember { AppPreferences.get(AppPreferences.DYNAMIC_COLOR, true) }.collectAsState(true)

    PageHeading(stringResource(R.string.welcome_make_yours))
    Text(stringResource(R.string.language_title), style = PetalText.sectionHeader)
    app.spectra.tweaker.ui.m3e.SpectraLanguagePicker()
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(stringResource(R.string.welcome_home_layout), style = PetalText.sectionHeader)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            LayoutChoice(stringResource(R.string.welcome_list), isBento = false, selected = !bento, Modifier.weight(1f)) {
                scope.launch { AppPreferences.set(AppPreferences.HOME_BENTO_BETA, false) }
            }
            LayoutChoice(stringResource(R.string.welcome_bento), isBento = true, selected = bento, Modifier.weight(1f)) {
                scope.launch { AppPreferences.set(AppPreferences.HOME_BENTO_BETA, true) }
            }
        }
        if (bento) {
            Text(stringResource(R.string.welcome_bento_colors), style = PetalText.sectionHeader)
            ExpressiveButtonGroup(
                items = listOf(ExpressiveSegmentItem("theme", stringResource(R.string.welcome_theme)), ExpressiveSegmentItem("soft", stringResource(R.string.welcome_soft))),
                selectedId = bentoColors,
                onItemSelected = { id -> scope.launch { AppPreferences.set(AppPreferences.BENTO_COLOR_STYLE, id) } },
            )
        }
        Text(stringResource(R.string.welcome_theme), style = PetalText.sectionHeader)
        ExpressiveButtonGroup(
            items = listOf(
                ExpressiveSegmentItem("0", stringResource(R.string.language_system)),
                ExpressiveSegmentItem("1", stringResource(R.string.welcome_light)),
                ExpressiveSegmentItem("2", stringResource(R.string.welcome_dark)),
            ),
            selectedId = themeMode.coerceIn(0, 2).toString(),
            onItemSelected = { id -> scope.launch { AppPreferences.set(AppPreferences.DARK_THEME, id.toInt()) } },
        )
        // Wallpaper colors need Android 12.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            PetalSettingsToggleRow(
                title = stringResource(R.string.welcome_wallpaper),
                subtitle = stringResource(R.string.welcome_match),
                icon = SpectraIcons.Palette,
                checked = dynamicColor,
                onCheckedChange = { scope.launch { AppPreferences.set(AppPreferences.DYNAMIC_COLOR, it) } },
            )
        }
        Text(
            stringResource(R.string.welcome_later),
            style = PetalText.rowSubtitle,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/** A small drawing of the two home layouts. */
@Composable
private fun LayoutChoice(label: String, isBento: Boolean, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier
            .clip(RoundedCornerShape(24.dp))
            .background(if (selected) scheme.primaryContainer else scheme.surfaceContainer)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        val block = scheme.primary.copy(alpha = 0.55f)
        Canvas(Modifier.fillMaxWidth().aspectRatio(0.9f)) {
            val gap = size.width * 0.04f
            val half = (size.width - gap) / 2f
            fun tile(x: Float, y: Float, w: Float, h: Float) =
                drawRoundRect(block, Offset(x, y), Size(w, h), CornerRadius(gap * 2f))
            if (isBento) {
                val row = (size.height - 3 * gap) / 4f
                tile(0f, 0f, size.width, row)
                tile(0f, row + gap, half, 2 * row + gap)
                tile(half + gap, row + gap, half, row)
                tile(half + gap, 2 * (row + gap), half, row)
                tile(0f, 3 * (row + gap), half, row)
                tile(half + gap, 3 * (row + gap), half, row)
            } else {
                val row = (size.height - 5 * gap) / 6f
                repeat(6) { tile(0f, it * (row + gap), size.width, row) }
            }
        }
        Text(label, style = PetalText.chip, textAlign = TextAlign.Center)
    }
}

@Composable
private fun SetupPage(onAdb: () -> Unit) {
    val context = LocalContext.current
    var accessibility by remember { mutableStateOf(false) }
    var overlay by remember { mutableStateOf(false) }
    var shizuku by remember { mutableStateOf(false) }
    // Grants happen in system screens and dialogs, so keep checking while this page is shown.
    LaunchedEffect(Unit) {
        while (true) {
            accessibility = PermissionManager.isAccessibilityEnabled(context)
            overlay = PermissionManager.hasOverlayPermission(context)
            shizuku = PermissionManager.isShizukuGranted()
            delay(1000)
        }
    }

    PageHeading(stringResource(R.string.welcome_almost))
    Text(
        stringResource(R.string.welcome_optional),
        style = PetalText.rowSubtitle,
        textAlign = TextAlign.Center,
        modifier = Modifier.padding(bottom = 16.dp),
    )
    PetalGroup(rowCount = 3) { index, position ->
        val granted = when (index) {
            0 -> accessibility
            1 -> overlay
            else -> shizuku
        }
        val (icon, title, subtitle) = when (index) {
            0 -> Triple(SpectraIcons.TouchApp, stringResource(R.string.welcome_accessibility), stringResource(R.string.welcome_accessibility_desc))
            1 -> Triple(SpectraIcons.Tune, stringResource(R.string.welcome_overlay), stringResource(R.string.welcome_overlay_desc))
            else -> Triple(SpectraIcons.Terminal, "Shizuku", stringResource(R.string.welcome_shizuku_desc))
        }
        val fix: () -> Unit = {
            runCatching {
                when (index) {
                    0 -> PermissionManager.openAccessibilitySettings(context)
                    1 -> PermissionManager.openOverlaySettings(context)
                    else -> if (PermissionManager.isShizukuRunning()) {
                        PermissionManager.requestShizukuPermission(context)
                    } else {
                        SpectraSounds.toastText(context, context.getString(R.string.welcome_start_shizuku), Toast.LENGTH_SHORT).show()
                    }
                }
            }
            Unit
        }
        PetalGroupRow(
            icon = icon,
            title = title,
            subtitle = if (granted) stringResource(R.string.welcome_granted) else subtitle,
            position = position,
            onClick = { if (!granted) fix() },
            trailing = {
                if (granted) {
                    Icon(SpectraIcons.Check, contentDescription = stringResource(R.string.welcome_granted), tint = MaterialTheme.colorScheme.primary)
                } else {
                    PetalTonalButton(onClick = fix) { Text(stringResource(R.string.welcome_fix), style = PetalText.button) }
                }
            },
        )
    }
    TextButton(onClick = onAdb) { Text(stringResource(R.string.welcome_adb), style = PetalText.button) }
}

@Composable
private fun UpdateNotes(notes: List<ReleaseNote>, modifier: Modifier) {
    val scope = rememberCoroutineScope()
    val bento by remember { AppPreferences.get(AppPreferences.HOME_BENTO_BETA, false) }.collectAsState(true)
    var tried by rememberSaveable { mutableStateOf(false) }
    LazyColumn(
        modifier = modifier.widthIn(max = 600.dp).fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        item(key = "title") {
            StaggeredItem(1) { PageHeading(stringResource(R.string.welcome_whats_new, BuildConfig.VERSION_NAME)) }
        }
        notes.firstOrNull()?.name?.let { updateName ->
            item(key = "chip") { StaggeredItem(2) { UpdateNameChip(updateName) } }
        }
        // Existing users never see the first-run pages, so offer the new home here.
        if (!bento || tried) {
            item(key = "bento") {
                PetalSettingsToggleRow(
                    title = stringResource(R.string.welcome_try_bento),
                    subtitle = stringResource(R.string.welcome_try_bento_desc),
                    icon = SpectraIcons.Dashboard,
                    checked = bento,
                    onCheckedChange = {
                        tried = true
                        scope.launch { AppPreferences.set(AppPreferences.HOME_BENTO_BETA, it) }
                    },
                )
            }
        }
        itemsIndexed(notes, key = { _, note -> note.version }) { index, note ->
            StaggeredItem(index + 3) { VersionCard(note) }
        }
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
            Modifier.clickable(onClickLabel = if (expanded) stringResource(R.string.welcome_collapse) else stringResource(R.string.welcome_expand), onClick = onToggle)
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
private fun AdbPermissionsDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val command = remember(context.packageName) {
        PermissionManager.buildGrantAllAdbCommand(context.packageName)
    }
    PetalDialog(
        onDismissRequest = onDismiss,
        title = stringResource(R.string.welcome_adb_title),
        confirmText = stringResource(R.string.welcome_copy),
        onConfirm = {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            clipboard.setPrimaryClip(ClipData.newPlainText("Spectra ADB Permissions", command))
            SpectraSounds.toastText(context, context.getString(R.string.welcome_copied), Toast.LENGTH_SHORT).show()
            onDismiss()
        },
        dismissText = stringResource(R.string.welcome_close),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                stringResource(R.string.welcome_adb_body),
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
