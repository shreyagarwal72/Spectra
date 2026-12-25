// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.m3e

import androidx.compose.runtime.getValue
import androidx.compose.runtime.collectAsState
import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

enum class ColorStyle(val label: String) {
    TONAL_SPOT("Tonal Spot"),
    EXPRESSIVE("Expressive"),
    VIBRANT("Vibrant"),
    SPRITZ("Muted");

    companion object {
        fun fromName(name: String?): ColorStyle =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: TONAL_SPOT
    }
}

val LocalBloomEnabled = compositionLocalOf { false }
val LocalAmoledEnabled = compositionLocalOf { false }
val LocalColorStyle = compositionLocalOf { ColorStyle.EXPRESSIVE }
val LocalIconStyleSolid = compositionLocalOf { true }
val LocalLegacySliderUi = compositionLocalOf { false }

private val SpectraDarkFallback = darkColorScheme(
    primary = Color(0xFFD0BCFF),
    onPrimary = Color(0xFF381E72),
    primaryContainer = Color(0xFF4F378B),
    onPrimaryContainer = Color(0xFFEADDFF),
    secondary = Color(0xFFCCC2DC),
    onSecondary = Color(0xFF332D41),
    secondaryContainer = Color(0xFF4A4458),
    onSecondaryContainer = Color(0xFFE8DEF8),
    tertiary = Color(0xFFEFB8C8),
    onTertiary = Color(0xFF492532),
    tertiaryContainer = Color(0xFF633B48),
    onTertiaryContainer = Color(0xFFFFD8E4),
    background = Color(0xFF141218),
    onBackground = Color(0xFFE6E0E9),
    surface = Color(0xFF141218),
    onSurface = Color(0xFFE6E0E9),
    surfaceVariant = Color(0xFF49454F),
    onSurfaceVariant = Color(0xFFCAC4D0),
    outline = Color(0xFF938F99),
    outlineVariant = Color(0xFF49454F),
    surfaceContainerLowest = Color(0xFF0F0D13),
    surfaceContainerLow = Color(0xFF1D1B20),
    surfaceContainer = Color(0xFF211F26),
    surfaceContainerHigh = Color(0xFF2B2930),
    surfaceContainerHighest = Color(0xFF36343B),
)

private val SpectraLightFallback = lightColorScheme(
    primary = Color(0xFF6750A4),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFEADDFF),
    onPrimaryContainer = Color(0xFF21005D),
    secondary = Color(0xFF625B71),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE8DEF8),
    onSecondaryContainer = Color(0xFF1D192B),
    tertiary = Color(0xFF7D5260),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFD8E4),
    onTertiaryContainer = Color(0xFF31111D),
    background = Color(0xFFFAF9FD),
    onBackground = Color(0xFF1D1B20),
    surface = Color(0xFFFAF9FD),
    onSurface = Color(0xFF1D1B20),
    surfaceVariant = Color(0xFFE7E0EC),
    onSurfaceVariant = Color(0xFF49454F),
    outline = Color(0xFF79747E),
    outlineVariant = Color(0xFFCAC4D0),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF3F2F8),
    surfaceContainer = Color(0xFFECEAEF),
    surfaceContainerHigh = Color(0xFFE6E3E9),
    surfaceContainerHighest = Color(0xFFE0DDE4),
)

fun ColorScheme.applyAmoled(): ColorScheme = copy(
    background = Color.Black,
    surface = Color.Black,
    surfaceContainerLowest = Color.Black,
    surfaceContainerLow = Color(0xFF0B0B0B),
    surfaceContainer = Color(0xFF141414),
    surfaceContainerHigh = Color(0xFF1E1E1E),
    surfaceContainerHighest = Color(0xFF282828),
    surfaceVariant = Color(0xFF1C1C1C),
)

