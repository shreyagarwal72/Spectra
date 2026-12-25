// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.m3e

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.darkColorScheme as miuixDarkColors
import top.yukonga.miuix.kmp.theme.lightColorScheme as miuixLightColors

/** Neutral Miuix surfaces, so screens still built on Material 3 match the Miuix components. */
internal fun ColorScheme.asMiuix(dark: Boolean, amoled: Boolean, keepAccent: Boolean): ColorScheme {
    val page = if (!dark) Color(0xFFF7F7F7) else Color.Black
    val card = if (!dark) Color.White else if (amoled) Color(0xFF161616) else Color(0xFF242424)
    val raised = if (!dark) Color(0xFFF0F0F0) else Color(0xFF2D2D2D)
    val accent = if (keepAccent) primary else if (dark) Color(0xFF277AF7) else Color(0xFF3482FF)
    return copy(
        primary = accent,
        onPrimary = if (keepAccent) onPrimary else Color.White,
        background = page,
        surface = page,
        surfaceContainerLowest = page,
        surfaceContainerLow = card,
        surfaceContainer = card,
        surfaceContainerHigh = card,
        surfaceContainerHighest = raised,
    )
}

internal val MiuixShapes = Shapes(
    extraSmall = RoundedCornerShape(16.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

/** Gives Miuix components the same colours and font as the Material 3 theme around them. */
@Composable
internal fun SpectraMiuixTheme(scheme: ColorScheme, dark: Boolean, content: @Composable () -> Unit) {
    val base = if (dark) miuixDarkColors() else miuixLightColors()
    val card = scheme.surfaceContainer
    val disabledAccent = lerp(scheme.primary, card, 0.6f)
    val tinted = scheme.primary.copy(alpha = 0.14f).compositeOver(card)
    val divider = scheme.outlineVariant.copy(alpha = 0.5f)

    val font = MaterialTheme.typography.bodyLarge.fontFamily
    val text = MiuixTheme.textStyles
    val textStyles = text.copy(
        main = text.main.copy(fontFamily = font),
        paragraph = text.paragraph.copy(fontFamily = font),
        body1 = text.body1.copy(fontFamily = font),
        body2 = text.body2.copy(fontFamily = font),
        button = text.button.copy(fontFamily = font),
        footnote1 = text.footnote1.copy(fontFamily = font),
        footnote2 = text.footnote2.copy(fontFamily = font),
        headline1 = text.headline1.copy(fontFamily = font),
        headline2 = text.headline2.copy(fontFamily = font),
        subtitle = text.subtitle.copy(fontFamily = font),
        title1 = text.title1.copy(fontFamily = font),
        title2 = text.title2.copy(fontFamily = font),
        title3 = text.title3.copy(fontFamily = font),
        title4 = text.title4.copy(fontFamily = font),
    )

    MiuixTheme(
        colors = base.copy(
            primary = scheme.primary,
            onPrimary = scheme.onPrimary,
            primaryVariant = scheme.primary,
            onPrimaryVariant = scheme.onPrimary,
            primaryContainer = scheme.primary,
            onPrimaryContainer = scheme.onPrimary,
            disabledPrimary = disabledAccent,
            disabledPrimaryButton = disabledAccent,
            disabledPrimarySlider = disabledAccent,
            tertiaryContainer = tinted,
            onTertiaryContainer = scheme.primary,
            tertiaryContainerVariant = tinted,
            error = scheme.error,
            onError = scheme.onError,
            errorContainer = scheme.errorContainer,
            onErrorContainer = scheme.onErrorContainer,
            background = scheme.surfaceContainer,
            onBackground = scheme.onSurface,
            onBackgroundVariant = scheme.onSurfaceVariant,
            surface = scheme.background,
            onSurface = scheme.onSurface,
            onSurfaceVariantSummary = scheme.onSurfaceVariant,
            surfaceContainer = card,
            onSurfaceContainer = scheme.onSurface,
            onSurfaceContainerVariant = scheme.onSurfaceVariant,
            surfaceContainerHigh = scheme.surfaceContainerHigh,
            onSurfaceContainerHigh = scheme.onSurface,
            surfaceContainerHighest = scheme.surfaceContainerHighest,
            onSurfaceContainerHighest = scheme.onSurface,
            outline = scheme.outlineVariant,
            dividerLine = divider,
        ),
        textStyles = textStyles,
        content = content,
    )
}
