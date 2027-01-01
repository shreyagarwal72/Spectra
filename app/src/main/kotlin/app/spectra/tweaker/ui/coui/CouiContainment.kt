// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.coui

import app.spectra.tweaker.i18n.trText
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import io.github.suqi8.coui.kmp.basic.Card
import io.github.suqi8.coui.kmp.basic.Icon
import io.github.suqi8.coui.kmp.basic.SmallTitle
import io.github.suqi8.coui.kmp.preference.ArrowPreference
import io.github.suqi8.coui.kmp.preference.SliderPreference
import io.github.suqi8.coui.kmp.preference.SwitchPreference

@Composable
fun CouiSection(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        SmallTitle(text = trText(title))
        Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp), content = content)
    }
}

@Composable
private fun RowIcon(icon: ImageVector) {
    Icon(imageVector = icon, contentDescription = null, modifier = Modifier.padding(end = 12.dp))
}

@Composable
fun CouiNavRow(title: String, icon: ImageVector, summary: String? = null, onClick: () -> Unit) {
    ArrowPreference(title = trText(title), summary = summary?.let { trText(it) }, startAction = { RowIcon(icon) }, onClick = onClick)
}

@Composable
fun CouiToggleRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    icon: ImageVector,
    summary: String? = null,
) {
    SwitchPreference(
        checked = checked,
        onCheckedChange = onCheckedChange,
        title = trText(title),
        summary = summary?.let { trText(it) },
        startAction = { RowIcon(icon) },
    )
}

@Composable
fun CouiSliderRow(
    title: String,
    value: Float,
    onValueChange: (Float) -> Unit,
    icon: ImageVector,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
) {
    SliderPreference(
        value = value,
        onValueChange = onValueChange,
        title = trText(title),
        startAction = { RowIcon(icon) },
        valueRange = valueRange,
    )
}