private fun ColorScheme.applyCustomSeed(seedHex: String, darkTheme: Boolean): ColorScheme {
    val clean = seedHex.trim()
    if (clean.isEmpty()) return this
    val parsed = try {
        val hex = if (clean.startsWith("#")) clean else "#$clean"
        Color(android.graphics.Color.parseColor(hex))
    } catch (_: Throwable) {
        return this
    }
    return if (darkTheme) {
        val newPrimary = lerp(parsed, Color.White, 0.35f)
        val newSecondary = lerp(parsed, secondary, 0.55f)
        copy(
            primary = newPrimary,
            onPrimary = if (newPrimary.luminance() > 0.5f) Color(0xFF121212) else Color.White,
            primaryContainer = lerp(parsed, Color.Black, 0.55f),
            onPrimaryContainer = lerp(parsed, Color.White, 0.85f),
            secondary = newSecondary,
            onSecondary = if (newSecondary.luminance() > 0.5f) Color(0xFF121212) else Color.White,
            secondaryContainer = lerp(lerp(parsed, secondary, 0.5f), Color.Black, 0.65f),
        )
    } else {
        val newSecondary = lerp(parsed, secondary, 0.60f)
        copy(
            primary = parsed,
            onPrimary = if (parsed.luminance() > 0.5f) Color(0xFF121212) else Color.White,
            primaryContainer = lerp(parsed, Color.White, 0.78f),
            onPrimaryContainer = lerp(parsed, Color.Black, 0.72f),
            secondary = newSecondary,
            onSecondary = if (newSecondary.luminance() > 0.5f) Color(0xFF121212) else Color.White,
            secondaryContainer = lerp(lerp(parsed, secondary, 0.5f), Color.White, 0.80f),
        )
    }
}

private fun ColorScheme.applyStyle(style: ColorStyle, darkTheme: Boolean): ColorScheme = when (style) {
    ColorStyle.TONAL_SPOT -> this
    ColorStyle.EXPRESSIVE -> copy(
        tertiary = if (darkTheme) lerp(tertiary, primary, 0.25f) else lerp(tertiary, primary, 0.2f),
        primaryContainer = lerp(primaryContainer, tertiaryContainer, 0.14f),
    )
    ColorStyle.VIBRANT -> copy(
        primaryContainer = lerp(primaryContainer, primary, 0.18f),
        secondaryContainer = lerp(secondaryContainer, secondary, 0.15f),
    )
    ColorStyle.SPRITZ -> copy(
        primaryContainer = lerp(primaryContainer, surfaceContainerHigh, 0.25f),
        tertiaryContainer = lerp(tertiaryContainer, surfaceContainerHigh, 0.25f),
    )
}

@Composable
fun SpectraExpressiveTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
    useAmoled: Boolean = false,
    bloomEnabled: Boolean = false,
    customPrimaryHex: String = "",
    appFont: AppFont = AppFont.SPECTRA,
    fontPreset: GSFlexPreset = GSFlexPreset.SIGNATURE,
    colorStyle: ColorStyle = ColorStyle.EXPRESSIVE,
    expressiveShapesEnabled: Boolean = true,
    expressiveHeaderEnabled: Boolean = true,
    iconStyleSolid: Boolean = true,
    legacySliderUi: Boolean = false,
    uiStyle: app.spectra.tweaker.ui.glass.UiStyle = app.spectra.tweaker.ui.glass.UiStyle.M3E,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val baseScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> SpectraDarkFallback
        else -> SpectraLightFallback
    }

    var colorScheme = baseScheme
        .let { if (!dynamicColor && customPrimaryHex.isNotBlank()) it.applyCustomSeed(customPrimaryHex, darkTheme) else it }
        .applyStyle(colorStyle, darkTheme)

    colorScheme = if (darkTheme) {
        if (useAmoled) {
            colorScheme.applyAmoled()
        } else {
            colorScheme.copy(
                background = colorScheme.surfaceContainerLowest,
                surface = colorScheme.surfaceContainerLowest,
            )
        }
    } else {
        colorScheme.copy(
            background = Color(0xFFFAF9FD),
            surface = Color(0xFFFAF9FD),
            surfaceContainerLowest = Color.White,
        )
    }

    val miuix = uiStyle == app.spectra.tweaker.ui.glass.UiStyle.MIUIX
    val satin = uiStyle == app.spectra.tweaker.ui.glass.UiStyle.SATIN
    val oneuix = uiStyle == app.spectra.tweaker.ui.glass.UiStyle.ONEUIX
    if (miuix) {
        colorScheme = colorScheme.asMiuix(
            dark = darkTheme,
            amoled = useAmoled,
            keepAccent = dynamicColor || customPrimaryHex.isNotBlank(),
        )
    } else if (satin) {
        colorScheme = colorScheme.asSatin(
            dark = darkTheme,
            amoled = useAmoled,
            keepAccent = dynamicColor || customPrimaryHex.isNotBlank(),
        )
    } else if (oneuix) {
        colorScheme = colorScheme.asOneuix(
            dark = darkTheme,
            amoled = useAmoled,
            keepAccent = dynamicColor || customPrimaryHex.isNotBlank(),
        )
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val activity = view.context as? Activity ?: return@SideEffect
            WindowCompat.setDecorFitsSystemWindows(activity.window, false)
            val controller = WindowCompat.getInsetsController(activity.window, view)
            controller.isAppearanceLightStatusBars = !darkTheme
            controller.isAppearanceLightNavigationBars = !darkTheme
        }
    }

    PetalShapeState.enabled = expressiveShapesEnabled
    PetalHeaderState.enabled = expressiveHeaderEnabled
    val typography = remember(appFont, fontPreset) {
        VariableFontFactory.createTypography(appFont, fontPreset)
    }
    val shapes = remember(expressiveShapesEnabled, miuix, satin, oneuix) {
        if (oneuix) {
            OneuixShapes
        } else if (satin) {
            SatinShapes
        } else if (miuix) {
            MiuixShapes
        } else if (expressiveShapesEnabled) {
            Shapes(
                extraSmall = RoundedCornerShape(10.dp),
                small = RoundedCornerShape(14.dp),
                medium = RoundedCornerShape(20.dp),
                large = RoundedCornerShape(26.dp),
                extraLarge = RoundedCornerShape(32.dp),
            )
        } else {
            Shapes(
                extraSmall = RoundedCornerShape(4.dp),
                small = RoundedCornerShape(8.dp),
                medium = RoundedCornerShape(12.dp),
                large = RoundedCornerShape(16.dp),
                extraLarge = RoundedCornerShape(24.dp),
            )
        }
    }
    val motionLevel by remember {
        app.spectra.tweaker.data.AppPreferences.get(app.spectra.tweaker.data.AppPreferences.MOTION_LEVEL, 0)
    }.collectAsState(0)
    val reduceMotion = rememberReduceMotion() || motionLevel == 2
    androidx.compose.runtime.SideEffect {
        PetalSpring.reduceMotion = reduceMotion
        SpectraDepth.strength = if (reduceMotion) 0f else if (motionLevel == 1) 0.4f else 1f
    }
    val motionScheme = remember(reduceMotion) {
        MotionScheme.expressive()
    }

    androidx.compose.runtime.CompositionLocalProvider(
        app.spectra.tweaker.ui.glass.LocalUiStyle provides uiStyle,
        LocalBloomEnabled provides bloomEnabled,
        LocalAmoledEnabled provides (darkTheme && useAmoled),
        LocalColorStyle provides colorStyle,
        LocalIconStyleSolid provides iconStyleSolid,
        LocalLegacySliderUi provides legacySliderUi,
        LocalContentColor provides colorScheme.onBackground,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typography,
            shapes = if (miuix) MiuixShapes else shapes,
            motionScheme = motionScheme,
            content = { if (miuix) SpectraMiuixTheme(colorScheme, darkTheme, content) else content() },
        )
    }
}

