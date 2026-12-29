// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.m3e

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.spectra.tweaker.ui.screens.FeatureItem
import app.spectra.tweaker.data.AppPreferences
import androidx.compose.runtime.collectAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.graphics.lerp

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
        SpectraBentoCategory("gestures", "Gestures", "Shake, twist, tap and flip actions", Icons.Rounded.Gesture, Color(0xFFFF9800), PetalMaterialShapes.Slanted, setOf("Gestures")),
        SpectraBentoCategory("audio", "Audio & Haptics", "Equalizer, volume, sounds and vibration", Icons.Rounded.GraphicEq, Color(0xFF4CAF50), PetalMaterialShapes.SoftBurst, setOf("Audio & Haptics")),
        SpectraBentoCategory("customization", "Customization", "Colors, blur, tiles and theme tools", Icons.Rounded.ColorLens, Color(0xFF9C27B0), PetalMaterialShapes.Flower, setOf("Customization")),
        SpectraBentoCategory("visuals", "Visuals", "Screensaver, media lab, PiP and dimming", Icons.Rounded.Slideshow, Color(0xFF1E88E5), PetalMaterialShapes.Arch, setOf("Visuals")),
        SpectraBentoCategory("productivity", "Productivity", "Flows, studio, freezer and notifications", Icons.Rounded.AutoAwesome, Color(0xFF00B8D4), PetalMaterialShapes.Sunny, setOf("Productivity")),
        SpectraBentoCategory("system", "System controls", "Cleaner, DPI, GPU, pixel saver and more", Icons.Rounded.Settings, Color(0xFF26A69A), PetalMaterialShapes.Cookie9Sided, setOf("System controls")),
        SpectraBentoCategory("network", "Network", "Wi-Fi, DNS, hotspot and signal", Icons.Rounded.Wifi, Color(0xFF29B6F6), PetalMaterialShapes.Clover4Leaf, setOf("Network")),
        SpectraBentoCategory("devtools", "Developer tools", "Terminal, intents, patcher and Shizuku", Icons.Rounded.Code, Color(0xFFFBC02D), PetalMaterialShapes.Diamond, setOf("Developer & Power"), DevToolRoutes),
        SpectraBentoCategory("appcontrol", "App & process control", "Debloat, downgrade, kill and manage apps", Icons.Rounded.Build, Color(0xFFEF6C00), PetalMaterialShapes.Square, setOf("Developer & Power")),
        SpectraBentoCategory("security", "Security", "Audit, quarantine and intruder alerts", Icons.Rounded.Security, Color(0xFF43A047), PetalMaterialShapes.Pentagon, setOf("Security")),
        SpectraBentoCategory("communication", "Communication", "Fake calls", Icons.Rounded.Call, Color(0xFFEC407A), PetalMaterialShapes.Pill, setOf("Communication")),
        SpectraBentoCategory("sensors", "Sensors & info", "Battery, device info and benchmarks", Icons.Rounded.Explore, Color(0xFF5C6BC0), PetalMaterialShapes.Circle, setOf("Sensors")),
        SpectraBentoCategory("music", "Music & light", "Beat-reactive light and level bars", Icons.Rounded.LibraryMusic, Color(0xFFFF5722), PetalMaterialShapes.VerySunny, setOf("Music & Light")),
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

private val SystemTiles = setOf("system", "network", "security")
private val PowerTiles = setOf("devtools", "appcontrol", "sensors")

/**
 * Container and content color for a tile. [bold] marks the lead tile of a group; it only changes the
 * "theme" style, where each home section uses one family of the app palette.
 */
