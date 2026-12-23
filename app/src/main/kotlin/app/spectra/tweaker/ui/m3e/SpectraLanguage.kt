// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.m3e

import android.app.Activity
import android.app.LocaleManager
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.os.LocaleList
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.spectra.tweaker.R

/** Per-app language. Android 13+ stores it in the system; Android 12 keeps it here. */
object SpectraLanguage {
    private const val PREFS = "spectra_language"
    private const val KEY = "tag"

    /** Empty means follow the phone. */
    fun current(context: Context): String = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        context.getSystemService(LocaleManager::class.java).applicationLocales.toLanguageTags()
    } else {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, "").orEmpty()
    }

    fun set(context: Context, tag: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.getSystemService(LocaleManager::class.java).applicationLocales =
                LocaleList.forLanguageTags(tag)
        } else {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, tag).apply()
            (context as? Activity)?.recreate()
        }
    }

    /** For attachBaseContext on Android 12. */
    fun wrap(base: Context): Context {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) return base
        val tag = current(base)
        if (tag.isEmpty()) return base
        val config = Configuration(base.resources.configuration)
        config.setLocales(LocaleList.forLanguageTags(tag))
        return base.createConfigurationContext(config)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SpectraLanguagePicker() {
    val context = LocalContext.current
    val selected = SpectraLanguage.current(context)
    val options = listOf(
        "" to stringResource(R.string.language_system),
        "en" to "English",
        "hi" to "हिन्दी",
        "hi-Latn" to "Hinglish",
    )
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { (tag, label) ->
            PetalFilterChip(
                selected = selected == tag,
                onClick = { SpectraLanguage.set(context, tag) },
                label = { Text(label) },
            )
        }
    }
}
