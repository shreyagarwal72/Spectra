// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.m3e

import android.app.Activity
import android.app.LocaleManager
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.os.LocaleList
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.spectra.tweaker.R

data class SpectraLanguageOption(
    val tag: String,
    val nativeName: String,
    val englishName: String,
    val greeting: String,
)

/** Per-app language. Android 13+ stores it in the system; Android 12 keeps it here. */
object SpectraLanguage {
    private const val PREFS = "spectra_language"
    private const val KEY = "tag"

    val all: List<SpectraLanguageOption> = listOf(
        SpectraLanguageOption("", "System", "Follow device", "Hello"),
        SpectraLanguageOption("en", "English", "English", "Hello"),
        SpectraLanguageOption("ar", "العربية", "Arabic", "مرحباً"),
        SpectraLanguageOption("bn", "বাংলা", "Bengali", "নমস্কার"),
        SpectraLanguageOption("de", "Deutsch", "German", "Hallo"),
        SpectraLanguageOption("es", "Español", "Spanish", "Hola"),
        SpectraLanguageOption("fr", "Français", "French", "Bonjour"),
        SpectraLanguageOption("hi", "हिन्दी", "Hindi", "नमस्ते"),
        SpectraLanguageOption("hi-Latn", "Hinglish", "Hindi (Latin)", "Namaste"),
        SpectraLanguageOption("id", "Bahasa Indonesia", "Indonesian", "Halo"),
        SpectraLanguageOption("it", "Italiano", "Italian", "Ciao"),
        SpectraLanguageOption("ja", "日本語", "Japanese", "こんにちは"),
        SpectraLanguageOption("ko", "한국어", "Korean", "안녕하세요"),
        SpectraLanguageOption("ml", "മലയാളം", "Malayalam", "നമസ്കാരം"),
        SpectraLanguageOption("ne", "नेपाली", "Nepali", "नमस्ते"),
        SpectraLanguageOption("nl", "Nederlands", "Dutch", "Hallo"),
        SpectraLanguageOption("pl", "Polski", "Polish", "Cześć"),
        SpectraLanguageOption("pt-BR", "Português (Brasil)", "Portuguese (Brazil)", "Olá"),
        SpectraLanguageOption("ru", "Русский", "Russian", "Привет"),
        SpectraLanguageOption("si", "සිංහල", "Sinhala", "ආයුබෝවන්"),
        SpectraLanguageOption("ta", "தமிழ்", "Tamil", "வணக்கம்"),
        SpectraLanguageOption("tr", "Türkçe", "Turkish", "Merhaba"),
        SpectraLanguageOption("uk", "Українська", "Ukrainian", "Привіт"),
        SpectraLanguageOption("vi", "Tiếng Việt", "Vietnamese", "Xin chào"),
        SpectraLanguageOption("zh-CN", "简体中文", "Chinese (Simplified)", "你好"),
    )

    fun optionFor(tag: String): SpectraLanguageOption =
        all.firstOrNull { it.tag == tag }
            ?: all.firstOrNull { it.tag.isNotEmpty() && tag.startsWith(it.tag) }
            ?: all.first()

    fun greetingFor(tag: String): String = optionFor(tag).greeting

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

@Composable
fun SpectraLanguagePicker() {
    val context = LocalContext.current
    val selected = SpectraLanguage.current(context)
    val currentOption = SpectraLanguage.optionFor(selected)
    var showSheet by remember { mutableStateOf(false) }

    val scheme = MaterialTheme.colorScheme
    val displayName = if (currentOption.tag.isEmpty()) {
        stringResource(R.string.language_system)
    } else {
        "${currentOption.nativeName} · ${currentOption.englishName}"
    }

    Surface(
        onClick = { showSheet = true },
        shape = RoundedCornerShape(18.dp),
        color = scheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(scheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Language,
                    contentDescription = null,
                    tint = scheme.onPrimaryContainer,
                    modifier = Modifier.size(18.dp),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = displayName,
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                    color = scheme.onSurface,
                    maxLines = 1,
                )
                Text(
                    text = "${SpectraLanguage.all.size - 1} languages available",
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                )
            }
            Surface(
                shape = CircleShape,
                color = scheme.surfaceContainerHighest,
            ) {
                Text(
                    text = "Change",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = scheme.onSurface,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }
        }
    }

    if (showSheet) {
        SpectraLanguageSheet(
            selectedTag = selected,
            onDismiss = { showSheet = false },
            onSelect = { tag ->
                showSheet = false
                SpectraLanguage.set(context, tag)
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SpectraLanguageSheet(
    selectedTag: String,
    onDismiss: () -> Unit,
    onSelect: (String) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scheme = MaterialTheme.colorScheme
    var query by remember { mutableStateOf("") }
    val systemLabel = stringResource(R.string.language_system)

    val filtered = remember(query, systemLabel) {
        val q = query.trim().lowercase()
        SpectraLanguage.all.filter { opt ->
            q.isEmpty() ||
                opt.nativeName.lowercase().contains(q) ||
                opt.englishName.lowercase().contains(q) ||
                opt.tag.lowercase().contains(q) ||
                (opt.tag.isEmpty() && systemLabel.lowercase().contains(q))
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = scheme.surfaceContainerLow,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = stringResource(R.string.language_title),
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = scheme.onSurface,
                )
                Text(
                    text = "${filtered.size} options",
                    style = MaterialTheme.typography.labelMedium,
                    color = scheme.onSurfaceVariant,
                )
            }

            TextField(
                value = query,
                onValueChange = { query = it },
                singleLine = true,
                placeholder = { Text("Search language...") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                shape = CircleShape,
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = scheme.surfaceContainerHigh,
                    unfocusedContainerColor = scheme.surfaceContainerHigh,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                    disabledIndicatorColor = Color.Transparent,
                ),
                modifier = Modifier.fillMaxWidth(),
            )

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                items(filtered, key = { it.tag.ifEmpty { "system" } }) { opt ->
                    val isSelected = selectedTag == opt.tag
                    val title = if (opt.tag.isEmpty()) systemLabel else opt.nativeName
                    Surface(
                        shape = if (isSelected) CircleShape else RoundedCornerShape(16.dp),
                        color = if (isSelected) scheme.primaryContainer else scheme.surfaceContainerHigh,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(if (isSelected) CircleShape else RoundedCornerShape(16.dp))
                            .clickable { onSelect(opt.tag) },
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = title,
                                    style = MaterialTheme.typography.bodyLarge.copy(
                                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                    ),
                                    color = if (isSelected) scheme.onPrimaryContainer else scheme.onSurface,
                                    maxLines = 1,
                                )
                                Text(
                                    text = opt.englishName,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (isSelected) {
                                        scheme.onPrimaryContainer.copy(alpha = 0.8f)
                                    } else {
                                        scheme.onSurfaceVariant
                                    },
                                    maxLines = 1,
                                )
                            }
                            if (isSelected) {
                                Box(
                                    modifier = Modifier
                                        .size(24.dp)
                                        .clip(CircleShape)
                                        .background(scheme.primary),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = scheme.onPrimary,
                                        modifier = Modifier.size(14.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.size(4.dp))
        }
    }
}