/**
 * Semantic status colours derived from the active Material 3 [ColorScheme]
 * (harmonized with primary/tertiary/error so they adapt to Light, Dark, AMOLED, and Dynamic Color).
 */
data class SpectraStatusColors(
    val success: Color,
    val onSuccess: Color,
    val successContainer: Color,
    val onSuccessContainer: Color,
    val warning: Color,
    val onWarning: Color,
    val warningContainer: Color,
    val onWarningContainer: Color,
    val danger: Color,
    val onDanger: Color,
    val dangerContainer: Color,
    val onDangerContainer: Color,
)

val ColorScheme.statusColors: SpectraStatusColors
    get() {
        val isDark = background.luminance() < 0.5f
        val successSeed = if (isDark) Color(0xFF81C784) else Color(0xFF2E7D32)
        val warningSeed = if (isDark) Color(0xFFFFB74D) else Color(0xFFE65100)
        val successColor = lerp(successSeed, primary, 0.18f)
        val warningColor = lerp(warningSeed, tertiary, 0.18f)
        val successBg = if (isDark) {
            lerp(surfaceContainerHigh, successColor, 0.24f)
        } else {
            lerp(surfaceContainerLowest, successColor, 0.16f)
        }
        val warningBg = if (isDark) {
            lerp(surfaceContainerHigh, warningColor, 0.24f)
        } else {
            lerp(surfaceContainerLowest, warningColor, 0.16f)
        }
        return SpectraStatusColors(
            success = successColor,
            onSuccess = if (isDark) Color(0xFF003910) else Color.White,
            successContainer = successBg,
            onSuccessContainer = if (isDark) lerp(successColor, Color.White, 0.72f) else lerp(successColor, Color.Black, 0.55f),
            warning = warningColor,
            onWarning = if (isDark) Color(0xFF3E2000) else Color.White,
            warningContainer = warningBg,
            onWarningContainer = if (isDark) lerp(warningColor, Color.White, 0.72f) else lerp(warningColor, Color.Black, 0.55f),
            danger = error,
            onDanger = onError,
            dangerContainer = errorContainer,
            onDangerContainer = onErrorContainer,
        )
    }
