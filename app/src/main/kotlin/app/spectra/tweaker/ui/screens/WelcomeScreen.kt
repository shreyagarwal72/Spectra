// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.screens
import app.spectra.tweaker.R
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.semantics.role
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asComposePath
import androidx.graphics.shapes.Morph
import androidx.graphics.shapes.toPath
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.animation.core.spring
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.material3.MaterialShapes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.height
import androidx.compose.ui.draw.clipToBounds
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.TextButton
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
import app.spectra.tweaker.ui.m3e.TrText as Text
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
    onLeaving: () -> Unit,
    onFinished: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val exit = remember { Animatable(0f) }
    val noMotion = rememberReduceMotion()
    var exiting by remember { mutableStateOf(false) }
    var showAdbDialog by rememberSaveable { mutableStateOf(false) }
    var page by rememberSaveable { mutableStateOf(0) }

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
        // Home has to be composed underneath before the hole opens.
        onLeaving()
        scope.launch {
            if (!noMotion) exit.animateTo(1f, tween(560, easing = FastOutSlowInEasing))
            onFinished()
        }
    }

    fun goTo(target: Int) {
        page = target
    }

    // Greeting intro: runs once, before the first page. Back from page two does not replay it.
    var introDone by rememberSaveable { mutableStateOf(isUpdate) }
    val intro = remember { Animatable(if (introDone) 1f else 0f) }
    val greetings = remember {
        val last = app.spectra.tweaker.ui.m3e.SpectraLanguage.greetingFor(
            app.spectra.tweaker.ui.m3e.SpectraLanguage.current(context),
        )
        listOf("Hello", "Hola", "Bonjour", "Ciao", "こんにちは", last).distinct()
    }
    var greeting by remember { mutableStateOf(if (introDone) greetings.lastIndex else 0) }
    var skipIntro by remember { mutableStateOf(false) }
    LaunchedEffect(noMotion, skipIntro) {
        if (introDone || noMotion || skipIntro) {
            greeting = greetings.lastIndex
            if (noMotion) intro.snapTo(1f) else intro.animateTo(1f, spring(dampingRatio = 0.82f, stiffness = 300f))
        } else {
            while (greeting < greetings.lastIndex) {
                delay(330)
                greeting++
            }
            delay(330)
            intro.animateTo(1f, spring(dampingRatio = 0.82f, stiffness = 220f))
        }
        introDone = true
    }
    val restore = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            val result = runCatching {
                val text = withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty()
                }
                restoreSettings(text)
            }
            val message = if (result.isSuccess) R.string.welcome_restored else R.string.welcome_restore_failed
            SpectraSounds.toastText(context, context.getString(message), Toast.LENGTH_SHORT).show()
        }
    }

    BackHandler { if (!isUpdate && page > 0) goTo(page - 1) else dismiss() }

    WelcomeType {
        Box(
            Modifier
                .fillMaxSize()
                .drawWithContent {
                    if (exit.value == 0f) {
                        drawContent()
                    } else {
                        // A growing circle cut out of this screen shows Home through it.
                        val centre = Offset(size.width / 2f, size.height * 0.92f)
                        val radius = exit.value * kotlin.math.hypot(size.width, size.height)
                        val hole = Path().apply { addOval(androidx.compose.ui.geometry.Rect(centre, radius)) }
                        clipPath(hole, ClipOp.Difference) { this@drawWithContent.drawContent() }
                    }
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
                    val pageLabel = stringResource(R.string.welcome_page, page + 1, PAGE_COUNT)
                    Column(
                        Modifier.widthIn(max = 600.dp).fillMaxWidth().padding(horizontal = 24.dp)
                            .graphicsLayer { alpha = intro.value.coerceIn(0f, 1f) },
                    ) {
                        SegmentedProgress(
                            count = PAGE_COUNT,
                            filled = page + 1,
                            modifier = Modifier.padding(top = 12.dp).semantics { contentDescription = pageLabel },
                        )
                        // The height is kept on the last page so the content does not jump.
                        Box(Modifier.fillMaxWidth().height(48.dp), contentAlignment = Alignment.CenterEnd) {
                            if (page < PAGE_COUNT - 1) {
                                TextButton(onClick = ::dismiss) { Text(stringResource(R.string.welcome_skip), style = PetalText.button) }
                            }
                        }
                    }
                    AnimatedContent(
                        targetState = page,
                        transitionSpec = {
                            // Forward grows out of the button; back shrinks into it.
                            val origin = TransformOrigin(0.5f, 1f)
                            val move = spring<Float>(dampingRatio = 0.85f, stiffness = 380f)
                            val transform = if (noMotion) {
                                fadeIn() togetherWith fadeOut()
                            } else if (targetState > initialState) {
                                (scaleIn(move, 0.2f, origin) + fadeIn()) togetherWith fadeOut()
                            } else {
                                fadeIn() togetherWith (scaleOut(move, 0.2f, origin) + fadeOut())
                            }
                            transform.targetContentZIndex = targetState.toFloat()
                            transform
                        },
                        modifier = Modifier.weight(1f).widthIn(max = 600.dp),
                        label = "page",
                    ) { index ->
                        // Every page scrolls, so large text and small screens never cut anything off.
                        Column(
                            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            StaggeredItem(1) {
                            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                            when (index) {
                                0 -> HelloPage(greetings[greeting], greeting, { intro.value }, introDone)
                                1 -> ChoicesPage()
                                2 -> SetupPage(onAdb = { showAdbDialog = true })
                                else -> DonePage(onFix = { goTo(2) })
                            }
                            }
                            }
                        }
                    }
                }

                // Connected pair: the quiet action on the left, the main one on the right.
                Row(
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth().padding(horizontal = 24.dp, vertical = 16.dp)
                        .graphicsLayer {
                            alpha = intro.value.coerceIn(0f, 1f)
                            translationY = (1f - intro.value) * 48.dp.toPx()
                        },
                ) {
                    val press = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                    val pressed by press.collectIsPressedAsState()
                    val outer by animateDpAsState(if (pressed && !noMotion) 12.dp else 28.dp, spring(dampingRatio = 0.6f), label = "squish")
                    if (!isUpdate) {
                        androidx.compose.material3.FilledTonalButton(
                            onClick = { if (page == 0) restore.launch(arrayOf("application/json", "*/*")) else goTo(page - 1) },
                            shape = RoundedCornerShape(28.dp, 8.dp, 8.dp, 28.dp),
                            modifier = Modifier.weight(1f).heightIn(min = 56.dp),
                        ) {
                            Text(
                                stringResource(if (page == 0) R.string.welcome_restore else R.string.welcome_back),
                                style = PetalText.button,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                    androidx.compose.material3.Button(
                        interactionSource = press,
                        onClick = { if (isUpdate || page == PAGE_COUNT - 1) dismiss() else goTo(page + 1) },
                        shape = if (isUpdate) RoundedCornerShape(outer) else RoundedCornerShape(8.dp, outer, outer, 8.dp),
                        modifier = Modifier.weight(1.7f).heightIn(min = 56.dp),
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
            // Until the greeting has landed, a tap anywhere skips it.
            if (!introDone) {
                Box(
                    Modifier.fillMaxSize().clickable(
                        interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                        indication = null,
                    ) { skipIntro = true },
                )
            }
        }

        if (showAdbDialog) {
            AdbPermissionsDialog(onDismiss = { showAdbDialog = false })
        }
    }
}

private const val PAGE_COUNT = 4
private const val SHIZUKU_PACKAGE = "moe.shizuku.privileged.api"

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
private fun HelloPage(greeting: String, greetingIndex: Int, intro: () -> Float, introDone: Boolean) {
    val still = rememberReduceMotion()
    val angle = remember { Animatable(0f) }
    LaunchedEffect(still) {
        if (!still) angle.animateTo(360f, infiniteRepeatable(tween(24000, easing = LinearEasing)))
    }
    val appear = Modifier.graphicsLayer {
        alpha = intro().coerceIn(0f, 1f)
        translationY = (1f - intro()) * 48.dp.toPx()
    }
    Box(Modifier.fillMaxWidth().widthIn(max = 280.dp).aspectRatio(1f).then(appear), contentAlignment = Alignment.Center) {
        MorphingBackdrop(still, Modifier.fillMaxSize().graphicsLayer { rotationZ = angle.value })
        PrismArt(Modifier.fillMaxSize(0.78f), play = introDone || intro() > 0.5f)
    }
    TravellingGreeting(greeting, greetingIndex, intro)
    BoxWithConstraints(Modifier.fillMaxWidth().then(appear)) {
        // Sized from the width, so the name always stays on one line.
        val size = with(LocalDensity.current) { (maxWidth / 10f).toSp() }
        Text(
            stringResource(R.string.welcome_meet),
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
        modifier = appear,
    )
    Column(appear.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(stringResource(R.string.language_title), style = PetalText.sectionHeader, modifier = Modifier.padding(top = 20.dp, bottom = 8.dp))
        SegmentedLanguage()
    }
}

/** Starts large in the middle of the screen, then shrinks into its place above the title. */
@Composable
private fun TravellingGreeting(word: String, index: Int, intro: () -> Float) {
    val screenCentre = androidx.compose.ui.platform.LocalWindowInfo.current.containerSize.height / 2f
    var slotCentre by remember { mutableStateOf(0f) }
    Box(
        Modifier.fillMaxWidth().height(40.dp).onGloballyPositioned { slotCentre = it.positionInRoot().y + it.size.height / 2f },
        contentAlignment = Alignment.Center,
    ) {
        AnimatedContent(
            targetState = index to word,
            transitionSpec = { (slideInVertically(tween(160)) { it } + fadeIn(tween(160))) togetherWith (slideOutVertically(tween(160)) { -it } + fadeOut(tween(120))) },
            contentAlignment = Alignment.Center,
            modifier = Modifier.graphicsLayer {
                val rest = 1f - intro()
                if (slotCentre > 0f) translationY = (screenCentre - slotCentre) * rest
                scaleX = 1f + 1.6f * rest
                scaleY = 1f + 1.6f * rest
            },
            label = "greeting",
        ) { (_, text) ->
            Text(
                text,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.tertiary,
                textAlign = TextAlign.Center,
                maxLines = 1,
                modifier = Modifier.fillMaxWidth(0.38f),
                softWrap = false,
            )
        }
    }
}

/** Language quick picks + searchable M3E sheet for all 24 languages. */
@Composable
private fun SegmentedLanguage() {
    val context = LocalContext.current
    val selected = app.spectra.tweaker.ui.m3e.SpectraLanguage.current(context)
    var showSheet by remember { mutableStateOf(false) }
    val options = listOf(
        "" to stringResource(R.string.language_system),
        "en" to "English",
        "hi" to "हिन्दी",
        "hi-Latn" to "Hinglish",
        "es" to "Español",
        "pt-BR" to "Português (Brasil)",
    )
    val selectedOption = app.spectra.tweaker.ui.m3e.SpectraLanguage.optionFor(selected)
    val selectedOutsideQuick = options.none { it.first == selected }
    val rows = options.chunked(2)
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        rows.forEachIndexed { row, pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                pair.forEachIndexed { column, (tag, name) ->
                    fun corner(r: Int, c: Int) = if (row == r && column == c) 28.dp else 8.dp
                    val last = rows.lastIndex
                    androidx.compose.material3.ToggleButton(
                        checked = selected == tag,
                        onCheckedChange = { app.spectra.tweaker.ui.m3e.SpectraLanguage.set(context, tag) },
                        shapes = androidx.compose.material3.ToggleButtonShapes(
                            shape = RoundedCornerShape(corner(0, 0), corner(0, 1), corner(last, pair.lastIndex), corner(last, 0)),
                            pressedShape = RoundedCornerShape(12.dp),
                            checkedShape = CircleShape,
                        ),
                        modifier = Modifier.weight(1f).heightIn(min = 56.dp).semantics { role = Role.RadioButton },
                    ) {
                        if (selected == tag) {
                            Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.padding(end = 6.dp).size(18.dp))
                        }
                        Text(name, style = PetalText.button, maxLines = 1)
                    }
                }
            }
        }
        androidx.compose.material3.Surface(
            onClick = { showSheet = true },
            shape = CircleShape,
            color = if (selectedOutsideQuick) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.surfaceContainerHigh
            },
            modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 13.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = if (selectedOutsideQuick) {
                        "${selectedOption.nativeName} · ${selectedOption.englishName}"
                    } else {
                        "More languages"
                    },
                    style = PetalText.button,
                    color = if (selectedOutsideQuick) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    maxLines = 1,
                )
                androidx.compose.material3.Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                ) {
                    Text(
                        text = "${app.spectra.tweaker.ui.m3e.SpectraLanguage.all.size - 1} available",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }
        }
    }
    if (showSheet) {
        app.spectra.tweaker.ui.m3e.SpectraLanguageSheet(
            selectedTag = selected,
            onDismiss = { showSheet = false },
            onSelect = { tag ->
                showSheet = false
                app.spectra.tweaker.ui.m3e.SpectraLanguage.set(context, tag)
            },
        )
    }
}

