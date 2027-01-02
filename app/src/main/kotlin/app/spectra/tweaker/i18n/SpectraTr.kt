// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.i18n

import android.annotation.SuppressLint
import android.content.Context
import android.os.Build
import android.util.LruCache
import app.spectra.tweaker.ui.m3e.SpectraLanguage
import java.util.Locale

/** English text to Hindi and Hinglish, from assets/i18n/ui.tsv. Unknown text stays as it is. */
private var table: Map<String, List<String>>? = null

private fun load(context: Context): Map<String, List<String>> = table ?: runCatching {
    context.assets.open("i18n/ui.tsv").bufferedReader().useLines { lines ->
        lines.map { it.split('\t') }.filter { it.size == 3 }.associateBy { it[0] }
    }
}.getOrDefault(emptyMap()).also { table = it }

/** English text to a target language, from a two-column TSV phrasebook asset. */
private class PhrasebookLang(private val assetPath: String) {
    @Volatile private var book: SpectraPhrasebook? = null
    private val cache = LruCache<String, String>(1024)

    fun translate(context: Context, text: String): String {
        if (text.isBlank()) return text
        cache.get(text)?.let { return it }
        return book(context).translate(text).also { cache.put(text, it) }
    }

    @Synchronized
    private fun book(context: Context): SpectraPhrasebook = book ?: runCatching {
        context.assets.open(assetPath).bufferedReader().useLines { SpectraPhrasebook(it) }
    }.getOrElse { SpectraPhrasebook(emptySequence()) }.also { book = it }
}

private val phrasebooks = java.util.concurrent.ConcurrentHashMap<String, PhrasebookLang>()

private fun phrasebook(assetPath: String): PhrasebookLang =
    phrasebooks.computeIfAbsent(assetPath) { PhrasebookLang(it) }

private val SupportedTags = mapOf(
    "ar" to "i18n/ar.tsv",
    "bn" to "i18n/bn.tsv",
    "de" to "i18n/de.tsv",
    "es" to "i18n/es.tsv",
    "fr" to "i18n/fr.tsv",
    "id" to "i18n/id.tsv",
    "in" to "i18n/id.tsv",
    "it" to "i18n/it.tsv",
    "ja" to "i18n/ja.tsv",
    "ko" to "i18n/ko.tsv",
    "ml" to "i18n/ml.tsv",
    "ne" to "i18n/ne.tsv",
    "nl" to "i18n/nl.tsv",
    "pl" to "i18n/pl.tsv",
    "pt" to "i18n/pt-BR.tsv",
    "pt-BR" to "i18n/pt-BR.tsv",
    "ru" to "i18n/ru.tsv",
    "si" to "i18n/si.tsv",
    "ta" to "i18n/ta.tsv",
    "tr" to "i18n/tr.tsv",
    "uk" to "i18n/uk.tsv",
    "vi" to "i18n/vi.tsv",
    "zh-CN" to "i18n/zh-CN.tsv",
    "zh-TW" to "i18n/zh-TW.tsv",
    "zh" to "i18n/zh-CN.tsv",
)

internal fun translated(context: Context, locale: Locale, text: String): String = when (locale.language) {
    "hi" -> if (locale.script == "Latn") {
        val hit = phrasebook("i18n/hi-Latn.tsv").translate(context, text)
        if (hit !== text) hit else load(context)[text]?.getOrNull(2) ?: text
    } else {
        val hit = phrasebook("i18n/hi.tsv").translate(context, text)
        if (hit !== text) hit else load(context)[text]?.getOrNull(1) ?: text
    }
    "pt" -> phrasebook(SupportedTags.getValue("pt-BR")).translate(context, text)
    "zh" -> {
        val key = if (locale.country == "TW" || locale.script == "Hant") "zh-TW" else "zh-CN"
        phrasebook(SupportedTags.getValue(key)).translate(context, text)
    }
    else -> SupportedTags[locale.language]?.let { phrasebook(it).translate(context, text) } ?: text
}

/** The same lookup outside composition: toasts, notifications, tiles and content descriptions. */
@SuppressLint("StaticFieldLeak") // Application context only.
object SpectraTr {
    private var app: Context? = null

    fun init(context: Context) {
        app = context.applicationContext
    }

    fun text(text: String): String {
        val context = app ?: return text
        // Android 12 has no per-app language, so the app context still has the phone's.
        val tag = if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) SpectraLanguage.current(context) else ""
        val locale = if (tag.isEmpty()) context.resources.configuration.locales[0] else Locale.forLanguageTag(tag)
        return translated(context, locale, text)
    }
}

fun trText(text: String): String = SpectraTr.text(text)
