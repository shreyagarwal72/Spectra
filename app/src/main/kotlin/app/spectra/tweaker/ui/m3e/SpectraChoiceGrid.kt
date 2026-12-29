// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.m3e

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

class SpectraChoice(val id: String, val label: String, val font: FontFamily? = null)

/** Equal-width choices in two columns, so long names are never cut off and rows line up. */
@Composable
fun SpectraChoiceGrid(choices: List<SpectraChoice>, selectedId: String, onSelect: (String) -> Unit) {
    if (app.spectra.tweaker.ui.kit.isMiuix()) {
        SpectraDropdownSelector(
            options = choices.map { SpectraDropdownOption(it.id, it.label, font = it.font) },
            selectedId = selectedId,
            onSelect = onSelect,
        )
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        choices.chunked(2).forEach { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                pair.forEach { choice ->
                    PetalFilterChip(
                        selected = choice.id == selectedId,
                        onClick = { onSelect(choice.id) },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                        label = {
                            Text(
                                choice.label,
                                fontFamily = choice.font,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        },
                    )
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}
