// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.m3e
import androidx.compose.foundation.basicMarquee

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ColorLens
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Gesture
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Slideshow
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.spectra.tweaker.ui.screens.FeatureItem

/**
 * Category tile model for the Beta home layout.
 *
 * Features keep their existing `category` string. [SpectraBentoCategories] maps those strings to tiles,
 * and "Developer & Power" is split into two tiles so no category page gets too long.
 */
data class SpectraBentoCategory(
    val id: String,
    val title: String,
    val description: String,
    val icon: ImageVector,
    val hue: Color,
    val shape: ExpressiveShapeHolder,
    /** Feature `category` strings this tile covers. */
    val categories: Set<String>,
    /** When set, only these routes belong to the tile (used for the split tiles). */
    val routes: Set<String>? = null,
)

private val DevToolRoutes = setOf(
    "terminal", "intent_shell", "activity_studio", "app_patcher", "shizuku",
)

val SpectraBentoCategories: List<SpectraBentoCategory> by lazy {
    listOf(
        SpectraBentoCategory("gestures", "Gestures", "Shake, twist, tap and flip actions", Icons.Rounded.Gesture, Color(0xFFFF9800), PetalMaterialShapes.Flower, setOf("Gestures")),
        SpectraBentoCategory("audio", "Audio & Haptics", "Equalizer, volume, sounds and vibration", Icons.Rounded.GraphicEq, Color(0xFF4CAF50), PetalMaterialShapes.Pill, setOf("Audio & Haptics")),
        SpectraBentoCategory("customization", "Customization", "Colors, blur, tiles and theme tools", Icons.Rounded.ColorLens, Color(0xFF9C27B0), PetalMaterialShapes.Cookie9Sided, setOf("Customization")),
        SpectraBentoCategory("visuals", "Visuals", "Screensaver, media lab, PiP and dimming", Icons.Rounded.Slideshow, Color(0xFF1E88E5), PetalMaterialShapes.Clover4Leaf, setOf("Visuals")),
        SpectraBentoCategory("productivity", "Productivity", "Flows, studio, freezer and notifications", Icons.Rounded.AutoAwesome, Color(0xFF00B8D4), PetalMaterialShapes.Sunny, setOf("Productivity")),
        SpectraBentoCategory("system", "System controls", "Cleaner, DPI, GPU, pixel saver and more", Icons.Rounded.Settings, Color(0xFF26A69A), PetalMaterialShapes.Gem, setOf("System controls")),
        SpectraBentoCategory("network", "Network", "Wi-Fi, DNS, hotspot and signal", Icons.Rounded.Wifi, Color(0xFF29B6F6), PetalMaterialShapes.Clover4Leaf, setOf("Network")),
        SpectraBentoCategory("devtools", "Developer tools", "Terminal, intents, patcher and Shizuku", Icons.Rounded.Code, Color(0xFFFBC02D), PetalMaterialShapes.SoftBurst, setOf("Developer & Power"), DevToolRoutes),
        SpectraBentoCategory("appcontrol", "App & process control", "Debloat, downgrade, kill and manage apps", Icons.Rounded.Build, Color(0xFFEF6C00), PetalMaterialShapes.Cookie7Sided, setOf("Developer & Power")),
        SpectraBentoCategory("security", "Security", "Audit, quarantine and intruder alerts", Icons.Rounded.Security, Color(0xFF43A047), PetalMaterialShapes.Cookie12Sided, setOf("Security")),
        SpectraBentoCategory("communication", "Communication", "Walkie talkie and fake calls", Icons.Rounded.Call, Color(0xFFEC407A), PetalMaterialShapes.Cookie4Sided, setOf("Communication")),
        SpectraBentoCategory("sensors", "Sensors & info", "Battery, device info and benchmarks", Icons.Rounded.Explore, Color(0xFF5C6BC0), PetalMaterialShapes.Puffy, setOf("Sensors")),
        SpectraBentoCategory("music", "Music & light", "Beat-reactive light and level bars", Icons.Rounded.LibraryMusic, Color(0xFFFF5722), PetalMaterialShapes.Burst, setOf("Music & Light")),
    )
}

