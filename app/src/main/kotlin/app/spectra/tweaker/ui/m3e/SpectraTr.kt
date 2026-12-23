// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.m3e

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext

/** English text to Hindi and Hinglish, from assets/i18n/ui.tsv. Unknown text stays as it is. */
private var table: Map<String, List<String>>? = null

private fun load(context: Context): Map<String, List<String>> = table ?: runCatching {
    context.assets.open("i18n/ui.tsv").bufferedReader().useLines { lines ->
        lines.map { it.split('\t') }.filter { it.size == 3 }.associateBy { it[0] }
    }
}.getOrDefault(emptyMap()).also { table = it }

/** Translates at display time only, so English stays the value used by code and search. */
@Composable
fun tr(text: String): String {
    val locale = LocalConfiguration.current.locales[0]
    if (locale.language != "hi") return text
    val row = load(LocalContext.current)[text] ?: return text
    return if (locale.script == "Latn") row[2] else row[1]
}