@Composable
fun spectraBentoColors(category: SpectraBentoCategory, bold: Boolean = false): Pair<Color, Color> {
    val style by remember { AppPreferences.get(AppPreferences.BENTO_COLOR_STYLE, "theme") }.collectAsState("theme")
    val scheme = MaterialTheme.colorScheme
    if (style == "soft") {
        val hsl = FloatArray(3).also { androidx.core.graphics.ColorUtils.colorToHSL(category.hue.toArgb(), it) }
        val light = scheme.background.luminance() > 0.5f
        val bg = Color.hsl(hsl[0], hsl[1] * .4f, if (light) .9f else .22f)
        val fg = Color.hsl(hsl[0], hsl[1] * .6f, if (light) .28f else .84f)
        return bg to fg
    }
    val (accent, onAccent) = when (category.id) {
        in SystemTiles -> scheme.secondary to scheme.onSecondary
        in PowerTiles -> scheme.tertiary to scheme.onTertiary
        else -> scheme.primary to scheme.onPrimary
    }
    return if (bold) accent to onAccent else lerp(scheme.surfaceContainer, accent, .14f) to scheme.onSurface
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
        null
    } else {
        rememberInfiniteTransition(label = "bento_spin").animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(tween(periodMs, easing = LinearEasing), RepeatMode.Restart),
            label = "bento_spin_angle",
        )
    }
    Box(
        modifier
            .size(size)
            .graphicsLayer { rotationZ = turn?.value ?: 0f }
            .background(color, shape.toShape()),
    )
}

@Composable
fun SpectraBentoTile(
    category: SpectraBentoCategory,
    count: Int,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    minHeight: Dp = 120.dp,
    bold: Boolean = false,
    onClick: () -> Unit,
) {
    val (bg, fg) = spectraBentoColors(category, bold)
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    // The shape only turns while the tile is pressed; a grid of endless spins costs frames and battery.
    val turn = animateFloatAsState(if (pressed) 30f else 0f, PetalSpring.defaultSpatial(), label = "bento_turn")
    Box(
        modifier
            .petalPressScale(source, 0.96f)
            .spectraContainer("cat_${category.id}", isPage = false)
            .clip(RoundedCornerShape(if (app.spectra.tweaker.ui.kit.isMiuix()) 16.dp else 28.dp))
            .background(bg)
            .clickable(source, ripple(), onClick = onClick),
    ) {
        Box(Modifier.matchParentSize()) {
            val size = if (compact) 96.dp else 132.dp
            Box(
                Modifier
                    .align(Alignment.BottomEnd)
                    .offset(28.dp, 28.dp)
                    .size(size)
                    .graphicsLayer { rotationZ = turn.value }
                    .background(fg.copy(alpha = .1f), category.shape.toShape()),
            )
        }
        CompositionLocalProvider(LocalContentColor provides fg) {
            // A minimum height, not a fixed one, so text is never cut off.
            Column(
                Modifier.fillMaxWidth().heightIn(min = minHeight).padding(16.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Icon(category.icon, contentDescription = null, modifier = Modifier.size(26.dp))
                Column(Modifier.padding(top = 10.dp)) {
                    Text(
                        category.title,
                        style = (if (compact) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge)
                            .copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Bold),
                        maxLines = 3,
                    )
                    if (!compact) {
                        Text(
                            category.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = fg.copy(alpha = .85f),
                        )
                    }
                    Text(
                        if (count == 1) "1 tweak" else "$count tweaks",
                        style = MaterialTheme.typography.labelLarge,
                        color = fg.copy(alpha = .85f),
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
            }
        }
    }
}

/**
 * Bento layout: wide strip, one tall tile beside two stacked ones, a pair, repeat.
 * Rows have a minimum height and grow with their text. At large font scales it falls back to a single
 * column of full-width tiles.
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
                SpectraBentoTile(c, n, Modifier.fillMaxWidth(), bold = c == tiles.first().first) { onOpen(c) }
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
                    SpectraBentoTile(c, n, Modifier.fillMaxWidth(), bold = i == 0) { onOpen(c) }
                    i += 1
                }
                want == 3 && left >= 3 -> {
                    val (a, an) = tiles[i]
                    val (b, bn) = tiles[i + 1]
                    val (d, dn) = tiles[i + 2]
                    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(gap)) {
                        SpectraBentoTile(a, an, Modifier.weight(1f).fillMaxHeight(), minHeight = 248.dp) { onOpen(a) }
                        Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(gap)) {
                            SpectraBentoTile(b, bn, Modifier.fillMaxWidth().weight(1f), compact = true, minHeight = 120.dp) { onOpen(b) }
                            SpectraBentoTile(d, dn, Modifier.fillMaxWidth().weight(1f), compact = true, minHeight = 120.dp) { onOpen(d) }
                        }
                    }
                    i += 3
                }
                else -> {
                    // Pair, or the leftover tiles when fewer remain than the pattern wants.
                    val take = minOf(2, left)
                    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(gap)) {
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