/** Features that belong on [category]'s tile and page, in their original list order. */
fun SpectraBentoCategory.featuresIn(all: List<FeatureItem>): List<FeatureItem> =
    all.filter { f ->
        f.category in categories && when {
            routes != null -> f.route in routes
            // The second half of a split category takes whatever the first half did not.
            id == "appcontrol" -> f.route !in DevToolRoutes
            else -> true
        }
    }

fun spectraBentoCategoryById(id: String?): SpectraBentoCategory? = SpectraBentoCategories.firstOrNull { it.id == id }

/** Pastel container + legible content tone for a fixed hue, in light and dark. */
@Composable
fun spectraBentoColors(hue: Color): Pair<Color, Color> {
    val hsl = FloatArray(3).also { androidx.core.graphics.ColorUtils.colorToHSL(hue.toArgb(), it) }
    val light = MaterialTheme.colorScheme.background.luminance() > 0.5f
    val bg = Color.hsl(hsl[0], (hsl[1] * .7f).coerceAtMost(.75f), if (light) .88f else .26f)
    val fg = Color.hsl(hsl[0], hsl[1].coerceAtMost(.8f), if (light) .3f else .82f)
    return bg to fg
}

/** Slowly turning decorative shape used behind tiles and page heroes. */
@Composable
fun SpectraBentoSpinner(
    shape: ExpressiveShapeHolder,
    color: Color,
    size: Dp,
    modifier: Modifier = Modifier,
    periodMs: Int = 24_000,
) {
    val still = rememberReduceMotion()
    val turn = if (still) {
        0f
    } else {
        rememberInfiniteTransition(label = "bento_spin").animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(tween(periodMs, easing = LinearEasing), RepeatMode.Restart),
            label = "bento_spin_angle",
        ).value
    }
    Box(
        modifier
            .size(size)
            .graphicsLayer { rotationZ = turn }
            .background(color, shape.toShape()),
    )
}

/**
 * Tile title that never shows an ellipsis. Full-size tiles may wrap multi-word titles onto a second line; if any single word is still wider than the tile, the text steps down in size until it fits.
 */
@Composable
private fun SpectraBentoTitle(text: String, style: TextStyle, allowWrap: Boolean, modifier: Modifier = Modifier) {
    val wrap = allowWrap && text.contains(' ')
    var scale by remember(text, style) { mutableFloatStateOf(1f) }
    val base = style.fontSize
    Text(
        text,
        modifier = modifier,
        style = style.copy(
            fontSize = if (base.isSpecified) base * scale else base,
            lineHeight = if (style.lineHeight.isSpecified) style.lineHeight * scale else style.lineHeight,
        ),
        maxLines = if (wrap) 2 else 1,
        softWrap = wrap,
        overflow = TextOverflow.Clip,
        onTextLayout = { r ->
            // didOverflowWidth is true when a word (or the whole one-line title) is wider than the slot.
            if (r.didOverflowWidth && scale > 0.55f) scale *= 0.92f
        },
    )
}

