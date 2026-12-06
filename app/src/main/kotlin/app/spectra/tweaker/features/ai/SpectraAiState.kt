// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.ai

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Global UI state for the AI sheet, same pattern as SpectraSearchState. */
object SpectraAiState {
    var visible by mutableStateOf(false)
    var prefill by mutableStateOf("")

    fun open(prefill: String = "") {
        this.prefill = prefill
        visible = true
    }

    fun close() {
        visible = false
        prefill = ""
    }
}