/** One segment per step. */
@Composable
private fun SegmentedProgress(count: Int, filled: Int, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        repeat(count) { i ->
            val color by androidx.compose.animation.animateColorAsState(
                if (i < filled) scheme.primary else scheme.surfaceContainerHighest,
                label = "segment",
            )
            Box(Modifier.weight(1f).height(8.dp).clip(CircleShape).background(color))
        }
    }
}

/** Flows between M3E shapes forever. Holds the first shape when motion is reduced. */
@Composable
private fun MorphingBackdrop(still: Boolean, modifier: Modifier) {
    val morphs = remember {
        val shapes = listOf(MaterialShapes.Cookie9Sided, MaterialShapes.SoftBurst, MaterialShapes.Clover8Leaf)
        shapes.indices.map { Morph(shapes[it], shapes[(it + 1) % shapes.size]) }
    }
    val phase = remember { Animatable(0f) }
    LaunchedEffect(still) {
        if (still) {
            phase.snapTo(0f)
        } else {
            phase.animateTo(morphs.size.toFloat(), infiniteRepeatable(tween(2400 * morphs.size, easing = LinearEasing)))
        }
    }
    val color = MaterialTheme.colorScheme.surfaceContainerHigh
    Canvas(modifier) {
        val step = phase.value.toInt() % morphs.size
        val path = morphs[step].toPath(phase.value % 1f)
        // MaterialShapes are defined in a 1 x 1 box.
        path.transform(android.graphics.Matrix().apply { setScale(size.width, size.height) })
        drawPath(path.asComposePath(), color)
    }
}

