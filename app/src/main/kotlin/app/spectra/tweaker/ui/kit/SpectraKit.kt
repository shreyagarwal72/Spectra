// SPDX-License-Identifier: GPL-3.0-or-later
// Spectra's own component names. Each draws Material 3 or Miuix depending on the chosen UI style,
// with the same parameters as the Material 3 original so screens only need to change an import.
package app.spectra.tweaker.ui.kit

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonElevation
import androidx.compose.material3.ButtonShapes
import androidx.compose.material3.CheckboxColors
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButtonColors
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.SwitchColors
import androidx.compose.material3.SwitchDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.dp
import app.spectra.tweaker.ui.glass.LocalUiStyle
import app.spectra.tweaker.ui.glass.UiStyle
import top.yukonga.miuix.kmp.basic.ButtonDefaults as MiuixButtonDefaults

@Composable
fun isMiuix(): Boolean = LocalUiStyle.current == UiStyle.MIUIX

@Composable
private fun MiuixKitButton(
    onClick: () -> Unit,
    modifier: Modifier,
    enabled: Boolean,
    colors: ButtonColors,
    border: BorderStroke?,
    contentPadding: PaddingValues,
    interactionSource: MutableInteractionSource?,
    content: @Composable RowScope.() -> Unit,
) {
    val radius = 16.dp
    top.yukonga.miuix.kmp.basic.Button(
        onClick = onClick,
        modifier = if (border != null) modifier.border(border, RoundedCornerShape(radius)) else modifier,
        enabled = enabled,
        cornerRadius = radius,
        colors = MiuixButtonDefaults.buttonColors(
            color = colors.containerColor,
            disabledColor = colors.disabledContainerColor,
            contentColor = colors.contentColor,
            disabledContentColor = colors.disabledContentColor,
        ),
        insideMargin = contentPadding,
        interactionSource = interactionSource,
    ) {
        CompositionLocalProvider(
            LocalContentColor provides if (enabled) colors.contentColor else colors.disabledContentColor,
            LocalTextStyle provides MaterialTheme.typography.labelLarge,
        ) { content() }
    }
}

@Composable
fun Button(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = ButtonDefaults.shape,
    colors: ButtonColors = ButtonDefaults.buttonColors(),
    elevation: ButtonElevation? = ButtonDefaults.buttonElevation(),
    border: BorderStroke? = null,
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
    interactionSource: MutableInteractionSource? = null,
    content: @Composable RowScope.() -> Unit,
) {
    if (isMiuix()) {
        MiuixKitButton(onClick, modifier, enabled, colors, border, contentPadding, interactionSource, content)
    } else {
        androidx.compose.material3.Button(
            onClick, modifier, enabled, shape, colors, elevation, border, contentPadding, interactionSource, content,
        )
    }
}

@Composable
fun FilledTonalButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = ButtonDefaults.filledTonalShape,
    colors: ButtonColors = ButtonDefaults.filledTonalButtonColors(),
    elevation: ButtonElevation? = ButtonDefaults.filledTonalButtonElevation(),
    border: BorderStroke? = null,
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
    interactionSource: MutableInteractionSource? = null,
    content: @Composable RowScope.() -> Unit,
) {
    if (isMiuix()) {
        MiuixKitButton(onClick, modifier, enabled, colors, border, contentPadding, interactionSource, content)
    } else {
        androidx.compose.material3.FilledTonalButton(
            onClick, modifier, enabled, shape, colors, elevation, border, contentPadding, interactionSource, content,
        )
    }
}

@Composable
fun OutlinedButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = ButtonDefaults.outlinedShape,
    colors: ButtonColors = ButtonDefaults.outlinedButtonColors(),
    elevation: ButtonElevation? = null,
    border: BorderStroke? = ButtonDefaults.outlinedButtonBorder(enabled),
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
    interactionSource: MutableInteractionSource? = null,
    content: @Composable RowScope.() -> Unit,
) {
    if (isMiuix()) {
        MiuixKitButton(onClick, modifier, enabled, colors, border, contentPadding, interactionSource, content)
    } else {
        androidx.compose.material3.OutlinedButton(
            onClick, modifier, enabled, shape, colors, elevation, border, contentPadding, interactionSource, content,
        )
    }
}

