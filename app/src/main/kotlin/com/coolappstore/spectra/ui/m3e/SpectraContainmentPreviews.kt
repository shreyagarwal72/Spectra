// SPDX-License-Identifier: GPL-3.0-or-later
package com.coolappstore.spectra.ui.m3e

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryFull
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.RadioButtonChecked
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp

@Preview(showBackground = true)
@Composable
private fun PreviewPetalGroupNavigationRow() {
    SpectraExpressiveTheme {
        PetalGroupNavigationRow(
            title = "Navigation Row",
            subtitle = "Opens a detail screen",
            position = PetalGroupPosition.SINGLE,
            onClick = {},
            icon = Icons.Rounded.Settings,
            modifier = Modifier.padding(12.dp),
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun PreviewPetalGroupToggleRow() {
    SpectraExpressiveTheme {
        PetalGroupToggleRow(
            icon = Icons.Rounded.FlashOn,
            title = "Toggle Row",
            subtitle = "With PetalSwitch trailing",
            checked = true,
            onCheckedChange = {},
            position = PetalGroupPosition.SINGLE,
            modifier = Modifier.padding(12.dp),
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun PreviewPetalGroupSliderRow() {
    SpectraExpressiveTheme {
        PetalGroupSliderRow(
            icon = Icons.Rounded.Tune,
            title = "Slider Row",
            subtitle = "Adjust threshold",
            valueLabel = "65%",
            value = 0.65f,
            onValueChange = {},
            position = PetalGroupPosition.SINGLE,
            modifier = Modifier.padding(12.dp),
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun PreviewPetalGroupRadioRow() {
    SpectraExpressiveTheme {
        PetalGroupRadioRow(
            icon = Icons.Rounded.RadioButtonChecked,
            title = "Radio Row",
            subtitle = "Selected option",
            selected = true,
            onClick = {},
            position = PetalGroupPosition.SINGLE,
            modifier = Modifier.padding(12.dp),
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun PreviewPetalGroupCheckboxRow() {
    SpectraExpressiveTheme {
        PetalGroupCheckboxRow(
            icon = Icons.Rounded.CheckBox,
            title = "Checkbox Row",
            subtitle = "Multi-select item",
            checked = true,
            onCheckedChange = {},
            position = PetalGroupPosition.SINGLE,
            modifier = Modifier.padding(12.dp),
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun PreviewPetalGroupTextFieldRow() {
    SpectraExpressiveTheme {
        PetalGroupTextFieldRow(
            icon = Icons.Rounded.Edit,
            label = "Text Field Row",
            value = "192.168.1.5",
            onValueChange = {},
            position = PetalGroupPosition.SINGLE,
            modifier = Modifier.padding(12.dp),
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun PreviewPetalGroupProgressRow() {
    SpectraExpressiveTheme {
        PetalGroupProgressRow(
            icon = Icons.Rounded.BatteryFull,
            title = "Progress Row",
            subtitle = "Charging toward limit",
            progress = 0.78f,
            valueLabel = "78%",
            position = PetalGroupPosition.SINGLE,
            modifier = Modifier.padding(12.dp),
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun PreviewPetalGroupActionRow() {
    SpectraExpressiveTheme {
        PetalGroupActionRow(
            icon = Icons.Rounded.Bolt,
            title = "Action Row",
            subtitle = "Triggers an immediate action",
            actionLabel = "Run",
            onClick = {},
            position = PetalGroupPosition.SINGLE,
            modifier = Modifier.padding(12.dp),
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun PreviewPetalGroupStatRow() {
    SpectraExpressiveTheme {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            PetalGroupStatRow(
                icon = Icons.Rounded.Info,
                label = "Stat Row",
                value = "Active",
                position = PetalGroupPosition.SINGLE,
            )
        }
    }
}
