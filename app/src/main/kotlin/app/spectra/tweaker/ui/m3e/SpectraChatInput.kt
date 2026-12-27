// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.m3e

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp

/**
 * Compact pill chat field built on BasicTextField (screens may not use OutlinedTextField).
 * Shows a stop button while [busy], otherwise a send button that is enabled for non-blank input.
 */
@Composable
fun SpectraChatInput(
    value: String,
    onValueChange: (String) -> Unit,
    onSend: () -> Unit,
    onStop: () -> Unit,
    busy: Boolean,
    modifier: Modifier = Modifier,
    placeholder: String = "Ask Spectra AI…",
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(scheme.surfaceContainerHighest, RoundedCornerShape(28.dp))
            .padding(start = 18.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier.weight(1f).heightIn(min = 40.dp),
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = scheme.onSurface),
            cursorBrush = SolidColor(scheme.primary),
            maxLines = 4,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
            keyboardActions = KeyboardActions(onSend = { if (!busy && value.isNotBlank()) onSend() }),
            decorationBox = { inner ->
                Box(contentAlignment = Alignment.CenterStart) {
                    if (value.isEmpty()) {
                        Text(placeholder, style = MaterialTheme.typography.bodyLarge, color = scheme.onSurfaceVariant)
                    }
                    inner()
                }
            },
        )
        val sendEnabled = busy || value.isNotBlank()
        val sendIcon: @Composable (androidx.compose.ui.graphics.Color) -> Unit = { tint ->
            Icon(
                imageVector = if (busy) SpectraIcons.Stop else SpectraIcons.ArrowUpward,
                contentDescription = if (busy) "Stop" else "Send",
                tint = tint,
            )
        }
        if (app.spectra.tweaker.ui.kit.isMiuix()) {
            top.yukonga.miuix.kmp.basic.IconButton(
                onClick = { if (busy) onStop() else onSend() },
                enabled = sendEnabled,
                modifier = Modifier.size(40.dp),
                backgroundColor = if (sendEnabled) scheme.primary else scheme.onSurface.copy(alpha = 0.12f),
                minWidth = 40.dp,
                minHeight = 40.dp,
            ) {
                sendIcon(if (sendEnabled) scheme.onPrimary else scheme.onSurface.copy(alpha = 0.38f))
            }
        } else {
            FilledIconButton(
                onClick = { if (busy) onStop() else onSend() },
                enabled = busy || value.isNotBlank(),
                shape = CircleShape,
                modifier = Modifier.size(40.dp),
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = scheme.primary,
                    contentColor = scheme.onPrimary,
                ),
            ) {
                Icon(
                    imageVector = if (busy) SpectraIcons.Stop else SpectraIcons.ArrowUpward,
                    contentDescription = if (busy) "Stop" else "Send",
                )
            }
        }
    }
}