@Composable
fun SpectraBentoTile(
    category: SpectraBentoCategory,
    count: Int,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    onClick: () -> Unit,
) {
    val (bg, fg) = spectraBentoColors(category.hue)
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val cornerRadius by animateDpAsState(
        targetValue = if (pressed) 20.dp else 28.dp,
        animationSpec = PetalSpring.fastSpatial(),
        label = "bento_corner_morph",
    )
    val shape = RoundedCornerShape(cornerRadius)
    Box(
        modifier
            .spectraContainer("cat_${category.id}", isPage = false)
            .petalPressScale(source, 0.96f)
            .clip(shape)
            .background(bg)
            .clickable(source, ripple(), onClick = onClick),
    ) {
        SpectraBentoSpinner(
            category.shape,
            fg.copy(alpha = .1f),
            if (compact) 120.dp else 168.dp,
            Modifier.align(Alignment.BottomEnd).offset(36.dp, 36.dp),
        )
        CompositionLocalProvider(LocalContentColor provides fg) {
            Column(Modifier.fillMaxSize().padding(18.dp)) {
                Box(
                    Modifier.size(44.dp).background(fg.copy(alpha = .14f), category.shape.toShape()),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(category.icon, contentDescription = null, modifier = Modifier.size(24.dp))
                }
                Spacer(Modifier.weight(1f))
                SpectraBentoTitle(
                    category.title,
                    MaterialTheme.typography.titleLarge.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Bold),
                    allowWrap = !compact,
                )
                if (!compact) {
                    Text(
                        category.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = fg.copy(alpha = .8f),
                        maxLines = 2,
                        modifier = Modifier.basicMarquee(iterations = Int.MAX_VALUE, initialDelayMillis = 1200),
                    )
                }
                Text(
                    if (count == 1) "1 tweak" else "$count tweaks",
                    style = MaterialTheme.typography.labelLarge,
                    color = fg.copy(alpha = .8f),
                    modifier = Modifier.padding(top = if (compact) 2.dp else 6.dp),
                    maxLines = 1,
                )
            }
        }
    }
}

/**
 * Bento layout: wide strip, one tall tile beside two stacked ones, a pair, repeat.
 * Slot sizes are fixed, so the grid never breaks. At large font scales it falls back to a single
 * column of full-width tiles so text is never clipped.
 */
@Composable
fun SpectraBentoGrid(
    tiles: List<Pair<SpectraBentoCategory, Int>>,
    onOpen: (SpectraBentoCategory) -> Unit,
    modifier: Modifier = Modifier,
) {
    val fontScale = LocalDensity.current.fontScale
    val gap = 8.dp
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(gap)) {
        if (fontScale > 1.3f) {
            tiles.forEach { (c, n) ->
                SpectraBentoTile(c, n, Modifier.fillMaxWidth().height(148.dp)) { onOpen(c) }
            }
            return@Column
        }
        var i = 0
        val pattern = listOf(1, 3, 2)
        var p = 0
        while (i < tiles.size) {
            val want = pattern[p % pattern.size]
            val left = tiles.size - i
            when {
                want == 1 -> {
                    val (c, n) = tiles[i]
                    SpectraBentoTile(c, n, Modifier.fillMaxWidth().height(148.dp)) { onOpen(c) }
                    i += 1
                }
                want == 3 && left >= 3 -> {
                    val (a, an) = tiles[i]
                    val (b, bn) = tiles[i + 1]
                    val (d, dn) = tiles[i + 2]
                    Row(Modifier.fillMaxWidth().height(268.dp), horizontalArrangement = Arrangement.spacedBy(gap)) {
                        SpectraBentoTile(a, an, Modifier.weight(1f).fillMaxHeight()) { onOpen(a) }
                        Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(gap)) {
                            SpectraBentoTile(b, bn, Modifier.fillMaxWidth().weight(1f), compact = true) { onOpen(b) }
                            SpectraBentoTile(d, dn, Modifier.fillMaxWidth().weight(1f), compact = true) { onOpen(d) }
                        }
                    }
                    i += 3
                }
                else -> {
                    // Pair, or the leftover tiles when fewer remain than the pattern wants.
                    val take = minOf(2, left)
                    Row(Modifier.fillMaxWidth().height(132.dp), horizontalArrangement = Arrangement.spacedBy(gap)) {
                        for (k in 0 until take) {
                            val (c, n) = tiles[i + k]
                            SpectraBentoTile(c, n, Modifier.weight(1f).fillMaxHeight(), compact = true) { onOpen(c) }
                        }
                        if (take == 1) Spacer(Modifier.weight(1f))
                    }
                    i += take
                }
            }
            p++
        }
    }
}
