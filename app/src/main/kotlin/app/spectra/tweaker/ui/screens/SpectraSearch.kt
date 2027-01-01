// SPDX-License-Identifier: GPL-3.0-or-later
// Layout idea inspired by Zenith's search screen (https://github.com/1372Slash/Zenith); no code copied.
package app.spectra.tweaker.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.unit.dp
import app.spectra.tweaker.data.AppPreferences
import app.spectra.tweaker.data.rememberCachedPref
import app.spectra.tweaker.shizuku.ShizukuManager
import app.spectra.tweaker.ui.m3e.PetalFilterChip
import app.spectra.tweaker.ui.m3e.PetalGroupIconBadge
import app.spectra.tweaker.ui.m3e.PetalGroupListRow
import app.spectra.tweaker.ui.m3e.PetalSectionLabel
import app.spectra.tweaker.ui.m3e.PetalText
import app.spectra.tweaker.ui.m3e.SpectraSearchState
import app.spectra.tweaker.ui.m3e.petalGroupPositionFor
import app.spectra.tweaker.ui.m3e.spectraNavBarContentPadding
import kotlinx.coroutines.launch

/** Extra words people type that are not in a tool's title or subtitle. */
private val SearchKeywords = mapOf(
    "Shake for Torch" to "flashlight light lamp",
    "Extra Dim" to "brightness night dark eyes",
    "Custom Haptics" to "vibration feedback",
    "Cache Cleaner" to "storage space junk free up",
    "Task Manager" to "ram memory kill running",
    "App Manager" to "debloat uninstall bloatware freeze",
    "Battery Health" to "capacity cycle charge",
    "Charge Alarm" to "battery limit save",
    "Flip to DND" to "silent mute quiet stop noise",
    "Fake Shutdown" to "theft power off",
    "Hotspot Manager" to "wifi tethering share internet",
    "Display Scaling (DPI)" to "screen size font bigger smaller",
)

private val SearchSuggestions = listOf("flashlight", "battery", "silent", "storage", "vibration")

/** True when [a] and [b] differ by at most one typed, missing or extra letter. */
private fun oneTypo(a: String, b: String): Boolean {
    if (kotlin.math.abs(a.length - b.length) > 1) return false
    var i = 0
    while (i < a.length && i < b.length && a[i] == b[i]) i++
    return when {
        a.length == b.length -> a.drop(i + 1) == b.drop(i + 1)
        a.length > b.length -> a.drop(i + 1) == b.drop(i)
        else -> a.drop(i) == b.drop(i + 1)
    }
}

private fun words(text: String) = text.lowercase().split(Regex("[^a-z0-9]+")).filter { it.isNotEmpty() }

/** Higher is better; 0 means a typed word matched nothing. Title beats keyword beats description. */
private fun score(item: FeatureItem, query: String): Int {
    var total = 0
    for (token in words(query)) {
        fun hit(text: String) = words(text).any { it.startsWith(token) || (token.length >= 4 && oneTypo(it, token)) }
        total += when {
            item.title.contains(token, ignoreCase = true) -> 100
            hit(item.title) -> 80
            hit(SearchKeywords[item.title].orEmpty()) -> 60
            hit(item.category) -> 40
            hit(item.subtitle) -> 20
            else -> return 0
        }
    }
    return total
}

@Composable
private fun highlight(text: String, query: String): AnnotatedString {
    val style = SpanStyle(
        background = MaterialTheme.colorScheme.primaryContainer,
        color = MaterialTheme.colorScheme.onPrimaryContainer,
    )
    return buildAnnotatedString {
        append(text)
        words(query).forEach { token ->
            val at = text.indexOf(token, ignoreCase = true)
            if (at >= 0) addStyle(style, at, at + token.length)
        }
    }
}

@Composable
fun SpectraSearchResults(
    features: List<FeatureItem>,
    onOpen: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val query = SpectraSearchState.query
    val scope = rememberCoroutineScope()
    val recentRaw by rememberCachedPref(AppPreferences.SEARCH_RECENT, "")
    val recent = remember(recentRaw, features) {
        recentRaw.split(",").mapNotNull { route -> features.firstOrNull { it.route == route } }
    }
    val results = remember(query, features) {
        features.map { it to score(it, query) }.filter { it.second > 0 }.sortedByDescending { it.second }.map { it.first }
    }
    val open: (String) -> Unit = { route ->
        val next = (listOf(route) + recentRaw.split(",")).filter { it.isNotBlank() }.distinct().take(4)
        scope.launch { AppPreferences.set(AppPreferences.SEARCH_RECENT, next.joinToString(",")) }
        onOpen(route)
    }
    val shown = if (query.isBlank()) recent else results

    LazyColumn(
        modifier = modifier,
        contentPadding = spectraNavBarContentPadding(),
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        if (query.isBlank()) {
            item(key = "try") {
                PetalSectionLabel("Try")
                FlowRow(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SearchSuggestions.forEach { word ->
                        PetalFilterChip(selected = false, onClick = { SpectraSearchState.query = word }, label = { Text(word) })
                    }
                }
            }
        }
        if (shown.isNotEmpty() || query.isNotBlank()) {
            item(key = "label") {
                PetalSectionLabel(
                    if (query.isBlank()) "Recent" else if (shown.isEmpty()) "No results" else "${shown.size} results",
                )
            }
        }
        items(shown.size, key = { shown[it].route }) { index ->
            val item = shown[index]
            PetalGroupListRow(
                position = petalGroupPositionFor(index, shown.size),
                onClick = { open(item.route) },
                modifier = Modifier.padding(horizontal = 16.dp),
                leading = { PetalGroupIconBadge(item.icon) },
                content = {
                    Text(highlight(item.title, query), style = PetalText.rowTitle)
                    Text(highlight(item.subtitle, query), style = PetalText.rowSubtitle)
                    val needs = item.route in ShizukuOnlyRoutes && !ShizukuManager.isReady()
                    Text(
                        if (needs) "${item.category} · Needs Shizuku" else item.category,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                },
            )
        }
    }
}