@Composable
private fun DonePage(onFix: () -> Unit) {
    val context = LocalContext.current
    var granted by remember { mutableStateOf(listOf(false, false, false)) }
    LaunchedEffect(Unit) {
        while (true) {
            granted = listOf(
                PermissionManager.isShizukuGranted(),
                PermissionManager.isAccessibilityEnabled(context),
                PermissionManager.hasOverlayPermission(context),
            )
            delay(1000)
        }
    }
    val themeMode by remember { AppPreferences.get(AppPreferences.DARK_THEME, 0) }.collectAsState(0)
    val still = rememberReduceMotion()
    val burst = remember { Animatable(if (still) 1f else 0f) }
    LaunchedEffect(still) { burst.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = 180f)) }
    Box(Modifier.size(160.dp).graphicsLayer { scaleX = burst.value; scaleY = burst.value }, contentAlignment = Alignment.Center) {
        MorphingBackdrop(still, Modifier.fillMaxSize())
        Icon(SpectraIcons.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(64.dp))
    }
    PageHeading(stringResource(R.string.welcome_all_set))
    val theme = stringResource(
        when (themeMode) {
            1, 4 -> R.string.welcome_light
            2, 3 -> R.string.welcome_dark
            else -> R.string.language_system
        },
    )
    Text(
        stringResource(R.string.welcome_theme) + ": " + theme,
        style = PetalText.rowSubtitle,
        modifier = Modifier.padding(bottom = 12.dp),
    )
    val titles = listOf("Shizuku", stringResource(R.string.welcome_accessibility), stringResource(R.string.welcome_overlay))
    PetalGroup(rowCount = 3) { index, position ->
        PetalGroupRow(
            icon = if (granted[index]) SpectraIcons.Check else SpectraIcons.Tune,
            title = titles[index],
            subtitle = stringResource(if (granted[index]) R.string.welcome_granted else R.string.welcome_not_set),
            position = position,
            onClick = { if (!granted[index]) onFix() },
        )
    }
}