@Composable
fun TextButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = ButtonDefaults.textShape,
    colors: ButtonColors = ButtonDefaults.textButtonColors(),
    elevation: ButtonElevation? = null,
    border: BorderStroke? = null,
    contentPadding: PaddingValues = ButtonDefaults.TextButtonContentPadding,
    interactionSource: MutableInteractionSource? = null,
    content: @Composable RowScope.() -> Unit,
) {
    if (isMiuix()) {
        MiuixKitButton(onClick, modifier, enabled, colors, border, contentPadding, interactionSource, content)
    } else {
        androidx.compose.material3.TextButton(
            onClick, modifier, enabled, shape, colors, elevation, border, contentPadding, interactionSource, content,
        )
    }
}

@Composable
fun Switch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    thumbContent: (@Composable () -> Unit)? = null,
    enabled: Boolean = true,
    colors: SwitchColors = SwitchDefaults.colors(),
    interactionSource: MutableInteractionSource? = null,
) {
    if (isMiuix()) {
        top.yukonga.miuix.kmp.basic.Switch(checked, onCheckedChange, modifier, enabled = enabled)
    } else {
        androidx.compose.material3.Switch(checked, onCheckedChange, modifier, thumbContent, enabled, colors, interactionSource)
    }
}

@Composable
fun Checkbox(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    colors: CheckboxColors = CheckboxDefaults.colors(),
    interactionSource: MutableInteractionSource? = null,
) {
    if (isMiuix()) {
        top.yukonga.miuix.kmp.basic.Checkbox(
            state = ToggleableState(checked),
            onClick = onCheckedChange?.let { change -> { change(!checked) } },
            modifier = modifier,
            enabled = enabled,
        )
    } else {
        androidx.compose.material3.Checkbox(checked, onCheckedChange, modifier, enabled, colors, interactionSource)
    }
}

@Composable
fun RadioButton(
    selected: Boolean,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    colors: RadioButtonColors = RadioButtonDefaults.colors(),
    interactionSource: MutableInteractionSource? = null,
) {
    if (isMiuix()) {
        top.yukonga.miuix.kmp.basic.RadioButton(selected, onClick, modifier, enabled = enabled)
    } else {
        androidx.compose.material3.RadioButton(selected, onClick, modifier, enabled, colors, interactionSource)
    }
}

/** Material 3 Expressive variant with morphing [shapes]. */
@Composable
fun Button(
    onClick: () -> Unit,
    shapes: ButtonShapes,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    colors: ButtonColors = ButtonDefaults.buttonColors(),
    border: BorderStroke? = null,
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
    interactionSource: MutableInteractionSource? = null,
    content: @Composable RowScope.() -> Unit,
) {
    if (isMiuix()) {
        MiuixKitButton(onClick, modifier, enabled, colors, border, contentPadding, interactionSource, content)
    } else {
        androidx.compose.material3.Button(
            onClick = onClick,
            shapes = shapes,
            modifier = modifier,
            enabled = enabled,
            colors = colors,
            border = border,
            contentPadding = contentPadding,
            interactionSource = interactionSource,
            content = content,
        )
    }
}

/** Material 3 Expressive variant with morphing [shapes]. */
@Composable
fun FilledTonalButton(
    onClick: () -> Unit,
    shapes: ButtonShapes,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    colors: ButtonColors = ButtonDefaults.filledTonalButtonColors(),
    border: BorderStroke? = null,
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
    interactionSource: MutableInteractionSource? = null,
    content: @Composable RowScope.() -> Unit,
) {
    if (isMiuix()) {
        MiuixKitButton(onClick, modifier, enabled, colors, border, contentPadding, interactionSource, content)
    } else {
        androidx.compose.material3.FilledTonalButton(
            onClick = onClick,
            shapes = shapes,
            modifier = modifier,
            enabled = enabled,
            colors = colors,
            border = border,
            contentPadding = contentPadding,
            interactionSource = interactionSource,
            content = content,
        )
    }
}

/** Material 3 Expressive variant with morphing [shapes]. */
@Composable
fun OutlinedButton(
    onClick: () -> Unit,
    shapes: ButtonShapes,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    colors: ButtonColors = ButtonDefaults.outlinedButtonColors(),
    border: BorderStroke? = ButtonDefaults.outlinedButtonBorder(enabled),
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
    interactionSource: MutableInteractionSource? = null,
    content: @Composable RowScope.() -> Unit,
) {
    if (isMiuix()) {
        MiuixKitButton(onClick, modifier, enabled, colors, border, contentPadding, interactionSource, content)
    } else {
        androidx.compose.material3.OutlinedButton(
            onClick = onClick,
            shapes = shapes,
            modifier = modifier,
            enabled = enabled,
            colors = colors,
            border = border,
            contentPadding = contentPadding,
            interactionSource = interactionSource,
            content = content,
        )
    }
}