/** The launcher mark: the beam enters the prism, then three rays leave it. Plays once. */
@Composable
private fun PrismArt(modifier: Modifier, play: Boolean = true) {
    val reduceMotion = rememberReduceMotion()
    val progress = remember { Animatable(0f) }
    LaunchedEffect(reduceMotion, play) {
        if (reduceMotion) progress.snapTo(1f) else if (play) progress.animateTo(1f, tween(800, easing = FastOutSlowInEasing))
    }
    val winter = rememberWinterSpectrum()
    val scheme = MaterialTheme.colorScheme
    Canvas(modifier) {
        // Icon viewport, cropped to the mark.
        val scale = size.width / 66f
        fun pt(x: Float, y: Float) = Offset((x - 20f) * scale, (y - 52f) * scale + size.height / 2f)
        val entry = (progress.value / 0.4f).coerceIn(0f, 1f)
        val fan = ((progress.value - 0.4f) / 0.6f).coerceIn(0f, 1f)
        val width = 6f * scale
        val start = pt(23.5f, 60.5f)
        drawLine(scheme.onBackground, start, start + (pt(36f, 56.5f) - start) * entry, width, StrokeCap.Round)
        if (fan > 0f) {
            listOf(
                Triple(pt(70f, 46.5f), pt(81f, 40.5f), scheme.tertiary),
                Triple(pt(69f, 55f), pt(82f, 55f), scheme.primary),
                Triple(pt(71f, 63.5f), pt(81f, 69f), scheme.secondary),
            ).forEach { (from, to, color) -> drawLine(color, from, from + (to - from) * fan, width, StrokeCap.Round) }
        }
        val prism = Path().apply {
            val a = pt(47f, 36f)
            val b = pt(33f, 65f)
            val c = pt(61f, 65f)
            moveTo(a.x, a.y)
            lineTo(b.x, b.y)
            lineTo(c.x, c.y)
            close()
        }
        drawPath(prism, scheme.primary)
        drawPath(prism, scheme.primary, style = Stroke(width = 9f * scale, join = StrokeJoin.Round))
        if (winter) {
            // Five-point star where the light enters.
            val star = Path().apply {
                repeat(10) { i ->
                    val r = (if (i % 2 == 0) 4f else 1.8f) * scale
                    val a = Math.PI * i / 5 - Math.PI / 2
                    val x = start.x + (kotlin.math.cos(a) * r).toFloat()
                    val y = start.y + (kotlin.math.sin(a) * r).toFloat()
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
    StaggeredItem(2) { HomePreview(bento) }
    val amoled by remember { AppPreferences.get(AppPreferences.AMOLED_ENABLED, false) }.collectAsState(false)
    val haptics by remember { AppPreferences.get(AppPreferences.CUSTOM_HAPTICS_ENABLED, false) }.collectAsState(false)
    val sounds by remember { AppPreferences.get(AppPreferences.TAP_SOUND_ENABLED, false) }.collectAsState(false)
    var showMore by rememberSaveable { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(stringResource(R.string.welcome_home_layout), style = PetalText.sectionHeader)
        ExpressiveButtonGroup(
            items = listOf(
                ExpressiveSegmentItem("list", stringResource(R.string.welcome_list)),
                ExpressiveSegmentItem("grid", stringResource(R.string.welcome_bento)),
            ),
            selectedId = if (bento) "grid" else "list",
            onItemSelected = { id -> scope.launch { AppPreferences.set(AppPreferences.HOME_BENTO_BETA, id == "grid") } },
        )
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
        PetalSettingsToggleRow(
            title = stringResource(R.string.welcome_amoled),
            subtitle = stringResource(R.string.welcome_amoled_desc),
            icon = SpectraIcons.Palette,
            checked = amoled,
            onCheckedChange = { scope.launch { AppPreferences.set(AppPreferences.AMOLED_ENABLED, it) } },
        )
        TextButton(onClick = { showMore = !showMore }) {
            Text(stringResource(R.string.welcome_more), style = PetalText.button)
        }
        if (showMore) {
            val launch by remember { AppPreferences.get(AppPreferences.LAUNCH_ANIMATION_STYLE, "M3E") }.collectAsState("M3E")
            Text(stringResource(R.string.welcome_launch_animation), style = PetalText.sectionHeader)
            app.spectra.tweaker.ui.m3e.SpectraChoiceGrid(
                choices = listOf(
                    app.spectra.tweaker.ui.m3e.SpectraChoice("M3E", stringResource(R.string.welcome_launch_m3e)),
                    app.spectra.tweaker.ui.m3e.SpectraChoice("SPECTRUM", stringResource(R.string.welcome_launch_spectrum)),
                ),
                selectedId = app.spectra.tweaker.ui.launch.LaunchStyle.fromName(launch).name,
                onSelect = { scope.launch { AppPreferences.set(AppPreferences.LAUNCH_ANIMATION_STYLE, it) } },
            )
            PetalSettingsToggleRow(
                title = stringResource(R.string.welcome_haptics),
                subtitle = stringResource(R.string.welcome_haptics_desc),
                icon = SpectraIcons.TouchApp,
                checked = haptics,
                onCheckedChange = { scope.launch { AppPreferences.set(AppPreferences.CUSTOM_HAPTICS_ENABLED, it) } },
            )
            PetalSettingsToggleRow(
                title = stringResource(R.string.welcome_sounds),
                subtitle = stringResource(R.string.welcome_sounds_desc),
                icon = SpectraIcons.Tune,
                checked = sounds,
                onCheckedChange = { scope.launch { AppPreferences.set(AppPreferences.TAP_SOUND_ENABLED, it) } },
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

/** Miniature Home. It uses theme colors, so theme choices show at once. */
@Composable
private fun HomePreview(bento: Boolean) {
    val scheme = MaterialTheme.colorScheme
    Column(
        Modifier.widthIn(max = 220.dp).fillMaxWidth().padding(bottom = 16.dp)
            .clip(RoundedCornerShape(28.dp)).background(scheme.background)
            .background(scheme.surfaceContainerLow.copy(alpha = 0.5f)).padding(14.dp).animateContentSize(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text("Spectra", style = PetalText.sectionHeader, color = scheme.primary)
        val tile = Modifier.height(28.dp).clip(MaterialTheme.shapes.extraSmall)
        if (bento) {
            repeat(2) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(Modifier.weight(1f).then(tile).background(scheme.primaryContainer))
                    Box(Modifier.weight(1f).then(tile).background(scheme.secondaryContainer))
                }
            }
        } else {
            repeat(3) { Box(Modifier.fillMaxWidth().then(tile).background(scheme.surfaceContainerHighest)) }
        }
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

    var notifications by remember { mutableStateOf(PermissionManager.hasPostNotifications(context)) }
    var installed by remember { mutableStateOf(false) }
    var running by remember { mutableStateOf(false) }
    val askNotifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { notifications = it }
    LaunchedEffect(Unit) {
        while (true) {
            installed = context.packageManager.getLaunchIntentForPackage(SHIZUKU_PACKAGE) != null
            running = PermissionManager.isShizukuRunning()
            notifications = PermissionManager.hasPostNotifications(context)
            delay(1000)
        }
    }

    PageHeading(stringResource(R.string.welcome_almost))
    val grantScope = rememberCoroutineScope()
    var granting by remember { mutableStateOf(false) }
    val step = when {
        shizuku -> 3
        running -> 2
        installed -> 1
        else -> 0
    }
    PetalGroupContainerCard {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Shizuku", style = PetalText.sectionHeader)
            SegmentedProgress(count = 3, filled = step)
            Text(
                stringResource(
                    when (step) {
                        0 -> R.string.welcome_shizuku_get
                        1 -> R.string.welcome_start_shizuku
                        2 -> R.string.welcome_shizuku_desc
                        else -> R.string.welcome_granted
                    },
                ),
                style = PetalText.rowSubtitle,
            )
            if (step < 3) {
                PetalButton(
                    onClick = {
                        runCatching {
                            when (step) {
                                0 -> context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://shizuku.rikka.app/download/")))
                                1 -> context.packageManager.getLaunchIntentForPackage(SHIZUKU_PACKAGE)?.let(context::startActivity)
                                else -> PermissionManager.requestShizukuPermission(context)
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                ) {
                    Text(stringResource(R.string.welcome_fix), style = PetalText.button)
                }
            }
        }
    }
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
            else -> notifications
        }
        val (icon, title, subtitle) = when (index) {
            0 -> Triple(SpectraIcons.TouchApp, stringResource(R.string.welcome_accessibility), stringResource(R.string.welcome_accessibility_desc))
            1 -> Triple(SpectraIcons.Tune, stringResource(R.string.welcome_overlay), stringResource(R.string.welcome_overlay_desc))
            else -> Triple(SpectraIcons.Notifications, stringResource(R.string.welcome_notifications), stringResource(R.string.welcome_notifications_desc))
        }
        val fix: () -> Unit = {
            runCatching {
                when (index) {
                    0 -> PermissionManager.openAccessibilitySettings(context)
                    1 -> PermissionManager.openOverlaySettings(context)
                    else -> askNotifications.launch(android.Manifest.permission.POST_NOTIFICATIONS)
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
            iconContainer = if (granted) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.primaryContainer,
            iconTint = if (granted) MaterialTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.onPrimaryContainer,
            trailing = {
                AnimatedContent(
                    targetState = granted,
                    transitionSpec = {
                        (scaleIn(spring(dampingRatio = 0.5f)) + fadeIn()) togetherWith (scaleOut() + fadeOut())
                    },
                    label = "allow",
                ) { done ->
                if (done) {
                    Icon(SpectraIcons.Check, contentDescription = stringResource(R.string.welcome_granted), tint = MaterialTheme.colorScheme.tertiary)
                } else {
                    PetalTonalButton(onClick = fix) { Text(stringResource(R.string.welcome_fix), style = PetalText.button) }
                }
                }
            },
        )
    }
    if (shizuku) {
        PetalButton(
            onClick = {
                if (!granting) grantScope.launch {
                    granting = true
                    withContext(Dispatchers.IO) {
                        app.spectra.tweaker.shizuku.ShizukuProcessHelper.runCommand(
                            PermissionManager.buildGrantAllShellScript(context.packageName),
                        )
                    }
                    granting = false
                }
            },
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        ) {
            Text(stringResource(R.string.welcome_grant_all), style = PetalText.button)
        }
    }
    TextButton(onClick = onAdb) { Text(stringResource(R.string.welcome_adb), style = PetalText.button) }
}

@Composable
private fun UpdateNotes(notes: List<ReleaseNote>, modifier: Modifier) {
    LazyColumn(
        modifier = modifier.widthIn(max = 600.dp).fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        item(key = "hero") {
            Box(Modifier.size(160.dp), contentAlignment = Alignment.Center) {
                MorphingBackdrop(rememberReduceMotion(), Modifier.fillMaxSize())
                PrismArt(Modifier.fillMaxSize(0.7f))
            }
        }
        item(key = "title") {
            StaggeredItem(1) { PageHeading(stringResource(R.string.welcome_whats_new, BuildConfig.VERSION_NAME)) }
        }
        notes.firstOrNull()?.name?.let { updateName ->
            item(key = "chip") { StaggeredItem(2) { UpdateNameChip(updateName) } }
        }
        itemsIndexed(notes, key = { _, note -> note.version }) { index, note ->
            StaggeredItem(index + 3) { VersionCard(note) }
        }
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
